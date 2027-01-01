// Apache-2.0. Earth under Liquid Glass in WPF. Three layers in one Grid: the page (ordinary WPF content, the only thing captured),
// the glass drawn over it, and the labels and controls on top. The glass itself is in ../Planets/PlanetGlass.cs.
using System.Diagnostics;
using System.Windows;
using System.Windows.Controls;
using System.Windows.Input;
using System.Windows.Media;
using System.Windows.Media.Imaging;
using LiquidGlass.Wpf;
using SkiaSharp;

internal sealed class PlanetWindow : Window
{
    private readonly Canvas page = new() { ClipToBounds = true };
    private readonly Image glassImage = new() { Stretch = Stretch.None, HorizontalAlignment = HorizontalAlignment.Left, VerticalAlignment = VerticalAlignment.Top, IsHitTestVisible = false };
    private readonly Image planet = new()
    {
        Width = PlanetGlass.Planet.Width, Height = PlanetGlass.Planet.Height,
        RenderTransformOrigin = new Point(.5, .5), RenderTransform = new RotateTransform(PlanetGlass.PlanetTurn),
    };
    private readonly TextBlock heading = Line("Earth", 84, FontWeights.Bold), place = Line("Third from the Sun", 21, FontWeights.Normal);
    private readonly TextBlock cardTitle = Line("", 28, FontWeights.Bold), cardLine = Line("", 18, FontWeights.Normal);
    private readonly TextBlock clarityLabel = Line("", 15, FontWeights.Normal);
    private readonly Slider clarity = new() { Minimum = -1, Maximum = 1, Width = 220, SmallChange = .1, LargeChange = .5 };
    private readonly CheckBox dark = new() { Content = "Dark", IsChecked = true, FontSize = 15 };
    private PlanetGlass? glass;
    private GlassBitmap? overlay;
    private bool pressed, running;

    public PlanetWindow()
    {
        Title = "LiquidGlass for WPF"; SizeToContent = SizeToContent.WidthAndHeight; ResizeMode = ResizeMode.CanMinimize;
        WindowStartupLocation = WindowStartupLocation.CenterScreen;
        RenderOptions.SetBitmapScalingMode(planet, BitmapScalingMode.HighQuality);
        Put(page, planet, PlanetGlass.Planet.Left, PlanetGlass.Planet.Top);
        Put(page, heading, 42, 26); Put(page, place, 48, 138);

        var labels = new Canvas();
        Put(labels, clarityLabel, 48, 206); Put(labels, clarity, 44, 232); Put(labels, dark, 48, 272);
        Put(labels, cardTitle, PlanetGlass.Card.Left + 28, PlanetGlass.Card.Top + 24);
        Put(labels, cardLine, PlanetGlass.Card.Left + 28, PlanetGlass.Card.Top + 66);
        var root = new Grid { Width = PlanetGlass.Width, Height = PlanetGlass.Height };
        root.Children.Add(page); root.Children.Add(glassImage); root.Children.Add(labels);
        Content = root;

        ShowTab(0); ShowClarity();
        Loaded += (_, _) => Restart(VisualTreeHelper.GetDpi(this).DpiScaleX);
        dark.Click += (_, _) => Refresh();
        clarity.ValueChanged += (_, _) => { ShowClarity(); glass?.SetClarity((float)clarity.Value); DrawGlass(); };
    }

    private static double Now => Stopwatch.GetTimestamp() / (double)Stopwatch.Frequency;

    // New glass for the window's pixel density.
    private void Restart(double scale)
    {
        var selected = glass?.Selected ?? 0;
        glass?.Dispose();
        glass = new PlanetGlass((float)scale, ShowTab, selected, motion: SystemParameters.ClientAreaAnimation);
        glass.SetClarity((float)clarity.Value);
        overlay = null;
        Refresh();
    }

    // Paints the page for the theme, captures it and draws the glass again.
    private void Refresh()
    {
        if (glass is null) return;
        var isDark = dark.IsChecked == true;
        var colours = PlanetColours.Of(isDark);
        var ground = Convert(colours.Ground);
        page.Background = Background = new SolidColorBrush(ground);
        heading.Foreground = clarityLabel.Foreground = dark.Foreground = new SolidColorBrush(Convert(colours.Ink));
        place.Foreground = new SolidColorBrush(Convert(colours.Quiet));
        cardTitle.Foreground = cardLine.Foreground = new SolidColorBrush(Convert(colours.OnGlass));
        using (var picture = PlanetGlass.Picture(isDark))
            planet.Source = BitmapSource.Create(picture.Width, picture.Height, 96, 96, PixelFormats.Pbgra32, null, picture.GetPixels(), picture.ByteCount, picture.RowBytes);
        page.UpdateLayout();

        var scale = VisualTreeHelper.GetDpi(this).DpiScaleX;
        var source = VisualBackdrop.Capture(page, ground, scale);
        glass.SetPage(source, isDark);
        overlay ??= new GlassBitmap(source.Width, source.Height, scale);
        glassImage.Source = overlay.Bitmap;
        DrawGlass();
    }

    private void DrawGlass() { if (glass is not null) overlay?.Render(glass.Draw); }

    private void ShowTab(int index) { cardTitle.Text = PlanetGlass.Tabs[index].Title; cardLine.Text = PlanetGlass.Tabs[index].Line; }
    private void ShowClarity() => clarityLabel.Text = $"Clarity {Math.Round(clarity.Value, 1) + 0:0.0}";

    // The bar follows the pointer; frames run only while something moves.
    protected override void OnMouseLeftButtonDown(MouseButtonEventArgs e)
    {
        base.OnMouseLeftButtonDown(e);
        var p = e.GetPosition(page);
        if (glass?.Press(p.X, p.Y, Now) != true) return;
        pressed = CaptureMouse(); Run();
        if (!pressed) glass?.Cancel(Now);
    }
    protected override void OnMouseMove(MouseEventArgs e)
    {
        base.OnMouseMove(e);
        if (pressed && e.GetPosition(page) is var p) glass?.Drag(p.X, p.Y, Now);
    }
    protected override void OnMouseLeftButtonUp(MouseButtonEventArgs e)
    {
        base.OnMouseLeftButtonUp(e);
        if (!pressed) return;
        pressed = false;
        var p = e.GetPosition(page);
        glass?.Release(p.X, p.Y, Now);
        ReleaseMouseCapture();
    }
    protected override void OnLostMouseCapture(MouseEventArgs e)
    {
        base.OnLostMouseCapture(e);
        if (pressed) { pressed = false; glass?.Cancel(Now); }
    }

    private void Run() { if (!running) { running = true; CompositionTarget.Rendering += OnFrame; } }
    private void Stop() { running = false; CompositionTarget.Rendering -= OnFrame; }
    private void OnFrame(object? sender, EventArgs e)
    {
        if (glass?.Frame(Now) != true) Stop();
        DrawGlass();
    }

    protected override void OnDpiChanged(DpiScale oldDpi, DpiScale newDpi) { base.OnDpiChanged(oldDpi, newDpi); Restart(newDpi.DpiScaleX); }
    protected override void OnClosed(EventArgs e) { Stop(); glass?.Dispose(); glass = null; base.OnClosed(e); }

    private static Color Convert(SKColor c) => Color.FromRgb(c.Red, c.Green, c.Blue);
    private static TextBlock Line(string text, double size, FontWeight weight) =>
        new() { Text = text, FontSize = size, FontFamily = new FontFamily("Segoe UI Variable Display, Segoe UI"), FontWeight = weight, IsHitTestVisible = false };
    private static void Put(Canvas canvas, UIElement element, double x, double y)
    {
        Canvas.SetLeft(element, x); Canvas.SetTop(element, y); canvas.Children.Add(element);
    }
}

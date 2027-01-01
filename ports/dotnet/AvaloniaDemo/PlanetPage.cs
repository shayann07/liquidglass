// Apache-2.0. Earth under Liquid Glass in Avalonia. Three layers in one Grid: the page (ordinary Avalonia content, the only thing
// captured), the glass drawn over it, and the labels and controls on top. The glass itself is in ../Planets/PlanetGlass.cs.
using Avalonia;
using Avalonia.Controls;
using Avalonia.Controls.Primitives;
using Avalonia.Input;
using Avalonia.Layout;
using Avalonia.Media;
using Avalonia.Media.Imaging;
using Avalonia.Styling;
using Avalonia.Threading;
using LiquidGlass.Avalonia;
using SkiaSharp;

internal sealed class PlanetPage : ThemeVariantScope
{
    private readonly Canvas page = new() { ClipToBounds = true };
    private readonly Image glassImage = new() { Stretch = Stretch.None, HorizontalAlignment = HorizontalAlignment.Left, VerticalAlignment = VerticalAlignment.Top, IsHitTestVisible = false };
    private readonly Image planet = new() { Width = PlanetGlass.Planet.Width, Height = PlanetGlass.Planet.Height, RenderTransform = new RotateTransform(PlanetGlass.PlanetTurn) };
    private readonly TextBlock heading = Line("Earth", 84, FontWeight.Bold), place = Line("Third from the Sun", 21, FontWeight.Normal);
    private readonly TextBlock cardTitle = Line("", 28, FontWeight.Bold), cardLine = Line("", 18, FontWeight.Normal);
    private readonly TextBlock clarityLabel = Line("", 15, FontWeight.Normal);
    private readonly Slider clarity = new() { Minimum = -1, Maximum = 1, Width = 220, SmallChange = .1, LargeChange = .5 };
    private readonly CheckBox dark = new() { Content = "Dark", IsChecked = true, FontSize = 15 };
    private readonly DispatcherTimer frames = new() { Interval = TimeSpan.FromMilliseconds(8) };
    private readonly Func<double> clock;
    private readonly bool runs;
    private PlanetGlass? glass;
    private GlassBitmap? overlay;
    private bool pressed;

    /// <param name="clock">Monotonic seconds.</param>
    /// <param name="runs">False where the caller moves the clock and calls <see cref="Advance"/>: a timer would wait for a clock that stands still.</param>
    public PlanetPage(Func<double> clock, bool runs = true)
    {
        this.clock = clock; this.runs = runs;
        Put(page, planet, PlanetGlass.Planet.Left, PlanetGlass.Planet.Top);
        Put(page, heading, 42, 20); Put(page, place, 48, 138);
        var labels = new Canvas();
        Put(labels, clarityLabel, 48, 200); Put(labels, clarity, 48, 214); Put(labels, dark, 48, 262);
        Put(labels, cardTitle, PlanetGlass.Card.Left + 28, PlanetGlass.Card.Top + 24);
        Put(labels, cardLine, PlanetGlass.Card.Left + 28, PlanetGlass.Card.Top + 66);
        var root = new Grid { Width = PlanetGlass.Width, Height = PlanetGlass.Height };
        root.Children.Add(page); root.Children.Add(glassImage); root.Children.Add(labels);
        Child = root;

        ShowTab(0); ShowClarity();
        Loaded += (_, _) => Start();
        frames.Tick += (_, _) => { if (!Advance()) frames.Stop(); };
        dark.PropertyChanged += (_, e) => { if (e.Property == ToggleButton.IsCheckedProperty) Refresh(); };
        clarity.PropertyChanged += (_, e) =>
        {
            if (e.Property != RangeBase.ValueProperty) return;
            ShowClarity(); glass?.SetClarity((float)clarity.Value); DrawGlass();
        };
    }

    public double Clarity { get => clarity.Value; set => clarity.Value = value; }
    public bool Dark { get => dark.IsChecked == true; set => dark.IsChecked = value; }

    /// <summary>Captures the page and draws the glass for the first time, once the page is laid out in a window.</summary>
    public void Start()
    {
        if (glass is not null) return;
        glass = new PlanetGlass((float)Scale, ShowTab);
        glass.SetClarity((float)clarity.Value);
        Refresh();
    }

    // Device pixels for each unit of the page.
    private double Scale => TopLevel.GetTopLevel(this)?.RenderScaling ?? 1;

    // Paints the page for the theme, captures it and draws the glass again.
    private void Refresh()
    {
        if (glass is null) return;
        var colours = PlanetColours.Of(Dark);
        RequestedThemeVariant = Dark ? ThemeVariant.Dark : ThemeVariant.Light;
        page.Background = Solid(colours.Ground);
        heading.Foreground = clarityLabel.Foreground = dark.Foreground = Solid(colours.Ink);
        place.Foreground = Solid(colours.Quiet);
        cardTitle.Foreground = cardLine.Foreground = Solid(colours.OnGlass);
        using (var file = PlanetGlass.PictureFile(Dark)) planet.Source = new Bitmap(file);
        page.UpdateLayout();

        var source = VisualBackdrop.Capture(page, colours.Ground, Scale);
        glass.SetPage(source, Dark);
        overlay ??= new GlassBitmap(source.Width, source.Height, Scale);
        glassImage.Source = overlay.Bitmap;
        DrawGlass();
    }

    private void DrawGlass()
    {
        if (glass is null || overlay is null) return;
        overlay.Render(glass.Draw);
        glassImage.InvalidateVisual();
    }

    private void ShowTab(int index) { cardTitle.Text = PlanetGlass.Tabs[index].Title; cardLine.Text = PlanetGlass.Tabs[index].Line; }
    private void ShowClarity() => clarityLabel.Text = $"Clarity {Math.Round(clarity.Value, 1) + 0:0.0}";

    // The bar follows the pointer; frames run only while something moves.
    public bool Press(Point p)
    {
        if (glass is null || !glass.Press(p.X, p.Y, clock())) return false;
        if (runs) frames.Start();
        return true;
    }
    public void Drag(Point p) => glass?.Drag(p.X, p.Y, clock());
    public void Release(Point p) => glass?.Release(p.X, p.Y, clock());

    /// <summary>Draws the glass as it is now. True while it still moves.</summary>
    public bool Advance()
    {
        var moving = glass?.Frame(clock()) == true;
        DrawGlass();
        return moving;
    }

    protected override void OnPointerPressed(PointerPressedEventArgs e)
    {
        base.OnPointerPressed(e);
        if (!Press(e.GetPosition(page))) return;
        pressed = true; e.Pointer.Capture(this);
    }
    protected override void OnPointerMoved(PointerEventArgs e)
    {
        base.OnPointerMoved(e);
        if (pressed) Drag(e.GetPosition(page));
    }
    protected override void OnPointerReleased(PointerReleasedEventArgs e)
    {
        base.OnPointerReleased(e);
        if (!pressed) return;
        pressed = false; Release(e.GetPosition(page)); e.Pointer.Capture(null);
    }
    protected override void OnPointerCaptureLost(PointerCaptureLostEventArgs e)
    {
        base.OnPointerCaptureLost(e);
        if (pressed) { pressed = false; glass?.Cancel(clock()); }
    }
    protected override void OnDetachedFromVisualTree(VisualTreeAttachmentEventArgs e)
    {
        base.OnDetachedFromVisualTree(e);
        frames.Stop(); glass?.Dispose(); glass = null; overlay?.Dispose(); overlay = null;
    }

    private static SolidColorBrush Solid(SKColor c) => new(Color.FromRgb(c.Red, c.Green, c.Blue));
    private static TextBlock Line(string text, double size, FontWeight weight) => new() { Text = text, FontSize = size, FontWeight = weight, IsHitTestVisible = false };
    private static void Put(Canvas canvas, Control element, double x, double y)
    {
        Canvas.SetLeft(element, x); Canvas.SetTop(element, y); canvas.Children.Add(element);
    }
}

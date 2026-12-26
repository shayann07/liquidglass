// Apache-2.0. Earth under LiquidGlass in a WPF window: a dark card (DrawSurface) and the Calm tab bar
// with its selector at rest (DrawCalmBar, DrawSelector), over ordinary WPF content.
//
//   dotnet run --project ports/dotnet/PlanetScene -- earth-dark-1400.png [--bare]
//
// --bare leaves the glass out, for a comparison with the page alone.
using System.Windows;
using System.Windows.Controls;
using System.Windows.Media;
using System.Windows.Media.Imaging;

using LiquidGlass.Skia;
using LiquidGlass.Wpf;
using SkiaSharp;

internal static class Program
{
    [STAThread]
    private static int Main(string[] args)
    {
        var scene = new PlanetScene(System.IO.Path.GetFullPath(args[0]));
        var window = new Window
        {
            Title = "LiquidGlass for WPF", Content = scene.Root, Background = new SolidColorBrush(PlanetScene.Ground),
            SizeToContent = SizeToContent.WidthAndHeight, ResizeMode = ResizeMode.CanMinimize,
            WindowStartupLocation = WindowStartupLocation.CenterScreen,
        };
        if (!args.Contains("--bare")) window.ContentRendered += (_, _) => scene.DrawGlass(VisualTreeHelper.GetDpi(window).DpiScaleX);
        return new Application().Run(window);
    }
}

internal sealed class PlanetScene
{
    public static readonly Color Ground = Color.FromRgb(0x05, 0x06, 0x0b);
    private static readonly Brush Ink = Solid(0xf6, 0xefe6), Quiet = Solid(0xb9, 0xaea2), Accent = Solid(0x8f, 0xd0ff);
    private static readonly FontFamily Display = new("Segoe UI Variable Display, Segoe UI"), Text = new("Segoe UI Variable Text, Segoe UI");
    private const double PageWidth = 1024, PageHeight = 720, Margin = 48;
    private static readonly Rect Card = new(Margin, 352, 440, 124);
    private static readonly Rect Bar = new((PageWidth - 400) / 2, PageHeight - Margin - 72, 400, 72);

    private static readonly (string Label, string Icon)[] Tabs =
    [
        ("Planets", "M12 6.5a5.5 5.5 0 1 0 0 11a5.5 5.5 0 1 0 0 -11M7.1 14.4C3.6 16.9 1.6 19 2.2 19.9C3.2 21.3 9 18.6 14.6 14.2C19.6 10.2 22.7 5.7 21.8 4.3C21.2 3.4 18.6 4.6 15.6 7.7"),
        ("Moons", "M20.5 14.2A8.7 8.7 0 1 1 9.8 3.5A7 7 0 0 0 20.5 14.2Z"),
        ("Saved", "M6.5 4.5a1.5 1.5 0 0 1 1.5 -1.5h8a1.5 1.5 0 0 1 1.5 1.5v16l-5.5 -4l-5.5 4z"),
    ];

    /// <summary>The page, the glass bitmap over it, and the labels that stand on the glass.</summary>
    public Grid Root { get; } = new() { Width = PageWidth, Height = PageHeight };
    private readonly Canvas page = new() { Background = new SolidColorBrush(Ground), ClipToBounds = true };
    private readonly Image glassImage = new() { Stretch = Stretch.None, HorizontalAlignment = HorizontalAlignment.Left, VerticalAlignment = VerticalAlignment.Top, IsHitTestVisible = false };
    private readonly Canvas labels = new();
    private readonly GlassPainter painter = new();
    private SKImage? source;

    public PlanetScene(string planetFile)
    {
        TextOptions.SetTextRenderingMode(Root, TextRenderingMode.Grayscale);
        var picture = new BitmapImage();
        picture.BeginInit(); picture.CacheOption = BitmapCacheOption.OnLoad; picture.UriSource = new Uri(planetFile); picture.EndInit();
        var planet = new Image
        {
            Source = picture, Width = 840, Height = 840, Stretch = Stretch.Fill,
            RenderTransformOrigin = new Point(.5, .5), RenderTransform = new RotateTransform(PlanetTurn),
        };
        RenderOptions.SetBitmapScalingMode(planet, BitmapScalingMode.HighQuality);
        Put(page, planet, 304, 20);
        Put(page, Line("Earth", 84, Display, FontWeights.Bold, Ink), Margin - 6, 26);
        Put(page, Line("Third from the Sun", 21, Text, FontWeights.Normal, Quiet), Margin, 138);

        Put(labels, Line("Water", 28, Display, FontWeights.Bold, Ink), Card.X + 28, Card.Y + 24);
        Put(labels, Line("Covers 71 % of it", 18, Text, FontWeights.Normal, Solid(0xe4, 0xddd4)), Card.X + 28, Card.Y + 66);
        var slots = CalmSelectorBar.Create(Bar.Width, Bar.Height, Tabs.Length);
        for (var i = 0; i < Tabs.Length; i++)
        {
            var colour = i == 0 ? Accent : Brushes.White;
            var icon = new System.Windows.Shapes.Path
            {
                Data = Geometry.Parse(Tabs[i].Icon), Stroke = colour, StrokeThickness = 1.8, Width = 24, Height = 24,
                StrokeStartLineCap = PenLineCap.Round, StrokeEndLineCap = PenLineCap.Round, StrokeLineJoin = PenLineJoin.Round,
            };
            Put(labels, icon, Bar.X + slots.CentreOf(i) - 12, Bar.Y + 12);
            var label = Line(Tabs[i].Label, 14, Text, FontWeights.SemiBold, colour);
            label.Width = 100; label.TextAlignment = TextAlignment.Center;
            Put(labels, label, Bar.X + slots.CentreOf(i) - 50, Bar.Y + 39);
        }
        Root.Children.Add(page); Root.Children.Add(glassImage); Root.Children.Add(labels);
    }

    private const double PlanetTurn = 40;   // daylight from above, night toward the bar

    /// <summary>Captures the page and draws the glass over it, in device pixels.</summary>
    public void DrawGlass(double scale)
    {
        source?.Dispose();
        source = VisualBackdrop.Capture(page, Ground, scale);
        painter.SetSource(source);
        var bitmap = new GlassBitmap(source.Width, source.Height, scale);
        var s = (float)scale;
        SKRect card = Device(Card, s), bar = Device(Bar, s);
        var options = new GlassSurfaceOptions(Dark: true, Density: s);

        var selector = new CalmSelectorController();
        selector.Attach(CalmSelectorBar.Create(bar.Width, bar.Height, Tabs.Length, inset: 6 * scale, pillInset: 4 * scale, density: scale));
        selector.SnapToRest(0);

        // The page with the bar's glass over it: what the selector looks through.
        using var surface = SKSurface.Create(new SKImageInfo(source.Width, source.Height, SKColorType.Rgba8888, SKAlphaType.Premul));
        surface.Canvas.DrawImage(source, 0, 0, new SKSamplingOptions(SKFilterMode.Linear, SKMipmapMode.None));
        painter.DrawCalmBar(surface.Canvas, bar, 0, options);
        using var through = surface.Snapshot();

        bitmap.Render(canvas =>
        {
            painter.DrawSurface(canvas, card, 28 * s, options);
            painter.DrawCalmBar(canvas, bar, 0, options);
            painter.DrawSelector(canvas, bar, selector.Render(), (float)selector.Formation, options,
                (float)selector.TransitAppearance, (float)selector.HeldTravel, through);
        });
        glassImage.Source = bitmap.Bitmap;
    }

    private static SKRect Device(Rect r, float s) => SKRect.Create((float)r.X * s, (float)r.Y * s, (float)r.Width * s, (float)r.Height * s);
    private static SolidColorBrush Solid(byte r, int gb) => new(Color.FromRgb(r, (byte)(gb >> 8), (byte)gb));
    private static TextBlock Line(string text, double size, FontFamily face, FontWeight weight, Brush colour) =>
        new() { Text = text, FontSize = size, FontFamily = face, FontWeight = weight, Foreground = colour };
    private static void Put(Canvas canvas, UIElement element, double x, double y)
    {
        Canvas.SetLeft(element, x); Canvas.SetTop(element, y); canvas.Children.Add(element);
    }
}

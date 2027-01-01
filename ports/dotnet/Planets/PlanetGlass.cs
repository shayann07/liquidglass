// Apache-2.0. The glass of the planet demos (WPF, Windows Forms and Avalonia): a card, and a tab bar whose selector follows the
// pointer. A host hands over its page as an image and shows what Draw paints; nothing here knows a UI framework.
using System.IO;
using LiquidGlass.Skia;
using SkiaSharp;

/// <summary>The page's colours on the dark and on the light ground.</summary>
internal sealed record PlanetColours(SKColor Ground, SKColor Ink, SKColor Quiet, SKColor OnGlass, SKColor Accent)
{
    public static PlanetColours Of(bool dark) => dark
        ? new(new(0x05, 0x06, 0x0b), new(0xf6, 0xef, 0xe6), new(0xb9, 0xae, 0xa2), SKColors.White, new(0x9b, 0xd4, 0xff))
        : new(new(0xdb, 0xe3, 0xe6), new(0x10, 0x18, 0x20), new(0x44, 0x50, 0x5a), new(0x10, 0x18, 0x20), new(0x00, 0x52, 0x88));
}

internal sealed class PlanetGlass : IDisposable
{
    // The layout, in the host's units (96 to the inch); the glass is drawn at `scale` device pixels for each.
    public const int Width = 1024, Height = 720;
    public const float PlanetTurn = 40;   // degrees: daylight from above, night toward the bar
    public static readonly SKRect Planet = SKRect.Create(304, 20, 840, 840);
    public static readonly SKRect Card = SKRect.Create(48, 352, 440, 124);
    public static readonly SKRect Bar = SKRect.Create(312, 600, 400, 72);

    /// <summary>The bar's tabs, each with what the card says while it is selected.</summary>
    public static readonly (string Label, string Icon, string Title, string Line)[] Tabs =
    [
        ("Planets", "M12 6.5a5.5 5.5 0 1 0 0 11a5.5 5.5 0 1 0 0 -11M7.1 14.4C3.6 16.9 1.6 19 2.2 19.9C3.2 21.3 9 18.6 14.6 14.2C19.6 10.2 22.7 5.7 21.8 4.3C21.2 3.4 18.6 4.6 15.6 7.7",
            "The blue one", "Water covers 71% of it"),
        ("Moons", "M20.5 14.2A8.7 8.7 0 1 1 9.8 3.5A7 7 0 0 0 20.5 14.2Z", "The Moon", "3,475 km across, and the only one"),
        ("Saved", "M6.5 4.5a1.5 1.5 0 0 1 1.5 -1.5h8a1.5 1.5 0 0 1 1.5 1.5v16l-5.5 -4l-5.5 4z", "On your list", "Earth, the only planet so far"),
    ];

    private static readonly SKSamplingOptions Sampling = new(SKFilterMode.Linear);
    private readonly GlassPainter painter = new();
    private readonly CalmSelectorBar slots;
    private readonly CalmNavigation navigation;
    private readonly float scale;
    private readonly SKRect bar;
    private SKImage? page, card, items, ink;
    private bool dark;
    private float clarity;

    public PlanetGlass(float scale, Action<int> onSelect, int selected = 0, bool motion = true)
    {
        this.scale = scale;
        bar = Device(Bar);
        slots = CalmSelectorBar.Create(bar.Width, bar.Height, Tabs.Length, inset: 6 * scale, pillInset: 4 * scale, density: scale);
        navigation = new CalmNavigation(slots, selected, onSelect, motion: motion);
    }

    /// <summary>The planet's picture, a WebP file from docs/assets/planets.</summary>
    public static Stream PictureFile(bool dark) =>
        typeof(PlanetGlass).Assembly.GetManifestResourceStream(dark ? "earth-dark.webp" : "earth-light.webp")
            ?? throw new InvalidOperationException("The planet's picture is not embedded");

    /// <summary>The same picture as BGRA premultiplied pixels, for a framework that may not read WebP.</summary>
    public static SKBitmap Picture(bool dark)
    {
        using var file = PictureFile(dark);
        using var image = SKImage.FromEncodedData(file);
        var bitmap = new SKBitmap(new SKImageInfo(image.Width, image.Height, SKColorType.Bgra8888, SKAlphaType.Premul));
        image.ReadPixels(bitmap.Info, bitmap.GetPixels(), bitmap.RowBytes, 0, 0);
        return bitmap;
    }

    /// <summary>What the glass refracts: the page without the glass, opaque, in device pixels. It is this object's from here on.</summary>
    public void SetPage(SKImage next, bool darkGlass)
    {
        painter.SetSource(next);
        page?.Dispose(); page = next; dark = darkGlass;
        card?.Dispose(); card = null;
        var colours = PlanetColours.Of(dark);
        items?.Dispose(); items = Items(colours.OnGlass);
        ink?.Dispose(); ink = Items(colours.Accent);
    }

    /// <summary>How clear all of the glass is: 0 regular, 1 clear, -1 more solid.</summary>
    public void SetClarity(float value) { clarity = value; card?.Dispose(); card = null; }

    public int Selected => navigation.Selected;

    // The pointer, in the host's units, and monotonic seconds. Press says whether it landed on the bar.
    public bool Press(double x, double y, double seconds)
    {
        if (!Bar.Contains((float)x, (float)y)) return false;
        navigation.Down((x - Bar.Left) * scale, (y - Bar.Top) * scale, seconds);
        return true;
    }
    public void Drag(double x, double y, double seconds) => navigation.Move((x - Bar.Left) * scale, (y - Bar.Top) * scale, seconds);
    public void Release(double x, double y, double seconds) => navigation.Up((x - Bar.Left) * scale, (y - Bar.Top) * scale, seconds);
    public void Cancel(double seconds) => navigation.Cancel(seconds);

    /// <summary>Moves the selector on to this time. True while it needs another frame.</summary>
    public bool Frame(double seconds) => navigation.Frame(seconds);

    /// <summary>Paints the glass over the page, in device pixels.</summary>
    public void Draw(SKCanvas canvas)
    {
        if (page is not { } source || items is null || ink is null) return;
        var options = new GlassSurfaceOptions(Dark: dark, Density: scale) { Clarity = clarity };
        var body = navigation.Controller;
        var pose = body.Render();
        float formation = (float)body.Formation, transit = (float)body.TransitAppearance, travel = (float)body.HeldTravel;

        // The card stays where it is: one drawing lasts until the page or the clarity changes.
        card ??= Layer(source.Width, source.Height, layer => painter.DrawSurface(layer, Device(Card), 28 * scale, options));
        canvas.DrawImage(card, 0, 0, Sampling);

        using var glass = Layer(source.Width, source.Height, layer =>
            painter.DrawCalmBar(layer, bar, formation, options, (float)navigation.Touch, rimPulse: (float)navigation.RimPulse));
        canvas.DrawImage(glass, 0, 0, Sampling);
        canvas.DrawImage(items, bar.Left, bar.Top, Sampling);

        // The selector looks through the bar, and shows the tabs in their selected colour.
        using var through = Layer(source.Width, source.Height, layer =>
        {
            layer.DrawImage(source, 0, 0, Sampling);
            layer.DrawImage(glass, 0, 0, Sampling);
        });
        painter.DrawSelector(canvas, bar, pose, formation, transit, travel, body.TapFormed, options, through, hold: body.Hold);
        painter.DrawSelectorInk(canvas, bar, pose, ink, formation, transit, travel, body.TapFormed, options, body.Hold);
    }

    // The tabs' icons and labels in one colour, the size of the bar.
    private SKImage Items(SKColor colour) => Layer((int)MathF.Ceiling(bar.Width), (int)MathF.Ceiling(bar.Height), canvas =>
    {
        using var stroke = new SKPaint { Color = colour, IsAntialias = true, Style = SKPaintStyle.Stroke, StrokeWidth = 1.8f, StrokeCap = SKStrokeCap.Round, StrokeJoin = SKStrokeJoin.Round };
        using var fill = new SKPaint { Color = colour, IsAntialias = true };
        using var face = SKTypeface.FromFamilyName("Segoe UI", new SKFontStyle(SKFontStyleWeight.SemiBold, SKFontStyleWidth.Normal, SKFontStyleSlant.Upright));
        using var font = new SKFont(face, 14) { Subpixel = true };
        canvas.Scale(scale);
        for (var i = 0; i < Tabs.Length; i++)
        {
            var x = (float)slots.CentreOf(i) / scale;
            using var icon = SKPath.ParseSvgPathData(Tabs[i].Icon);
            canvas.Save(); canvas.Translate(x - 12, 12); canvas.DrawPath(icon, stroke); canvas.Restore();
            canvas.DrawText(Tabs[i].Label, x, 54, SKTextAlign.Center, font, fill);
        }
    });

    private static SKImage Layer(int width, int height, Action<SKCanvas> draw)
    {
        using var surface = SKSurface.Create(new SKImageInfo(width, height, SKColorType.Rgba8888, SKAlphaType.Premul))
            ?? throw new InvalidOperationException("Cannot allocate a layer");
        surface.Canvas.Clear(SKColors.Transparent);
        draw(surface.Canvas);
        return surface.Snapshot();
    }

    private SKRect Device(SKRect r) => SKRect.Create(r.Left * scale, r.Top * scale, r.Width * scale, r.Height * scale);

    public void Dispose()
    {
        painter.Dispose(); page?.Dispose(); card?.Dispose(); items?.Dispose(); ink?.Dispose();
    }
}

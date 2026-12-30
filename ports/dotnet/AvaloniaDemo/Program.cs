// Apache-2.0. A planet under Liquid Glass in Avalonia, rendered headlessly with Skia: the demo saves pictures, it opens no window.
//
//   dotnet run --project ports/dotnet/AvaloniaDemo                    planet-dark, planet-moving and planet-light.png in avalonia-out
//   dotnet run --project ports/dotnet/AvaloniaDemo -- --planet DIR    the same in DIR
//   dotnet run --project ports/dotnet/AvaloniaDemo -- DIR             the test page: render, check the pixels, save avalonia-glass.png
//
// For a window, show PlanetPage in an app that has the Avalonia.Desktop package; it follows the pointer by itself.
using Avalonia;
using Avalonia.Controls;
using Avalonia.Headless;
using Avalonia.Themes.Fluent;
using LiquidGlass.Avalonia;
using SkiaSharp;

internal sealed class App : Application
{
    public override void Initialize() => Styles.Add(new FluentTheme());
}

internal static class Program
{
    private static int Main(string[] args)
    {
        var test = args.Length == 1 && args[0] != "--planet";
        var directory = args.Length > 0 && args[^1] != "--planet" ? args[^1] : "avalonia-out";
        Directory.CreateDirectory(directory);
        AppBuilder.Configure<App>().UseSkia()
            .UseHeadless(new AvaloniaHeadlessPlatformOptions { UseHeadlessDrawing = false })
            .SetupWithoutStarting();
        if (test) return TestPage.Check(directory);
        RenderPlanet(directory);
        return 0;
    }

    private static void RenderPlanet(string directory)
    {
        var time = 0d;
        var page = new PlanetPage(() => time);
        var window = new Window { Width = PlanetGlass.Width, Height = PlanetGlass.Height, Content = page };
        window.Show();
        window.UpdateLayout();
        page.Start();
        void Picture(string name) { using var shot = Save(window, Path.Combine(directory, name)); }
        void Pass(double seconds) { for (var end = time + seconds; time < end;) { time += 1 / 120d; page.Advance(); } }

        Picture("planet-dark.png");
        // A tap on the last tab: the selector on its way there, then at rest on the light page with clearer glass.
        var saved = new Point(PlanetGlass.Bar.Right - 70, PlanetGlass.Bar.MidY);
        page.Press(saved); Pass(.05); page.Release(saved); Pass(.09);
        Picture("planet-moving.png");
        Pass(2);
        page.Clarity = .5; page.Dark = false;
        Picture("planet-light.png");
        Console.WriteLine($"Saved planet-dark.png, planet-moving.png and planet-light.png in {directory}");
    }

    /// <summary>Saves what the window shows as a PNG and returns its pixels.</summary>
    public static SKBitmap Save(Window window, string file)
    {
        var frame = window.CaptureRenderedFrame() ?? throw new InvalidOperationException("No frame rendered");
        var shot = new SKBitmap(new SKImageInfo(frame.PixelSize.Width, frame.PixelSize.Height, VisualBackdrop.ColorTypeOf(frame.Format), SKAlphaType.Premul));
        using (var locked = frame.Lock())
        {
            var rows = shot.RowBytes;
            for (var y = 0; y < shot.Height; y++)
                unsafe { Buffer.MemoryCopy((byte*)locked.Address + (long)y * locked.RowBytes, (byte*)shot.GetPixels() + (long)y * rows, rows, Math.Min(rows, locked.RowBytes)); }
        }
        using var png = SKImage.FromBitmap(shot).Encode(SKEncodedImageFormat.Png, 100);
        using var output = File.Create(file);
        png.SaveTo(output);
        return shot;
    }
}

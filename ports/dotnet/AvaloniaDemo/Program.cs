// Apache-2.0. A planet under Liquid Glass in Avalonia, in a window on Windows, macOS and Linux, or rendered headlessly into pictures.
//
//   dotnet run --project ports/dotnet/AvaloniaDemo                    the window
//   dotnet run --project ports/dotnet/AvaloniaDemo -- --planet DIR    planet-dark, planet-moving and planet-light.png in DIR, without a window
//   dotnet run --project ports/dotnet/AvaloniaDemo -- DIR             the test page: render, check the pixels, save avalonia-glass.png
using Avalonia;
using Avalonia.Controls;
using Avalonia.Controls.ApplicationLifetimes;
using Avalonia.Headless;
using Avalonia.Themes.Fluent;
using LiquidGlass.Avalonia;
using SkiaSharp;

internal sealed class App : Application
{
    public override void Initialize() => Styles.Add(new FluentTheme());

    public override void OnFrameworkInitializationCompleted()
    {
        if (ApplicationLifetime is IClassicDesktopStyleApplicationLifetime desktop)
        {
            var clock = System.Diagnostics.Stopwatch.StartNew();
            desktop.MainWindow = new Window
            {
                Title = "Liquid Glass in Avalonia", SizeToContent = SizeToContent.WidthAndHeight, CanResize = false,
                Content = new PlanetPage(() => clock.Elapsed.TotalSeconds),
            };
        }
        base.OnFrameworkInitializationCompleted();
    }
}

internal static class Program
{
    [STAThread]
    private static int Main(string[] args)
    {
        if (args.Length == 0) return AppBuilder.Configure<App>().UsePlatformDetect().StartWithClassicDesktopLifetime(args);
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
        var page = new PlanetPage(() => time, runs: false);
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

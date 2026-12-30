// Apache-2.0. A planet under Liquid Glass in a WPF window.
//
//   dotnet run --project ports/dotnet/WpfDemo                    the planet: tap or drag the bar, move the clarity slider
//   dotnet run --project ports/dotnet/WpfDemo -- --test          the test page, with a lens to drag
//   dotnet run --project ports/dotnet/WpfDemo -- --capture DIR   the test page offscreen: render, check, save a PNG, exit
using System.Windows;
using System.Windows.Media;

internal static class Program
{
    [STAThread]
    private static int Main(string[] args)
    {
        var app = new Application { ShutdownMode = ShutdownMode.OnMainWindowClose };
        if (args.Length == 2 && args[0] == "--capture") return new GlassPage().CaptureOffscreen(args[1]);
        if (args.Length == 0) return app.Run(new PlanetWindow());
        var test = new GlassPage();
        var window = new Window { Title = "LiquidGlass - WPF test page", Content = test.Root, Width = 820, Height = 560, Background = Brushes.Black };
        window.Loaded += (_, _) => test.Refresh(VisualTreeHelper.GetDpi(window).DpiScaleX);
        return app.Run(window);
    }
}

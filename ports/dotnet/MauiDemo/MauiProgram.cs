// Apache-2.0. A planet under Liquid Glass in .NET MAUI (PlanetPage.cs). --rows on Windows, or the extra page=rows on Android, shows
// the test page instead (RowsPage.cs).
using LiquidGlass.Maui;

namespace MauiDemo;

public static class MauiProgram
{
    public static MauiApp CreateMauiApp() =>
        MauiApp.CreateBuilder().UseMauiApp<App>().UseLiquidGlass().Build();
}

public sealed class App : Application
{
    /// <summary>Whether the next window shows the test page.</summary>
    internal static bool ShowRows { get; set; } = Environment.GetCommandLineArgs().Contains("--rows");

    protected override Window CreateWindow(IActivationState? activationState)
    {
        ContentPage page = ShowRows ? new RowsPage() : new PlanetPage();
        return new Window(page);
    }
}

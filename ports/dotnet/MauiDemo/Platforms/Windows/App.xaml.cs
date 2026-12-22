// Apache-2.0. The WinUI entry point of the MAUI demo.
namespace MauiDemo.WinUI;

public partial class App : MauiWinUIApplication
{
    public App() => InitializeComponent();

    protected override MauiApp CreateMauiApp() => MauiDemo.MauiProgram.CreateMauiApp();
}

// Apache-2.0.
using Android.App;
using Android.Content.PM;

namespace MauiDemo;

[Activity(Theme = "@style/Maui.SplashTheme", MainLauncher = true, Exported = true,
    ConfigurationChanges = ConfigChanges.ScreenSize | ConfigChanges.Orientation | ConfigChanges.UiMode |
                           ConfigChanges.ScreenLayout | ConfigChanges.SmallestScreenSize | ConfigChanges.Density)]
public class MainActivity : MauiAppCompatActivity
{
    protected override void OnCreate(Android.OS.Bundle? savedInstanceState)
    {
        App.ShowRows = Intent?.GetStringExtra("page") == "rows";
        base.OnCreate(savedInstanceState);
    }
}

[Application]
public class MainApplication(IntPtr handle, Android.Runtime.JniHandleOwnership ownership) : MauiApplication(handle, ownership)
{
    protected override MauiApp CreateMauiApp() => MauiProgram.CreateMauiApp();
}

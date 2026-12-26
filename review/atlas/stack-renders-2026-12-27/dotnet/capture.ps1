# Apache-2.0. Starts the scene, saves its window's client area with PrintWindow, closes it.
#   powershell -File capture.ps1 PlanetScene.exe earth-dark-1400.png render.png [--bare]
param([string]$Exe, [string]$Planet, [string]$Out, [string]$Extra = '')
Add-Type -AssemblyName System.Drawing
Add-Type @'
using System; using System.Runtime.InteropServices;
public static class Native {
  public struct Rect { public int L, T, R, B; }
  [DllImport("user32.dll")] public static extern bool SetProcessDpiAwarenessContext(IntPtr value);
  [DllImport("user32.dll")] public static extern bool GetClientRect(IntPtr window, out Rect rect);
  [DllImport("user32.dll")] public static extern bool PrintWindow(IntPtr window, IntPtr dc, uint flags);
  [DllImport("user32.dll")] public static extern uint GetDpiForWindow(IntPtr window);
}
'@
[void][Native]::SetProcessDpiAwarenessContext([IntPtr](-4))
$app = Start-Process $Exe -ArgumentList (@("`"$Planet`"") + @($Extra | Where-Object { $_ })) -PassThru
try {
  for ($i = 0; $i -lt 60 -and $app.MainWindowHandle -eq 0; $i++) { Start-Sleep -Milliseconds 250; $app.Refresh() }
  Start-Sleep -Seconds 3
  $rect = New-Object Native+Rect
  [void][Native]::GetClientRect($app.MainWindowHandle, [ref]$rect)
  $bitmap = New-Object System.Drawing.Bitmap $rect.R, $rect.B
  $graphics = [System.Drawing.Graphics]::FromImage($bitmap)
  $dc = $graphics.GetHdc()
  $ok = [Native]::PrintWindow($app.MainWindowHandle, $dc, 3)   # client area only, full content
  $graphics.ReleaseHdc($dc); $graphics.Dispose()
  $bitmap.Save($Out, [System.Drawing.Imaging.ImageFormat]::Png)
  "$ok $($rect.R)x$($rect.B) at $([Native]::GetDpiForWindow($app.MainWindowHandle)) dpi"
} finally { if (-not $app.HasExited) { Stop-Process -Id $app.Id } }

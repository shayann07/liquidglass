// Apache-2.0. Earth under Liquid Glass in Windows Forms. One SKControl draws the page, the glass over it and the card's text; the
// slider and the check box are ordinary controls. The glass itself is in ../Planets/PlanetGlass.cs.
using System.Diagnostics;
using SkiaSharp;
using SkiaSharp.Views.Desktop;

internal sealed class PlanetForm : Form
{
    private readonly SKControl view = new() { Dock = DockStyle.Fill };
    private readonly Label clarityLabel = new() { AutoSize = true };
    private readonly TrackBar clarity = new() { Minimum = -10, Maximum = 10, TickStyle = TickStyle.None, AutoSize = false, AccessibleName = "Clarity" };
    private readonly CheckBox dark = new() { Text = "Dark", Checked = true, AutoSize = true };
    private readonly System.Windows.Forms.Timer frames = new() { Interval = 16 };
    private readonly float scale;
    private readonly PlanetGlass glass;
    private SKImage? page;   // the glass owns it
    private int tab;
    private bool pressed;

    public PlanetForm()
    {
        scale = DeviceDpi / 96f;
        glass = new PlanetGlass(scale, index => tab = index, motion: SystemInformation.UIEffectsEnabled);
        Text = "LiquidGlass for Windows Forms"; AutoScaleMode = AutoScaleMode.None;
        FormBorderStyle = FormBorderStyle.FixedSingle; MaximizeBox = false; StartPosition = FormStartPosition.CenterScreen;
        ClientSize = new Size(Px(PlanetGlass.Width), Px(PlanetGlass.Height));
        clarityLabel.Location = new Point(Px(46), Px(206));
        clarity.Bounds = new Rectangle(Px(38), Px(230), Px(236), Px(32));
        dark.Location = new Point(Px(49), Px(272));
        view.Controls.AddRange([clarityLabel, clarity, dark]);
        Controls.Add(view);

        view.PaintSurface += (_, e) => Draw(e.Surface.Canvas);
        dark.CheckedChanged += (_, _) => ShowPage();
        clarity.ValueChanged += (_, _) => ShowClarity();
        frames.Tick += (_, _) => { if (!glass.Frame(Now)) frames.Stop(); view.Invalidate(); };

        // The bar follows the pointer; frames run only while something moves.
        view.MouseDown += (_, e) =>
        {
            if (e.Button != MouseButtons.Left || !glass.Press(e.X / scale, e.Y / scale, Now)) return;
            pressed = true; frames.Start();
        };
        view.MouseMove += (_, e) => { if (pressed) glass.Drag(e.X / scale, e.Y / scale, Now); };
        view.MouseUp += (_, e) =>
        {
            if (!pressed || e.Button != MouseButtons.Left) return;
            pressed = false; glass.Release(e.X / scale, e.Y / scale, Now);
        };
        view.MouseCaptureChanged += (_, _) => { if (pressed && !view.Capture) { pressed = false; glass.Cancel(Now); } };
        ShowPage(); ShowClarity();
    }

    private static double Now => Stopwatch.GetTimestamp() / (double)Stopwatch.Frequency;
    private int Px(float units) => (int)MathF.Round(units * scale);

    private void ShowClarity()
    {
        clarityLabel.Text = $"Clarity {clarity.Value / 10.0:0.0}";
        glass.SetClarity(clarity.Value / 10f);
        view.Invalidate();
    }

    // Draws the page for the theme and hands it to the glass.
    private void ShowPage()
    {
        var colours = PlanetColours.Of(dark.Checked);
        clarityLabel.BackColor = clarity.BackColor = dark.BackColor = Convert(colours.Ground);
        clarityLabel.ForeColor = dark.ForeColor = Convert(colours.Ink);

        using var surface = SKSurface.Create(new SKImageInfo(Px(PlanetGlass.Width), Px(PlanetGlass.Height), SKColorType.Rgba8888, SKAlphaType.Opaque));
        var canvas = surface.Canvas;
        canvas.Clear(colours.Ground);
        canvas.Scale(scale);
        canvas.Save();
        canvas.RotateDegrees(PlanetGlass.PlanetTurn, PlanetGlass.Planet.MidX, PlanetGlass.Planet.MidY);
        using (var file = PlanetGlass.PictureFile(dark.Checked))
        using (var planet = SKImage.FromEncodedData(file))
            canvas.DrawImage(planet, PlanetGlass.Planet, new SKSamplingOptions(SKCubicResampler.Mitchell));
        canvas.Restore();
        Write(canvas, "Earth", 42, 112, 84, SKFontStyle.Bold, colours.Ink);
        Write(canvas, "Third from the Sun", 48, 161, 21, SKFontStyle.Normal, colours.Quiet);
        page = surface.Snapshot();
        glass.SetPage(page, dark.Checked);
        view.Invalidate();
    }

    private void Draw(SKCanvas canvas)
    {
        if (page is null) return;
        canvas.DrawImage(page, 0, 0, new SKSamplingOptions(SKFilterMode.Nearest));
        glass.Draw(canvas);
        var (_, _, title, line) = PlanetGlass.Tabs[tab];
        var ink = PlanetColours.Of(dark.Checked).OnGlass;
        canvas.Save();
        canvas.Scale(scale);
        Write(canvas, title, PlanetGlass.Card.Left + 28, PlanetGlass.Card.Top + 54, 28, SKFontStyle.Bold, ink);
        Write(canvas, line, PlanetGlass.Card.Left + 28, PlanetGlass.Card.Top + 85, 18, SKFontStyle.Normal, ink);
        canvas.Restore();
    }

    private static Color Convert(SKColor c) => Color.FromArgb(c.Red, c.Green, c.Blue);

    private static void Write(SKCanvas canvas, string text, float x, float baseline, float size, SKFontStyle style, SKColor colour)
    {
        using var paint = new SKPaint { Color = colour, IsAntialias = true };
        using var face = SKTypeface.FromFamilyName("Segoe UI", style);
        using var font = new SKFont(face, size) { Subpixel = true };
        canvas.DrawText(text, x, baseline, SKTextAlign.Left, font, paint);
    }

    protected override void Dispose(bool disposing)
    {
        if (disposing) { frames.Dispose(); glass.Dispose(); }
        base.Dispose(disposing);
    }
}

// Apache-2.0. Native Skia host adapter; material mathematics remain in production SkSL.
using SkiaSharp;

namespace LiquidGlass.Skia;

/// <summary>A lens's options. By default (<c>Lighting</c> true) a lens has the Compose clear-lens preset (<c>GlassStyle.clearLens</c>,
/// what <c>Glass.Lens</c> draws): a rim highlight, a thin white tint and a contact shadow, so a free-standing lens reads as glass over
/// flat or low-detail content. It is authored in Compose, not an iOS measurement. <c>Lighting</c> false is the bare magnification
/// map (the lens before 2.0.0). <c>Shadow</c> false skips the contact shadow;
/// <c>Density</c> is px per dp (the preset's dp terms scale); <c>LightX</c>/<c>LightY</c> point toward the light (y up is negative).</summary>
public sealed record GlassLensOptions(bool Lighting = true, bool Shadow = true, float Density = 1,
    float LightX = 0f, float LightY = -1f);

/// <summary>A surface's options. <c>LightX</c>/<c>LightY</c> point toward the light (y up is negative):
/// the default is Compose's <c>GlassLight.Default</c>, as <c>Glass.Regular</c> binds it: straight overhead (0, -1), as
/// every measured resting iOS 27 rim is lit. <c>Clarity</c> is how clear the glass is: 0 regular (the default), 1 clear, any step
/// between, down to -1, the tinted end. Clamped; NaN and null are 0. Give it by name.</summary>
public sealed record GlassSurfaceOptions(bool Dark = false, float? Clarity = null, float Density = 1,
    float Materialize = 1, float ReducedTransparency = 0, float IncreasedContrast = 0,
    float LightX = 0f, float LightY = -1f)
{
    /// <summary>Version 1's order, whose second value was the tint amount, 0 to 100. A call that gives it by position stops here instead of
    /// drawing other glass.</summary>
    [Obsolete("The second value was TintAmount, which is gone. Write Clarity: 1 - tintAmount / 50f instead (50 is Clarity: 0).", error: true)]
    public GlassSurfaceOptions(bool Dark, float TintAmount, float Density = 1, float Materialize = 1, float ReducedTransparency = 0,
        float IncreasedContrast = 0, float LightX = 0f, float LightY = -1f)
        : this(Dark, Clarity: 1 - TintAmount / 50, Density, Materialize, ReducedTransparency, IncreasedContrast, LightX, LightY) { }

    /// <summary>A clarity on the scale the material is measured on: 0 to 100, 50 (1 - clarity).</summary>
    internal static float TintOf(float? clarity)
    {
        var c = clarity ?? 0;
        return 50 * (1 - (float.IsNaN(c) ? 0 : Math.Clamp(c, -1, 1)));
    }
}

/// <summary>Draw multiple glass surfaces over one borrowed opaque sRGB image on an SKCanvas.
/// Coordinates are device pixels. The host owns input, layout, semantics and frame scheduling.</summary>
public sealed class GlassPainter : IDisposable
{
    private readonly GlassEffectPass material = new("material");
    private GlassEffectPass? contentPass;
    private readonly SKPaint paint = new();
    private SKImage? source;
    private SKImage? ownedSource;
    // Tone images of the current source by wide-kernel sigma, most recent last. Surfaces at different Tint Amounts use
    // different sigmas (15.5 dp at the default, 10 dp at 0 and 100), so one slot would rebuild on every alternation.
    private const int WideCacheSize = 4;
    private readonly List<(float Sigma, SKImage Image)> wideImages = new();
    private bool disposed;
    private static readonly SKSamplingOptions Sampling = new(SKFilterMode.Linear, SKMipmapMode.None);
    private static readonly (float X, float Y)[] DarkOpacity = [(0, .416f), (29, .439f), (50, .451f), (62, .510f), (86, .655f), (100, .737f)];
    private static readonly (float X, float Y)[] LightOpacity = [(0, .435f), (31, .514f), (50, .565f), (62, .600f), (100, .733f)];
    private static readonly SKRuntimeEffect BackdropEffect = SKRuntimeEffect.CreateShader("""
        uniform shader sharp;
        uniform shader wide;
        uniform float2 origin;
        uniform float strip;
        uniform float threshold;
        half4 main(float2 p) {
          if (p.y >= threshold) return wide.eval(float2(p.x,p.y-strip)*4.0+origin);
          return sharp.eval(p+origin);
        }
        """, out _) ?? throw new InvalidOperationException("Cannot compile backdrop adapter");

    public void SetSource(SKImage image)
    {
        Alive(); ArgumentNullException.ThrowIfNull(image);
        if (image.Handle == IntPtr.Zero || image.Width <= 0 || image.Height <= 0 || image.AlphaType != SKAlphaType.Opaque)
            throw new ArgumentException("Supply a live opaque sRGB backdrop image", nameof(image));
        source = image;
        if (!ReferenceEquals(ownedSource, image)) { ownedSource?.Dispose(); ownedSource = null; }
        ClearWideImages();
    }

    /// <summary>Record host-owned page drawing once for all glass. Exclude glass overlays.
    /// The painter owns this snapshot; a failed callback leaves the previous source intact.</summary>
    public void RecordBackdrop(int width, int height, Action<SKCanvas> drawPage, SKColor background)
    {
        Alive(); ArgumentNullException.ThrowIfNull(drawPage);
        if (width <= 0) throw new ArgumentOutOfRangeException(nameof(width));
        if (height <= 0) throw new ArgumentOutOfRangeException(nameof(height));
        if (background.Alpha != 255) throw new ArgumentException("An opaque background is required", nameof(background));
        using var surface = SKSurface.Create(new SKImageInfo(width, height, SKColorType.Rgba8888, SKAlphaType.Opaque))
            ?? throw new InvalidOperationException("Cannot allocate backdrop");
        surface.Canvas.Clear(background);
        drawPage(surface.Canvas);
        surface.Canvas.Flush();
        var next = surface.Snapshot();
        try { SetSource(next); ownedSource = next; }
        catch { next.Dispose(); throw; }
    }

    /// <summary>Draw a clear magnifier with the default <see cref="GlassLensOptions"/>: the Compose clear-lens preset. Pass
    /// <c>new GlassLensOptions(Lighting: false)</c> for the bare magnification map.</summary>
    public void DrawLens(SKCanvas canvas, SKRect bounds, float magnification = 1.25f) =>
        DrawLens(canvas, bounds, new GlassLensOptions(), magnification);

    /// <summary>Draw a clear magnifier with <see cref="GlassLensOptions"/>: with <c>Lighting</c> (the default) it is the Compose clear-lens
    /// preset (rim, thin tint, contact shadow); without it, the bare magnification map.</summary>
    public void DrawLens(SKCanvas canvas, SKRect bounds, GlassLensOptions options, float magnification = 1.25f)
    {
        Ready(canvas, bounds); ArgumentNullException.ThrowIfNull(options);
        if (!float.IsFinite(magnification) || magnification < 1 || magnification > 2.5)
            throw new ArgumentOutOfRangeException(nameof(magnification));
        if (!float.IsFinite(options.Density) || options.Density <= 0 || !float.IsFinite(options.LightX) || !float.IsFinite(options.LightY))
            throw new ArgumentOutOfRangeException(nameof(options));
        var values = options.Lighting
            ? ClearLensUniforms(material, bounds.Width, bounds.Height, 2, magnification, options.Density, options.LightX, options.LightY)
            : ClearUniforms(material, bounds.Width, bounds.Height, 2, magnification);
        if (options.Lighting && options.Shadow)
        {
            // GlassStyle.contactShadow on a lens: glassShadow's alpha (0.14) times the style's 0.15, blur and offset sized from the
            // element, cast by the lens body and kept off the lens itself.
            var size = Math.Clamp((Math.Min(bounds.Width, bounds.Height) / options.Density - 56) / 264, 0, 1);
            var radius = Math.Min(bounds.Width, bounds.Height) / 2;
            DrawShadow(canvas, new Shadow(bounds, radius, 0, 1, 18 * (.6f + .6f * size) * options.Density, 4 * (.5f + .9f * size) * options.Density, bounds),
                .14f * ClearLens.ContactShadow, true, radius);
        }
        var origin = new SKPoint(bounds.Left - 2, bounds.Top - 2);
        using var shader = source!.ToShader(SKShaderTileMode.Clamp, SKShaderTileMode.Clamp, Sampling,
            SKMatrix.CreateTranslation(-origin.X, -origin.Y));
        Draw(canvas, values, shader, origin);
    }

    public void DrawSurface(SKCanvas canvas, SKRect bounds, float radius = 20, GlassSurfaceOptions? options = null,
        GlassFeedback? feedback = null)
        => DrawSurface(canvas, bounds, [radius, radius, radius, radius], options, feedback);

    public void DrawSurface(SKCanvas canvas, SKRect bounds, IReadOnlyList<float> radii, GlassSurfaceOptions? options = null,
        GlassFeedback? feedback = null)
    {
        Ready(canvas, bounds); ArgumentNullException.ThrowIfNull(radii);
        options ??= new();
        if (radii.Count != 4 || radii.Any(r => !float.IsFinite(r) || r < 0)) throw new ArgumentException("Four nonnegative radii required", nameof(radii));
        var v = SurfaceUniforms(bounds, radii, options);
        var origin = new SKPoint(bounds.Left - 2, bounds.Top - 2);
        using var shader = Backdrop(origin, v["uWideKernel"][0], out var strip);
        Set(v, "uWideStrip", v["uWideKernel"][0] >= 1 ? strip : 0);
        Draw(canvas, v, shader, origin, bounds, feedback, options.Density);
    }

    private Dictionary<string, float[]> SurfaceUniforms(SKRect bounds, IReadOnlyList<float> radii, GlassSurfaceOptions o)
    {
        if (!float.IsFinite(o.Density) || o.Density <= 0 ||
            new[] { o.Materialize, o.ReducedTransparency, o.IncreasedContrast }.Any(v => !float.IsFinite(v) || v is < 0 or > 1) ||
            !float.IsFinite(o.LightX) || !float.IsFinite(o.LightY))
            throw new ArgumentOutOfRangeException(nameof(o));
        var v = ClearUniforms(material, bounds.Width, bounds.Height, 2, 1);
        var r = radii.Select(x => Math.Min(x, Math.Min(bounds.Width, bounds.Height) / 2)).ToArray();
        var tintAmount = GlassSurfaceOptions.TintOf(o.Clarity);
        var t = tintAmount / 100;
        var tint = o.Dark ? 0 : 241f / 255;
        Set(v, "uRadii", r); Set(v, "uRefractBand", .6f * r.Max()); Set(v, "uRefractDepth", 14 * o.Density);
        Set(v, "uProfile", 1); Set(v, "uFormation", 0); Set(v, "uHeldLens", 0); Set(v, "uHeldMagnification", 0);
        Set(v, "uHeldGlow", 1); Set(v, "uAberration", .07f);
        Set(v, "uWideKernel", 10 * o.Density); Set(v, "uFineShare", .95f * MathF.Pow(1 - t, 1.5f));
        Set(v, "uTint", tint, tint, tint, MathF.Round(Interpolate(o.Dark ? DarkOpacity : LightOpacity, tintAmount) * 255) / 255);
        Set(v, "uLift", o.Dark ? 35f / 255 : 0); Set(v, "uBevel", 1.33f * o.Density); Set(v, "uBevelPeak", .25f);
        Set(v, "uSpecular", .25f); Set(v, "uSpecularPow", 6); Set(v, "uEdgeLight", 0); Set(v, "uLegibility", .6f);
        Set(v, "uLight", o.LightX, o.LightY);
        Set(v, "uScale", Math.Clamp((Math.Min(bounds.Width, bounds.Height) / o.Density - 56) / 264, 0, 1));
        Set(v, "uMaterialize", o.Materialize); Set(v, "uFrost", o.ReducedTransparency); Set(v, "uContrast", o.IncreasedContrast);
        TowardLab(v, o);
        Set(v, "uContrastSolid", ContrastSolid(v["uTint"], v["uLift"][0], o.Dark, o.IncreasedContrast));
        return v;
    }

    // GlassContrast.kt: uContrastSolid, what glass turns into under Increase Contrast. All numbers are authored there. Strongly tinted
    // glass keeps its tint, moved toward black or white only as far as content on it needs; other glass goes near-black when `dark`,
    // near-white when not. A selector is looked through and lies on a bar that is already solid: it leaves the uniform at zero.
    internal static float[] ContrastSolid(float[] tint, float lift, bool dark, float amount)
    {
        var a = Math.Clamp(amount, 0, 1);
        if (a == 0) return new float[4];
        var cover = .95f * a * (2 - a);
        float[] rgb = [tint[0], tint[1], tint[2]];
        var hue = rgb.Max() - rgb.Min() >= .1f;
        if (tint[3] >= (hue ? .35f : .6f)) return [.. ReadableTint(rgb, tint[3], lift, cover), cover];
        float ground = dark ? .02f : .97f, wash = hue ? tint[3] : 0;
        return [.. rgb.Select(x => ground + (x - ground) * wash), cover];
    }

    private static float[] ReadableTint(float[] rgb, float alpha, float lift, float cover)
    {
        static double Luminance(IEnumerable<float> c)
        {
            var l = c.Select(x => SrgbToLinear(Q8(x))).ToArray();
            return .2126 * l[0] + .7152 * l[1] + .0722 * l[2];
        }
        var white = 1.05 / (Luminance(rgb) + .05) >= 3;
        float toward = white ? 0 : 1, page = white ? 1 : 0, strength = Math.Min(alpha, .95f);
        var stray = white ? .15f + Math.Max(lift, 0) : -.15f;
        float Mixed(float v, float k) => Math.Clamp(v + (toward - v) * k, .02f, .97f);
        bool Readable(float k)
        {
            var l = Luminance(rgb.Select(v => Mixed(v, k) * cover + Math.Clamp(page + (v - page) * strength + stray, 0, 1) * (1 - cover))) + .05;
            return (white ? 1.05 / l : l / .05) >= 4.6;
        }
        float k = 0;
        if (!Readable(0))
        {
            float low = 0; k = 1;
            for (var i = 0; i < 8; i++) { var m = (low + k) / 2; if (Readable(m)) k = m; else low = m; }
        }
        return rgb.Select(v => Mixed(v, k)).ToArray();
    }

    // GlassMaterial.chromaOf: g0 (R, G, B), g1 (R, G, B) and the weight from GlassStyle.detailLift. The sign picks the
    // appearance and |c| / |labDetailLift| is the weight; zero lift is seven zeros (the per-channel tone alone).
    internal static float[] ChromaOf(float detailLift)
    {
        var dark = detailLift < 0;
        var weight = Math.Clamp(MathF.Abs(detailLift) / .22f, 0, 1);
        if (weight <= 0) return new float[7];
        return dark ? [1.317f, 1.256f, 1.314f, -.427f, -.351f, -.429f, weight] : [.988f, .952f, .979f, -.076f, .028f, -.045f, weight];
    }

    // GlassStyle.towardLab: the lab material at a Tint Amount. Measured at Tint 50 in the Safari lab (#199, #200) and at
    // Tint 0 and 100 on the Photos chrome (#208); piecewise-linear between those three nodes (authored). The detail
    // reach is the lab's at every tint, which selects the four-tap detail kernel (uDetailCross: 0 < blurRadius <= 1/3
    // dp, decided in dp).
    private const float LabWideKernel = 15.5f, LabDetailReach = 1f / 3;

    // GlassMaterial.measuredNodes + interpolate: linear between the values at Tint 0, 50 and 100.
    private static float Nodes3(float atZero, float atDefault, float atHundred, float amount)
    {
        var t = Math.Clamp(amount, 0, 100);
        return t <= 50 ? atZero + (atDefault - atZero) * (t / 50) : atDefault + (atHundred - atDefault) * ((t - 50) / 50);
    }

    private static void TowardLab(Dictionary<string, float[]> v, GlassSurfaceOptions o)
    {
        // Everything the lab material sets is replaced outright, not blended with the earlier fit (#208).
        Set(v, "uBlur", LabDetailReach * o.Density); Set(v, "uDetailCross", 1);
        Set(v, "uLift", o.Dark ? 31.72f / 255 : 5.5f / 255);
        Set(v, "uWideKernel", LabWideKernel * o.Density);
        Set(v, "uLegibility", 0); Set(v, "uSoftDetail", 1);
        SetInterior(v, o.Dark, GlassSurfaceOptions.TintOf(o.Clarity));
    }

    /// <summary>The numbers of a control's material (a button, a bar) that move with the Tint Amount. The lift, the kernels and the rim are
    /// the same at all.</summary>
    internal static void SetInterior(Dictionary<string, float[]> v, bool dark, float t)
    {
        var grey = dark ? 0f : 1f;
        // Measured at Tint 0 and 100: detail share 0.663 / 0 (light 0.664 / 0), |c| 0.336 / 0 (0.334), dark bow 101.6 / 49.8
        // over 255, opacity dark 0.401 / 0.703 and light 0.382 / 0.682; the Tint 50 values are the lab's.
        var opacity = dark ? Nodes3(.401f, .3985f, .703f, t) : Nodes3(.382f, .498f, .682f, t);
        var share = Nodes3(dark ? .663f : .664f, dark ? .277f : .273f, 0, t);
        var lift = Nodes3(dark ? .336f : .334f, .22f, 0, t);
        Set(v, "uTint", new[] { grey, grey, grey, Q8(opacity) });
        Set(v, "uFineShare", share);
        Set(v, "uDetailLift", dark ? -lift : lift);
        Set(v, "uToneCurve", dark ? Nodes3(101.6f / 255, 101.01f / 255, 49.8f / 255, t) : 0f);
        // The colour transfer (#201), always written, zeros included.
        var chroma = ChromaOf(v["uDetailLift"][0]);
        Set(v, "uChromaGain", chroma[0], chroma[1], chroma[2]); Set(v, "uChromaSlope", chroma[3], chroma[4], chroma[5]);
        Set(v, "uChromaWeight", chroma[6]);
    }

    // Compose's Color lerp runs in Oklab and stores 8 bits per channel again; the Oklab intermediate keeps alpha in
    // 10 bits, truncated, which is the step the golden values show.
    private static float Q8(float x) => MathF.Floor(Math.Clamp(x, 0, 1) * 255 + .5f) / 255;
    private static double SrgbToLinear(double c) => c <= .04045 ? c / 12.92 : Math.Pow((c + .055) / 1.055, 2.4);
    private static double LinearToSrgb(double c) => c <= .0031308 ? c * 12.92 : 1.055 * Math.Pow(c, 1 / 2.4) - .055;

    private static double[] ToOklab(float[] c)
    {
        double r = SrgbToLinear(c[0]), g = SrgbToLinear(c[1]), b = SrgbToLinear(c[2]);
        double l = Math.Cbrt(.4122214708 * r + .5363325363 * g + .0514459929 * b);
        double m = Math.Cbrt(.2119034982 * r + .6806995451 * g + .1073969566 * b);
        double s = Math.Cbrt(.0883024619 * r + .2817188376 * g + .6299787005 * b);
        return [.2104542553 * l + .793617785 * m - .0040720468 * s, 1.9779984951 * l - 2.428592205 * m + .4505937099 * s,
            .0259040371 * l + .7827717662 * m - .808675766 * s];
    }

    private static float[] LerpColor(float[] a, float[] b, float w)
    {
        double[] p = ToOklab(a), q = ToOklab(b);
        double L = p[0] + (q[0] - p[0]) * w, A = p[1] + (q[1] - p[1]) * w, B = p[2] + (q[2] - p[2]) * w;
        double l = Math.Pow(L + .3963377774 * A + .2158037573 * B, 3), m = Math.Pow(L - .1055613458 * A - .0638541728 * B, 3);
        double s = Math.Pow(L - .0894841775 * A - 1.291485548 * B, 3);
        float Ch(double linear) => Q8((float)LinearToSrgb(Math.Clamp(linear, 0, 1)));
        var alpha = MathF.Floor(Math.Clamp(a[3] + (b[3] - a[3]) * w, 0, 1) * 1023) / 1023;
        return [Ch(4.0767416621 * l - 3.3077115913 * m + .2309699292 * s), Ch(-1.2684380046 * l + 2.6097574011 * m - .3413193965 * s),
            Ch(-.0041960863 * l - .7034186147 * m + 1.707614701 * s), Q8(alpha)];
    }

    /// <summary>Draw a Calm navigation bar's glass in the Compose Calm bar material
    /// (GlassTabBarStyle.Calm; its held lift follows the selector's <paramref name="formation"/>, or for
    /// any touch <paramref name="touch"/>, <see cref="CalmNavigation.Touch"/>).
    /// Device px; <c>options.Density</c> is px per dp, <c>options.Clarity</c> is how clear the bar's glass is. <paramref name="fuse"/> (<see cref="AccessoryFuse.Compute"/>,
    /// device px) draws the neck to a free button beside the bar. <paramref name="rimPulse"/>
    /// (<see cref="CalmNavigation.RimPulse"/>, #111) pulses the bar's rim highlight after a tap that commits to another tab.</summary>
    public void DrawCalmBar(SKCanvas canvas, SKRect bar, float formation = 0, GlassSurfaceOptions? options = null, float touch = 0,
        float[]? fuse = null, float rimPulse = 0)
    {
        Ready(canvas, bar);
        options ??= new(Dark: true);
        if (!float.IsFinite(formation) || !float.IsFinite(options.Density) || options.Density <= 0)
            throw new ArgumentOutOfRangeException(nameof(formation));
        if (fuse is not null && (fuse.Length != 6 || !fuse.All(float.IsFinite)))
            throw new ArgumentOutOfRangeException(nameof(fuse), "Six finite numbers required (AccessoryFuse.Compute)");
        // The fused outline reaches past the bar to the button: draw over it, and the neck's bow (a quarter
        // of the smoothing) beyond, as Compose's recordPad does.
        var fusing = fuse is not null && fuse[5] > 0;
        var pad = fusing
            ? MathF.Ceiling(Math.Max(2, Math.Max(Math.Abs(fuse![0]) + fuse[2] - bar.Width / 2, Math.Abs(fuse[1]) + fuse[3] - bar.Height / 2)) + fuse[5] / 4 + 2)
            : 2;
        var v = ClearUniforms(material, bar.Width, bar.Height, pad, 1);
        Apply(v, CalmSelectorMaterial.Bar(options.Dark, formation, touch, rimPulse, options.Clarity), options);
        Set(v, "uContrastSolid", ContrastSolid(v["uTint"], v["uLift"][0], options.Dark, options.IncreasedContrast));
        Set(v, "uRadii", Enumerable.Repeat(bar.Height / 2, 4).ToArray()); Set(v, "uRefractBand", .6f * bar.Height / 2);
        Set(v, "uFormation", 0); Set(v, "uScale", Math.Clamp((Math.Min(bar.Width, bar.Height) / options.Density - 56) / 264, 0, 1));
        if (fusing) { Set(v, "uFuse", fuse![0], fuse[1], fuse[2], fuse[3]); Set(v, "uFuseShape", fuse[4], fuse[5]); }
        var origin = new SKPoint(bar.Left - pad, bar.Top - pad);
        using var shader = Backdrop(origin, v["uWideKernel"][0], out var strip);
        Set(v, "uWideStrip", v["uWideKernel"][0] >= 1 ? strip : 0);
        Draw(canvas, v, shader, origin);
    }

    /// <summary>Draw a navigation selector's deformed body over the bar rect (device px). <paramref name="pose"/>
    /// comes from <see cref="CalmSelectorController.Render"/> in the same device px as <paramref name="bar"/>;
    /// <paramref name="formation"/>, <paramref name="transit"/> and <paramref name="heldTravel"/> are the
    /// controller's. The material is the Compose Calm selector's own (<see cref="CalmSelectorMaterial"/>).
    /// Like Compose, the lens looks through the bar: pass <paramref name="through"/>, an image the size of the
    /// source holding the backdrop with the bar's glass drawn over it, and a share of the raw backdrop is added
    /// on top; without it the lens sees the backdrop alone. <c>options.Clarity</c> does not change it: it is clear glass already.</summary>
    public void DrawSelector(SKCanvas canvas, SKRect bar, CalmSelectorPose pose, float formation = 0, GlassSurfaceOptions? options = null,
        float transit = 0, float heldTravel = 0, SKImage? through = null, float[]? fuse = null, bool shadow = true) =>
        DrawSelector(canvas, bar, pose, formation, transit, heldTravel, false, options, through, fuse, shadow);

    /// <summary>As the overload without it; <paramref name="formedTap"/> is <see cref="CalmSelectorController.TapFormed"/>
    /// (#70); <paramref name="hold"/> is <see cref="CalmSelectorController.Hold"/> (#103).</summary>
    public void DrawSelector(SKCanvas canvas, SKRect bar, CalmSelectorPose pose, float formation, float transit, float heldTravel,
        bool formedTap, GlassSurfaceOptions? options = null, SKImage? through = null, float[]? fuse = null, bool shadow = true, CalmHold? hold = null)
    {
        Ready(canvas, bar);
        if (!float.IsFinite(formation) || !float.IsFinite(transit) || !float.IsFinite(heldTravel))
            throw new ArgumentOutOfRangeException(nameof(formation));
        if (new[] { pose.A, pose.AInv, pose.C, pose.D }.Any(v => v is null || v.Length != 4 || v.Any(x => !float.IsFinite(x))))
            throw new ArgumentException("Pose from CalmSelectorController.Render required", nameof(pose));
        if (through is not null && (through.Width != source!.Width || through.Height != source.Height))
            throw new ArgumentException("The through image must be the size of the source", nameof(through));
        options ??= new(Dark: true);
        if (!float.IsFinite(options.Density) || options.Density <= 0) throw new ArgumentOutOfRangeException(nameof(options));
        if (fuse is not null && (fuse.Length != 6 || !fuse.All(float.IsFinite)))
            throw new ArgumentOutOfRangeException(nameof(fuse), "Six finite numbers required (AccessoryFuse.LensFuse)");
        // The body may stand proud of the bar while held and protrude past its ends in transit.
        float mx = bar.Height * .6f, my = bar.Height * .4f;
        var node = SKRect.Create(bar.Left - mx, bar.Top - my, bar.Width + 2 * mx, bar.Height + 2 * my);
        // A neck to a free button (AccessoryFuse.LensFuse) reaches past the node: draw over it, and its bow beyond.
        var fusing = fuse is not null && fuse[5] > 0;
        var pad = fusing
            ? MathF.Ceiling(Math.Max(2, Math.Max(Math.Abs(fuse![0]) + fuse[2] - node.Width / 2, Math.Abs(fuse[1]) + fuse[3] - node.Height / 2)) + fuse[5] / 4 + 2)
            : 2;
        var calm = CalmSelectorMaterial.Selector(options.Dark, formation, transit, heldTravel, formedTap, hold);
        calm = CalmSelectorMaterial.LimitPillBlur(calm, pose, bar.Height, options.Density);
        var v = ClearUniforms(material, node.Width, node.Height, pad, 1);
        Apply(v, calm, options);
        Set(v, "uFormation", calm.Formation);
        Set(v, "uBodyKind", 2); Set(v, "uPoseA", pose.A); Set(v, "uPoseAInv", pose.AInv); Set(v, "uPoseD", pose.D); Set(v, "uPoseE", LensBox(pose.E, fusing));
        Set(v, "uPoseC", pose.C[0] - bar.Width / 2, pose.C[1] - bar.Height / 2, pose.C[2], pose.C[3]);
        // GlassStyle.bodyBandScale: the lens refracts over this share of the body's own band.
        Set(v, "uRefractBand", pose.D[3] * BandScale(calm)); Set(v, "uBandBottom", BandScale(calm) > 1 ? .3f : 0f);
        Set(v, "uRadii", Enumerable.Repeat(Math.Min(node.Width, node.Height) / 2, 4).ToArray());
        var size = Math.Clamp((Math.Min(node.Width, node.Height) / options.Density - 56) / 264, 0, 1);
        Set(v, "uScale", size);
        // Light Calm's outline outside the lens (#104). What lies there is already on the canvas, the bar's items with it, so
        // it is black at that share, as Compose's endpoint compositor draws it (uContour), not the backdrop less that share.
        if (v["uOuterContour"][0] < 0) Set(v, "uOuterContour", -v["uOuterContour"][0], v["uOuterContour"][1]);
        if (fusing) { Set(v, "uFuse", fuse![0], fuse[1], fuse[2], fuse[3]); Set(v, "uFuseShape", fuse[4], fuse[5]); }
        // GlassStyle.contactShadow on the lens: cast by its body, 0.14 strong (glassShadow), on the page under it
        // and, at its inside share, in what it looks through (light Calm's held lens).
        Shadow? cast = null;
        var castAlpha = shadow ? .14f * Math.Clamp(Host(calm, "contactShadow", 0), 0, 1) : 0;
        if (castAlpha > 0)
        {
            float hx = pose.D[0] + pose.D[1] * pose.D[2], hy = pose.D[1];
            float ex = Math.Abs(pose.A[0]) * hx + Math.Abs(pose.A[1]) * hy, ey = Math.Abs(pose.A[2]) * hx + Math.Abs(pose.A[3]) * hy;
            var blur = Host(calm, "contactShadowBlur", -1); var offset = Host(calm, "contactShadowOffset", -1);
            cast = new Shadow(SKRect.Create(bar.Left + pose.C[0] - ex, bar.Top + pose.C[1] - ey, 2 * ex, 2 * ey), Math.Min(ex, ey),
                castAlpha, Math.Clamp(Host(calm, "contactShadowInside", 1), 0, 1),
                (blur >= 0 ? blur : 18 * (.6f + .6f * size)) * options.Density,
                (offset >= 0 ? offset : 4 * (.5f + .9f * size)) * options.Density, bar);
            DrawShadow(canvas, cast, castAlpha);
        }
        var origin = new SKPoint(node.Left - pad, node.Top - pad);
        var composed = through is not null || cast is not null;
        // A tone kernel would read the page farther out than the lens itself does.
        var area = composed && v["uWideKernel"][0] < 1
            ? LensArea(SKRect.Create(origin.X, origin.Y, node.Width + 2 * pad, node.Height + 2 * pad)) : new SKRectI(0, 0, source!.Width, source.Height);
        using var view = composed ? ComposeThrough(area, through, calm.RawShare, calm.RawBlur * options.Density, cast) : null;
        using var shader = Backdrop(new SKPoint(origin.X - area.Left, origin.Y - area.Top), v["uWideKernel"][0], out var strip, view);
        Set(v, "uWideStrip", v["uWideKernel"][0] >= 1 ? strip : 0);
        Draw(canvas, v, shader, origin);
    }

    /// <summary>Draw the selected ink inside the selector, as Compose's content pass does. <paramref name="ink"/>
    /// is the bar's items drawn in their selected appearance on a transparent ground, in device px with its
    /// origin at the bar's top-left. Only what lies under the selector shows, refracted, colour-split and folded
    /// by the same body, map and band as <see cref="DrawSelector(SKCanvas, SKRect, CalmSelectorPose, float, GlassSurfaceOptions, float, float, SKImage, float[], bool)"/>; draw it right after.</summary>
    public void DrawSelectorInk(SKCanvas canvas, SKRect bar, CalmSelectorPose pose, SKImage ink, float formation = 0,
        GlassSurfaceOptions? options = null, float transit = 0, float heldTravel = 0) =>
        DrawSelectorInk(canvas, bar, pose, ink, formation, transit, heldTravel, false, options);

    /// <summary>As the overload without it; <paramref name="formedTap"/> is <see cref="CalmSelectorController.TapFormed"/>
    /// (#70); <paramref name="hold"/> is <see cref="CalmSelectorController.Hold"/> (#103).</summary>
    public void DrawSelectorInk(SKCanvas canvas, SKRect bar, CalmSelectorPose pose, SKImage ink, float formation, float transit,
        float heldTravel, bool formedTap, GlassSurfaceOptions? options = null, CalmHold? hold = null)
    {
        Ready(canvas, bar); ArgumentNullException.ThrowIfNull(ink);
        if (!float.IsFinite(formation) || !float.IsFinite(transit) || !float.IsFinite(heldTravel))
            throw new ArgumentOutOfRangeException(nameof(formation));
        if (new[] { pose.A, pose.AInv, pose.C, pose.D }.Any(v => v is null || v.Length != 4 || v.Any(x => !float.IsFinite(x))))
            throw new ArgumentException("Pose from CalmSelectorController.Render required", nameof(pose));
        options ??= new(Dark: true);
        if (!float.IsFinite(options.Density) || options.Density <= 0) throw new ArgumentOutOfRangeException(nameof(options));
        float mx = bar.Height * .6f, my = bar.Height * .4f;
        var node = SKRect.Create(bar.Left - mx, bar.Top - my, bar.Width + 2 * mx, bar.Height + 2 * my);
        var calm = CalmSelectorMaterial.Selector(options.Dark, formation, transit, heldTravel, formedTap, hold);
        calm = CalmSelectorMaterial.LimitPillBlur(calm, pose, bar.Height, options.Density);
        var m = ClearUniforms(material, node.Width, node.Height, 2, 1);
        Apply(m, calm, options);
        Set(m, "uFormation", calm.Formation);
        Set(m, "uBodyKind", 2); Set(m, "uPoseA", pose.A); Set(m, "uPoseAInv", pose.AInv); Set(m, "uPoseD", pose.D); Set(m, "uPoseE", LensBox(pose.E, false));
        Set(m, "uPoseC", pose.C[0] - bar.Width / 2, pose.C[1] - bar.Height / 2, pose.C[2], pose.C[3]);
        Set(m, "uRefractBand", pose.D[3] * BandScale(calm)); Set(m, "uBandBottom", BandScale(calm) > 1 ? .3f : 0f);
        Set(m, "uRadii", Enumerable.Repeat(Math.Min(node.Width, node.Height) / 2, 4).ToArray());
        Set(m, "uScale", Math.Clamp((Math.Min(node.Width, node.Height) / options.Density - 56) / 264, 0, 1));
        // The content pass shares the material's geometry and optics; it emits the ink premultiplied and
        // clipped to the body (uEndpointAlpha 0), drawn over the material.
        contentPass ??= new GlassEffectPass("content");
        var v = contentPass.CreateUniforms();
        foreach (var key in v.Keys.ToList()) if (m.TryGetValue(key, out var value)) v[key] = value;
        Set(v, "uEndpointAlpha", 0);
        Set(v, "uInkSplit", calm.Values["uInkSplit"]); Set(v, "uHeldInk", calm.Values["uHeldInk"]);
        Set(v, "uFoldCorners", calm.Values["inkFoldCorners"]);
        var origin = new SKPoint(node.Left - 2, node.Top - 2);
        // The ink's origin is the bar's: in the padded node frame that is (mx + pad, my + pad).
        using var content = ink.ToShader(SKShaderTileMode.Decal, SKShaderTileMode.Decal, Sampling, SKMatrix.CreateTranslation(mx + 2, my + 2));
        using var shader = contentPass.CreateShader(v, new Dictionary<string, SKShader> { { "content", content }, { "field", content } });
        paint.Shader = shader;
        canvas.Save();
        try { canvas.Translate(origin.X, origin.Y); canvas.DrawRect(0, 0, node.Width + 4, node.Height + 4, paint); }
        finally { canvas.Restore(); paint.Shader = null; }
    }

    // The material pass's share of a Calm material, in px (ink-only terms belong to the content pass).
    private static void Apply(Dictionary<string, float[]> v, CalmMaterial calm, GlassSurfaceOptions o)
    {
        foreach (var (key, value) in calm.Values)
            // The bar's top shade (#128) is [strength, reach dp]: only its reach is a length.
            if (v.ContainsKey(key)) v[key] = key == "uTopShade" ? [value[0], value[1] * o.Density]
                : CalmSelectorMaterial.DpFields.Contains(key) ? value.Select(x => x * o.Density).ToArray() : value;
        Set(v, "uMaterialize", o.Materialize); Set(v, "uFrost", o.ReducedTransparency); Set(v, "uContrast", o.IncreasedContrast);
    }

    private sealed record Shadow(SKRect Rect, float Radius, float Alpha, float Inside, float Blur, float Offset, SKRect Bar);

    private static float Host(CalmMaterial calm, string key, float fallback) =>
        calm.Values.TryGetValue(key, out var v) && v.Length > 0 ? v[0] : fallback;
    // uPoseE with how far past the box round the lens its passes still draw: the light contour, which ends 2.3 px outside the
    // outline. They skip what lies beyond, most of the bar. 0 where they must look everywhere: a neck to a free button.
    private static float[] LensBox(float[]? e, bool fusing) =>
        [e?[0] ?? 0, e?[1] ?? 3, e?[2] ?? 0, fusing ? 0 : e is { Length: > 3 } && e[3] > 0 ? e[3] : 4];
    private static float BandScale(CalmMaterial calm) => Math.Clamp(Host(calm, "bodyBandScale", 1), .25f, 4);

    // Compose's BlurEffect takes a radius; Skia's blur a sigma (Compose's convertRadiusToSigma).
    private static float Sigma(float radius) => radius > 0 ? .57735f * radius + .5f : 0;

    // A contact shadow: the caster's rounded rect in black at `alpha`, blurred and moved down (device px).
    private static void DrawShadow(SKCanvas target, Shadow s, float alpha, bool outsideBar = false, float? clipRadius = null)
    {
        if (!(alpha > 0)) return;
        using var blur = s.Blur > .01f ? SKImageFilter.CreateBlur(Sigma(s.Blur), Sigma(s.Blur), SKShaderTileMode.Decal) : null;
        using var paint = new SKPaint { Color = new SKColor(0, 0, 0, (byte)Math.Round(Math.Clamp(alpha, 0, 1) * 255)), IsAntialias = true, ImageFilter = blur };
        target.Save();
        if (outsideBar)
        {
            var corner = clipRadius ?? s.Bar.Height / 2;
            using var bar = new SKRoundRect(s.Bar, corner, corner);
            target.ClipRoundRect(bar, SKClipOperation.Difference, true);
        }
        var r = s.Rect; r.Offset(0, s.Offset);
        using var body = new SKRoundRect(r, s.Radius, s.Radius);
        target.DrawRoundRect(body, paint);
        target.Restore();
    }

    // What of the page a lens in this rect reads: refraction ends inside it, a few px are for its edge and the filter.
    private SKRectI LensArea(SKRect r)
    {
        const int reach = 8;
        int left = Math.Clamp((int)Math.Floor(r.Left - reach), 0, source!.Width - 1), top = Math.Clamp((int)Math.Floor(r.Top - reach), 0, source.Height - 1);
        return new SKRectI(left, top, Math.Clamp((int)Math.Ceiling(r.Right + reach), left + 1, source.Width),
            Math.Clamp((int)Math.Ceiling(r.Bottom + reach), top + 1, source.Height));
    }

    // The backdrop with the glass the lens looks through over it, plus rawShare of the raw page,
    // blurred by rawBlur (a Compose radius, device px) as Compose's GlassStyle.rawBlur. With a shadow,
    // the lens's own contact shadow at its inside share, where the bar does not cover it.
    // Only the area of the page is made: the lens reads nothing outside it.
    private SKImage ComposeThrough(SKRectI area, SKImage? through, float rawShare, float rawBlur = 0, Shadow? shadow = null)
    {
        using var surface = SKSurface.Create(new SKImageInfo(area.Width, area.Height, SKColorType.Rgba8888, SKAlphaType.Premul))
            ?? throw new InvalidOperationException("Cannot allocate the selector backdrop");
        surface.Canvas.Clear(SKColors.Black);
        surface.Canvas.Translate(-area.Left, -area.Top);
        surface.Canvas.DrawImage(through ?? source!, 0, 0, Sampling);
        if (shadow is not null) DrawShadow(surface.Canvas, shadow, shadow.Alpha * shadow.Inside, true);
        if (through is not null && rawShare > .001f)
        {
            using var blur = rawBlur > .01f ? SKImageFilter.CreateBlur(Sigma(rawBlur), Sigma(rawBlur), SKShaderTileMode.Clamp) : null;
            using var add = new SKPaint { BlendMode = SKBlendMode.Plus, Color = SKColors.White.WithAlpha((byte)Math.Round(rawShare * 255)), ImageFilter = blur };
            surface.Canvas.DrawImage(source!, 0, 0, Sampling, add);
        }
        surface.Canvas.Flush();
        return surface.Snapshot();
    }

    // The uniforms every pass starts from: the bare magnifier, which DrawLens draws with Lighting false.
    internal static Dictionary<string, float[]> ClearUniforms(GlassEffectPass effect, float width, float height,
        float pad = 32, float magnification = 1.25f)
    {
        if (new[] { width, height, pad, magnification }.Any(v => !float.IsFinite(v)) || width <= 0 || height <= 0 || pad < 0 || magnification is < 1 or > 2.5f)
            throw new ArgumentOutOfRangeException(nameof(width));
        var v = effect.CreateUniforms();
        Set(v, "uSize", width, height); Set(v, "uPad", pad); Set(v, "uBackdrop", 0, 0, width + 2 * pad, height + 2 * pad);
        Set(v, "uRadii", Enumerable.Repeat(Math.Min(width, height) / 2, 4).ToArray());
        Set(v, "uRefractBand", 24); Set(v, "uRefractDepth", 12); Set(v, "uIor", 1.5f); Set(v, "uBevelPower", 2);
        Set(v, "uCornerPower", 2); Set(v, "uFieldRange", 1); Set(v, "uFieldScale", 1); Set(v, "uBevel", 2);
        Set(v, "uLight", 0, -1); Set(v, "uSpecularPow", 4); Set(v, "uCounterLight", 1); Set(v, "uEdgeLight", 1);
        Set(v, "uTint", 1, 1, 1, 0); Set(v, "uProfile", 3); Set(v, "uFormation", 1); Set(v, "uHeldLens", 1);
        Set(v, "uHeldMagnification", 1 - 1 / magnification); Set(v, "uFineShare", 1); Set(v, "uWideScale", .25f);
        Set(v, "uTouch", width / 2, height / 2); Set(v, "uMaterialize", 1);
        Set(v, "uPoseA", 1, 0, 0, 1); Set(v, "uPoseAInv", 1, 0, 0, 1); Set(v, "uPoseD", 1, 1, 1, 0); Set(v, "uPoseE", 0, 3, 0, 0);
        return v;
    }

    /// <summary>The Compose clear lens (<c>GlassStyle.clearLens</c>) as uniforms: what <c>Glass.Lens(magnification)</c> binds.
    /// Lengths are device px; <paramref name="density"/> converts the dp
    /// terms. Authored in Compose, not measured.</summary>
    public static Dictionary<string, float[]> ClearLensUniforms(GlassEffectPass effect, float width, float height, float pad = 2,
        float magnification = 1.25f, float density = 1, float lightX = ClearLens.LightX, float lightY = ClearLens.LightY)
    {
        if (!float.IsFinite(density) || density <= 0 || !float.IsFinite(lightX) || !float.IsFinite(lightY))
            throw new ArgumentOutOfRangeException(nameof(density));
        var v = ClearUniforms(effect, width, height, pad, magnification);
        var radius = Math.Min(width, height) / 2;
        Set(v, "uProfile", 3); Set(v, "uFormation", 0); Set(v, "uHeldLens", 1); Set(v, "uHeldGlow", 1);
        Set(v, "uRadii", Enumerable.Repeat(radius, 4).ToArray()); Set(v, "uRefractBand", ClearLens.BandRatio * radius);
        Set(v, "uRefractDepth", ClearLens.RefractDepth * density);
        Set(v, "uScale", Math.Clamp((Math.Min(width, height) / density - 56) / 264, 0, 1));
        Set(v, "uBevel", ClearLens.Bevel * density); Set(v, "uBevelPeak", 0); Set(v, "uSpecular", ClearLens.Specular);
        Set(v, "uSpecularPow", 6); Set(v, "uFresnel", ClearLens.Fresnel); Set(v, "uCounterLight", ClearLens.CounterLight);
        Set(v, "uEdgeLight", 1); Set(v, "uHiChroma", .7f); Set(v, "uLegibility", .6f); Set(v, "uAberration", 0);
        Set(v, "uInnerShadow", 0); Set(v, "uBlur", 0); Set(v, "uWideKernel", 0); Set(v, "uFineShare", 1); Set(v, "uLift", 0);
        Set(v, "uTint", 1, 1, 1, MathF.Round(ClearLens.TintAlpha * 255) / 255); Set(v, "uLight", lightX, lightY);
        return v;
    }

    private SKShader Backdrop(SKPoint origin, float sigma, out float strip, SKImage? view = null)
    {
        // No tone kernel: the shader never reads the tone, so the sharp picture stands in for it.
        if (!(sigma >= 1)) return Compose(view ?? source!, view ?? source!, origin, out strip);
        // A one-off view (the selector looking through the bar) gets its own tone image.
        if (view is not null)
        {
            using var once = Tone(view, sigma);
            return Compose(view, once, origin, out strip);
        }
        return Compose(source!, WideImage(sigma), origin, out strip);
    }

    /// <summary>The source's tone image at <paramref name="sigma"/>, from a small least-recently-used cache.</summary>
    private SKImage WideImage(float sigma)
    {
        var i = wideImages.FindIndex(e => e.Sigma == sigma);
        if (i >= 0)
        {
            var hit = wideImages[i];
            wideImages.RemoveAt(i); wideImages.Add(hit);
            return hit.Image;
        }
        var image = Tone(source!, sigma);
        wideImages.Add((sigma, image));
        if (wideImages.Count > WideCacheSize) { wideImages[0].Image.Dispose(); wideImages.RemoveAt(0); }
        return image;
    }

    private void ClearWideImages()
    {
        foreach (var e in wideImages) e.Image.Dispose();
        wideImages.Clear();
    }

    private static SKImage Tone(SKImage image, float sigma)
    {
        sigma = Math.Max(sigma, 1);
        using var surface = SKSurface.Create(new SKImageInfo((image.Width + 3) / 4, (image.Height + 3) / 4, SKColorType.Rgba8888, SKAlphaType.Premul))
            ?? throw new InvalidOperationException("Cannot allocate wide tone image");
        using var sharp = image.ToShader(SKShaderTileMode.Clamp, SKShaderTileMode.Clamp, Sampling);
        using var filter = SKImageFilter.CreateBlur(sigma, sigma, SKShaderTileMode.Clamp);
        using var p = new SKPaint { Shader = sharp, ImageFilter = filter };
        surface.Canvas.Clear(SKColors.Transparent); surface.Canvas.Scale(.25f, .25f); surface.Canvas.DrawPaint(p); surface.Canvas.Flush();
        return surface.Snapshot();
    }

    private static SKShader Compose(SKImage image, SKImage tone, SKPoint origin, out float strip)
    {
        using var sharpShader = image.ToShader(SKShaderTileMode.Clamp, SKShaderTileMode.Clamp, Sampling);
        using var wideShader = tone.ToShader(SKShaderTileMode.Clamp, SKShaderTileMode.Clamp, Sampling, SKMatrix.CreateScale(4, 4));
        var threshold = Math.Max(1, image.Height - origin.Y + 1);
        strip = threshold + Math.Max(0, origin.Y / 4) + 1;
        using var uniforms = new SKRuntimeEffectUniforms(BackdropEffect);
        uniforms["origin"] = origin; uniforms["strip"] = strip; uniforms["threshold"] = threshold;
        using var children = new SKRuntimeEffectChildren(BackdropEffect);
        children["sharp"] = sharpShader; children["wide"] = wideShader;
        return BackdropEffect.ToShader(uniforms, children);
    }

    private void Draw(SKCanvas canvas, Dictionary<string, float[]> v, SKShader backdrop, SKPoint origin,
        SKRect bounds = default, GlassFeedback? feedback = null, float density = 1)
    {
        var transform = SKMatrix.Identity;
        if (feedback is GlassFeedback f)
        {
            var values = new[] { f.A, f.B, f.C, f.D, f.OffsetX * density, f.OffsetY * density };
            if (values.Any(x => !double.IsFinite(x) || Math.Abs(x) > float.MaxValue) || f.A * f.D - f.B * f.C <= 0)
                throw new ArgumentOutOfRangeException(nameof(feedback), "Finite orientation-preserving feedback required");
            var tx = bounds.MidX + f.OffsetX * density - f.A * bounds.MidX - f.B * bounds.MidY;
            var ty = bounds.MidY + f.OffsetY * density - f.C * bounds.MidX - f.D * bounds.MidY;
            if (!double.IsFinite(tx) || !double.IsFinite(ty) || Math.Abs(tx) > float.MaxValue || Math.Abs(ty) > float.MaxValue)
                throw new ArgumentOutOfRangeException(nameof(feedback));
            transform = new SKMatrix((float)f.A, (float)f.B, (float)tx, (float)f.C, (float)f.D, (float)ty, 0, 0, 1);
        }
        Set(v, "uBackdrop", -origin.X, -origin.Y, source!.Width - origin.X, source.Height - origin.Y);
        using var shader = material.CreateShader(v, new Dictionary<string, SKShader> { { "content", backdrop }, { "field", backdrop } });
        paint.Shader = shader;
        canvas.Save();
        try
        {
            if (feedback.HasValue) canvas.Concat(transform);
            canvas.Translate(origin.X, origin.Y);
            canvas.DrawRect(0, 0, v["uSize"][0] + 2 * v["uPad"][0], v["uSize"][1] + 2 * v["uPad"][0], paint);
        }
        finally { canvas.Restore(); paint.Shader = null; }
    }
    private void Alive() => ObjectDisposedException.ThrowIf(disposed, this);
    private void Ready(SKCanvas canvas, SKRect bounds)
    {
        Alive(); ArgumentNullException.ThrowIfNull(canvas);
        if (source is null || source.Handle == IntPtr.Zero) throw new InvalidOperationException("Set a live source before drawing");
        if (new[] { bounds.Left, bounds.Top, bounds.Right, bounds.Bottom }.Any(v => !float.IsFinite(v)) || bounds.Width <= 0 || bounds.Height <= 0)
            throw new ArgumentOutOfRangeException(nameof(bounds));
    }
    private static void Set(Dictionary<string, float[]> v, string name, params float[] values) => v[name] = values;
    private static float Interpolate((float X, float Y)[] table, float x)
    {
        var i = 0; while (i < table.Length - 2 && table[i + 1].X <= x) i++;
        var a = table[i]; var b = table[i + 1]; return a.Y + (b.Y - a.Y) * (x - a.X) / (b.X - a.X);
    }
    public void Dispose() { if (!disposed) { disposed = true; source = null; ownedSource?.Dispose(); ownedSource = null; ClearWideImages(); paint.Dispose(); material.Dispose(); contentPass?.Dispose(); } }
}

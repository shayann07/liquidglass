// Apache-2.0. The Compose Calm selector's material, as shader uniforms: the production pill, lens
// and bar styles (exported by GlassSelectorPortMaterialTest into ports/skia/fixtures/
// selector-material.json, embedded here) blended by the rules of glassSelectorMaterial /
// glassSelectorFormation in GlassTabBar.kt.
using System.Text.Json;

namespace LiquidGlass.Skia;

/// <summary>A Calm material: shader uniforms with lengths in dp, the band blend
/// (<c>uFormation</c>), the share of raw backdrop added over the glass the lens looks through and that
/// backdrop's blur in dp (GlassStyle.rawBlur).</summary>
public sealed record CalmMaterial(IReadOnlyDictionary<string, float[]> Values, float Formation, float RawShare, float RawBlur = 0);

/// <summary>The held-lens terms of the selector material (Compose's holdFormed, holdReleasing, holdLook and holdRim, #103),
/// from <see cref="CalmSelectorController.Hold"/>: a lens formed by a hold keeps its identity through release, its fill
/// drains on <c>Look</c> and its rim dispersion on <c>Rim</c>.</summary>
public sealed record CalmHold(bool Formed, bool Releasing, double Look, double Rim)
{
    /// <summary>The hold was let go while it travelled and is still landing (Compose's flickLanding, #111): the icon and the
    /// label are drawn out to the lens's rim.</summary>
    public bool FlickLanding { get; init; }
    /// <summary>How far a still held lens's rim split stands toward its travelling value, dark glass only (Compose's holdFringe, #107).</summary>
    public double Fringe { get; init; }
}

public static class CalmSelectorMaterial
{
    private sealed record Style(Dictionary<string, float[]> Pill, Dictionary<string, float[]> Lens, Dictionary<string, float[]> Bar,
        Dictionary<string, float[]> ClearBar, float HeldLift, bool TouchLift, bool PillInkFollows, bool LensInkFollows, float TapOptics, float TapOpticsFold, float TapTintFade, float TapTransitFold);

    private static readonly HashSet<string> Snap = ["uProfile", "uRestMap"];
    // Lengths that may be unset (-1): an unset end snaps at the midpoint (GlassMorph `d`).
    private static readonly HashSet<string> OptionalDp = ["contactShadowBlur", "contactShadowOffset"];
    private static readonly Lazy<(HashSet<string> Dp, Dictionary<string, float> Fold, Style Dark, Style Light)> Data = new(Load);

    /// <summary>The fields given in dp; multiply by the density for shader px.</summary>
    public static IReadOnlySet<string> DpFields => Data.Value.Dp;

    private static (HashSet<string>, Dictionary<string, float>, Style, Style) Load()
    {
        using var stream = typeof(CalmSelectorMaterial).Assembly.GetManifestResourceStream("LiquidGlass.SelectorMaterial.json")
            ?? throw new InvalidOperationException("Embedded selector material missing");
        using var json = JsonDocument.Parse(stream);
        var root = json.RootElement;
        var dp = root.GetProperty("dpFields").EnumerateArray().Select(e => e.GetString()!).ToHashSet();
        var fold = root.GetProperty("fold").EnumerateObject().ToDictionary(p => p.Name, p => p.Value.GetSingle());
        static Dictionary<string, float[]> Map(JsonElement e) => e.EnumerateObject().ToDictionary(p => p.Name,
            p => p.Value.ValueKind == JsonValueKind.Array ? p.Value.EnumerateArray().Select(x => x.GetSingle()).ToArray() : [p.Value.GetSingle()]);
        Style Read(string name)
        {
            var s = root.GetProperty("styles").GetProperty(name);
            return new(Map(s.GetProperty("pill")), Map(s.GetProperty("lens")), Map(s.GetProperty("bar")),
                Map(s.GetProperty("clearBar")), s.GetProperty("heldLift").GetSingle(),
                s.GetProperty("touchLift").GetBoolean(), s.GetProperty("pillInkFollows").GetBoolean(), s.GetProperty("lensInkFollows").GetBoolean(),
                s.GetProperty("tapOptics").GetSingle(), s.GetProperty("tapOpticsFold").GetSingle(), s.GetProperty("tapTintFade").GetSingle(),
                s.TryGetProperty("tapTransitFold", out var transitFold) ? transitFold.GetSingle() : s.GetProperty("tapOpticsFold").GetSingle());
        }
        return (dp, fold, Read("dark"), Read("light"));
    }

    // Compose's sRGB Color stores 8 bits per channel.
    // glassTransitStyle's pigment fade: the product clamped to .95, with a fuller recovery tail below .45 (#111; authored)
    // that leaves everything from .45 up unchanged.
    private static float TransitPigmentFade(float product)
    {
        var raw = Math.Clamp(product, 0, .95f);
        if (raw == 0 || raw >= .45f) return raw;
        var u = raw / .45f;
        return Math.Clamp(raw + .45f * (MathF.Pow(u, .38f) - u) * (1 - u), 0, .95f);
    }

    private static float Q8(float x) => MathF.Floor(Math.Clamp(x, 0, 1) * 255 + .5f) / 255;

    private static float[] LerpTint(float[] a, float[] b, float t)
    {
        if (t <= 0) return (float[])a.Clone();
        if (t >= 1) return (float[])b.Clone();
        var alpha = a[3] + (b[3] - a[3]) * t;
        if (alpha <= 1e-5f) return [b[0], b[1], b[2], Q8(alpha)];
        float Ch(float x, float y) => Math.Clamp((x * a[3] + (y * b[3] - x * a[3]) * t) / alpha, 0, 1);
        return [Q8(Ch(a[0], b[0])), Q8(Ch(a[1], b[1])), Q8(Ch(a[2], b[2])), Q8(alpha)];
    }

    // How far a held lens is the dark tab bar's (Compose's darkLensShare): its outline tone over its formation is .36 there
    // and .97 and more on the light one; 0 without that bar's wide band.
    private static float DarkLensShare(Dictionary<string, float[]> v)
    {
        float tone = v["uHeldEdgeTone"][0], held = v["uHeldLens"][0];
        if (tone < .001f || held < .0001f || !v.TryGetValue("bodyBandScale", out var band) || band[0] <= 1) return 0;
        var t = Math.Clamp((tone / held - .55f) / .3f, 0, 1);
        return 1 - t * t * (3 - 2 * t);
    }

    private static Dictionary<string, float[]> LerpStyle(Style style, float t)
    {
        t = Math.Clamp(t, 0, 1);
        var output = new Dictionary<string, float[]>();
        // The outline outside the glass: only the styles that draw one carry it (light Calm's lens, #104).
        foreach (var key in style.Pill.Keys.Union(style.Lens.Keys))
        {
            var a = style.Pill.GetValueOrDefault(key) ?? new float[style.Lens[key].Length];
            var b = style.Lens.GetValueOrDefault(key) ?? new float[a.Length];
            output[key] = key == "uTint" ? LerpTint(a, b, t)
                : key == "uHeldInk" ? [(t < .5f ? a : b)[0] > .5f ? 1f : 0f] // the seamed map's share: DarkLensShare
                : Snap.Contains(key) || (OptionalDp.Contains(key) && (a[0] < 0 || b[0] < 0)) ? (float[])(t < .5f ? a : b).Clone()
                : a.Zip(b, (x, y) => t <= 0 ? x : t >= 1 ? y : x + (y - x) * t).ToArray();
        }
        // The four-tap detail kernel is chosen from the blended reach in dp (GlassMaterial.usesDetailCross, 0.1 % slack), never blended itself.
        if (output.ContainsKey("uDetailCross")) output["uDetailCross"] = [output["uBlur"][0] > 0 && output["uBlur"][0] <= 1f / 3 * 1.001f ? 1f : 0f];
        // An ink split that follows dispersion snaps with the identity (GlassMorph `s`).
        if (style.PillInkFollows || style.LensInkFollows)
            output["uInkSplit"] = (t < .5f ? style.PillInkFollows : style.LensInkFollows)
                ? (float[])output["uAberration"].Clone() : (float[])(t < .5f ? style.Pill : style.Lens)["uInkSplit"].Clone();
        return output;
    }

    /// <summary>The pill's blur with the bar left round it, as Compose's glassPillBlur: all of it on the resting pill, which lies 4 dp
    /// inside its bar, and the lens's own reach (.5 dp) once the body meets the bar's edge. The bar's height is in device px.</summary>
    internal static CalmMaterial LimitPillBlur(CalmMaterial calm, CalmSelectorPose pose, float barHeight, float density)
    {
        const float inset = 4, lens = .5f;
        var blur = calm.Values["uBlur"][0];
        if (blur <= lens) return calm;
        var height = 2 * (Math.Abs(pose.A[2]) * (pose.D[0] + pose.D[1] * pose.D[2]) + Math.Abs(pose.A[3]) * pose.D[1]);
        var room = Math.Clamp((barHeight - height) / (2 * inset * density), 0, 1);
        return calm with { Values = new Dictionary<string, float[]>(calm.Values) { ["uBlur"] = [lens + (blur - lens) * room] } };
    }

    /// <summary>The selector's material for a formation, tap transit appearance and held travel,
    /// as GlassTabBar draws it.</summary>
    public static CalmMaterial Selector(bool dark, double formation, double transit, double heldTravel) =>
        Selector(dark, formation, transit, heldTravel, false);

    /// <summary>As <see cref="Selector(bool, double, double, double)"/>; <paramref name="formedTap"/> is
    /// <see cref="CalmSelectorController.TapFormed"/>: a tap that formed the selector past half keeps the formed lens's
    /// family in its fold as it settles (#70).</summary>
    public static CalmMaterial Selector(bool dark, double formation, double transit, double heldTravel, bool formedTap, CalmHold? hold = null)
    {
        if (!double.IsFinite(formation) || !double.IsFinite(transit) || !double.IsFinite(heldTravel))
            throw new ArgumentOutOfRangeException(nameof(formation));
        var h0 = hold ?? new CalmHold(false, false, formation, formation);
        if (!double.IsFinite(h0.Look) || !double.IsFinite(h0.Rim)) throw new ArgumentOutOfRangeException(nameof(hold));
        var (_, fold, darkStyle, lightStyle) = Data.Value;
        var style = dark ? darkStyle : lightStyle;
        float f = (float)formation, a = (float)transit, h = (float)heldTravel;
        // Pigment: the lens/pill blend, its tint faded by the transit (glassTransitStyle).
        // holdLook lets a released hold's fill drain slower than its formation (#103).
        var pigment = LerpStyle(style, Math.Max(f, (float)h0.Look));
        var raw = Math.Clamp(a * style.TapTintFade, 0, .95f);
        var amount = raw > 0 && raw < .45f
            ? Math.Clamp(raw + .45f * (MathF.Pow(raw / .45f, .38f) - raw / .45f) * (1 - raw / .45f), 0, .95f)
            : raw;
        if (amount > 0)
        {
            var tint = pigment["uTint"];
            pigment["uTint"] = [tint[0], tint[1], tint[2], Q8(tint[3] * (1 - amount))];
            pigment["uLift"] = [pigment["uLift"][0] * (1 - amount)];
        }
        var values = pigment;
        float folded = 0;
        if (style.TapOptics > 0)
        {
            var lift = Math.Clamp(Math.Max(f, a * style.TapOptics), 0, 1);
            values = LerpStyle(style, lift);
            values["uTint"] = pigment["uTint"]; values["uLift"] = pigment["uLift"];
            // A tapped selector's own fold (Compose's GlassTabBarStyle.tapTransitFold).
            if (style.TapTransitFold > 0 && !(h > 0 && f >= .5f))
            {
                var t = Math.Clamp(a * style.TapOptics, 0, 1);
                folded = (t > f || (h == 0 && t > 0 && f < .5f)) ? t * Math.Clamp(style.TapTransitFold, 0, 1) : 0;
            }
            var tcU = style.TapOpticsFold > 0 && style.TouchLift ? Math.Clamp((a - .35f) / .40f, 0f, 1f) : 0f;
            var transitClear = tcU * tcU * (3f - 2f * tcU);
            var lightCalm = style.Bar["uSpecular"][0] == 0f;
            var ltcU = lightCalm && style.TouchLift ? Math.Clamp((a - .04f) / .24f, 0f, 1f) : 0f;
            var lightTapClear = ltcU * ltcU * (3f - 2f * ltcU);
            var anyClear = Math.Max(transitClear, lightTapClear);
            var tapFold = folded > 0 && !h0.Formed;
            if (tapFold || (style.TapOpticsFold > 0 && (f >= .5f || h > 0 || h0.Formed || anyClear > 0f)))
            {
                // A held lens as it travels keeps its own, wider mirror band (#121); a fold or clear tap keeps the tap's.
                values["uFoldCorners"] = [fold["foldCorners"]];
                values["uRimMirror"] = [tapFold || h <= 0 ? fold["rimMirror"] : fold.GetValueOrDefault("heldRimMirror", fold["rimMirror"])];
                values["uRimMirrorGain"] = [fold["rimMirrorGain"]];
                // The rim split (Compose glassSelectorMaterial, #73): the moving value in transit; a held
                // lens's split rises from the still value with its travel, its ink taking a share of it.
                var motionDrive = h0.Formed ? Math.Clamp(h, 0, 1) : Math.Clamp(Math.Max(h, anyClear), 0, 1);
                var split = fold["dispersion"] + (fold["heldMovingDispersion"] - fold["dispersion"]) * motionDrive;
                // The glass's rim only: iOS's ink stays clean inside a held lens (#107). Dark glass; light holds were not measured for it.
                var rimSplit = lightCalm ? split : fold["dispersion"] + (fold["heldMovingDispersion"] - fold["dispersion"]) * Math.Max(motionDrive, Math.Clamp((float)h0.Fringe, 0, 1));
                // #103: a lens formed by a hold keeps its identity (profile, restMap) and, once releasing, its outline tone
                // through release instead of snapping at 0.5, while its dispersion decays on iOS's faster rim rate (holdRim, 64/s).
                var rimScale = h0.Releasing ? Math.Max(Math.Clamp((float)h0.Rim, 0, 1), Math.Clamp(h, 0, 1)) : 1f;
                if (!tapFold && h0.Formed)
                {
                    values["uProfile"] = (float[])style.Lens["uProfile"].Clone();
                    values["uRestMap"] = (float[])style.Lens["uRestMap"].Clone();
                    if (h0.Releasing) values["uHeldEdgeTone"] = (float[])style.Lens["uHeldEdgeTone"].Clone();
                }
                else if (!tapFold && anyClear > 0f)
                {
                    values["uProfile"] = (float[])style.Lens["uProfile"].Clone();
                    values["uHeldLens"] = [Math.Max(values["uHeldLens"][0], .95f * anyClear)];
                    values["uHeldMagnification"] = [values["uHeldMagnification"][0] * (1f - fold["tapZoomCut"] * anyClear)];
                    if (lightCalm)
                    {
                        if (lightTapClear > 0f) values["uHeldEdgeTone"] = (float[])style.Lens["uHeldEdgeTone"].Clone();
                        values["uEdgeShadow"] = [values["uEdgeShadow"][0] * (1f - .25f * lightTapClear)];
                    }
                }
                values["uAberration"] = [rimSplit * rimScale]; values["uInkSplit"] = [split * rimScale * fold["inkSplitShare"]];
                if (tapFold)
                {
                    values["uAberration"] = [fold["movingDispersion"]]; values["uInkSplit"] = [fold["movingDispersion"] * fold["transitInkSplitShare"]];
                    if (anyClear > 0f)
                    {
                        values["uProfile"] = (float[])style.Lens["uProfile"].Clone();
                        values["uHeldLens"] = [Math.Max(values["uHeldLens"][0], .95f * anyClear)];
                        values["uHeldMagnification"] = [values["uHeldMagnification"][0] * (1f - fold["tapZoomCut"] * anyClear)];
                        if (lightCalm)
                        {
                            if (lightTapClear > 0f) values["uHeldEdgeTone"] = (float[])style.Lens["uHeldEdgeTone"].Clone();
                            values["uEdgeShadow"] = [values["uEdgeShadow"][0] * (1f - .25f * lightTapClear)];
                        }
                        values["uFoldCorners"] = [1f];
                        values["uRimMirror"] = [fold["rimMirror"]];
                    }
                    else
                    {
                        // The formed lens's family while formed past half, and for the rest of a tap that formed it (#70).
                        if (f < .5f && !formedTap) values["uProfile"] = [fold["measuredProfile"]];
                        values["uFoldCorners"] = [fold["transitFoldCorners"]];
                    }
                }
            }
        }
        // The ink inside a clear tap bubble bends apart from the glass round it (Compose glassSelectorInkFold, #94): the
        // content pass draws the icon and the label out to the bubble's rim, and so for a lens let go in motion while it
        // lands (#111). Anywhere else the ink follows the glass.
        var inkOut = style.TapOptics > 0 && style.TapOpticsFold > 0 && style.TouchLift
            && (h0.Formed ? h0.FlickLanding : a > (style.Bar["uSpecular"][0] == 0f ? .04f : .35f));
        values["inkFoldCorners"] = [!inkOut ? values["uFoldCorners"][0] : h0.Formed ? fold["flickFoldCorners"] : fold["transitFoldCorners"]];
        // 1 is the continuous held ink map; 0 to -1 the seamed one, by how far the lens is the dark bar's (LiquidGlass.kt).
        if (values["uHeldInk"][0] < .5f) values["uHeldInk"] = [0 - DarkLensShare(values)];
        var band = style.TapOpticsFold > 0 && h > 0 ? Math.Clamp(h * style.TapOpticsFold, 0, 1) : folded;
        return new(values, Math.Clamp(band, 0, 1), values["rawShare"][0], values["rawBlur"][0]);
    }

    /// <summary>The Calm bar's material; its held lift follows the selector's formation, or, where the
    /// style lifts for any touch (GlassTabBarStyle.touchLift), the larger of that and <paramref name="touch"/>
    /// (<see cref="CalmNavigation.Touch"/>), and its rim highlight pulsing with <paramref name="rimPulse"/> (<see cref="CalmNavigation.RimPulse"/>, #111). <paramref name="clear"/> is clear glass,
    /// clarity 1.</summary>
    public static CalmMaterial Bar(bool dark, double formation, double touch = 0, bool clear = false, double rimPulse = 0) =>
        Bar(dark, formation, touch, clear, rimPulse, null);

    /// <summary>As the overload without it; <paramref name="clarity"/> is how clear the bar's glass is: 0 regular, 1 clear, -1 tinted, and it wins
    /// over <paramref name="clear"/>. It moves what it moves on a surface and leaves the bar's own fields and the selector alone.</summary>
    public static CalmMaterial Bar(bool dark, double formation, double touch, bool clear, double rimPulse, float? clarity)
    {
        var (_, _, darkStyle, lightStyle) = Data.Value;
        var style = dark ? darkStyle : lightStyle;
        var values = style.Bar.ToDictionary(p => p.Key, p => (float[])p.Value.Clone());
        if (GlassSurfaceOptions.TintOf(clarity, clear) is { } tint && tint != 50) GlassPainter.SetInterior(values, dark, tint);
        var lift = style.TouchLift ? Math.Max(formation, touch) : formation;
        values["uLift"] = [values["uLift"][0] + style.HeldLift * Math.Clamp((float)lift, 0, 1)];
        // #111: the tap-commit rim pulse, +15% cubic at the peak and a 0.75x dip below rest, on the bar's specular only.
        if (style.TouchLift && values["uSpecular"][0] > 0 && Math.Abs(rimPulse) > 1e-3)
        {
            var p = (float)rimPulse;
            values["uSpecular"] = [Math.Max(values["uSpecular"][0] * (1 + (p > 0 ? .15f * p * p * p : .75f * p)), 0)];
        }
        return new(values, 0, values["rawShare"][0], values["rawBlur"][0]);
    }
}

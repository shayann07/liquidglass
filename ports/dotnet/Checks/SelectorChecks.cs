// Apache-2.0. The ported Calm selector against trajectories exported by the Kotlin controller.
using System.Runtime.InteropServices;
using System.Text.Json;
using LiquidGlass.Skia;
using SkiaSharp;

internal static class SelectorChecks
{
    private static void Check(bool condition, string message) { if (!condition) throw new Exception(message); }

    // #111: a tap that commits to another tab pulses the bar's rim highlight (+15% cubic peak, 0.75x dip, Compose's spring);
    // a same-tab tap and a hold do not.
    // Hold growth (heldGrowthOmega) and the tap end wall's bulge: the Calm constants, the opt-in shape-speed defaults, and a hold that forms faster
    // than the old 26/s rise with a body that follows its formation.
    private static void HoldGrowthChecks()
    {
        var calm = CalmSelectorSpec.Calm;
        Check(calm.HeldFormRiseOmega == 40 && calm.HeldGrowthOmega == 120, $"Calm hold growth {calm.HeldFormRiseOmega} {calm.HeldGrowthOmega}");
        Check(calm.TapEndWallReach == .068 && calm.TapEndWallKnee == .015 && calm.TapEndWallBulge == .20, "Calm tap end wall");
        Check(calm.HeldShapeReferenceSpeed == 4 && calm.HeldShapeSpeedPower == 2 && calm.HeldShapeGateOnly && calm.HeldTravelStrain == 0, "Calm held shape gate");
        Check(new CalmSelectorSpec().HeldShapeReferenceSpeed == 0 && new CalmSelectorSpec().HeldShapeSpeedPower == 2 && new CalmSelectorSpec().HeldGrowthOmega == 0 &&
            new CalmSelectorSpec().TapEndWallBulge == 0, "Opt-in defaults");
        double FormationAfter(CalmSelectorSpec spec, double seconds)
        {
            // The press is on the selected tab, whose hold starts early (SelectedPressSeconds); off here, to compare the growth alone.
            var c = new CalmSelectorController(spec with { SelectedPressSeconds = 0 });
            c.Attach(CalmSelectorBar.Create(834, 186, 3, 24, density: 3));
            c.SnapToRest(0); c.PointerDown(155, 93, 0, true); c.Retarget(0);
            for (var f = 1; f <= (int)Math.Round(seconds * 60); f++) c.AdvanceFrameTo(f / 60.0);
            return c.Formation;
        }
        Check(FormationAfter(calm, .2) > FormationAfter(calm with { HeldFormRiseOmega = 26, HeldGrowthOmega = 0 }, .2) + .1, "A hold forms faster at 40/s than at 26/s");
    }

    private static void RimPulseChecks()
    {
        double[] Run((string Type, double X, double T)[] script)
        {
            var nav = new CalmNavigation(CalmSelectorBar.Create(300, 62, 3), 0);
            var pulses = new List<double>();
            for (var k = 0; k < 480; k++)
            {
                var t = k / 240.0;
                foreach (var (type, x, at) in script)
                {
                    if (Math.Abs(at - t) >= 1 / 480.0) continue;
                    if (type == "down") nav.Down(x, 31, at); else nav.Up(x, 31, at);
                }
                nav.Frame(t); pulses.Add(nav.RimPulse);
            }
            return [.. pulses];
        }
        var tap = Run([("down", 250, .1), ("up", 250, .16)]);
        Check(tap.Max() > .995 && tap.Max() <= 1, $"Rim pulse peak {tap.Max()}");
        Check(tap.Min() < -.15 && tap.Min() > -.5, $"Rim pulse dip {tap.Min()}");
        Check(tap[^1] == 0 && tap[24] == 0, "Rim pulse is 0 before the commit and settled by 2 s");
        Check(Run([("down", 20, .1), ("up", 20, .16)]).All(p => p == 0), "A same-tab tap pulses the rim");
        Check(Run([("down", 250, .1), ("up", 250, .5)]).All(p => p == 0), "A hold released on another tab pulses the rim");
        Check(CalmNavigation.RimPulseAt(0) == 1 && CalmNavigation.RimPulseAt(.1) > 0 && CalmNavigation.RimPulseAt(.15) < 0 &&
            CalmNavigation.RimPulseAt(1.4) == 0 && CalmNavigation.RimPulseAt(-1) == 0, "Rim pulse spring shape");
        var rest = CalmSelectorMaterial.Bar(true, 0).Values["uSpecular"][0];
        float Specular(double pulse) => CalmSelectorMaterial.Bar(true, 0, rimPulse: pulse).Values["uSpecular"][0];
        Check(Math.Abs(Specular(1) - rest * 1.15f) < 1e-6f, "Rim pulse peak is +15% of the bar's specular");
        Check(Math.Abs(Specular(.5) - rest * (1 + .15f * .125f)) < 1e-6f, "Rim pulse peak is cubic");
        Check(Math.Abs(Specular(-.2) - rest * .85f) < 1e-6f, "Rim pulse dip is 0.75x");
        Check(Specular(5e-4) == rest && Specular(0) == rest, "Rim pulse under 1e-3 is invisible");
        Check(CalmSelectorMaterial.Bar(true, 0, rimPulse: 1).Values["uLift"][0] == CalmSelectorMaterial.Bar(true, 0).Values["uLift"][0], "Rim pulse moves only the specular");
    }

    // #111: the pigment fade holds a fuller recovery tail below 0.45 and is the plain product from there up.
    private static void TransitTailChecks()
    {
        float Alpha(double transit) => CalmSelectorMaterial.Selector(true, 0, transit, 0, false).Values["uTint"][3];
        var rest = Alpha(0);
        Check(rest > 0, "The dark lens carries tint");
        var u = .3f / .45f; var fade = .3f + .45f * (MathF.Pow(u, .38f) - u) * (1 - u);
        Check(fade > .32f && Math.Abs(Alpha(.3) - MathF.Floor(rest * (1 - fade) * 255 + .5f) / 255) <= 1.5f / 255, $"Pigment tail at .3: {Alpha(.3)}");
        foreach (var t in new[] { .45, .6, .8, 1 })
            Check(Math.Abs(Alpha(t) - MathF.Floor(rest * (1 - MathF.Min((float)t, .95f)) * 255 + .5f) / 255) <= 1.5f / 255, $"Pigment fade unchanged from .45 up at {t}");
    }

    // Clarity on the bar: 0 is the Calm bar, clear is 1, and only the numbers that move with the Tint Amount change.
    private static void ClarityChecks()
    {
        static Dictionary<string, float[]> Bar(bool dark, float? clarity, bool clear = false) => CalmSelectorMaterial.Bar(dark, 0, 0, clear, 0, clarity).Values.ToDictionary(p => p.Key, p => p.Value);
        static bool Same(Dictionary<string, float[]> a, Dictionary<string, float[]> b) => a.Count == b.Count && a.All(p => p.Value.SequenceEqual(b[p.Key]));
        static bool Near(float a, float b) => Math.Abs(a - b) < 1e-6f;
        string[] moves = ["uTint", "uFineShare", "uDetailLift", "uToneCurve", "uChromaGain", "uChromaSlope", "uChromaWeight"];
        foreach (var dark in new[] { true, false })
        {
            var side = dark ? "dark" : "light";
            Dictionary<string, float[]> calm = Bar(dark, null), clear = Bar(dark, 1), tinted = Bar(dark, -1);
            Check(Near(calm["uTint"][3], (dark ? 102f : 127f) / 255) && calm["uWideKernel"][0] == 15.5f && calm["uDetailCross"][0] == 1f && calm["uLegibility"][0] == 0f, $"{side} regular bar");
            Check(Same(Bar(dark, 0), calm) && Same(Bar(dark, float.NaN), calm) && Same(Bar(dark, 0, clear: true), calm), $"{side} bar at clarity 0 must be the Calm bar");
            Check(Same(Bar(dark, null, clear: true), clear) && Same(Bar(dark, 5), clear), $"{side} clear bar must be clarity 1");
            // The measured ends (GlassMaterial.measured*).
            Check(Near(clear["uTint"][3], MathF.Round((dark ? .401f : .382f) * 255) / 255) && Near(clear["uFineShare"][0], dark ? .663f : .664f)
                && Near(clear["uDetailLift"][0], dark ? -.336f : .334f) && Near(clear["uToneCurve"][0], dark ? 101.6f / 255 : 0), $"{side} clear bar");
            Check(Near(tinted["uTint"][3], MathF.Round((dark ? .703f : .682f) * 255) / 255) && tinted["uFineShare"][0] == 0f, $"{side} tinted bar");
            Check(calm.Keys.Except(moves).All(k => clear[k].SequenceEqual(calm[k]) && tinted[k].SequenceEqual(calm[k])), $"{side} bar's own fields must not change with clarity");
            // A step beside the regular bar meets it: the bar's numbers and clarity's are one material.
            var step = Bar(dark, 1e-5f);
            Check(moves.All(k => step[k].Zip(calm[k]).All(p => Math.Abs(p.First - p.Second) < 1e-4f)), $"{side} bar jumps when clarity leaves 0");
        }
    }

    public static object Run()
    {
        ClarityChecks();
        HoldGrowthChecks();
        RimPulseChecks();
        TransitTailChecks();
        using var json = JsonDocument.Parse(File.ReadAllText(Path.Combine(AppContext.BaseDirectory, "fixtures", "selector-calm.json")));
        var root = json.RootElement; var b = root.GetProperty("bar");
        var bar = CalmSelectorBar.Create(b.GetProperty("width").GetDouble(), b.GetProperty("height").GetDouble(), b.GetProperty("count").GetInt32(),
            b.GetProperty("inset").GetDouble(), b.GetProperty("pillWidth").GetDouble(), b.GetProperty("pillInset").GetDouble(), b.GetProperty("density").GetDouble());
        var fields = root.GetProperty("frameFields").EnumerateArray().Select(f => f.GetString()!).ToList();
        int F(string name) => fields.IndexOf(name);
        // formation 5e-4: the still-release fade (omega 100, #106) amplifies float32/float64 drift.
        var tolerance = new Dictionary<string, double>
        {
            ["cx"] = .05, ["cy"] = .05, ["left"] = .05, ["right"] = .05, ["top"] = .05, ["bottom"] = .05,
            ["formation"] = 5e-4, ["transit"] = 1e-3, ["heldTravel"] = 1e-4, ["a0"] = 1e-4, ["a1"] = 1e-4, ["a2"] = 1e-4,
            ["a3"] = 1e-4, ["spine"] = .05, ["radius"] = .05, ["band"] = .05, ["tapFormed"] = 0,
        };
        var scenarios = 0; var frames = 0; double worstPx = 0;
        foreach (var scenario in root.GetProperty("scenarios").EnumerateArray())
        {
            var name = scenario.GetProperty("name").GetString();
            var calls = scenario.GetProperty("calls").EnumerateArray().Select(c => c.EnumerateArray().ToArray()).ToList();
            var c = new CalmSelectorController(); c.Attach(bar);
            var rest = calls.FirstOrDefault(call => call[1].GetString() == "rest");
            c.SnapToRest(rest is null ? 0 : (int)rest[2].GetDouble());
            var next = 0;
            foreach (var frame in scenario.GetProperty("frames").EnumerateArray())
            {
                var row = frame.EnumerateArray().ToArray(); var tf = row[F("t")].GetDouble();
                while (next < calls.Count && calls[next][0].GetDouble() <= tf)
                {
                    var call = calls[next++]; var t = call[0].GetDouble();
                    double A(int i) => call[2 + i].GetDouble();
                    switch (call[1].GetString())
                    {
                        case "down": c.PointerDown(A(0), A(1), t, true); break;
                        case "move": c.PointerMove(A(0), A(1), t); break;
                        case "drag": c.BeginDrag(A(0), A(1)); break;
                        case "retarget": c.Retarget((int)A(0)); break;
                        case "up": c.PointerUp((int)A(0)); break;
                    }
                }
                c.AdvanceFrameTo(tf);
                var e = c.Extents(); var pose = c.Render();
                Check(c.Mode.ToString() == row[F("mode")].GetString(), $"{name} t={tf}: mode {c.Mode} vs {row[F("mode")]}");
                var ours = new Dictionary<string, double>
                {
                    ["cx"] = c.CentreX, ["cy"] = c.CentreY, ["formation"] = c.Formation, ["transit"] = c.TransitAppearance,
                    ["heldTravel"] = c.HeldTravel, ["left"] = e.Left, ["right"] = e.Right, ["top"] = e.Top, ["bottom"] = e.Bottom,
                    ["a0"] = pose.A[0], ["a1"] = pose.A[1], ["a2"] = pose.A[2], ["a3"] = pose.A[3],
                    ["spine"] = pose.D[0], ["radius"] = pose.D[1], ["band"] = pose.D[3], ["tapFormed"] = c.TapFormed ? 1 : 0,
                };
                foreach (var (key, tol) in tolerance)
                {
                    var error = Math.Abs(ours[key] - row[F(key)].GetDouble());
                    Check(error <= tol, $"{name} t={tf} {key}: {ours[key]} vs {row[F(key)]}");
                    if (tol == .05) worstPx = Math.Max(worstPx, error);
                }
                frames++;
            }
            scenarios++;
        }

        // The gesture layer: a tap selects the tab under the finger; a vertical scroll cancels.
        var picks = new List<int>();
        var nav = new CalmNavigation(bar, 0, picks.Add);
        nav.Down(700, 93, .1); nav.Up(700, 93, .16);
        var time = .16;
        while (nav.Frame(time) && time < 3) time += 1.0 / 60;
        Check(picks.SequenceEqual([2]) && time < 2 && Math.Abs(nav.Controller.CentreX - bar.CentreOf(2)) < .5, "Native navigation tap did not settle on its tab");
        nav.Down(417, 93, 3); nav.Move(417, 140, 3.05); nav.Up(417, 140, 3.08);
        Check(picks.Count == 1 && nav.Selected == 2, "Vertical scroll selected a tab");
        // On the selected tab the lens has begun by then; the scroll still wins, and the lens goes.
        var scrolled = new CalmNavigation(bar, 0, picks.Add); var first = bar.CentreOf(0);
        scrolled.Down(first, 93, 0);
        for (var t = .01; t < .05; t += .01) scrolled.Frame(t);
        scrolled.Move(first, 140, .05); scrolled.Frame(.05); scrolled.Up(first, 140, .08);
        for (var t = .066; t < 1; t += .016) scrolled.Frame(t);
        Check(picks.Count == 1 && !scrolled.Controller.IsHeld && scrolled.Controller.Formation < .01, "Vertical scroll on the selected tab was taken for a drag");

        // Set slots (GlassTabBarStyle.slotWidth): WhatsApp's measured bar, as GlassTabBarGeometryTest.
        var wa = CalmSelectorBar.Create(1044, 186, 5, pillWidth: 234, pillInset: 12, density: 3, slotWidth: 214.5);
        double[] ios = [130, 307, 521.5, 736.25, 913];
        for (var i = 0; i < 5; i++)
            Check(Math.Abs(wa.CentreOf(i) - ios[i]) <= 2 && wa.NearestTab(wa.CentreOf(i)) == i, $"Set-slot centre {i}: {wa.CentreOf(i)}");
        Check(double.IsNaN(bar.FixedSlot) && Math.Abs(bar.CentreOf(0) - (bar.Inset + bar.SlotWidth / 2)) < 1e-9, "Shared-out slots changed");
        var waPicks = new List<int>();
        var waNav = new CalmNavigation(wa, 2, waPicks.Add);
        waNav.Down(140, 93, .1); waNav.Up(140, 93, .16);
        time = .16;
        while (waNav.Frame(time) && time < 3) time += 1.0 / 60;
        Check(waPicks.SequenceEqual([0]) && Math.Abs(waNav.Controller.CentreX - 129) < .5, $"Set-slot tap landed at {waNav.Controller.CentreX}");

        // Material: every selector material the Kotlin factory computed is reproduced.
        using var materialJson = JsonDocument.Parse(File.ReadAllText(Path.Combine(AppContext.BaseDirectory, "fixtures", "selector-material.json")));
        var samples = 0; double worstMaterial = 0;
        foreach (var sample in materialJson.RootElement.GetProperty("samples").EnumerateArray())
        {
            var ours = CalmSelectorMaterial.Selector(sample.GetProperty("dark").GetBoolean(), sample.GetProperty("formation").GetDouble(),
                sample.GetProperty("transit").GetDouble(), sample.GetProperty("heldTravel").GetDouble(),
                sample.TryGetProperty("formedTap", out var formedTap) && formedTap.GetBoolean());
            Check(Math.Abs(ours.Formation - sample.GetProperty("uFormation").GetDouble()) <= 1e-5, $"Selector material band at {sample}");
            foreach (var field in sample.GetProperty("values").EnumerateObject())
            {
                var expected = field.Value.ValueKind == JsonValueKind.Array ? field.Value.EnumerateArray().Select(x => x.GetDouble()).ToArray() : [field.Value.GetDouble()];
                var actual = ours.Values[field.Name];
                Check(actual.Length == expected.Length, $"Selector material {field.Name} length");
                for (var i = 0; i < expected.Length; i++)
                {
                    var error = Math.Abs(actual[i] - expected[i]); worstMaterial = Math.Max(worstMaterial, error);
                    Check(error <= 1e-5, $"Selector material {field.Name} at {sample.GetProperty("formation")}/{sample.GetProperty("transit")}: {actual[i]} vs {expected[i]}");
                }
            }
            // The export leaves an outline of strength 0 out; ours must be 0 there too.
            if (!sample.GetProperty("values").TryGetProperty("uOuterContour", out _))
                Check(!ours.Values.TryGetValue("uOuterContour", out var outline) || outline[0] == 0, $"Selector outline at {sample}");
            samples++;
        }
        Check(samples >= 96, "Selector material samples missing");

        // #103: a released hold keeps its lens identity and drains on separate rim and fill curves
        // (GlassPhoneLandingSequenceTest.aStillReleaseLosesItsGlassAsQuicklyAsIos27; same bounds).
        var holdCtl = new CalmSelectorController(); holdCtl.Attach(bar); holdCtl.SnapToRest(0);
        holdCtl.PointerDown(bar.CentreOf(0), bar.Height / 2, 0, true);
        for (var t = 1.0 / 60; t <= .6 + 1e-9; t += 1.0 / 60) holdCtl.AdvanceFrameTo(t);
        Check(holdCtl.IsHeld && holdCtl.Formation > .99 && holdCtl.HoldFormed && !holdCtl.HoldReleasing, "Hold did not form");
        holdCtl.PointerUp(0);
        holdCtl.AdvanceFrameTo(.625);
        Check(holdCtl.Formation is > .72 and < .84, $"Held release formation at 25 ms: {holdCtl.Formation}");
        Check(holdCtl.HoldRim is > .46 and < .60, $"Held release rim at 25 ms: {holdCtl.HoldRim}");
        Check(holdCtl.HoldFormed && holdCtl.HoldReleasing && holdCtl.HoldLook > holdCtl.Formation, "Held release lost the lens identity");
        holdCtl.AdvanceFrameTo(.665);
        Check(holdCtl.Formation is > .26 and < .38 && holdCtl.HoldRim < .12, $"Held release at 65 ms: {holdCtl.Formation} {holdCtl.HoldRim}");
        holdCtl.AdvanceFrameTo(.71);
        Check(holdCtl.Formation < .12 && holdCtl.HoldRim < .02, $"Held release at 110 ms: {holdCtl.Formation} {holdCtl.HoldRim}");
        holdCtl.AdvanceFrameTo(.77);
        Check(holdCtl.Formation < .02 && !holdCtl.IsIdle, "Held release at 170 ms");
        for (var t = .77 + 1.0 / 60; t < 1.2; t += 1.0 / 60) holdCtl.AdvanceFrameTo(t);
        Check(!holdCtl.HoldFormed && !holdCtl.HoldReleasing && holdCtl.HoldLook == 0 && holdCtl.HoldRim == 0 && holdCtl.IsIdle, "Held release did not settle");
        // A cancelled press on the selected tab raises no lens; a tap does, and keeps the frames coming until it has gone.
        var cancelled = new CalmSelectorController(); cancelled.Attach(bar); cancelled.SnapToRest(0);
        cancelled.PointerDown(bar.CentreOf(0), bar.Height / 2, 0, true); cancelled.AdvanceFrameTo(.02); cancelled.Cancel(0);
        for (var t = .036; t < 1; t += .016) { cancelled.AdvanceFrameTo(t); Check(!cancelled.IsHeld && cancelled.Formation < .05, $"A cancelled press raised a lens at {t}"); }
        var tapped = new CalmSelectorController(CalmSelectorSpec.Calm with { SelectedTapSeconds = 1 }); tapped.Attach(bar); tapped.SnapToRest(0);
        tapped.PointerDown(bar.CentreOf(0), bar.Height / 2, 0, true); tapped.AdvanceFrameTo(.02); tapped.PointerUp(0);
        for (var t = .036; t < .98; t += .016) { tapped.AdvanceFrameTo(t); Check(!tapped.IsIdle, $"Asleep under a tap's lens at {t}"); }
        Check(tapped.IsHeld, "A tap's lens stays for its time");
        // A short tap's lens: most of a hold's, and gone again.
        var brief = new CalmSelectorController(); brief.Attach(bar); brief.SnapToRest(0); var peak = 0.0;
        brief.PointerDown(bar.CentreOf(0), bar.Height / 2, 0, true); brief.AdvanceFrameTo(.016); brief.PointerUp(0);
        for (var t = .032; t < 1.5; t += .016) { brief.AdvanceFrameTo(t); peak = Math.Max(peak, brief.Formation); }
        Check(peak is > .7 and < .9 && brief.Formation < .01, $"A tap's lens reaches {peak}");
        // A moving throw from a hold keeps its rim at full while the lens is still more than half formed (#103 follow-up).
        var throwCtl = new CalmSelectorController(); throwCtl.Attach(bar); throwCtl.SnapToRest(0);
        throwCtl.PointerDown(bar.CentreOf(0), bar.Height / 2, 0, true);
        for (var t = 1.0 / 60; t <= .6 + 1e-9; t += 1.0 / 60) throwCtl.AdvanceFrameTo(t);
        for (var i = 1; i <= 6; i++) { var t = .6 + i / 60.0; throwCtl.PointerMove(bar.CentreOf(0) + i * bar.SlotWidth / 4, bar.Height / 2, t); throwCtl.AdvanceFrameTo(t); }
        throwCtl.PointerUp(0);
        var thrownRimHeld = false; var thrownSteps = 0;
        for (var t = .7 + 1.0 / 60; t < 1.5 && throwCtl.Formation >= .5; t += 1.0 / 60)
        {
            throwCtl.AdvanceFrameTo(t); if (throwCtl.Formation < .5) break;
            thrownSteps++; thrownRimHeld = throwCtl.HoldRim > .999;
            if (!thrownRimHeld) break;
        }
        Check(thrownSteps > 0 && thrownRimHeld, $"Thrown hold release lost its rim while formed: {throwCtl.HoldRim} at formation {throwCtl.Formation} after {thrownSteps} frames");
        var restMat = CalmSelectorMaterial.Selector(true, .4, 0, 0);
        var lensMat = CalmSelectorMaterial.Selector(true, 1, 0, 0);
        var fullMat = CalmSelectorMaterial.Selector(true, 1, 0, 0, false, new CalmHold(true, false, 1, 1));
        // #107: a new hold colours the rim of a still dark lens, never its ink.
        var fringeMat = CalmSelectorMaterial.Selector(true, 1, 0, 0, false, new CalmHold(true, false, 1, 1) { Fringe = .6 });
        Check(fringeMat.Values["uAberration"][0] > fullMat.Values["uAberration"][0] * 1.05f, "A new hold's rim has no colours");
        Check(fringeMat.Values["uInkSplit"][0] == fullMat.Values["uInkSplit"][0], "A new hold colours its ink");
        var heldMat = CalmSelectorMaterial.Selector(true, .4, 0, 0, false, new CalmHold(true, true, .7, .5));
        Check(Math.Abs(lensMat.Values["uHeldEdgeTone"][0] - 92f / 255) < 1e-6 && heldMat.Values["uHeldEdgeTone"][0] == lensMat.Values["uHeldEdgeTone"][0]
            && heldMat.Values["uHeldEdgeTone"][0] > restMat.Values["uHeldEdgeTone"][0], "Held-release outline tone");
        Check(Math.Abs(heldMat.Values["uAberration"][0] - fullMat.Values["uAberration"][0] * .5f) < 1e-6
            && Math.Abs(heldMat.Values["uInkSplit"][0] - fullMat.Values["uInkSplit"][0] * .5f) < 1e-6, "Held-release rim scale");
        var holdingMat = CalmSelectorMaterial.Selector(true, .4, 0, 0, false, new CalmHold(true, false, .4, .4));
        Check(holdingMat.Values["uAberration"][0] == fullMat.Values["uAberration"][0] && holdingMat.Values["uHeldEdgeTone"][0] == restMat.Values["uHeldEdgeTone"][0], "Held, not releasing: no rim scale");

        // Drawing: over a dark page the resting selector shows the bar's own glass through itself
        // (the lens looks through the bar, as in Compose) and nothing beyond its node changes.
        const int w = 360, h = 140;
        using var bitmap = new SKBitmap(new SKImageInfo(w, h, SKColorType.Rgba8888, SKAlphaType.Opaque));
        for (var y = 0; y < h; y++) for (var x = 0; x < w; x++)
            bitmap.SetPixel(x, y, new SKColor((byte)(x % 24), (byte)(y % 24), (byte)((x + y) % 24)));
        using var image = SKImage.FromBitmap(bitmap);
        using var painter = new GlassPainter(); painter.SetSource(image);
        var small = CalmSelectorBar.Create(300, 62, 3, 6, null, 4, 1);
        var selector = new CalmSelectorController(); selector.Attach(small); selector.SnapToRest(0);
        var rect = SKRect.Create(20, 40, 300, 62);
        byte[] Render(bool withSelector, bool lookThrough = true)
        {
            using var surface = SKSurface.Create(new SKImageInfo(w, h, SKColorType.Rgba8888, SKAlphaType.Premul));
            surface.Canvas.DrawImage(image, 0, 0, new SKSamplingOptions(SKFilterMode.Linear, SKMipmapMode.None));
            painter.DrawCalmBar(surface.Canvas, rect, 0, new GlassSurfaceOptions(Dark: true));
            surface.Canvas.Flush();
            using var through = surface.Snapshot();
            if (withSelector) painter.DrawSelector(surface.Canvas, rect, selector.Render(), (float)selector.Formation,
                new GlassSurfaceOptions(Dark: true), through: lookThrough ? through : null);
            surface.Canvas.Flush();
            using var read = new SKBitmap(new SKImageInfo(w, h, SKColorType.Rgba8888, SKAlphaType.Premul));
            Check(surface.ReadPixels(read.Info, read.GetPixels(), read.RowBytes, 0, 0), "Pixel read failed");
            var pixels = new byte[w * h * 4];
            Marshal.Copy(read.GetPixels(), pixels, 0, pixels.Length);
            return pixels;
        }
        var bare = Render(false); var with = Render(true); var blind = Render(true, false);
        int Lum(byte[] p, int x, int y) { var i = (y * w + x) * 4; return p[i] + p[i + 1] + p[i + 2]; }
        var pill = new[] { (70, 60), (80, 80), (100, 70) };
        Check(pill.All(q => Lum(with, q.Item1, q.Item2) > Lum(blind, q.Item1, q.Item2) + 20), "Native selector did not look through its bar");
        Check(pill.All(q => Lum(with, q.Item1, q.Item2) < Lum(bare, q.Item1, q.Item2)), "Native resting selector did not darken its bar");
        Check(Lum(with, 290, 71) == Lum(bare, 290, 71), "Native selector changed the far end of the bar");

        // Ink: the selected ink shows inside the selector and nowhere else.
        using var inkBitmap = new SKBitmap(new SKImageInfo(300, 62, SKColorType.Rgba8888, SKAlphaType.Premul));
        inkBitmap.Erase(SKColors.Transparent);
        foreach (var dot in new[] { 50, 150, 250 }) for (var y = 21; y < 41; y++) for (var x = dot - 10; x < dot + 10; x++)
            inkBitmap.SetPixel(x, y, new SKColor(40, 110, 255));
        using var inkImage = SKImage.FromBitmap(inkBitmap);
        byte[] Inked()
        {
            using var surface = SKSurface.Create(new SKImageInfo(w, h, SKColorType.Rgba8888, SKAlphaType.Premul));
            surface.Canvas.DrawImage(image, 0, 0, new SKSamplingOptions(SKFilterMode.Linear, SKMipmapMode.None));
            painter.DrawCalmBar(surface.Canvas, rect, 0, new GlassSurfaceOptions(Dark: true));
            painter.DrawSelector(surface.Canvas, rect, selector.Render(), 0, new GlassSurfaceOptions(Dark: true));
            painter.DrawSelectorInk(surface.Canvas, rect, selector.Render(), inkImage, 0, new GlassSurfaceOptions(Dark: true));
            surface.Canvas.Flush();
            using var read = new SKBitmap(new SKImageInfo(w, h, SKColorType.Rgba8888, SKAlphaType.Premul));
            Check(surface.ReadPixels(read.Info, read.GetPixels(), read.RowBytes, 0, 0), "Pixel read failed");
            var pixels = new byte[w * h * 4]; Marshal.Copy(read.GetPixels(), pixels, 0, pixels.Length); return pixels;
        }
        var inked = Inked();
        (int R, int G, int B) Px(byte[] p, int x, int y) { var i = (y * w + x) * 4; return (p[i], p[i + 1], p[i + 2]); }
        var under = Px(inked, 20 + 50, 40 + 31); var beyond = Px(inked, 20 + 250, 40 + 31);
        Check(under.B > 200 && under.B > under.R + 120, $"Native selected ink missing inside the selector: {under}");
        Check(beyond.B < 120, $"Native selected ink leaked outside the selector: {beyond}");

        return new { check = "Calm selector matches Kotlin trajectories and material; navigation and drawing", scenarios, frames, worstPx,
            materialSamples = samples, worstMaterial, passed = true };
    }
}

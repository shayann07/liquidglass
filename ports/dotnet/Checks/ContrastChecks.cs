// Apache-2.0. Increase Contrast's solid against the Compose library's own (ports/skia/fixtures/contrast-solid.json).
using System.Reflection;
using System.Text.Json;
using LiquidGlass.Skia;

internal static class ContrastChecks
{
    public static object Run()
    {
        var rule = typeof(GlassPainter).GetMethod("ContrastSolid", BindingFlags.NonPublic | BindingFlags.Static)
            ?? throw new Exception("GlassPainter.ContrastSolid is gone");
        using var file = JsonDocument.Parse(File.ReadAllText(Path.Combine(AppContext.BaseDirectory, "fixtures", "contrast-solid.json")));
        var cases = 0; var worst = 0f;
        foreach (var c in file.RootElement.EnumerateArray())
        {
            float[] Floats(string name) => c.GetProperty(name).EnumerateArray().Select(x => x.GetSingle()).ToArray();
            var ours = (float[])rule.Invoke(null, [Floats("tint"), c.GetProperty("lift").GetSingle(), c.GetProperty("dark").GetBoolean(),
                c.GetProperty("amount").GetSingle()])!;
            foreach (var (a, b) in ours.Zip(Floats("solid"))) worst = Math.Max(worst, Math.Abs(a - b));
            cases++;
        }
        // One step of the search toward black or white is 1/256 of the way.
        if (cases < 30 || worst > .005f) throw new Exception($"Contrast solids differ from Compose's by {worst} over {cases} cases");
        return new { check = "contrast-solid", cases, worst };
    }
}

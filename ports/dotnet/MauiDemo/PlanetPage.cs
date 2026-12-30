// Apache-2.0. Neptune under Liquid Glass in .NET MAUI: a glass card and a glass bar over an ordinary page, one slider for their
// clarity, and a switch between dark and light.
using LiquidGlass.Maui;
using Microsoft.Maui.Controls.Shapes;
using SkiaSharp;

namespace MauiDemo;

public sealed class PlanetPage : ContentPage
{
    private const double PlanetSize = 760, PlanetTop = 280;
    private static readonly (string Label, string Icon, string Title, string Line)[] Tabs =
    [
        ("Planets", "M12 6.5a5.5 5.5 0 1 0 0 11a5.5 5.5 0 1 0 0 -11M7.1 14.4C3.6 16.9 1.6 19 2.2 19.9C3.2 21.3 9 18.6 14.6 14.2C19.6 10.2 22.7 5.7 21.8 4.3C21.2 3.4 18.6 4.6 15.6 7.7",
            "Great Dark Spot", "Seen by Voyager 2 in 1989"),
        ("Moons", "M20.5 14.2A8.7 8.7 0 1 1 9.8 3.5A7 7 0 0 0 20.5 14.2Z", "Triton", "2,707 km across, orbiting backwards"),
        ("Saved", "M6.5 4.5a1.5 1.5 0 0 1 1.5 -1.5h8a1.5 1.5 0 0 1 1.5 1.5v16l-5.5 -4l-5.5 4z", "On your list", "Neptune, the only planet so far"),
    ];

    private readonly AbsoluteLayout page = new() { IsClippedToBounds = true };
    private readonly Image planet = new() { Aspect = Aspect.Fill };
    private readonly Label heading = new() { Text = "Neptune", FontSize = 64, FontAttributes = FontAttributes.Bold };
    private readonly Label place = new() { Text = "Eighth from the Sun", FontSize = 20 };
    private readonly Label clarityLabel = new() { FontSize = 15, WidthRequest = 84, VerticalOptions = LayoutOptions.Center };
    private readonly Slider clarity = new() { Minimum = -1, Maximum = 1, WidthRequest = 120, VerticalOptions = LayoutOptions.Center };
    private readonly Label darkLabel = new() { Text = "Dark", FontSize = 15, VerticalOptions = LayoutOptions.Center };
    private readonly Switch dark = new() { IsToggled = true, VerticalOptions = LayoutOptions.Center };
    private readonly Label cardTitle = new() { FontSize = 22, FontAttributes = FontAttributes.Bold };
    private readonly Label cardLine = new() { FontSize = 16 };
    private readonly List<(Microsoft.Maui.Controls.Shapes.Path Icon, Label Label)> items = [];
    // The MAUI package has no tab selector: the pill is a plain translucent shape on the glass.
    private readonly Border pill = new() { StrokeThickness = 0, StrokeShape = new RoundRectangle { CornerRadius = 31 }, HorizontalOptions = LayoutOptions.Start, Margin = 5 };
    private readonly GlassSurface card, bar;
    private readonly GlassBackdrop backdrop;
    private uint lastCapture;
    private int selected;

    public PlanetPage()
    {
        // The page: what the glass refracts. The glass sits outside it, over it.
        page.Add(planet);
        AbsoluteLayout.SetLayoutBounds(heading, new Rect(26, 72, AbsoluteLayout.AutoSize, AbsoluteLayout.AutoSize)); page.Add(heading);
        AbsoluteLayout.SetLayoutBounds(place, new Rect(28, 156, AbsoluteLayout.AutoSize, AbsoluteLayout.AutoSize)); page.Add(place);
        backdrop = new GlassBackdrop(page, Colors.Black);

        card = new GlassSurface
        {
            Backdrop = backdrop, Radius = 28, Margin = new Thickness(28, 330, 28, 0), HeightRequest = 100, VerticalOptions = LayoutOptions.Start, Padding = new Thickness(24, 0),
            Content = new VerticalStackLayout { Spacing = 4, VerticalOptions = LayoutOptions.Center, Children = { cardTitle, cardLine } },
        };
        var tabs = new Grid { ColumnDefinitions = [new(GridLength.Star), new(GridLength.Star), new(GridLength.Star)] };
        Grid.SetColumnSpan(pill, Tabs.Length); tabs.Add(pill);
        for (var i = 0; i < Tabs.Length; i++) tabs.Add(Tab(i), i);
        bar = new GlassSurface { Backdrop = backdrop, Radius = 36, Margin = 28, HeightRequest = 72, VerticalOptions = LayoutOptions.End, Content = tabs };
        var controls = new HorizontalStackLayout { Margin = new Thickness(28, 200, 28, 0), VerticalOptions = LayoutOptions.Start, Spacing = 8, Children = { clarityLabel, clarity, darkLabel, dark } };
        Content = new Grid { Children = { page, card, bar, controls } };

        clarity.ValueChanged += (_, _) => ShowClarity();
        dark.Toggled += (_, _) => ShowTheme();
        page.SizeChanged += (_, _) => AbsoluteLayout.SetLayoutBounds(planet, new Rect(Math.Max(270, page.Width * .66) - PlanetSize / 2, PlanetTop, PlanetSize, PlanetSize));
        tabs.SizeChanged += (_, _) => { pill.WidthRequest = Math.Max(0, tabs.Width / Tabs.Length - 10); pill.TranslationX = PillAt(selected); };
        // The picture loads by itself: capture the page again once it is there.
        planet.PropertyChanged += async (_, e) =>
        {
            if (e.PropertyName != nameof(Image.IsLoading) || planet.IsLoading) return;
            await Task.Delay(50);
            await backdrop.RefreshAsync();
        };
        // One logcat line (tag DOTNET) per capture: what device checks look for.
        backdrop.Changed += (_, _) =>
        {
            if (backdrop.Image is not { } image || image.UniqueId == lastCapture) return;
            lastCapture = image.UniqueId;
            Console.WriteLine($"LiquidGlass backdrop {image.Width}x{image.Height} at {backdrop.Scale:0.###} px/unit");
        };
        ShowTheme(); ShowClarity();

        double PillAt(int index) => tabs.Width / Tabs.Length * index;
        View Tab(int index)
        {
            var icon = new Microsoft.Maui.Controls.Shapes.Path
            {
                Data = (Geometry?)new PathGeometryConverter().ConvertFromInvariantString(Tabs[index].Icon), StrokeThickness = 1.8,
                StrokeLineCap = PenLineCap.Round, StrokeLineJoin = PenLineJoin.Round, WidthRequest = 24, HeightRequest = 24, HorizontalOptions = LayoutOptions.Center,
            };
            var label = new Label { Text = Tabs[index].Label, FontSize = 12.5, FontAttributes = FontAttributes.Bold, HorizontalOptions = LayoutOptions.Center };
            items.Add((icon, label));
            var cell = new Grid { BackgroundColor = Colors.Transparent, Children = { new VerticalStackLayout { Spacing = 4, VerticalOptions = LayoutOptions.Center, Children = { icon, label } } } };
            cell.GestureRecognizers.Add(new TapGestureRecognizer { Command = new Command(() => Select(index)) });
            SemanticProperties.SetDescription(cell, Tabs[index].Label);
            return cell;
        }
        void Select(int index)
        {
            selected = index;
            new Animation(x => pill.TranslationX = x, pill.TranslationX, PillAt(index)).Commit(pill, "select", length: 250, easing: Easing.CubicOut);
            ShowTab();
        }
    }

    private Color OnGlass => dark.IsToggled ? Colors.White : Color.FromArgb("#101820");

    private void ShowClarity()
    {
        clarityLabel.Text = $"Clarity {Math.Round(clarity.Value, 1) + 0:0.0}";
        card.Clarity = bar.Clarity = clarity.Value;
    }

    private void ShowTab()
    {
        (_, _, cardTitle.Text, cardLine.Text) = Tabs[selected];
        var accent = Color.FromArgb(dark.IsToggled ? "#8FD0FF" : "#0A46A0");
        for (var i = 0; i < items.Count; i++)
        {
            items[i].Icon.Stroke = new SolidColorBrush(i == selected ? accent : OnGlass);
            items[i].Label.TextColor = i == selected ? accent : OnGlass;
        }
    }

    private void ShowTheme()
    {
        var isDark = dark.IsToggled;
        page.BackgroundColor = BackgroundColor = Color.FromArgb(isDark ? "#05060B" : "#DBE3E6");
        heading.TextColor = clarityLabel.TextColor = darkLabel.TextColor = Color.FromArgb(isDark ? "#F6EFE6" : "#101820");
        place.TextColor = Color.FromArgb(isDark ? "#B9AEA2" : "#44505A");
        cardTitle.TextColor = cardLine.TextColor = OnGlass;
        card.Dark = bar.Dark = isDark;
        pill.BackgroundColor = OnGlass.WithAlpha(.14f);
        var png = Picture(isDark ? "neptune-dark.webp" : "neptune-light.webp");
        planet.Source = ImageSource.FromStream(() => new MemoryStream(png));
        ShowTab();
    }

    // The WebP pictures of docs/assets/planets as PNG, which every platform's Image reads.
    private static byte[] Picture(string name)
    {
        using var file = typeof(PlanetPage).Assembly.GetManifestResourceStream(name) ?? throw new InvalidOperationException($"{name} is not embedded");
        using var image = SKImage.FromEncodedData(file);
        using var png = image.Encode(SKEncodedImageFormat.Png, 100);
        return png.ToArray();
    }
}

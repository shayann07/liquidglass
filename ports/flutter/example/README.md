# The liquiglass example

Neptune behind a glass card and a glass bar: tap the bar and its pill moves, drag the slider and all of the glass gets clearer or more
solid, switch between dark and light. The code is [`lib/planet_page.dart`](lib/planet_page.dart).

```sh
flutter run                                  # an Android device or emulator, with Impeller
flutter run --dart-define=PAGE=list          # the test page: glass over a scrolling list
flutter run --profile --dart-define=PAGE=list --dart-define=FRAME_LOG=true   # and its frame times; GLASS=false leaves the glass out
```

The two pictures in `assets/planets` are in the
[repository](https://github.com/shayann07/liquidglass/tree/main/ports/flutter/example/assets/planets) and not in the published package:
run the example from there. The pill is a plain translucent shape, because the package has no tab selector.

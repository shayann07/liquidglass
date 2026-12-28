// Apache-2.0. A scrolling page under live Liquid Glass: a toolbar card and a dark bar refract the list
// as it moves. `flutter run` on an Android device or emulator (Impeller).
//
// To time frames: `--dart-define=FRAME_LOG=true` prints one line per frame, and
// `--dart-define=GLASS=false` draws the same page without the two glass surfaces.
import 'dart:ui' show FramePhase;

// Flutter's own Material library, so that the example also resolves on the lowest Flutter the package accepts;
// its successor, package:material_ui, needs a newer one.
// ignore: deprecated_member_use
import 'package:flutter/material.dart';
import 'package:flutter/scheduler.dart';
import 'package:liquiglass/liquiglass.dart';

void main() {
  WidgetsFlutterBinding.ensureInitialized();
  LiquidGlass.ensureInitialized();
  if (const bool.fromEnvironment('FRAME_LOG')) _logFrames();
  runApp(
    const MaterialApp(debugShowCheckedModeBanner: false, home: GlassDemo()),
  );
}

const _glass = bool.fromEnvironment('GLASS', defaultValue: true);

/// One line per frame, from Flutter's own timings. Times are in microseconds.
void _logFrames() {
  LiquidGlass.ensureInitialized().then((_) {
    // ignore: avoid_print
    print(
      'GLASSINFO glass=$_glass supported=${LiquidGlass.isSupported} loadError=${LiquidGlass.loadError}',
    );
  });
  SchedulerBinding.instance.addTimingsCallback((timings) {
    for (final t in timings) {
      // ignore: avoid_print
      print(
        'FT ${t.frameNumber} ${t.buildDuration.inMicroseconds} ${t.rasterDuration.inMicroseconds} '
        '${t.totalSpan.inMicroseconds} ${t.timestampInMicroseconds(FramePhase.vsyncStart)} '
        '${t.timestampInMicroseconds(FramePhase.rasterFinish)}',
      );
    }
  });
}

/// A glass surface, or with `GLASS=false` its child alone, at the same place and size.
Widget _surface({
  required double radius,
  bool dark = false,
  required Widget child,
}) => _glass
    ? GlassSurface(
        radius: radius,
        dark: dark,
        light: const Offset(0, -1),
        child: child,
      )
    : child;

const _bands = [
  Color(0xFFE35D6A),
  Color(0xFF4C8DF6),
  Color(0xFF3CC47C),
  Color(0xFFF2B33D),
  Color(0xFF9B6CF6),
];

class GlassDemo extends StatelessWidget {
  const GlassDemo({super.key, this.scroll});
  final ScrollController? scroll;

  @override
  Widget build(BuildContext context) {
    final padding = MediaQuery.paddingOf(context);
    return Scaffold(
      backgroundColor: const Color(0xFFF6F3F8),
      body: Stack(
        children: [
          ListView.builder(
            controller: scroll,
            padding: EdgeInsets.only(top: padding.top + 120, bottom: 140),
            itemCount: 40,
            itemBuilder: (context, i) => Container(
              height: 92,
              margin: const EdgeInsets.symmetric(horizontal: 16, vertical: 6),
              decoration: BoxDecoration(
                borderRadius: BorderRadius.circular(18),
                gradient: LinearGradient(
                  colors: [_bands[i % 5], _bands[(i + 2) % 5]],
                ),
              ),
              padding: const EdgeInsets.all(16),
              child: Text(
                'Row $i — content scrolling under the glass',
                style: const TextStyle(
                  color: Colors.white,
                  fontSize: 18,
                  fontWeight: FontWeight.w600,
                ),
              ),
            ),
          ),
          Positioned(
            left: 16,
            right: 16,
            top: padding.top + 12,
            height: 92,
            child: _surface(
              radius: 28,
              child: const Center(
                child: Text(
                  'Liquid Glass for Flutter',
                  style: TextStyle(
                    fontSize: 20,
                    fontWeight: FontWeight.w700,
                    color: Color(0xFF111111),
                  ),
                ),
              ),
            ),
          ),
          Positioned(
            left: 24,
            right: 24,
            bottom: padding.bottom + 20,
            height: 72,
            child: _surface(
              radius: 36,
              dark: true,
              child: const Row(
                mainAxisAlignment: MainAxisAlignment.spaceEvenly,
                children: [
                  Icon(Icons.home_rounded, color: Colors.white, size: 30),
                  Icon(Icons.search_rounded, color: Colors.white, size: 30),
                  Icon(Icons.person_rounded, color: Colors.white, size: 30),
                ],
              ),
            ),
          ),
        ],
      ),
    );
  }
}

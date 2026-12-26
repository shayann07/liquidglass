// Neptune behind two pieces of Liquid Glass. The glass is liquiglass's own `GlassSurface`, used as its README shows.
import 'dart:math' as math;

import 'package:flutter/material.dart';
import 'package:flutter/services.dart';
import 'package:liquiglass/liquiglass.dart';

Future<void> main() async {
  WidgetsFlutterBinding.ensureInitialized();
  await LiquidGlass.ensureInitialized();
  // Without Impeller GlassSurface draws a frosted stand-in, so say which one this run shows.
  debugPrint('GLASSINFO supported=${LiquidGlass.isSupported} loadError=${LiquidGlass.loadError}');
  await SystemChrome.setPreferredOrientations([DeviceOrientation.portraitUp]);
  await SystemChrome.setEnabledSystemUIMode(SystemUiMode.immersiveSticky);
  runApp(const MaterialApp(debugShowCheckedModeBanner: false, home: Neptune()));
}

const _ground = Color(0xFF05060B);
const _ink = Color(0xFFF6EFE6);
const _quiet = Color(0xFFB9AEA2);
const _accent = Color(0xFF8AB8FF);
const _margin = 28.0;

class Neptune extends StatelessWidget {
  const Neptune({super.key});

  @override
  Widget build(BuildContext context) {
    final height = MediaQuery.sizeOf(context).height;
    const planet = 760.0;
    return Scaffold(
      backgroundColor: _ground,
      body: Stack(children: [
        Positioned(
          left: 270 - planet / 2,
          top: height * 0.716 - planet / 2,
          width: planet,
          height: planet,
          child: Image.asset('assets/neptune.png', filterQuality: FilterQuality.high),
        ),
        const Positioned(
          left: _margin,
          top: 84,
          child: Column(crossAxisAlignment: CrossAxisAlignment.start, children: [
            Text('Neptune',
                style: TextStyle(color: _ink, fontSize: 68, height: 1.05, fontWeight: FontWeight.w700, letterSpacing: -2.5)),
            SizedBox(height: 10),
            Text('Eighth from the Sun', style: TextStyle(color: _quiet, fontSize: 20, letterSpacing: 0)),
          ]),
        ),
        Positioned(
          left: _margin,
          right: _margin,
          top: height * 0.341,
          height: 100,
          child: const GlassSurface(
            radius: 28,
            tintAmount: 62,
            dark: true,
            child: Padding(
              padding: EdgeInsets.symmetric(horizontal: 24),
              child: Column(
                mainAxisAlignment: MainAxisAlignment.center,
                crossAxisAlignment: CrossAxisAlignment.start,
                children: [
                  Text('Great Dark Spot',
                      style: TextStyle(color: Colors.white, fontSize: 22, fontWeight: FontWeight.w700, letterSpacing: -0.3)),
                  SizedBox(height: 4),
                  Text('Seen by Voyager 2 in 1989', style: TextStyle(color: Color(0xE6FFFFFF), fontSize: 16, letterSpacing: 0)),
                ],
              ),
            ),
          ),
        ),
        const Positioned(
          left: _margin,
          right: _margin,
          bottom: _margin,
          height: 72,
          child: GlassSurface(
            radius: 36,
            tintAmount: 62,
            dark: true,
            child: Row(children: [
              _Item('Planets', _Glyph.planet, selected: true),
              _Item('Moons', _Glyph.moon),
              _Item('Saved', _Glyph.saved),
            ]),
          ),
        ),
      ]),
    );
  }
}

class _Item extends StatelessWidget {
  const _Item(this.label, this.glyph, {this.selected = false});
  final String label;
  final _Glyph glyph;
  final bool selected;

  @override
  Widget build(BuildContext context) {
    final color = selected ? _accent : Colors.white;
    return Expanded(
      child: Container(
        margin: const EdgeInsets.all(5),
        // An ordinary translucent pill: the Flutter port has no tab selector of its own.
        decoration: selected ? const ShapeDecoration(color: Color(0x24FFFFFF), shape: StadiumBorder()) : null,
        child: Column(mainAxisAlignment: MainAxisAlignment.center, children: [
        CustomPaint(size: const Size.square(26), painter: _GlyphPainter(glyph, color)),
        const SizedBox(height: 4),
        Text(label,
            style: TextStyle(color: color, fontSize: 12.5, fontWeight: selected ? FontWeight.w700 : FontWeight.w500)),
        ]),
      ),
    );
  }
}

enum _Glyph { planet, moon, saved }

/// Plain stroked icons on a 24-unit grid.
class _GlyphPainter extends CustomPainter {
  const _GlyphPainter(this.glyph, this.color);
  final _Glyph glyph;
  final Color color;

  @override
  void paint(Canvas canvas, Size size) {
    canvas.scale(size.width / 24);
    final stroke = Paint()
      ..style = PaintingStyle.stroke
      ..strokeWidth = 1.8
      ..strokeCap = StrokeCap.round
      ..strokeJoin = StrokeJoin.round
      ..isAntiAlias = true
      ..color = color;
    switch (glyph) {
      case _Glyph.planet:
        canvas.drawCircle(const Offset(12, 12), 5.4, stroke);
        canvas.translate(12, 12);
        canvas.rotate(-22 * math.pi / 180);
        // The ring, open where it passes behind the planet.
        canvas.drawArc(const Rect.fromLTRB(-10.8, -3.6, 10.8, 3.6), -56 * math.pi / 180, 292 * math.pi / 180, false, stroke);
      case _Glyph.moon:
        canvas.drawPath(
            Path()
              ..moveTo(20, 14.4)
              ..arcToPoint(const Offset(9.6, 4), radius: const Radius.circular(8.4), largeArc: true)
              ..arcToPoint(const Offset(20, 14.4), radius: const Radius.circular(8), clockwise: false)
              ..close(),
            stroke);
      case _Glyph.saved:
        canvas.drawPath(
            Path()
              ..moveTo(6, 5.5)
              ..arcToPoint(const Offset(8, 3.5), radius: const Radius.circular(2))
              ..lineTo(16, 3.5)
              ..arcToPoint(const Offset(18, 5.5), radius: const Radius.circular(2))
              ..lineTo(18, 20.5)
              ..lineTo(12, 16.4)
              ..lineTo(6, 20.5)
              ..close(),
            stroke);
    }
  }

  @override
  bool shouldRepaint(_GlyphPainter old) => old.glyph != glyph || old.color != color;
}

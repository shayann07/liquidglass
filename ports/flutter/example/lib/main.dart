// Apache-2.0. A planet under live Liquid Glass (planet_page.dart). `flutter run` on an Android device or emulator
// (Impeller).
//
// To time frames: `--dart-define=PAGE=list` shows a scrolling list under glass instead (list_page.dart), and
// `--dart-define=FRAME_LOG=true` prints one line per frame.
import 'dart:ui' show FramePhase;

// Flutter's own Material library, so that the example also resolves on the lowest Flutter the package accepts;
// its successor, package:material_ui, needs a newer one.
// ignore: deprecated_member_use
import 'package:flutter/material.dart';
import 'package:flutter/scheduler.dart';
import 'package:liquiglass/liquiglass.dart';

import 'list_page.dart';
import 'planet_page.dart';

void main() {
  WidgetsFlutterBinding.ensureInitialized();
  LiquidGlass.ensureInitialized();
  if (const bool.fromEnvironment('FRAME_LOG')) _logFrames();
  runApp(
    const MaterialApp(
      debugShowCheckedModeBanner: false,
      home: _page == 'list' ? ListPage() : PlanetPage(),
    ),
  );
}

const _page = String.fromEnvironment('PAGE');

/// One line per frame, from Flutter's own timings. Times are in microseconds.
void _logFrames() {
  LiquidGlass.ensureInitialized().then((_) {
    // ignore: avoid_print
    print(
      'GLASSINFO glass=${const bool.fromEnvironment('GLASS', defaultValue: true)} '
      'supported=${LiquidGlass.isSupported} loadError=${LiquidGlass.loadError}',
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

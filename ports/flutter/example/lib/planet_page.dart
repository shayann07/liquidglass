// Apache-2.0. Neptune under Liquid Glass: a card and a bar of glass over an ordinary page, one slider for how clear they are, and
// dark and light. `GlassSurface` refracts whatever is painted behind it, so the page needs no preparation.
import 'dart:math' as math;

// Flutter's own Material library, as in main.dart.
// ignore: deprecated_member_use
import 'package:flutter/material.dart';
import 'package:flutter/services.dart';
import 'package:liquiglass/liquiglass.dart';

/// The bar's tabs, each with what the card says while it is selected.
const _tabs = [
  (
    label: 'Planets',
    icon: Icons.public,
    title: 'Great Dark Spot',
    line: 'Seen by Voyager 2 in 1989',
  ),
  (
    label: 'Moons',
    icon: Icons.nightlight_outlined,
    title: 'Triton',
    line: '2,707 km across, orbiting backwards',
  ),
  (
    label: 'Saved',
    icon: Icons.bookmark_border,
    title: 'On your list',
    line: 'Neptune, the only planet so far',
  ),
];

class PlanetPage extends StatefulWidget {
  const PlanetPage({super.key});

  @override
  State<PlanetPage> createState() => _PlanetPageState();
}

class _PlanetPageState extends State<PlanetPage> {
  bool _dark = true;
  double _clarity = 0;
  int _selected = 0;

  Color get _ink => _dark ? const Color(0xFFF6EFE6) : const Color(0xFF101820);
  Color get _quiet => _dark ? const Color(0xFFB9AEA2) : const Color(0xFF44505A);
  Color get _onGlass => _dark ? Colors.white : const Color(0xFF101820);
  Color get _accent =>
      _dark ? const Color(0xFF8FD0FF) : const Color(0xFF0A46A0);

  @override
  Widget build(BuildContext context) {
    final MediaQueryData(:size, :padding) = MediaQuery.of(context);
    const planet = 760.0, margin = 28.0;
    final width = math.min(size.width - 2 * margin, 440.0);
    return AnnotatedRegion<SystemUiOverlayStyle>(
      value: _dark ? SystemUiOverlayStyle.light : SystemUiOverlayStyle.dark,
      child: Scaffold(
        backgroundColor: _dark
            ? const Color(0xFF05060B)
            : const Color(0xFFDBE3E6),
        body: Stack(
          children: [
            Positioned(
              left: math.max(270, size.width * 0.66) - planet / 2,
              top: 280,
              width: planet,
              height: planet,
              child: Image.asset(
                'assets/planets/neptune-${_dark ? 'dark' : 'light'}.webp',
                gaplessPlayback: true,
                excludeFromSemantics: true,
              ),
            ),
            Positioned(left: margin, top: 72, child: _heading()),
            Positioned(left: margin, top: 212, width: 320, child: _controls()),
            Positioned(left: margin, top: 330, width: width, child: _card()),
            Positioned(
              left: (size.width - width) / 2,
              bottom: math.max(margin, padding.bottom + 12),
              width: width,
              height: 72,
              child: _bar(),
            ),
          ],
        ),
      ),
    );
  }

  Widget _heading() => Column(
    crossAxisAlignment: CrossAxisAlignment.start,
    children: [
      Text(
        'Neptune',
        style: TextStyle(
          color: _ink,
          fontSize: 68,
          height: 1.05,
          fontWeight: FontWeight.w700,
          letterSpacing: -2.5,
        ),
      ),
      const SizedBox(height: 10),
      Text('Eighth from the Sun', style: TextStyle(color: _quiet, fontSize: 20)),
    ],
  );

  /// One number for all of the glass on the page, and the theme.
  Widget _controls() => Row(
    children: [
      SizedBox(
        width: 88,
        child: Text(
          'Clarity ${_clarity.toStringAsFixed(1)}',
          style: TextStyle(color: _ink, fontSize: 15),
        ),
      ),
      Expanded(
        child: Slider(
          value: _clarity,
          min: -1,
          divisions: 20,
          activeColor: _accent,
          label: 'Clarity',
          onChanged: (value) => setState(() => _clarity = value),
        ),
      ),
      Text('Dark', style: TextStyle(color: _ink, fontSize: 15)),
      Switch(
        value: _dark,
        activeTrackColor: _accent,
        onChanged: (value) => setState(() => _dark = value),
      ),
    ],
  );

  Widget _card() => GlassSurface(
    radius: 28,
    dark: _dark,
    clarity: _clarity,
    child: Padding(
      padding: const EdgeInsets.symmetric(horizontal: 24, vertical: 22),
      child: Column(
        crossAxisAlignment: CrossAxisAlignment.start,
        children: [
          Text(
            _tabs[_selected].title,
            style: TextStyle(
              color: _onGlass,
              fontSize: 22,
              fontWeight: FontWeight.w700,
            ),
          ),
          const SizedBox(height: 4),
          Text(
            _tabs[_selected].line,
            style: TextStyle(color: _onGlass, fontSize: 16),
          ),
        ],
      ),
    ),
  );

  Widget _bar() => GlassSurface(
    radius: 36,
    dark: _dark,
    clarity: _clarity,
    child: Stack(
      children: [
        // The package has no tab selector: the pill is a plain translucent shape on the glass.
        AnimatedAlign(
          alignment: Alignment(_selected - 1.0, 0),
          duration: MediaQuery.disableAnimationsOf(context)
              ? Duration.zero
              : const Duration(milliseconds: 250),
          curve: Curves.easeOutCubic,
          child: FractionallySizedBox(
            widthFactor: 1 / _tabs.length,
            heightFactor: 1,
            child: Padding(
              padding: const EdgeInsets.all(5),
              child: DecoratedBox(
                decoration: ShapeDecoration(
                  color: _onGlass.withValues(alpha: 0.14),
                  shape: const StadiumBorder(),
                ),
              ),
            ),
          ),
        ),
        Row(
          crossAxisAlignment: CrossAxisAlignment.stretch,
          children: [for (var i = 0; i < _tabs.length; i++) _tab(i)],
        ),
      ],
    ),
  );

  Widget _tab(int index) {
    final color = index == _selected ? _accent : _onGlass;
    return Expanded(
      child: Semantics(
        button: true,
        selected: index == _selected,
        child: GestureDetector(
          behavior: HitTestBehavior.opaque,
          onTap: () => setState(() => _selected = index),
          child: Column(
            mainAxisAlignment: MainAxisAlignment.center,
            children: [
              Icon(_tabs[index].icon, color: color, size: 26),
              const SizedBox(height: 3),
              Text(
                _tabs[index].label,
                textScaler: TextScaler.noScaling,
                style: TextStyle(
                  color: color,
                  fontSize: 12.5,
                  fontWeight: FontWeight.w600,
                ),
              ),
            ],
          ),
        ),
      ),
    );
  }
}

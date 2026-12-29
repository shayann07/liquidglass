// Apache-2.0. The ported Calm selector against trajectories exported by the Kotlin controller.
import test from 'node:test';
import assert from 'node:assert/strict';
import {readFile} from 'node:fs/promises';
import {CalmSelectorController, calmSelectorBar, centreOf, nearestTab, createCalmNavigation, rimPulseAt, CALM_SELECTOR_SPEC} from './selector.mjs';

const fixture = JSON.parse(await readFile(new URL('./fixtures/selector-calm.json', import.meta.url), 'utf8'));
const MODES = {Rest: 'rest', TapTransit: 'tap', PressPending: 'pending', Held: 'held', Released: 'released'};
const field = name => fixture.frameFields.indexOf(name);
const bar = () => {
  const b = fixture.bar;
  return calmSelectorBar({width: b.width, height: b.height, count: b.count, inset: b.inset,
    pillWidth: b.pillWidth, pillInset: b.pillInset, density: b.density});
};

/** Positions in px; shape and optics in their own units. Float32 (Kotlin) against float64 here. */
// formation 5e-4: the still-release fade (omega 100, #106) amplifies float32/float64 drift.
const TOLERANCE = {cx: .05, cy: .05, left: .05, right: .05, top: .05, bottom: .05, formation: 5e-4,
  transit: 1e-3, heldTravel: 1e-4, a0: 1e-4, a1: 1e-4, a2: 1e-4, a3: 1e-4, spine: .05, radius: .05, band: .05, tapFormed: 0};

for (const scenario of fixture.scenarios) {
  test(`Calm selector matches Kotlin: ${scenario.name}`, () => {
    const c = new CalmSelectorController();
    c.attach(bar());
    const rest = scenario.calls.find(call => call[1] === 'rest');
    c.snapToRest(rest ? rest[2] : 0);
    let next = 0;
    const worst = {};
    for (const frame of scenario.frames) {
      const tf = frame[field('t')];
      while (next < scenario.calls.length && scenario.calls[next][0] <= tf) {
        const [t, op, ...a] = scenario.calls[next++];
        if (op === 'down') c.pointerDown(a[0], a[1], t, true);
        else if (op === 'move') c.pointerMove(a[0], a[1], t);
        else if (op === 'drag') c.beginDrag(a[0], a[1]);
        else if (op === 'retarget') c.retarget(a[0]);
        else if (op === 'up') c.pointerUp(a[0]);
      }
      c.advanceFrameTo(tf);
      const e = c.extents(), f = c.frame;
      const ours = {cx: c.centreX, cy: c.centreY, formation: c.formation, transit: c.transitAppearance,
        heldTravel: c.heldTravel, left: e.left, right: e.right, top: e.top, bottom: e.bottom,
        a0: f.a[0], a1: f.a[1], a2: f.a[2], a3: f.a[3], spine: f.spine, radius: f.radius, band: f.band(), tapFormed: c.tapFormed ? 1 : 0};
      assert.equal(c.mode, MODES[frame[field('mode')]], `${scenario.name} t=${tf} mode`);
      for (const [key, tol] of Object.entries(TOLERANCE)) {
        const error = Math.abs(ours[key] - frame[field(key)]);
        worst[key] = Math.max(worst[key] ?? 0, error);
        assert.ok(error <= tol, `${scenario.name} t=${tf} ${key}: ${ours[key]} vs ${frame[field(key)]}`);
      }
    }
  });
}

test('navigation: a tap selects the tab under the finger and settles there', () => {
  const selected = [];
  const nav = createCalmNavigation({bar: bar(), onSelect: i => selected.push(i)});
  nav.down(700, 93, .1); nav.up(700, 93, .16);
  assert.deepEqual(selected, [2]);
  let t = .16;
  while (nav.frame(t) && t < 3) t += 1 / 60;
  assert.ok(t < 2, 'tap never settled');
  assert.ok(Math.abs(nav.state().centreX - nav.controller.bar.inset - 2.5 * nav.controller.bar.slotWidth) < .5);
});

test('navigation: any touch lifts the bar (touchLift), rising in 50 ms and gone 260 ms after the lift', () => {
  const nav = createCalmNavigation({bar: bar()});
  nav.frame(0); assert.equal(nav.state().touch, 0);
  nav.down(700, 93, .1); nav.frame(.125);
  const rising = nav.state().touch;
  assert.ok(rising > 0 && rising < 1, `half-way through the rise: ${rising}`);
  nav.frame(.15); assert.equal(nav.state().touch, 1);
  nav.up(700, 93, .16); nav.frame(.29);
  const falling = nav.state().touch;
  assert.ok(falling > 0 && falling < 1, `half-way through the fall: ${falling}`);
  nav.frame(.42); assert.equal(nav.state().touch, 0);
  // A tap never forms the selector, so only the touch lifts the bar.
  const dark = calmBarMaterial({dark: true, formation: 0, touch: 1}).uLift;
  assert.ok(dark > calmBarMaterial({dark: true}).uLift + 12 / 255, 'dark Calm lifts for a touch');
  assert.ok(calmBarMaterial({dark: false, touch: 1}).uLift > calmBarMaterial({dark: false}).uLift, 'light Calm lifts too (authored)');
});

test('navigation: a tap that commits to another tab pulses the bar rim (#111); holds and same-tab taps do not', () => {
  const run = (script, {selected = 0} = {}) => {
    const nav = createCalmNavigation({bar: bar(), selected});
    const pulses = [];
    for (let t = 0; t < 2; t += 1 / 240) {
      for (const e of script) if (Math.abs(e.time - t) < 1 / 480) nav[e.type](e.x, 93, e.time);
      nav.frame(t); pulses.push(nav.state().rimPulse);
    }
    return pulses;
  };
  // Tab 0 to tab 2: the pulse is 1 at the commit, dips below rest, and has settled before 2 s.
  const tap = run([{type: 'down', x: 700, time: .1}, {type: 'up', x: 700, time: .16}]);
  assert.ok(Math.max(...tap) > .995 && Math.max(...tap) <= 1, `peak ${Math.max(...tap)}`);
  assert.ok(Math.min(...tap) < -.15 && Math.min(...tap) > -.5, `dip ${Math.min(...tap)}`);
  assert.equal(tap[tap.length - 1], 0);
  assert.equal(tap[Math.round(.1 * 240)], 0, 'nothing before the commit');
  // The same tab: no pulse. A hold (past the threshold) that releases without a drag: none either.
  assert.ok(run([{type: 'down', x: 100, time: .1}, {type: 'up', x: 100, time: .16}]).every(p => p === 0), 'same-tab tap');
  assert.ok(run([{type: 'down', x: 700, time: .1}, {type: 'up', x: 700, time: .5}]).every(p => p === 0), 'hold released on another tab');
  // The spring is Compose's (damping .34, stiffness 240): a first zero crossing at about 0.13 s, and decay under 1e-3 by 1.4 s.
  assert.equal(rimPulseAt(0), 1);
  assert.ok(rimPulseAt(.15) < 0 && rimPulseAt(.1) > 0, 'zero crossing near 0.13 s');
  assert.equal(rimPulseAt(1.4), 0);
  assert.equal(rimPulseAt(-1), 0);
  // The material: +15% cubic at the peak, 0.75x below rest, nothing at 0; clear and calm bars scale only the specular.
  const rest = calmBarMaterial({dark: true}).uSpecular;
  assert.ok(Math.abs(calmBarMaterial({dark: true, rimPulse: 1}).uSpecular - rest * 1.15) < 1e-9);
  assert.ok(Math.abs(calmBarMaterial({dark: true, rimPulse: .5}).uSpecular - rest * (1 + .15 * .125)) < 1e-9);
  assert.ok(Math.abs(calmBarMaterial({dark: true, rimPulse: -.2}).uSpecular - rest * .85) < 1e-9);
  assert.equal(calmBarMaterial({dark: true, rimPulse: 5e-4}).uSpecular, rest);
  assert.equal(calmBarMaterial({dark: true, rimPulse: 1}).uLift, calmBarMaterial({dark: true}).uLift);
});

test('material: the pigment tail below 0.45 recovers fuller than the plain fade (#111), and is unchanged from 0.45 up', () => {
  const alpha = transit => calmSelectorMaterial({dark: true, transit}).values.uTint[3];
  const rest = alpha(0);
  assert.ok(rest > 0, 'the dark lens carries tint');
  // At transit .3 the fade is raw .3 + .45 * (u^.38 - u) * (1 - u), u = 2/3: more than .3.
  const u = .3 / .45, fade = .3 + .45 * (u ** .38 - u) * (1 - u);
  assert.ok(fade > .3 + .02);
  assert.ok(Math.abs(alpha(.3) - Math.round(rest * (1 - fade) * 255) / 255) <= 1 / 255 + 1e-9, `tail at .3: ${alpha(.3)} vs ${rest * (1 - fade)}`);
  for (const t of [.45, .6, .8, 1]) assert.ok(Math.abs(alpha(t) - Math.round(rest * (1 - Math.min(t, .95)) * 255) / 255) <= 1 / 255 + 1e-9, `plain at ${t}`);
});

test('bar clarity: 0 is the Calm bar, clear is 1, and only the numbers that move with the Tint Amount change', () => {
  const near = (a, b, label) => assert.ok(Math.abs(a - b) < 1e-6, `${label}: ${a} vs ${b}`);
  // The measured ends (GlassMaterial.measured*): opacity, detail share, |c| and the bow over 255 at clarity 1 and -1.
  const ends = {true: {1: [.401, .663, -.336, 101.6], [-1]: [.703, 0, 0, 49.8]}, false: {1: [.382, .664, .334, 0], [-1]: [.682, 0, 0, 0]}};
  const moves = new Set(['uTint', 'uFineShare', 'uDetailLift', 'uToneCurve', 'uChromaGain', 'uChromaSlope', 'uChromaWeight']);
  for (const dark of [true, false]) {
    const calm = calmBarMaterial({dark});
    near(calm.uTint[3], (dark ? 102 : 127) / 255, 'the regular bar, the lab opacity in 8 bits');
    assert.equal(calm.uWideKernel, 15.5); assert.equal(calm.uDetailCross, 1); assert.equal(calm.uLegibility, 0);
    for (const same of [{clarity: 0}, {clarity: NaN}, {clarity: null}, {clear: false}, {clarity: 0, clear: true}])
      assert.deepEqual(calmBarMaterial({dark, ...same}), calm, JSON.stringify(same));
    assert.deepEqual(calmBarMaterial({dark, clear: true}), calmBarMaterial({dark, clarity: 1}));
    assert.deepEqual(calmBarMaterial({dark, clarity: 4}), calmBarMaterial({dark, clarity: 1}), 'clamped');
    for (const c of [1, -1]) {
      const bar = calmBarMaterial({dark, clarity: c}), [opacity, share, lift, bow] = ends[dark][c];
      near(bar.uTint[3], Math.round(opacity * 255) / 255, 'opacity'); near(bar.uFineShare, share, 'share');
      near(bar.uDetailLift, lift, 'lift'); near(bar.uToneCurve, bow / 255, 'bow');
      for (const key of Object.keys(calm)) if (!moves.has(key)) assert.deepEqual(bar[key], calm[key], key);
    }
    // A step below the regular bar meets it: the numbers of the bar and of clarity are one material.
    const step = calmBarMaterial({dark, clarity: 1e-6});
    for (const key of moves) [step[key]].flat().forEach((x, i) => assert.ok(Math.abs(x - [calm[key]].flat()[i]) < 1e-5, key));
    assert.ok(calmBarMaterial({dark, clarity: .5}).uFineShare > calm.uFineShare && calmBarMaterial({dark, clarity: .5}).uFineShare < .663);
    // The held lift and the rim pulse are the bar's, at any clarity.
    assert.equal(calmBarMaterial({dark, clarity: 1, formation: 1}).uLift, calmBarMaterial({dark, formation: 1}).uLift);
  }
});

test('navigation: a hold-and-drag commits where the finger ends, a fling carries one further', () => {
  const b = bar(), selected = [];
  const nav = createCalmNavigation({bar: b, onSelect: i => selected.push(i)});
  nav.down(155, 93, 0);
  for (let t = .01; t <= .3; t += .01) { nav.move(155, 93, t); nav.frame(t); }
  assert.ok(nav.state().held, 'hold did not form');
  // Slow drag to the middle tab: commits the middle.
  for (let i = 1; i <= 50; i++) { const t = .3 + i * .02; nav.move(155 + 262 * i / 50, 93, t); nav.frame(t); }
  for (let i = 1; i <= 10; i++) { const t = 1.3 + i * .02; nav.move(417, 93, t); nav.frame(t); }
  nav.up(417, 93, 1.52);
  assert.deepEqual(selected, [1]);
  // A fast flick from the middle carries to the last tab.
  nav.down(417, 93, 3);
  for (let i = 1; i <= 15; i++) { const t = 3 + i * .02; nav.move(417, 93, t); nav.frame(t); }
  for (let i = 1; i <= 10; i++) { const t = 3.3 + i * .01; nav.move(417 + 25 * i, 93, t); nav.frame(t); }
  nav.up(667, 93, 3.4);
  assert.deepEqual(selected, [1, 2]);
});

test('navigation: a vertical scroll before the hold cancels without selecting', () => {
  const selected = [];
  const nav = createCalmNavigation({bar: bar(), onSelect: i => selected.push(i)});
  nav.down(417, 93, 0); nav.move(417, 140, .05); nav.up(417, 140, .08);
  assert.deepEqual(selected, []);
  assert.equal(nav.selected, 0);
  // On the selected tab the lens has begun by then; the scroll still wins, and the lens goes.
  const at = bar(), x = centreOf(at, 0), scrolled = createCalmNavigation({bar: at, onSelect: i => selected.push(i)});
  scrolled.down(x, 93, 0);
  for (let t = .01; t < .05; t += .01) scrolled.frame(t);
  scrolled.move(x, 140, .05); scrolled.frame(.05);
  assert.equal(scrolled.state().held, false);
  scrolled.up(x, 140, .08);
  for (let t = .066; t < 1; t += .016) scrolled.frame(t);
  assert.deepEqual(selected, []);
  assert.equal(scrolled.state().held, false); assert.ok(scrolled.state().formation < .01);
});

test('navigation: a cancelled press on the selected tab raises no lens, a tap does and keeps the frames coming', () => {
  const at = bar();
  const pressed = createCalmNavigation({bar: at});
  pressed.down(centreOf(at, 0), 93, 0); pressed.frame(.02); pressed.cancel(.02);
  for (let t = .036; t < 1; t += .016) { pressed.frame(t); assert.equal(pressed.state().held, false); assert.ok(pressed.state().formation < .05); }
  // The lens of a short tap: most of a hold's, and gone again (iOS .75 to .8 of a hold's brightness).
  const short = createCalmNavigation({bar: at});
  short.down(centreOf(at, 0), 93, 0); short.frame(.016); short.up(centreOf(at, 0), 93, .02);
  let peak = 0;
  for (let t = .032; t < 1.5; t += .016) { short.frame(t); peak = Math.max(peak, short.state().formation); }
  assert.ok(peak > .7 && peak < .9, `a tap's lens reaches ${peak}`); assert.ok(short.state().formation < .01);
  const tapped = createCalmNavigation({bar: at, spec: {...CALM_SELECTOR_SPEC, selectedTapSeconds: 1}});
  tapped.down(centreOf(at, 0), 93, 0); tapped.frame(.016); tapped.up(centreOf(at, 0), 93, .02);
  for (let t = .032; t < .98; t += .016) assert.ok(tapped.frame(t), `asleep at ${t}`);
  assert.equal(tapped.state().held, true);
  for (let t = .99; t < 2.5; t += .016) tapped.frame(t);
  assert.equal(tapped.state().held, false); assert.equal(tapped.frame(2.52), false);
});

test('reduced motion snaps to rest and never holds', () => {
  const nav = createCalmNavigation({bar: bar(), motion: false});
  nav.down(700, 93, 0);
  for (let t = .01; t <= .5; t += .01) { nav.move(700, 93, t); nav.frame(t); }
  assert.equal(nav.state().held, false);
  nav.up(700, 93, .5); nav.frame(.52);
  assert.equal(nav.state().formation, 0);
});

// ---- 20 November: hold growth (heldGrowthOmega), the tap end wall's bulge, and the opt-in held shape speed response
const selectorRun = (spec, script) => {
  const c = new CalmSelectorController({...CALM_SELECTOR_SPEC, ...spec});
  c.attach(calmSelectorBar({width: 834, height: 186, count: 3, inset: 24, pillWidth: 285, pillInset: 12, density: 3}));
  c.snapToRest(0);
  return script(c);
};

test('hold growth: Calm forms a hold at 40/s and its body follows at 120/s; zero keeps the old pressure rate (#72 follow-up)', () => {
  assert.equal(CALM_SELECTOR_SPEC.heldFormRiseOmega, 40);
  assert.equal(CALM_SELECTOR_SPEC.heldGrowthOmega, 120);
  // The press is on the selected tab, whose hold starts early (selectedPressSeconds); off here, so the frames below still
  // count from the ordinary hold start and compare the growth alone.
  const hold = spec => selectorRun({selectedPressSeconds: 0, ...spec}, c => {
    c.pointerDown(155, 93, 0, true); c.retarget(0);
    const at = {};
    for (let f = 1; f <= 60; f++) { c.advanceFrameTo(f / 60); if ([10, 12, 15, 30, 60].includes(f)) at[f] = {form: c.formation, p: c.pose.p}; }
    return at;
  });
  const calm = hold({}), old = hold({heldGrowthOmega: 0, heldFormRiseOmega: 26});
  assert.ok(calm[10].p > old[10].p * 5 && calm[12].p > old[12].p * 3, `grows with the formation: ${calm[10].p} ${old[10].p}`);
  assert.ok(calm[10].form > old[10].form && calm[15].form > old[15].form, 'forms faster');
  assert.ok(calm[12].p > .2 && old[12].p < .06, `lens proud of the bar by 200 ms: ${calm[12].p} vs ${old[12].p}`);
  // Once formed (past .98) the rate falls back to pressureOmega: the full hold height is unchanged.
  assert.ok(Math.abs(calm[60].p - old[60].p) < 5e-3 && Math.abs(calm[60].p - hold({heldGrowthOmega: 0})[60].p) < 5e-3, 'same height at rest');
});

test('a flick closes to the resting pill where the tabs are far inside the bar', () => {
  const wide = calmSelectorBar({width: 1200, height: 186, count: 3, inset: 72, pillInset: 12, density: 3});
  for (const target of [0, 2]) {
    const c = new CalmSelectorController(); c.attach(wide);
    c.snapToRest(target); const rest = c.extents().right - c.extents().left;
    c.snapToRest(1);
    const from = 600, stop = target ? 776 : 424;
    c.pointerDown(from, 93, 0, true);
    for (let f = 1; f <= 60; f++) c.advanceFrameTo(f / 120);
    for (let f = 1; f <= 15; f++) { c.pointerMove(from + (stop - from) * f / 15, 93, .5 + f / 120); c.advanceFrameTo(.5 + f / 120); }
    c.pointerUp(target);
    for (let f = 1; f <= 360; f++) c.advanceFrameTo(.625 + f / 120);
    const e = c.extents();
    assert.ok(Math.abs(e.right - e.left - rest) < 1, `tab ${target}: ${e.right - e.left} px wide, resting ${rest}`);
  }
});

test('tap end wall bulge (#70 row 70.2): .20 swells the wall-compressed body; zero keeps the constant-area wall', () => {
  assert.equal(CALM_SELECTOR_SPEC.tapEndWallBulge, .20);
  assert.equal(CALM_SELECTOR_SPEC.tapEndWallReach, .068);
  assert.equal(CALM_SELECTOR_SPEC.tapEndWallKnee, .015);
  const tap = spec => selectorRun(spec, c => {
    c.advanceFrameTo(.1); c.pointerDown(679, 93, .1, true); c.retarget(2); c.pointerUp(2);
    const frames = [];
    for (let f = 1; f < 100; f++) { const time = .1 + f / 240; c.advanceFrameTo(time); frames.push({engaged: c.tapWallEngaged, p: c.pose.p, dx: c.pose.dx}); }
    return frames;
  });
  // Scored on the travel law the bulge was fitted with (tapDistanceLaw off, spine fall 12), where a far tap presses 18 px into
  // the wall. Under Calm's trip-length law the body arrives slowly and the wall takes 2.3 px at most (asserted
  // below), so the bulge has almost nothing to swell there.
  const slotLaw = {tapDistanceLaw: false, tapSpineFallOmega: 12};
  const calm = tap(slotLaw), flat = tap({...slotLaw, tapEndWallBulge: 0});
  const engaged = calm.map((f, i) => i).filter(i => calm[i].engaged);
  assert.ok(engaged.length > 20, 'the wall engages on a far tap to the last tab');
  assert.ok(Math.max(...engaged.map(i => calm[i].p - flat[i].p)) > .01, 'the compressed body is fuller with the bulge');
  assert.ok(calm.every((f, i) => f.engaged || (Math.abs(f.p - flat[i].p) < 1e-9 || engaged.some(j => j < i))), 'nothing differs before the wall engages');
  const own = tap({}), ownFlat = tap({tapEndWallBulge: 0});
  assert.ok(Math.max(...own.map((f, i) => Math.abs(f.p - ownFlat[i].p))) < .005, "Calm's own tap barely meets the wall");
});

test('held shape gate: it gates strain and squeeze by speed, a slow drag barely reshapes the lens, travel is untouched', () => {
  assert.equal(CALM_SELECTOR_SPEC.heldShapeReferenceSpeed, 4);
  assert.equal(CALM_SELECTOR_SPEC.heldShapeSpeedPower, 2);
  const drag = spec => selectorRun(spec, c => {
    c.pointerDown(155, 93, 0, true); c.retarget(0);
    let x = 155;
    for (let f = 1; f <= 144; f++) { const time = f / 120; if (time > .3) { x += 1; c.pointerMove(x, 93, time); } c.advanceFrameTo(time); }
    return {u: c.pose.u, p: c.pose.p, travel: c.travel.value, drive: c.strainDrive.value};
  });
  // Calm's own lens has no travel strain to gate and answers the gate alone.
  assert.equal(CALM_SELECTOR_SPEC.heldTravelStrain, 0);
  assert.equal(CALM_SELECTOR_SPEC.heldShapeGateOnly, true);
  assert.equal(drag({}).drive, 0);
  assert.ok(Math.abs(drag({}).u) < 1e-6 && drag({}).travel > 1e-3, 'a drag never strains it');
  // The gate under the strain and squeeze it was first fitted with (24 November).
  const strained = {heldTravelStrain: .6, heldShapeGateOnly: false, heldShapeReferenceSpeed: 2, heldShapeSpeedPower: 4, squeeze: .47,
    heldHeightOmega: 0};
  const ungated = drag({...strained, heldShapeReferenceSpeed: 0}), gated = drag(strained);
  assert.ok(ungated.travel > 1e-3 && ungated.drive > 1e-3, 'the ungated slow drag strains the lens');
  assert.ok(gated.drive < ungated.drive / 10, 'the gate leaves a slow drag almost unstrained');
  assert.ok(gated.p > ungated.p, 'and almost unsqueezed');
  assert.equal(gated.travel, ungated.travel, 'travel keeps the ungated speed term');
  const open = drag({...strained, heldShapeReferenceSpeed: 1e-3});
  assert.ok(Math.abs(open.drive - ungated.drive) < 1e-6 && Math.abs(open.p - ungated.p) < 1e-6, 'a gate far below the drag speed is no gate');
  assert.ok(drag({...strained, heldShapeReferenceSpeed: 2, heldShapeSpeedPower: 2}).drive > gated.drive, 'a lower exponent opens the gate sooner');
});

// ---- material: the Compose Calm selector's own uniforms (GlassSelectorPortMaterialTest)
import {calmSelectorMaterial, calmBarMaterial} from './selector-material.mjs';
import {createGlassPainter} from './painter.mjs';
import CanvasKitInit from 'canvaskit-wasm';

const material = JSON.parse(await readFile(new URL('./fixtures/selector-material.json', import.meta.url), 'utf8'));

// ---- #103: a released hold keeps its lens identity and drains on separate rim and fill curves
// (GlassPhoneLandingSequenceTest.aStillReleaseLosesItsGlassAsQuicklyAsIos27; same bounds).
test('held-lens release: formation, rim and fill fall on their own curves (#103)', () => {
  const b = bar(), c = new CalmSelectorController();
  c.attach(b); c.snapToRest(0);
  c.pointerDown(centreOf(b, 0), b.height / 2, 0, true);
  for (let t = 1 / 60; t <= .6 + 1e-9; t += 1 / 60) c.advanceFrameTo(t);
  assert.ok(c.isHeld && c.formation > .99 && c.holdFormed && !c.holdReleasing);
  c.pointerUp(0);
  c.advanceFrameTo(.625);
  assert.ok(c.formation > .72 && c.formation < .84, `formation 25 ms after the lift: ${c.formation}`);
  assert.ok(c.holdRim > .46 && c.holdRim < .60, `rim weight 25 ms after the lift: ${c.holdRim}`);
  assert.ok(c.holdFormed && c.holdReleasing && c.holdLook > c.formation, 'the lens keeps its identity, its fill drains slower');
  c.advanceFrameTo(.665);
  assert.ok(c.formation > .26 && c.formation < .38, `formation 65 ms after the lift: ${c.formation}`);
  assert.ok(c.holdRim < .12, `rim still active 65 ms after the lift: ${c.holdRim}`);
  c.advanceFrameTo(.71);
  assert.ok(c.formation < .12 && c.holdRim < .02, `110 ms after the lift: ${c.formation} ${c.holdRim}`);
  c.advanceFrameTo(.77);
  assert.ok(c.formation < .02, `170 ms after the lift: ${c.formation}`);
  assert.ok(!c.isIdle, 'still settling its fill: the frame loop must not sleep');
  for (let t = .77 + 1 / 60; t < 1.2; t += 1 / 60) c.advanceFrameTo(t);
  assert.ok(!c.holdFormed && !c.holdReleasing && c.holdLook === 0 && c.holdRim === 0 && c.isIdle, 'settles and sleeps');
});

test('material: the ink reaches the rim after a flick, never after a still release (#111)', () => {
  const at = extra => calmSelectorMaterial({dark: true, formation: .9, formedHold: true, holdReleasing: true, heldTravel: .5, ...extra}).values;
  assert.ok(at({flickLanding: true}).inkFoldCorners < 1);
  assert.equal(at({flickLanding: false}).inkFoldCorners, at({}).uFoldCorners);
  assert.equal(at({flickLanding: true}).uFoldCorners, at({}).uFoldCorners, 'the glass itself is unchanged');
});

test('material: a new hold colours the rim of a still dark lens, never its ink (#107)', () => {
  const at = (dark, holdFringe) => calmSelectorMaterial({dark, formation: 1, formedHold: true, holdFringe}).values;
  assert.ok(at(true, .6).uAberration > at(true, 0).uAberration * 1.05);
  assert.equal(at(true, .6).uInkSplit, at(true, 0).uInkSplit);
  assert.equal(at(false, .6).uAberration, at(false, 0).uAberration);
});

test('material: a hold-formed lens keeps its outline tone and sheds its rim on holdRim (#103)', () => {
  const rest = calmSelectorMaterial({dark: true, formation: .4}).values;
  const held = calmSelectorMaterial({dark: true, formation: .4, formedHold: true, holdReleasing: true, holdLook: .7, holdRim: .5}).values;
  const lens = calmSelectorMaterial({dark: true, formation: 1}).values;
  assert.equal(held.uHeldEdgeTone, lens.uHeldEdgeTone, 'dark Calm lens outline tone is the 92/255 of the formed lens');
  assert.ok(Math.abs(lens.uHeldEdgeTone - 92 / 255) < 1e-6);
  assert.ok(held.uHeldEdgeTone > rest.uHeldEdgeTone, 'identity kept through release');
  const full = calmSelectorMaterial({dark: true, formation: 1, formedHold: true}).values;
  assert.ok(Math.abs(held.uAberration - full.uAberration * .5) < 1e-6, 'dispersion scales by holdRim');
  assert.ok(Math.abs(held.uInkSplit - full.uInkSplit * .5) < 1e-6, 'ink split scales with it');
  // Held, not releasing: no rim scaling and the blended outline tone.
  const holding = calmSelectorMaterial({dark: true, formation: .4, formedHold: true, holdLook: .4}).values;
  assert.equal(holding.uAberration, full.uAberration);
  assert.equal(holding.uHeldEdgeTone, rest.uHeldEdgeTone);
  // The fill follows holdLook once it is larger than the formation.
  assert.ok(held.uLift !== rest.uLift || held.uTint.join() !== rest.uTint.join(), 'pigment follows holdLook');
});

test('material: every Kotlin-computed selector material is reproduced', () => {
  let worst = 0;
  for (const s of material.samples) {
    const ours = calmSelectorMaterial({dark: s.dark, formation: s.formation, transit: s.transit, heldTravel: s.heldTravel, formedTap: s.formedTap ?? false});
    assert.ok(Math.abs(ours.uFormation - s.uFormation) <= 1e-6, `uFormation at ${JSON.stringify(s)}`);
    for (const [key, value] of Object.entries(s.values)) {
      const a = [].concat(value), b = [].concat(ours.values[key]);
      assert.equal(b.length, a.length, key);
      a.forEach((x, i) => { const e = Math.abs(x - b[i]); worst = Math.max(worst, e);
        assert.ok(e <= 1e-5, `${key} at f=${s.formation} t=${s.transit} dark=${s.dark}: ${b[i]} vs ${x}`); });
    }
    // The export leaves an outline of strength 0 out; ours must be 0 there too.
    if (!s.values.uOuterContour) assert.equal(ours.values.uOuterContour?.[0] ?? 0, 0);
  }
  assert.ok(material.samples.length >= 96 && worst <= 1e-5);
});

test('material: the lens looks through the bar it sits on', async () => {
  const kit = await CanvasKitInit();
  const w = 360, h = 140, surface = kit.MakeSurface(w, h), canvas = surface.getCanvas();
  const pixels = new Uint8Array(w * h * 4);
  for (let y = 0; y < h; y++) for (let x = 0; x < w; x++) {
    // A dark page, as in the recordings: the bar's lifted glass is what the lens sees.
    const i = (y * w + x) * 4; pixels[i] = x % 24; pixels[i + 1] = y % 24; pixels[i + 2] = (x + y) % 24; pixels[i + 3] = 255;
  }
  const image = kit.MakeImage({width: w, height: h, alphaType: kit.AlphaType.Unpremul, colorType: kit.ColorType.RGBA_8888,
    colorSpace: kit.ColorSpace.SRGB}, pixels, w * 4);
  const painter = createGlassPainter(kit);
  const c = new CalmSelectorController(); c.attach(calmSelectorBar({width: 300, height: 62, count: 3}));
  c.snapToRest(0);
  const rect = {x: 20, y: 40, width: 300, height: 62};
  const read = () => canvas.readPixels(0, 0, {width: w, height: h, colorType: kit.ColorType.RGBA_8888,
    alphaType: kit.AlphaType.Premul, colorSpace: kit.ColorSpace.SRGB});
  try {
    painter.setSource(image);
    canvas.drawImage(image, 0, 0); painter.drawCalmBar(canvas, rect, {dark: true});
    const through = surface.makeImageSnapshot();
    try {
      painter.drawSelector(canvas, rect, {pose: c.render(), formation: 0}, {dark: true, through});
      const seen = read();
      canvas.drawImage(through, 0, 0); painter.drawSelector(canvas, rect, {pose: c.render(), formation: 0}, {dark: true});
      const bare = read();
      const lum = (p, x, y) => { const i = (y * w + x) * 4; return p[i] + p[i + 1] + p[i + 2]; };
      // Inside the resting pill the bar's own glass (lift 45/255) shows through the selector.
      assert.ok([[70, 60], [80, 80], [100, 70]].every(([x, y]) => lum(seen, x, y) > lum(bare, x, y) + 20),
        'the lens did not look through the bar');
      assert.equal(lum(seen, 290, 71), lum(bare, 290, 71), 'the selector changed the far end of the bar');
    } finally { through.delete(); }
  } finally { painter.dispose(); image.delete(); surface.delete(); }
});

test('material: the lens copies its own part of the page, not all of it', async () => {
  const kit = await CanvasKitInit();
  const w = 900, h = 700, surface = kit.MakeSurface(w, h), canvas = surface.getCanvas();
  // Two pages that are the same around the bar and nowhere else.
  const page = far => {
    const pixels = new Uint8Array(w * h * 4);
    for (let y = 0; y < h; y++) for (let x = 0; x < w; x++) {
      const near = x >= 160 && x < 580 && y >= 270 && y < 400;
      pixels.set(near ? [x % 256, y % 256, (x * 3 + y) % 256, 255] : [far, far, far, 255], (y * w + x) * 4);
    }
    return kit.MakeImage({width: w, height: h, alphaType: kit.AlphaType.Opaque, colorType: kit.ColorType.RGBA_8888,
      colorSpace: kit.ColorSpace.SRGB}, pixels, w * 4);
  };
  const pages = [page(0), page(255)], painter = createGlassPainter(kit), c = heldLens(300, 1), made = [];
  const rect = {x: 220, y: 304, width: 300, height: 62}, makeSurface = canvas.makeSurface.bind(canvas);
  canvas.makeSurface = info => { made.push([info.width, info.height]); return makeSurface(info); };
  const draw = (image, at) => {
    painter.setSource(image); canvas.clear(kit.WHITE);
    painter.drawSelector(canvas, at, {pose: c.render(), formation: c.formation}, {dark: false, through: image});
    return canvas.readPixels(0, 0, {width: w, height: h, colorType: kit.ColorType.RGBA_8888, alphaType: kit.AlphaType.Premul,
      colorSpace: kit.ColorSpace.SRGB});
  };
  try {
    assert.deepEqual(draw(pages[0], rect), draw(pages[1], rect), 'the lens read the page beyond its own part');
    assert.equal(made.length, 2);
    for (const [mw, mh] of made) assert.ok(mw <= 300 * 1.4 && mh <= 62 * 2.4, `copied ${mw} x ${mh} of the page`);
    // Half and wholly off the page there is still something to look at.
    for (const at of [{...rect, x: -150, y: -30}, {...rect, x: 780, y: 670}, {...rect, x: 2000, y: 2000}]) assert.doesNotThrow(() => draw(pages[0], at));
  } finally { painter.dispose(); pages.forEach(p => p.delete()); surface.delete(); }
});

test('ink: the selected ink shows only inside the selector', async () => {
  const kit = await CanvasKitInit();
  const w = 360, h = 140, surface = kit.MakeSurface(w, h), canvas = surface.getCanvas();
  const page = new Uint8Array(w * h * 4).fill(10); for (let i = 3; i < page.length; i += 4) page[i] = 255;
  const info = {width: w, height: h, alphaType: kit.AlphaType.Unpremul, colorType: kit.ColorType.RGBA_8888, colorSpace: kit.ColorSpace.SRGB};
  const image = kit.MakeImage(info, page, w * 4);
  // The bar's items in their selected colour: a blue dot at every tab centre, bar-sized, transparent ground.
  const ink = new Uint8Array(300 * 62 * 4);
  for (const cx of [50, 150, 250]) for (let y = 21; y < 41; y++) for (let x = cx - 10; x < cx + 10; x++) ink.set([40, 110, 255, 255], (y * 300 + x) * 4);
  const inkImage = kit.MakeImage({...info, width: 300, height: 62}, ink, 300 * 4);
  const painter = createGlassPainter(kit);
  const c = new CalmSelectorController(); c.attach(calmSelectorBar({width: 300, height: 62, count: 3})); c.snapToRest(0);
  const rect = {x: 20, y: 40, width: 300, height: 62};
  try {
    painter.setSource(image); canvas.drawImage(image, 0, 0);
    painter.drawCalmBar(canvas, rect, {dark: true});
    painter.drawSelector(canvas, rect, {pose: c.render()}, {dark: true});
    painter.drawSelectorInk(canvas, rect, {pose: c.render()}, inkImage, {dark: true});
    const p = canvas.readPixels(0, 0, {...info, alphaType: kit.AlphaType.Premul});
    const at = (x, y) => { const i = (y * w + x) * 4; return [p[i], p[i + 1], p[i + 2]]; };
    const under = at(20 + 50, 40 + 31), beyond = at(20 + 250, 40 + 31);
    assert.ok(under[2] > 200 && under[2] > under[0] + 120, `selected ink missing inside the selector: ${under}`);
    assert.ok(beyond[2] < 120, `selected ink leaked outside the selector: ${beyond}`);
  } finally { painter.dispose(); inkImage.delete(); image.delete(); surface.delete(); }
});

test('set slots (GlassTabBarStyle.slotWidth): WhatsApp measured centres, taps and a drag to the end', () => {
  // 348 x 62 pt at 3x, 71.5 pt slots, a 78 pt pill 4 pt inside: as GlassTabBarGeometryTest.
  const b = calmSelectorBar({width: 1044, height: 186, count: 5, pillWidth: 234, pillInset: 12, density: 3, slotWidth: 214.5});
  const ios = [130, 307, 521.5, 736.25, 913];
  for (let i = 0; i < 5; i++) {
    assert.ok(Math.abs(centreOf(b, i) - ios[i]) <= 2, `centre ${i}: ${centreOf(b, i)}`);
    assert.equal(nearestTab(b, centreOf(b, i)), i);
  }
  assert.equal(centreOf(b, 0), 129); assert.equal(centreOf(b, 4), 915);
  // Unset, the bar is shared out exactly as before.
  const shared = calmSelectorBar({width: 1044, height: 186, count: 5, inset: 18, density: 3});
  assert.ok(Number.isNaN(shared.fixedSlot));
  assert.equal(centreOf(shared, 0), 18 + shared.slotWidth / 2);
  const selected = [];
  const nav = createCalmNavigation({bar: b, selected: 2, onSelect: i => selected.push(i)});
  nav.down(140, 93, .1); nav.up(140, 93, .16);
  assert.deepEqual(selected, [0]);
  let t = .16;
  while (nav.frame(t) && t < 3) t += 1 / 60;
  assert.ok(Math.abs(nav.state().centreX - 129) < .5, `tap landed at ${nav.state().centreX}`);
  nav.select(0);
  nav.down(129, 93, 3); t = 3;
  for (let k = 1; k <= 40; k++) { t = 3 + k / 60; nav.move(129 + k * (915 - 129) / 40, 93, t); nav.frame(t); }
  nav.up(915, 93, t + 1 / 60);
  while (nav.frame(t) && t < 7) t += 1 / 60;
  assert.equal(selected[selected.length - 1], 4);
  assert.ok(Math.abs(nav.state().centreX - 915) < .5, `drag landed at ${nav.state().centreX}`);
});

// ---- 18 October: the owner's device check, ported (lens neck, lens shadow, icons on a hold)
import {lensFuse} from './fuse.mjs';

function heldLens(barW, tab, t = .8) {
  const c = new CalmSelectorController(); const b = calmSelectorBar({width: barW, height: 62, count: 3});
  c.attach(b); c.snapToRest(tab);
  c.pointerDown(centreOf(b, tab), 31, 0, true);
  for (let s = 0; s <= t; s += 1 / 60) c.advanceFrameTo(s);
  return c;
}

test('lensFuse: a held lens takes a neck to the button; a resting or tapped one does not', () => {
  const bar = {width: 300, height: 62}, button = {x: 308, y: 0, width: 62, height: 62};
  assert.equal(lensFuse({bar, button, formation: .3, lensFusion: 36}), null);
  assert.equal(lensFuse({bar, button, formation: 1, lensFusion: 0}), null);
  const f = lensFuse({bar, button, formation: 1, lensFusion: 36});
  assert.deepEqual(f, [308 + 31 - 150, 0, 31, 31, 31, 36]);
  assert.ok(lensFuse({bar, button, formation: .75, lensFusion: 36})[5] < 36, 'the neck grows with formation');
  assert.throws(() => lensFuse({bar, button: {...button, x: NaN}, formation: 1, lensFusion: 36}), RangeError);
});

test('light held lens: its shadow lies below it, none above', async () => {
  const kit = await CanvasKitInit();
  const w = 420, h = 200, surface = kit.MakeSurface(w, h), canvas = surface.getCanvas();
  const page = new Uint8Array(w * h * 4).fill(255);
  const image = kit.MakeImage({width: w, height: h, alphaType: kit.AlphaType.Unpremul, colorType: kit.ColorType.RGBA_8888,
    colorSpace: kit.ColorSpace.SRGB}, page, w * 4);
  const painter = createGlassPainter(kit);
  const c = heldLens(300, 2);
  assert.ok(c.formation > .9, `the hold formed the lens (${c.formation})`);
  const rect = {x: 20, y: 70, width: 300, height: 62};
  const read = () => canvas.readPixels(0, 0, {width: w, height: h, colorType: kit.ColorType.RGBA_8888,
    alphaType: kit.AlphaType.Premul, colorSpace: kit.ColorSpace.SRGB});
  const lum = (p, x, y) => { const i = (y * w + x) * 4; return (p[i] + p[i + 1] + p[i + 2]) / 3; };
  const draw = options => {
    canvas.clear(kit.WHITE); canvas.drawImage(image, 0, 0);
    painter.drawCalmBar(canvas, rect, {dark: false});
    const through = surface.makeImageSnapshot();
    try { painter.drawSelector(canvas, rect, {pose: c.render(), formation: c.formation}, {dark: false, through, ...options}); }
    finally { through.delete(); }
    return read();
  };
  try {
    painter.setSource(image);
    const lit = draw({}), plain = draw({shadow: false});
    const e = c.extents(), x = Math.round(rect.x + (e.left + e.right) / 2);
    const below = Math.round(rect.y + e.bottom + 2), above = Math.round(rect.y + e.top - 6);
    assert.ok(lum(lit, x, below) < lum(plain, x, below) - 5, `no shadow below the lens: ${lum(lit, x, below)} / ${lum(plain, x, below)}`);
    assert.ok(Math.abs(lum(lit, x, above) - lum(plain, x, above)) <= 1, 'the shadow reached above the lens');
    assert.throws(() => draw({fuse: [1, 2, 3]}), RangeError);
  } finally { painter.dispose(); image.delete(); surface.delete(); }
});

test("light held lens: its outline darkens what is on the canvas, the bar's items with it (#104)", async () => {
  const kit = await CanvasKitInit();
  const w = 420, h = 200, surface = kit.MakeSurface(w, h), canvas = surface.getCanvas();
  const image = kit.MakeImage({width: w, height: h, alphaType: kit.AlphaType.Unpremul, colorType: kit.ColorType.RGBA_8888,
    colorSpace: kit.ColorSpace.SRGB}, new Uint8Array(w * h * 4).fill(255), w * 4);
  const painter = createGlassPainter(kit), c = heldLens(300, 1), rect = {x: 60, y: 70, width: 300, height: 62};
  try {
    painter.setSource(image);
    // A green item reaches out from under the lens: the canvas is green where the backdrop is white.
    canvas.clear(kit.Color(0, 200, 0, 1));
    painter.drawSelector(canvas, rect, {pose: c.render(), formation: c.formation}, {dark: false, shadow: false});
    const p = canvas.readPixels(0, 0, {width: w, height: h, colorType: kit.ColorType.RGBA_8888,
      alphaType: kit.AlphaType.Premul, colorSpace: kit.ColorSpace.SRGB});
    const y = Math.round(rect.y + rect.height / 2), row = Array.from({length: w}, (_, x) => [...p.slice((y * w + x) * 4, (y * w + x) * 4 + 3)]);
    const edge = row.findIndex(([r]) => r > 20); // the first pixel the glass itself reaches
    assert.ok(edge > 4, 'the lens is not on this row');
    const outside = row.slice(edge - 3, edge);
    assert.ok(outside.every(([r, , b]) => r <= 20 && b <= 20), `the backdrop shows in the outline: ${JSON.stringify(outside)}`);
    assert.ok(Math.min(...outside.map(([, g]) => g)) < 170, `no outline outside the lens: ${JSON.stringify(outside)}`);
  } finally { painter.dispose(); image.delete(); surface.delete(); }
});

test('dark held lens at the end: its neck fills the gap to the button', async () => {
  const kit = await CanvasKitInit();
  const w = 420, h = 200, surface = kit.MakeSurface(w, h), canvas = surface.getCanvas();
  const page = new Uint8Array(w * h * 4); for (let i = 0; i < page.length; i += 4) page.set([20, 20, 20, 255], i);
  const image = kit.MakeImage({width: w, height: h, alphaType: kit.AlphaType.Unpremul, colorType: kit.ColorType.RGBA_8888,
    colorSpace: kit.ColorSpace.SRGB}, page, w * 4);
  const painter = createGlassPainter(kit);
  const c = heldLens(300, 2), rect = {x: 20, y: 70, width: 300, height: 62};
  const read = () => canvas.readPixels(0, 0, {width: w, height: h, colorType: kit.ColorType.RGBA_8888,
    alphaType: kit.AlphaType.Premul, colorSpace: kit.ColorSpace.SRGB});
  const lum = (p, x, y) => { const i = (y * w + x) * 4; return p[i] + p[i + 1] + p[i + 2]; };
  const draw = fuse => {
    canvas.clear(kit.BLACK); canvas.drawImage(image, 0, 0); painter.drawCalmBar(canvas, rect, {dark: true});
    const through = surface.makeImageSnapshot();
    try { painter.drawSelector(canvas, rect, {pose: c.render(), formation: c.formation}, {dark: true, through, fuse}); }
    finally { through.delete(); }
    return read();
  };
  try {
    painter.setSource(image);
    const fuse = lensFuse({bar: rect, button: {x: rect.width + 8, y: 0, width: 62, height: 62}, formation: c.formation, lensFusion: 36});
    const plain = draw(null), fused = draw(fuse);
    for (const dx of [8, 12]) {
      const x = rect.x + rect.width + dx, y = rect.y + 31;
      assert.ok(lum(fused, x, y) > lum(plain, x, y) + 12, `no neck at ${x}: ${lum(fused, x, y)} / ${lum(plain, x, y)}`);
    }
  } finally { painter.dispose(); image.delete(); surface.delete(); }
});

test('navigation: items share the bar press only on a hold (itemFollow)', () => {
  const b = calmSelectorBar({width: 300, height: 62, count: 3});
  const nav = createCalmNavigation({bar: b, selected: 0});
  nav.down(centreOf(b, 1), 31, 0); nav.frame(.05); nav.up(centreOf(b, 1), 31, .1); nav.frame(.15);
  assert.equal(nav.state().itemFollow, 0, 'a tap moved the items');
  nav.down(centreOf(b, 1), 31, 2);
  for (let t = 2; t <= 2.9; t += 1 / 60) { nav.move(centreOf(b, 1), 31, t); nav.frame(t); }
  assert.ok(nav.state().itemFollow > .9, `a hold did not carry the items (${nav.state().itemFollow})`);
});

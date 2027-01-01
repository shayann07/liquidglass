import {test} from 'node:test';
import assert from 'node:assert/strict';
import {readFile} from 'node:fs/promises';
import CanvasKitInit from 'canvaskit-wasm';
import {createGlassScene, createGlassPainter} from 'liquidglass-skia-preview';
import {CLEAR_LENS, clearLensUniforms} from './material.mjs';
import {compileGlassEffects} from './renderer.mjs';
import {clearMaterialUniforms} from './material.mjs';
import {glassShaderSources} from './shaders.mjs';

const kit = await CanvasKitInit();
const info = (w, h) => ({width: w, height: h, colorType: kit.ColorType.RGBA_8888, alphaType: kit.AlphaType.Premul,
  colorSpace: kit.ColorSpace.SRGB});
function flat(w, h, level, draw) {
  const pixels = new Uint8Array(w * h * 4);
  for (let i = 0; i < pixels.length; i += 4) pixels.set([level, level, level, 255], i);
  const image = kit.MakeImage(info(w, h), pixels, w * 4), surface = kit.MakeSurface(w, h);
  return {image, surface, canvas: surface.getCanvas(), w, h,
    read() { surface.flush(); return surface.getCanvas().readPixels(0, 0, info(w, h)); },
    close() { surface.delete(); image.delete(); }};
}
const at = (b, w, x, y) => b[(y * w + x) * 4];

test('the preset keeps GlassStyle.clearLens\'s authored values', async () => {
  // The Kotlin source is not part of a published port; skip where it is not beside this directory.
  let kotlin;
  try { kotlin = await readFile(new URL('../../liquidglass/src/commonMain/kotlin/com/wexpa/liquidglass/GlassStyle.kt', import.meta.url), 'utf8'); }
  catch (error) { if (error.code === 'ENOENT') return; throw error; }
  const block = kotlin.slice(kotlin.indexOf('fun clearLens('), kotlin.indexOf('fun clearLens(') + 1200);
  const number = name => Number(new RegExp(`${name} = ([0-9]+(?:[.][0-9]+)?)`).exec(block)[1]);
  assert.equal(number('bevel'), CLEAR_LENS.bevel);
  assert.equal(number('specular'), CLEAR_LENS.specular);
  assert.equal(number('fresnel'), CLEAR_LENS.fresnel);
  assert.equal(number('counterLight'), CLEAR_LENS.counterLight);
  assert.equal(number('contactShadow'), CLEAR_LENS.contactShadow);
  assert.equal(number('bevelPeak'), CLEAR_LENS.bevelPeak);
  assert.match(block, new RegExp(`alpha = ${CLEAR_LENS.tint[3]}f`));
  assert.match(block, /GlassProfile\.Lens/);
  assert.match(block, /heldMagnification = 1f - 1f \/ magnification/);
});

test('the preset binds only known uniforms, scales its dp terms and leaves the bare set alone', () => {
  const effects = compileGlassEffects(kit, glassShaderSources);
  try {
    const args = {width: 180, height: 180, pad: 2, magnification: 1.4};
    const bare = clearMaterialUniforms(effects, args), before = JSON.stringify(bare);
    const lens = clearLensUniforms(effects, {...args, density: 2});
    assert.equal(JSON.stringify(clearMaterialUniforms(effects, args)), before, 'the bare material changed');
    assert.deepEqual(Object.keys(lens).sort(), Object.keys(bare).sort());
    assert.equal(lens.uBevel, 2.4);
    assert.equal(lens.uRefractDepth, 28);
    assert.equal(lens.uRefractBand, .6 * 90);
    assert.equal(lens.uSpecular, .28);
    assert.equal(lens.uProfile, 3);
    assert(Math.abs(lens.uHeldMagnification - (1 - 1 / 1.4)) < 1e-12);
    assert.deepEqual(lens.uTint, [1, 1, 1, 4 / 255]);
    assert.deepEqual(lens.uLight, [0, -1]);
    assert.throws(() => clearLensUniforms(effects, {...args, density: 0}), /density/);
    assert.throws(() => clearLensUniforms(effects, {...args, light: [1]}), /Light/);
  } finally { effects.dispose(); }
});

test('a lens has the clear-lens preset by default and lighting:false is the bare magnifier', () => {
  const f = flat(320, 320, 128), painter = createGlassPainter(kit), bounds = {x: 70, y: 70, width: 180};
  try {
    painter.setSource(f.image);
    const render = options => { f.canvas.clear(kit.TRANSPARENT); f.canvas.drawImage(f.image, 0, 0);
      painter.drawLens(f.canvas, bounds, options); return f.read(); };
    const same = (x, y) => x.length === y.length && x.every((v, i) => v === y[i]);
    const dflt = render(), on = render({lighting: true}), bare = render({lighting: false, shadow: true, density: 3});
    assert(same(dflt, on), 'the default lens is the preset');
    assert(!same(dflt, bare));
    assert.equal(at(bare, 320, 160, 71), 128, 'the bare lens draws nothing over a flat page');
    assert(same(bare, render({lighting: false})), 'the bare lens ignores shadow and density');
    assert(at(dflt, 320, 160, 71) > 128, 'the default lens has a rim');
  } finally { painter.dispose(); f.close(); }
});

test('the clear-lens preset gives a rim, a tint-free centre and a contact shadow', () => {
  for (const [level, top, bottom] of [[128, 40, 10], [0, 25, 5]]) {
    const f = flat(320, 320, level), painter = createGlassPainter(kit);
    try {
      painter.setSource(f.image);
      f.canvas.drawImage(f.image, 0, 0);
      painter.drawLens(f.canvas, {x: 70, y: 70, width: 180}, {lighting: true});
      const px = f.read(), cx = 160, cy = 160;
      const rim = (dx, dy) => { let best = -255; for (let r = 80; r <= 90; r++) {
        const x = Math.round(cx + dx * r), y = Math.round(cy + dy * r); best = Math.max(best, at(px, 320, x, y) - level); } return best; };
      assert(rim(0, -1) >= top, `top rim over ${level}: ${rim(0, -1)}`);
      assert(rim(0, 1) >= bottom, `bottom rim over ${level}: ${rim(0, 1)}`);
      // The interior is the page: the preset's white tint is 4/255.
      for (let r = 0; r < 70; r += 5) assert(Math.abs(at(px, 320, cx + r, cy) - level) <= 4, `interior at ${r}`);
      if (level === 128) {
        let sum = 0; for (let y = 251; y < 271; y++) for (let x = 130; x < 190; x++) sum += at(px, 320, x, y);
        assert(sum / (20 * 60) < level, 'no contact shadow under the lens');
      }
    } finally { painter.dispose(); f.close(); }
  }
  // shadow:false leaves the page under the lens alone.
  const f = flat(320, 320, 128), painter = createGlassPainter(kit);
  try {
    painter.setSource(f.image); f.canvas.drawImage(f.image, 0, 0);
    painter.drawLens(f.canvas, {x: 70, y: 70, width: 180}, {lighting: true, shadow: false});
    assert.equal(at(f.read(), 320, 160, 262), 128);
  } finally { painter.dispose(); f.close(); }
});

test('a scene lens takes the same options as the painter and scales them by the pixel ratio', () => {
  for (const ratio of [1, 2]) {
    const w = 240 * ratio, h = 160 * ratio, f = flat(w, h, 100), g = flat(w, h, 100);
    const scene = createGlassScene(kit, {width: 240, height: 160, pixelRatio: ratio}), painter = createGlassPainter(kit);
    try {
      scene.setSource(f.image); painter.setSource(g.image);
      scene.addLens({x: 40, y: 20, width: 100, magnification: 1.5});   // the default: the preset
      scene.draw(f.canvas, 0);
      g.canvas.drawImage(g.image, 0, 0);
      painter.drawLens(g.canvas, {x: 40 * ratio, y: 20 * ratio, width: 100 * ratio, height: 100 * ratio, magnification: 1.5},
        {density: ratio});
      const x = f.read(), y = g.read();
      assert(x.every((v, i) => v === y[i]), `scene and painter differ at ratio ${ratio}`);
    } finally { scene.dispose(); painter.dispose(); f.close(); g.close(); }
  }
  const f = flat(240, 160, 100), scene = createGlassScene(kit, {width: 240, height: 160});
  try {
    scene.setSource(f.image);
    const lens = scene.addLens({x: 40, y: 20, width: 100});
    const read = time => { f.canvas.clear(kit.TRANSPARENT); scene.draw(f.canvas, time); return f.read(); };
    const same = (x, y) => x.every((v, i) => v === y[i]);
    const preset = read(0);
    lens.setMaterial({lighting: false}); const bare = read(0.1);
    assert(!same(bare, preset), 'lighting:false changed nothing');
    assert.equal(at(bare, 240, 90, 21), 100, 'the bare scene lens draws nothing over a flat page');
    lens.setMaterial({lighting: true}); assert(same(read(0.2), preset), 'setMaterial back to the preset');
  } finally { scene.dispose(); f.close(); }
});

test('a held dark lens has the same rim wherever it stands along the bar, lit along one diagonal (#92, #111)', t => {
  // The node is the whole bar here (Compose's follows the lens): the rim's hue and light were measured from the bar's centre.
  const w = 440, h = 116, f = flat(w, h, 0), painter = createGlassPainter(kit), bar = {x: 40, y: 23, width: 360, height: 70};
  const halfW = 65, halfH = 41, cy = bar.height / 2;
  try {
    painter.setSource(f.image);
    const lens = cx => {
      f.canvas.clear(kit.TRANSPARENT); f.canvas.drawImage(f.image, 0, 0);
      painter.drawSelector(f.canvas, bar, {pose: {a: [1, 0, 0, 1], aInv: [1, 0, 0, 1], c: [cx, cy, 0, 0], d: [halfW - halfH, halfH, 1, halfH]},
        formation: 1, formedHold: true}, {dark: true, density: 1.5, shadow: false});
      return f.read();
    };
    const spots = [70, 180, 290], shots = spots.map(lens);
    const px = (shot, i, dx, dy, k) => shots[shot][((bar.y + cy + dy) * w + bar.x + spots[i] + dx) * 4 + k];
    let worst = 0, lit = 0;
    for (let dy = -halfH - 3; dy <= halfH + 3; dy++) for (let dx = -halfW - 3; dx <= halfW + 3; dx++) for (let k = 0; k < 3; k++) {
      const middle = px(1, 1, dx, dy, k); lit = Math.max(lit, middle);
      worst = Math.max(worst, Math.abs(px(0, 0, dx, dy, k) - middle), Math.abs(px(2, 2, dx, dy, k) - middle));
    }
    assert(lit > 30, `the lens has a rim: ${lit}`);
    assert(worst <= 1, `the lens differs by ${worst} levels between places on the bar`);
    const peak = (dx, side) => { let m = 0; for (let d = halfH - 8; d <= halfH + 2; d++) m = Math.max(m, px(1, 1, dx, side * d, 1)); return m; };
    // iOS's lit diagonal is 1.2-1.45 times the other one (IMG_6756, five holds).
    const low = peak(-30, 1) / peak(30, 1), high = peak(30, -1) / peak(-30, -1);
    t.diagnostic(`worst ${worst}; lower left/right ${peak(-30, 1)}/${peak(30, 1)}, upper right/left ${peak(30, -1)}/${peak(-30, -1)}`);
    assert(low >= 1.15, `lower left is ${low} times lower right`);
    assert(high >= 1.15, `upper right is ${high} times upper left`);
  } finally { painter.dispose(); f.close(); }
});

test('a lens skips what lies outside it and draws the same picture, tilted, tapered and at the bar\'s end', t => {
  const w = 200, h = 104, bar = {x: 24, y: 30, width: 152, height: 44}, cy = bar.height / 2;
  const f = flat(w, h, 0), page = kit.MakeSurface(w, h), paint = new kit.Paint();
  // Stripes both ways and coloured ink: a cut-off rim or a missing pixel shows anywhere.
  page.getCanvas().clear(kit.Color(244, 242, 248, 1));
  paint.setColor(kit.Color(192, 80, 112, 1));
  for (let x = 0; x < w; x += 11) page.getCanvas().drawRect(kit.XYWHRect(x, 0, 3, h), paint);
  for (let y = 0; y < h; y += 17) page.getCanvas().drawRect(kit.XYWHRect(0, y, w, 2), paint);
  const image = page.makeImageSnapshot(), painter = createGlassPainter(kit);
  const turn = (degrees, sx = 1, sy = 1) => {
    const r = degrees * Math.PI / 180, cos = Math.cos(r), sin = Math.sin(r);
    return {a: [cos * sx, -sin * sy, sin * sx, cos * sy], aInv: [cos / sx, sin / sx, -sin / sy, cos / sy]};
  };
  const poses = {
    end: {...turn(0), c: [146, cy, 0, 0]},
    tapered: {...turn(0, 1.2, .85), c: [60, cy, .009, 0]},
    tilted: {...turn(-14, 1.1, .95), c: [90, cy - 12, .004, .006]},
  };
  try {
    painter.setSource(image);
    let drawn = 0;
    for (const [name, dark, formation] of [['end', false, 1], ['tapered', true, .4], ['tilted', true, 1]]) {
      const pose = poses[name];
      // A reach past the whole bar skips nothing: the picture as it was without the box.
      const draw = reach => {
        const frame = {pose: {...pose, d: [16, 27, 1.05, 27], e: [.3, 3, .2, reach]}, formation, formedHold: true};
        f.canvas.clear(kit.TRANSPARENT); f.canvas.drawImage(image, 0, 0);
        painter.drawSelector(f.canvas, bar, frame, {dark, density: 1.5});
        painter.drawSelectorInk(f.canvas, bar, frame, image, {dark, density: 1.5});
        return f.read();
      };
      const whole = draw(1e6), boxed = draw(0);
      let worst = 0;
      for (let i = 0; i < whole.length; i++) worst = Math.max(worst, Math.abs(whole[i] - boxed[i]));
      assert(worst === 0, `${name}, ${dark ? 'dark' : 'light'}, formed ${formation}: ${worst} levels apart`);
      drawn++;
    }
    t.diagnostic(`${drawn} pictures equal`);
  } finally { painter.dispose(); image.delete(); paint.delete(); page.delete(); f.close(); }
});

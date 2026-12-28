/**
 * Draws the front page's planets away from the page's own thread, so neither decoding a map nor handing it to the GPU can
 * hold up scrolling. Each surface is one longitude/latitude map (planets/ID-map.webp); a small shader wraps it round a
 * sphere under a fixed sun, so night and day share the map. One WebGL context draws every planet that is on screen and
 * hands the picture to that planet's own canvas without copying it. planets.mjs is the page's side.
 */

// tilt and spin in radians, turn: seconds for one rotation (negative turns the other way, as Venus does).
const PLANETS = {
  jupiter: {tilt: -.32, sun: [-.62, -.5, .62], gain: 1.05, rim: [.98, .78, .55], rimGain: .35, turn: 170},
  neptune: {tilt: .42, sun: [.55, -.62, .56], gain: 1.35, rim: [.55, .80, 1], rimGain: .6, turn: 100},
  uranus: {tilt: 1.18, sun: [-.45, -.6, .66], gain: 1.5, rim: [.93, 1, .98], rimGain: .5, turn: 100},
  saturn: {tilt: -.36, sun: [-.62, -.5, .62], gain: 1.45, rim: [1, .86, .62], rimGain: .4, turn: 90, rings: 2.36},
  venus: {tilt: .3, spin: .2, sun: [-.6, -.5, .62], gain: 1.75, rim: [1, .88, .62], rimGain: .6, turn: -150, rock: true},
  mercury: {tilt: .1, spin: .7, sun: [-.62, -.5, .55], gain: 2.1, rim: [.9, .85, .8], rimGain: .06, turn: 200, rock: true},
  mars: {tilt: -.38, spin: .4, sun: [-.6, -.52, .6], gain: 2.2, rim: [1, .72, .52], rimGain: .45, turn: 90, rock: true},
  earth: {tilt: -.4, spin: 1.9, sun: [-.55, -.55, .63], gain: 1.75, rim: [.45, .74, 1], rimGain: 1.1, turn: 90, rock: true, sea: true},
};
const DAY = .42;
const PULL = .0011; // radians a planet is turned by one pixel of scrolling
// Milliseconds between two pictures. On its own a planet's middle moves about 20 px a second, so 30 to 36 pictures show
// every pixel of it; pulled by the page it needs 60. Everything behind glass is bent again with each picture.
const CALM = 24, PULLED = 12;

const VERTEX = `#version 300 es
in vec2 a; void main() { gl_Position = vec4(a, 0., 1.); }`;
const FRAGMENT = `#version 300 es
precision highp float;
uniform sampler2D map, east, south;
uniform vec4 look;   // canvas side, tilt, spin, how much light the night side gets
uniform vec4 kind;   // gain, rim gain, rocky, sea
uniform vec3 sun, rim;
uniform float rings; // the canvas's half width in planet radii
out vec4 o;
vec3 lin(vec3 c) { return pow(c, vec3(2.2)); }
vec3 tone(vec3 c) { c = max(c, 0.); c = (c * (2.51 * c + .03)) / (c * (2.43 * c + .59) + .14); return pow(clamp(c, 0., 1.), vec3(1. / 2.2)); }
float hash(float n) { return fract(sin(n * 127.1) * 43758.5453); }
float noise(float x) { float i = floor(x), f = fract(x); f = f * f * (3. - 2. * f); return mix(hash(i), hash(i + 1.), f); }
vec2 turn(vec2 v, float a) { return vec2(cos(a) * v.x + sin(a) * v.y, -sin(a) * v.x + cos(a) * v.y); }
void main() {
  float R = (look.x * .5 - 2.) / rings;
  vec2 q = vec2(gl_FragCoord.x - look.x * .5, look.x * .5 - gl_FragCoord.y) / R;
  float r = length(q), cover = clamp((1. - r) * R + .5, 0., 1.);
  vec2 k = turn(q, look.y);
  // Outside the edge the sphere is continued, so the map's derivatives stay sane there.
  vec3 n = vec3(q * min(1., .9995 / r), 0.); n.z = sqrt(max(1. - dot(n.xy, n.xy), 1e-4));
  vec3 m = vec3(turn(n.xy, look.y), n.z);
  vec2 uv = vec2(atan(m.x, m.z) + look.z, asin(clamp(m.y, -1., 1.))) / vec2(6.2831853, 3.1415927) + .5;
  vec2 dx = dFdx(uv), dy = dFdy(uv); dx.x -= round(dx.x); dy.x -= round(dy.x);
  vec3 base = pow(textureGrad(map, uv, dx, dy).rgb, vec3(2.2)) * 1.5, l = normalize(sun), nn = n;
  float d = dot(n, l), lit;
  if (kind.z > .5) {
    vec2 g = 2. * vec2(textureGrad(east, uv, dx, dy).r, textureGrad(south, uv, dx, dy).r) - 1.;
    g = .6 * g / (1.004 - abs(g));
    float flat_ = max(length(m.xz), 1e-3);
    vec3 e = vec3(m.z, 0., -m.x) / flat_, s = vec3(-m.y * m.x, flat_ * flat_, -m.y * m.z) / flat_;
    vec3 slope = g.x * e + g.y * s;
    nn = normalize(n - vec3(turn(slope.xy, -look.y), slope.z));
    lit = max(dot(nn, l), 0.) * smoothstep(-.12, .2, d);
  } else lit = pow(smoothstep(-.16, 1., d), 1.15);
  lit = look.w + (1. - look.w) * lit;
  vec3 c = base * (lit * kind.x + .004);
  float sea = kind.w * smoothstep(.02, .10, base.b - base.r) * (1. - smoothstep(.25, .6, base.r));
  c += sea * lin(vec3(1., .93, .8)) * pow(max(dot(n, normalize(l + vec3(0., 0., 1.))), 0.), 70.) * .55 * smoothstep(0., .3, d);
  c += lin(rim) * pow(1. - n.z, 3.) * smoothstep(-.25, .6, d) * kind.y;
  o = vec4(tone(c) * cover, cover);
  if (rings > 1.) {
    float rr = length(vec2(k.x, k.y / .30));
    float w1 = noise(rr * 38.), w2 = noise(rr * 120. + 50.), w3 = noise(rr * 11. + 90.);
    float a = smoothstep(1.24, 1.30, rr) * smoothstep(2.28, 2.255, rr) * mix(.30, 1., smoothstep(1.46, 1.56, rr));
    a *= 1. - .93 * smoothstep(1.955, 1.97, rr) * smoothstep(2.04, 2.025, rr);
    a *= 1. - .6 * smoothstep(2.205, 2.21, rr) * smoothstep(2.225, 2.22, rr);
    a = clamp(a * (.55 + .45 * w1 + .25 * (w2 - .5)) * mix(1., .8, smoothstep(2.03, 2.05, rr)), 0., 1.);
    vec3 rc = mix(lin(vec3(.62, .50, .37)), lin(vec3(.97, .90, .77)), clamp(w1 * .6 + w3 * .5, 0., 1.)) * mix(1.15, .52, look.w / ${DAY});
    vec2 s = normalize(sun.xy);
    float along = dot(q, -s), shade = smoothstep(.02, .12, along) * smoothstep(1.03, .95, abs(dot(q, vec2(-s.y, s.x)))) * step(k.y, 0.) * smoothstep(3.2, 1.2, along);
    rc *= 1. - (1. - look.w) * .93 * shade;
    a *= max(step(0., k.y), 1. - cover);
    o = vec4(tone(rc) * a, a) + o * (1. - a);
  }
}`;

function renderer() {
  const canvas = new OffscreenCanvas(2, 2);
  const gl = canvas.getContext('webgl2', {alpha: true, premultipliedAlpha: true, antialias: false, depth: false, powerPreference: 'low-power'});
  if (!gl) return null;
  const program = gl.createProgram();
  for (const [type, source] of [[gl.VERTEX_SHADER, VERTEX], [gl.FRAGMENT_SHADER, FRAGMENT]]) {
    const shader = gl.createShader(type);
    gl.shaderSource(shader, source); gl.compileShader(shader); gl.attachShader(program, shader);
  }
  gl.linkProgram(program);
  if (!gl.getProgramParameter(program, gl.LINK_STATUS)) { console.warn('LiquidGlass planets:', gl.getProgramInfoLog(program)); return null; }
  gl.useProgram(program);
  gl.bindBuffer(gl.ARRAY_BUFFER, gl.createBuffer());
  gl.bufferData(gl.ARRAY_BUFFER, new Float32Array([-1, -1, 3, -1, -1, 3]), gl.STATIC_DRAW);
  const a = gl.getAttribLocation(program, 'a');
  gl.enableVertexAttribArray(a); gl.vertexAttribPointer(a, 2, gl.FLOAT, false, 0, 0);
  const at = Object.fromEntries(['map', 'east', 'south', 'look', 'kind', 'sun', 'rim', 'rings'].map(n => [n, gl.getUniformLocation(program, n)]));
  gl.uniform1i(at.map, 0); gl.uniform1i(at.east, 1); gl.uniform1i(at.south, 2);
  const smooth = gl.getExtension('EXT_texture_filter_anisotropic');
  const texture = (image, grey) => {
    const t = gl.createTexture();
    gl.activeTexture(gl.TEXTURE0); gl.bindTexture(gl.TEXTURE_2D, t);
    gl.texImage2D(gl.TEXTURE_2D, 0, grey ? gl.R8 : gl.RGBA, grey ? gl.RED : gl.RGBA, gl.UNSIGNED_BYTE, image);
    gl.generateMipmap(gl.TEXTURE_2D);
    gl.texParameteri(gl.TEXTURE_2D, gl.TEXTURE_WRAP_S, gl.REPEAT); gl.texParameteri(gl.TEXTURE_2D, gl.TEXTURE_WRAP_T, gl.CLAMP_TO_EDGE);
    gl.texParameteri(gl.TEXTURE_2D, gl.TEXTURE_MIN_FILTER, gl.LINEAR_MIPMAP_LINEAR);
    if (smooth) gl.texParameteri(gl.TEXTURE_2D, smooth.TEXTURE_MAX_ANISOTROPY_EXT, 4);
    image.close();
    return t;
  };
  return {
    gl,
    /** Loads the map at [url]: one part a frame goes to the GPU. */
    async load(url, rock) {
      const blob = await (await fetch(url)).blob(), whole = await createImageBitmap(blob, {premultiplyAlpha: 'none', colorSpaceConversion: 'none'});
      if (!rock) return [texture(whole)];
      const {width} = whole, height = whole.height / 3, textures = [];
      const parts = await Promise.all([0, 1, 2].map(i => createImageBitmap(whole, 0, i * height, width, height)));
      whole.close();
      for (const part of parts) { textures.push(texture(part, textures.length > 0)); await new Promise(requestAnimationFrame); }
      return textures;
    },
    draw(planet, textures, side, spin, day, pen) {
      if (canvas.width !== side) canvas.width = canvas.height = side;
      gl.viewport(0, 0, side, side);
      textures.forEach((t, i) => { gl.activeTexture(gl.TEXTURE0 + i); gl.bindTexture(gl.TEXTURE_2D, t); });
      gl.uniform4f(at.look, side, planet.tilt, spin, day * DAY);
      gl.uniform4f(at.kind, planet.gain, planet.rimGain, planet.rock ? 1 : 0, planet.sea ? 1 : 0);
      gl.uniform3fv(at.sun, planet.sun); gl.uniform3fv(at.rim, planet.rim); gl.uniform1f(at.rings, planet.rings ?? 1);
      gl.drawArrays(gl.TRIANGLES, 0, 3);
      // Drawing one canvas into another waits for the GPU on every picture; a handed over bitmap does not.
      pen.transferFromImageBitmap(canvas.transferToImageBitmap());
    },
  };
}

const all = new Map(); // index -> {planet, pen, side, seen, textures, age, turn asked for, turned so far}
const page = {day: 0, still: false, scroll: 0};
let engine, frame = 0, timer = 0, last = 0, day, pulled = 0;

async function begin({index, id, canvas, side, maps}) {
  if ((engine ??= renderer()) === null) return;
  const pen = canvas.getContext('bitmaprenderer');
  if (!pen) return; // It cannot take a picture over: the still one stays, and the other planets go on.
  const entry = {planet: PLANETS[id], pen, side, seen: false, age: 0, turn: 0, turned: 0};
  all.set(index, entry);
  try { entry.textures = await engine.load(`${maps}${id}-map.webp`, entry.planet.rock); } catch { return; } // The still picture stays.
  paint(entry, index); ask();
}

function paint(entry, index) {
  const {planet, pen, textures, age, side, turned} = entry;
  if (!side) return;
  engine.draw(planet, textures, side, (planet.spin ?? 0) - age * 2 * Math.PI / planet.turn - (pulled * PULL + turned) * Math.sign(planet.turn), day ?? page.day, pen);
  if (!entry.live) { entry.live = true; requestAnimationFrame(() => postMessage(index)); }
}

function tick(now) {
  frame = 0;
  if (now - last < (moving() ? PULLED : CALM)) { ask(); return; }
  const dt = Math.min(.1, (now - last) / 1000);
  last = now;
  day ??= page.day;
  day += Math.sign(page.day - day) * Math.min(Math.abs(page.day - day), page.still ? 1 : dt * 2.5);
  // The page's own movement pulls the surface along and lets it glide out.
  if (!page.still) pulled += (page.scroll - pulled) * (1 - Math.exp(-dt * 5));
  let any = false;
  for (const [index, entry] of all) {
    if (!entry.seen || !entry.textures) continue;
    if (!page.still) { entry.age += dt; entry.turned += (entry.turn - entry.turned) * (1 - Math.exp(-dt * 5)); }
    else entry.turned = entry.turn;
    paint(entry, index); any = true;
  }
  if (!any || (page.still && day === page.day)) return;
  if (moving()) ask(); else timer ||= setTimeout(ask, CALM - 10);
}
function moving() {
  if (Math.abs(page.scroll - pulled) > 2 || day !== page.day) return true;
  for (const entry of all.values()) if (entry.seen && Math.abs(entry.turn - entry.turned) > .002) return true;
  return false;
}
function ask() {
  clearTimeout(timer); timer = 0;
  if (!frame) frame = requestAnimationFrame(tick);
}

onmessage = ({data}) => {
  if (data.canvas) { begin(data); return; }
  if (data.index !== undefined) { const entry = all.get(data.index); if (entry) Object.assign(entry, data.set); }
  else Object.assign(page, data);
  ask();
};

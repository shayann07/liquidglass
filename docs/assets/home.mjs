/**
 * The front page's glass. The surfaces are the published web component (ports/npm); the bar's lens moves
 * with the same controller as the library's tab bar (ports/skia/selector.mjs) and bends the page with the
 * component's own displacement map.
 */
const glass = name => new URL(`../glass/${name}`, import.meta.url).href;
const {LiquidGlassElement} = await import(glass('index.mjs')).then(() => import(glass('element.mjs')));
const {createCalmNavigation, calmSelectorBar, centreOf} = await import(glass('selector.mjs'));
const {shapeFor, displacementAt, rimMap} = await import(glass('optics.mjs'));
const {clearStyle} = await import(glass('material.mjs'));

const still = matchMedia('(prefers-reduced-motion: reduce)');
const PAD = 8;
let filters = 0;

/** An SVG filter that bends a width x height capsule's edge inwards and enlarges its middle a little. */
function lensFilter(width, height, magnify) {
  const style = {...clearStyle(), refractionBand: height * .3, refractionDepth: height * .3};
  const shape = shapeFor(style, {width, height, radius: height / 2, density: 1});
  const w = Math.round(width + 2 * PAD), h = Math.round(height + 2 * PAD);
  const offsets = new Float32Array(w * h * 2);
  let most = 0;
  for (let y = 0; y < h; y++) for (let x = 0; x < w; x++) {
    const px = x + .5 - w / 2, py = y + .5 - h / 2;
    if (Math.abs(px) > shape.hx + 1 || Math.abs(py) > shape.hy + 1) continue;
    const [dx, dy] = displacementAt(shape, px, py), k = 2 * (y * w + x);
    offsets[k] = dx - px * (1 - 1 / magnify); offsets[k + 1] = dy - py * (1 - 1 / magnify);
    most = Math.max(most, Math.abs(offsets[k]), Math.abs(offsets[k + 1]));
  }
  const scale = 2 * Math.ceil(most + .5), canvas = document.createElement('canvas');
  canvas.width = w; canvas.height = h;
  const g = canvas.getContext('2d'), image = g.createImageData(w, h);
  for (let k = 0; k < w * h; k++) {
    image.data[4 * k] = Math.round(255 * (.5 + offsets[2 * k] / scale));
    image.data[4 * k + 1] = Math.round(255 * (.5 + offsets[2 * k + 1] / scale));
    image.data[4 * k + 3] = 255;
  }
  g.putImageData(image, 0, 0);
  const id = `lg-drop-${++filters}`, box = `x="${-PAD}" y="${-PAD}" width="${w}" height="${h}"`;
  const svg = document.createElementNS('http://www.w3.org/2000/svg', 'svg');
  svg.setAttribute('aria-hidden', 'true'); svg.style.cssText = 'position:absolute;width:0;height:0';
  svg.innerHTML = `<filter id="${id}" filterUnits="userSpaceOnUse" color-interpolation-filters="sRGB" ${box}>` +
    `<feImage ${box} preserveAspectRatio="none" href="${canvas.toDataURL()}" result="map"/>` +
    `<feDisplacementMap in="SourceGraphic" in2="map" scale="${scale}" xChannelSelector="R" yChannelSelector="G"/></filter>`;
  return {svg, id};
}

/** Turns a row of buttons into the tab bar: hold, drag or throw the lens. [onMove] gets its place between the tabs. */
function glassBar(root, {onMove = () => {}, onSelect = () => {}} = {}) {
  const buttons = [...root.querySelectorAll('button')], start = +root.dataset.selected;
  const pill = document.createElement('div'), drop = document.createElement('div');
  pill.className = 'lg-pill'; drop.className = 'lg-drop';
  root.insertBefore(pill, buttons[0]); root.append(drop);
  let bar, nav, size, running = false, selected = start;

  const mark = index => {
    selected = index;
    buttons.forEach((b, i) => { b.setAttribute('aria-checked', String(i === index)); b.tabIndex = i === index ? 0 : -1; });
    onSelect(index);
  };
  function layout() {
    const width = root.offsetWidth, height = root.offsetHeight;
    if (!width || (bar && bar.width === width && bar.height === height)) return;
    bar = calmSelectorBar({width, height, count: buttons.length, inset: 6, pillInset: 4});
    nav = createCalmNavigation({bar, selected, onSelect: mark, motion: !still.matches});
    size = {w: bar.baseHalfWidth * 2.24, h: bar.baseHalfHeight * 2.3};
    drop.style.width = `${size.w}px`; drop.style.height = `${size.h}px`;
    pill.style.width = `${bar.baseHalfWidth * 2}px`; pill.style.height = `${bar.baseHalfHeight * 2}px`;
    const filter = lensFilter(size.w, size.h, 1.13), rim = rimMap(clearStyle(), {width: size.w, height: size.h, radius: size.h / 2, density: 2});
    const canvas = document.createElement('canvas');
    canvas.width = rim.width; canvas.height = rim.height;
    canvas.getContext('2d').putImageData(new ImageData(rim.data, rim.width, rim.height), 0, 0);
    drop.replaceChildren(filter.svg, canvas);
    // Only Chromium runs an SVG filter on the page behind; the others get the rim and a lift in brightness.
    const value = LiquidGlassElement.lensingSupported ? `url(#${filter.id})` : 'brightness(1.15)';
    drop.style.backdropFilter = value; drop.style.webkitBackdropFilter = value;
    draw();
  }
  function draw() {
    const s = nav.state(), e = s.extents, cx = (e.left + e.right) / 2, cy = (e.top + e.bottom) / 2;
    const sx = e.right - e.left, sy = e.bottom - e.top, f = Math.min(1, s.formation * 1.4);
    pill.style.transform = `translate(${cx - bar.baseHalfWidth}px, ${cy - bar.baseHalfHeight}px) scale(${sx / (2 * bar.baseHalfWidth)}, ${sy / (2 * bar.baseHalfHeight)})`;
    pill.style.opacity = String(1 - f);
    drop.style.display = f > .01 ? '' : 'none';
    drop.style.opacity = String(f);
    drop.style.transform = `translate(${cx - size.w / 2}px, ${cy - size.h / 2}px) scale(${sx / size.w}, ${sy / size.h})`;
    root.style.setProperty('--press', String(1 + .03 * s.touch));
    onMove((s.centreX - centreOf(bar, 0)) / (centreOf(bar, 1) - centreOf(bar, 0)));
  }
  function run() {
    if (running) return;
    running = true;
    const tick = now => {
      const more = nav.frame(now / 1000);
      draw();
      if (more && root.isConnected) requestAnimationFrame(tick); else running = false;
    };
    requestAnimationFrame(tick);
  }
  const at = event => {
    const r = root.getBoundingClientRect(), k = r.width / root.offsetWidth;
    return [(event.clientX - r.left) / k, (event.clientY - r.top) / k, event.timeStamp / 1000];
  };
  let finger = null;
  root.addEventListener('pointerdown', event => {
    if (event.button !== 0 || finger !== null || !nav) return;
    finger = event.pointerId; root.setPointerCapture(finger);
    nav.frame(event.timeStamp / 1000); nav.down(...at(event)); run();
  });
  root.addEventListener('pointermove', event => { if (event.pointerId === finger) { nav.move(...at(event)); run(); } });
  root.addEventListener('pointerup', event => { if (event.pointerId === finger) { finger = null; nav.up(...at(event)); run(); } });
  root.addEventListener('pointercancel', event => { if (event.pointerId === finger) { finger = null; nav.cancel(event.timeStamp / 1000); run(); } });
  const choose = index => { mark(index); nav.frame(performance.now() / 1000); nav.select(index); run(); };
  root.addEventListener('keydown', event => {
    const step = {ArrowLeft: -1, ArrowUp: -1, ArrowRight: 1, ArrowDown: 1}[event.key];
    if (!step) return;
    event.preventDefault();
    choose(Math.min(Math.max(selected + step, 0), buttons.length - 1)); buttons[selected].focus();
  });
  // Assistive technology clicks a button without a pointer.
  buttons.forEach((b, i) => b.addEventListener('click', event => { if (event.detail === 0) choose(i); }));
  mark(start);
  new ResizeObserver(layout).observe(root);
  layout();
}

function heroLens(hero) {
  const lens = hero.querySelector('.lg-lens');
  let grab = null;
  const place = (x, y) => {
    lens.style.left = `${Math.min(Math.max(x, 0), hero.clientWidth - lens.offsetWidth)}px`;
    lens.style.top = `${Math.min(Math.max(y, 0), hero.clientHeight - lens.offsetHeight)}px`;
    lens.classList.add('moved');
  };
  lens.addEventListener('pointerdown', event => {
    if (event.button !== 0) return;
    grab = {id: event.pointerId, x: event.clientX - lens.offsetLeft, y: event.clientY - lens.offsetTop};
    lens.setPointerCapture(event.pointerId);
  });
  lens.addEventListener('pointermove', event => {
    if (grab?.id === event.pointerId) place(event.clientX - grab.x, event.clientY - grab.y);
  });
  for (const type of ['pointerup', 'pointercancel'])
    lens.addEventListener(type, event => { if (grab?.id === event.pointerId) grab = null; });
  lens.addEventListener('keydown', event => {
    const step = {ArrowLeft: [-24, 0], ArrowRight: [24, 0], ArrowUp: [0, -24], ArrowDown: [0, 24]}[event.key];
    if (!step) return;
    event.preventDefault();
    place(lens.offsetLeft + step[0], lens.offsetTop + step[1]);
  });
}

function space(root) {
  const worlds = [...root.querySelectorAll('.lg-world')];
  worlds.forEach((world, i) => world.style.setProperty('--i', String(i)));
  glassBar(root.querySelector('.lg-bar'), {
    onMove(at) {
      root.style.setProperty('--at', at.toFixed(4));
      worlds.forEach((world, i) => {
        const off = Math.abs(i - at);
        world.style.setProperty('--seen', off < 1.6 ? 'visible' : 'hidden');
        world.style.setProperty('--shown', String(Math.max(0, 1 - off * 2.2).toFixed(3)));
      });
    },
  });
  root.querySelector('.lg-bar').addEventListener('pointerdown', () => root.classList.add('used'), {once: true});
  const day = root.querySelector('#lg-day'), near = root.querySelector('#lg-near');
  const light = () => {
    root.classList.toggle('day', day.checked);
    for (const el of root.querySelectorAll('liquid-glass')) el.scheme = day.checked ? 'light' : 'dark';
  };
  const zoom = () => {
    near.parentElement.style.setProperty('--v', String(near.value / 100));
    root.style.setProperty('--near', String(near.value / 100));
  };
  day.addEventListener('change', light); near.addEventListener('input', zoom); light(); zoom();
}

function start() {
  const hero = document.getElementById('lg-hero');
  if (!hero || hero.dataset.ready) return;
  hero.dataset.ready = 'true';
  heroLens(hero);
  space(document.getElementById('lg-space'));
  const samples = [...document.querySelectorAll('.lg-samples > div')];
  glassBar(document.getElementById('lg-code'), {onSelect: index => samples.forEach((s, i) => { s.hidden = i !== index; })});
}

// Material's instant navigation swaps the page without loading it again.
if (window.document$) window.document$.subscribe(start);
else start();

/**
 * The front page's glass. The surfaces are the published web component (ports/npm); the bar's lens moves
 * with the same controller as the library's tab bar (ports/skia/selector.mjs) and bends the page with the
 * component's own displacement map.
 */
import {planets} from './planets.mjs';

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

/** Shapes [element] into a piece of clear glass, [width] x [height], that bends what lies under it. */
function makeLens(element, width, height, magnify) {
  element.style.width = `${width}px`; element.style.height = `${height}px`;
  const filter = lensFilter(width, height, magnify), rim = rimMap(clearStyle(), {width, height, radius: height / 2, density: 2});
  const canvas = document.createElement('canvas');
  canvas.width = rim.width; canvas.height = rim.height;
  canvas.getContext('2d').putImageData(new ImageData(rim.data, rim.width, rim.height), 0, 0);
  element.replaceChildren(filter.svg, canvas);
  // Only Chromium runs an SVG filter on the page behind; the others get the rim and a lift in brightness.
  const value = LiquidGlassElement.lensingSupported ? `url(#${filter.id})` : 'brightness(1.15)';
  element.style.backdropFilter = value; element.style.webkitBackdropFilter = value;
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
    makeLens(drop, size.w, size.h, 1.13);
    pill.style.width = `${bar.baseHalfWidth * 2}px`; pill.style.height = `${bar.baseHalfHeight * 2}px`;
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
    const place = (s.centreX - centreOf(bar, 0)) / (centreOf(bar, 1) - centreOf(bar, 0));
    // The tab under the lens is the coloured one, before the finger lets go.
    buttons.forEach((b, i) => b.classList.toggle('on', i === Math.round(place)));
    onMove(place);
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
  return index => { if (finger === null && nav && index !== selected) choose(index); };
}

/**
 * The hero's loose piece of glass. It follows the finger on a spring, gives a little at the hero's edges and
 * glides on when thrown. It stretches only along its own movement and never by more than a tenth, so it keeps
 * its shape however far the finger pulls past an edge.
 */
function heroLens(hero) {
  const lens = hero.querySelector('.lg-lens'), MARGIN = 18, GIVE = 14;
  const at = {x: lens.offsetLeft, y: lens.offsetTop}, speed = {x: 0, y: 0}, goal = {...at}, stretch = {x: 0, y: 0};
  let grab = null, press = 0, last = 0, frame = 0;
  const most = axis => axis === 'x' ? hero.clientWidth - lens.offsetWidth - MARGIN : hero.clientHeight - lens.offsetHeight - MARGIN;
  const inside = (axis, v) => Math.min(Math.max(v, MARGIN), Math.max(MARGIN, most(axis)));
  const soft = (axis, v) => {
    const edge = inside(axis, v), past = v - edge;
    return edge + Math.sign(past) * GIVE * (1 - Math.exp(-Math.abs(past) / 90));
  };
  function draw() {
    const sx = (1 + .03 * press) * (1 + stretch.x - stretch.y / 2), sy = (1 + .03 * press) * (1 + stretch.y - stretch.x / 2);
    lens.style.transform = `translate(${at.x - lens.offsetLeft}px, ${at.y - lens.offsetTop}px) scale(${sx}, ${sy})`;
  }
  function tick(now) {
    const elapsed = Math.min(.05, Math.max(0, (now - last) / 1000)), steps = Math.max(1, Math.ceil(elapsed / .004)), dt = elapsed / steps;
    last = now;
    const omega = grab ? 42 : 13, zeta = grab ? 1 : .82;
    for (let i = 0; i < steps; i++) {
      for (const k of ['x', 'y']) {
        speed[k] += ((goal[k] - at[k]) * omega * omega - 2 * zeta * omega * speed[k]) * dt;
        at[k] += speed[k] * dt;
        stretch[k] += (Math.min(.1, Math.abs(speed[k]) / 16000) - stretch[k]) * (1 - Math.exp(-dt * 16));
      }
      press += ((grab ? 1 : 0) - press) * (1 - Math.exp(-dt * 18));
    }
    draw();
    const moving = grab || press > .002 || Math.hypot(speed.x, speed.y) > 2 || Math.hypot(goal.x - at.x, goal.y - at.y) > .2 || stretch.x + stretch.y > .001;
    if (moving && lens.isConnected) frame = requestAnimationFrame(tick); else frame = 0;
  }
  function run() {
    if (still.matches) { at.x = inside('x', goal.x); at.y = inside('y', goal.y); speed.x = speed.y = 0; draw(); return; }
    if (!frame) { last = performance.now(); frame = requestAnimationFrame(tick); }
  }
  lens.addEventListener('pointerdown', event => {
    if (event.button !== 0 || grab) return;
    grab = {id: event.pointerId, x: event.clientX - at.x, y: event.clientY - at.y};
    goal.x = at.x; goal.y = at.y;
    lens.setPointerCapture(event.pointerId); run();
  });
  lens.addEventListener('pointermove', event => {
    if (grab?.id !== event.pointerId) return;
    goal.x = soft('x', event.clientX - grab.x); goal.y = soft('y', event.clientY - grab.y);
    lens.classList.add('moved'); run();
  });
  for (const type of ['pointerup', 'pointercancel', 'lostpointercapture'])
    lens.addEventListener(type, event => {
      if (grab?.id !== event.pointerId) return;
      grab = null;
      goal.x = inside('x', goal.x + speed.x * .14); goal.y = inside('y', goal.y + speed.y * .14); run();
    });
  lens.addEventListener('keydown', event => {
    const step = {ArrowLeft: [-32, 0], ArrowRight: [32, 0], ArrowUp: [0, -32], ArrowDown: [0, 32]}[event.key];
    if (!step) return;
    event.preventDefault(); lens.classList.add('moved');
    goal.x = inside('x', goal.x + step[0]); goal.y = inside('y', goal.y + step[1]); run();
  });
  new ResizeObserver(() => {
    if (!lens.classList.contains('moved')) { at.x = goal.x = lens.offsetLeft; at.y = goal.y = lens.offsetTop; draw(); return; }
    goal.x = inside('x', goal.x); goal.y = inside('y', goal.y); run();
  }).observe(hero);
}

// The glow behind each planet, by night and by day.
const GROUNDS = {
  earth: [[9, 34, 78], [186, 219, 243]], mars: [[74, 28, 10], [250, 208, 178]], saturn: [[62, 47, 18], [244, 229, 190]],
  uranus: [[8, 58, 62], [184, 236, 230]], neptune: [[10, 24, 104], [172, 200, 252]],
};

function space(root) {
  const page = root.closest('.lg-home'), worlds = [...root.querySelectorAll('.lg-world')];
  const day = root.querySelector('#lg-day'), near = root.querySelector('#lg-near');
  const grounds = worlds.map(world => GROUNDS[world.dataset.world]);
  let place = 0;
  worlds.forEach((world, i) => world.style.setProperty('--i', String(i)));
  const paint = () => {
    const from = Math.min(Math.max(Math.floor(place), 0), grounds.length - 1), to = Math.min(from + 1, grounds.length - 1);
    const part = Math.min(Math.max(place - from, 0), 1), k = Number(day.checked);
    root.style.setProperty('--ground', `rgb(${grounds[from][k].map((v, c) => Math.round(v + (grounds[to][k][c] - v) * part)).join(' ')})`);
  };
  const choose = glassBar(root.querySelector('.lg-bar'), {
    onMove(at) {
      place = at; paint();
      root.style.setProperty('--at', at.toFixed(4));
      worlds.forEach((world, i) => {
        const off = Math.abs(i - at);
        world.style.setProperty('--seen', off < 1.6 ? 'visible' : 'hidden');
        world.style.setProperty('--shown', String(Math.max(0, 1 - off * 2.2).toFixed(3)));
      });
    },
  });
  // The whole page turns to day, not only this section.
  const light = () => {
    page.classList.toggle('lg-day-on', day.checked);
    for (const el of page.querySelectorAll('liquid-glass:not(.lg-stacks liquid-glass)')) el.scheme = day.checked ? 'light' : 'dark';
    paint();
  };
  const zoom = () => {
    near.parentElement.style.setProperty('--v', String(near.value / 100));
    root.style.setProperty('--near', String(near.value / 100));
  };
  const wake = planets(page, () => day.checked);
  day.addEventListener('change', () => { light(); wake(); }); near.addEventListener('input', zoom); light(); zoom();
  let stop = 0;
  // Each stop along the section selects one tab; a drag in between keeps its own choice until the next stop.
  return along => {
    const next = Math.round(along * (worlds.length - 1));
    if (next !== stop) { stop = next; choose(next); }
  };
}

/** The stacks: a lens glides over the names and the code beside them follows. */
function stacks(root) {
  const list = root.querySelector('.lg-list'), names = [...list.children], panels = names.map(n => document.getElementById(n.getAttribute('aria-controls')));
  const lens = document.createElement('div');
  lens.className = 'lg-drop'; list.append(lens);
  const show = root.querySelector('.lg-show'), shots = names.map((_, i) => document.getElementById(`shot-${i}`));
  // x, y and the width; the lens is cut for the name it goes to and stretched from the one it leaves.
  const at = {x: 0, y: 0, w: 0}, speed = {x: 0, y: 0, w: 0}, goal = {x: 0, y: 0, w: 0};
  let selected = 0, frame = 0, last = 0, key = '';
  const draw = () => {
    const sx = Math.min(.14, Math.abs(speed.x) / 9000), sy = Math.min(.3, Math.abs(speed.y) / 5000);
    lens.style.transform = `translate(${at.x}px, ${at.y}px) scale(${(1 + sx - sy / 5) * at.w / goal.w}, ${1 + sy - sx / 2})`;
  };
  const tick = now => {
    const dt = Math.min(.05, (now - last) / 1000) / 8; last = now;
    for (let i = 0; i < 8; i++) for (const k of ['x', 'y', 'w']) {
      speed[k] += ((goal[k] - at[k]) * 330 - 27 * speed[k]) * dt; at[k] += speed[k] * dt;
    }
    draw();
    frame = lens.isConnected && Math.hypot(speed.x, speed.y, (goal.x - at.x) * 9, (goal.y - at.y) * 9) > 2 ? requestAnimationFrame(tick) : 0;
  };
  const aim = jump => {
    const name = names[selected];
    goal.x = name.offsetLeft; goal.y = name.offsetTop; goal.w = name.offsetWidth;
    if (!goal.w) return;
    const cut = `${goal.w}|${name.offsetHeight}`;
    if (key !== cut) { key = cut; makeLens(lens, goal.w, name.offsetHeight, 1); }
    if (jump || still.matches) { Object.assign(at, goal); speed.x = speed.y = speed.w = 0; draw(); }
    else if (!frame) { last = performance.now(); frame = requestAnimationFrame(tick); }
  };
  function select(index, jump) {
    selected = index;
    names.forEach((n, i) => { n.setAttribute('aria-selected', String(i === index)); n.tabIndex = i === index ? 0 : -1; panels[i].hidden = i !== index; if (shots[i]) shots[i].hidden = i !== index; });
    show.dataset.kind = shots[index]?.dataset.kind ?? 'none';
    if (list.scrollWidth > list.clientWidth + 1 && !jump)
      list.scrollTo({left: names[index].offsetLeft - (list.clientWidth - names[index].offsetWidth) / 2, behavior: still.matches ? 'auto' : 'smooth'});
    aim(jump);
  }
  names.forEach((n, i) => { n.style.setProperty('--i', String(i)); n.addEventListener('click', () => select(i)); });
  list.addEventListener('keydown', event => {
    const next = {ArrowDown: selected + 1, ArrowRight: selected + 1, ArrowUp: selected - 1, ArrowLeft: selected - 1, Home: 0, End: names.length - 1}[event.key];
    if (next === undefined) return;
    event.preventDefault(); select((next + names.length) % names.length); names[selected].focus();
  });
  // With a mouse the lens can be dragged along the names.
  let held = false;
  list.addEventListener('pointerdown', event => { held = event.pointerType === 'mouse' && event.button === 0; });
  addEventListener('pointerup', () => { held = false; });
  list.addEventListener('pointermove', event => {
    const over = held ? names.findIndex(n => { const r = n.getBoundingClientRect(); return event.clientY >= r.top && event.clientY < r.bottom && event.clientX >= r.left && event.clientX < r.right; }) : -1;
    if (over >= 0 && over !== selected) select(over);
  });
  new ResizeObserver(() => aim(true)).observe(list);
  document.fonts?.ready.then(() => aim(true));
  for (const code of root.querySelectorAll('pre code'))
    code.innerHTML = code.innerHTML.replace(/("[^"\n]*"|'[^'\n]*')|\b([A-Z][A-Za-z0-9]+)\b/g, (all, text, type) => text ? `<s>${text}</s>` : `<u>${type}</u>`);
  for (const button of root.querySelectorAll('.lg-install button')) button.addEventListener('click', async () => {
    try { await navigator.clipboard.writeText(button.previousElementSibling.textContent); button.textContent = 'Copied'; }
    catch { getSelection().selectAllChildren(button.previousElementSibling); button.textContent = 'Press Ctrl+C'; }
    setTimeout(() => { button.textContent = 'Copy'; }, 1600);
  });
  select(0, true);
}

/** Writes how far each section has come into view to its --p. */
function scenes(ride) {
  const hero = document.getElementById('lg-hero'), stage = document.getElementById('lg-space'), header = document.querySelector('.md-header');
  const coming = ['lg-film', 'stacks', 'lg-end'].map(id => document.getElementById(id));
  const clamp = v => Math.min(1, Math.max(0, v));
  let queued = false;
  const update = () => {
    queued = false;
    header.classList.toggle('lg-scrolled', hero.isConnected && scrollY > 24);
    if (!hero.isConnected) { removeEventListener('scroll', ask); removeEventListener('resize', ask); return; }
    if (still.matches) return;
    const tall = innerHeight;
    hero.style.setProperty('--p', clamp(scrollY / hero.offsetHeight).toFixed(4));
    const r = stage.getBoundingClientRect();
    if (r.top < tall && r.bottom > 0) ride(clamp(-r.top / (r.height - tall)));
    for (const section of coming) {
      const x = clamp((tall - section.getBoundingClientRect().top) / (tall * .85));
      section.style.setProperty('--p', (1 - (1 - x) ** 2).toFixed(4));
      // From the moment it shows until it is gone, or the page ends.
      const top = section.getBoundingClientRect().top + scrollY, end = Math.min(top + section.offsetHeight, document.documentElement.scrollHeight - tall);
      section.style.setProperty('--w', clamp((scrollY - top + tall) / (end - top + tall)).toFixed(4));
    }
  };
  const ask = () => { if (!queued) { queued = true; requestAnimationFrame(update); } };
  addEventListener('scroll', ask, {passive: true}); addEventListener('resize', ask);
  update();
}

/** Plays while it is on screen; a click pauses it. With reduced motion it waits for the click. */
function film(video) {
  let paused = still.matches;
  const toggle = () => { paused = !video.paused; if (paused) video.pause(); else video.play().catch(() => {}); };
  video.tabIndex = 0;
  video.addEventListener('click', toggle);
  video.addEventListener('keydown', event => { if (event.key === ' ' || event.key === 'Enter') { event.preventDefault(); toggle(); } });
  new IntersectionObserver(([entry]) => {
    if (entry.isIntersecting && !paused) video.play().catch(() => {}); else video.pause();
  }, {threshold: .25}).observe(video);
}

function start() {
  const hero = document.getElementById('lg-hero');
  if (!hero || hero.dataset.ready) return;
  hero.dataset.ready = 'true';
  heroLens(hero);
  const ride = space(document.getElementById('lg-space'));
  film(document.querySelector('.lg-film video'));
  stacks(document.getElementById('stacks'));
  scenes(ride);
}

// Material's instant navigation swaps the page without loading it again.
if (window.document$) window.document$.subscribe(start);
else start();

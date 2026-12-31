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

/** The images of a width x height capsule of clear glass that enlarges its middle a little: where it bends what lies under it, and its rim. */
function cutLens(width, height, magnify) {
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
  const scale = 2 * Math.ceil(most + .5), map = document.createElement('canvas');
  map.width = w; map.height = h;
  // Read back at once, so it must not live on the GPU: fetching it from there waits for everything the GPU has to do.
  const g = map.getContext('2d', {willReadFrequently: true}), image = g.createImageData(w, h);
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
    `<feImage ${box} preserveAspectRatio="none" href="${map.toDataURL()}" result="map"/>` +
    `<feDisplacementMap in="SourceGraphic" in2="map" scale="${scale}" xChannelSelector="R" yChannelSelector="G"/></filter>`;
  const light = rimMap(clearStyle(), {width, height, radius: height / 2, density: 2}), rim = document.createElement('canvas');
  rim.width = light.width; rim.height = light.height;
  rim.getContext('2d').putImageData(new ImageData(light.data, light.width, light.height), 0, 0);
  return {width, height, svg, rim, id};
}

/** Turns [element] into the piece of glass [cut]. */
function wearLens(element, {width, height, svg, rim, id}) {
  element.style.width = `${width}px`; element.style.height = `${height}px`;
  element.replaceChildren(svg, rim);
  // Only Chromium runs an SVG filter on the page behind; the others get the rim and a lift in brightness.
  const value = LiquidGlassElement.lensingSupported ? `url(#${id})` : 'brightness(1.15)';
  element.style.backdropFilter = value; element.style.webkitBackdropFilter = value;
}

/** Turns a row of buttons into the tab bar: hold, drag or throw the lens. [onMove] gets its place between the tabs. */
function glassBar(root, {onMove = () => {}, onSelect = () => {}} = {}) {
  const buttons = [...root.querySelectorAll('button')], start = +root.dataset.selected;
  const pill = document.createElement('div'), drop = document.createElement('div');
  pill.className = 'lg-pill'; drop.className = 'lg-drop';
  root.insertBefore(pill, buttons[0]); root.append(drop);
  let bar, nav, size, running = false, selected = start, press = '';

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
    wearLens(drop, cutLens(size.w, size.h, 1.13));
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
    const touch = `scale(${(1 + .03 * s.touch).toFixed(4)})`;
    if (touch !== press) root.style.transform = press = touch;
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

function space(root) {
  const page = root.closest('.lg-home'), day = root.querySelector('#lg-day'), near = root.querySelector('#lg-near');
  const worlds = [...root.querySelectorAll('.lg-world')].map(world =>
    ({world, ball: world.querySelector('.lg-ball'), title: world.querySelector('.lg-title'), glow: world.querySelector('.lg-glow')}));
  let place = 0;
  const wake = planets(page, () => day.checked);
  // Each moving part gets its own transform: a variable on the section would restyle everything in it on every frame.
  const put = () => worlds.forEach(({world, ball, title, glow}, i) => {
    const off = i - place, far = Math.abs(off), seen = far < 1.6 ? 'visible' : 'hidden', turned = world.style.visibility !== seen;
    // A planet that goes out of sight is moved away once more: left in the middle of the screen it would not be noticed coming back.
    if (!turned && far >= 1.6) return;
    if (turned) world.style.visibility = seen;
    ball.style.transform = `translate(-50%, -50%) translateX(calc(${off.toFixed(4)} * var(--apart, 78vw))) rotate(${(off * 24).toFixed(3)}deg) scale(${.8 + near.value / 100 * .75})`;
    title.style.transform = `translateX(${(off * 34).toFixed(3)}vw)`;
    title.style.opacity = Math.max(0, 1 - far * 2.2).toFixed(3);
    glow.style.opacity = Math.max(0, 1 - far).toFixed(3);
    if (turned) wake.look(ball);
  });
  const choose = glassBar(root.querySelector('.lg-bar'), {onMove(at) { if (at !== place) { place = at; put(); } }});
  // The whole page turns to day, not only this section.
  const light = () => {
    page.classList.toggle('lg-day-on', day.checked);
    for (const el of page.querySelectorAll('liquid-glass:not(.lg-stacks liquid-glass)')) el.scheme = day.checked ? 'light' : 'dark';
  };
  const zoom = () => { near.parentElement.style.setProperty('--v', String(near.value / 100)); put(); };
  day.addEventListener('change', () => { light(); wake(); }); near.addEventListener('input', zoom); light(); zoom();
  let stop = 0;
  return {
    // Each stop along the section selects one tab; a drag in between keeps its own choice until the next stop.
    ride(along) {
      const next = Math.round(along * (worlds.length - 1));
      if (next !== stop) { stop = next; choose(next); }
    },
    turn: wake.turn,
  };
}

/** The durations and curves of the motion block at the top of home.css. */
const token = name => getComputedStyle(document.querySelector('.lg-home')).getPropertyValue(`--${name}`).trim();
const time = name => { const value = token(name); return parseFloat(value) * (value.endsWith('ms') ? 1 : 1000); };

/** The stacks: a lens glides to the name you choose; the picture, the glass card and the planet behind go with it. */
function stacks(root, turn) {
  const list = root.querySelector('.lg-list'), names = [...list.children], panels = names.map(n => document.getElementById(n.getAttribute('aria-controls')));
  const lens = document.createElement('div');
  lens.className = 'lg-drop'; list.append(lens);
  const show = root.querySelector('.lg-show'), frame = show.querySelector('.lg-shots'), card = show.querySelector('.lg-code');
  const shots = names.map((_, i) => document.getElementById(`shot-${i}`)), venus = root.querySelector('.lg-venus');
  // x, y and the width; the lens is cut for the name it goes to and stretched from the one it leaves.
  const at = {x: 0, y: 0, w: 0}, speed = {x: 0, y: 0, w: 0}, goal = {x: 0, y: 0, w: 0}, cuts = new Map();
  const [pull, drag] = token('spring').split(' ').map(Number);
  let selected = 0, moving = 0, last = 0, worn = null, leaving = [];
  /** The card's glass in each of its three shapes, worked out before a click needs it: the element keeps it for a card of that size. */
  const prepare = kind => {
    const now = show.dataset.kind;
    show.dataset.kind = kind;
    const {width, height} = card.getBoundingClientRect();
    show.dataset.kind = now;
    const twin = card.cloneNode();
    twin.className = 'lg-twin'; twin.style.cssText = `width:${width}px;height:${height}px`;
    show.append(twin);
    setTimeout(() => twin.remove(), 500);
  };
  const cut = name => {
    const key = `${name.offsetWidth}|${name.offsetHeight}`;
    if (!cuts.has(key)) cuts.set(key, cutLens(name.offsetWidth, name.offsetHeight, 1));
    return cuts.get(key);
  };
  const draw = () => {
    const sx = Math.min(.14, Math.abs(speed.x) / 9000), sy = Math.min(.3, Math.abs(speed.y) / 5000);
    lens.style.transform = `translate(${at.x}px, ${at.y}px) scale(${(1 + sx - sy / 5) * at.w / goal.w}, ${1 + sy - sx / 2})`;
  };
  const tick = now => {
    const dt = Math.min(.05, Math.max(0, now - last) / 1000) / 8; last = now;
    for (let i = 0; i < 8; i++) for (const k of ['x', 'y', 'w']) {
      speed[k] += ((goal[k] - at[k]) * pull - drag * speed[k]) * dt; at[k] += speed[k] * dt;
    }
    if (lens.isConnected && Math.hypot(speed.x, speed.y, (goal.x - at.x) * 9, (goal.y - at.y) * 9, (goal.w - at.w) * 9) > 2) moving = requestAnimationFrame(tick);
    else { moving = 0; Object.assign(at, goal); speed.x = speed.y = speed.w = 0; }
    draw();
  };
  const aim = jump => {
    const name = names[selected];
    if (!name.offsetWidth) return;
    goal.x = name.offsetLeft; goal.y = name.offsetTop; goal.w = name.offsetWidth;
    const next = cut(name);
    if (worn !== next) wearLens(lens, worn = next);
    if (jump || still.matches) { Object.assign(at, goal); speed.x = speed.y = speed.w = 0; draw(); }
    else if (!moving) { last = performance.now(); moving = requestAnimationFrame(tick); }
  };
  const mark = index => {
    selected = index;
    names.forEach((n, i) => {
      n.setAttribute('aria-selected', String(i === index)); n.tabIndex = i === index ? 0 : -1;
      panels[i].hidden = i !== index; if (shots[i]) shots[i].hidden = i !== index;
    });
    show.dataset.kind = shots[index]?.dataset.kind ?? 'none';
    turn(venus, index * .32);
  };
  /** The old picture and words go the way the lens goes, the new ones follow from the other side, and the card slides to its new place. */
  function change(index) {
    const column = names[1].offsetTop > names[0].offsetTop, way = index > selected ? 1 : -1;
    const shift = rem => column ? `0 ${way * rem}rem` : `${way * rem}rem 0`;
    const enter = {duration: time('slow'), easing: token('e-out')}, leave = {duration: time('normal'), easing: token('e-out'), fill: 'forwards'};
    const shot = shots[selected], panel = panels[selected], was = card.getBoundingClientRect(), old = shot?.getBoundingClientRect();
    // A quick second choice takes over from wherever the first one had got to.
    const seen = [shot, panel].map(el => el ? getComputedStyle(el).opacity : 0);
    for (const end of leaving) end();
    leaving = [];
    mark(index);
    const now = card.getBoundingClientRect(), base = frame.getBoundingClientRect();
    const go = (el, opacity, place) => {
      if (!el) return;
      el.classList.add('lg-leaving'); Object.assign(el.style, place);
      const run = el.animate(still.matches ? {opacity: [opacity, 0]} : {opacity: [opacity, 0], translate: ['0 0', shift(-1.2)]}, leave);
      const end = () => { run.cancel(); el.classList.remove('lg-leaving'); el.removeAttribute('style'); };
      run.onfinish = end; leaving.push(end);
    };
    go(shot, seen[0], old && {left: `${old.left - base.left}px`, top: `${old.top - base.top}px`, width: `${old.width}px`});
    go(panel, seen[1]);
    const come = rem => still.matches ? {opacity: [0, 1]} : {opacity: [0, 1], translate: [shift(rem), '0 0']};
    const runs = [shots[index]?.animate(come(2), enter), panels[index].animate(come(.8), enter)];
    const dx = was.left - now.left, dy = was.top - now.top;
    if (!still.matches && Math.hypot(dx, dy) > 1) runs.push(card.animate({translate: [`${dx}px ${dy}px`, '0 0']}, enter));
    leaving.push(() => runs.forEach(run => run?.cancel()));
  }
  function select(index) {
    if (index === selected) return;
    change(index);
    if (list.scrollWidth > list.clientWidth + 1)
      list.scrollTo({left: names[index].offsetLeft - (list.clientWidth - names[index].offsetWidth) / 2, behavior: still.matches ? 'auto' : 'smooth'});
    aim();
  }
  // Before the list is reached: the other pictures, and a lens for every name, one at a time.
  new IntersectionObserver(([entry], watch) => {
    if (!entry.isIntersecting) return;
    watch.disconnect();
    const wait = globalThis.requestIdleCallback ?? (run => setTimeout(run, 50)), left = [...names.map(name => () => cut(name)), ...['phone', 'window', 'none'].map(kind => () => prepare(kind))];
    const next = () => { if (left.length && list.isConnected) { left.shift()(); wait(next); } };
    wait(next);
    for (const image of root.querySelectorAll('.lg-shot img')) image.loading = 'eager';
  }, {rootMargin: '150% 0%'}).observe(root);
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
  mark(0); aim(true);
}

/** The header turns to glass once the page moves, and the tab bar takes a ride. What only moves with the scroll is in home.css. */
function follow(ride) {
  const stage = document.getElementById('lg-space'), header = document.querySelector('.md-header');
  let top = 0, length = 1, queued = false, scrolled = null;
  const measure = () => { top = stage.getBoundingClientRect().top + scrollY; length = Math.max(1, stage.offsetHeight - innerHeight); ask(); };
  const update = () => {
    queued = false;
    const on = stage.isConnected && scrollY > 24;
    if (on !== scrolled) header.classList.toggle('lg-scrolled', scrolled = on);
    if (!stage.isConnected) { removeEventListener('scroll', ask); sizes.disconnect(); return; }
    if (!still.matches && scrollY > top - innerHeight && scrollY < top + length + innerHeight) ride(Math.min(1, Math.max(0, (scrollY - top) / length)));
  };
  const ask = () => { if (!queued) { queued = true; requestAnimationFrame(update); } };
  const sizes = new ResizeObserver(measure);
  sizes.observe(stage); sizes.observe(document.documentElement);
  addEventListener('scroll', ask, {passive: true});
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

/**
 * The first time the browser draws a kind of glass it has to build the GPU program for it: 50 to 230 ms on a laptop's own
 * graphics, and nothing moves meanwhile. So each kind is drawn once, small and black on black left of the planet, while
 * the page still stands at its top. The programs differ for glass between two pixels, half faded or tilted, so those are there too.
 */
function warm(page) {
  if (!LiquidGlassElement.lensingSupported || innerWidth < 1000) return; // The others blur, and a phone's planet leaves no black.
  const box = document.createElement('div');
  box.className = 'lg-warm'; box.setAttribute('aria-hidden', 'true');
  const pane = '<liquid-glass variant="regular" scheme="dark"></liquid-glass><liquid-glass variant="clear" scheme="dark"></liquid-glass>';
  // The header; both glasses, the lens; then all of them half faded, as while a picture changes, and tilted, as while one arrives.
  box.innerHTML = `<i></i>${pane}<b class="lg-drop"></b><b class="lg-drop"></b><div class="lg-half">${pane}</div><div class="lg-tilt">${pane}</div>`;
  for (const lens of box.querySelectorAll('.lg-drop')) wearLens(lens, cutLens(60, 40, 1));
  page.append(box);
  setTimeout(() => box.remove(), 400);
}

/** Runs [work] once the page has loaded, its first movement has ended and the browser has nothing better to do. */
function afterwards(work) {
  const wait = globalThis.requestIdleCallback ?? (run => setTimeout(run, 50));
  const go = () => setTimeout(() => wait(work, {timeout: 1000}), time('rise'));
  if (document.readyState === 'complete') go(); else addEventListener('load', go, {once: true});
}

function start() {
  const hero = document.getElementById('lg-hero');
  if (!hero || hero.dataset.ready) return;
  hero.dataset.ready = 'true';
  heroLens(hero);
  const {ride, turn} = space(document.getElementById('lg-space'));
  for (const video of document.querySelectorAll('.lg-film video, .lg-beside video')) film(video);
  stacks(document.getElementById('stacks'), turn);
  follow(ride);
  afterwards(() => { if (hero.isConnected) warm(hero); });
}

// Material's instant navigation swaps the page without loading it again.
if (window.document$) window.document$.subscribe(start);
else start();

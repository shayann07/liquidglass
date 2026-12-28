/**
 * The front page's planets, turning. This side only tells the worker (planets-worker.mjs) which planets are on screen, how
 * large they are, which light to use and how far the page has scrolled. The still pictures stay until a planet's first frame
 * is ready, and remain where a worker cannot draw.
 */

const MOST = 1200; // Pixels on a side.

/** Turns every [data-planet] under [page]. [isDay] tells which light to use. Returns a function to call when that changes,
 *  with turn(holder, angle): a planet glides on to that angle, in radians, beside its own slow turn, and look(holder), for
 *  a planet that was hidden or shown where it stands. */
export function planets(page, isDay) {
  if (!HTMLCanvasElement.prototype.transferControlToOffscreen || typeof Worker === 'undefined') return Object.assign(() => {}, {turn() {}, look() {}});
  const still = matchMedia('(prefers-reduced-motion: reduce)');
  const holders = [...page.querySelectorAll('[data-planet]')], canvases = new Map(), inside = new Set(), turned = new Map();
  const worker = new Worker(new URL('./planets-worker.mjs', import.meta.url), {type: 'module'});
  const maps = new URL('./planets/', import.meta.url).href;
  const size = holder => Math.min(MOST, 2 * Math.round(holder.offsetWidth * Math.min(devicePixelRatio, 1.5) / 2));
  const tell = () => worker.postMessage({day: Number(isDay()), still: still.matches});

  worker.onmessage = ({data: index}) => { holders[index].append(canvases.get(index)); holders[index].classList.add('lg-live'); };
  worker.onerror = () => worker.terminate(); // An old browser without module workers or WebGL 2 there keeps the pictures.

  function begin(index) {
    if (canvases.has(index)) return;
    const canvas = document.createElement('canvas'), drawn = canvas.transferControlToOffscreen();
    canvases.set(index, canvas);
    worker.postMessage({index, id: holders[index].dataset.planet, canvas: drawn, side: size(holders[index]), maps}, [drawn]);
    if (turned.has(index)) turn(holders[index], turned.get(index)); // Asked for before the planet was there.
  }
  function turn(holder, angle) {
    const index = holders.indexOf(holder);
    turned.set(index, angle); worker.postMessage({index, set: {turn: angle}});
  }
  const near = new IntersectionObserver(changes => {
    for (const {isIntersecting, target} of changes) if (isIntersecting) { near.unobserve(target); begin(holders.indexOf(target)); }
  }, {rootMargin: '100% 100%'});
  const look = holder => worker.postMessage({index: holders.indexOf(holder),
    set: {seen: inside.has(holder) && getComputedStyle(holder).visibility !== 'hidden'}});
  const seen = new IntersectionObserver(changes => {
    for (const {isIntersecting, target} of changes) {
      if (isIntersecting) { inside.add(target); begin(holders.indexOf(target)); } else inside.delete(target);
      look(target);
    }
  });
  const sizes = new ResizeObserver(changes => {
    for (const {target} of changes) worker.postMessage({index: holders.indexOf(target), set: {side: size(target)}});
  });
  const scrolled = () => {
    if (page.isConnected) { worker.postMessage({scroll: scrollY}); return; }
    removeEventListener('scroll', scrolled); worker.terminate(); // Another page of the site has replaced this one.
  };
  // The first paint, the fonts and the glass come first.
  const start = () => {
    tell(); scrolled();
    addEventListener('scroll', scrolled, {passive: true});
    for (const holder of holders) { near.observe(holder); seen.observe(holder); sizes.observe(holder); }
  };
  if (document.readyState === 'complete') start(); else addEventListener('load', () => setTimeout(start, 200), {once: true});
  still.addEventListener('change', tell);
  return Object.assign(tell, {look, turn});
}

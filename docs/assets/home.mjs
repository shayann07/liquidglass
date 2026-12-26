/** The front page's glass: loads the web component and lets a pointer or the arrow keys move the lens. */
const component = new URL('../glass/index.mjs', import.meta.url);

function start() {
  const hero = document.getElementById('lg-hero');
  const lens = hero?.querySelector('liquid-glass');
  if (!lens || lens.dataset.ready) return;
  lens.dataset.ready = 'true';
  import(component);
  let grab = null;
  const place = (x, y) => {
    const maxX = hero.clientWidth - lens.offsetWidth, maxY = hero.clientHeight - lens.offsetHeight;
    lens.style.left = `${Math.min(Math.max(x, 0), maxX)}px`;
    lens.style.top = `${Math.min(Math.max(y, 0), maxY)}px`;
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

// Material's instant navigation swaps the page without loading it again.
if (window.document$) window.document$.subscribe(start);
else start();

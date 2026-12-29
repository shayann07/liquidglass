// web_demo_states.mjs <dist> <outdir>: forces each of the web demo's loader states in Playwright's Chromium
// and screenshots it (#78): loading, no WebAssembly GC (`WebAssembly.validate` stubbed), a failed download
// (every .wasm request aborted), an uncaught error while starting and after it, with an app that goes on and one that has stopped, a lost WebGL context, a tab in the background, a page left while it downloads, and a slow start
// before the app has started (atlas.js held for 20 s: the loader's notice says it is still downloading, not compiling)
// and after it (the same hold with the loader marked started, as Main.kt does: "still compiling"). Prints the
// loader's state and text and how many .wasm requests each made (none, for a browser that cannot run it).
// Then linking ahead (#78): it works, and each way it can fail. Every one of these must end with the app on screen and with the reason in
// data-glass on the loader; anything else fails the run. They need a demo that tools/record_web_programs.mjs has been over and, but for the first
// few, a browser with KHR_parallel_shader_compile, which software rendering has not: those are skipped, and the run says so.
//   node tools/web_demo_states.mjs apps/web/build/dist/wasmJs/productionExecutable /tmp/states
// Playwright comes from ports/web (npm ci there), else from a global `playwright` install. It uses Playwright's own
// Chromium; MEASURE_CHANNEL=chrome uses the installed Chrome instead, MEASURE_EXECUTABLE=<path> that Chromium, and MEASURE_ARGS="--flag --flag"
// adds launch flags (see measure_web_demo.mjs for those of a real GPU). ONLY=<text> runs the scenarios whose name contains it.
import { createRequire } from 'node:module'
import { fileURLToPath } from 'node:url'
import http from 'node:http'
import fs from 'node:fs'
import path from 'node:path'
const require = createRequire(path.join(path.dirname(fileURLToPath(import.meta.url)), '../ports/web/package.json'))
let chromium
try { ({ chromium } = require('@playwright/test')) } catch { ({ chromium } = createRequire(import.meta.url)('playwright')) }
const [dist, out] = process.argv.slice(2)
if (!dist || !out) { console.error('usage: node tools/web_demo_states.mjs <dist> <outdir>'); process.exit(2) }
fs.mkdirSync(out, { recursive: true })
const types = { '.html': 'text/html', '.js': 'text/javascript', '.wasm': 'application/wasm', '.json': 'application/json' }
const server = http.createServer((req, res) => {
    const file = path.join(dist, decodeURIComponent(new URL(req.url, 'http://x').pathname).replace(/\/$/, '/index.html'))
    fs.readFile(file, (err, body) => {
        if (err) { res.writeHead(404).end(); return }
        res.writeHead(200, { 'Content-Type': types[path.extname(file)] ?? 'application/octet-stream' }).end(body)
    })
})
await new Promise(r => server.listen(0, '127.0.0.1', r))
const url = `http://127.0.0.1:${server.address().port}/#material3`

const launch = { channel: process.env.MEASURE_CHANNEL || undefined, executablePath: process.env.MEASURE_EXECUTABLE || undefined, args: process.env.MEASURE_ARGS?.split(' ').filter(Boolean) }
async function scenario(name, setup, after, goto = {}) {
    if (process.env.ONLY && !name.includes(process.env.ONLY)) return
    const browser = await chromium.launch(launch)
    const page = await browser.newPage({ viewport: { width: 960, height: 600 } })
    const wasm = []
    page.on('request', r => { if (r.url().endsWith('.wasm')) wasm.push(r.url().split('/').pop()) })
    await setup?.(page)
    await page.goto(url, goto)
    const state = await after(page)
    const loader = await page.evaluate(() => {
        const l = document.getElementById('loader')
        return { state: l.dataset.state ?? 'loading', title: document.getElementById('loader-title').textContent, detail: document.getElementById('loader-detail').textContent }
    })
    await page.screenshot({ path: path.join(out, `${name}.png`), timeout: 60_000 }).catch(e => console.log(`  screenshot failed: ${e.message.split('\n')[0]}`))
    console.log(`${name}: ${JSON.stringify(loader)} wasm requests=${wasm.length} (${[...new Set(wasm)].length} files) ${state ?? ''}`)
    await browser.close()
}

const waitState = s => page => page.waitForFunction(v => document.getElementById('loader').dataset.state === v, s, { timeout: 120_000 }).then(() => '').catch(() => '(timed out)')

await scenario('no-wasm-gc', p => p.addInitScript(() => { WebAssembly.validate = () => false }), async p => { await p.waitForTimeout(1500); return '' })
await scenario('download-fail', p => p.route(/\.wasm$/, r => r.abort()), waitState('failed'))
await scenario('startup-error', p => p.addInitScript(() => {
    // An uncaught error while starting, after the downloads.
    addEventListener('DOMContentLoaded', () => setTimeout(() => { throw new Error('Simulated startup error') }, 300))
}), waitState('failed'))
await scenario('loading', null, async p => { await p.waitForTimeout(300); return '' })
// atlas.js is held for 20 s and the page is read as soon as the document commits: `goto` would otherwise wait for the
// script (the load event), and the notice would have moved on by the time it returned.
const holdAtlas = p => p.route(/atlas\.js$/, async r => { await new Promise(x => setTimeout(x, 20000)); await r.continue() })
const waitNotice = prefix => p => p.waitForFunction(t => document.getElementById('loader-detail').textContent.startsWith(t), prefix, { timeout: 30_000 }).then(() => '').catch(() => '(no notice)')
await scenario('slow-download', holdAtlas, waitNotice('Still downloading'), { waitUntil: 'commit' })
await scenario('slow-compile', async p => {
    await holdAtlas(p)
    // What Main.kt does when the Wasm has started, done by hand so the notice can be seen without a slow GPU.
    await p.addInitScript(() => addEventListener('DOMContentLoaded', () => { document.getElementById('loader').dataset.stage = 'started' }))
}, waitNotice('Your graphics card is still compiling'), { waitUntil: 'commit' })
await scenario('context-lost', null, async p => {
    // Lose the app's WebGL context once Skia has made it.
    await p.waitForFunction(() => [...document.querySelectorAll('*')].some(e => e.shadowRoot?.querySelector('canvas')), null, { timeout: 120_000 })
    await p.waitForTimeout(500)
    await p.evaluate(() => {
        const c = [...document.querySelectorAll('*')].map(e => e.shadowRoot?.querySelector('canvas')).find(Boolean)
        const gl = c.getContext('webgl2') || c.getContext('webgl')
        gl.getExtension('WEBGL_lose_context').loseContext()
    })
    return waitState('failed')(p)
})

// An uncaught error after the app is ready. An app that still answers index.html's question goes on; one that does not is reported, with a Reload.
async function errorLater(p, stopped) {
    await waitState('ready')(p); await p.waitForTimeout(2000)
    const before = await p.getAttribute('#loader', 'data-alive')
    await p.evaluate(() => setTimeout(() => { throw new Error('Simulated error in the running app') }))
    if (stopped) await waitState('failed')(p).then(() => p.waitForTimeout(600)) // the loader fades in over 0.3 s
    else await p.waitForFunction(b => document.getElementById('loader').dataset.alive !== (b ?? undefined), before, { timeout: 30_000 }).then(() => p.waitForTimeout(3000)).catch(() => {})
    const got = await p.evaluate(() => { const l = document.getElementById('loader'); return { state: l.dataset.state, alive: l.dataset.alive, title: document.getElementById('loader-title').textContent, seen: getComputedStyle(l).visibility !== 'hidden' && getComputedStyle(l).display !== 'none' && getComputedStyle(l).opacity !== '0', reload: [...l.querySelectorAll('a, button')].some(e => e.textContent.trim() === 'Reload' && e.offsetParent) } })
    const ok = stopped ? got.state === 'failed' && got.title === 'The demo has stopped.' && got.seen && got.reload && !got.alive : got.state === 'ready' && !!got.alive && !got.seen
    if (!ok) process.exitCode = 1
    return ok ? 'ok' : `WRONG: ${JSON.stringify(got)}`
}
// A tab in the background gives back the textures of its last pictures (44 to 17 MB when written); shown again and touched, it draws.
await scenario('hidden-tab', p => p.addInitScript(() => {
    const P = WebGL2RenderingContext.prototype, sizes = new Map(), bound = {}; let unit = 0; window.__draws = 0
    const before = (name, f) => { const o = P[name]; P[name] = function (...a) { f(...a); return o.apply(this, a) } }
    before('activeTexture', u => { unit = u }); before('bindTexture', (t, q) => { bound[unit] = q }); before('deleteTexture', q => sizes.delete(q))
    before('texStorage2D', (t, l, f, w, h) => sizes.set(bound[unit], w * h * 4)); before('texImage2D', (...a) => { if (a.length > 6) sizes.set(bound[unit], a[3] * a[4] * 4) })
    for (const name of ['drawArrays', 'drawElements', 'drawArraysInstanced', 'drawElementsInstanced']) before(name, () => { window.__draws++ })
    window.__megabytes = () => Math.round([...sizes.values()].reduce((a, b) => a + b, 0) / 1e6)
}), async p => {
    await waitState('ready')(p)
    const drag = async () => { await p.mouse.move(400, 556); await p.mouse.down(); for (let i = 0; i < 40; i++) { await p.mouse.move(400 + i * 4, 556); await p.waitForTimeout(16) } await p.mouse.up(); await p.waitForTimeout(2000) }
    const read = () => p.evaluate(() => ({ megabytes: window.__megabytes(), draws: window.__draws }))
    const show = hidden => p.evaluate(hidden => { Object.defineProperty(document, 'hidden', { configurable: true, get: () => hidden }); document.dispatchEvent(new Event('visibilitychange')) }, hidden)
    await drag(); const used = await read()
    await show(true); await p.waitForTimeout(1000); const hidden = await read()
    await show(false); await drag(); const again = await read()
    const ok = hidden.megabytes * 2 < used.megabytes && hidden.draws === used.draws && again.draws > hidden.draws
    if (!ok) process.exitCode = 1
    return `${ok ? 'ok' : 'WRONG'} ${JSON.stringify({ used, hidden, again })}`
})
// The page is left while it downloads, and the browser ends the downloads, as Safari does. Nothing is said while nobody sees it; seen again the
// page starts anew. A download that then fails too is reported.
for (const twice of [false, true]) await scenario(twice ? 'left-while-loading-and-offline' : 'left-while-loading', p => {
    p.loads = 0; const left = new Promise(r => { p.leave = r })
    // At the page's own request: its downloads begin before `domcontentloaded`, and those of the second load must go through.
    p.on('request', r => { if (r.isNavigationRequest()) p.loads++ })
    return p.route(/\.wasm$/, async r => { if (p.loads > 1 && !twice) return r.continue(); await left; return r.abort() })
}, async p => {
    const show = hidden => p.evaluate(hidden => { Object.defineProperty(document, 'hidden', { configurable: true, get: () => hidden }); document.dispatchEvent(new Event('visibilitychange')) }, hidden)
    await show(true); p.leave(); await p.waitForTimeout(1500)
    const away = await p.getAttribute('#loader', 'data-state')
    await Promise.all([p.waitForEvent('domcontentloaded'), show(false).catch(() => {})])
    const late = await waitState(twice ? 'failed' : 'ready')(p), state = await p.getAttribute('#loader', 'data-state')
    const ok = away === null && !late && p.loads === 2 && state === (twice ? 'failed' : 'ready')
    if (!ok) process.exitCode = 1
    return `${ok ? 'ok' : 'WRONG'} away=${away} loads=${p.loads}`
}, { waitUntil: 'domcontentloaded' })
await scenario('error-app-goes-on', null, p => errorLater(p, false))
await scenario('error-app-stopped', p => p.addInitScript(() => addEventListener('liquidglass-ask', e => e.stopImmediatePropagation())), p => errorLater(p, true))
// The app answers once and stops, and the second error comes before the page has seen that answer.
await scenario('error-twice-app-stopped', p => p.addInitScript(() => {
    let asks = 0
    addEventListener('liquidglass-ask', e => { if (++asks > 1) e.stopImmediatePropagation() })
    addEventListener('DOMContentLoaded', () => new MutationObserver(() => dispatchEvent(new ErrorEvent('error', { message: 'A second simulated error' })))
        .observe(document.getElementById('loader'), { attributeFilter: ['data-alive'] }))
}), async p => {
    await waitState('ready')(p); await p.waitForTimeout(2000)
    await p.evaluate(() => setTimeout(() => { throw new Error('Simulated error in the running app') }))
    await waitState('failed')(p)
    const ok = await p.evaluate(() => document.getElementById('loader-title').textContent === 'The demo has stopped.' && document.getElementById('loader-detail').textContent.includes('second'))
    if (!ok) process.exitCode = 1
    return ok ? 'ok' : 'WRONG'
})

// Linking ahead. `expected` is what data-glass must say; `most` and `least` bound how long the page may hold the app, in seconds.
const recorded = fs.readdirSync(dist).find(f => /^programs-[0-9a-f]+\.json$/.test(f))
const parallel = await (async () => {
    const browser = await chromium.launch(launch)
    try { return await (await browser.newPage()).evaluate(() => !!document.createElement('canvas').getContext('webgl2')?.getExtension('KHR_parallel_shader_compile')) } finally { await browser.close() }
})()
async function glass(name, expected, { setup, needsParallel = true, least = 0, most = 150, heavy, repeat }) {
    name = `glass-${name}`
    if (process.env.ONLY && !name.includes(process.env.ONLY)) return
    if (!recorded || needsParallel && !parallel) { console.log(`${name}: SKIPPED, ${recorded ? 'this browser has no KHR_parallel_shader_compile' : 'no programs-*.json in the demo'}`); return }
    await scenario(name, async p => {
        await p.addInitScript(() => {
            window.__links = []; window.__end = {}
            const P = WebGL2RenderingContext.prototype, sizes = new WeakMap(), own = new WeakMap()
            const source = P.shaderSource, attach = P.attachShader, link = P.linkProgram, get = P.getProgramParameter
            P.shaderSource = function (s, t) { sizes.set(s, t.length); return source.call(this, s, t) }
            P.attachShader = function (p, s) { own.set(p, Math.max(own.get(p) ?? 0, sizes.get(s))); return attach.call(this, p, s) }
            // The app's canvas is in the page, the one that links ahead is not.
            P.linkProgram = function (p) { const t = performance.now(), r = link.call(this, p); if (this.canvas.isConnected) window.__links.push({ p, size: own.get(p), ms: performance.now() - t }); return r }
            P.getProgramParameter = function (p, n) { const t = performance.now(), r = get.call(this, p, n), l = n === this.LINK_STATUS && window.__links.find(l => l.p === p); if (l) l.ms += performance.now() - t; return r }
            new MutationObserver(() => { const l = document.getElementById('loader'); if (l?.dataset.glass && l.dataset.glass !== 'linking') window.__end[l.dataset.glass] ??= performance.now() / 1000 }).observe(document, { subtree: true, childList: true, attributes: true })
        })
        await setup?.(p)
    }, async p => {
        // With programs still linking the app opens on plain surfaces first, and glass follows.
        const whole = () => p.waitForFunction(() => { const l = document.getElementById('loader').dataset; return l.state === 'ready' && l.surface !== 'plain' }, null, { timeout: 120_000 }).then(() => '').catch(() => '(timed out)')
        const first = repeat ? await whole() : ''
        if (repeat) { await p.waitForTimeout(700); await p.reload() }
        const late = await whole()
        const got = await p.evaluate(() => ({ state: document.getElementById('loader').dataset.state, glass: document.getElementById('loader').dataset.glass, end: window.__end, heavy: window.__links.filter(l => l.size > 8000).map(l => Math.round(l.ms)) }))
        const held = got.end[got.glass] ?? 0, wrong = []
        if (got.state !== 'ready') wrong.push('the app is not on screen')
        if (first) wrong.push('the first visit never showed its glass')
        if (late) wrong.push('the glass never came')
        if (got.glass !== expected) wrong.push(`data-glass is ${got.glass}, not ${expected}`)
        if (held < least || held > most) wrong.push(`held for ${held.toFixed(1)} s, not ${least} to ${most}`)
        // With the texts linked ahead no large one may take the app long; without them the app must have linked them itself.
        if (heavy === 'ready' && !(got.heavy.length && Math.max(...got.heavy) < 300)) wrong.push('the app waited for a large program')
        if (wrong.length) process.exitCode = 1
        return `glass=${got.glass} at ${held.toFixed(1)} s, large programs in the app: ${got.heavy.join(', ')} ms ${wrong.length ? `WRONG: ${wrong.join('; ')}` : 'ok'}`
    })
}
const file = /programs-[0-9a-f]+\.json/
const changed = change => p => p.route(file, r => { const data = JSON.parse(fs.readFileSync(path.join(dist, recorded), 'utf8')); change(data); return r.fulfill({ json: data }) })
const early = { needsParallel: false }
await glass('page-without-file', 'no-file', { ...early, setup: p => p.route(/\/$/, r => r.fulfill({ contentType: 'text/html', body: fs.readFileSync(path.join(dist, 'index.html'), 'utf8').replace(/\/\* glass-programs \*\/'[^']*'/, 'null') })) })
await glass('file-missing', 'no-file', { ...early, most: 5, setup: p => p.route(file, r => r.fulfill({ status: 404 })) })
await glass('file-garbled', 'no-file', { ...early, most: 5, setup: p => p.route(file, r => r.fulfill({ body: '{"wasm":' })) })
await glass('file-never-arrives', 'no-file', { ...early, least: 9, most: 14, setup: p => p.route(file, () => {}) })
await glass('file-of-another-build', 'stale', { ...early, most: 5, setup: changed(d => { d.wasm = ['0123456789abcdef.wasm'] }) })
await glass('file-with-no-lines', 'error', { setup: changed(d => { delete d.lines }) })
await glass('other-browser', 'not-measured', { ...early, setup: p => p.addInitScript(() => Object.defineProperty(Navigator.prototype, 'userAgentData', { get: () => undefined })) })
await glass('no-extension', 'no-extension', { ...early, setup: p => p.addInitScript(() => { const get = WebGL2RenderingContext.prototype.getExtension; WebGL2RenderingContext.prototype.getExtension = function (n) { return n === 'KHR_parallel_shader_compile' ? null : get.call(this, n) } }) })
await glass('linked', 'linked', { heavy: 'ready' })
await glass('second-visit', 'remembered', { heavy: 'ready', most: 1, repeat: true })
// A line of the texts differs from what the app writes: nothing can notice beforehand, so the app links again.
await glass('texts-out-of-date', 'linked', { setup: changed(d => { d.lines = d.lines.map(l => l === 'precision mediump float;' ? 'precision mediump float; ' : l) }) })
await glass('text-does-not-link', 'error', { setup: changed(d => { d.programs[d.planets[0]].fragment = [0] }) })
const never = after => p => p.addInitScript(after => {
    const get = WebGL2RenderingContext.prototype.getProgramParameter; let done = 0
    WebGL2RenderingContext.prototype.getProgramParameter = function (p, n) { if (n !== 0x91B1) return get.call(this, p, n); const r = done < after && get.call(this, p, n); if (r) done++; return r }
}, after)
await glass('no-link-completes', 'timeout', { least: 14, most: 20, setup: never(0) })
await glass('second-link-never-completes', 'timeout', { least: 44, most: 60, setup: never(1) })
// The browser reports the loss only once the running links are through, so the hold is as long as for `linked`.
await glass('hidden-context-lost', 'lost', { setup: p => p.addInitScript(() => {
    const link = WebGL2RenderingContext.prototype.linkProgram
    WebGL2RenderingContext.prototype.linkProgram = function (p) { const r = link.call(this, p); if (!this.canvas.isConnected && !window.__lost) { window.__lost = true; const e = this.getExtension('WEBGL_lose_context'); setTimeout(() => e.loseContext(), 200) } return r }
}) })
server.close()

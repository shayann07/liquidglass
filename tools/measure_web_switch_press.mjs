// measure_web_switch_press.mjs <distA> <distB> [rounds] [outdir] [switch|segmented]: the freeze of the first press of the Material 3 Switch in
// the web demo (#78). One new browser and profile per load (cold HTTP and GPU shader caches), A then B in each round.
// After `ready` it presses the switch at (832, 651) of a 1280 x 800 window four times: twice held 350 ms and dragged 25 px, once
// held 2 s without moving, once tapped for 60 ms. For each press it prints
//   took    the whole scripted press, about 1.4 s of it scripted for the first two (as review/atlas/web-cold-load-2026-12-25)
//   frozen  the longest gap between two animation frames from the press on
//   links   every program linked in it that is over 8000 characters or took over 100 ms, as ms/characters
//   lens    draws of the clear lens (uProfile 3, or its own program), which must not be 0: a missed press is no result
// and saves <outdir>/<A|B>-<round>-{ready,held,after}.png and .json (all links).
// `segmented` presses the segmented row at (640, 106) instead, and `lens` counts draws of its selector's body (uBodyKind not 0). It adds a
// fifth press, `sweep`: a slow drag over the row and back, one pixel a frame, so the selector passes every place it can have.
// Which press meets a slow link is chance, so the summary also gives the worst of the first four presses of each load, the
// sweep, and how many programs over 8000 characters were linked after `ready`.
// MEASURE_SOURCES=1 also saves every program text over 8000 characters as <outdir>/<A|B>-<round>-<n>-<characters>.frag.
// `skia errors` counts console messages of Skia's shader compiler ("division by zero" and the like): glass that was not drawn.
// The Chromium is chosen as in measure_web_demo.mjs: MEASURE_EXECUTABLE, MEASURE_ARGS, MEASURE_CHANNEL.
import { createRequire } from 'node:module'
import { fileURLToPath } from 'node:url'
import fs from 'node:fs'
import http from 'node:http'
import path from 'node:path'
const require = createRequire(path.join(path.dirname(fileURLToPath(import.meta.url)), '../ports/web/package.json'))
let chromium
try { ({ chromium } = require('@playwright/test')) } catch { ({ chromium } = createRequire(import.meta.url)('playwright')) }
const [distA, distB, roundsArg = '5', out = '.', control = 'switch'] = process.argv.slice(2)
const at = { switch: [832, 651], segmented: [640, 106] }[control]
if (!distA || !distB || !at) { console.error('usage: node tools/measure_web_switch_press.mjs <distA> <distB> [rounds] [outdir] [switch|segmented]'); process.exit(2) }
fs.mkdirSync(out, { recursive: true })
const executablePath = process.env.MEASURE_EXECUTABLE || undefined
const args = process.env.MEASURE_ARGS?.split(' ').filter(Boolean)
const channel = executablePath || process.env.MEASURE_CHANNEL === 'bundled' ? undefined : (process.env.MEASURE_CHANNEL ?? 'chrome')
const types = { '.html': 'text/html', '.js': 'text/javascript', '.wasm': 'application/wasm', '.json': 'application/json' }

async function serve(dist) {
    const root = path.resolve(dist)
    const server = http.createServer((req, res) => {
        const file = path.resolve(root, '.' + decodeURIComponent(new URL(req.url, 'http://x').pathname).replace(/\/$/, '/index.html'))
        if (file !== root && !file.startsWith(root + path.sep)) { res.writeHead(403).end(); return }
        fs.readFile(file, (err, body) => {
            if (err) { res.writeHead(404).end(); return }
            res.writeHead(200, { 'Content-Type': types[path.extname(file)] ?? 'application/octet-stream' }).end(body)
        })
    })
    await new Promise(r => server.listen(0, '127.0.0.1', r))
    return server
}

const hook = control => {
    const L = window.__lg = { links: [], lens: 0, gap: 0, texts: [] }
    const P = WebGL2RenderingContext.prototype
    const text = new WeakMap(), sources = new WeakMap(), pending = new WeakMap(), profile = new WeakMap(), body = new WeakMap(), lensProgram = new WeakSet(), drawsLens = new WeakSet()
    let current = null
    const wrap = (name, f) => { const o = P[name]; P[name] = function (...a) { return f.call(this, (...b) => o.apply(this, b), ...a) } }
    wrap('shaderSource', (o, s, t) => { text.set(s, t); return o(s, t) })
    wrap('attachShader', (o, p, s) => { (sources.get(p) ?? sources.set(p, []).get(p)).push(text.get(s) ?? ''); return o(p, s) })
    wrap('linkProgram', (o, p) => {
        const at = performance.now(), r = o(p), srcs = sources.get(p) ?? []
        const entry = { at: Math.round(at), ms: performance.now() - at, chars: Math.max(0, ...srcs.map(s => s.length)) }
        // The lens's own program declares no uProfile uniform but is still the material.
        if (srcs.some(s => /uHeldLens_S1/.test(s) && /uRefractBand_S1/.test(s) && /uCounterLight_S1/.test(s) && !/uniform \w+ float uProfile_S1/.test(s))) lensProgram.add(p)
        if (entry.chars > 8000) L.texts.push({ link: L.links.length, text: srcs.find(s => s.length === entry.chars) })
        L.links.push(entry); pending.set(p, entry)
        return r
    })
    const status = P.getProgramParameter
    P.getProgramParameter = function (p, name) {
        const t = performance.now(), r = status.call(this, p, name), entry = pending.get(p)
        if (entry && name === this.LINK_STATUS) { entry.ms += performance.now() - t; pending.delete(p) }
        return r
    }
    wrap('getUniformLocation', (o, p, n) => { const r = o(p, n); if (r && /^uProfile_S1/.test(n)) profile.set(r, p); if (r && /^uBodyKind_S1/.test(n)) body.set(r, p); return r })
    const set = (l, v) => {
        const p = l && (control === 'switch' ? profile : body).get(l)
        if (p) { if (control === 'switch' ? v === 3 : v !== 0) drawsLens.add(p); else drawsLens.delete(p) }
    }
    wrap('uniform1f', (o, l, v) => { set(l, v); return o(l, v) })
    wrap('uniform1fv', (o, l, v, ...r) => { set(l, v[r[0] ?? 0]); return o(l, v, ...r) })
    wrap('useProgram', (o, p) => { current = p; return o(p) })
    for (const f of ['drawArrays', 'drawElements', 'drawArraysInstanced', 'drawElementsInstanced', 'drawRangeElements'])
        wrap(f, (o, ...a) => { if (current && (control === 'switch' && lensProgram.has(current) || drawsLens.has(current))) L.lens++; return o(...a) })
    let last = null
    const tick = now => { const t = performance.now(); if (last !== null) L.gap = Math.max(L.gap, t - last); last = t; requestAnimationFrame(tick) }
    requestAnimationFrame(tick)
    new MutationObserver(() => {
        const s = document.getElementById('loader')?.dataset.state
        if ((s === 'ready' || s === 'failed') && !L.ready) { L.ready = performance.now(); L.state = s }
    }).observe(document, { subtree: true, childList: true, attributes: true })
}

const servers = { A: await serve(distA), B: await serve(distB) }
const took = { A: [], B: [] }, frozen = { A: [], B: [] }, worst = { A: [], B: [] }, sweep = { A: [], B: [] }, late = { A: [], B: [] }, ready = { A: [], B: [] }
for (let round = 1; round <= Number(roundsArg); round++) for (const build of ['A', 'B']) {
    const browser = await chromium.launch({ channel, executablePath, args, headless: true })
    try {
        const page = await (await browser.newContext({ viewport: { width: 1280, height: 800 } })).newPage()
        page.on('pageerror', e => console.log(`  pageerror: ${e.message}`))
        let errors = 0
        page.on('console', m => { if (/Shader compilation error|division by zero/.test(m.text())) errors++ })
        await page.addInitScript(hook, control)
        await page.goto(`http://127.0.0.1:${servers[build].address().port}/#material3`, { waitUntil: 'commit' })
        await page.waitForFunction(() => window.__lg.ready, null, { timeout: 240_000, polling: 250 })
        await page.waitForTimeout(3000)
        const shot = name => page.screenshot({ path: path.join(out, `${build}-${round}-${name}.png`), timeout: 60_000 })
        await shot('ready')
        const load = await page.evaluate(() => ({ ready: Math.round(__lg.ready), state: __lg.state, links: __lg.links.length, link: Math.round(__lg.links.reduce((a, l) => a + l.ms, 0)) }))
        console.log(`${build} round ${round}: ready ${load.ready} ms (${load.state}), ${load.links} programs, link time ${load.link} ms`)
        const drag = async () => { await page.waitForTimeout(350); await page.mouse.move(at[0] + 25, at[1], { steps: 6 }); await page.waitForTimeout(200) }
        const presses = [['first', drag], ['second', drag], ['still', async () => { await page.waitForTimeout(2000); await shot('held') }], ['tap', () => page.waitForTimeout(60)]]
        if (control === 'segmented') presses.push(['sweep', async () => {
            for (const [from, to] of [[at[0], at[0] + 230], [at[0] + 230, at[0] - 230]]) for (let x = from; x !== to; x += Math.sign(to - from)) {
                await page.mouse.move(x, at[1]); await page.evaluate(() => new Promise(requestAnimationFrame))
            }
        }])
        const gaps = []
        let lateHere = 0
        for (const [name, hold] of presses) {
            const before = await page.evaluate(() => { __lg.gap = 0; __lg.lens = 0; return __lg.links.length })
            const t = Date.now()
            await page.mouse.move(...at); await page.mouse.down(); await hold(); await page.mouse.up()
            await page.waitForTimeout(700); await page.evaluate(() => 1)
            const elapsed = Date.now() - t
            const r = await page.evaluate(b => ({ gap: Math.round(__lg.gap), lens: __lg.lens, links: __lg.links.slice(b) }), before)
            const heavy = r.links.filter(l => l.chars > 8000 || l.ms > 100).map(l => `${Math.round(l.ms)}/${l.chars}`)
            console.log(`  ${name.padEnd(6)} took ${elapsed}  frozen ${r.gap}  lens draws ${r.lens}  programs ${r.links.length}  links ${heavy.join(' ') || 'none'}`)
            lateHere += r.links.filter(l => l.chars > 8000).length
            if (name === 'sweep') sweep[build].push(r.gap); else gaps.push(r.gap)
            if (!r.lens) console.log('  NO LENS WAS DRAWN: this press is no result')
            else if (name === 'first') { took[build].push(elapsed); frozen[build].push(r.gap) }
        }
        worst[build].push(Math.max(...gaps)); late[build].push(lateHere); ready[build].push(load.ready)
        await shot('after')
        const texts = await page.evaluate(() => __lg.texts.splice(0))
        if (process.env.MEASURE_SOURCES) for (const { link, text } of texts) fs.writeFileSync(path.join(out, `${build}-${round}-${link}-${text.length}.frag`), text)
        fs.writeFileSync(path.join(out, `${build}-${round}.json`), JSON.stringify(await page.evaluate(() => __lg)))
        const gpu = await page.evaluate(() => { const g = document.createElement('canvas').getContext('webgl2'); return g.getParameter(g.getExtension('WEBGL_debug_renderer_info').UNMASKED_RENDERER_WEBGL) })
        console.log(`  ${gpu}  ${browser.version()}  skia errors ${errors}`)
    } finally { await browser.close() }
}
const median = a => { const s = [...a].sort((x, y) => x - y); return s.length ? (s[(s.length - 1) >> 1] + s[s.length >> 1]) / 2 : NaN }
for (const b of ['A', 'B']) console.log(`${b}: first press, ${took[b].length} loads: frozen median ${median(frozen[b])} (${frozen[b].join(', ')}) ms; took median ${median(took[b])} (${took[b].join(', ')}) ms`)
for (const b of ['A', 'B']) {
    const line = [['worst of four presses, frozen', worst], ['sweep, frozen', sweep], ['large programs after ready', late], ['ready', ready]]
    console.log(`${b}: ` + line.filter(([, v]) => v[b].length).map(([n, v]) => `${n} median ${median(v[b])} (${v[b].join(', ')})`).join('; '))
}
for (const s of Object.values(servers)) s.close()

// measure_web_link_ahead.mjs <before> <after> [rounds] [routes] [cold|warm]: two builds of the web demo in turns, for #78.
//   cold  one new browser per visit (nothing cached), before then after in each round. Prints for each visit
//           ready   when the loader left, on the page's clock
//           glassy  when the app was drawn with real glass: `ready`, unless it opened on plain surfaces
//           link    how long the app's own context waited for linked programs (the page's hidden one, which links ahead, is left out)
//           freeze  the longest gap between two animation frames up to `ready`, with when it began, and the longest main-thread task
//           glass   how linking ahead ended (data-glass on the loader), with when; nothing for a build without it
//         and checks the rule of review/atlas/web-link-ahead-2026-12-27: `ready` not later, the freeze at least 80 % shorter, in every pair.
//   warm  one profile per build; one visit fills its caches, then `rounds` visits in turns, a new page each.
// routes: comma-separated, `material3,atlas` by default. LOAD_COMMAND=<command> prints a number before each visit (how busy the machine is).
// SHOTS=<dir> saves a screenshot of each cold visit, 1 s after `ready`.
// The Chromium is chosen as in measure_web_demo.mjs: MEASURE_EXECUTABLE, MEASURE_ARGS, MEASURE_CHANNEL. Set TEMP to move its profiles.
//   node tools/measure_web_link_ahead.mjs <dist before> <dist after> 5 material3,atlas cold
import { createRequire } from 'node:module'
import { fileURLToPath } from 'node:url'
import { execSync } from 'node:child_process'
import fs from 'node:fs'
import http from 'node:http'
import path from 'node:path'
import zlib from 'node:zlib'
const require = createRequire(path.join(path.dirname(fileURLToPath(import.meta.url)), '../ports/web/package.json'))
let chromium
try { ({ chromium } = require('@playwright/test')) } catch { ({ chromium } = createRequire(import.meta.url)('playwright')) }
const [before, after, roundsArg = '5', routesArg = 'material3,atlas', kind = 'cold'] = process.argv.slice(2)
if (!before || !after) { console.error('usage: node tools/measure_web_link_ahead.mjs <before> <after> [rounds] [routes] [cold|warm]'); process.exit(2) }
const rounds = Number(roundsArg), routes = routesArg.split(',')
const executablePath = process.env.MEASURE_EXECUTABLE || undefined
const args = process.env.MEASURE_ARGS?.split(' ').filter(Boolean)
const channel = executablePath || process.env.MEASURE_CHANNEL === 'bundled' ? undefined : (process.env.MEASURE_CHANNEL ?? 'chrome')
const types = { '.html': 'text/html', '.js': 'text/javascript', '.wasm': 'application/wasm', '.json': 'application/json' }

// As GitHub Pages serves it: gzip, ten minutes of cache.
async function serve(dist) {
    const root = path.resolve(dist), zipped = new Map()
    const server = http.createServer((req, res) => {
        const file = path.resolve(root, '.' + decodeURIComponent(new URL(req.url, 'http://x').pathname).replace(/\/$/, '/index.html'))
        if (!file.startsWith(root + path.sep) || !fs.existsSync(file)) { res.writeHead(404).end(); return }
        const type = types[path.extname(file)]
        if (!zipped.has(file)) zipped.set(file, type ? zlib.gzipSync(fs.readFileSync(file), { level: 6 }) : fs.readFileSync(file))
        res.writeHead(200, { 'Content-Type': type ?? 'application/octet-stream', 'Cache-Control': 'max-age=600', ...(type ? { 'Content-Encoding': 'gzip' } : {}) }).end(zipped.get(file))
    })
    await new Promise(r => server.listen(0, '127.0.0.1', r))
    return server
}

const hook = () => {
    const m = window.__m = { links: [], gaps: [], tasks: [] }, P = WebGL2RenderingContext.prototype, sizes = new WeakMap(), sources = new WeakMap(), waiting = new WeakMap()
    new PerformanceObserver(l => l.getEntries().forEach(e => m.tasks.push([Math.round(e.startTime), Math.round(e.duration)]))).observe({ type: 'longtask', buffered: true })
    const wrap = (name, f) => { const call = P[name]; P[name] = function (...a) { return f.call(this, () => call.apply(this, a), ...a) } }
    // Compose's canvas is in the page; the one that links ahead never is.
    const app = gl => gl.canvas.isConnected
    wrap('shaderSource', (go, s, t) => { sources.set(s, t.length); return go() })
    wrap('attachShader', (go, p, s) => { sizes.set(p, Math.max(sizes.get(p) ?? 0, sources.get(s) ?? 0)); return go() })
    wrap('linkProgram', function (go, p) {
        const t = performance.now(), r = go()
        if (app(this)) { const e = { at: Math.round(t), ms: performance.now() - t, chars: sizes.get(p) }; m.links.push(e); waiting.set(p, e) }
        return r
    })
    wrap('getProgramParameter', function (go, p, name) {
        const t = performance.now(), r = go(), e = name === this.LINK_STATUS && waiting.get(p)
        if (e) { e.ms += performance.now() - t; waiting.delete(p) }
        return r
    })
    let last; const tick = now => { if (last !== undefined) m.gaps.push([Math.round(last), Math.round(now - last)]); last = now; requestAnimationFrame(tick) }; requestAnimationFrame(tick)
    new MutationObserver(() => {
        const l = document.getElementById('loader'); if (!l) return
        if (l.dataset.stage && !m.started) m.started = Math.round(performance.now())
        if (l.dataset.glass && l.dataset.glass !== 'linking' && !m.glass) m.glass = [l.dataset.glass, Math.round(performance.now())]
        if (l.dataset.surface === 'glass' && !m.glassy) m.glassy = Math.round(performance.now())
        if (/ready|failed/.test(l.dataset.state) && !m.ready) { m.state = l.dataset.state; m.ready = Math.round(performance.now()) }
    }).observe(document, { subtree: true, attributes: true, childList: true })
}
const longest = list => list.reduce((a, b) => b[1] > a[1] ? b : a, [0, 0])
async function visit(context, server, route, shot) {
    const page = await context.newPage()
    try {
        await page.addInitScript(hook)
        await page.goto(`http://127.0.0.1:${server.address().port}/#${route}`, { waitUntil: 'commit' })
        await page.waitForFunction(() => window.__m?.ready && (window.__m.state !== 'ready' || document.getElementById('loader').dataset.surface !== 'plain'), null, { timeout: 180_000, polling: 250 })
        if (shot) { await page.waitForTimeout(1000); await page.screenshot({ path: shot }) }
        const m = await page.evaluate(() => window.__m)
        if (m.state !== 'ready') throw new Error('the demo failed to start')
        // A build that opens on plain surfaces is finished, and its freezes counted, once its glass is there.
        m.glassy ??= m.ready
        const until = list => list.filter(g => g[0] < m.glassy), links = m.links.filter(l => l.at < m.glassy)
        return { ready: m.ready, glassy: m.glassy, link: Math.round(links.reduce((a, l) => a + l.ms, 0)), programs: links.length, freeze: longest(until(m.gaps)), task: longest(until(m.tasks)), started: m.started, glass: m.glass }
    } finally { await page.close() }
}
const load = () => process.env.LOAD_COMMAND ? execSync(process.env.LOAD_COMMAND).toString().trim() : undefined
const median = list => { const s = [...list].sort((a, b) => a - b), n = s.length; return n % 2 ? s[(n - 1) / 2] : (s[n / 2 - 1] + s[n / 2]) / 2 }
const say = (route, build, round, r) => console.log(`${route} ${round} ${build.padEnd(6)} ready ${r.ready}  glassy ${r.glassy}  link ${r.link} (${r.programs})  freeze ${r.freeze[1]} at ${r.freeze[0]}  task ${r.task[1]} at ${r.task[0]}  started ${r.started}${r.glass ? `  glass ${r.glass.join(' at ')}` : ''}${r.load ? `  load ${r.load}` : ''}`)

const servers = { before: await serve(before), after: await serve(after) }, launch = { channel, executablePath, args }
for (const route of routes) {
    const got = { before: [], after: [] }
    if (kind === 'cold') for (let i = 1; i <= rounds; i++) for (const build of ['before', 'after']) {
        const busy = load(), browser = await chromium.launch(launch)
        try {
            const context = await browser.newContext({ viewport: { width: 1280, height: 800 } })
            const r = { ...await visit(context, servers[build], route, process.env.SHOTS && path.join(process.env.SHOTS, `${route}-${i}-${build}.png`)), load: busy }
            got[build].push(r); say(route, build, i, r)
        } finally { await browser.close() }
    } else {
        const browsers = {}
        try {
            for (const build of ['before', 'after']) {
                browsers[build] = await chromium.launch(launch)
                browsers[build].page = await browsers[build].newContext({ viewport: { width: 1280, height: 800 } })
                await visit(browsers[build].page, servers[build], route)
            }
            for (let i = 1; i <= rounds; i++) for (const build of i % 2 ? ['before', 'after'] : ['after', 'before']) {
                const busy = load(), r = { ...await visit(browsers[build].page, servers[build], route), load: busy }
                got[build].push(r); say(route, build, i, r)
            }
        } finally { for (const b of Object.values(browsers)) await b.close() }
    }
    for (const build of ['before', 'after']) console.log(`${route} median ${build}: ready ${median(got[build].map(r => r.ready))}  link ${median(got[build].map(r => r.link))}  freeze ${median(got[build].map(r => r.freeze[1]))}`)
    if (kind === 'cold') got.before.forEach((b, i) => {
        const a = got.after[i], shorter = 1 - a.freeze[1] / b.freeze[1]
        console.log(`${route} pair ${i + 1}: ready ${a.ready - b.ready} ms, freeze ${(shorter * 100).toFixed(1)} % shorter: ${a.ready <= b.ready && shorter >= .8 ? 'meets the rule' : 'MISSES THE RULE'}`)
    })
    else { const most = Math.max(...got.before.map(r => r.ready)), late = got.after.filter(r => r.ready > most).length; console.log(`${route} warm: before ${Math.min(...got.before.map(r => r.ready))}-${most}, after ${Math.min(...got.after.map(r => r.ready))}-${Math.max(...got.after.map(r => r.ready))}; ${late} of ${rounds} later than any of before`) }
}
for (const s of Object.values(servers)) s.close()

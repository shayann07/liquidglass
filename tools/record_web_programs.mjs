// record_web_programs.mjs <dist>: records the large glass programs the built web demo links and puts them beside it as
// programs-<hash>.json, with the name filled in in index.html, which then links them ahead in the background (#78).
//
// Skia writes a program's text at run time, so the only true copy is the one the build itself hands to WebGL. This opens the demo at
// several window sizes, both routes, both themes, and keeps the programs over 8000 characters that every visit to a route links before
// `ready`. One that only some windows link is left to the app, so that nobody waits for a program they do not need. So are the programs of the
// first presses: Chromium cannot link those behind the running app, because leaving it would then hold up the browser until the link is done.
// For an iPhone it keeps every program, whatever its size, of a visit at several phone sizes: those of the start and of the first press of the
// tab bar (`touch.first`), and those a finger brings after that, in the heart, the sheet and the search (`touch.later`).
// Nothing is drawn: every draw call is a no-op, so software rendering is quick, and the texts are the same. No GPU is needed.
//
// The page is written only after a check with the finished file, so a failure or a kill leaves a demo that loads as it did before:
// both routes are opened in a window that was not recorded, and must link no large program that is not in the file; the page's hidden context
// must enable exactly the extensions Skiko's enables; and every recorded program must link there. A browser on software rendering has no
// KHR_parallel_shader_compile, so the check answers for it that every link is complete. How long real links take is not checked here.
//   node tools/record_web_programs.mjs apps/web/build/dist/wasmJs/productionExecutable
// Playwright comes from ports/web (npm ci there), else from a global `playwright` install. It uses Playwright's own Chromium;
// MEASURE_EXECUTABLE=<path> uses that Chromium instead, and MEASURE_ARGS="--flag --flag" replaces the software rendering flags.
import { createRequire } from 'node:module'
import { fileURLToPath } from 'node:url'
import crypto from 'node:crypto'
import fs from 'node:fs'
import http from 'node:http'
import path from 'node:path'
import zlib from 'node:zlib'
const require = createRequire(path.join(path.dirname(fileURLToPath(import.meta.url)), '../ports/web/package.json'))
let chromium
try { ({ chromium } = require('@playwright/test')) } catch { ({ chromium } = createRequire(import.meta.url)('playwright')) }
const dist = process.argv[2]
if (!dist) { console.error('usage: node tools/record_web_programs.mjs <dist>'); process.exit(2) }

const Large = 8000
const Views = [[1280, 800, 1], [1920, 1080, 1], [1440, 900, 2], [480, 900, 1]]
const UnseenView = [1366, 700, 1.25]
// Which edges of a blurred copy need a clamp depends on where the glass lies, and with it the text: hence several sizes.
const TouchViews = [[390, 760, 3], [375, 620, 3], [402, 700, 3], [430, 790, 3]]
const UnseenTouchView = [393, 700, 3]
const Routes = { planets: 'material3', atlas: 'atlas' }
const began = Date.now()
const root = path.resolve(dist)
const fail = why => { throw new Error(why) }

// The page as it was built: a file recorded earlier is forgotten.
const indexFile = path.join(root, 'index.html')
const Name = /\/\* glass-programs \*\/(?:null|'[^']*')/
const index = fs.readFileSync(indexFile, 'utf8')
if (!Name.test(index)) fail('index.html has no glass-programs placeholder')
const withFile = name => index.replace(Name, `/* glass-programs */${name ? `'${name}'` : 'null'}`)
const wasm = JSON.parse((index.match(/\/\* wasm-preload \*\/(\[[^\]]*\])|wasmFiles = (\[[^\]]*\])/) ?? []).slice(1).find(Boolean)?.replaceAll("'", '"') ?? '[]')
if (!wasm.length) fail('index.html names no .wasm files')

// Skiko enables the extensions of this list that the browser has, and a few by name. The latter are seen at run time; the list has
// to be read from the script, because another browser has other extensions than this one.
const script = fs.readFileSync(path.join(root, 'atlas.js'), 'utf8')
const listed = [...script.matchAll(/\[(?:"[A-Z]+_\w+",?)+\]/g)].map(m => JSON.parse(m[0])).filter(l => l.includes('KHR_parallel_shader_compile') && l.includes('WEBGL_lose_context'))
if (listed.length !== 1) fail(`atlas.js has ${listed.length} lists of WebGL extensions, not one: has Skiko changed how it enables them?`)
const enabledFrom = names => names.filter(n => !/lose_context|debug/.test(n))

const types = { '.html': 'text/html', '.js': 'text/javascript', '.wasm': 'application/wasm', '.json': 'application/json' }
const served = new Map([['/index.html', Buffer.from(withFile(null))]])
const server = http.createServer((req, res) => {
    const name = decodeURIComponent(new URL(req.url, 'http://x').pathname).replace(/\/$/, '/index.html'), file = path.resolve(root, '.' + name)
    if (!file.startsWith(root + path.sep)) { res.writeHead(403).end(); return }
    const send = body => res.writeHead(200, { 'Content-Type': types[path.extname(file)] ?? 'application/octet-stream' }).end(body)
    if (served.has(name)) return send(served.get(name))
    fs.readFile(file, (err, body) => err ? res.writeHead(404).end() : send(body))
})
await new Promise(r => server.listen(0, '127.0.0.1', r))

// Notes, per context, every program and every extension asked for. A context whose canvas was not made by the page is the app's: Compose's
// canvas sits in the page, the page's hidden one never does.
const hook = check => {
    const P = WebGL2RenderingContext.prototype, text = new WeakMap(), programs = new WeakMap(), contexts = window.__contexts = []
    const of = gl => contexts.find(c => c.gl === gl) ?? contexts[contexts.push({ gl, links: [], extensions: [], failed: 0 }) - 1]
    const get = p => programs.get(p) ?? programs.set(p, { attributes: [] }).get(p)
    const wrap = (name, before) => { const call = P[name]; P[name] = function (...a) { before.call(this, ...a); return call.apply(this, a) } }
    for (const draw of ['drawArrays', 'drawElements', 'drawArraysInstanced', 'drawElementsInstanced', 'drawRangeElements', 'clear']) P[draw] = function () {}
    wrap('shaderSource', (shader, source) => text.set(shader, source))
    wrap('attachShader', function (p, shader) { get(p)[this.getShaderParameter(shader, this.SHADER_TYPE) === this.VERTEX_SHADER ? 'vertex' : 'fragment'] = text.get(shader) })
    wrap('bindAttribLocation', (p, i, name) => get(p).attributes.push([i, name]))
    wrap('linkProgram', function (p) { of(this).links.push(get(p)) })
    const extension = P.getExtension, parameter = P.getProgramParameter
    P.getExtension = function (name) {
        const e = extension.call(this, name), known = of(this).extensions
        if (!known.includes(name)) known.push(name)
        return check && name === 'KHR_parallel_shader_compile' ? e ?? { COMPLETION_STATUS_KHR: 0x91B1 } : e
    }
    P.getProgramParameter = function (p, name) {
        const r = check && name === 0x91B1 ? true : parameter.call(this, p, name)
        if (name === this.LINK_STATUS && !r) of(this).failed++
        return r
    }
    const getContext = HTMLCanvasElement.prototype.getContext
    HTMLCanvasElement.prototype.getContext = function (type, attributes) {
        const gl = getContext.call(this, type, attributes)
        if (gl && type === 'webgl2') { const c = of(gl); c.attributes ??= attributes; c.app ??= this.getRootNode() instanceof ShadowRoot || !!this.id }
        return gl
    }
}

const iPhone = 'Mozilla/5.0 (iPhone; CPU iPhone OS 18_7 like Mac OS X) AppleWebKit/605.1.15 (KHTML, like Gecko) Version/27.0 Mobile/15E148 Safari/604.1'
const executablePath = process.env.MEASURE_EXECUTABLE || undefined
const args = (process.env.MEASURE_ARGS ?? '--use-gl=angle --use-angle=swiftshader --enable-unsafe-swiftshader').split(' ').filter(Boolean)
const browser = await chromium.launch({ executablePath, args })
async function open(route, [width, height, deviceScaleFactor], colorScheme, check, use, touch = false) {
    const context = await browser.newContext({ viewport: { width, height }, deviceScaleFactor, colorScheme, ...(touch && { isMobile: true, hasTouch: true, userAgent: iPhone }) })
    try {
        const page = await context.newPage()
        if (touch) await page.addInitScript(() => {
            Object.defineProperty(Navigator.prototype, 'vendor', { get: () => 'Apple Computer, Inc.' })
            Object.defineProperty(Navigator.prototype, 'userAgentData', { get: () => undefined })
            Object.defineProperty(Navigator.prototype, 'maxTouchPoints', { get: () => 5 })
        })
        await page.addInitScript(hook, check)
        await page.goto(`http://127.0.0.1:${server.address().port}/#${Routes[route]}`)
        const state = await page.waitForFunction(() => { const l = document.getElementById('loader').dataset; return l.state === 'failed' || l.state === 'ready' && l.surface !== 'plain' ? l.state : null }, null, { timeout: 90_000 }).then(h => h.jsonValue())
        if (state !== 'ready') fail(`the demo did not start: ${await page.textContent('#loader .text')}`)
        return await use(page)
    } finally { await context.close() }
}
// What was linked since the last call, large programs only unless told otherwise, by context.
const linked = (page, over = Large) => page.evaluate(large => window.__contexts.map(({ gl, links, ...c }) =>
    ({ ...c, programs: links.splice(0).filter(l => l.fragment.length > large) })), over)
// A finger on the planets page, laid out from the bottom up for every phone. `first` is what the first press of the bar shows, `later` the rest.
async function finger(page, [width, height]) {
    const session = await page.context().newCDPSession(page), wait = ms => page.waitForTimeout(ms)
    const touch = (type, x, y) => session.send('Input.dispatchTouchEvent', { type, touchPoints: type === 'touchEnd' ? [] : [{ x, y }] })
    const tab = i => 20 + (width - 110) / 3 * (i + .5), bar = height - 40, planets = tab(0), saved = tab(2)
    const move = async (x0, y0, x1, y1) => { for (let i = 1; i <= 24; i++) { await touch('touchMove', x0 + (x1 - x0) * i / 24, y0 + (y1 - y0) * i / 24); await wait(16) } await wait(250) }
    const tap = async (x, y) => { await touch('touchStart', x, y); await wait(60); await touch('touchEnd'); await wait(1200) }
    const hold = async (x, y, dx, dy) => { await touch('touchStart', x, y); await wait(600); await move(x, y, x + dx, y + dy); await touch('touchEnd'); await wait(700) }
    return {
        async first() {
            await touch('touchStart', planets, bar); await wait(700)
            await move(planets, bar, saved, bar); await move(saved, bar, saved + 40, bar); await touch('touchEnd'); await wait(900)
            await hold(saved, bar, planets - saved - 30, 0)
        },
        async later() {
            await hold(width - 48, 48, 0, 80) // the heart
            await tap(width - 48, 48)
            await tap(width / 2, height - 130) // the card opens the sheet
            await tap(width * .7, height - 304) // Moons
            await hold(width * .7, height - 304, -40, 0) // the switch's thumb is a lens while it is held
            await hold(width * .62, height - 48, 0, -80) // Open in Moons
            await tap(width * .3, height - 412) // Facts
            await tap(width / 2, 60) // above the sheet: closes it
            await tap(tab(1), bar); await tap(saved, bar); await tap(planets, bar)
            await hold(width - 52, bar, 0, -60) // the search button, then the opened field
            await tap(width - 52, bar)
        },
    }
}
const supported = page => page.evaluate(() => document.createElement('canvas').getContext('webgl2').getSupportedExtensions())
const known = new Map(), key = p => JSON.stringify([p.vertex, p.fragment, p.attributes])
const note = list => list.map(p => { const k = key(p); if (!known.has(k)) known.set(k, p); return k })
const always = {}, touched = Object.fromEntries(Object.keys(Routes).map(r => [r, { first: new Set(), later: new Set() }])), extensions = new Set(enabledFrom(listed[0]))
let attributes
try {
    for (const view of Views) for (const theme of ['dark', 'light']) for (const route of Object.keys(Routes)) await open(route, view, theme, false, async page => {
        const app = (await linked(page)).filter(c => c.programs.length)
        if (app.length !== 1) fail(`${app.length} contexts link large programs, not one`)
        attributes ??= app[0].attributes
        if (JSON.stringify(attributes) !== JSON.stringify(app[0].attributes)) fail('the app makes its context in more than one way')
        enabledFrom(app[0].extensions).forEach(e => extensions.add(e))
        // Skiko 0.156 hides one of its own list from itself (WEBGL_polygon_mode): what this browser has and the app does not ask for stays off.
        const here = await supported(page)
        listed[0].filter(e => here.includes(e) && !app[0].extensions.includes(e)).forEach(e => extensions.delete(e))
        const keys = note(app[0].programs)
        always[route] = always[route]?.filter(k => keys.includes(k)) ?? keys
    })
    // One load of each route, turned into the other sizes and the other theme as it runs: a context links a program once.
    await Promise.all(Object.keys(Routes).map(route => open(route, TouchViews[0], 'dark', false, async page => {
        const keep = async into => note((await linked(page, 0)).filter(c => c.app).flatMap(c => c.programs)).forEach(k => into.add(k))
        // Nearly every program shows at the first size in either theme; the other sizes add the odd variant.
        const visit = async (light, dark, what) => { for (const [colorScheme, sizes] of [['light', light], ['dark', dark]]) {
            await page.emulateMedia({ colorScheme })
            for (const [width, height] of TouchViews.slice(0, sizes)) { await page.setViewportSize({ width, height }); await page.waitForTimeout(700); await what?.(await finger(page, [width, height])) }
        } }
        await visit(4, 4); await keep(touched[route].first)
        if (route !== 'planets') return
        await visit(1, 4, f => f.first()); await keep(touched[route].first)
        await visit(1, 2, f => f.later()); await keep(touched[route].later)
    }, true)))
    for (const t of Object.values(touched)) t.first.forEach(k => t.later.delete(k))
    if (touched.planets.first.size < 20 || touched.planets.later.size < 5) fail(`a phone's visit linked only ${touched.planets.first.size} and ${touched.planets.later.size} programs: do the fingers still hit?`)
    for (const route of Object.keys(Routes)) if (!always[route].some(k => known.get(k).fragment.length > 20000)) fail(`no large glass program was recorded for ${route}`)

    // Largest first: it decides how long the wait is.
    const keys = [...new Set([...Object.values(always).flat(), ...Object.values(touched).flatMap(t => [...t.first, ...t.later])])].sort((a, b) => known.get(b).fragment.length - known.get(a).fragment.length)
    const numbersOf = has => keys.flatMap((k, i) => has(k) ? [i] : [])
    const first = Object.fromEntries(Object.entries(always).map(([route, list]) => [route, numbersOf(k => list.includes(k))]))
    const touch = Object.fromEntries(Object.entries(touched).map(([route, t]) => [route, { first: numbersOf(k => t.first.has(k)), later: numbersOf(k => t.later.has(k)) }]))
    // The texts differ in a few lines each: every line once, and a program is a list of line numbers. A quarter of the size, zipped.
    const lines = [], numbers = new Map()
    const numbered = text => text.split('\n').map(l => numbers.get(l) ?? (numbers.set(l, lines.length), lines.push(l) - 1))
    const programs = keys.map(k => known.get(k)).map(p => ({ vertex: numbered(p.vertex), fragment: numbered(p.fragment), attributes: p.attributes }))
    const file = JSON.stringify({ wasm, attributes, extensions: [...extensions], ...first, touch, programs, lines })
    const name = `programs-${crypto.createHash('sha256').update(file).digest('hex').slice(0, 16)}.json`

    served.set('/index.html', Buffer.from(withFile(name))); served.set('/' + name, Buffer.from(file))
    for (const route of Object.keys(Routes)) await open(route, UnseenView, 'dark', true, async page => {
        const glass = await page.getAttribute('#loader', 'data-glass')
        if (glass !== 'linked') fail(`${route}: the page did not link the recorded programs (${glass})`)
        const contexts = await linked(page), app = contexts.find(c => c.app && c.programs.length), hidden = contexts.find(c => !c.app && c.programs.length)
        if (!app || !hidden) fail(`${route}: could not tell the app's context from the page's`)
        const has = new Set(hidden.programs.map(key)), absent = app.programs.filter(p => !has.has(key(p)))
        if (absent.length) fail(`${route}: ${absent.length} large programs are not in the file (${absent.map(p => p.fragment.length).join(', ')} characters)`)
        const here = await supported(page), on = c => enabledFrom(c.extensions).filter(e => here.includes(e)).sort().join()
        if (on(app) !== on(hidden)) fail(`${route}: the hidden context enables other extensions than the app's:\n  ${on(hidden)}\n  ${on(app)}`)
        if (hidden.failed) fail(`${route}: ${hidden.failed} recorded programs do not link`)
        console.log(`${route}: ${app.programs.length} large programs linked by the app, all of them linked ahead`)
    })

    await open('planets', UnseenTouchView, 'dark', true, async page => {
        const glass = await page.getAttribute('#loader', 'data-glass')
        if (glass !== 'linked') fail(`a phone: the page did not link the recorded programs (${glass})`)
        const f = await finger(page, UnseenTouchView)
        await f.first(); await f.later()
        const contexts = await linked(page, 0), has = new Set(keys), app = contexts.filter(c => c.app).flatMap(c => c.programs), absent = app.filter(p => !has.has(key(p)))
        if (absent.some(p => p.fragment.length > Large)) fail(`a phone: a large program is not in the file (${absent.map(p => p.fragment.length).join(', ')} characters)`)
        if (contexts.some(c => !c.app && c.failed)) fail('a phone: recorded programs do not link')
        console.log(`a phone: ${app.length} programs linked by the app, ${app.length - absent.length} of them linked ahead`)
    }, true)

    for (const old of fs.readdirSync(root).filter(f => /^programs-[0-9a-f]+\.json$/.test(f))) fs.rmSync(path.join(root, old))
    fs.writeFileSync(path.join(root, name), file)
    fs.writeFileSync(indexFile, withFile(name))
    console.log(`${name}: ${keys.length} programs, ${(zlib.gzipSync(file).length / 1024).toFixed(0)} kB gzipped; ${Object.entries(first).map(([r, l]) => `${r} ${l.length}`).join(', ')}; on a phone ${Object.entries(touch).map(([r, t]) => `${r} ${t.first.length} + ${t.later.length}`).join(', ')}${known.size > keys.length ? `; ${known.size - keys.length} more in some windows only, left to the app` : ''}; ${((Date.now() - began) / 1000).toFixed(0)} s`)
} finally {
    await browser.close(); server.close()
}

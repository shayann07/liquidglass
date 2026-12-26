// record_web_programs.mjs <dist>: records the large glass programs the built web demo links and puts them beside it as
// programs-<hash>.json, with the name filled in in index.html, which then links them ahead in the background (#78).
//
// Skia writes a program's text at run time, so the only true copy is the one the build itself hands to WebGL. This opens the demo at
// several window sizes, both routes, both themes, and keeps every program over 8000 characters: `first` are those every visit links before
// `ready` (the page waits for them), `later` those that only some windows or the first presses link (linked once the app is up).
// Nothing is drawn: every draw call is a no-op, so software rendering is quick, and the texts are the same. No GPU is needed.
//
// The page is written only after a check with the finished file, so a failure or a kill leaves a demo that loads as it did before:
// both routes are opened in a window that was not recorded, and must link no large program that is not in `first`; the page's hidden context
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
// The first presses, each list on a page of its own: the settings menu and its switch, search, a planet's sheet with its row of two and its slider.
const Presses = [
    [['button', 'Moons'], ['button', 'Settings'], ['button', 'Dark theme']],
    [['button', 'Search']],
    [['button', 'Saved']],
    [['button', 'Great Red Spot', 0], ['button', 'Facts'], [null, 'Zoom', 60]],
]
const PressViews = 2
const UnseenView = [1366, 700, 1.25]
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

const executablePath = process.env.MEASURE_EXECUTABLE || undefined
const args = (process.env.MEASURE_ARGS ?? '--use-gl=angle --use-angle=swiftshader --enable-unsafe-swiftshader').split(' ').filter(Boolean)
const browser = await chromium.launch({ executablePath, args })
async function open(route, [width, height, deviceScaleFactor], colorScheme, check, use) {
    const context = await browser.newContext({ viewport: { width, height }, deviceScaleFactor, colorScheme })
    try {
        const page = await context.newPage()
        await page.addInitScript(hook, check)
        await page.goto(`http://127.0.0.1:${server.address().port}/#${Routes[route]}`)
        const state = await page.waitForFunction(() => { const s = document.getElementById('loader').dataset.state; return s === 'ready' || s === 'failed' ? s : null }, null, { timeout: 90_000 }).then(h => h.jsonValue())
        if (state !== 'ready') fail(`the demo did not start: ${await page.textContent('#loader .text')}`)
        return await use(page)
    } finally { await context.close() }
}
// What was linked since the last call, large programs only, by context.
const linked = page => page.evaluate(large => window.__contexts.map(({ gl, links, ...c }) =>
    ({ ...c, programs: links.splice(0).filter(l => l.fragment.length > large) })), Large)
const supported = page => page.evaluate(() => document.createElement('canvas').getContext('webgl2').getSupportedExtensions())
// Compose describes its controls in the page for screen readers; that is where a control is. Waits for one that is on its way. The last
// match, because a menu starts with the words of its first row.
const place = (page, role, label) => page.waitForFunction(([role, label]) => {
    let found
    const look = node => {
        for (const e of node.querySelectorAll('*')) {
            if (e.shadowRoot) look(e.shadowRoot)
            if (e.getAttribute('role') === role && (e.getAttribute('aria-label') ?? e.textContent.trim()).startsWith(label)) { const r = e.getBoundingClientRect(); found = [r.x + r.width / 2, r.y + r.height / 2] }
        }
    }
    look(document)
    return found
}, [role, label], { timeout: 5000 }).then(h => h.jsonValue(), () => null)

const known = new Map(), key = p => JSON.stringify([p.vertex, p.fragment, p.attributes])
const note = list => list.map(p => { const k = key(p); if (!known.has(k)) known.set(k, p); return k })
const always = {}, sometimes = new Set(), extensions = new Set(enabledFrom(listed[0]))
let attributes
try {
    for (const view of Views) for (const theme of ['dark', 'light']) for (const route of Object.keys(Routes)) await open(route, view, theme, false, async page => {
        const app = (await linked(page)).filter(c => c.programs.length)
        if (app.length !== 1) fail(`${app.length} contexts link large programs, not one`)
        attributes ??= app[0].attributes
        if (JSON.stringify(attributes) !== JSON.stringify(app[0].attributes)) fail('the app makes its context in more than one way')
        enabledFrom(app[0].extensions).forEach(e => extensions.add(e))
        const keys = note(app[0].programs)
        always[route] = always[route]?.filter(k => keys.includes(k)) ?? keys
        keys.forEach(k => sometimes.add(k))
    })
    for (const view of Views.slice(0, PressViews)) for (const theme of ['dark', 'light']) for (const presses of Presses) await open('planets', view, theme, false, async page => {
        for (const [role, label, drag = 20] of presses) {
            const at = await place(page, role, label)
            // Costs only the first press its head start; the opening is unharmed.
            if (!at) { console.log(`WARNING: "${label}" to press at ${view}. Has the planets app changed? Update Presses in this script.`); break }
            await page.mouse.move(...at); await page.mouse.down(); await page.waitForTimeout(300)
            await page.mouse.move(at[0] + drag, at[1], { steps: 8 }); await page.waitForTimeout(100)
            if (drag < 40) await page.mouse.move(...at, { steps: 4 })
            await page.mouse.up(); await page.waitForTimeout(400)
        }
        note((await linked(page)).flatMap(c => c.programs)).forEach(k => sometimes.add(k))
    })
    for (const route of Object.keys(Routes)) if (!always[route].some(k => known.get(k).fragment.length > 20000)) fail(`no large glass program was recorded for ${route}`)

    // Largest first: it decides how long the wait is.
    const keys = [...known.keys()].sort((a, b) => known.get(b).fragment.length - known.get(a).fragment.length)
    const first = Object.fromEntries(Object.entries(always).map(([route, list]) => [route, keys.flatMap((k, i) => list.includes(k) ? [i] : [])]))
    const waited = new Set(Object.values(first).flat())
    const later = keys.flatMap((k, i) => sometimes.has(k) && !waited.has(i) ? [i] : [])
    // The texts differ in a few lines each: every line once, and a program is a list of line numbers. A quarter of the size, zipped.
    const lines = [], numbers = new Map()
    const numbered = text => text.split('\n').map(l => numbers.get(l) ?? (numbers.set(l, lines.length), lines.push(l) - 1))
    const programs = keys.map(k => known.get(k)).map(p => ({ vertex: numbered(p.vertex), fragment: numbered(p.fragment), attributes: p.attributes }))
    const file = JSON.stringify({ wasm, attributes, extensions: [...extensions], first, later, programs, lines })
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
        // The page links the others once the app is up.
        if (route === 'planets') await page.waitForFunction(() => document.getElementById('loader').dataset.glassLater, null, { timeout: 60_000 })
        const failed = (await linked(page)).reduce((sum, c) => sum + c.failed, 0)
        if (failed) fail(`${route}: ${failed} programs do not link`)
        console.log(`${route}: ${app.programs.length} large programs linked by the app, all of them linked ahead`)
    })

    for (const old of fs.readdirSync(root).filter(f => /^programs-[0-9a-f]+\.json$/.test(f))) fs.rmSync(path.join(root, old))
    fs.writeFileSync(path.join(root, name), file)
    fs.writeFileSync(indexFile, withFile(name))
    console.log(`${name}: ${keys.length} programs, ${(zlib.gzipSync(file).length / 1024).toFixed(0)} kB gzipped; waited for: ${Object.entries(first).map(([r, l]) => `${r} ${l.length}`).join(', ')}; later: ${later.length}; ${((Date.now() - began) / 1000).toFixed(0)} s`)
} finally {
    await browser.close(); server.close()
}

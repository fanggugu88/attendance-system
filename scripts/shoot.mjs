import fs from 'node:fs'

const [token, url, out, w = '1440', h = '900', script = ''] = process.argv.slice(2)
const PORT = 9223
const origin = 'http://127.0.0.1:8080'

const created = await (await fetch(`http://127.0.0.1:${PORT}/json/new?${encodeURIComponent(origin)}`, { method: 'PUT' })).json()
const ws = new WebSocket(created.webSocketDebuggerUrl)
let seq = 0
const pending = new Map()

const send = (method, params = {}) => new Promise((resolve) => {
  const id = ++seq
  pending.set(id, resolve)
  ws.send(JSON.stringify({ id, method, params }))
})

await new Promise((resolve) => ws.addEventListener('open', resolve))
ws.addEventListener('message', (event) => {
  const msg = JSON.parse(event.data)
  if (msg.id && pending.has(msg.id)) {
    pending.get(msg.id)(msg.result)
    pending.delete(msg.id)
  }
})

await send('Page.enable')
await send('Runtime.enable')
await send('Emulation.setDeviceMetricsOverride', {
  width: Number(w), height: Number(h), deviceScaleFactor: 1, mobile: Number(w) < 600
})

await send('Page.navigate', { url: origin + '/' })
await new Promise((r) => setTimeout(r, 1500))
await send('Runtime.evaluate', { expression: `localStorage.setItem('att_token', ${JSON.stringify(token)})` })
await send('Page.navigate', { url })
await new Promise((r) => setTimeout(r, 4000))

if (script) {
  await send('Runtime.evaluate', { expression: script })
  await new Promise((r) => setTimeout(r, 3000))
}

const shot = await send('Page.captureScreenshot', { format: 'png' })
fs.writeFileSync(out, Buffer.from(shot.data, 'base64'))
console.log('saved ' + out)
ws.close()
await fetch(`http://127.0.0.1:${PORT}/json/close/${created.id}`, { method: 'PUT' }).catch(() => {})
process.exit(0)

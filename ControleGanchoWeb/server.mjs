import http from 'node:http';
import { randomUUID } from 'node:crypto';
import { readFile } from 'node:fs/promises';
import { existsSync } from 'node:fs';
import { isIPv4 } from 'node:net';

const root = new URL(existsSync(new URL('./public/', import.meta.url)) ? './public/' : './src/', import.meta.url);
const devices = new Map();
const pairs = { subir: [[1,1],[2,1]], descer: [[1,-1],[2,-1]], abrir: [[3,1],[4,-1]], fechar: [[3,-1],[4,1]] };
function fail(message, status = 400) { throw Object.assign(new Error(message), { status }); }
function target(ip, port) {
  if (!isIPv4(ip) || !/^(10\.|192\.168\.|172\.(1[6-9]|2\d|3[01])\.)/.test(ip)) fail('Informe um IPv4 privado da rede local.');
  if (!Number.isInteger(port) || port < 1 || port > 65535) fail('Porta inválida.');
  return 'http://' + ip + ':' + port;
}
async function get(base, path) {
  try {
    const r = await fetch(base + path, { signal: AbortSignal.timeout(900), redirect: 'error', cache: 'no-store' });
    if (!r.ok) throw Error();
    return await r.text();
  } catch { fail('ESP32 sem resposta. Confira o IP, a porta e o Wi-Fi.', 502); }
}
// A segunda parada cobre uma requisição já em trânsito antes da soltura.
function halt(d) {
  d.epoch++;
  if (d.stopping) return d.stopping;
  const pending = d.pending;
  d.stopping = (async () => {
    const first = get(d.base, '/stop');
    if (pending) {
      await Promise.allSettled([first, pending]);
      await get(d.base, '/stop');
    } else await first;
  })().finally(() => { d.stopping = null; });
  return d.stopping;
}
async function api(action, b) {
  const base = target(b.ip, b.port);
  let d = devices.get(base);
  if (!d) {
    d = { base, epoch: 0, seq: 0 };
    devices.set(base, d);
  }
  if (action === 'status') return get(base, '/status');
  if (action === 'connect') {
    const token = randomUUID();
    d.token = token;
    d.seq = 0;
    await halt(d);
    return JSON.stringify({ token, status: await get(base, '/status') });
  }
  if (action === 'stop') {
    if (b.token === d.token && Number.isSafeInteger(b.seq)) d.seq = Math.max(d.seq, b.seq);
    else d.token = null;
    await halt(d);
    return 'OK';
  }
  if (action !== 'move') fail('Rota inválida.', 404);
  if (!d.token || b.token !== d.token || !Number.isSafeInteger(b.seq) || b.seq <= d.seq || d.stopping || d.pending) fail('Comando expirado ou painel ocupado.', 409);
  if (!Object.hasOwn(pairs, b.direction) || !Number.isInteger(b.speed) || b.speed < 0 || b.speed > 255) fail('Movimento inválido.');
  d.seq = b.seq;
  const epoch = d.epoch;
  d.pending = (async () => {
    for (const [motor, sign] of pairs[b.direction]) {
      if (epoch !== d.epoch) break;
      await get(base, '/motor?i=' + motor + '&s=' + sign * b.speed);
    }
  })();
  try { await d.pending; }
  catch (error) { await halt(d).catch(() => {}); throw error; }
  finally { d.pending = null; }
  return 'OK';
}
const mime = { html: 'text/html', js: 'text/javascript', css: 'text/css' };
export const server = http.createServer(async (req, res) => {
  res.setHeader('Cache-Control', 'no-store');
  res.setHeader('X-Content-Type-Options', 'nosniff');
  res.setHeader('Content-Security-Policy', "default-src 'self'; frame-ancestors 'none'; base-uri 'none'; form-action 'none'");
  try {
    if (req.method === 'POST' && req.url.startsWith('/api/')) {
      if (req.headers.origin !== 'http://' + req.headers.host || req.headers['content-type'] !== 'application/json') fail('Origem inválida.', 403);
      let body = '';
      for await (const chunk of req) { body += chunk; if (body.length > 2048) fail('Pedido muito grande.', 413); }
      const result = await api(req.url.slice(5), JSON.parse(body));
      res.end(result);
      return;
    }
    const file = req.url === '/' ? 'index.html' : req.url.slice(1);
    if (req.method !== 'GET' || !/^[a-z-]+\.(html|js|css)$/.test(file)) fail('Não encontrado.', 404);
    const data = await readFile(new URL(file, root));
    res.setHeader('Content-Type', mime[file.split('.').pop()] + '; charset=utf-8');
    res.end(data);
  } catch (e) {
    res.statusCode = e.status || (e.code === 'ENOENT' ? 404 : 400);
    res.end(e.message);
  }
});
server.listen(Number(process.env.PORT || 8080), '0.0.0.0', () => console.log('Painel em http://localhost:' + server.address().port));

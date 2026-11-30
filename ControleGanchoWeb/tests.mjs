import test from 'node:test';
import assert from 'node:assert/strict';
import { once } from 'node:events';
import { parseStatus } from './src/status.js';
import { motion } from './src/motion.js';

test('quatro leituras válidas e assinadas', () => {
  assert.deepEqual(parseStatus('motor3=-255\nmotor1=0\nmotor2=2\nmotor4=1\n'), [0,2,-255,1]);
  for (const invalid of ['motor1=1','motor1=1\nmotor1=2','motor1=256\nmotor2=0\nmotor3=0\nmotor4=0']) assert.throws(() => parseStatus(invalid));
});
test('pressão exclusiva, repetição e soltura', async () => {
  const events = [];
  const control = motion(async dir => events.push(dir), () => 120, () => {}, assert.fail);
  control.start('subir', 1);
  control.start('descer', 2);
  await new Promise(r => setTimeout(r, 340));
  control.cancel();
  await new Promise(r => setTimeout(r, 330));
  assert.deepEqual(events, ['subir','subir']);
});
test('proxy real com ESP32 simulado', async t => {
  const browserFetch = globalThis.fetch;
  const paths = [];
  let motorPending, received, failMotor = false;
  t.mock.method(globalThis, 'fetch', async url => {
    const path = new URL(url).pathname + new URL(url).search;
    paths.push(path);
    if (path.startsWith('/motor') && received) { received(); await motorPending; }
    if (path.startsWith('/motor') && failMotor) throw Error('Wi-Fi indisponível');
    return new Response(path === '/status' ? 'motor1=0\nmotor2=0\nmotor3=0\nmotor4=0' : 'OK');
  });
  process.env.PORT = '0';
  const { server } = await import('./server.mjs');
  if (!server.listening) await once(server, 'listening');
  t.after(() => server.close());
  const origin = 'http://127.0.0.1:' + server.address().port;
  const base = { ip:'192.168.1.50', port:80 };
  const post = (action, data = {}) => browserFetch(origin + '/api/' + action, {
    method:'POST', headers:{ Origin:origin, 'Content-Type':'application/json' }, body:JSON.stringify({ ...base,...data })
  });
  assert.equal((await browserFetch(origin)).status, 200);
  const { token, status } = await (await post('connect')).json();
  assert.deepEqual(parseStatus(status), [0,0,0,0]);
  let seq = 0;
  const move = (direction, speed = 120) => post('move', { token, seq:++seq, direction, speed });
  for (const [dir, args] of Object.entries({ subir:['1:120','2:120'], descer:['1:-120','2:-120'], abrir:['3:120','4:-120'], fechar:['3:-120','4:120'] })) {
    assert.equal((await move(dir)).status, 200);
    assert.deepEqual(paths.slice(-2), args.map(a => '/motor?i=' + a.replace(':','&s=')));
    await post('stop', { token, seq:++seq });
  }
  for (const v of [-1,256]) assert.equal((await move('subir',v)).status, 400);
  let resume;
  motorPending = new Promise(r => { resume = r; });
  const began = new Promise(r => { received = r; });
  const moving = move('abrir');
  await began;
  const stopping = post('stop', { token, seq:++seq });
  while (paths.at(-1) !== '/stop') await new Promise(r => setTimeout(r, 1));
  resume();
  await Promise.all([moving,stopping]);
  assert.deepEqual(paths.slice(-3), ['/motor?i=3&s=120','/stop','/stop']);
  assert.equal((await post('move', { token, seq:seq-1, direction:'abrir',speed:120 })).status,409);
  failMotor = true;
  assert.equal((await move('subir')).status,502);
  assert.equal(paths.at(-1),'/stop');
});

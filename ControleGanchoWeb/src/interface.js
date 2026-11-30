import { request } from './http.js';
import { motion } from './motion.js';
import { installSafety, guardPage } from './safety.js';
import { parseStatus, polling } from './status.js';

const $ = id => document.getElementById(id);
const buttons = new Map();
let endpoint, connected = false, busy = false, stopping = false, confirmed = false;
let version = 0, sequence = 0;
const controller = motion((direction, speed) => request('move', { ...endpoint, seq: ++sequence, direction, speed }),
  () => $('speed').value, render, failure);
const monitor = polling(() => request('status', endpoint), showValues, failure);
const motorIcon = '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.6" aria-hidden="true"><rect x="5" y="7" width="14" height="11" rx="2"/><path d="M2 10v5m0-3h3m14-2h3v5h-3M8 4h8M9 4v3m6-3v3M8 20h8m-7-9v4m3-4v4m3-4v4"/></svg>';
for (let i = 1; i <= 4; i++) {
  const row = document.createElement('div');
  row.className = 'motor';
  row.innerHTML = '<span class="motor-icon">' + motorIcon + '</span><div><strong>Motor ' + i + '</strong><small></small></div><code></code>';
  $('motors').append(row);
}
for (const [dir, icon] of Object.entries({ subir:'↑', descer:'↓', abrir:'↔', fechar:'⇥⇤' })) {
  const btn = document.createElement('button');
  btn.className = 'direction';
  btn.innerHTML = '<b aria-hidden="true">' + icon + '</b>' + dir.toUpperCase();
  buttons.set(dir, btn);
  $('directions').append(btn);
  installSafety(btn, dir, (direction, id) => {
    if (!connected || stopping || busy || controller.active) return;
    if (!confirmed) { $('warning').returnValue = ''; $('warning').showModal(); return; }
    controller.start(direction, id);
  }, release);
}
function render() {
  const active = controller.active;
  for (const [dir, btn] of buttons) {
    btn.disabled = !connected || stopping || busy || Boolean(active && active.direction !== dir);
    btn.classList.toggle('active', active?.direction === dir);
    btn.setAttribute('aria-pressed', String(active?.direction === dir));
  }
  for (const id of ['ip','port','test']) $(id).disabled = busy || stopping || Boolean(active);
  $('connection').textContent = busy ? 'Testando' : connected ? 'Conectado' : 'Desconectado';
  $('connection').className = 'badge' + (busy ? ' wait' : connected ? ' good' : '');
}
function showValues(values) {
  [...$('motors').children].forEach((row, i) => {
    const n = values?.[i];
    row.querySelector('small').textContent = n == null ? 'Sem leitura' : n === 0 ? 'Parado' : 'Ligado';
    row.querySelector('code').textContent = n == null ? '—' : n > 0 ? '+' + n : n;
    row.classList.toggle('on', n != null && n !== 0);
  });
  $('updated').textContent = values ? 'Última leitura às ' + new Date().toLocaleTimeString('pt-BR') : 'Aguardando conexão com o ESP32.';
}
function notice(message, error = false) {
  $('notice').hidden = !message;
  $('notice').textContent = message;
  $('notice').className = error ? 'error' : '';
}
function release(id) { if (controller.active?.id === id) stop(); }
function disconnect() {
  monitor.stop();
  connected = false;
  busy = false;
  confirmed = false;
  showValues(null);
}
function failure(e) {
  disconnect();
  stop('Falha de comunicação. ' + e.message, true);
}
function address() {
  const ip = $('ip').value.trim(), port = Number($('port').value || 80);
  if (!ip || !Number.isInteger(port) || port < 1 || port > 65535) throw Error('Informe o IP do ESP32 e uma porta de 1 a 65535.');
  return { ip, port };
}
async function stop(message = 'Parada solicitada.', error = false) {
  const current = ++version;
  if (busy) disconnect();
  stopping = true;
  controller.cancel();
  notice(message, error);
  try {
    await request('stop', { ...(endpoint || address()), seq: ++sequence }, true);
    if (current === version) notice(error ? message + ' Parada confirmada.' : 'Parada confirmada pelo ESP32.', error);
  } catch (e) {
    if (current === version) { disconnect(); notice('Parada sem confirmação. ' + e.message, true); }
  } finally { if (current === version) { stopping = false; render(); } }
}
$('network').addEventListener('submit', async e => {
  e.preventDefault();
  if (busy || stopping || controller.active) return;
  const current = ++version;
  disconnect();
  try {
    endpoint = address();
    busy = true;
    render();
    notice('');
    const data = JSON.parse(await request('connect', endpoint));
    if (current !== version) return;
    endpoint.token = data.token;
    showValues(parseStatus(data.status));
    connected = true;
    monitor.start();
  } catch (e) { if (current === version) failure(e); }
  finally { if (current === version) { busy = false; render(); } }
});
for (const id of ['ip','port']) $(id).addEventListener('input', () => {
  ++version;
  endpoint = null;
  disconnect();
  notice('');
  render();
});
$('warning').addEventListener('close', () => { confirmed = $('warning').returnValue === 'ok' && connected; });
$('speed').addEventListener('input', () => { $('value').value = $('speed').value; });
const emergency = () => stop('Parada de emergência solicitada.');
const dialogStop = document.createElement('button');
dialogStop.textContent = 'PARADA DE EMERGÊNCIA';
dialogStop.className = 'dialog-stop';
dialogStop.addEventListener('click', () => { $('warning').close('cancel'); emergency(); });
$('warning').append(dialogStop);
$('stop').addEventListener('pointerdown', e => { if (e.button === 0) emergency(); });
$('stop').addEventListener('click', e => { if (e.detail === 0) emergency(); });
for (const event of ['pointerup', 'pointercancel']) window.addEventListener(event, e => release(e.pointerId));
guardPage(e => {
  if (!endpoint) return;
  if (e.type === 'offline') failure(Error('Dispositivo sem rede.'));
  else stop();
});
showValues(null);
render();

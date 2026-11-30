export function installSafety(button, direction, start, release) {
  button.addEventListener('contextmenu', e => e.preventDefault());
  button.addEventListener('pointerdown', e => {
    if (e.button !== 0 || !e.isPrimary) return;
    e.preventDefault();
    start(direction, e.pointerId);
  });
  for (const event of ['pointerup','pointerleave','pointercancel','lostpointercapture']) {
    button.addEventListener(event, e => release(e.pointerId));
  }
  // Toque usa captura implícita e pode omitir pointerleave.
  button.addEventListener('pointermove', e => {
    const r = button.getBoundingClientRect();
    if (e.clientX < r.left || e.clientX >= r.right || e.clientY < r.top || e.clientY >= r.bottom) release(e.pointerId);
  });
  button.addEventListener('keydown', e => {
    if ([' ', 'Enter'].includes(e.key)) {
      e.preventDefault();
      if (!e.repeat) start(direction, 'key');
    }
  });
  button.addEventListener('keyup', e => { if ([' ', 'Enter'].includes(e.key)) release('key'); });
  button.addEventListener('blur', () => release('key'));
}
export function guardPage(stop) {
  window.addEventListener('blur', stop);
  window.addEventListener('offline', stop);
  window.addEventListener('pagehide', stop);
  document.addEventListener('visibilitychange', () => { if (document.hidden) stop(); });
}

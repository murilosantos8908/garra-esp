export function motion(send, speed, changed, failed) {
  let active = null, timer;
  function cancel() { active = null; clearTimeout(timer); changed(); }
  function start(direction, id) {
    if (active) return;
    const hold = { direction, id };
    active = hold;
    changed();
    async function pulse() {
      const startTime = performance.now();
      try {
        const value = Number(speed());
        if (!Number.isInteger(value) || value < 0 || value > 255) throw Error('Velocidade inválida.');
        await send(direction, value);
        if (active === hold) timer = setTimeout(pulse, Math.max(0, 300 - (performance.now() - startTime)));
      } catch (e) { if (active === hold) failed(e); }
    }
    pulse();
  }
  return { start, cancel, get active() { return active; } };
}

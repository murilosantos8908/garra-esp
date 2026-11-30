export function parseStatus(text) {
  const values = new Map();
  for (const line of text.trim().split(/\r?\n/)) {
    const match = /^motor([1-4])=(-?\d+)$/.exec(line.trim());
    if (!match || values.has(match[1]) || Math.abs(Number(match[2])) > 255) throw Error('Status inválido recebido do ESP32.');
    values.set(match[1], Number(match[2]));
  }
  if (values.size !== 4) throw Error('Status incompleto recebido do ESP32.');
  return ['1','2','3','4'].map(id => values.get(id));
}
export function polling(read, display, error) {
  let timer, generation = 0;
  function stop() { generation++; clearTimeout(timer); }
  function start() {
    stop();
    const current = generation;
    async function tick() {
      try {
        const values = parseStatus(await read());
        if (current !== generation) return;
        display(values);
        timer = setTimeout(tick, 800);
      } catch (e) { if (current === generation) error(e); }
    }
    timer = setTimeout(tick, 400);
  }
  return { start, stop };
}

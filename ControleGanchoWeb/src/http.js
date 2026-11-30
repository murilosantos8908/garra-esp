export async function request(action, body, keepalive = false) {
  const response = await fetch('/api/' + action, {
    method: 'POST', headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify(body), cache: 'no-store', keepalive,
    signal: AbortSignal.timeout(4000)
  });
  const text = await response.text();
  if (!response.ok) throw Error(text);
  return text;
}

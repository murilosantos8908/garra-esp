import { cp, mkdir } from 'node:fs/promises';
await mkdir('dist/public', { recursive: true });
await cp('src', 'dist/public', { recursive: true });
await cp('server.mjs', 'dist/server.mjs');
console.log('Produção pronta em dist/.');

// Runs the api/ files inside `npm run dev` and `npm run preview`.
// On Vercel the same files run as serverless functions, so this file is not used there.
import { loadEnv } from 'vite';
import * as session from '../api/session.js';
import * as setups from '../api/setups.js';

const ROUTES = { '/api/session': session, '/api/setups': setups };
const MAX_BODY = 50_000;

async function readBody(req) {
  const chunks = [];
  let size = 0;
  for await (const chunk of req) {
    size += chunk.length;
    if (size > MAX_BODY) return null;
    chunks.push(chunk);
  }
  return Buffer.concat(chunks);
}

async function serveApi(req, res, next) {
  const url = new URL(req.url, `http://${req.headers.host ?? 'localhost'}`);
  if (!url.pathname.startsWith('/api/')) return next();

  const handle = ROUTES[url.pathname]?.[req.method];
  const hasBody = req.method === 'POST';
  const body = hasBody ? await readBody(req) : undefined;
  let response;
  if (!ROUTES[url.pathname]) response = new Response(null, { status: 404 });
  else if (!handle) response = new Response(null, { status: 405 });
  else if (body === null) response = new Response(null, { status: 413, headers: { connection: 'close' } });
  else {
    const headers = new Headers(
      Object.entries(req.headers).filter(([k, v]) => typeof v === 'string' && !k.startsWith(':')),
    );
    headers.set('x-forwarded-for', req.socket.remoteAddress ?? '');
    response = await handle(new Request(url, { method: req.method, headers, body }));
  }
  res.statusCode = response.status;
  response.headers.forEach((value, key) => res.setHeader(key, value));
  res.end(Buffer.from(await response.arrayBuffer()));
}

const use = (server) => {
  server.middlewares.use((req, res, next) => { serveApi(req, res, next).catch(next); });
};

export const api = () => ({
  name: 'bangerboy-api',
  config(_, { mode }) {
    process.env.DATABASE_URL ??= loadEnv(mode, process.cwd(), 'DATABASE_').DATABASE_URL;
  },
  configureServer: use,
  configurePreviewServer: use,
});

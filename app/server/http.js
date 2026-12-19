import { createHash } from 'node:crypto';
import { sql } from './db.js';

export const SESSION_DAYS = 30;
const COOKIE = 'bangerboy_session';

export const json = (body, status = 200, headers = {}) =>
  Response.json(body, { status, headers: { 'cache-control': 'no-store', ...headers } });
export const fail = (status, error) => json({ error }, status);

export const hashToken = (token) => createHash('sha256').update(token).digest('hex');

// The Android app's pages are served from this address inside the phone, so its requests come from
// another site. It gets its own permission, and sends the session as a token instead of a cookie.
const APP_ORIGIN = 'https://localhost';
export const fromApp = (request) => request.headers.get('origin') === APP_ORIGIN;

function allowApp(request, response) {
  response.headers.append('vary', 'Origin');
  if (fromApp(request)) {
    response.headers.set('access-control-allow-origin', APP_ORIGIN);
    response.headers.set('access-control-allow-headers', 'content-type, authorization');
    response.headers.set('access-control-allow-methods', 'GET, POST, DELETE');
    response.headers.set('access-control-max-age', '86400');
  }
  return response;
}

/** Answers the browser's question "may the app call this?" */
export const OPTIONS = (request) => allowApp(request, new Response(null, { status: 204 }));

export function readToken(request) {
  const bearer = request.headers.get('authorization')?.match(/^Bearer ([\w-]+)$/);
  if (bearer) return bearer[1];
  const cookies = request.headers.get('cookie') ?? '';
  return cookies.match(new RegExp(`(?:^|;\\s*)${COOKIE}=([\\w-]+)`))?.[1] ?? null;
}

export function sessionCookie(request, token) {
  const https =
    request.url.startsWith('https:') || request.headers.get('x-forwarded-proto') === 'https';
  const maxAge = token ? SESSION_DAYS * 86400 : 0;
  return `${COOKIE}=${token ?? ''}; Path=/; HttpOnly; SameSite=Lax; Max-Age=${maxAge}${https ? '; Secure' : ''}`;
}

/** The signed-in email, or null. */
export async function signedInAs(request) {
  const token = readToken(request);
  if (!token) return null;
  const [row] = await sql`
    select login.email from bangerboy.sessions, bangerboy.login
    where sessions.token_hash = ${hashToken(token)} and sessions.expires_at > now()`;
  return row?.email ?? null;
}

/** Other sites cannot send JSON here without the browser asking first, which blocks forged requests. */
export async function readJson(request, maxBytes = 20_000) {
  if (!request.headers.get('content-type')?.startsWith('application/json')) return null;
  const text = await request.text();
  if (text.length > maxBytes) return null;
  try {
    const body = JSON.parse(text);
    return body && typeof body === 'object' ? body : null;
  } catch {
    return null;
  }
}

export const route = (handle) => async (request) => {
  try {
    return allowApp(request, await handle(request));
  } catch (err) {
    console.error(`${request.method} ${new URL(request.url).pathname} failed:`, err.message);
    return allowApp(request, fail(500, 'The server could not do that. Try again.'));
  }
};

/** Runs `handle` only for a signed-in person. */
export const signedInRoute = (handle) =>
  route(async (request) =>
    (await signedInAs(request)) ? handle(request) : fail(401, 'Sign in again.'));

// GET: who is signed in. POST: sign in. DELETE: sign out.
import { randomBytes } from 'node:crypto';
import { sql } from '../server/db.js';
import {
  fail, fromApp, hashToken, json, readJson, readToken, route, SESSION_DAYS, sessionCookie, signedInAs,
} from '../server/http.js';
import { checkPassword } from '../server/password.js';

export { OPTIONS } from '../server/http.js';

const MAX_FAILURES = 10;
const WINDOW_MINUTES = 15;

export const GET = route(async (request) => {
  const email = await signedInAs(request);
  return email ? json({ email }) : fail(401, 'Not signed in.');
});

export const POST = route(async (request) => {
  const body = await readJson(request);
  const { email, password } = body ?? {};
  if (typeof email !== 'string' || typeof password !== 'string' || password.length > 200) {
    return fail(400, 'Enter your email and password.');
  }

  const ip = request.headers.get('x-forwarded-for')?.split(',')[0].trim() || 'unknown';
  const [{ failures }] = await sql`
    select count(*)::int as failures from bangerboy.login_failures
    where ip = ${ip} and at > now() - make_interval(mins => ${WINDOW_MINUTES})`;
  if (failures >= MAX_FAILURES) {
    return fail(429, `Too many wrong tries. Wait ${WINDOW_MINUTES} minutes, then try again.`);
  }

  const [login] = await sql`select email, password_hash from bangerboy.login`;
  if (!login) return fail(500, 'No login is set up yet. Run npm run set-login.');
  // The password is checked even when the email is wrong, so both take the same time.
  const passwordOk = await checkPassword(password, login.password_hash);
  if (!passwordOk || email.trim().toLowerCase() !== login.email) {
    await sql`insert into bangerboy.login_failures (ip) values (${ip})`;
    return fail(401, 'Wrong email or password.');
  }

  const token = randomBytes(32).toString('base64url');
  await sql`
    insert into bangerboy.sessions (token_hash, expires_at)
    values (${hashToken(token)}, now() + make_interval(days => ${SESSION_DAYS}))`;
  await sql`delete from bangerboy.login_failures where ip = ${ip} or at < now() - interval '1 day'`;
  await sql`delete from bangerboy.sessions where expires_at < now()`;
  if (fromApp(request)) return json({ email: login.email, token });
  return json({ email: login.email }, 200, { 'set-cookie': sessionCookie(request, token) });
});

export const DELETE = route(async (request) => {
  const token = readToken(request);
  if (token) await sql`delete from bangerboy.sessions where token_hash = ${hashToken(token)}`;
  return json({ ok: true }, 200, { 'set-cookie': sessionCookie(request, null) });
});

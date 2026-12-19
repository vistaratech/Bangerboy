// Talks to the server side in api/. The database address and password never reach the browser.
import { getServer, getToken, isApp, setToken } from './server.js';

const problem = (message, status) => Object.assign(new Error(message), { status });

export async function call(method, path, body) {
  const server = getServer();
  if (isApp && !server) throw problem('Sign in first.', 401);

  const token = getToken();
  let res;
  try {
    res = await fetch(server + path, {
      method,
      headers: {
        ...(body && { 'content-type': 'application/json' }),
        ...(token && { authorization: `Bearer ${token}` }),
      },
      body: body && JSON.stringify(body),
    });
  } catch {
    throw problem(
      isApp
        ? 'Could not reach your website. Check the link and your internet.'
        : 'Could not reach the server. Check your internet.',
      0,
    );
  }
  const data = await res.json().catch(() => null);
  if (!res.ok || !data) {
    throw problem(data?.error ?? 'The server did not answer. Try again.', res.ok ? 502 : res.status);
  }
  if (isApp && data.token) setToken(data.token);
  return data;
}

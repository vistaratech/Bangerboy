// Talks to the server side in api/. The database address and password never reach the browser.

export async function call(method, path, body) {
  let res;
  try {
    res = await fetch(path, {
      method,
      headers: body ? { 'content-type': 'application/json' } : undefined,
      body: body && JSON.stringify(body),
    });
  } catch {
    throw Object.assign(new Error('Could not reach the server. Check your internet.'), { status: 0 });
  }
  const data = await res.json().catch(() => null);
  if (!res.ok || !data) {
    throw Object.assign(new Error(data?.error ?? 'The server did not answer. Try again.'), {
      status: res.ok ? 502 : res.status,
    });
  }
  return data;
}

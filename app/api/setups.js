// Named setups: the timing of all 12 guns plus the fire mode.
// GET: list. POST: save { name, data, replace }. DELETE ?id=: delete one.
import { sql } from '../server/db.js';
import { fail, json, readJson, signedInRoute } from '../server/http.js';
import { GUNS, MODE_LABELS } from '../src/guns.js';
import { clampTo, LIMITS } from '../src/timing.js';

export { OPTIONS } from '../server/http.js';

const MAX_NAME = 40;

/** Keeps only known guns and numbers, inside the limits the relay accepts. */
function cleanData(data) {
  if (!data || typeof data !== 'object') return null;
  const timing = {};
  for (const { id } of GUNS) {
    const own = {};
    for (const key of Object.keys(LIMITS)) {
      const value = data.timing?.[id]?.[key];
      if (Number.isFinite(value)) own[key] = clampTo(key, value);
    }
    if (Object.keys(own).length) timing[id] = own;
  }
  return { timing, mode: Object.hasOwn(MODE_LABELS, data.mode) ? data.mode : 'auto' };
}

export const GET = signedInRoute(async () =>
  json({ setups: await sql`select id, name, data from bangerboy.setups order by lower(name)` }));

export const POST = signedInRoute(async (request) => {
  const body = await readJson(request);
  const name = typeof body?.name === 'string' ? body.name.trim().replace(/\s+/g, ' ') : '';
  const data = cleanData(body?.data);
  if (!name || name.length > MAX_NAME) return fail(400, `Give it a name of 1 to ${MAX_NAME} letters.`);
  if (!data) return fail(400, 'There is nothing to save.');

  const value = JSON.stringify(data);
  const [setup] = body.replace === true
    ? await sql`
        insert into bangerboy.setups (name, data) values (${name}, ${value}::jsonb)
        on conflict (lower(name)) do update set name = excluded.name, data = excluded.data, updated_at = now()
        returning id, name, data`
    : await sql`
        insert into bangerboy.setups (name, data) values (${name}, ${value}::jsonb)
        on conflict (lower(name)) do nothing
        returning id, name, data`;
  return setup ? json({ setup }) : fail(409, `You already have a setup called ${name}.`);
});

export const DELETE = signedInRoute(async (request) => {
  const id = Number(new URL(request.url).searchParams.get('id'));
  if (!Number.isSafeInteger(id) || id < 1 || id > 2147483647) return fail(400, 'That setup does not exist.');
  await sql`delete from bangerboy.setups where id = ${id}`;
  return json({ ok: true });
});

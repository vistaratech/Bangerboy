import { neon } from '@neondatabase/serverless';

let client;

/** Tagged-template SQL. Values are always sent as parameters, never joined into the query. */
export function sql(...args) {
  if (!process.env.DATABASE_URL) throw new Error('DATABASE_URL is not set');
  client ??= neon(process.env.DATABASE_URL);
  return client(...args);
}

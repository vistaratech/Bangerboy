// Creates the tables if they are missing, and sets the one login that can open the app.
// Running it again changes the email and password and signs everyone out. Saved setups stay.
//
//   npm run set-login -- you@example.com your-password
import { sql } from './db.js';
import { hashPassword } from './password.js';

const [email, password] = process.argv.slice(2);
if (!email?.includes('@') || !password) {
  console.error('Usage: npm run set-login -- you@example.com your-password');
  process.exit(1);
}

await sql`create schema if not exists bangerboy`;
await sql`
  create table if not exists bangerboy.login (
    id int primary key default 1 check (id = 1), -- only one login can exist
    email text not null,
    password_hash text not null
  )`;
await sql`
  create table if not exists bangerboy.sessions (
    token_hash text primary key,
    expires_at timestamptz not null
  )`;
await sql`
  create table if not exists bangerboy.login_failures (
    ip text not null,
    at timestamptz not null default now()
  )`;
await sql`create index if not exists login_failures_ip_at on bangerboy.login_failures (ip, at)`;
await sql`
  create table if not exists bangerboy.setups (
    id int generated always as identity primary key,
    name text not null,
    data jsonb not null,
    updated_at timestamptz not null default now()
  )`;
await sql`create unique index if not exists setups_name on bangerboy.setups (lower(name))`;

const hash = await hashPassword(password);
await sql`
  insert into bangerboy.login (email, password_hash) values (${email.trim().toLowerCase()}, ${hash})
  on conflict (id) do update set email = excluded.email, password_hash = excluded.password_hash`;
await sql`delete from bangerboy.sessions`;
console.log(`Login set for ${email.trim().toLowerCase()}`);

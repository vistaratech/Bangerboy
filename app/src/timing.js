// The timing a person sets for each gun on the Settings page.
// These limits match firmware/bangerboy/bangerboy.ino, which refuses anything outside them.

import { GUNS } from './guns.js';

const MIN_OFF_MS = 18;

export const LIMITS = {
  periodMs: [36, 2000],
  onMs: [18, 1000],
  mag: [1, 200],
};

export const clampTo = (key, value) => {
  const [min, max] = LIMITS[key];
  return Math.min(max, Math.max(min, Math.round(value)));
};

/** The gun with the person's own numbers in place of the built-in ones. */
export function applyTiming(gun, saved = {}) {
  const timed = { ...gun };
  for (const key of Object.keys(LIMITS)) {
    if (Number.isFinite(saved[key])) timed[key] = clampTo(key, saved[key]);
  }
  // The relay has to let go before the next shot.
  timed.onMs = Math.min(timed.onMs, timed.periodMs - MIN_OFF_MS);
  return timed;
}

/** A longer ON time makes room for itself by moving the shots further apart. */
export function changeTiming(gun, saved, key, value) {
  const next = { ...saved, [key]: clampTo(key, value) };
  if (key === 'onMs') {
    const period = next.periodMs ?? gun.periodMs;
    next.periodMs = Math.max(period, next.onMs + MIN_OFF_MS);
  }
  return next;
}

export const isChanged = (gun, timed) =>
  Object.keys(LIMITS).some((key) => gun[key] !== timed[key]);

/** True when two setups make every gun fire the same way. */
export const sameSetup = (a, b) =>
  a.mode === b.mode &&
  GUNS.every((gun) => !isChanged(applyTiming(gun, a.timing[gun.id]), applyTiming(gun, b.timing[gun.id])));

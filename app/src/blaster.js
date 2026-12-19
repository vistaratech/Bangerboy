// Fires the sound and the relay together.
//
// On each trigger pull the ESP32 gets one command with the whole firing pattern, and the same
// pattern is scheduled here on the audio clock. Both then run on their own exact timers.

import { relay } from './ble.js';
import { GUNS, shotsFor } from './guns.js';

const RELAY_PULL_IN_MS = 8;
const LOOKAHEAD_S = 0.12;
const TICK_MS = 25;
const ALIVE_MS = 400;

let ctx;
let volumeNode;
const buffers = new Map();
let volume = 0.9;
let trimMs = 0;
let current = null;
const shotListeners = new Set();

function getContext() {
  if (ctx) return ctx;
  ctx = new AudioContext({ latencyHint: 'interactive' });
  volumeNode = new GainNode(ctx, { gain: volume });
  const limiter = new DynamicsCompressorNode(ctx, {
    threshold: -5, knee: 4, ratio: 12, attack: 0.001, release: 0.08,
  });
  volumeNode.connect(limiter).connect(ctx.destination);
  return ctx;
}

export async function loadSounds() {
  const audio = getContext();
  await Promise.all(
    GUNS.map(async ({ id }) => {
      const res = await fetch(`${import.meta.env.BASE_URL}sounds/${id}.wav`);
      if (!res.ok) throw new Error(`Sound ${id} returned ${res.status}`);
      buffers.set(id, await audio.decodeAudioData(await res.arrayBuffer()));
    }),
  );
}

export function setVolume(v) {
  volume = v;
  if (ctx) volumeNode.gain.setTargetAtTime(v, ctx.currentTime, 0.01);
}

export const setTrim = (ms) => { trimMs = ms; };

/** Called with the shot number (1, 2, 3...) when each shot is heard, and 0 when firing ends. */
export function onShot(fn) {
  shotListeners.add(fn);
  return () => shotListeners.delete(fn);
}
const emitShot = (n) => shotListeners.forEach((fn) => fn(n));

/** Whichever side is faster waits for the other: the Bluetooth relay or the speaker. */
function syncDelays() {
  const { status, latencyMs } = relay.getState();
  if (status !== 'connected') return { audioMs: 0, relayMs: 0 };
  const speakerMs = (ctx.outputLatency || ctx.baseLatency || 0) * 1000;
  const relayIsEarlierBy = speakerMs + trimMs - ((latencyMs ?? 15) + RELAY_PULL_IN_MS);
  return relayIsEarlierBy >= 0
    ? { audioMs: 0, relayMs: relayIsEarlierBy }
    : { audioMs: -relayIsEarlierBy, relayMs: 0 };
}

function schedule(burst) {
  while (burst.next < burst.count) {
    const at = burst.startAt + burst.next * burst.periodS;
    if (at > ctx.currentTime + LOOKAHEAD_S) return;
    burst.next += 1;
    const n = burst.next;
    const source = new AudioBufferSourceNode(ctx, {
      buffer: burst.buffer,
      playbackRate: n === 1 ? 1 : 0.98 + Math.random() * 0.04,
    });
    source.connect(burst.out);
    source.start(at);
    const heardInMs = (at - ctx.currentTime + (ctx.outputLatency || 0)) * 1000;
    const timer = setTimeout(() => emitShot(n), Math.max(0, heardInMs));
    burst.shots.push({ source, timer });
  }
}

function tick(burst) {
  schedule(burst);
  const now = performance.now();
  if (now - burst.aliveAt > ALIVE_MS) {
    burst.aliveAt = now;
    relay.alive();
  }
  if (ctx.currentTime > burst.startAt + burst.count * burst.periodS) finish(burst);
}

function finish(burst) {
  clearInterval(burst.ticker);
  if (current === burst) current = null;
  emitShot(0);
}

function cancelShotsFrom(burst, index) {
  for (const { source, timer } of burst.shots.splice(index)) {
    source.stop();
    source.disconnect();
    clearTimeout(timer);
  }
}

/** Pull the trigger. Returns a function that releases it. */
export function pullTrigger(gun, mode) {
  let released = false;
  let burst = null;

  const release = () => {
    if (released) return;
    released = true;
    if (burst && mode === 'auto') endAuto(burst);
  };

  (async () => {
    const audio = getContext();
    if (audio.state !== 'running') await audio.resume();
    if (!buffers.has(gun.id)) return;
    if (current) {
      const heard = Math.floor((ctx.currentTime - current.startAt) / current.periodS) + 1;
      cancelShotsFrom(current, Math.max(0, heard));
      clearInterval(current.ticker);
    }

    const { audioMs, relayMs } = syncDelays();
    const count = shotsFor(gun, mode);
    relay.fire({ delayMs: relayMs, onMs: gun.onMs, periodMs: gun.periodMs, count });

    const out = new GainNode(ctx);
    out.connect(volumeNode);
    burst = {
      out,
      buffer: buffers.get(gun.id),
      pulledAt: ctx.currentTime,
      startAt: ctx.currentTime + audioMs / 1000,
      periodS: gun.periodMs / 1000,
      count,
      next: 0,
      shots: [],
      aliveAt: performance.now(),
    };
    current = burst;
    schedule(burst);
    burst.ticker = setInterval(tick, TICK_MS, burst);
    if (released && mode === 'auto') endAuto(burst);
  })().catch((err) => console.error('Could not fire', err));

  return release;
}

/** The shots that fit between pull and release are heard and clicked. The rest are dropped. */
function endAuto(burst) {
  if (current !== burst) return;
  const heldS = ctx.currentTime - burst.pulledAt;
  const count = Math.min(burst.count, Math.floor(heldS / burst.periodS) + 1);
  if (count === burst.count) return;
  burst.count = count;
  cancelShotsFrom(burst, count);
  relay.stop(count);
}

/** Silence and relay off at once. */
export function ceaseFire() {
  relay.stop(0);
  if (!current) return;
  cancelShotsFrom(current, 0);
  finish(current);
}

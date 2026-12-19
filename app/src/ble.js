// Bluetooth link to the ESP32. The message format matches firmware/bangerboy/bangerboy.ino.

import { KIT } from './kit.js';
import { isApp } from './server.js';

const SERVICE = 'b4a60001-7c1e-4f0b-9d52-3e8c1a47b0e1';
const COMMAND = 'b4a60002-7c1e-4f0b-9d52-3e8c1a47b0e1';
const STATUS = 'b4a60003-7c1e-4f0b-9d52-3e8c1a47b0e1';

const OP = { fire: 0x01, stop: 0x02, alive: 0x03, ping: 0x04 };
const EVENT = { relay: 0x01, pong: 0x02 };

const u16 = (n) => {
  const v = Math.max(0, Math.min(65535, Math.round(n)));
  return [v & 0xff, v >> 8];
};

class RelayLink {
  // status: idle | connecting | connected | reconnecting
  state = { status: 'idle', error: null, latencyMs: null, relayOn: false };

  #listeners = new Set();
  #device = null;
  #command = null;
  #queue = Promise.resolve();
  #wanted = false;
  #reconnecting = false;
  #pings = new Map();
  #roundTrips = [];
  #token = 0;
  #pingTimer = null;

  supported = () => isApp || !!navigator.bluetooth;

  subscribe = (fn) => {
    this.#listeners.add(fn);
    return () => this.#listeners.delete(fn);
  };
  getState = () => this.state;

  #set(patch) {
    this.state = { ...this.state, ...patch };
    this.#listeners.forEach((fn) => fn());
  }

  connect = async () => {
    this.#set({ status: 'connecting', error: null });
    try {
      const bluetooth = isApp
        ? (await import('./nativeBluetooth.js')).nativeBluetooth
        : navigator.bluetooth;
      const device = await bluetooth.requestDevice({
        filters: [{ services: [SERVICE] }],
      });
      if (device !== this.#device) {
        this.#device?.removeEventListener('gattserverdisconnected', this.#onDrop);
        device.addEventListener('gattserverdisconnected', this.#onDrop);
        this.#device = device;
      }
      await this.#open();
      this.#wanted = true;
    } catch (err) {
      this.#device?.gatt.disconnect();
      // NotFoundError is the user closing the device picker.
      const closed = err.name === 'NotFoundError';
      this.#set({
        status: 'idle',
        error: closed ? null : err.userMessage ?? `Could not connect. Check that ${KIT} has power and is close by.`,
      });
      if (!closed) console.error(err);
    }
  };

  disconnect = () => {
    this.#wanted = false;
    this.#device?.gatt.disconnect();
    this.#closed({ status: 'idle' });
  };

  async #open() {
    const server = await this.#device.gatt.connect();
    const service = await server.getPrimaryService(SERVICE);
    const status = await service.getCharacteristic(STATUS);
    await status.startNotifications();
    status.oncharacteristicvaluechanged = this.#onStatus;
    this.#command = await service.getCharacteristic(COMMAND);
    this.#queue = Promise.resolve();
    this.#roundTrips = [];
    this.#set({ status: 'connected', error: null });
    this.#ping();
    this.#pingTimer = setInterval(() => this.#ping(), 2000);
  }

  #closed(patch) {
    clearInterval(this.#pingTimer);
    this.#command = null;
    this.#pings.clear();
    this.#set({ relayOn: false, latencyMs: null, ...patch });
  }

  #onDrop = async () => {
    if (!this.#wanted || this.#reconnecting) return;
    this.#reconnecting = true;
    this.#closed({ status: 'reconnecting' });
    for (const waitMs of [300, 1000, 2500, 5000]) {
      await new Promise((done) => setTimeout(done, waitMs));
      if (!this.#wanted) break;
      try {
        await this.#open();
        break;
      } catch (err) {
        console.warn('Reconnect failed', err);
      }
    }
    this.#reconnecting = false;
    if (!this.#wanted || this.state.status === 'connected') return;
    this.#wanted = false;
    this.#set({ status: 'idle', error: `Lost ${KIT}. Check its power, then connect again.` });
  };

  #onStatus = ({ target: { value } }) => {
    if (value.getUint8(0) === EVENT.relay) {
      this.#set({ relayOn: value.getUint8(1) === 1 });
    } else if (value.getUint8(0) === EVENT.pong) {
      const sent = this.#pings.get(value.getUint8(1));
      if (sent === undefined) return;
      this.#pings.delete(value.getUint8(1));
      this.#roundTrips = [...this.#roundTrips, performance.now() - sent].slice(-7);
      const sorted = [...this.#roundTrips].sort((a, b) => a - b);
      this.#set({ latencyMs: sorted[sorted.length >> 1] / 2 });
    }
  };

  // Web Bluetooth allows one write at a time, so writes go through a queue.
  #send(bytes) {
    const command = this.#command;
    if (!command) return;
    this.#queue = this.#queue
      .then(() => command.writeValueWithoutResponse(new Uint8Array(bytes)))
      .catch((err) => console.warn('Bluetooth write failed', err));
  }

  #ping() {
    this.#token = (this.#token + 1) & 0xff;
    const token = this.#token;
    this.#queue = this.#queue.then(() => this.#pings.set(token, performance.now()));
    this.#send([OP.ping, token]);
  }

  fire = ({ delayMs, onMs, periodMs, count }) =>
    this.#send([OP.fire, ...u16(delayMs), ...u16(onMs), ...u16(periodMs), ...u16(count)]);

  /** Finish after `count` shots. 0 turns the relay off at once. */
  stop = (count) => this.#send([OP.stop, ...u16(count)]);

  alive = () => this.#send([OP.alive]);
}

export const relay = new RelayLink();

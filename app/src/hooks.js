import { useCallback, useEffect, useState, useSyncExternalStore } from 'react';
import { onShot } from './blaster.js';
import { relay } from './ble.js';
import { calm } from './motion.js';

/** Reads one value of the Bluetooth state, so only the parts that show it re-render. */
export const useRelay = (key) =>
  useSyncExternalStore(relay.subscribe, () => relay.getState()[key]);

export function useSaved(key, initial) {
  const [value, setValue] = useState(() => {
    try {
      return JSON.parse(localStorage.getItem(`bangerboy.${key}`)) ?? initial;
    } catch {
      return initial;
    }
  });
  const save = useCallback((next) => {
    setValue(next);
    localStorage.setItem(`bangerboy.${key}`, JSON.stringify(next));
  }, [key]);
  return [value, save];
}

const onHash = (fn) => {
  window.addEventListener('hashchange', fn);
  return () => window.removeEventListener('hashchange', fn);
};
let openedSettings = false;

/** Settings has its own address (#settings), so the phone's back button closes it. */
export function useSettingsPage() {
  const open = useSyncExternalStore(onHash, () => window.location.hash === '#settings');
  const show = useCallback(() => { openedSettings = true; window.location.hash = 'settings'; }, []);
  const hide = useCallback(() => {
    if (openedSettings) window.history.back();
    else window.location.hash = '';
    openedSettings = false;
  }, []);
  return [open, show, hide];
}

/** Plays a short animation on `ref` each time a shot is heard. */
export function useShotAnimation(ref, keyframes, duration) {
  useEffect(
    () => onShot((n) => {
      if (n > 0 && !calm.matches) ref.current?.animate(keyframes, { duration, easing: 'ease-out' });
    }),
    [ref, keyframes, duration],
  );
}

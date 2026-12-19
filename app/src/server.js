// Where the server side (api/) is, and the app's session.
// The website and its api/ share one address. The Android app is not on that address, so it has to
// know the website's link: from VITE_SERVER_URL when the app was built, or typed at the first sign-in.
import { Capacitor } from '@capacitor/core';

export const isApp = Capacitor.isNativePlatform();

const BUILT_IN = import.meta.env.VITE_SERVER_URL ?? '';
const SERVER = 'bangerboy.server';
const TOKEN = 'bangerboy.token';

export const asksForServer = isApp && !BUILT_IN;
export const getServer = () => (isApp ? BUILT_IN || localStorage.getItem(SERVER) || '' : '');

export function setServer(text) {
  const link = text.trim();
  let url;
  try {
    url = new URL(/^[a-z]+:\/\//i.test(link) ? link : `https://${link}`);
  } catch {
    url = null;
  }
  if (url?.protocol !== 'https:' || !url.hostname.includes('.')) {
    throw new Error('Type your website link, for example bangerboy.vercel.app');
  }
  localStorage.setItem(SERVER, url.origin);
}

export const getToken = () => (isApp ? localStorage.getItem(TOKEN) : null);
export const setToken = (token) =>
  token ? localStorage.setItem(TOKEN, token) : localStorage.removeItem(TOKEN);

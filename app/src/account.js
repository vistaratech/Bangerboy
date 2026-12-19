import { useCallback, useEffect, useState } from 'react';
import { call } from './api.js';
import { ceaseFire } from './blaster.js';
import { relay } from './ble.js';
import { useSaved } from './hooks.js';
import { setToken } from './server.js';

/**
 * Who is signed in. After one sign-in the app also opens without internet, because the sounds
 * and the relay do not need it. The server is asked again as soon as it can be reached.
 */
export function useAccount() {
  const [email, setEmail] = useSaved('email', null);
  const [checking, setChecking] = useState(email === null);

  const forget = useCallback(() => {
    ceaseFire();
    relay.disconnect();
    setToken(null);
    localStorage.removeItem('bangerboy.setups');
    // The next sign-in starts on the main page, not in Settings.
    window.history.replaceState(null, '', window.location.pathname);
    setEmail(null);
  }, [setEmail]);

  useEffect(() => {
    call('GET', '/api/session')
      .then((session) => setEmail(session.email))
      .catch((err) => { if (err.status === 401 && email !== null) forget(); })
      .finally(() => setChecking(false));
    // Only once, when the app opens.
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, []);

  /** Checks the password. The app opens on `enter`, after the sign-in animation. */
  const signIn = useCallback(async (address, password) => {
    const session = await call('POST', '/api/session', { email: address, password });
    return session.email;
  }, []);

  const signOut = useCallback(async () => {
    await call('DELETE', '/api/session');
    forget();
  }, [forget]);

  return { email, checking, signIn, enter: setEmail, signOut, forget };
}

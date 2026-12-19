import { useEffect, useLayoutEffect, useRef, useState } from 'react';
import { StyleSheet, Text, View, useWindowDimensions } from 'react-native';
import { Message, TextField } from './controls.jsx';
import { Keycap } from './Keycap.jsx';
import { KIT } from './kit.js';
import { dropIn, hop, riseIn, shakeNo } from './motion.js';
import { asksForServer, getServer, setServer } from './server.js';
import { C, CREAM, FONT } from './theme.js';

// Where the top face sits inside the keycap drawing, as a share of its size.
const FACE = { x: 0.487, y: 0.408, size: 0.6 };

export function Login({ onSignIn, onSignedIn }) {
  const { width } = useWindowDimensions();
  const wide = width >= 900;
  const keyRef = useRef(null);
  const panelRef = useRef(null);
  const [email, setEmail] = useState('');
  const [password, setPassword] = useState('');
  const [site, setSite] = useState(() => getServer().replace('https://', ''));
  const [held, setHeld] = useState(false);
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState(null);

  useLayoutEffect(() => {
    dropIn(keyRef.current);
    riseIn(panelRef.current, 140);
  }, []);

  const ready = email !== '' && password !== '';
  useEffect(() => { if (ready) hop(keyRef.current); }, [ready]);

  const submit = async (e) => {
    e.preventDefault();
    if (busy) return;
    // Read from the form itself, so a password manager's values count too.
    const form = new FormData(e.currentTarget);
    setBusy(true);
    setError(null);
    try {
      if (asksForServer) setServer(form.get('site'));
      const signedIn = await onSignIn(form.get('email'), form.get('password'));
      const key = keyRef.current.getBoundingClientRect();
      onSignedIn(signedIn, {
        x: key.left + key.width * FACE.x,
        y: key.top + key.height * FACE.y,
        size: key.width * FACE.size,
      });
    } catch (err) {
      setError(err.message);
      setBusy(false);
      shakeNo(keyRef.current);
    }
  };

  const release = () => setHeld(false);
  const size = wide ? Math.min(460, width * 0.36) : 216;
  return (
    <View style={styles.page}>
      <View style={styles.bar}><Text style={styles.barText}>Gun sounds + {KIT}</Text></View>
      <form onSubmit={submit} className={wide ? 'login login-wide' : 'login'}>
        <button
          ref={keyRef} type="submit" className="login-key" aria-label="Sign in" aria-busy={busy}
          style={{ width: size, height: size }}
          onPointerDown={() => setHeld(true)} onPointerUp={release} onPointerLeave={release} onPointerCancel={release}
        >
          <Keycap pressed={held || busy}>
            <text
              x="130" y="128"
              style={{ fontFamily: FONT.display, fontWeight: 900, fontStretch: '62%', fontSize: 96 }}
            >
              B
            </text>
            <text x="130" y="159" style={{ fontFamily: FONT.mono, fontWeight: 600, fontSize: 19 }}>
              {busy ? 'WAIT' : 'SIGN IN'}
            </text>
          </Keycap>
        </button>

        <View ref={panelRef} style={styles.panel}>
          <Text accessibilityRole="header" style={[styles.title, { fontSize: wide ? 120 : 68 }]}>BANGER{wide ? '\n' : ''}BOY.</Text>
          {asksForServer && (
            <TextField
              id="site" name="site" label="Website link" type="text" inputMode="url" autoCapitalize="none"
              autoComplete="url" placeholder="bangerboy.vercel.app" required enterKeyHint="next"
              value={site} onChange={setSite}
            />
          )}
          <TextField
            id="email" name="email" label="Email" type="email" autoComplete="username" required
            enterKeyHint="next" value={email} onChange={setEmail}
          />
          <TextField
            id="password" name="password" label="Password" type="password" autoComplete="current-password" required
            enterKeyHint="go" value={password} onChange={setPassword}
          />
          <View style={styles.message}>{error && <Message bad text={error} />}</View>
        </View>
      </form>
    </View>
  );
}

const styles = StyleSheet.create({
  page: { flex: 1, minWidth: 0, backgroundColor: C.paper },
  bar: {
    backgroundColor: C.bar, paddingTop: 'calc(9px + var(--safe-top))', paddingBottom: 9, paddingHorizontal: 16,
    alignItems: 'center',
  },
  barText: { color: CREAM, fontFamily: FONT.mono, fontSize: 13 },
  panel: { width: '100%', maxWidth: 420, gap: 18 },
  title: {
    fontFamily: FONT.display, fontStretch: '62%', fontWeight: '900', lineHeight: '0.88em',
    letterSpacing: '-0.01em', color: C.ink, marginBottom: 6,
  },
  // Keeps its height when empty, so the key does not move under the thumb when a message appears.
  message: { minHeight: 64 },
});

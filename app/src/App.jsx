import { useCallback, useEffect, useLayoutEffect, useMemo, useRef, useState } from 'react';
import { StyleSheet, Text, View, useWindowDimensions } from 'react-native';
import { ceaseFire, loadSounds, onShot, pullTrigger, setTrim, setVolume } from './blaster.js';
import { relay } from './ble.js';
import { Button, Message, ModePicker, Slider } from './controls.jsx';
import { GunPad, PAD_KEYS } from './GunPad.jsx';
import { GunStage } from './GunArt.jsx';
import { GUNS, modeFor, shotsFor } from './guns.js';
import { useRelay, useSaved, useSettingsPage } from './hooks.js';
import { KIT } from './kit.js';
import { buildPage } from './motion.js';
import { Settings } from './Settings.jsx';
import { Setups } from './Setups.jsx';
import { applyTheme, C, CREAM, FONT, ON, ON2 } from './theme.js';
import { ThemePicker } from './ThemePicker.jsx';
import { applyTiming, changeTiming } from './timing.js';
import { Trigger } from './Trigger.jsx';

const hasMouse = window.matchMedia('(hover: hover) and (pointer: fine)').matches;

export default function App({ account }) {
  const { width } = useWindowDimensions();
  const wide = width >= 900;

  const [gunId, setGunId] = useSaved('gun', 'ak47');
  const [preferredMode, setPreferredMode] = useSaved('mode', 'auto');
  const [volume, saveVolume] = useSaved('volume', 0.9);
  const [trim, saveTrim] = useSaved('trim', 0);
  const [timing, saveTiming] = useSaved('timing', {});
  const [theme, saveTheme] = useSaved('theme', 'ivory');
  const [inSettings, openSettings, closeSettings] = useSettingsPage();
  const [pressed, setPressed] = useState(false);
  const [soundError, setSoundError] = useState(false);

  const builtIn = GUNS.find((g) => g.id === gunId) ?? GUNS[0];
  const gun = useMemo(() => applyTiming(builtIn, timing[builtIn.id]), [builtIn, timing]);
  const mode = modeFor(gun, preferredMode);

  useEffect(() => { loadSounds().catch((err) => { console.error(err); setSoundError(true); }); }, []);
  useEffect(() => setVolume(volume), [volume]);
  useEffect(() => setTrim(trim), [trim]);

  const pageRef = useRef(null);
  useLayoutEffect(() => buildPage(pageRef.current), []);

  const releaseRef = useRef(null);
  const release = useCallback(() => {
    releaseRef.current?.();
    releaseRef.current = null;
    setPressed(false);
  }, []);
  const pull = useCallback(() => {
    if (releaseRef.current) return;
    releaseRef.current = pullTrigger(gun, mode);
    setPressed(true);
  }, [gun, mode]);

  useEffect(() => {
    release();
    window.scrollTo(0, 0);
  }, [inSettings, release]);

  useEffect(() => {
    const isFireKey = (e) =>
      (e.code === 'Space' && !e.target.closest?.('[data-keep-space]')) ||
      (e.key === 'Enter' && e.target.matches?.('[data-trigger]'));
    const down = (e) => {
      if (e.ctrlKey || e.metaKey || e.altKey || e.target.matches?.('input[type=text]')) return;
      if (isFireKey(e)) {
        e.preventDefault();
        e.stopPropagation();
        if (!e.repeat) pull();
      } else if (PAD_KEYS.includes(e.key)) {
        release();
        setGunId(GUNS[PAD_KEYS.indexOf(e.key)].id);
      }
    };
    const up = (e) => {
      if (e.code !== 'Space' && e.key !== 'Enter') return;
      if (isFireKey(e)) {
        e.preventDefault();
        e.stopPropagation();
      }
      release();
    };
    // Never leave the relay firing on a page the person cannot see.
    const hide = () => { if (document.hidden) { release(); ceaseFire(); } };
    window.addEventListener('keydown', down, true);
    window.addEventListener('keyup', up, true);
    window.addEventListener('blur', release);
    document.addEventListener('visibilitychange', hide);
    return () => {
      window.removeEventListener('keydown', down, true);
      window.removeEventListener('keyup', up, true);
      window.removeEventListener('blur', release);
      document.removeEventListener('visibilitychange', hide);
    };
  }, [pull, release, setGunId]);

  const pad = { paddingHorizontal: wide ? 48 : 16 };
  const action = mode === 'auto' ? 'Hold' : 'Tap';

  const title = (
    <View dataSet={{ enter: 'rise' }} style={wide ? { alignItems: 'flex-end' } : styles.titleRow}>
      <Text
        accessibilityRole="header"
        style={[styles.gunName, { fontSize: wide ? Math.min(176, width * 0.135) : 60 }]}
      >
        {gun.name}.
      </Text>
      <Text style={styles.kind}>{gun.kind}</Text>
    </View>
  );
  const screen = (
    <View dataSet={{ enter: 'stage' }} style={[styles.screen, { backgroundColor: C[gun.color], height: wide ? 240 : 124 }]}>
      <GunStage
        gun={gun}
        ink={ON[gun.color]}
        accent={ON2[gun.color]}
        flash={gun.color === 'amber' ? C.red : C.amber}
      />
    </View>
  );
  const stats = <Stats gun={gun} mode={mode} />;
  const fireKey = (size) => (
    <Trigger
      size={size}
      label={`${action} to fire ${gun.name}`}
      action={action.toUpperCase()}
      pressed={pressed}
      onPull={pull}
      onRelease={release}
    />
  );
  const trigger = (
    <View style={styles.triggerBox}>
      <View dataSet={{ enter: 'key' }}>{fireKey(wide ? Math.min(420, width * 0.32) : 188)}</View>
      <View dataSet={{ enter: 'rise' }} style={[styles.modeBox, wide && { width: 330 }]}>
        <ModePicker modes={gun.modes} value={mode} onChange={setPreferredMode} />
        {hasMouse && <Text style={styles.triggerHint}>{action} the key, or press Space</Text>}
      </View>
    </View>
  );

  const selectGun = (id) => { release(); setGunId(id); };

  if (inSettings) {
    const saveGun = (next) => saveTiming({ ...timing, [gun.id]: next });
    return (
      <View ref={pageRef} style={styles.page}>
        <StatusBar />
        <View style={[styles.header, pad]}>
          <View style={styles.logo}>
            <Text accessibilityRole="header" style={styles.logoText}>SETTINGS</Text>
            <RelayLamp />
          </View>
          <Button title="Done" onPress={closeSettings} />
        </View>
        <View style={pad}>
          <Settings
            gun={gun}
            builtIn={builtIn}
            mode={mode}
            wide={wide}
            showKeys={hasMouse && wide}
            trigger={fireKey(wide ? 210 : 124)}
            onSelect={selectGun}
            onMode={setPreferredMode}
            onChange={(key, value) => saveGun(changeTiming(builtIn, timing[gun.id], key, value))}
            onReset={() => saveGun(undefined)}
          >
            <Setups
              timing={timing}
              mode={preferredMode}
              onLoad={(setup) => { saveTiming(setup.timing); setPreferredMode(setup.mode); }}
              onSignedOut={account.forget}
            />
            <ThemePicker
              value={theme} columns={wide ? 6 : 3}
              onChange={(id) => { applyTheme(id); saveTheme(id); }}
            />
            <Account email={account.email} onSignOut={account.signOut} />
          </Settings>
        </View>
      </View>
    );
  }

  return (
    <View ref={pageRef} style={styles.page}>
      <StatusBar />
      <View dataSet={{ enter: 'rise' }} style={[styles.header, pad]}>
        <View style={styles.logo}>
          <Text style={[styles.logoText, !wide && { fontSize: 25 }]}>BANGERBOY</Text>
          <RelayLamp />
        </View>
        <View style={styles.headerButtons}>
          <ConnectButton tight={!wide} />
          <Button quiet title="Settings" icon={wide ? null : <SettingsIcon />} onPress={openSettings} />
        </View>
      </View>
      <Notices soundError={soundError} style={pad} />

      {wide ? (
        <View style={[styles.heroWide, pad]}>
          {trigger}
          <View style={styles.heroRight}>{title}{screen}{stats}</View>
        </View>
      ) : (
        <View style={[styles.hero, pad]}>{screen}{title}{trigger}</View>
      )}

      <View style={[wide ? styles.section : styles.sectionTight, pad]}>
        <GunPad
          selected={gun.id}
          onSelect={selectGun}
          columns={wide ? 6 : 4}
          compact={!wide}
          showKeys={hasMouse && wide}
        />
      </View>

      {!wide && <View style={[styles.section, pad]}>{stats}</View>}

      <View dataSet={{ enter: 'rise' }} style={[styles.settings, pad]}>
        <Slider
          label="Volume" value={volume} min={0} max={1} step={0.01} fill={C.main}
          text={`${Math.round(volume * 100)}%`} onChange={saveVolume}
        />
        <Slider
          label="Sync" value={trim} min={-300} max={300} step={5} fill={C.blue}
          text={trim === 0 ? 'Automatic' : `${KIT} ${Math.abs(trim)} ms ${trim > 0 ? 'later' : 'earlier'}`}
          hint={`If ${KIT} clicks before the bang, move this right. If it clicks after, move it left.`}
          onChange={saveTrim}
        />
      </View>
    </View>
  );
}

function Account({ email, onSignOut }) {
  const [error, setError] = useState(null);
  return (
    <View style={styles.account}>
      <Text style={styles.accountText}>Signed in as {email}</Text>
      <Button quiet title="Sign out" onPress={() => onSignOut().catch((err) => setError(err.message))} />
      {error && <Message bad text={error} />}
    </View>
  );
}

function StatusBar() {
  const status = useRelay('status');
  const latency = useRelay('latencyMs');
  const text = {
    idle: `Sound only. ${KIT} not connected.`,
    connecting: `Connecting to ${KIT}…`,
    reconnecting: `${KIT} lost. Reconnecting…`,
    connected: `${KIT} connected${latency == null ? '' : ` · ${Math.round(latency)} ms`}`,
  }[status];
  return (
    <View dataSet={{ enter: 'bar' }} style={styles.bar}>
      <Text accessibilityRole="status" style={styles.barText}>{text}</Text>
    </View>
  );
}

/** Follows the real relay: the ESP32 reports every on and off. */
function RelayLamp() {
  const status = useRelay('status');
  const on = useRelay('relayOn');
  const color = on ? C.amber : status === 'connected' ? C.green : C.red;
  return <View style={[styles.lamp, { backgroundColor: color }, on && styles.lampOn]} />;
}

function ConnectButton({ tight }) {
  const status = useRelay('status');
  if (!relay.supported()) return null;
  if (status === 'connected') return <Button quiet tight={tight} title="Disconnect" onPress={relay.disconnect} />;
  if (status === 'reconnecting') return <Button quiet tight={tight} title="Cancel" onPress={relay.disconnect} />;
  return (
    <Button
      tight={tight}
      title={status === 'connecting' ? 'Connecting…' : tight ? 'Connect' : `Connect ${KIT}`}
      disabled={status === 'connecting'}
      onPress={relay.connect}
    />
  );
}

const SettingsIcon = () => (
  <svg width="22" height="22" viewBox="0 0 22 22" stroke={C.ink} strokeWidth="2.5" strokeLinecap="round" aria-hidden="true">
    <path d="M2 6H20M2 16H20" />
    <circle cx="14" cy="6" r="3" fill={C.paper} />
    <circle cx="8" cy="16" r="3" fill={C.paper} />
  </svg>
);

function Notices({ soundError, style }) {
  const relayError = useRelay('error');
  const notices = [
    soundError && 'The gun sounds did not load. Reload the page.',
    relayError,
    !relay.supported() &&
      (window.isSecureContext
        ? 'This browser cannot use Bluetooth. Open this page in Chrome on Android or a computer.'
        : 'Bluetooth needs a secure page. Open this app from an https:// address or localhost.'),
  ].filter(Boolean);
  if (!notices.length) return null;
  return (
    <View style={style} accessibilityRole="alert">
      {notices.map((text) => (
        <View key={text} style={styles.notice}><Text style={styles.noticeText}>{text}</Text></View>
      ))}
    </View>
  );
}

function Stats({ gun, mode }) {
  const [shot, setShot] = useState(0);
  useEffect(() => onShot(setShot), []);
  const total = shotsFor(gun, mode);
  const cells = [
    [Math.round(60000 / gun.periodMs), 'shots a minute'],
    [`${gun.onMs} ms`, 'on time per shot'],
    [shot ? `${shot}/${total}` : total, total === 1 ? 'shot per pull' : 'shots per pull'],
  ];
  return (
    <View dataSet={{ enter: 'rise' }} style={styles.stats}>
      {cells.map(([value, label], i) => (
        <View key={i} style={[styles.stat, i > 0 && styles.statLine]}>
          <Text style={styles.statValue}>{value}</Text>
          <Text style={styles.statLabel}>{label}</Text>
        </View>
      ))}
    </View>
  );
}

const styles = StyleSheet.create({
  page: { flex: 1, minWidth: 0, backgroundColor: C.paper, paddingBottom: 'calc(40px + var(--safe-bottom))' },

  bar: {
    backgroundColor: C.bar, paddingTop: 'calc(9px + var(--safe-top))', paddingBottom: 9, paddingHorizontal: 16,
    alignItems: 'center',
  },
  barText: { color: CREAM, fontFamily: FONT.mono, fontSize: 13 },

  header: {
    flexDirection: 'row', alignItems: 'center', justifyContent: 'space-between', minHeight: 68, gap: 12,
  },
  logo: { flexDirection: 'row', alignItems: 'center', gap: 8 },
  headerButtons: { flexDirection: 'row', alignItems: 'center', gap: 8 },
  logoText: {
    fontFamily: FONT.display, fontStretch: '62%', fontWeight: '900', fontSize: 30, color: C.ink,
  },
  lamp: { width: 12, height: 12, borderRadius: 6 },
  lampOn: { boxShadow: `0 0 0 5px rgba(254, 179, 29, .45)` },

  notice: {
    backgroundColor: C.paper2, borderRadius: 14, paddingVertical: 12, paddingHorizontal: 16, marginBottom: 12,
  },
  noticeText: { fontFamily: FONT.sans, fontSize: 15, lineHeight: 22, color: C.ink },

  hero: { gap: 12 },
  titleRow: { flexDirection: 'row', alignItems: 'flex-end', justifyContent: 'space-between' },
  heroWide: { flexDirection: 'row', alignItems: 'center', gap: 48, paddingTop: 8 },
  heroRight: { flex: 1, minWidth: 0, gap: 20 },
  gunName: {
    fontFamily: FONT.display, fontStretch: '62%', fontWeight: '900', lineHeight: '0.9em',
    letterSpacing: '-0.01em', color: C.ink, whiteSpace: 'nowrap',
  },
  kind: { fontFamily: FONT.sans, fontSize: 17, color: C.soft, marginTop: 6 },
  screen: { borderRadius: 24, padding: 16, overflow: 'hidden', transitionProperty: 'background-color', transitionDuration: '200ms' },

  stats: { flexDirection: 'row' },
  stat: { flex: 1, paddingRight: 8 },
  statLine: { borderLeftWidth: 1, borderLeftColor: C.line, paddingLeft: 14 },
  statValue: {
    fontFamily: FONT.display, fontStretch: '62%', fontWeight: '900', fontSize: 32, lineHeight: 36,
    color: C.ink, fontVariant: ['tabular-nums'], whiteSpace: 'nowrap',
  },
  statLabel: { fontFamily: FONT.sans, fontSize: 13, lineHeight: 18, color: C.soft },

  triggerBox: { alignItems: 'center', gap: 14 },
  modeBox: { width: '100%', maxWidth: 360 },
  triggerHint: {
    fontFamily: FONT.sans, fontSize: 15, color: C.soft, textAlign: 'center', marginTop: 10,
  },

  account: {
    flexDirection: 'row', flexWrap: 'wrap', alignItems: 'center', justifyContent: 'space-between', gap: 12,
    borderTopWidth: 3, borderTopColor: C.ink, paddingTop: 20,
  },
  accountText: { flexShrink: 1, fontFamily: FONT.sans, fontSize: 15, color: C.ink, overflowWrap: 'anywhere' },

  section: { marginTop: 36 },
  sectionTight: { marginTop: 16 },
  settings: { marginTop: 36, flexDirection: 'row', flexWrap: 'wrap', columnGap: 48, rowGap: 24 },
});

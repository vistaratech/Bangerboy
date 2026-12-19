import { StyleSheet, Text, View } from 'react-native';
import { Button, ModePicker } from './controls.jsx';
import { GunPad } from './GunPad.jsx';
import { shotsFor } from './guns.js';
import { C, FONT } from './theme.js';
import { isChanged } from './timing.js';
import { TimingRow } from './TimingRow.jsx';

/** Timing for each gun. Pick a gun, change its numbers, and fire it here to check them. */
export function Settings({ gun, builtIn, mode, wide, showKeys, trigger, children, onSelect, onMode, onChange, onReset }) {
  const auto = gun.modes.includes('auto');
  const repeats = gun.modes.length > 1;
  const row = (id, label, unit, hint) => (
    <TimingRow
      key={`${gun.id}-${id}`}
      id={id} label={label} unit={unit} hint={hint} value={gun[id]} fill={C[gun.color]}
      onChange={(value) => onChange(id, value)}
    />
  );

  return (
    <View style={styles.page}>
      <GunPad
        selected={gun.id} onSelect={onSelect} columns={wide ? 6 : 4} compact={!wide} showKeys={showKeys}
      />

      <View style={styles.gunRow}>
        <View style={styles.gunInfo}>
          <Text accessibilityRole="header" aria-level={2} style={[styles.gunName, { fontSize: wide ? 96 : 56 }]}>
            {gun.name}.
          </Text>
          <View style={styles.modeBox}>
            <ModePicker modes={gun.modes} value={mode} onChange={onMode} tight={!wide} />
          </View>
        </View>
        {trigger}
      </View>

      <RelayStrip gun={gun} />

      <View style={styles.rows}>
        {repeats && row('periodMs', 'Time between shots', 'ms', `${Math.round(60000 / gun.periodMs)} shots a minute`)}
        {row(
          'onMs', 'ON time', 'ms',
          repeats
            ? `Then it is off for ${gun.periodMs - gun.onMs} ms`
            : 'How long it stays on for each shot',
        )}
        {auto && row(
          'mag', 'Shots in one pull', null,
          `Auto stops after ${((gun.mag * gun.periodMs) / 1000).toFixed(1)} seconds`,
        )}
      </View>

      <View style={styles.foot}>
        <Text style={styles.note}>Changes stay on this device until you save them as a setup.</Text>
        {isChanged(builtIn, gun) && <Button quiet title={`Reset ${gun.name}`} onPress={onReset} />}
      </View>

      {children}
    </View>
  );
}

/** The first second of relay clicks, to scale. */
function RelayStrip({ gun }) {
  const shots = Math.min(shotsFor(gun, gun.modes[0] === 'single' ? gun.modes.at(-1) : 'auto'), Math.ceil(1000 / gun.periodMs));
  return (
    <View>
      <View style={styles.strip}>
        <svg viewBox="0 0 1000 1" width="100%" height="100%" preserveAspectRatio="none" aria-hidden="true">
          {Array.from({ length: shots }, (_, i) => (
            <rect key={i} x={i * gun.periodMs} width={gun.onMs} height="1" fill={C[gun.color]} />
          ))}
        </svg>
      </View>
      <View style={styles.stripLabels}>
        <Text style={styles.stripText}>ON in the first second</Text>
        <Text style={styles.stripText}>1 s</Text>
      </View>
    </View>
  );
}

const styles = StyleSheet.create({
  page: { gap: 24, paddingTop: 4 },
  gunRow: { flexDirection: 'row', alignItems: 'center', justifyContent: 'space-between', gap: 16 },
  gunInfo: { flex: 1, minWidth: 0, gap: 12 },
  gunName: {
    fontFamily: FONT.display, fontStretch: '62%', fontWeight: '900', lineHeight: '0.95em',
    letterSpacing: '-0.01em', color: C.ink, whiteSpace: 'nowrap',
  },
  modeBox: { maxWidth: 330 },
  strip: {
    height: 40, borderWidth: 3, borderColor: C.ink, borderRadius: 12, overflow: 'hidden',
    backgroundColor: C.paper,
  },
  stripLabels: { flexDirection: 'row', justifyContent: 'space-between', marginTop: 6 },
  stripText: { fontFamily: FONT.sans, fontSize: 14, color: C.soft },
  rows: { flexDirection: 'row', flexWrap: 'wrap', columnGap: 48, rowGap: 24 },
  foot: {
    flexDirection: 'row', alignItems: 'center', justifyContent: 'space-between', flexWrap: 'wrap',
    gap: 12, minHeight: 44,
  },
  note: { flexShrink: 1, lineHeight: 20, fontFamily: FONT.sans, fontSize: 14, color: C.soft },
});

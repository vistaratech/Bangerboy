import { useState } from 'react';
import { Pressable, StyleSheet, Text, View } from 'react-native';
import { C, FONT } from './theme.js';
import { clampTo, LIMITS } from './timing.js';

const STEPS = 1000;
const ARROWS = { ArrowLeft: -1, ArrowDown: -1, ArrowRight: 1, ArrowUp: 1 };

/** One timing value: type it, nudge it by 1, or drag it. */
export function TimingRow({ id, label, unit, value, hint, fill, onChange }) {
  const [min, max] = LIMITS[id];
  const [draft, setDraft] = useState(null);

  // Equal drags change the value by equal ratios, so short times are as easy to set as long ones.
  const at = (Math.log(value / min) / Math.log(max / min)) * STEPS;
  const set = (next) => { setDraft(null); onChange(clampTo(id, next)); };

  const type = (text) => {
    setDraft(text);
    const n = Number(text);
    if (text.trim() && n >= min && n <= max) onChange(Math.round(n));
  };
  const finishTyping = () => {
    if (draft === null) return;
    const n = Number(draft);
    if (draft.trim() && Number.isFinite(n)) set(n);
    else setDraft(null);
  };

  return (
    <View style={styles.row}>
      <View style={styles.head}>
        <label htmlFor={`timing-${id}`} style={{ flex: 1 }}><Text style={styles.label}>{label}</Text></label>
        <View style={styles.box}>
          <Step text="−" name={`${label}: 1 less`} off={value <= min} onPress={() => set(value - 1)} />
          <input
            id={`timing-${id}`}
            className="timing-input"
            type="text"
            inputMode="numeric"
            autoComplete="off"
            value={draft ?? value}
            onFocus={(e) => e.target.select()}
            onChange={(e) => type(e.target.value)}
            onBlur={finishTyping}
            onKeyDown={(e) => { if (e.key === 'Enter') e.currentTarget.blur(); }}
          />
          {unit && <Text style={styles.unit}>{unit}</Text>}
          <Step text="+" name={`${label}: 1 more`} off={value >= max} onPress={() => set(value + 1)} />
        </View>
      </View>
      <input
        type="range" min={0} max={STEPS} step="any" value={at}
        aria-label={label} aria-valuetext={`${value} ${unit ?? ''}`}
        onChange={(e) => set(min * (max / min) ** (Number(e.target.value) / STEPS))}
        onKeyDown={(e) => {
          if (!ARROWS[e.key]) return;
          e.preventDefault();
          set(value + ARROWS[e.key]);
        }}
        style={{ '--fill': fill, '--at': `${(at / STEPS) * 100}%` }}
      />
      <Text style={styles.hint}>{hint}</Text>
    </View>
  );
}

function Step({ text, name, off, onPress }) {
  return (
    <Pressable
      accessibilityRole="button"
      accessibilityLabel={name}
      disabled={off}
      onPress={onPress}
      style={({ pressed }) => [styles.step, pressed && { backgroundColor: C.paper2 }, off && { opacity: 0.3 }]}
    >
      <Text style={styles.stepText}>{text}</Text>
    </Pressable>
  );
}

const styles = StyleSheet.create({
  row: { flexGrow: 1, flexShrink: 1, flexBasis: 300, minWidth: 0 },
  head: { flexDirection: 'row', alignItems: 'center', gap: 12, marginBottom: 8 },
  label: { fontFamily: FONT.sans, fontWeight: '700', fontSize: 16, lineHeight: 21, color: C.ink },
  box: {
    flexDirection: 'row', alignItems: 'center', borderWidth: 3, borderColor: C.ink, borderRadius: 14,
    overflow: 'hidden', backgroundColor: C.paper,
  },
  step: { width: 44, height: 44, alignItems: 'center', justifyContent: 'center' },
  stepText: { fontFamily: FONT.mono, fontWeight: '700', fontSize: 22, lineHeight: 24, color: C.ink },
  unit: { fontFamily: FONT.mono, fontSize: 14, color: C.soft, marginRight: 4 },
  hint: { fontFamily: FONT.sans, fontSize: 14, lineHeight: 20, color: C.soft, marginTop: 4 },
});

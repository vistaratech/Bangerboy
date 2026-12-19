import { Pressable, StyleSheet, Text, View } from 'react-native';
import { MODE_LABELS } from './guns.js';
import { C, FONT } from './theme.js';

export function Button({ title, label = title, icon, onPress, quiet, disabled, tight }) {
  return (
    <Pressable
      accessibilityRole="button"
      accessibilityLabel={label}
      disabled={disabled}
      onPress={(e) => {
        // Space is the trigger, so it must not press this button again.
        e.currentTarget.blur();
        onPress();
      }}
      dataSet={{ keepSpace: '' }}
      style={({ pressed, hovered }) => [
        styles.button,
        quiet ? styles.buttonQuiet : styles.buttonMain,
        tight && { paddingHorizontal: 15 },
        icon && { paddingHorizontal: 0, width: 44 },
        hovered && !quiet && { backgroundColor: C.mainHover },
        pressed && { transform: [{ translateY: 2 }] },
        disabled && { opacity: 0.6 },
      ]}
    >
      {icon ?? <Text style={[styles.buttonText, { color: quiet ? C.ink : C.onMain }]}>{title}</Text>}
    </Pressable>
  );
}

export function TextField({ id, label, onChange, ...input }) {
  return (
    <View style={styles.field}>
      <label htmlFor={id}><Text style={styles.sliderLabel}>{label}</Text></label>
      <input id={id} className="text-input" onChange={(e) => onChange(e.target.value)} {...input} />
    </View>
  );
}

export const Message = ({ text, bad }) => (
  <View accessibilityRole={bad ? 'alert' : 'status'} style={styles.message}>
    <Text style={[styles.messageText, bad && { color: C.alert }]}>{text}</Text>
  </View>
);

export function ModePicker({ modes, value, onChange, tight }) {
  return (
    <View style={styles.modes} accessibilityRole="radiogroup" accessibilityLabel="Fire mode">
      {Object.entries(MODE_LABELS).map(([mode, label]) => {
        const on = mode === value;
        const off = !modes.includes(mode);
        return (
          <Pressable
            key={mode}
            accessibilityRole="radio"
            aria-checked={on}
            disabled={off}
            onPress={() => onChange(mode)}
            style={[styles.mode, tight && { paddingHorizontal: 4 }, on && { backgroundColor: C.ink }]}
          >
            <Text style={[styles.modeText, on && { color: C.paper }, off && styles.modeOff]}>{label}</Text>
          </Pressable>
        );
      })}
    </View>
  );
}

export function Slider({ label, value, min, max, step, text, hint, fill, onChange }) {
  const id = `slider-${label.toLowerCase()}`;
  return (
    <View style={styles.slider}>
      <View style={styles.sliderHead}>
        <label htmlFor={id}><Text style={styles.sliderLabel}>{label}</Text></label>
        <Text style={styles.sliderValue}>{text}</Text>
      </View>
      <input
        id={id} type="range" min={min} max={max} step={step} value={value} aria-valuetext={text}
        onChange={(e) => onChange(Number(e.target.value))}
        style={{ '--fill': fill, '--at': `${((value - min) / (max - min)) * 100}%` }}
      />
      {hint && <Text style={styles.hint}>{hint}</Text>}
    </View>
  );
}

const styles = StyleSheet.create({
  button: {
    minHeight: 44, paddingHorizontal: 20, borderRadius: 999, justifyContent: 'center', alignItems: 'center',
    transitionProperty: 'background-color, transform', transitionDuration: '120ms',
  },
  buttonMain: { backgroundColor: C.main, boxShadow: 'inset 0 -3px 0 rgba(0,0,0,.18)' },
  buttonQuiet: { boxShadow: `inset 0 0 0 2px ${C.ink}` },
  buttonText: { fontFamily: FONT.sans, fontWeight: '600', fontSize: 15, whiteSpace: 'nowrap' },

  field: { flex: 1, minWidth: 0, gap: 6 },
  message: { backgroundColor: C.paper2, borderRadius: 12, paddingVertical: 10, paddingHorizontal: 14 },
  messageText: { fontFamily: FONT.sans, fontWeight: '600', fontSize: 15, lineHeight: 21, color: C.ink },

  modes: {
    flexDirection: 'row', borderWidth: 3, borderColor: C.ink, borderRadius: 999, padding: 3,
    backgroundColor: C.paper,
  },
  mode: {
    flex: 1, minHeight: 40, paddingHorizontal: 18, borderRadius: 999, alignItems: 'center',
    justifyContent: 'center',
  },
  modeText: { fontFamily: FONT.sans, fontWeight: '600', fontSize: 15, color: C.ink },
  modeOff: { opacity: 0.35, textDecorationLine: 'line-through' },

  slider: { flex: 1, minWidth: 240 },
  sliderHead: { flexDirection: 'row', justifyContent: 'space-between', alignItems: 'baseline' },
  sliderLabel: { fontFamily: FONT.sans, fontWeight: '700', fontSize: 16, color: C.ink },
  sliderValue: { fontFamily: FONT.mono, fontSize: 14, color: C.ink },
  hint: { fontFamily: FONT.sans, fontSize: 14, lineHeight: 20, color: C.soft, marginTop: 4 },
});

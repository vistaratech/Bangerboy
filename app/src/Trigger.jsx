import { useRef } from 'react';
import { StyleSheet, View } from 'react-native';
import { useShotAnimation } from './hooks.js';
import { Keycap } from './Keycap.jsx';
import { FONT } from './theme.js';

const SHAKE = [
  { transform: 'translate(-3px, 2px) rotate(-.6deg)' },
  { transform: 'translate(2px, -1px) rotate(.4deg)', offset: 0.5 },
  { transform: 'none' },
];

/** The big keycap. Press and hold to fire. */
export function Trigger({ label, action, size, pressed, onPull, onRelease }) {
  const capRef = useRef(null);
  useShotAnimation(capRef, SHAKE, 90);

  const press = (e) => {
    if (e.button > 0) return;
    e.currentTarget.setPointerCapture(e.pointerId);
    onPull();
  };

  return (
    <View
      accessibilityRole="button"
      accessibilityLabel={label}
      tabIndex={0}
      dataSet={{ trigger: '' }}
      onPointerDown={press}
      onPointerUp={onRelease}
      onPointerCancel={onRelease}
      onContextMenu={(e) => e.preventDefault()}
      style={[styles.trigger, { width: size, height: size }]}
    >
      <Keycap ref={capRef} pressed={pressed}>
        <text
          x="130" y="118"
          style={{ fontFamily: FONT.display, fontWeight: 900, fontStretch: '62%', fontSize: 64 }}
        >
          FIRE
        </text>
        <text x="130" y="150" style={{ fontFamily: FONT.mono, fontWeight: 600, fontSize: 19 }}>{action}</text>
      </Keycap>
    </View>
  );
}

const styles = StyleSheet.create({
  trigger: { cursor: 'pointer', borderRadius: 60, filter: 'drop-shadow(0 18px 22px rgba(20, 20, 20, .28))' },
});

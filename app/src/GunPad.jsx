import { Pressable, StyleSheet, Text, View } from 'react-native';
import { GunArt } from './GunArt.jsx';
import { GUNS } from './guns.js';
import { C, FONT, ON, ON2 } from './theme.js';

export const PAD_KEYS = ['1', '2', '3', '4', '5', '6', '7', '8', '9', '0', '-', '='];

export function GunPad({ selected, onSelect, columns, compact, showKeys }) {
  return (
    <View style={styles.pad} accessibilityRole="radiogroup" accessibilityLabel="Guns">
      {GUNS.map((gun, i) => {
        const on = gun.id === selected;
        const text = on ? ON[gun.color] : C.ink;
        return (
          <View key={gun.id} dataSet={{ enter: 'pad' }} style={[styles.cell, { width: `${100 / columns}%` }]}>
            <Pressable
              accessibilityRole="radio"
              aria-checked={on}
              accessibilityLabel={gun.name}
              onPress={() => onSelect(gun.id)}
              style={({ pressed }) => [
                styles.key,
                { backgroundColor: on ? C[gun.color] : C.cap },
                { boxShadow: `inset 0 -6px 0 ${on ? 'rgba(20,20,20,.22)' : C.capShade}` },
                compact && styles.keyCompact,
                (on || pressed) && (compact ? styles.keyDownCompact : styles.keyDown),
              ]}
            >
              {showKeys && <Text style={[styles.shortcut, { color: text }]}>{PAD_KEYS[i]}</Text>}
              <View style={styles.art}>
                <GunArt gun={gun} ink={text} accent={on ? ON2[gun.color] : C[gun.color]} />
              </View>
              <Text numberOfLines={1} style={[styles.name, { color: text }, compact && { fontSize: 15 }]}>{gun.name}</Text>
            </Pressable>
          </View>
        );
      })}
    </View>
  );
}

const styles = StyleSheet.create({
  pad: { flexDirection: 'row', flexWrap: 'wrap', margin: -5 },
  cell: { padding: 5 },
  key: {
    height: 92,
    paddingTop: 12,
    paddingBottom: 13,
    paddingHorizontal: 8,
    borderWidth: 3,
    borderBottomWidth: 9,
    borderColor: C.ink,
    borderRadius: 18,
    alignItems: 'center',
    justifyContent: 'space-between',
    transitionProperty: 'transform, background-color',
    transitionDuration: '90ms',
  },
  keyDown: { borderBottomWidth: 4, transform: [{ translateY: 5 }], height: 87, marginBottom: 5 },
  keyCompact: { height: 76, paddingTop: 9, paddingBottom: 10, paddingHorizontal: 4, borderBottomWidth: 8 },
  keyDownCompact: { borderBottomWidth: 4, transform: [{ translateY: 4 }], height: 72, marginBottom: 4 },
  art: { width: '100%', flex: 1, minHeight: 0, paddingHorizontal: 4, paddingBottom: 6 },
  name: {
    fontFamily: FONT.display, fontStretch: '70%', fontWeight: '800', fontSize: 17, lineHeight: 18,
  },
  shortcut: {
    position: 'absolute', top: 6, left: 9, fontFamily: FONT.mono, fontSize: 11, opacity: 0.75,
  },
});

import { Pressable, StyleSheet, Text, View } from 'react-native';
import { C, FONT, THEMES } from './theme.js';

/** One key per theme, painted in that theme's own colours. */
export function ThemePicker({ value, onChange, columns }) {
  return (
    <View style={styles.section}>
      <Text accessibilityRole="header" aria-level={2} style={styles.title}>COLOUR THEME</Text>
      <View style={styles.grid} accessibilityRole="radiogroup" accessibilityLabel="Colour theme">
        {THEMES.map((theme) => {
          const on = theme.id === value;
          return (
            <View key={theme.id} style={{ width: `${100 / columns}%`, padding: 6 }}>
              <Pressable
                accessibilityRole="radio"
                aria-checked={on}
                accessibilityLabel={theme.name}
                onPress={() => onChange(theme.id)}
                style={[
                  styles.key,
                  { backgroundColor: theme.paper, borderColor: theme.ink },
                  { boxShadow: on ? `0 0 0 3px ${C.paper}, 0 0 0 6px ${C.main}` : `0 0 0 1px ${C.line}` },
                ]}
              >
                <View style={styles.dots}>
                  {[theme.main, theme.cap, theme.ink].map((color, i) => (
                    <View key={i} style={[styles.dot, { backgroundColor: color, borderColor: theme.ink }]} />
                  ))}
                </View>
                <Text style={[styles.name, { color: theme.ink }]}>{theme.name}</Text>
              </Pressable>
            </View>
          );
        })}
      </View>
    </View>
  );
}

const styles = StyleSheet.create({
  section: { borderTopWidth: 3, borderTopColor: C.ink, paddingTop: 24, gap: 12 },
  title: {
    fontFamily: FONT.display, fontStretch: '62%', fontWeight: '900', fontSize: 44, lineHeight: 44, color: C.ink,
  },
  grid: { flexDirection: 'row', flexWrap: 'wrap', margin: -6 },
  key: {
    height: 84, borderWidth: 3, borderBottomWidth: 8, borderRadius: 18, alignItems: 'center',
    justifyContent: 'center', gap: 8,
  },
  dots: { flexDirection: 'row', gap: 5 },
  dot: { width: 16, height: 16, borderRadius: 8, borderWidth: 2 },
  name: { fontFamily: FONT.display, fontStretch: '70%', fontWeight: '800', fontSize: 17, lineHeight: 18 },
});

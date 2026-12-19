import { useEffect, useState } from 'react';
import { StyleSheet, Text, View } from 'react-native';
import { call } from './api.js';
import { Button, Message, TextField } from './controls.jsx';
import { GUNS, MODE_LABELS } from './guns.js';
import { useSaved } from './hooks.js';
import { C, FONT } from './theme.js';
import { applyTiming, isChanged, sameSetup } from './timing.js';

const tidy = (name) => name.trim().replace(/\s+/g, ' ');
const byName = (a, b) => a.name.localeCompare(b.name);

function describe({ timing, mode }) {
  const changed = GUNS.filter((gun) => isChanged(gun, applyTiming(gun, timing[gun.id]))).length;
  const guns = changed === 0 ? 'Built-in timing' : `${changed} ${changed === 1 ? 'gun' : 'guns'} changed`;
  return `${guns} · ${MODE_LABELS[mode]}`;
}

/** Save the timing of all 12 guns under a name, and load it back on any device. */
export function Setups({ timing, mode, onLoad, onSignedOut }) {
  // Kept on the device too, so saved setups still load without internet.
  const [setups, setSetups] = useSaved('setups', []);
  const [lastName, setLastName] = useSaved('setup', '');
  const [name, setName] = useState(lastName);
  const [busy, setBusy] = useState(false);
  const [message, setMessage] = useState(null);
  const [asking, setAsking] = useState(null);

  const current = { timing, mode };
  const sameName = setups.find((s) => s.name.toLowerCase() === tidy(name).toLowerCase());
  const nothingToLose = sameSetup(current, { timing: {}, mode }) || setups.some((s) => sameSetup(current, s.data));

  const run = async (work) => {
    setBusy(true);
    setMessage(null);
    try {
      await work();
    } catch (err) {
      if (err.status === 401) onSignedOut();
      else setMessage({ text: err.message, bad: true });
    } finally {
      setBusy(false);
    }
  };
  const refresh = async () => setSetups((await call('GET', '/api/setups')).setups);

  useEffect(() => { run(refresh); }, []); // eslint-disable-line react-hooks/exhaustive-deps

  const save = () => run(async () => {
    if (!tidy(name)) throw new Error('Type a name for this setup first.');
    try {
      const { setup } = await call('POST', '/api/setups', { name, data: current, replace: !!sameName });
      setSetups([...setups.filter((s) => s.id !== setup.id), setup].sort(byName));
      setName(setup.name);
      setLastName(setup.name);
      setMessage({ text: `Saved ${setup.name}.` });
    } catch (err) {
      // The name was used on another device. Show that setup, so the button changes to Replace.
      if (err.status === 409) await refresh();
      throw err;
    }
  });

  const load = (setup) => {
    onLoad(setup.data);
    setName(setup.name);
    setLastName(setup.name);
    setAsking(null);
    setMessage({ text: `${setup.name} is loaded.` });
  };

  const remove = (setup) => run(async () => {
    await call('DELETE', `/api/setups?id=${setup.id}`);
    setSetups(setups.filter((s) => s.id !== setup.id));
    setAsking(null);
    setMessage({ text: `Deleted ${setup.name}.` });
  });

  return (
    <View style={styles.section}>
      <Text accessibilityRole="header" aria-level={2} style={styles.title}>SETUPS</Text>
      <form className="save-row" onSubmit={(e) => { e.preventDefault(); if (!busy) save(); }}>
        <TextField id="setup-name" label="Setup name" type="text" autoComplete="off" maxLength={40} value={name} onChange={setName} />
        <Button title={sameName ? 'Replace' : 'Save'} disabled={busy} onPress={save} />
      </form>
      <Text style={styles.soft}>
        {sameName
          ? `Replace changes ${sameName.name} to the timing you have now.`
          : 'Saves the timing of all 12 guns and the fire mode.'}
      </Text>
      {message && <Message {...message} />}

      {setups.length > 0 && (
        <View accessibilityRole="list" style={styles.list}>
          {setups.map((setup) => {
            const ask = asking?.id === setup.id ? asking.what : null;
            return (
              <View key={setup.id} accessibilityRole="listitem" style={styles.item}>
                <View style={styles.itemText}>
                  <Text style={styles.itemName}>{setup.name}</Text>
                  <Text style={styles.soft}>
                    {ask === 'delete' ? 'Delete this setup for good?'
                      : ask === 'load' ? 'The timing you have now is not saved. Load anyway?'
                      : describe(setup.data)}
                  </Text>
                </View>
                <View style={styles.itemButtons}>
                  {ask ? (
                    <>
                      <Button
                        tight title={ask === 'delete' ? 'Delete' : 'Load'} disabled={busy}
                        onPress={() => (ask === 'delete' ? remove(setup) : load(setup))}
                      />
                      <Button quiet tight title="Cancel" onPress={() => setAsking(null)} />
                    </>
                  ) : (
                    <>
                      {sameSetup(current, setup.data)
                        ? <Text style={styles.inUse}>In use</Text>
                        : (
                          <Button
                            quiet tight title="Load" label={`Load ${setup.name}`}
                            onPress={() => (nothingToLose ? load(setup) : setAsking({ id: setup.id, what: 'load' }))}
                          />
                        )}
                      <Button
                        quiet tight title="Delete" label={`Delete ${setup.name}`}
                        onPress={() => setAsking({ id: setup.id, what: 'delete' })}
                      />
                    </>
                  )}
                </View>
              </View>
            );
          })}
        </View>
      )}
    </View>
  );
}

const styles = StyleSheet.create({
  section: { borderTopWidth: 3, borderTopColor: C.ink, paddingTop: 24, gap: 12 },
  title: {
    fontFamily: FONT.display, fontStretch: '62%', fontWeight: '900', fontSize: 44, lineHeight: 44, color: C.ink,
  },
  soft: { fontFamily: FONT.sans, fontSize: 14, lineHeight: 20, color: C.soft },
  list: { marginTop: 4 },
  item: {
    flexDirection: 'row', flexWrap: 'wrap', alignItems: 'center', justifyContent: 'space-between', gap: 12,
    paddingVertical: 14, borderTopWidth: 1, borderTopColor: C.line,
  },
  itemText: { flexGrow: 1, flexShrink: 1, flexBasis: 160, minWidth: 0 },
  itemName: { fontFamily: FONT.sans, fontWeight: '700', fontSize: 17, lineHeight: 24, color: C.ink, overflowWrap: 'anywhere' },
  itemButtons: { flexDirection: 'row', alignItems: 'center', gap: 8, minHeight: 44 },
  inUse: { fontFamily: FONT.sans, fontWeight: '600', fontSize: 15, color: C.good, paddingHorizontal: 12 },
});

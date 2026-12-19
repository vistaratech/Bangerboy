import '@fontsource-variable/archivo/wdth.css';
import '@fontsource-variable/inter';
import '@fontsource-variable/jetbrains-mono';
import './global.css';
import { AppRegistry } from 'react-native';
import Root from './Root.jsx';
import { applyTheme } from './theme.js';

// Before the first paint, so the app never flashes in the wrong colours.
try {
  applyTheme(JSON.parse(localStorage.getItem('bangerboy.theme')));
} catch {
  applyTheme(null);
}

AppRegistry.registerComponent('Bangerboy', () => Root);
AppRegistry.runApplication('Bangerboy', { rootTag: document.getElementById('root') });

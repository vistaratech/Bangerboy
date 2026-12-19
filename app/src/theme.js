// Colours are CSS variables, so changing the theme repaints the whole app at once.

export const CREAM = '#FEF5E1';
export const DARK = '#141414';

const light = {
  dark: false,
  field: '#FFFFFF',
  onMain: CREAM,
  alert: '#A82512',
  good: '#1B6E45',
  red: '#ED4027', amber: '#FEB31D', blue: '#154586', green: '#1F7A4D',
  focus: '#154586',
};
// Brighter blue and green, so the guns stay easy to see on a dark page.
const dark = {
  dark: true,
  capShade: 'rgba(0, 0, 0, .38)',
  onMain: CREAM,
  alert: '#FF8E78',
  good: '#62C994',
  red: '#E03A22', amber: '#FEB31D', blue: '#2F6FD0', green: '#267F51',
  focus: '#FEB31D',
};

// paper: page. cap: top of a key. ink: text and outlines. bar: strip at the top. main: main buttons.
export const THEMES = [
  {
    ...light, id: 'ivory', name: 'Ivory',
    paper: '#FEF5E1', paper2: '#F4E9D0', cap: '#FEF5E1', capShade: '#F4E9D0', ink: '#141414',
    soft: 'rgba(20, 20, 20, .66)', line: 'rgba(20, 20, 20, .14)', bar: '#141414',
    main: '#ED4027', mainHover: '#C9321C',
  },
  {
    ...light, id: 'ocean', name: 'Ocean',
    paper: '#E2F0F7', paper2: '#CCE2EE', cap: '#F5FBFE', capShade: '#CCE2EE', ink: '#0B2234',
    soft: 'rgba(11, 34, 52, .72)', line: 'rgba(11, 34, 52, .16)', bar: '#0B2234',
    main: '#1463B0', mainHover: '#0F4F8E',
  },
  {
    ...light, id: 'army', name: 'Army',
    paper: '#E9E7D2', paper2: '#D8D5B8', cap: '#F6F5E8', capShade: '#D8D5B8', ink: '#1F2519',
    soft: 'rgba(31, 37, 25, .74)', line: 'rgba(31, 37, 25, .18)', bar: '#1F2519',
    main: '#4C692B', mainHover: '#3B5320',
  },
  {
    ...light, id: 'rose', name: 'Rose',
    paper: '#FFE9EF', paper2: '#F9D2DD', cap: '#FFF7F9', capShade: '#F9D2DD', ink: '#2B0F1A',
    soft: 'rgba(43, 15, 26, .72)', line: 'rgba(43, 15, 26, .16)', bar: '#2B0F1A',
    main: '#C81E5B', mainHover: '#A31549',
  },
  {
    ...dark, id: 'night', name: 'Night',
    paper: '#191816', paper2: '#2B2925', cap: '#2B2925', field: '#24221F', ink: '#FEF5E1',
    soft: 'rgba(254, 245, 225, .72)', line: 'rgba(254, 245, 225, .2)', bar: '#000000',
    main: '#CF3019', mainHover: '#B32712',
  },
  {
    ...dark, id: 'midnight', name: 'Midnight',
    paper: '#101930', paper2: '#1E2B4B', cap: '#1E2B4B', field: '#18233F', ink: '#F3EFE2',
    soft: 'rgba(243, 239, 226, .74)', line: 'rgba(243, 239, 226, .2)', bar: '#070C18',
    main: '#FEB31D', mainHover: '#E89E08', onMain: DARK,
  },
];

const COLORS = [
  'paper', 'paper2', 'cap', 'capShade', 'field', 'ink', 'soft', 'line', 'bar', 'main', 'mainHover', 'onMain',
  'alert', 'good', 'red', 'amber', 'blue', 'green', 'focus',
];

export const C = Object.fromEntries(COLORS.map((name) => [name, `var(--${name})`]));

export function applyTheme(id) {
  const theme = THEMES.find((t) => t.id === id) ?? THEMES[0];
  const { style } = document.documentElement;
  for (const name of COLORS) style.setProperty(`--${name}`, theme[name]);
  style.colorScheme = theme.dark ? 'dark' : 'light';
  document.querySelector('meta[name="theme-color"]')?.setAttribute('content', theme.bar);
}

export const FONT = {
  display: '"Archivo Variable", "Arial Narrow", sans-serif',
  sans: '"Inter Variable", "Helvetica Neue", Arial, sans-serif',
  mono: '"JetBrains Mono Variable", Menlo, monospace',
};

// What to draw on top of each gun colour, and the second colour next to it.
export const ON = { red: CREAM, blue: CREAM, green: CREAM, amber: DARK };
export const ON2 = { red: DARK, blue: DARK, green: DARK, amber: CREAM };

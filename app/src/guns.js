// The 12 guns. `periodMs` is the time between shots; `onMs` is how long the relay stays on for
// each shot. Both are sent to the ESP32, which runs the relay with exactly these numbers.
// Sound file: public/sounds/<id>.wav
//
// Pixel art: "#" ink, "a" accent colour, "." empty. `muzzle` is the row the flash comes out of.

const AUTO = ['auto', 'burst', 'single'];
const SEMI = ['single', 'burst'];
const BOLT = ['single'];

export const MODE_LABELS = { auto: 'Auto', burst: 'Burst', single: 'Single' };

export const GUNS = [
  {
    id: 'ak47', name: 'AK-47', kind: 'Assault rifle', color: 'red',
    modes: AUTO, periodMs: 100, onMs: 50, mag: 30, muzzle: 3,
    art: [
      '.........########.............',
      '........##########........#...',
      'aa.....###########aaaaa...#...',
      'aaaaaa########################',
      'aaaaaaa###########aaaaa.......',
      'aaaa....aa.##.###.............',
      'aa.....aa...#.####............',
      '......aa......####............',
      '...............####...........',
      '................####..........',
    ],
  },
  {
    id: 'm416', name: 'M416', kind: 'Assault rifle', color: 'blue',
    modes: AUTO, periodMs: 86, onMs: 40, mag: 30, muzzle: 3,
    art: [
      '..........######..............',
      '...........####...............',
      '.......################..#....',
      '####.#########aaaaaaaaa#######',
      '##############aaaaaaaaa.......',
      '####....##.#.###..##..........',
      '###....##..#.###..##..........',
      '.......##....####.............',
      '..............###.............',
    ],
  },
  {
    id: 'scarl', name: 'SCAR-L', kind: 'Assault rifle', color: 'amber',
    modes: AUTO, periodMs: 96, onMs: 44, mag: 30, muzzle: 3,
    art: [
      '........#...........#.........',
      '.......#################......',
      '.###..aaaaaaaaaaaaaaaaaa..#...',
      '#####aaaaaaaaaaaaaaaaaa#######',
      '#######aaaaaaaaaaaaaaaa.......',
      '#####...##.##.###.............',
      '.###...##...#.###.............',
      '......##......####............',
      '..............####............',
    ],
  },
  {
    id: 'groza', name: 'GROZA', kind: 'Bullpup rifle', color: 'green',
    modes: AUTO, periodMs: 80, onMs: 40, mag: 30, muzzle: 4,
    art: [
      '..........#########...........',
      '.........##.......##..........',
      '##..#################.........',
      '#####################aa.......',
      '##############################',
      '####.####aaaaaaaaaaaaa########',
      '###..####...##.#..##..........',
      '......####..##....##..........',
      '.......####.##................',
      '........###...................',
    ],
  },
  {
    id: 'm249', name: 'M249', kind: 'Machine gun', color: 'red',
    modes: AUTO, periodMs: 75, onMs: 37, mag: 100, muzzle: 3,
    art: [
      '..............####............',
      '..........#######..#.....#....',
      '####.##################..#....',
      '##############################',
      '##############aaaaa####.......',
      '####....#.aaaaaaa....##.......',
      '##.....##.aaaaaaa...#..#......',
      '......##..aaaaaaa..#....#.....',
      '..........aaaaaaa.#......#....',
    ],
  },
  {
    id: 'uzi', name: 'UZI', kind: 'Machine pistol', color: 'amber',
    modes: AUTO, periodMs: 48, onMs: 24, mag: 25, muzzle: 2,
    art: [
      '......#.....##.....#..',
      '.....################.',
      '.....#################',
      '#######aaaaaaaaaaaa...',
      '#....######..##.......',
      '#.....####.#..#.......',
      '##....####..##........',
      '......####............',
      '......aaaa............',
      '......aaaa............',
      '......aaaa............',
    ],
  },
  {
    id: 'vector', name: 'VECTOR', kind: 'Submachine gun', color: 'blue',
    modes: AUTO, periodMs: 55, onMs: 26, mag: 19, muzzle: 4,
    art: [
      '.........######...........',
      '..........####............',
      '......################....',
      '###..###################..',
      '##########################',
      '#.#....####aaaaaaaaa......',
      '#.#....###.#.aaaaaaa......',
      '###...###..##..aaaaa......',
      '......##.......###........',
      '...............###........',
      '...............###........',
    ],
  },
  {
    id: 'ump45', name: 'UMP45', kind: 'Submachine gun', color: 'green',
    modes: AUTO, periodMs: 92, onMs: 42, mag: 25, muzzle: 3,
    art: [
      '.......#............#.....',
      '......################....',
      '####.#################....',
      '#..#####aaaaaaaaaaa#######',
      '#..######aaaaaaaaaa.......',
      '#.#....###.#.###..........',
      '##....###..#.###..........',
      '......##.....###..........',
      '.............###..........',
      '.............###..........',
    ],
  },
  {
    id: 'awm', name: 'AWM', kind: 'Sniper rifle', color: 'green',
    modes: BOLT, periodMs: 1300, onMs: 180, mag: 5, muzzle: 4,
    art: [
      '..........###......###..............',
      '..........############..............',
      '............#....#..................',
      '..aaa.....#############.............',
      'aaaaaaaaaa##########################',
      'aaaaaaaaaaaaaaaaaaaaaaaa............',
      'aaaa...aaaa..#.###..................',
      'aaa....aaa...#.###..................',
    ],
  },
  {
    id: 'kar98k', name: 'KAR98K', kind: 'Bolt-action rifle', color: 'amber',
    modes: BOLT, periodMs: 1250, onMs: 150, mag: 5, muzzle: 2,
    art: [
      '..............................#.....',
      '...........#####..............##....',
      '.........###########################',
      'aaa...aaaaaaaaaaaaaaaaaaaaaaaa......',
      'aaaaaaaaaaaaaaaaaaaaaaaaaaaaa.......',
      'aaaaaaaaa..#.#......................',
      'aaaaaa.....##.......................',
      'aaa.................................',
    ],
  },
  {
    id: 'deagle', name: 'DEAGLE', kind: 'Pistol', color: 'red',
    modes: SEMI, periodMs: 250, onMs: 90, mag: 7, muzzle: 2,
    art: [
      '.#................#.',
      '####################',
      '####################',
      '####.#.#############',
      '.#################..',
      '..#####..#..........',
      '..aaaa#.#.#.........',
      '.aaaaa..##..........',
      '.aaaaa..............',
      'aaaaa...............',
      'aaaaa...............',
      '######..............',
    ],
  },
  {
    id: 's12k', name: 'S12K', kind: 'Shotgun', color: 'blue',
    modes: SEMI, periodMs: 250, onMs: 130, mag: 5, muzzle: 2,
    art: [
      '............................#.',
      '..........########..........##',
      '........######################',
      '####.##############aaaaaa.....',
      '###################aaaaaa.....',
      '#####...##.#.#####............',
      '###....##..#.#####............',
      '......##.....#####............',
      '.............######...........',
    ],
  },
];

export const shotsFor = (gun, mode) => (mode === 'auto' ? gun.mag : mode === 'burst' ? 3 : 1);

export const modeFor = (gun, preferred) =>
  gun.modes.includes(preferred) ? preferred : gun.modes[0];

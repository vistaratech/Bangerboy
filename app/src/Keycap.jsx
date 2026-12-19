import { C, DARK } from './theme.js';

// Where the browser can, the sides and the top move together instead of jumping.
const SIDE = { transition: 'd 80ms ease-out' };

/** The keycap drawing. `children` go on its top face, centred on x = 130. */
export function Keycap({ ref, pressed, children }) {
  // The sides of the keycap get shorter as the top goes down.
  const down = pressed ? 22 : 0;
  return (
    <svg ref={ref} viewBox="0 0 260 260" width="100%" height="100%" aria-hidden="true">
      <defs>
        <clipPath id="cap"><rect x="18" y="18" width="224" height="224" rx="50" /></clipPath>
      </defs>
      <g transform="rotate(-8 130 130)" stroke={C.ink} strokeWidth="8" strokeLinejoin="round">
        <g clipPath="url(#cap)">
          <path d={`M0 0H260L206 ${34 + down}H54Z`} fill={C.cap} style={SIDE} />
          <path d={`M0 0L54 ${34 + down}V${174 + down}L0 260Z`} fill={C.red} style={SIDE} />
          <path d={`M260 0L206 ${34 + down}V${174 + down}L260 260Z`} fill={C.amber} style={SIDE} />
          <path d={`M0 260L54 ${174 + down}H206L260 260Z`} fill={C.blue} style={SIDE} />
        </g>
        <rect x="18" y="18" width="224" height="224" rx="50" fill="none" />
        <g style={{ transform: `translateY(${down}px)`, transition: 'transform 80ms ease-out' }}>
          <rect x="50" y="28" width="160" height="156" rx="34" fill={pressed ? C.amber : C.cap} />
          <g fill={pressed ? DARK : C.ink} stroke="none" textAnchor="middle">{children}</g>
        </g>
      </g>
    </svg>
  );
}

import { useLayoutEffect, useRef } from 'react';
import { C } from './theme.js';

const LAYERS = [C.blue, C.red, C.amber, C.paper];
const STAGGER_MS = 85;
const GROW_MS = 480;

/**
 * Keycap colours burst out of the sign-in key until they fill the screen. The last one is the
 * colour of the app's page, so the app can appear underneath without a cut.
 */
export function Burst({ x, y, size, onCovered }) {
  const layers = useRef(null);

  useLayoutEffect(() => {
    const farthest = Math.hypot(
      Math.max(x, window.innerWidth - x),
      Math.max(y, window.innerHeight - y),
    );
    const full = (farthest * 2.1) / size;
    [...layers.current.children].forEach((el, i) => {
      el.animate(
        [{ transform: 'rotate(-8deg) scale(0)' }, { transform: `rotate(-8deg) scale(${full})` }],
        { duration: GROW_MS, delay: i * STAGGER_MS, easing: 'cubic-bezier(.6, 0, .2, 1)', fill: 'both' },
      );
    });
    const timer = setTimeout(onCovered, GROW_MS + (LAYERS.length - 1) * STAGGER_MS);
    return () => clearTimeout(timer);
  }, [x, y, size, onCovered]);

  return (
    <div ref={layers} aria-hidden="true" style={{ position: 'fixed', inset: 0, overflow: 'hidden', zIndex: 10 }}>
      {LAYERS.map((color) => (
        <div
          key={color}
          style={{
            position: 'absolute', left: x - size / 2, top: y - size / 2, width: size, height: size,
            borderRadius: '22%', background: color, transform: 'scale(0)',
          }}
        />
      ))}
    </div>
  );
}

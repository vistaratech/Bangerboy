import { useMemo, useRef } from 'react';
import { useShotAnimation } from './hooks.js';

const FLASH = ['..f....', 'f..f...', '.fff.f.', 'fffffff', '.fff.f.', 'f..f...', '..f....'];
const FLASH_FRAMES = [{ opacity: 1 }, { opacity: 1, offset: 0.6 }, { opacity: 0 }];
const KICK_FRAMES = [{ transform: 'translateX(-1px)' }, { transform: 'none' }];

const toPath = (rows, char) =>
  rows
    .flatMap((row, y) =>
      [...row.matchAll(new RegExp(`${char}+`, 'g'))].map(
        ({ 0: run, index }) => `M${index} ${y}h${run.length}v1h-${run.length}z`,
      ),
    )
    .join('');

const FLASH_PATH = toPath(FLASH, 'f');

/** Small pixel gun for the pad. */
export function GunArt({ gun, ink, accent }) {
  const [main, trim] = useMemo(() => [toPath(gun.art, '#'), toPath(gun.art, 'a')], [gun]);
  return (
    <svg
      viewBox={`0 0 ${gun.art[0].length} ${gun.art.length}`}
      width="100%" height="100%" shapeRendering="crispEdges" aria-hidden="true"
    >
      <path d={main} fill={ink} />
      <path d={trim} fill={accent} />
    </svg>
  );
}

/** Large pixel gun that kicks back and flashes on every shot. */
export function GunStage({ gun, ink, accent, flash }) {
  const gunRef = useRef(null);
  const flashRef = useRef(null);
  useShotAnimation(gunRef, KICK_FRAMES, Math.min(gun.periodMs, 160));
  useShotAnimation(flashRef, FLASH_FRAMES, Math.min(gun.periodMs * 0.8, 90));

  const [main, trim] = useMemo(() => [toPath(gun.art, '#'), toPath(gun.art, 'a')], [gun]);
  const width = gun.art[0].length;
  return (
    <svg
      viewBox={`-2 -1.5 ${width + 11} ${gun.art.length + 3}`}
      width="100%" height="100%" shapeRendering="crispEdges" aria-hidden="true"
    >
      <g ref={gunRef}>
        <path d={main} fill={ink} />
        <path d={trim} fill={accent} />
      </g>
      <g transform={`translate(${width + 1} ${gun.muzzle - 3})`}>
        <path ref={flashRef} d={FLASH_PATH} fill={flash} opacity="0" />
      </g>
    </svg>
  );
}

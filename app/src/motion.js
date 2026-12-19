// Page animations. All of them are skipped when the device asks for less motion.

export const calm = window.matchMedia('(prefers-reduced-motion: reduce)');

const SPRING = 'cubic-bezier(.2, 1.4, .4, 1)';
const GLIDE = 'cubic-bezier(.16, 1, .3, 1)';

function play(el, frames, options) {
  if (el && !calm.matches) el.animate(frames, { easing: GLIDE, fill: 'backwards', ...options });
}

/** The sign-in key hops once when both boxes are filled, to say it is ready to press. */
export const hop = (el) =>
  play(el, [
    { transform: 'none' },
    { transform: 'translateY(-16px) rotate(5deg) scale(1.04)', offset: 0.4 },
    { transform: 'none' },
  ], { duration: 420, easing: 'ease-in-out' });

/** Wrong password: the key shakes its head. */
export const shakeNo = (el) =>
  play(el, [0, -14, 12, -9, 6, -3, 0].map((x) => ({ transform: `translateX(${x}px)` })), {
    duration: 420, easing: 'linear',
  });

export const dropIn = (el, delay = 0) =>
  play(el, [
    { transform: 'translateY(-70px) rotate(14deg) scale(1.2)', opacity: 0 },
    { transform: 'none', opacity: 1 },
  ], { duration: 560, delay, easing: SPRING });

export const riseIn = (el, delay = 0) =>
  play(el, [{ transform: 'translateY(28px)', opacity: 0 }, { transform: 'none', opacity: 1 }], {
    duration: 480, delay,
  });

/** The main page builds itself: bar, gun, name, fire key, then the 12 keys one by one. */
export function buildPage(page) {
  const each = (name, run) => page.querySelectorAll(`[data-enter="${name}"]`).forEach(run);
  each('bar', (el) => play(el, [{ transform: 'translateY(-100%)' }, { transform: 'none' }], { duration: 360 }));
  each('rise', (el, i) => riseIn(el, 60 + i * 60));
  each('stage', (el) => {
    play(el, [{ transform: 'scale(.9)', opacity: 0 }, { transform: 'none', opacity: 1 }], { duration: 420, delay: 80 });
    play(el.firstElementChild, [{ transform: 'translateX(-110%)' }, { transform: 'none' }], { duration: 620, delay: 180 });
  });
  each('key', (el) => dropIn(el, 260));
  each('pad', (el, i) =>
    play(el, [{ transform: 'translateY(24px) scale(.6)', opacity: 0 }, { transform: 'none', opacity: 1 }], {
      duration: 380, delay: 380 + i * 40, easing: SPRING,
    }));
}

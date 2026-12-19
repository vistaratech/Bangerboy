"""Build the 12 gun shots in public/sounds. Run: python tools/make_sounds.py

Each shot is layered the way a real one is heard: the supersonic crack, the muzzle blast
(a Friedlander pressure wave plus noise), a low thump, the bolt moving, and the outdoor echo.
The blast always starts at sample 0, so the relay and the sound can line up.

To use a real recording instead, replace public/sounds/<id>.wav and trim the silence
before the bang.
"""
from pathlib import Path

import numpy as np
from scipy.io import wavfile
from scipy.signal import butter, fftconvolve, sosfilt

SR = 44100
OUT = Path(__file__).resolve().parent.parent / "public" / "sounds"

# crack: level, decay ms | blast: centre Hz, width (octaves), decay ms, level | wave: Friedlander ms
# thump: from Hz, to Hz, decay ms, level | drive: saturation | echo: level, seconds, brightness Hz
# mech: list of (time ms, ring Hz, decay ms, level)
GUNS = {
    "ak47":   dict(crack=(0.75, 5), blast=(720, 2.6, 62, 1.00), wave=2.6, thump=(170, 52, 95, 1.00), drive=3.4,
                   echo=(0.34, 1.10, 2600), dur=1.5, mech=[(34, 1900, 9, .16), (62, 2700, 7, .13)]),
    "m416":   dict(crack=(0.95, 4), blast=(1150, 2.4, 46, 0.95), wave=1.8, thump=(190, 66, 66, 0.72), drive=3.0,
                   echo=(0.28, 0.95, 3400), dur=1.3, mech=[(28, 3100, 6, .15), (52, 3900, 5, .12)]),
    "scarl":  dict(crack=(0.80, 5), blast=(900, 2.3, 54, 0.95), wave=2.2, thump=(160, 58, 82, 0.90), drive=2.8,
                   echo=(0.30, 1.00, 2800), dur=1.35, mech=[(32, 2400, 8, .17), (60, 3200, 6, .12)]),
    "groza":  dict(crack=(0.50, 4), blast=(560, 2.2, 50, 1.00), wave=2.8, thump=(150, 48, 88, 1.10), drive=3.6,
                   echo=(0.22, 0.80, 1900), dur=1.15, mech=[(26, 1700, 8, .20), (48, 2300, 6, .15)]),
    "m249":   dict(crack=(0.85, 5), blast=(820, 2.7, 58, 1.00), wave=2.4, thump=(165, 55, 80, 0.95), drive=3.8,
                   echo=(0.36, 1.20, 2700), dur=1.5, mech=[(20, 2100, 10, .24), (41, 3500, 8, .20), (58, 2800, 7, .14)]),
    "uzi":    dict(crack=(0.45, 3), blast=(1350, 2.0, 30, 0.95), wave=1.2, thump=(230, 95, 40, 0.60), drive=2.4,
                   echo=(0.20, 0.60, 3000), dur=0.85, mech=[(14, 2600, 7, .28), (30, 1800, 7, .22)]),
    "vector": dict(crack=(0.30, 3), blast=(780, 1.8, 32, 0.95), wave=1.7, thump=(190, 72, 52, 0.85), drive=2.2,
                   echo=(0.16, 0.55, 2000), dur=0.8, mech=[(16, 3600, 5, .22), (33, 2900, 5, .18)]),
    "ump45":  dict(crack=(0.30, 4), blast=(620, 1.9, 44, 1.00), wave=2.2, thump=(165, 60, 70, 0.95), drive=2.3,
                   echo=(0.20, 0.70, 1900), dur=1.0, mech=[(30, 2000, 9, .26), (58, 2600, 8, .20)]),
    "awm":    dict(crack=(1.00, 8), blast=(520, 3.2, 130, 1.10), wave=4.4, thump=(140, 36, 190, 1.25), drive=4.6,
                   echo=(0.55, 2.40, 2100), dur=3.0,
                   mech=[(820, 1700, 16, .16), (900, 2400, 12, .14), (1180, 2100, 14, .16), (1260, 1500, 18, .20)]),
    "kar98k": dict(crack=(1.00, 6), blast=(760, 2.9, 100, 1.05), wave=3.4, thump=(155, 46, 130, 1.05), drive=3.8,
                   echo=(0.48, 1.90, 2600), dur=2.6,
                   mech=[(760, 2300, 14, .17), (840, 1600, 14, .15), (1100, 2700, 11, .16), (1180, 1800, 16, .20)]),
    "deagle": dict(crack=(0.70, 5), blast=(640, 2.4, 74, 1.10), wave=2.9, thump=(185, 54, 105, 1.15), drive=3.6,
                   echo=(0.36, 1.10, 2400), dur=1.5, mech=[(48, 2900, 9, .20), (88, 2200, 10, .18)]),
    "s12k":   dict(crack=(0.45, 9), blast=(440, 3.0, 105, 1.15), wave=4.0, thump=(135, 40, 150, 1.30), drive=4.2,
                   echo=(0.40, 1.40, 1800), dur=1.9, mech=[(70, 1500, 14, .26), (130, 2000, 12, .22)]),
}


def band(x, lo, hi, order=2):
    return sosfilt(butter(order, [max(lo, 20), min(hi, SR * 0.47)], "band", fs=SR, output="sos"), x)


def lowpass(x, hz, order=2):
    return sosfilt(butter(order, hz, "low", fs=SR, output="sos"), x)


def unit(x):
    return x / (np.max(np.abs(x)) + 1e-9)


def add(dst, src, at_ms, gain=1.0):
    i = int(at_ms * SR / 1000)
    n = min(len(src), len(dst) - i)
    if n > 0:
        dst[i:i + n] += src[:n] * gain


def make_shot(p, rng):
    n = int(p["dur"] * SR)
    t = np.arange(n) / SR
    ms = t * 1000
    dry = np.zeros(n)

    level, decay = p["crack"]
    crack = unit(band(rng.standard_normal(n), 2500, 15000) * np.exp(-ms / decay))
    dry += crack * level

    centre, octaves, decay, level = p["blast"]
    half = 2 ** (octaves / 2)
    noise = rng.standard_normal(n)
    # Bright at the bang, darker as it fades, as powder gas does.
    body = band(noise, centre / half, centre * half) * np.exp(-ms / decay)
    body += 0.9 * band(noise, centre, centre * half * 3) * np.exp(-ms / (decay * 0.5))
    dry += unit(body) * level * 1.6

    td = p["wave"]
    wave = (1 - ms / td) * np.exp(-ms / td)
    add(dry, wave, 0, 1.0)
    add(dry, lowpass(wave, 3000), td * 1.9, 0.45)  # ground reflection

    hi, lo, decay, level = p["thump"]
    freq = lo + (hi - lo) * np.exp(-ms / (decay * 0.35))
    dry += np.sin(2 * np.pi * np.cumsum(freq) / SR + 0.6) * np.exp(-ms / decay) * level * 0.55

    dry = np.tanh(dry * p["drive"] * 0.62)
    # Saturation flattens the decay, so shape it again to keep each shot separate in auto fire.
    hold = p["blast"][2] * 0.55
    dry *= 0.12 + 0.88 * np.exp(-np.maximum(ms - 4, 0) / hold)

    for at, ring, decay, level in p["mech"]:
        m = int(0.08 * SR)
        tm = np.arange(m) / SR
        env = np.exp(-tm * 1000 / decay)
        click = sum(g * np.sin(2 * np.pi * ring * k * tm + ph)
                    for k, g, ph in ((1, 1, 0), (1.53, .7, 1), (2.31, .5, 2), (3.17, .3, 3)))
        click = click * env + 0.8 * band(rng.standard_normal(m), ring * 0.8, ring * 3.5) * env
        add(dry, unit(click), at, level)

    level, seconds, bright = p["echo"]
    m = int(seconds * SR)
    te = np.arange(m) / SR
    tail = rng.standard_normal(m) * np.exp(-te * 6.9 / seconds) * np.minimum(te / 0.012, 1)
    ir = lowpass(tail, bright) * 0.6 + lowpass(tail, bright * 0.3) * 1.0
    for at, g in ((47, .8), (83, .55), (139, .42), (211, .28)):  # walls and trees
        if at / 1000 < seconds:
            add(ir, lowpass(rng.standard_normal(int(0.02 * SR)) * np.hanning(int(0.02 * SR)), bright), at, g)
    blast_only = dry.copy()
    blast_only[int(0.3 * SR):] = 0
    wet = unit(fftconvolve(blast_only, ir)[:n])

    out = dry + wet * level
    out = sosfilt(butter(2, 32, "high", fs=SR, output="sos"), out)
    fade = int(0.06 * SR)
    out[-fade:] *= np.linspace(1, 0, fade) ** 2
    return np.tanh(unit(out) * 1.35) / np.tanh(1.35) * 0.97


def main():
    OUT.mkdir(parents=True, exist_ok=True)
    for i, (name, p) in enumerate(GUNS.items()):
        shot = make_shot(p, np.random.default_rng(100 + i))
        wavfile.write(OUT / f"{name}.wav", SR, (shot * 32767).astype(np.int16))
        env = np.abs(shot)
        peak_ms = np.argmax(env) / SR * 1000
        first_ms = np.argmax(env > 0.3) / SR * 1000
        spec = np.abs(np.fft.rfft(shot)) ** 2
        freqs = np.fft.rfftfreq(len(shot), 1 / SR)
        phone = spec[freqs > 350].sum() / spec.sum()  # what a phone speaker can play
        r = lambda a, b: np.sqrt(np.mean(shot[int(a * SR / 1000):int(b * SR / 1000)] ** 2))
        print(f"{name:7s} onset {first_ms:4.1f} ms  peak {peak_ms:5.1f} ms  above 350 Hz {phone:4.0%}  "
              f"rms 0-30ms {r(0, 30):.2f}  60-90ms {r(60, 90):.2f}  300-400ms {r(300, 400):.3f}")


if __name__ == "__main__":
    main()

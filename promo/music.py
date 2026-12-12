"""Original instrumental score and transitions. All sounds synthesized at 48 kHz."""

from pathlib import Path

import numpy as np
from scipy.io.wavfile import write
from scipy.signal import butter, sosfilt, fftconvolve

rate = 48000
mix = np.zeros((24 * rate, 2))
rng = np.random.default_rng(19)
tau = 2 * np.pi


def clock(seconds):
    return np.arange(round(seconds * rate)) / rate


def add(at, wave, pan=0):
    i = round(rate * at)
    section = mix[i : i + len(wave)]
    section += wave[: len(section), None] * np.sqrt([1 - pan, 1 + pan])


def noise(t, band):
    filt = butter(2, band, btype="bandpass", fs=rate, output="sos")
    z = sosfilt(filt, rng.normal(size=len(t)))
    return z / z.std()


def note(at, midi, amp, pan, pad=False):
    t = clock(3.5 if pad else 2.7)
    f = 440 * 2 ** ((midi - 69) / 12)
    phase = tau * f * t
    if pad:
        wave = np.sin(phase * 0.997) + np.sin(phase * 1.003) + 0.34 * np.sin(phase * 2)
        wave *= np.sin(np.pi * t / 3.5) ** 1.7
    else:
        wave = np.sin(phase + 0.7 * np.exp(-14 * t) * np.sin(phase * 2))
        wave += 0.38 * np.sin(phase * 2.002) * np.exp(-3 * t) + 0.2 * np.sin(
            phase * 3.01
        ) * np.exp(-6 * t)
        wave *= (1 - np.exp(-340 * t)) * np.exp(-2.9 * t)
    add(at, amp * wave, pan)


# A rising four-note motif over D, B minor, G and A.
for j, (bass, chord) in enumerate(
    [
        (38, [50, 57, 64, 66]),
        (35, [47, 54, 62, 69]),
        (31, [43, 50, 59, 62]),
        (38, [50, 57, 64, 66]),
        (35, [47, 54, 62, 69]),
        (31, [43, 50, 59, 62]),
        (33, [45, 52, 61, 64]),
        (35, [47, 54, 62, 66]),
        (31, [43, 50, 59, 62]),
        (33, [45, 52, 59, 64]),
        (38, [50, 57, 64, 66]),
        (38, [50, 57, 62, 66]),
    ]
):
    start = j * 2
    for i, n in enumerate(chord):
        note(start, n, 0.052, (-1) ** i * 0.55, True)
    note(start, bass, 0.34, 0)
    if 2 <= j < 9:
        note(start + 1.25, bass + 12, 0.16, 0)
    for i, idx in enumerate([0, 1, 2, 1, 3, 2, 1, 2]):
        if (j in (0, 1, 7, 8, 10) and i % 2) or j == 11:
            continue
        note(
            start + i * 0.25,
            chord[idx] + 12,
            0.116 if i % 2 == 0 else 0.058,
            0.45 * np.sin(i * 2),
        )
for at, n in [
    (0, 74),
    (0.75, 76),
    (1, 78),
    (1.75, 81),
    (4.25, 79),
    (5, 78),
    (5.5, 74),
    (9.25, 81),
    (10, 83),
    (10.75, 79),
    (11.5, 74),
    (14.25, 86),
    (15, 81),
    (15.75, 78),
    (16.5, 79),
    (17, 74),
    (19.25, 76),
    (20, 78),
    (20.75, 81),
    (21, 86),
    (22, 74),
]:
    note(at, n, 0.145, 0)
for channel in range(2):
    t = clock(1.65)
    impulse = rng.normal(size=len(t)) * np.exp(-4 * t) * (t > 0.026)
    impulse /= np.linalg.norm(impulse)
    mix[:, channel] += 0.24 * fftconvolve(mix[:, channel], impulse)[: len(mix)]
    mix[18000:, channel] += 0.16 * mix[:-18000, 1 - channel]
for beat in range(8, 44):
    at = beat * 0.5
    if 14 <= at < 19 and beat % 4:
        continue
    if beat % 2 == 0:
        t = clock(0.53)
        add(
            at,
            0.48
            * np.sin(tau * (52 * t + 2.1 * (1 - np.exp(-33 * t))))
            * np.exp(-9 * t),
        )
    else:
        t = clock(0.19)
        add(
            at,
            (0.091 * noise(t, [600, 4500]) + 0.12 * np.sin(tau * 205 * t))
            * np.exp(-27 * t),
        )
    t = clock(0.1)
    add(at + 0.25, 0.05 * noise(t, [5500, 11200]) * np.exp(-45 * t), 0.36)
for at in [4, 9, 14, 19]:
    t = clock(1.2)
    for side in (-1, 1):
        add(
            at - 0.4,
            noise(t, [310, 1950]) * 0.051 * np.exp(-17 * (t - 0.61 + side * 0.1) ** 2),
            side * 0.8,
        )
t = clock(24)
mix *= np.minimum(1, (24 - t) / 1.75)[:, None] * np.minimum(1, t * 100)[:, None]
mix = np.tanh(1.55 * mix)
write(Path(__file__).with_name("score.wav"), rate, (mix * 28600).astype("int16"))

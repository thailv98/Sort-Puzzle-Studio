#!/usr/bin/env python3
"""Synthesises every sound in the game, so no third-party samples are involved.

Usage: python3 tools/generate_audio.py   (needs numpy and ffmpeg with libvorbis)
"""
import pathlib
import subprocess

import numpy as np

SR = 44100
OUT = pathlib.Path(__file__).resolve().parent.parent / "app/src/main/res/raw"


def t(seconds):
    return np.arange(int(SR * seconds)) / SR


def note(midi):
    return 440.0 * 2 ** ((midi - 69) / 12)


def mallet(freq, dur=0.6, bright=0.5):
    """Marimba-like tone: a fundamental plus fast-decaying inharmonic partials."""
    x = t(dur)
    tone = np.sin(2 * np.pi * freq * x) * np.exp(-6 * x)
    tone += bright * 0.4 * np.sin(2 * np.pi * freq * 3.93 * x) * np.exp(-22 * x)
    tone += bright * 0.15 * np.sin(2 * np.pi * freq * 9.2 * x) * np.exp(-45 * x)
    return tone * np.minimum(1, x * 400)


def pad(freq, dur):
    x = t(dur)
    env = np.minimum(1, x * 2.5) * np.minimum(1, (dur - x) * 2.5)
    return sum(np.sin(2 * np.pi * freq * d * x) for d in (0.997, 1.0, 1.003)) / 3 * env


def sweep(f0, f1, dur, decay=8):
    x = t(dur)
    freq = f0 * (f1 / f0) ** (x / dur)
    return np.sin(2 * np.pi * np.cumsum(freq) / SR) * np.exp(-decay * x) * np.minimum(1, x * 500)


def noise(dur, decay, smooth=8, seed=1):
    raw = np.random.default_rng(seed).normal(size=int(SR * dur))
    return np.convolve(raw, np.ones(smooth) / smooth, "same") * np.exp(-decay * t(dur))


def mix(length, *parts):
    out = np.zeros(int(SR * length))
    for start, sig, gain in parts:
        i = int(SR * start)
        sig = sig[: max(0, len(out) - i)]
        out[i : i + len(sig)] += sig * gain
    return out


def save(name, sig, peak, quality=4):
    sig = sig / np.max(np.abs(sig)) * peak
    pcm = (sig * 32767).astype("<i2").tobytes()
    subprocess.run(
        ["ffmpeg", "-y", "-loglevel", "error", "-f", "s16le", "-ar", str(SR), "-ac", "1", "-i", "-",
         "-map_metadata", "-1", "-c:a", "libvorbis", "-q:a", str(quality), str(OUT / f"{name}.ogg")],
        input=pcm, check=True)


def effects():
    save("sfx_tap", mix(0.12, (0, sweep(700, 1000, 0.1, 30), 1)), 0.45)
    save("sfx_pick", mix(0.18, (0, sweep(420, 900, 0.16, 16), 1)), 0.55)
    save("sfx_drop", mix(0.25, (0, sweep(360, 150, 0.22, 16), 1), (0, noise(0.08, 60), 0.6)), 0.65)
    save("sfx_error", mix(0.35, (0, sweep(230, 180, 0.15, 12), 1), (0.13, sweep(200, 140, 0.2, 12), 1)), 0.5)
    save("sfx_complete", mix(1.0, *[(i * 0.07, mallet(note(n), 0.7, 0.8), 1) for i, n in enumerate((72, 76, 79, 84))]), 0.7)
    save("sfx_unlock", mix(0.8, (0, noise(0.06, 80, 3), 1), (0.05, mallet(note(79), 0.5, 1), 0.8),
                           (0.16, mallet(note(86), 0.6, 1), 0.8)), 0.65)
    save("sfx_coin", mix(0.6, (0, mallet(note(88), 0.3, 1), 1), (0.07, mallet(note(93), 0.5, 1), 1)), 0.5)
    save("sfx_star", mix(0.8, (0, mallet(note(84), 0.6, 1), 1), (0.05, mallet(note(91), 0.7, 1), 0.7)), 0.6)
    whoosh = noise(0.5, 3, 24) * np.sin(np.pi * t(0.5) / 0.5)
    rattle = [(0.05 + i * 0.06, mallet(note(n), 0.2, 1), 0.25) for i, n in enumerate((67, 74, 70, 77, 72, 79))]
    save("sfx_shuffle", mix(0.7, (0, whoosh, 1), *rattle), 0.6)
    melody = [(0, 72), (0.13, 76), (0.26, 79), (0.39, 84), (0.62, 79), (0.75, 84), (0.75, 88), (0.75, 91)]
    save("sfx_win", mix(2.2, *[(s, mallet(note(n), 1.3, 0.7), 1) for s, n in melody], (0.75, pad(note(60), 1.3), 0.4)), 0.75)


def song(name, bpm, chords, melody, seed, bass_pattern):
    """Loops seamlessly: tails that run past the end are wrapped around to the start."""
    beat = 60 / bpm
    total = len(chords) * 4 * beat
    rng = np.random.default_rng(seed)
    out = np.zeros(int(SR * (total + 4)))

    def add(at, sig, gain):
        i = int(SR * at)
        out[i : i + len(sig)] += sig * gain

    for bar, chord in enumerate(chords):
        start = bar * 4 * beat
        for n in chord:
            add(start, pad(note(n), 4 * beat), 0.05)
        for b in bass_pattern:
            add(start + b * beat, mallet(note(chord[0] - 12), 0.9, 0.15), 0.32)
        for step in range(8):
            swing = 0.06 * beat if step % 2 else 0
            add(start + step * beat / 2 + swing, mallet(note(chord[step % 3] + 12), 0.35, 0.3), 0.09 + 0.02 * rng.random())
        for b in range(4):
            add(start + (b + 0.5) * beat, noise(0.05, 90, 2, seed=bar * 7 + b), 0.035)
    for at, n, length in melody:
        add(at * beat, mallet(note(n), 0.5 + length * beat, 0.45), 0.24)
    loop = out[: int(SR * total)].copy()
    tail = out[int(SR * total):]
    loop[: len(tail)] += tail
    save(name, loop, 0.6, quality=3)


C, G, AM, F, DM, EM = (60, 64, 67), (59, 62, 67), (57, 60, 64), (57, 60, 65), (57, 62, 65), (59, 64, 67)


def music():
    phrase = [(0, 76, 1), (1, 79, .5), (1.5, 81, .5), (2, 79, 1), (3, 76, 1), (4, 74, 1), (5, 76, .5), (5.5, 74, .5), (6, 71, 2),
              (8, 72, 1), (9, 76, .5), (9.5, 79, .5), (10, 81, 1.5), (11.5, 79, .5), (12, 77, 1), (13, 76, .5), (13.5, 74, .5), (14, 72, 2)]
    answer = [(16, 84, 1), (17, 83, .5), (17.5, 81, .5), (18, 79, 2), (20, 81, 1), (21, 79, .5), (21.5, 77, .5), (22, 76, 2),
              (24, 77, .5), (24.5, 79, .5), (25, 81, 1), (26, 84, 1), (27, 81, 1), (28, 79, 1), (29, 74, 1), (30, 72, 2)]
    song("music_menu", 104, [C, G, AM, F, C, F, DM, G, C, G, AM, F, C, F, G, C],
         phrase + answer + [(b + 32, n, d) for b, n, d in phrase] + [(b + 32, n - 5 if n > 80 else n, d) for b, n, d in answer], 3, (0, 2))
    calm = [(0, 72, 2), (2.5, 74, .5), (3, 76, 1), (4, 79, 3), (8, 77, 1.5), (9.5, 76, .5), (10, 74, 2), (12, 71, 1), (13, 74, 3),
            (16, 76, 2), (18.5, 74, .5), (19, 72, 1), (20, 69, 3), (24, 72, 1), (25, 74, 1), (26, 77, 2), (28, 76, 1), (29, 74, 1), (30, 72, 2)]
    song("music_game", 84, [C, EM, F, G, AM, F, DM, G, C, AM, F, G, EM, AM, DM, G],
         calm + [(b + 32 + (.5 if i % 4 == 1 else 0), n + (12 if n < 72 else 0), d) for i, (b, n, d) in enumerate(calm)], 5, (0, 2.5))


if __name__ == "__main__":
    OUT.mkdir(parents=True, exist_ok=True)
    effects()
    music()
    for f in sorted(OUT.glob("*.ogg")):
        print(f"{f.name:20} {f.stat().st_size / 1024:6.1f} KB")

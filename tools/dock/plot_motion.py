#!/usr/bin/env python3
"""Plot a dock recording's motion sensors against its audio and taps.

    python3 tools/dock/plot_motion.py tools/dock/audio/shot_1765812345678   # one recording (any of its files)
    python3 tools/dock/plot_motion.py tools/dock/audio                      # every recording with a .motion.csv

For each recording writes <name>.motion.png next to it and prints one line: the rate each sensor really
delivered, and how much louder the accelerometer and the mic are while the pump/grinder runs than while it
doesn't (dB, medians of 100 ms frames). "Runs" = between the detector's *_on/*_off marks, or the owner's
start/stop taps when the detector heard nothing.

Panels: mic level at the mains hum (50 Hz) and in the treble; accelerometer vibration (high-passed
magnitude, RMS per 100 ms); accelerometer spectrogram (shows the pump's buzz if the rate is high enough);
gyroscope; compass (change in field strength); proximity and battery temperature. Vertical lines are the marks.

Needs numpy and matplotlib (pip install numpy matplotlib).
"""
import csv
import json
import sys
import wave
from pathlib import Path

import numpy as np
import matplotlib

matplotlib.use("Agg")
import matplotlib.pyplot as plt  # noqa: E402

HOP = 0.1  # s, same frame as the detectors


def load_motion(path):
    cols = {}
    with open(path, newline="") as f:
        r = csv.reader(f)
        next(r, None)
        for row in r:
            if len(row) != 5:
                continue  # a row cut short when the app was killed
            t, s, x, y, z = row
            cols.setdefault(s, []).append((float(t), float(x), float(y), float(z)))
    return {s: np.array(v) for s, v in cols.items()}


def load_wav(path):
    if not path.exists():
        return None, 16000
    with wave.open(str(path)) as w:
        rate = w.getframerate()
        a = np.frombuffer(w.readframes(w.getnframes()), dtype="<i2").astype(np.float32) / 32768
    return a, rate


def mic_levels(a, rate, mains):
    """dB per 100 ms frame: the mains bin (10 Hz bins) and the sample-to-sample difference (treble)."""
    n = int(rate * HOP)
    frames = len(a) // n
    if frames == 0:
        return np.zeros(0), np.zeros(0), np.zeros(0)
    x = a[: frames * n].reshape(frames, n)
    spec = np.abs(np.fft.rfft(x * np.hanning(n), axis=1))
    k = int(round(mains * n / rate))
    hum = 20 * np.log10(spec[:, k] + 1e-9)
    d = np.diff(x, axis=1)
    treble = 20 * np.log10(np.sqrt((d ** 2).mean(axis=1)) + 1e-9)
    return (np.arange(frames) + 0.5) * HOP, hum, treble


def frame_rms(t, v, end):
    """RMS of v per 100 ms frame, from 0 to end (NaN where a frame has no reading)."""
    frames = int(end / HOP) + 1
    idx = np.clip((t / HOP).astype(int), 0, frames - 1)
    s = np.bincount(idx, v ** 2, frames)
    c = np.bincount(idx, None, frames)
    with np.errstate(invalid="ignore", divide="ignore"):
        out = np.sqrt(s / c)
    return (np.arange(frames) + 0.5) * HOP, out


def highpass_mag(a):
    """Accelerometer magnitude minus its running mean over ~0.5 s: gravity and slow tilt out, vibration in."""
    t = a[:, 0]
    m = np.sqrt((a[:, 1:4] ** 2).sum(axis=1))
    hz = (len(t) - 1) / max(t[-1] - t[0], 1e-6)
    w = max(3, int(hz * 0.5))
    k = np.ones(w) / w
    mean = np.convolve(np.pad(m, (w // 2, w - 1 - w // 2), mode="edge"), k, mode="valid")
    return t, m - mean, hz


def run_windows(marks):
    """(start, end) seconds when the pump/grinder ran: detector marks, else the owner's start/stop taps."""
    on = None
    runs = []
    for m in marks:
        w = m["what"]
        if w.endswith("_on"):
            on = m["s"]
        elif w.endswith("_off") and on is not None:
            runs.append((on, m["s"]))
            on = None
    if runs:
        return runs
    taps = {m["what"]: m["s"] for m in marks}
    if "start" in taps and "stop" in taps:
        return [(taps["start"], taps["stop"])]
    return []


def contrast(t, db, runs):
    """Median dB while running minus median dB while not (frames within 1 s of an edge left out)."""
    if not runs or len(t) == 0:
        return None
    inside = np.zeros(len(t), bool)
    near = np.zeros(len(t), bool)
    for a, b in runs:
        inside |= (t > a + 0.5) & (t < b - 0.5)
        near |= (t > a - 1) & (t < b + 1)
    ok = np.isfinite(db)
    i, o = db[inside & ok], db[~near & ok]
    if len(i) < 3 or len(o) < 3:
        return None
    return float(np.median(i) - np.median(o))


def plot(base):
    csv_path = Path(str(base) + ".motion.csv")
    meta_path = Path(str(base) + ".json")
    meta = json.loads(meta_path.read_text()) if meta_path.exists() else {}
    marks = meta.get("marks", [])
    mains = meta.get("mainsHz", 50)
    mo = load_motion(csv_path)
    audio, rate = load_wav(Path(str(base) + ".wav"))
    end = max([v[-1, 0] for v in mo.values() if len(v)] + [len(audio) / rate if audio is not None else 0])
    runs = run_windows(marks)

    fig, ax = plt.subplots(6, 1, figsize=(14, 13), sharex=True)
    fig.suptitle(base.name)
    line = []

    if audio is not None:
        ta, hum, treble = mic_levels(audio, rate, mains)
        ax[0].plot(ta, hum, lw=0.8, label=f"mic {mains} Hz")
        ax[0].plot(ta, treble, lw=0.8, label="mic treble")
        ax[0].legend(loc="upper right")
        c = contrast(ta, hum, runs)
        if c is not None:
            line.append(f"mic {mains}Hz {c:+.1f} dB")
    ax[0].set_ylabel("mic dB")

    if "a" in mo and len(mo["a"]) > 10:
        t, hp, hz = highpass_mag(mo["a"])
        tf, rms = frame_rms(t, hp, end)
        db = 20 * np.log10(rms / 9.81 * 1000 + 1e-6)  # milli-g
        ax[1].plot(tf, db, lw=0.8, color="C3")
        ax[1].set_ylabel("accel dB(mg)")
        c = contrast(tf, db, runs)
        line.append(f"accel {hz:.0f} Hz" + (f" {c:+.1f} dB" if c is not None else ""))
        if hz > 20:
            nfft = int(2 ** np.floor(np.log2(max(16, hz))))  # ~1 s windows
            ax[2].specgram(hp, NFFT=nfft, Fs=hz, noverlap=nfft // 2, xextent=(t[0], t[-1]), cmap="magma")
            ax[2].set_ylabel("accel Hz")
    for code, i, label, unit in (("g", 3, "gyro", "dB(mrad/s)"), ("m", 4, "compass", "µT")):
        if code not in mo or len(mo[code]) < 3:
            continue
        v = mo[code]
        mag = np.sqrt((v[:, 1:4] ** 2).sum(axis=1))
        sr = (len(v) - 1) / max(v[-1, 0] - v[0, 0], 1e-6)
        if code == "g":
            tf, rms = frame_rms(v[:, 0], mag, end)
            y = 20 * np.log10(rms * 1000 + 1e-6)
            c = contrast(tf, y, runs)
            ax[i].plot(tf, y, lw=0.8, color="C2")
        else:
            y = mag - np.median(mag)
            ax[i].plot(v[:, 0], y, lw=0.6, color="C4")
            tf, rms = frame_rms(v[:, 0], y, end)
            c = contrast(tf, 20 * np.log10(np.abs(rms) + 1e-6), runs)
        ax[i].set_ylabel(f"{label} {unit}")
        line.append(f"{label} {sr:.0f} Hz" + (f" {c:+.1f} dB" if c is not None else ""))
    if "p" in mo:
        ax[5].step(mo["p"][:, 0], mo["p"][:, 1], where="post", color="C5", label="proximity cm")
    if "b" in mo:
        tb = ax[5].twinx()
        tb.plot(mo["b"][:, 0], mo["b"][:, 1], color="C1", label="battery °C")
        tb.set_ylabel("battery °C")
        line.append(f"battery {mo['b'][0, 1]:.1f}→{mo['b'][-1, 1]:.1f} °C")
    ax[5].set_ylabel("proximity cm")
    ax[5].set_xlabel("s from recording start")

    for a in ax:
        for m in marks:
            col = "k" if m["what"] in ("start", "stop", "drip", "next", "beep") else "C0"
            a.axvline(m["s"], color=col, lw=0.7, ls="--" if col == "k" else ":")
        for r0, r1 in runs:
            a.axvspan(r0, r1, color="C0", alpha=0.06)
    for m in marks:
        ax[0].annotate(m["what"], (m["s"], 1), xycoords=("data", "axes fraction"), fontsize=7, rotation=90, va="top")

    out = Path(str(base) + ".motion.png")
    fig.tight_layout()
    fig.savefig(out, dpi=90)
    plt.close(fig)
    print(f"{base.name}: " + ", ".join(line) + f"  → {out}")


def bases(arg):
    p = Path(arg)
    if p.is_dir():
        return sorted(Path(str(c)[: -len(".motion.csv")]) for c in p.glob("*.motion.csv"))
    name = str(p)
    for suf in (".motion.csv", ".motion.png", ".wav", ".json"):
        if name.endswith(suf):
            name = name[: -len(suf)]
    return [Path(name)]


if __name__ == "__main__":
    if len(sys.argv) < 2:
        sys.exit(__doc__)
    for b in bases(sys.argv[1]):
        plot(b)

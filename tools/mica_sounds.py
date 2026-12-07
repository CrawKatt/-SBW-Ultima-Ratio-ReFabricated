"""Builds vl_mica_deploy.ogg / vl_mica_fold.ogg from the FCP turret sounds (loop06: start, loop, stop), placed on the
keys of vl_mica.animation.json. Each motor run = start thunk + loop fitted to the gap + stop thunk ending on the last key.
Deploy: stabilizers 0-2.5 s, 0.5 s pause, hook-lift 3-7 s. Fold: hook-lift 0-4 s, stabilizers 4.5-6.5 s.
Run from the -SBW-Ultima-Ratio root."""
import os
import subprocess
import numpy as np

SRC = os.path.abspath('../Frontline-Combat-Pack/src/main/resources/assets/fcp/sounds/squad/turrets/loop06')
OUT = 'src/main/resources/assets/ultimaratio/sounds'
SR = 44100
RUNS = {'vl_mica_deploy': ([(0.0, 2.5), (3.0, 7.0)], 7.0), 'vl_mica_fold': ([(0.0, 4.0), (4.5, 6.5)], 6.5)}


def load(name, af=None):
    cmd = ['ffmpeg', '-v', 'error', '-i', f'{SRC}/{name}.ogg', '-ac', '1', '-ar', str(SR)]
    if af:
        cmd += ['-af', af]
    raw = subprocess.run(cmd + ['-f', 'f32le', '-'], capture_output=True, check=True).stdout
    return np.frombuffer(raw, np.float32).copy()


def fit_loop(seconds):
    """Loop (4.7 s) stretched up to 1.5x to fit, else trimmed, then faded."""
    base = load('loop')
    ratio = len(base) / SR / seconds
    if ratio > 1.0:
        tempo = min(ratio, 1.5)
        chain = f'atempo={tempo:.4f}'
        base = load('loop', chain)
    n = round(seconds * SR)
    base = base[:n]
    if len(base) < n:  # shorter than needed: repeat with a 0.1 s crossfade
        raise SystemExit('loop too short for %.2f s' % seconds)
    f = int(0.03 * SR)
    base[:f] *= np.linspace(0, 1, f)
    base[-f:] *= np.linspace(1, 0, f)
    return base


def build(runs, total):
    mix = np.zeros(int(total * SR) + SR, np.float32)
    start, stop = load('start'), load('stop')
    for t0, t1 in runs:
        s0, s1 = int(t0 * SR), int(t1 * SR)
        mix[s0:s0 + len(start)] += start
        a = s0 + len(start) - int(0.04 * SR)
        b = s1 - len(stop) + int(0.04 * SR)
        mix[a:b] += fit_loop((b - a) / SR)[:b - a]
        mix[s1 - len(stop):s1] += stop
    mix = mix[:int(total * SR)]
    return mix


for name, (runs, total) in RUNS.items():
    pcm = build(runs, total)
    # same loudness as the other one-shots (mean about -16 dB over the non-silent part)
    active = pcm[np.abs(pcm) > 1e-3]
    gain = 10 ** (-16 / 20) / np.sqrt(np.mean(active ** 2)) if active.size else 1
    pcm = np.clip(pcm * min(gain, 10 ** (-1 / 20) / np.abs(pcm).max()), -0.95, 0.95)
    subprocess.run(['ffmpeg', '-v', 'error', '-y', '-f', 'f32le', '-ar', str(SR), '-ac', '1', '-i', '-',
                    '-c:a', 'libvorbis', '-q:a', '5', f'{OUT}/{name}.ogg'], input=pcm.tobytes(), check=True)
    print(name, len(pcm) / SR, 's')

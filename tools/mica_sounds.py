"""Builds the deploy / fold one-shots (VL MICA, radar trucks, CAESAR) from the FCP turret sounds (loop06: start, loop,
stop), placed on the keys of the vehicle's animation. Each motor run = start thunk + loop fitted to the gap + stop thunk
ending on the last key. Also writes radar_motor_start / loop / stop (FCP loop07, mono) for the turning antennas.
Run from the -SBW-Ultima-Ratio root."""
import os
import subprocess
import numpy as np

SRC = os.path.abspath('../Frontline-Combat-Pack/src/main/resources/assets/fcp/sounds/squad/turrets/loop06')
OUT = 'src/main/resources/assets/ultimaratio/sounds'
SR = 44100
RUNS = {
    # stabilizers, 0.5 s pause, hook-lift
    'vl_mica_deploy': ([(0.0, 2.5), (3.0, 7.0)], 7.0), 'vl_mica_fold': ([(0.0, 4.0), (4.5, 6.5)], 6.5),
    # ARABEL: roof trap, then the antenna rises
    'arabel_deploy': ([(0.0, 3.0), (4.0, 8.0)], 8.0), 'arabel_fold': ([(0.0, 4.0), (5.0, 8.0)], 8.0),
    # SAMP/T NG: the Ground Fire 300 mast in one move
    'gf300_deploy': ([(0.0, 3.0)], 3.0), 'gf300_fold': ([(0.0, 3.0)], 3.0),
    # CAESAR: spade down, then the truck is jacked up (pack: truck down, then spade up)
    'caesar_deploy': ([(0.0, 2.5), (3.0, 5.0)], 5.0), 'caesar_fold': ([(0.0, 2.0), (2.5, 5.0)], 5.0),
}


def load(name, af=None):
    cmd = ['ffmpeg', '-v', 'error', '-i', f'{SRC}/{name}.ogg', '-ac', '1', '-ar', str(SR)]
    if af:
        cmd += ['-af', af]
    raw = subprocess.run(cmd + ['-f', 'f32le', '-'], capture_output=True, check=True).stdout
    return np.frombuffer(raw, np.float32).copy()


def fit_loop(seconds):
    """Loop (4.7 s) time-stretched (at most 1.5x faster) to fit, else trimmed, then faded."""
    base = load('loop')
    ratio = len(base) / SR / seconds
    if ratio != 1.0:
        base = load('loop', f'atempo={max(min(ratio, 1.5), 0.5):.4f}')
    n = round(seconds * SR)
    base = base[:n]
    if len(base) < n - SR // 100:
        raise SystemExit('loop too short for %.2f s' % seconds)
    base = np.pad(base, (0, n - len(base)))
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

for part in ('start', 'loop', 'stop'):
    subprocess.run(['ffmpeg', '-v', 'error', '-y', '-i', f'{SRC}/../loop07/{part}.ogg', '-ac', '1', '-c:a', 'libvorbis',
                    '-q:a', '5', f'{OUT}/radar_motor_{part}.ogg'], check=True)

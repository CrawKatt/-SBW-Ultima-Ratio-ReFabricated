"""Mesure une texture de véhicule UR (voir docs/GUIDE-TEXTURES.md, chapitre 7).

python tools/texture_stats.py src/main/resources/assets/ultimaratio/textures/bedrock/vehicle/vbmr.png [...]
"""
import sys
import numpy as np
from PIL import Image

for p in sys.argv[1:]:
    a = np.asarray(Image.open(p).convert('RGBA')).astype(int)
    op = a[..., 3] > 127
    rgb = a[..., :3][op]
    keys, counts = np.unique(rgb[:, 0] << 16 | rgb[:, 1] << 8 | rgb[:, 2], return_counts=True)
    order = np.argsort(counts)[::-1]
    keys, counts = keys[order], counts[order]
    both = op[:, 1:] & op[:, :-1]
    diff = np.abs(a[:, 1:, :3] - a[:, :-1, :3]).sum(-1)
    changed = (diff > 0) & both
    semi = int(((a[..., 3] > 0) & (a[..., 3] < 255)).sum())
    print(f'== {p}  {a.shape[1]}x{a.shape[0]}')
    print(f'  couleurs {len(counts)}  8 principales {100 * counts[:8].sum() / counts.sum():.1f}%'
          f'  32 principales {100 * counts[:32].sum() / counts.sum():.1f}%')
    print(f'  changements entre voisins {100 * changed.sum() / max(both.sum(), 1):.1f}%'
          f'  ecart moyen {diff[changed].mean() if changed.any() else 0:.0f}')
    print(f'  pixels semi-transparents {semi}')
    print('  ' + ' '.join(f'#{k:06X}:{100 * n / counts.sum():.1f}%' for k, n in zip(keys[:12], counts[:12])))

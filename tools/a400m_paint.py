"""Paints the A400M liveries in the style of SBW's AC-130H texture: neutral greys with the light baked in, panels in two
or three tones, 1 px seams, outlined hatches, doors rimmed in yellow.

python tools/a400m_paint.py      (a400m_geo.py runs it after every import)

Reads the user's flat texture Downloads/A400M.png as the material map: its skin greys are repainted, every other colour
(windows, radome, props, tyres, cabin) is kept. The `livery` bone's planes carry the markings.
Writes textures/bedrock/vehicle/a400m.png (France, default) and a400m_luftwaffe.png (SBW vehicle skin).
"""
import os
import numpy as np
from PIL import Image
from scipy import ndimage
from scipy.spatial import cKDTree
from texel_map import texels

SRC = os.path.expanduser('~/Downloads/A400M.png')
GEO = 'src/main/resources/assets/ultimaratio/models/bedrock/vehicle/a400m.geo.json'
OUT = 'src/main/resources/assets/ultimaratio/textures/bedrock/vehicle/'

SKIN_KEYS = [0x8FA3AE, 0x8699A3, 0x7E9099, 0x768790, 0x6F7F87, 0x68777F, 0x8799A4, 0x7F909A]
YELLOW, DOOR, INK = [0xE3, 0xC1, 0x2C], [0xCF, 0xB0, 0x37], [0x31, 0x31, 0x32]
BLUE, WHITE, RED, BLACK, GOLD = [0x1F, 0x3F, 0x86], [0xF2, 0xF2, 0xEE], [0xC8, 0x20, 0x2A], [0x1E, 0x1E, 0x1E], [0xE3, 0xB8, 0x1C]
LINE, HATCH = 0.88, 0.78

FUSE = {'TOP', 'soute1', 'soute2', 'fuse_core', 'group', 'zgeg', 'backwheel', 'lgear_trap1', 'lgear_trap2', 'rgear_trap1',
        'rgear_trap2', 'group38', 'group39', 'group40', 'group41', 'tailWingV_support'}
SURFACES = {'move_aileronL', 'move_aileronR', 'move_flapL', 'move_flapR'}
FIN, RUDDER = 'tailWingV_core', 'group35'
NACELLES = {'engine_core1', 'engine_core2', 'engine_core3', 'engine_core4'}

FRAME = 22           # fuselage frame spacing (units)
PROP_PLANE = -103    # inner propellers' plane: yellow danger stripe on the fuselage
CREW_DOOR = (-200, -182, 38, 72)          # z0, z1, y0, y1; both sides: mirrored parts share their UVs
PARA_DOORS = (125, 143, 40, 76)           # both sides

FONT = {  # 3x5 pixel font
    'A': '010101111101101', 'B': '110101110101110', 'C': '011100100100011', 'D': '110101101101110',
    'E': '111100110100111', 'F': '111100110100100', 'I': '111010010010111', 'L': '100100100100111',
    'M': '101111111101101', 'P': '110101110100100', 'R': '110101110101101', 'S': '011100010001110',
    'T': '111010010010010', 'U': '101101101101111', 'W': '101101101111101', "'": '010010000000000',
    ' ': '000000000000000',
}


def text_mask(lines, a, b, px):
    """Decal coords a (right), b (down) in units, centred; px = units per font pixel -> bool mask."""
    h = len(lines) * 5 + (len(lines) - 1) * 2
    out = np.zeros(a.shape, bool)
    row = np.floor(b / px + h / 2).astype(int)
    for li, line in enumerate(lines):
        w = len(line) * 4 - 1
        col = np.floor(a / px + w / 2).astype(int)
        r = row - li * 7
        ok = (r >= 0) & (r < 5) & (col >= 0) & (col < w) & (col % 4 != 3)
        ch = np.clip(col // 4, 0, len(line) - 1)
        for i in np.nonzero(ok)[0]:
            if FONT[line[ch[i]]][r[i] * 3 + col[i] % 4] == '1':
                out[i] = True
    return out


def paint(markings):
    T = texels(GEO)
    base = np.asarray(Image.open(SRC).convert('RGBA')).copy()
    P, N, bone = T['P'], T['N'], np.array(T['names'])[T['bone']]
    C = base[T['py'], T['px']].astype(float)
    key = C[:, 0].astype(int) << 16 | C[:, 1].astype(int) << 8 | C[:, 2].astype(int)
    skin = np.isin(key, SKIN_KEYS) & (C[:, 3] > 0)
    x, y, z = P[:, 0], P[:, 1], P[:, 2]
    up, down = N[:, 1] > 0.55, N[:, 1] < -0.55
    mult = np.ones(len(P))
    side = ~up & ~down
    fuse = skin & np.isin(bone, list(FUSE))
    wing = skin & np.isin(bone, ['lwing_core', 'lwing_core2', 'aero', 'aero2', 'aero3', 'aero4', 'aero5', 'aero6',
                                 'aero7', 'aero8'])
    surf = skin & np.isin(bone, list(SURFACES))
    tail = skin & np.isin(bone, ['tailWingH_core', 'group36', 'group37'])
    fin = skin & np.isin(bone, [FIN, RUDDER])
    nac = skin & np.isin(bone, list(NACELLES))

    # tones, lines and hatches go face by face (cube face or mesh polygon), like the C-130H's sheet: their edges are
    # straight in the image, where a world grid crossed swept or turned faces in staircases
    face = T['face']
    size_hw = base.shape[:2]
    # one tone per flat panel: faces of a bone that face the same way (a quad split in two triangles) share it
    nq = np.round(N * 6).astype(np.int64) + 6
    h = ((T['bone'] * 169 + nq[:, 0] * 13 * 13 + nq[:, 1] * 13 + nq[:, 2]) * 2654435761) % 1000003
    col = np.zeros((len(P), 3))

    def tone(sel, tones):
        tones = np.array([[int(t[i:i + 2], 16) for i in (1, 3, 5)] for t in tones], float)
        # the first tone covers most panels, the others are the odd panel out (a patchwork, not a chessboard)
        pick = np.where(h[sel] % 10 < 6, 0, 1 + h[sel] // 10 % max(len(tones) - 1, 1))
        pick[T['cube'][sel] < 0] = 0  # curved mesh skin stays one tone: facets in several tones read as triangles
        col[sel] = tones[np.minimum(pick, len(tones) - 1)]

    # the SBW C-130H's palette: neutral greys, the light baked in (bright on top, mid on the flanks, dark under the wing)
    tone(fuse & up, ['#A3A4A6', '#98999B', '#B1B3B5'])
    tone(fuse & side, ['#8E8E90', '#868789', '#949597'])
    tone(fuse & down, ['#A5A6A6', '#9E9EA0'])
    tone((wing | surf) & up, ['#8E8F91', '#868789', '#9A9B9D'])
    tone((wing | surf | tail | nac) & side, ['#6D7071'])
    tone((wing | surf) & down, ['#4B4C4D', '#545556'])
    tone(tail & up, ['#98999B'])  # one tone: the elevators overlap the tailplane
    tone(tail & down, ['#6B6D70'])
    tone(fin & side, ['#8E8E90', '#98999B', '#868789'])
    tone(fin & ~side, ['#6D7071'])
    tone(nac & up, ['#868789', '#7D7E80'])
    tone(nac & down, ['#4B4C4D'])
    rest = skin & ~(fuse | wing | surf | tail | fin | nac)
    tone(rest & ~down, ['#8E8E90'])
    tone(rest & down, ['#6D7071'])

    # 1 px seams on the creases only (within one bone: overlapping parts, like TOP over fuse_core, are no crease): a texel next (in the model) to another face turned by more than ~18 degrees (gentle curves stay clean); one
    # side of the crease draws it. Flat splits (the triangles of a quad) get none
    n_face = np.bincount(face)
    idx = np.nonzero(skin)[0]
    _, nb = cKDTree(P[idx]).query(P[idx], k=8, distance_upper_bound=1.2)
    crease = np.zeros(len(idx), bool)
    for k in range(1, 8):
        ok = nb[:, k] < len(idx)
        j = idx[np.where(ok, nb[:, k], 0)]
        crease |= ok & (face[j] > face[idx]) & (T['bone'][j] == T['bone'][idx]) & ((N[j] * N[idx]).sum(1) < 0.95)
    crease &= T['edist'][idx] < 1.5  # on the face's own border: overlapping plates (TOP) are no crease mid-face
    mult[idx[crease]] = LINE

    # fuselage frames every FRAME units on the long slab faces, the texel nearest the frame: straight on every slab
    frame = fuse & (T['cube'] >= 0) & (np.abs(N[:, 2]) < 0.3) & (np.abs(np.mod(z + FRAME / 2, FRAME) - FRAME / 2) < 0.5)
    mult[frame] = LINE

    # access hatches: a small outlined rectangle at the centre of one large face out of three, only where it fits whole
    fmap = np.full(size_hw, -1)
    fmap[T['py'], T['px']] = face
    cx = np.bincount(face, T['px']) / np.maximum(n_face, 1)
    cy = np.bincount(face, T['py']) / np.maximum(n_face, 1)
    hatch_px = []
    # cube faces only: a mesh polygon's image is turned against the surface, an upright box became a diamond
    for f in np.unique(face[skin & (n_face[face] >= 200) & (T['cube'] >= 0)]):
        if (f * 2654435761) % 1000003 % 3:
            continue
        x0, y0 = int(cx[f]) - 3, int(cy[f]) - 2
        box = fmap[y0 - 1:y0 + 6, x0 - 1:x0 + 8]
        if box.shape == (7, 9) and (box == f).all():
            rim = np.ones((5, 7), bool)
            rim[1:-1, 1:-1] = False
            ys, xs = np.nonzero(rim)
            hatch_px.append((ys + y0, xs + x0))
    if hatch_px:
        hy = np.concatenate([a for a, _ in hatch_px])
        hx = np.concatenate([b for _, b in hatch_px])
        hit = np.zeros(size_hw, bool)
        hit[hy, hx] = True
        mult[skin & hit[T['py'], T['px']]] = HATCH

    C[skin, :3] = np.clip(col[skin] * mult[skin, None], 0, 255)

    # doors: yellow outline with clipped corners, like the C-130H's. Edges take the texel whose centre is nearest the
    # line: the slabs of the fuselage have their texel grids offset, a [z0, z0+1) band jogged from one slab to the next
    def door(z0, z1, y0, y1):
        sel = fuse & side & (z > z0 - 0.5) & (z < z1 + 0.5) & (y > y0 - 0.5) & (y < y1 + 0.5)
        ez = (np.abs(z - z0) < 0.5) | (np.abs(z - z1) < 0.5)
        ey = (np.abs(y - y0) < 0.5) | (np.abs(y - y1) < 0.5)
        C[sel & (ez ^ ey), :3] = DOOR

    door(*CREW_DOOR)
    door(*PARA_DOORS)

    stripe = fuse & (np.abs(N[:, 0]) > 0.4) & (np.abs(z - PROP_PLANE) < 1) & (y >= 34) & (y < 112)
    C[stripe, :3] = YELLOW

    # markings on the livery planes: only the outward face, the other one stays clear (zero-thickness planes z-fight)
    liv = bone == 'livery'
    C[liv, 3] = 0
    face = T['cube'] * 8 + np.argmax(np.abs(N), 1) * 2 + (N[np.arange(len(N)), np.argmax(np.abs(N), 1)] > 0)
    for f in np.unique(face[liv]):
        s = liv & (face == f)
        n = N[s].mean(0)
        o = P[s].mean(0)
        if abs(n[1]) > 0.7:
            if n[1] < 0:
                continue  # under the plane: inside the wing
            u = np.array([0, 0, -1.0])
            kind = 'wing'
        else:
            if np.sign(n[0]) != np.sign(o[0]):
                continue
            u = np.array([0, 1.0, 0])
            kind = 'fin' if o[1] > 180 else ('text' if o[2] < -50 else 'roundel')
        n = n / np.linalg.norm(n)
        u = u - n * (u @ n)
        u /= np.linalg.norm(u)
        r = np.cross(u, n)  # never mirrored: u x n, from outside
        idx = np.nonzero(s)[0]
        D = P[idx] - o
        a, b = D @ r, -(D @ u)
        rgb = np.zeros((len(idx), 3))
        on = np.zeros(len(idx), bool)
        if kind == 'text':
            lines = ["ARMEE DE L'AIR", "ET DE L'ESPACE"] if markings == 'fr' else ['LUFTWAFFE']
            on = text_mask(lines, a, b, 1.2 if markings == 'fr' else 1.8)
            rgb[:] = INK
        elif kind == 'fin':
            on[:] = True
            if markings == 'fr':  # blue toward the nose on both sides
                zr = (P[idx, 2] - o[2]) / 23 * 3
                rgb[:] = np.where((zr < -0.5)[:, None], BLUE, np.where((zr < 0.5)[:, None], WHITE, RED))
            else:
                yr = (b + 7) / 14 * 3
                rgb[:] = np.where((yr < 1)[:, None], BLACK, np.where((yr < 2)[:, None], RED, GOLD))
        else:
            ra = np.hypot(a, b)
            if markings == 'fr':
                on = ra < 8.5
                rgb[:] = np.where((ra < 3)[:, None], RED, np.where((ra < 5.8)[:, None], WHITE, BLUE))
            else:
                m = np.maximum(np.abs(a), np.abs(b))
                arm = np.minimum(np.abs(a), np.abs(b))
                on = (m < 8.5) & (arm < 3.4)
                rgb[:] = np.where(((m < 7.4) & (arm < 2.2))[:, None], BLACK, WHITE)
        C[idx[on], :3] = rgb[on]
        C[idx[on], 3] = 255

    img = np.zeros_like(base)
    img[T['py'], T['px']] = np.round(C).astype(np.uint8)
    # gutter: pixels just outside a face (sampled at its edges in game) take their nearest painted neighbour's colour,
    # where they kept the old blue-grey; anything further away stays as the user painted it
    mapped = np.zeros(base.shape[:2], bool)
    mapped[T['py'], T['px']] = True
    dist, (iy, ix) = ndimage.distance_transform_edt(~mapped, return_indices=True)
    pad = ~mapped & (dist <= 2)
    img[pad] = img[iy[pad], ix[pad]]
    far = ~mapped & ~pad
    img[far] = base[far]
    return img, T


def main():
    for markings, name in (('fr', 'a400m.png'), ('de', 'a400m_luftwaffe.png')):
        img, T = paint(markings)
        assert not ((img[..., 3] > 0) & (img[..., 3] < 255)).any(), 'semi-transparent pixel'
        Image.fromarray(img).save(OUT + name)
        print('wrote', OUT + name)


if __name__ == '__main__':
    main()

"""VBMR Griffon: Downloads/VBMR.geo.json + VBMR-retex.png -> the mod's geo, texture, and the OBB/wheels of its data file.

The export already faces north (-Z): kept as is. Model to data coordinates: data = (x, y, -z) / 16.
The "hixboxes" bone (sic, the export's name) is kept: the user un-renders it (zero-size UVs). Its cubes become the OBB.
Turret and barrel boxes are written relative to TurretPos / TurretPos + BarrelPos, as SBW reads them.
Run from the -SBW-Ultima-Ratio root, after every Blockbench export.
"""
import json
import math
import os
import shutil

from vsr700_geo import orient

SRC = os.path.expanduser('~/Downloads/')
RES = 'src/main/resources/'


def rx(t):
    c, s = math.cos(t), math.sin(t)
    return [[1, 0, 0], [0, c, -s], [0, s, c]]


def ry(t):
    c, s = math.cos(t), math.sin(t)
    return [[c, 0, s], [0, 1, 0], [-s, 0, c]]


def rz(t):
    c, s = math.cos(t), math.sin(t)
    return [[c, -s, 0], [s, c, 0], [0, 0, 1]]


def mul(a, b):
    return [[sum(a[i][k] * b[k][j] for k in range(3)) for j in range(3)] for i in range(3)]


def apply(m, v):
    return [sum(m[i][k] * v[k] for k in range(3)) for i in range(3)]


def to_sbw(rot):
    """Bedrock cube rotation -> (matrix in the vehicle frame, SBW CustomRotate). Same as tools/a400m_geo.py."""
    r = [math.radians(v) for v in rot]
    m = mul(mul(rz(-r[2]), ry(-r[1])), rx(r[0]))
    b = math.asin(max(-1, min(1, -m[1][2])))
    a = math.atan2(m[0][2], m[2][2])
    c = math.atan2(m[1][0], m[1][1])
    back = mul(mul(ry(a), rx(b)), rz(c))
    assert all(abs(back[i][j] - m[i][j]) < 1e-6 for i in range(3) for j in range(3)), rot
    return m, [round(math.degrees(v), 3) + 0.0 for v in (b, a, c)]


# hull hitbox cube size -> what it is (VBMR: the RWS is SBW's turret)
PARTS = {
    (48, 49, 123): {'Part': 'Collision'},
    (48, 17, 34): {'Part': 'MainEngine'},  # engine bay under the glacis, front left
    (21, 11, 21): {'Part': 'Turret', 'Transform': 'Turret', 'Rotation': 'Turret'},
    (7, 4, 35): {'Transform': 'Barrel', 'Rotation': 'Barrel'},
}
REFS = {'Turret': 'turret', 'Barrel': 'barrel'}  # OBB transform -> bone whose pivot its Position is relative to


def import_vbmr(geo_file, png_file, name, rename=None, hitbox='hixboxes', parts=PARTS, refs=REFS, keep=lambda box: False):
    """Writes models/.../<name>.geo.json, textures/.../<name>.png and the OBB/TerrainCompat of data/.../<name>.json
    (which must exist). rename: export bone name -> name the code uses. keep: old OBB boxes not in the hitbox bone.
    Returns the geo's bones by name."""
    geo = json.load(open(SRC + geo_file))
    g = geo['minecraft:geometry'][0]
    for b in g['bones']:
        for k in ('name', 'parent'):
            if k in b and rename:
                b[k] = rename.get(b[k], b[k])
    bones = {b['name']: b for b in g['bones']}
    for b in g['bones']:
        mesh = b.get('poly_mesh')
        if mesh:
            mesh['normals'] = [[round(x, 5) for x in n] for n in orient(mesh['positions'], mesh['polys'], vote=False)]
            for i, poly in enumerate(mesh['polys']):
                for v in poly:
                    v[1] = i
    json.dump(geo, open(RES + f'assets/ultimaratio/models/bedrock/vehicle/{name}.geo.json', 'w'), separators=(',', ':'))
    shutil.copy(SRC + png_file, RES + f'assets/ultimaratio/textures/bedrock/vehicle/{name}.png')
    write_obb(bones, RES + f'data/ultimaratio/sbw/vehicles/{name}.json', hitbox, parts, refs, keep)
    return bones


def write_obb(bones, path, hitbox, parts, refs, keep):
    data = json.load(open(path, encoding='utf-8'))
    obb = []
    for c in bones[hitbox]['cubes']:
        o, s = c['origin'], c['size']
        centre = [o[0] + s[0] / 2, o[1] + s[1] / 2, o[2] + s[2] / 2]
        box = dict(parts.get(tuple(s), {}))
        box['Size'] = [round(v / 32, 5) for v in s]
        if any(c.get('rotation', [0, 0, 0])):
            m, box['CustomRotate'] = to_sbw(c['rotation'])
            pv = [c['pivot'][0], c['pivot'][1], -c['pivot'][2]]
            d = apply(m, [centre[0] - pv[0], centre[1] - pv[1], -centre[2] - pv[2]])
            centre = [pv[0] + d[0], pv[1] + d[1], -(pv[2] + d[2])]
        pos = [centre[0] / 16, centre[1] / 16, -centre[2] / 16]
        pv = bones[refs[box['Transform']]]['pivot'] if 'Transform' in box else [0, 0, 0]
        ref = [pv[0] / 16, pv[1] / 16, -pv[2] / 16]
        box['Position'] = [round(pos[i] - ref[i], 5) + 0.0 for i in range(3)]
        obb.append(box)
    assert obb[0].get('Part') == 'Collision' and obb[0]['Position'][1] == obb[0]['Size'][1], 'Collision must rest on y = 0'
    assert sum('Part' in b or 'Transform' in b for b in obb) == 4, 'collision, engine, turret, barrel not all found'
    obb += [b for b in data['OBB'] if keep(b)]

    # Wheels: SBW's wheel OBBs and terrain points sit under each wheel bone (sizes unchanged from the hand-tuned ones).
    wheels = [bones[n]['pivot'] for n in ('wheelL0Turn', 'wheelR0Turn', 'wheelL1', 'wheelR1', 'wheelL2', 'wheelR2')]
    for p in wheels:
        x, z = round(p[0] / 16, 4) + 0.0, round(-p[2] / 16, 4) + 0.0
        obb.append({'Part': 'WheelLeft' if x > 0 else 'WheelRight', 'Size': [0.28, 0.55, 0.55], 'Position': [x, 0.55, z]})
    data['OBB'] = obb
    data['TerrainCompat'] = [[round(p[0] / 16, 4) + 0.0, 0.0, round(-p[2] / 16, 4) + 0.0] for p in wheels]
    json.dump(data, open(path, 'w', encoding='utf-8'), indent=2, ensure_ascii=False)



if __name__ == '__main__':
    import_vbmr('VBMR.geo.json', 'VBMR-retex.png', 'vbmr')

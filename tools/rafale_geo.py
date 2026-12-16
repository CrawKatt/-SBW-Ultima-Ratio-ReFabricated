"""Imports the user's Blockbench Rafale C (Downloads/rafale.geo.json, rafale.png) into the mod. Rerun it after every export.

- The moving bones get the names RafaleRenderer / SBW use (flaps, canards, rudder, turbines, glass); the EJ200-style nozzle
  petals reactor_{interior,exterior}_extend_{left,right}<n> become move_* so RafaleRenderer opens them at full reheat.
- poly_mesh faces get one flat outward normal each (vsr700_geo.py).
- The `hitbox` bone (older exports: `hitboxes`) gives the OBB list of data/.../rafale_c.json; MainEngine / SubEngine go on
  the two biggest boxes (the fuselage). vehicle = (x/16, y/16, -z/16); the model already faces north.
- The geometry keeps the mod's identifier (geometry.rafale-c); the animation file is left alone (rafale_c.animation.json)."""
import os
import json
import math, re, shutil
from decimal import Decimal, ROUND_HALF_UP
from vsr700_geo import orient

SRC = os.path.expanduser('~/Downloads/')
RES = 'src/main/resources/'
RENAME = {'LFLAP': 'move_wingLR', 'LFLAP2': 'move_wingLR2', 'RFLAP': 'move_wingRR', 'RFLAP2': 'move_wingRR2',
          'BLFlap': 'move_wingLB', 'BRFlap': 'move_wingRB', 'VBFlap': 'move_weiyiL',
          'reactor_rotation_left': 'move_reactor_left_rotation', 'reactor_rotation_right': 'move_reactor_right_rotation',
          'translucent': 'move_translucent'}

geo = json.load(open(SRC + 'rafale.geo.json'))
g = geo['minecraft:geometry'][0]
bones = g['bones']
names = {b['name'] for b in bones}
assert set(RENAME) <= names, sorted(set(RENAME) - names)
RENAME.update({n: 'move_' + n for n in names if re.fullmatch(r'reactor_(interior|exterior)_extend_(left|right)\d*', n)})
assert sum('extend' in v for v in RENAME.values()) == 64
for b in bones:
    b['name'] = RENAME.get(b['name'], b['name'])
    if 'parent' in b:
        b['parent'] = RENAME.get(b['parent'], b['parent'])
    mesh = b.get('poly_mesh')
    if mesh:
        mesh['normals'] = [[round(x, 5) for x in n] for n in orient(mesh['positions'], mesh['polys'], vote=False)]
        for i, poly in enumerate(mesh['polys']):
            for v in poly:
                v[1] = i
g['description']['identifier'] = 'geometry.rafale-c'
json.dump(geo, open(RES + 'assets/ultimaratio/models/bedrock/vehicle/rafale_c.geo.json', 'w'), separators=(',', ':'))


# --- hitboxes -> OBB (same derivation as eurofighter_geo.py) ---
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
    r = [math.radians(v) for v in rot]
    m = mul(mul(rz(-r[2]), ry(-r[1])), rx(r[0]))
    b = math.asin(max(-1, min(1, -m[1][2])))
    a = math.atan2(m[0][2], m[2][2])
    c = math.atan2(m[1][0], m[1][1])
    back = mul(mul(ry(a), rx(b)), rz(c))
    assert all(abs(back[i][j] - m[i][j]) < 1e-6 for i in range(3) for j in range(3)), rot
    return m, [round(math.degrees(v), 3) for v in (b, a, c)]


def r3(v):  # the json's own style: 3 decimals rounded half up, whole numbers as ints
    v = float(Decimal(repr(v)).quantize(Decimal('0.001'), ROUND_HALF_UP))
    return int(v) if v == int(v) else v


data_path = RES + 'data/ultimaratio/sbw/vehicles/rafale_c.json'
data = json.load(open(data_path, encoding='utf-8'))
cubes = next(b for b in bones if b['name'] in ('hitbox', 'hitboxes'))['cubes']
obb = []
for c in cubes:
    o, s = c['origin'], c['size']
    centre = [o[0] + s[0] / 2, o[1] + s[1] / 2, o[2] + s[2] / 2]
    box = {'Size': [r3(v / 32) for v in s]}
    if any(c.get('rotation', [0, 0, 0])):
        m, custom = to_sbw(c['rotation'])
        pv = [c['pivot'][0], c['pivot'][1], -c['pivot'][2]]
        d = apply(m, [centre[0] - pv[0], centre[1] - pv[1], -centre[2] - pv[2]])
        centre = [pv[0] + d[0], pv[1] + d[1], -(pv[2] + d[2])]
        box['CustomRotate'] = custom
    box['Position'] = [r3(centre[0] / 16), r3(centre[1] / 16), r3(-centre[2] / 16)]
    obb.append(box)
# engine damage zones on the two biggest boxes, the fuselage ones around the twin M88s
# shortcut: picked by volume, name the boxes in Blockbench if a zone must sit elsewhere
for part, box in zip(('MainEngine', 'SubEngine'), sorted(obb, key=lambda b: -b['Size'][0] * b['Size'][1] * b['Size'][2])):
    box['Part'] = part
data['OBB'] = [dict(sorted(b.items(), key=lambda kv: kv[0] != 'Part')) for b in obb]
json.dump(data, open(data_path, 'w', encoding='utf-8'), indent=2, ensure_ascii=False)

shutil.copy(SRC + 'rafale.png', RES + 'assets/ultimaratio/textures/bedrock/vehicle/rafale_c.png')
print(len(bones), 'bones,', len(obb), 'OBBs,', [(b['Part'], b['Position']) for b in obb if 'Part' in b])

"""Imports the user's Blockbench F-35A (Downloads/f35a.geo.json, f35a.animation.json, f35a.png) into the mod.
Rerun it after every Blockbench export.

- The geo is kept as exported (hitbox bone included: the user de-renders it in Blockbench). Only the moving bones are renamed
  to move_* so SBW's baker keeps them (turbine, nozzle petals, wing flaps, rudders). The ammo dummies dummy_0_1_<n>-amraam / -bomb
  become SBW's own dummy_0_1_<n> (slot AAM, 2 AIM-120) and dummy_0_2_<n> (slot Bay, 2 Mk 82 or Mk 84); their pivots are also
  the fire points of the json.
- poly_mesh faces get one flat outward normal each, like every UR mesh (vsr700_geo.py).
- The animation clips are renamed to the Rafale's scheme (animation.f35a.gear_up, gear_down, bay_open, bay_close).
- The `hitbox` bone is written as the OBB list of data/.../f35a.json (Size = half extents, Position = centre,
  vehicle = (x/16, y/16, -z/16)); the model already faces north (-Z), nothing is turned."""
import os
import json
import math, re, shutil
from vsr700_geo import orient

SRC = os.path.expanduser('~/Downloads/')
RES = 'src/main/resources/'
RENAME = {'reactor_left_rotation': 'move_reactor_left_rotation', 'reactor_rotation_left': 'move_reactor_left_rotation',
          'flap_left': 'move_wingLR', 'flap_right': 'move_wingRR',            # RafaleRenderer's flaperon channels
          'VBFlapLeft': 'move_rudderL', 'VBFlapRight': 'move_rudderR',       # F35Renderer
          'radar_display': 'move_radar_display'}                              # live radar picture (RafaleRenderer)

geo = json.load(open(SRC + 'f35a.geo.json'))
g = geo['minecraft:geometry'][0]
hitbox = next(b for b in g['bones'] if b['name'] == 'hitbox')
# the pilot sees the screen's south face: map it to a whole texture, the game draws the radar picture there
display = next(b for b in g['bones'] if b['name'] == 'radar_display')
if not display.get('cubes'):  # an export left the flat square in the parent bone: take it back (parent has no rotation)
    parent = next(b for b in g['bones'] if b['name'] == display['parent'])
    flat = [c for c in parent['cubes'] if c['size'][2] == 0 and c['size'][0] == c['size'][1]]
    assert len(flat) == 1 and not parent.get('rotation'), 'put the screen square inside the radar_display bone'
    parent['cubes'].remove(flat[0])
    display['cubes'] = flat
screen, = display['cubes']
size = [g['description']['texture_width'], g['description']['texture_height']]
screen['uv'] = {face: {'uv': [0, 0], 'uv_size': size if face == 'south' else [0, 0]}
                for face in ('north', 'east', 'south', 'west', 'up', 'down')}
assert not any(b.get('parent') == 'hitbox' for b in g['bones']), 'unexpected hitbox child bone'
# Eurofighter-style nozzle petals: kept as move_* so RafaleRenderer opens them at full reheat
RENAME.update({b['name']: 'move_' + b['name'] for b in g['bones']
               if re.fullmatch(r'reactor_(interior|exterior)_extend_left\d*', b['name'])})
for b in g['bones']:
    if m := re.fullmatch(r'dummy_0_1_(\d+)-(amraam|bomb)', b['name']):
        b['name'] = 'dummy_0_%d_%s' % (1 if m[2] == 'amraam' else 2, m[1])
    b['name'] = RENAME.get(b['name'], b['name'])
    if 'parent' in b:
        b['parent'] = RENAME.get(b['parent'], b['parent'])
g['description']['identifier'] = 'geometry.f35a'


def fire_points(weapon):
    found = sorted((int(m[1]), b['pivot']) for b in g['bones'] if (m := re.fullmatch(r'dummy_0_%d_(\d+)' % weapon, b['name'])))
    assert found, 'no dummy_0_%d_<n> bone in the export' % weapon
    return [[round(p[0] / 16, 3), 1.0, round(-p[2] / 16, 3)] for _, p in found]


amraam, bomb = fire_points(1), fire_points(2)
for b in g['bones']:
    mesh = b.get('poly_mesh')
    if mesh:
        mesh['normals'] = [[round(x, 5) for x in n] for n in orient(mesh['positions'], mesh['polys'], vote=False)]
        for i, poly in enumerate(mesh['polys']):
            for v in poly:
                v[1] = i
json.dump(geo, open(RES + 'assets/ultimaratio/models/bedrock/vehicle/f35a.geo.json', 'w'), separators=(',', ':'))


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
    """Bedrock cube rotation -> SBW CustomRotate (deg), same derivation as a400m_geo.py: Blockbench turns a cube Z, then Y, then X
    with the x and z angles negated in the geo's frame; the vehicle frame flips z, so there the matrix is Rz(-rz) Ry(-ry) Rx(rx).
    SBW builds Ry(a) Rx(b) Rz(c) (VehicleEntity OBB update): solve for a, b, c."""
    r = [math.radians(v) for v in rot]
    m = mul(mul(rz(-r[2]), ry(-r[1])), rx(r[0]))
    b = math.asin(max(-1, min(1, -m[1][2])))
    a = math.atan2(m[0][2], m[2][2])
    c = math.atan2(m[1][0], m[1][1])
    back = mul(mul(ry(a), rx(b)), rz(c))
    assert all(abs(back[i][j] - m[i][j]) < 1e-6 for i in range(3) for j in range(3)), rot
    return m, [round(math.degrees(v), 3) for v in (b, a, c)]  # CustomRotate is [x, y, z]


obb = []
for c in hitbox['cubes']:
    o, s = c['origin'], c['size']
    centre = [o[0] + s[0] / 2, o[1] + s[1] / 2, o[2] + s[2] / 2]
    box = {'Size': [round(v / 32, 4) for v in s]}
    if any(c.get('rotation', [0, 0, 0])):
        # the centre turns about the cube's pivot; work in the vehicle frame (z flipped)
        m, custom = to_sbw(c['rotation'])
        pv = [c['pivot'][0], c['pivot'][1], -c['pivot'][2]]
        d = apply(m, [centre[0] - pv[0], centre[1] - pv[1], -centre[2] - pv[2]])
        centre = [pv[0] + d[0], pv[1] + d[1], -(pv[2] + d[2])]
        box['CustomRotate'] = custom
    box['Position'] = [round(centre[0] / 16, 4), round(centre[1] / 16, 4), round(-centre[2] / 16, 4)]
    obb.append(box)
data_path = RES + 'data/ultimaratio/sbw/vehicles/f35a.json'
data = json.load(open(data_path, encoding='utf-8'))
data['OBB'] = obb
for key, pos in (('AAM', amraam), ('Bay', bomb)):
    assert len(pos) == data['Weapons'][key]['Magazine'], (key, len(pos))
    data['Weapons'][key]['ShootPos']['Positions'] = pos
json.dump(data, open(data_path, 'w', encoding='utf-8'), indent=2, ensure_ascii=False)

anim = json.load(open(SRC + 'f35a.animation.json'))
anim['animations'] = {k.replace('-', '_'): v for k, v in anim['animations'].items()}
assert set(anim['animations']) == {'animation.f35a.' + n for n in ('gear_up', 'gear_down', 'bay_open', 'bay_close')}, list(anim['animations'])
json.dump(anim, open(RES + 'assets/ultimaratio/animations/bedrock/vehicle/f35a.animation.json', 'w'), indent='\t')
shutil.copy(SRC + 'f35a.png', RES + 'assets/ultimaratio/textures/bedrock/vehicle/f35a.png')
print(len(g['bones']), 'bones,', len(obb), 'OBBs')

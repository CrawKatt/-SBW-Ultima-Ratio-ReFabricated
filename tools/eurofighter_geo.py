"""Imports the user's Blockbench Eurofighter (Downloads/eurofighter.geo.json, eurofighter_commands.geo.json,
eurofighter.animation.json, eurofighter.png) into the mod. Rerun it after every Blockbench export.

- Flown as a Rafale (RafaleEntity + RafaleRenderer): the moving bones get the Rafale's move_* names.
  The exported hinges carry odd bind rotations undone by a child group (LFLAP 168/-86/-169...). Each hinge's rotation moves
  into a new `<name>_geo` child, so the hinge bone has the Rafale's bind and RafaleRenderer turns it about the same axis:
  flaps and canards about X, the rudder (Rafale bind 57.25 X) about its own Z.
- The EJ200 nozzle petals become move_reactor_*_extend_*: EurofighterRenderer opens them at full reheat.
- The gear clips are renamed animation.rafale.gear_up / gear_down, the air brake ones air_brake_up / air_brake_down:
  RafaleEntity plays those names.
- dummy_0_<w>_<n> are SBW's own ammo dummies (1 MICA, 2 Mk 82, 3 HARM); their pivots are the fire points of the json.
- The `hitbox` bone is written as the OBB list (vehicle = (x/16, y/16, -z/16)); the model already faces north.
- The dashboard has the Rafale dashboard's UV layout: it uses rafale_commands.png."""
import os
import json
import math, re, shutil
from vsr700_geo import orient

SRC = os.path.expanduser('~/Downloads/')
RES = 'src/main/resources/'
MODELS = RES + 'assets/ultimaratio/models/bedrock/vehicle/'
RENAME = {'reactor_rotation_left': 'move_reactor_left_rotation', 'reactor_rotation_right': 'move_reactor_right_rotation',
          'LFLAP': 'move_wingLR', 'LFLAP2': 'move_wingLR2', 'LFLAP3': 'move_wingRR', 'LFLAP4': 'move_wingRR2',
          'BLFlap': 'move_wingLB', 'BLFlap2': 'move_wingRB', 'VBFLAP': 'move_weiyiL',
          'translucent': 'move_translucent'}
# hinge bind rotation (Rafale's); the rest of the exported rotation goes to the _geo child
HINGE = {'LFLAP': None, 'LFLAP2': None, 'LFLAP3': None, 'LFLAP4': None, 'BLFlap': None, 'BLFlap2': None,
         'VBFLAP': [57.5, 0, 0]}

geo = json.load(open(SRC + 'eurofighter.geo.json'))
g = geo['minecraft:geometry'][0]
bones = g['bones']
names = {b['name'] for b in bones}
assert set(RENAME) <= names, sorted(set(RENAME) - names)
root_tilt = next(b for b in bones if b['name'] == 'root')['rotation']

for name, bind in HINGE.items():
    i, hinge = next((i, b) for i, b in enumerate(bones) if b['name'] == name)
    rot = hinge.pop('rotation')
    if bind:
        # same axis only: R(rot) = R(bind) R(rot - bind)
        assert rot[1:] == [0, 0] and bind[1:] == [0, 0], rot
        hinge['rotation'] = bind
        rot = [rot[0] - bind[0], 0, 0]
    child = {'name': name + '_geo', 'parent': name, 'pivot': hinge['pivot'], 'rotation': rot}
    if 'cubes' in hinge:
        child['cubes'] = hinge.pop('cubes')
    for b in bones:
        if b.get('parent') == name:
            b['parent'] = child['name']
    bones.insert(i + 1, child)

# nozzle petals (reactor_{interior,exterior}_extend_{left,right}<n>): kept as move_* so EurofighterRenderer can open them
RENAME.update({n: 'move_' + n for n in names if re.fullmatch(r'reactor_(interior|exterior)_extend_(left|right)\d*', n)})
assert sum(v.startswith('move_reactor_') and 'extend' in v for v in RENAME.values()) == 64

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
g['description']['identifier'] = 'geometry.eurofighter'
json.dump(geo, open(MODELS + 'eurofighter.geo.json', 'w'), separators=(',', ':'))


def fire_points(weapon):
    found = sorted((int(m[1]), b['pivot']) for b in bones if (m := re.fullmatch(r'dummy_0_%d_(\d+)' % weapon, b['name'])))
    assert found, 'no dummy_0_%d_<n> bone in the export' % weapon
    return [[round(p[0] / 16, 3), round(p[1] / 16, 3), round(-p[2] / 16, 3)] for _, p in found]


# --- hitbox -> OBB (same derivation as f35a_geo.py) ---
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


obb = []
for c in next(b for b in bones if b['name'] == 'hitbox')['cubes']:
    o, s = c['origin'], c['size']
    centre = [o[0] + s[0] / 2, o[1] + s[1] / 2, o[2] + s[2] / 2]
    box = {'Size': [round(v / 32, 4) for v in s]}
    if any(c.get('rotation', [0, 0, 0])):
        m, custom = to_sbw(c['rotation'])
        pv = [c['pivot'][0], c['pivot'][1], -c['pivot'][2]]
        d = apply(m, [centre[0] - pv[0], centre[1] - pv[1], -centre[2] - pv[2]])
        centre = [pv[0] + d[0], pv[1] + d[1], -(pv[2] + d[2])]
        box['CustomRotate'] = custom
    box['Position'] = [round(centre[0] / 16, 4), round(centre[1] / 16, 4), round(-centre[2] / 16, 4)]
    obb.append(box)

data_path = RES + 'data/ultimaratio/sbw/vehicles/eurofighter.json'
data = json.load(open(data_path, encoding='utf-8'))
data['OBB'] = obb
for weapon, key in ((1, 'MICA'), (2, 'Bomb82'), (3, 'HARM')):
    pos = fire_points(weapon)
    assert len(pos) == data['Weapons'][key]['Magazine'], (key, len(pos))
    data['Weapons'][key]['ShootPos']['Positions'] = pos
json.dump(data, open(data_path, 'w', encoding='utf-8'), indent=2, ensure_ascii=False)

# --- dashboard (same treatment as rafale_commands_geo.py) ---
cmd = json.load(open(SRC + 'eurofighter_commands.geo.json'))
cg = cmd['minecraft:geometry'][0]
assert not any('poly_mesh' in b for b in cg['bones']), 'poly_mesh: flatten its normals, see CLAUDE.md'
CMD_RENAME = {'radar_display': 'move_radar_display', 'translucent2': 'move_translucent'}
size = [cg['description']['texture_width'], cg['description']['texture_height']]
screen, = next(b for b in cg['bones'] if b['name'] == 'radar_display')['cubes']
for name, face in screen['uv'].items():
    face['uv'], face['uv_size'] = [0, 0], (size if name == 'south' else [0, 0])
for b in cg['bones']:
    b['name'] = CMD_RENAME.get(b['name'], b['name'])
    b['parent'] = CMD_RENAME.get(b.get('parent'), b.get('parent')) or 'root'
cg['bones'].insert(0, {'name': 'root', 'pivot': [0, 0, 0], 'rotation': root_tilt})  # the airframe's tilt
cg['description']['identifier'] = 'geometry.eurofighter_commands'
json.dump(cmd, open(MODELS + 'eurofighter_commands.geo.json', 'w'), separators=(',', ':'))

anim = json.load(open(SRC + 'eurofighter.animation.json'))
clips = anim['animations']
if 'animation.eurofighter.gear-down' in clips:  # older exports named the down clip gear-up2
    clips.pop('animation.eurofighter.gear-up2', None)
anim['animations'] = {k.replace('eurofighter', 'rafale').replace('-', '_').replace('gear_up2', 'gear_down'): v for k, v in clips.items()}
# air_brake_up deploys the brake (0 -> 60 deg), air_brake_down stows it: RafaleEntity plays them on the S key
assert set(anim['animations']) == {'animation.rafale.gear_up', 'animation.rafale.gear_down',
                                   'animation.rafale.air_brake_up', 'animation.rafale.air_brake_down'}, list(anim['animations'])
# 30 mm muzzle flash (bone `flare`): same clips as the Rafale, SBW plays them by name; scale 0 at frame 0 and at rest
rafale = json.load(open(RES + 'assets/ultimaratio/animations/bedrock/vehicle/rafale_c.animation.json'))
anim['animations'].update({k: v for k, v in rafale['animations'].items() if k.startswith('animation.cannon.')})
json.dump(anim, open(RES + 'assets/ultimaratio/animations/bedrock/vehicle/eurofighter.animation.json', 'w'), indent='\t')
shutil.copy(SRC + 'eurofighter.png', RES + 'assets/ultimaratio/textures/bedrock/vehicle/eurofighter.png')

# Liveries: the livery bone maps the first fin flag (23x14 at 1,478) and roundel (18x18 at 1,493), the German ones;
# the British and Italian ones sit right of them, every 24 px (flags) and 19 px (roundels). Each skin is the texture with its pair copied over the German pair.
from PIL import Image
tex = Image.open(SRC + 'eurofighter.png').convert('RGBA')
FLAG, ROUNDEL = (1, 478, 24, 492), (1, 493, 19, 511)
for k, name in ((1, 'raf'), (2, 'aeronautica_militare')):
    skin = tex.copy()
    for (x0, y0, x1, y1), step in ((FLAG, 24), (ROUNDEL, 19)):
        skin.paste(tex.crop((x0 + k * step, y0, x1 + k * step, y1)), (x0, y0))
    skin.save(RES + f'assets/ultimaratio/textures/bedrock/vehicle/eurofighter_{name}.png')
print(len(bones), 'bones,', len(obb), 'OBBs')

"""Imports the user's Blockbench A400M (Downloads/a400m.geo.json, a400m.animation.json, A400M.png) into the mod;
the texture is the user's own, copied as is (French livery); the four other air forces swap the `livery` decals (end of script).
Rerun it after every Blockbench export. (The old OBJ converter that used to live here overwrote Downloads/a400m.geo.json.)

- Ailerons LFLAP1/RFLAP1 and flaps LFLAP2/RFLAP2 become move_aileronL/R, move_flapL/R so SBW's baker keeps them (A400mRenderer moves them); the bone tree
  otherwise follows SBW's AC-130H (move_prop1..4, move_tailWingHL/HR/V), the gear and cargo bones stay because the
  animation file names them.
- The `hitbox` bone is dropped from the runtime geo and written as the OBB list of data/.../a400m.json
  (Size = half extents, Position = centre, vehicle = (x/16, y/16, -z/16)); the four nacelles get engine parts."""
import os
import json
import math, shutil
from vsr700_geo import orient

SRC = os.path.expanduser('~/Downloads/')
RES = 'src/main/resources/'
RENAME = {'LFLAP1': 'move_aileronL', 'RFLAP1': 'move_aileronR', 'LFLAP2': 'move_flapL', 'RFLAP2': 'move_flapR'}
NACELLE = [44, 42, 89]

geo = json.load(open(SRC + 'a400m.geo.json'))
g = geo['minecraft:geometry'][0]
hitbox = next(b for b in g['bones'] if b['name'] == 'hitbox')
# hitbox children: soute1_hitbox turns with the ramp (A400mEntity "Ramp" transform, about the soute1 hinge)
ramp_box = next((b for b in g['bones'] if b['name'] == 'soute1_hitbox'), None)
assert all(b.get('parent') != 'hitbox' or b is ramp_box for b in g['bones']), 'unknown hitbox child bone'
g['bones'] = [b for b in g['bones'] if b is not hitbox and b is not ramp_box]
for b in g['bones']:
    b['name'] = RENAME.get(b['name'], b['name'])
    if 'parent' in b:
        b['parent'] = RENAME.get(b['parent'], b['parent'])
g['description']['identifier'] = 'geometry.a400m'
# one flat outward normal per face, like every UR mesh (vsr700_geo.py): the exporter's normals shade wrongly
for b in g['bones']:
    mesh = b.get('poly_mesh')
    if mesh:
        mesh['normals'] = [[round(x, 5) for x in n] for n in orient(mesh['positions'], mesh['polys'], vote=False)]
        for i, poly in enumerate(mesh['polys']):
            for v in poly:
                v[1] = i
json.dump(geo, open(RES + 'assets/ultimaratio/models/bedrock/vehicle/a400m.geo.json', 'w'), separators=(',', ':'))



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
    """Bedrock cube rotation -> SBW CustomRotate (deg). Blockbench turns a cube Z, then Y, then X with the x and z angles
    negated in the geo's frame (its own frame mirrors x); the vehicle frame flips z, so there the matrix is
    Rz(-rz) Ry(-ry) Rx(rx). SBW builds Ry(a) Rx(b) Rz(c) (VehicleEntity OBB update): solve for a, b, c."""
    r = [math.radians(v) for v in rot]
    m = mul(mul(rz(-r[2]), ry(-r[1])), rx(r[0]))
    b = math.asin(max(-1, min(1, -m[1][2])))
    a = math.atan2(m[0][2], m[2][2])
    c = math.atan2(m[1][0], m[1][1])
    back = mul(mul(ry(a), rx(b)), rz(c))
    assert all(abs(back[i][j] - m[i][j]) < 1e-6 for i in range(3) for j in range(3)), rot
    return m, [round(math.degrees(v), 3) for v in (b, a, c)]  # CustomRotate is [x, y, z]


def ramp_hinge():
    """soute1's hinge in the vehicle frame (blocks); A400mEntity.RAMP_HINGE must match. Its -3 deg rest tilt is added there."""
    pv = ramp_box['pivot']
    soute1 = next(b for b in g['bones'] if b['name'] == 'soute1')
    assert pv == soute1['pivot'] and ramp_box.get('rotation') == soute1.get('rotation') == [-3, 0, 0], 'ramp hitbox must share soute1 pivot and rest tilt'
    return [pv[0] / 16, pv[1] / 16, -pv[2] / 16]


obb = []
for c in hitbox['cubes'] + (ramp_box['cubes'] if ramp_box else []):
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
    if ramp_box and c in ramp_box['cubes']:
        # relative to the hinge, in the ramp's unturned frame: the entity turns it by the rest tilt plus the animation
        h = ramp_hinge()
        box['Position'] = [round(box['Position'][i] - h[i], 4) for i in range(3)]
        box = {'Transform': 'Ramp', 'Rotation': 'Ramp', **box}
    if s == NACELLE:  # SBW convention (AC-130H): left wing engines = MainEngine, right = SubEngine
        box = {'Part': 'MainEngine' if box['Position'][0] > 0 else 'SubEngine', **box}
    obb.append(box)
assert sum('Part' in b for b in obb) == 4, 'expected 4 nacelle hitboxes'
data_path = RES + 'data/ultimaratio/sbw/vehicles/a400m.json'
data = json.load(open(data_path, encoding='utf-8'))
data['OBB'] = obb
json.dump(data, open(data_path, 'w', encoding='utf-8'), indent=2, ensure_ascii=False)

shutil.copy(SRC + 'a400m.animation.json', RES + 'assets/ultimaratio/animations/bedrock/vehicle/a400m.animation.json')
shutil.copy(SRC + 'A400M.png', RES + 'assets/ultimaratio/textures/bedrock/vehicle/a400m.png')

# Liveries: the `livery` bone maps its faces on the French decals of the user's sheet (fin flag, fuselage name,
# roundels). Each air force copies its own decals over those slots. Sheet order differs per row.
from PIL import Image
FLAG, NAME, ROUNDEL = (2, 1979, 23, 14, 24), (2, 1994, 54, 6, 7), (1, 2029, 18, 18, 19)  # slot x, y, w, h, step
LIVERY = {  # id: (skin name, flag column, name row, roundel column)
    'vanilla': ('Armée de l\'Air', 0, 4, 0),
    'raf': ('Royal Air Force', 1, 2, 2),
    'luftwaffe': ('Luftwaffe', 2, 3, 1),
    'ejercito_del_aire': ('Ejército del Aire', 3, 1, 3),
    'belgian_air_force': ('Belgian Air Force', 4, 0, 4),
}
sheet = Image.open(SRC + 'A400M.png').convert('RGBA')
skins = []
for prio, (sid, (name, *picks)) in enumerate(LIVERY.items(), 1):
    tex = sheet.copy()
    for (x, y, w, h, step), k, slot in zip((FLAG, NAME, ROUNDEL), picks, (0, 4, 0)):
        horiz = step != NAME[4]  # flags and roundels sit side by side, names one under the other
        src = (x + step * k, y, x + step * k + w, y + h) if horiz else (x, y + step * k, x + w, y + step * k + h)
        dst = (x, y) if horiz else (x, y + step * slot)
        tex.paste(sheet.crop(src), dst)
    file = 'a400m.png' if sid == 'vanilla' else f'a400m_{sid}.png'
    tex.save(RES + 'assets/ultimaratio/textures/bedrock/vehicle/' + file)
    skins.append({'Id': sid, 'Name': name, 'Texture': 'ultimaratio:textures/bedrock/vehicle/' + file, 'Priority': prio})
assert sheet.tobytes() == Image.open(RES + 'assets/ultimaratio/textures/bedrock/vehicle/a400m.png').convert('RGBA').tobytes(), 'French skin must be the sheet as is'
json.dump({'Skins': skins}, open(RES + 'data/ultimaratio/sbw/vehicle_skins/a400m.json', 'w', encoding='utf-8'), indent=2, ensure_ascii=False)
print(len(g['bones']), 'bones,', len(obb), 'OBBs', '; ramp hinge', ramp_hinge() if ramp_box else None)

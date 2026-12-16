"""Imports Downloads/SNLE.geo.json + triomphant.png (Le Triomphant SSBN) for the mod. Rerun it after every Blockbench
export, from the project root: python tools/snle_geo.py

- Blockbench size (SCALE = 1), keel lifted to y = 0 (the entity stands on its keel);
- the bow is on +Z in Blockbench: root is turned 180 deg, like the HADES truck (vehicle = (-x/16, y/16 + 1.875, z/16) from Blockbench px);
- moving-propeller -> move_propeller, so SBW's model baker keeps the bone (TriomphantRenderer spins it);
- the flat name plates are thickened by half a px each side so they do not z-fight with the hull;
- poly meshes get one flat outward normal per face, like every other Ultima Ratio mesh (see vsr700_geo.py)."""
import os
import json, shutil
from vsr700_geo import orient

SRC = os.path.expanduser('~/Downloads/')
RES = 'src/main/resources/assets/ultimaratio/'
SCALE, LIFT = 1, 30  # LIFT in scaled px: the keel is at y = -30 in Blockbench
PROUD = 0.5
RENAME = {'moving-propeller': 'move_propeller'}

def move(p):
    return [p[0] * SCALE, p[1] * SCALE + LIFT, p[2] * SCALE]

geo = json.load(open(SRC + 'SNLE.geo.json'))
model = geo['minecraft:geometry'][0]
model['description']['identifier'] = 'geometry.triomphant'
for bone in model['bones']:
    bone['name'] = RENAME.get(bone['name'], bone['name'])
    if 'parent' in bone:
        bone['parent'] = RENAME.get(bone['parent'], bone['parent'])
    else:
        bone['rotation'] = [0, 180, 0]
    bone['pivot'] = move(bone['pivot'])
    for cube in bone.get('cubes', []):
        cube['origin'] = move(cube['origin'])
        cube['size'] = [s * SCALE for s in cube['size']]
        if 'pivot' in cube:
            cube['pivot'] = move(cube['pivot'])
        if 'inflate' in cube:
            cube['inflate'] *= SCALE
        # the name plates are flat cubes 0.1 px off the hull: too close for the depth buffer at this size, so they are
        # thickened to stand PROUD of it (same fix as mq9_geo.py; per-face UVs keep the picture as it is)
        flat = [axis for axis in range(3) if cube['size'][axis] < 0.1]
        if len(flat) == 1:
            cube['origin'][flat[0]] -= PROUD
            cube['size'][flat[0]] += 2 * PROUD
    mesh = bone.get('poly_mesh')
    if mesh:
        mesh['positions'] = [move(p) for p in mesh['positions']]
        mesh['normals'] = [[round(x, 5) for x in n] for n in orient(mesh['positions'], mesh['polys'], vote=False)]
        for index, poly in enumerate(mesh['polys']):
            for vertex in poly:
                vertex[1] = index

json.dump(geo, open(RES + 'models/bedrock/vehicle/triomphant.geo.json', 'w'), indent=1)
shutil.copy(SRC + 'triomphant.png', RES + 'textures/bedrock/vehicle/triomphant.png')
print(len(model['bones']), 'bones imported')

# hatch animations: the user draws trap1 (a left hatch) and trap2 (a right one) in SNLE.animation.json; every other hatch
# on the same side opens the same way. Left: 1 3 5 7 16 14 12 10. Right: 2 4 6 8 15 13 11 9.
LEFT = [1, 3, 5, 7, 16, 14, 12, 10]
RIGHT = [2, 4, 6, 8, 15, 13, 11, 9]
anims = json.load(open(SRC + 'SNLE.animation.json'))
source = anims['animations']
out = {}
for side, ids in ((1, LEFT), (2, RIGHT)):
    template = source['animation.trap%d.open' % side]
    for n in ids:
        anim = json.loads(json.dumps(template))
        anim['bones'] = {'trap%d' % n: template['bones']['trap%d' % side]}
        out['animation.trap%d.open' % n] = anim
anims['animations'] = out
json.dump(anims, open(RES + 'animations/bedrock/vehicle/triomphant.animation.json', 'w'), indent=1)
print(len(out), 'hatch animations')

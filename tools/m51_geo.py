"""Imports Downloads/M51_missile.geo.json + m51.png (the M51 missile) for the mod. Rerun it after every Blockbench
export, from the project root: python tools/m51_geo.py

The model is kept as drawn; only the identifier is lowercased and the poly mesh gets one flat outward normal per face,
like every other Ultima Ratio mesh (see vsr700_geo.py): the exporter's smooth normals shade the faces wrongly."""
import os
import json, shutil
from vsr700_geo import orient

SRC = os.path.expanduser('~/Downloads/')
RES = 'src/main/resources/assets/ultimaratio/'
VOTE = False  # open pieces (nose cone, tube) trust the exporter's winding: the ray vote is fooled by their open ends

geo = json.load(open(SRC + 'M51_missile.geo.json'))
model = geo['minecraft:geometry'][0]
model['description']['identifier'] = 'geometry.m51_missile'
for bone in model['bones']:
    mesh = bone.get('poly_mesh')
    if mesh:
        mesh['normals'] = [[round(x, 5) for x in n] for n in orient(mesh['positions'], mesh['polys'], vote=VOTE)]
        # check: the missile is a body of revolution about the z axis, so every side face must point away from it
        bad = 0
        for index, poly in enumerate(mesh['polys']):
            pts = [mesh['positions'][v[0]] for v in poly]
            cx, cy = sum(p[0] for p in pts) / len(pts), sum(p[1] for p in pts) / len(pts)
            n = mesh['normals'][index]
            if abs(n[2]) < 0.9 and n[0] * cx + n[1] * cy < 0:
                bad += 1
        print('inward side faces:', bad, 'of', len(mesh['polys']))
        for index, poly in enumerate(mesh['polys']):
            for vertex in poly:
                vertex[1] = index

# the motor plume is drawn with SBW's flare.png, whose UVs the HADES model gives for a 128 px sheet; this model's sheet is
# larger, so the plume's UVs grow with it or they would sample a corner of the flare picture
grow = model['description']['texture_width'] / 128
for bone in model['bones']:
    if bone['name'] == 'flare':
        for cube in bone['cubes']:
            for face in cube['uv'].values():
                face['uv'] = [v * grow for v in face['uv']]
                face['uv_size'] = [v * grow for v in face['uv_size']]

json.dump(geo, open(RES + 'models/bedrock/projectile/m51_missile.geo.json', 'w'), indent=1)
shutil.copy(SRC + 'm51.png', RES + 'textures/bedrock/projectile/m51_missile.png')

"""Imports the Rafale dashboard (Downloads/rafale_commands.geo.json). Rerun it after every Blockbench export.

radar_display and translucent become move_* so SBW's baker keeps them. radar_display's pilot-side (south) face is mapped to a
whole texture: the game draws the live radar picture on it (FighterRadarClient).
The airframe's `root` tilt (-2 deg X, rafale_c.geo.json) is put back: an export of the dashboard alone does not carry it."""
import os
import json

SRC = os.path.expanduser('~/Downloads/rafale_commands.geo.json')
OUT = 'src/main/resources/assets/ultimaratio/models/bedrock/vehicle/rafale_commands.geo.json'
RENAME = {'radar_display': 'move_radar_display', 'translucent': 'move_translucent'}

geo = json.load(open(SRC))
g = geo['minecraft:geometry'][0]
bones = {b['name']: b for b in g['bones']}
assert set(RENAME) <= set(bones), 'missing radar_display / translucent bone in the export'
assert not any('poly_mesh' in b for b in g['bones']), 'poly_mesh: flatten its normals, see CLAUDE.md'
size = [g['description']['texture_width'], g['description']['texture_height']]
screen, = bones['radar_display']['cubes']
for name, face in screen['uv'].items():
    face['uv'], face['uv_size'] = [0, 0], (size if name == 'south' else [0, 0])
for b in g['bones']:
    b['name'] = RENAME.get(b['name'], b['name'])
    if 'parent' in b:
        b['parent'] = RENAME.get(b['parent'], b['parent'])
if 'root' not in bones:
    for b in g['bones']:
        b.setdefault('parent', 'root')
    g['bones'].insert(0, {'name': 'root', 'pivot': [0, 0, 0], 'rotation': [-2, 0, 0]})
json.dump(geo, open(OUT, 'w'), separators=(',', ':'))

"""Imports Downloads/airdrop_crate.geo.json + airdrop_crate.png (A400M airdrop crate) for the mod. Rerun after every
Blockbench export, from the project root: python tools/airdrop_crate_geo.py

Cubes only (no poly_mesh, so nothing to re-orient). Loaded as a "projectile" model by SBW's listener. The HITBOX bone
is exported with real UVs and the baker folds bones, so its box would be drawn: its UVs are zeroed here, like in Blockbench."""
import os, json, shutil

SRC = os.path.expanduser('~/Downloads/')
RES = 'src/main/resources/assets/ultimaratio/'

geo = json.load(open(SRC + 'airdrop_crate.geo.json'))
for bone in geo['minecraft:geometry'][0]['bones']:
    if bone['name'] == 'HITBOX':
        for cube in bone['cubes']:
            for face in cube['uv'].values():
                face['uv_size'] = [0, 0]
os.makedirs(RES + 'models/bedrock/projectile', exist_ok=True)
json.dump(geo, open(RES + 'models/bedrock/projectile/airdrop_crate.geo.json', 'w'), indent='\t')
shutil.copy(SRC + 'airdrop_crate.png', RES + 'textures/bedrock/projectile/airdrop_crate.png')

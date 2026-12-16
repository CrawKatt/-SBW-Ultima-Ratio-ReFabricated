"""Imports Downloads/mq-9-reaper.* for the mod. Rerun it after every Blockbench export.

The dummies_* bones become SBW's dummy_* ones (weapon index shifted by one), the pusher propeller is renamed move_propeller so SBW's model baker keeps it (Mq9ReaperRenderer spins it) and the
bone name with a space is fixed. Everything else is copied as exported: the gear clips are played by name from
Mq9ReaperEntity, the other bones are folded into BODY by the baker."""
import os
import json, re, shutil
from PIL import Image

SRC = os.path.expanduser('~/Downloads/')
RES = 'src/main/resources/assets/ultimaratio/'
RENAME = {'propellerBase': 'move_propeller', 'kamera': 'move_kamera', 'cam': 'move_cam', 'LIGHRS 1': 'LIGHRS_1'}

def rename(name):
    # dummies_<seat>_<weapon, 1-based>_<n> -> SBW's dummy_<seat>_<weapon, 0-based>_<n> (missile shown under the wing)
    m = re.fullmatch(r'dummies_(\d+)_(\d+)_(\d+)', name)
    return 'dummy_%s_%d_%s' % (m[1], int(m[2]) - 1, m[3]) if m else RENAME.get(name, name)

TEXTURE = Image.open(SRC + 'MQ-9-france.png').convert('RGBA')

def visible(face):
    """True if any texel the face maps to is not fully transparent."""
    (u, v), (w, h) = face['uv'], face['uv_size']
    box = (int(min(u, u + w)), int(min(v, v + h)), int(max(u, u + w)), int(max(v, v + h)))
    return box[2] > box[0] and box[3] > box[1] and TEXTURE.crop(box).getchannel('A').getextrema()[1] > 0

geo = json.load(open(SRC + 'mq-9-reaper.geo.json'))
for bone in geo['minecraft:geometry'][0]['bones']:
    bone['name'] = rename(bone['name'])
    if 'parent' in bone:
        bone['parent'] = rename(bone['parent'])
# The "ARMEE DE L'AIR" plates and the wing roundels are flat cubes (0 to 0.025 px thick on one axis), flush with the
# surface they decorate: in game the depth buffer cannot tell them from it and the markings vanish. Per-face UVs make
# thickening safe: 0.6 px each side on the flat axis, so they stand 0.6 px proud (the plane stays the same).
PROUD = 0.6
for bone in geo['minecraft:geometry'][0]['bones']:
    for cube in bone.get('cubes', []):
        flat = [axis for axis in range(3) if cube['size'][axis] < 0.1]
        if len(flat) == 1 and all(cube['size'][a] > 1 for a in range(3) if a != flat[0]):
            axis = flat[0]
            cube['origin'][axis] -= PROUD
            cube['size'][axis] += 2 * PROUD
            # Blockbench draws back faces, Minecraft culls them: the text was painted (u-mirrored) on the inner side face,
            # so the outer one is empty and shows the fuselage. The empty side face gets the other's UV, u flipped back.
            faces = cube.get('uv', {})
            # the edges had no area in Blockbench; thickened, their opaque texels draw a dark frame round the marking
            for edge in {0: ('north', 'south', 'up', 'down'), 1: ('north', 'south', 'east', 'west'), 2: ('east', 'west', 'up', 'down')}[axis]:
                faces.pop(edge, None)
            if axis == 0 and 'east' in faces and 'west' in faces:
                for empty, full in (('east', 'west'), ('west', 'east')):
                    if not visible(faces[empty]) and visible(faces[full]):
                        (u, v), (w, h) = faces[full]['uv'], faces[full]['uv_size']
                        faces[empty] = {'uv': [u + w, v], 'uv_size': [-w, h]}

json.dump(geo, open(RES + 'models/bedrock/vehicle/mq9_reaper.geo.json', 'w'), indent=2)

shutil.copy(SRC + 'mq-9-reaper.animation.json', RES + 'animations/bedrock/vehicle/mq9_reaper.animation.json')
# Liveries (same air forces as the A400M): the `livery` bone maps its faces on the French name (row 4) and roundel
# (column 0) of the user's sheet; each skin copies its own decals over those two slots. French = the sheet as is.
LIVERY = {  # id: (skin name, name row, roundel column)
    'vanilla': ("Armée de l'Air", 4, 0),
    'raf': ('Royal Air Force', 2, 2),
    'luftwaffe': ('Luftwaffe', 3, 1),
    'ejercito_del_aire': ('Ejército del Aire', 1, 3),
    'belgian_air_force': ('Belgian Air Force', 0, 4),
}
name_box = lambda row: (159, 360 + 7 * row, 213, 366 + 7 * row)
roundel_box = lambda col: (158 + 19 * col, 395, 176 + 19 * col, 413)
skins = []
for prio, (sid, (label, row, col)) in enumerate(LIVERY.items(), 1):
    tex = TEXTURE.copy()
    tex.paste(TEXTURE.crop(name_box(row)), name_box(4)[:2])
    tex.paste(TEXTURE.crop(roundel_box(col)), roundel_box(0)[:2])
    assert sid != 'vanilla' or tex.tobytes() == TEXTURE.tobytes(), 'French skin must be the sheet as is'
    file = 'mq9_reaper.png' if sid == 'vanilla' else f'mq9_reaper_{sid}.png'
    tex.save(RES + 'textures/bedrock/vehicle/' + file)
    skins.append({'Id': sid, 'Name': label, 'Texture': 'ultimaratio:textures/bedrock/vehicle/' + file, 'Priority': prio})
json.dump({'Skins': skins}, open('src/main/resources/data/ultimaratio/sbw/vehicle_skins/mq9_reaper.json', 'w', encoding='utf-8'), indent=2, ensure_ascii=False)
print(len(geo['minecraft:geometry'][0]['bones']), 'bones imported,', len(skins), 'skins')

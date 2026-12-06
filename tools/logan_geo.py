"""Renault Logan: Downloads/renault_logan.geo.json -> the mod's geo, and the OBB of its data file.

The export already faces north (-Z) in Blockbench, like SBW's pickup: kept as is, never turned.
Model to data coordinates (same as sodayo_pick_up): data = (x, y, -z) / 16.
The "hitbox" bone is kept: the user un-renders it in Blockbench (zero-size UVs), everything renders from the geo and
textures. Its cubes become the data OBB.
SBW rests the "Collision" OBB on the ground: it is the body box stretched down to y = 0, or the wheels sink.
Wheels, seats and engine are placed from the wheel bones and the steering wheel ("volant"), in fractions of the
wheelbase, so a rescaled export needs no hand edit.
Blockbench draws faces from both sides, the game culls back faces: where a cube's texture has holes (alpha 0, e.g. the
grille under the plate) you would see through it in game. So every such cube also gets its faces turned inwards, as
zero-thick planes, and the game shows what Blockbench shows. Cubes only (no poly_mesh), so no normal fix is needed. Run from the -SBW-Ultima-Ratio root.
"""
import json
import os

from PIL import Image

SRC = os.path.expanduser('~/Downloads/renault_logan.geo.json')
DST = 'src/main/resources/assets/ultimaratio/models/bedrock/vehicle/renault_logan.geo.json'
DATA = 'src/main/resources/data/ultimaratio/sbw/vehicles/renault_logan.json'
COLOURS = ('grey', 'red', 'blue', 'black')
TEXTURES = [os.path.expanduser(f'~/Downloads/renault_logan_{c}.png') for c in COLOURS]
EPS = 0.01
# face -> (axis, at the max side?, opposite face). Bedrock geo: east is at -X, west at +X.
FACES = {'north': (2, False, 'south'), 'south': (2, True, 'north'), 'east': (0, False, 'west'),
         'west': (0, True, 'east'), 'down': (1, False, 'up'), 'up': (1, True, 'down')}


def alphas(images, face):
    """Alpha values of the face's texels, over every colour."""
    u, v = face['uv']
    du, dv = face['uv_size']
    out = set()
    for im in images:
        w, h = im.size
        for x in range(int(min(u, u + du)), int(max(u, u + du))):
            for y in range(int(min(v, v + dv)), int(max(v, v + dv))):
                out.add(im.getpixel((x % w, y % h))[3])
    return out


def inward_planes(cube, images):
    """The cube's visible faces seen from inside, if a hole in its texture lets you look in."""
    seen = {f: alphas(images, fd) for f, fd in cube['uv'].items()}
    if not any(0 in a for a in seen.values()):
        return []
    inf = cube.get('inflate', 0)
    lo = [o - inf for o in cube['origin']]
    size = [s + 2 * inf for s in cube['size']]
    planes = []
    for face, a in seen.items():
        if a == {0} or not a:  # nothing drawn on that face
            continue
        axis, at_max, opposite = FACES[face]
        origin, dims = list(lo), list(size)
        origin[axis] = lo[axis] + size[axis] - EPS if at_max else lo[axis] + EPS
        dims[axis] = 0
        (u, v), (du, dv) = cube['uv'][face]['uv'], cube['uv'][face]['uv_size']
        # seen from the other side the picture is mirrored; down/up already differ by a flipped V in the export
        uv = {'uv': [u, v + dv], 'uv_size': [du, -dv]} if axis == 1 else {'uv': [u + du, v], 'uv_size': [-du, dv]}
        plane = {'origin': [round(x, 5) for x in origin], 'size': [round(x, 5) for x in dims], 'uv': {opposite: uv}}
        for k in ('pivot', 'rotation'):
            if k in cube:
                plane[k] = cube[k]
        planes.append(plane)
    return planes


def obb(cube):
    o, s = cube['origin'], cube['size']
    center = [(o[0] + s[0] / 2) / 16, (o[1] + s[1] / 2) / 16, -(o[2] + s[2] / 2) / 16]
    return {'Size': [round(v / 32, 5) for v in s], 'Position': [round(v, 5) + 0.0 for v in center]}


def point(p):
    return [round(p[0] / 16, 4) + 0.0, round(p[1] / 16, 4), round(-p[2] / 16, 4) + 0.0]


def seat(x, y, z, side):
    # the seat sits below the floor line (rides low in the car): step out at ground level, not into it
    return {'IsEnclosed': True, 'Transform': 'Vehicle', 'Position': [x, y, z], 'RotateWithVehicle': True,
            'MinPitch': -60, 'MaxPitch': 60, 'MinYaw': -95, 'MaxYaw': 95,
            'DismountInfo': {'Transform': 'Vehicle', 'Position': [side, max(y, 0.1), z]}}


def place(vehicle, bones, half_width):
    wheels = {n: point(bones[n]['pivot']) for n in ('wheelL0Turn', 'wheelR0Turn', 'wheelL1', 'wheelR1')}
    front = wheels['wheelL0Turn'][2]
    wb = front - wheels['wheelL1'][2]
    r = wheels['wheelL1'][1]  # the tyres touch the ground: radius = height of the axle
    assert wb > 1 and r > 0.1, (wb, r)
    obb = [{'Part': 'MainEngine', 'Size': [round(0.15 * wb, 4), round(0.075 * wb, 4), round(0.112 * wb, 4)],
            'Position': [0.0, round(r + 0.137 * wb, 4), round(front + 0.087 * wb, 4)]}]
    for n, w in wheels.items():
        obb.append({'Part': 'WheelLeft' if 'L' in n[5] else 'WheelRight',
                    'Size': [round(0.05 * wb, 4), r, r], 'Position': w})
    vehicle['TerrainCompat'] = [[w[0], 0, w[2]] for w in wheels.values()]
    vx, vy, vz = point(bones['volant']['pivot'])
    x, y, side = round(abs(vx), 4), round(vy - 0.44 * wb, 4), round(half_width + 0.5, 4)
    zf, zr = round(vz - 0.167 * wb, 4), round(vz - 0.517 * wb, 4)
    # driver front left (vehicle +X, LHD), passenger front right, three on the rear bench
    vehicle['Seats'] = [seat(x, y, zf, side), seat(-x, y, zf, -side),
                        seat(x, y, zr, side), seat(-x, y, zr, -side), seat(0.0, y, zr, side)]
    return obb


def main():
    with open(SRC, encoding='utf-8') as f:
        data = json.load(f)
    geo = data['minecraft:geometry'][0]
    geo['description']['identifier'] = 'geometry.renault_logan'
    hitbox = next(b for b in geo['bones'] if b['name'] == 'hitbox')
    bones = {b['name']: b for b in geo['bones']}
    images = [Image.open(t).convert('RGBA') for t in TEXTURES]
    added = 0
    for bone in geo['bones']:
        assert 'poly_mesh' not in bone, bone['name']  # would need the normal fix of vsr700_geo.orient
        if bone is hitbox:
            continue
        planes = [p for c in bone.get('cubes', []) for p in inward_planes(c, images)]
        bone.get('cubes', []).extend(planes)
        added += len(planes)
    print('inward planes behind see-through faces:', added)
    with open(DST, 'w', encoding='utf-8') as f:
        json.dump(data, f, indent='\t')

    boxes = [obb(c) for c in hitbox['cubes']]
    biggest = max(boxes, key=lambda b: b['Size'][0] * b['Size'][1] * b['Size'][2])
    top = biggest['Position'][1] + biggest['Size'][1]
    collision = {'Part': 'Collision', 'Size': [biggest['Size'][0], round(top / 2, 5), biggest['Size'][2]],
                 'Position': [biggest['Position'][0], round(top / 2, 5), biggest['Position'][2]]}
    boxes.insert(0, collision)
    with open(DATA, encoding='utf-8') as f:
        vehicle = json.load(f)
    vehicle['OBB'] = boxes + place(vehicle, bones, collision['Size'][0])
    # self-check: the collision box is centred and its bottom is on the ground
    c = boxes[0]
    assert abs(c['Position'][0]) < 0.05 and c['Size'][2] > 1.5 and abs(c['Position'][1] - c['Size'][1]) < 1e-6, c
    with open(DATA, 'w', encoding='utf-8') as f:
        json.dump(vehicle, f, indent=2)
    print('wrote', DST, 'and', len(boxes), 'body OBB in', DATA)


if __name__ == '__main__':
    main()

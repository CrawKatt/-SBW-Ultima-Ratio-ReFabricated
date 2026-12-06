"""Thundart: Downloads/thundart_new.geo.json + new_thundart.png -> the mod's geo, texture and data positions.

The export already faces north (-Z): kept as is. Model to data: data = (x, y, -z) / 16.
Bone names are kept as exported (RUL, verrine_barrel2, silo9..16...): the renderer and animation use those.
The "hitbox" bone is kept (the user un-renders it): its cubes become the damage OBB, "colision" the Collision OBB.
Turret, barrel, silo exits, gunner camera, wheels and seats are read from the bones, so a re-export needs no hand edit.
Run from the -SBW-Ultima-Ratio root.
"""
import json
import os
import shutil

from vsr700_geo import orient

SRC = os.path.expanduser('~/Downloads/thundart_new.geo.json')
TEX = os.path.expanduser('~/Downloads/new_thundart.png')
DST = 'src/main/resources/assets/ultimaratio/models/bedrock/vehicle/thundart.geo.json'
DST_TEX = 'src/main/resources/assets/ultimaratio/textures/bedrock/vehicle/thundart.png'
DATA = 'src/main/resources/data/ultimaratio/sbw/vehicles/thundart.json'
SILOS = ['silo9', 'silo10', 'silo11', 'silo12', 'silo13', 'silo14', 'silo15', 'silo16']  # fire order = silo anims 1..8


def r(v):
    return round(v, 4) + 0.0


def rel(p, base):
    """Data offset of geo point p from geo point base."""
    return [r((p[0] - base[0]) / 16), r((p[1] - base[1]) / 16), r(-(p[2] - base[2]) / 16)]


def obb(cube):
    o, s = cube['origin'], cube['size']
    return {'Size': [r(v / 32) for v in s],
            'Position': rel([o[0] + s[0] / 2, o[1] + s[1] / 2, o[2] + s[2] / 2], [0, 0, 0])}


def main():
    with open(SRC, encoding='utf-8') as f:
        data = json.load(f)
    geo = data['minecraft:geometry'][0]
    geo['description']['identifier'] = 'geometry.thundart'
    for bone in geo['bones']:
        mesh = bone.get('poly_mesh')
        if mesh:
            mesh['normals'] = [[round(x, 5) for x in n] for n in orient(mesh['positions'], mesh['polys'], vote=False)]
            for i, poly in enumerate(mesh['polys']):
                for v in poly:
                    v[1] = i
    with open(DST, 'w', encoding='utf-8') as f:
        json.dump(data, f, indent='\t')
    shutil.copyfile(TEX, DST_TEX)

    b = {x['name']: x for x in geo['bones']}
    piv = lambda n: b[n]['pivot']
    with open(DATA, encoding='utf-8') as f:
        v = json.load(f)
    turret, barrel = piv('turret'), piv('barrel')
    v['TurretPos'] = rel(turret, [0, 0, 0])
    v['BarrelPos'] = rel(barrel, turret)
    v['Weapons']['Main']['ShootPos']['Positions'] = [rel(piv('dummy_2_0_' + s[4:]), barrel) for s in SILOS]
    cam = v['Seats'][2]['CameraPos']
    cam['Position'] = rel(piv('gunner-camera2'), barrel)
    cam['ZoomPosition'] = [cam['Position'][0], r(cam['Position'][1] - 0.05), r(cam['Position'][2] + 3.5)]

    # cab seats: from the steering wheel, same offset as the old cab (volant -> seat: down 15.7, back 11.7 px)
    vx, vy, vz = piv('RUL')
    seat = rel([vx, vy - 15.7, vz + 11.7], [0, 0, 0])
    for i, side in ((0, 1), (1, -1)):
        s = v['Seats'][i]
        s['Position'] = [side * abs(seat[0]), seat[1], seat[2]]
        s['DismountInfo']['Position'] = [side * 1.9, 0.3, r(seat[2] + 0.66)]

    hit = b['hitbox']['cubes']
    col = obb(b['colision']['cubes'][0])
    col['Part'] = 'Collision'
    boxes = [col] + [obb(c) for c in hit]
    # engine under the cab, between the front wheels and the cab floor
    front = rel(piv('wheelL0Turn'), [0, 0, 0])
    boxes.append({'Part': 'MainEngine', 'Size': [0.7, 0.45, 0.9], 'Position': [0.0, r(front[1] + 0.4), front[2]]})
    wheels = ['wheelL0Turn', 'wheelR0Turn', 'wheelL1', 'wheelR1', 'wheelL2', 'wheelR2', 'wheelL3', 'wheelR3']
    radius = r(piv('wheelL1')[1] / 16)  # tyres touch the ground: radius = axle height
    for n in wheels:
        p = rel(piv(n), [0, 0, 0])
        boxes.append({'Part': 'WheelLeft' if n[5] == 'L' else 'WheelRight', 'Size': [0.28, radius, radius], 'Position': p})
    v['OBB'] = boxes
    v['TerrainCompat'] = [[b_['Position'][0], 0.0, b_['Position'][2]] for b_ in boxes if b_.get('Part', '').startswith('Wheel')]

    # self-checks: collision on the ground, 8 silo exits, cab in front of the turret
    assert abs(col['Position'][1] - col['Size'][1]) < 1e-3, col
    assert len(set(map(tuple, v['Weapons']['Main']['ShootPos']['Positions']))) == 8
    assert seat[2] > v['TurretPos'][2], (seat, v['TurretPos'])
    with open(DATA, 'w', encoding='utf-8') as f:
        json.dump(v, f, indent=2)
    print('wrote', DST, DST_TEX, DATA)
    print('turret', v['TurretPos'], 'barrel', v['BarrelPos'], 'seat', seat, 'camera', cam['Position'])


if __name__ == '__main__':
    main()

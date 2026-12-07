"""Logan swarm (militarised Renault Logan): Downloads/Logan_swarm.geo.json -> the mod's geo, and the computed parts of
its data file (OBB, seats, wheels, camera station, drone hatch).

Same car as tools/logan_geo.py (faces north, kept as exported, data = (x, y, -z) / 16), rescaled, plus a Giraffe 1X
radar on the roof ("radar" spins), a camera ("move_cam_right_left" yaw, "move_cap_up_down" pitch, driven by
LoganSwarmRenderer) and a swarm drone hatch ("swarm_out"). No hitbox bone: the body OBB are the Logan's, stretched to this model. Two seats.
Cubes only, so no poly_mesh normal fix. Run from the -SBW-Ultima-Ratio root, again after each export.
"""
import json
import os

from PIL import Image

from logan_geo import inward_planes, place, point

SRC = os.path.expanduser('~/Downloads/Logan_swarm.geo.json')
TEX = os.path.expanduser('~/Downloads/renault_logan_BTF.png')
DST = 'src/main/resources/assets/ultimaratio/models/bedrock/vehicle/logan_swarm.geo.json'
DST_TEX = 'src/main/resources/assets/ultimaratio/textures/bedrock/vehicle/logan_swarm.png'
DATA = 'src/main/resources/data/ultimaratio/sbw/vehicles/logan_swarm.json'
LOGAN_DATA = 'src/main/resources/data/ultimaratio/sbw/vehicles/renault_logan.json'


def subtree(bones, root):
    names = {root}
    for _ in bones:
        names |= {b['name'] for b in bones if b.get('parent') in names}
    return [b for b in bones if b['name'] in names]


def bounds(bones):
    lo, hi = [1e9] * 3, [-1e9] * 3
    for b in bones:
        for c in b.get('cubes', []):
            for i in range(3):
                lo[i] = min(lo[i], c['origin'][i])
                hi[i] = max(hi[i], c['origin'][i] + c['size'][i])
    return lo, hi


def box(lo, hi, y0=None):
    """Data OBB (half extents, centre) of a model-space box; y0 stretches its bottom down to that height."""
    y_lo = lo[1] / 16 if y0 is None else y0
    half = [(hi[0] - lo[0]) / 32, (hi[1] / 16 - y_lo) / 2, (hi[2] - lo[2]) / 32]
    centre = [(lo[0] + hi[0]) / 32, y_lo + half[1], -(lo[2] + hi[2]) / 32]
    return {'Size': [round(v, 4) for v in half], 'Position': [round(v, 4) + 0.0 for v in centre]}


def main():
    with open(SRC, encoding='utf-8') as f:
        data = json.load(f)
    geo = data['minecraft:geometry'][0]
    geo['description']['identifier'] = 'geometry.logan_swarm'
    bones = geo['bones']
    by_name = {b['name']: b for b in bones}
    image = Image.open(TEX).convert('RGBA')
    image.save(DST_TEX)
    added = 0
    for bone in bones:
        assert 'poly_mesh' not in bone, bone['name']  # would need the normal fix of vsr700_geo.orient
        planes = [p for c in bone.get('cubes', []) for p in inward_planes(c, [image])]
        bone.get('cubes', []).extend(planes)
        added += len(planes)
    print('inward planes behind see-through faces:', added)
    with open(DST, 'w', encoding='utf-8') as f:
        json.dump(data, f, indent='\t')

    # no hitbox bone: the Logan's body OBB (from its hitbox), stretched onto this bigger export. Sideways by the
    # wheel track, lengthwise by the wheelbase, upwards by the roof height (the roof bones L/R)
    with open(LOGAN_DATA, encoding='utf-8') as f:
        logan = json.load(f)
    old_wheels = [o['Position'] for o in logan['OBB'] if o.get('Part') == 'WheelLeft']
    old_body = [o for o in logan['OBB'] if o.get('Part') in (None, 'Collision')]
    old_top = max(o['Position'][1] + o['Size'][1] for o in old_body)
    with open(DATA, encoding='utf-8') as f:
        vehicle = json.load(f)
    parts = place(vehicle, by_name, 1.0)
    new_wheels = [o['Position'] for o in parts if o.get('Part') == 'WheelLeft']
    (oz0, oz1), (nz0, nz1) = [sorted(w[2] for w in ws) for ws in (old_wheels, new_wheels)]
    kx = new_wheels[0][0] / old_wheels[0][0]
    ky = bounds(subtree(bones, 'L') + subtree(bones, 'R'))[1][1] / 16 / old_top
    kz = (nz1 - nz0) / (oz1 - oz0)
    body = []
    for o in old_body:
        (sx, sy, sz), (px, py, pz) = o['Size'], o['Position']
        b = {'Size': [round(sx * kx, 4), round(sy * ky, 4), round(sz * kz, 4)],
             'Position': [0.0, round(py * ky, 4), round(nz0 + (pz - oz0) * kz, 4)]}
        body.append(dict(Part='Collision', **b) if o.get('Part') == 'Collision' else b)
    collision = body[0]
    radar = box(*bounds(subtree(bones, 'giraffe')))
    camera = box(*bounds(subtree(bones, 'cam')))
    vehicle['OBB'] = body + [radar, camera] + place(vehicle, by_name, collision['Size'][0])
    # two seats only: the driver and the front passenger
    vehicle['Seats'] = vehicle['Seats'][:2]

    # the front passenger works the camera and the drones: all round view, looks up to the sky
    gunner = vehicle['Seats'][1]
    gunner.update({'MinYaw': -180, 'MaxYaw': 180, 'MinPitch': -30, 'MaxPitch': 85, 'Weapons': ['SwarmDrone'],
                   'HasThermalImaging': True,
                   # sees through the camera all the time; right click only zooms
                   'CameraPos': {'Transform': 'WeaponStationBarrel', 'Position': [0.0, 0.0, 0.15],
                                 'UseFixedCameraPos': True, 'ZoomPosition': [0.0, 0.0, 0.15],
                                 'Direction': 'WeaponStationBarrel'}})
    yaw = point(by_name['move_cam_right_left']['pivot'])
    pitch = point(by_name['move_cap_up_down']['pivot'])
    vehicle['PassengerWeaponStationPos'] = yaw
    vehicle['PassengerWeaponStationBarrelPos'] = [0.0, round(pitch[1] - yaw[1], 4), 0.0]
    shoot = vehicle['Weapons']['SwarmDrone']['ShootPos']
    shoot['Positions'] = [point(by_name['swarm_out']['pivot'])]
    shoot['ShootPositionForHud'] = [yaw[0], pitch[1], yaw[2]]

    # self-check: the collision box is centred, its bottom on the ground; the hatch is on the roof
    assert abs(collision['Position'][0]) < 0.1 and abs(collision['Position'][1] - collision['Size'][1]) < 1e-6, collision
    assert shoot['Positions'][0][1] > collision['Size'][1] * 2 - 0.2, shoot
    with open(DATA, 'w', encoding='utf-8') as f:
        json.dump(vehicle, f, indent=2)
    print('wrote', DST, DST_TEX, 'and', DATA)


if __name__ == '__main__':
    main()

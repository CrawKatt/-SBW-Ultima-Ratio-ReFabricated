"""VBMR Griffon SAN (medical): Downloads/VBMR-SAN.geo.json + VBMR-san.png -> the mod's geo, texture and data file.

Same hull as the VBMR (tools/vbmr_geo.py does the geo, texture and OBB). The data file is the VBMR's with the rear
re-seated: 0 driver, 1 gunner, 2-3 the two rear seats, 4 the stretcher (`bed` bone), where the player lies on his back
(seat Pose "Lie", LieSeatClient), head to the front. VabSanEntity heals seats 2+ with a medical kit, as in the VAB-SAN.
Run from the -SBW-Ultima-Ratio root, after every Blockbench export.
"""
import copy
import json

from vbmr_geo import RES, import_vbmr

DATA = RES + 'data/ultimaratio/sbw/vehicles/'
BODY = 2.0  # lying player, feet to top of the head (32 px)
BACK = 0.125  # lying on his back: the back is this far under the feet pivot
EYE = 1.62  # eye height of a standing player: along the body once lying
FACE = 0.25  # the eyes are on the face, 4 px in front of the body axis: above it once lying

vbmr = json.load(open(DATA + 'vbmr.json', encoding='utf-8'))
san = copy.deepcopy(vbmr)
san['VehicleContainerType'] = 'Small'  # stretcher and medical gear take the room, as on the VAB-SAN
san['VehicleIcon'] = 'ultimaratio:textures/vehicle_icon/vbmr_san_icon.png'  # tools/vbmr_icons.py
json.dump(san, open(DATA + 'vbmr_san.json', 'w', encoding='utf-8'), indent=2, ensure_ascii=False)
bones = import_vbmr('VBMR-SAN.geo.json', 'VBMR-san.png', 'vbmr_san')

san = json.load(open(DATA + 'vbmr_san.json', encoding='utf-8'))
seat_y = vbmr['Seats'][2]['Position'][1]


def rear_seat(bone):
    """VBMR bench seat at this passenger bone: facing inwards, z at the bone pivot like the VBMR's."""
    p = bones[bone]['pivot']
    side = 1 if p[0] > 0 else -1
    z = round(-p[2] / 16, 4) + 0.0
    return {'Transform': 'Vehicle', 'Position': [float(side), seat_y, z], 'IsEnclosed': True, 'RotateWithVehicle': True,
            'Orientation': 90 * side, 'MinPitch': -45, 'MaxPitch': 45, 'MinYaw': -50, 'MaxYaw': 50,
            'DismountInfo': {'Transform': 'Vehicle', 'Position': [2.0 * side, 0.3, round(z, 2)]}}


bed = bones['bed']['cubes'][0]
o, s = bed['origin'], bed['size']
rear, front = -(o[2] + s[2]) / 16, -o[2] / 16
assert front - rear > BODY, 'stretcher shorter than a player'
feet = rear + (front - rear - BODY) / 2  # player centred on the stretcher
stretcher = {
    'Transform': 'Vehicle', 'Pose': 'Lie',
    # the pivot is the feet; VbmrEntity lowers every seat by 0.5, the JSON adds it back
    'Position': [round((o[0] + s[0] / 2) / 16, 4) + 0.0, round((o[1] + s[1]) / 16 + BACK + 0.5, 4), round(feet, 4)],
    'IsEnclosed': True, 'RotateWithVehicle': True,
    'Orientation': 180,  # faces the rear door; lying back, the head goes to the front
    'MinPitch': -30, 'MaxPitch': 90, 'MinYaw': -40, 'MaxYaw': 40,  # up to straight up at the roof
    # first person only (SBW keeps the 3rd person camera): the view starts at the lying player's eyes, not at the
    # standing eye height above his feet, which is through the roof. Vehicle coordinates, so no SEAT_Y here.
    'CameraPos': {'Transform': 'Vehicle', 'UseFixedCameraPos': True,
                  'Position': [round((o[0] + s[0] / 2) / 16, 4) + 0.0, round((o[1] + s[1]) / 16 + BACK + FACE, 4), round(feet + EYE, 4)]},
    'DismountInfo': {'Transform': 'Vehicle', 'Position': [0.0, 0.3, round(rear - 1.8, 2)]},  # out the rear ramp
}
san['Seats'] = san['Seats'][:2] + [rear_seat('passenger9'), rear_seat('passenger2'), stretcher]
json.dump(san, open(DATA + 'vbmr_san.json', 'w', encoding='utf-8'), indent=2, ensure_ascii=False)

json.dump({
    'Animation': 'ultimaratio:animations/bedrock/vehicle/vbmr.animation.json',
    'Models': [{'Model': 'ultimaratio:models/bedrock/vehicle/vbmr_san.geo.json',
                'Texture': 'ultimaratio:textures/bedrock/vehicle/vbmr_san.png'}],
}, open(RES + 'assets/ultimaratio/sbw/vehicles/vbmr_san.json', 'w'), indent=2)

recipe = json.load(open(RES + 'data/ultimaratio/recipes/vbmr.json'))
recipe['result']['entity'] = 'ultimaratio:vbmr_san'
json.dump(recipe, open(RES + 'data/ultimaratio/recipes/vbmr_san.json', 'w'), indent=2)
print(json.dumps(san['Seats'][2:], indent=None))

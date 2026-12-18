"""VBMR Griffon MEPAC: Downloads/VBMR-MEPAC-retex.geo.json + vbmr-mepac-retex.png -> the mod's geo, texture and OBB.

The hull was pasted from the new VBMR in Blockbench, which numbered the pasted bones (base2, turret2, hubL3...): they are
renamed back to what VbmrMepacRenderer, the animations and SBW (wheels) use. The hitbox bone becomes `hitboxes`, which
the renderer hides (this export gives it real UVs). The roof 12.7 mm is SBW's passenger weapon station (HmgYaw/HmgPitch);
the mortar's OBB (Barrel transform) is not in the hitbox bone and is kept from the data file.
Run from the -SBW-Ultima-Ratio root, after every Blockbench export.
"""
from vbmr_geo import PARTS, import_vbmr

RENAME = {
    'hixboxes': 'hitboxes', 'base2': 'base', 'wheels2': 'wheels', 'inside2': 'inside', 'volant2': 'volant',
    'wheelL0Turn2': 'wheelL0Turn', 'hubL3': 'hubL0', 'wheelL3': 'wheelL1', 'hubL4': 'hubL1', 'wheelL4': 'wheelL2', 'hubL5': 'hubL2',
    'wheelR0Turn2': 'wheelR0Turn', 'hubR3': 'hubR0', 'wheelR4': 'wheelR1', 'hubR5': 'hubR1', 'wheelR3': 'wheelR2', 'hubR4': 'hubR2',
    'turret2': 'passengerWeaponStationYaw', 'barrel2': 'passengerWeaponStationPitch',
    'reload2': 'reload', 'cannon2': 'cannon', 'crank2': 'crank',
}
parts = dict(PARTS)
parts[(21, 11, 21)] = {'Transform': 'HmgYaw', 'Rotation': 'HmgYaw'}
parts[(7, 4, 35)] = {'Transform': 'HmgPitch', 'Rotation': 'HmgPitch'}
bones = import_vbmr('VBMR-MEPAC-retex.geo.json', 'vbmr-mepac-retex.png', 'vbmr_mepac', rename=RENAME, hitbox='hitboxes',
                    parts=parts, refs={'HmgYaw': 'passengerWeaponStationYaw', 'HmgPitch': 'passengerWeaponStationPitch'},
                    keep=lambda box: box.get('Transform') == 'Barrel')
# the renamed wheels must sit where their names say (SBW steers the "0" ones, L = +x)
for side in 'LR':
    zs = [bones[f'wheel{side}{n}']['pivot'][2] for n in ('0Turn', '1', '2')]
    assert zs == sorted(zs) and all((bones[f'hub{side}{i}']['parent'] == f'wheel{side}{"0Turn" if i == 0 else i}') for i in range(3)), side
    assert all((bones[f'wheel{side}{n}']['pivot'][0] > 0) == (side == 'L') for n in ('0Turn', '1', '2')), side

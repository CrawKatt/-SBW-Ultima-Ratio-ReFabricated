"""Splits Downloads/samp-t.animation.json (one 23 s deploy clip, one 23 s fold clip) into the four clips MambaEntity
plays: stabilization (0-10 s) + launcher_deploy (10-23 s), launcher_pack (0-13 s) + stabilization_pack (13-23 s).
Keeps the other animations of mamba.animation.json (idle, rams). Run from the -SBW-Ultima-Ratio root."""
import json
import os

SRC = os.path.expanduser('~/Downloads/samp-t.animation.json')
DST = 'src/main/resources/assets/ultimaratio/animations/bedrock/vehicle/mamba.animation.json'
SPLIT_DEPLOY, SPLIT_FOLD, LENGTH = 10.0, 13.0, 23.0
LAUNCHER = {'antenna_main_edge', 'launcher', 'telescopic1', 'telescopic2', 'telescopic3', 'telescopic4',
            'verine_launcher', 'verine_rod'}


def shift(bone, dt):
    out = {}
    for channel, keys in bone.items():
        if isinstance(keys, dict):
            keys = {('%g' % round(float(t) - dt, 4)): v for t, v in keys.items()}
            assert all(float(t) >= 0 for t in keys), (channel, keys)
        out[channel] = keys
    return out


def clip(bones, names, dt, length):
    return {'animation_length': length, 'bones': {b: shift(v, dt) for b, v in bones.items() if b in names}}


src = json.load(open(SRC))['animations']
deploy, fold = src['animation.sampt.deploy']['bones'], src['animation.sampt.deploy2']['bones']
stab = set(deploy) - LAUNCHER
assert set(fold) == set(deploy) and LAUNCHER <= set(deploy)

dst = json.load(open(DST))
anims = dst['animations']
anims['stabilization'] = clip(deploy, stab, 0, SPLIT_DEPLOY)
anims['launcher_deploy'] = clip(deploy, LAUNCHER, SPLIT_DEPLOY, LENGTH - SPLIT_DEPLOY)
anims['launcher_pack'] = clip(fold, LAUNCHER, 0, SPLIT_FOLD)
anims['stabilization_pack'] = clip(fold, stab, SPLIT_FOLD, LENGTH - SPLIT_FOLD)
json.dump(dst, open(DST, 'w'), indent=2)
print({k: (v['animation_length'], len(v.get('bones', {}))) for k, v in anims.items()})

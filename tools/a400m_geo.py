"""Converts Downloads/a400m.obj (Blender export, metres, nose +Z, y up) into Downloads/a400m.geo.json: one poly_mesh bone
per OBJ object, 1 m = 16 px, wheels' lowest point lifted to y = 0, flat outward normal per face (like vsr700_geo.py).
Usage: python tools/a400m_geo.py [--no-interior]   (drops the *_Interior_* objects: cockpit buttons alone are 7.5k faces)"""
import json, math, re, sys
S = 16
SRC = 'C:/Users/Administrator/Downloads/a400m.'
objs, V, VT, cur = {}, [], [], None
for line in open(SRC + 'obj'):
    t = line.split()
    if not t: continue
    if t[0] == 'o': cur = objs.setdefault(t[1], [])
    elif t[0] == 'v': V.append([float(x) for x in t[1:4]])
    elif t[0] == 'vt': VT.append([float(x) for x in t[1:3]])
    elif t[0] == 'f': cur.append([[int(i) - 1 if i else -1 for i in (v.split('/') + ['', ''])[:2]] for v in t[1:]])
objs.pop('Cube', None)  # Blender's default cube
if '--no-interior' in sys.argv:
    objs = {k: v for k, v in objs.items() if 'Interior' not in k}
LITE = '--lite' in sys.argv
if LITE:  # minecraft-like: no cabin/cockpit/glass, wheels and blades as cuboids, big shells welded on a grid
    objs = {k: v for k, v in objs.items() if not re.search(r'Interior|Glass|HUD|ScreensBack|Bulkhead', k)}
GRID = {'Body': .5, 'Engine': .3, 'Tail': .4, 'RefuelingPod': .3, 'Drogue': .25, 'Propeller': .2, 'Nose': .3, 'Wing': .35,
        'Flaps': .25, 'Door': .2, 'Cargo': .2, 'Gear': .15, 'Hatch': .2}  # metres
lift = -min(V[v[0]][1] for f in objs.values() for p in f for v in p)

def P(i):
    x, y, z = V[i]
    return [round(x * S, 4), round((y + lift) * S, 4), round(z * S, 4)]

def normal(pts):  # Newell
    n = [0, 0, 0]
    for i, a in enumerate(pts):
        c = pts[(i + 1) % len(pts)]
        n[0] += (a[1] - c[1]) * (a[2] + c[2]); n[1] += (a[2] - c[2]) * (a[0] + c[0]); n[2] += (a[0] - c[0]) * (a[1] + c[1])
    l = math.sqrt(sum(x * x for x in n)) or 1
    return [round(x / l, 5) for x in n]

def weld(faces, cell):  # vertex clustering; shortcut: a grid snap, thin shells can pinch, lower the cell if so
    cl, out, seen = {}, [], set()
    for f in faces:
        poly = []
        for vi, ti in f:
            k = tuple(int(math.floor(c / cell)) for c in V[vi])
            if k not in cl: cl[k] = [len(cl), [], ti]
            cl[k][1].append(V[vi]); poly.append(cl[k])
        ids = [c[0] for c in poly]
        if len(set(ids)) == len(ids) and tuple(sorted(ids)) not in seen:
            seen.add(tuple(sorted(ids))); out.append(poly)
    base = len(V)
    V.extend([[sum(p[i] for p in c[1]) / len(c[1]) for i in range(3)] for c in sorted(cl.values())])
    return [[(base + c[0], c[2]) for c in poly] for poly in out]

def cuboid(name, faces):
    import numpy as np
    pts = np.array([[V[v[0]][0], V[v[0]][1] + lift, V[v[0]][2]] for f in faces for v in f]) * S
    c = pts.mean(0)
    if name.startswith('Blade'):  # PCA box; rotation convention (Rz Ry Rx) not checked in Blockbench yet
        ax = np.linalg.eigh(np.cov((pts - c).T))[1][:, ::-1]
        if np.linalg.det(ax) < 0: ax[:, 2] *= -1
    else:
        ax = np.eye(3)
    q = (pts - c) @ ax; lo, hi = q.min(0), q.max(0)
    ctr = c + ax @ ((lo + hi) / 2); size = hi - lo
    rot = [math.degrees(math.atan2(ax[2][1], ax[2][2])), math.degrees(math.asin(-ax[2][0])), math.degrees(math.atan2(ax[1][0], ax[0][0]))]
    t = [VT[v[1]] for f in faces for v in f if v[1] >= 0]  # whole object's UV rect on every face: rough colour until painted
    u0, v0 = min(a[0] for a in t) * 2048, (1 - max(a[1] for a in t)) * 2048
    face = {'uv': [round(u0), round(v0)], 'uv_size': [max(1, round(max(a[0] for a in t) * 2048 - u0)), max(1, round((1 - min(a[1] for a in t)) * 2048 - v0))]}
    cube = {'origin': [round(x, 3) for x in ctr - size / 2], 'size': [round(x, 3) for x in size],
            'uv': {d: face for d in ('north', 'south', 'east', 'west', 'up', 'down')}}
    if name.startswith('Blade'):
        cube['pivot'] = [round(x, 3) for x in ctr]; cube['rotation'] = [round(x, 3) for x in rot]
    return cube, [round(x, 3) for x in ctr]

bones, nverts, nfaces, ncubes = [], 0, 0, 0
for name, faces in objs.items():
    if LITE and re.match(r'Wheel|Blade', name):
        cube, ctr = cuboid(name, faces)
        bones.append({'name': re.sub(r'_(A400M|VehiclesWheels)_0$', '', name), 'pivot': ctr, 'cubes': [cube]}); ncubes += 1
        continue
    cell = next((g for k, g in GRID.items() if LITE and name.startswith(k)), 0)
    if cell: faces = weld(faces, cell)
    pos, pmap, uvs, umap, nor, polys = [], {}, [], {}, [], []
    for f in faces:
        poly = []
        for vi, ti in f:
            if vi not in pmap: pmap[vi] = len(pos); pos.append(P(vi))
            u = [round(VT[ti][0], 5), round(1 - VT[ti][1], 5)] if ti >= 0 else [0, 0]
            k = tuple(u)
            if k not in umap: umap[k] = len(uvs); uvs.append(u)
            poly.append([pmap[vi], len(nor), umap[k]])
        nor.append(normal([pos[p[0]] for p in poly]))
        polys.append(poly)
    if not polys: continue
    lo = [min(p[k] for p in pos) for k in range(3)]; hi = [max(p[k] for p in pos) for k in range(3)]
    short = re.sub(r'_(A400M|VehiclesWheels|TranspGlass)(_Interior)?_0$', r'\2', name)
    bones.append({'name': short, 'pivot': [round((a + b) / 2, 3) for a, b in zip(lo, hi)],
                  'poly_mesh': {'normalized_uvs': True, 'positions': pos, 'normals': nor, 'uvs': uvs, 'polys': polys}})
    nverts += len(pos); nfaces += len(polys)

geo = {'format_version': '1.12.0', 'minecraft:geometry': [{'description': {
    'identifier': 'geometry.a400m', 'texture_width': 2048, 'texture_height': 2048,
    'visible_bounds_width': 60, 'visible_bounds_height': 20, 'visible_bounds_offset': [0, 5, 0]}, 'bones': bones}]}
json.dump(geo, open(SRC + ('lite.geo.json' if LITE else 'geo.json'), 'w'), separators=(',', ':'))
print(ncubes, 'cuboids', len(bones), 'bones', nverts, 'verts', nfaces, 'faces, lift', round(lift, 3), 'm')

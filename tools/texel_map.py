"""Texel -> model point for a Bedrock geo (cubes with per-face UV, and poly_mesh with normalized UVs).

Works in Blockbench's frame (the bedrock codec flips x: origin/pivot x negated, rotation x and y negated), where
docs/GUIDE-TEXTURES.md and the AshVehicles guide state the face/UV table: nose -z, up +y, aircraft's right +x.

texels(geo_path) -> dict of numpy arrays, one row per painted texel:
  px, py   texel in the image (image = texture_width x texture_height here)
  P        model point (3), N outward normal (3), bone (index into names), cube (-1 for meshes)
"""
import json
import math
import numpy as np


def _rot(r):
    """Blockbench: Euler ZYX, matrix Rz.Ry.Rx (degrees)."""
    x, y, z = (math.radians(v) for v in r)
    cx, sx, cy, sy, cz, sz = math.cos(x), math.sin(x), math.cos(y), math.sin(y), math.cos(z), math.sin(z)
    rx = np.array([[1, 0, 0], [0, cx, -sx], [0, sx, cx]])
    ry = np.array([[cy, 0, sy], [0, 1, 0], [-sy, 0, cy]])
    rz = np.array([[cz, -sz, 0], [sz, cz, 0], [0, 0, 1]])
    return rz @ ry @ rx


def _bb_rot(r):
    return _rot([-r[0], -r[1], r[2]]) if r else np.eye(3)


def _bb_pt(p):
    return np.array([-p[0], p[1], p[2]], float)


# face -> (normal, point(t, s) from from/to) per the Blockbench (Java) table
def _face_points(face, f, t_, s, ts):
    x1, y1, z1 = f
    x2, y2, z2 = t_
    dx, dy, dz = x2 - x1, y2 - y1, z2 - z1
    one = np.ones_like(ts)
    if face == 'north':
        return np.stack([x2 - ts * dx, y2 - s * dy, z1 * one], -1), (0, 0, -1)
    if face == 'south':
        return np.stack([x1 + ts * dx, y2 - s * dy, z2 * one], -1), (0, 0, 1)
    if face == 'east':
        return np.stack([x2 * one, y2 - s * dy, z2 - ts * dz], -1), (1, 0, 0)
    if face == 'west':
        return np.stack([x1 * one, y2 - s * dy, z1 + ts * dz], -1), (-1, 0, 0)
    if face == 'up':
        return np.stack([x1 + ts * dx, y2 * one, z1 + s * dz], -1), (0, 1, 0)
    return np.stack([x1 + ts * dx, y1 * one, z2 - s * dz], -1), (0, -1, 0)


def _pixels(u1, v1, u2, v2):
    xs = np.arange(math.floor(min(u1, u2) + 1e-6), math.ceil(max(u1, u2) - 1e-6))
    ys = np.arange(math.floor(min(v1, v2) + 1e-6), math.ceil(max(v1, v2) - 1e-6))
    if len(xs) == 0 or len(ys) == 0:
        return None
    X, Y = np.meshgrid(xs, ys)
    X, Y = X.ravel(), Y.ravel()
    return X, Y, (X + 0.5 - u1) / (u2 - u1), (Y + 0.5 - v1) / (v2 - v1)


def _ring_dist(ring, qx, qy):
    """Distance of points to the outline of a polygon (its outer edges, not the triangulation's diagonal)."""
    d = np.full(len(qx), np.inf)
    for a, b in zip(ring, ring[1:] + ring[:1]):
        e = b - a
        ll = e @ e
        if ll < 1e-12:
            continue
        t = np.clip(((qx - a[0]) * e[0] + (qy - a[1]) * e[1]) / ll, 0, 1)
        d = np.minimum(d, np.hypot(qx - a[0] - t * e[0], qy - a[1] - t * e[1]))
    return d


def texels(geo_path):
    g = json.load(open(geo_path))['minecraft:geometry'][0]
    W, H = g['description']['texture_width'], g['description']['texture_height']
    bones = {b['name']: b for b in g['bones']}
    names = [b['name'] for b in g['bones']]

    def chain(name):
        """Bone transforms, innermost first: list of (R, pivot)."""
        out = []
        while name:
            b = bones[name]
            if b.get('rotation') and any(b['rotation']):
                out.append((_bb_rot(b['rotation']), _bb_pt(b.get('pivot', [0, 0, 0]))))
            name = b.get('parent')
        return out

    def to_model(P, N, ch):
        for R, pv in ch:
            P = (P - pv) @ R.T + pv
            N = N @ R.T
        return P, N

    cols = {k: [] for k in ('px', 'py', 'P', 'N', 'bone', 'cube', 'face', 'edist')}
    cube_id = face_id = 0
    for bi, b in enumerate(g['bones']):
        ch = chain(b['name'])
        for c in b.get('cubes', []):
            o, sz = c['origin'], c['size']
            f = np.array([-(o[0] + sz[0]), o[1], o[2]], float)
            t_ = f + np.array(sz, float)
            Rc = _bb_rot(c.get('rotation'))
            pvc = _bb_pt(c.get('pivot', [0, 0, 0]))
            for face, fu in c['uv'].items():
                u, v = fu['uv']
                w, h = fu['uv_size']
                px = _pixels(u, v, u + w, v + h)
                if px is None:
                    continue
                X, Y, ts, s = px
                P, n = _face_points(face, f, t_, s, ts)
                N = np.tile(np.array(n, float), (len(X), 1))
                P = (P - pvc) @ Rc.T + pvc
                N = N @ Rc.T
                P, N = to_model(P, N, ch)
                for k, val in (('px', X), ('py', Y), ('P', P), ('N', N)):
                    cols[k].append(val)
                cols['bone'].append(np.full(len(X), bi))
                cols['cube'].append(np.full(len(X), cube_id))
                cols['face'].append(np.full(len(X), face_id))
                cols['edist'].append(np.minimum.reduce([X - X.min(), X.max() - X, Y - Y.min(), Y.max() - Y]) + 0.5)
                face_id += 1
            cube_id += 1
        m = b.get('poly_mesh')
        if not m:
            continue
        pos = np.array(m['positions'], float) * [-1, 1, 1]
        nor = np.array(m['normals'], float) * [-1, 1, 1] if 'normals' in m else None
        uvs = np.array(m['uvs'], float)
        if m.get('normalized_uvs'):
            uvs = uvs * [W, H]
        uvs[:, 1] = H - uvs[:, 1]  # bedrock mesh UVs count v from the bottom
        for poly in m['polys']:
            idx = [p[0] for p in poly]
            uvi = [p[2] for p in poly]
            if nor is not None:
                nrm = nor[poly[0][1]]
            else:  # no normals in the file: the face's own (winding as exported)
                nrm = np.cross(pos[idx[1]] - pos[idx[0]], pos[idx[2]] - pos[idx[0]])
                nrm = nrm / (np.linalg.norm(nrm) or 1)
            ring = [uvs[k] for k in uvi]
            for tri in ((0, 1, 2), (0, 2, 3))[:len(poly) - 2]:
                A, B, C = (uvs[uvi[k]] for k in tri)
                PA, PB, PC = (pos[idx[k]] for k in tri)
                det = (B[0] - A[0]) * (C[1] - A[1]) - (C[0] - A[0]) * (B[1] - A[1])
                if abs(det) < 1e-9:
                    continue
                xs = np.arange(math.floor(min(A[0], B[0], C[0])), math.ceil(max(A[0], B[0], C[0])))
                ys = np.arange(math.floor(min(A[1], B[1], C[1])), math.ceil(max(A[1], B[1], C[1])))
                if len(xs) == 0 or len(ys) == 0:
                    continue
                X, Y = np.meshgrid(xs, ys)
                X, Y = X.ravel(), Y.ravel()
                qx, qy = X + 0.5, Y + 0.5
                l1 = ((B[0] - qx) * (C[1] - qy) - (C[0] - qx) * (B[1] - qy)) / det
                l2 = ((C[0] - qx) * (A[1] - qy) - (A[0] - qx) * (C[1] - qy)) / det
                l3 = 1 - l1 - l2
                e = -1e-6
                ok = (l1 >= e) & (l2 >= e) & (l3 >= e)
                if not ok.any():
                    continue
                X, Y, l1, l2, l3 = X[ok], Y[ok], l1[ok], l2[ok], l3[ok]
                P = l1[:, None] * PA + l2[:, None] * PB + l3[:, None] * PC
                N = np.tile(nrm, (len(X), 1))
                P, N = to_model(P, N, ch)
                for k, val in (('px', X), ('py', Y), ('P', P), ('N', N)):
                    cols[k].append(val)
                cols['bone'].append(np.full(len(X), bi))
                cols['cube'].append(np.full(len(X), -1))
                cols['face'].append(np.full(len(X), face_id))
                cols['edist'].append(_ring_dist(ring, X + 0.5, Y + 0.5))
            face_id += 1
    out = {k: np.concatenate(v) for k, v in cols.items()}
    keep = (out['px'] >= 0) & (out['px'] < W) & (out['py'] >= 0) & (out['py'] < H)
    out = {k: v[keep] for k, v in out.items()}
    out['names'] = names
    out['size'] = (W, H)
    return out


def render(T, colors, view, scale=1.0):
    """Orthographic point splat of texels. colors: (n,3|4) uint8 per texel. view: 'top','bottom','left','right',
    'front','back','34' (front-left-above). Returns an RGB image array."""
    P = T['P']
    views = {  # (right axis, up axis, toward-viewer axis)
        'top': ((1, 0, 0), (0, 0, -1), (0, 1, 0)),
        'bottom': ((1, 0, 0), (0, 0, 1), (0, -1, 0)),
        'left': ((0, 0, 1), (0, 1, 0), (-1, 0, 0)),  # viewer on the aircraft's left: nose to the left
        'right': ((0, 0, -1), (0, 1, 0), (1, 0, 0)),
        'front': ((-1, 0, 0), (0, 1, 0), (0, 0, -1)),
        'back': ((1, 0, 0), (0, 1, 0), (0, 0, 1)),
    }
    if view == '34':
        f = np.array([-0.6, 0.45, -0.66])
        f /= np.linalg.norm(f)
        r = np.cross([0, 1, 0], f)
        r /= np.linalg.norm(r)
        u = np.cross(f, r)
    else:
        r, u, f = (np.array(a, float) for a in views[view])
    a, b, d = P @ r, P @ u, P @ f
    xi = np.floor((a - a.min()) * scale).astype(int)
    yi = np.floor((b.max() - b) * scale).astype(int)
    k = max(1, int(np.ceil(scale)))  # each texel covers ~1 unit: a k x k block, no gaps
    W, H = xi.max() + k, yi.max() + k
    order = np.argsort(d)  # far first, near overwrite
    img = np.full((H, W, 3), 235, np.uint8)
    for dy in range(k):
        for dx in range(k):
            img[yi[order] + dy, xi[order] + dx] = colors[order, :3]
    return img


def polys(geo_path):
    """Every cube face and mesh polygon in model space: list of (bone index, verts (k,3), uv pixels (k,2))."""
    g = json.load(open(geo_path))['minecraft:geometry'][0]
    W, H = g['description']['texture_width'], g['description']['texture_height']
    bones = {b['name']: b for b in g['bones']}
    out = []

    def chain(name):
        ch = []
        while name:
            b = bones[name]
            if b.get('rotation') and any(b['rotation']):
                ch.append((_bb_rot(b['rotation']), _bb_pt(b.get('pivot', [0, 0, 0]))))
            name = b.get('parent')
        return ch

    def to_model(P, ch):
        for R, pv in ch:
            P = (P - pv) @ R.T + pv
        return P

    corners = np.array([[0, 0], [1, 0], [1, 1], [0, 1]], float)  # (t, s)
    for bi, b in enumerate(g['bones']):
        ch = chain(b['name'])
        for c in b.get('cubes', []):
            o, sz = c['origin'], c['size']
            f = np.array([-(o[0] + sz[0]), o[1], o[2]], float)
            t_ = f + np.array(sz, float)
            Rc = _bb_rot(c.get('rotation'))
            pvc = _bb_pt(c.get('pivot', [0, 0, 0]))
            for face, fu in c['uv'].items():
                u, v = fu['uv']
                w, h = fu['uv_size']
                if not w or not h:
                    continue
                P, _ = _face_points(face, f, t_, corners[:, 1], corners[:, 0])
                P = to_model((P - pvc) @ Rc.T + pvc, ch)
                out.append((bi, P, np.stack([u + corners[:, 0] * w, v + corners[:, 1] * h], -1)))
        m = b.get('poly_mesh')
        if not m:
            continue
        pos = np.array(m['positions'], float) * [-1, 1, 1]
        uvs = np.array(m['uvs'], float)
        if m.get('normalized_uvs'):
            uvs = uvs * [W, H]
        uvs[:, 1] = H - uvs[:, 1]
        for poly in m['polys']:
            out.append((bi, to_model(pos[[p[0] for p in poly]], ch), uvs[[p[2] for p in poly]]))
    return out


def raster(faces, tex, eye, target, size=(960, 640), fov=50, light=(0.4, 0.8, -0.45)):
    """Perspective render with nearest texture sampling and alpha cutout, roughly like the game. tex: RGBA array."""
    Wd, Hd = size
    eye, target = np.array(eye, float), np.array(target, float)
    fwd = target - eye
    fwd /= np.linalg.norm(fwd)
    right = np.cross(fwd, [0, 1, 0])
    right /= np.linalg.norm(right)
    up = np.cross(right, fwd)
    foc = (Wd / 2) / np.tan(np.radians(fov) / 2)
    L = np.array(light, float)
    L /= np.linalg.norm(L)
    img = np.zeros((Hd, Wd, 3))
    img[:] = [150, 190, 230]
    zb = np.full((Hd, Wd), np.inf)
    th, tw = tex.shape[:2]
    for _, V, UV in faces:
        D = V - eye
        cz = D @ fwd
        if (cz < 0.5).any():
            continue
        sx = Wd / 2 + foc * (D @ right) / cz
        sy = Hd / 2 - foc * (D @ up) / cz
        n = np.cross(V[1] - V[0], V[2] - V[0])
        nn = np.linalg.norm(n)
        shade = 0.55 + 0.45 * abs(n @ L) / nn if nn > 1e-9 else 1
        for tri in ((0, 1, 2), (0, 2, 3))[:len(V) - 2]:
            x, y, w = sx[list(tri)], sy[list(tri)], cz[list(tri)]
            x0, x1 = max(int(np.floor(x.min())), 0), min(int(np.ceil(x.max())), Wd - 1)
            y0, y1 = max(int(np.floor(y.min())), 0), min(int(np.ceil(y.max())), Hd - 1)
            if x0 > x1 or y0 > y1:
                continue
            det = (x[1] - x[0]) * (y[2] - y[0]) - (x[2] - x[0]) * (y[1] - y[0])
            if abs(det) < 1e-9:
                continue
            X, Y = np.meshgrid(np.arange(x0, x1 + 1) + 0.5, np.arange(y0, y1 + 1) + 0.5)
            l0 = ((x[1] - X) * (y[2] - Y) - (x[2] - X) * (y[1] - Y)) / det
            l1 = ((x[2] - X) * (y[0] - Y) - (x[0] - X) * (y[2] - Y)) / det
            l2 = 1 - l0 - l1
            inside = (l0 >= 0) & (l1 >= 0) & (l2 >= 0)
            if not inside.any():
                continue
            iw = l0 / w[0] + l1 / w[1] + l2 / w[2]
            depth = 1 / iw
            uv = [(l0 * UV[tri[0], k] / w[0] + l1 * UV[tri[1], k] / w[1] + l2 * UV[tri[2], k] / w[2]) * depth for k in (0, 1)]
            px = np.clip(np.floor(uv[0]).astype(int), 0, tw - 1)
            py = np.clip(np.floor(uv[1]).astype(int), 0, th - 1)
            c = tex[py, px]
            sub = zb[y0:y1 + 1, x0:x1 + 1]
            ok = inside & (depth < sub) & (c[..., 3] > 127)
            sub[ok] = depth[ok]
            img[y0:y1 + 1, x0:x1 + 1][ok] = c[ok, :3] * shade
    return np.clip(img, 0, 255).astype(np.uint8)

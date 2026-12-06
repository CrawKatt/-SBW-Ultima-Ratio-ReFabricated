"""JAS 39C Gripen low poly for Blockbench (Generic model / free format), no texture.
Mostly rotated cuboid plates (fuselage, intakes, wings, canards, fin, gear) + a few meshes
(radome, canopy, nozzle cone). 1 m = 16 px, nose toward -Z, +X = right wing.
Run: python tools/gripen_bb.py  ->  tools/jas39_gripen.bbmodel (+ preview PNGs with --png)
Real dims: length 14.1 m, span 8.4 m (with tip rails), height 4.5 m."""
import json, math, sys, uuid, os
import numpy as np

S, L0 = 16, 7.05                       # px per metre, model centre along the length
OUT = os.path.join(os.path.dirname(os.path.abspath(__file__)), 'jas39_gripen.bbmodel')
uid = lambda: str(uuid.uuid4())
P = lambda p: [p[0] * S, p[1] * S, (p[2] - L0) * S]   # (x, y, s from nose tip) -> px
V = lambda *a: np.array(a, float)
nrm = lambda v: v / np.linalg.norm(v)

# ---------------------------------------------------------------- outliner
elements, groups = [], {}
def grp(name, parent=None, o=(0, 0, 0)):
    g = {'name': name, 'origin': P(o), 'color': 0, 'uuid': uid(), 'export': True, 'isOpen': False,
         'locked': False, 'visibility': True, 'autouv': 0, 'children': []}
    (groups[parent]['children'] if parent else ROOTS).append(g)
    groups[name] = g
    return name
ROOTS = []
grp('root'); grp('base', 'root')
grp('hull', 'base'); grp('intakes', 'hull')
grp('cockpit', 'base', (0, 2.4, 6.0)); grp('move_translucent', 'cockpit', (0, 2.4, 6.0))
grp('interior', 'cockpit'); grp('driver_seat', 'interior', (0, 1.75, 4.6))
grp('wings', 'base'); grp('wing_main', 'wings')
grp('wing_left', 'wing_main'); grp('wing_right', 'wing_main')
grp('wing_avants', 'wings')
grp('wing_vertical', 'wings')
grp('reactors', 'base'); grp('reactor', 'reactors', (0, 1.68, 13.6))
grp('wheelies', 'base')
grp('barrel', 'base', (-0.62, 1.05, 6.9))

def euler_zyx(X, Y, Z):
    """three.js Euler.setFromRotationMatrix(makeBasis(X,Y,Z), 'ZYX') in degrees (Blockbench cube order)."""
    m = np.column_stack([X, Y, Z])
    y = math.asin(-max(-1, min(1, m[2, 0])))
    if abs(m[2, 0]) < 0.9999999: x, z = math.atan2(m[2, 1], m[2, 2]), math.atan2(m[1, 0], m[0, 0])
    else: x, z = 0.0, math.atan2(-m[0, 1], m[1, 1])
    return [math.degrees(x), math.degrees(y), math.degrees(z)]

FACES = {f: {'uv': [0, 0, 1, 1], 'texture': False} for f in ('north', 'east', 'south', 'west', 'up', 'down')}
def cube(name, c, size, col, parent, X=V(1, 0, 0), Y=V(0, 1, 0), Z=V(0, 0, 1)):
    c, size = np.asarray(c, float), np.asarray(size, float)
    e = {'name': name, 'box_uv': False, 'rescale': False, 'locked': False, 'render_order': 'default',
         'allow_mirror_modeling': True, 'from': P(c - size / 2), 'to': P(c + size / 2), 'autouv': 0,
         'color': col, 'rotation': euler_zyx(X, Y, Z), 'origin': P(c), 'faces': json.loads(json.dumps(FACES)),
         'type': 'cube', 'uuid': uid()}
    elements.append(e); groups[parent]['children'].append(e['uuid'])
    return e

def mesh(name, verts, faces, col, parent, out):
    """verts in metres; faces = index lists, rewound so normals agree with out(face centre)."""
    vs = [np.asarray(v, float) for v in verts]
    def normal(f):
        a, b, c = vs[f[0]], vs[f[1]], vs[f[2]]
        return np.cross(b - a, c - a), sum(vs[i] for i in f) / len(f)
    score = sum(np.sign(np.dot(n, out(ctr))) for n, ctr in map(normal, faces))
    if score < 0: faces = [f[::-1] for f in faces]
    keys = ['v%d' % i for i in range(len(vs))]
    e = {'name': name, 'color': col, 'origin': [0, 0, 0], 'rotation': [0, 0, 0], 'export': True,
         'visibility': True, 'locked': False, 'render_order': 'default', 'allow_mirror_modeling': True,
         'vertices': {k: [round(t, 4) for t in P(v)] for k, v in zip(keys, vs)},
         'faces': {'f%d' % i: {'uv': {keys[j]: [0, 0] for j in f}, 'vertices': [keys[j] for j in f], 'texture': False}
                   for i, f in enumerate(faces)},
         'type': 'mesh', 'uuid': uid()}
    elements.append(e); groups[parent]['children'].append(e['uuid'])
    return e

def loft_faces(rings, closed=True):
    """rings of equal length (or length 1 = apex) -> (verts, faces)."""
    verts, idx, faces = [], [], []
    for r in rings:
        idx.append(list(range(len(verts), len(verts) + len(r)))); verts += list(r)
    for A, B in zip(idx, idx[1:]):
        n = max(len(A), len(B))
        for i in range(n if closed else n - 1):
            j = (i + 1) % n
            if len(A) == 1: faces.append([A[0], B[j], B[i]])
            elif len(B) == 1: faces.append([A[i], A[j], B[0]])
            else: faces.append([A[i], A[j], B[j], B[i]])
    return verts, faces

def skin(name, rings, parent, col, th, out, keep=None, closed=True):
    """One rotated plate cuboid per loft quad, plate set inward by its thickness."""
    items = []
    for i in range(len(rings) - 1):
        A, B = [np.asarray(p, float) for p in rings[i]], [np.asarray(p, float) for p in rings[i + 1]]
        n = len(A)
        for k in range(n if closed else n - 1):
            k1 = (k + 1) % n
            p00, p01, p10, p11 = A[k], A[k1], B[k], B[k1]
            Zv = (p10 + p11 - p00 - p01) / 2; Ln = np.linalg.norm(Zv)
            X0 = (p01 - p00 + p11 - p10) / 2
            if Ln < 1e-4: continue
            Z = Zv / Ln; Xp = X0 - Z * X0.dot(Z); W = np.linalg.norm(Xp)   # width square to the strip, not along the cut
            if W < 1e-4: continue
            X = Xp / W; Y = np.cross(Z, X)
            items.append(((p00 + p01 + p10 + p11) / 4, X, Y, Z, Ln, W, i, k))
    flip = sum(np.sign(it[2].dot(out(it[0]))) for it in items) < 0
    for ctr, X, Y, Z, Ln, W, i, k in items:
        if keep and not keep(ctr): continue
        if flip: X, Y = -X, -Y
        cube('%s_%d_%d' % (name, i, k), ctr - Y * th / 2, [W, th, Ln * 1.01], col, parent, X, Y, Z)

# ---------------------------------------------------------------- profiles
def pchip(xs, ys):
    xs, ys = np.asarray(xs, float), np.asarray(ys, float)
    h, d = np.diff(xs), np.diff(ys) / np.diff(xs)
    m = np.zeros(len(xs))
    for i in range(1, len(xs) - 1):
        if d[i - 1] * d[i] > 0:
            w1, w2 = 2 * h[i] + h[i - 1], h[i] + 2 * h[i - 1]
            m[i] = (w1 + w2) / (w1 / d[i - 1] + w2 / d[i])
    m[0], m[-1] = d[0], d[-1]
    def f(x):
        i = min(max(np.searchsorted(xs, x) - 1, 0), len(xs) - 2)
        t = (x - xs[i]) / h[i]; t2, t3 = t * t, t * t * t
        return ((2 * t3 - 3 * t2 + 1) * ys[i] + (t3 - 2 * t2 + t) * h[i] * m[i]
                + (-2 * t3 + 3 * t2) * ys[i + 1] + (t3 - t2) * h[i] * m[i + 1])
    return f

SS = [0, .15, .4, .8, 1.3, 2.0, 2.7, 3.4, 4.2, 5.0, 5.8, 6.6, 7.5, 8.5, 9.5, 10.5, 11.5, 12.3, 13.0, 13.45]
fw = pchip(SS, [0, .12, .2, .28, .35, .42, .48, .52, .55, .58, .64, .74, .86, .95, .98, .95, .84, .70, .58, .52])
ft = pchip(SS, [0, .12, .2, .27, .33, .40, .46, .48, .50, .58, .72, .78, .80, .80, .79, .76, .68, .60, .53, .50])
fb = pchip(SS, [0, .12, .2, .28, .35, .42, .48, .52, .55, .58, .62, .65, .68, .69, .69, .67, .62, .56, .51, .50])
fc = pchip(SS, [1.42, 1.43, 1.45, 1.48, 1.51, 1.55, 1.58, 1.60, 1.61, 1.62, 1.62, 1.62, 1.62, 1.62, 1.62, 1.62, 1.63, 1.65, 1.67, 1.68])
fn = pchip([0, 3.4, 5.0, 7.5, 11.5, 13.0, 13.45], [2, 2, 2.4, 2.8, 2.8, 2.2, 2])   # superellipse squareness
NS = 16
pw = lambda v, e: math.copysign(abs(v) ** e, v)
def fus_pt(s, a):
    e, sa = 2 / fn(s), math.sin(a)
    return V(fw(s) * pw(math.cos(a), e), fc(s) + (ft(s) if sa > 0 else fb(s)) * pw(sa, e), s)
fus_ring = lambda s: [fus_pt(s, 2 * math.pi * (k + .5) / NS) for k in range(NS)]

# ---------------------------------------------------------------- fuselage
mesh('radome', *loft_faces([[V(0, fc(0), 0)]] + [fus_ring(s) for s in (.15, .4, .8, 1.3, 2.0)]), 4, 'hull',
     lambda q: q - V(0, fc(q[2]), q[2]))
cube('pitot', [0, fc(0), -0.3], [0.04, 0.04, 0.7], 4, 'hull')
BODY = [2.0, 2.5, 3.0, 3.5, 4.0, 4.5, 5.0, 5.5, 6.0, 6.6, 7.3, 8.0, 8.8, 9.6, 10.4, 11.2, 11.9, 12.5, 13.0, 13.45]
CAN0, CAN1 = 2.75, 6.1
sill = lambda s: fc(s) + 0.35 * ft(s)
skin('hull', [fus_ring(s) for s in BODY], 'hull', 0, 0.06, lambda q: q - V(0, fc(q[2]), q[2]),
     keep=lambda q: not (CAN0 + .1 < q[2] < CAN1 - .2 and q[1] > sill(q[2]) + .05))   # open cockpit tub

# canopy (mesh, one piece, hinges at the rear) + windscreen arch plates
CS = [CAN0, 3.1, 3.5, 4.0, 4.6, 5.2, 5.7, CAN1]
CW = pchip(CS, [.25, .38, .46, .50, .52, .50, .45, .38])
CH = pchip(CS, [.06, .30, .50, .66, .72, .70, .62, .55])
can_ring = lambda s, d=0: [V((CW(s) + d) * math.cos(a), sill(s) + (CH(s) + d) * math.sin(a), s)
                           for a in np.linspace(0, math.pi, 9)]
cv, cf = loft_faces([can_ring(s) for s in CS], closed=False)
last = len(cv) - 9                                     # first index of the rear ring
cv += [V(0, sill(CAN0), CAN0), V(0, sill(CAN1), CAN1)]
cf += [[len(cv) - 2, j, j + 1] for j in range(8)] + [[len(cv) - 1, last + j + 1, last + j] for j in range(8)]   # end caps
mesh('canopy', cv, cf, 5, 'move_translucent', lambda q: q - V(0, sill(q[2]), q[2]))
skin('canopy_arch', [can_ring(3.5, .012), can_ring(3.62, .012)], 'move_translucent', 3, 0.03,
     lambda q: q - V(0, sill(q[2]), q[2]), closed=False)
skin('canopy_frame', [can_ring(5.6, .012), can_ring(5.75, .012)], 'move_translucent', 3, 0.03,
     lambda q: q - V(0, sill(q[2]), q[2]), closed=False)
# interior: seat, panel, HUD
cube('seat_pan', [0, 1.72, 4.65], [0.5, 0.12, 0.5], 3, 'driver_seat')
cube('seat_back', [0, 2.12, 4.95], [0.5, 0.8, 0.12], 3, 'driver_seat', V(1, 0, 0), nrm(V(0, 1, .35)), nrm(V(0, -.35, 1)))
cube('headrest', [0, 2.6, 5.12], [0.32, 0.25, 0.14], 3, 'driver_seat')
cube('panel', [0, 1.95, 3.75], [0.7, 0.35, 0.08], 3, 'interior', V(1, 0, 0), nrm(V(0, 1, -.4)), nrm(V(0, .4, 1)))
cube('hud', [0, 2.2, 3.62], [0.22, 0.2, 0.02], 5, 'interior', V(1, 0, 0), nrm(V(0, 1, .5)), nrm(V(0, -.5, 1)))

# intakes: raked D-ducts on the cheeks, dark face inside, fading into the fuselage
def duct_ring(sg, s, wd, rake=True):
    y0, hh, xi = 1.52, 0.38, 0.45
    pts = []
    for a in np.linspace(-math.pi / 2, math.pi / 2, 9):
        y = y0 + hh * math.sin(a)
        pts.append(V(sg * (xi + wd * math.cos(a) ** .7), y, s - (0.22 * (y - y0) / hh if rake else 0)))
    pts.append(V(sg * xi, y0, s))                       # flat inner wall (splitter side)
    return pts
for sg, tag in ((1, 'r'), (-1, 'l')):
    rings = [duct_ring(sg, s, wd, s < 4.7) for s, wd in ((4.5, .42), (5.0, .44), (5.8, .45), (6.8, .44), (7.8, .42), (8.6, .38))]
    skin('intake_' + tag, rings, 'intakes', 0, 0.05, lambda q, sg=sg: V(q[0] - sg * .66, q[1] - 1.52, 0))
    cube('intake_face_' + tag, [sg * .66, 1.52, 4.95], [0.4, 0.7, 0.04], 3, 'intakes')

# dorsal antenna, gun
cube('antenna', [0, fc(7.5) + ft(7.5) + 0.12, 7.5], [0.03, 0.25, 0.22], 4, 'hull')
cube('gun_fairing', [-0.62, 1.05, 7.4], [0.16, 0.16, 1.2], 0, 'barrel')
cube('gun_muzzle', [-0.62, 1.05, 6.75], [0.07, 0.07, 0.1], 3, 'barrel')

# ---------------------------------------------------------------- lifting surfaces
# Planform tiling: solid strips parallel to the leading edge (all strips share one direction, so they
# abut exactly), strips parallel to the hinge line for the control surface, and a streamwise tip strip
# that hides the square strip ends. a = spanwise coordinate, z = s along the length.
ZD, YD, XD = V(0, 0, 1), V(0, 1, 0), V(1, 0, 0)
def strip(name, parent, col, O, ea, en, a0, z0, d, length, width, th):
    X = nrm(ea * d[0] + ZD * d[1]); Y = en; c = O + ea * (a0 + d[0] * length / 2) + ZD * (z0 + d[1] * length / 2)
    cube(name, c, [length, th, width], col, parent, X, Y, np.cross(X, Y))
def planform(name, parent, col, O, ea, en, le, te, back, a0, a1, tc, w=0.3, seg=99):
    d = nrm(np.array([a1 - a0, le(a1) - le(a0)])); n = np.array([-d[1], d[0]]); P0 = np.array([a0, le(a0)])
    wt = w * abs(d[1]) + 0.02                                      # tip strip width hiding the square ends
    offmax = max(n.dot(np.array([a, back(a)]) - P0) for a in (a0, a1))
    for i in range(int(math.ceil(offmax / w))):
        base = P0 + n * (i + .5) * w
        ts = np.linspace(-15, 15, 6001); pts = base + np.outer(ts, d)
        ok = (pts[:, 0] >= a0) & (pts[:, 0] <= a1 - wt / 2) & (pts[:, 1] <= np.array([back(a) for a in pts[:, 0]]) + .06)
        if ok.sum() < 3: continue
        idx = np.nonzero(ok)[0]; t0, t1 = ts[idx[0]], ts[idx[-1]]
        k = int(math.ceil((t1 - t0) / seg))
        for j in range(k):
            ta, tb = t0 + (t1 - t0) * j / k, t0 + (t1 - t0) * (j + 1) / k
            strip('%s_%d_%d' % (name, i, j), parent, col, O, ea, en, *(base + d * ta), d, tb - ta, w * 1.005,
                  tc * (.55 if i == 0 else 1))   # thinner LE strip = bevel
    am = a1 - wt / 2                                               # tip strip, streamwise, LE to TE
    strip(name + '_tip', parent, col, O, ea, en, am, le(am), np.array([0., 1.]), te(am) - le(am), wt, tc + .01)
def te_strip(name, parent, col, O, ea, en, le, te, back, a0, a1, tc, ov=0.1):
    """control surface: one strip parallel to the hinge line from back-ov to the trailing edge."""
    d = nrm(np.array([a1 - a0, te(a1) - te(a0)])); width = (te(a0) - back(a0) + ov) * d[0]
    zm = (back(a0) - ov + te(a0)) / 2                                         # centre line at a0
    strip(name, parent, col, O, ea, en, a0, zm, d, (a1 - a0) / d[0], width, tc + .02)   # proud of the box: hides the square strip ends

# wing: LE 46.6 deg, TE slightly forward swept, elevon chord 0.6 m, mid-low at y = 1.40
WY, EC = 1.40, 0.6
wle = lambda x: 6.6 + (x - 0.6) * 1.058
wte = lambda x: 12.9 - (x - 0.6) * 0.377
for sg, tag, par in ((1, 'r', 'wing_right'), (-1, 'l', 'wing_left')):
    O, ea = V(0, WY, 0), V(sg, 0, 0)
    planform('wing_' + tag, par, 0, O, ea, YD, wle, wte, lambda x: wte(x) - EC, 0.55, 4.05, 0.13)
    for nm, x0, x1 in (('in', 0.72, 2.42), ('out', 2.46, 3.93)):
        bone = grp('move_elevon_%s_%s' % (tag, nm), par, (sg * (x0 + x1) / 2, WY, wte((x0 + x1) / 2) - EC))
        te_strip('elevon_%s_%s' % (tag, nm), bone, 2, O, ea, YD, wle, wte, lambda x: wte(x) - EC, x0, x1, 0.13)
    cube('tip_rail_' + tag, [sg * 4.1, WY, 10.6], [0.12, 0.1, 2.2], 4, par)       # wingtip launch rail
    cube('tip_rail_fair_' + tag, [sg * 4.1, WY, 9.4], [0.08, 0.08, 0.3], 4, par)

# canards: all-moving, on the intake ducts, LE 43 deg, TE strip in the same bone
CY = 1.94
cle = lambda x: 5.35 + (x - .85) * .933
cte = lambda x: cle(x) + 2.0 - (x - .85) * .824
for sg, tag in ((1, 'r'), (-1, 'l')):
    bone = grp('move_canard_' + tag, 'wing_avants', (sg * 0.85, CY, 6.2))
    O, ea = V(0, CY, 0), V(sg, 0, 0)
    planform('canard_' + tag, bone, 1, O, ea, YD, cle, cte, lambda x: cte(x) - .3, 0.55, 2.55, 0.09, w=0.25)
    te_strip('canard_te_' + tag, bone, 1, O, ea, YD, cle, cte, lambda x: cte(x) - .3, 0.55, 2.55 - 0.15, 0.09, ov=0.08)

# fin + rudder (0.55 m chord), LE 48 deg; a = height
fle = lambda y: 10.3 + (y - 2.4) * 1.1
fte = lambda y: 13.75 - (y - 2.4) * 0.15
RC = 0.55
planform('fin', 'wing_vertical', 0, V(0, 0, 0), YD, XD, fle, fte, lambda y: fte(y) - RC, 2.1, 4.45, 0.11, w=0.28)
grp('move_rudder', 'wing_vertical', (0, 3.3, fte(3.3) - RC))
te_strip('rudder', 'move_rudder', 2, V(0, 0, 0), YD, XD, fle, fte, lambda y: fte(y) - RC, 2.2, 4.3, 0.11)

def octagon(name, c, a, depth, col, parent, axis):
    """regular octagon of inradius a = union of 4 bars (2a x 0.828a) at 0/45/90/135 deg around axis."""
    for k, deg in enumerate((0, 45, 90, 135)):
        t = math.radians(deg)
        if axis == 'x': X, Y, Z = XD, V(0, math.cos(t), math.sin(t)), V(0, -math.sin(t), math.cos(t)); size = [depth, 2 * a, .828 * a]
        else: X, Y, Z = V(math.cos(t), math.sin(t), 0), V(-math.sin(t), math.cos(t), 0), ZD; size = [2 * a, .828 * a, depth]
        cube('%s_%d' % (name, k), c, size, col, parent, X, Y, Z)

# ---------------------------------------------------------------- engine (RM12) nozzle
NC, NN = fc(13.45), 12
nz_ring = lambda s, r: [V(r * math.cos(a), NC + r * math.sin(a), s) for a in 2 * math.pi * (np.arange(NN) + .5) / NN]
skin('nozzle', [nz_ring(s, r) for s, r in ((13.35, .52), (13.6, .53), (13.9, .5), (14.15, .45))], 'reactor', 4, 0.04,
     lambda q: V(q[0], q[1] - NC, 0))
octagon('nozzle_disc', [0, NC, 13.85], 0.4, 0.03, 3, 'reactor', 'z')
mesh('nozzle_cone', *loft_faces([nz_ring(13.83, .2), [V(0, NC, 14.05)]]), 3, 'reactor', lambda q: q - V(0, NC, 13.7))

# ---------------------------------------------------------------- landing gear (ground y = 0)
def wheel(name, c, r, wd, parent):
    octagon(name + '_tyre', c, r, wd, 3, parent, 'x')
    octagon(name + '_hub', c, r * .5, wd + .02, 2, parent, 'x')
def strut(name, a, b, d, parent):
    a, b = V(*a), V(*b); Y = nrm(b - a); X = nrm(np.cross(Y, ZD)) if abs(Y[2]) < .9 else XD; Z = np.cross(X, Y)
    cube(name, (a + b) / 2, [d, np.linalg.norm(b - a), d], 2, parent, X, Y, Z)
grp('train_av', 'wheelies', (0, 1.1, 3.2)); grp('wheel_av', 'train_av', (0, 0.22, 3.25))
strut('nose_strut', (0, 1.15, 3.1), (0, 0.22, 3.25), 0.1, 'train_av')
cube('nose_axle', [0, 0.22, 3.25], [0.36, 0.05, 0.05], 2, 'train_av')
wheel('nose_l', [-0.11, 0.22, 3.25], 0.22, 0.13, 'wheel_av'); wheel('nose_r', [0.11, 0.22, 3.25], 0.22, 0.13, 'wheel_av')
cube('nose_door_l', [-0.2, 0.95, 3.3], [0.02, 0.35, 0.9], 0, 'train_av'); cube('nose_door_r', [0.2, 0.95, 3.3], [0.02, 0.35, 0.9], 0, 'train_av')
for sg, tag, side in ((1, 'r', 'right'), (-1, 'l', 'left')):
    tr = grp('train_arr_' + side, 'wheelies', (sg * 0.75, 1.0, 8.7)); wb = grp('wheel_arr_' + side, tr, (sg * 1.2, 0.33, 8.75))
    strut('main_oleo_' + tag, (sg * .75, 1.05, 8.6), (sg * 1.05, 0.55, 8.72), 0.14, tr)
    strut('main_strut_' + tag, (sg * 1.05, 0.55, 8.72), (sg * 1.12, 0.33, 8.75), 0.09, tr)
    strut('main_brace_' + tag, (sg * .7, 1.0, 9.3), (sg * 1.0, 0.6, 8.75), 0.05, tr)
    wheel('main_' + tag, [sg * 1.2, 0.33, 8.75], 0.33, 0.2, wb)
    cube('main_door_' + tag, [sg * .86, 0.72, 8.9], [0.02, 0.4, 1.0], 0, tr)

# ---------------------------------------------------------------- write + checks
def bake(o):
    if isinstance(o, dict) and 'children' in o:
        return {k: v for k, v in o.items() if k != 'children'} | {'children': [bake(c) for c in o['children']]}
    return o
model = {'meta': {'format_version': '4.10', 'model_format': 'free', 'box_uv': False}, 'name': 'jas39_gripen',
         'model_identifier': '', 'visible_box': [1, 1, 0], 'variable_placeholders': '', 'variable_placeholder_buttons': [],
         'timeline_setups': [], 'unhandled_root_fields': {}, 'resolution': {'width': 64, 'height': 64},
         'elements': elements, 'outliner': [bake(r) for r in ROOTS], 'textures': []}

def corners(e):
    """world corners of a cube via Rz*Ry*Rx (the path Blockbench renders) - independent of the basis we built."""
    rx, ry, rz = [math.radians(a) for a in e['rotation']]
    Rx = np.array([[1, 0, 0], [0, math.cos(rx), -math.sin(rx)], [0, math.sin(rx), math.cos(rx)]])
    Ry = np.array([[math.cos(ry), 0, math.sin(ry)], [0, 1, 0], [-math.sin(ry), 0, math.cos(ry)]])
    Rz = np.array([[math.cos(rz), -math.sin(rz), 0], [math.sin(rz), math.cos(rz), 0], [0, 0, 1]])
    R, o, f, t = Rz @ Ry @ Rx, np.array(e['origin']), np.array(e['from']), np.array(e['to'])
    return [R @ (np.array([a, b, c]) - o) + o for a in (f[0], t[0]) for b in (f[1], t[1]) for c in (f[2], t[2])]

if __name__ == '__main__':
    cubes = [e for e in elements if e['type'] == 'cube']; meshes = [e for e in elements if e['type'] == 'mesh']
    pts = np.array([p for e in cubes for p in corners(e)] + [v for m in meshes for v in m['vertices'].values()]) / S
    ext = pts.max(0) - pts.min(0)
    print('cubes %d meshes %d groups %d' % (len(cubes), len(meshes), len(groups)))
    print('extent m: span %.2f height %.2f length %.2f  (real 8.4 / 4.5 / 14.1)' % tuple(ext))
    assert abs(ext[0] - 8.4) < .2 and abs(ext[2] - 14.8) < .3 and abs(pts[:, 1].max() - 4.5) < .1 and pts[:, 1].min() > -0.02
    # mirror check: every cube must have a twin at -x
    key = lambda e: tuple(np.round(np.sort(np.array(corners(e)) * [1, 1, 1], axis=0).ravel(), 2))
    mir = lambda e: tuple(np.round(np.sort(np.array(corners(e)) * [-1, 1, 1], axis=0).ravel(), 2))
    have = {key(e) for e in cubes}
    asym = [e['name'] for e in cubes if mir(e) not in have and not e['name'].startswith(('gun', 'nose_l', 'nose_r', 'nose_door'))]
    print('asymmetric cubes:', len(asym), asym[:6])
    json.dump(model, open(OUT, 'w'), indent=None)
    print('wrote', OUT)
    if '--png' in sys.argv:
        from PIL import Image
        polys = []
        for e in cubes:
            c = corners(e)
            for q in ((0, 1, 3, 2), (4, 5, 7, 6), (0, 1, 5, 4), (2, 3, 7, 6), (0, 2, 6, 4), (1, 3, 7, 5)):
                polys.append(([c[i] / S for i in q], e['color']))
        for m in meshes:
            vs = m['vertices']
            for f in m['faces'].values(): polys.append(([np.array(vs[k]) / S for k in f['vertices']], m['color']))
        PAL = [(150, 170, 185), (190, 180, 120), (200, 140, 90), (70, 70, 75), (160, 150, 190), (110, 150, 200)]
        views = {'side': (V(-1, 0, 0), V(0, 1, 0)), 'top': (V(0, -1, 0), V(0, 0, -1)), 'front': (V(0, 0, 1), V(0, 1, 0)),
                 'three_quarter': (nrm(V(-1, -.6, .9)), V(0, 1, 0))}
        for name, (fwd, up) in views.items():
            r = nrm(np.cross(fwd, up)); u = np.cross(r, fwd); W, H, sc = 1400, 1000, 80 if name != 'top' else 62
            ctr = (pts.max(0) + pts.min(0)) / 2; Lt = nrm(V(-.4, .8, -.45))
            zb = np.full((H, W), np.inf); rgb = np.full((H, W, 3), 245.0)
            for poly, col in polys:                       # z-buffer, fan triangulation
                n = np.cross(poly[1] - poly[0], poly[2] - poly[0]); nn = np.linalg.norm(n)
                if nn < 1e-12: continue
                shade = np.array(PAL[col % len(PAL)]) * (.45 + .55 * abs(n.dot(Lt) / nn))
                q = np.array([[W / 2 + (p - ctr).dot(r) * sc, H / 2 - (p - ctr).dot(u) * sc, (p - ctr).dot(fwd)] for p in poly])
                for t in range(1, len(q) - 1):
                    a, b, c = q[0], q[t], q[t + 1]
                    x0, x1 = int(max(min(a[0], b[0], c[0]), 0)), int(min(max(a[0], b[0], c[0]) + 1, W))
                    y0, y1 = int(max(min(a[1], b[1], c[1]), 0)), int(min(max(a[1], b[1], c[1]) + 1, H))
                    if x1 <= x0 or y1 <= y0: continue
                    den = (b[1] - c[1]) * (a[0] - c[0]) + (c[0] - b[0]) * (a[1] - c[1])
                    if abs(den) < 1e-9: continue
                    X, Y = np.meshgrid(np.arange(x0, x1) + .5, np.arange(y0, y1) + .5)
                    l1 = ((b[1] - c[1]) * (X - c[0]) + (c[0] - b[0]) * (Y - c[1])) / den
                    l2 = ((c[1] - a[1]) * (X - c[0]) + (a[0] - c[0]) * (Y - c[1])) / den
                    l3 = 1 - l1 - l2
                    m = (l1 >= -1e-6) & (l2 >= -1e-6) & (l3 >= -1e-6)
                    z = l1 * a[2] + l2 * b[2] + l3 * c[2]
                    zs = zb[y0:y1, x0:x1]; m &= z < zs - 1e-4
                    zs[m] = z[m]; rgb[y0:y1, x0:x1][m] = shade
            img = Image.fromarray(rgb.clip(0, 255).astype(np.uint8))
            img.save(os.path.join(sys.argv[sys.argv.index('--png') + 1], 'gripen_%s.png' % name))

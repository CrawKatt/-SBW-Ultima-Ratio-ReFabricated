"""Builds the low-poly Dassault Falcon 10X by hand (geo.json only: no texture, no landing gear). Run from the project root:
    python tools/falcon10x_geo.py

Real aircraft: 33.4 m long, 33.6 m span, 8.4 m high, twin Pearl 10X on the rear fuselage, T-tail, blended winglets,
19 cabin windows a side. Planform (wing, tailplane, nacelles, nose, window pitch) measured on Dassault's top-view render
(Falcon10X_BG_007), side profile (nose droop, windscreen, fin, door) on the photo of prototype F-WTEN at Bordeaux
(Wikimedia Commons, Falcon10X-002-Bordeaux.jpg). Fuselage 2.99 m wide x 2.95 m high.

Everything below is written in aircraft metres: x = lateral (left = -x), y = height above the fuselage axis, z = distance
aft of the nose tip. P() turns that into model px: 1 block = 16 px = 1 m, ground (where the wheels would stand) at y = 0,
nose on +Z, root turned 180 deg (same conventions as vl_mica_geo.py / triomphant_geo.py).

Shapes are lofts: rings of points joined by flat plates, each plate one rotated cube (quad()). Cube rotations: Blockbench
turns a cube by Rz(-rz) . Ry(ry) . Rx(-rx); frame_to_rot() inverts that for any local frame. Per-face UVs are laid out at
1 texel = Q px so a texture can be painted later."""
import json, math
import numpy as np

RES = 'src/main/resources/assets/ultimaratio/'
PX, Y0, ZC, Q = 16.0, 3.03, 16.0, 4           # px per metre, height of the fuselage axis, z (from the nose) of the model origin
cubes = []
MISFIT = {}                                                                                # per bone: corner distance quad -> plate
FU, GL, WL, WR, EL, ER, TA = 'fuselage', 'glass', 'wingLeft', 'wingRight', 'engineLeft', 'engineRight', 'tail'
rad, cos, sin = math.radians, math.cos, math.sin


# ======================================================================== helpers
def P(x, y, z):
    """Aircraft metres -> model px."""
    return np.array([x * PX, (Y0 + y) * PX, (ZC - z) * PX])


def frame_to_rot(ex, ey, ez):
    """Blockbench [rx, ry, rz] whose matrix Rz(-rz).Ry(ry).Rx(-rx) has the given local axes as columns."""
    M = np.array([ex, ey, ez]).T
    b = -math.asin(max(-1, min(1, M[2][0])))
    if abs(M[2][0]) < 0.99999:
        c, a = math.atan2(M[2][1], M[2][2]), math.atan2(M[1][0], M[0][0])
    else:
        c, a = math.atan2(-M[1][2], M[1][1]), 0.0
    ca, sa, cb, sb, cc, sc = cos(a), sin(a), cos(b), sin(b), cos(c), sin(c)
    Rz = np.array([[ca, -sa, 0], [sa, ca, 0], [0, 0, 1]])
    Ry = np.array([[cb, 0, sb], [0, 1, 0], [-sb, 0, cb]])
    Rx = np.array([[1, 0, 0], [0, cc, -sc], [0, sc, cc]])
    assert np.allclose(Rz @ Ry @ Rx, M, atol=1e-6), 'euler mismatch'
    return [round(v, 3) for v in (-math.degrees(c), math.degrees(b), -math.degrees(a))]


def cube(bone, centre, size, frame=None):
    """Cube of `size` (px, min 1) around `centre` (px), turned to `frame` = (ex, ey, ez) or axis aligned."""
    rot = frame_to_rot(*frame) if frame is not None else None
    if rot is not None and not any(abs(v) > 0.01 for v in rot):
        rot = None
    cubes.append(dict(bone=bone, centre=np.array(centre, float), size=[max(1.0, float(s)) for s in size], rot=rot,
                      frame=np.array(frame, float) if frame is not None else np.eye(3)))


def abox(bone, x0, x1, y0, y1, z0, z1):
    """Axis-aligned box from aircraft metres."""
    a, b = P(x0, y0, z0), P(x1, y1, z1)
    cube(bone, (a + b) / 2, np.abs(b - a))


def quad(bone, a, b, c, d, t, inside, out=1, lift=0.0, grow=0.0, edge=0):
    """Plate under the quad whose edges a-b and d-c face each other (px points): outer face on the quad, raised by
    `lift`, t thick. `inside` is any point on the inner side (out = -1 turns the plate to face it instead).
    The plate runs along the middle of the quad, or along its side a-d (edge = 1) or b-c (edge = 2) so that an outline
    (leading / trailing edge) stays straight. It is as wide as the wide end: a plate may dig into its neighbour, never
    leave a slit. Slanted ends are cut square through their middle."""
    a, b, c, d = (np.asarray(p, float) for p in (a, b, c, d))
    m = (a + b + c + d) / 4
    ey = ((d - a) + (c - b), d - a, c - b)[edge]
    n = np.cross((b - a) + (c - d), ey)
    if np.linalg.norm(ey) < 1e-6 or np.linalg.norm(n) < 1e-6:
        return
    ey, n = ey / np.linalg.norm(ey), n / np.linalg.norm(n)
    if (n @ (m - inside)) * out < 0:
        n = -n
    ex = np.cross(ey, n)
    px, py = [(p - m) @ ex for p in (a, b, c, d)], [(p - m) @ ey for p in (a, b, c, d)]
    if edge:
        x0, x1 = min(px), max(px)
    else:
        w0, w1 = abs(px[1] - px[0]), abs(px[2] - px[3])
        w = .75 * max(w0, w1) + .25 * min(w0, w1)                                          # fills the wide end, overhangs the narrow end by a hair
        x0, x1 = -w / 2, w / 2
    y0, y1 = (py[0] + py[1]) / 2, (py[2] + py[3]) / 2
    if x1 - x0 < 0.35:
        return
    rc = [(x0, y0), (x1, y0), (x1, y1), (x0, y1)] if y1 > y0 else [(x0, y1), (x1, y1), (x1, y0), (x0, y0)]
    MISFIT.setdefault(bone, []).append(max(min(math.hypot(qx - cx, qy - cy) for cx, cy in rc) for qx, qy in zip(px, py)))
    cube(bone, m + ex * (x0 + x1) / 2 + ey * (y0 + y1) / 2 + n * (lift - t / 2), (x1 - x0 + grow, abs(y1 - y0) + grow, t),
         (ex, ey, n))


def loft(bone, rings, t=2.0, closed=True, out=1, grow=0.0, le=None, skip=None):
    """Plates between consecutive rings (same number of px points each). t = thickness, or one per segment.
    le = index of the leading edge point of an open airfoil ring: the plates next to both edges follow them."""
    for i, (r0, r1) in enumerate(zip(rings, rings[1:])):
        ctr = (np.mean(r0, 0) + np.mean(r1, 0)) / 2
        n = len(r0)
        for j in range(n if closed else n - 1):
            if skip and all(skip(q) for q in (r0[j], r0[(j + 1) % n], r1[(j + 1) % n], r1[j])):
                continue
            edge = 0 if le is None else 1 if j in (0, le) else 2 if j in (le - 1, n - 2) else 0
            quad(bone, r0[j], r0[(j + 1) % n], r1[(j + 1) % n], r1[j], t[i] if isinstance(t, list) else t, ctr, out, 0,
                 grow, edge)


def circle(cx, cy, z, r, n):
    return [P(cx + r * cos(2 * math.pi * j / n), cy + r * sin(2 * math.pi * j / n), z) for j in range(n)]


def disc(bone, cx, cy, z, r, n=12, t=1.5):
    """Flat n-sided cap across the z axis, from n/2 crossing slabs."""
    a = r * PX * cos(math.pi / n)
    for k in range(n // 2):
        th = 2 * math.pi * k / n
        cube(bone, P(cx, cy, z), (2 * a, 2 * a * math.tan(math.pi / n), t),
             (np.array([cos(th), sin(th), 0.0]), np.array([-sin(th), cos(th), 0.0]), np.array([0, 0, 1.0])))


def tube(bone, p0, p1, w, h):
    """Box running from p0 to p1 (aircraft metres) with a w x h section in px (w stays horizontal)."""
    a, b = P(*p0), P(*p1)
    ez = (b - a) / np.linalg.norm(b - a)
    ex = np.cross([0, 1.0, 0], ez)
    ex /= np.linalg.norm(ex)
    cube(bone, (a + b) / 2, (w, h, np.linalg.norm(b - a)), (ex, np.cross(ez, ex), ez))


def section(le, chord, thick, nrm, af):
    """Airfoil ring: leading edge `le`, chord running aft, thickness along the unit vector nrm (aircraft metres)."""
    le, nrm = np.array(le, float), np.array(nrm, float)
    return [P(*(le + np.array([0, 0, 1.0]) * xc * chord + nrm * yt * thick)) for xc, yt in af]


# (chord fraction, height as a fraction of the thickness), trailing edge -> upper side -> leading edge -> lower side
WING_AF = [(1, .03), (.74, .28), (.46, .48), (.22, .50), (.07, .34), (0, 0), (.07, -.28), (.32, -.45), (.66, -.32), (1, -.03)]
SYM_AF = [(1, .04), (.7, .32), (.4, .5), (.12, .38), (0, 0)]
SYM_AF += [(xc, -yt) for xc, yt in SYM_AF[-2::-1]]


def pchip(xs, ys):
    """Shape-preserving cubic through (xs, ys): smooth profile without overshoot."""
    xs, ys = np.array(xs, float), np.array(ys, float)
    h, d = np.diff(xs), np.diff(ys) / np.diff(xs)
    m = np.zeros_like(ys)
    for k in range(1, len(xs) - 1):
        if d[k - 1] * d[k] > 0:
            w1, w2 = 2 * h[k] + h[k - 1], h[k] + 2 * h[k - 1]
            m[k] = (w1 + w2) / (w1 / d[k - 1] + w2 / d[k])

    def end(h0, h1, d0, d1):
        v = ((2 * h0 + h1) * d0 - h0 * d1) / (h0 + h1)
        return 0.0 if np.sign(v) != np.sign(d0) else 3 * d0 if np.sign(d0) != np.sign(d1) and abs(v) > 3 * abs(d0) else v
    m[0], m[-1] = end(h[0], h[1], d[0], d[1]), end(h[-1], h[-2], d[-1], d[-2])

    def f(x):
        k = int(min(max(np.searchsorted(xs, x) - 1, 0), len(xs) - 2))
        t = (x - xs[k]) / h[k]
        return ((2 * t ** 3 - 3 * t * t + 1) * ys[k] + (t ** 3 - 2 * t * t + t) * h[k] * m[k] + (-2 * t ** 3 + 3 * t * t) * ys[k + 1]
                + (t ** 3 - t * t) * h[k] * m[k + 1])
    return f


def stations(z0, z1, fns, step, dzmax):
    """Ring positions from z0 to z1: dense where any of the profile functions changes by more than `step` per ring."""
    zs = [z0]
    while zs[-1] < z1 - 1e-6:
        z = zs[-1]
        dz = .06
        while z + dz < z1 and dz < dzmax and max(abs(f(z + dz) - f(z)) for f in fns) < step:
            dz += .04
        zs.append(min(z + dz, z1))
    return zs


# ======================================================================== fuselage: (z, top, bottom, half width)
FUS = [(0, -.90, -1.04, .07), (.2, -.78, -1.14, .20), (.5, -.60, -1.23, .42), (1.0, -.28, -1.33, .63),
       (1.4, .00, -1.38, .79), (1.8, .40, -1.42, .95), (2.2, .72, -1.45, 1.06), (2.8, 1.00, -1.47, 1.21),
       (3.5, 1.26, -1.475, 1.35), (4.3, 1.43, -1.475, 1.46), (5.0, 1.47, -1.475, 1.495), (5.7, 1.475, -1.475, 1.495),
       (20.0, 1.475, -1.475, 1.495), (22.0, 1.475, -1.40, 1.45), (24.0, 1.475, -1.05, 1.30), (26.0, 1.47, -.55, 1.05),
       (27.3, 1.45, -.15, .86), (28.2, 1.40, .15, .61), (29.4, 1.25, .50, .35), (30.2, 1.10, .78, .13)]
TOPF, BOTF, HWF = (pchip([s[0] for s in FUS], [s[k] for s in FUS]) for k in (1, 2, 3))
HHF = lambda z: (TOPF(z) - BOTF(z)) / 2
NS = 20                                                                                    # sides of the fuselage
FA = 360 / NS
FZ = stations(0, 30.2, (HWF, HHF), .13, 3.6)


def fus(z):
    top, bot, hw = float(TOPF(z)), float(BOTF(z)), float(HWF(z))
    return (top + bot) / 2, (top - bot) / 2, hw                                           # axis height, half height, half width


def S(z, th, side=1):
    """Point of the fuselage skin at station z, th degrees round the section (0 = right side, 90 = top)."""
    yc, b, hw = fus(z)
    dyc = (fus(z + .02)[0] - fus(max(z - .02, 0))[0]) / (z + .02 - max(z - .02, 0))           # the axis climbs: tilt the section square to it
    n = math.hypot(dyc, 1)
    up = b * 1.01 * sin(rad(th))
    return P(side * hw * 1.01 * cos(rad(th)), yc + up / n, z - up * dyc / n)


def F(z, th, side=1):
    """Same, but on the flat facet of the NS-sided skin (what a window sits on)."""
    k = math.floor(th / FA)
    u = th / FA - k
    return S(z, FA * k, side) * (1 - u) + S(z, FA * (k + 1), side) * u


def patch(bone, side, z0, z1, th0, th1, lift=0.3, t=1.0):
    """Raised panel on the fuselage skin between two stations and two angles, one plate per facet it covers."""
    for k in range(-NS // 2, NS // 2):
        a, b = max(th0, FA * k), min(th1, FA * (k + 1))
        if b - a > 1:
            quad(bone, F(z0, a, side), F(z0, b, side), F(z1, b, side), F(z1, a, side), t, P(0, fus(z0)[0], (z0 + z1) / 2), 1, lift, 0)


loft(FU, [[S(z, 360 * j / NS) for j in range(NS)] for z in FZ], 2.0)
cube(FU, P(0, -.97, .02), (2.4, 2.4, 2.4))                                                 # radome tip
disc(FU, 0, .94, 30.2, .15, 8)                                                             # APU exhaust at the tail cone

# ---- belly (wing to body) fairing: (z, half width, bottom); a wide flat bulge under the wing root, its top edge hidden in the fuselage
BELLY = [(9.6, 1.30, -1.44), (10.6, 1.62, -1.56), (11.8, 1.95, -1.72), (13.5, 2.08, -1.82), (16.5, 2.08, -1.84),
         (18.8, 2.00, -1.80), (20.2, 1.72, -1.66), (21.4, 1.40, -1.50), (22.3, 1.15, -1.36)]
BW, BB = pchip([s[0] for s in BELLY], [s[1] for s in BELLY]), pchip([s[0] for s in BELLY], [s[2] for s in BELLY])


def belly_ring(z):
    w, bot = float(BW(z)), float(BB(z))
    low = [(w * math.copysign(abs(cos(rad(a))) ** .8, cos(rad(a))), -.60 - (-bot - .60) * sin(rad(a)) ** .8)
           for a in (25, 60, 90, 120, 155)]
    return [P(x, y, z) for x, y in [(1.25, -.28), (w, -.60)] + low + [(-w, -.60), (-1.25, -.28)]]


loft(FU, [belly_ring(z) for z in stations(9.6, 22.3, (BW, lambda z: -BB(z)), .22, 3.0)], 2.0, closed=False)

# ---- cabin windows (19 a side, 0.676 m apart; the left side has a blank after the 5th), doors
for side in (1, -1):
    for i in range(19):
        if not (side == -1 and i == 5):
            patch(GL, side, 7.03 + .676 * i - .19, 7.03 + .676 * i + .19, 1.5, FA - 1.5)
patch(FU, -1, 4.95, 5.90, -58, 41, .25)                                                    # main door (left)
patch(FU, -1, 20.55, 21.25, -30, 18, .25)                                                  # baggage door (left, under the pylon)
patch(FU, 1, 10.25, 10.75, -20, 22.5, .2)                                                  # overwing emergency exit (right)

# ---- cockpit glazing: windscreen in two strips, two side panes, corners as (z, angle)
for side in (1, -1):
    for pane in (((1.42, 88), (1.50, 68), (2.16, 70), (2.10, 88)), ((1.50, 68), (1.70, 47), (2.26, 56), (2.16, 70)),
                 ((1.80, 42), (2.32, 64), (2.92, 45), (2.92, 18)), ((3.08, 18), (3.08, 41), (3.72, 30), (3.72, 15))):
        a, b, c, d = (S(z, th, side) for z, th in pane)
        quad(GL, a, b, c, d, 1.0, P(0, -.3, 2.5), 1, .6, 0)

# ---- small parts
abox(FU, -.03, .03, 1.45, 1.75, 8.0, 8.35)                                                 # blade antennas, top
abox(FU, -.03, .03, 1.45, 1.72, 14.2, 14.5)
abox(FU, -.03, .03, -1.72, -1.45, 6.6, 6.9)                                                # bottom
abox(FU, -.08, .08, 1.45, 1.56, 11.6, 11.8)                                                # beacon
for side in (1, -1):                                                                       # pitot / AoA probes on the nose
    tube(FU, (side * .50, -.80, .78), (side * .56, -.80, .60), 1, 1)
    tube(FU, (side * .78, -.62, 1.50), (side * .86, -.62, 1.32), 1, 1)


# ======================================================================== lifting surfaces: swept ribs
def rib(s0, zle, zte, b, h=.04):
    """Plan-view line (s, z) from the leading edge at s0 to the trailing edge, square to the local generators (the
    constant-chord-fraction lines) so the skin plates are near rectangles instead of sheared parallelograms. b = 1 follows
    the sweep, b = 0 runs straight aft (root and tip, where the planform is cut streamwise)."""
    def slope(phi, s):
        return ((1 - phi) * (zle(s + .01) - zle(s - .01)) + phi * (zte(s + .01) - zte(s - .01))) / .02
    s, z = s0, zle(s0)
    pts = [(s, z)]
    for _ in range(6000):
        phi = (z - zle(s)) / (zte(s) - zle(s))
        sl = slope(min(max(phi, 0), 1), s)
        e = b * np.array([-sl, 1.0]) / math.hypot(sl, 1) + (1 - b) * np.array([0, 1.0])
        e /= np.linalg.norm(e)
        s2, z2 = s + h * e[0], z + h * e[1]
        phi2 = (z2 - zle(s2)) / (zte(s2) - zle(s2))
        if phi2 >= 1:
            t = (1 - phi) / (phi2 - phi)
            pts.append((s + t * h * e[0], z + t * h * e[1]))
            return np.array(pts)
        pts.append((s2, z2))
        s, z = s2, z2
    raise RuntimeError('rib never reached the trailing edge')


def surface(bone, stas, zle, zte, blend, place, nrm, ratio, af, tmin=1.2, tmax=3.0, skip=None):
    """Skin of a lifting surface: one swept rib per station (s values), airfoil `af` along each rib, thickness along nrm.
    place(s, z) -> aircraft metres of the planform point; ratio(s) = thickness / streamwise chord."""
    rings, ts = [], []
    for s0 in stas:
        pl = rib(s0, zle, zte, blend(s0))
        cum = np.r_[0, np.cumsum(np.hypot(*np.diff(pl, axis=0).T))]
        thick = ratio(s0) * (zte(s0) - zle(s0))
        ring = []
        for xc, yt in af:
            u = xc * cum[-1]
            s, z = np.interp(u, cum, pl[:, 0]), np.interp(u, cum, pl[:, 1])
            ring.append(P(*(np.array(place(s, z)) + np.array(nrm(s0) if callable(nrm) else nrm) * yt * thick)))
        rings.append(ring)
        ts.append(max(tmin, min(tmax, thick * PX * .55)))
    loft(bone, rings, ts, closed=False, skip=skip)


ramp = lambda a, b: lambda s: float(min(1, max(0, (s - a) / (b - a))))                       # 0 below a, 1 above b
# ======================================================================== wing
DIH = rad(5)
TE = [(1.0, 18.75), (2.77, 19.09), (4.86, 19.54), (6.25, 19.99), (7.44, 20.45), (8.50, 20.90), (10.37, 21.81),
      (12.26, 22.72), (14.13, 23.63), (15.3, 24.20)]                                       # (lateral, z of the trailing edge)


def wing_le(x): return 12.72 + (x - 2.52) * .7825
def wing_te(x): return float(np.interp(x, [p[0] for p in TE], [p[1] for p in TE])) + (min(x - 1.0, 0) * .19)
def wing_y(x): return -1.05 + (x - 1.5) * math.tan(DIH)


# The winglet continues the wing as one surface: s is the lateral position on the wing, then the distance along the winglet's
# bend (lateral, rise, leading edge z, trailing edge z).
WLET = [(15.30, 0, 22.72, 24.20), (15.80, .14, 23.20, 24.48), (16.22, .50, 23.78, 24.83), (16.52, 1.02, 24.42, 25.20),
        (16.72, 1.60, 25.00, 25.50), (16.80, 1.95, 25.32, 25.62)]
S_TIP = 15.3
WLS = np.r_[0, np.cumsum([math.hypot(b[0] - a[0], b[1] - a[1]) for a, b in zip(WLET, WLET[1:])])]
WLX, WLY, WLZL, WLZT = (pchip(WLS, [w[k] for w in WLET]) for k in (0, 1, 2, 3))
wl = lambda f, s: float(f(min(max(s - S_TIP, 0), WLS[-1])))
def u_le(s): return wing_le(s) if s <= S_TIP else wl(WLZL, s)
def u_te(s): return wing_te(s) if s <= S_TIP else wl(WLZT, s)
def u_xy(s): return (s, wing_y(s)) if s <= S_TIP else (wl(WLX, s), wing_y(S_TIP) + wl(WLY, s))


def u_normal(side):
    def n(s):
        (xa, ya), (xb, yb) = u_xy(s - .01), u_xy(s + .01)
        tx, ty = xb - xa, yb - ya
        l = math.hypot(tx, ty)
        return (-side * ty / l, tx / l, 0)                                                   # the wing's upper side, turned with the bend
    return n


WSTA = list(np.linspace(1.45, S_TIP, 14)) + [S_TIP + d for d in (.45, .9, 1.35, 1.8, 2.25, WLS[-1])]
for side, W in ((1, WR), (-1, WL)):
    surface(W, WSTA, u_le, u_te, lambda s: 1.0, lambda s, z: (side * u_xy(s)[0], u_xy(s)[1], z), u_normal(side),
            lambda s: .125 - .035 * min(1, (s - 1) / 7.5) if s <= S_TIP else .085, WING_AF,
            skip=lambda q: abs(q[0]) < 1.38 * PX)                                          # inside the fuselage
    for x in (4.2, 7.3, 10.6):                                                             # flap track fairings
        tube(W, (side * x, wing_y(x) - .30, wing_te(x) - 1.7), (side * x, wing_y(x) - .15, wing_te(x) + .45), 3.8, 5.4)
        tube(W, (side * x, wing_y(x) - .17, wing_te(x) + .35), (side * x, wing_y(x) - .07, wing_te(x) + .95), 2.4, 2.8)

# ======================================================================== engines (Pearl 10X) and pylons
NX, NY, NN = 2.47, .65, 10
NAC = pchip([21.30, 21.55, 22.6, 24.3, 25.5, 26.2, 26.6], [.80, .90, .94, .93, .84, .70, .60])
for side, E in ((1, ER), (-1, EL)):
    cx = side * NX
    loft(E, [circle(cx, NY, z, float(NAC(z)), NN) for z in stations(21.30, 26.6, (NAC,), .09, 1.8)], 2.0)
    loft(E, [circle(cx, NY, z, r, NN) for z, r in ((21.30, .70), (21.95, .66))], 1.5, out=-1)   # intake duct
    disc(E, cx, NY, 21.95, .67, NN)                                                        # fan
    loft(E, [circle(cx, NY, z, r, 6) for z, r in ((21.95, .24), (21.75, .15), (21.58, .04))], 1.5)  # spinner
    disc(E, cx, NY, 26.35, .57, NN)                                                        # nozzle
    loft(E, [circle(cx, NY, z, r, 6) for z, r in ((26.35, .22), (26.85, .04))], 1.5)       # exhaust plug
    surface(E, (1.10, 1.45, 1.80), lambda s: 22.4 + (s - 1.10) * .43, lambda s: 26.0,
            lambda s: 0.0, lambda s, z: (side * s, NY, z), (0, 1, 0), lambda s: .34 / 3.6, SYM_AF)  # pylon

# ======================================================================== T-tail
TOP = 5.07                                                                                 # height of the tailplane on the fin


def fin_le(y): return 23.8 + (y - 1.475) * 4.2 / (TOP - 1.475)
def fin_te(y): return 28.2 + (y - 1.475) * 2.8 / (TOP - 1.475)
def tp_le(x): return 27.9 + .704 * x
def tp_te(x): return 31.1 + .408 * x


surface(TA, list(np.linspace(1.45, TOP, 10)), fin_le, fin_te, lambda s: 1 - ramp(TOP - 2.0, TOP)(s),
        lambda s, z: (0, s, z), (1, 0, 0), lambda s: .10, SYM_AF, skip=lambda q: q[1] / PX - Y0 < 1.3)
tube(TA, (0, 1.36, 22.3), (0, 1.98, 24.7), 2.4, 6)                                        # dorsal fillet
loft(TA, [circle(0, TOP + .02, z, float(r), 8) for z, r in ((27.2, .05), (27.7, .21), (28.6, .28), (30.4, .28), (31.6, .19),
                                                            (32.4, .05))], 1.5)            # bullet fairing
for side in (1, -1):
    surface(TA, list(np.linspace(.1, 5.64, 9)), tp_le, tp_te, lambda s: ramp(.1, 2.2)(s) * (1 - ramp(3.4, 5.64)(s)),
            lambda s, z: (side * s, TOP - s * math.tan(rad(2)), z), (0, 1, 0), lambda s: .09, SYM_AF)
    abox(TA, side * 5.60, side * 5.70, TOP - .27, TOP - .13, 31.9, 33.38)                  # tip cap

# ======================================================================== bones and UV layout
bones = [dict(name='root', pivot=[0, 0, 0], rotation=[0, 180, 0]), dict(name='base', parent='root', pivot=[0, 0, 0])]
bones += [dict(name=n, parent='base', pivot=[0, 0, 0]) for n in (FU, GL, WL, WR, EL, ER, TA)]


def texels(c):
    return [max(1, math.ceil(s / Q)) for s in c['size']]


def rect(c):
    w, h, d = texels(c)
    return 2 * (d + w) + 1, d + h + 1


def pack(width):
    x = y = row = 0
    place = {}
    for i in sorted(range(len(cubes)), key=lambda i: -rect(cubes[i])[1]):
        w, h = rect(cubes[i])
        if x + w > width:
            x, y, row = 0, y + row, 0
        place[i] = (x, y)
        x += w
        row = max(row, h)
    return place, y + row


W = 128
while True:
    place, need = pack(W)
    if need <= W * 2:
        break
    W *= 2
TH = 1 << (need - 1).bit_length()
r = lambda v: round(float(v), 4)
for i, c in enumerate(cubes):
    (u, v), (w, h, d) = place[i], texels(c)
    f = lambda uv, sz: dict(uv=[u + uv[0], v + uv[1]], uv_size=sz)
    out = dict(origin=[r(a - b / 2) for a, b in zip(c['centre'], c['size'])], size=[r(s) for s in c['size']])
    if c['rot']:
        out.update(pivot=[r(a) for a in c['centre']], rotation=c['rot'])
    out['uv'] = dict(up=f((d, 0), [w, d]), down=f((d + w, 0), [w, d]), east=f((0, d), [d, h]), north=f((d, d), [w, h]),
                     west=f((d + w, d), [d, h]), south=f((2 * d + w, d), [w, h]))
    next(b for b in bones if b['name'] == c['bone']).setdefault('cubes', []).append(out)

# self-check: the model must match the real aircraft's overall size (33.4 m x 33.6 m x 8.4 m) within 0.4 m
ext = [np.abs(c['frame'] * np.array(c['size'])[:, None] / 2).sum(0) for c in cubes]      # half extent of each turned cube
lo = np.min([c['centre'] - e for c, e in zip(cubes, ext)], 0) / PX
hi = np.max([c['centre'] + e for c, e in zip(cubes, ext)], 0) / PX
assert abs((hi[2] - lo[2]) - 33.4) < .6 and abs((hi[0] - lo[0]) - 33.6) < .6 and abs(hi[1] - 8.4) < .4, (lo, hi)
BUDGET_OK = 400 <= len(cubes) <= 1500

geo = {'format_version': '1.12.0', 'minecraft:geometry': [dict(
    description=dict(identifier='geometry.falcon_10x', texture_width=W, texture_height=TH, visible_bounds_width=36,
                     visible_bounds_height=10, visible_bounds_offset=[0, 4, 0]), bones=bones)]}
json.dump(geo, open(RES + 'models/bedrock/vehicle/falcon_10x.geo.json', 'w'), indent=1)
for k, v in MISFIT.items():
    print('  %-11s %4d plates, corner misfit px: mean %.2f  max %.2f' % (k, len(v), np.mean(v), np.max(v)))
print('budget ok' if BUDGET_OK else 'OVER BUDGET')
print(len(cubes), 'cubes,', sum(1 for c in cubes if c['rot']), 'rotated, uv', W, 'x', TH, 'size m', np.round(hi - lo, 2))

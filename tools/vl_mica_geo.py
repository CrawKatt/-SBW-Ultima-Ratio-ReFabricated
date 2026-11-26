"""Builds the low-poly VL MICA by hand (geo.json + a plain grey texture to paint over). Run from the project root:
    python tools/vl_mica_geo.py

Placed from measurements of the Meshy scan (annotated side / front / top renders and numeric slices, 1 scan unit = 80 px
= 5 m) and from photos of the real launcher: a Mercedes Zetros 6x6 carrying a flat 3.7 m container on a hook-lift frame,
hinged at the rear of the bed, with 4 vertical silos in the end that ends up on top. Same conventions as the Kerax: 1 block
= 16 px, ground at y = 0, front of the truck on +Z, left wheels on -X, root turned 180 deg. No wheels: the six wheel bones
are there, empty, at the wheel centres.

Cube rotations are in model space. Blockbench turns a cube by Rz(-rz) . Ry(ry) . Rx(-rx), so rx > 0 raises the +Z end and
ry > 0 pushes it towards +X. panel() / tube() aim a box at any direction with two angles. Cubes carry a box UV, none is
thinner than 1 px, nothing is painted."""
import json, math
from PIL import Image

RES = 'src/main/resources/assets/ultimaratio/'
cubes = []
H, L, ARMS = 'hull', 'launcher', 'hooklift'
D = math.degrees


# ======================================================================== helpers
def box(bone, x0, x1, y0, y1, z0, z1, rot=(0, 0, 0), piv=None):
    """Axis-aligned box (min/max corners), optionally turned around piv (default: its centre)."""
    c = dict(bone=bone, x0=min(x0, x1), x1=max(x0, x1), y0=min(y0, y1), y1=max(y0, y1), z0=min(z0, z1), z1=max(z0, z1),
             rot=[round(v, 3) for v in rot] if any(abs(v) > 1e-6 for v in rot) else None, pivot=piv)
    for a in 'xyz':                                  # nothing thinner than 1 px: thinner faces cannot be painted in a box UV
        if c[a + '1'] - c[a + '0'] < 1:
            m = (c[a + '0'] + c[a + '1']) / 2
            c[a + '0'], c[a + '1'] = m - 0.5, m + 0.5
    if c['rot'] and piv is None:
        c['pivot'] = [(c['x0'] + c['x1']) / 2, (c['y0'] + c['y1']) / 2, (c['z0'] + c['z1']) / 2]
    cubes.append(c)


def cbox(bone, cx, cy, cz, sx, sy, sz, rot=(0, 0, 0)):
    """Box given by centre and size, turned around its centre."""
    box(bone, cx - sx / 2, cx + sx / 2, cy - sy / 2, cy + sy / 2, cz - sz / 2, cz + sz / 2, rot, [cx, cy, cz])


def sym(bone, x0, x1, y0, y1, z0, z1, rot=(0, 0, 0), piv=None):
    """The box and its mirror image across x = 0 (x0..x1 is the +X copy)."""
    box(bone, x0, x1, y0, y1, z0, z1, rot, piv)
    box(bone, -x1, -x0, y0, y1, z0, z1, (rot[0], -rot[1], -rot[2]), None if piv is None else [-piv[0], piv[1], piv[2]])


def unit(v):
    n = math.sqrt(sum(a * a for a in v))
    return [a / n for a in v]


def aim(d):
    """Rotation that turns a box's local +Z onto direction d (local X stays horizontal)."""
    dx, dy, dz = unit(d)
    return (D(math.asin(max(-1, min(1, dy)))), D(math.atan2(dx, dz)), 0)


def panel(bone, c, n, w, h, t):
    """Flat slab centred on c, w wide (horizontal), h tall (along the slope), t thick along the normal n."""
    cbox(bone, c[0], c[1], c[2], w, h, t, aim(n))


def tube(bone, p0, p1, w, h):
    """Box running from p0 to p1 with a w x h section."""
    d = [b - a for a, b in zip(p0, p1)]
    ln = math.sqrt(sum(a * a for a in d))
    m = [(a + b) / 2 for a, b in zip(p0, p1)]
    cbox(bone, m[0], m[1], m[2], w, h, ln, aim(d))


def mirror(n):
    return [-n[0], n[1], n[2]]


def prism(bone, axis, cx, cy, cz, apothem, length, n=8):
    """Regular n-gon prism along an axis built from n/2 crossing slabs."""
    s = 2 * apothem * math.tan(math.pi / n)
    for k in range(n // 2):
        a = k * 360 / n
        if axis == 'x':
            cbox(bone, cx, cy, cz, length, s, 2 * apothem, (a, 0, 0))
        elif axis == 'z':
            cbox(bone, cx, cy, cz, 2 * apothem, s, length, (0, 0, -a))
        else:
            cbox(bone, cx, cy, cz, 2 * apothem, length, s, (0, a, 0))


def arch(bone, zc, yc, r, x0, x1, a0=12, a1=168, step=14, t=1.3):
    """Half ring of plates over a wheel: radius r around (zc, yc), from angle a0 to a1 (0 = front, 90 = top)."""
    n = max(2, int((a1 - a0) / step))
    for k in range(n):
        a = math.radians(a0 + (a1 - a0) * (k + .5) / n)
        chord = 2 * r * math.tan(math.radians((a1 - a0) / n / 2)) + 0.6
        panel(bone, ((x0 + x1) / 2, yc + (r - t / 2) * math.sin(a), zc + (r - t / 2) * math.cos(a)), (0, math.sin(a), math.cos(a)),
              x1 - x0, chord, t)


# ======================================================================== wheel bones (empty: the wheels are added by hand)
WHEEL_Z = {'0Turn': 52.6, '1': -20.8, '2': -41.3}
WHEEL_R = {'0Turn': 8.9, '1': 9.2, '2': 8.8}
WHEEL_CENTRES = {'wheel%s%s' % (s, k): [sx * 15.55, WHEEL_R[k], WHEEL_Z[k]] for s, sx in (('L', -1), ('R', 1)) for k in WHEEL_Z}

# ======================================================================== chassis
for z0, z1 in ((-69, -42), (-42, -8), (-8, 24), (24, 50), (50, 72)):                      # frame rails, C section
    for sx in (1, -1):
        a, b = sorted((sx * 9.6, sx * 12.4))
        box(H, a, b, 14.6, 15.8, z0, z1 - 0.2)
        box(H, a, b, 19.3, 20.5, z0, z1 - 0.2)
        box(H, *sorted((sx * 11.2, sx * 12.4)), 15.8, 19.3, z0, z1 - 0.2)
for z in (-66, -50, -33, -12, 6, 23, 41, 58, 69):                                          # cross members
    box(H, -9.6, 9.6, 15, 18.6, z - 0.9, z + 0.9)
for k in WHEEL_Z:                                                                          # axles, differentials, springs
    zc, r = WHEEL_Z[k], WHEEL_R[k]
    box(H, -13, 13, r - 1.2, r + 1.2, zc - 1.4, zc + 1.4)
    box(H, -3.8, 3.8, r - 2.6, r + 2.4, zc - 3.6, zc + 3.6)
    prism(H, 'z', 0, r - 0.2, zc + 4.5, 1.9, 1.5, 8)
    sym(H, 9.3, 12.3, r + 2.3, r + 3.5, zc - 6.5, zc + 6.5)
    sym(H, 9.7, 11.9, r + 3.5, r + 4.4, zc - 5, zc + 5)
    sym(H, 10, 11.6, r + 4.4, r + 5.2, zc - 3.2, zc + 3.2)
    for sx in (1, -1):                                                                     # brake drums at the axle ends
        prism(H, 'x', sx * 13.6, r, zc, 3.4, 2.4, 8)
box(H, -1, 1, 9.2, 11.2, -38, -24)                                                         # propeller shafts
box(H, -1, 1, 9.2, 11.2, -17, 48)
for z in (-30.5, 14, 31):
    cbox(H, 0, 10.2, z, 2.6, 2.6, 2.6)
box(H, -3, 3, 7, 12.5, 40, 47.5)                                                           # engine sump, gearbox
box(H, -5.5, 5.5, 8, 13.5, 28, 40)
tube(H, (-3, 11, 3), (-3, 11, 22), 1.6, 1.6)                                               # exhaust line
tube(H, (-3, 11, 22), (-8.4, 20.4, 22.6), 1.6, 1.6)
for sx in (1, -1):                                                                         # fuel tank (octagonal) with straps, battery box
    prism(H, 'z', sx * 15.6, 15.2, 29.6, 5.0, 13.4, 8)
    for z in (24.6, 29.6, 34.6):
        prism(H, 'z', sx * 15.6, 15.2, z, 5.5, 1.0, 8)
    box(H, *sorted((sx * 12.6, sx * 14.2)), 9.8, 18, 36.6, 41)
    prism(H, 'x', sx * 17.9, 15.2, 33.4, 1.3, 1.0, 8)
sym(H, 12, 17.2, 7.2, 15.2, -10.5, 12)                                                     # air tanks / side guard
for k in range(5):
    sym(H, 12.2, 17.5, 8 + k * 1.5, 8.9 + k * 1.5, -10, 11.6)
sym(H, 16.2, 18.2, 6.6, 8.6, 12.5, 42)                                                     # side under-run bar
sym(H, 17.2, 18.6, 6, 11, 13.5, 14.6)
sym(H, 17.2, 18.6, 6, 11, 40, 41.2)
sym(H, 12.6, 18.4, 13.4, 14.6, 22, 37.5)
sym(H, 14, 18.6, 15.6, 16.6, 38, 46)

# ======================================================================== cab
T_WALL = math.atan(0.15)                                                                   # the upper cab leans in: 17 px at y 33 -> 15.3 at y 44.6
NW = (math.cos(T_WALL), math.sin(T_WALL), 0)                                               # outward normal of a cab wall (right side)


def xo(y):
    return 17.0 if y <= 33 else 17.0 - 0.15 * (y - 33)


def wall(sx, y0, y1, z0, z1, off, t):
    """Flat piece lying on the leaning cab wall, off px proud of it, t thick; y0..y1 up the wall, z0..z1 along it."""
    ym = (y0 + y1) / 2
    n = [sx * NW[0], NW[1], 0] if ym > 33 else [sx, 0, 0]
    ln = (y1 - y0) / (NW[0] if ym > 33 else 1)
    c = [sx * xo(ym) + n[0] * (off - t / 2), ym + n[1] * (off - t / 2), (z0 + z1) / 2]
    panel(H, c, n, z1 - z0, ln, t)


box(H, -16.2, 16.2, 20.8, 33, 22, 50.2)                                                    # lower cab core
box(H, -14.6, 14.6, 33, 44.9, 22, 47.4)                                                    # upper cab core
box(H, -16.8, 16.8, 20.6, 33, 21.4, 23)                                                    # rear wall
box(H, -15.4, 15.4, 33, 44.6, 21.4, 23)
box(H, -14, 14, 43.8, 45.5, 22, 47.6)                                                      # roof
for sx in (1, -1):
    wall(sx, 21, 33, 22, 50.2, 0, 1.4)                                                     # lower side skin
    wall(sx, 33, 44.6, 22, 48.2, 0, 1.5)                                                   # leaning upper side skin
    # roof edge chamfer
    panel(H, (sx * 14.6, 44.9, 34.8), (sx * .55, .84, 0), 25.6, 2.2, 1.3)
    # rear corner chamfers
    panel(H, (sx * 16.1, 27, 21.8), (sx * .7, 0, -.7), 2.4, 12.6, 1.2)
    panel(H, (sx * 15.2, 38.8, 21.8), (sx * .7, .1, -.7), 2.4, 11.4, 1.2)
    panel(H, (sx * 7.7, 45.3, 22.4), unit((0, .72, -.69)), 14.6, 2.2, 1.2)                # rounded rear edge of the roof
    for y in (24.6, 29.4, 38.6, 42):                                                      # door hinges
        wall(sx, y - 0.8, y + 0.8, 47.2, 48.6, 1.6, 0.8)
    # rear window frame and ladder lamps
    box(H, *sorted((sx * 1.4, sx * 9.4)), 36, 42.4, 20.8, 21.4)
    box(H, *sorted((sx * 12.4, sx * 14.2)), 24, 28, 20.8, 21.6)
# the sloped windscreen: a centre pane and two wrapped panes (plane z = 50.4 - 0.3 (y - 34.5))
NWS = unit((0, 0.958, 0.287))
panel(H, (0, 39.8, 48.5), unit((0, 0.287, 0.958)), 16.6, 11.4, 1.4)
for sx in (1, -1):
    ny, nz = 0.287, 0.958
    yaw = math.radians(10)
    panel(H, (sx * 11.9, 39.8, 48.0), unit((sx * nz * math.sin(yaw), ny, nz * math.cos(yaw))), 8.2, 11.4, 1.4)
    # frame around the windscreen
    panel(H, (sx * 15.6, 39.8, 47.7), unit((sx * .95, .08, .3)), 2.2, 11.8, 1.4)               # A pillar, wrapped
    tube(H, (sx * 15.4, 34, 50.9), (sx * 14.2, 45, 47.7), 2.0, 2.4)
    cbox(H, sx * 15.7, 39.4, 49.0, 1.6, 12, 3.2, (15, 0, 0))                                 # pillar wedge, fills the side
    box(H, *sorted((sx * 16.2, sx * 17.4)), 33.2, 34.8, 49.4, 51)
panel(H, (0, 34.2, 50.6), unit((0, .287, .958)), 31.6, 1.8, 1.8)                           # lower frame
panel(H, (0, 44.7, 47.6), unit((0, .4, .92)), 30.6, 1.7, 1.8)                              # upper frame
cbox(H, 0, 45.8, 48.6, 31.6, 1.2, 3.2, (-14, 0, 0))                                        # sun visor
box(H, -15.4, 15.4, 32.6, 34.6, 50.2, 53)                                                  # scuttle under the windscreen
box(H, -14, 14, 31.2, 33, 52.8, 55)
# doors, windows, handles, steps, mirrors
for sx in (1, -1):
    wall(sx, 21.8, 33.2, 24.6, 44, 0.9, 0.9)                                               # lower door
    wall(sx, 26.4, 33.2, 44, 47.8, 0.9, 0.9)                                               # door front, cut round the wheel arch
    cbox(H, sx * 17.5, 24.4, 45.6, 1.4, 4.4, 4.2, (-44 * 1, 0, 0))                         # arch lip
    wall(sx, 33.2, 34.6, 24.6, 48.6, 0.9, 0.9)                                             # belt line
    wall(sx, 34.4, 43.4, 24.6, 26.4, 0.9, 0.9)                                             # window frame: rear
    wall(sx, 34.4, 43.4, 36.2, 37.6, 0.9, 0.9)                                             # B pillar
    wall(sx, 42.2, 43.8, 24.6, 47.2, 0.9, 0.9)                                             # top
    wall(sx, 34.8, 42.4, 26.4, 36.2, -0.1, 0.8)                                            # glass, rear window
    wall(sx, 34.8, 42.4, 37.6, 46.6, -0.1, 0.8)                                            # glass, front window
    wall(sx, 29.4, 30.4, 40.8, 44.4, 1.6, 0.8)                                             # door handles
    wall(sx, 36.6, 37.6, 38, 40, 1.4, 0.8)
    wall(sx, 23, 24, 26, 43, 1.0, 0.8)                                                     # door sill strip
    wall(sx, 21.8, 33.2, 24.2, 24.8, 1.3, 0.7)                                             # door seams
    # steps and grab handles
    box(H, *sorted((sx * 15, sx * 19.6)), 12.4, 13.4, 30, 42)
    box(H, *sorted((sx * 15.6, sx * 19)), 16.6, 17.6, 29, 41)
    box(H, *sorted((sx * 18.8, sx * 19.6)), 12.4, 16.8, 28, 29)
    box(H, *sorted((sx * 18.8, sx * 19.6)), 12.4, 16.8, 41, 42)
    box(H, *sorted((sx * 17.9, sx * 18.9)), 35.4, 41.4, 48.4, 49.2)
    box(H, *sorted((sx * 17.9, sx * 18.9)), 35.4, 36.2, 47, 49.2)
    box(H, *sorted((sx * 17.9, sx * 18.9)), 40.6, 41.4, 47, 49.2)
    # mirrors: two stacked housings on arms, turned slightly outward
    tube(H, (sx * 17.2, 41.4, 47.6), (sx * 19.6, 41.8, 49.6), 1.4, 1.4)
    tube(H, (sx * 17.2, 35.6, 47.6), (sx * 19.6, 35.2, 49.6), 1.4, 1.4)
    cbox(H, sx * 20.8, 40.2, 50.2, 4.4, 5.8, 1.8, (4, sx * 10, 0))
    cbox(H, sx * 20.8, 34.4, 50.2, 4.4, 4.8, 1.8, (4, sx * 10, 0))
    box(H, *sorted((sx * 20.8 - sx * 1.4, sx * 20.8 + sx * 1.4)), 36.8, 37.8, 49.6, 50.6)
    # side marker lamps
    for z, y in ((24.4, 21.6), (49.4, 21.6), (24.6, 44.6), (47.2, 44.6)):
        box(H, *sorted((sx * 17.2, sx * 18.2)), y - 0.6, y + 0.6, z - 1.1, z + 1.1)
    box(H, *sorted((sx * 18.4, sx * 19)), 22.6, 24.4, 33.2, 34.4)
    prism(H, 'x', sx * 18.2, 16.4, 28.4, 1.2, 0.8, 8)
    prism(H, 'x', sx * 19.0, 18.6, 35.4, 1.0, 0.7, 8)
# roof: beacons, antenna, hatch, ribs
for z0 in (26.4, 33.6):
    prism(H, 'y', 0, 46.4, z0, 2.4, 2.6, 8)
box(H, -4.6, -3.4, 45.6, 49.4, 41, 42.2)
cbox(H, 3, 46.4, 41.6, 3.2, 1.6, 2.4)
for k in range(4):
    box(H, -12.5, 12.5, 45.5, 46.3, 38.6 + k * 2.2, 39.2 + k * 2.2)
sym(H, 6, 12.4, 45.5, 46.4, 25, 33)
# snorkel on the right A pillar (-x), tube and intake head
snx = -14.6
tube(H, (snx, 32.8, 50.8), (snx, 45.4, 48.0), 3.2, 3.2)
tube(H, (snx, 45.4, 48.0), (snx, 47.2, 47.0), 3.4, 3.4)
prism(H, 'y', snx, 47.9, 46.6, 3.5, 2.6, 8)
prism(H, 'y', snx, 49.5, 46.6, 2.6, 1.4, 8)
box(H, snx - 2.2, snx + 2.2, 31.8, 34, 50, 53)
for sx in (-1, 1):                                                                         # wipers, parked
    tube(H, (sx * 13.4, 35.2, 50.5), (sx * 1.6, 36.0, 50.3), 0.9, 0.9)
    tube(H, (sx * 12.4, 35.4, 50.5), (sx * 2.6, 36.2, 50.3), 0.9, 0.9)

# ======================================================================== hood and front
HOOD_TOP = ((52.4, 32.4), (72.8, 28.9))
hl = math.hypot(HOOD_TOP[1][0] - HOOD_TOP[0][0], HOOD_TOP[1][1] - HOOD_TOP[0][1])
hn = unit((0, (HOOD_TOP[1][0] - HOOD_TOP[0][0]), -(HOOD_TOP[1][1] - HOOD_TOP[0][1])))      # normal of the hood top (up, a bit forward)
hmid = ((HOOD_TOP[0][0] + HOOD_TOP[1][0]) / 2, (HOOD_TOP[0][1] + HOOD_TOP[1][1]) / 2)
panel(H, (0, hmid[1] - hn[1] * 0.7, hmid[0] - hn[2] * 0.7), hn, 24.2, hl, 1.4)             # hood top
box(H, -12.6, 12.6, 20, 27.8, 53, 72.4)                                                    # hood core (hidden)
for sx in (1, -1):
    # hood side chamfers (the hood narrows towards the top) and hood sides
    cn = unit((sx * .72, .72 * hn[1], .72 * hn[2]))
    panel(H, (sx * 13.4, hmid[1] - 1.3, hmid[0]), cn, hl, 4.0, 1.3)
    box(H, *sorted((sx * 14.2, sx * 15.4)), 23.6, 28.2, 52.4, 72.6)
    panel(H, (sx * 14.8, 26.6, 73), unit((sx * .8, 0, .6)), 3.0, 8.4, 1.2)                 # rounded front corner of the hood
    box(H, *sorted((sx * 12.2, sx * 15.4)), 20.4, 24, 52.4, 73)                           # lower hood side
    # hood latches, side vents
    box(H, *sorted((sx * 14.4, sx * 15.8)), 24.6, 26.2, 56, 60)
    box(H, *sorted((sx * 14.4, sx * 15.8)), 24.6, 26.2, 64, 66)
cbox(H, 0, 30.2, 53.4, 28.4, 1.2, 2.4, (-8, 0, 0))                                         # hood rear edge
panel(H, (0, hmid[1] - hn[1] * 0.7 + hn[1] * 0.9, hmid[0] - hn[2] * 0.7 + hn[2] * 0.9), hn, 12, hl - 5, 0.9)      # raised pad
panel(H, (0, 28.5, 73.5), unit((0, .72, .69)), 30, 2.6, 1.4)                               # nose, rounded over
# front face, raked back at the top; every piece sits on that plane (ft = point on it, off px in front)
RAKE = math.tan(math.radians(7.5))
FACE = unit((0, RAKE, 1))


def ft(x, y, off=0.0):
    return (x, y + off * FACE[1], 74.4 - RAKE * (y - 24) + off * FACE[2])


panel(H, ft(0, 24, -1.0), FACE, 31.2, 10.6, 2.0)                                           # face block
panel(H, ft(0, 24.6, 0.4), FACE, 26.4, 8.6, 1.0)                                           # grille shield
for sx in (1, -1):
    panel(H, ft(sx * 11.6, 28.6, 0.6), unit((sx * .6, .5, .75)), 4.4, 2.0, 1.0)            # cut upper corners of the shield
    panel(H, ft(sx * 6.6, 24.6, 1.1), FACE, 1.2, 8.0, 0.9)                                  # grille uprights
for yy in (21.6, 24.4, 27.0):                                                              # grille bars
    panel(H, ft(0, yy, 1.1), FACE, 23.6, 1.3, 0.9)
panel(H, ft(0, 29.6, 0.2), FACE, 31.2, 1.4, 1.2)                                           # top edge of the face
prism(H, 'z', ft(0, 24.4, 1.6)[0], ft(0, 24.4, 1.6)[1], ft(0, 24.4, 1.6)[2], 2.8, 0.7, 8)  # star ring
for k in range(3):
    cbox(H, *ft(0, 24.4, 2.0), 1.0, 5.4, 0.7, (RAKE * 57, 0, k * 60))
for sx in (1, -1):
    # head lamps and indicators in the wings
    panel(H, ft(sx * 16.4, 24.4, -0.3), FACE, 5.6, 5.0, 2.2)
    panel(H, ft(sx * 16.4, 24.8, 1.0), FACE, 4.2, 2.8, 0.7)
    panel(H, ft(sx * 16.4, 27.2, 0.6), unit((0, .5, .8)), 5.8, 1.4, 1.2)                   # lamp brow
    panel(H, ft(sx * 16.4, 21.2, 0.2), FACE, 4.6, 1.8, 1.0)                                # indicator
    panel(H, ft(sx * 13.0, 19.8, 0.4), FACE, 3.2, 1.8, 1.0)                                # fog lamp
    # bumper: centre block, wings turning round the corners
    box(H, *sorted((sx * 2, sx * 13.6)), 13.2, 19.2, 74.2, 77.2)
    panel(H, (sx * 16.0, 16.2, 75.3), unit((sx * .7, 0, .7)), 4.6, 6.0, 1.8)
    box(H, *sorted((sx * 16.6, sx * 18.2)), 13.4, 19.2, 72.2, 74.2)
    prism(H, 'z', sx * 11.2, 16, 77.4, 1.5, 0.9, 8)                                         # round bumper lights
    box(H, *sorted((sx * 17.6, sx * 22.2)), 15.8, 17.2, 73.4, 75)                          # tow hooks
    box(H, *sorted((sx * 10.5, sx * 14.5)), 10.4, 13.2, 74.2, 76.2)
    box(H, *sorted((sx * 15.2, sx * 19.8)), 11, 16.8, 62.2, 66.6)                          # mud guards
    box(H, *sorted((sx * 15.6, sx * 19.2)), 18.4, 20.2, 62, 73)
    box(H, *sorted((sx * 8.4, sx * 13.4)), 11.4, 12.4, 76.2, 77)
box(H, -2.4, 2.4, 13.2, 19.2, 74.2, 77.2)
box(H, -8, 8, 10.6, 13.2, 74, 75.8)
box(H, -4.2, 4.2, 14.4, 17.8, 77.2, 77.7)                                                  # number plate
prism(H, 'z', 0, 15.6, 78.2, 1.4, 1.2, 8)                                                   # towing eye

# front wings and wheel arches (flared, with a rolled outer lip)
for sx in (1, -1):
    a0, a1 = (sx * 14.6, sx * 18.0), (sx * 17.8, sx * 18.9)
    arch(H, 52.6, 8.9, 12.2, min(a0), max(a0), 10, 170, 14, 1.4)                           # inner flare
    arch(H, 52.6, 8.9, 12.9, min(a1), max(a1), 14, 166, 14, 1.2)                           # rolled lip
    box(H, *sorted((sx * 14.6, sx * 18.8)), 22.8, 24.2, 44.6, 60.8)                        # wing top
    panel(H, (sx * 17.9, 23.8, 52.8), unit((sx * .7, .7, 0)), 16.4, 1.8, 1.2)              # rounded outer edge
    box(H, *sorted((sx * 14.6, sx * 18.4)), 14.4, 23, 62.6, 63.8)                          # front of the wing
    box(H, *sorted((sx * 14.6, sx * 18.4)), 15.6, 23.6, 41.4, 42.8)                        # rear of the wing, to the cab
    panel(H, (sx * 16.6, 24, 63.4), unit((0, .55, .83)), 4.6, 2.6, 1.2)
    panel(H, (sx * 16.6, 24, 42.2), unit((0, .55, -.83)), 4.6, 2.6, 1.2)

# ======================================================================== equipment behind the cab
box(H, -16.6, 16.6, 20.4, 39.4, 4.2, 19.6)                                                 # tool box A
box(H, -16.8, 16.8, 38.4, 39.4, 3.6, 20)
box(H, -15.8, 15.8, 22, 38, 19.6, 20.4)
for sx in (1, -1):
    panel(H, (sx * 15.2, 39.4, 12), unit((sx * .6, .8, 0)), 14.4, 1.8, 1.2)                # edge chamfers
for k in range(6):                                                                         # shutter slats
    sym(H, 16.6, 17.2, 22.2 + k * 2.6, 23.4 + k * 2.6, 6.4, 17.4)
sym(H, 16.6, 17.4, 21, 39, 4.4, 5.6)
sym(H, 16.6, 17.4, 21, 39, 18.2, 19.4)
box(H, -16, 16, 23, 41.2, -8.6, 2.8)                                                       # equipment cabinet B
box(H, -16.8, 16.8, 40.2, 41.4, -9, 3.4)
for sx in (1, -1):
    panel(H, (sx * 15.4, 41.4, -3), unit((sx * .6, .8, 0)), 12.2, 1.8, 1.2)
sym(H, 16, 16.9, 25, 40, -7.6, 1.6)
sym(H, 16.9, 17.5, 29, 37, -6.4, -0.6)
sym(H, 15.8, 17.2, 28.2, 29.6, -3.6, -2.6)
sym(H, 16.2, 17.6, 22, 40, -9, -8)
for sx in (1, -1):                                                                         # ladder / hand rail between the boxes
    box(H, *sorted((sx * 16.4, sx * 17.6)), 22.4, 38, 20.6, 21.4)
    box(H, *sorted((sx * 16.4, sx * 17.6)), 22.4, 38, 22, 22.8)
    for k in range(4):
        box(H, *sorted((sx * 16.4, sx * 17.2)), 24 + k * 3.6, 24.8 + k * 3.6, 20.6, 22.8)
box(H, -14, 14, 36, 36.6, 3, 5)
tube(H, (-12, 41.6, 3), (-12, 46, 8), 1.2, 1.2)                                            # cable reel hook / aerial base

# ======================================================================== launcher module on the hook-lift frame
HZ, BY, BT, BX = -66.5, 26.2, 45.0, 15.3                                                    # hinge z, container bottom / top, half width
box(H, -13.4, 13.4, 21, BY, -70.5, -62.4)                                                  # rear hinge block
for sx in (1, -1):                                                                         # sub-frame rails and bed
    box(H, *sorted((sx * 11.4, sx * 14)), 20.4, 24.4, -69, -8.4)
    box(H, *sorted((sx * 9.2, sx * 11.4)), 20.4, 21.4, -69, -8.4)
for z in (-62, -52, -42, -32, -22, -12):
    box(H, -11.4, 11.4, 21, 23, z - 0.9, z + 0.9)
    box(H, -12.6, 12.6, 23.2, 24.6, z - 1.1, z + 1.1)
for sx in (1, -1):                                                                         # slide rollers
    for z in (-58, -34, -14):
        prism(H, 'x', sx * 8, 26, z, 1.5, 3.4, 8)

box(L, -BX, BX, BY, BT, HZ, -12.2)                                                         # the container
for sx in (1, -1):                                                                         # corner posts, seams, bevelled edges
    for z0, z1 in ((HZ, HZ + 2.2), (-14.4, -12.2)):
        box(L, *sorted((sx * (BX - 0.2), sx * (BX + 0.5))), BY, BT, z0, z1)
    for k in range(5):
        box(L, *sorted((sx * (BX - 0.1), sx * (BX + 0.3))), BY + 0.4, BT - 0.4, -22 - k * 10.5, -21.2 - k * 10.5)
    box(L, *sorted((sx * (BX - 0.1), sx * (BX + 0.4))), BY, BY + 1.4, HZ, -12.2)
    box(L, *sorted((sx * (BX - 0.1), sx * (BX + 0.4))), BT - 1.4, BT, HZ, -12.2)
    panel(L, (sx * (BX - 0.9), BT - 0.1, (HZ - 12.2) / 2), unit((sx * .7, .7, 0)), 54.6, 2.4, 1.2)     # bevel along the roof edge
    panel(L, (sx * (BX - 0.9), BY + 0.1, (HZ - 12.2) / 2), unit((sx * .7, -.7, 0)), 54.6, 2.4, 1.2)    # bevel along the floor edge
    panel(L, (sx * (BX - 0.1), (BY + BT) / 2, HZ + 0.4), unit((sx * .7, 0, -.7)), 2.2, BT - BY, 1.2)    # vertical bevels at the rear
for z in (-60, -43, -26):                                                                  # roof ribs
    box(L, -BX, BX, BT, BT + 0.5, z - 0.6, z + 0.6)
panel(L, (0, BT - 0.1, HZ + 0.6), unit((0, .7, -.7)), 2 * BX - 3, 2.2, 1.2)               # rear roof bevel
for sx in (1, -1):                                                                         # corner castings on the roof
    for z0 in (HZ + 1, -16.4):
        box(L, *sorted((sx * 12.6, sx * 15.3)), BT, BT + 0.9, z0, z0 + 2.4)
# front end (top of the launcher once raised): 4 silos in a 2 x 2 frame, with lids
bars_x = [(-BX, -BX + 1.4), (-0.7, 0.7), (BX - 1.4, BX)]
rows = [(BY, BY + 1.6), ((BY + BT) / 2 - 0.8, (BY + BT) / 2 + 0.8), (BT - 1.6, BT)]
for x0, x1 in bars_x:
    box(L, x0, x1, BY, BT, -12.2, -9.4)
for y0, y1 in rows:
    box(L, -BX + 1.4, BX - 1.4, y0, y1, -12.2, -9.4)
mid = (BY + BT) / 2
for sx in (-1, 1):                                                                         # silo lids
    for yc in ((BY + 1.6 + mid - 0.8) / 2, (mid + 0.8 + BT - 1.6) / 2):
        xc = sx * 7.3
        prism(L, 'z', xc, yc, -11.5, 2.9, 0.7, 8)
        cbox(L, xc, yc, -11.0, 1.2, 1.2, 0.5)
        for k in range(4):
            a = math.radians(45 + 90 * k)
            cbox(L, xc + 4.3 * math.cos(a), yc + 2.4 * math.sin(a), -11.7, 1.1, 1.1, 0.8)
box(L, -BX - 0.4, -BX + 0.2, BY + 6, BT - 6, -12.2, -9.4)
box(L, BX - 0.2, BX + 0.4, BY + 6, BT - 6, -12.2, -9.4)
for sx in (1, -1):                                                                         # tie-down rings, lifting eyes, hand rail
    for z in (-60, -50, -40, -30, -20):
        box(L, *sorted((sx * (BX + 0.4), sx * (BX + 1.4))), BY + 3.4, BY + 4.6, z - 0.7, z + 0.7)
    for z in (HZ + 4, -17):
        box(L, *sorted((sx * BX, sx * (BX + 0.8))), BT - 3.6, BT - 2.2, z - 1, z + 1)
    box(L, *sorted((sx * 14.4, sx * 15.2)), BT, BT + 1.8, HZ + 2, HZ + 3)
    box(L, *sorted((sx * 14.4, sx * 15.2)), BT, BT + 1.8, -16.8, -15.8)
    box(L, *sorted((sx * 14.6, sx * 15)), BT + 1.4, BT + 1.8, HZ + 2, -15.8)

# hook-lift arms: a knuckled arm on each side, lift cylinders with rods, hinge pins, crossbar and hook towers
for sx in (1, -1):
    xa, xb = sorted((sx * 16.2, sx * 18.6))
    xm = sx * 17.4
    tube(ARMS, (xm, 29.5, -69), (xm, 41, -34), 2.4, 2.8)                                   # rising arm
    cbox(ARMS, xm, 41, -33.2, 2.4, 3.6, 3.6, (-8, 0, 0))                                   # knuckle
    tube(ARMS, (xm, 41.2, -33.5), (xm, 41.2, -15.5), 2.4, 2.8)                             # level arm
    tube(ARMS, (xm, 41.2, -15.5), (xm, 31.5, -11), 2.4, 2.8)                               # front strut
    cbox(ARMS, xm, 30.6, -69.2, 2.4, 5.6, 3)                                               # hinge eye
    prism(ARMS, 'x', xm, 30.0, -68.4, 1.5, 3.6, 8)                                         # hinge pin
    tube(ARMS, (sx * 17.2, 23.6, -52), (sx * 17.2, 35.6, -37.5), 2.8, 2.8)                 # lift cylinder body
    tube(ARMS, (sx * 17.2, 30.6, -44.6), (sx * 17.2, 36.6, -37), 1.6, 1.6)                 # rod
    prism(ARMS, 'x', sx * 17.2, 23.6, -52.4, 1.6, 3.2, 8)
    prism(ARMS, 'x', sx * 17.2, 36.2, -37.2, 1.6, 3.2, 8)
    box(ARMS, *sorted((sx * 16.4, sx * 18.4)), 21.4, 27.4, -53.6, -49.6)
    box(ARMS, *sorted((sx * 16.4, sx * 18.4)), 33.6, 38, -40, -35)
    box(ARMS, *sorted((sx * 16, sx * 18.4)), 41, 49.6, -33.4, -28.6)                        # hook towers
    box(ARMS, *sorted((sx * 16.4, sx * 19.2)), 46.6, 50.8, -34, -27.6)
    tube(ARMS, (sx * 17.4, 50.6, -27.6), (sx * 17.4, 47.6, -25.6), 1.6, 2.0)               # hook tips
    box(ARMS, *sorted((sx * 15.4, sx * 18.4)), 26.4, 41, -12.4, -9.6)                       # front uprights
    box(ARMS, *sorted((sx * 16.6, sx * 18.6)), 21.4, 32.4, -12.8, -9.4)
    cbox(ARMS, sx * 17.4, 41.2, -15, 2.6, 3.4, 3.4, (6, 0, 0))                             # elbow
box(ARMS, -19.4, 19.4, 46.2, 48.8, -32.4, -29.8)                                           # crossbar over the container
box(ARMS, -19.4, 19.4, 41.2, 42.6, -13.6, -10.4)                                           # front tie bar
for z in (-60, -50, -40):                                                                  # arm cross ties
    box(ARMS, -16.4, 16.4, 27.2, 28.4, z - 0.6, z + 0.6)
# rear stabilisers: legs, feet, cylinders
for sx in (1, -1):
    box(H, *sorted((sx * 15.2, sx * 18.6)), 5.4, 24, -70.4, -65.8)
    box(H, *sorted((sx * 14.2, sx * 19.8)), 3.6, 5.6, -72, -64.4)
    box(H, *sorted((sx * 15.8, sx * 17.8)), 12.4, 18, -72.2, -70.4)
    tube(H, (sx * 17.4, 11, -72.4), (sx * 17.4, 22, -66.4), 1.6, 1.6)
    box(H, *sorted((sx * 15.4, sx * 18.4)), 5.6, 7, -73, -71.4)
box(H, -17.8, 17.8, 12.8, 22.4, -75.2, -71.6)                                              # rear bumper and lights
box(H, -16, 16, 10.4, 13.2, -73.4, -71.6)
for sx in (1, -1):
    box(H, *sorted((sx * 11.8, sx * 15.6)), 14.4, 18.6, -75.6, -75.2)
    box(H, *sorted((sx * 7.4, sx * 10)), 14.4, 18.6, -75.6, -75.2)
    box(H, *sorted((sx * 15, sx * 16.8)), 19.4, 20.8, -76.2, -75.6)
    box(H, *sorted((sx * 12.4, sx * 14.4)), 19.4, 20.8, -76.2, -75.6)
box(H, -3.4, 3.4, 14.8, 19.4, -75.6, -75.2)
box(H, -14, 14, 22.4, 24, -73.8, -70.5)
box(H, -2, 2, 11.4, 15, -78.2, -75.6)
prism(H, 'z', 0, 13, -79.4, 1.8, 2.4, 8)
box(H, -5.4, 5.4, 17.6, 19.2, -76.6, -75.4)
# rear wheel arches and mud guards over the tandem
for sx in (1, -1):
    for zc, r in ((-20.8, 9.2), (-41.3, 8.8)):
        arch(H, zc, r, r + 3.4, min(sx * 14.6, sx * 18.4), max(sx * 14.6, sx * 18.4), 8, 172, 14, 1.4)
        arch(H, zc, r, r + 4.1, min(sx * 17.8, sx * 19.2), max(sx * 17.8, sx * 19.2), 12, 168, 14, 1.2)
    box(H, *sorted((sx * 14.6, sx * 19.2)), 18.2, 19.6, -51, -9)
    box(H, *sorted((sx * 15.2, sx * 19.6)), 6.4, 14.6, -50.6, -49.4)                       # mud flaps
    box(H, *sorted((sx * 15.2, sx * 19.6)), 5.4, 14.6, -9.4, -8.2)
    panel(H, (sx * 17.6, 19.2, -52.4), unit((0, .5, -.86)), 4.8, 2.6, 1.2)

# ======================================================================== bones and box UV layout
bones = [dict(name='root', pivot=[0, 0, 0], rotation=[0, 180, 0]),
         dict(name='base', parent='root', pivot=[0, 0, 0]),
         dict(name='hull', parent='base', pivot=[0, 0, 0]),
         dict(name='launcher', parent='base', pivot=[0, BY, HZ]),
         dict(name='hooklift', parent='base', pivot=[0, BY, HZ])]
bones += [dict(name=n, parent='base', pivot=p) for n, p in WHEEL_CENTRES.items()]


def rect(c):
    w, h, d = (math.ceil(c['x1'] - c['x0']), math.ceil(c['y1'] - c['y0']), math.ceil(c['z1'] - c['z0']))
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


W = 256
while True:
    place, need = pack(W)
    if need <= W * 2:
        break
    W *= 2
TH = 1 << (need - 1).bit_length()
r = lambda v: round(float(v), 4)
for i, c in enumerate(cubes):
    out = dict(origin=[r(c['x0']), r(c['y0']), r(c['z0'])],
               size=[r(c['x1'] - c['x0']), r(c['y1'] - c['y0']), r(c['z1'] - c['z0'])])
    if c['rot']:
        out.update(pivot=[r(v) for v in c['pivot']], rotation=[r(v) for v in c['rot']])
    out['uv'] = list(place[i])
    next(b for b in bones if b['name'] == c['bone']).setdefault('cubes', []).append(out)

geo = {'format_version': '1.12.0', 'minecraft:geometry': [dict(
    description=dict(identifier='geometry.vl_mica', texture_width=W, texture_height=TH, visible_bounds_width=24,
                     visible_bounds_height=25, visible_bounds_offset=[0, 1.5, 0]), bones=bones)]}
json.dump(geo, open(RES + 'models/bedrock/vehicle/vl_mica.geo.json', 'w'), indent=1)
Image.new('RGBA', (W, TH), (150, 150, 150, 255)).save(RES + 'textures/bedrock/vehicle/vl_mica.png')
rot = sum(1 for c in cubes if c['rot'])
print(len(cubes), 'cubes,', rot, 'rotated,', len(bones), 'bones, texture', W, 'x', TH)

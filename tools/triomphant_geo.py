"""Builds the low-poly Triomphant SSBN (geo.json + a plain dark texture to paint over) from the Sketchfab-style OBJ in
Downloads. Run from the project root:
    python tools/triomphant_geo.py [path/to/triomphant.obj]   (only used to draw the comparison preview, if matplotlib is there)

1 OBJ unit = 138 m / 3.875 (real length of the boat), 1 block = 16 px, keel at y = 0, bow on +Z, root turned 180 deg
(same conventions as vl_mica_geo.py). Measured from the OBJ: hull 10-sided frustum rings (bow dome, 3 m-ish stern cone),
missile deck hump, sail with 2 planes and 5 masts, dorsal/ventral fins, horizontal stern planes with end plates, pump-jet
duct + rotor. The hull is hollow plates (nothing is seen from inside).

Cube rotations: Blockbench turns a cube by Rz(-rz) . Ry(ry) . Rx(-rx); frame_to_rot() inverts that for any local frame.
Big cubes get a box UV scaled down by Q texels (per-face uv), so the texture stays small: 1 texel = Q model px."""
import json, math, sys
import numpy as np
from PIL import Image

RES = 'src/main/resources/assets/ultimaratio/'
S = 16 * 138 / 3.875            # px per OBJ unit
KEEL, ZC = -0.178, 3.875 / 2    # OBJ y of the keel, OBJ z of the middle of the boat
Q = 8
cubes = []


def P(x, y, z):
    """OBJ point -> model px (bow = +Z)."""
    return np.array([x * S, (y - KEEL) * S, (z + ZC) * S])


def frame_to_rot(ex, ey, ez):
    """Blockbench [rx, ry, rz] whose matrix Rz(-rz).Ry(ry).Rx(-rx) has the given local axes as columns."""
    M = np.array([ex, ey, ez]).T
    b = -math.asin(max(-1, min(1, M[2][0])))
    if abs(M[2][0]) < 0.99999:
        c, a = math.atan2(M[2][1], M[2][2]), math.atan2(M[1][0], M[0][0])
    else:
        c, a = math.atan2(-M[1][2], M[1][1]), 0.0
    rot = [-math.degrees(c), math.degrees(b), -math.degrees(a)]
    ca, sa, cb, sb, cc, sc = math.cos(a), math.sin(a), math.cos(b), math.sin(b), math.cos(c), math.sin(c)
    Rz = np.array([[ca, -sa, 0], [sa, ca, 0], [0, 0, 1]])
    Ry = np.array([[cb, 0, sb], [0, 1, 0], [-sb, 0, cb]])
    Rx = np.array([[1, 0, 0], [0, cc, -sc], [0, sc, cc]])
    assert np.allclose(Rz @ Ry @ Rx, M, atol=1e-6), 'euler mismatch'
    return [round(v, 3) for v in rot]


def cube(bone, centre, size, frame=None):
    """Cube of `size` (px, min 1) around `centre` (px), turned to `frame` = (ex, ey, ez) or axis aligned."""
    size = [max(1.0, float(s)) for s in size]
    c = dict(bone=bone, centre=np.array(centre, float), size=size, frame=frame,
             rot=frame_to_rot(*frame) if frame else None)
    cubes.append(c)


def abox(bone, x0, x1, y0, y1, z0, z1):
    """Axis-aligned box from OBJ coordinates."""
    a, b = P(min(x0, x1), min(y0, y1), min(z0, z1)), P(max(x0, x1), max(y0, y1), max(z0, z1))
    cube(bone, (a + b) / 2, b - a)


def frustum(bone, z0, z1, r0, r1, n=10, t=3.0, yc=0.0):
    """Hollow n-sided ring of plates between OBJ z0 (bow side) and z1, radii r0 -> r1 (OBJ units, apothem = .975 r)."""
    Z0, Z1, R0, R1 = (z0 + ZC) * S, (z1 + ZC) * S, r0 * S * .975, r1 * S * .975
    dz, dr = Z1 - Z0, R1 - R0
    ya = (yc - KEEL) * S
    for j in range(n):
        ph = math.pi / 2 + 2 * math.pi * j / n
        cp, sp = math.cos(ph), math.sin(ph)
        ex = np.array([-sp, cp, 0.0])
        g = np.array([cp * dr, sp * dr, dz])
        ey = g / np.linalg.norm(g) * (1 if dz > 0 else -1)
        ez = np.cross(ex, ey)
        assert ez @ np.array([cp, sp, 0]) > 0
        rm = (R0 + R1) / 2
        surf = np.array([rm * cp, ya + rm * sp, (Z0 + Z1) / 2])
        cube(bone, surf - ez * t / 2, (2 * rm * math.tan(math.pi / n) + 1.5, math.hypot(dz, dr) + 1, t), (ex, ey, ez))


def disc(bone, z, r, yc=0.0, n=8, t=2.0):
    """Flat n-sided cap from n/2 crossing slabs, thickness t px, centred on the hull axis at OBJ z."""
    a = r * S * .975
    for k in range(n // 2):
        th = 2 * math.pi * k / n
        ex = np.array([math.cos(th), math.sin(th), 0.0])
        ey = np.array([-math.sin(th), math.cos(th), 0.0])
        cube(bone, P(0, yc, z), (2 * a, 2 * a * math.tan(math.pi / n), t), (ex, ey, np.array([0, 0, 1.0])))


H, PR = 'hull', 'propeller'
# ======================================================================== hull: (OBJ z, radius) from the OBJ slices
PROFILE = [(0, .04), (-.05, .082), (-.10, .101), (-.20, .131), (-.30, .145), (-.40, .158), (-.57, .172), (-.86, .177),
           (-2.29, .177), (-2.86, .169), (-3.15, .153), (-3.43, .110), (-3.72, .095), (-3.875, .072)]
for (za, ra), (zb, rb) in zip(PROFILE, PROFILE[1:]):
    frustum(H, za, zb, ra, rb)
disc(H, 0, .04)                                  # bow tip
disc(H, -3.72, .095)                             # closes the hull in front of the pump-jet
abox(H, -.09, .09, .16, .204, -.70, -3.05)       # missile deck hump
# ======================================================================== sail, planes, masts
abox(H, -.026, .026, .17, .39, -1.30, -.94)      # sail
abox(H, .02, .15, .328, .338, -1.077, -1.007)    # sail planes
abox(H, -.15, -.02, .328, .338, -1.077, -1.007)
for x0, x1, y1, z0, z1 in ((.0038, .0192, .54, -1.113, -1.098), (-.0077, .0077, .53, -1.1465, -1.131),
                           (-.0083, .0083, .53, -1.1804, -1.164), (-.0115, .0115, .505, -1.2288, -1.2062),
                           (-.0053, .0053, .471, -1.0787, -1.0682)):
    abox(H, x0, x1, .38, y1, z0, z1)
abox(H, .009, .013, .54, .627, -1.108, -1.103)   # thin mast tip
# ======================================================================== stern: fins, planes, end plates
abox(H, -.01, .01, .09, .223, -3.62, -3.50)
abox(H, -.01, .01, -.176, -.09, -3.62, -3.50)
abox(H, .03, .26, -.007, .003, -3.59, -3.47)     # horizontal stern planes
abox(H, -.26, -.03, -.007, .003, -3.59, -3.47)
abox(H, .245, .259, -.103, .102, -3.597, -3.495)  # end plates
abox(H, -.259, -.245, -.103, .102, -3.597, -3.495)
# ======================================================================== pump-jet: rotor (bone 'propeller') turns about Z
abox(PR, -.018, .018, -.018, .018, -3.866, -3.756)  # hub / shaft
for k in range(4):
    th = math.pi * k / 4
    ex, ey = np.array([math.cos(th), math.sin(th), 0.0]), np.array([-math.sin(th), math.cos(th), 0.0])
    cube(PR, P(0, 0, -3.84), (.12 * S, 3, .017 * S), (ex, ey, np.array([0, 0, 1.0])))

# ======================================================================== bones and UV layout
bones = [dict(name='root', pivot=[0, 0, 0], rotation=[0, 180, 0]),
         dict(name='base', parent='root', pivot=[0, 0, 0]),
         dict(name=H, parent='base', pivot=[0, 0, 0]),
         dict(name=PR, parent='base', pivot=[round(float(v), 3) for v in P(0, 0, -3.84)])]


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

geo = {'format_version': '1.12.0', 'minecraft:geometry': [dict(
    description=dict(identifier='geometry.triomphant', texture_width=W, texture_height=TH, visible_bounds_width=160,
                     visible_bounds_height=30, visible_bounds_offset=[0, 6, 0]), bones=bones)]}
json.dump(geo, open(RES + 'models/bedrock/vehicle/triomphant.geo.json', 'w'), indent=1)
Image.new('RGBA', (W, TH), (58, 62, 68, 255)).save(RES + 'textures/bedrock/vehicle/triomphant.png')
print(len(cubes), 'cubes,', sum(1 for c in cubes if c['rot']), 'rotated, texture', W, 'x', TH)

# ======================================================================== optional preview: cube corners (blue) over the OBJ points (orange)
if len(sys.argv) > 2:
    from PIL import ImageDraw
    pts = np.array([P(*[float(a) for a in l.split()[1:4]]) for l in open(sys.argv[1]) if l.startswith('v ')][::5])
    corners = []
    for c in cubes:
        ex, ey, ez = c['frame'] if c['frame'] else (np.array([1., 0, 0]), np.array([0, 1., 0]), np.array([0, 0, 1.]))
        corners += [c['centre'] + sx * ex * c['size'][0] / 2 + sy * ey * c['size'][1] / 2 + sz * ez * c['size'][2] / 2
                    for sx in (-1, 1) for sy in (-1, 1) for sz in (-1, 1)]
    corners = np.array(corners)
    im = Image.new('RGB', (1800, 1000), 'white')
    d = ImageDraw.Draw(im)
    for (i, j), (ox, oy) in (((2, 1), (900, 350)), ((2, 0), (900, 750))):
        for arr, col in ((pts, (255, 150, 0)), (corners, (0, 0, 255))):
            for q in arr:
                x, y = ox + q[i] * .8, oy - (q[j] - (0 if j == 1 else 0)) * .8
                d.point((x, y), fill=col) if arr is pts else d.ellipse((x - 1, y - 1, x + 1, y + 1), fill=col)
    im.save(sys.argv[2])

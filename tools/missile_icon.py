"""Draws a weapon-HUD icon (300x64, white on transparent, like SBW's) from a missile geo's side view.
Usage, from the project root: python tools/missile_icon.py <geo name> <label> [icon name]
e.g. python tools/missile_icon.py m51_missile M51 m51
The silhouette is rasterised at 8x from the geo (poly_mesh faces + cubes, forward = -Z on the left) and scaled down with
antialiasing, so the real outline survives a 35 px height. Nose-left, spans x 42..187 and y 10..45 like aster_30.png;
the label goes under it in Minecraft's ascii.png font at 2x (tools/_font/ascii.png, extracted from the client jar on first run)."""
import json, os, sys, zipfile
from PIL import Image, ImageDraw

RES = 'src/main/resources/assets/ultimaratio/'
FONT = 'tools/_font/ascii.png'
SS, W, H = 8, 300, 64
X0, X1, Y0, Y1 = 42, 187, 10, 45  # missile box on the icon
SKIP_CUBES = {'m51_missile'}       # leftover 2 px cubes ahead of the dome: they would draw a spike the model hides

# Wings drawn the way SBW draws the 3M-14's: a bar crossing the body. The geo's wings are flat plates seen edge-on from the
# side, so they are added by hand as (z, y) polygons, at the wing root of the model (leading edge z -41.4), tapered, no wide span.
EXTRA = {}

def rot(p, pivot, r):
    """Bedrock rotation in degrees about a pivot; Blockbench stores X and Y with the opposite sign of the maths one."""
    import math
    x, y, z = (p[i] - pivot[i] for i in range(3))
    ax, ay, az = (math.radians(v) for v in (-r[0], -r[1], r[2]))
    y, z = y * math.cos(ax) - z * math.sin(ax), y * math.sin(ax) + z * math.cos(ax)
    x, z = x * math.cos(ay) + z * math.sin(ay), -x * math.sin(ay) + z * math.cos(ay)
    x, y = x * math.cos(az) - y * math.sin(az), x * math.sin(az) + y * math.cos(az)
    return (x + pivot[0], y + pivot[1], z + pivot[2])

def hull(pts):
    pts = sorted(set(pts)); cross = lambda o, a, b: (a[0]-o[0])*(b[1]-o[1]) - (a[1]-o[1])*(b[0]-o[0])
    lo, up = [], []
    for p in pts:
        while len(lo) > 1 and cross(lo[-2], lo[-1], p) <= 0: lo.pop()
        lo.append(p)
    for p in reversed(pts):
        while len(up) > 1 and cross(up[-2], up[-1], p) <= 0: up.pop()
        up.append(p)
    return lo[:-1] + up[:-1]

def silhouette(name):
    geo = json.load(open(f'{RES}models/bedrock/projectile/{name}.geo.json'))['minecraft:geometry'][0]
    bones = {b['name']: b for b in geo['bones']}
    def to_model(bone, p):  # bone chain: own rotation first, then each parent's
        while bone:
            if bone.get('rotation'):
                p = rot(p, bone.get('pivot', [0, 0, 0]), bone['rotation'])
            bone = bones.get(bone.get('parent'))
        return p
    shapes = []  # polygons in (z, y)
    for bone in geo['bones']:
        if bone['name'] == 'flare':
            continue
        mesh = bone.get('poly_mesh')
        if mesh:
            for poly in mesh['polys']:
                pts = [to_model(bone, mesh['positions'][v[0]]) for v in poly]
                shapes.append([(p[2], p[1]) for p in pts])
        if name in SKIP_CUBES:
            continue
        for c in bone.get('cubes', []):
            (ox, oy, oz), (sx, sy, sz) = c['origin'], c['size']
            pts = [(ox + dx * sx, oy + dy * sy, oz + dz * sz) for dx in (0, 1) for dy in (0, 1) for dz in (0, 1)]
            if c.get('rotation'):
                pts = [rot(p, c.get('pivot', [0, 0, 0]), c['rotation']) for p in pts]
            pts = [to_model(bone, p) for p in pts]
            shapes.append(hull([(round(p[2], 4), round(p[1], 4)) for p in pts]))
    return shapes + EXTRA.get(name, [])

def build(name, label, out):
    shapes = silhouette(name)
    def bounds():
        zs = [p[0] for s in shapes for p in s]; ys = [p[1] for s in shapes for p in s]
        return min(zs), max(zs), min(ys), max(ys)
    z0, z1, y0, y1 = bounds()
    k = min((X1 - X0) / (z1 - z0), (Y1 - Y0) / (y1 - y0))
    # edge-on plates (fins seen flat, under 1 px thick) would draw a hairline sticking out of the tail
    shapes = [s for s in shapes if (max(p[1] for p in s) - min(p[1] for p in s)) * k >= 1]
    z0, z1, y0, y1 = bounds()
    k = min((X1 - X0) / (z1 - z0), (Y1 - Y0) / (y1 - y0))
    w, h = (z1 - z0) * k, (y1 - y0) * k
    left, top = X0 + ((X1 - X0) - w) / 2 if False else X0, Y0 + ((Y1 - Y0) - h) / 2
    big = Image.new('L', (W * SS, H * SS), 0); d = ImageDraw.Draw(big)
    for s in shapes:
        d.polygon([((left + (z - z0) * k) * SS, (top + (y1 - y) * k) * SS) for z, y in s], fill=255)
    alpha = big.resize((W, H), Image.LANCZOS)
    # label: ascii.png is 16x16 glyphs of 8x8; width of each glyph = its widest used column
    if not os.path.exists(FONT):  # Mojang's file: taken from the Forge client jar, not committed
        jar = os.path.expanduser('~/.gradle/caches/forge_gradle/minecraft_repo/versions/1.20.1/client-extra.jar')
        os.makedirs(os.path.dirname(FONT), exist_ok=True)
        open(FONT, 'wb').write(zipfile.ZipFile(jar).read('assets/minecraft/textures/font/ascii.png'))
    sheet = Image.open(FONT).convert('RGBA'); gw = sheet.width // 16
    glyphs = []
    for ch in label:
        i = ord(ch); g = sheet.crop(((i % 16) * gw, (i // 16) * gw, (i % 16 + 1) * gw, (i // 16 + 1) * gw)).getchannel('A')
        cols = [x for x in range(gw) if any(g.getpixel((x, y)) for y in range(gw))]
        glyphs.append(g.crop((0, 0, (max(cols) + 1) if cols else gw // 2, gw)))
    sc = 2
    tw = sum(g.width + 1 for g in glyphs) * sc - sc
    text = Image.new('L', (tw, gw * sc), 0); x = 0
    for g in glyphs:
        text.paste(g.resize((g.width * sc, gw * sc), Image.NEAREST), (x, 0)); x += (g.width + 1) * sc
    alpha.paste(255, (int(round(left + w)) - tw, 47), text.point(lambda v: 255 if v else 0))
    icon = Image.new('RGBA', (W, H), (255, 255, 255, 0)); icon.putalpha(alpha)
    icon.save(f'{RES}textures/overlay/vehicle/weapon/icons/{out}.png')
    print(out, 'missile', round(w), 'x', round(h), 'px')

if __name__ == '__main__':
    build(sys.argv[1], sys.argv[2], sys.argv[3] if len(sys.argv) > 3 else sys.argv[1])

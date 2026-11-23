// Falcon 10X low poly, all meshes, symmetric, no landing gear. Dimensions measured on the Meshy scan
// (scan 0.91 long -> 33.4 m, factor 36.7). 1 m = 16 px, nose toward -Z, y=0 at belly bottom.
(() => {
const S = 16;
const P = (x, y, s) => [x * S, y * S, (s - 16.7) * S];
const SW = i => [(i % 4) * 8, Math.floor(i / 4) * 8];
const COL = ['#cfd3d8', '#1c2733', '#8a8f96', '#2a2c30', '#e3e6ea'];

Undo.initEdit({ outliner: true, elements: [] });
Project.texture_width = 32; Project.texture_height = 32;
const grp = n => new Group({ name: n, origin: [0, 0, 0] }).init();
const G = { fus: grp('fuselage'), wing: grp('wing'), tail: grp('empennage'), eng: grp('engines'), win: grp('windows') };

function pchip(xs, ys) {
  const n = xs.length, h = [], d = [], m = new Array(n).fill(0);
  for (let i = 0; i < n - 1; i++) { h[i] = xs[i + 1] - xs[i]; d[i] = (ys[i + 1] - ys[i]) / h[i]; }
  for (let i = 1; i < n - 1; i++) if (d[i - 1] * d[i] > 0) {
    const w1 = 2 * h[i] + h[i - 1], w2 = h[i] + 2 * h[i - 1];
    m[i] = (w1 + w2) / (w1 / d[i - 1] + w2 / d[i]);
  }
  m[0] = d[0]; m[n - 1] = d[n - 2];
  return x => {
    let i = 0; while (i < n - 2 && x > xs[i + 1]) i++;
    const t = (x - xs[i]) / h[i], t2 = t * t, t3 = t2 * t;
    return (2 * t3 - 3 * t2 + 1) * ys[i] + (t3 - 2 * t2 + t) * h[i] * m[i] + (-2 * t3 + 3 * t2) * ys[i + 1] + (t3 - t2) * h[i] * m[i + 1];
  };
}

function loft(rings, capEnd) {
  const verts = [], idx = [], faces = [], meta = [];
  rings.forEach(r => idx.push(r.map(p => { verts.push(P(p[0], p[1], p[2])); return verts.length - 1; })));
  for (let r = 0; r < rings.length - 1; r++) {
    const A = idx[r], B = idx[r + 1], n = Math.max(A.length, B.length);
    for (let i = 0; i < n; i++) {
      const j = (i + 1) % n;
      if (A.length == 1) faces.push([A[0], B[j], B[i]]);
      else if (B.length == 1) faces.push([A[i], A[j], B[0]]);
      else faces.push([A[i], A[j], B[j], B[i]]);
      meta.push([r, i]);
    }
  }
  const cap = (ring, first) => {
    if (ring.length < 2) return;
    const c = [0, 0, 0]; ring.forEach(i => { for (let k = 0; k < 3; k++) c[k] += verts[i][k] / ring.length; });
    verts.push(c); const ci = verts.length - 1;
    for (let i = 0; i < ring.length; i++) { const j = (i + 1) % ring.length; faces.push(first ? [ring[j], ring[i], ci] : [ring[i], ring[j], ci]); meta.push([first ? -1 : rings.length - 1, i]); }
  };
  cap(idx[0], true);
  if (capEnd !== false) cap(idx[idx.length - 1], false);
  return { verts, faces, meta };
}
function orient(g, outFn, probe) {
  let sum = 0;
  g.faces.forEach(f => {
    const a = g.verts[f[0]], b = g.verts[f[1]], c = g.verts[f[2]];
    const u = [b[0] - a[0], b[1] - a[1], b[2] - a[2]], v = [c[0] - a[0], c[1] - a[1], c[2] - a[2]];
    const n = [u[1] * v[2] - u[2] * v[1], u[2] * v[0] - u[0] * v[2], u[0] * v[1] - u[1] * v[0]];
    const ctr = [0, 0, 0]; f.forEach(i => { for (let k = 0; k < 3; k++) ctr[k] += g.verts[i][k] / f.length; });
    if (probe && !probe(ctr)) return;
    const o = outFn(ctr); sum += Math.sign(n[0] * o[0] + n[1] * o[1] + n[2] * o[2]);
  });
  if (sum < 0) g.faces = g.faces.map(f => f.slice().reverse());
  return g;
}
function mk(name, g, swFn, parent) {
  const m = new Mesh({ name, vertices: {} });
  const ids = g.verts.map(v => m.addVertices(v)[0]);
  g.faces.forEach((f, fi) => {
    const [u0, v0] = SW(typeof swFn == 'function' ? swFn(g.meta[fi]) : swFn), vs = f.map(i => ids[i]), uv = {};
    vs.forEach(id => uv[id] = [u0 + 4, v0 + 4]);
    m.addFaces(new MeshFace(m, { vertices: vs, uv }));
  });
  m.addTo(parent).init();
  return m;
}
const byCentroid = g => {
  const c = [0, 0, 0]; g.verts.forEach(v => { for (let k = 0; k < 3; k++) c[k] += v[k] / g.verts.length; });
  return q => [q[0] - c[0], q[1] - c[1], q[2] - c[2]];
};
const lofted = (name, rings, sw, parent, capEnd) => { const g = loft(rings, capEnd); return mk(name, orient(g, byCentroid(g)), sw, parent); };
const box = (name, c, sz, sw, parent) => {
  const [x, y, s] = c, [dx, dy, ds] = sz.map(v => v / 2);
  const ring = (yy) => [[x - dx, yy, s - ds], [x + dx, yy, s - ds], [x + dx, yy, s + ds], [x - dx, yy, s + ds]];
  return lofted(name, [ring(y - dy), ring(y + dy)], sw, parent);
};

const FOIL = [0, .05, .2, .45, .7, .9, 1.0];
function foilPts(tc, up, lo) {
  const yt = x => 5 * tc * (0.2969 * Math.sqrt(x) - 0.126 * x - 0.3516 * x * x + 0.2843 * x ** 3 - 0.1015 * x ** 4);
  const ring = FOIL.map(f => [f, yt(f) * up]);
  for (let i = FOIL.length - 1; i >= 1; i--) ring.push([FOIL[i], -yt(FOIL[i]) * lo]);
  return ring;
}

// fuselage
const FS = [0, .05, .25, .7, 1.25, 2.7, 4.2, 6, 21.8, 24, 26, 28, 29.5, 30.6];
const fw = pchip(FS, [0, .25, .62, .95, 1.2, 1.47, 1.54, 1.58, 1.58, 1.42, 1.15, .85, .55, .25]);
const ft = pchip(FS, [1.70, 1.98, 2.35, 2.85, 3.2, 3.74, 4.0, 4.0, 4.0, 4.0, 3.95, 3.85, 3.7, 3.55]);
const fb = pchip(FS, [1.70, 1.45, 1.06, .88, .77, .77, .73, .73, .73, 1.15, 1.5, 1.9, 2.5, 3.0]);
const NS = 14, EXP = 2 / 2.2;
const pw = (v, e) => Math.sign(v) * Math.pow(Math.abs(v), e);
const fusRing = s => {
  if (s == 0) return [[0, 1.70, 0]];
  const w = fw(s), top = ft(s), bot = fb(s), cy = (top + bot) / 2, h = (top - bot) / 2;
  return Array.from({ length: NS }, (_, k) => { const a = 2 * Math.PI * (k + .5) / NS; return [w * pw(Math.cos(a), EXP), cy + h * pw(Math.sin(a), EXP), s]; });
};
const RS = [0, .25, .7, 1.25, 2.0, 2.7, 3.4, 4.2, 5.0, 6, 9, 14, 18, 21.8, 24, 26, 28, 29.5, 30.6];
const fusSw = ([r, i]) => {
  if (r < 0) return 2;
  if (r < 3) return 2;
  if ((r == 5 || r == 6) && i >= 2 && i <= 4) return 1;
  if (r == 7 && (i == 13 || i == 6)) return 1;
  return 0;
};
{
  const g = loft(RS.map(fusRing), true);
  mk('fuselage', orient(g, byCentroid(g)), fusSw, G.fus);
}

// belly fairing under the wing root
{
  const BS = [9.3, 11, 14, 18, 20.4, 21.8], BD = [0.05, .35, .73, .73, .4, 0.05];
  const rings = BS.map((s, i) => { const b = .73 - BD[i], cy = .9, ry = cy - b, w = .25 + BD[i] * 1.5; return Array.from({ length: 10 }, (_, k) => { const a = 2 * Math.PI * (k + .5) / 10; return [w * Math.cos(a), cy + ry * Math.sin(a), s]; }); });
  lofted('belly_fairing', rings, 0, G.fus);
}

// cabin windows
for (let k = 0; k < 12; k++) [1, -1].forEach(sg => box('window_' + (sg > 0 ? 'r' : 'l') + k, [sg * 1.555, 2.42, 8.2 + k], [0.05, 0.6, 0.5], 1, G.win));

// wing (one symmetric loft), tip winglets
const wingRing = z => {
  const az = Math.abs(z), ze = Math.max(az, 1.6);
  const le = 13.3 + (ze - 1.6) * .66, te = 19.3 + (ze - 1.6) * .376, c = te - le;
  const yc = ze < 3.7 ? 1.1 : 1.1 + (ze - 3.7) * .051, tc = .115 - (ze - 1.6) * .0016;
  return foilPts(tc, 1.1, .9).map(([f, t]) => [z, yc + t * c, le + f * c]);
};
lofted('wing', [-17.2, -12, -7, -3.7, -1.6, 1.6, 3.7, 7, 12, 17.2].map(wingRing), 0, G.wing);
[1, -1].forEach(sg => {
  const ring = u => { const le = 23.6 + u * .9, c = 1.6 - u * .8, tc = .075; return foilPts(tc, 1, 1).map(([f, t]) => [sg * (17.1 + u * .35) + t * c, 1.62 + u * 1.1, le + f * c]); };
  lofted('winglet_' + (sg > 0 ? 'r' : 'l'), [0, .5, 1].map(ring), 0, G.wing);
});

// fin and T tailplane
const finRing = y => {
  const le = 25 + (y - 4.18) * 1.24, te = 29.9 + (y - 4.18) * .29, c = te - le, tc = .11 - (y - 4.18) * .006;
  return foilPts(tc, 1, 1).map(([f, t]) => [t * c, y, le + f * c]);
};
lofted('fin', [3.4, 4.2, 5.6, 6.8, 7.67].map(finRing), 0, G.tail);
const hsRing = z => {
  const az = Math.abs(z), le = 30.3 + (az - 2.2) * .606, te = 32.3 + (az - 2.2) * .36, c = te - le, tc = .10 - az * .0034;
  return foilPts(tc, 1, 1).map(([f, t]) => [z, 6.75 + t * c, le + f * c]);
};
lofted('tailplane', [-5.9, -3.8, -1.8, 0, 1.8, 3.8, 5.9].map(hsRing), 0, G.tail);

// engines
const PROF = [[.7, .66], [.02, .80], [-.04, .84], [.55, .91], [1.5, .94], [2.8, .92], [4.0, .82], [5.0, .68], [5.45, .56], [6.0, .30], [6.4, .06]];
function nacelle(cx) {
  const cy = 2.95, s0 = 22.0, NN = 12, n = cx > 0 ? 'r' : 'l';
  const rings = PROF.map(([d, r]) => Array.from({ length: NN }, (_, k) => { const a = 2 * Math.PI * (k + .5) / NN; return [cx + r * Math.cos(a), cy + r * Math.sin(a), s0 + d]; }));
  const g = loft(rings, false);
  const ax = cx * S, ay = cy * S;
  orient(g, q => [q[0] - ax, q[1] - ay, 0], q => Math.hypot(q[0] - ax, q[1] - ay) > 0.85 * S);
  mk('nacelle_' + n, g, 4, G.eng);
  const sp = [[[cx, cy, s0 + .25]], Array.from({ length: 10 }, (_, k) => { const a = 2 * Math.PI * k / 10; return [cx + .26 * Math.cos(a), cy + .26 * Math.sin(a), s0 + .7]; })];
  lofted('spinner_' + n, sp, 2, G.eng, false);
  box('pylon_' + n, [cx * .56, cy, 25.0], [0.8, 0.6, 3.0], 0, G.eng);
}
nacelle(2.5); nacelle(-2.5);

const cv = document.createElement('canvas'); cv.width = cv.height = 32;
const cx = cv.getContext('2d');
COL.forEach((c, i) => { const [u, v] = SW(i); cx.fillStyle = c; cx.fillRect(u, v, 8, 8); });
const tex = new Texture({ name: 'falcon_palette.png' }).fromDataURL(cv.toDataURL()).add(false);
Mesh.all.forEach(m => Object.values(m.faces).forEach(f => f.texture = tex.uuid));
Undo.finishEdit('Build Falcon 10X scan low poly', { outliner: true, elements: [...Mesh.all] });
Canvas.updateAll();
let faces = 0, verts = 0;
Mesh.all.forEach(m => { faces += Object.keys(m.faces).length; verts += Object.keys(m.vertices).length; });
return JSON.stringify({ meshes: Mesh.all.length, cubes: Cube.all.length, verts, faces });
})()

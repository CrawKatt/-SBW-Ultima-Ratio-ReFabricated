// Falcon 10X for Blockbench (Generic model), UR/Rafale-style bone tree, mostly cuboids + a few meshes.
// 1 m = 16 px, nose toward -Z. Run in Blockbench: eval(require('fs').readFileSync(path,'utf8'))
(() => {
const S = 16, V = a => new THREE.Vector3(a[0], a[1], a[2]);
const P = (x, y, s) => [x * S, y * S, (s - 16.7) * S];
const SW = i => [(i % 4) * 8, Math.floor(i / 4) * 8];
const COL = ['#f2f3f5', '#1c2733', '#8a8f96', '#17181a', '#c9ccd1', '#1d3557'];

Undo.initEdit({ outliner: true, elements: [] });
Cube.all.slice().forEach(c => c.remove());
Mesh.all.slice().forEach(m => m.remove());
Group.all.slice().forEach(g => g.remove());
Project.texture_width = 32; Project.texture_height = 32;

const grp = (n, parent, o) => { const g = new Group({ name: n, origin: o ? P(o[0], o[1], o[2]) : [0, 0, 0] }); if (parent) g.addTo(parent); return g.init(); };
const root = grp('root'), base = grp('base', root);
const hull = grp('hull', base), cockpit = grp('cockpit', base), windows = grp('windows', hull);
const wings = grp('wings', base), wingL = grp('wing_left', wings), wingR = grp('wing_right', wings);
const flapL = grp('move_flap_l', wingL, [5.5, 2.0, 17]), flapR = grp('move_flap_r', wingR, [-5.5, 2.0, 17]);
const ailL = grp('move_aileron_l', wingL, [13, 2.5, 21]), ailR = grp('move_aileron_r', wingR, [-13, 2.5, 21]);
const fin = grp('wing_vertical', base), rudder = grp('move_rudder', fin, [0, 6, 30.5]);
const stabs = grp('stabilizers', base), elevL = grp('move_elevator_l', stabs, [2.8, 8.1, 31.6]), elevR = grp('move_elevator_r', stabs, [-2.8, 8.1, 31.6]);
const reactors = grp('reactors', base);
const reL = grp('reactor_left', reactors, [-2.5, 3.5, 25]), reR = grp('reactor_right', reactors, [2.5, 3.5, 25]);
const fanL = grp('move_fan_l', reL, [-2.5, 3.5, 23]), fanR = grp('move_fan_r', reR, [2.5, 3.5, 23]);
const wheelies = grp('wheelies', base);
const tAV = grp('train_av', wheelies, [0, 1.4, 4.6]), wAV = grp('wheel_av', tAV, [0, 0.34, 4.6]);
const tAL = grp('train_arr_left', wheelies, [-2.4, 1.8, 16]), tAR = grp('train_arr_right', wheelies, [2.4, 1.8, 16]);
const wAL = grp('wheel_arr_left', tAL, [-2.4, 0.52, 16]), wAR = grp('wheel_arr_right', tAR, [2.4, 0.52, 16]);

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
const T = (xs, ys) => pchip(xs, ys);
const SS = [0, .03, .1, .2, .35, .55, .8, 1.2, 2.0, 2.5, 3.0, 3.5, 4.0, 4.5, 5.5, 7.0, 21, 24, 27, 30, 32, 32.4];
const fw = T(SS, [0, .18, .32, .43, .54, .60, .68, .90, 1.22, 1.33, 1.42, 1.48, 1.51, 1.54, 1.55, 1.55, 1.55, 1.30, .95, .55, .22, .16]);
const fh = T(SS, [0, .18, .32, .43, .54, .60, .68, .79, .945, 1.03, 1.21, 1.41, 1.495, 1.52, 1.52, 1.52, 1.52, 1.30, 1.00, .65, .30, .20]);
const fc = T(SS, [2.30, 2.30, 2.31, 2.32, 2.33, 2.34, 2.36, 2.39, 2.415, 2.47, 2.64, 2.84, 2.925, 2.95, 2.95, 2.95, 2.95, 3.10, 3.30, 3.55, 3.70, 3.72]);
const fn = T([0, 1.2, 3, 4.5, 6, 32.4], [2, 2.2, 2.6, 2.3, 2, 2]);
const NS = 16, OFF = 0.5;
const pw = (v, e) => Math.sign(v) * Math.pow(Math.abs(v), e);
const fusPt = (s, a) => { const e = 2 / fn(s); return [fw(s) * pw(Math.cos(a), e), fc(s) + fh(s) * pw(Math.sin(a), e), s]; };
const fusRing = s => Array.from({ length: NS }, (_, k) => fusPt(s, 2 * Math.PI * (k + OFF) / NS));

const cubes = [];
function cube(name, c, size, sw, parent, rot) {
  const f = [(c[0] - size[0] / 2) * S, (c[1] - size[1] / 2) * S, (c[2] - 16.7 - size[2] / 2) * S];
  const t = [(c[0] + size[0] / 2) * S, (c[1] + size[1] / 2) * S, (c[2] - 16.7 + size[2] / 2) * S];
  const cb = new Cube({ name, from: f, to: t, origin: P(c[0], c[1], c[2]), rotation: rot || [0, 0, 0], autouv: 0 }).addTo(parent).init();
  cb._sw = sw; cubes.push(cb); return cb;
}
function fcube(name, c, size, X, Y, Z, sw, parent) {
  const e = new THREE.Euler().setFromRotationMatrix(new THREE.Matrix4().makeBasis(X, Y, Z), 'ZYX');
  return cube(name, c, size, sw, parent, [e.x, e.y, e.z].map(v => v * 180 / Math.PI));
}

function skin(name, rings, parent, sw, th, outFn, probe) {
  const items = [];
  for (let i = 0; i < rings.length - 1; i++) {
    const A = rings[i], B = rings[i + 1], n = A.length;
    for (let k = 0; k < n; k++) {
      const k1 = (k + 1) % n, p00 = V(A[k]), p01 = V(A[k1]), p10 = V(B[k]), p11 = V(B[k1]);
      const Z = p10.clone().add(p11).sub(p00).sub(p01).multiplyScalar(.5), L = Z.length(); Z.normalize();
      const X0 = p01.clone().sub(p00).add(p11).sub(p10).multiplyScalar(.5);
      const W = (p01.distanceTo(p00) + p11.distanceTo(p10)) / 2;
      const X = X0.clone().sub(Z.clone().multiplyScalar(X0.dot(Z))).normalize();
      const ctr = p00.clone().add(p01).add(p10).add(p11).multiplyScalar(.25);
      items.push({ ctr, Z, X, Y: Z.clone().cross(X), L, W, i, k });
    }
  }
  let sum = 0;
  items.forEach(it => { if (!probe || probe(it.ctr)) sum += Math.sign(it.Y.dot(V(outFn(it.ctr)))); });
  const flip = sum < 0;
  items.forEach(it => {
    const X = flip ? it.X.clone().negate() : it.X, Y = flip ? it.Y.clone().negate() : it.Y;
    const c = it.ctr.clone().sub(Y.clone().multiplyScalar(th / 2));
    fcube(name + '_' + it.i + '_' + it.k, [c.x, c.y, c.z], [it.W, th, it.L * 1.01], X, Y, it.Z, typeof sw == 'function' ? sw(it) : sw, parent);
  });
}

function loft(rings, capStart, capEnd) {
  const verts = [], idx = [], faces = [];
  rings.forEach(r => idx.push(r.map(p => { verts.push(p); return verts.length - 1; })));
  for (let r = 0; r < rings.length - 1; r++) {
    const A = idx[r], B = idx[r + 1], n = Math.max(A.length, B.length);
    for (let i = 0; i < n; i++) {
      const j = (i + 1) % n;
      if (A.length == 1) faces.push([A[0], B[j], B[i]]);
      else if (B.length == 1) faces.push([A[i], A[j], B[0]]);
      else faces.push([A[i], A[j], B[j], B[i]]);
    }
  }
  const cap = (ring, first) => {
    if (ring.length < 2) return;
    const c = [0, 0, 0]; ring.forEach(i => { for (let k = 0; k < 3; k++) c[k] += verts[i][k] / ring.length; });
    verts.push(c); const ci = verts.length - 1;
    for (let i = 0; i < ring.length; i++) { const j = (i + 1) % ring.length; faces.push(first ? [ring[j], ring[i], ci] : [ring[i], ring[j], ci]); }
  };
  if (capStart) cap(idx[0], true);
  if (capEnd) cap(idx[idx.length - 1], false);
  return { verts, faces };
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
function mk(name, g, sw, parent) {
  const m = new Mesh({ name, vertices: {} });
  const ids = g.verts.map(v => m.addVertices(v)[0]);
  const [u0, v0] = SW(sw);
  g.faces.forEach(f => {
    const vs = f.map(i => ids[i]), uv = {};
    vs.forEach(id => uv[id] = [u0 + 4, v0 + 4]);
    m.addFaces(new MeshFace(m, { vertices: vs, uv }));
  });
  m.addTo(parent).init();
  return m;
}
const meshOf = (name, rings, sw, parent, capEnd) => {
  const g = loft(rings.map(r => r.map(p => P(p[0], p[1], p[2]))), false, !!capEnd);
  const c = [0, 0, 0]; g.verts.forEach(v => { for (let k = 0; k < 3; k++) c[k] += v[k] / g.verts.length; });
  return mk(name, orient(g, q => [q[0] - c[0], q[1] - c[1], q[2] - c[2]]), sw, parent);
};

// fuselage: grey radome mesh (tip), plate skin for the rest
const tip = [0, .03, .1, .2, .35, .55, .8].map(s => s == 0 ? [[0, fc(0), 0]] : fusRing(s));
meshOf('radome', tip, 2, hull);
const bodyS = [.8, 1.2, 2.0, 2.5, 3.0, 3.5, 4.0, 4.5, 5.5, 7, 21, 22.5, 24, 25.5, 27, 28.5, 30, 31.2, 32.4];
const cyOf = s => fc(s);
skin('hull', bodyS.map(fusRing), hull, it => (it.i >= 4 && it.i <= 5 && it.k >= 2 && it.k <= 5) || (it.i >= 5 && it.i <= 6 && (it.k == 0 || it.k == 7)) ? 1 : 0, 0.1, q => [q.x, q.y - 2.9, 0]);
meshOf('tail_cone', [fusRing(32.4), [[0, fc(32.4), 33.0]]], 3, hull);

// cabin windows on the flat side facet, cockpit glazing on the nose surface
for (let k = 0; k < 12; k++) [1, -1].forEach(sg => cube('window_' + (sg > 0 ? 'r' : 'l') + k, [sg * 1.535, 3.15, 8.2 + k], [0.05, 0.62, 0.5], 1, windows));
function onFuse(name, s, aDeg, wTan, th, lenS, sw, parent, lift) {
  const a = aDeg * Math.PI / 180, e = 0.01, p = fusPt(s, a);
  const da = fusPt(s, a + e).map((v, i) => (v - p[i]) / e), ds = fusPt(s + e, a).map((v, i) => (v - p[i]) / e);
  const n = V(da).cross(V(ds)).normalize();
  if (n.x * Math.cos(a) + n.y * Math.sin(a) < 0) n.negate();
  const ts = V(ds).normalize(), Z = ts.clone().sub(n.clone().multiplyScalar(ts.dot(n))).normalize(), X = n.clone().cross(Z).normalize();
  const c = [p[0] + n.x * lift, p[1] + n.y * lift, p[2] + n.z * lift];
  return fcube(name, c, [wTan, th, lenS], X, n, Z, sw, parent);
}
[1, -1].forEach(sg => {
  cube('seat_base_' + sg, [sg * 0.45, 1.85, 4.6], [0.5, 0.14, 0.5], 3, cockpit);
  cube('seat_back_' + sg, [sg * 0.45, 2.3, 4.9], [0.5, 0.8, 0.12], 3, cockpit);
});

// wings: spanwise slabs (LE strip, box, trailing edge), control surfaces in their own bones
const TANS = 0.5116, COSS = 1 / Math.sqrt(1 + TANS * TANS), DIH = 0.0437;
function slabs(prefix, ctr, u, Y0, sizeU, cperp, th, parents, cuts) {
  const Y = Y0.clone().sub(u.clone().multiplyScalar(Y0.dot(u))).normalize(), Z = u.clone().cross(Y);
  const aft = Z.z > 0 ? 1 : -1;
  cuts.forEach(([f0, f1, tk, which], idx) => {
    const off = Z.clone().multiplyScalar(aft * ((f0 + f1) / 2 - .5) * cperp);
    const c = ctr.clone().add(off);
    fcube(prefix + '_' + which, [c.x, c.y, c.z], [sizeU * 1.02, Math.max(th * tk, 0.06), (f1 - f0) * cperp * 1.03], u, Y, Z, 0, parents[which]);
  });
}
const XE = Array.from({ length: 21 }, (_, i) => 1.0 + i * 0.78);
[1, -1].forEach(sg => {
  const L = sg > 0;
  for (let j = 0; j < XE.length - 1; j++) {
    const x0 = XE[j], x1 = XE[j + 1], xm = (x0 + x1) / 2, d = Math.max(xm, 1.5) - 1.5;
    const sle = 13 + d * .649, c = 5.6 - d * .2748, y0 = 2.0 + d * DIH, tc = .12 - d * .0023;
    const u = V([sg, DIH, TANS]).normalize();
    const ctr = V([sg * xm, y0, sle + c / 2]);
    const te = (xm > 3 && xm < 9.6) ? (L ? flapR : flapL) : (xm > 10.2 && xm < 15.5) ? (L ? ailR : ailL) : (L ? wingR : wingL);
    slabs('wing_' + (L ? 'r' : 'l') + j, ctr, u, V([0, 1, 0]), (x1 - x0) * Math.sqrt(1 + DIH * DIH + TANS * TANS), c * COSS, tc * c * .85,
      { le: L ? wingR : wingL, box: L ? wingR : wingL, te },
      [[0, .14, .55, 'le'], [.14, .75, 1, 'box'], [.75, 1, .4, 'te']]);
  }
});
const YE = [3.4, 3.9, 4.4, 4.9, 5.4, 5.9, 6.4, 6.9, 7.4, 8.0];
for (let j = 0; j < YE.length - 1; j++) {
  const y0 = YE[j], y1 = YE[j + 1], ym = (y0 + y1) / 2, sle = 26.4 + (ym - 3.4) * .739, c = 5.0 - (ym - 3.4) * .652, tc = .12 - (ym - 3.4) * .0065;
  const u = V([0, 1, .413]).normalize();
  slabs('fin_' + j, V([0, ym, sle + c / 2]), u, V([1, 0, 0]), (y1 - y0) * Math.sqrt(1 + .413 * .413), c * .924, tc * c * .85,
    { le: fin, box: fin, te: ym > 3.9 ? rudder : fin }, [[0, .14, .55, 'le'], [.14, .7, 1, 'box'], [.7, 1, .4, 'te']]);
}
const HX = [0, .6, 1.2, 1.8, 2.4, 3.0, 3.6, 4.2, 4.8, 5.3, 5.7];
[1, -1].forEach(sg => {
  for (let j = 0; j < HX.length - 1; j++) {
    const x0 = HX[j], x1 = HX[j + 1], xm = (x0 + x1) / 2, sle = 29.6 + xm * .5317, c = 2.2 - xm * .2456, tc = .11 - xm * .0053;
    const u = V([sg, 0, .409]).normalize(), bone = sg > 0 ? elevR : elevL;
    slabs('stab_' + (sg > 0 ? 'r' : 'l') + j, V([sg * xm, 8.08, sle + c / 2]), u, V([0, 1, 0]), (x1 - x0) * Math.sqrt(1 + .409 * .409), c * .926, tc * c * .85,
      { le: stabs, box: stabs, te: bone }, [[0, .14, .55, 'le'], [.14, .7, 1, 'box'], [.7, 1, .4, 'te']]);
  }
});

// nacelles: plate drum + fan disc + spinner mesh
const PROF = [[.66, .66], [.02, .80], [-.04, .84], [.5, .91], [1.4, .94], [2.6, .92], [3.7, .82], [4.6, .68], [5.0, .56], [5.5, .30], [5.85, .06]];
function nacelle(cx, re, fan) {
  const cy = 3.5, s0 = 22.4, NN = 12, sn = cx > 0 ? 'r' : 'l';
  const rings = PROF.map(([d, r]) => Array.from({ length: NN }, (_, k) => { const a = 2 * Math.PI * (k + .5) / NN; return [cx + r * Math.cos(a), cy + r * Math.sin(a), s0 + d]; }));
  skin('nacelle_' + sn, rings, re, 4, 0.06, q => [q.x - cx, q.y - cy, 0], q => Math.hypot(q.x - cx, q.y - cy) > 0.85);
  [0, 45].forEach(rz => cube('fan_' + sn + rz, [cx, cy, s0 + .66 + rz / 4500], [1.28, 1.28, 0.04], 3, fan, [0, 0, rz]));
  meshOf('spinner_' + sn, [[[cx, cy, s0 + .22]], Array.from({ length: 10 }, (_, k) => { const a = 2 * Math.PI * k / 10; return [cx + .26 * Math.cos(a), cy + .26 * Math.sin(a), s0 + .66]; })], 2, fan);
}
nacelle(2.5, reR, fanR); nacelle(-2.5, reL, fanL);
[1, -1].forEach(sg => cube('pylon_' + (sg > 0 ? 'r' : 'l'), [sg * 1.4, 3.5, 24.65], [0.8, 0.6, 2.5], 0, sg > 0 ? reR : reL));

// landing gear: strut cubes, wheels = tyre octagon + hub octagon
function wheel(name, xc, y, s, r, wd, parent) {
  [0, 45].forEach(rx => cube(name + '_tyre' + rx, [xc, y, s], [wd, 2 * r * .924, 2 * r * .924], 3, parent, [rx, 0, 0]));
  [0, 45].forEach(rx => cube(name + '_hub' + rx, [xc, y, s], [wd + .02, 2 * r * .5, 2 * r * .5], 2, parent, [rx, 0, 0]));
}
cube('nose_strut', [0, 0.92, 4.6], [0.14, 1.1, 0.14], 2, tAV);
cube('nose_axle', [0, 0.34, 4.6], [0.7, 0.08, 0.08], 2, tAV);
wheel('nose_l', -0.2, 0.34, 4.6, 0.34, 0.2, wAV); wheel('nose_r', 0.2, 0.34, 4.6, 0.34, 0.2, wAV);
[1, -1].forEach(sg => {
  const tr = sg > 0 ? tAR : tAL, wb = sg > 0 ? wAR : wAL, n = sg > 0 ? 'r' : 'l';
  cube('main_oleo_' + n, [sg * 2.4, 1.45, 16.0], [0.2, 0.8, 0.2], 2, tr);
  cube('main_strut_' + n, [sg * 2.4, 0.9, 16.0], [0.11, 0.8, 0.11], 2, tr);
  cube('main_axle_' + n, [sg * 2.4, 0.52, 16.0], [0.9, 0.08, 0.08], 2, tr);
  wheel('main_in_' + n, sg * 2.2, 0.52, 16.0, 0.52, 0.3, wb); wheel('main_out_' + n, sg * 2.6, 0.52, 16.0, 0.52, 0.3, wb);
});

const cv = document.createElement('canvas'); cv.width = cv.height = 32;
const cx = cv.getContext('2d');
COL.forEach((c, i) => { const [u, v] = SW(i); cx.fillStyle = c; cx.fillRect(u, v, 8, 8); });
const tex = Texture.all[0] || new Texture({ name: 'falcon_palette.png' }).fromDataURL(cv.toDataURL()).add(false);
Mesh.all.forEach(m => Object.values(m.faces).forEach(f => f.texture = tex.uuid));
cubes.forEach(c => {
  c.applyTexture(tex, true);
  const [u, v] = SW(c._sw);
  ['north', 'east', 'south', 'west', 'up', 'down'].forEach(f => c.faces[f].uv = [u + 1, v + 1, u + 7, v + 7]);
});

Undo.finishEdit('Build Falcon 10X', { outliner: true, elements: [...Mesh.all, ...Cube.all] });
Canvas.updateAll();
return JSON.stringify({ meshes: Mesh.all.length, cubes: Cube.all.length, groups: Group.all.length });
})()

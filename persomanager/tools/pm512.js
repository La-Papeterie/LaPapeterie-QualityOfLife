// La Papeterie - PersoManager : rendu « Réaliste » 512 refait de zéro.
// clothes512.js ne donne plus que la coupe (zones couvertes, couleurs, détails) ; tout le rendu de surface est ici :
// relief (champ de hauteur), éclairage par normales, reflets selon la matière, plis, occlusion, surpiqûres, usure du jean.
// Aussi : cheveux 512 et icônes d'items 512 (vêtement posé à plat, tiré de sa texture portée).
'use strict';
const path = require('path');
const L = require(path.resolve(__dirname, '../../LaPapeterie-Qualite-main/tools/scratch/lib.js'));
const C5 = require('./clothes512');
const RC = require('./realistic_clothes');
const {fbm, hash} = L;

const N = 512, K = 8;
const lum = c => 0.299 * c[0] + 0.587 * c[1] + 0.114 * c[2];
const clamp = (v, a, b) => v < a ? a : v > b ? b : v;
const LIGHT = (() => { const l = [-0.35, -0.55, 0.76], n = Math.hypot(...l); return l.map(v => v / n); })();
const HALF = (() => { const h = [LIGHT[0], LIGHT[1], LIGHT[2] + 1], n = Math.hypot(...h); return h.map(v => v / n); })();

// ------------------------------------------------------------------ matières : relief fin (px), éclaircissement, brillance
// h : hauteur en px ; k : facteur de couleur ; w : part de fil clair ; spec/gloss : reflet
function micro(kind, X, Y, s) {
    const n = hash(X, Y, s) - 0.5;
    switch (kind) {
        case 'denim': { // sergé 3/1 : diagonales, chaîne indigo, trame écrue visible un fil sur quatre
            const t = ((X + Y) % 4 + 4) % 4, slub = fbm(X / 1.5, Y / 26, s, 3) - 0.5;
            return {h: (t < 2 ? 0.1 : -0.07) + slub * 0.3, k: 1 + slub * 0.22 + n * 0.05 + (t < 2 ? 0.03 : -0.03), w: t === 3 ? 0.07 : 0, spec: 0.04, gloss: 8};
        }
        case 'knit': { // grosses mailles en V, creux entre les colonnes
            const ux = X / 7, fx = ux - Math.floor(ux), vy = Y / 6 + Math.abs(fx - 0.5) * 0.9;
            const bump = Math.sin((vy - Math.floor(vy)) * Math.PI) * (1 - Math.pow(Math.abs(fx - 0.5) * 2, 3));
            return {h: bump * 1.1 - 0.4, k: 0.86 + 0.18 * bump + n * 0.04, w: 0, spec: 0.02, gloss: 6};
        }
        case 'rib': { const r = Math.cos(X / 4 * Math.PI * 2); return {h: r * 0.5, k: 1 + r * 0.06 + n * 0.03, w: 0, spec: 0.02, gloss: 6}; }
        case 'fleece': { const f = fbm(X / 2.2, Y / 2.2, s, 3) - 0.5, pill = hash(X >> 2, Y >> 2, s + 5) > 0.985 ? 0.4 : 0; return {h: f * 0.7 + pill, k: 1 + f * 0.12 + n * 0.03, w: 0, spec: 0.02, gloss: 4}; }
        case 'leather': { // grain + pores, reflet ciré
            const g = fbm(X / 3, Y / 3, s, 3) - 0.5, cx = Math.floor(X / 5), cy = Math.floor(Y / 5);
            const px = cx * 5 + 5 * hash(cx, cy, s + 1), py = cy * 5 + 5 * hash(cx, cy, s + 2), pore = Math.hypot(X - px, Y - py) < 0.9 ? 1 : 0;
            return {h: g * 0.6 - pore * 0.5, k: 1 + g * 0.1 - pore * 0.06, w: 0, spec: 0.3, gloss: 16};
        }
        case 'quilt': return {h: (fbm(X / 4, Y / 4, s, 2) - 0.5) * 0.2, k: 1 + n * 0.02, w: 0, spec: 0.38, gloss: 9};
        case 'plastic': return {h: n * 0.05, k: 1 + n * 0.015, w: 0, spec: 0.55, gloss: 28};
        case 'rubber': case 'sneaker': { const m = (X % 6 < 3) !== (Y % 6 < 3); return {h: (m ? 0.15 : -0.15) + n * 0.1, k: 1 + (m ? 0.02 : -0.02), w: 0, spec: 0.12, gloss: 10}; }
        case 'metal': return {h: 0.3, k: 1 + n * 0.05, w: 0, spec: 0.7, gloss: 24};
        case 'flat': return {h: 0.2, k: 1 + n * 0.03, w: 0, spec: 0.12, gloss: 12};
        default: { // jersey de coton : petites colonnes de mailles
            const ux = X / 3, fx = ux - Math.floor(ux), vy = Y / 3.5 + Math.abs(fx - 0.5) * 0.8;
            const b = Math.sin((vy - Math.floor(vy)) * Math.PI) * (1 - Math.abs(fx - 0.5) * 1.4);
            return {h: b * 0.35 + (fbm(X / 3, Y / 1.2, s, 2) - 0.5) * 0.3, k: 1 + b * 0.05 + n * 0.035, w: 0, spec: 0.02, gloss: 5};
        }
    }
}
const FOLD = {cotton: 2.0, denim: 1.8, knit: 1.2, fleece: 2.2, leather: 1.3, quilt: 0.6, plastic: 0.3, sneaker: 0.6};
const STITCH = {cotton: 1, denim: 1, fleece: 1, leather: 1, sneaker: 1};

// ------------------------------------------------------------------ vêtement 512
function chroma(c) { const l = lum(c) + 1; return [c[0] / l, c[1] / l, c[2] / l]; }

function render(e, main, logo, slim) {
    const base = C5.render(e, main, logo, slim, {flat: true}), px = base.px, info = base.info;
    const seed = [...e.id].reduce((a, c) => a * 31 + c.charCodeAt(0) | 0, 7) & 0xffff, slot = e.slot;
    const wr = (a, b) => { const v = 1 - Math.abs(2 * fbm(a, b, seed + 11, 3) - 1); return v * v * 2 - 0.5; };
    const mc = chroma(main), ml = lum(main) + 1;
    const H = new Float32Array(N * N), cov = new Uint8Array(N * N), groove = new Uint8Array(N * N), M = new Array(N * N);
    // 1) hauteur : assombrissements de la coupe (même teinte) = creux ; matière ; plis
    for (let i = 0; i < N * N; i++) {
        if (px[i * 4 + 3] < 128) continue;
        cov[i] = 1;
        const X = i % N, Y = (i / N) | 0, c = [px[i * 4], px[i * 4 + 1], px[i * 4 + 2]], inf = info[i];
        let hs = 0.15;
        if (inf) {
            const cc = chroma(c);
            if (Math.abs(cc[0] - mc[0]) + Math.abs(cc[1] - mc[1]) + Math.abs(cc[2] - mc[2]) < 0.25 && !inf.m) {
                hs = clamp(Math.log((lum(c) + 1) / ml), -0.6, 0.3);
                if (hs < -0.17) groove[i] = 1;
            }
        }
        const kind = inf ? (inf.m === 'rubber' ? 'rubber' : inf.m || inf.mat) : 'flat';
        const m = micro(kind, X, Y, seed);
        M[i] = m;
        let h = hs * 5 + m.h;
        if (inf && inf.fc.f !== 'T' && inf.fc.f !== 'BOT') {
            const {fc, lx, ly} = inf, amp = 0.72 * (inf.m ? 0.4 : 1) * (FOLD[inf.mat] ?? 1.5) * (slot === 'FEET' ? 0.3 : 1);
            const r = 1 - Math.abs(2 * fbm(lx * 0.9 + fc.i * 3.1, ly * 0.16, seed + 1, 3) - 1);
            h += amp * r * r * 1.1;                                                                        // tombé vertical
            if (/arm|leg/.test(fc.part)) h += amp * 0.9 * Math.exp(-(((ly - 6) / 1.3) ** 2)) * wr(lx * 0.8 + fc.i, ly * 2.2); // coude, genou
            if (/leg/.test(fc.part) && slot === 'LEGS') h += amp * 1.0 * clamp((ly - 9.6) / 2.4, 0, 1) * wr(lx * 0.9 + fc.i * 2, ly * 2.6); // tassé sur la chaussure
            if (fc.part === 'body' && slot === 'TOP') h += amp * 0.6 * Math.exp(-(((ly - 9.5) / 1.4) ** 2)) * wr(lx * 0.6, ly * 1.6); // taille
            if (fc.part === 'body' && slot === 'TOP' && ly < 3) h += amp * 0.6 * Math.exp(-((Math.min(lx, fc.w - lx) / 1.2) ** 2)) * wr((lx + ly) * 0.9, (ly - lx) * 1.4); // tirage aux épaules
        }
        H[i] = h;
    }
    // 2) surpiqûres : distance aux creux (chanfrein), fil posé à ~3 px du creux
    const D = new Float32Array(N * N).fill(99);
    for (let i = 0; i < N * N; i++) if (groove[i]) D[i] = 0;
    const pass = (y0, y1, dy, x0, x1, dx) => {
        for (let Y = y0; Y !== y1; Y += dy) for (let X = x0; X !== x1; X += dx) {
            const i = Y * N + X; if (!cov[i]) continue;
            for (const [ox, oy, w] of [[-dx, 0, 1], [0, -dy, 1], [-dx, -dy, 1.41], [dx, -dy, 1.41]]) {
                const x = X + ox, y = Y + oy; if (x < 0 || y < 0 || x >= N || y >= N) continue;
                const j = y * N + x; if (cov[j] && D[j] + w < D[i]) D[i] = D[j] + w;
            }
        }
    };
    pass(0, N, 1, 0, N, 1); pass(N - 1, -1, -1, N - 1, -1, -1);
    const thread = new Uint8Array(N * N);
    for (let i = 0; i < N * N; i++) {
        const inf = info[i]; if (!cov[i] || !inf || inf.m || !STITCH[inf.mat]) continue;
        const X = i % N, Y = (i / N) | 0;
        if (D[i] > 2.6 && D[i] < 3.7 && ((X + Y) % 7) < 4) { thread[i] = 1; H[i] += 0.6; }
    }
    // 3) occlusion : hauteur moyenne alentour (flou séparable, rayon 6)
    const blur = (src, r) => {
        const t = new Float32Array(N * N), o = new Float32Array(N * N);
        for (let Y = 0; Y < N; Y++) { let s = 0, c = 0; for (let X = -r; X < N + r; X++) { const a = X + r, b = X - r - 1; if (a < N && a >= 0 && cov[Y * N + a]) { s += src[Y * N + a]; c++; } if (b >= 0 && b < N && cov[Y * N + b]) { s -= src[Y * N + b]; c--; } if (X >= 0 && X < N) t[Y * N + X] = c ? s / c : 0; } }
        for (let X = 0; X < N; X++) { let s = 0, c = 0; for (let Y = -r; Y < N + r; Y++) { const a = Y + r, b = Y - r - 1; if (a < N && a >= 0 && cov[a * N + X]) { s += t[a * N + X]; c++; } if (b >= 0 && b < N && cov[b * N + X]) { s -= t[b * N + X]; c--; } if (Y >= 0 && Y < N) o[Y * N + X] = c ? s / c : 0; } }
        return o;
    };
    const Hb = blur(H, 6);
    // 4) éclairage
    const out = new Float32Array(N * N * 4);
    const same = (i, j) => j >= 0 && j < N * N && cov[j] && (!info[i] || !info[j] || info[i].fc === info[j].fc);
    for (let i = 0; i < N * N; i++) {
        if (!cov[i]) continue;
        const X = i % N, Y = (i / N) | 0, inf = info[i], m = M[i];
        const hl = X > 0 && same(i, i - 1) ? H[i - 1] : H[i], hr = X < N - 1 && same(i, i + 1) ? H[i + 1] : H[i];
        const hu = same(i, i - N) ? H[i - N] : H[i], hd = same(i, i + N) ? H[i + N] : H[i];
        const gx = (hr - hl) / 2, gy = (hd - hu) / 2, nl = Math.hypot(gx, gy, 1), n = [-gx / nl, -gy / nl, 1 / nl];
        const diff = clamp((n[0] * LIGHT[0] + n[1] * LIGHT[1] + n[2] * LIGHT[2]) / LIGHT[2], 0.35, 1.45);
        const ao = clamp(1 + (H[i] - Hb[i]) * 0.07, 0.72, 1.06);
        let c = [px[i * 4], px[i * 4 + 1], px[i * 4 + 2]];
        if (m.w) c = c.map(v => v + (236 - v) * m.w);
        if (inf && inf.mat === 'denim' && !inf.m && inf.fc.f !== 'T') { // usure : genoux, cuisses, bords de couture
            const {lx, ly, fc} = inf;
            let w = D[i] < 2.5 ? 0.12 : 0;
            if (fc.f === 'F' && /leg/.test(fc.part)) w += 0.2 * Math.exp(-(((ly - 5.6) / 1.6) ** 2) - (((lx - 2) / 1.4) ** 2)) + 0.12 * Math.exp(-(((ly - 2.2) / 1.2) ** 2)) * (0.5 + 0.5 * Math.sin(ly * 10 + lx * 3));
            w *= 0.6 + 0.8 * fbm(X / 6, Y / 3, seed + 7, 2);
            c = c.map((v, k) => v + ([150, 175, 205][k] - v) * clamp(w, 0, 0.45));
        }
        if (thread[i]) c = inf && inf.mat === 'denim' ? [196, 140, 64] : c.map(v => clamp(v * 1.22 + 14, 0, 255));
        let k = m.k * diff * ao;
        if (inf) { const f = inf.fc.f; k *= f === 'T' ? 1.04 : f === 'BOT' ? 0.8 : 1.03 - 0.07 * inf.ly / inf.fc.h; }
        const nh = Math.max(0, n[0] * HALF[0] + n[1] * HALF[1] + n[2] * HALF[2]), b0 = Math.pow(HALF[2], m.gloss);
        const sp = m.spec * Math.max(0, Math.pow(nh, m.gloss) - b0 * 0.6) / (1 - b0 * 0.6) * 255;
        const o = i * 4;
        for (let q = 0; q < 3; q++) out[o + q] = clamp(c[q] * k + sp, 0, 255);
        out[o + 3] = 255;
    }
    return out;
}

// ------------------------------------------------------------------ cheveux (gris, teintés en jeu ; périodiques pour raccorder les boîtes)
function hair(size = N, seed = 5) {
    const px = new Float32Array(size * size * 4), C = 12, S = C * 9;
    for (let Y = 0; Y < size; Y++) for (let X = 0; X < size; X++) {
        const u = X / size, v = Y / size;
        const warp = 0.014 * Math.sin(Math.PI * 2 * (2 * v + 3 * u)) + 0.005 * Math.sin(Math.PI * 2 * (7 * v + u));
        const tc = (u + warp) * C, ci = ((Math.floor(tc) % C) + C) % C, fc = tc - Math.floor(tc);
        const clump = (0.84 + 0.16 * hash(ci, 1, seed)) * (1 - 0.3 * Math.pow(Math.abs(fc - 0.5) * 2, 5));
        const ts = (u + warp * 1.4 + 0.004 * Math.sin(Math.PI * 2 * (11 * v + 2 * u))) * S, si = ((Math.floor(ts) % S) + S) % S, fs = ts - Math.floor(ts);
        const strand = (0.9 + 0.14 * hash(si, 2, seed)) * (1 - 0.22 * Math.pow(Math.abs(fs - 0.5) * 2, 2));
        const band = v + 0.04 * Math.sin(Math.PI * 2 * 3 * u) + 0.1 * hash(ci, 3, seed);
        const sheen = 1 + 0.16 * Math.pow(Math.max(0, Math.sin(Math.PI * 2 * band)), 8) + 0.06 * Math.pow(Math.max(0, Math.sin(Math.PI * 2 * (band * 2 + 0.3))), 6);
        const d = (Y * size + X) * 4, val = Math.min(255, 226 * clump * strand * sheen);
        px[d] = px[d + 1] = px[d + 2] = val; px[d + 3] = 255;
    }
    return px;
}

// ------------------------------------------------------------------ icônes d'items (512, vêtement à plat)
/** échantillon bilinéaire (coordonnées skin, unités 64) restreint à un rectangle source */
function sampler(tex) {
    return (u, v, r) => {
        const x = u * K - 0.5, y = v * K - 0.5, x0 = Math.floor(x), y0 = Math.floor(y), fx = x - x0, fy = y - y0;
        const minX = r[0] * K, minY = r[1] * K, maxX = (r[0] + r[2]) * K - 1, maxY = (r[1] + r[3]) * K - 1;
        let c = [0, 0, 0, 0];
        for (const [dx, dy, w] of [[0, 0, (1 - fx) * (1 - fy)], [1, 0, fx * (1 - fy)], [0, 1, (1 - fx) * fy], [1, 1, fx * fy]]) {
            const X = clamp(x0 + dx, minX, maxX), Y = clamp(y0 + dy, minY, maxY), o = (Y * N + X) * 4, a = tex[o + 3] / 255;
            for (let q = 0; q < 3; q++) c[q] += tex[o + q] * a * w;
            c[3] += a * w;
        }
        return c[3] > 0.001 ? [c[0] / c[3], c[1] / c[3], c[2] / c[3], c[3]] : null;
    };
}
const hexc = s => [parseInt(s.slice(0, 2), 16), parseInt(s.slice(2, 4), 16), parseInt(s.slice(4, 6), 16)];

function icon(tex, e) {
    const S = sampler(tex), quads = [], extra = [];
    // quad : src [x,y,w,h] (unités skin), centre (cx,cy) px, échelle s px/unité, angle, pivot relatif, k (assombrissement), flip
    const q = (src, cx, cy, s, ang = 0, k = 1, flip = false) => quads.push({src, cx, cy, s, ang, k, flip});
    const rows = (r) => { // lignes réellement couvertes d'un rectangle
        let a = null, b = null;
        for (let y = r[1] * K; y < (r[1] + r[3]) * K; y++) for (let x = r[0] * K; x < (r[0] + r[2]) * K; x++) if (tex[(y * N + x) * 4 + 3] > 128) { if (a === null) a = y; b = y; break; }
        return a === null ? null : [a / K, (b + 1) / K];
    };
    if (e.slot === 'TOP') {
        const s = 21, bw = 8 * s, bh = 12 * s, cx = 256, cy = 250, top = cy - bh / 2, arm = 24 * Math.PI / 180;
        q([32, 20, 8, 12], cx, cy, s, 0, 0.62, true);                              // dos, vu par l'encolure
        for (const [src, side] of [[[44, 20, 4, 12], -1], [[36, 52, 4, 12], 1]]) {  // manches
            const px0 = cx + side * (bw / 2 - 1.1 * s), a = -side * arm;          // pivot à l'épaule
            const lx = side * 2 * s, ly = 6 * s;
            q(src, px0 + lx * Math.cos(a) - ly * Math.sin(a), top + lx * Math.sin(a) + ly * Math.cos(a), s, a, 0.95);
        }
        q([20, 20, 8, 12], cx, cy, s);
    } else if (e.slot === 'LEGS') {
        const s = 29, cy = 262;
        q([4, 20, 4, 12], 256 - 2 * s + 4, cy, s, 4 * Math.PI / 180);
        q([20, 52, 4, 12], 256 + 2 * s - 4, cy, s, -4 * Math.PI / 180);
    } else if (e.slot === 'FEET') {
        const side = [0, 20, 4, 12], r = rows(side) || [8, 12], h = r[1] - r[0], s = Math.min(300 / 4, 330 / h);
        const src = [0, r[0], 4, h];
        q([24, 52, 4, 12].map((v, i) => i === 1 ? r[0] + 32 : i === 3 ? h : v), 300, 270 - h * s * 0.18, s * 0.92, 0, 0.78, true); // chaussure de derrière
        q(src, 220, 290 + h * s * 0.05, s);
        if (h < 4.5) quads.round = [Math.min(h * 0.25, 0.5), Math.min(h * 0.6, 1.8)];
    } else { // HEAD
        const fr = [8, 8, 8, 8], r = rows(fr) || [8, 11], h = r[1] - 8, s = Math.min(40, 470 / Math.max(8, ...(e.extras || []).map(x => x.box[3]))), cx = 256, w = 8 * s, top = 256 - h * s / 2 + 30;
        const yy = by => top + (by + 8) * s, xx = bx => cx + bx * s;
        for (const x of e.extras || []) {
            const [bx, by, bz, bw, bh, bd] = x.box, c = hexc(x.color), mx = xx(bx + bw / 2);
            if (bw < 1.5) extra.push({t: 'pom', x: mx, y: yy(by + bh / 2), r: bw * s * 0.6, c, front: true});
            else if (by < -8 && bw < 4) extra.push({t: 'pom', x: mx, y: yy(by + bh / 2), r: bw * s * 0.55, c, front: true});
            else if (by < -7 && bw > 9) extra.push({t: 'beret', x: mx, y: yy(by + bh / 2), rx: bw * s * 0.5, ry: bh * s * 0.9, c, front: true});
            else if (bh <= 1 && bw > 9 && bd > 9) extra.push({t: 'brim', x: mx, y: yy(by + bh / 2), rx: bw * s * 0.5, ry: bd * s * 0.08, c});
            else if (bh <= 1 && bz < -6) extra.push({t: 'visor', x: mx, y: yy(by + bh / 2), rx: bw * s * 0.55, ry: bd * s * 0.45, c, front: true});
            else if (bh <= 1 && bw > 9 && bd > 9) extra.push({t: 'brim', x: mx, y: yy(by + bh / 2), rx: bw * s * 0.5, ry: bd * s * 0.13, c});
            else if (bh > 1 && bw > 9) extra.push({t: 'band', x0: xx(bx) + 0.15 * s, x1: xx(bx + bw) - 0.15 * s, y0: yy(by), y1: yy(by + bh), c, front: true});
        }
        quads.dome = {x0: cx - w / 2, x1: cx + w / 2, y0: top, r: Math.min(w * 0.42, h * s * 0.9)};
        q([8, 8, 8, h], cx, top + h * s / 2, s);
    }
    const out = new Float32Array(N * N * 4);
    const put = (o, c, a) => { const A = clamp(a, 0, 1), da = out[o + 3] / 255, oa = A + da * (1 - A); for (let k = 0; k < 3; k++) out[o + k] = oa ? (c[k] * A + out[o + k] * da * (1 - A)) / oa : 0; out[o + 3] = oa * 255; };
    const ell = (ex, X, Y) => ((X - ex.x) / ex.rx) ** 2 + ((Y - ex.y) / ex.ry) ** 2;
    for (let Y = 0; Y < N; Y++) for (let X = 0; X < N; X++) {
        const o = (Y * N + X) * 4;
        for (const ex of extra) if (ex.t === 'brim' && ell(ex, X, Y) < 1) put(o, ex.c.map(v => v * (0.62 + 0.06 * (fbm(X / 3, Y / 3, 9, 2) - 0.5))), 1);
        for (const Q of quads) {
            const dx = X + 0.5 - Q.cx, dy = Y + 0.5 - Q.cy, c = Math.cos(-Q.ang), s = Math.sin(-Q.ang);
            let lx = (dx * c - dy * s) / Q.s + Q.src[2] / 2, ly = (dx * s + dy * c) / Q.s + Q.src[3] / 2;
            if (lx < 0 || ly < 0 || lx >= Q.src[2] || ly >= Q.src[3]) continue;
            if (Q.flip) lx = Q.src[2] - lx;
            if (quads.dome) { const d = quads.dome, ry = Y - d.y0; if (ry < d.r) { const ex = X < d.x0 + d.r ? d.x0 + d.r - X : X > d.x1 - d.r ? X - (d.x1 - d.r) : 0; if (Math.hypot(ex, d.r - ry) > d.r) continue; } }
            if (quads.round) { const [r0, r1] = quads.round, rr = lx < Q.src[2] / 2 ? r0 : r1, ex = lx < rr ? rr - lx : lx > Q.src[2] - rr ? lx - (Q.src[2] - rr) : 0; if (ly < rr && Math.hypot(ex, rr - ly) > rr) continue; }
            const p = S(Q.src[0] + lx, Q.src[1] + ly, Q.src);
            if (!p) continue;
            put(o, p.map((v, i) => i < 3 ? v * Q.k : v), p[3]);
        }
        for (const ex of extra) {
            if (ex.t === 'brim' && Y > ex.y && ell(ex, X, Y) < 1) put(o, ex.c.map(v => v * (0.95 - 0.2 * (Y - ex.y) / ex.ry + 0.06 * (fbm(X / 3, Y / 3, 9, 2) - 0.5))), 1);
            if (ex.t === 'beret' && ell(ex, X, Y) < 1) put(o, ex.c.map(v => v * (1.02 - 0.3 * Math.max(0, (Y - ex.y) / ex.ry) + 0.08 * (fbm(X / 3, Y / 3, 5, 2) - 0.5))), 1);
            if (ex.t === 'band' && X > ex.x0 && X < ex.x1 && Y > ex.y0 && Y < ex.y1) { const t = (Y - ex.y0) / (ex.y1 - ex.y0); put(o, ex.c.map(v => v * (0.82 + 0.2 * Math.sin(t * Math.PI)) * (1 + 0.08 * Math.cos(X / 4 * Math.PI * 2))), 1); }
            if (ex.t === 'visor' && ex.front && ell(ex, X, Y) < 1 && Y > ex.y) put(o, ex.c.map(v => v * (0.92 - 0.25 * (Y - ex.y) / ex.ry + 0.05 * (fbm(X / 3, Y / 3, 4, 2) - 0.5))), 1);
            if (ex.t === 'pom') { const d = Math.hypot(X - ex.x, Y - ex.y) / ex.r; if (d < 1 + 0.12 * (fbm(X / 5, Y / 5, 3, 2) - 0.5)) put(o, ex.c.map(v => v * (1.05 - 0.3 * d * d) * (0.88 + 0.24 * fbm(X / 2.5, Y / 2.5, 6, 2))), 1); }
        }
    }
    // volume (arrondi horizontal), contour sombre, ombre portée
    let x0 = N, x1 = 0;
    for (let i = 0; i < N * N; i++) if (out[i * 4 + 3] > 20) { const X = i % N; if (X < x0) x0 = X; if (X > x1) x1 = X; }
    const cxm = (x0 + x1) / 2, hw = Math.max(1, (x1 - x0) / 2), A = i => out[i * 4 + 3] / 255;
    const fin = new Float32Array(N * N * 4);
    for (let Y = 0; Y < N; Y++) for (let X = 0; X < N; X++) {
        const i = Y * N + X, o = i * 4;
        let edge = 9;
        if (A(i) > 0) for (let r = 1; r <= 4 && edge === 9; r++) for (const [dx, dy] of [[r, 0], [-r, 0], [0, r], [0, -r]]) { const x = X + dx, y = Y + dy; if (x < 0 || y < 0 || x >= N || y >= N || A(y * N + x) < 0.5) { edge = r; break; } }
        let sh = 0; for (const [ox, oy] of [[8, 12], [4, 8], [12, 16], [8, 6], [6, 16]]) { const x = X - ox, y = Y - oy; if (x >= 0 && y >= 0) sh += A(y * N + x) * 0.065; }
        const a = A(i);
        const k = (1 - 0.16 * ((X - cxm) / hw) ** 2) * (edge <= 2 ? 0.55 + 0.15 * edge : 1);
        const c = [out[o] * k, out[o + 1] * k, out[o + 2] * k];
        const ta = a + sh * (1 - a);
        for (let q = 0; q < 3; q++) fin[o + q] = ta ? c[q] * a / ta : 0;
        fin[o + 3] = ta * 255;
    }
    return fin;
}

/** réduction avec alpha doux (icônes) ou net (vêtements) */
function down(px, from, size, soft) {
    const f = from / size, out = new Float32Array(size * size * 4);
    for (let y = 0; y < size; y++) for (let x = 0; x < size; x++) {
        let r = 0, g = 0, b = 0, a = 0, n = 0;
        for (let j = y * f; j < (y + 1) * f; j++) for (let i = x * f; i < (x + 1) * f; i++) { const o = (j * from + i) * 4, al = px[o + 3]; r += px[o] * al; g += px[o + 1] * al; b += px[o + 2] * al; a += al; n++; }
        const d = (y * size + x) * 4;
        if (a) { out[d] = r / a; out[d + 1] = g / a; out[d + 2] = b / a; }
        out[d + 3] = soft ? a / n : (a / n > 100 ? 255 : 0);
    }
    return out;
}

module.exports = {render, hair, icon, down};

// Vêtements « Réaliste » redessinés de zéro en 512x512 (format skin).
// La texture 64x64 ne sert que de patron : quelles zones sont couvertes et de quelle couleur. Tout le reste est dessiné :
// matière (sergé de jean, maille, cuir, doudoune matelassée, coton), plis, coutures, boutons cousus, logos vectoriels.
'use strict';
const path = require('path');
const L = require(path.resolve(__dirname, '../../LaPapeterie-Qualite-main/tools/scratch/lib.js'));
const {Canvas, sd, fbm, hash, text} = L;

const N = 512, K = N / 64;
const LIGHT = {R: 0.86, F: 1.0, L: 0.86, B: 0.93, T: 1.08, BOT: 0.72}; // éclairage cuit dans les 64x64, retiré ici

/** Faces des cubes du skin (zones de base seulement : ce sont elles que peignent les vêtements). */
function faces(slim) {
    const aw = slim ? 3 : 4, out = [];
    const cubes = [['head', 0, 0, 8, 8, 8], ['body', 16, 16, 8, 12, 4], ['rarm', 40, 16, aw, 12, 4], ['larm', 32, 48, aw, 12, 4], ['rleg', 0, 16, 4, 12, 4], ['lleg', 16, 48, 4, 12, 4]];
    for (const [part, u, v, w, h, d] of cubes) {
        out.push({part, f: 'T', x: u + d, y: v, w, h: d}, {part, f: 'BOT', x: u + d + w, y: v, w, h: d},
            {part, f: 'R', x: u, y: v + d, w: d, h}, {part, f: 'F', x: u + d, y: v + d, w, h},
            {part, f: 'L', x: u + d + w, y: v + d, w: d, h}, {part, f: 'B', x: u + 2 * d + w, y: v + d, w, h});
    }
    const map = new Array(64 * 64).fill(null);
    out.forEach((fc, i) => { fc.i = i; for (let y = fc.y; y < fc.y + fc.h; y++) for (let x = fc.x; x < fc.x + fc.w; x++) map[y * 64 + x] = fc; });
    return map;
}

function material(id) {
    if (/jean|denim/.test(id)) return 'denim';
    if (/bonnet|pull|cardigan|noel|col_roule/.test(id)) return 'knit';
    if (/doudoune/.test(id)) return 'quilt';
    if (/cuir|bottes|rangers|mocassins|chaussures|bottines|talons|ballerines/.test(id)) return 'leather';
    if (/casque|impermeable/.test(id)) return 'plastic';
    if (/sweat|jogging|survet|legging/.test(id)) return 'fleece';
    if (/baskets|tongs|sandales/.test(id)) return 'sneaker';
    return 'cotton';
}
const BUTTONS = /chemise|polo|manteau|parka|cardigan|blazer|veste_costume|veste_jean|impermeable|jean|chino|short_jean/;

/** Relief de la matière, en px de la texture 512 (X, Y) ; renvoie un facteur de luminosité. */
function weave(mat, X, Y, s) {
    const n = (hash(X, Y, s) - 0.5);
    switch (mat) {
        case 'denim': {
            const t = ((X + Y) % 4 + 4) % 4;
            const slub = (fbm(X / 2, Y / 30, s, 2) - 0.5) * 0.16;
            return 1 + (t < 2 ? 0.07 : -0.07) + slub + n * 0.06 + (hash(X, Y, s + 9) > 0.94 ? 0.18 : 0);
        }
        case 'knit': {
            const cx = ((X % 4) + 4) % 4, v = (Y + Math.abs(cx - 1.5) * 1.3) / 5;
            return 1 + 0.10 * Math.cos(v * Math.PI * 2) - (cx === 0 ? 0.07 : 0) + n * 0.03;
        }
        case 'fleece': return 1 + (fbm(X / 1.5, Y / 1.5, s, 2) - 0.5) * 0.10 + n * 0.03;
        case 'leather': {
            const g = fbm(X / 1.6, Y / 1.6, s, 3), cr = Math.abs(fbm(X / 14, Y / 14, s + 4, 3) - 0.5);
            return 1 + (g - 0.5) * 0.10 - (cr < 0.02 ? 0.08 : 0);
        }
        case 'plastic': return 1 + n * 0.015;
        case 'quilt': return 1 + (fbm(X / 3, Y / 3, s, 2) - 0.5) * 0.04 + n * 0.02;
        case 'sneaker': return 1 + ((X & 1) ^ (Y & 1) ? 0.025 : -0.025) + (fbm(X / 3, Y / 3, s, 2) - 0.5) * 0.05;
        default: return 1 + ((X & 1) ^ (Y & 1) ? 0.035 : -0.035) + (fbm(X / 3, Y / 1.2, s, 2) - 0.5) * 0.07 + n * 0.03;
    }
}
const FOLD = {cotton: 0.22, denim: 0.2, knit: 0.1, fleece: 0.18, leather: 0.12, plastic: 0.07, quilt: 0.04, sneaker: 0.06};

/** Composantes de couleur par face (pixels voisins de même teinte), couleur moyenne débarrassée de l'éclairage cuit. */
function segment(img, map) {
    const comp = new Int32Array(64 * 64).fill(-1), info = [];
    const px = (i) => [img.px[i * 4], img.px[i * 4 + 1], img.px[i * 4 + 2], img.px[i * 4 + 3]];
    for (let i = 0; i < 4096; i++) {
        if (comp[i] >= 0 || !map[i] || img.px[i * 4 + 3] < 128) continue;
        const id = info.length, st = [i], cells = [];
        comp[i] = id;
        while (st.length) {
            const j = st.pop(), c = px(j);
            cells.push(j);
            for (const n of [j - 1, j + 1, j - 64, j + 64]) {
                if (n < 0 || n >= 4096 || comp[n] >= 0 || map[n] !== map[i] || Math.abs((n % 64) - (j % 64)) > 1) continue;
                const d = px(n);
                if (d[3] < 128 || Math.hypot(d[0] - c[0], d[1] - c[1], d[2] - c[2]) > 26) continue;
                comp[n] = id; st.push(n);
            }
        }
        const k = LIGHT[map[i].f], m = [0, 0, 0];
        for (const j of cells) for (let c = 0; c < 3; c++) m[c] += img.px[j * 4 + c] / k / cells.length;
        info.push({color: m, cells, face: map[i]});
    }
    return {comp, info};
}

// ------------------------------------------------------------------ logos (marques fictives)
/** Chaque logo : liste de [distance(x,y) dans un carré -0.5..0.5, couleur ou null = couleur du logo]. */
const LOGO = {
    Volta: () => [[sd.poly([[0.12, -0.5], [-0.26, 0.06], [-0.02, 0.06], [-0.14, 0.5], [0.28, -0.1], [0.04, -0.1], [0.2, -0.5]]), null]],
    'Le Lézard': () => {
        const body = sd.union(sd.seg(-0.28, 0.02, 0.18, 0, 0.09), sd.seg(0.18, 0, 0.44, 0.02, 0.06), sd.seg(-0.28, 0.02, -0.46, -0.06, 0.05),
            sd.seg(-0.46, -0.06, -0.56, 0.03, 0.03), sd.seg(-0.14, 0.06, -0.22, 0.2, 0.03), sd.seg(0.1, 0.06, 0.18, 0.2, 0.03),
            sd.seg(-0.12, -0.05, -0.2, -0.18, 0.03), sd.seg(0.08, -0.05, 0.16, -0.18, 0.03));
        const g = [46, 158, 79];
        return [[body, (x, y) => (Math.floor(x * 30 + y * 12) % 3 === 0 ? [32, 120, 58] : g)], [sd.circle(0.36, -0.02, 0.018), [245, 245, 235]],
            [sd.seg(0.33, 0.035, 0.46, 0.03, 0.008), [200, 40, 40]]];
    },
    Nordik: () => {
        const arms = [];
        for (let a = 0; a < 3; a++) {
            const t = a * Math.PI / 3, c = Math.cos(t), s = Math.sin(t);
            arms.push(sd.seg(-c * 0.45, -s * 0.45, c * 0.45, s * 0.45, 0.04));
            for (const e of [-1, 1]) for (const b of [-1, 1]) {
                const bx = c * 0.28 * e, by = s * 0.28 * e, t2 = t + b * Math.PI / 4 + (e < 0 ? Math.PI : 0);
                arms.push(sd.seg(bx, by, bx + Math.cos(t2) * 0.13, by + Math.sin(t2) * 0.13, 0.03));
            }
        }
        return [[sd.union(...arms), null]];
    },
    Rivage: () => {
        const pts = [], segs = [];
        for (let i = 0; i <= 16; i++) { const x = -0.48 + i * 0.06; pts.push([x, 0.12 * Math.sin(x * 9)]); }
        for (let i = 1; i < pts.length; i++) { segs.push(sd.seg(pts[i - 1][0], pts[i - 1][1] - 0.1, pts[i][0], pts[i][1] - 0.1, 0.045)); segs.push(sd.seg(pts[i - 1][0], pts[i - 1][1] + 0.12, pts[i][0], pts[i][1] + 0.12, 0.035)); }
        return [[sd.union(...segs), null]];
    },
    Urbain: () => [[sd.sub(sd.rect(-0.45, -0.45, 0.45, 0.45, 0.1), sd.rect(-0.36, -0.36, 0.36, 0.36, 0.06)), null],
        [sd.union(sd.seg(-0.17, -0.25, -0.17, 0.08, 0.06), sd.seg(0.17, -0.25, 0.17, 0.08, 0.06), sd.seg(-0.17, 0.08, 0, 0.22, 0.06), sd.seg(0, 0.22, 0.17, 0.08, 0.06)), null]],
    'Félin': () => [[sd.sub(sd.union(sd.circle(0, 0.06, 0.32), sd.poly([[-0.32, -0.05], [-0.3, -0.45], [-0.06, -0.24]]), sd.poly([[0.32, -0.05], [0.3, -0.45], [0.06, -0.24]])),
        sd.union(sd.circle(-0.12, 0.02, 0.055), sd.circle(0.12, 0.02, 0.055), sd.poly([[-0.05, 0.14], [0.05, 0.14], [0, 0.2]]))), null]],
    Adidos: () => [[sd.union(sd.seg(-0.34, 0.36, -0.2, 0.08, 0.08), sd.seg(-0.06, 0.36, 0.12, -0.08, 0.08), sd.seg(0.22, 0.36, 0.44, -0.24, 0.08)), null]],
    'Comète': () => {
        const star = [];
        for (let i = 0; i < 10; i++) { const a = -Math.PI / 2 + i * Math.PI / 5, r = i % 2 ? 0.1 : 0.24; star.push([0.22 + Math.cos(a) * r, -0.12 + Math.sin(a) * r]); }
        return [[sd.union(sd.poly(star), sd.seg(0.08, -0.02, -0.46, 0.3, 0.04), sd.seg(0.14, 0.05, -0.36, 0.42, 0.025), sd.seg(0.02, -0.1, -0.5, 0.14, 0.025)), null]];
    },
};
const BRAND_TEXT = {Volta: 'VOLTA', 'Le Lézard': 'LE LEZARD', Nordik: 'NORDIK', Rivage: 'RIVAGE', Urbain: 'URBAIN', 'Félin': 'FELIN', 'Comète': 'COMETE', Adidos: 'ADIDOS'};

/** Emplacements des logos en pixels de la texture 64 (patron), comme dans gen_clothes.py. */
const LOGO_PIX = {
    Volta: [[2, 2], [1, 3], [2, 3], [1, 4]], 'Le Lézard': [[1, 3], [2, 3], [3, 3], [1, 2]], Nordik: [[1, 2], [2, 1], [3, 2], [2, 3]],
    Rivage: [[1, 3], [2, 2], [3, 3], [4, 2]], Urbain: [[2, 4], [2, 5], [3, 6], [4, 6], [5, 5], [5, 4]],
    'Félin': [[2, 2], [1, 3], [2, 3], [3, 3]], 'Comète': [[3, 2], [2, 3], [1, 4], [3, 3]], Adidos: [[1, 3], [2, 3], [3, 2], [3, 3]],
};
function logoPixels(brand, where) {
    return (LOGO_PIX[brand] || []).map(([x, y]) => where === 'body' ? [20 + x, 20 + y] : where === 'leg' ? [4 + Math.min(x, 3), 21 + y] : where === 'shoe' ? [Math.min(x, 3), 29 + Math.min(y, 1) % 2] : [8 + 3 + (x % 2), 9]);
}
function whereOf(slot) { return slot === 'TOP' ? 'body' : slot === 'LEGS' ? 'leg' : slot === 'FEET' ? 'shoe' : 'cap'; }

/** Logo vectoriel centré en (cx, cy) px 512, largeur w ; clip = zone de la face. */
function drawLogo(cv, brand, cx, cy, w, color, clip, withText) {
    const parts = (LOGO[brand] || (() => []))();
    for (const [f, c] of parts) {
        const g = (x, y) => f((x - cx) / w, (y - cy) / w) * w;
        cv.shape(g, (x, y) => (typeof c === 'function' ? c((x - cx) / w, (y - cy) / w) : c || color), {bevel: Math.max(1, w * 0.03), height: 0.6, bbox: clip});
    }
    if (withText) text(cv, BRAND_TEXT[brand] || brand.toUpperCase(), cx, cy + w * 0.72, w * 0.26, color, {weight: 0.16});
}

/**
 * @param img   patron 64x64 (L.readPng)
 * @param id    identifiant du vêtement, slot = HEAD/TOP/LEGS/FEET, brand = marque ou null, slim = bras fins
 */
function render(img, {id, slot, brand, slim}) {
    const map = faces(slim), {comp, info} = segment(img, map), mat = material(id), seed = [...id].reduce((a, c) => a * 31 + c.charCodeAt(0) | 0, 7) & 0xffff;
    const where = whereOf(slot), logoPx = brand ? logoPixels(brand, where) : [];
    // couleur du logo d'origine (avant effacement), puis pixels du logo et petits boutons rendus au tissu voisin
    let logoColor = null;
    const erase = new Set(), buttons = [];
    for (const [x, y] of logoPx) if (img.px[(y * 64 + x) * 4 + 3] > 128) { if (!logoColor) logoColor = [0, 1, 2].map(c => img.px[(y * 64 + x) * 4 + c]); erase.add(y * 64 + x); }
    if (BUTTONS.test(id)) for (const c of info) if (c.cells.length === 1 && ['body', 'lleg', 'rleg'].includes(c.face.part) && c.face.f === 'F') { buttons.push(c); erase.add(c.cells[0]); }
    for (const i of erase) {
        const votes = new Map();
        for (const n of [i - 1, i + 1, i - 64, i + 64, i - 65, i - 63, i + 63, i + 65]) if (n >= 0 && n < 4096 && map[n] === map[i] && comp[n] >= 0 && !erase.has(n)) votes.set(comp[n], (votes.get(comp[n]) || 0) + 1);
        if (votes.size) comp[i] = [...votes.entries()].sort((a, b) => b[1] - a[1])[0][0];
    }
    const main = info.reduce((a, b) => (b.cells.length > a.cells.length ? b : a), info[0]);
    if (!logoColor) { const l = 0.299 * main.color[0] + 0.587 * main.color[1] + 0.114 * main.color[2]; logoColor = l > 140 ? [30, 30, 34] : [242, 242, 242]; }

    // distance (px 64) au bord de la composante vers le haut et le bas : bombé de la doudoune
    const cv = new Canvas(N, N);
    const at = (x, y) => (x < 0 || y < 0 || x > 63 || y > 63) ? -1 : y * 64 + x;
    cv.fill((X, Y) => {
        const u = X / K, v = Y / K, sx = Math.floor(u), sy = Math.floor(v), i = sy * 64 + sx, fc = map[i];
        if (!fc || comp[i] < 0) return null;
        // poids des composantes autour (lissage bilinéaire, limité à la face)
        const fx = u - sx - 0.5, fy = v - sy - 0.5, nx = sx + Math.sign(fx), ny = sy + Math.sign(fy), w = new Map();
        let cover = 0;
        for (const [x, y, wt] of [[sx, sy, (1 - Math.abs(fx)) * (1 - Math.abs(fy))], [nx, sy, Math.abs(fx) * (1 - Math.abs(fy))], [sx, ny, (1 - Math.abs(fx)) * Math.abs(fy)], [nx, ny, Math.abs(fx) * Math.abs(fy)]]) {
            const j = at(x, y), same = j >= 0 && map[j] === fc, c = same ? comp[j] : comp[i];
            if (same && comp[j] < 0) continue;
            cover += wt;
            w.set(c, (w.get(c) || 0) + wt);
        }
        if (cover < 0.5) return null;
        const ranked = [...w.entries()].sort((a, b) => b[1] - a[1]);
        const c1 = info[ranked[0][0]], w1 = ranked[0][1] / cover, w2 = ranked[1] ? ranked[1][1] / cover : 0;
        let col = c1.color;
        if (ranked[1]) { const t = Math.max(0, Math.min(1, 0.5 - (w1 - w2) * K * 0.6)); col = col.map((v, k) => v + (info[ranked[1][0]].color[k] - v) * t); }
        // position dans la face (px 64)
        const lx = u - fc.x, ly = v - fc.y;
        let f = weave(mat, X | 0, Y | 0, seed);
        if (fc.f !== 'T' && fc.f !== 'BOT') {
            const amp = FOLD[mat];
            f *= 1 + amp * (fbm(lx * 0.8 + fc.i * 3.1, ly * 0.22, seed + 1, 3) - 0.5) * 2;           // plis verticaux
            if (/arm|leg/.test(fc.part)) f *= 1 - amp * 0.9 * Math.exp(-(((ly - 6) / 0.7) ** 2)) * (0.6 + 0.4 * Math.sin(lx * 4 + fc.i)); // coude, genou
            if (/leg/.test(fc.part) && slot === 'LEGS') f *= 1 - amp * 0.7 * Math.max(0, ly - 9.5) / 2.5 * (0.5 + 0.5 * Math.sin(ly * 5 + lx * 2)); // tassé sur la chaussure
            f *= 1.04 - 0.07 * ly / fc.h;                                                                                                 // lumière d'en haut
        }
        // doudoune : chaque bande se bombe entre deux coutures
        if (mat === 'quilt') {
            let up = 0, dn = 0;
            while (up < 6 && at(sx, sy - up - 1) >= 0 && map[at(sx, sy - up - 1)] === fc && comp[at(sx, sy - up - 1)] === comp[i]) up++;
            while (dn < 6 && at(sx, sy + dn + 1) >= 0 && map[at(sx, sy + dn + 1)] === fc && comp[at(sx, sy + dn + 1)] === comp[i]) dn++;
            const a = up + (v - sy), b = dn + (sy + 1 - v), t = a / (a + b);
            f *= 0.82 + 0.3 * Math.sin(t * Math.PI) - 0.08 * (t - 0.5);
        }
        // couture : creux sombre entre deux tissus, et bord de face
        if (w2 > 0.2) f *= 1 - 0.22 * Math.pow(1 - Math.min(1, Math.abs(w1 - w2) * 2), 3);
        const edge = Math.min(lx, fc.w - lx);
        if (fc.f === 'R' || fc.f === 'L') if (edge < 0.1) f *= 0.86 + 1.4 * edge;
        // surpiqûres sur le jean (fil cuivré)
        if (mat === 'denim' && ((edge > 0.22 && edge < 0.3 && (fc.f === 'R' || fc.f === 'L')) || (w2 > 0.2 && Math.abs(w1 - w2) > 0.55 && Math.abs(w1 - w2) < 0.7)) && (Y | 0) % 6 < 4)
            col = [200, 146, 70], f = 1;
        return [col[0] * f, col[1] * f, col[2] * f, 255];
    });
    // boutons cousus
    for (const b of buttons) {
        const i = b.cells[0], cx = (i % 64 + 0.5) * K, cy = (Math.floor(i / 64) + 0.5) * K, r = 0.36 * K, c = b.color;
        cv.shape(sd.circle(cx, cy, r), (x, y) => c.map(v => v * (1 + 0.25 * Math.max(0, 1 - Math.hypot(x - cx + r * 0.3, y - cy + r * 0.3) / r))), {bevel: r * 0.4, shadow: r * 0.3, shadowK: 0.6});
        for (const dx of [-1, 1]) cv.shape(sd.circle(cx + dx * r * 0.32, cy, r * 0.13), () => c.map(v => v * 0.35), {});
    }
    // logos : d'autant plus nets que la texture est grande (les niveaux inférieurs sont réduits depuis celle-ci)
    if (brand && LOGO[brand]) {
        const big = /sweat|doudoune|parka|survet/.test(id);
        const put = (pix, w, withText) => {
            if (!pix.length) return;
            const cx = (pix.reduce((a, p) => a + p[0], 0) / pix.length + 0.5) * K, cy = (pix.reduce((a, p) => a + p[1], 0) / pix.length + 0.5) * K;
            const fc = map[pix[0][1] * 64 + pix[0][0]];
            drawLogo(cv, brand, cx, cy, w * K, logoColor, [fc.x * K, fc.y * K, (fc.x + fc.w) * K, (fc.y + fc.h) * K], withText);
        };
        if (where === 'body') {
            const pix = logoPixels(brand, 'body');
            // fermeture éclair ou cordons au milieu : le gros logo irait dessus, on le met sur la poitrine
            let mid = 0;
            for (let y = 22; y < 32; y++) for (const x of [23, 24]) { const j = y * 64 + x; if (comp[j] >= 0 && comp[j] !== main.cells.length && info[comp[j]] !== main) mid++; }
            if (big && mid < 4) put([[23, 24], [24, 24]], 3.6, true); else put(pix, 2.6, false);
        } else if (where === 'leg') put(logoPixels(brand, 'leg'), 2.0, false);
        else if (where === 'cap') put([[11, 9], [12, 9]], 2.6, false);
        else { put([[1, 29], [2, 30]], 2.6, false); put([[25, 61], [26, 62]], 2.6, false); } // côté extérieur des deux chaussures
    }
    return cv.px;
}

module.exports = {render, LOGO_PIX, logoPixels, whereOf, faces, weave, FOLD, material, drawLogo, LOGO};

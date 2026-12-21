// Vêtements redessinés de zéro en 512x512 (format skin, couche de base seulement), d'après leur type :
// coupe (encolure, manches, ourlet, jambes), détails (col, boutons, fermeture, poches, cordons, lacets, semelles) et matière.
// Les autres tailles (256, 128, 64, 32) sont des réductions de celle-ci.
'use strict';
const path = require('path');
const L = require(path.resolve(__dirname, '../../LaPapeterie-Qualite-main/tools/scratch/lib.js'));
const RC = require('./realistic_clothes');
const {Canvas, fbm, hash} = L;

const N = 512, K = N / 64;
const H = s => s == null ? null : typeof s === 'string' ? [parseInt(s.slice(0, 2), 16), parseInt(s.slice(2, 4), 16), parseInt(s.slice(4, 6), 16)] : s;
const mulc = (c, k) => c.map(v => v * k);
const mixc = (a, b, t) => a.map((v, i) => v + (b[i] - v) * t);
const lumc = c => 0.299 * c[0] + 0.587 * c[1] + 0.114 * c[2];
const contrast = c => lumc(c) > 140 ? [30, 30, 34] : [242, 242, 242];

// Détails par vêtement d'origine (les variantes recolorées en héritent)
const ACC = {
    casquette_noire: {}, casquette_rouge: {back: true}, casquette_volta: {visor: '1E1E22'},
    bonnet_gris: {}, bonnet_nordik: {fold: 'E8E8E8'}, bonnet_raye: {stripes: 'F2F2F2'},
    chapeau_feutre: {band: '2A1E14'}, chapeau_paille: {band: '5A3A22', straw: true},
    tshirt_noir: {print: 'retro'}, tshirt_bleu: {pocket: true}, pull_noel: {print: 'noel'},
    chemise_carreaux: {plaid: ['7A1A1D', '1E1E1E']}, chemise_hawai: {floral: ['F2C200', 'F26B6B']},
    robe_fleurie: {floral: ['FFFFFF', 'F8BBD0']}, jupe_fleurie: {floral: ['FFFFFF', 'F8BBD0']}, robe_ete_rivage: {floral: ['FFFFFF', 'E57373']},
    sweat_bordeaux: {strings: 'D9C6A5'}, sweat_volta: {strings: '1E1E22'}, sweat_urbain: {strings: 'F2C200'}, sweat_noir: {zip: true},
    veste_costume: {shirt: 'F4F4F4', tie: 'B71C1C'}, blazer_marine: {shirt: 'DDE6F3'},
    jean_bleu: {belt: '3B2414'}, jean_rivage: {belt: '3B2414'}, chino_beige: {belt: '5A3A22', cuff: true}, chino_lezard: {belt: '5A3A22', cuff: true},
    jean_dechire: {rips: true}, short_jean: {len: 5, cuff: true},
    jogging_gris: {stripe: 'F2F2F2'}, jogging_noir: {stripe: 'C62828'}, jogging_volta: {stripe: 'F2F2F2'}, short_volta: {stripe: 'F2F2F2', len: 5},
    jupe_rouge: {len: 7}, jupe_plissee: {pleats: true}, jupe_jean: {len: 5}, jupe_longue: {len: 10.6},
    baskets_blanches: {sole: 'DADADA', accent: '1E88E5'}, baskets_noires: {sole: 'F4F4F4', laces: 'EDEDED'},
    baskets_montantes: {sole: 'F4F4F4', laces: 'FFFFFF', high: true}, baskets_volta: {sole: 'F4F4F4', accent: '1E1E22', laces: 'F2F2F2'},
    baskets_lezard: {sole: 'E8E8E8', accent: '2E9E4F'}, baskets_volta_noires: {sole: 'F4F4F4', accent: 'F2F2F2', laces: 'F2F2F2'},
    chaussures_cuir: {sole: '1A120C', laces: '18181A'}, mocassins: {sole: '2A1A0E'}, chaussures_ville: {sole: '1A120C', laces: '3A2416'},
    bottes_marron: {sole: '2A1A0E', cuff: '8A5A30'}, rangers: {sole: '0E0E0E', laces: '3A3A3A', top: 5}, bottes_nordik: {sole: '2A1A0E', fur: 'E8E0D0'},
    bottines: {sole: '1E140C', top: 4, laces: '2A1A10'},
    // ensembles « tech » (veste zippée à passepoils en chevron, jogging à découpes) et sweat à bandes d'épaule
    veste_tech_rose: {zip: true, tech: '17171A', strings: false}, veste_tech_noire: {zip: true, tech: '7A7A80', strings: false}, veste_tech_grise: {zip: true, tech: '17171A', strings: false},
    jogging_tech_rose: {tech: '17171A', stripe: null}, jogging_tech_noir: {tech: '7A7A80', stripe: null}, jogging_tech_gris: {tech: '17171A', stripe: null},
    sweat_bandes_marine: {bands: ['E6DCC4', '1A2633'], strings: false, arc: 'RIVAGE'}, sweat_bandes_noir: {bands: ['F2F2F2', '1A1A1C'], strings: false, arc: 'URBAIN'}, robe_tournesol: {sun: true}, bob_tournesol: {sun: true}, crop_top_tournesol: {sun: true}, pantalon_tournesol: {sun: true},
    // ensembles de marque : 3 bandes Adidos, survêtement Le Lézard (liseré), Volta (bande unique large)
    veste_adidos_noir: {zip: true, s3: 'F2F2F2', strings: false}, jogging_adidos_noir: {s3: 'F2F2F2', stripe: null}, baskets_adidos_blanches: {s3: '1E1E22', accent: null},
    veste_lezard_vert: {zip: true, piping: 'F2F2F2', strings: false}, jogging_lezard_vert: {piping: 'F2F2F2', stripe: null},
    veste_volta_noir: {zip: true, wide: 'F2F2F2', strings: false}, jogging_volta_ens_noir: {wide: 'F2F2F2', stripe: null},
};
const LOGO_COLOR = {sweat_volta: '1E1E22', chemise_lin_rivage: '6A8CA8', sweat_urbain: 'F2C200', baskets_volta: '1E1E22'};

function kindOf(root, id, slot) {
    if (slot === 'HEAD') return /^casquette/.test(root) ? 'cap' : /^bonnet/.test(root) ? 'beanie' : /^chapeau/.test(root) ? 'fedora'
        : /^bob/.test(root) ? 'bucket' : /^beret/.test(root) ? 'beret' : /^bandana/.test(root) ? 'bandana' : 'helmet';
    if (slot === 'TOP') {
        if (/^crop_top/.test(id)) return 'crop';
        return /^(tshirt|pull_lezard|pull_noel)/.test(root) ? 'tee' : /^debardeur/.test(root) ? 'tank' : /^(chemise|polo|veste_jean)/.test(root) ? 'shirt'
            : /col_roule/.test(root) ? 'turtle' : /^sweat/.test(root) ? 'hoodie' : /^(veste_costume|blazer)/.test(root) ? 'suit' : /cuir/.test(root) ? 'leather'
                : /^doudoune/.test(root) ? 'puffer' : /^(manteau|parka|impermeable)/.test(root) ? 'coat' : /^robe/.test(root) ? 'dress'
                    : /cardigan/.test(root) ? 'cardigan' : /survet/.test(root) ? 'track' : 'tee';
    }
    if (slot === 'LEGS') return /^jupe/.test(root) ? 'skirt' : 'pants';
    return /^baskets/.test(root) ? 'sneaker' : /^(chaussures|mocassins)/.test(root) ? 'shoe' : /^(bottes|rangers|bottines)/.test(root) ? 'boot'
        : /^(sandales|tongs)/.test(root) ? 'sandal' : /^talons/.test(root) ? 'heel' : 'ballerina';
}

// ------------------------------------------------------------------ motifs (coordonnées skin en unités de 64)
const plaid = (main, c2, c3) => (u, v) => {
    const fu = (u / 2.4) % 1, fv = (v / 2.4) % 1, a = fu < 0.36, b = fv < 0.36, thin = Math.abs(fu - 0.68) < 0.04 || Math.abs(fv - 0.68) < 0.04;
    return a && b ? c3 : a || b ? mixc(main, c2, 0.75) : thin ? mixc(main, c3, 0.5) : main;
};
/** Tournesols imprimés partout : grosses fleurs jaunes à cœur brun, feuilles vertes, sur fond crème. */
const sunflowers = main => (u, v) => {
    const s = 3.1, cx = Math.floor(u / s), cy = Math.floor(v / s);
    let best = main;
    for (let j = -1; j <= 1; j++) for (let i = -1; i <= 1; i++) {
        const fx = (cx + i + 0.25 + 0.5 * hash(cx + i, cy + j, 7)) * s, fy = (cy + j + 0.25 + 0.5 * hash(cx + i, cy + j, 8)) * s;
        const dx = u - fx, dy = v - fy, r = Math.hypot(dx, dy), a = Math.atan2(dy, dx), rot = hash(cx + i, cy + j, 9) * 6;
        if (r < 0.36) return ((u * 9 | 0) + (v * 9 | 0)) % 2 ? [74, 44, 20] : [104, 66, 30];
        if (r < 0.42) return [60, 36, 16];
        const pr = 0.95 * (0.7 + 0.3 * Math.abs(Math.cos((a + rot) * 6)));
        if (r < pr) return r > pr - 0.08 ? [214, 140, 10] : (Math.cos((a + rot) * 12) > 0 ? [250, 196, 28] : [242, 176, 20]);
        const la = rot + 2.2, lx = dx * Math.cos(la) + dy * Math.sin(la), ly = -dx * Math.sin(la) + dy * Math.cos(la);
        if (lx > 0.8 && ((lx - 1.35) / 0.55) ** 2 + (ly / 0.24) ** 2 < 1) best = Math.abs(ly) < 0.03 ? [40, 92, 34] : [62, 128, 48];
    }
    return best;
};
const floral = (main, petal, heart) => (u, v) => {
    const s = 2.2, cx = Math.floor(u / s), cy = Math.floor(v / s);
    for (let j = -1; j <= 1; j++) for (let i = -1; i <= 1; i++) {
        const fx = (cx + i + 0.2 + 0.6 * hash(cx + i, cy + j, 3)) * s, fy = (cy + j + 0.2 + 0.6 * hash(cx + i, cy + j, 4)) * s;
        const dx = u - fx, dy = v - fy, r = Math.hypot(dx, dy), a = Math.atan2(dy, dx) + hash(cx + i, cy + j, 5) * 6;
        if (r < 0.18) return heart;
        if (r < 0.55 * (0.62 + 0.38 * Math.abs(Math.cos(a * 2.5)))) return petal;
    }
    return main;
};

// ------------------------------------------------------------------ peintres par emplacement
// Chaque peintre reçoit la face (part, f, w, h), la position locale lx, ly (unités 64) et renvoie
// null (rien : on voit la peau), une couleur [r,g,b], ou {c, m} avec une matière propre (m : rubber, metal, flat, rib).
function topPainter(kind, o) {
    const m = o.main, dk = k => mulc(m, k);
    const long = {tee: 4, crop: 3.2, tank: 0, shirt: 12, turtle: 12, hoodie: 12, suit: 12, leather: 12, puffer: 12, coat: 12, dress: 0, cardigan: 12, track: 12}[kind];
    const sleeve = o.sleeve ?? long, bodyLen = kind === 'crop' ? 7.4 : 12;
    const rib = ['hoodie', 'turtle', 'cardigan', 'track', 'puffer'].includes(kind) || o.knit;
    const strap = kind === 'tank' || kind === 'dress';
    return ({part, f, w, h}, lx, ly, u, v) => {
        let c = o.pattern ? o.pattern(u, v) : m;
        const T = o.tech && H(o.tech);
        if (part === 'body') {
            if (T && (f === 'F' || f === 'B') && ly > 11.55) return {c: T, m: 'flat'};
            if (T && f === 'F') {
                const cx0 = lx - w / 2, ax0 = Math.abs(cx0);
                if (ax0 < 0.14) return {c: T, m: 'flat'};                                  // bande de la fermeture
                if (Math.abs(ly - (4.4 + (4 - ax0) * 0.42)) < 0.12 && ax0 > 0.14) return {c: T, m: 'flat'}; // chevron poitrine
                if (lx > 0.7 && lx < 2.4 && Math.abs(ly - 3.1) < 0.07) return {c: T, m: 'flat'}; // zip de poche poitrine
            }
            if (T && (f === 'R' || f === 'L') && Math.abs(lx - 2) < 0.08) return {c: T, m: 'flat'}; // couture de côté passepoilée
            if (f === 'BOT') return bodyLen >= 12 ? dk(0.8) : null;
            if (ly > bodyLen) return null;
            const cx = lx - w / 2, ax = Math.abs(cx);
            if (f === 'T') {
                if (strap && !(Math.abs(ax - 2.1) < 0.55)) return null;
                return c;
            }
            if (f === 'F' || f === 'B') {
                const front = f === 'F';
                // encolure
                if (strap) { if (ly < 1.6 && Math.abs(ax - 2.1) > 0.55) return null; if (front ? (cx / 2.2) ** 2 + (ly / 2.4) ** 2 < 1 : (cx / 2.2) ** 2 + (ly / 1.2) ** 2 < 1) return null; }
                else if (kind === 'turtle') { if (ly < 1.3) return {c: mulc(c, 1.02 - 0.12 * Math.max(0, ly - 1.0) / 0.3), m: 'rib'}; }
                else if (front && (kind === 'shirt' || kind === 'cardigan' || kind === 'suit' || kind === 'leather' || kind === 'coat')) {
                    const depth = kind === 'suit' ? 6.2 : kind === 'cardigan' ? 4.5 : kind === 'shirt' ? 1.8 : kind === 'coat' ? 2.2 : 3;
                    const vw = kind === 'suit' ? 0.52 : 0.6;
                    if (ly < depth && ax < (depth - ly) * vw) {
                        if (kind === 'suit') { // chemise et cravate
                            if (o.tie && ax < 0.3 + ly * 0.05 && ly > 0.25) return {c: mulc(o.tie, ly < 0.9 ? 0.85 : 1 - 0.1 * ((lx * 4 + ly * 3) % 1 < 0.3)), m: 'flat'};
                            return {c: mulc(o.shirt, ax < 0.1 ? 0.85 : 1), m: 'flat'};
                        }
                        if (kind === 'shirt') return ly < 0.25 ? null : null;
                        return null;
                    }
                    // revers (veste) / bord de l'encolure
                    if (ly < depth + 0.2 && ax < (depth + 0.6 - ly) * vw + 0.55 && (kind === 'suit' || kind === 'leather' || kind === 'coat')) return mulc(c, ax < (depth - ly) * vw + 0.15 ? 0.7 : 1.1);
                } else if (front && kind === 'tee' && o.vneck) { if (ly < 2.6 && ax < (2.6 - ly) * 0.6) return null; }
                else if ((cx / 1.9) ** 2 + ((ly + 0.3) / (front ? 1.4 : 0.9)) ** 2 < 1) return null;
                else if ((cx / 2.25) ** 2 + ((ly + 0.3) / (front ? 1.75 : 1.25)) ** 2 < 1) return {c: mulc(c, 0.9), m: 'rib'}; // bord-côte du col
                // col de chemise / polo
                if (kind === 'shirt' && ly < 1.7 && ax > 0.1 && ax < 2.5 && ly < 1.75 - (ax - 0.1) * 0.25) return mulc(c, front ? 1.08 - 0.25 * (ly > 1.5) : 1.02);
                if (front) {
                    // patte de boutonnage et boutons
                    const placket = kind === 'shirt' ? (o.polo ? 4 : 12) : kind === 'cardigan' ? 12 : kind === 'coat' ? 12 : 0;
                    if (placket && ly < placket && ax < 0.42) {
                        const by = (ly - 2.4) / 1.9;
                        if (by > -0.3 && Math.abs(by - Math.round(by)) * 1.9 < 0.25 && ax < 0.25) return {c: o.button || mulc(c, lumc(c) > 150 ? 0.82 : 1.5), m: 'flat'};
                        return mulc(c, ax > 0.36 ? 0.78 : 1.02);
                    }
                    if (kind === 'coat' && Math.abs(ax - 1.6) < 0.25 && [3, 5.5, 8].some(y => Math.abs(ly - y) < 0.25)) return {c: o.button || dk(0.45), m: 'flat'};
                    if (kind === 'suit' && ax < 0.25 && [7, 9.2].some(y => Math.abs(ly - y) < 0.25)) return {c: dk(0.5), m: 'flat'};
                    // fermeture éclair
                    if ((kind === 'puffer' || kind === 'track' || o.zip || kind === 'leather') && Math.abs(cx - (kind === 'leather' ? 0.9 - ly * 0.08 : 0)) < 0.16) return {c: ((ly * 9) | 0) % 2 ? [170, 170, 176] : [90, 90, 96], m: 'metal'};
                    // poche kangourou
                    if (kind === 'hoodie' && ly > 7.2 && ly < 10.6 && ax < 2.6 - (10.6 - ly) * 0.25) return mulc(c, Math.abs(ax - (2.6 - (10.6 - ly) * 0.25)) < 0.15 || ly < 7.4 ? 0.8 : 0.97);
                    // cordons de capuche
                    if (kind === 'hoodie' && o.strings !== false && Math.abs(ax - 0.9) < 0.12 && ly < 4.2) return {c: ly > 3.8 ? [200, 200, 205] : o.strings || mixc(c, [255, 255, 255], 0.25), m: 'flat'};
                    // poche de poitrine
                    if (o.pocket && lx > 5 && lx < 7.2 && ly > 2.6 && ly < 5) return mulc(c, ly < 2.8 || lx < 5.15 || lx > 7.05 || ly > 4.85 ? 0.8 : 1);
                }
                // capuche rabattue dans le dos
                if (!front && kind === 'hoodie' && ly < 3.2) return mulc(c, 0.9 - 0.15 * Math.max(0, 1 - Math.abs(ly - 3) * 3));
            }
            if ((f === 'R' || f === 'L') && strap && ly < 1.6) return null;
            // matelassage
            if (kind === 'puffer') { const t = ((ly - 0.4) / 3.2) % 1; c = mulc(c, 0.8 + 0.3 * Math.sin(Math.max(0, t) * Math.PI)); }
            // ourlet / bord-côte du bas
            if (ly > bodyLen - (rib ? 1 : 0.4)) return rib ? {c: mulc(c, 0.92), m: 'rib'} : mulc(c, ly > bodyLen - 0.1 ? 0.8 : 0.95);
            return c;
        }
        // bras
        if (!/arm/.test(part) || f === 'BOT') return null;
        if (sleeve <= 0) return null;
        if (f === 'T') return c;
        if (ly > sleeve) return null;
        if (sleeve < 12 && ly > sleeve - (o.rolled ? 1.2 : 0.4)) return o.rolled ? mulc(c, 1.08 - 0.15 * ((ly * 4) % 1 < 0.2)) : mulc(c, 0.88);
        if (sleeve >= 12 && ly > 11) return rib ? {c: mulc(c, 0.92), m: 'rib'} : mulc(c, ly < 11.15 ? 0.75 : 0.97);
        const outer = (part === 'rarm') === (f === 'R');
        if (T && ly > 11.5) return {c: T, m: 'flat'};
        if (o.bands && f !== 'BOT' && f !== (part === 'rarm' ? 'L' : 'R')) { // deux bandes claires, liseré foncé au milieu, de l'épaule au poignet
            const d = Math.abs(lx - 2), B = o.bands.map(H);
            if (d < 0.18) return {c: B[1], m: 'flat'};
            if (d < 1.15) return {c: mulc(B[0], 0.97 + 0.03 * Math.sin(ly * 3)), m: 'rib'};
            if (d < 1.32) return {c: B[1], m: 'flat'};
        }
        if (o.s3 && outer && [0.85, 2, 3.15].some(p => Math.abs(lx - p) < 0.3)) return {c: H(o.s3), m: 'flat'};
        if (o.piping && outer && Math.abs(lx - 2) < 0.12) return {c: H(o.piping), m: 'flat'};
        if (o.wide && outer && Math.abs(lx - 2) < 0.7) return {c: Math.abs(lx - 2) > 0.55 ? mulc(H(o.wide), 0.85) : H(o.wide), m: 'flat'};
        if (kind === 'track' && outer && (Math.abs(lx - 1.3) < 0.22 || Math.abs(lx - 2.5) < 0.22)) return {c: o.stripe || contrast(m), m: 'flat'};
        if (kind === 'puffer') { const t = ((ly - 0.4) / 3.2) % 1; return mulc(c, 0.8 + 0.3 * Math.sin(Math.max(0, t) * Math.PI)); }
        return c;
    };
}

function legsPainter(kind, o) {
    const m = o.main, len = o.len ?? (kind === 'skirt' ? 6.3 : 12), denim = /jean/.test(o.root);
    return ({part, f, w, h}, lx, ly, u, v) => {
        let c = o.pattern ? o.pattern(u, v) : m;
        if (!/leg/.test(part)) return null;
        if (f === 'BOT') return null;
        if (f === 'T') return c;
        if (ly > len) return null;
        const right = part === 'rleg', inner = (right && f === 'L') || (!right && f === 'R'), outer = (right && f === 'R') || (!right && f === 'L');
        const innerX = right ? w : 0, outerX = right ? 0 : w;
        // ceinture ou bande de taille
        if (ly < 0.85) {
            if (o.belt && ly > 0.1 && ly < 0.75) return {c: H(o.belt), m: 'leather'};
            if (f === 'F' && Math.abs(lx - (right ? 1 : 3)) < 0.18) return mulc(c, 0.85); // passant
            return {c: mulc(c, 0.92), m: kind === 'pants' && /jogging|legging|short_volta/.test(o.root) ? 'rib' : undefined};
        }
        if (ly < 0.95) return mulc(c, 0.75);
        if (kind === 'skirt') {
            if (ly > len - 0.35) return mulc(c, 0.85);
            return o.pleats ? mulc(c, 0.85 + 0.2 * Math.abs(Math.sin((lx + (f === 'F' ? 0 : 2)) * Math.PI * 1.2))) : c;
        }
        // bas : revers ou bord-côte
        if (ly > len - 0.6 && (o.cuff || /jogging/.test(o.root))) return /jogging/.test(o.root) ? {c: mulc(c, 0.9), m: 'rib'} : mulc(c, ly < len - 0.5 ? 0.75 : 1.05);
        if (ly > len - 0.12) return mulc(c, 0.8);
        if (o.tech) { // découpes : genou incurvé devant, empiècement de cuisse sur le côté
            if (f === 'F' && Math.abs(ly - (6.4 - 0.5 * Math.sin(lx * 0.8))) < 0.08) return mulc(c, 0.74);
            if (outer && Math.abs(lx - (1.2 + ly * 0.12)) < 0.07 && ly < 6.4) return mulc(c, 0.76);
            if (outer && lx > 0.7 && lx < 2.4 && Math.abs(ly - 2.2) < 0.06) return {c: H(o.tech), m: 'flat'}; // zip de poche
        }
        if (o.s3 && outer && [0.85, 2, 3.15].some(p => Math.abs(lx - p) < 0.3)) return {c: H(o.s3), m: 'flat'};
        if (o.piping && outer && Math.abs(lx - 2) < 0.12) return {c: H(o.piping), m: 'flat'};
        if (o.wide && outer && Math.abs(lx - 2) < 0.7) return {c: Math.abs(lx - 2) > 0.55 ? mulc(H(o.wide), 0.85) : H(o.wide), m: 'flat'};
        // bandes du jogging
        if (o.stripe && outer && (Math.abs(lx - 1.4) < 0.24 || Math.abs(lx - 2.6) < 0.24)) return {c: H(o.stripe), m: 'flat'};
        if (f === 'F') {
            // braguette (jambe gauche, près du centre) et poches avant en arc
            if (!right && ly < 3.4 && Math.abs(lx - 0.75) < 0.06) return denim ? {c: [200, 146, 70], m: 'flat'} : mulc(c, 0.75);
            if (Math.abs(lx - innerX) < 0.1) return mulc(c, 0.75);
            const r = Math.hypot(lx - outerX, ly - 0.95);
            if (Math.abs(r - 1.7) < 0.08 && ly > 0.95) return denim ? {c: [200, 146, 70], m: 'flat'} : mulc(c, 0.72);
            // jean déchiré : fils blancs sur les genoux
            if (o.rips && ((lx - 2) / 1.3) ** 2 + ((ly - 5.6) / 0.8) ** 2 < 1) return ((ly * 10) | 0) % 2 ? {c: [236, 232, 220], m: 'flat'} : null;
        }
        if (f === 'B' && lx > 0.6 && lx < 3.4 && ly > 1.6 && ly < 4.2) { // poches arrière
            const edge = lx < 0.75 || lx > 3.25 || ly < 1.75 || ly > 4.05;
            return edge ? (denim ? {c: [200, 146, 70], m: 'flat'} : mulc(c, 0.75)) : mulc(c, 0.96);
        }
        if (outer && /cargo/.test(o.root) && lx > 0.4 && lx < 3.6 && ly > 4.5 && ly < 7.6) return mulc(c, ly < 5.3 ? 0.85 : lx < 0.55 || lx > 3.45 || ly > 7.45 ? 0.75 : 1.03);
        if ((outer || inner) && Math.abs(lx - 2) < 0.07) return denim ? {c: [200, 146, 70], m: 'flat'} : mulc(c, 0.82); // couture de côté
        return c;
    };
}

function feetPainter(kind, o) {
    const m = o.main, sole = H(o.sole) || (kind === 'sneaker' ? [244, 244, 244] : [28, 20, 14]);
    const top = kind === 'sneaker' ? (o.high ? 6 : 9.3) : kind === 'shoe' ? 10.1 : kind === 'boot' ? (o.top ?? 6) : kind === 'heel' ? 10.4 : kind === 'ballerina' ? 10.5 : 11.3;
    const soleY = kind === 'sneaker' ? 10.95 : kind === 'boot' ? 11.2 : kind === 'heel' || kind === 'ballerina' ? 11.7 : 11.45;
    const leather = kind !== 'sneaker' && kind !== 'sandal';
    return ({part, f, w, h}, lx, ly) => {
        if (!/leg/.test(part)) return null;
        if (f === 'T') return null;
        const right = part === 'rleg', outer = (right && f === 'R') || (!right && f === 'L');
        if (f === 'BOT') return {c: mulc(sole, ((lx * 3 + ly * 3) % 1 < 0.25) ? 0.7 : 0.95), m: 'rubber'}; // semelle crantée
        if (ly > soleY) return {c: mulc(sole, ly < soleY + 0.12 ? 0.8 : 1), m: 'rubber'};
        if (kind === 'sandal') {
            if (f === 'F' && (o.flip ? Math.abs(Math.abs(lx - 2) - (ly - 10) * 0.9) < 0.25 && ly > 10 : ly > 10.3 && ly < 10.9)) return {c: m, m: 'rubber'};
            return (f === 'R' || f === 'L') && ly > 10.4 && ly < 10.9 && !o.flip ? {c: m, m: 'leather'} : null;
        }
        // hauteur de la tige : plus basse sur les côtés pour escarpins et ballerines, échancrure de cheville pour les baskets basses
        let t = top;
        if (kind === 'heel' || kind === 'ballerina') t = f === 'F' ? top + 0.25 * Math.abs(lx - 2) ** 1.5 : f === 'B' ? top : top + 0.6;
        if (kind === 'sneaker' && !o.high && (f === 'R' || f === 'L')) t = top + 0.5 * Math.sin(lx / w * Math.PI) * (f === 'R' ? 1 : 1);
        if (ly < t) return null;
        let c = m;
        // bord fourré / revers de botte
        if (o.fur && ly < t + 1.3) return {c: mulc(H(o.fur), 0.85 + 0.25 * fbm(lx * 6, ly * 6, 3, 2)), m: 'flat'};
        if (o.cuff && ly < t + 1) return mulc(H(o.cuff), ly < t + 0.15 ? 0.75 : 1);
        if (ly < t + 0.2) return mulc(c, kind === 'sneaker' ? 0.7 : 0.8); // col rembourré
        if (f === 'F') {
            // lacets sur le cou-de-pied
            const lace = o.laces ? H(o.laces) : kind === 'sneaker' ? mixc(c, [255, 255, 255], 0.8) : null;
            const laceTop = t + 0.3, laceBot = kind === 'boot' ? 10.2 : 10.4;
            if (lace && ly > laceTop && ly < laceBot && Math.abs(lx - 2) < 0.95) {
                const k = ((ly - laceTop) / 0.45) % 1;
                if (Math.abs(lx - 2) > 0.8) return {c: [60, 60, 64], m: 'metal'}; // œillets
                if (Math.abs(Math.abs(lx - 2) - (k - 0.5) * 1.6) < 0.18) return {c: lace, m: 'flat'};
                return mulc(c, 0.75); // languette
            }
            if (kind === 'sneaker' && ly > 10.2) return {c: mixc(sole, c, 0.15), m: 'rubber'}; // bout renforcé
            if (kind === 'shoe' && !o.laces && ly > t + 0.3 && ly < t + 1.2 && Math.abs(lx - 2) < 1.2) return mulc(c, Math.abs(Math.abs(lx - 2) - 1.1) < 0.08 || Math.abs(ly - t - 0.35) < 0.06 ? 0.65 : 1.04); // mocassin
            if (leather && ly > 10.4) c = mulc(c, 1 + 0.35 * Math.max(0, 1 - Math.hypot(lx - 1.6, ly - 10.9) / 0.9)); // cuir ciré
        }
        if (f === 'B' && kind === 'sneaker') return mulc(H(o.accent) || c, ly > 10 ? 1 : 0.95);
        if (kind === 'sneaker' && o.s3 && (f === 'R' || f === 'L') && ly > 8.6 && ly < 11.2) { // trois bandes obliques
            const q = (lx - 1.0) + (ly - 8.6) * 0.55;
            if (lx > 0.9 && lx < 3.3 && [0.2, 0.75, 1.3].some(p => Math.abs(q - p) < 0.13)) return {c: H(o.s3), m: 'leather'};
        }
        if (outer && kind === 'sneaker' && o.accent) { // bande décorative sur le côté extérieur
            const d = Math.abs((ly - 10.2) - (lx - 2) * -0.3);
            if (d < 0.32 && lx > 0.5 && lx < 3.6) return {c: H(o.accent), m: 'leather'};
        }
        return leather ? {c, m: 'leather'} : c;
    };
}

function headPainter(kind, o) {
    const m = o.main;
    return ({part, f, w}, lx, ly) => {
        if (part !== 'head') return null;
        if (f === 'BOT') return null;
        const cx = lx - w / 2;
        if (f === 'T') {
            if (kind === 'cap') return Math.hypot(cx, ly - 4) < 0.4 ? mulc(m, 0.8) : (Math.abs(cx) < 0.06 || Math.abs(ly - 4) < 0.06 || Math.abs(Math.abs(cx) - Math.abs(ly - 4)) < 0.08) ? mulc(m, 0.75) : m;
            if (kind === 'fedora') return Math.abs(cx) < 0.5 ? mulc(m, 0.75) : o.straw ? straw(m, lx, ly) : m;
            if (kind === 'beanie' && o.stripes) return m;
            return o.straw ? straw(m, lx, ly) : kind === 'bandana' ? paisley(m, lx, ly) : m;
        }
        const depth = {cap: 2.9, beanie: 3.7, fedora: 2.7, bucket: 2.9, beret: 1, helmet: 2.9, bandana: 2.5}[kind];
        if (ly > depth) return null;
        let c = o.pattern ? o.pattern(lx * 1.6 + (f === 'F' ? 0 : 7), ly * 1.6) : o.straw ? straw(m, lx, ly) : kind === 'bandana' ? paisley(m, lx, ly) : m;
        if (kind === 'beanie') {
            if (o.stripes) c = ((ly / 0.7) | 0) % 2 ? H(o.stripes) : m;
            if (ly > 2.3) return {c: o.fold ? H(o.fold) : mulc(c, 1.06), m: 'rib'};
            return {c, m: 'knit'};
        }
        if (kind === 'cap') {
            if (o.back && f === 'F' && Math.abs(cx) < 1.1 && ly > 1.7) return Math.abs(ly - 2.1) < 0.2 ? mulc(m, 0.6) : null; // ouverture réglable
            if (ly > depth - 0.3) return mulc(c, 0.75);
            if ((f === 'R' || f === 'L') && Math.abs(lx - 4) < 0.06) return mulc(c, 0.8);
            if (f === 'R' || f === 'L') if (Math.hypot(lx - 4, ly - 1.4) < 0.18) return {c: [80, 80, 84], m: 'metal'}; // œillet d'aération
        }
        if ((kind === 'fedora') && ly > 1.9) return {c: H(o.band), m: 'flat'};
        if (kind === 'bucket' && [0.9, 1.8].some(y => Math.abs(ly - y) < 0.05)) return mulc(c, 0.75);
        if (kind === 'helmet') return {c: mulc(c, ly > depth - 0.25 ? 0.8 : 1), m: 'plastic'};
        if (kind === 'bandana' && f === 'B' && Math.hypot(cx, ly - 2) < 0.7) return mulc(c, 0.75); // nœud
        return c;
    };
}
function straw(m, lx, ly) { const k = (((lx * 3) | 0) + ((ly * 3) | 0)) % 2; return mulc(m, (k ? 1.06 : 0.9) + (hash(lx * 24 | 0, ly * 24 | 0, 2) - 0.5) * 0.1); }
function paisley(m, lx, ly) { const d = Math.hypot(((lx + 0.6) % 1.6) - 0.8, ((ly + ((lx / 1.6) | 0) * 0.5) % 1.2) - 0.6); return d < 0.18 ? [240, 240, 240] : Math.abs(d - 0.38) < 0.05 ? mulc(m, 0.55) : m; }

// ------------------------------------------------------------------ rendu
const MAT = {rib: 'knit', rubber: 'sneaker', metal: 'plastic', leather: 'leather', plastic: 'plastic', knit: 'knit'};

/**
 * @param e    {id, slot, brand} du catalogue ; root = vêtement d'origine (sans recoloration)
 * @param main couleur principale [r,g,b] ; logo = couleur du logo ou null
 */
function render({id, root, slot, brand, chain}, main, logo, slim, opt = {}) {
    const o = Object.assign({}, ...(chain || [root, id]).map(k => ACC[k] || {}), {main, root}); // détails hérités de toute la lignée
    if (o.plaid) o.pattern = plaid(main, H(o.plaid[0]), H(o.plaid[1]));
    if (o.floral) o.pattern = floral(main, H(o.floral[0]), H(o.floral[1]));
    if (o.sun) o.pattern = sunflowers(main);
    if (!module.exports.noAuto) for (const k of ['s3', 'piping', 'wide']) if (o[k] && Math.abs(lumc(H(o[k])) - lumc(main)) < 70) o[k] = contrast(main); // bandes toujours visibles
    if (/^polo/.test(root)) o.polo = true, o.sleeve = 4;
    if (/chemise_jean|chemise_lin/.test(root)) o.sleeve = 8, o.rolled = true;
    if (/chemise_hawai/.test(root)) o.sleeve = 4;
    if (/^pull_/.test(root)) o.sleeve = 12, o.knit = true;
    if (root === 'veste_jean') o.pocket = true;
    if (/^jogging|legging/.test(root)) o.cuff = true;
    if (root === 'tongs') o.flip = true;
    for (const k of ['shirt', 'tie', 'strings', 'button']) if (o[k]) o[k] = H(o[k]);
    const kind = kindOf(root, id, slot);
    const P = slot === 'HEAD' ? headPainter(kind, o) : slot === 'TOP' ? topPainter(kind, o) : slot === 'LEGS' ? legsPainter(kind, o) : feetPainter(kind, o);
    const map = RC.faces(slim), base = RC.material(root), seed = [...id].reduce((a, c) => a * 31 + c.charCodeAt(0) | 0, 7) & 0xffff;
    const cv = new Canvas(N, N), info = opt.flat ? new Array(N * N) : null;
    cv.fill((X, Y) => {
        const u = X / K, v = Y / K, fc = map[(v | 0) * 64 + (u | 0)];
        if (!fc) return null;
        const lx = u - fc.x, ly = v - fc.y;
        let r = P(fc, lx, ly, u, v);
        if (!r) return null;
        let col = r.c || r, mat = r.m ? MAT[r.m] : base;
        if (info) { info[(Y | 0) * N + (X | 0)] = {fc, lx, ly, m: r.m || null, mat, kind: r.m || base}; return [col[0], col[1], col[2], 255]; }
        let k = r.m === 'flat' ? 1 + (hash(X | 0, Y | 0, seed) - 0.5) * 0.04 : RC.weave(mat, X | 0, Y | 0, seed);
        if (r.m === 'rib') k *= 1 + 0.12 * Math.cos(lx * Math.PI * 2 * 2.5);
        if (r.m === 'metal') k *= 1.1 - 0.25 * ((ly * 9) % 1);
        if (fc.f !== 'T' && fc.f !== 'BOT') {
            const amp = r.m ? 0.05 : RC.FOLD[mat] || 0.15;
            k *= 1 + amp * (fbm(lx * 0.8 + fc.i * 3.1, ly * 0.22, seed + 1, 3) - 0.5) * 2;                       // plis verticaux
            if (/arm|leg/.test(fc.part) && slot !== 'FEET') k *= 1 - amp * 0.9 * Math.exp(-(((ly - 6) / 0.7) ** 2)) * (0.6 + 0.4 * Math.sin(lx * 4 + fc.i)); // coude, genou
            if (fc.part === 'body' && slot === 'TOP') k *= 1 - amp * 0.6 * Math.exp(-(((ly - 9) / 1.2) ** 2)) * (0.5 + 0.5 * Math.sin(lx * 3)); // taille
            k *= 1.04 - 0.08 * ly / fc.h;                                                                        // lumière d'en haut
            const edge = Math.min(lx, fc.w - lx);
            if (edge < 0.12) k *= 0.88 + edge;                                                                   // arêtes
        } else if (fc.f === 'BOT') k *= 0.8;
        return [col[0] * k, col[1] * k, col[2] * k, 255];
    });
    // logos
    if (brand && RC.LOGO[brand]) {
        const lc = logo || H(LOGO_COLOR[root]) || contrast(main), put = (cx, cy, w, clip, txt) => RC.drawLogo(cv, brand, cx * K, cy * K, w * K, lc, clip.map(x => x * K), txt);
        if (slot === 'TOP') {
            const kind = kindOf(root, id, slot);
            if (/hoodie|puffer/.test(kind) && !o.zip) put(24, 24.6, 3.4, [20, 20, 28, 32], true);
            else put(25.7, 23.2, 1.9, [20, 20, 28, 32], false);
        } else if (slot === 'LEGS') put(6.4, 22.6, 1.6, [4, 20, 8, 32], false);
        else if (slot === 'FEET') { put(2.1, 30.3, 1.7, [0, 20, 4, 32], false); put(26, 62.3, 1.7, [24, 52, 28, 64], false); }
        else put(12, 9.4, 2.4, [8, 8, 16, 16], false);
    }
    // impressions
    const print = o.print, P0 = slot === 'HEAD' ? [12, 9.6] : [24, 25];
    if (print === 'sunflower') {
        const [cx, cy] = P0, s = slot === 'HEAD' ? 0.8 : 1.4;
        for (let i = 0; i < 14; i++) { const a = i / 14 * Math.PI * 2; cv.shape(L.sd.circle((cx + Math.cos(a) * 1.0 * s) * K, (cy + Math.sin(a) * 1.0 * s) * K, 0.55 * s * K), () => i % 2 ? [242, 170, 20] : [250, 200, 40], {bevel: 2}); }
        cv.shape(L.sd.circle(cx * K, cy * K, 0.75 * s * K), (x, y) => mulc([90, 58, 26], 0.8 + 0.4 * hash(x | 0, y | 0, 1)), {bevel: 3});
    } else if (print === 'retro') {
        const cols = [[229, 57, 53], [255, 179, 0], [255, 255, 255], [30, 136, 229], [67, 160, 71]];
        cv.shape(L.sd.circle(24 * K, 25 * K, 2 * K), (x, y) => cols[Math.max(0, Math.min(4, Math.floor((y / K - 23) / 0.8)))], {});
    }
    if (o.arc) { // mot-marque en arc et médaillon, comme les sweats streetwear
        const B = H(o.bands ? o.bands[0] : 'F2F2F2'), str = o.arc, n = str.length, sz = 1.25;
        for (let i = 0; i < n; i++) { const t = (i - (n - 1) / 2) / ((n - 1) / 2 || 1), x = 24 + t * 3.0, y = 23.6 - 0.55 * Math.cos(t * 1.2); L.text(cv, str[i], x * K, y * K, sz * K, B, {weight: 0.2}); }
        cv.shape(L.sd.ring(24 * K, 26.4 * K, 0.95 * K, 1.12 * K), () => B, {bevel: 1});
        for (const k of [0, 1, 2]) cv.shape(L.sd.seg((23.35 + k * 0.1) * K, (26.9 - k * 0.32) * K, (24.7 - k * 0.1) * K, (25.85 + k * 0.1) * K, 0.07 * K), () => B, {});
    }
    if (print === 'noel') {
        cv.shape(L.sd.poly([[24 * K, 22 * K], [26.2 * K, 27.4 * K], [21.8 * K, 27.4 * K]]), () => [46, 125, 50], {bevel: 2});
        cv.shape(L.sd.rect(23.6 * K, 27.4 * K, 24.4 * K, 28.3 * K), () => [93, 64, 55], {});
        cv.shape(L.sd.circle(24 * K, 22 * K, 0.4 * K), () => [242, 194, 0], {});
        cv.fill((X, Y) => { const v = Y / K; return (v > 29.8 && v < 30.6 && ((X / K * 2) | 0) % 2) ? [240, 240, 240, 255] : null; }, 20 * K, 29.8 * K, 28 * K, 30.6 * K);
    }
    return info ? {px: cv.px, info, o, kind: kindOf(root, id, slot)} : cv.px;
}

module.exports = {render, kindOf};

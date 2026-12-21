// Génère les modèles des présentoirs raccordables, du portant 1,5 bloc, de l'étal à paniers,
// de la caisse automatique et du frigo ouvert, plus les textures 64x64 des nouveaux blocs.
// Usage : node tools/GenMagasin.js  (depuis la racine du projet)
const fs = require('fs');
const path = require('path');
const zlib = require('zlib');

const ROOT = path.join(__dirname, '..', 'src', 'main', 'resources', 'assets', 'lapapeterie_economie');
const MODELS = path.join(ROOT, 'models', 'block');
const STATES = path.join(ROOT, 'blockstates');
const TEX = path.join(ROOT, 'textures', 'block');
const NS = 'lapapeterie_economie';
const FACINGS = { north: 0, east: 90, south: 180, west: 270 };

const read = (name) => JSON.parse(fs.readFileSync(path.join(MODELS, name + '.json'), 'utf8'));
const write = (dir, name, obj) => fs.writeFileSync(path.join(dir, name + '.json'), JSON.stringify(obj));
const model = (src, elements) => ({ ...src, elements });

// ---------------------------------------------------------------- PNG
function png(w, h, rgba) {
  const crcTable = [];
  for (let n = 0; n < 256; n++) { let c = n; for (let k = 0; k < 8; k++) c = c & 1 ? 0xedb88320 ^ (c >>> 1) : c >>> 1; crcTable[n] = c >>> 0; }
  const crc = (buf) => { let c = 0xffffffff; for (const b of buf) c = crcTable[(c ^ b) & 0xff] ^ (c >>> 8); return (c ^ 0xffffffff) >>> 0; };
  const chunk = (type, data) => { const len = Buffer.alloc(4); len.writeUInt32BE(data.length); const td = Buffer.concat([Buffer.from(type), data]); const c = Buffer.alloc(4); c.writeUInt32BE(crc(td)); return Buffer.concat([len, td, c]); };
  const ihdr = Buffer.alloc(13); ihdr.writeUInt32BE(w, 0); ihdr.writeUInt32BE(h, 4); ihdr[8] = 8; ihdr[9] = 6;
  const raw = Buffer.alloc((w * 4 + 1) * h);
  for (let y = 0; y < h; y++) { raw[y * (w * 4 + 1)] = 0; rgba.copy(raw, y * (w * 4 + 1) + 1, y * w * 4, (y + 1) * w * 4); }
  return Buffer.concat([Buffer.from([137, 80, 78, 71, 13, 10, 26, 10]), chunk('IHDR', ihdr), chunk('IDAT', zlib.deflateSync(raw)), chunk('IEND', Buffer.alloc(0))]);
}

/** Texture 64x64 faite de 16 zones de 16x16 px ; paint(zone, x, y) renvoie [r,g,b]. */
function texture(name, zones) {
  const buf = Buffer.alloc(64 * 64 * 4);
  for (let y = 0; y < 64; y++) for (let x = 0; x < 64; x++) {
    const z = Math.floor(y / 16) * 4 + Math.floor(x / 16);
    const f = zones[z];
    const [r, g, b] = f ? f(x % 16, y % 16) : [255, 0, 255];
    const i = (y * 64 + x) * 4;
    buf[i] = r; buf[i + 1] = g; buf[i + 2] = b; buf[i + 3] = 255;
  }
  fs.writeFileSync(path.join(TEX, name + '.png'), png(64, 64, buf));
}
const noise = (x, y, s = 1) => { const n = Math.sin(x * 12.9898 + y * 78.233 + s * 37.7) * 43758.5453; return n - Math.floor(n); };
const shade = (c, f) => c.map((v) => Math.max(0, Math.min(255, Math.round(v * f))));
const flat = (c, var_ = 0.06) => (x, y) => shade(c, 1 - var_ + noise(x, y) * var_ * 2);
const border = (inner, edge) => (x, y) => (x === 0 || y === 0 || x === 15 || y === 15 ? edge(x, y) : inner(x, y));

/** Éléments construits par zone de texture : [nom, from, to, zone]. */
function build(texName, list) {
  return list.map(([name, from, to, zone]) => {
    const u = (zone % 4) * 4, v = Math.floor(zone / 4) * 4;
    const uv = [u + 0.25, v + 0.25, u + 3.75, v + 3.75];
    const faces = {};
    for (const f of ['north', 'east', 'south', 'west', 'up', 'down']) faces[f] = { uv, texture: '#0' };
    return { name, from, to, faces };
  });
}
const base = (tex, extra = {}) => ({ format_version: '1.21.11', texture_size: [64, 64], textures: { 0: `${NS}:block/${tex}`, particle: `${NS}:block/${tex}` }, ...extra });

// ------------------------------------------------- Présentoirs raccordables
/** Côté gauche (x bas) / droit (x haut) : montants retirés quand un voisin identique est collé. */
const isLeft = (e) => e.from[0] <= 0.01 && e.to[0] <= 1.6;
const isRight = (e) => e.to[0] >= 15.99 && e.from[0] >= 14.4;

function split(name, src) {
  const core = src.elements.filter((e) => !isLeft(e) && !isRight(e));
  const left = src.elements.filter(isLeft);
  const right = src.elements.filter(isRight);
  // Raccords : prolonge planches et panneaux jusqu'au bord quand on est collé au voisin
  const joinL = core.filter((e) => e.from[0] > 0.01 && e.from[0] <= 1.6).map((e) => ({ ...e, name: e.name + '_raccord', from: [0, e.from[1], e.from[2]], to: [e.from[0], e.to[1], e.to[2]] }));
  const joinR = core.filter((e) => e.to[0] < 15.99 && e.to[0] >= 14.4).map((e) => ({ ...e, name: e.name + '_raccord', from: [e.to[0], e.from[1], e.from[2]], to: [16, e.to[1], e.to[2]] }));
  write(MODELS, name, model(src, core));
  write(MODELS, name + '_gauche', model(src, left));
  write(MODELS, name + '_droite', model(src, right));
  write(MODELS, name + '_raccord_gauche', model(src, joinL));
  write(MODELS, name + '_raccord_droite', model(src, joinR));
  write(MODELS, name + '_complet', src);
  const parts = [];
  for (const [f, y] of Object.entries(FACINGS)) {
    const rot = y ? { y } : {};
    parts.push({ when: { facing: f }, apply: { model: `${NS}:block/${name}`, ...rot } });
    parts.push({ when: { facing: f, left: 'false' }, apply: { model: `${NS}:block/${name}_gauche`, ...rot } });
    parts.push({ when: { facing: f, left: 'true' }, apply: { model: `${NS}:block/${name}_raccord_gauche`, ...rot } });
    parts.push({ when: { facing: f, right: 'false' }, apply: { model: `${NS}:block/${name}_droite`, ...rot } });
    parts.push({ when: { facing: f, right: 'true' }, apply: { model: `${NS}:block/${name}_raccord_droite`, ...rot } });
  }
  write(STATES, name, { multipart: parts });
  return name + '_complet';
}

function single(name) {
  const parts = Object.entries(FACINGS).map(([f, y]) => ({ when: { facing: f }, apply: { model: `${NS}:block/${name}`, ...(y ? { y } : {}) } }));
  write(STATES, name, { multipart: parts });
  return name;
}

/** Modèle d'origine (avant découpe) : relu depuis _complet si le script a déjà tourné. */
const original = (name) => (fs.existsSync(path.join(MODELS, name + '_complet.json')) ? read(name + '_complet') : read(name));

// Étagère et gondole : raccordées ; rayonnage mural : montants gardés (rangée d'étagères murales)
const items = {};
items.etagere = split('etagere', original('etagere'));
items.gondole = split('gondole', original('gondole'));
items.rayonnage_mural = single('rayonnage_mural');

// ------------------------------------------------------ Portant 1,5 bloc
{
  const src = original('portant');
  const tall = src.elements.map((e) => {
    const c = JSON.parse(JSON.stringify(e));
    if (e.name.startsWith('post')) c.to[1] = 24;
    if (e.name === 'rail') { c.from = [0.01, 22, 7.5]; c.to = [15.99, 22.8, 8.5]; }
    if (e.name === 'top_bar') { c.from[1] = 22.8; c.to[1] = 23.8; }
    return c;
  });
  // Barre intermédiaire pour la rigidité, entre les montants
  if (!tall.some((e) => e.name === 'brace')) {
    const rail = tall.find((e) => e.name === 'rail');
    tall.push({ ...JSON.parse(JSON.stringify(rail)), name: 'brace', from: [1, 1, 7.5], to: [15, 1.6, 8.5] });
  }
  items.portant = split('portant', { ...src, elements: tall });
}

// -------------------------------------------------------- Étal à paniers
{
  const wood = [176, 128, 82], wicker = [196, 150, 92], slate = [42, 46, 44], darkWood = [110, 74, 44];
  texture('etal', [
    (x, y) => shade(wood, 0.9 + noise(Math.floor(x / 3), y, 2) * 0.15 - (y % 5 === 0 ? 0.08 : 0)),
    (x, y) => { const weave = ((x + (Math.floor(y / 2) % 2) * 2) % 4 < 2) !== (y % 2 === 0); return shade(wicker, weave ? 1.05 : 0.8 + noise(x, y, 3) * 0.1); },
    border((x, y) => shade(slate, 0.9 + noise(x, y, 4) * 0.2), (x, y) => shade(wood, 0.8)),
    (x, y) => shade(darkWood, 0.9 + noise(Math.floor(x / 2), y, 5) * 0.15),
    ...Array(12).fill(flat(wood)),
  ]);
  const W = 0, K = 1, S = 2, D = 3;
  const els = build('etal', [
    ['pied_av_g', [0.5, 0, 1], [1.5, 13, 2], D], ['pied_av_d', [14.5, 0, 1], [15.5, 13, 2], D],
    ['pied_ar_g', [0.5, 0, 14], [1.5, 14, 15], D], ['pied_ar_d', [14.5, 0, 14], [15.5, 14, 15], D],
    ['traverse_g', [0.5, 2, 2], [1.5, 3, 14], D], ['traverse_d', [14.5, 2, 2], [15.5, 3, 14], D],
    ['traverse_haute_g', [0.5, 8, 8], [1.5, 9, 14], D], ['traverse_haute_d', [14.5, 8, 8], [15.5, 9, 14], D],
    ['support_avant', [1.5, 2, 1.5], [14.5, 3, 2.5], W], ['support_arriere', [1.5, 8, 14], [14.5, 9, 15], W],
    // Rang avant
    ['panier1_fond', [1.5, 3, 2], [14.5, 4, 7.5], K], ['panier1_avant', [1.5, 4, 1.8], [14.5, 7, 2.6], K],
    ['panier1_arriere', [1.5, 4, 7], [14.5, 7, 8], K],
    ['panier1_bout_g', [1.5, 4, 2.6], [2, 7, 7], K], ['panier1_bout_d', [14, 4, 2.6], [14.5, 7, 7], K],
    ['panier1_sep_1', [5.6, 4, 2.6], [6.1, 6, 7], K], ['panier1_sep_2', [9.9, 4, 2.6], [10.4, 6, 7], K],
    ['ardoise1', [1.5, 4.3, 1.5], [14.5, 7.4, 1.8], S],
    // Rang arrière, plus haut
    ['panier2_fond', [1.5, 9, 8.5], [14.5, 10, 14], K], ['panier2_avant', [1.5, 10, 8.3], [14.5, 13, 9.1], K],
    ['panier2_arriere', [1.5, 10, 13.4], [14.5, 13, 14], K],
    ['panier2_bout_g', [1.5, 10, 9.1], [2, 13, 13.4], K], ['panier2_bout_d', [14, 10, 9.1], [14.5, 13, 13.4], K],
    ['panier2_sep_1', [5.6, 10, 9.1], [6.1, 12, 13.4], K], ['panier2_sep_2', [9.9, 10, 9.1], [10.4, 12, 13.4], K],
    ['ardoise2', [1.5, 10.3, 8], [14.5, 13.4, 8.3], S],
    ['poteau_g', [0.5, 9, 7.8], [1.5, 13.5, 8.6], D], ['poteau_d', [14.5, 9, 7.8], [15.5, 13.5, 8.6], D],
  ]);
  write(MODELS, 'etal', base('etal', { elements: els }));
  items.etal = single('etal');
}

// --------------------------------------------------- Caisse automatique
{
  const black = [34, 35, 38], grey = [150, 154, 158], white = [232, 233, 235], bezel = [20, 20, 22], green = [70, 220, 110], glass = [30, 45, 70], alu = [190, 192, 196], tpe = [60, 62, 66];
  texture('caisse_auto', [
    flat(black, 0.04), border(flat(grey, 0.03), (x, y) => shade(grey, 0.8)), border(flat(white, 0.02), (x, y) => shade(white, 0.85)), flat(bezel, 0.02),
    (x, y) => shade(green, y > 3 && y < 12 ? 1.1 : 0.8), (x, y) => shade(glass, 0.8 + (x + y) % 8 / 20), (x, y) => shade(alu, 0.92 + (x % 4 === 0 ? 0.08 : 0)), flat(tpe, 0.04),
    ...Array(8).fill(flat(grey)),
  ]);
  const B = 0, G = 1, T = 2, Z = 3, L = 4, V = 5, A = 6, P = 7;
  const els = build('caisse_auto', [
    ['socle', [0.5, 0, 1], [15.5, 0.5, 13], A],
    ['colonne', [5, 0.5, 7], [11, 22.5, 12], B],
    ['scanner', [5.5, 6, 6.9], [10.5, 10, 7], V],
    ['tablette_paiement', [4, 12, 2], [12, 13, 9], G],
    ['module', [4, 13, 6], [12, 21, 9], G],
    ['tpe_corps', [5, 13, 3], [11, 19, 6], P],
    ['tpe_imprimante', [5.5, 19, 3.5], [10.5, 19.5, 5.5], P],
    ['tpe_fente', [6, 13.2, 2.8], [10, 14.2, 3], P],
    ['table_g', [0, 11, 1.5], [4.5, 12, 10], T], ['table_d', [11.5, 11, 1.5], [16, 12, 10], T],
    ['pied_table_g', [1, 0.5, 8], [2, 11, 9], A], ['pied_table_d', [14, 0.5, 8], [15, 11, 9], A],
    ['cou', [6, 22.5, 7.5], [10, 23, 11], B],
    ['ecran', [1, 22.5, 6], [15, 31, 7.5], Z],
    ['dos_ecran', [1.5, 23, 7.5], [14.5, 30.5, 8.5], B],
    ['voyant', [5, 31, 6.5], [11, 32, 7.5], L],
  ]);
  write(MODELS, 'caisse_auto', base('caisse_auto', { elements: els }));
  write(MODELS, 'caisse_auto_haut', { textures: { particle: `${NS}:block/caisse_auto` } });
  const variants = {};
  for (const [f, y] of Object.entries(FACINGS)) {
    variants[`facing=${f},half=lower`] = { model: `${NS}:block/caisse_auto`, ...(y ? { y } : {}) };
    variants[`facing=${f},half=upper`] = { model: `${NS}:block/caisse_auto_haut` };
  }
  write(STATES, 'caisse_auto', { variants });
}

// ----------------------------------------------------------- Frigo ouvert
{
  const src = read('frigo');
  const open = src.elements.map((e) => {
    if (e.name === 'glass_door') return { ...e, from: [0.5, 1.5, -13.5], to: [1, 30.5, 0.5] };
    if (e.name === 'handle') return { ...e, from: [0, 10, -12.5], to: [0.5, 22, -11.5] };
    return e;
  });
  write(MODELS, 'frigo_ouvert', { ...src, elements: open });
  const variants = {};
  for (const [f, y] of Object.entries(FACINGS)) for (const o of [false, true]) {
    const rot = y ? { y } : {};
    variants[`facing=${f},half=lower,open=${o}`] = { model: `${NS}:block/${o ? 'frigo_ouvert' : 'frigo'}`, ...rot };
    variants[`facing=${f},half=upper,open=${o}`] = { model: `${NS}:block/frigo_haut` };
  }
  write(STATES, 'frigo', { variants });
}

// ------------------------------------------------------- Modèles d'objet
const ITEMS = path.join(ROOT, 'models', 'item');
const display = { gui: { rotation: [30, 225, 0], translation: [0, -3, 0], scale: [0.4, 0.4, 0.4] }, ground: { scale: [0.2, 0.2, 0.2] }, fixed: { scale: [0.4, 0.4, 0.4] },
  thirdperson_righthand: { rotation: [75, 45, 0], translation: [0, 2.5, 0], scale: [0.25, 0.25, 0.25] }, firstperson_righthand: { rotation: [0, 45, 0], scale: [0.3, 0.3, 0.3] } };
for (const [name, m] of Object.entries(items)) write(ITEMS, name, { parent: `${NS}:block/${m}` });
write(ITEMS, 'caisse_auto', { parent: `${NS}:block/caisse_auto`, display });
write(ITEMS, 'cle_gerant', { parent: 'minecraft:item/generated', textures: { layer0: 'minecraft:block/tripwire_hook' } });
console.log('OK', Object.keys(items).join(', '));

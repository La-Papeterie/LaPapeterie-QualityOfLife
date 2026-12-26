"""Tout ce qui entoure les maillages Blender : blockstates, modèles d'objets, recettes, butin, textes, sons, textures des câbles et du verre.
Usage : python tools/gen_assets.py (depuis electricity/). Les maillages, textures cuites et icônes viennent de tools/blender/go.sh."""
import json, os, re
import numpy as np
from PIL import Image, ImageDraw, ImageFont

A = 'src/main/resources/assets/electricity/'
D = 'src/main/resources/data/'
ID = 'electricity:'


def save(path, obj):
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, 'w', encoding='utf-8', newline='\n') as f:
        json.dump(obj, f, indent=1, ensure_ascii=False)


# ================================================================ textures des câbles (u = tour, v = longueur)
N = 256


def lisse(n, seed, sx, sy):
    f = np.fft.fft2(np.random.default_rng(seed).random((n, n)))
    kx, ky = np.meshgrid(np.fft.fftfreq(n), np.fft.fftfreq(n))
    r = np.real(np.fft.ifft2(f * np.exp(-((kx * sx) ** 2 + (ky * sy) ** 2) * 20)))
    r -= r.min()
    return r / r.max()


JAUNE, ROUGE, MARRON = (236, 190, 28), (204, 36, 28), (112, 66, 34)


def gaine(nom, couleurs, seed, texte):
    """Gaine de PVC lisse, avec son marquage. Plusieurs couleurs : une bande par conducteur de la torsade."""
    n, bandes = 128, []
    t = 1 + (lisse(N, seed, 40, 40)[:n, :n] - 0.5) * 0.10 + (np.random.default_rng(seed).random((n, n)) - 0.5) * 0.03
    rgb = np.zeros((n, n, 3))
    for k, c in enumerate(couleurs):
        rgb[:, n * k // len(couleurs):n * (k + 1) // len(couleurs)] = c
    rgb *= t[..., None]
    if texte:
        im = Image.new('L', (n, 20), 0)
        ImageDraw.Draw(im).text((6, 3), texte, fill=255, font=ImageFont.truetype('arialbd.ttf', 12))
        m = Image.new('L', (n, n), 0)
        m.paste(im.rotate(90, expand=True), (n // 4 - 10, 0))
        m = np.asarray(m, float)[..., None] / 255 * 0.55
        rgb = rgb * (1 - m) + np.array((30, 26, 24)) * m
    Image.fromarray(np.clip(rgb, 0, 255).astype(np.uint8), 'RGB').save(A + 'textures/block/' + nom + '.png')


gaine('cable_1_5', [JAUNE], 3, 'H07V-U 1,5 mm²')
gaine('cable_2_5', [ROUGE], 4, 'H07V-U 2,5 mm²')
gaine('cable_6', [MARRON], 5, '')
gaine('cable_25', [JAUNE, ROUGE, MARRON, ROUGE], 6, '')

# Boîte de dérivation : couvercle à quatre vis (haut de l'image), chants (bas).
n = 128
g = 206 + (np.random.default_rng(8).random((n, n)) - 0.5) * 6
im = Image.fromarray(np.dstack([g, g + 1, g - 3]).astype(np.uint8), 'RGB')
d = ImageDraw.Draw(im)
h = int(n * 0.88)
d.rectangle([0, 0, n - 1, h - 1], outline=(150, 151, 148), width=3)
d.rectangle([9, 9, n - 10, h - 10], outline=(182, 183, 180), width=2)
for x in (17, n - 18):
    for y in (17, h - 18):
        d.ellipse([x - 6, y - 6, x + 6, y + 6], fill=(140, 142, 144), outline=(96, 98, 100))
        d.line([x - 4, y, x + 4, y], fill=(70, 72, 74), width=2)
c = [(n / 2 + a, h / 2 + b) for a, b in ((4, -20), (-13, 4), (-1, 4), (-5, 20), (13, -5), (1, -5))]
d.polygon(c, fill=(196, 150, 20))
im.save(A + 'textures/block/junction.png')
# Cordon souple H05VV-F : gaine noire satinée, marquage gris répété (la texture se répète le long du cordon)
g = 34 + (lisse(N, 9, 6, 60)[:64, :64] - 0.5) * 12 + (np.random.default_rng(9).random((64, 64)) - 0.5) * 5
g[:, 10:16] += 9
im = Image.fromarray(np.clip(np.dstack([g, g + 1, g + 3]), 0, 255).astype(np.uint8), 'RGB')
t = Image.new('L', (64, 10), 0)
ImageDraw.Draw(t).text((1, 0), 'H05VV-F 3G1', fill=120, font=ImageFont.truetype('arial.ttf', 9))
im.paste((128, 130, 134), (30, 0), t.rotate(90, expand=True))
im.save(A + 'textures/block/cord.png')

# Verre propre : presque invisible, quelques reflets en biais et un bord plus dense.
V = 128
yy, xx = np.mgrid[0:V, 0:V]
al = np.full((V, V), 14.0)
for c, w, a in ((40, 9, 46), (56, 3, 34), (104, 14, 30)):
    al += a * np.clip(1 - np.abs((xx + yy * 0.55) % 160 - c) / w, 0, 1)
b = np.minimum.reduce([xx, yy, V - 1 - xx, V - 1 - yy])
al += 60 * np.clip(1 - b / 3, 0, 1)
Image.fromarray(np.dstack([np.full((V, V), 226), np.full((V, V), 240), np.full((V, V), 246), np.clip(al, 0, 255)]).astype(np.uint8), 'RGBA').save(A + 'textures/block/glass.png')

# Bateaux : voyants teintés par le jeu, feux de navigation, écume du sillage
for nom, c in (('trou', (24, 26, 28)), ('shutter_debris', (222, 222, 218)), ('laiton_debris', (196, 150, 80)), ('voyant', (255, 255, 255)), ('led_blanc', (255, 250, 236)), ('led_rouge', (255, 58, 44))):
    Image.new('RGB', (16, 16), c).save(A + 'textures/block/' + nom + '.png')
V = 128
yy, xx = (np.mgrid[0:V, 0:V] + 0.5) / V * 2 - 1
d = np.hypot(xx, yy)
al = np.clip(1 - d, 0, 1) ** 0.8 * np.clip((lisse(V, 21, 10, 10) - 0.30) * 2.4, 0, 1) * np.clip((lisse(V, 22, 4, 4) - 0.12) * 1.6, 0, 1) * 255
os.makedirs(A + 'textures/particle', exist_ok=True)
Image.fromarray(np.dstack([np.full((V, V), 244), np.full((V, V), 250), np.full((V, V), 252), al]).astype(np.uint8), 'RGBA').save(A + 'textures/particle/wake.png')
save(A + 'particles/wake.json', {'textures': [ID + 'wake']})

# ================================================================ sons : déclics synthétiques, courts et mats
import soundfile
SR = 44100


def clic(nom, coups, seed):
    rng, out = np.random.default_rng(seed), np.zeros(int(SR * 0.28))
    for debut, force, corps, dur in coups:
        n = int(SR * dur)
        t = np.arange(n) / SR
        s = rng.normal(size=n) * np.exp(-t * 900) * 0.8
        for f, a, k in corps:
            s += a * np.sin(2 * np.pi * f * t + rng.random() * 6) * np.exp(-t * k)
        i = int(SR * debut)
        out[i:i + n] += force * s[:len(out) - i]
    soundfile.write(A + 'sounds/' + nom + '.ogg', out / np.abs(out).max() * 0.7, SR, format='OGG', subtype='VORBIS')


os.makedirs(A + 'sounds', exist_ok=True)
clic('click1', [(0.002, 0.35, [(2900, .5, 420), (1250, .4, 300)], .05), (0.020, 1, [(2100, .7, 260), (820, .6, 170), (4300, .3, 600)], .09)], 1)
clic('click2', [(0.002, 0.30, [(3100, .5, 420), (1320, .4, 300)], .05), (0.017, 1, [(2250, .7, 260), (860, .6, 180), (4500, .3, 600)], .09)], 2)
clic('breaker1', [(0.002, 0.5, [(1700, .5, 240), (620, .5, 150)], .08), (0.026, 1, [(950, .8, 90), (380, .8, 60), (2700, .4, 300), (160, .5, 45)], .22)], 3)


def ecrit(nom, x, force=0.7):
    soundfile.write(A + 'sounds/' + nom + '.ogg', x / np.abs(x).max() * force, SR, format='OGG', subtype='VORBIS')


# Moteur électrique : boucle de deux secondes sans raccord (fréquences entières, souffle périodique)
t = np.arange(SR * 2) / SR
x = sum(a * np.sin(2 * np.pi * f * t + k) for k, (f, a) in enumerate(((92, .5), (184, .42), (276, .2), (552, .26), (1104, .16), (1656, .07), (2208, .045), (3312, .02)))) * (1 + 0.06 * np.sin(2 * np.pi * 7 * t))
f = np.fft.rfft(np.random.default_rng(31).normal(size=len(t)))
q = np.fft.rfftfreq(len(t), 1 / SR)
x += np.fft.irfft(f * np.exp(-((q - 420) / 330) ** 2), len(t)) * 1.6
ecrit('motor', x, 0.55)
# Moteur de volet : ronflement grave et cliquetis des lames, une seconde sans raccord
t = np.arange(SR) / SR
x = sum(a * np.sin(2 * np.pi * f * t + k) for k, (f, a) in enumerate(((100, .55), (200, .32), (300, .22), (400, .10), (700, .05))))
f = np.fft.rfft(np.random.default_rng(41).normal(size=len(t)))
q = np.fft.rfftfreq(len(t), 1 / SR)
x += np.fft.irfft(f * np.exp(-((q - 900) / 700) ** 2), len(t)) * 0.9
rng = np.random.default_rng(42)
for k in range(8):
    i, n = int(SR * (k + 0.2 + rng.random() * 0.15) / 8), int(SR * 0.03)
    u = np.arange(n) / SR
    x[i:i + n] += (np.sin(2 * np.pi * (1500 + 250 * rng.random()) * u) + rng.normal(size=n) * 0.7) * np.exp(-u * 190) * 0.55
ecrit('shutter', x, 0.45)
# Corne : deux trompes désaccordées, attaque et relâche douces
t = np.arange(int(SR * 1.6)) / SR
x = sum(np.sin(2 * np.pi * f0 * h * t + h) / h ** 1.15 * (1 if h % 2 else .7) for f0 in (147, 185.5) for h in range(1, 14))
ecrit('horn', np.tanh(x * 0.8) * np.clip(t / 0.05, 0, 1) * np.clip((1.6 - t) / 0.32, 0, 1) ** 1.5, 0.8)
# Mise sous tension : montée d'un onduleur ; coupure : descente
for nom, a, b, dur in (('power_on', 160, 620, 1.1), ('power_off', 520, 90, 0.8)):
    t = np.arange(int(SR * dur)) / SR
    p = 2 * np.pi * np.cumsum(a + (b - a) * (t / dur) ** 0.6) / SR
    ecrit(nom, (np.sin(p) + .35 * np.sin(2 * p) + .12 * np.sin(5 * p)) * np.clip(t / 0.06, 0, 1) * np.clip((dur - t) / (dur * 0.6), 0, 1) ** 1.6, 0.4)
save(A + 'sounds.json', {'motor': {'subtitle': 'subtitles.electricity.motor', 'sounds': [ID + 'motor']}, 'shutter': {'subtitle': 'subtitles.electricity.shutter', 'sounds': [ID + 'shutter']}, 'horn': {'subtitle': 'subtitles.electricity.horn', 'sounds': [ID + 'horn']}, 'power_on': {'subtitle': 'subtitles.electricity.power', 'sounds': [ID + 'power_on']}, 'power_off': {'subtitle': 'subtitles.electricity.power', 'sounds': [ID + 'power_off']}, 'click': {'subtitle': 'subtitles.electricity.click', 'sounds': [ID + 'click1', ID + 'click2']}, 'breaker': {'subtitle': 'subtitles.electricity.breaker', 'sounds': [ID + 'breaker1']}})

# ================================================================ blockstates
Y = {'north': 0, 'east': 90, 'south': 180, 'west': 270}
LAMPES = ['ceiling_light', 'ceiling_spot', 'track_spots', 'pendant_dome', 'pendant_globe', 'chandelier', 'led_bar', 'wall_cylinder', 'wall_globe', 'wall_lantern', 'floor_lamp', 'desk_lamp']
RUBANS = ['led_cornice', 'led_step']
CABLES = ['cable_1_5', 'cable_2_5', 'cable_6', 'cable_25']


def ap(model, y=0, x=0):
    return {'model': ID + model, **({'x': x} if x else {}), **({'y': y} if y else {})}


def etat(nom, obj):
    save(A + 'blockstates/' + nom + '.json', obj)


def morceaux(nom, parts):
    """parts : (condition, modèle), répétés dans les quatre directions."""
    etat(nom, {'multipart': [{'when': {'facing': f, **c}, 'apply': ap(m, y)} for f, y in Y.items() for c, m in parts]})


for n in LAMPES:
    etat(n, {'variants': {f'facing={f}': ap('lamp/' + n, y) for f, y in Y.items()}})
# Ruban : sur une dalle ou un escalier (base 1 et 2), la bande de marche devient un nez posé plus bas.
for n in RUBANS:
    etat(n, {'variants': {f'base={b},facing={f}': ap('lamp/' + (n if n == 'led_cornice' or not b else f'led_step_nez--{b}'), y) for b in range(3) for f, y in Y.items()}})
for n in CABLES:
    etat(n, {'variants': {'': ap('cable/' + n)}})
etat('solar_panel', {'variants': {f'facing={f}': ap('mesh/solar_panel', y) for f, y in Y.items()}})
morceaux('outlet', [({}, 'mesh/outlet'), ({'plugged': 'true'}, 'mesh/plug')])
for n in ('substation', 'main_switchboard'): morceaux(n, [({}, 'mesh/' + n), ({}, f'mesh/{n}_marques--marques')])
morceaux('electric_panel', [({}, 'mesh/electric_panel'), ({}, 'mesh/electric_panel_marques--marques'), ({}, 'glass/electric_panel_verre')])
morceaux('switch_single', [({}, 'mesh/switch_single'), ({'a': 'true'}, 'mesh/switch_single_a_on--switch_single'), ({'a': 'false'}, 'mesh/switch_single_a_off--switch_single')])
morceaux('switch_double', [({}, 'mesh/switch_double')] + [({t: v}, f'mesh/switch_double_{t}_{p}--switch_double') for t in 'ab' for v, p in (('true', 'on'), ('false', 'off'))])
morceaux('outlet_smart', [({}, 'mesh/outlet_smart'), ({'plugged': 'true'}, 'mesh/plug'), ({'lit': 'false'}, 'mesh/outlet_smart_led--trou'), ({'lit': 'true'}, 'glow/outlet_smart_led--led_vert')])
morceaux('shutter_switch', [({}, 'mesh/shutter_switch')])
morceaux('shutter_switch_smart', [({}, 'mesh/shutter_switch_smart'), ({}, 'glow/shutter_switch_smart_led--led_vert')])
# Volet : dessiné par ShutterRenderer ; ce modèle vide ne donne que ses débris.
etat('water_meter', {'variants': {'': ap('block/water_meter')}})
save(A + 'models/block/water_meter.json', {'textures': {'particle': ID + 'block/laiton_debris'}})
for n in ('roller_shutter', 'roller_shutter_part'): etat(n, {'variants': {'': ap('block/roller_shutter')}})
save(A + 'models/block/roller_shutter.json', {'textures': {'particle': ID + 'block/shutter_debris'}})
morceaux('battery', [({}, 'mesh/battery'), ({}, 'mesh/battery_seg--battery')] + [({'charge': '|'.join(map(str, range(k, 6)))}, f'glow/battery_seg{k}--led_vert') for k in range(1, 6)])
morceaux('electric_furnace', [({}, 'mesh/electric_furnace'), ({'lit': 'false'}, 'mesh/electric_furnace_vitre--electric_furnace'), ({'lit': 'true'}, 'glow/electric_furnace_chaud--four_chaud')])
etat('dynamo', {'variants': {'facing=north': ap('mesh/dynamo'), 'facing=south': ap('mesh/dynamo', 180), 'facing=east': ap('mesh/dynamo', 90), 'facing=west': ap('mesh/dynamo', 270), 'facing=up': ap('mesh/dynamo', 0, 270), 'facing=down': ap('mesh/dynamo', 0, 90)}})

# Bateaux
SIMPLES = ['outboard_motor', 'motor_bench', 'boat_wheel', 'boat_throttle', 'boat_display', 'boat_console', 'boat_desk', 'dock_charger', 'ship_floater', 'ballast_pump']
BATEAU = ['motor_bench', 'outboard_motor', 'shaft_motor', 'marine_battery', 'dock_charger', 'boat_desk', 'boat_wheel', 'boat_throttle', 'boat_display', 'boat_console', 'nav_light', 'ship_floater', 'ballast_pump']
for n in SIMPLES: etat(n, {'variants': {f'facing={f}': ap('mesh/' + n, y) for f, y in Y.items()}})
etat('shaft_motor', {'variants': {'facing=north': ap('mesh/shaft_motor'), 'facing=south': ap('mesh/shaft_motor', 180), 'facing=east': ap('mesh/shaft_motor', 90), 'facing=west': ap('mesh/shaft_motor', 270), 'facing=up': ap('mesh/shaft_motor', 0, 270), 'facing=down': ap('mesh/shaft_motor', 0, 90)}})
morceaux('marine_battery', [({}, 'mesh/marine_battery'), ({}, 'mesh/marine_battery_seg--marine_battery')] + [({'charge': '|'.join(map(str, range(k, 6)))}, f'glow/marine_battery_seg{k}--led_vert') for k in range(1, 6)])
etat('nav_light', {'multipart': [{'apply': ap('mesh/nav_light')}, {'when': {'lit': 'false'}, 'apply': ap('mesh/nav_light_lens--nav_light')}]
     + [{'when': {'lit': 'true', 'tint': str(i)}, 'apply': ap('glow/nav_light_lens--led_' + c)} for i, c in enumerate(('blanc', 'rouge', 'vert'))]})

# Supports de ligne (tools/pylones.py) : le modèle « pylon » prend la bonne tranche tout seul (PylonModel)
PYLONES = ['pylon_giant', 'pylon_lattice', 'pylon_tube', 'pole_concrete', 'pole_wood', 'line_anchor']
for n in PYLONES + ['pylon_part']: save(A + f'blockstates/{n}.json', {'variants': {'': {'model': ID + 'pylon'}}})

# ================================================================ objets
BLOCS = ['dynamo', 'solar_panel', 'battery'] + CABLES + ['substation', 'main_switchboard', 'electric_panel', 'outlet', 'switch_single', 'switch_double', 'outlet_smart', 'shutter_switch', 'shutter_switch_smart', 'roller_shutter', 'water_meter'] + LAMPES + RUBANS + ['electric_furnace'] + PYLONES + BATEAU
MAIN = ['led_bulb', 'halogen_bulb_warm', 'halogen_bulb_cool', 'multimeter', 'tool_case', 'overhead_line']
for n in BLOCS:
    save(A + f'models/item/{n}.json', {'parent': 'minecraft:item/generated', 'textures': {'layer0': ID + 'item/' + n}})
for n in MAIN:
    save(A + f'models/item/{n}.json', {'parent': 'minecraft:item/generated', 'textures': {'layer0': ID + 'item/' + n}})

# ================================================================ butin, étiquettes, recettes
for n in BLOCS:
    save(D + f'electricity/loot_tables/blocks/{n}.json', {'type': 'minecraft:block', 'pools': [{'rolls': 1, 'entries': [{'type': 'minecraft:item', 'name': ID + n}], 'conditions': [{'condition': 'minecraft:survives_explosion'}]}]})
for n, cles in (('marine_battery', ['Wh']), ('outboard_motor', ['Ch', 'Vmax']), ('shaft_motor', ['Ch', 'Vmax']), ('ship_floater', ['Force', 'Fixe'])):
    # La charge et le réglage restent dans l'objet.
    save(D + f'electricity/loot_tables/blocks/{n}.json', {'type': 'minecraft:block', 'pools': [{'rolls': 1, 'entries': [{'type': 'minecraft:item', 'name': ID + n, 'functions': [{'function': 'minecraft:copy_nbt', 'source': 'block_entity', 'ops': [{'source': k, 'target': 'BlockEntityTag.' + k, 'op': 'replace'} for k in cles]}]}], 'conditions': [{'condition': 'minecraft:survives_explosion'}]}]})
save(D + 'electricity/vs_mass/boats.json', [{'block': ID + n, 'mass': float(m)} for n, m in (('marine_battery', 260), ('outboard_motor', 180), ('shaft_motor', 240), ('motor_bench', 300), ('dock_charger', 120), ('boat_desk', 120), ('boat_wheel', 40), ('boat_throttle', 25), ('boat_display', 20), ('boat_console', 35), ('nav_light', 8), ('ship_floater', 150), ('ballast_pump', 250))])
save(D + 'electricity/tags/blocks/not_a_hull.json', {'replace': False, 'values': ['minecraft:' + n for n in ('kelp', 'kelp_plant', 'seagrass', 'tall_seagrass', 'sea_pickle', 'bubble_column', 'gravel', 'clay', 'bedrock', 'snow', 'snow_block', 'powder_snow', 'grass', 'tall_grass', 'fern', 'large_fern', 'dead_bush', 'sugar_cane', 'lily_pad', 'sandstone', 'red_sandstone', 'netherrack', 'fire')] + ['#minecraft:coral_blocks', '#minecraft:small_flowers', '#minecraft:tall_flowers', ID + 'dock_charger']})
# mineable/pickaxe : un seul fichier pour tout le mod, dans src/main/resources à la racine. Y ajouter à la main un nouveau bloc.
save(D + 'create/tags/blocks/wrench_pickup.json', {'replace': False, 'values': [ID + n for n in CABLES]})


def it(i):
    return {'tag': i[1:]} if i.startswith('#') else {'item': i if ':' in i else 'minecraft:' + i}


def forme(n, motif, cles, nb=1):
    save(D + f'electricity/recipes/{n}.json', {'type': 'minecraft:crafting_shaped', 'pattern': motif, 'key': {k: it(v) for k, v in cles.items()}, 'result': {'item': ID + n, 'count': nb}})


def melange(n, quoi, nb=1):
    save(D + f'electricity/recipes/{n}.json', {'type': 'minecraft:crafting_shapeless', 'ingredients': [it(q) for q in quoi], 'result': {'item': ID + n, 'count': nb}})


CU, FER, OR, Q, RS, V_, PEP, CH, L = 'copper_ingot', 'iron_ingot', 'gold_ingot', 'quartz', 'redstone', 'glass', 'iron_nugget', 'chain', 'dried_kelp'
forme('cable_1_5', ['LCL'], {'L': L, 'C': CU}, 8)
forme('cable_2_5', ['LLL', 'CCC', 'LLL'], {'L': L, 'C': CU}, 16)
melange('cable_6', [ID + 'cable_2_5', ID + 'cable_2_5', L], 1)
melange('cable_25', [ID + 'cable_6', ID + 'cable_6', ID + 'cable_6', ID + 'cable_6', L], 1)
forme('dynamo', ['FCF', 'CAC', 'FIF'], {'F': FER, 'C': CU, 'A': 'create:shaft', 'I': 'iron_block'})
forme('solar_panel', ['VVV', 'LRL', 'FFF'], {'V': V_, 'L': 'lapis_lazuli', 'R': RS, 'F': FER}, 2)
forme('battery', ['FCF', 'RBR', 'FCF'], {'F': FER, 'C': CU, 'R': RS, 'B': 'redstone_block'})
forme('electric_panel', ['QFQ', 'RCR', 'QFQ'], {'Q': Q, 'F': FER, 'R': RS, 'C': CU})
forme('main_switchboard', ['FFF', 'PRP', 'FBF'], {'F': FER, 'P': ID + 'electric_panel', 'R': RS, 'B': 'redstone_block'})
forme('substation', ['FCF', 'KBK', 'SSS'], {'F': 'iron_block', 'C': 'copper_block', 'K': ID + 'cable_25', 'B': 'redstone_block', 'S': 'smooth_stone'})
forme('outlet', [' Q ', 'QCQ', ' Q '], {'Q': Q, 'C': CU}, 4)
forme('switch_single', ['Q', 'C', 'Q'], {'Q': Q, 'C': CU}, 2)
melange('switch_double', [ID + 'switch_single', ID + 'switch_single'])
melange('outlet_smart', [ID + 'outlet', RS, 'comparator'])
forme('shutter_switch', ['QCQ', 'Q Q'], {'Q': Q, 'C': CU}, 2)
melange('shutter_switch_smart', [ID + 'shutter_switch', RS, 'comparator'])
forme('water_meter', [' V ', 'CRC', ' C '], {'V': V_, 'C': CU, 'R': RS}, 2)
forme('roller_shutter', ['FCF', 'NNN', 'NNN'], {'F': FER, 'C': CU, 'N': PEP}, 2)
forme('electric_furnace', ['FFF', 'CRC', 'FVF'], {'F': FER, 'C': CU, 'R': RS, 'V': V_})
forme('ceiling_light', ['FCF', 'VVV'], {'F': FER, 'C': CU, 'V': V_}, 2)
forme('ceiling_spot', ['C', 'F', 'V'], {'C': CU, 'F': FER, 'V': V_}, 3)
forme('track_spots', ['FFF', 'CCC', 'VVV'], {'F': FER, 'C': CU, 'V': V_}, 2)
forme('pendant_dome', [' H ', ' C ', 'FFF'], {'H': CH, 'C': CU, 'F': FER})
forme('pendant_globe', [' O ', ' C ', 'VVV'], {'O': OR, 'C': CU, 'V': V_})
forme('chandelier', ['VHV', 'OCO', 'VOV'], {'H': CH, 'C': CU, 'O': OR, 'V': V_})
forme('led_bar', ['FCF', 'QQQ'], {'F': FER, 'C': CU, 'Q': Q}, 2)
forme('wall_cylinder', ['V ', 'FC', 'V '], {'V': V_, 'F': FER, 'C': CU})
forme('wall_globe', ['V ', 'OC'], {'V': V_, 'O': OR, 'C': CU})
forme('wall_lantern', ['FF', 'VC', 'F '], {'V': V_, 'F': FER, 'C': CU})
forme('floor_lamp', ['WWW', ' C ', 'BBB'], {'W': '#minecraft:wool', 'C': CU, 'B': 'stick'})
forme('desk_lamp', ['FF ', 'O  ', 'FC '], {'F': FER, 'O': OR, 'C': CU})
forme('led_cornice', ['QQQ', 'GCG'], {'Q': Q, 'G': 'glowstone_dust', 'C': CU}, 6)
forme('led_step', ['FFF', 'GCG'], {'F': FER, 'G': 'glowstone_dust', 'C': CU}, 6)
for vieux, neuf in (('cinema_led_step', 'led_step'), ('cinema_led_cornice', 'led_cornice'), ('cinema_sconce', 'wall_cylinder'), ('cinema_downlight', 'ceiling_spot')):
    # Anciennes lampes de cinéma restées dans un coffre
    save(D + f'electricity/recipes/depuis_{vieux}.json', {'fabric:load_conditions': [{'condition': 'fabric:all_mods_loaded', 'values': ['multimedia']}], 'type': 'minecraft:crafting_shapeless', 'ingredients': [{'item': 'multimedia:' + vieux}], 'result': {'item': ID + neuf, 'count': 1}})
forme('led_bulb', [' V ', 'GRB', ' C '], {'V': V_, 'R': 'glowstone_dust', 'G': 'green_dye', 'B': 'blue_dye', 'C': CU}, 4)
forme('halogen_bulb_warm', [' V ', 'PRP', ' C '], {'V': V_, 'P': PEP, 'R': 'orange_dye', 'C': CU}, 4)
forme('halogen_bulb_cool', [' V ', 'PRP', ' C '], {'V': V_, 'P': PEP, 'R': 'light_blue_dye', 'C': CU}, 4)
forme('multimeter', ['JVJ', 'JRJ', 'C C'], {'J': 'yellow_dye', 'V': V_, 'R': RS, 'C': CU})
forme('pylon_giant', ['BCB', 'BBB', 'PIP'], {'B': 'iron_block', 'C': ID + 'cable_25', 'P': 'smooth_stone', 'I': FER})
forme('pylon_lattice', ['ICI', 'IBI', 'PIP'], {'B': 'iron_block', 'C': ID + 'cable_25', 'P': 'smooth_stone', 'I': FER}, 2)
forme('pylon_tube', [' CI', ' B ', ' P '], {'B': 'iron_block', 'C': ID + 'cable_25', 'P': 'smooth_stone', 'I': FER}, 2)
forme('pole_concrete', ['ICI', ' P ', ' P '], {'C': ID + 'cable_25', 'P': 'smooth_stone', 'I': FER}, 2)
forme('pole_wood', ['BCB', ' B ', ' B '], {'C': ID + 'cable_25', 'B': '#minecraft:logs'}, 4)
forme('line_anchor', ['VVV', 'III', ' I '], {'V': V_, 'I': FER}, 2)
forme('overhead_line', ['PCP', 'CBC', 'PCP'], {'P': '#minecraft:planks', 'C': CU, 'B': FER}, 4)
forme('marine_battery', ['FCF', 'BRB', 'FFF'], {'F': FER, 'C': ID + 'cable_25', 'B': 'copper_block', 'R': 'redstone_block'})
forme('motor_bench', ['FTF', 'BCB', 'F F'], {'F': FER, 'T': 'create:precision_mechanism', 'B': 'iron_block', 'C': 'crafting_table'})
forme('dock_charger', ['FQF', 'CRC', 'FPF'], {'F': FER, 'Q': Q, 'C': CU, 'R': RS, 'P': ID + 'outlet'})
forme('boat_desk', ['PPP', 'BCB', 'BBB'], {'P': '#minecraft:planks', 'B': FER, 'C': 'chest'})
forme('boat_wheel', ['LFL', 'FCF', ' F '], {'L': 'leather', 'F': FER, 'C': CU})
forme('boat_throttle', [' L ', ' F ', 'FRF'], {'L': 'leather', 'F': FER, 'R': RS})
forme('boat_display', ['FVF', 'VRV', 'FCF'], {'F': FER, 'V': V_, 'R': 'compass', 'C': CU})
forme('boat_console', ['BBB', 'FRF', 'FCF'], {'B': 'stone_button', 'F': FER, 'R': RS, 'C': CU})
forme('nav_light', ['F', 'V', 'F'], {'F': FER, 'V': 'glowstone'}, 3)
forme('ship_floater', ['FAF', 'BVB', 'FAF'], {'F': FER, 'A': 'create:andesite_alloy', 'B': 'barrel', 'V': 'create:fluid_valve'})
forme('ballast_pump', ['FCF', 'TPT', 'FRF'], {'F': FER, 'C': CU, 'T': 'create:fluid_pipe', 'P': 'create:mechanical_pump', 'R': RS})
forme('tool_case', [' F ', 'JCJ', 'FCF'], {'F': FER, 'J': 'yellow_dye', 'C': CU})

for f in ('recipes/water_meter', 'loot_tables/blocks/water_meter'): # sans Liquids+, le bloc n'existe pas
    q = json.load(open(D + f'electricity/{f}.json', encoding='utf-8'))
    save(D + f'electricity/{f}.json', {'fabric:load_conditions': [{'condition': 'fabric:all_mods_loaded', 'values': ['flowcraft']}], **q})

# ================================================================ textes
T = {
    'itemGroup.electricity': ('Electricity', 'Électricité'),
    'block.electricity.dynamo': ('Dynamo', 'Dynamo'), 'block.electricity.solar_panel': ('Solar Panel (220 W)', 'Panneau solaire (220 W)'), 'block.electricity.battery': ('Wall Battery (10 kWh)', 'Batterie murale (10 kWh)'),
    'block.electricity.cable_1_5': ('Cable 1.5 mm² (16 A)', 'Câble 1,5 mm² (16 A)'), 'block.electricity.cable_2_5': ('Cable 2.5 mm² (24 A)', 'Câble 2,5 mm² (24 A)'),
    'block.electricity.cable_6': ('Cable 6 mm² (40 A)', 'Câble 6 mm² (40 A)'), 'block.electricity.cable_25': ('Supply Cable 25 mm² (100 A)', "Câble d'arrivée 25 mm² (100 A)"),
    'block.electricity.substation': ('Power Substation', 'Poste électrique'), 'block.electricity.main_switchboard': ('Main Switchboard', 'Tableau général (TGBT)'),
    'block.electricity.electric_panel': ('Electrical Panel', 'Tableau électrique'), 'block.electricity.outlet': ('Wall Outlet', 'Prise murale'), 'block.electricity.switch_single': ('Light Switch', 'Interrupteur'), 'block.electricity.switch_double': ('Double Light Switch', 'Interrupteur double'),
    'block.electricity.electric_furnace': ('Electric Oven', 'Four électrique'),
    'block.electricity.ceiling_light': ('Opal Ceiling Light', 'Plafonnier opale'), 'block.electricity.ceiling_spot': ('Ceiling Spot', 'Spot de plafond'), 'block.electricity.track_spots': ('Track Spots', 'Rail de trois spots'),
    'block.electricity.pendant_dome': ('Workshop Pendant', "Suspension d'atelier"), 'block.electricity.pendant_globe': ('Globe Pendant', 'Suspension globe'), 'block.electricity.chandelier': ('Brass Chandelier', 'Lustre en laiton'), 'block.electricity.led_bar': ('Ceiling Batten', 'Réglette de plafond'),
    'block.electricity.wall_cylinder': ('Up-Down Wall Light', 'Applique cylindre'), 'block.electricity.wall_globe': ('Globe Wall Light', 'Applique globe'), 'block.electricity.wall_lantern': ('Wall Lantern', 'Lanterne murale'),
    'block.electricity.led_cornice': ('LED Cove Moulding', 'Corniche LED'), 'block.electricity.led_step': ('LED Step Strip', 'Bande LED de marche'),
    'block.electricity.floor_lamp': ('Tripod Floor Lamp', 'Lampadaire trépied'), 'block.electricity.desk_lamp': ('Architect Lamp', "Lampe d'architecte"),
    'item.electricity.led_bulb': ('Connected LED Bulb', 'Ampoule LED connectée'), 'item.electricity.halogen_bulb_warm': ('Halogen Bulb, Warm White', 'Ampoule halogène blanc chaud'), 'item.electricity.halogen_bulb_cool': ('Halogen Bulb, Cool White', 'Ampoule halogène blanc froid'),
    'item.electricity.multimeter': ('Multimeter', 'Multimètre'), 'item.electricity.tool_case': ("Electrician's Case", "Mallette d'électricien"),
    'tooltip.electricity.led_bulb': ('9 W, any colour, 2,000 to 6,500 K, dimmable', '9 W, toutes les couleurs, 2 000 à 6 500 K, variable'), 'tooltip.electricity.halogen_bulb_warm': ('42 W, 2,800 K', '42 W, 2 800 K'), 'tooltip.electricity.halogen_bulb_cool': ('42 W, 4,300 K', '42 W, 4 300 K'),
    'tooltip.electricity.bulb': ('Right-click a light to fit it', 'Clic droit sur un luminaire pour la visser'),
    'tooltip.electricity.substation': ('Receives the power line and supplies a district.', 'Reçoit la ligne et alimente un quartier.'), 'tooltip.electricity.main_switchboard': ('Main board of a building, before the meters.', 'Tableau général d\'un immeuble, avant les compteurs.'), 'tooltip.electricity.electric_panel': ('One per home, with its own meter.', 'Un par logement, avec son compteur.'), 'tooltip.electricity.sides': ('Input on the left and top, output on the right, back and bottom.', 'Entrée à gauche et en haut, sortie à droite, au dos et en bas.'),
    'msg.electricity.inside.no': ('This block cannot hold a cable', 'Impossible de passer un câble dans ce bloc'), 'tooltip.electricity.cable': ('Multimeter in the left hand: goes into the block you aim at. Sneaking: invisible, in front of it.', 'Multimètre en main gauche : passe dans le bloc visé. Accroupi : invisible, devant.'),
    'tooltip.electricity.multimeter': ('Held: shows the grid. Click: measures.', 'En main : montre le réseau. Clic : mesure.'),
    'tooltip.electricity.tool_case.1': ('Held: shows the grid through walls', 'En main : montre le réseau à travers les murs'), 'tooltip.electricity.tool_case.2': ('Switch, then lights: links them', 'Interrupteur, puis lampes : les relie'), 'tooltip.electricity.tool_case.3': ('Outlet, then a standing lamp: plugs it in', 'Prise, puis lampe à poser, télé ou appareil : le branche'),
    'tooltip.electricity.tool_case.4': ('Sneak-click a cinema computer, then lights: links them to the room', "Maj + clic sur l'ordinateur d'un cinéma, puis lampes : les relie à la salle"),
    'msg.electricity.link.cinema': ('Cinema room chosen. Click lights to link them.', 'Salle de cinéma choisie. Clique sur des lampes pour les relier.'), 'msg.electricity.link.cinema.on': ('Light linked to the cinema room', 'Lampe reliée à la salle'), 'msg.electricity.link.cinema.off': ('Light taken off the cinema room', 'Lampe retirée de la salle'),
    'msg.electricity.link.cinema.far': ('Too far from the cinema computer', "Trop loin de l'ordinateur du cinéma"), 'msg.electricity.converted': ('Old light replaced: now wire it', 'Ancienne lampe remplacée : il reste à la câbler'),
    'msg.electricity.need_bulbs': ('This light needs %s bulbs', 'Il faut %s ampoules pour ce luminaire'), 'msg.electricity.tripped': ('Breaker tripped: %s', 'Disjoncteur déclenché : %s'),
    'msg.electricity.battery': ('Battery: %s %% (%s kWh), %s %s W', 'Batterie : %s %% (%s kWh), %s %s W'), 'msg.electricity.charging': ('charging', 'en charge'), 'msg.electricity.discharging': ('supplying', 'fournit'), 'msg.electricity.idle': ('idle', 'au repos'),
    'msg.electricity.isolated': ('Not connected to a grid', 'Hors réseau'), 'msg.electricity.no_panel': ('No electrical panel on this grid', 'Aucun tableau sur ce réseau'),
    'msg.electricity.meter.cable': ('%s V   %s A / %s A   %s °C', '%s V   %s A / %s A   %s °C'), 'msg.electricity.meter.source': ('%s V   supplies %s W of %s W', '%s V   fournit %s W sur %s W'), 'msg.electricity.meter.equip': ('%s V   supplies %s W   total: %s kWh', '%s V   fournit %s W   total : %s kWh'), 'msg.electricity.meter.panel': ('%s V   meter: %s kWh', '%s V   compteur : %s kWh'),
    'msg.electricity.meter.load': ('%s V   %s A   %s W   circuit %s', '%s V   %s A   %s W   circuit %s'), 'msg.electricity.meter.switch': ('Switch: use the case to link lights', 'Interrupteur : la mallette le relie aux lampes'),
    'msg.electricity.link.switch': ('Switch chosen (key %s), %s linked light(s). Click lights to link them.', 'Interrupteur choisi (touche %s), %s lampe(s) reliée(s). Clique sur des lampes.'), 'msg.electricity.link.outlet': ('Outlet chosen. Click a standing lamp to plug it in.', 'Prise choisie. Clique sur une lampe à poser, une télé ou un appareil pour le brancher.'),
    'msg.electricity.link.first': ('Click a switch or an outlet first', "Clique d'abord sur un interrupteur, une prise ou (Maj) un ordinateur de cinéma"), 'msg.electricity.link.added': ('Light linked (%s)', 'Lampe reliée (%s)'), 'msg.electricity.link.removed': ('Light unlinked (%s left)', 'Lampe retirée (reste %s)'),
    'msg.electricity.link.not_wired': ('This light is not on the same grid as the switch', "Cette lampe n'est pas sur le même réseau que l'interrupteur"), 'msg.electricity.link.fixed': ('This light is wired in the wall, not plugged in', 'Ce luminaire se câble dans le mur, il ne se branche pas'),
    'msg.electricity.link.unplugged': ('Lamp unplugged', 'Lampe débranchée'), 'msg.electricity.link.plugged': ('Lamp plugged in', 'Lampe branchée'), 'msg.electricity.link.far': ('Cord too short (%s blocks)', 'Cordon trop court (%s blocs)'), 'msg.electricity.link.cleared': ('Selection cleared', 'Choix annulé'),
    'block.electricity.pylon_giant': ('Six-Wire Pylon', 'Grand pylône à six fils'), 'block.electricity.pylon_lattice': ('Lattice Pylon', 'Pylône treillis'), 'block.electricity.pylon_tube': ('Tubular Pylon', 'Pylône tubulaire'),
    'block.electricity.pole_concrete': ('Concrete Pole', 'Poteau en béton'), 'block.electricity.pole_wood': ('Wooden Pole', 'Poteau en bois'), 'block.electricity.line_anchor': ('Wall Line Bracket', 'Ferrure murale de ligne'),
    'block.electricity.pylon_part': ('Pylon', 'Pylône'), 'item.electricity.overhead_line': ('Overhead Line Reel', 'Bobine de ligne aérienne'),
    'tooltip.electricity.overhead_line.1': ('Click a pylon, then another: the wires are strung', 'Clique sur un pylône, puis sur un autre : les fils se tendent'),
    'tooltip.electricity.overhead_line.2': ('Same clicks again: removes the line. Sneak-click: cancel', 'Mêmes clics de nouveau : retire la ligne. Maj + clic : annule'),
    'tooltip.electricity.overhead_line.3': ('One reel per %s blocks, %s blocks at most', 'Une bobine tous les %s blocs, %s blocs au plus'),
    'msg.electricity.line.first': ('Pylon chosen. Click the next one.', 'Pylône choisi. Clique sur le suivant.'), 'msg.electricity.line.cleared': ('Line cancelled', 'Ligne annulée'),
    'msg.electricity.line.done': ('Line strung: %s m', 'Ligne tendue : %s m'), 'msg.electricity.line.removed': ('Line removed', 'Ligne retirée'), 'msg.electricity.line.far': ('Too far: %s blocks at most', 'Trop loin : %s blocs au plus'),
    'msg.electricity.line.full': ('This pylon already holds %s lines', 'Ce pylône porte déjà %s lignes'), 'msg.electricity.line.short': ('%s reels needed for this distance', 'Il faut %s bobines pour cette distance'),
    'msg.electricity.pylon.room': ('Not enough room: %s blocks high', 'Pas assez de place : %s blocs de haut'), 'msg.electricity.meter.pylon': ('Line: %s V   %s link(s)', 'Ligne : %s V   %s liaison(s)'),
    'msg.electricity.link.outlet_first': ('Click an outlet first, then this device', "Clique d'abord sur une prise, puis sur cet appareil"), 'msg.electricity.link.appliance': ('Device plugged in', 'Appareil branché'),
    'msg.electricity.link.appliance.off': ('Device unplugged', 'Appareil débranché'),
    'goggles.electricity.dynamo': ('Dynamo:', 'Dynamo :'), 'goggles.electricity.output': ('%s W supplied, %s W available', '%s W fournis, %s W disponibles'),
    'subtitles.electricity.click': ('Switch clicks', 'Interrupteur'), 'subtitles.electricity.breaker': ('Breaker snaps', 'Disjoncteur'),
    'block.electricity.motor_bench': ('Motor Workbench', 'Établi à moteurs'), 'block.electricity.outboard_motor': ('Electric Outboard Motor', 'Moteur hors-bord électrique'), 'block.electricity.shaft_motor': ('Electric Shaft Motor', 'Moteur électrique à arbre'),
    'block.electricity.marine_battery': ('Marine Battery (20 kWh)', 'Batterie marine (20 kWh)'), 'block.electricity.dock_charger': ('Dock Charger', 'Borne de quai'), 'block.electricity.boat_desk': ('Helm Desk', 'Pupitre de barre'), 'block.electricity.boat_wheel': ('Boat Wheel', 'Volant de bateau'),
    'block.electricity.boat_throttle': ('Throttle Lever', 'Manette des gaz'), 'block.electricity.boat_display': ('Radar Display', 'Écran radar'), 'block.electricity.boat_console': ('Switch Console', 'Console de commande'), 'block.electricity.nav_light': ('Navigation Light', 'Feu de navigation'),
    'block.electricity.ship_floater': ('Adjustable Floater', 'Flotteur réglable'), 'block.electricity.ballast_pump': ('Ballast Pump', 'Pompe de ballast'),
    'msg.electricity.marine_battery': ('Marine battery: %s %% (%s kWh)', 'Batterie marine : %s %% (%s kWh)'), 'msg.electricity.outboard': ('%s hp, %s km/h at most, propeller %s', '%s ch, %s km/h au plus, hélice %s'),
    'msg.electricity.outboard.wet': ('in the water', "dans l'eau"), 'msg.electricity.outboard.dry': ('out of the water', "hors de l'eau"),
    'tooltip.electricity.marine_battery': ('Charge: %s %% (%s kWh)', 'Charge : %s %% (%s kWh)'),
    'tooltip.electricity.outboard_motor': ('%s hp, %s km/h at most', '%s ch, %s km/h au plus'), 'tooltip.electricity.shaft_motor': ('%s hp, %s RPM at most, %s SU', '%s ch, %s tr/min au plus, %s SU'),
    'subtitles.electricity.motor': ('Electric motor whirs', 'Moteur électrique'), 'subtitles.electricity.horn': ('Fog horn', 'Corne de brume'), 'subtitles.electricity.power': ('Dashboard powers up or down', 'Tableau de bord'),
    'block.electricity.outlet_smart': ('Smart Outlet', 'Prise connectée'), 'block.electricity.shutter_switch': ('Shutter Button', 'Bouton de volet'), 'block.electricity.shutter_switch_smart': ('Smart Shutter Button', 'Bouton de volet connecté'),
    'block.electricity.water_meter': ('Water Meter', "Compteur d'eau"), 'msg.electricity.water.cut': ('Water cut by the water company', "Eau coupée par le service des eaux"), 'msg.electricity.water.quota': ('Water limit reached', "Limite d'eau atteinte : vois avec le service des eaux"),
    'block.electricity.roller_shutter': ('Roller Shutter', 'Volet roulant'), 'block.electricity.roller_shutter_part': ('Roller Shutter', 'Volet roulant'), 'subtitles.electricity.shutter': ('Shutter rolls', 'Volet roulant'),
    'msg.electricity.shutter.none': ('No shutter linked: use the tool case', 'Aucun volet relié : clique sur ce bouton puis sur le volet, mallette en main'), 'msg.electricity.shutter.dead': ('The shutter has no power', "Le volet n'a pas de courant : amène-lui un câble"),
    'msg.electricity.shutter.switch': ('Button chosen, %s linked shutter(s). Click shutters to link them.', 'Bouton choisi, %s volet(s) relié(s). Clique sur les volets à relier.'), 'msg.electricity.shutter.first': ('Click a shutter button first', "Clique d'abord sur un bouton de volet"),
    'msg.electricity.shutter.added': ('Shutter linked (%s)', 'Volet relié (%s)'), 'msg.electricity.shutter.removed': ('Shutter unlinked (%s)', 'Volet délié (%s)'), 'msg.electricity.shutter.far': ('Too far: 40 blocks at most', 'Trop loin : 40 blocs au plus'),
    'msg.electricity.shutter.not_wired': ('This shutter is not wired to the same installation', "Ce volet n'est pas câblé sur la même installation que le bouton"),
    'gui.electricity.oven': ('%s V   %s W', '%s V   %s W'),
}
T.update({k: v for k, v in json.load(open('tools/textes_ecrans.json', encoding='utf-8')).items()} if os.path.exists('tools/textes_ecrans.json') else {})
for f, i in (('en_us', 0), ('fr_fr', 1)):
    save(A + f'lang/{f}.json', {k: v[i] for k, v in T.items()})

# ================================================================ contrôle : chaque modèle cité a son maillage et sa texture, chaque nom utilisé a son texte
manque = []
for f in os.listdir(A + 'blockstates'):
    for m in set(re.findall(r'"electricity:((?:mesh|cable|lamp|glow|glass)/[^"]+)"', open(A + 'blockstates/' + f, encoding='utf-8').read())):
        genre, reste = m.split('/')
        maille, _, tex = reste.partition('--')
        mailles = [] if genre == 'cable' else [maille]
        textures = [maille, maille + '_on'] if genre == 'lamp' else [maille, 'junction'] if genre == 'cable' else ['glass'] if genre == 'glass' else [tex or maille]
        manque += [x for x in [A + f'meshes/{y}.mesh' for y in mailles] + [A + f'textures/block/{t}.png' for t in textures] if not os.path.exists(x)]
manque += [A + f'textures/item/{n}.png' for n in BLOCS + MAIN if not os.path.exists(A + f'textures/item/{n}.png')]
for racine, _, fichiers in os.walk('src/main/java'):
    for f in fichiers:
        manque += [k for k in re.findall(r'"((?:msg|gui|goggles|tooltip)\.electricity\.[a-z_.0-9]*[a-z0-9])"', open(os.path.join(racine, f), encoding='utf-8').read()) if k not in T]
assert not manque, manque
print('ok')

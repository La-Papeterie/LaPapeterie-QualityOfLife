"""Étiquettes imprimées, écrans et cellules solaires, dessinés avant la modélisation. Usage : python tools/blender/etiquettes.py (depuis fabric/)."""
import os
from PIL import Image, ImageDraw, ImageFilter, ImageFont

OUT = 'tools/blender/etiquettes/'
os.makedirs(OUT, exist_ok=True)


def police(t, gras=False):
    return ImageFont.truetype('arialbd.ttf' if gras else 'arial.ttf', t)


def image(w, h, fond):
    im = Image.new('RGB', (w, h), fond)
    return im, ImageDraw.Draw(im)


def eclair(d, x, y, s, c):
    d.polygon([(x + .55 * s, y), (x + .12 * s, y + .58 * s), (x + .44 * s, y + .58 * s), (x + .30 * s, y + s), (x + .86 * s, y + .38 * s), (x + .52 * s, y + .38 * s), (x + .72 * s, y)], fill=c)


# cellules monocristallines demi-découpées, avec leurs fils
im, d = image(1024, 1024, (196, 200, 204))
n, m, g = 4, 6, 7
cw, ch = 1024 / n, 1024 / m
for i in range(n):
    for j in range(m):
        x0, y0, x1, y1 = i * cw + g, j * ch + g, (i + 1) * cw - g, (j + 1) * ch - g
        c = 22
        d.polygon([(x0 + c, y0), (x1 - c, y0), (x1, y0 + c), (x1, y1 - c), (x1 - c, y1), (x0 + c, y1), (x0, y1 - c), (x0, y0 + c)], fill=(9, 14 + (i * 7 + j * 3) % 4, 34 + (i * 5 + j * 11) % 8))
        for k in range(int(y0) + 6, int(y1) - 4, 7):
            d.line([(x0 + 4, k), (x1 - 4, k)], fill=(20, 28, 52))
        for k in range(1, 6):
            x = x0 + (x1 - x0) * k / 6
            d.line([(x, j * ch), (x, (j + 1) * ch)], fill=(150, 156, 164), width=3)
im.save(OUT + 'cellules.png')

# écran du multimètre
im, d = image(512, 256, (170, 186, 160))
d.text((30, 18), 'AUTO   AC', font=police(34, True), fill=(30, 36, 30))
d.text((40, 62), '230.1', font=ImageFont.truetype('consolab.ttf', 150), fill=(18, 22, 18))
d.text((440, 160), 'V', font=police(60, True), fill=(18, 22, 18))
im.save(OUT + 'multimetre.png')

# cadran du sélecteur
im, d = image(512, 512, (24, 25, 27))
import math
for k, (t, c) in enumerate([('OFF', 'white'), ('V~', (255, 90, 70)), ('V=', (255, 90, 70)), ('mV', 'white'), ('Ω', (120, 220, 140)), ('►|', (120, 220, 140)), ('Hz', 'white'), ('A~', (255, 200, 60)), ('A=', (255, 200, 60)), ('mA', (255, 200, 60))]):
    a = math.radians(-90 + 36 * k)
    d.text((256 + 205 * math.cos(a), 256 + 205 * math.sin(a)), t, font=police(44, True), fill=c, anchor='mm')
im.save(OUT + 'selecteur.png')

# plaque de la dynamo
im, d = image(512, 320, (176, 178, 180))
d.rectangle([8, 8, 503, 311], outline=(60, 62, 64), width=5)
d.text((30, 24), 'LA PAPETERIE', font=police(44, True), fill=(28, 30, 32))
d.text((30, 76), 'ALTERNATEUR 50 Hz', font=police(38, True), fill=(28, 30, 32))
for k, t in enumerate(['U  230 V ~      cos φ 0,95', 'P  24 W par tr/min', 'n  8 - 256 tr/min   IP 54']):
    d.text((30, 136 + 52 * k), t, font=police(36), fill=(40, 42, 44))
im.save(OUT + 'plaque.png')

# compteur du tableau
im, d = image(512, 200, (164, 182, 158))
d.text((24, 12), 'kWh', font=police(38, True), fill=(26, 32, 26))
d.text((28, 48), '004 218', font=ImageFont.truetype('consolab.ttf', 118), fill=(18, 22, 18))
im.save(OUT + 'compteur.png')

# bande de repérage des disjoncteurs
im, d = image(1024, 96, (238, 238, 234))
for k, t in enumerate(['LUM', 'PRISES', 'FOUR', 'CUIS.', 'SDB', 'EXT.']):
    d.text((1024 * (k + .5) / 6, 48), t, font=police(40, True), fill=(40, 42, 46), anchor='mm')
    d.line([(1024 * k / 6, 0), (1024 * k / 6, 96)], fill=(180, 180, 176), width=4)
im.save(OUT + 'reperes.png')

# danger électrique
im, d = image(256, 256, (226, 226, 222))
d.polygon([(128, 22), (240, 222), (16, 222)], fill=(20, 20, 20))
d.polygon([(128, 48), (218, 208), (38, 208)], fill=(250, 200, 10))
eclair(d, 78, 92, 104, (20, 20, 20))
im.save(OUT + 'danger.png')

# poste électrique : plaque émaillée
im, d = image(640, 220, (238, 240, 238))
d.rectangle([6, 6, 633, 213], outline=(24, 60, 120), width=8)
d.text((320, 62), 'POSTE ÉLECTRIQUE', font=police(56, True), fill=(20, 50, 110), anchor='mm')
d.text((320, 122), '◄ 48 kV      230 V ►', font=ImageFont.truetype('seguisb.ttf', 46), fill=(30, 32, 36), anchor='mm')
d.text((320, 176), 'Entrée interdite', font=police(36), fill=(170, 24, 20), anchor='mm')
im.save(OUT + 'poste.png')

# tableau général : plaque et centrale de mesure
im, d = image(512, 128, (28, 30, 34))
d.text((256, 64), 'TGBT', font=police(92, True), fill=(236, 238, 240), anchor='mm')
im.save(OUT + 'tgbt.png')
im, d = image(384, 384, (10, 16, 22))
for k, (a, b) in enumerate((('U', '231 V'), ('I', '148 A'), ('P', '34,2 kW'))):
    d.text((26, 66 + 116 * k), a, font=police(52, True), fill=(110, 130, 150), anchor='lm')
    d.text((360, 66 + 116 * k), b, font=ImageFont.truetype('consolab.ttf', 74), fill=(120, 225, 255), anchor='rm')
im.save(OUT + 'mesure.png')

# entrée et sortie : tension, et flèche qui entre dans le cercle ou qui en sort
for nom, volts, entre in (('entree48', '48 kV', True), ('entree400', '400 V', True), ('sortie230', '230 V', False)):
    c = (214, 92, 14) if entre else (18, 128, 66)
    im, d = image(512, 512, (244, 244, 240))
    d.rounded_rectangle([10, 10, 501, 501], 46, outline=c, width=20)
    d.ellipse([256, 66, 456, 266], outline=c, width=24)
    a, b = (56, 330) if entre else (300, 420)
    if entre:
        d.line([(50, 166), (330, 166)], fill=c, width=34)
        d.polygon([(388, 166), (306, 104), (306, 228)], fill=c)
    else:
        d.ellipse([56, 66, 256, 266], outline=c, width=24)
        d.ellipse([240, 50, 480, 282], fill=(244, 244, 240))
        d.line([(156, 166), (400, 166)], fill=c, width=34)
        d.polygon([(466, 166), (384, 104), (384, 228)], fill=c)
    d.text((256, 384), volts, font=police(150, True), fill=(24, 26, 30), anchor='mm')
    im.save(OUT + nom + '.png')

# marque de la batterie
im, d = image(512, 160, (212, 212, 207))
eclair(d, 20, 22, 116, (120, 124, 130))
d.text((160, 40), '10 kWh', font=police(76), fill=(120, 124, 130))
im.save(OUT + 'batterie.png')

# afficheur du four
im, d = image(512, 160, (4, 5, 6))
d.text((256, 80), '18:30   200°', font=ImageFont.truetype('consolab.ttf', 74), fill=(120, 215, 255), anchor='mm')
im.save(OUT + 'four.png')

# couvercle de la mallette
im, d = image(512, 512, (236, 176, 20))
eclair(d, 120, 100, 300, (24, 24, 26))
im.save(OUT + 'mallette.png')
# vitre du four, éteinte puis chaude
def vitre(nom, chaud):
    im, d = image(512, 344, (6, 6, 7))
    px = im.load()
    for y in range(344):
        for x in range(512):
            k = max(0, 1 - ((x - 256) / 300) ** 2 - ((y - 190) / 230) ** 2)
            px[x, y] = (int(6 + 249 * k), int(5 + 128 * k * k), int(4 + 30 * k ** 3)) if chaud else (int(6 + 16 * k), int(6 + 15 * k), int(7 + 14 * k))
    for y in (120, 210, 300):
        d.line([(24, y), (488, y)], fill=(70, 26, 8) if chaud else (58, 60, 62), width=5)
        for x in range(40, 488, 26):
            d.line([(x, y - 7), (x, y + 7)], fill=(92, 36, 10) if chaud else (44, 46, 48), width=3)
    im.filter(ImageFilter.GaussianBlur(1.2)).save(nom)


vitre(OUT + 'vitre.png', False)
B = 'src/main/resources/assets/electricity/textures/block/'
os.makedirs(B, exist_ok=True)
vitre(B + 'four_chaud.png', True)
im, d = image(16, 16, (70, 235, 130))
im.save(B + 'led_vert.png')

# Planche nette des étiquettes : posée par-dessus la cuisson, à pleine résolution (modeles.py, MARQUES)
import json
PLACES = {'entree48': (0, 0), 'entree400': (544, 0), 'sortie230': (1088, 0), 'danger': (1632, 0), 'poste': (0, 544), 'compteur': (672, 544), 'mesure': (1632, 544), 'reperes': (0, 808), 'tgbt': (1056, 808)}
planche, ou = Image.new('RGB', (2048, 1024), (225, 225, 221)), {}
for nom, (x, y) in PLACES.items():
    e = Image.open(OUT + nom + '.png').convert('RGB')
    planche.paste(e.resize((e.width + 32, e.height + 32)), (x, y))  # bord étiré : rien ne déborde de loin
    planche.paste(e, (x + 16, y + 16))
    ou[nom] = [(x + 16) / 2048, (y + 16) / 1024, (x + 16 + e.width) / 2048, (y + 16 + e.height) / 1024]
planche.save(B + 'marques.png')
json.dump(ou, open(OUT + 'marques.json', 'w'), indent=1)
print('ok')

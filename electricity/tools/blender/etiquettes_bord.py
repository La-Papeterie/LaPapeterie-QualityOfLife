"""Icônes et étiquettes des commandes de bord. Usage : python tools/blender/etiquettes_bord.py (depuis electricity/)."""
import math, os
from PIL import Image, ImageDraw, ImageFont

OUT = 'tools/blender/etiquettes/'
B, F = (236, 240, 244), (30, 32, 36)


def police(t): return ImageFont.truetype('arialbd.ttf', t)


def bouton(nom, dessin):
    im = Image.new('RGB', (512, 512), F)
    dessin(ImageDraw.Draw(im))
    im.resize((256, 256), Image.LANCZOS).save(OUT + 'bord_' + nom + '.png')


def contact(d):
    d.arc([136, 136, 376, 376], -55, 235, fill=B, width=36)
    d.rounded_rectangle([238, 96, 274, 262], 18, fill=B)


def feux(d):
    d.chord([96, 156, 316, 356], 90, 270, fill=B)
    d.rectangle([204, 156, 232, 356], fill=B)
    for k in range(4): d.line([(268, 176 + 53 * k), (404, 176 + 53 * k)], fill=B, width=24)


def corne(d):
    d.polygon([(110, 216), (190, 216), (300, 130), (300, 382), (190, 296), (110, 296)], fill=B)
    for r in (70, 120): d.arc([300 - r, 256 - r, 300 + r, 256 + r], -48, 48, fill=B, width=24)


def ancre(d):
    d.ellipse([222, 86, 290, 154], outline=B, width=20)
    d.line([(256, 150), (256, 410)], fill=B, width=28)
    d.line([(186, 196), (326, 196)], fill=B, width=26)
    d.arc([126, 170, 386, 414], 12, 168, fill=B, width=28)
    for s in (-1, 1): d.polygon([(256 + s * 158, 282), (256 + s * 96, 306), (256 + s * 140, 352)], fill=B)


def cap(d):
    d.ellipse([110, 110, 402, 402], outline=B, width=22)
    d.polygon([(256, 140), (300, 262), (256, 240), (212, 262)], fill=B)
    d.polygon([(256, 372), (286, 270), (226, 270)], fill=(120, 128, 136))


def quille(d):
    d.polygon([(110, 250), (402, 250), (346, 336), (166, 336)], fill=B)
    d.polygon([(246, 110), (246, 232), (156, 232)], fill=B)
    d.polygon([(268, 140), (268, 232), (340, 232)], fill=B)
    for k in range(3): d.arc([106 + 100 * k, 356, 206 + 100 * k, 420], 180, 360, fill=B, width=20)


for f in (contact, feux, corne, ancre, cap, quille): bouton(f.__name__, f)
for n, t in (('contact', 'CONTACT'), ('feux', 'FEUX'), ('corne', 'CORNE'), ('ancre', 'ANCRE'), ('cap', 'CAP AUTO'), ('quille', 'À L\'EAU')):
    im = Image.new('RGB', (384, 64), (46, 49, 54))
    ImageDraw.Draw(im).text((192, 33), t, font=police(50), fill=B, anchor='mm')
    im.save(OUT + 'bord_nom_' + n + '.png')

im = Image.new('RGB', (768, 256), (28, 30, 33))
d = ImageDraw.Draw(im)
d.text((28, 22), 'LA PAPETERIE MARINE', font=police(56), fill=B)
d.text((28, 96), 'LiFePO4  ·  20 kWh', font=police(68), fill=(255, 150, 40))
d.text((28, 184), '100 kW max   IP67', font=police(44), fill=(160, 168, 176))
im.save(OUT + 'bord_batterie.png')

im = Image.new('RGB', (1024, 192), (236, 240, 243))
d = ImageDraw.Draw(im)
d.text((512, 100), 'PAPETERIE  e-DRIVE', font=police(94), fill=(24, 60, 110), anchor='mm')
im.save(OUT + 'bord_moteur.png')

im = Image.new('RGB', (512, 768), (244, 246, 247))
d = ImageDraw.Draw(im)
d.polygon([(290, 90), (150, 360), (246, 360), (206, 560), (366, 270), (264, 270), (330, 90)], fill=(20, 120, 220))
d.text((256, 650), 'QUAI  7 kW', font=police(76), fill=(30, 40, 52), anchor='mm')
im.save(OUT + 'bord_borne.png')

im = Image.new('RGB', (512, 160), (24, 26, 29))
d = ImageDraw.Draw(im)
for x, t in ((70, 'AR'), (256, 'N'), (442, 'AV')): d.text((x, 80), t, font=police(84), fill=B, anchor='mm')
im.save(OUT + 'bord_gaz.png')
print('ok')

"""Images nettes des modèles (écrans, affiches, étiquettes) : python tools/modeles/images.py. Sorties dans textures/block/b3d/img de chaque module."""
import math, os, random
from PIL import Image, ImageDraw, ImageFilter, ImageFont

R = os.path.join(os.path.dirname(os.path.abspath(__file__)), '..', '..')
MOD = dict(m='multimedia/src/main/resources/assets/multimedia', e='economie/src/main/resources/assets/lapapeterie_economie', v='vehicules/src/main/resources/assets/lapapeterie_vehicules', p='persomanager/src/main/resources/assets/persomanager')
K = 2  # dessiné deux fois plus grand, puis réduit : bords lisses


def F(t, gras=True):
    return ImageFont.truetype('C:/Windows/Fonts/' + ('seguisb.ttf' if gras else 'segoeui.ttf'), int(t * K))


class Toile:
    def __init__(s, w, h, fond):
        s.w, s.h = w, h
        s.im = Image.new('RGBA', (w * K, h * K), fond)
        s.d = ImageDraw.Draw(s.im)

    def degrade(s, a, b, x0=0, y0=0, x1=None, y1=None):
        x1, y1 = x1 or s.w, y1 or s.h
        for y in range(int(y0 * K), int(y1 * K)):
            t = (y / K - y0) / (y1 - y0)
            s.d.line([(x0 * K, y), (x1 * K, y)], fill=tuple(int(p + (q - p) * t) for p, q in zip(a, b)) + (255,))

    def rect(s, x0, y0, x1, y1, c, r=0):
        s.d.rounded_rectangle([x0 * K, y0 * K, x1 * K, y1 * K], r * K, fill=c)

    def rond(s, x, y, r, c, bord=None, e=1):
        s.d.ellipse([(x - r) * K, (y - r) * K, (x + r) * K, (y + r) * K], fill=c, outline=bord, width=int(e * K))

    def poly(s, pts, c):
        s.d.polygon([(x * K, y * K) for x, y in pts], fill=c)

    def trait(s, pts, c, e=1):
        s.d.line([(x * K, y * K) for x, y in pts], fill=c, width=max(1, int(e * K)), joint='curve')

    def texte(s, x, y, t, taille, c, a='mm', gras=True, large=None):
        f = F(taille, gras)
        while large and s.d.textlength(t, font=f) > large * K:
            taille *= .95
            f = F(taille, gras)
        s.d.text((x * K, y * K), t, font=f, fill=c, anchor=a)

    def ecrit(s, m, n):
        p = os.path.join(R, MOD[m], 'textures/block/b3d/img', n + '.png')
        os.makedirs(os.path.dirname(p), exist_ok=True)
        # multiples de 16 : sinon tout l'atlas perd ses mipmaps
        s.im.resize((round(s.w / 16) * 16, round(s.h / 16) * 16), Image.LANCZOS).save(p, optimize=True)


def bureau(n, w, h, icones):
    t = Toile(w, h, '#1B2A6B')
    t.degrade((34, 52, 140), (150, 70, 170))
    for i in range(5):
        x, y, r = w * (.15 + .2 * i), h * (.35 + .3 * math.sin(i * 1.7)), h * .5
        g = Image.new('RGBA', t.im.size, (0, 0, 0, 0))
        ImageDraw.Draw(g).ellipse([(x - r) * K, (y - r) * K, (x + r) * K, (y + r) * K], fill=((60, 140, 255), (255, 90, 160), (120, 90, 255), (40, 200, 220), (255, 140, 90))[i] + (70,))
        t.im.alpha_composite(g.filter(ImageFilter.GaussianBlur(h * .16 * K)))
    t.d = ImageDraw.Draw(t.im)
    t.rect(0, 0, w, h * .045, (255, 255, 255, 60))
    c = ['#F7A531', '#2F9BFF', '#3BC46B', '#9B6BFF', '#FF5A5F', '#FFFFFF', '#1FC8C0', '#FF7A3D']
    if icones:
        for i in range(8):
            x, y = w * (.16 + .225 * (i % 4)), h * (.26 + .26 * (i // 4))
            t.rect(x - h * .075, y - h * .075, x + h * .075, y + h * .075, c[i], h * .03)
    L = h * .075
    t.rect(w / 2 - 4.2 * L, h * .87, w / 2 + 4.2 * L, h * .97, (255, 255, 255, 70), h * .03)
    for i in range(8):
        x = w / 2 - 3.5 * L + i * L
        t.rect(x - L * .38, h * .92 - L * .38, x + L * .38, h * .92 + L * .38, c[i], L * .18)
    t.ecrit('m', n)


bureau('bureau', 512, 336, True)
bureau('portable', 512, 344, False)

t = Toile(512, 320, '#10141C')
random.seed(4)
t.rect(0, 0, 512, 22, '#1C222E')
for i, c in enumerate(('#FF5F57', '#FEBC2E', '#28C840')):
    t.rond(14 + i * 16, 11, 5, c)
t.rect(0, 22, 92, 320, '#161B26')
for i in range(12):
    t.rect(14, 36 + i * 20, 14 + random.randint(30, 64), 42 + i * 20, '#4A566B', 3)
for i in range(22):
    x, ind = 112 + 14 * random.randint(0, 3), 34 + i * 13
    for k in range(random.randint(1, 5)):
        l = random.randint(18, 70)
        if x + l > 500:
            break
        t.rect(x, ind, x + l, ind + 6, random.choice(['#7FB6FF', '#C792EA', '#82E0AA', '#F5B971', '#8A97AD']), 3)
        x += l + 8
t.ecrit('m', 'code')

t = Toile(512, 392, '#15100C')
t.rect(0, 0, 96, 392, '#1F1812')
for i in range(6):
    t.rect(20, 30 + i * 56, 76, 48 + i * 56, '#E6A93B' if i == 1 else '#54483A', 6)
t.rect(124, 26, 484, 236, '#5E1F1B', 12)
t.poly([(280, 92), (280, 170), (346, 131)], '#FFF6E5')
t.texte(130, 268, 'SÉANCE 20h30 · SALLE 1', 22, '#FFF6E5', 'lm')
t.rect(124, 296, 484, 304, '#3A3026', 4)
t.rect(124, 296, 330, 304, '#E6A93B', 4)
t.rond(330, 300, 9, '#FFF6E5')
for i in range(3):
    t.rect(124 + i * 124, 326, 236 + i * 124, 366, '#2C241C', 8)
    t.texte(180 + i * 124, 346, ('LECTURE', 'PAUSE', 'STOP')[i], 17, '#E6A93B')
t.ecrit('m', 'regie1')
t = Toile(512, 392, '#15100C')
t.rect(0, 0, 512, 44, '#1F1812')
t.texte(20, 22, 'LUMIÈRES ET SON', 20, '#E6A93B', 'lm')
for i in range(8):
    x, v = 50 + i * 58, (.8, .45, .6, .7, .9, .3, .55, .75)[i]
    t.rect(x - 4, 70, x + 4, 300, '#3A3026', 4)
    t.rect(x - 4, 300 - 230 * v, x + 4, 300, '#E6A93B', 4)
    t.rect(x - 17, 291 - 230 * v, x + 17, 309 - 230 * v, '#FFF6E5', 5)
    t.texte(x, 326, ('SALLE', 'MARCHES', 'MURS', 'RIDEAU', 'SON', 'SUB', 'CLIM', 'NÉON')[i], 11, '#A99A84')
for i in range(4):
    t.rect(24 + i * 120, 346, 130 + i * 120, 378, ('#2E7D4F', '#7A2A24', '#2C241C', '#2C241C')[i], 6)
t.ecrit('m', 'regie2')

for n, a, b, c, titre, sous in (('affiche1', (24, 26, 74), (122, 60, 110), '#FFD48A', 'LES DEUX LUNES', 'UN FILM DE PAPIER'), ('affiche2', (8, 40, 52), (18, 128, 120), '#FFF1C9', 'GRAND LARGE', 'L\'AVENTURE COMMENCE')):
    t = Toile(384, 528, '#000')
    t.degrade(a, b)
    t.rond(192, 190, 92, c)
    if n == 'affiche1':
        t.rond(268, 120, 30, (255, 236, 200, 255))
        t.poly([(0, 330), (92, 232), (160, 300), (246, 200), (384, 340), (384, 528), (0, 528)], '#15122B')
        t.poly([(0, 400), (130, 300), (230, 372), (330, 290), (384, 330), (384, 528), (0, 528)], '#0C0A1C')
    else:
        for i in range(5):
            t.poly([(0, 300 + i * 34)] + [(x, 300 + i * 34 + 12 * math.sin(x / 38 + i * 1.4)) for x in range(0, 385, 8)] + [(384, 528), (0, 528)], (10, 96 - i * 14, 104 - i * 13, 255))
        t.poly([(150, 300), (240, 300), (226, 324), (164, 324)], '#3B2417')
        t.poly([(196, 180), (196, 292), (256, 292)], '#FFF8EA')
        t.poly([(188, 200), (188, 292), (146, 292)], '#F0D9B0')
    t.texte(192, 432, titre, 40, '#FFFFFF', large=350)
    t.texte(192, 466, sous, 17, c, large=330)
    t.rect(60, 488, 324, 489.5, (255, 255, 255, 120))
    t.texte(192, 506, 'AU CINÉMA LA PAPETERIE', 13, '#FFFFFFB0', large=330)
    t.ecrit('m', n)

t = Toile(512, 256, '#0E1218')
t.rect(0, 0, 196, 256, '#E8AE43')
t.texte(98, 116, '1', 190, '#15120C')
t.texte(98, 226, 'SALLE', 26, '#15120C')
t.texte(224, 52, 'LES DEUX LUNES', 31, '#FFFFFF', 'lm', large=270)
t.rect(224, 82, 306, 112, '#3BC46B', 10)
t.texte(265, 97, 'VOSTFR', 17, '#0E1218')
t.texte(322, 97, '1 h 52', 20, '#A9B4C2', 'lm')
t.texte(224, 184, '20h30', 86, '#E8AE43', 'lm')
t.ecrit('m', 'seance')

t = Toile(512, 256, '#0F7F4C')
t.rect(10, 10, 502, 246, '#0F7F4C', 8)
t.d.rounded_rectangle([14 * K, 14 * K, 498 * K, 242 * K], 8 * K, outline='#EFFFF4', width=4 * K)
w = '#F6FFF9'
t.rond(166, 60, 20, w)
t.trait([(160, 88), (140, 150)], w, 30)
t.trait([(158, 94), (206, 118), (232, 104)], w, 13)
t.trait([(150, 94), (112, 112), (98, 146)], w, 13)
t.trait([(142, 148), (186, 172), (180, 220)], w, 17)
t.trait([(136, 148), (112, 188), (62, 196)], w, 17)
t.rect(330, 44, 452, 220, w)
t.rect(346, 60, 436, 220, '#0F7F4C')
t.poly([(256, 116), (296, 116), (296, 94), (328, 130), (296, 166), (296, 144), (256, 144)], w)
t.ecrit('m', 'sortie')

# claviers, consoles
def clavier(n, w, h, fond, touche, lettre):
    t = Toile(w, h, fond)
    k, y0 = (w - 24) / 15, 12
    for r, txt in enumerate(('²1234567890)=', 'AZERTYUIOP^$', 'QSDFGHJKLMù*', '<WXCVBN,;:!')):
        x = 12 + r * k * .42
        i = 0
        while x + k * .9 < w - 10:
            t.rect(x, y0 + r * (h - 24) / 5, x + k * .88, y0 + r * (h - 24) / 5 + (h - 24) / 5 * .86, touche, 4)
            if i < len(txt):
                t.texte(x + k * .44, y0 + r * (h - 24) / 5 + (h - 24) / 5 * .42, txt[i], k * .42, lettre)
            x += k
            i += 1
    y = y0 + 4 * (h - 24) / 5
    for a, b in ((12, 60), (64, 100), (104, 140), (144, w - 160), (w - 156, w - 120), (w - 116, w - 80), (w - 76, w - 12)):
        t.rect(a, y, b, y + (h - 24) / 5 * .86, touche, 4)
    t.ecrit('m', n)


clavier('clavier', 512, 180, '#17191D', '#2A2E35', '#C9D2DE')
clavier('clavier_portable', 512, 220, '#101114', '#1E2024', '#C9D2DE')

t = Toile(512, 200, '#1B1713')
for i in range(12):
    x, v = 36 + i * 28, (.7, .3, .5, .8, .2, .6, .45, .75, .35, .65, .5, .25)[i]
    t.rect(x - 2.5, 18, x + 2.5, 108, '#000000', 2)
    t.rect(x - 9, 100 - 82 * v, x + 9, 112 - 82 * v, '#D8D2C6', 3)
    t.rect(x - 9, 122, x + 9, 138, ('#E6A93B', '#5A5148', '#C23B33')[i % 3], 3)
    t.rect(x - 9, 148, x + 9, 164, '#4A433B', 3)
for i in range(8):
    t.rond(400 + i % 4 * 28, 36 + i // 4 * 36, 11, '#2B2620', '#8C7F6C', 2)
    t.trait([(400 + i % 4 * 28, 36 + i // 4 * 36), (406 + i % 4 * 28, 29 + i // 4 * 36)], '#FFF6E5', 2)
t.rect(388, 100, 498, 180, '#0B2A1C', 5)
t.texte(443, 126, 'SALLE 1', 20, '#4CE08A')
t.texte(443, 156, '20:30', 26, '#4CE08A')
t.ecrit('m', 'pupitre_regie')

t = Toile(256, 96, '#07182E')
t.rect(10, 10, 100, 34, '#2F6BFF', 5)
t.texte(55, 22, 'MODE', 16, '#FFFFFF')
t.texte(118, 22, 'DMX 001', 17, '#9CC4FF', 'lm')
t.texte(14, 66, 'PAN 128  TILT 064', 18, '#FFFFFF', 'lm')
t.ecrit('m', 'afficheur')

t = Toile(256, 160, '#0C1B4A')
t.degrade((18, 46, 130), (10, 22, 70))
t.texte(128, 46, 'BILLETS', 38, '#FFFFFF')
t.rect(28, 78, 228, 108, '#E8AE43', 8)
t.texte(128, 93, 'TOUCHER POUR ACHETER', 14, '#15120C')
t.texte(128, 132, 'Carte · Pièces', 16, '#9CC4FF')
t.ecrit('m', 'ecran_billets')
for n, c, x in (('scan_non', '#20262C', 'SCANNEZ'), ('scan_oui', '#17B25A', 'VALIDE')):
    t = Toile(192, 128, c)
    t.texte(96, 50, x, 30, '#FFFFFF' if n == 'scan_oui' else '#7F8C99')
    for i in range(23):
        t.rect(30 + i * 6, 78, 30 + i * 6 + (1.5 + i * 7 % 4), 112, '#FFFFFF' if n == 'scan_oui' else '#4A545E')
    t.ecrit('m', n)

t = Toile(256, 64, '#F2F3F3')
t.texte(20, 32, 'La Papeterie box', 24, '#5B6470', 'lm', gras=False)
t.ecrit('m', 'box')
t = Toile(256, 128, '#101317')
t.texte(20, 30, 'Imprimer', 26, '#FFFFFF', 'lm')
for i in range(3):
    t.rect(20 + i * 76, 54, 86 + i * 76, 108, ('#2F9BFF', '#3BC46B', '#F7A531')[i], 10)
t.ecrit('m', 'ecran_imprimante')


# bouteilles : étiquettes qui font le tour
def etiquette(n, fond, encre, titre, sous, bande):
    t = Toile(512, 160, fond)
    t.rect(0, 0, 512, 12, bande)
    t.rect(0, 148, 512, 160, bande)
    for x in (128, 384):
        t.texte(x, 66, titre, 46, encre, large=220)
        t.texte(x, 112, sous, 20, encre, large=210)
    t.ecrit('m', n)


for a in (('et_biere', '#F3E3BE', '#4A2A10', 'BLONDE', 'BRASSERIE DU PORT · 5°', '#B8862B'), ('et_champagne', '#F7F1DE', '#1E1A12', 'Cuvée d\'Or', 'BRUT · CHAMPAGNE', '#C79A3A'), ('et_cola', '#C8161D', '#FFFFFF', 'Cola', 'GOÛT ORIGINAL', '#FFFFFF'),
          ('et_grenadine', '#FFFFFF', '#B3122A', 'GRENADINE', 'SIROP', '#B3122A'), ('et_jus_orange', '#FFF4DF', '#E0700A', 'ORANGE', 'PUR JUS', '#F08A1C'), ('et_jus_pomme', '#F6FAE6', '#5B8A1E', 'POMME', 'PUR JUS', '#8DBB3A'),
          ('et_limonade', '#F4FBFF', '#2A73B8', 'Limonade', 'À L\'ANCIENNE', '#F2C93A'), ('et_pastis', '#12397E', '#FFD85A', 'PASTIS', 'DU SUD · 45°', '#FFD85A'), ('et_rhum', '#F0D9A8', '#4B230C', 'RHUM VIEUX', 'DES ÎLES · 40°', '#8A3B16'),
          ('et_soda_orange', '#1F4FB8', '#FFFFFF', 'Orange', 'SODA PÉTILLANT', '#FF8A1C'), ('et_vodka', '#F4F7FB', '#17358F', 'VODKA', 'PURE · 40°', '#C22A33'), ('et_whisky', '#15120F', '#E8C27A', 'WHISKY', 'N° 7 · 12 ANS', '#E8C27A'), ('et_gin', '#EAF3F0', '#1E5A4B', 'GIN', 'LONDON DRY', '#1E5A4B')):
    etiquette(*a)

# friandises
t = Toile(256, 288, '#E0457E')
random.seed(2)
for i in range(46):
    x, y = random.randint(14, 242), random.randint(14, 274)
    t.rond(x, y, random.randint(8, 15), random.choice(['#FFD23F', '#59C3F0', '#FFFFFF', '#8EE07A', '#FF8FB8']))
t.rect(26, 96, 230, 190, '#FFFFFF', 22)
t.texte(128, 132, 'BONBONS', 42, '#D01F62', large=180)
t.texte(128, 168, 'acidulés', 24, '#8A1C49')
t.ecrit('m', 'bonbons')
t = Toile(512, 160, '#C4161D')
for i in range(16):
    t.rect(i * 32, 0, i * 32 + 16, 160, '#FBF3E2')
for x in (128, 384):
    t.rect(x - 84, 46, x + 84, 114, '#C4161D', 16)
    t.texte(x, 80, 'POP CORN', 32, '#FFE08A', large=150)
t.ecrit('m', 'popcorn')
t = Toile(512, 128, '#BF1A20')
for i in range(16):
    t.rect(i * 32, 0, i * 32 + 16, 128, '#FBF3E2')
t.rect(116, 22, 396, 106, '#BF1A20', 20)
t.texte(256, 64, 'POP CORN', 56, '#FFE08A', large=250)
t.ecrit('m', 'fronton_popcorn')
t = Toile(512, 160, '#C4161D')
t.poly([(0, 110)] + [(x, 96 + 22 * math.sin(x / 512 * 4 * math.pi)) for x in range(0, 513, 8)] + [(512, 160), (0, 160)], '#FBF3E2')
for x in (128, 384):
    t.texte(x, 52, 'SODA', 52, '#FFFFFF')
t.ecrit('m', 'soda')
t = Toile(256, 96, '#C4161D')
t.texte(128, 48, 'SNACKS', 50, '#FFFFFF')
t.ecrit('m', 'snacks')
t = Toile(128, 192, '#17191D')
t.rect(12, 12, 116, 60, '#0B2A1C', 6)
t.texte(64, 36, '2,50 €', 26, '#4CE08A')
for i in range(12):
    t.rect(20 + i % 3 * 32, 72 + i // 3 * 28, 44 + i % 3 * 32, 94 + i // 3 * 28, '#3A4048', 5)
    t.texte(32 + i % 3 * 32, 83 + i // 3 * 28, '123456789✕0✓'[i] if i not in (9, 11) else ('C', 'OK')[i > 9], 14, '#FFFFFF')
t.ecrit('m', 'pave_snack')

# sport
t = Toile(256, 256, (0, 0, 0, 0))
t.rond(128, 128, 126, '#17181B')
t.rond(128, 128, 112, None, '#C8252C', 7)
t.rond(128, 128, 52, '#101113', '#3A3D42', 4)
t.rond(128, 128, 20, '#B9BEC6')
t.texte(128, 50, '20', 44, '#F2F4F7')
t.texte(128, 208, 'KG', 26, '#F2F4F7')
t.ecrit('m', 'disque20')
t = Toile(256, 128, '#0B0E12')
t.texte(20, 34, '8.5 km/h', 32, '#4CE08A', 'lm')
t.texte(236, 34, '12:40', 28, '#FFFFFF', 'rm')
t.trait([(20 + i * 12, 96 - 26 * abs(math.sin(i * .6)) - i) for i in range(19)], '#2F9BFF', 4)
t.ecrit('m', 'ecran_tapis')
t = Toile(256, 64, (0, 0, 0, 0))
t.texte(128, 32, 'PAPETERIE GYM', 28, '#FFFFFF')
t.ecrit('m', 'logo_gym')
print('images faites')
t = Toile(256, 64, (0, 0, 0, 0))
t.texte(128, 30, 'PAPIER', 44, '#D8DDE4')
t.ecrit('m', 'logo_enceinte')
# emblème du téléphone : une feuille au coin plié et sa ligne d'écriture
for nom, clair, pli in (('logo_tel', '#E9ECF1', '#AEB5C0'), ('logo_tel_fonce', '#4A4E56', '#8B909A')):
    t = Toile(128, 128, (0, 0, 0, 0))
    t.poly([(28, 12), (76, 12), (102, 38), (102, 116), (28, 116)], clair)
    t.poly([(76, 12), (102, 38), (76, 38)], pli)
    t.trait([(42, 62), (52, 52), (62, 72), (72, 52), (82, 66), (90, 62)], pli, 7)
    t.rect(42, 88, 80, 95, pli)
    t.ecrit('m', nom)
t = Toile(256, 48, '#F2B705')
for i in range(-2, 12):
    t.poly([(i * 28, 48), (i * 28 + 14, 48), (i * 28 + 38, 0), (i * 28 + 24, 0)], '#17181B')
t.ecrit('m', 'danger')
t = Toile(256, 48, (0, 0, 0, 0))
t.texte(128, 23, 'PAPETERIE  DJ-2', 26, '#DDE3EA')
t.ecrit('m', 'logo_dj')
t = Toile(512, 80, '#17181B')
t.rect(0, 0, 512, 6, '#C8252C')
t.rect(0, 74, 512, 80, '#C8252C')
for x in (128, 384):
    t.texte(x, 40, 'PAPETERIE', 36, '#FFFFFF')
t.ecrit('m', 'bande_sac')
# ------------------------------------------------------------------ magasin
t = Toile(256, 176, '#0A1E3C')
t.degrade((16, 60, 120), (8, 24, 58))
t.texte(128, 44, 'BIENVENUE', 34, '#FFFFFF')
for i, x in enumerate(('RETRAIT', 'SOLDE', 'DÉPÔT', 'VIREMENT')):
    t.rect(14 + i % 2 * 118, 76 + i // 2 * 46, 124 + i % 2 * 118, 114 + i // 2 * 46, '#2F6FB8', 6)
    t.texte(69 + i % 2 * 118, 95 + i // 2 * 46, x, 17, '#FFFFFF')
t.ecrit('e', 'ecran_dab')
t = Toile(256, 48, '#1B4E9B')
t.texte(128, 23, 'BANQUE 24/24', 28, '#FFFFFF')
t.ecrit('e', 'bandeau_dab')
t = Toile(256, 48, '#1B4E9B')
t.texte(128, 23, 'RETRAIT', 32, '#FFFFFF')
t.ecrit('e', 'bandeau_retrait')
t = Toile(256, 208, '#22262C')
for i, x in enumerate('123A456B789C*0#D'):
    c = {'A': '#C0392B', 'B': '#E0A21C', 'C': '#27AE60', 'D': '#4A5058'}.get(x, '#C9CED4')
    t.rect(10 + i % 4 * 61, 8 + i // 4 * 49, 64 + i % 4 * 61, 50 + i // 4 * 49, c, 7)
    t.texte(37 + i % 4 * 61, 28 + i // 4 * 49, {'A': 'X', 'B': '<', 'C': 'OK', 'D': ''}.get(x, x), 24, '#FFFFFF' if x in 'ABCD' else '#1B1E22')
t.ecrit('e', 'clavier_dab')
t = Toile(256, 96, '#0C0F13')
t.texte(128, 34, 'ARTICLES', 22, '#7FB894')
t.texte(128, 66, '0,00 €', 34, '#5CFF9A')
t.ecrit('e', 'ecran_vendeur')
t = Toile(256, 48, '#1E6FB8')
t.texte(128, 23, 'BOISSONS FRAÎCHES', 23, '#FFFFFF')
t.ecrit('e', 'bandeau_frigo')
t = Toile(256, 48, '#2F8F57')
t.texte(128, 23, 'PRODUITS DU JOUR', 23, '#FFFFFF')
t.ecrit('e', 'bandeau_etal')
t = Toile(256, 128, '#D9DEE3')
for i in range(12):
    t.rect(12 + i % 6 * 39, 14 + i // 6 * 32, 44 + i % 6 * 39, 40 + i // 6 * 32, '#F7F9FB', 5)
    t.texte(28 + i % 6 * 39, 27 + i // 6 * 32, '789456123,0€'[i], 17, '#2A3038')
t.rect(12, 82, 118, 114, '#C0392B', 5)
t.texte(65, 98, 'ANNULER', 17, '#FFFFFF')
t.rect(126, 82, 239, 114, '#27AE60', 5)
t.texte(182, 98, 'TOTAL', 18, '#FFFFFF')
t.ecrit('e', 'clavier_caisse')

# ------------------------------------------------------------------ véhicules
t = Toile(256, 160, '#0B1D4F')
t.rect(0, 0, 256, 34, '#FFFFFF')
t.rect(0, 0, 85, 34, '#1F3F94')
t.rect(171, 0, 256, 34, '#D22B35')
t.texte(128, 17, 'Démarches', 18, '#0B1D4F', large=80)
for i, x in enumerate(('CARTE GRISE', 'PERMIS', 'IDENTITÉ')):
    t.rect(16, 44 + i * 38, 240, 76 + i * 38, '#2C4FA8', 6)
    t.texte(28, 60 + i * 38, x, 18, '#FFFFFF', 'lm')
    t.texte(226, 60 + i * 38, '›', 24, '#FFFFFF')
t.ecrit('v', 'ecran_prefecture')
t = Toile(256, 48, '#12256B')
t.texte(128, 23, 'PRÉFECTURE', 30, '#FFFFFF')
t.ecrit('v', 'bandeau_prefecture')
t = Toile(256, 160, '#F4F5F2')
t.rect(0, 0, 256, 34, '#C22A2F')
t.texte(128, 17, 'CONTRÔLE AUTOMATIQUE', 17, '#FFFFFF')
for i in range(6):
    t.rect(18, 50 + i * 16, 238 - (i * 37 % 60), 57 + i * 16, '#8C9299', 3)
t.ecrit('v', 'notice')
t = Toile(64, 256, '#F2B705')
for i in range(-2, 11):
    t.poly([(0, i * 32 + 32), (64, i * 32), (64, i * 32 + 16), (0, i * 32 + 48)], '#17181B')
t.ecrit('v', 'bande')
t = Toile(256, 48, '#D22B35')
t.texte(128, 23, 'CARBURANTS', 29, '#FFFFFF')
t.ecrit('v', 'bandeau_pompe')
# ------------------------------------------------------------------ armoires
for n, c in (('chapeau', '#F2E3B8'), ('haut', '#F2E3B8'), ('bas', '#F2E3B8'), ('chaussure', '#F2E3B8')):
    t = Toile(192, 128, '#241C16')
    if n == 'chapeau':
        t.d.ellipse([34 * K, 76 * K, 158 * K, 102 * K], fill=c)
        t.poly([(64, 88), (70, 40), (122, 40), (128, 88)], c)
        t.rect(66, 70, 126, 80, '#8A4B2A')
    elif n == 'haut':
        t.poly([(66, 28), (84, 28), (96, 40), (108, 28), (126, 28), (156, 48), (142, 68), (130, 60), (130, 106), (62, 106), (62, 60), (50, 68), (36, 48)], c)
    elif n == 'bas':
        t.poly([(66, 24), (126, 24), (134, 108), (106, 108), (96, 52), (86, 108), (58, 108)], c)
    else:
        t.poly([(40, 44), (76, 44), (92, 62), (140, 72), (152, 88), (152, 98), (40, 98)], c)
        t.rect(40, 92, 152, 102, '#8A4B2A')
    t.ecrit('p', n)
print('images magasin faites')


# ------------------------------------------------------------------ blocs pleins : seule la texture change (le jeu cache leurs faces entre voisins)
def bloc(im, n):
    im.resize((256, 256), Image.LANCZOS).convert('RGB').save(os.path.join(R, MOD['m'], 'textures/block', n + '.png'), optimize=True)


def bruit(w, graines, seed):
    """Bruit doux qui se répète sans raccord."""
    import numpy as np
    r = np.random.RandomState(seed)
    out = np.zeros((w, w))
    for k, a in graines:
        g = r.rand(k, k)
        x = np.arange(w) * k / w
        i = x.astype(int)
        f = x - i
        f = f * f * (3 - 2 * f)
        c = g[i][:, i] * np.outer(1 - f, 1 - f) + g[(i + 1) % k][:, i] * np.outer(f, 1 - f) + g[i][:, (i + 1) % k] * np.outer(1 - f, f) + g[(i + 1) % k][:, (i + 1) % k] * np.outer(f, f)
        out += a * (c - .5)
    return out


import numpy as np
b = bruit(512, ((4, .5), (9, .35), (23, .2), (90, .12), (256, .10)), 3)
g = 158 + 34 * b
bloc(Image.fromarray(np.clip(np.stack([g, g * .995, g * .98], -1), 0, 255).astype('uint8')), 'polished_concrete')
t = Toile(256, 256, '#4A0F16')
for y in range(-1, 5):  # rangées du haut vers le bas : chaque écaille couvre le pied de la précédente
    for x in range(-1, 3):
        cx, cy = x * 128 + 64 * (y % 2), y * 64 + 32
        for r, c in ((62, '#C79A45'), (57, '#4A0F16'), (46, '#C79A45'), (43, '#6E1821'), (30, '#C79A45'), (27, '#2C080D'), (12, '#C79A45')):
            t.d.pieslice([(cx + 64 - r) * K, (cy + 32 - r) * K, (cx + 64 + r) * K, (cy + 32 + r) * K], 180, 360, fill=c)
gr = bruit(512, ((128, .3), (256, .5)), 9)
p = np.asarray(t.im.convert('RGB')).astype(float) * (1 + .38 * gr)[..., None]
bloc(Image.fromarray(np.clip(p, 0, 255).astype('uint8')), 'cinema_carpet')
t = Toile(256, 256, '#8D949C')
t.degrade((150, 156, 163), (112, 118, 125))
t.rect(7, 7, 249, 249, '#0A0C10', 6)
t.rect(12, 12, 244, 244, '#15181E', 5)
for i in range(8):
    for j in range(8):
        x, y = 12 + 29 * i + 14.5, 12 + 29 * j + 14.5
        t.rect(x - 12.5, y - 12.5, x + 12.5, y + 12.5, '#1D222A', 4)
        t.rond(x, y, 3.2, '#39414D')
for x in (3.6, 252.4):
    for y in (3.6, 252.4):
        t.rond(x, y, 2, '#555B63')
bloc(t.im, 'led_floor')
print('blocs faits')

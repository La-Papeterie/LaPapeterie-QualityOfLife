"""Couvertures des livres de formation (128 px, dessinées en 8 fois plus grand). Usage : python tools/formations/couvertures.py"""
from PIL import Image, ImageDraw, ImageFilter
K = 8
COUL = dict(electricien='1F4E79', plombier='1E7A8C', garagiste='5A5F66', pompier='B3261E', policier='1B2A4A', transport='0B6E4F', mairie='7A4B1E', eboueur='3F7A3A', commercant='9A3B5A', barman='6A2C70', dj='2A1F55', agriculteur='6B7A1E', engins='C77A12', medecin='1F8A8A')
OR, BL = (240, 180, 41, 255), (250, 248, 240, 255)


def signe(n, d):
    """Emblème, dans un carré de 48 centré en (66, 56)."""
    P = lambda *a: [((66 + a[i]) * K, (56 + a[i + 1]) * K) for i in range(0, len(a), 2)]
    pol = lambda *a: d.polygon(P(*a), BL)
    rond = lambda x, y, r, c=BL: d.ellipse(P(x - r, y - r, x + r, y + r), c)
    rec = lambda a, b, c, e, r=2, co=BL: d.rounded_rectangle(P(a, b, c, e), r * K, co)
    tr = lambda w, *a: d.line(P(*a), BL, w * K, 'curve')
    F = tuple(int(COUL[n][i:i + 2], 16) for i in (0, 2, 4)) + (255,)
    if n == 'electricien': pol(4, -24, -14, 4, -2, 4, -5, 24, 14, -6, 2, -6)
    elif n == 'plombier': pol(0, -24, 13, 0, -13, 0); rond(0, 6, 15)
    elif n == 'garagiste': tr(9, -12, 14, 8, -8); rond(12, -12, 12); d.polygon(P(12, -12, 14, -30, 30, -14), (0, 0, 0, 0)); rond(-14, 16, 7); rond(-14, 16, 3, (0, 0, 0, 0))
    elif n == 'pompier': pol(2, -25, 16, 2, -16, 4); rond(0, 8, 16); pol(-14, 2, -9, -12, -2, 0); rond(1, 13, 8, F); pol(1, -2, 8, 11, -6, 11) if 0 else d.polygon(P(1, 0, 8, 11, -6, 11), F)
    elif n == 'policier': pol(0, -24, 19, -16, 17, 6, 0, 24, -17, 6, -19, -16); d.polygon(P(0, -12, 3, -4, 12, -4, 5, 2, 8, 10, 0, 5, -8, 10, -5, 2, -12, -4, -3, -4), F)
    elif n == 'transport': rec(-17, -22, 17, 14, 6); rec(-12, -15, -2, -2, 2, F); rec(2, -15, 12, -2, 2, F); rond(-9, 7, 3, F); rond(9, 7, 3, F); tr(4, -10, 15, -16, 24); tr(4, 10, 15, 16, 24)
    elif n == 'mairie': pol(0, -24, 22, -10, -22, -10); [rec(x - 3, -7, x + 3, 14, 1) for x in (-15, -5, 5, 15)]; rec(-22, 17, 22, 23, 1)
    elif n == 'eboueur': rec(-18, -18, 18, -12, 2); rec(-6, -23, 6, -16, 2); pol(-15, -9, 15, -9, 12, 23, -12, 23); [rec(x - 1.5, -3, x + 1.5, 17, 1, F) for x in (-6, 0, 6)]
    elif n == 'commercant': tr(4, -24, -16, -16, -16, -10, 8, 14, 8); pol(-15, -11, 21, -11, 15, 4, -11, 4); rond(-7, 17, 5); rond(11, 17, 5)
    elif n == 'barman': pol(-20, -20, 20, -20, 2, 3, 2, 18, -2, 18, -2, 3); rec(-12, 17, 12, 21, 2); d.polygon(P(-11, -14, 11, -14, 6, -8, -6, -8), F)
    elif n == 'dj': rond(0, 0, 22); rond(0, 0, 15, F); rond(0, 0, 13); rond(0, 0, 6, F); rond(0, 0, 2)
    elif n == 'agriculteur': tr(4, 0, 24, 0, -14); [d.ellipse(P(*q), BL) for y in (-14, -3, 8) for q in ((-15, y - 5, -2, y + 5), (2, y - 5, 15, y + 5))]; d.ellipse(P(-5, -25, 5, -12), BL)
    elif n == 'medecin': rec(-7, -22, 7, 22, 2); rec(-22, -7, 22, 7, 2)
    elif n == 'engins': rec(-20, 14, 8, 23, 4); rec(-16, -4, 2, 12, 2); tr(5, 0, 0, 8, -18, 20, -6); pol(14, -4, 24, -8, 22, 8, 12, 6)


for n, c in COUL.items():
    f = tuple(int(c[i:i + 2], 16) for i in (0, 2, 4))
    som, cla = tuple(int(v * .55) for v in f) + (255,), tuple(min(255, int(v * 1.25 + 14)) for v in f) + (255,)
    S = 128 * K
    I = Image.new('RGBA', (S, S))
    d = ImageDraw.Draw(I)
    q = lambda *a: [v * K for v in a]
    d.rounded_rectangle(q(16, 10, 112, 120), 7 * K, som)  # dos
    d.rounded_rectangle(q(22, 13, 109, 117), 3 * K, (236, 229, 211, 255))  # tranche
    for i in range(5): d.line(q(24, 109 + i * 1.8, 108, 109 + i * 1.8), (196, 186, 162, 255), K // 2)
    m = Image.new('L', (S, S))
    ImageDraw.Draw(m).rounded_rectangle(q(16, 8, 112, 107), 6 * K, 255)
    G = Image.linear_gradient('L').resize((S, S))
    I.paste(Image.composite(Image.new('RGBA', (S, S), f + (255,)), Image.new('RGBA', (S, S), cla), G), (0, 0), m)
    d = ImageDraw.Draw(I)
    d.rounded_rectangle(q(16, 8, 26, 107), 5 * K, som)
    d.rectangle(q(26, 8, 27, 107), (0, 0, 0, 255))
    d.rounded_rectangle(q(32, 14, 106, 101), 3 * K, None, OR, K)
    O = Image.new('RGBA', (S, S)); signe(n, ImageDraw.Draw(O))
    N = Image.new('RGBA', (S, S)); N.paste((0, 0, 0, 110), (0, 2 * K), O.getchannel('A'))
    I.alpha_composite(N.filter(ImageFilter.GaussianBlur(2 * K))); I.alpha_composite(O)
    ImageDraw.Draw(I).rounded_rectangle(q(50, 88, 84, 92), 2 * K, OR)
    I.resize((128, 128), Image.LANCZOS).save(f'multimedia/src/main/resources/assets/multimedia/textures/item/formation_{n}.png')

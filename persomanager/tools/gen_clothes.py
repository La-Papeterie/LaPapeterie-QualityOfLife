"""Génère tout le catalogue de vêtements de PersoManager à partir de la liste PIECES :
- textures 3D au format skin 64x64 (assets/persomanager/textures/clothing/<id>.png)
- icônes 16x16 (textures/item/<id>.png), modèles d'objet, noms fr/en
- tags Curios (data/curios/tags/items/clothing_*.json) et recettes
- persomanager_clothes.json, lu par le mod au démarrage pour enregistrer les objets.
Lancer depuis la racine du repo : python tools/gen_clothes.py
Ajouter un vêtement = ajouter une entrée dans PIECES (rien à toucher côté Java)."""
import json
import os
import random

from PIL import Image

ROOT = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "src", "main", "resources")
A = os.path.join(ROOT, "assets", "persomanager")
D = os.path.join(ROOT, "data")

# Cubes (u, v, largeur, hauteur, profondeur), disposition skin 64x64
CUBES = {
    "head": [(0, 0, 8, 8, 8)],
    "body": [(16, 16, 8, 12, 4)],
    "arms": [(40, 16, 4, 12, 4), (32, 48, 4, 12, 4)],
    "legs": [(0, 16, 4, 12, 4), (16, 48, 4, 12, 4)],
}
R, F, L, B, T, BOT = range(6)          # faces : droite, avant, gauche, arrière, dessus, dessous
LIGHT = {R: 0.86, F: 1.0, L: 0.86, B: 0.93, T: 1.08, BOT: 0.72}


def rgb(h):
    return ((h >> 16) & 255, (h >> 8) & 255, h & 255)


def mul(c, k):
    return tuple(max(0, min(255, int(round(v * k)))) for v in c)


def mix(a, b, t):
    return tuple(int(a[i] + (b[i] - a[i]) * t) for i in range(3))


class Garment:
    """Toile 64x64. Chaque zone est peinte par une fonction (part, face, x, y, w, h) -> couleur hex ou None."""

    def __init__(self, seed, slim=False):
        self.slim = slim
        self.img = Image.new("RGBA", (64, 64), (0, 0, 0, 0))
        self.rnd = random.Random(seed)
        self.colors = []

    def put(self, x, y, color, face, yy, h, fabric):
        c = rgb(color)
        k = LIGHT[face]
        if face not in (T, BOT) and h > 1:
            k *= 1.05 - 0.11 * (yy / (h - 1))          # léger dégradé haut -> bas
        if fabric == "knit":
            k *= 0.95 if yy % 2 else 1.02
        elif fabric == "denim":
            k *= 1 + self.rnd.uniform(-0.07, 0.07) + (0.04 if (x + yy) % 3 == 0 else 0)
        elif fabric == "leather":
            k *= 1 + self.rnd.uniform(-0.02, 0.02)
        else:
            k *= 1 + self.rnd.uniform(-0.035, 0.035)
        self.img.putpixel((x, y), mul(c, k) + (255,))
        self.colors.append(color)

    def paint(self, part, rows, fn, top=False, bottom=False, fabric="cotton"):
        """rows = (début, fin) en rangées de la face ; fn(face, x, y, w) -> couleur ou None."""
        r0, r1 = rows
        cubes = CUBES[part]
        if part == "arms" and self.slim:
            cubes = [(40, 16, 3, 12, 4), (32, 48, 3, 12, 4)]
        for u, v, w, h, d in cubes:
            faces = [(R, u, d), (F, u + d, w), (L, u + d + w, d), (B, u + 2 * d + w, w)]
            for face, fx, fw in faces:
                for yy in range(r0, r1):
                    for xx in range(fw):
                        c = fn(face, xx, yy, fw)
                        if c is not None:
                            self.put(fx + xx, v + d + yy, c, face, yy, h, fabric)
            for flag, face, ox in ((top, T, u + d), (bottom, BOT, u + d + w)):
                if flag:
                    for yy in range(d):
                        for xx in range(w):
                            c = fn(face, xx, yy, w)
                            if c is not None:
                                self.put(ox + xx, v + yy, c, face, 0, 1, fabric)

    def save(self, pid):
        self.img.save(os.path.join(A, "textures", "clothing", pid + ".png"))


def solid(c):
    return lambda f, x, y, w: c


# ---------------- Hauts ----------------

def tee(c, sleeves=4, neck=0x000000, print_=None, pocket=False, fabric="cotton"):
    def body(f, x, y, w):
        if f == F and y == 0 and x in (3, 4):
            return neck if neck else c
        if print_ and f == F and 3 <= y <= 6 and 2 <= x <= 5:
            return print_[(y - 3) * 4 + (x - 2)] if isinstance(print_, list) else print_
        if pocket and f == F and y in (2, 3) and x in (5, 6):
            return mul_hex(c, 0.85)
        if y == 11:
            return mul_hex(c, 0.9)               # ourlet
        return c

    def arm(f, x, y, w):
        return mul_hex(c, 0.88) if y == sleeves - 1 and sleeves < 11 else c
    return lambda g: (g.paint("body", (0, 12), body, top=True, fabric=fabric),
                      sleeves and g.paint("arms", (0, sleeves), arm, top=True, fabric=fabric))


def mul_hex(c, k):
    r, g_, b = mul(rgb(c), k)
    return (r << 16) | (g_ << 8) | b


def tank(c):
    def body(f, x, y, w):
        if f in (F, B) and y == 0 and 2 <= x <= 5:
            return None                                   # encolure profonde
        if f in (R, L) and y < 2:
            return None                                   # emmanchures
        return c
    return lambda g: g.paint("body", (0, 12), body, top=False)


def shirt(c, collar=0xFFFFFF, buttons=0xDDDDDD, sleeves=11, pattern=None, rolled=False):
    def col(f, x, y):
        return pattern(f, x, y) if pattern else c

    def body(f, x, y, w):
        if f == F:
            if y == 0 and x in (2, 5):
                return collar
            if y == 0 and x in (3, 4):
                return None if collar == c else mul_hex(col(f, x, y), 0.7)
            if x == 4 and y in (2, 4, 6, 8, 10):
                return buttons
            if x == 3:
                return mul_hex(col(f, x, y), 0.92)        # patte de boutonnage
        if f == B and y == 0:
            return collar
        return col(f, x, y)

    def arm(f, x, y, w):
        if rolled and y in (sleeves - 2, sleeves - 1):
            return mul_hex(col(f, x, y), 1.1)
        if y == sleeves - 1:
            return mul_hex(col(f, x, y), 0.85)            # poignet
        return col(f, x, y)
    return lambda g: (g.paint("body", (0, 12), body, top=True), g.paint("arms", (0, sleeves), arm, top=True))


def plaid(c1, c2, c3):
    def p(f, x, y):
        a = (x // 2) % 2
        b = (max(y, 0) // 2) % 2
        return [c1, c2, c2, c3][a + 2 * b]
    return p


def hoodie(c, strings=0xEEEEEE, zip_=False, print_=None):
    dark = mul_hex(c, 0.82)

    def body(f, x, y, w):
        if f == B and y < 3:
            return dark                                   # capuche rabattue
        if f in (R, L) and y < 2:
            return dark
        if f == F:
            if zip_ and x == 3:
                return 0x9A9A9A if y % 2 else 0x6E6E6E
            if not zip_ and y in (1, 2, 3) and x in (2, 5):
                return strings
            if y in (7, 8, 9) and 1 <= x <= 6 and not zip_:
                return dark if y == 7 or x in (1, 6) else mul_hex(c, 0.92)   # poche kangourou
            if print_ and y in (4, 5) and 2 <= x <= 5:
                return print_
        if y == 11:
            return dark                                   # bord côte
        return c

    def arm(f, x, y, w):
        return dark if y == 10 else c
    return lambda g: (g.paint("body", (0, 12), body, top=True, fabric="knit"),
                      g.paint("arms", (0, 11), arm, top=True, fabric="knit"))


def suit(c, shirt_c=0xF2F2F2, tie=0x8E1B1B, lapel=None):
    lapel = lapel if lapel is not None else mul_hex(c, 1.25)

    def body(f, x, y, w):
        if f == F:
            if y <= 5 and 2 <= x <= 5 and abs(x - 3.5) <= 2 - y * 0.35:
                if tie and x in (3, 4) and y >= 1:
                    return tie
                return shirt_c
            if y <= 6 and x in (1, 6) and abs(x - 3.5) <= 2.6 - y * 0.2:
                return lapel
            if x in (3, 4) and y in (7, 9):
                return 0x333338
            if y == 8 and x in (1, 6):
                return mul_hex(c, 0.8)                    # poches
        return c

    def arm(f, x, y, w):
        return shirt_c if y == 10 else c
    return lambda g: (g.paint("body", (0, 12), body, top=True), g.paint("arms", (0, 11), arm, top=True))


def leather_jacket(c=0x1C1C1E, metal=0xB8B8B8):
    def body(f, x, y, w):
        if f == F:
            if x == 2 + (y > 2) or (y <= 2 and x == 5 - y):
                return metal if y % 3 == 0 else c          # zip en biais
            if y <= 1 and x in (1, 6):
                return mul_hex(c, 1.6)                    # col
            if y == 6 and x in (5, 6):
                return metal
        if y == 11:
            return mul_hex(c, 1.3)
        return c

    def arm(f, x, y, w):
        if y == 10:
            return metal if x == 1 and f == F else mul_hex(c, 1.3)
        return c
    return lambda g: (g.paint("body", (0, 12), body, top=True, fabric="leather"),
                      g.paint("arms", (0, 11), arm, top=True, fabric="leather"))


def puffer(c):
    dark = mul_hex(c, 0.72)

    def body(f, x, y, w):
        if y % 3 == 2:
            return dark                                   # coutures matelassées
        if f == F and x == 3:
            return 0x3A3A3A
        if y == 0 and f in (F, B, R, L):
            return mul_hex(c, 0.9)
        return c

    def arm(f, x, y, w):
        return dark if y % 3 == 2 or y == 10 else c
    return lambda g: (g.paint("body", (0, 12), body, top=True), g.paint("arms", (0, 11), arm, top=True))


def coat(c, buttons=0x2A1C10):
    def body(f, x, y, w):
        if f == F:
            if x == 3:
                return mul_hex(c, 0.85)
            if x in (2, 5) and y in (2, 5, 8):
                return buttons
            if y <= 1 and x in (1, 2, 5, 6):
                return mul_hex(c, 1.15)                   # revers
            if y == 6 and x in (0, 7):
                return mul_hex(c, 0.75)                   # ceinture
        if f in (R, L, B) and y == 6:
            return mul_hex(c, 0.75)
        return c

    def arm(f, x, y, w):
        return mul_hex(c, 0.8) if y == 10 else c
    return lambda g: (g.paint("body", (0, 12), body, top=True, fabric="knit"),
                      g.paint("arms", (0, 11), arm, top=True, fabric="knit"),
                      g.paint("legs", (0, 5), lambda f, x, y, w: mul_hex(c, 0.95) if y < 4 else mul_hex(c, 0.8)))


def turtleneck(c):
    def body(f, x, y, w):
        if y == 0:
            return mul_hex(c, 0.88)
        return c
    return lambda g: (g.paint("body", (0, 12), body, top=True, fabric="knit"),
                      g.paint("arms", (0, 11), lambda f, x, y, w: mul_hex(c, 0.88) if y == 10 else c, top=True, fabric="knit"))


def dress_top(c, pattern=None):
    def body(f, x, y, w):
        if f in (F, B) and y == 0 and 2 <= x <= 5:
            return None
        if f in (R, L) and y < 1:
            return None
        if y == 6:
            return mul_hex(c, 0.78)                       # taille cintrée
        return pattern(f, x, y) if pattern else c
    return lambda g: g.paint("body", (0, 12), body)


def floral(c, a, b):
    def p(f, x, y):
        h = (x * 7 + y * 13 + f * 5) % 11
        return a if h == 0 else b if h == 5 else c
    return p


# ---------------- Bas ----------------

def pants(c, rows=(0, 12), fabric="cotton", seam=None, belt=None, rips=False, stripe=None, cuff=False, pockets=False):
    def leg(f, x, y, w):
        if belt and y == 0:
            return belt if not (f == F and x == 3) else 0xC9A227
        if rips and f == F and y in (5, 6) and x in (1, 2):
            return 0xE8E8E8 if y == 5 else None
        if stripe and f in (R, L) and x in (1, 2):
            return stripe
        if seam and f in (R, L) and x == 1:
            return seam
        if pockets and f in (R, L) and 4 <= y <= 6 and 0 <= x <= 3:
            return mul_hex(c, 0.82) if y in (4, 6) or x in (0, 3) else mul_hex(c, 0.94)
        if cuff and y == rows[1] - 1:
            return mul_hex(c, 0.8)
        return c
    return lambda g: g.paint("legs", rows, leg, top=True, fabric=fabric)


def skirt(c, rows=(0, 6), pleats=False, pattern=None):
    def leg(f, x, y, w):
        if pleats and x % 2 == 1:
            return mul_hex(c, 0.82)
        if y == rows[1] - 1:
            return mul_hex(c, 0.85)
        return pattern(f, x, y) if pattern else c
    return lambda g: g.paint("legs", rows, leg, top=True)


# ---------------- Chaussures ----------------

def sneakers(c, sole=0xF4F4F4, accent=None, high=False, laces=None):
    r0 = 8 if high else 10

    def foot(f, x, y, w):
        if y == 11:
            return sole
        if accent and f in (R, L) and y == 10:
            return accent
        if laces and f == F and y in range(r0, 11) and x in (1, 2):
            return laces
        if high and y == r0:
            return mul_hex(c, 0.85)
        return c
    return lambda g: g.paint("legs", (r0, 12), foot, bottom=True, fabric="leather")


def shoes(c, sole=0x1A120C, shine=True):
    def foot(f, x, y, w):
        if y == 11:
            return sole
        if shine and f == F and y == 10 and x == 1:
            return mul_hex(c, 1.6)
        return c
    return lambda g: g.paint("legs", (10, 12), foot, bottom=True, fabric="leather")


def boots(c, sole=0x2A1A0E, top_=6, laces=None, cuff=None):
    def foot(f, x, y, w):
        if y == 11:
            return sole
        if cuff and y == top_:
            return cuff
        if laces and f == F and x in (1, 2) and y < 10 and y % 2 == 0:
            return laces
        return c
    return lambda g: g.paint("legs", (top_, 12), foot, bottom=True, fabric="leather")


def sandals(c):
    def foot(f, x, y, w):
        if y == 11:
            return c
        if y == 10 and f == F:
            return mul_hex(c, 0.8)
        if y == 9 and f in (R, L) and x in (1, 2):
            return mul_hex(c, 0.8)
        return None
    return lambda g: g.paint("legs", (9, 12), foot, bottom=True, fabric="leather")


# ---------------- Têtes ----------------

def cap(c, visor=None, logo=None, backwards=False):
    visor = visor if visor is not None else mul_hex(c, 0.75)
    vf = B if backwards else F

    def head(f, x, y, w):
        if f == T:
            return 0xEEEEEE if (x, y) == (3, 3) else c
        if y == 2:
            return visor if f == vf else mul_hex(c, 0.85)
        if logo and f == F and y == 1 and x in (3, 4):
            return logo
        return c
    return lambda g: g.paint("head", (0, 3), head, top=True)


def beanie(c, fold=None, pompon=None):
    fold = fold if fold is not None else mul_hex(c, 1.12)

    def head(f, x, y, w):
        if f == T:
            return pompon if pompon and 3 <= x <= 4 and 3 <= y <= 4 else c
        if y == 3:
            return fold
        return mul_hex(c, 0.88) if x % 2 else c
    return lambda g: g.paint("head", (0, 4), head, top=True, fabric="knit")


def fedora(c, band=0x1A1A1A):
    def head(f, x, y, w):
        if f == T:
            return mul_hex(c, 0.8) if 2 <= x <= 5 and y in (3, 4) else c   # creux du chapeau
        if y == 2:
            return band
        return c
    return lambda g: g.paint("head", (0, 3), head, top=True, fabric="leather")


def bucket(c):
    def head(f, x, y, w):
        if f == T:
            return c
        if y == 2:
            return mul_hex(c, 0.82)
        return c
    return lambda g: g.paint("head", (0, 3), head, top=True)


def beret(c):
    def head(f, x, y, w):
        if f == T:
            return c
        if y == 0 and f in (L, B):
            return mul_hex(c, 0.85)
        return c if y == 0 else None
    return lambda g: g.paint("head", (0, 2), head, top=True, fabric="knit")


def helmet(c):
    def head(f, x, y, w):
        if f == T:
            return mul_hex(c, 0.85) if x in (3, 4) else c
        if y == 2:
            return mul_hex(c, 0.8)
        return c
    return lambda g: g.paint("head", (0, 3), head, top=True, fabric="leather")


def bandana(c, dots=0xFFFFFF):
    def head(f, x, y, w):
        if f == T:
            return c
        if y == 1:
            return mul_hex(c, 0.8)
        return dots if (x + y * 2 + f) % 4 == 0 else c
    return lambda g: g.paint("head", (0, 2), head, top=True)



# ---------------- Nouveaux modèles ----------------

def track_top(c, stripe=0xF2F2F2):
    dark = mul_hex(c, 0.8)

    def body(f, x, y, w):
        if f == F and x == 3:
            return 0x9A9A9A if y % 2 else 0x6E6E6E      # zip
        if y == 0:
            return dark                                  # col montant
        if y == 11:
            return dark
        return c

    def arm(f, x, y, w):
        if f in (R, L) and x in (1, 2):
            return stripe                                # bandes sur les manches
        return dark if y == 10 else c
    return lambda g: (g.paint("body", (0, 12), body, top=True, fabric="knit"),
                      g.paint("arms", (0, 11), arm, top=True, fabric="knit"))


def cardigan(c, buttons=0xE8DCC4):
    def body(f, x, y, w):
        if f == F:
            if y <= 4 and x in (3, 4):
                return 0xF2F2F2 if y > 0 else None       # t-shirt dessous (col en V)
            if x == 4 and y in (6, 8, 10):
                return buttons
            if x == 3:
                return mul_hex(c, 0.85)
        if y == 11:
            return mul_hex(c, 0.85)
        return c
    return lambda g: (g.paint("body", (0, 12), body, top=True, fabric="knit"),
                      g.paint("arms", (0, 11), lambda f, x, y, w: mul_hex(c, 0.85) if y == 10 else c, top=True, fabric="knit"))


def crop(c):
    def body(f, x, y, w):
        if y >= 6:
            return None                                   # ventre à l'air
        if f in (F, B) and y == 0 and 2 <= x <= 5:
            return None
        return mul_hex(c, 0.9) if y == 5 else c
    return lambda g: (g.paint("body", (0, 12), body, top=True),
                      g.paint("arms", (0, 2), lambda f, x, y, w: c, top=True))


def heels(c, sole=0x141414):
    def foot(f, x, y, w):
        if y == 11:
            return sole
        if f == F and y == 10:
            return mul_hex(c, 1.25) if x == 1 else c
        if f in (R, L) and y == 10 and 1 <= x <= 2:
            return None                                   # chaussure ouverte sur le côté
        return c
    return lambda g: g.paint("legs", (10, 12), foot, bottom=True, fabric="leather")


def ballerinas(c):
    def foot(f, x, y, w):
        if y == 11:
            return mul_hex(c, 0.7)
        if y == 10 and f in (F, R, L):
            return c if f == F else None
        return None
    return lambda g: g.paint("legs", (10, 12), foot, bottom=True, fabric="leather")


def stripes_beanie(c, c2):
    def head(f, x, y, w):
        if f == T:
            return c
        return c2 if y % 2 else c
    return lambda g: g.paint("head", (0, 4), head, top=True, fabric="knit")


# Logos de marques (fictives) : pixels (x, y, couleur) sur l'avant du torse (x 0-7, y 0-11)
LOGOS = {
    "Volta": lambda c: [(2, 2, c), (1, 3, c), (2, 3, c), (1, 4, c)],                     # éclair
    "Le Lézard": lambda c: [(1, 3, 0x2E9E4F), (2, 3, 0x2E9E4F), (3, 3, 0x1F7A3A), (1, 2, 0x2E9E4F)],
    "Nordik": lambda c: [(1, 2, c), (2, 1, c), (3, 2, c), (2, 3, c)],                     # flocon
    "Rivage": lambda c: [(1, 3, c), (2, 2, c), (3, 3, c), (4, 2, c)],                     # vague
    "Urbain": lambda c: [(2, 4, c), (2, 5, c), (3, 6, c), (4, 6, c), (5, 5, c), (5, 4, c)],  # U
}


def branded(painter, brand, color=0xF2F2F2, where="body"):
    """Ajoute le logo d'une marque : sur le torse, sur la jambe droite (where="leg") ou sur le côté de la chaussure ("shoe")."""
    def go(g):
        painter(g)
        for x, y, c in LOGOS[brand](color):
            if where == "body":
                px, py = 20 + x, 20 + y
            elif where == "leg":
                px, py = 4 + min(x, 3), 20 + y + 1
            else:
                px, py = min(x, 3), 20 + 9 + min(y, 1) % 2
            g.img.putpixel((px, py), rgb(c) + (255,))
    return go

# ---------------- Catalogue ----------------
# id : (nom, emplacement, peintre, forme d'icône pour tête/pieds, recette (matière, accent ou None))
PIECES = {
    # Tête
    "casquette_noire": ("Casquette noire", "HEAD", cap(0x1E1E22, logo=0xE0E0E0), "cap", ("black_wool", None)),
    "casquette_rouge": ("Casquette rouge à l'envers", "HEAD", cap(0xC62828, backwards=True), "cap", ("red_wool", None)),
    "bonnet_gris": ("Bonnet gris à pompon", "HEAD", beanie(0x6E7378, pompon=0xEDEDED), "beanie", ("gray_wool", None)),
    "bonnet_bordeaux": ("Bonnet bordeaux", "HEAD", beanie(0x6D1A2A), "beanie", ("red_wool", "black_dye")),
    "chapeau_feutre": ("Chapeau en feutre", "HEAD", fedora(0x4A3728), "hat", ("brown_wool", None)),
    "bob_beige": ("Bob beige", "HEAD", bucket(0xCDBB93), "bucket", ("white_wool", "yellow_dye")),
    "beret_noir": ("Béret noir", "HEAD", beret(0x202024), "beret", ("black_wool", "white_dye")),
    "bandana_rouge": ("Bandana rouge", "HEAD", bandana(0xB71C1C), "beret", ("red_wool", "white_dye")),
    "casque_chantier": ("Casque de chantier", "HEAD", helmet(0xF2C200), "helmet", ("yellow_wool", None)),
    # Hauts
    "tshirt_blanc": ("T-shirt blanc", "TOP", tee(0xEDEDED, neck=0xBDBDBD), None, ("white_wool", None)),
    "tshirt_noir": ("T-shirt noir imprimé", "TOP", tee(0x1E1E22, neck=0x3A3A3E, print_=[0xE53935, 0xE53935, 0xFFB300, 0xFFB300,
                                                                                         0xE53935, 0xFFFFFF, 0xFFFFFF, 0xFFB300,
                                                                                         0x1E88E5, 0xFFFFFF, 0xFFFFFF, 0x43A047,
                                                                                         0x1E88E5, 0x1E88E5, 0x43A047, 0x43A047]),
                    None, ("black_wool", None)),
    "tshirt_bleu": ("T-shirt bleu à poche", "TOP", tee(0x3C6FD1, neck=0x2A55A8, pocket=True), None, ("blue_wool", None)),
    "debardeur_blanc": ("Débardeur blanc", "TOP", tank(0xF2F2F2), None, ("white_wool", "string")),
    "chemise_blanche": ("Chemise blanche", "TOP", shirt(0xF4F4F4, collar=0xFFFFFF, buttons=0xBDBDBD), None, ("white_wool", "white_dye")),
    "chemise_jean": ("Chemise en jean", "TOP", shirt(0x4A6FA5, collar=0x3D5E8E, buttons=0xD8D8D8, rolled=True, sleeves=8), None, ("blue_wool", "string")),
    "chemise_carreaux": ("Chemise à carreaux", "TOP", shirt(0xB3262A, collar=0x7A1A1D, buttons=0xE0E0E0, pattern=plaid(0xB3262A, 0x7A1A1D, 0x1E1E1E)), None, ("red_wool", "black_dye")),
    "polo_vert": ("Polo vert", "TOP", shirt(0x2E7D4F, collar=0x266B43, buttons=0xEEEEEE, sleeves=4), None, ("green_wool", None)),
    "pull_col_roule": ("Pull col roulé crème", "TOP", turtleneck(0xE8DCC4), None, ("white_wool", "brown_dye")),
    "sweat_gris": ("Sweat à capuche gris", "TOP", hoodie(0x8A8D91), None, ("gray_wool", None)),
    "sweat_noir": ("Sweat zippé noir", "TOP", hoodie(0x232326, zip_=True), None, ("black_wool", "iron_nugget")),
    "sweat_bordeaux": ("Sweat bordeaux", "TOP", hoodie(0x6D1A2A, strings=0xD9C6A5, print_=0xD9C6A5), None, ("red_wool", "gray_dye")),
    "veste_costume": ("Costume noir et cravate", "TOP", suit(0x1E1E24), None, ("black_wool", "red_dye")),
    "blazer_marine": ("Blazer bleu marine", "TOP", suit(0x1F2A44, shirt_c=0xDDE6F3, tie=None), None, ("blue_wool", "black_dye")),
    "veste_cuir": ("Veste en cuir", "TOP", leather_jacket(), None, ("leather", "iron_nugget")),
    "doudoune_rouge": ("Doudoune rouge", "TOP", puffer(0xC62828), None, ("red_wool", "feather")),
    "doudoune_noire": ("Doudoune noire", "TOP", puffer(0x26262A), None, ("black_wool", "feather")),
    "manteau_camel": ("Manteau long camel", "TOP", coat(0xB08550), None, ("brown_wool", "yellow_dye")),
    "robe_rouge": ("Haut de robe rouge", "TOP", dress_top(0xC0282D), None, ("red_wool", "string")),
    "robe_fleurie": ("Haut de robe fleurie", "TOP", dress_top(0x8FB7E0, floral(0x8FB7E0, 0xFFFFFF, 0xF8BBD0)), None, ("light_blue_wool", "pink_dye")),
    # Bas
    "jean_bleu": ("Jean bleu", "LEGS", pants(0x2F4A7A, fabric="denim", seam=0x4A68A0, belt=0x3B2414), None, ("blue_wool", None)),
    "jean_noir": ("Jean noir slim", "LEGS", pants(0x232328, fabric="denim", seam=0x3A3A40), None, ("black_wool", "blue_dye")),
    "jean_dechire": ("Jean délavé déchiré", "LEGS", pants(0x7DA0C8, fabric="denim", seam=0x9DB8D8, rips=True), None, ("light_blue_wool", None)),
    "chino_beige": ("Chino beige", "LEGS", pants(0xC8B48A, belt=0x5A3A22, cuff=True), None, ("white_wool", "brown_dye")),
    "pantalon_costume": ("Pantalon de costume", "LEGS", pants(0x1E1E24, seam=0x2A2A32), None, ("black_wool", None)),
    "jogging_gris": ("Jogging gris à bandes", "LEGS", pants(0x7E8186, stripe=0xF2F2F2, cuff=True, fabric="knit"), None, ("gray_wool", None)),
    "jogging_noir": ("Jogging noir", "LEGS", pants(0x232326, stripe=0xC62828, cuff=True, fabric="knit"), None, ("black_wool", "red_dye")),
    "cargo_kaki": ("Pantalon cargo kaki", "LEGS", pants(0x5E6B3A, pockets=True), None, ("green_wool", "brown_dye")),
    "short_jean": ("Short en jean", "LEGS", pants(0x5C7FB0, rows=(0, 5), fabric="denim", cuff=True), None, ("blue_wool", "white_dye")),
    "jupe_plissee": ("Jupe plissée noire", "LEGS", skirt(0x26262A, pleats=True), None, ("black_wool", "string")),
    "jupe_rouge": ("Jupe rouge", "LEGS", skirt(0xC0282D, rows=(0, 7)), None, ("red_wool", None)),
    "jupe_fleurie": ("Jupe fleurie", "LEGS", skirt(0x8FB7E0, rows=(0, 7), pattern=floral(0x8FB7E0, 0xFFFFFF, 0xF8BBD0)), None, ("light_blue_wool", "pink_dye")),
    # Chaussures
    "baskets_blanches": ("Baskets blanches", "FEET", sneakers(0xF2F2F2, sole=0xDADADA, accent=0x1E88E5), "sneakers", ("white_wool", None)),
    "baskets_noires": ("Baskets noires", "FEET", sneakers(0x232326, sole=0xF4F4F4, laces=0xEDEDED), "sneakers", ("black_wool", None)),
    "baskets_montantes": ("Baskets montantes rouges", "FEET", sneakers(0xC62828, sole=0xF4F4F4, high=True, laces=0xFFFFFF), "highs", ("red_wool", None)),
    "chaussures_cuir": ("Chaussures en cuir noir", "FEET", shoes(0x18181A), "shoes", ("leather", "black_dye")),
    "mocassins": ("Mocassins marron", "FEET", shoes(0x6B3E1E, sole=0x2A1A0E), "shoes", ("leather", "brown_dye")),
    "bottes_marron": ("Bottes marron", "FEET", boots(0x6B4423, cuff=0x8A5A30), "boots", ("brown_wool", "leather")),
    "rangers": ("Rangers noires", "FEET", boots(0x1C1C1E, sole=0x0E0E0E, top_=7, laces=0x3A3A3A), "boots", ("black_wool", "leather")),
    "sandales": ("Sandales", "FEET", sandals(0x8A5A2B), "sandals", ("leather", None)),
}


# Pièces ajoutées : (nom, emplacement, peintre, forme d'icône, recette, genre "F"/"M"/"", marque)
MORE = {
    # Tête
    "casquette_volta": ("Casquette Volta", "HEAD", cap(0xF2F2F2, visor=0x1E1E22, logo=0x1E1E22), "cap", ("white_wool", "black_dye"), "", "Volta"),
    "casquette_urbain": ("Casquette kaki Urbain", "HEAD", cap(0x5E6B3A, logo=0xF2C200), "cap", ("green_wool", "yellow_dye"), "", "Urbain"),
    "bonnet_nordik": ("Bonnet à pompon Nordik", "HEAD", beanie(0x1F3A5F, fold=0xE8E8E8, pompon=0xE8E8E8), "beanie", ("blue_wool", "white_dye"), "", "Nordik"),
    "bonnet_raye": ("Bonnet rayé rouge et blanc", "HEAD", stripes_beanie(0xC62828, 0xF2F2F2), "beanie", ("red_wool", "white_dye"), "", None),
    "chapeau_paille": ("Chapeau de paille", "HEAD", fedora(0xD9C27A, band=0x5A3A22), "hat", ("wheat", None), "", None),
    # Hauts
    "tshirt_volta": ("T-shirt Volta noir", "TOP", branded(tee(0x1E1E22, neck=0x3A3A3E), "Volta"), None, ("black_wool", "glowstone_dust"), "", "Volta"),
    "sweat_volta": ("Sweat à capuche Volta blanc", "TOP", branded(hoodie(0xEDEDED, strings=0x1E1E22), "Volta", 0x1E1E22), None, ("white_wool", "glowstone_dust"), "", "Volta"),
    "veste_survet_volta": ("Veste de survêtement Volta", "TOP", branded(track_top(0x1E1E22), "Volta"), None, ("black_wool", "string"), "", "Volta"),
    "polo_lezard_blanc": ("Polo Le Lézard blanc", "TOP", branded(shirt(0xF4F4F4, collar=0xFFFFFF, buttons=0xDDDDDD, sleeves=4), "Le Lézard"), None, ("white_wool", "lime_dye"), "", "Le Lézard"),
    "polo_lezard_marine": ("Polo Le Lézard marine", "TOP", branded(shirt(0x1F2A44, collar=0x1A2338, buttons=0xDDDDDD, sleeves=4), "Le Lézard"), None, ("blue_wool", "lime_dye"), "", "Le Lézard"),
    "polo_lezard_rose": ("Polo Le Lézard rose", "TOP", branded(shirt(0xF2A7C0, collar=0xE896B0, buttons=0xFFFFFF, sleeves=4), "Le Lézard"), None, ("pink_wool", "lime_dye"), "", "Le Lézard"),
    "pull_lezard": ("Pull col rond Le Lézard", "TOP", branded(tee(0x6D1A2A, sleeves=11, neck=0x5A1522, fabric="knit"), "Le Lézard"), None, ("red_wool", "lime_dye"), "", "Le Lézard"),
    "doudoune_nordik": ("Doudoune bleue Nordik", "TOP", branded(puffer(0x1F3A5F), "Nordik"), None, ("blue_wool", "feather"), "", "Nordik"),
    "parka_nordik": ("Parka kaki Nordik", "TOP", branded(coat(0x4B5A3A, buttons=0x2A2A22), "Nordik"), None, ("green_wool", "feather"), "", "Nordik"),
    "chemise_lin_rivage": ("Chemise en lin Rivage", "TOP", branded(shirt(0xEFE6D2, collar=0xEFE6D2, buttons=0xCFC6B2, sleeves=8, rolled=True), "Rivage", 0x6A8CA8), None, ("white_wool", "string"), "", "Rivage"),
    "cardigan_rivage": ("Gilet en maille Rivage", "TOP", cardigan(0x9C7B5B), None, ("brown_wool", "string"), "", "Rivage"),
    "robe_ete_rivage": ("Robe d'été Rivage", "TOP", dress_top(0xF2D16B, floral(0xF2D16B, 0xFFFFFF, 0xE57373)), None, ("yellow_wool", "pink_dye"), "F", "Rivage"),
    "sweat_urbain": ("Sweat oversize Urbain", "TOP", branded(hoodie(0x2A2A2E, strings=0xF2C200), "Urbain", 0xF2C200), None, ("black_wool", "yellow_dye"), "", "Urbain"),
    "veste_jean": ("Veste en jean", "TOP", shirt(0x5A7DB0, collar=0x4A6A98, buttons=0xC9A227, sleeves=11), None, ("blue_wool", "gold_nugget"), "", None),
    "chemise_hawai": ("Chemise hawaïenne", "TOP", shirt(0x1E88A8, collar=0x1A7690, buttons=0xFFFFFF, sleeves=4, pattern=floral(0x1E88A8, 0xF2C200, 0xF26B6B)), None, ("cyan_wool", "yellow_dye"), "", None),
    "pull_noel": ("Pull de Noël", "TOP", tee(0xB71C1C, sleeves=11, neck=0x8E1515, fabric="knit", print_=[0xFFFFFF, 0x2E7D32, 0x2E7D32, 0xFFFFFF,
                                                                                                 0x2E7D32, 0x2E7D32, 0x2E7D32, 0x2E7D32,
                                                                                                 0x2E7D32, 0xF2C200, 0x2E7D32, 0x2E7D32,
                                                                                                 0xFFFFFF, 0x5D4037, 0x5D4037, 0xFFFFFF]),
                 None, ("red_wool", "green_dye"), "", None),
    "impermeable_jaune": ("Imperméable jaune", "TOP", coat(0xF2C200, buttons=0x333333), None, ("yellow_wool", "slime_ball"), "", None),
    "crop_top": ("Crop top blanc", "TOP", crop(0xF4F4F4), None, ("white_wool", "pink_dye"), "F", None),
    "robe_noire": ("Petite robe noire", "TOP", dress_top(0x1E1E22), None, ("black_wool", "string"), "F", None),
    # Bas
    "jogging_volta": ("Jogging Volta", "LEGS", branded(pants(0x1E1E22, stripe=0xF2F2F2, cuff=True, fabric="knit"), "Volta", where="leg"), None, ("black_wool", "glowstone_dust"), "", "Volta"),
    "short_volta": ("Short de sport Volta", "LEGS", branded(pants(0x1E1E22, rows=(0, 5), stripe=0xF2F2F2, fabric="knit"), "Volta", where="leg"), None, ("black_wool", "string"), "", "Volta"),
    "chino_lezard": ("Chino marine Le Lézard", "LEGS", pants(0x1F2A44, belt=0x5A3A22, cuff=True), None, ("blue_wool", "lime_dye"), "", "Le Lézard"),
    "jean_rivage": ("Jean droit Rivage", "LEGS", pants(0x3C5A8A, fabric="denim", seam=0x5574A8, belt=0x3B2414), None, ("blue_wool", "leather"), "", "Rivage"),
    "cargo_urbain": ("Cargo noir Urbain", "LEGS", pants(0x2A2A2E, pockets=True), None, ("black_wool", "yellow_dye"), "", "Urbain"),
    "legging_noir": ("Legging noir", "LEGS", pants(0x1A1A1E, fabric="knit"), None, ("black_wool", "pink_dye"), "F", None),
    "jupe_jean": ("Jupe en jean", "LEGS", skirt(0x4A6FA5, rows=(0, 5)), None, ("blue_wool", "pink_dye"), "F", None),
    "jupe_longue": ("Jupe longue violette", "LEGS", skirt(0x6B4E9B, rows=(0, 10)), None, ("purple_wool", None), "F", None),
    # Chaussures
    "baskets_volta": ("Baskets Volta", "FEET", branded(sneakers(0xF2F2F2, sole=0xF4F4F4, accent=0x1E1E22, laces=0xF2F2F2), "Volta", 0x1E1E22, where="shoe"), "sneakers", ("white_wool", "glowstone_dust"), "", "Volta"),
    "baskets_lezard": ("Baskets Le Lézard", "FEET", sneakers(0xF4F4F4, sole=0xE8E8E8, accent=0x2E9E4F), "sneakers", ("white_wool", "lime_dye"), "", "Le Lézard"),
    "bottes_nordik": ("Bottes fourrées Nordik", "FEET", boots(0x3B2A20, cuff=0xE8E0D0), "boots", ("brown_wool", "white_wool"), "", "Nordik"),
    "bottines": ("Bottines marron", "FEET", boots(0x4A3020, top_=8, sole=0x1E140C), "boots", ("leather", "string"), "", None),
    "chaussures_ville": ("Chaussures de ville marron", "FEET", shoes(0x5A3420), "shoes", ("leather", "gold_nugget"), "", None),
    "tongs": ("Tongs bleues", "FEET", sandals(0x1E88E5), "sandals", ("blue_wool", "string"), "", None),
    "talons_noirs": ("Escarpins noirs", "FEET", heels(0x1A1A1E), "shoes", ("black_wool", "iron_nugget"), "F", None),
    "talons_rouges": ("Escarpins rouges", "FEET", heels(0xB71C1C), "shoes", ("red_wool", "iron_nugget"), "F", None),
    "ballerines": ("Ballerines roses", "FEET", ballerinas(0xF2A7C0), "shoes", ("pink_wool", "string"), "F", None),
}
GENDER = {"robe_rouge": "F", "robe_fleurie": "F", "jupe_plissee": "F", "jupe_rouge": "F", "jupe_fleurie": "F", "veste_costume": "M"}
BRAND = {}
for _pid, _p in MORE.items():
    PIECES[_pid] = _p[:5]
    if _p[5]:
        GENDER[_pid] = _p[5]
    if _p[6]:
        BRAND[_pid] = _p[6]


# ---------------- Volumes en relief ----------------
SOLES = {"baskets_blanches": 0xDADADA, "baskets_noires": 0xF4F4F4, "baskets_montantes": 0xF4F4F4, "baskets_volta": 0xF4F4F4,
         "baskets_lezard": 0xE8E8E8, "chaussures_cuir": 0x1A120C, "mocassins": 0x2A1A0E, "chaussures_ville": 0x1A120C,
         "bottes_marron": 0x2A1A0E, "rangers": 0x0E0E0E, "bottes_nordik": 0x2A1A0E, "bottines": 0x1E140C}


def extras_for(pid, slot, main):
    E = []

    def box(part, b, c, rot=None):
        e = {"part": part, "box": [round(v, 3) for v in b], "color": "%06X" % c}
        if rot:
            e["rot"] = rot
        E.append(e)

    def legs(b, c):
        box("right_leg", b, c)
        box("left_leg", b, c)
    dk = lambda k: mul_hex(main, k)

    if slot == "HEAD":
        if pid.startswith("casquette"):
            back = pid == "casquette_rouge"
            box("head", [-4.2, -6.2, 4.4 if back else -8.7, 8.4, 0.7, 4.3], dk(0.78))
        elif pid.startswith("chapeau"):
            box("head", [-7.2, -5.5, -7.2, 14.4, 0.6, 14.4], dk(0.95))
        elif pid.startswith("bob"):
            box("head", [-6.2, -5.2, -6.2, 12.4, 0.6, 12.4], dk(0.92))
        elif pid.startswith("beret"):
            box("head", [-5.3, -9.1, -5.3, 10.6, 1.5, 10.6], main)
            box("head", [-0.4, -9.9, -0.4, 0.8, 0.8, 0.8], dk(0.8))
        elif pid.startswith("bonnet"):
            box("head", [-4.8, -5.0, -4.8, 9.6, 1.3, 9.6], dk(1.12) if pid != "bonnet_nordik" else 0xE8E8E8)
            if pid in ("bonnet_gris", "bonnet_nordik", "bonnet_raye"):
                box("head", [-1.4, -10.8, -1.4, 2.8, 2.8, 2.8], 0xEDEDED if pid != "bonnet_raye" else 0xF2F2F2)
        elif pid.startswith("casque"):
            box("head", [-5.4, -5.3, -6.6, 10.8, 0.6, 12.0], main)
            box("head", [-0.7, -9.1, -4.7, 1.4, 0.9, 9.4], dk(0.85))
        elif pid.startswith("bandana"):
            box("head", [-1.2, -6.4, 4.3, 2.4, 1.6, 1.2], dk(0.85))
            box("head", [-0.6, -5.2, 4.6, 1.2, 2.6, 0.4], dk(0.85), [12, 0, 0])
    elif slot == "TOP":
        if pid.startswith("sweat") or pid == "veste_survet_volta":
            box("body", [-4.2, -0.6, 2.1, 8.4, 3.0, 1.9], dk(0.84))                       # capuche rabattue
        if pid.startswith(("chemise", "polo", "veste_jean")):
            col = dk(1.04) if pid != "veste_jean" else dk(0.9)
            box("body", [-3.4, -0.7, -2.6, 2.6, 1.0, 0.9], col, [0, 0, -8])
            box("body", [0.8, -0.7, -2.6, 2.6, 1.0, 0.9], col, [0, 0, 8])
            box("body", [-4.0, -0.9, 2.0, 8.0, 1.2, 0.8], col)
        if pid in ("veste_costume", "blazer_marine"):
            box("body", [-4.0, -0.9, 2.0, 8.0, 1.2, 0.8], main)
        if pid == "veste_cuir":
            box("body", [-4.3, -1.0, -2.7, 2.6, 1.6, 0.8], dk(1.3))
            box("body", [1.7, -1.0, -2.7, 2.6, 1.6, 0.8], dk(1.3))
            box("body", [-4.3, -1.1, 2.0, 8.6, 1.6, 0.8], dk(1.3))
        if pid.startswith("doudoune"):
            for y in (2.7, 6.0, 9.3):
                box("body", [-4.65, y, -2.65, 9.3, 0.9, 5.3], dk(0.92))
        if pid in ("manteau_camel", "parka_nordik", "impermeable_jaune"):
            box("body", [-4.5, 11.6, -2.5, 9.0, 4.6, 5.0], dk(0.96))                       # pans du manteau
            box("body", [-4.0, -0.9, 2.0, 8.0, 1.2, 0.8], dk(1.1))
        if pid.startswith("robe"):
            box("body", [-4.7, 11.3, -2.7, 9.4, 5.6, 5.4], main)                          # jupe évasée
    elif slot == "LEGS":
        if pid in ("jean_bleu", "chino_beige", "chino_lezard", "jean_rivage"):
            belt = 0x5A3A22 if "chino" in pid else 0x3B2414
            box("body", [-4.35, 10.7, -2.35, 8.7, 1.0, 4.7], belt)
            box("body", [-0.8, 10.55, -2.6, 1.6, 1.3, 0.35], 0xC9A227)
        if pid.startswith("cargo"):
            box("right_leg", [-2.75, 4.5, -1.3, 0.5, 3.0, 2.6], dk(0.9))
            box("left_leg", [2.25, 4.5, -1.3, 0.5, 3.0, 2.6], dk(0.9))
        if pid.startswith("jupe"):
            h = {"jupe_jean": 5.2, "jupe_longue": 10.6}.get(pid, 6.3)
            box("body", [-4.6, 11.0, -2.6, 9.2, h, 5.2], main)
    elif slot == "FEET":
        sole = SOLES.get(pid)
        if pid.startswith("baskets"):
            legs([-2.35, 11.35, -2.9, 4.7, 0.9, 5.15], sole)
            legs([-2.2, 10.35, -3.0, 4.4, 1.0, 0.7], main)
        elif pid in ("chaussures_cuir", "mocassins", "chaussures_ville"):
            legs([-2.3, 11.5, -2.8, 4.6, 0.7, 5.0], sole)
            legs([-2.1, 10.6, -2.9, 4.2, 0.9, 0.6], main)
        elif pid in ("bottes_marron", "rangers", "bottes_nordik", "bottines"):
            legs([-2.4, 11.4, -2.8, 4.8, 0.9, 5.1], sole)
            if pid == "bottes_marron":
                legs([-2.6, 6.0, -2.6, 5.2, 1.0, 5.2], 0x8A5A30)
            if pid == "bottes_nordik":
                legs([-2.7, 5.6, -2.7, 5.4, 1.4, 5.4], 0xE8E0D0)
        elif pid.startswith("talons"):
            legs([-0.7, 10.1, 2.1, 1.4, 2.1, 0.8], 0x141414)                              # talon
            legs([-2.3, 11.6, -2.9, 4.6, 0.6, 3.4], dk(0.9))
        elif pid == "ballerines":
            legs([-0.8, 10.9, -2.75, 1.6, 0.6, 0.4], 0xFFFFFF)                             # petit noeud
    return E

# ---------------- Icônes ----------------
SHAPES = {  # '#' couleur principale, 'd' sombre, 'l' clair
    "cap": ["................", "................", "................", "................", "......####......", "....########....",
            "...##########...", "...###ll#####...", "...##########...", "...dddddddddd##.", "............###.",
            "................", "................", "................", "................", "................"],
    "beanie": ["................", "................", ".......ll.......", "......llll......", ".....######.....", "....#d#d#d#d....",
               "...#d#d#d#d#d...", "...#d#d#d#d#d...", "...#d#d#d#d#d...", "...llllllllll...", "...llllllllll...",
               "................", "................", "................", "................", "................"],
    "hat": ["................", "................", "................", "................", "......####......", ".....##dd##.....",
            ".....######.....", ".....######.....", ".....dddddd.....", "..############..", "..dddddddddddd..",
            "................", "................", "................", "................", "................"],
    "bucket": ["................", "................", "................", "................", "......####......", ".....######.....",
               ".....######.....", ".....######.....", "....dddddddd....", "..############..", "..dddddddddddd..",
               "................", "................", "................", "................", "................"],
    "beret": ["................", "................", "................", "................", "........#.......", "....#######.....",
              "...#########....", "..###########...", "..dddddddddd....", "................", "................",
              "................", "................", "................", "................", "................"],
    "helmet": ["................", "................", "................", "................", "......####......", ".....#d##d#.....",
               "....##d##d##....", "....##d##d##....", "....########....", "..dddddddddddd..", "................",
               "................", "................", "................", "................", "................"],
    "sneakers": ["................", "................", "................", "................", "................", "................",
                 "................", "..####....####..", "..#ll##...#ll##.", "..######..######", "..#ddd##..#ddd##",
                 "..llllll..llllll", "................", "................", "................", "................"],
    "highs": ["................", "................", "................", "................", "..###.....###...", "..#l#.....#l#...",
              "..#l#.....#l#...", "..#l##....#l##..", "..####....####..", "..######..######", "..######..######",
              "..llllll..llllll", "................", "................", "................", "................"],
    "shoes": ["................", "................", "................", "................", "................", "................",
              "................", "................", "..###.....###...", "..#####...#####.", "..#l####..#l####",
              "..dddddd..dddddd", "................", "................", "................", "................"],
    "boots": ["................", "................", "..ddd.....ddd...", "..###.....###...", "..###.....###...", "..###.....###...",
              "..###.....###...", "..###.....###...", "..#####...#####.", "..######..######", "..######..######",
              "..dddddd..dddddd", "................", "................", "................", "................"],
    "sandals": ["................", "................", "................", "................", "................", "................",
                "................", "................", "..d..d....d..d..", "..dddd....dddd..", "..######..######",
                "..######..######", "................", "................", "................", "................"],
}


def dominant(g):
    from collections import Counter
    return Counter(g.colors).most_common(1)[0][0]


def outline(img):
    out = img.copy()
    for y in range(16):
        for x in range(16):
            if img.getpixel((x, y))[3]:
                continue
            for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1)):
                nx, ny = x + dx, y + dy
                if 0 <= nx < 16 and 0 <= ny < 16 and img.getpixel((nx, ny))[3]:
                    out.putpixel((x, y), (22, 22, 28, 255))
                    break
    return out


def face_pixels(tex, cube, face_x, w, rows):
    u, v, cw, h, d = cube
    return [[tex.getpixel((face_x + x, v + d + y)) for x in range(w)] for y in range(rows)]


def icon_top(tex):
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    body = CUBES["body"][0]
    ra, la = CUBES["arms"]
    for y in range(12):
        for x in range(8):
            img.putpixel((4 + x, 2 + y), tex.getpixel((body[0] + 4 + x, body[1] + 4 + y)))
        for x in range(4):
            img.putpixel((x, 2 + y), tex.getpixel((ra[0] + 4 + x, ra[1] + 4 + y)))
            img.putpixel((12 + x, 2 + y), tex.getpixel((la[0] + 4 + x, la[1] + 4 + y)))
    for x in (7, 8):
        img.putpixel((x, 2), (0, 0, 0, 0))                # encolure
    return outline(img)


def icon_legs(tex):
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    rl, ll = CUBES["legs"]
    for y in range(12):
        for x in range(4):
            img.putpixel((4 + x, 2 + y), tex.getpixel((rl[0] + 4 + x, rl[1] + 4 + y)))
            img.putpixel((8 + x, 2 + y), tex.getpixel((ll[0] + 4 + x, ll[1] + 4 + y)))
    for y in range(7, 14):
        for x in (7, 8):
            img.putpixel((x, y), (0, 0, 0, 0))            # entrejambe
    return outline(img)


def icon_shape(shape, main):
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    c = rgb(main)
    for y, row in enumerate(SHAPES[shape]):
        for x, ch in enumerate(row[:16]):
            if ch == "#":
                img.putpixel((x, y), mul(c, 1.0 if x < 9 else 0.9) + (255,))
            elif ch == "d":
                img.putpixel((x, y), mul(c, 0.65) + (255,))
            elif ch == "l":
                img.putpixel((x, y), mix(c, (255, 255, 255), 0.55) + (255,))
    return outline(img)


PATTERNS = {"HEAD": (["MMM", "M M"], ["MSM", "M M"]),
            "TOP": (["M M", "MMM", "MMM"], ["M M", "MSM", "MMM"]),
            "LEGS": (["MMM", "M M", "M M"], ["MSM", "M M", "M M"]),
            "FEET": (["M M", "M M"], ["M M", "S S"])}


def slot_icon(name, kind):
    """Icône grise d'emplacement vide (style des emplacements d'armure vanilla)."""
    shape = {"head": "cap", "feet": "sneakers"}.get(kind)
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    if shape:
        src = SHAPES[shape]
    elif kind == "top":
        src = ["................", "................", "..####....####..", ".######..######.", ".##############.", ".##############.",
               "...##########...", "....########....", "....########....", "....########....", "....########....",
               "....########....", "....########....", "................", "................", "................"]
    else:
        src = ["................", "................", "....########....", "....########....", "....###..###....", "....###..###....",
               "....###..###....", "....###..###....", "....###..###....", "....###..###....", "....###..###....",
               "....###..###....", "....###..###....", "................", "................", "................"]
    for y, row in enumerate(src):
        for x, ch in enumerate(row[:16]):
            if ch != ".":
                img.putpixel((x, y), (55, 55, 60, 140))
    img.save(os.path.join(A, "textures", "slot", "clothing_" + kind + ".png"))


def main():
    for sub in ("textures/clothing", "textures/item", "textures/slot", "models/item", "lang"):
        os.makedirs(os.path.join(A, sub), exist_ok=True)
    for sub in ("persomanager/recipes", "curios/tags/items"):
        os.makedirs(os.path.join(D, sub), exist_ok=True)
    # anciens fichiers générés
    for sub in ("textures/clothing", "textures/item", "models/item"):
        for f in os.listdir(os.path.join(A, sub)):
            os.remove(os.path.join(A, sub, f))
    for f in os.listdir(os.path.join(D, "persomanager", "recipes")):
        os.remove(os.path.join(D, "persomanager", "recipes", f))

    lang = {"itemGroup.persomanager.vetements": "Vêtements",
            "curios.identifier.clothing_head": "Vêtement : tête", "curios.identifier.clothing_top": "Vêtement : haut",
            "curios.identifier.clothing_legs": "Vêtement : bas", "curios.identifier.clothing_feet": "Vêtement : chaussures"}
    tags = {s: [] for s in ("HEAD", "TOP", "LEGS", "FEET")}
    catalog, seen = [], set()
    for i, (pid, (name, slot, painter, shape, mats)) in enumerate(PIECES.items()):
        g = Garment(i * 31 + 7)
        painter(g)
        g.save(pid)
        if slot == "TOP":
            gs = Garment(i * 31 + 7, slim=True)
            painter(gs)
            gs.save(pid + "_slim")
        if slot == "TOP":
            ic = icon_top(g.img)
        elif slot == "LEGS":
            ic = icon_legs(g.img)
        else:
            ic = icon_shape(shape, dominant(g))
        ic.save(os.path.join(A, "textures", "item", pid + ".png"))
        with open(os.path.join(A, "models", "item", pid + ".json"), "w") as f:
            json.dump({"parent": "item/generated", "textures": {"layer0": "persomanager:item/" + pid}}, f, indent=2)
        lang["item.persomanager." + pid] = name
        tags[slot].append("persomanager:" + pid)
        entry = {"id": pid, "slot": slot, "name": name}
        if GENDER.get(pid):
            entry["gender"] = GENDER[pid]
        if BRAND.get(pid):
            entry["brand"] = BRAND[pid]
            lang["item.persomanager." + pid] = name
        ex = extras_for(pid, slot, dominant(g))
        if ex:
            entry["extras"] = ex
        catalog.append(entry)

        pattern = PATTERNS[slot][1 if mats[1] else 0]
        sig = (tuple(pattern), mats)
        if sig in seen:                                   # recette déjà prise : autre ingrédient d'accent
            for alt in ("string", "iron_nugget", "gold_nugget", "leather", "feather", "paper", "white_dye", "black_dye",
                        "gray_dye", "light_gray_dye", "brown_dye", "lime_dye", "cyan_dye", "orange_dye", "magenta_dye", "bone_meal"):
                mats = (mats[0], alt)
                pattern = PATTERNS[slot][1]
                sig = (tuple(pattern), mats)
                if sig not in seen:
                    break
        assert sig not in seen, "recette en double : " + pid
        seen.add(sig)
        key = {"M": {"item": "minecraft:" + mats[0]}}
        if mats[1]:
            key["S"] = {"item": "minecraft:" + mats[1]}
        with open(os.path.join(D, "persomanager", "recipes", pid + ".json"), "w") as f:
            json.dump({"type": "minecraft:crafting_shaped", "category": "misc", "pattern": pattern, "key": key,
                       "result": {"item": "persomanager:" + pid, "count": 1}}, f, indent=2)

    # Tissu neutre (teinté en jeu) pour les volumes en relief
    fab = Image.new("RGBA", (64, 64))
    rr = random.Random(5)
    for y in range(64):
        for x in range(64):
            v = 232 + rr.randint(-14, 14) - (8 if (x + y) % 4 == 0 else 0)
            fab.putpixel((x, y), (v, v, v, 255))
    fab.save(os.path.join(A, "textures", "clothing", "_fabric.png"))

    for slot, items in tags.items():
        with open(os.path.join(D, "curios", "tags", "items", "clothing_" + slot.lower() + ".json"), "w") as f:
            json.dump({"replace": False, "values": items}, f, indent=2)
    for kind in ("head", "top", "legs", "feet"):
        slot_icon(kind, kind)
    for lg in ("fr_fr", "en_us"):
        with open(os.path.join(A, "lang", lg + ".json"), "w", encoding="utf-8") as f:
            json.dump(lang, f, indent=2, ensure_ascii=False)
    with open(os.path.join(ROOT, "persomanager_clothes.json"), "w", encoding="utf-8") as f:
        json.dump(catalog, f, indent=1, ensure_ascii=False)
    print(len(PIECES), "vêtements générés")


if __name__ == "__main__":
    main()

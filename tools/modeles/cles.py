# Clés de voiture (module vehicules) : le style et l'emblème de chaque marque. Dessinées devant (-z), puis retournées : la main et l'inventaire voient +z.
MATS['orange_m'] = ((0.85, 0.20, 0.01), 0.0, 0.3, 0.4)


def forme(pts, z0, z1, m, b=.12, lisse=40):
    """Plaque de contour quelconque : points (x, y) dans le sens direct vus de +z, étoilés autour de leur centre."""
    n, cx, cy = len(pts), sum(p[0] for p in pts) / len(pts), sum(p[1] for p in pts) / len(pts)
    V = []
    for z, r in ((z0, b), (z0 + b, 0), (z1 - b, 0), (z1, b)):
        for x, y in pts:
            d = math.hypot(x - cx, y - cy)
            V.append((cx + (x - cx) * (1 - r / d), cy + (y - cy) * (1 - r / d), z))
    F = [(k * n + i, k * n + (i + 1) % n, k * n + n + (i + 1) % n, k * n + n + i) for k in range(3) for i in range(n)]
    return Part(V, F + [tuple(range(n))[::-1], tuple(range(3 * n, 4 * n))], m, lisse)


def lisse(P, n=6):
    """Contour fermé arrondi passant par ces points (Catmull-Rom)."""
    o, k = [], len(P)
    for i in range(k):
        a, b, c, d = (P[(i + j) % k] for j in (-1, 0, 1, 2))
        for s in range(n):
            t = s / n
            o.append(tuple(.5 * (2 * b[q] + (c[q] - a[q]) * t + (2 * a[q] - 5 * b[q] + 4 * c[q] - d[q]) * t * t + (3 * b[q] - a[q] - 3 * c[q] + d[q]) * t ** 3) for q in (0, 1)))
    return o


def rond(x0, y0, x1, y1, r, n=7):
    return [(cx + r * math.cos(math.radians(a + 90 * j / n)), cy + r * math.sin(math.radians(a + 90 * j / n)))
            for cx, cy, a in ((x1 - r, y0 + r, -90), (x1 - r, y1 - r, 0), (x0 + r, y1 - r, 90), (x0 + r, y0 + r, 180)) for j in range(n + 1)]


def plaque(x0, y0, x1, y1, z0, z1, m, r, b=.12):
    return forme(rond(x0, y0, x1, y1, r), z0, z1, m, b)


def echelle(P, k, l=None):
    cx, cy = sum(p[0] for p in P) / len(P), sum(p[1] for p in P) / len(P)
    return [(cx + (x - cx) * k, cy + (y - cy) * (l or k)) for x, y in P]


def cadenas(x, y, z, ouvert, m='blanc', k=1.0):
    a = arc((x + (.34 * k if ouvert else 0), y + .28 * k, z), .3 * k, 0, 180, ((1, 0, 0), (0, 1, 0)), 7)
    return [box(x - .46 * k, y - .5 * k, z - .05, x + .46 * k, y + .16 * k, z + .05, m, .03), tube(a, .085 * k, m, 6)]


def coffre(x, y, z, m='blanc', k=1.0):
    """Une voiture de profil, malle levée."""
    P = [(-1.0, -.3), (1.0, -.3), (1.0, .06), (.62, .14), (.25, .5), (-.5, .5), (-.8, .14), (-1.0, .06)]
    o = [forme([(x + a * k, y + b * k) for a, b in P], z - .05, z + .05, m, .02), tube([(x - .55 * k, y + .5 * k, z), (x - 1.0 * k, y + .98 * k, z)], .075 * k, m, 6)]
    return o + [cyl((x + a * k, y - .34 * k, z - .03), .25 * k, .08, 'coque', FRONT, 12, .01) for a in (-.55, .55)] + [tube(arc((x + a * k, y - .34 * k, z - .04), .25 * k, 0, 360, ((1, 0, 0), (0, 1, 0)), 12), .05 * k, m, 5) for a in (-.55, .55)]


def anneau(x, y, z=8, r=1.35, m='inox'):
    return [tube(arc((x, y + r, z), r, 0, 360, ((1, 0, 0), (0, .97, .24)), 26), .14, m, 8, (False, False))]


def lame(x, y0, y1, z=8, l=1.25, m='inox'):
    """Panneton taillé dans la masse, vers le haut."""
    return [box(x - l, y0, z - .3, x + l, y1 - .7, z + .3, m, .1), forme([(x - l, y1 - .8), (x + l, y1 - .8), (x + l * .35, y1), (x - l * .35, y1)], z - .3, z + .3, m, .06)] + \
           [tube([(x - .15, y0 + .3, z - .3), (x - .15, y1 - 2, z - .3), (x + .45, y1 - 1.4, z - .3)], .12, 'graphite', 6)]


# ------------------------------------------------ emblèmes : centre x, y, taille r, posés sur la face z
def plat(P, x, y, r, z, m, e=.1):
    """Tracé vu de face : la clé est regardée depuis -z, x y va donc vers la gauche."""
    return forme([(x - a * r, y + b * r) for a, b in P[::-1]], z - e, z + .04, m, .015)


def ecusson(l=.78, h=1.0):
    """Contour d'écu, pointe en bas."""
    return [(0, -h), (.42 * l, -h * .72), (.82 * l, -h * .3), (l, h * .2), (l, h * .86), (.5 * l, h * .93), (0, h), (-.5 * l, h * .93), (-l, h * .86), (-l, h * .2), (-.82 * l, -h * .3), (-.42 * l, -h * .72)]


# chevaux et taureau de profil, tournés vers la gauche
CHEVAL = [(-.10, -.95), (.06, -.95), (.10, -.55), (.30, -.28), (.44, -.60), (.36, -.92), (.54, -.92), (.62, -.55), (.52, -.10), (.44, .10), (.62, .34), (.80, .30), (.70, .52), (.46, .46), (.30, .24), (.10, .42), (-.02, .74), (-.12, .96),
          (-.20, .84), (-.46, .66), (-.42, .54), (-.22, .56), (-.24, .30), (-.52, .40), (-.66, .20), (-.56, .14), (-.44, .26), (-.26, .08), (-.52, -.02), (-.56, -.22), (-.46, -.22), (-.40, -.08), (-.12, -.14), (-.06, -.50)]
TAUREAU = [(-.95, -.35), (-.80, -.42), (-.62, -.18), (-.40, -.22), (-.46, -.62), (-.32, -.62), (-.20, -.24), (.16, -.18), (.30, -.62), (.46, -.62), (.44, -.20), (.66, -.40), (.80, -.70), (.92, -.62), (.76, -.10), (.72, .24),
           (.94, .56), (.84, .66), (.56, .40), (.20, .44), (-.16, .62), (-.44, .46), (-.70, .30), (-.96, .34), (-.88, .16), (-.84, -.02)]


def e_audi(x, y, r, z):
    return [tube(arc((x + k * r * .78, y, z - .04 - (.02 if i % 2 else 0)), r * .52, 0, 360, ((1, 0, 0), (0, 1, 0)), 22), .07 * r + .03, 'tel_noir', 7, (False, False)) for i, k in enumerate((-1.5, -.5, .5, 1.5))]


def e_mercedes(x, y, r, z):
    b = [(math.cos(math.radians(90 + 60 * k)) * (.97 if k % 2 == 0 else .17), math.sin(math.radians(90 + 60 * k)) * (.97 if k % 2 == 0 else .17)) for k in range(6)]
    return [cyl((x, y, z), r, .06, 'coque', FRONT, 28, .02), plat(b, x, y, r, z - .06, 'blanc'), tube(arc((x, y, z - .08), r, 0, 360, ((1, 0, 0), (0, 1, 0)), 28), .09 * r, 'blanc', 7, (False, False))]


def e_bmw(x, y, r, z):
    o = [cyl((x, y, z), r, .08, 'coque', FRONT, 32, .02), tube(arc((x, y, z - .08), r, 0, 360, ((1, 0, 0), (0, 1, 0)), 32), .06 * r, 'inox', 6, (False, False)), tube(arc((x, y, z - .08), r * .62, 0, 360, ((1, 0, 0), (0, 1, 0)), 26), .045 * r, 'inox', 6, (False, False))]
    for k in range(4):   # vu de face, x est retourné : le bleu est en haut à gauche et en bas à droite
        q = [(0, 0)] + [(.6 * math.cos(math.radians(90 * k + 11.25 * j)), .6 * math.sin(math.radians(90 * k + 11.25 * j))) for j in range(9)]
        o.append(Part([(x + a * r, y + b * r, z - .1) for a, b in q], [tuple(range(10)), tuple(range(10))[::-1]], 'bleu' if k % 2 == 0 else 'blanc', 30))
    return o


def e_porsche(x, y, r, z):
    o = [plat(ecusson(), x, y, r, z, 'or')]
    for s, y0, y1 in ((1, .06, .66), (-1, -.62, -.02)):
        for k in range(4):
            a, b = .12 + k * .16, .20 + k * .16
            bas = lambda t: max(y0, -.92 + t * .95)
            o.append(plat([(s * a, bas(a)), (s * b, bas(b)), (s * b, y1), (s * a, y1)][::s], x, y, r, z - .09, 'rouge_v' if k % 2 == 0 else 'coque', .03))
    return o + [plat(ecusson(.34, .42), x, y - .02 * r, r, z - .12, 'or', .05), plat([(a * .27, b * .33) for a, b in CHEVAL], x, y, r, z - .17, 'coque', .03), plat([(-.7, .74), (.7, .74), (.7, .84), (-.7, .84)], x, y, r, z - .09, 'coque', .02)]


def e_tesla(x, y, r, z, m='blanc'):
    T = [(0, -1.0), (.20, .30), (.26, .52), (.50, .50), (.66, .36), (.72, .52), (.62, .66), (.30, .72), (0, .60), (-.30, .72), (-.62, .66), (-.72, .52), (-.66, .36), (-.50, .50), (-.26, .52), (-.20, .30)]
    return [plat(T, x, y, r, z, m, .06), tube([(x + a * r, y + b * r, z - .03) for a, b in ((-.80, .74), (-.42, .88), (0, .93), (.42, .88), (.80, .74))], .055 * r, m, 6)]


def e_renault(x, y, r, z):
    l = .74
    return [plat([(0, -1), (l, 0), (0, 1), (-l, 0)], x, y, r, z, 'tel_noir', .12), plat([(0, -.6), (l * .6, 0), (0, .6), (-l * .6, 0)], x, y, r, z - .11, 'blanc', .03)]


def e_ferrari(x, y, r, z):
    o = [plat(ecusson(.8), x, y, r, z, 'jaune_s')]
    for k, m in enumerate(('vert_f', 'blanc', 'rouge_v')):
        o.append(plat([(-.72 + .48 * k + d, h) for d, h in ((0, .72), (.48, .72), (.48, .90), (0, .90))], x, y, r, z - .09, m, .03))
    return o + [plat([(a * .74, b * .74 - .1) for a, b in CHEVAL], x, y, r, z - .09, 'coque', .04)]


def e_lamborghini(x, y, r, z):
    return [plat(ecusson(.86), x, y, r, z, 'or'), plat(ecusson(.76, .89), x, y, r, z - .09, 'coque', .03), plat([(a * .60, b * .62) for a, b in TAUREAU], x, y, r, z - .11, 'or', .04)]


def e_maserati(x, y, r, z, m='blanc'):
    o = [tube([(x, y - r, z - .04), (x, y + .5 * r, z - .04)], .09 * r, m, 6), tube([(x + a * r, y + b * r, z - .04) for a, b in ((-.52, .5), (-.56, .1), (-.38, -.22), (0, -.32), (.38, -.22), (.56, .1), (.52, .5))], .09 * r, m, 6), box(x - .2 * r, y - .62 * r, z - .1, x + .2 * r, y - .48 * r, z + .02, m, .02)]
    return o + [plat([(c - .17, .44), (c, .36), (c + .17, .44), (c, 1.0 if c == 0 else .92)], x, y, r, z, m) for c in (-.52, 0, .52)]


def e_mclaren(x, y, r, z):
    P = [(1.0, -.42), (.70, .06), (.20, .34), (-.40, .42), (-1.0, .30), (-.50, .20), (.02, .08), (.42, -.14), (.62, -.44)]
    return [plat(P, x, y, r, z, 'blanc', .08)]


def cle(nom, P, s=13.5, c=(8, 8, 8)):
    for p in P:
        p.v = [(16 - x, y, 16 - z) for x, y, z in p.v]
    asset('item_cle_' + nom, P, 256, (), neutre(c, s, yaw=205, pitch=10), neutre=True)


Z = 7.1   # face avant des boîtiers
# --- standard : boîtier noir à trois touches, panneton déployé
c0 = lisse([(5.2, 2.6), (8, 1.9), (10.8, 2.6), (11.2, 6), (10.5, 9.2), (8, 9.8), (5.5, 9.2), (4.8, 6)])
cle('defaut', [forme(c0, Z, 8.9, 'coque', .3), forme(echelle(c0, .86), Z - .06, Z + .1, 'graphite', .05)] + lame(8, 9.4, 15.2)
    + [q for y, t in ((8.05, 0), (6.0, 1), (3.95, 2)) for q in [plaque(6.3, y - .8, 9.7, y + .8, Z - .22, Z + .1, 'caoutchouc', .7, .1)] + (cadenas(8, y, Z - .24, t == 1) if t < 2 else coffre(8, y - .05, Z - .24, k=.75))]
    + [cyl((9.9, 9.0, Z), .16, .1, 'led_r', FRONT, 10, .02)] + anneau(8, .1 - 1.2, r=1.2))

# --- Audi : long boîtier rectangulaire, jonc chromé, touches en colonne sur laque noire
cle('audi', [plaque(5.1, 1.6, 10.9, 14.4, Z + .12, 8.88, 'coque', 1.1, .25), plaque(4.98, 1.5, 11.02, 14.5, 7.72, 8.28, 'inox', 1.2, .14), plaque(5.55, 4.3, 10.45, 13.9, Z - .05, Z + .3, 'tel_noir', .7, .08),
              plaque(5.55, 2.0, 10.45, 3.95, Z - .05, Z + .3, 'alu', .6, .08)]
    + [q for y, t in ((12.2, 0), (9.6, 1), (7.0, 2)) for q in [plaque(6.1, y - 1.05, 9.9, y + 1.05, Z - .2, Z + .1, 'graphite', .45, .08)] + (cadenas(8, y, Z - .22, t == 1, k=1.15) if t < 2 else coffre(8, y - .05, Z - .22, k=.95))]
    + [cyl((8, 5.1, Z - .04), .18, .1, 'led_r', FRONT, 10, .02)] + e_audi(8, 2.97, 1.12, Z - .05) + anneau(8, .55 - 1.6, r=1.25))

# --- Mercedes : galet noir laqué, pointe et ceinture chromées
m0 = lisse([(6.0, 2.4), (8, 1.4), (10.0, 2.4), (11.0, 5.6), (11.1, 9.6), (10.3, 13.2), (8, 14.4), (5.7, 13.2), (4.9, 9.6), (5.0, 5.6)])
cle('mercedes', [forme(m0, Z, 8.9, 'tel_noir', .34), forme(echelle(m0, 1.025, 1.012), 7.75, 8.25, 'inox', .16),
                  forme(lisse([(6.35, 2.7), (8, 1.9), (9.65, 2.7), (10.15, 4.7), (8, 5.3), (5.85, 4.7)]), Z - .1, Z + .3, 'inox', .1)]
    + [q for y, t in ((12.0, 0), (9.6, 1), (7.2, 2)) for q in [forme(rond(6.2, y - .95, 9.8, y + .95, .93), Z - .16, Z + .2, 'inox', .08), forme(rond(6.36, y - .79, 9.64, y + .79, .77), Z - .22, Z + .1, 'coque', .06)]
       + (cadenas(8, y, Z - .24, t == 1) if t < 2 else coffre(8, y - .05, Z - .24, k=.85))] + e_mercedes(8, 3.75, 1.05, Z - .1) + anneau(8, .3 - 1.5, r=1.2))

# --- BMW : boîtier biseauté, flancs argentés, liseré bleu, grosse touche centrale
b0 = [(5.6, 1.6), (10.4, 1.6), (11.1, 2.4), (11.3, 9.6), (10.5, 14.0), (9.9, 14.5), (6.1, 14.5), (5.5, 14.0), (4.7, 9.6), (4.9, 2.4)]
cle('bmw', [forme(b0, Z + .1, 8.9, 'coque', .3), forme([(4.75, 2.5), (5.75, 2.0), (5.65, 9.4), (6.3, 14.0), (5.55, 13.8), (4.6, 9.6)], Z - .04, 8.95, 'alu', .1), forme([(10.25, 2.0), (11.25, 2.5), (11.4, 9.6), (10.45, 13.8), (9.7, 14.0), (10.35, 9.4)], Z - .04, 8.95, 'alu', .1),
            forme([(5.8, 2.6), (6.0, 2.5), (5.92, 9.4), (6.5, 13.4), (6.32, 13.5), (5.74, 9.5)], Z - .1, Z + .3, 'bleu', .03), forme([(10.0, 2.5), (10.2, 2.6), (10.26, 9.5), (9.68, 13.5), (9.5, 13.4), (10.08, 9.4)], Z - .1, Z + .3, 'bleu', .03)]
    + [forme(rond(6.45, 4.95, 9.55, 6.6, .5), Z - .12, Z + .2, 'graphite', .08), cyl((8, 8.7, Z + .05), 1.75, .28, 'inox', FRONT, 32, .08), cyl((8, 8.7, Z - .1), 1.52, .2, 'tel_noir', FRONT, 32, .06), forme(rond(6.45, 2.6, 9.55, 4.6, .5), Z - .12, Z + .2, 'graphite', .08)]
    + e_bmw(8, 12.4, 1.2, Z + .08) + cadenas(8, 5.72, Z - .15, True, k=.85) + cadenas(8, 8.65, Z - .34, False, k=1.5) + coffre(8, 3.52, Z - .15, k=.9) + anneau(8, .4 - 1.45, r=1.2))

# --- Porsche : silhouette de voiture vue de dessus, flancs rouges
p0 = lisse([(6.4, 1.7), (8, 1.4), (9.6, 1.7), (10.7, 3.2), (10.9, 5.6), (10.35, 8.2), (10.6, 11.2), (9.9, 13.7), (8, 14.6), (6.1, 13.7), (5.4, 11.2), (5.65, 8.2), (5.1, 5.6), (5.3, 3.2)])
cle('porsche', [forme(p0, Z + .15, 8.85, 'rouge_v', .3), forme(echelle(p0, .8, .95), Z - .12, 9.05, 'tel_noir', .28),
                 forme(lisse([(6.6, 10.6), (8, 11.0), (9.4, 10.6), (9.1, 8.9), (8, 8.7), (6.9, 8.9)]), Z - .24, Z + .2, 'verre_noir', .06), forme(lisse([(6.7, 4.2), (8, 3.9), (9.3, 4.2), (9.1, 5.6), (8, 5.8), (6.9, 5.6)]), Z - .24, Z + .2, 'graphite', .06)]
    + [q for s in (-1, 1) for q in [lathe((8 + s * 1.42, 12.75, Z + .12), FRONT, [(.55, 0), (.52, .3), (.3, .42), (0, .45)], 'blanc', 16), forme(rond(8 + s * 1.05 - .55, 6.5, 8 + s * 1.05 + .55, 8.2, .3), Z - .22, Z + .2, 'coque_m', .05)]]
    + cadenas(6.95, 7.3, Z - .25, False, k=.75) + cadenas(9.05, 7.3, Z - .25, True, k=.7) + coffre(8, 4.85, Z - .27, k=.75) + e_porsche(8, 12.55, 1.0, Z - .12) + anneau(8, .25 - 1.4, r=1.15))

# --- Tesla : une carte fine et sombre
cle('tesla', [plaque(4.0, 1.4, 12.0, 14.6, 7.82, 8.18, 'tel_noir', .9, .06), plaque(4.35, 1.75, 11.65, 14.25, 7.78, 7.86, 'coque_m', .7, .02)]
    + [tube([(5.3, 9.0, 7.78), (5.7, 9.1, 7.78), (6.6, 10.0, 7.78), (7.7, 10.35, 7.78), (9.0, 10.15, 7.78), (10.1, 9.35, 7.78), (10.75, 9.0, 7.78)], .07, 'blanc', 6), tube([(5.3, 9.0, 7.78), (5.3, 8.4, 7.78), (10.75, 8.35, 7.78), (10.75, 9.0, 7.78)], .07, 'blanc', 6)]
    + [tube(arc((x, 8.4, 7.74), .5, 0, 360, ((1, 0, 0), (0, 1, 0)), 16), .07, 'blanc', 6) for x in (6.5, 9.55)] + [tube(arc((8, 4.2, 7.78), r, 45, 135, ((1, 0, 0), (0, 1, 0)), 8), .08, 'alu_g', 6) for r in (.6, 1.15, 1.7)] + e_tesla(8, 12.5, 1.1, 7.78))

# --- supersport : goutte de cuir rouge cerclée de carbone, touche métal
s0 = lisse([(6.6, 1.9), (8, 1.4), (9.4, 1.9), (10.9, 5.0), (11.3, 8.4), (10.4, 12.2), (8, 14.4), (5.6, 12.2), (4.7, 8.4), (5.1, 5.0)])
def sport(nom, cuir, filet, embleme=()):
    cle(nom, [forme(s0, 7.0, 9.0, 'graphite', .25), forme(echelle(s0, .88), 6.86, 9.12, cuir, .32), forme([(8, 3.2), (9.0, 6.6), (9.3, 12.0), (8, 13.0), (6.7, 12.0), (7.0, 6.6)], 6.66, 7.1, 'coque', .1)]
    + [q for y, t in ((11.1, 0), (9.1, 1), (7.2, 2)) for q in [cyl((8, y, 6.72), .78, .16, 'inox', FRONT, 24, .05), cyl((8, y, 6.6), .62, .14, 'graphite', FRONT, 24, .04)] + (cadenas(8, y - .02, 6.42, t == 1, k=.7) if t < 2 else coffre(8, y - .03, 6.42, k=.45))]
    + [tube([(6.15, 5.2, 6.93), (5.75, 8.2, 6.93), (6.3, 11.4, 6.93)], .06, filet, 6), tube([(9.85, 5.2, 6.93), (10.25, 8.2, 6.93), (9.7, 11.4, 6.93)], .06, filet, 6)] + anneau(8, .2 - 1.35, r=1.2) + list(embleme))


sport('supersport', 'rouge_v', 'jaune_s')
sport('ferrari', 'rouge_v', 'jaune_s', e_ferrari(8, 4.4, 1.25, 6.66))
sport('lamborghini', 'jaune_s', 'coque', e_lamborghini(8, 4.4, 1.25, 6.66))
sport('maserati', 'bleu_p', 'blanc', e_maserati(8, 4.4, 1.25, 6.66))
sport('mclaren', 'orange_m', 'coque', [cyl((8, 4.4, 6.72), 1.2, .08, 'coque', FRONT, 28, .02)] + e_mclaren(8, 4.4, 1.0, 6.64))

# --- Renault : la carte mains libres, épaisse, quatre touches sur le côté
cle('renault', [plaque(3.9, 2.0, 12.1, 14.0, 7.35, 8.65, 'blanc', 1.3, .22), plaque(3.8, 1.9, 12.2, 14.1, 7.8, 8.2, 'inox', 1.4, .1), plaque(4.4, 2.5, 8.1, 13.5, 7.26, 7.5, 'tel_noir', .9, .06)]
    + [q for y, t in ((12.0, 0), (9.4, 1), (6.8, 2), (4.2, 3)) for q in [plaque(5.0, y - .95, 7.5, y + .95, 7.14, 7.4, 'graphite', .5, .08)]
       + (cadenas(6.25, y, 7.12, t == 1) if t < 2 else coffre(6.25, y - .05, 7.12, k=.8) if t == 2 else [tube([(5.8, y + .35, 7.12), (6.7, y + .35, 7.12)], .08, 'blanc', 6), tube([(5.8, y, 7.12), (6.7, y, 7.12)], .08, 'blanc', 6), tube([(5.8, y - .35, 7.12), (6.7, y - .35, 7.12)], .08, 'blanc', 6)])]
    + e_renault(10.15, 8, 1.9, 7.35) + anneau(11.0, .75 - 1.4, r=1.0))

# --- moto : tête noire épaisse, long panneton, anneau et lanière
t0 = lisse([(5.6, 3.0), (8, 2.4), (10.4, 3.0), (10.9, 5.4), (9.6, 7.4), (8, 7.9), (6.4, 7.4), (5.1, 5.4)])
cle('moto', [forme(t0, 7.2, 8.8, 'coque', .3), forme(echelle(t0, .62), 7.05, 8.95, 'rouge_v', .12)] + lame(8, 7.6, 15.0, l=.95) + [tube(arc((8, 3.1, 8), .5, 0, 360, ((1, 0, 0), (0, 1, 0)), 14), .1, 'inox', 6)]
    + anneau(8, 2.6 - 2.5, r=1.25) + [box(7.2, -3.6, 7.75, 8.8, .3, 8.25, 'rouge_v', .15), box(7.1, -.3, 7.65, 8.9, .5, 8.35, 'inox', .08)], 21, (8, 5.6, 8))

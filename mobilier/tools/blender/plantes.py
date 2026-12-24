# Légumes et fleurs à planter. Pied au centre du bloc (8, 0, 8), à l'échelle de la pleine terre ; les bacs et les pots les réduisent.
# Groupes : '' = tiges et feuilles ; légumes : 'teinte' = ce qu'on récolte, en blanc, coloré par plantes.json ;
# fleurs : 'bouton' puis 'fleur', l'un ou l'autre selon l'âge.
MATS.update({
    'feuille_c': ((0.16, 0.36, 0.06), 0.0, 0.55, 0.1), 'feuille_b': ((0.10, 0.22, 0.12), 0.0, 0.6, 0.05), 'petale_r': ((0.58, 0.015, 0.04), 0.0, 0.55, 0.1),
    'violet': ((0.20, 0.07, 0.44), 0.0, 0.6, 0.0), 'mauve': ((0.50, 0.30, 0.66), 0.0, 0.6, 0.0), 'bleu_p': ((0.16, 0.27, 0.68), 0.0, 0.6, 0.0), 'coeur': ((0.10, 0.05, 0.02), 0.0, 0.85, 0.0),
    'petale_b': ((0.82, 0.81, 0.76), 0.0, 0.5, 0.05), 'petale_j': ((0.90, 0.55, 0.03), 0.0, 0.5, 0.05),
})


def repere(d):
    d = np.array(d, float); d /= np.linalg.norm(d)
    u = np.cross((0, 0, 1) if abs(d[2]) < .9 else (1, 0, 0), d); u /= np.linalg.norm(u)
    return u, d, np.cross(u, d)


def corolle(c, d, n, prof, w, mat, phase=0., k0=.14):
    """n pétales autour de l'axe d : prof = [(rayon, hauteur)], w = demi-largeur au plus large."""
    u, d, v = repere(d); c = np.array(c, float); o = []
    for i in range(n):
        a = phase + 2 * math.pi * i / n
        ra, ta = u * math.cos(a) + v * math.sin(a), -u * math.sin(a) + v * math.cos(a)
        V, W, F = [], [], []
        for j, (r, y) in enumerate(prof):
            q0, q1 = prof[max(0, j - 1)], prof[min(len(prof) - 1, j + 1)]
            tr, ty = q1[0] - q0[0], q1[1] - q0[1]; m = math.hypot(tr, ty) or 1
            no = (ra * -ty + d * tr) / m
            t = j / (len(prof) - 1); l = w * math.sin(math.pi * (k0 + (.93 - k0) * t)) + .04
            p = c + ra * r + d * y
            for s in (-1, 0, 1):
                x = p + ta * l * s - no * (.12 * l if s == 0 else 0)
                V.append(tuple(x)); W.append(tuple(x - no * .07))
        for j in range(len(prof) - 1):
            b = j * 3; F += [(b, b + 1, b + 4, b + 3), (b + 1, b + 2, b + 5, b + 4)]
        o.append(deux_faces(V, W, F, mat))
    return o


def fe(c, a, L, w, h, bout=.75, mat='feuille', n=4):
    """Feuille qui part de c vers l'angle a : longueur L, demi-largeur w, montée h, bout à h * bout."""
    u = np.array([math.cos(a), 0, math.sin(a)]); c = np.array(c, float); s = np.cross(u, UP); v = []
    p = bezier(c, c + u * L * .15 + (0, h * .7, 0), c + u * L * .6 + (0, h * 1.15, 0), c + u * L + (0, h * bout, 0), n)
    for j, q in enumerate(p):
        k = w * math.sin(math.pi * min(1, (j + .35) / (n + .3))) + .05
        v += [tuple(q - s * k), tuple(q + (0, -.16 * w, 0)), tuple(q + s * k)]
    f = []
    for j in range(n):
        b = j * 3; f += [(b, b + 1, b + 4, b + 3), (b + 1, b + 2, b + 5, b + 4)]
    return deux_faces(v, [(x, y - .06, z) for x, y, z in v], f, mat)


def rosette(c, n, L, w, h, bout=.6, mat='feuille', ph=0., var=.18):
    return [fe(c, ph + i * 2.4 + random.uniform(-.2, .2), L * random.uniform(1 - var, 1 + var), w * random.uniform(1 - var, 1 + var), h * random.uniform(1 - var, 1 + var), bout, mat) for i in range(n)]


def tige(a, b, r=.2, courbe=.6, mat='feuille'):
    a, b = np.array(a, float), np.array(b, float); m = a * .4 + b * .6; m[0] = a[0] * (1 - .3 * courbe) + b[0] * .3 * courbe; m[2] = a[2] * (1 - .3 * courbe) + b[2] * .3 * courbe
    return tube(bezier(a, a + (0, (b[1] - a[1]) * .35, 0), m, b, 4), r, mat, 5)


def bille(c, r, mat='peint', e=1., seg=14): return lathe(c, UP, [(0, -r * e), (r * .62, -r * .78 * e), (r * .97, -r * .22 * e), (r * .95, r * .3 * e), (r * .6, r * .8 * e), (0, r * .92 * e)], mat, seg)
def etage(c, h0, h1, n, L, w, mat='feuille'): return [fe((c[0], c[1] + h0 + (h1 - h0) * i / max(1, n - 1), c[2]), i * 2.4, L * (1 - .35 * i / n), w * (1 - .3 * i / n), 1.6, -.1, mat, 5) for i in range(n)]


O8, NUE, AU = (8, 0, 8), (), dict(view=False)
PL = lambda nom, parts, t=256: asset(nom, parts, t, NUE, **AU)
polaire = lambda r, a, y: (8 + r * math.cos(a), y, 8 + r * math.sin(a))

# ------------------------------------------------------------------ légumes
random.seed(11)
PL('plante_rond', [tube([(8.5, 0, 8.4), (8.5, 14.5, 8.4)], .22, 'chene', 6), tige(O8, (8.1, 13.4, 8.1), .24, .2)] + etage(O8, 2, 12.8, 13, 4.6, 1.15) + T(*[bille(polaire(r, a, y), s) for r, a, y, s in ((2.6, .3, 4.4, 1.25), (2.5, 2.3, 5.6, 1.15), (2.7, 4.3, 4.9, 1.3), (2.1, 1.2, 8, 1.05), (2.2, 3.4, 8.7, 1), (1.8, 5.4, 10.2, .9))]))
random.seed(12)
PL('plante_long', [tige(O8, (8, 8.6, 8), .3, .2)] + [tige((8, 4, 8), polaire(2.6, a, 7.6), .18) for a in (.6, 2.7, 4.8)] + etage(O8, 3, 9, 13, 5, 1.5) + T(*[lathe(polaire(3, a, y), (.12 * math.cos(a), -1, .12 * math.sin(a)), [(0, -.2), (.5, 0), (.85, .9), (1.05, 2.4), (.95, 3.6), (.5, 4.3), (0, 4.5)], 'peint', 14) for a, y in ((.6, 6.6), (2.7, 6.9), (4.8, 6.3))]))
random.seed(13)
PL('plante_fin', [tige(O8, (8, 9, 8), .26, .2)] + etage(O8, 2.4, 9.4, 16, 4.4, .95) + T(*[lathe(polaire(2.4 + (i % 3) * .5, i * .9, 5.4 + (i * 1.7) % 3.4), (.25 * math.cos(i * .9), -1, .25 * math.sin(i * .9)), [(0, 0), (.34, .3), (.36, 1.6), (.2, 2.9), (0, 3.4)], 'peint', 8) for i in range(9)]))
random.seed(14)
PL('plante_salade', rosette(O8, 9, 5, 1.9, 3, .45, 'feuille_c') + T(*rosette((8, .3, 8), 9, 3.4, 1.7, 5.2, .9, 'peint', .7), *rosette((8, .5, 8), 6, 1.7, 1.2, 5.6, 1.05, 'peint', .2)))
random.seed(15)
PL('plante_chou', rosette(O8, 9, 5.6, 2.3, 3.4, .5, 'feuille_b') + T(bille((8, 3.2, 8), 2.9, e=.95, seg=20), *corolle((8, .6, 8), UP, 6, [(1, 0), (2.7, .9), (3.2, 2.8), (2.5, 4.6), (1.4, 5.5)], 1.9, 'peint'), *corolle((8, .7, 8), UP, 5, [(1, .2), (2.8, 1.2), (3, 3), (2, 4.9), (.6, 5.7)], 1.7, 'peint', .5)))
random.seed(16)
PL('plante_fleurette', rosette(O8, 9, 5.8, 1.8, 5, .8, 'feuille_b') + [tige(O8, (8, 3, 8), .9, 0, 'feuille_c')] + T(*[bille((8 + 2.5 * math.sin(p) * math.cos(a), 3.3 + 1.9 * math.cos(p), 8 + 2.5 * math.sin(p) * math.sin(a)), 1.05, seg=9) for p, m in ((0, 1), (.62, 6), (1.2, 10)) for a in np.arange(m) * 2 * math.pi / m]))
random.seed(17)
def fanes(c, n, h, r, w=.55, mat='feuille'):
    o = []
    for i in range(n):
        a = i * 2.4; b = (c[0] + r * math.cos(a) * random.uniform(.5, 1), c[1] + h * random.uniform(.75, 1.1), c[2] + r * math.sin(a) * random.uniform(.5, 1))
        o.append(tige(c, b, .11, .7, mat)); p = np.array(c, float); q = np.array(b)
        o += [fe(tuple(p + (q - p) * t), a + s * 1.2, 1.6 * (1.25 - t * .5), w, .5, .4, mat, 3) for t in (.45, .7, .95) for s in (-1, 1)]
    return o
PL('plante_racine', fanes((8, 1.4, 8), 8, 7.4, 3.6) + T(lathe((8, -1, 8), UP, [(0, 0), (1.5, 0), (1.75, 1.4), (1.35, 2.4), (.4, 2.7), (0, 2.6)], 'peint', 18)))
random.seed(18)
PL('plante_tubercule', [tige(O8, polaire(2.4, a, 7), .26) for a in (0, 1.6, 3.1, 4.7)] + sum([etage(polaire(1.6, a, 0), 2.4, 7.4, 5, 3.2, 1.05) for a in (0, 1.6, 3.1, 4.7)], []) + T(*[lathe(polaire(r, a, .5), (math.cos(a + 1), .1, math.sin(a + 1)), [(0, -1.5), (.8, -1.1), (1.05, 0), (.85, 1), (0, 1.5)], 'peint', 12) for r, a in ((3.4, .4), (3.7, 1.9), (3.3, 3.3), (3.8, 4.4), (2.6, 5.4))]))
random.seed(19)
PL('plante_bulbe', [fe((8 + .3 * math.cos(a), 1.6, 8 + .3 * math.sin(a)), a, random.uniform(1.4, 3.4), .42, random.uniform(7.4, 10), 1, 'feuille_b', 7) for a in np.arange(0, 6.2, .7)] + T(lathe((8, -.6, 8), UP, [(0, 0), (1.3, .2), (1.9, 1.2), (1.6, 2.2), (.75, 3.1), (.5, 4.2), (0, 4.3)], 'peint', 18)))
random.seed(20)
PL('plante_mais', [tube(bezier(O8, (8, 7, 8), (8.2, 13, 8), (8, 20, 8.2), 8), .42, 'feuille_c', 8)] + [fe((8, 2 + i * 1.75, 8), i * math.pi + random.uniform(-.5, .5), 5.6 - i * .22, .8, 3, -.05, 'feuille', 8) for i in range(9)] + [tube([(8, 19.6, 8.1), polaire(1.5, a, 23)], .11, 'ivoire', 5) for a in np.arange(0, 6, 1.05)] + [fe(polaire(.6, a, y), a + s, 1.5, .6, 2.6, 1, 'feuille_c', 4) for a, y in ((.8, 7.4), (3.9, 9.8)) for s in (-1, 0, 1)] + T(*[lathe(polaire(.7, a, y), (.32 * math.cos(a), 1, .32 * math.sin(a)), [(0, 0), (.8, .4), (.92, 1.8), (.7, 3.4), (.2, 4.4), (0, 4.5)], 'peint', 12) for a, y in ((.8, 7.6), (3.9, 10))]))
random.seed(21)
PL('plante_baies', sum([[tige(O8, polaire(r, a, h), .12, .8)] + [fe(polaire(r, a, h), a + s, 1.9, .85, .5, .2, 'feuille', 4) for s in (-1.1, 0, 1.1)] for r, a, h in [(random.uniform(1.6, 3.6), i * 2.4, random.uniform(3, 5.6)) for i in range(11)]], []) + T(*[lathe(polaire(3.2 + (i % 2) * .9, i * .9 + .4, 2.2 + (i * 1.3) % 1.8), (.3 * math.cos(i), -1, .3 * math.sin(i)), [(0, -.1), (.7, 0), (.82, .5), (.5, 1.3), (0, 1.7)], 'peint', 10) for i in range(7)]))
random.seed(22)
def cotes(c, r, h, n=9):
    v, f, m, k = [], [], n * 4, 8
    for j in range(k + 1):
        p = math.pi * j / k
        for i in range(m):
            a = 2 * math.pi * i / m; q = r * math.sin(p) ** .8 * (1 - .09 * abs(math.cos(a * n / 2)) ** 6) if 0 < j < k else .02
            v.append((c[0] + q * math.cos(a), c[1] + h * (1 - math.cos(p)) / 2 * (1 if j < k else .94), c[2] + q * math.sin(a)))
    for j in range(k):
        for i in range(m): f.append((j * m + i, j * m + m + i, j * m + m + (i + 1) % m, j * m + (i + 1) % m))
    return Part(v, f, 'peint', 50)
PL('plante_courge', [tube(bezier((8, .3, 8), (5, 1, 6), (4, .4, 10), (6, .4, 12.4), 10), .22, 'feuille', 6), tube([(9.4, 4.6, 8.8), (9.6, 5.4, 8.9), (9.2, 6, 9.2)], .3, 'feuille_c', 7)] + [q for r, a, h in ((3.6, 2.5, 3.4), (4, 3.6, 2.8), (3.8, 4.6, 3.6), (3.4, 1.5, 3), (4.4, 5.6, 2.6)) for q in [tige((8, .2, 8), polaire(r, a, h), .16)] + [fe(polaire(r, a, h), a + s, 2.4, 1.3, .3, -.4, 'feuille', 4) for s in (-1.3, 0, 1.3)]] + T(cotes((9.4, 0, 8.8), 3.1, 4.9)))
random.seed(23)
EP = [(random.uniform(.6, 3.4), i * 2.4, random.uniform(9.4, 11.6)) for i in range(9)]
PL('plante_epi', [q for r, a, h in EP for q in (tige(polaire(r * .6, a, 0), polaire(r, a, h), .12, .5, 'feuille_c'), fe(polaire(r * .7, a, 3), a + 1, 3, .32, 3, .6, 'feuille_c', 5))] + T(*[lathe(polaire(r, a, h - .4), (.12 * math.cos(a), 1, .12 * math.sin(a)), [(0, 0), (.42, .4), (.55, 1.4), (.5, 2.6), (.3, 3.6), (0, 4.2)], 'peint', 8) for r, a, h in EP]))

# ------------------------------------------------------------------ fleurs
B, FL = (lambda *p: G('bouton', *p)), (lambda *p: G('fleur', *p))
vers = lambda a, k: (k * math.cos(a), 1, k * math.sin(a))


def bouton(c, d, mat, r=.6, h=1.8):
    return [lathe(c, d, [(0, 0), (r * .8, h * .12), (r, h * .4), (r * .62, h * .8), (0, h)], mat, 10), lathe(c, d, [(0, -.1), (r * .95, h * .1), (r * 1.1, h * .38), (r * .9, h * .4), (0, h * .3)], 'feuille_c', 8)]


random.seed(31)
RS = [(1.9, .4, 11, .3), (2.5, 2.5, 9, .45), (2.2, 4.5, 7.6, .5)]
def rose(c, d, m='petale_r'):
    return [lathe(c, d, [(0, 0), (.5, .1), (.7, .9), (.45, 1.8), (0, 1.9)], m, 10)] + corolle(c, d, 3, [(.2, 0), (.8, .5), (.9, 1.3), (.6, 2)], .85, m, .3) + corolle(c, d, 5, [(.2, 0), (1.15, .4), (1.45, 1.2), (1.4, 1.95)], 1.05, m, .8) + corolle(c, d, 5, [(.2, -.05), (1.4, .15), (2.05, .8), (2.4, 1.35)], 1.25, m, .1) + corolle(c, d, 5, [(.2, -.1), (1, -.15), (1.6, -.3)], .28, 'feuille_c', .4)
PL('fleur_rose', sum([[tige(O8, polaire(r, a, h), .2)] + [fe(polaire(r * t, a, h * t), a + s, 2.3, .8, .7, .2, 'feuille', 4) for t, s in ((.4, 1.4), (.55, -1.3), (.7, .6), (.82, -2.4))] for r, a, h, k in RS], []) + rosette((8, .2, 8), 5, 3, .9, 2.4) + B(*sum([bouton(polaire(r, a, h), vers(a, k), 'petale_r', .7, 1.9) for r, a, h, k in RS], [])) + FL(*sum([rose(polaire(r, a, h), vers(a, k)) for r, a, h, k in RS], [])))
random.seed(32)
TU = [(1.4, .3, 10.4, .1, 'petale_r'), (2.2, 2.1, 9, .2, 'petale_j'), (2.3, 3.9, 9.8, .16, 'rose'), (2, 5.4, 8.2, .24, 'petale_r')]
def tulipe(c, d, m): return corolle(c, d, 3, [(.15, 0), (1.05, .5), (1.35, 1.6), (1.1, 2.8), (.75, 3.4)], 1.15, m) + corolle(c, d, 3, [(.15, .02), (.95, .5), (1.2, 1.6), (.95, 2.8), (.55, 3.5)], 1.1, m, 1.05) + [lathe(c, d, [(0, 0), (.3, .1), (.3, 1.5), (0, 1.7)], 'petale_j', 6)]
PL('fleur_tulipe', sum([[tige(polaire(r * .5, a, 0), polaire(r, a, h), .22, .3, 'feuille_c'), fe(polaire(r * .5, a, 0), a + .8, 2.4, .8, 6.6, 1, 'feuille_b', 7), fe(polaire(r * .5, a, 0), a - 1.4, 3, .75, 5, .85, 'feuille_b', 7)] for r, a, h, k, m in TU], []) + B(*sum([bouton(polaire(r, a, h), vers(a, k), 'feuille_c', .65, 2.4) for r, a, h, k, m in TU], [])) + FL(*sum([tulipe(polaire(r, a, h), vers(a, k), m) for r, a, h, k, m in TU], [])))
random.seed(33)
LV = [(random.uniform(1, 4.2), i * 2.4, random.uniform(8, 10.6)) for i in range(12)]
def lavande(r, a, h, m, k): return [lathe(polaire(r, a, h - 1), vers(a, .16), [(0, 0)] + [q for j in range(4) for q in ((.52 * k * (1 - j * .1), j * .95 + .3), (.26 * k, j * .95 + .85))] + [(0, 4.3)], m, 6)]
PL('fleur_lavande', [tige(polaire(r * .35, a, 0), polaire(r, a, h), .1, .6, 'feuille_b') for r, a, h in LV] + rosette((8, 0, 8), 14, 3.4, .36, 4.6, .9, 'feuille_b') + B(*sum([lavande(r, a, h, 'feuille_b', .7) for r, a, h in LV], [])) + FL(*sum([lavande(r, a, h, 'violet' if i % 3 else 'mauve', 1.15) for i, (r, a, h) in enumerate(LV)], [])))
random.seed(34)
MA_ = [(1.2, .2, 9.6, .15), (2.8, 1.5, 7.6, .4), (3, 2.9, 8.8, .35), (2.8, 4.2, 6.8, .45), (3.2, 5.4, 8, .4)]
PL('fleur_marguerite', [tige(polaire(r * .3, a, 0), polaire(r, a, h), .13, .6, 'feuille_c') for r, a, h, k in MA_] + rosette((8, .1, 8), 13, 3.6, .7, 2.2, .5, 'feuille') + B(*sum([bouton(polaire(r, a, h), vers(a, k), 'petale_b', .55, 1) for r, a, h, k in MA_], [])) + FL(*sum([corolle(polaire(r, a, h), vers(a, k), 13, [(.3, .1), (1.3, .25), (2.15, .1)], .3, 'petale_b') + [lathe(polaire(r, a, h), vers(a, k), [(0, -.1), (.72, 0), (.75, .3), (.4, .56), (0, .62)], 'petale_j', 12)] for r, a, h, k in MA_], [])))
random.seed(35)
HO = [(2.1, .5, 8, 2.5), (2.4, 2.6, 6.8, 2.3), (2.3, 4.7, 7.4, 2.4)]
def boule(c, r, ms, n=26):
    # dos des fleurettes jamais vu : une seule face, sinon la boule pèse 4 000 quads
    o = [bille(c, r * .86, ms[0], seg=10)]
    for i in range(n):
        y = 1 - 1.75 * (i + .5) / n; q = math.sqrt(max(0, 1 - y * y)); a = i * 2.39996; d = np.array((q * math.cos(a), y, q * math.sin(a)))
        f = corolle(tuple(np.array(c) + d * r * .92), d, 4, [(.02, 0), (.48, .16), (.86, .06)], .42, ms[i % len(ms)], i * .7, .2)
        for p in f: p.f = p.f[::2]
        o += f
    return o
PL('fleur_hortensia', [tige(O8, polaire(r, a, h - 1.6), .24) for r, a, h, s in HO] + rosette((8, 1, 8), 11, 5, 1.8, 3.4, .5) + rosette((8, 3, 8), 7, 4.2, 1.6, 2.6, .4, ph=1) + B(*[bille(polaire(r, a, h - .7), 1.2, 'feuille_c', .8, 12) for r, a, h, s in HO]) + FL(*sum([boule(polaire(r, a, h), s, ms) for (r, a, h, s), ms in zip(HO, (('bleu_p', 'mauve'), ('bleu_p',), ('mauve', 'bleu_p')))], [])))
random.seed(36)
SO, SD = (8, 20.4, 7.4), (0, .45, -1)
PL('fleur_tournesol', [tube(bezier(O8, (8, 8, 8), (8, 21, 9), (8, 20.4, 7.6), 10), .42, 'feuille_c', 9)] + [fe((8, 3 + i * 2.5, 8), i * 2.4 + .5, 5.2 - i * .3, 1.9 - i * .12, 1.8, -.2) for i in range(6)] + B(bille((8, 20.4, 7.3), 1.6, 'feuille_c', .9)) + FL(*corolle(SO, SD, 15, [(1.6, .1), (3, .5), (4.5, .2)], .62, 'petale_j'), *corolle(SO, SD, 15, [(1.6, .25), (2.8, .75), (3.9, .8)], .55, 'petale_j', .2), lathe(SO, SD, [(0, -.4), (1.7, -.2), (2.2, .2), (2, .6), (1.1, .75), (0, .6)], 'coeur', 22), *corolle(SO, SD, 11, [(1, -.3), (2.4, -.3), (3, -.1)], .5, 'feuille_c', .1)))
random.seed(37)
LY = [(1.6, .3, 12.4, .5), (2.4, 2.4, 10.4, .7), (2.3, 4.5, 11.2, .6)]
def lys(c, d):
    u, e, v = repere(d); c = np.array(c, float); o = corolle(c, d, 3, [(.1, 0), (.75, 1), (1.6, 2.1), (2.8, 2.6), (3.3, 2.1)], .8, 'petale_b') + corolle(c, d, 3, [(.1, .02), (.7, 1), (1.5, 2.1), (2.6, 2.7), (3.1, 2.3)], .62, 'petale_b', 1.05)
    for i in range(5):
        a = i * 1.257; q = c + e * 2.9 + (u * math.cos(a) + v * math.sin(a)) * .8; o += [tube([tuple(c + e * .4), tuple(q)], .06, 'feuille_c', 5), lathe(tuple(q), (u * -math.sin(a) + v * math.cos(a)), [(0, -.42), (.16, -.2), (.16, .2), (0, .42)], 'orange', 6)]
    return o
PL('fleur_lys', sum([[tige(polaire(r * .3, a, 0), polaire(r, a, h), .2, .5, 'feuille_c')] + [fe(polaire(r * (.3 + .6 * t), a, h * t), a + i * 2.4, 2.6 * (1.2 - t * .6), .42, 1.6, .6, 'feuille', 5) for i, t in enumerate((.12, .25, .38, .5, .62, .74, .84))] for r, a, h, k in LY], []) + B(*sum([bouton(polaire(r, a, h), vers(a, k), 'petale_b', .6, 3.2) for r, a, h, k in LY], [])) + FL(*sum([lys(polaire(r, a, h), vers(a, k)) for r, a, h, k in LY], [])))
random.seed(38)
PE = [(1, .2, 5.4, 'violet'), (3.2, 1.3, 4.4, 'petale_j'), (3.4, 2.7, 4.8, 'violet'), (3.2, 4, 4.2, 'bleu_p'), (3.4, 5.3, 4.7, 'mauve')]
PL('fleur_pensee', [tige(polaire(r * .4, a, 0), polaire(r, a, h), .12, .7, 'feuille_c') for r, a, h, m in PE] + rosette((8, .1, 8), 16, 3.8, .85, 2.2, .5) + B(*sum([bouton(polaire(r, a, h), vers(a, .5), m, .5, 1.2) for r, a, h, m in PE], [])) + FL(*sum([corolle(polaire(r, a, h), vers(a, .7), 5, [(.1, .05), (.9, .28), (1.75, .2)], 1.0, m, .3, .22) + corolle(polaire(r, a, h + .09), vers(a, .7), 5, [(.05, .1), (.45, .24), (.85, .3)], .34, 'coeur', .3, .2) + [lathe(polaire(r, a, h + .15), vers(a, .7), [(0, 0), (.24, .1), (0, .34)], 'petale_j', 8)] for r, a, h, m in PE], [])))

# ------------------------------------------------------------------ pots à garnir
TR = lambda *p: group(list(p), 'terre')
asset('pot_fleur', T(tour((8, 0, 8), [(0, 0), (2.7, 0), (3.6, 4.8), (4.1, 4.9), (4.2, 6.4), (3.6, 6.4), (3.4, 5.2), (0, 5.2)], 'peint', 32)) + TR(tour((8, 5.5, 8), [(0, -.3), (3.4, 0), (0, .25)], 'terre', 20)), 256, VS, {'c': (8, 3.2, 8), 'span': 13})
asset('pot_jardin', T(tour((8, 0, 8), [(0, 0), (4.4, 0), (4.8, .8), (6.4, 7.6), (7.3, 8), (7.4, 9.8), (6.5, 10), (6.1, 8.4), (0, 8.2)], 'peint', 40)) + TR(tour((8, 8.8, 8), [(0, -.4), (6.2, 0), (0, .3)], 'terre', 28)), 256, VS, {'c': (8, 5, 8), 'span': 20})

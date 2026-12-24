"""Modèles des engins de chantier (pack Immersive Vehicles « lapapeterie_engins ») : forme, texture cuite, OBJ et icône.

Depuis vehicules/ : "C:/Program Files/Blender Foundation/Blender 5.3/blender.exe" -b --factory-startup -P tools/chantier/engins.py -- [noms...] [--vite]
Cotes en blocs, repère de MTS : x gauche, y haut, z avant. Les pivots sont ceux de chantier/Bras.java et chantier/Engins.java : changer les deux ensemble.
"""
import math, os, sys
import bpy, bmesh
import numpy as np

ARGS = sys.argv[sys.argv.index('--') + 1:] if '--' in sys.argv else []
VITE = '--vite' in ARGS
NOMS = [a for a in ARGS if not a.startswith('--')]
A = os.path.abspath('src/main/resources/assets/lapapeterie_engins') + '/'

# couleur, salissure de base (0 propre, 1 boueux)
MATS = {
    'jaune': ((.86, .47, .02), .10), 'noir': ((.035, .036, .04), .12), 'gris': ((.17, .175, .185), .22), 'acier': ((.34, .34, .35), .30),
    'chrome': ((.72, .74, .77), .0), 'usure': ((.42, .41, .40), .45), 'caoutchouc': ((.028, .028, .030), .28), 'siege': ((.05, .05, .055), .0),
    'grille': ((.02, .02, .022), .1), 'rouge': ((.62, .03, .02), .05), 'orange': ((.92, .33, .02), .0), 'blanc': ((.80, .80, .78), .05),
    'bleu': ((.03, .16, .42), .10), 'phare': ((.95, .94, .88), .0), 'jante': ((.62, .63, .65), .20),
    'm_terre': ((.235, .150, .090), None), 'm_sable': ((.72, .62, .42), None), 'm_gravier': ((.36, .35, .34), None), 'm_argile': ((.42, .45, .52), None),
}
MATIERES = ['m_terre', 'm_sable', 'm_gravier', 'm_argile']


# ------------------------------------------------------------------ formes : (sommets, faces, matière, chanfrein)
def boite(x0, y0, z0, x1, y1, z1, m, b=.015):
    x0, x1, y0, y1, z0, z1 = min(x0, x1), max(x0, x1), min(y0, y1), max(y0, y1), min(z0, z1), max(z0, z1)
    V = [(x, y, z) for x in (x0, x1) for y in (y0, y1) for z in (z0, z1)]
    return V, [(0, 1, 3, 2), (4, 6, 7, 5), (0, 4, 5, 1), (2, 3, 7, 6), (0, 2, 6, 4), (1, 5, 7, 3)], m, b


def profil(pts, x0, x1, m, b=.015):
    """Contour (y, z) extrudé en largeur."""
    n = len(pts)
    V = [(x0, y, z) for y, z in pts] + [(x1, y, z) for y, z in pts]
    return V, [tuple(range(n)), tuple(reversed(range(n, 2 * n)))] + [(i, (i + 1) % n, n + (i + 1) % n, n + i) for i in range(n)], m, b


def dalle(pts, y0, y1, m, b=.015):
    """Contour (x, z) extrudé en hauteur."""
    n = len(pts)
    V = [(x, y0, z) for x, z in pts] + [(x, y1, z) for x, z in pts]
    return V, [tuple(range(n)), tuple(reversed(range(n, 2 * n)))] + [(i, (i + 1) % n, n + (i + 1) % n, n + i) for i in range(n)], m, b


def repere(d):
    d = np.asarray(d, float)
    d = d / np.linalg.norm(d)
    a = np.array([0, 1., 0]) if abs(d[1]) < .9 else np.array([1., 0, 0])
    u = np.cross(a, d)
    u /= np.linalg.norm(u)
    return d, u, np.cross(d, u)


def tour(c, axe, prof, m, seg=24):
    """Révolution : prof = [(rayon, hauteur)]."""
    d, u, w = repere(axe)
    c = np.asarray(c, float)
    V, F, R = [], [], []
    for r, h in prof:
        if r < 1e-6:
            R.append([len(V)])
            V.append(tuple(c + d * h))
        else:
            R.append(list(range(len(V), len(V) + seg)))
            V += [tuple(c + d * h + r * (math.cos(2 * math.pi * k / seg) * u + math.sin(2 * math.pi * k / seg) * w)) for k in range(seg)]
    for a, b in zip(R, R[1:]):
        for k in range(seg):
            q = (k + 1) % seg
            if len(a) == 1:
                F.append((a[0], b[q], b[k]))
            elif len(b) == 1:
                F.append((a[k], a[q], b[0]))
            else:
                F.append((a[k], a[q], b[q], b[k]))
    return V, F, m, 0


def cyl(a, b, r, m, seg=20, c=.012):
    a, b = np.asarray(a, float), np.asarray(b, float)
    h = np.linalg.norm(b - a)
    c = min(c, r * .3, h * .3)
    return tour(a, b - a, [(0, 0), (r - c, 0), (r, c), (r, h - c), (r - c, h), (0, h)], m, seg)


def tube(P, r, m, seg=8):
    P = [np.asarray(p, float) for p in P]
    n = len(P)
    T = [(P[min(i + 1, n - 1)] - P[max(i - 1, 0)]) for i in range(n)]
    T = [t / np.linalg.norm(t) for t in T]
    u = repere(T[0])[1]
    V, F = [], []
    for i in range(n):
        u = u - T[i] * np.dot(u, T[i])
        u /= np.linalg.norm(u)
        w = np.cross(T[i], u)
        V += [tuple(P[i] + r * (math.cos(2 * math.pi * k / seg) * u + math.sin(2 * math.pi * k / seg) * w)) for k in range(seg)]
    for i in range(n - 1):
        for k in range(seg):
            a, b = i * seg + k, i * seg + (k + 1) % seg
            F.append((a, b, b + seg, a + seg))
    F += [tuple(reversed(range(seg))), tuple((n - 1) * seg + k for k in range(seg))]
    return V, F, m, 0


def tas(x0, x1, z0, z1, y0, y1, bosse, m, nx=8, nz=8, graine=1):
    """Chargement : fond plat en y0, surface bosselée autour de y1."""
    g = np.random.default_rng(graine)
    V, F = [], []
    for i in range(nx + 1):
        for k in range(nz + 1):
            u, w = i / nx, k / nz
            h = y1 + bosse * (math.sin(math.pi * u) * math.sin(math.pi * w)) ** .7 + (g.random() - .5) * abs(bosse) * .35 * (0 < i < nx and 0 < k < nz)
            V.append((x0 + (x1 - x0) * u, h, z0 + (z1 - z0) * w))
    for i in range(nx):
        for k in range(nz):
            a = i * (nz + 1) + k
            F.append((a, a + 1, a + nz + 2, a + nz + 1))
    bord = [i * (nz + 1) for i in range(nx + 1)] + [nx * (nz + 1) + k for k in range(1, nz + 1)] + [i * (nz + 1) + nz for i in range(nx - 1, -1, -1)] + [k for k in range(nz - 1, 0, -1)]
    n0 = len(V)
    V += [(V[i][0], y0, V[i][2]) for i in bord]
    n = len(bord)
    F += [(bord[i], bord[(i + 1) % n], n0 + (i + 1) % n, n0 + i) for i in range(n)]
    F.append(tuple(range(n0, n0 + n)))
    return V, F, m, 0


def sym(f):
    """La pièce et son reflet gauche-droite."""
    V, F, m, b = f
    return [f, ([(-x, y, z) for x, y, z in V], [tuple(reversed(q)) for q in F], m, b)]


# ------------------------------------------------------------------ pelleteuse
def verin(P, Q, r, lc, x):
    """Corps depuis P et tige depuis Q ; x : liste des positions en largeur."""
    P, Q = np.array(P, float), np.array(Q, float)
    u = (Q - P) / np.linalg.norm(Q - P)
    c, t = [], []
    for v in x:
        p, q = np.array([v, *P]), np.array([v, *Q])
        d = np.array([0, *u])
        c += [cyl(p + d * .05, p + d * lc, r, 'jaune'), cyl(p + d * (lc - .05), p + d * (lc + .02), r * 1.12, 'gris'), cyl(p - [r * 1.1, 0, 0], p + [r * 1.1, 0, 0], r * 1.05, 'gris')]
        t += [cyl(p + d * (lc * .25), q - d * .04, r * .55, 'chrome', 14), cyl(q - [r * 1.1, 0, 0], q + [r * 1.1, 0, 0], r * .95, 'gris')]
    return c, t


def pelleteuse():
    X, AY, AZ = -.25, 1.55, .75
    BZ, CZ = AZ + 4.3, AZ + 6.6
    o = {}
    # Châssis et longerons de chenille
    c = [boite(-.75, .50, -.75, .75, .80, .75, 'gris', .04), cyl((0, .78, 0), (0, 1.0, 0), .72, 'noir', 32)]
    for z in (-.95, .60):
        c += [boite(-1.0, .46, z, 1.0, .74, z + .35, 'gris', .03)]
    c += sym(profil([(.24, -1.35), (.56, -1.45), (.62, -1.1), (.62, 1.1), (.56, 1.45), (.24, 1.35)], .92, 1.26, 'gris', .03))
    for z in np.linspace(-1.02, 1.02, 6):
        c += sym(cyl((.86, .19, z), (1.34, .19, z), .13, 'noir', 16))
    for z in (-.55, .55):
        c += sym(cyl((.90, .72, z), (1.28, .72, z), .055, 'noir', 12))
    c += sym(boite(1.255, .36, -.9, 1.275, .52, .9, 'jaune', .005))
    o['chassis'] = c
    # Barbotin et roue folle : même diamètre, la chenille passe autour
    for nom, z in (('g_avant', 1.45), ('g_arriere', -1.45)):
        r = []
        for s in (1, -1):
            r += [cyl((s * 1.09 - .16, .42, z), (s * 1.09 + .16, .42, z), .34, 'gris', 28), cyl((s * 1.09 - .2, .42, z), (s * 1.09 + .2, .42, z), .13, 'jaune', 18)]
            for k in range(9):
                a = 2 * math.pi * k / 9
                r.append(cyl((s * 1.09 - .175, .42 + .235 * math.cos(a), z + .235 * math.sin(a)), (s * 1.09 + .175, .42 + .235 * math.cos(a), z + .235 * math.sin(a)), .035, 'noir', 8))
        o[nom] = r
    # Tourelle
    t = [dalle([(-1.2, -1.55), (-1.0, -1.85), (1.0, -1.85), (1.2, -1.55), (1.2, 1.0), (-1.2, 1.0)], 1.0, 1.14, 'gris', .02)]
    n = 10
    arr = [(1.22 * math.sin(math.radians(a)) * 1.0, -1.35 - .78 * math.cos(math.radians(a))) for a in np.linspace(-90, 90, n)]
    t += [dalle([(-1.22, -1.2)] + arr + [(1.22, -1.2)], 1.06, 1.98, 'noir', .05)]                      # contrepoids
    t += [boite(-1.18, 1.14, -1.2, 1.18, 1.92, -.42, 'jaune', .05), boite(-1.10, 1.92, -1.12, .15, 2.0, -.5, 'noir', .02)]   # capot moteur
    t += [boite(-1.195, 1.3, -1.08, -1.175, 1.78, -.56, 'grille', 0)] + [boite(-1.21, 1.32 + k * .075, -1.08, -1.18, 1.345 + k * .075, -.56, 'gris', 0) for k in range(7)]
    t += [boite(1.175, 1.3, -1.08, 1.195, 1.78, -.56, 'grille', 0)] + [boite(1.18, 1.32 + k * .075, -1.08, 1.21, 1.345 + k * .075, -.56, 'gris', 0) for k in range(7)]
    t += [tube([(-.75, 1.95, -.85), (-.75, 2.35, -.85), (-.75, 2.45, -.90), (-.75, 2.5, -1.0)], .055, 'noir', 12), cyl((-.35, 1.98, -.8), (-.35, 2.16, -.8), .10, 'noir')]
    t += [boite(-1.18, 1.14, -.40, -.62, 1.72, .92, 'jaune', .04), boite(-1.0, 1.72, -.3, -.75, 1.75, .8, 'noir', .01), cyl((-1.0, 1.72, .65), (-1.0, 1.79, .65), .06, 'noir', 14)]   # réservoir
    t += [tube([(-1.12, 1.72, .85), (-1.12, 2.05, .85), (-1.12, 2.05, -.3), (-1.12, 1.92, -.45)], .02, 'noir'), tube([(-1.12, 1.72, .3), (-1.12, 2.05, .3)], .02, 'noir')]
    # Chapes de la flèche et des vérins
    t += [profil([(1.1, .15), (1.1, 1.05), (1.45, 1.02), (1.76, .86), (1.76, .62), (1.45, .35)], X + s * .24 - .035, X + s * .24 + .035, 'jaune', .012) for s in (1, -1)]
    t += [cyl((X - .3, AY, AZ), (X + .3, AY, AZ), .075, 'acier'), boite(X - .36, 1.02, 1.0, X + .36, 1.24, 1.42, 'gris', .03), cyl((X - .4, 1.15, 1.35), (X + .4, 1.15, 1.35), .055, 'acier')]
    # Cabine : plancher, montants, toit, siège
    x0, x1, z0, z1, h0, h1 = .24, 1.18, -.38, .98, 1.14, 2.78
    t += [boite(x0, h0, z0, x1, 1.24, z1, 'noir', .02), boite(x0, h1 - .09, z0, x1, h1, z1 - .06, 'jaune', .035)]
    for x in (x0 + .03, x1 - .03):
        t += [profil([(1.2, z1 - .10), (1.2, z1 - .02), (1.9, z1), (h1 - .07, z1 - .16), (h1 - .07, z1 - .24), (1.9, z1 - .08)], x - .03, x + .03, 'jaune', .01),
              boite(x - .03, 1.2, z0 + .02, x + .03, h1 - .05, z0 + .10, 'jaune', .01), boite(x - .03, 1.2, .18, x + .03, h1 - .05, .25, 'jaune', .01), boite(x - .028, 1.2, z0 + .05, x + .028, 1.62, z1 - .06, 'jaune', .01)]
    t += [boite(x0 + .02, 1.2, z0 + .01, x1 - .02, 1.75, z0 + .06, 'jaune', .01), boite(x0 + .02, 1.2, z1 - .07, x1 - .02, 1.42, z1 - .02, 'jaune', .01)]
    t += [boite(.50, 1.24, -.18, .92, 1.44, .22, 'gris', .02), boite(.48, 1.44, -.18, .94, 1.55, .28, 'siege', .04), boite(.48, 1.5, -.27, .94, 2.12, -.15, 'siege', .04), boite(.56, 2.13, -.25, .86, 2.32, -.17, 'siege', .03)]
    for x in (.40, 1.02):
        t += [boite(x - .05, 1.5, -.1, x + .05, 1.62, .32, 'noir', .02), tube([(x, 1.62, .26), (x, 1.76, .28), (x, 1.82, .27)], .018, 'noir'), cyl((x, 1.8, .27), (x, 1.88, .265), .028, 'noir', 10)]
    t += [boite(x0 + .06, 1.62, .78, x0 + .20, 1.92, .84, 'noir', .02), boite(x0 + .075, 1.66, .775, x0 + .185, 1.88, .785, 'bleu', 0)]     # moniteur
    t += [tube([(x1 + .01, 1.5, .28), (x1 + .06, 1.55, .28), (x1 + .06, 2.2, .28), (x1 + .01, 2.25, .28)], .015, 'noir')]
    t += [boite(x1 - .02, 1.06, -.05, x1 + .10, 1.10, .5, 'noir', .01)]
    t += [boite(x0 + .1, h1 - .02, z1 - .2, x0 + .28, h1 + .10, z1 - .1, 'noir', .015), boite(x1 - .28, h1 - .02, z1 - .2, x1 - .1, h1 + .10, z1 - .1, 'noir', .015)]
    t += [tube([(x1 - .02, 2.3, z1 - .1), (x1 + .16, 2.3, z1 + .12)], .012, 'noir'), boite(x1 + .10, 2.1, z1 + .10, x1 + .26, 2.4, z1 + .13, 'noir', .01)]
    o['tourelle'] = t
    o['phares'] = [boite(x0 + .115, h1, z1 - .102, x0 + .265, h1 + .085, z1 - .09, 'phare', 0), boite(x1 - .265, h1, z1 - .102, x1 - .115, h1 + .085, z1 - .09, 'phare', 0)]
    o['gyrophare'] = [cyl((.7, h1, -.2), (.7, h1 + .04, -.2), .075, 'noir', 16), cyl((.7, h1 + .04, -.2), (.7, h1 + .17, -.2), .06, 'orange', 16, .03)]
    v = .004
    o['window_cabine'] = [boite(x0 + .025, 1.62, .25, x0 + .035, h1 - .08, z1 - .12, 'blanc', 0), boite(x1 - .035, 1.62, .25, x1 - .025, h1 - .08, z1 - .12, 'blanc', 0),
                          boite(x0 + .025, 1.62, z0 + .1, x0 + .035, h1 - .08, .18, 'blanc', 0), boite(x1 - .035, 1.62, z0 + .1, x1 - .025, h1 - .08, .18, 'blanc', 0),
                          profil([(1.42, z1 - .05), (1.42, z1 - .042), (1.9, z1 - .036), (h1 - .08, z1 - .196), (h1 - .08, z1 - .204), (1.9, z1 - .044)], x0 + .06, x1 - .06, 'blanc', 0),
                          boite(x0 + .06, 1.75, z0 + .03, x1 - .06, h1 - .08, z0 + .038, 'blanc', 0)]
    # Flèche en « banane », fourche au bout
    y = AY
    f = [profil([(y - .17, AZ - .1), (y - .20, AZ + .1), (y + .22, AZ + 1.4), (y + .36, AZ + 2.2), (y + .30, AZ + 2.8), (y - .02, BZ - .62), (y + .20, BZ - .55), (y + .72, AZ + 2.8), (y + .84, AZ + 2.0), (y + .74, AZ + 1.4), (y + .17, AZ - .08)], X - .17, X + .17, 'jaune', .02)]
    f += [profil([(y - .06, BZ - .8), (y + .28, BZ - .8), (y + .16, BZ + .08), (y + .06, BZ + .15), (y - .08, BZ + .13), (y - .14, BZ)], X + s * .185 - .025, X + s * .185 + .025, 'jaune', .01) for s in (1, -1)]
    f += [cyl((X - .23, y, BZ), (X + .23, y, BZ), .065, 'acier'), cyl((X - .36, y + .5, AZ + 1.9), (X + .36, y + .5, AZ + 1.9), .06, 'acier'), cyl((X - .19, y, AZ), (X + .19, y, AZ), .16, 'jaune')]
    f += [profil([(y + .78, AZ + 1.75), (y + 1.02, AZ + 1.92), (y + 1.02, AZ + 2.08), (y + .74, AZ + 2.3)], X + s * .1 - .02, X + s * .1 + .02, 'jaune', .008) for s in (1, -1)]
    f += [tube([(X + s * .19, y + .1, AZ + .2), (X + s * .2, y + .62, AZ + 1.4), (X + s * .2, y + .66, AZ + 2.1), (X + s * .2, y + .45, AZ + 3.0), (X + s * .2, y + .15, BZ - .7)], .02, 'noir') for s in (1, -1)]
    f += [boite(X - .171, y + .44, AZ + 1.35, X + .171, y + .60, AZ + 2.6, 'noir', .002)]
    o['fleche'] = f
    # Bras
    b = [profil([(y + .47, BZ - .5), (y + .24, BZ - .56), (y - .13, BZ - .1), (y - .17, BZ + .08), (y - .10, CZ - .1), (y - .08, CZ + .05), (y + .08, CZ + .08), (y + .12, CZ - .1), (y + .30, BZ + .5), (y + .42, BZ + .1)], X - .13, X + .13, 'jaune', .018),
         cyl((X - .15, y + .35, BZ - .45), (X + .15, y + .35, BZ - .45), .06, 'acier'), cyl((X - .15, y, BZ), (X + .15, y, BZ), .13, 'jaune')]
    b += [profil([(y + .24, BZ + .1), (y + .40, BZ + .18), (y + .40, BZ + .32), (y + .24, BZ + .5)], X + s * .08 - .018, X + s * .08 + .018, 'jaune', .006) for s in (1, -1)]
    b += [tube([(X + .15, y + .3, BZ - .2), (X + .15, y + .2, BZ + .6), (X + .15, y + .08, CZ - .5)], .016, 'noir')]
    o['bras'] = b
    # Godet : tôle roulée, joues, dents ; ouvert vers le bas au repos
    ext = [(-.08, -.03), (.15, -.10), (.42, .02), (.56, .28), (.55, .55), (.42, .82), (.20, 1.02), (.02, 1.10)]
    epa = .045
    P = np.array(ext)
    N = []
    for i in range(len(P)):
        d = P[min(i + 1, len(P) - 1)] - P[max(i - 1, 0)]
        d = d / np.linalg.norm(d)
        N.append((-d[1], d[0]))
    inn = P + np.array(N) * epa
    if np.linalg.norm(inn.mean(0) - P[[0, -1]].mean(0)) > np.linalg.norm(P.mean(0) - P[[0, -1]].mean(0)):
        inn = P - np.array(N) * epa
    ab = lambda q: [(y + a, CZ + c) for a, c in q]
    L = .55
    g = [profil(ab(list(P) + list(inn[::-1])), X - L, X + L, 'usure', .006)]
    g += [profil(ab(ext), X + s * L - .02, X + s * L + .02, 'usure', .006) for s in (1, -1)]
    g += [profil(ab([(.02, 1.02), (-.005, 1.13), (-.03, 1.11), (-.03, .98)]), X - L - .02, X + L + .02, 'acier', .006)]
    g += [profil(ab([(.03, 1.04), (.0, 1.24), (-.02, 1.24), (-.05, 1.04)]), X + k - .045, X + k + .045, 'acier', .012) for k in (-.48, -.24, 0, .24, .48)]
    g += [profil(ab([(-.10, -.08), (-.10, .08), (.16, .16), (.40, .10), (.38, -.10), (.16, -.16)]), X + s * .17 - .03, X + s * .17 + .03, 'jaune', .01) for s in (1, -1)]
    g += [cyl((X - .21, y, CZ), (X + .21, y, CZ), .05, 'acier'), cyl((X - .21, y + .3, CZ - .05), (X + .21, y + .3, CZ - .05), .045, 'acier')]
    g += [profil(ab([(.30, -.03), (.60, .26), (.59, .57), (.45, .85), (.43, .82), (.555, .55), (.565, .28), (.29, 0)]), X + k - .025, X + k + .025, 'acier', .005) for k in (-.33, .33)]
    o['godet'] = g
    # Terre du godet : va du fond vers l'ouverture, un peu bombée
    for i, m in enumerate(MATIERES):
        V, F, m, _ = tas(X - L + .03, X + L - .03, CZ + .04, CZ + 1.02, y + .50, y - .06, -.16, m, 8, 8, 5)
        # suit le galbe du fond
        W = []
        for a, h, z in V:
            haut = np.interp(z - CZ, [.04, .28, .55, .82, 1.02], [.44, .53, .52, .40, .17]) + y
            W.append((a, min(h, haut) if h > y + .4 else min(h, haut - .02), z))
        o['terre_%d' % i] = [(W, F, m, 0)]
    for i, (P0, Q0, r, lc, xs) in enumerate((((AY - .4, AZ + .6), (AY + .5, AZ + 1.9), .075, 1.12, [X - .29, X + .29]), ((AY + .95, AZ + 2), (AY + .35, BZ - .45), .085, 1.75, [X]), ((AY + .32, BZ + .25), (AY + .3, CZ - .05), .07, 1.45, [X]))):
        o['v%d_corps' % (i + 1)], o['v%d_tige' % (i + 1)] = verin(P0, Q0, r, lc, xs)
    return o


# ------------------------------------------------------------------ semi-remorque benne
def semi_benne():
    o = {}
    AR, AV, F0, H, LX = -2.1, 5.8, 1.25, 2.75, 1.13
    c = []
    for s in (1, -1):
        x = s * .43
        c += [profil([(.80, -2.35), (1.0, -2.35), (1.0, 6.15), (.86, 6.15), (.86, 4.3), (.72, 3.7), (.72, -1.9)], x - .015, x + .015, 'gris', .004)]
        c += [boite(x - .08, .98, -2.35, x + .08, 1.01, 6.15, 'gris', .005), boite(x - .08, .72, -1.9, x + .08, .75, 3.7, 'gris', .005), boite(x - .08, .84, 4.3, x + .08, .87, 6.15, 'gris', .005)]
    for z in (-2.3, -.65, .65, 1.9, 3.0, 4.2, 6.1):
        c += [boite(-.43, .80, z - .05, .43, .96, z + .05, 'gris', .01)]
    c += [boite(-.55, .80, 4.45, .55, .85, 5.75, 'acier', .01), cyl((0, .60, 5.0), (0, .82, 5.0), .05, 'acier', 14)]
    for z in (-1.25, 0, 1.25):
        c += [cyl((-1.0, .5, z), (1.0, .5, z), .07, 'noir', 14)]
        for s in (1, -1):
            c += [boite(s * .43 - .06, .5, z - .30, s * .43 + .06, .66, z + .30, 'noir', .02), cyl((s * .43, .60, z + .30), (s * .43, .80, z + .30), .09, 'caoutchouc', 14)]
    # garde-boue : un arc par roue
    for z in (-1.25, 0, 1.25):
        arc = [(.5 + r * math.sin(math.radians(a)), z + r * math.cos(math.radians(a))) for r, A0 in ((.60, range(20, 161, 20)), (.575, range(160, 19, -20))) for a in A0]
        c += sym(profil(arc, .62, 1.16, 'noir', 0))
    c += [boite(-1.1, .55, -2.42, 1.1, .68, -2.34, 'blanc', .01)] + [boite(-1.1 + k * .44, .551, -2.425, -.88 + k * .44, .679, -2.339, 'rouge', 0) for k in range(5)]
    c += sym(boite(.62, .74, -2.42, 1.1, .90, -2.36, 'noir', .01)) + sym(boite(.45, .66, -2.40, .52, 1.0, -2.3, 'gris', .01))
    c += sym(cyl((.36, CHY, -2.0), (.56, CHY, -2.0), .07, 'acier', 16))
    c += sym(boite(.72, .42, 2.1, .95, .80, 3.1, 'noir', .03)) + sym(boite(.955, .47, 2.15, .965, .75, 3.05, 'gris', .005))
    c += [boite(-.22, .72, 5.88, .22, .95, 6.12, 'gris', .02)]
    o['chassis'] = c
    o['feux_stop'] = sym(boite(.88, .76, -2.432, 1.08, .88, -2.42, 'rouge', 0))
    o['clignotant_g'] = [boite(.76, .76, -2.432, .87, .88, -2.42, 'orange', 0)]
    o['clignotant_d'] = [boite(-.87, .76, -2.432, -.76, .88, -2.42, 'orange', 0)]
    o['feux_recul'] = sym(boite(.64, .76, -2.432, .75, .88, -2.42, 'phare', 0))
    o['bequilles'] = [q for s in (1, -1) for q in (boite(s * .62 - .05, .30, 3.85, s * .62 + .05, .98, 3.97, 'gris', .01), boite(s * .62 - .038, .06, 3.865, s * .62 + .038, .45, 3.955, 'chrome', .005), boite(s * .62 - .13, .0, 3.78, s * .62 + .13, .05, 4.04, 'gris', .01))] + [cyl((-.6, .7, 3.91), (.6, .7, 3.91), .025, 'gris', 8)]
    # Benne
    b = [boite(-LX, F0 - .07, AR, LX, F0, AV, 'acier', .01)]
    b += sym(boite(LX, F0 - .07, AR, LX + .05, H, AV + .05, 'bleu', .01)) + [boite(-LX, F0, AV, LX, H + .12, AV + .05, 'bleu', .01)]
    b += sym(boite(LX - .02, H - .02, AR, LX + .10, H + .08, AV + .06, 'bleu', .02))
    for z in np.linspace(AR + .12, AV - .1, 9):
        b += sym(profil([(F0 - .16, z - .05), (H, z - .05), (H, z + .05), (F0 - .16, z + .05)], LX + .05, LX + .115, 'bleu', .012))
        b += [boite(-LX - .03, F0 - .16, z - .04, LX + .03, F0 - .07, z + .04, 'bleu', .008)]
    for x in (-.7, 0, .7):
        b += [boite(x - .05, F0, AV + .05, x + .05, H + .1, AV + .1, 'bleu', .01)]
    b += sym(boite(.35, F0 - .19, AR, .51, F0 - .07, AV, 'bleu', .01))
    b += sym(profil([(CHY - .09, -2.09), (CHY - .09, -1.91), (F0 - .1, -1.75), (F0 - .1, -2.1)], .40, .46, 'gris', .01))
    b += sym(cyl((LX - .02, H, AR - .02), (LX + .12, H, AR - .02), .045, 'acier', 12))
    b += [boite(-.30, 2.35, AV + .05, .30, 2.68, AV + .10, 'gris', .02)]
    o['benne'] = b
    h = [boite(-LX, F0 - .05, AR - .06, LX, H - .02, AR - .01, 'bleu', .01)]
    h += [boite(x - .05, F0 - .05, AR - .12, x + .05, H - .02, AR - .06, 'bleu', .01) for x in (-1.02, -.34, .34, 1.02)] + [boite(-LX, y, AR - .115, LX, y + .09, AR - .06, 'bleu', .01) for y in (F0 - .04, 1.95, H - .12)]
    o['hayon'] = h
    for i, m in enumerate(MATIERES):
        o['terre_%d' % i] = [tas(-LX, LX, AR, AV, F0 + .004, 2.55, .42, m, 8, 22, 9)]
    # Vérin frontal à cinq étages
    P, r = np.array([0, .85, 6.0]), .13
    o['v1_corps'] = [cyl(P + [0, .06, 0], P + [0, 1.5, 0], r, 'gris', 20), cyl(P - [.2, 0, 0], P + [.2, 0, 0], .06, 'acier', 14)]
    for k in range(1, 5):
        rr = r - .022 * k
        o['v1_tige%d' % k] = [cyl(P + [0, .08, 0], P + [0, 1.5 + .045 * k, 0], rr, 'chrome', 18)]
    o['v1_tige4'] += [cyl((-.2, 2.6, 6.0), (.2, 2.6, 6.0), .055, 'acier', 14)]
    return o


CHY = 1.08


def semi_citerne():
    """Même train roulant que la benne ; la cuve est fixe. Raccords : mêmes cotes que Citerne.raccord."""
    b = semi_benne()
    o = {k: b[k] for k in ('chassis', 'feux_stop', 'clignotant_g', 'clignotant_d', 'feux_recul', 'bequilles')}
    o['chassis'] = [q for q in o['chassis'] if not (q[2] == 'noir' and max(abs(v[0]) for v in q[0]) < .96 and min(v[2] for v in q[0]) > 2)]   # sans les coffres
    CY, RX, RY, Z0, Z1, n = 1.98, 1.14, .84, -2.15, 5.95, 40
    an = lambda z, k: [(k * RX * math.cos(2 * math.pi * i / n), CY + k * RY * math.sin(2 * math.pi * i / n), z) for i in range(n)]
    V = [(0, CY, Z0 - .16)]
    for z, k in ((Z0 - .14, .45), (Z0 - .08, .8), (Z0, 1), (Z1, 1), (Z1 + .08, .8), (Z1 + .14, .45)):
        V += an(z, k)
    V.append((0, CY, Z1 + .16))
    F = [(0, 1 + i, 1 + (i + 1) % n) for i in range(n)] + [(1 + r * n + i, 1 + r * n + n + i, 1 + r * n + n + (i + 1) % n, 1 + r * n + (i + 1) % n) for r in range(5) for i in range(n)]
    F += [(len(V) - 1, 1 + 5 * n + (i + 1) % n, 1 + 5 * n + i) for i in range(n)]
    c = [(V, F, 'blanc', 0)]
    for z in np.linspace(Z0 + .05, Z1 - .05, 7):   # cerclages
        W = an(z - .035, 1.012) + an(z + .035, 1.012) + an(z - .035, .99) + an(z + .035, .99)
        c.append((W, [(i, (i + 1) % n, n + (i + 1) % n, n + i) for i in range(n)] + [(i, 2 * n + i, 2 * n + (i + 1) % n, (i + 1) % n) for i in range(n)] + [(n + i, n + (i + 1) % n, 3 * n + (i + 1) % n, 3 * n + i) for i in range(n)], 'gris', 0))
    for s in (1, -1):   # bande rouge sur les flancs
        a = [math.radians(d) for d in np.linspace(-13, 13, 6)]
        W = [(s * RX * 1.006 * math.cos(t), CY + RY * 1.006 * math.sin(t), z) for t in a for z in (Z0 + .1, Z1 - .1)]
        c.append((W, [(2 * i, 2 * i + 1, 2 * i + 3, 2 * i + 2) for i in range(5)], 'rouge', 0))
        c.append(profil([(1.01, -1.8), (1.01, 5.7), (1.36, 5.7), (1.36, -1.8)], s * .40, s * .52, 'gris', .02))
    c += [boite(-.30, CY + RY - .03, Z0 + .3, .30, CY + RY + .03, Z1 - .3, 'gris', .01)] + [cyl((0, CY + RY, z), (0, CY + RY + .13, z), .24, 'acier', 24) for z in (-.8, 1.9, 4.6)]
    c += sym(tube([(.34, CY + RY - .02, Z0 + .35), (.34, CY + RY + .32, Z0 + .35), (.34, CY + RY + .32, Z1 - .35), (.34, CY + RY - .02, Z1 - .35)], .018, 'gris'))
    c += sym(tube([(.20, .75, Z0 - .22), (.20, 2.3, Z0 - .22), (.20, 2.86, Z0 + .05)], .02, 'gris')) + [cyl((-.2, y, Z0 - .22), (.2, y, Z0 - .22), .015, 'gris', 8) for y in np.linspace(.85, 2.25, 6)]
    c += sym(boite(.55, .62, 2.2, 1.06, 1.22, 3.0, 'rouge', .03)) + sym(cyl((1.05, .95, 2.6), (1.17, .95, 2.6), .095, 'acier', 20)) + sym(cyl((1.05, .95, 2.6), (1.12, .95, 2.6), .13, 'noir', 6))
    c += [boite(-.09, 1.22, Z1 + .17, .09, 2.72, Z1 + .20, 'noir', .01)]
    o['cuve'] = c
    o['niveau'] = [boite(-.055, 1.27, Z1 + .20, .055, 2.67, Z1 + .215, 'bleu', 0)]
    return o


def roue_benne():
    """Roues jumelées, axe en x, centre à l'origine."""
    g = []
    R, l = .5, .135
    for x in (-.15, .15):
        pr = [(.27, -l * .75), (.36, -l), (.46, -l * .98), (R - .012, -l * .80), (R, -l * .55), (R, l * .55), (R - .012, l * .80), (.46, l * .98), (.36, l), (.27, l * .75)]
        g.append(tour((x, 0, 0), (1, 0, 0), pr + [pr[0]], 'caoutchouc', 36))
        for k in range(36):
            a = 2 * math.pi * k / 36
            y, z = math.cos(a), math.sin(a)
            for s in (1, -1):
                q = [(x + s * .02, R - .01), (x + s * .115, R - .01), (x + s * .115, R + .012), (x + s * .02, R + .012)]
                ty, tz = -z * .028, y * .028
                V = [(px, rr * y + e * ty, rr * z + e * tz) for e in (-1, 1) for px, rr in q]
                g.append((V, [(0, 1, 2, 3), (7, 6, 5, 4), (0, 4, 5, 1), (1, 5, 6, 2), (2, 6, 7, 3), (3, 7, 4, 0)], 'caoutchouc', 0))
        g.append(tour((x, 0, 0), (1, 0, 0), [(.28, -l * .7), (.28, l * .7), (.25, l * .7), (.235, .02), (.12, .0), (.12, -.01), (.235, -.02), (.25, -l * .7), (.28, -l * .7)], 'jante', 28))
    g.append(cyl((-.02, 0, 0), (.27, 0, 0), .10, 'gris', 20, .02))
    for k in range(10):
        a = 2 * math.pi * k / 10
        g.append(cyl((.14, .165 * math.cos(a), .165 * math.sin(a)), (.19, .165 * math.cos(a), .165 * math.sin(a)), .017, 'acier', 6))
    return {'roue': g}


def chenille():
    """Un maillon : dessus vers +y, face interne en y = 0."""
    return {'maillon': [boite(-.27, 0, -.082, .27, .035, .082, 'noir', .006), boite(-.27, .03, -.02, .27, .075, .012, 'usure', .006), boite(-.10, -.035, -.07, -.05, .004, .07, 'gris', .005), boite(.05, -.035, -.07, .10, .004, .07, 'gris', .005)]}


def moteur():
    g = [boite(-.28, .1, -.45, .28, .55, .45, 'gris', .03), boite(-.2, .55, -.42, .2, .72, .42, 'noir', .03), cyl((0, .33, .45), (0, .33, .52), .2, 'noir'), cyl((.28, .5, -.1), (.42, .5, -.1), .12, 'acier'), tube([(.35, .5, -.1), (.35, .8, -.1), (.35, .85, -.4)], .05, 'acier', 10), boite(-.24, 0, -.4, .24, .12, .4, 'noir', .02)]
    g += [cyl((-.30, .4, z), (-.24, .4, z), .05, 'jaune', 12) for z in (-.3, -.1, .1, .3)]
    return {'moteur': g}


# nom : (dossier, fonction, taille de texture, vue de l'icône)
MODELES = {
    'pelleteuse': ('vehicles/engins', pelleteuse, 2048), 'semi_benne': ('vehicles/engins', semi_benne, 2048),
    'semi_citerne': ('vehicles/engins', semi_citerne, 2048),
    'roue_benne': ('parts/ground', roue_benne, 512), 'chenille_pelleteuse': ('parts/ground', chenille, 256), 'moteur_engin': ('parts/engines', moteur, 512),
}


# ------------------------------------------------------------------ Blender
def bl(p):
    return p[0], -p[2], p[1]


def matiere(nom, image):
    m = bpy.data.materials.new(nom)
    m.use_nodes = True
    t = m.node_tree
    t.nodes.clear()
    N = lambda k, **kw: (lambda n: [setattr(n, a, v) for a, v in kw.items()] and n or n)(t.nodes.new(k))
    L = t.links.new
    c, sale = MATS[nom]
    co = N('ShaderNodeTexCoord')

    def bruit(e, d=6, r=.6):
        n = N('ShaderNodeTexNoise')
        n.inputs['Scale'].default_value, n.inputs['Detail'].default_value, n.inputs['Roughness'].default_value = e, d, r
        L(co.outputs['Object'], n.inputs['Vector'])
        return n.outputs[0]

    def plage(s, a, b, x, y):
        r = N('ShaderNodeMapRange')
        for k, v in zip(('From Min', 'From Max', 'To Min', 'To Max'), (a, b, x, y)):
            r.inputs[k].default_value = v
        L(s, r.inputs[0])
        return r.outputs[0]

    def mel(f, a, b):
        x = N('ShaderNodeMix', data_type='RGBA')
        for s, v in ((x.inputs['Factor'], f), (x.inputs['A'], a), (x.inputs['B'], b)):
            if isinstance(v, bpy.types.NodeSocket):
                L(v, s)
            else:
                s.default_value = v if not isinstance(v, tuple) else (*v, 1)
        return x.outputs['Result']

    def op(o, a, b):
        x = N('ShaderNodeMath', operation=o)
        for s, v in zip(x.inputs, (a, b)):
            if isinstance(v, bpy.types.NodeSocket):
                L(v, s)
            else:
                s.default_value = v
        return x.outputs[0]
    if sale is None:   # matières en vrac : grumeaux
        e = {'m_gravier': 24, 'm_sable': 60, 'm_argile': 14}.get(nom, 20)
        v = N('ShaderNodeTexVoronoi')
        v.inputs['Scale'].default_value = e
        L(co.outputs['Object'], v.inputs['Vector'])
        k = .55 if nom != 'm_sable' else .85
        col = mel(plage(bruit(e * .7), .3, .7, 0, 1), tuple(x * k for x in c), tuple(min(1, x * 1.25) for x in c))
        col = mel(plage(v.outputs['Distance'], .0, .75, 0, .55 if nom != 'm_sable' else .15), col, tuple(x * .35 for x in c))
    else:
        col = mel(plage(bruit(5), .3, .7, 0, 1), tuple(x * .90 for x in c), tuple(min(1, x * 1.08) for x in c))
        # poussière sur le dessus, boue vers le bas, éraflures
        g = N('ShaderNodeNewGeometry')
        sep, nz = N('ShaderNodeSeparateXYZ'), N('ShaderNodeSeparateXYZ')
        L(g.outputs['Position'], sep.inputs[0])
        L(g.outputs['Normal'], nz.inputs[0])
        bas = plage(sep.outputs['Z'], .1, 1.3, .75, 0)
        pous = plage(nz.outputs['Z'], .3, 1, 0, .22)
        f = op('MULTIPLY', op('ADD', op('ADD', bas, pous), sale * .6), plage(bruit(7, 10, .7), .42, .68, 0, 1))
        if nom not in ('chrome', 'phare', 'siege', 'orange'):
            col = mel(op('MINIMUM', f, .85), col, (.27, .185, .115))
        if nom in ('jaune', 'bleu', 'gris'):
            col = mel(plage(bruit(16, 12, .8), .66, .74, 0, .55), col, (.16, .13, .115))
    ao = N('ShaderNodeAmbientOcclusion', only_local=True, samples=16)
    ao.inputs['Distance'].default_value = .45
    col = mel(plage(ao.outputs['AO'], 0, 1, .72, 0), col, (.0, .0, .0))
    em = N('ShaderNodeEmission')
    L(col, em.inputs[0])
    out = N('ShaderNodeOutputMaterial')
    L(em.outputs[0], out.inputs[0])
    img = N('ShaderNodeTexImage', image=image)
    img.select = True
    t.nodes.active = img
    return m


def fabrique(nom, parts, image, mats):
    bm = bmesh.new()
    me = bpy.data.meshes.new(nom)
    o = bpy.data.objects.new(nom, me)
    for V, F, m, b in parts:
        if m not in mats:
            mats[m] = matiere(m, image)
        if mats[m].name not in me.materials:
            me.materials.append(mats[m])
        i = me.materials.find(mats[m].name)
        t = bmesh.new()
        vs = [t.verts.new(bl(v)) for v in V]
        for q in F:
            f = t.faces.new([vs[k] for k in dict.fromkeys(q)])
            f.material_index = i
        bmesh.ops.recalc_face_normals(t, faces=t.faces)
        if b:
            ar = [e for e in t.edges if len(e.link_faces) == 2 and e.calc_face_angle(0) > math.radians(28)]
            bmesh.ops.bevel(t, geom=ar, offset=b, segments=1, affect='EDGES', clamp_overlap=True, material=-1)
        for f in t.faces:
            f.smooth = True
        tmp = bpy.data.meshes.new('t')
        t.to_mesh(tmp)
        t.free()
        bm.from_mesh(tmp)
        bpy.data.meshes.remove(tmp)
    bmesh.ops.triangulate(bm, faces=[f for f in bm.faces if len(f.verts) > 4])
    bm.to_mesh(me)
    bm.free()
    bpy.context.collection.objects.link(o)
    return o


def sauve_obj(objs, path):
    os.makedirs(os.path.dirname(path), exist_ok=True)
    out, n, t = [], 1, 0
    for o in objs:
        me = o.data
        uv, norm = me.uv_layers.active.data, me.corner_normals
        out.append('o ' + o.name)
        L = me.loops
        # un sommet par coin : simple, et MTS déplie tout de toute façon
        for l in L:
            c = me.vertices[l.vertex_index].co
            out.append('v %.5f %.5f %.5f' % (c.x, c.z, -c.y))
        for l in L:
            out.append('vt %.5f %.5f' % tuple(uv[l.index].uv))
        for l in L:
            v = norm[l.index].vector
            out.append('vn %.4f %.4f %.4f' % (v.x, v.z, -v.y))
        for p in me.polygons:
            out.append('f ' + ' '.join('%d/%d/%d' % (n + i, n + i, n + i) for i in p.loop_indices))
            t += len(p.loop_indices) - 2
        n += len(L)
    with open(path, 'w') as f:
        f.write('\n'.join(out) + '\n')
    return t


def cuire(nom):
    dossier, fn, res = MODELES[nom]
    bpy.ops.wm.read_factory_settings(use_empty=True)
    s = bpy.context.scene
    s.render.engine = 'CYCLES'
    s.cycles.samples = 4 if VITE else 24
    s.view_settings.view_transform = 'Standard'
    try:
        p = bpy.context.preferences.addons['cycles'].preferences
        p.compute_device_type = 'OPTIX'
        p.get_devices()
        for d in p.devices:
            d.use = d.type == 'OPTIX'
        s.cycles.device = 'GPU'
    except Exception as e:
        print('CPU', e)
    if VITE:
        res //= 2
    image = bpy.data.images.new(nom, res, res)
    mats = {}
    objs = [fabrique(k, v, image, mats) for k, v in fn().items()]
    for o in objs:
        o.select_set(True)
        bpy.context.view_layer.objects.active = o
    bpy.ops.object.shade_smooth_by_angle(angle=math.radians(35))
    bpy.ops.object.mode_set(mode='EDIT')
    bpy.ops.mesh.select_all(action='SELECT')
    bpy.ops.uv.smart_project(angle_limit=math.radians(60), island_margin=2.5 / res, area_weight=.3)
    bpy.ops.object.mode_set(mode='OBJECT')
    for i, o in enumerate(objs):
        bpy.ops.object.select_all(action='DESELECT')
        o.select_set(True)
        bpy.context.view_layer.objects.active = o
        bpy.ops.object.bake(type='EMIT', margin=4, use_clear=i == 0)
    image.filepath_raw = A + 'textures/%s/%s.png' % (dossier, nom)
    os.makedirs(os.path.dirname(image.filepath_raw), exist_ok=True)
    image.file_format = 'PNG'
    image.save()
    n = sauve_obj(objs, A + 'objmodels/%s/%s.obj' % (dossier, nom))
    icone(s, nom, dossier, objs)
    print('==', nom, len(objs), 'objets', n, 'triangles', os.path.getsize(A + 'objmodels/%s/%s.obj' % (dossier, nom)) // 1024, 'Ko')


def icone(s, nom, dossier, objs):
    """Vue de trois quarts avec la texture cuite, bras plié. Sert aussi d'aperçu."""
    from mathutils import Matrix, Vector
    m = bpy.data.materials.new('vue')
    m.use_nodes = True
    t = m.node_tree
    im = t.nodes.new('ShaderNodeTexImage')
    im.image = bpy.data.images.load(A + 'textures/%s/%s.png' % (dossier, nom))
    t.links.new(im.outputs[0], t.nodes['Principled BSDF'].inputs['Base Color'])
    t.nodes['Principled BSDF'].inputs['Roughness'].default_value = .5
    for o in objs:
        for i in range(len(o.data.materials)):
            o.data.materials[i] = m
        if o.name.startswith('window') or o.name.startswith('terre_') and o.name != 'terre_0':
            o.hide_render = True
    if nom == 'pelleteuse':
        AY, AZ, B, C = 1.55, .75, 5.05, 7.35
        rot = lambda y, z, d: Matrix.Translation(bl((0, y, z))) @ Matrix.Rotation(math.radians(d), 4, 'X') @ Matrix.Translation(Vector(bl((0, y, z))) * -1)
        f, b, g = rot(AY, AZ, -38), rot(AY, B, 105), rot(AY, C, 60)
        for o in objs:
            if o.name in ('fleche', 'v2_corps', 'v2_tige'):
                o.matrix_world = f
            elif o.name in ('bras', 'v3_corps', 'v3_tige'):
                o.matrix_world = f @ b
            elif o.name in ('godet', 'terre_0'):
                o.matrix_world = f @ b @ g
            elif o.name.startswith('v1_'):
                o.hide_render = True
    bpy.context.view_layer.update()
    P = np.array([o.matrix_world @ v.co for o in objs if not o.hide_render for v in o.data.vertices])
    lo, hi = P.min(0), P.max(0)
    c = (lo + hi) / 2
    d = np.array([.75, -.75, .5]) if nom != 'roue_benne' else np.array([.9, -.35, .25])
    d /= np.linalg.norm(d)
    cam = bpy.data.objects.new('cam', bpy.data.cameras.new('cam'))
    cam.data.type = 'ORTHO'
    q = Vector(-d).to_track_quat('-Z', 'Y')
    loc = np.array([q.inverted() @ Vector(p - c) for p in P])
    cam.data.ortho_scale = 1.05 * max(np.ptp(loc[:, 0]), np.ptp(loc[:, 1]))
    dec = q @ Vector(((loc[:, 0].max() + loc[:, 0].min()) / 2, (loc[:, 1].max() + loc[:, 1].min()) / 2, 0))
    cam.location = Vector(c + d * 30) + dec
    cam.rotation_euler = q.to_euler()
    bpy.context.collection.objects.link(cam)
    s.camera = cam
    w = bpy.data.worlds.new('w')
    s.world = w
    w.use_nodes = True
    w.node_tree.nodes['Background'].inputs[0].default_value = (.75, .8, .9, 1)
    w.node_tree.nodes['Background'].inputs[1].default_value = .8
    sun = bpy.data.objects.new('s', bpy.data.lights.new('s', 'SUN'))
    sun.data.energy = 3.2
    sun.rotation_euler = (math.radians(45), math.radians(15), math.radians(20))
    bpy.context.collection.objects.link(sun)
    s.render.film_transparent = True
    s.render.image_settings.file_format = 'PNG'
    s.render.image_settings.color_mode = 'RGBA'
    s.cycles.samples = 48
    for r, chemin in ((128, A + 'textures/item/%s/%s.png' % (dossier, nom)), (1200, os.path.abspath('build/apercus/%s.png' % nom))):
        s.render.resolution_x = s.render.resolution_y = r
        s.render.filepath = chemin
        bpy.ops.render.render(write_still=True)


if __name__ == '__main__':
    for n in NOMS or MODELES:
        cuire(n)

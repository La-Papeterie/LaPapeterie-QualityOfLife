"""Clio 2, 3, 4 et 5 : modèles, textures cuites par couleur, icônes, définitions MTS et place de l'écran et des rétroviseurs.

Depuis vehicules/ : "C:/Program Files/Blender Foundation/Blender 5.3/blender.exe" -b --factory-startup -P tools/routiers/voitures.py -- [noms...] [--vite]
"""
import json, math, os, sys
sys.path[:0] = [os.path.dirname(os.path.abspath(__file__)), os.path.join(os.path.dirname(os.path.abspath(__file__)), '..', 'chantier')]
import numpy as np
from coque import *
from atelier import *

S = 1.2    # comme dans les autres packs : les joueurs de Minecraft sont larges : toutes les voitures des packs sont un peu agrandies

ROUES_Y = .302


def ailes(c):
    """Ailes gonflées autour des roues, arêtes et creux des flancs propres au modèle."""
    def f(z, y):
        d = 0
        for q, h in ((0, c.get('aile_ar', c.get('aile', .018))), (c['wb'], c.get('aile', .018))):
            r = math.hypot(z - q, (y - ROUES_Y) * .95) - c['arche']
            d = max(d, h * math.exp(-(r / .085) ** 2))
        return d + (c['galbe_portes'](z, y) if 'galbe_portes' in c else 0)
    return f


# ------------------------------------------------------------------ pièces posées sur la tôle
def sur(K, vue, u, v, e=0.):
    """Point de la coque et sa normale vers l'extérieur ; vue : 'c' de côté (z, y), 'f' / 'd' de face ou de dos (x, y), 'sf' / 'sd' déroulé. u négatif : côté droit."""
    s = -1 if u < 0 and vue != 'c' else 1
    a, t = K.cote(u, v) if vue == 'c' else K.deroule(abs(u), v, vue == 'sd') if vue[0] == 's' else K.face(abs(u), v, vue == 'd')
    a, t = min(max(a, .0008), .9992), min(max(t, .002), .998)
    n = np.cross(K.p(min(a + .002, 1), t) - K.p(max(a - .002, 0), t), K.p(a, min(t + .01, 1)) - K.p(a, max(t - .01, 0)))
    n = n / (np.linalg.norm(n) + 1e-12)
    p = K.p(a, t)
    if vue != 'c' and abs(u) < .01:
        p, n = np.array([0, p[1], p[2]]), np.array([0, n[1], n[2]]) / np.hypot(n[1], n[2])
    if n @ (p - np.array([0, .6, np.clip(p[2], .3, 2.2)])) < 0:
        n = -n
    return (p + n * e) * np.array([s, 1, 1]), n * np.array([s, 1, 1])


def suite(pts, pas=.05):
    """Ligne brisée, avec un point au moins tous les pas."""
    r = [pts[0]]
    for p, q in zip(pts, pts[1:]):
        n = max(1, int(math.hypot(q[0] - p[0], q[1] - p[1]) / pas))
        r += [(p[0] + (q[0] - p[0]) * k / n, p[1] + (q[1] - p[1]) * k / n) for k in range(1, n + 1)]
    return r


def jonc(K, vue, pts, l, h, m, pas=.05):
    """Baguette plate en relief : large de l, haute de h, qui suit la tôle."""
    q = suite(pts, pas)
    S_ = [sur(K, vue, u, v) for u, v in q]
    C, N = [a for a, _ in S_], [b for _, b in S_]
    G = []
    for i in range(len(C)):
        t = C[min(i + 1, len(C) - 1)] - C[max(i - 1, 0)]
        w = np.cross(N[i], t)
        w = w / (np.linalg.norm(w) + 1e-12) * l / 2
        G.append([C[i] - w - N[i] * .003, C[i] - w * .8 + N[i] * h, C[i] + w * .8 + N[i] * h, C[i] + w - N[i] * .003])
    F = []
    for i in range(len(G) - 1):
        for k in range(3):
            F.append([G[i][k], G[i + 1][k], G[i + 1][k + 1], G[i][k + 1]])
    F += [G[0][::1], G[-1][::-1]]
    out = []
    for f in F:
        n = np.cross(f[1] - f[0], f[2] - f[0])
        c = np.mean(f, 0)
        i = int(np.argmin([np.linalg.norm(c - x) for x in C]))
        out.append([tuple(x) for x in (f if n @ (c - (C[i] - N[i] * .02)) > 0 else f[::-1])])
    return out, m


def deux_cotes(f):
    q, m = f
    return deux(q), m


def pastille(K, vue, u, v, prof, m, seg=20):
    """Pièce ronde posée sur la tôle : prof = [(rayon, hauteur)]."""
    p, n = sur(K, vue, u, v)
    return solide(tour(p, n, prof, m, seg)), m


def optique(K, vue, u, v, r, feu_='phare', cercle_='chrome'):
    """Projecteur : cuvelage brillant, fond noir, ampoule."""
    p, n = sur(K, vue, u, v)
    return [(solide(tour(p, n, [(r, -.004), (r, .004), (r * .92, .006), (r * .84, .001), (r * .84, -.004)], 'x', 22)), cercle_),
            (solide(tour(p, n, [(r * .85, -.004), (r * .85, .0005), (0, .0005)], 'x', 22)), 'laque'),
            (solide(tour(p, n, [(r * .56, -.002), (r * .54, .004), (r * .32, .007), (0, .008)], 'x', 18)), feu_)]


LETTRES = {'C': [[(1, .82), (.75, 1), (.25, 1), (0, .75), (0, .25), (.25, 0), (.75, 0), (1, .18)]], 'L': [[(0, 1), (0, 0), (.9, 0)]], 'I': [[(.5, 1), (.5, 0)]], 'O': [[(.25, 0), (0, .25), (0, .75), (.25, 1), (.75, 1), (1, .75), (1, .25), (.75, 0), (.25, 0)]],
           'l': [[(.5, 1.25), (.5, 0)]], 'i': [[(.5, .8), (.5, 0)], [(.5, 1.1), (.5, 1.0)]], 'o': [[(.25, 0), (0, .25), (0, .6), (.25, .8), (.75, .8), (1, .6), (1, .25), (.75, 0), (.25, 0)]]}


def texte(K, t, x, y, h, l, pas, e=.007):
    """Monogramme de hayon : x du milieu, vu de derrière (la droite de la voiture est à droite)."""
    o = []
    x0 = x + (len(t) - 1) * pas / 2
    for i, c in enumerate(t):
        for tr in LETTRES[c]:
            o.append(jonc(K, 'd', [(x0 - i * pas - (a - .5) * l, y + b * h) for a, b in tr], e, .004, 'chrome', .02))
    return o


def coupe(P, a, b, garde):
    """Garde la partie d'un contour du côté voulu de la droite a-b ('av' : z plus grand)."""
    zl = lambda y: a[0] + (b[0] - a[0]) * (y - a[1]) / (b[1] - a[1])
    d = lambda p: (p[0] - zl(p[1])) * (1 if garde == 'av' else -1)
    out = []
    for i, p in enumerate(P):
        q = P[i - 1]
        if (d(p) > 0) != (d(q) > 0):
            k = d(q) / (d(q) - d(p))
            out.append((q[0] + (p[0] - q[0]) * k, q[1] + (p[1] - q[1]) * k))
        if d(p) > 0:
            out.append(p)
    return out


def clio(c):
    c['cotes'] = {}
    for k, v in c.get('mats', {}).items():
        MATS[k] = v
    zav, L = c['wb'], dict(c['caisse'], relief=ailes(c))
    B = Coque(**L)
    G = Coque(**c['pavillon'])
    o = {}
    P = lambda n: o.setdefault(n, [])

    def range_(d, ref=None, double=True):
        for e, polys in d.items():
            n, m = e.split('|') if '|' in e else ('caisse', e)
            polys = oriente(polys, ref)
            vitre = m in ('vitre', 'fumee')
            for g in ('', 'd'):
                q = polys if not g else miroir(polys)
                nom = n if not n.startswith('door') else n + ('l' if not g else 'r')
                if vitre:
                    nom = 'translucent_' + nom
                elif m in LUMIERES:
                    nom = LUMIERES[m] + ('' if m not in ('cligno', 'cligno_b') else ('_g' if not g else '_d'))
                P(nom).append((q, m))
                if double and m in ('peinture', 'noir') and (n != 'caisse' or ref == 'pav'):
                    P(nom).append((interieur(q, .028), 'garniture'))
                if vitre:
                    P(nom).append((interieur(q, .004), m))
    # ---- caisse : passages de roues, joints, optiques
    r = c['r_caisse'] + [('c', cercle((z, ROUES_Y + .005), c['arche'], 40), None) for z in (0, zav)]
    range_(decoupe(B, r, 'peinture', 72, 0, ts=[0, .05, .11, .17, .23, .29, .35, .41, .47, .53, .59, .65, .71, .77, .83, .88, .92, .96, 1]))
    for z in (0, zav):       # lèvre des passages de roues
        P('caisse').append(deux_cotes(jonc(B, 'c', [(z + (c['arche'] + .008) * math.cos(t), ROUES_Y + .005 + (c['arche'] + .008) * math.sin(t)) for t in np.linspace(-.12, math.pi + .12, 22)], .020, .007, c.get('m_arche', 'peinture'), 9)))
    zc = c['capot']
    P('hood').append((deux(oriente(dessus(B, zc, 9, c['bombe'], 66, 12, c.get('nervure')), 'haut')), 'peinture'))
    P('hood').append((interieur(deux(oriente(dessus(B, zc, 9, c['bombe'], 24, 6), 'haut')), .02), 'garniture'))
    # joint du capot, tout le tour de la caisse
    q, X, Z = B.contour(1)
    P('caisse').append((deux([[(float(X[i]) - .010, float(B.haut(Z[i])) - .001, float(Z[i]) - .004), (float(X[i]) + .001, float(B.haut(Z[i])) - .001, float(Z[i])), (float(X[i + 1]) + .001, float(B.haut(Z[i + 1])) - .001, float(Z[i + 1])), (float(X[i + 1]) - .010, float(B.haut(Z[i + 1])) - .001, float(Z[i + 1]) - .004)] for i in range(0, 125, 1) if Z[i] > zc]), 'noir'))
    P('caisse').append((deux(oriente(anneau(B, G, zc + .02), 'haut')), 'peinture'))
    P('caisse').append((interieur(P('caisse')[-1][0], .012), 'garniture'))
    # ---- pavillon
    range_(decoupe(G, c['r_pavillon'], 'peinture', 64, 0, ts=[0, .06, .15, .3, .45, .6, .75, .87, .94, .98, 1]), 'pav')
    toit = deux(oriente(dessus(G, -9, 9, c['toit'], 60, 8, fondu=(.45, .35)), 'haut'))
    P('caisse').append((toit, c.get('m_toit', 'peinture')))
    P('caisse').append((interieur(toit, .03), 'ciel'))
    # ---- dessous et passages de roues
    b0 = [B.p(a, 0) for a in np.linspace(0, 1, 40)]
    P('caisse').append((deux([[tuple(b0[i]), tuple(b0[i + 1]), (0, b0[i + 1][1], b0[i + 1][2]), (0, b0[i][1], b0[i][2])] for i in range(39)]), 'dessous'))
    P('caisse').append((interieur(P('caisse')[-1][0], .03), 'moquette'))
    for z in (0, zav):
        A = c['arche'] + .004
        arc = [(ROUES_Y + .005 + A * math.sin(t), z + A * math.cos(t)) for t in np.linspace(-.30, math.pi + .30, 26)]
        bord = [float(B.p(*B.cote(q, y))[0]) - .006 for y, q in arc]
        P('caisse').append((deux([[(bord[i], *arc[i]), (.52, *arc[i]), (.52, *arc[i + 1]), (bord[i + 1], *arc[i + 1])] for i in range(25)]), 'dessous'))
        P('caisse').append((interieur(P('caisse')[-1][0], .012), 'moquette'))
        P('caisse').append((deux([[(.52, *arc[i]), (.52, *arc[i + 1]), (.52, ROUES_Y, z)] for i in range(25)]), 'dessous'))
        P('caisse').append((interieur(P('caisse')[-1][0], .012), 'moquette'))
    habitacle(c, B, G, P)
    commun(c, B, G, P)
    c['plus'](c, B, G, P)
    w = float(B.large(.5))
    c['cotes'].update(S=S, wb=zav, ar=c['ar'], long=float(B.avant(.35)), larg=w, voie=float(B.large(.3)) - .10, capot=[float(B.haut(zc)), zc], hayon=[float(G.haut(-.3)) - .03, -.27], bas=float(B.bas(1)), ceinture=float(B.haut(1)), toit=float(G.haut(.9)) + c['toit'],
                      charniere_av=[float(B.p(*B.cote(2.15, .7))[0]), 2.17 * zav / 2.58], charniere_ar=[w, 1.065 * zav / 2.58], siege=[c['hab']['x'], .30 + .115, c['hab'].get('siege', 1.10) - .06], phare=[.60, .64, float(B.avant(.6)) - .10], feu=[.62, .80, -c['ar'] + .06])
    return o


# ------------------------------------------------------------------ habitacle
def nappe(f, U, V):
    """Surface f(u, v) en quadrilatères."""
    P = [[tuple(f(u, v)) for v in V] for u in U]
    return [[P[i][j], P[i + 1][j], P[i + 1][j + 1], P[i][j + 1]] for i in range(len(U) - 1) for j in range(len(V) - 1)]


def vers(polys, q):
    """Faces tournées vers le point q."""
    out = []
    for p in polys:
        P = np.array(p, float)
        n = sum((np.cross(P[i] - P[0], P[i + 1] - P[0]) for i in range(1, len(P) - 1)), np.zeros(3))
        out.append(p if n @ (np.array(q) - P.mean(0)) > 0 else p[::-1])
    return out


def habitacle(c, B, G, P):
    """Plancher, planche de bord, volant, console, sièges : ce que voit le conducteur."""
    H = c['hab']
    zt, yt, w = H['z'], H['y'], H['w']
    C_ = P('caisse')
    f = lambda pts, x0, x1, m, b=.012: C_.append((solide(profil([(y, z) for y, z in pts], x0, x1, m, b)), m))
    b_ = lambda x0, y0, z0, x1, y1, z1, m, b=.006: C_.append((solide(boite(x0, y0, z0, x1, y1, z1, m, b)), m))
    f([(.24, -.35), (.24, .40), (.27, .40), (.27, -.35)], -.51, .51, 'moquette', 0)
    f([(.24, .40), (.24, zt + .30), (.27, zt + .30), (.27, .40)], -.76, .76, 'moquette', 0)
    f([(.24, zt + .24), (.24, zt + .30), (yt - .05, zt + .42), (yt - .05, zt + .36)], -.76, .76, 'moquette', 0)  # tablier
    f([(.27, -.42), (.27, -.2), (.62, -.25), (.62, -.42)], -.62, .62, 'moquette')                     # derrière la banquette
    for x0 in (.36, -.36):
        b_(x0 - .20, .262, zt - .36, x0 + .20, .278, zt + .16, 'siege', .004)     # tapis
    # planche de bord moulée d'une pièce : dessus grené, bandeau, bas ; elle recule vers les portes et s'avance devant le conducteur
    oeil = (0, 1.05, .9)
    haut = courbe([(0, yt + .020), (.35, yt + .036), (.70, yt + .034), (.88, yt + .020), (1, yt - .008)])
    prof = courbe([(0, zt + .46), (.35, zt + .26), (.70, zt + .06), (.88, zt - .012), (1, zt - .030)])
    rec = lambda x: .055 * (abs(x) / w) ** 4 - .022 * math.exp(-((x - H['x']) / .20) ** 2)
    X = np.linspace(-w, w, 41)
    C_.append((vers(nappe(lambda x, v: (x, float(haut(v)), float(prof(v)) + rec(x) * v), X, np.linspace(0, 1, 13)), (0, 1.6, .9)), H['m']))
    y0, y1 = yt - .062, yt - .100
    C_.append((vers(nappe(lambda x, v: (x, yt - .008 + (y0 - yt + .008) * v, zt - .030 + rec(x) + .016 * math.sin(v * math.pi)), X, np.linspace(0, 1, 4)), oeil), H['m']))
    C_.append((vers(nappe(lambda x, v: (x, y0 + (y1 - y0) * v, zt - .036 + rec(x) - .010 * math.sin(v * math.pi)), X, np.linspace(0, 1, 5)), oeil), H['bandeau']))
    bas_z = courbe([(0, zt - .030), (.4, zt - .010), (.8, zt + .060), (1, zt + .16)])
    bas_y = courbe([(0, y1), (.4, yt - .22), (.8, yt - .34), (1, yt - .37)])
    C_.append((vers(nappe(lambda x, v: (x, float(bas_y(v)), float(bas_z(v)) + rec(x)), X, np.linspace(0, 1, 9)), oeil), H.get('bas', 'plastique')))
    for q in (-1, 1):   # flancs
        C_.append(([[(q * w, float(haut(v0)), float(prof(v0)) + rec(w) * v0), (q * w, float(haut(v1)), float(prof(v1)) + rec(w) * v1), (q * w, yt - .37, zt + .16), (q * w, yt - .37, zt + .46)][::q] for v0, v1 in zip(np.linspace(0, 1, 7), np.linspace(0, 1, 7)[1:])] + [[(q * w, float(bas_y(v0)), float(bas_z(v0)) + rec(w)), (q * w, float(bas_y(v1)), float(bas_z(v1)) + rec(w)), (q * w, yt - .37, zt + .30)][::q] for v0, v1 in zip(np.linspace(0, 1, 7), np.linspace(0, 1, 7)[1:])], H['m']))
    # boîte à gants, aérateur de pare-brise
    gx = -H['x'] - .02
    zg = lambda y: float(np.interp(-y, [-(yt - .22), -(yt - .34)], [zt - .010, zt + .060])) + rec(gx)
    for a, b in (((gx - .20, yt - .125), (gx + .20, yt - .125)), ((gx + .20, yt - .125), (gx + .20, yt - .31)), ((gx + .20, yt - .31), (gx - .20, yt - .31)), ((gx - .20, yt - .31), (gx - .20, yt - .125))):
        za = lambda p: float(np.interp(p[1], [yt - .34, yt - .22, yt - .100], [zt + .060, zt - .010, zt - .030])) + rec(p[0]) - .001
        C_.append((solide(tube([(*p, za(p)) for p in suite([a, b], .06)], .0028, 'noir', 6)), 'noir'))
    b_(gx - .055, yt - .172, zt - .040 + rec(gx), gx + .055, yt - .146, zt - .008 + rec(gx), 'noir', .010)
    for k in range(3):
        b_(-.36, yt + .036, zt + .30 + k * .022, .36, yt + .040, zt + .308 + k * .022, 'noir', 0)
    # casquette des compteurs : une arche qui sort de la planche
    x = H['x']
    zi = zt - .052 + rec(x)
    arche = lambda t, v, e=0.: (x + (.185 - .012 * v - e) * math.cos(t), yt - .035 + (.128 - .070 * v - e) * math.sin(t) ** .8, zi + v * .30)
    T = np.linspace(.02, math.pi - .02, 21)
    C_.append((vers(nappe(lambda t, v: arche(t, v), T, np.linspace(0, 1, 6)), (x, yt + .8, zt)), H['m']))
    C_.append((vers(nappe(lambda t, v: arche(t, v * .25, .012), T, np.linspace(0, 1, 3)), (x, yt - .02, zi - .1)), 'noir'))
    C_.append((vers([[arche(a, 0), arche(b, 0), arche(b, 0, .012), arche(a, 0, .012)] for a, b in zip(T, T[1:])], (x, yt + .1, zt - 1)), H.get('casquette', 'noir')))
    fond = [arche(t, .16, .013) for t in T]
    C_.append((vers([[(px_, py_, zi + .034 + .16 * (py_ - yt)) for px_, py_, _ in (fond[i], fond[i + 1], (fond[i + 1][0], yt - .062, 0), (fond[i][0], yt - .062, 0))] for i in range(len(T) - 1)], (x, yt, zi - .5)), 'cadran'))
    N_ = np.array([0, .15, -1.])
    p0 = None
    for dx, r in ((-.078, .058), (.078, .058)):
        k0 = np.array([x + dx, yt + .012, zi + .034])
        C_.append((solide(tour(k0, N_, [(r, -.006), (r + .007, .001), (r + .007, .007), (r + .002, .008), (r, .002)], 'chrome', 30)), H.get('cercles', 'chrome')))
        C_.append((solide(tour(k0, N_, [(0, .001), (r, .001), (r, -.004)], 'cadran', 28)), 'cadran'))
        for k in range(25):
            a = math.radians(225 - k * 11.25)
            u = np.array([-math.cos(a), math.sin(a), .15 * math.sin(a)])
            g = k % 3 == 0
            C_.append((solide(cyl(k0 - (0, 0, .0025) + u * (r - (.015 if g else .009)), k0 - (0, 0, .0025) + u * (r - .003), .0016 if g else .0009, 'blanc', 5, 0)), 'blanc'))
        a = math.radians(225)
        u = np.array([-math.cos(a), math.sin(a), .15 * math.sin(a)])
        P('aiguille_v' if dx < 0 else 'aiguille_r').append((solide(cyl(k0 - (0, 0, .004), k0 - (0, 0, .004) + u * (r - .012), .0017, 'rouge', 6, 0)), 'rouge'))
        C_.append((solide(cyl(k0 - (0, 0, .001), k0 - (0, 0, .008), .008, 'noir', 14)), 'noir'))
        c['cotes'].setdefault('aiguilles', []).append([float(k0[0]), float(k0[1]), float(k0[2]) - .004])
    b_(x - .019, yt - .030, zi + .026, x + .019, yt + .046, zi + .040, 'laque', .003)
    for k in range(4):
        b_(x - .012, yt - .018 + k * .016, zi + .0245, x + .012 - (k % 2) * .007, yt - .012 + k * .016, zi + .030, 'blanc', 0)
    # aérateurs latéraux et centraux
    for ax in H['aer']:
        za = zt - .032 + rec(ax)
        if H.get('aer_rond') and abs(ax) > .3:
            C_.append((solide(tour((ax, yt - .030, za), (0, .1, -1), [(.052, -.01), (.052, .010), (.044, .014), (.038, .004), (.038, -.01)], 'x', 26)), H.get('cercle_aer', 'chrome')))
            C_.append((solide(tour((ax, yt - .030, za), (0, .1, -1), [(0, .002), (.039, .002), (.039, -.01)], 'x', 22)), 'noir'))
            for k in (-.016, 0, .016):
                q = math.sqrt(max(0, .036 ** 2 - k * k))
                b_(ax - q, yt - .033 + k, za - .012, ax + q, yt - .028 + k, za - .002, 'gris' if k == 0 else 'plastique', 0)
        elif abs(ax) > .3:
            b_(ax - .068, yt - .060, za - .008, ax + .068, yt - .002, za + .03, H.get('cercle_aer', 'chrome'), .010)
            b_(ax - .060, yt - .053, za - .0095, ax + .060, yt - .009, za + .02, 'noir', .006)
            for k in range(4):
                b_(ax - .057, yt - .048 + k * .0105, za - .013, ax + .057, yt - .044 + k * .0105, za - .004, 'plastique', 0)
            b_(ax - .008, yt - .050, za - .016, ax + .008, yt - .012, za - .008, 'gris', .002)
    # façade centrale
    fw = H.get('facade', .125)
    f([(yt - .375, zt + .10), (yt - .10, zt - .058), (yt + .010, zt - .060), (yt + .010, zt + .02), (yt - .375, zt + .20)], -fw, fw, H.get('m_facade', 'plastique'), .016)
    ecran(c, H, P, zt, yt, fw)
    # console, levier, frein à main, porte-gobelets, accoudoir
    f([(.27, .95), (.27, zt + .2), (yt - .33, zt + .2), (yt - .33, zt + .075), (.50, zt - .06), (.455, zt - .20), (.43, 1.0), (.39, .92)], -.115, .115, H['m'], .022)
    zl = zt - .20
    C_.append((solide(tour((0, .452, zl), (0, 1, .05), [(.066, -.01), (.066, .008), (.058, .012), (.056, .002)], 'x', 26)), H.get('cercle_aer', 'chrome')))
    C_.append((solide(tour((0, .455, zl), (0, 1, 0), [(.057, 0), (.050, .012), (.040, .020), (.036, .034), (.022, .044), (.014, .070)], 'cuir', 16)), 'cuir'))
    P('shifter').append((solide(cyl((0, .48, zl), (0, .60, zl - .01), .008, 'chrome', 10)), 'chrome'))
    P('shifter').append((solide(tour((0, .580, zl - .01), (0, 1, 0), [(0, 0), (.016, .003), (.026, .024), (.024, .044), (.014, .054), (0, .056)], 'x', 20)), 'noir'))
    P('shifter').append((solide(tour((0, .632, zl - .01), (0, 1, 0), [(0, .006), (.015, .005), (.018, 0)], 'x', 18)), 'chrome'))
    for zg_ in (1.32, 1.42):
        C_.append((solide(tour((0, .436, zg_), (0, 1, 0), [(.040, -.004), (.042, .006), (.036, .007), (.034, -.030), (0, -.030)], 'x', 22)), 'noir'))
    P('pbrake').append((solide(cyl((.055, .46, 1.02), (.055, .505, 1.20), .014, 'cuir', 12)), 'cuir'))
    P('pbrake').append((solide(cyl((.055, .505, 1.20), (.055, .509, 1.215), .009, 'chrome', 12)), 'chrome'))
    volant(c, H, P)
    # pédales
    vx, vy, vz = H['volant']
    for px, nom in ((vx - .09, 'throttle'), (vx, 'brake'), (vx + .10, 'clutch')):
        P(nom).append((solide(boite(px - .030, .38, zt + .22, px + .030, .45, zt + .235, 'noir', .004)), 'noir'))
        for k in range(3):
            P(nom).append((solide(boite(px - .024, .392 + k * .018, zt + .214, px + .024, .400 + k * .018, zt + .222, 'alu', 0)), 'alu'))
        P(nom).append((solide(cyl((px, .44, zt + .235), (px, .60, zt + .32), .008, 'gris', 8)), 'gris'))
    c['cotes']['pedales'] = [vx, .60, zt + .32]
    sieges(c, H, P)
    contre_portes(c, B, H, P)
    # pare-soleil, plafonnier, ceintures
    zp = float(G.avant(1)) - .075
    yp = float(G.haut(zp)) - .050
    for x0 in (.28, -.28):
        f([(yp, zp), (yp + .012, zp + .002), (yp + .020, zp - .13), (yp + .008, zp - .132)], x0 - .14, x0 + .14, 'ciel', .004)
    b_(-.070, yp - .002, zp - .16, .070, yp + .030, zp - .06, 'ciel', .010)
    b_(-.045, yp - .006, zp - .135, .045, yp + .004, zp - .085, 'blanc', .003)
    for q in (1, -1):
        xb = float(G.p(*G.cote(1.02, 1.12))[0]) - .050
        C_.append((solide(barre((q * xb, 1.17, .98), (q * (xb + .02), .42, .92), (1, 0, .1), .045, .003)), 'cuir'))
        C_.append((solide(boite(q * (xb - .012), 1.15, .955, q * (xb + .020), 1.20, 1.005, 'noir', .006)), 'noir'))


def ecran(c, H, P, zt, yt, fw):
    """Écran central pris dans un cadre moulé : capot derrière, aérateurs et commandes dessous. Rien ne passe devant l'image."""
    C_ = P('caisse')
    w_, h_ = c['ecran']
    y0, zE, t = yt + H.get('ecran_y', .004), zt - .072, .14
    n = np.array([0, math.sin(t), -math.cos(t)])
    v = np.array([0, math.cos(t), math.sin(t)])
    B0 = np.array([0, y0, zE])
    pt = lambda x, k, e=0.: B0 + (x, 0, 0) + v * k + n * e
    m = H.get('m_ecran', 'laque')
    # cadre arrondi, creusé autour de l'image
    M = H.get('marge', .016)
    ex = arrondi([(-w_ / 2 - M, -M), (w_ / 2 + M, -M), (w_ / 2 + M, h_ + M), (-w_ / 2 - M, h_ + M)], .020, 5)
    it = arrondi([(-w_ / 2 - .001, -.001), (w_ / 2 + .001, -.001), (w_ / 2 + .001, h_ + .001), (-w_ / 2 - .001, h_ + .001)], .0, 0)
    it = [min(((math.hypot(a - p[0], b - p[1]), (a, b)) for a, b in [(np.clip(p[0], -w_ / 2 - .001, w_ / 2 + .001), np.clip(p[1], -.001, h_ + .001))]))[1] for p in ex]
    F = []
    for i in range(len(ex)):
        j = (i + 1) % len(ex)
        F.append([pt(*ex[i], .006), pt(*ex[j], .006), pt(*it[j], .003), pt(*it[i], .003)])
        F.append([pt(*it[i], .003), pt(*it[j], .003), pt(*it[j], -.002), pt(*it[i], -.002)])
    o_ = B0 + v * h_ / 2 + n
    C_.append((vers([[tuple(p) for p in q if True] for q in F if len({tuple(np.round(p, 5)) for p in q}) > 2], o_), m))
    C_.append((vers([[tuple(pt(*ex[i], .006)), tuple(pt(*ex[(i + 1) % len(ex)], .006)), tuple(pt(*ex[(i + 1) % len(ex)], -.012)), tuple(pt(*ex[i], -.012))] for i in range(len(ex))], tuple(B0 + v * h_ / 2 + n * .003)), m))
    C_[-1] = ([q[::-1] for q in C_[-1][0]], m)
    C_.append(([[tuple(pt(a, b)) for a, b in ((w_ / 2 + .002, h_ + .002), (-w_ / 2 - .002, h_ + .002), (-w_ / 2 - .002, -.002), (w_ / 2 + .002, -.002))]], 'cadran'))
    C_[-1] = (vers(C_[-1][0], tuple(o_)), 'cadran')
    if H.get('filet'):
        C_.append((solide(tube([tuple(pt(*p, .006)) for p in ex + ex[:1]], .0028, 'x', 6)), H['filet']))
    # coque arrière : du cadre à la planche, sans vide
    dos = lambda k: [tuple(pt(*p, -.012)) if k == 0 else (p[0] * (1 - .10 * k), max(float(yt + .010), float(pt(*p)[1]) - .012 * k), float(pt(*p)[2]) + .012 + .20 * k * (.35 + .65 * (1 - max(0, p[1]) / (h_ + M)))) for p in ex]
    A_, D_ = dos(0), dos(1)
    C_.append((vers([[A_[i], A_[(i + 1) % len(ex)], D_[(i + 1) % len(ex)], D_[i]] for i in range(len(ex))], (0, yt - .5, zt)), H.get('m_dos', H['m'])))
    C_[-1] = ([q[::-1] for q in C_[-1][0]], C_[-1][1])
    C_.append((vers([D_], (0, yt + .3, zt + 2)), H.get('m_dos', H['m'])))
    c['cotes']['ecran'] = [round(float(q) * S, 4) for a, b in ((w_ / 2, h_), (-w_ / 2, h_), (-w_ / 2, 0), (w_ / 2, 0)) for q in pt(a, b, .0012)]
    # sous l'écran, sur la façade inclinée
    a0, a1 = np.array([0, yt - .020, zt - .0612]), np.array([0, yt - .100, zt - .0592])
    b0, b1 = np.array([0, yt - .100, zt - .0592]), np.array([0, yt - .330, zt + .072])
    G_ = np.array([0, b1[2] - b0[2], b0[1] - b1[1]]) * -1.
    G_ = G_ / np.linalg.norm(G_)
    G_ = G_ if G_[2] < 0 else -G_
    bas = lambda x, k: b0 + (b1 - b0) * k + (x, 0, 0)
    H['facade_plus'](C_, lambda x, k: a0 + (a1 - a0) * k + (x, 0, 0), bas, G_, yt, zt, fw)


def grille_air(C_, x, y, z, l, h, m, bord=.006, lames=4):
    C_.append((solide(boite(x - l / 2, y - h / 2, z - .004, x + l / 2, y + h / 2, z + .03, m, min(.010, h / 3))), m))
    C_.append((solide(boite(x - l / 2 + bord, y - h / 2 + bord, z - .0055, x + l / 2 - bord, y + h / 2 - bord, z + .02, 'noir', .003)), 'noir'))
    for k in range(lames):
        yk = y - h / 2 + bord + (h - 2 * bord) * (k + .5) / lames
        C_.append((solide(boite(x - l / 2 + bord, yk - .0016, z - .0085, x + l / 2 - bord, yk + .0016, z, 'plastique', 0)), 'plastique'))
    C_.append((solide(boite(x - .006, y - h / 2 + bord, z - .011, x + .006, y + h / 2 - bord, z - .004, 'gris', .002)), 'gris'))


def bouton(C_, p, n, r, m='noir', cercle_='chrome', e=.016):
    C_.append((solide(tour(p, n, [(r + .005, -.004), (r + .005, .003), (r + .001, .004)], 'x', 26)), cercle_))
    C_.append((solide(tour(p, n, [(r, 0), (r * .94, e), (r * .80, e + .002), (0, e + .002)], 'x', 26)), m))
    u = np.cross(n, (1, 0, 0))
    u = u / np.linalg.norm(u) * (1 if np.cross(n, (1, 0, 0))[1] > 0 else -1)
    C_.append((solide(barre(np.array(p) + np.array(n) * (e + .002) + u * r * .3, np.array(p) + np.array(n) * (e + .002) + u * r * .85, n, .003, .002)), 'blanc'))


def touches(C_, f, y, n, l, k, m='noir', rouge=None):
    """Rangée de touches sur la façade ; f : place (x, avancement)."""
    for i in range(k):
        p = f(-l / 2 + l * (i + .5) / k, y)
        q = l / k * .42
        C_.append((solide(barre(p - (q, 0, 0), p + (q, 0, 0), n, .017, .010)), 'rouge' if i == rouge else m))


def volant(c, H, P):
    vx, vy, vz = H['volant']
    W = P('steeringwheel')
    d = np.array([0, .42, -1.0]); d /= np.linalg.norm(d)
    e1, e2 = np.array([1., 0, 0]), np.cross(d, [1., 0, 0])
    e2 = -e2 if e2[1] < 0 else e2
    C = np.array([vx, vy, vz])
    R = .182
    r_ = lambda t: R * (1 - H.get('meplat', 0) * max(0, -math.sin(t) - .75) * 1.2)
    W.append((solide(tube([C + r_(t) * (math.cos(t) * e1 + math.sin(t) * e2) for t in np.linspace(0, 2 * math.pi, 44)], .0165, 'cuir', 10)), 'cuir'))
    for t in (.32, math.pi - .32):   # surpiqûres des poignées
        W.append((solide(tube([C + r_(t + q) * (math.cos(t + q) * e1 + math.sin(t + q) * e2) for q in np.linspace(-.16, .16, 6)], .0195, 'cuir', 10)), 'cuir'))
    # moyeu en coussin, branches et leurs touches
    M = []
    for a, b in arrondi(H.get('moyeu', [(-.075, .045), (.075, .045), (.062, -.030), (.025, -.066), (-.025, -.066), (-.062, -.030)]), .022, 4):
        M.append((a, b))
    ann = [[C + e1 * a * k + e2 * b * k + d * h for a, b in M] for k, h in ((1, -.012), (1, .010), (.90, .020), (.55, .027))]
    F = [[tuple(A_[i]), tuple(A_[(i + 1) % len(M)]), tuple(B_[(i + 1) % len(M)]), tuple(B_[i])] for A_, B_ in zip(ann, ann[1:]) for i in range(len(M))] + [[tuple(p) for p in ann[-1]]]
    W.append(([q[::-1] for q in vers(F, tuple(C - d * .05))], 'noir'))
    br = H.get('branche', 'gris')
    for t, l in ((math.pi - .12, .046), (.12, .046)) + (((-math.pi / 2, .050),) if H.get('trois', True) else ((-math.pi / 2 - .5, .030), (-math.pi / 2 + .5, .030))):
        u = math.cos(t) * e1 + math.sin(t) * e2
        W.append((solide(barre(C + u * .055, C + u * (R - .004), d, l, .014)), br))
        if abs(math.sin(t)) < .5:
            W.append((solide(barre(C + u * .078 + d * .008, C + u * .138 + d * .008, d, l * .66, .008)), 'laque'))
            for k in (.090, .108, .126):
                W.append((solide(barre(C + u * (k - .006) + d * .012, C + u * (k + .006) + d * .012, d, l * .34, .006)), 'gris'))
    if H.get('cercle_moyeu'):
        W.append((solide(tour(C + d * .026, d, [(.036, -.002), (.036, .003), (.031, .004), (.030, 0)], 'x', 26)), 'chrome'))
    W.append((losange(C + d * .027, e1, e2, d, .017, .023), 'chrome'))
    K = P('caisse')
    K.append((solide(cyl(C - d * .02, C - d * .24, .040, 'plastique', 16)), 'plastique'))
    for s_ in (1, -1):     # commodos
        a, b = C - d * .055, C - d * .050 + e1 * s_ * .165 + e2 * .012
        K.append((solide(cyl(a, b, .0085, 'noir', 8)), 'noir'))
        K.append((solide(cyl(b - (b - a) * .22, b, .0125, 'noir', 12)), 'noir'))
        K.append((solide(cyl(b, b + (b - a) * .02, .010, 'gris', 12)), 'gris'))
    c['cotes']['volant'] = [vx, vy, vz]
    c['cotes']['volant_axe'] = [0, float(-d[1]), float(-d[2])]


def sieges(c, H, P):
    C_ = P('caisse')
    zs, ys = H.get('siege', 1.10), .30
    m, m2 = 'siege', 'tissu'
    pr = lambda pts, x0, x1, m_, b: C_.append((solide(profil(pts, x0, x1, m_, b)), m_))
    for x0 in (.36, -.36):
        pr([(ys, zs - .20), (ys + .105, zs - .22), (ys + .112, zs + .12), (ys + .140, zs + .30), (ys + .09, zs + .335), (ys, zs + .28)], x0 - .235, x0 + .235, m, .030)
        pr([(ys + .10, zs - .13), (ys + .12, zs - .26), (ys + .68, zs - .44), (ys + .69, zs - .37), (ys + .40, zs - .25)], x0 - .225, x0 + .225, m, .035)
        # milieu en tissu, coutures en travers
        for i in range(5):
            a, b = zs - .17 + i * .092, zs - .17 + (i + 1) * .092
            h = lambda z: float(np.interp(z, [zs - .22, zs + .12, zs + .30], [.105, .112, .140]))
            pr([(ys + h(a) - .02, a), (ys + h(a) + .014, a + .004), (ys + h(b) + .014, b - .004), (ys + h(b) - .02, b)], x0 - .150, x0 + .150, m2, .006)
        for i in range(6):
            a, b = .16 + i * .080, .16 + (i + 1) * .080
            q = lambda y: float(np.interp(y, [.10, .40, .69], [zs - .130, zs - .250, zs - .370]))
            pr([(ys + a + .004, q(a) - .02), (ys + a + .004, q(a) + .015), (ys + b - .004, q(b) + .015), (ys + b - .004, q(b) - .02)], x0 - .140, x0 + .140, m2, .006)
        pr([(ys + .74, zs - .455), (ys + .73, zs - .375), (ys + .87, zs - .400), (ys + .89, zs - .470)], x0 - .125, x0 + .125, m, .034)
        for q in (-.05, .05):
            C_.append((solide(cyl((x0 + q, ys + .66, zs - .405), (x0 + q, ys + .78, zs - .425), .006, 'chrome', 6)), 'chrome'))
        for q in (-.240, .185):   # bourrelets
            pr([(ys + .13, zs - .20), (ys + .64, zs - .395), (ys + .60, zs - .315), (ys + .34, zs - .155), (ys + .16, zs - .08)], x0 + q, x0 + q + .055, m, .020)
            pr([(ys + .09, zs - .14), (ys + .165, zs - .10), (ys + .190, zs + .28), (ys + .09, zs + .30)], x0 + q, x0 + q + .055, m, .020)
        C_.append((solide(boite(x0 - .20, .26, zs - .18, x0 + .20, ys + .01, zs + .26, 'noir', .01)), 'noir'))
        q = 1 if x0 > 0 else -1
        C_.append((solide(boite(x0 - q * .262, .40, zs - .10, x0 - q * .236, .455, zs - .06, 'noir', .004)), 'noir'))   # boucle de ceinture
        C_.append((solide(boite(x0 - q * .258, .448, zs - .092, x0 - q * .240, .460, zs - .068, 'rouge', .002)), 'rouge'))
    zb = .18
    pr([(.27, zb - .10), (.40, zb - .12), (.425, zb + .20), (.45, zb + .36), (.38, zb + .39), (.27, zb + .36)], -.63, .63, m, .030)
    pr([(.40, zb - .02), (.42, zb - .16), (.92, zb - .33), (.94, zb - .25), (.66, zb - .12)], -.63, .63, m, .035)
    for x0 in (-.40, 0, .40):
        d = .17 if x0 else .16
        for i in range(4):
            a, b = zb - .07 + i * .098, zb - .07 + (i + 1) * .098
            h = lambda z: float(np.interp(z, [zb - .12, zb + .20, zb + .36], [.40, .425, .45]))
            pr([(h(a) - .02, a), (h(a) + .010, a + .004), (h(b) + .010, b - .004), (h(b) - .02, b)], x0 - d, x0 + d, m2, .005)
        for i in range(5):
            a, b = .47 + i * .085, .47 + (i + 1) * .085
            q = lambda y: float(np.interp(y, [.40, .66, .94], [zb - .02, zb - .12, zb - .25]))
            pr([(a + .004, q(a) - .02), (a + .004, q(a) + .012), (b - .004, q(b) + .012), (b - .004, q(b) - .02)], x0 - d + .01, x0 + d - .01, m2, .005)
        pr([(.93, zb - .335), (.93, zb - .265), (1.03, zb - .285), (1.045, zb - .345)], x0 - .10, x0 + .10, m, .025)


def contre_portes(c, B, H, P):
    """Garnitures de portes : médaillon, accoudoir, commandes de vitres, poignée, haut-parleur, bac."""
    yh = float(B.haut(1.5)) - .03
    for q, n in ((1, 'l'), (-1, 'r')):
        dedans_ = lambda z, y, e: np.array(sur(B, 'c', z, y, -e)[0]) * (q, 1, 1)
        for z0, z1, d in ((1.20, 1.95, 'doorfront'), (.55, .99, 'doorrear')):
            D = P(d + n)
            o = lambda z, y, e: tuple(dedans_(z, y, e))
            Z = np.linspace(z0, z1, 7)
            D.append((vers(nappe(lambda z, v: o(z, .32 + (yh - .32) * v, .034 + .010 * math.sin(v * math.pi)), Z, np.linspace(0, 1, 9)), (0, .7, (z0 + z1) / 2)), H.get('m_porte', 'plastique')))
            D.append((vers(nappe(lambda z, v: o(z, .60 + .17 * v, .050 + .006 * math.sin(v * math.pi)), Z, np.linspace(0, 1, 5)), (0, .7, (z0 + z1) / 2)), 'tissu'))
            zm = (z0 + z1) / 2
            a = [o(z, .565, .040) for z in Z]
            F = []
            for u, v_ in zip(a, a[1:]):   # accoudoir
                A_, B_ = np.array(u), np.array(v_)
                i_ = np.array([-q * .062, 0, 0])
                F += [[tuple(A_ + (0, .022, 0)), tuple(B_ + (0, .022, 0)), tuple(B_ + (0, .022, 0) + i_), tuple(A_ + (0, .022, 0) + i_)], [tuple(A_ + (0, .022, 0) + i_), tuple(B_ + (0, .022, 0) + i_), tuple(B_ + (0, -.030, 0) + i_ * .8), tuple(A_ + (0, -.030, 0) + i_ * .8)],
                      [tuple(A_ + (0, -.030, 0) + i_ * .8), tuple(B_ + (0, -.030, 0) + i_ * .8), tuple(B_ + (0, -.045, 0)), tuple(A_ + (0, -.045, 0))]]
            c_ = (0, .565, zm)
            D.append(([f if (np.cross(np.subtract(f[1], f[0]), np.subtract(f[2], f[0])) @ (np.mean(f, 0) - np.array([np.mean([p[0] for p in a]), .56, zm]))) > 0 else f[::-1] for f in F], H['m']))
            for k in range(2 if d == 'doorfront' else 1):   # lève-vitres
                p = np.array(o(z1 - .22 - k * .07, .590, .066))
                D.append((solide(boite(p[0] - .016, p[1] - .004, p[2] - .026, p[0] + .016, p[1] + .006, p[2] + .026, 'laque', .004)), 'laque'))
                D.append((solide(boite(p[0] - .010, p[1] + .004, p[2] - .016, p[0] + .010, p[1] + .012, p[2] + .010, 'gris', .003)), 'gris'))
            p = np.array(o(z1 - .13, .70, .058))
            D.append((solide(boite(p[0] - .006, p[1] - .030, p[2] - .070, p[0] + .006, p[1] + .030, p[2] + .070, 'noir', .006)), 'noir'))
            D.append((solide(tube([p + (-q * .008, -.004, .050), p + (-q * .020, .006, .020), p + (-q * .022, .006, -.030), p + (-q * .012, 0, -.050)], .008, 'x', 8)), 'chrome'))
            if d == 'doorfront':
                p = np.array(o(1.78, .40, .046))
                D.append((solide(tour(p, (-q, 0, 0), [(.080, -.01), (.080, .008), (.072, .010), (.070, .002)], 'x', 26)), H.get('cercle_aer', 'chrome')))
                D.append((solide(tour(p, (-q, 0, 0), [(.071, 0), (.030, .006), (0, .008)], 'x', 24)), 'noir'))
                for k in range(-3, 4):
                    l = math.sqrt(.066 ** 2 - (k * .018) ** 2)
                    D.append((solide(boite(p[0] - q * .004 - .003, p[1] + k * .018 - .002, p[2] - l, p[0] - q * .004 + .003, p[1] + k * .018 + .002, p[2] + l, 'gris', 0)), 'plastique'))
                p = np.array(o(1.45, .385, .06))
                D.append((solide(boite(p[0] - .025, .345, 1.27, p[0] + .025, .425, 1.66, 'x', .012)), H['m']))


# ------------------------------------------------------------------ poignées, rétroviseurs, plaques, communs aux quatre
def commun(c, B, G, P):
    # poignées : creux sombre et palette
    for z, y, n in c['poignees']:
        for s in (1, -1):
            D = P(n + ('l' if s > 0 else 'r'))
            q, nn = sur(B, 'c', z, y)
            V = lambda f_: (f_ if s > 0 else miroir(f_))
            if c.get('poignee_ovale'):
                D.append((V(solide(tour(q, nn, [(.0, .001), (.040, .001), (.040, -.004)], 'x', 22))), 'noir'))
                D[-1] = ([[(x, y + (yy - y) * .62, z + (zz - z) * 1.75) for x, yy, zz in f_] for f_ in D[-1][0]], 'noir')
                h = coussin(tuple(q + nn * .006 + (0, .005, .005)), (.012, .014, .058), 2.6, 16, 8)
            else:
                D.append((V([[(x, y - .004 + (yy - y) * .55, z + (zz - z) * 1.35) for x, yy, zz in f_] for f_ in solide(tour(q, nn, [(0, .001), (.036, .001), (.036, -.004)], 'x', 20))]), 'noir'))
                h = solide(tube([q + (0, 0, -.088), q + nn * .020 + (0, .002, -.066), q + nn * .026 + (0, .002, 0), q + nn * .020 + (0, .002, .066), q + (0, 0, .084)], .0115, 'x', 10))
            D.append((V(h), c.get('m_poignee', 'peinture')))
            if n == 'doorfront' and s > 0:
                D.append(pastille(B, 'c', z - .118, y - .004, [(.011, -.002), (.011, .002), (0, .002)], 'chrome', 12))
    # rétroviseurs : coque peinte, pied noir, clignotant
    x, y, z = c['retro']
    for s in (1, -1):
        D = P('doorfront' + ('l' if s > 0 else 'r'))
        D.append((coussin((s * (x + .090), y + .058, z + .020), (.106, .072, .066), 3.0, 22, 12), c.get('m_retro', 'peinture')))
        D.append((coussin((s * (x + .088), y + .054, z - .012), (.103, .068, .040), 3.4, 22, 10), 'noir'))
        D.append((solide(barre((s * (x - .035), y - .030, z + .010), (s * (x + .060), y + .012, z + .012), (0, 0, 1), .050, .050)), 'noir'))
        if c.get('retro_cligno'):
            P('&cligno_' + ('g' if s > 0 else 'd')).append((coussin((s * (x + .120), y + .052, z + .074), (.060, .008, .014), 2.6, 14, 6), 'cligno'))
        g = [(s * (x + .088) + .082 * a, y + .055 + .050 * b, z - .0535) for a, b in arrondi([(-1, -1), (1, -1), (1, 1), (-1, 1)], .55, 5)]
        D.append((oriente([g], 'dos'), 'miroir'))
        o_ = (s * (x + .088), y + .055, z - .055)
        c['cotes']['g' if s > 0 else 'd'] = dict(o=[round(v * S, 4) for v in o_], x=[-1., 0., 0.], y=[0., 1., 0.], f=[round(v * S, 4) for px, py, _ in g for v in (-(px - o_[0]), py - o_[1])])
    # essuie-glaces, couchés au bas du pare-brise, et grille d'auvent
    yb = float(B.haut(c['capot'])) + .035
    for x0, x1, dy in ((.46, -.10, .035), (-.02, -.54, .05)):
        L = []
        for k in np.linspace(0, 1, 6):
            x_ = x0 + (x1 - x0) * k
            q = G.p(*G.face(abs(x_), yb + dy * k + .01))
            L.append((x_, float(q[1]) + .012, float(q[2]) + .012))
        P('caisse').append((solide(tube(L, .007, 'noir', 6)), 'noir'))
        P('caisse').append((solide(tube([(L[0][0] + .02, L[0][1] - .03, L[0][2] + .03), L[2], L[3]], .009, 'noir', 6)), 'noir'))
    # joints de vitres du pavillon : une baguette au bas des glaces
    if c.get('jonc_vitre'):
        bz = c['bas_vitre']
        P('caisse').append(deux_cotes(jonc(G, 'c', bz, .012, .005, c['jonc_vitre'], .12)))
    # essuie-glace arrière, troisième feu stop
    ye = c['lunette_y'] + .035
    L = [tuple(sur(G, 'd', u, v, .012)[0]) for u, v in ((0, ye - .01), (-.10, ye + .012), (-.24, ye + .030), (-.34, ye + .034))]
    P('trunk').append((solide(tube(L, .007, 'noir', 6)), 'noir'))
    P('trunk').append(pastille(G, 'd', 0, ye - .012, [(.024, -.004), (.022, .014), (.014, .020), (0, .020)], 'noir', 16))
    # plaques
    for z_, y_, dos in ((0, c['plaque'][0], False), (0, c['plaque'][1], True)):
        q = B.p(*B.face(.2, y_, dos))
        k = -1 if dos else 1
        n_ = 'trunk' if dos and c.get('plaque_hayon') else 'caisse'
        P(n_).append((solide(boite(-.268, y_ - .060, q[2] - .012, .268, y_ + .060, q[2] + k * .014 + .012, 'noir', .006)), 'noir'))
        zp = q[2] + k * .026
        for x0, x1, m in ((-.255, .255, 'plaque'), (-.255, -.222, 'bleu'), (.222, .255, 'bleu')):
            e = zp + k * (.002 + .001 * (m == 'bleu'))
            P(n_).append((oriente([[(x0, y_ - .050, e), (x1, y_ - .050, e), (x1, y_ + .050, e), (x0, y_ + .050, e)]], 'dos' if dos else 'nez'), m))
        if dos:
            for u in (-.10, .10):
                P(n_).append((solide(boite(u - .022, y_ + .064, q[2] - .022, u + .022, y_ + .074, q[2] - .004, 'x', .003)), 'blanc'))
        c['cotes']['plaque_' + ('ar' if dos else 'av')] = [0, y_, float(zp + k * .004)]
    # rétroviseur intérieur
    yi = float(G.haut(G.avant(1))) - .105
    zi = float(G.p(*G.face(0, yi + .03))[2]) - .09
    P('caisse').append((coussin((0, yi, zi + .014), (.125, .036, .018), 3.2, 18, 8), 'noir'))
    P('caisse').append((solide(cyl((0, yi + .02, zi + .02), (0, yi + .075, zi + .05), .009, 'noir', 8)), 'noir'))
    g = [(.114 * a, yi + .028 * b, zi - .0045) for a, b in arrondi([(-1, -1), (1, -1), (1, 1), (-1, 1)], .5, 4)]
    P('caisse').append((oriente([g], 'dos'), 'miroir'))
    c['cotes']['c'] = dict(o=[0, round(yi * S, 4), round((zi - .0055) * S, 4)], x=[-1., 0., 0.], y=[0., 1., 0.], f=[round(v * S, 4) for px, py, _ in g for v in (-px, py - yi)])
    # antenne, trappe à essence (à droite), pot, bavettes
    zt = float(G.arriere(1)) + c.get('antenne', .16)
    yt = float(G.haut(zt)) + c['toit'] * .6
    P('caisse').append((solide(tour((0, yt - .004, zt), (0, 1, -.35), [(.022, -.01), (.020, .010), (.008, .026), (0, .028)], 'x', 14)), 'noir'))
    P('caisse').append((solide(cyl((0, yt + .01, zt), (0, yt + .20, zt - .17), .0045, 'noir', 6)), 'noir'))
    tz, ty, tr = c.get('trappe', (-.17, .80, .072))
    q = jonc(B, 'c', [(tz + tr * math.cos(a), ty + tr * math.sin(a)) for a in np.linspace(0, 2 * math.pi, 25)], .005, .0012, 'noir', 9)
    P('caisse').append((miroir(q[0]), 'noir'))
    P('caisse').append((solide(tour((-.48, .24, -c['ar'] + .06), (0, 0, -1), [(.0, .02), (.024, .02), (.026, .07), (.030, .07), (.030, -.12)], 'chrome', 16)), 'chrome'))


PEINTURES = {'rouge': ('Rouge flamme', (.42, .012, .016)), 'bleu': ('Bleu iron', (.02, .075, .20)), 'gris': ('Gris titanium', (.16, .165, .175)), 'blanc': ('Blanc glacier', (.80, .80, .79)), 'noir': ('Noir étoilé', (.012, .012, .015))}


def ouvrants(c, porte_av, porte_ar, coffre, jour, montant, coffre_haut, lunette, pare, triangle=None, custode=None, haut_porte=None, tour_lunette=None):
    """Portes, vitrages et hayon. jour : contour des glaces d'un seul tenant (z, y) ; montant : (z en bas, z en haut, largeur) du pied milieu ; triangle, custode : z de la petite glace avant et du montant arrière."""
    J = .0065
    yb, yh = min(p[1] for p in jour), max(p[1] for p in jour)
    zb, zh, l = montant
    lig = lambda d: ((zb + d, yb), (zh + d, yh))
    c['r_caisse'] = c.get('r_avant', []) + [('c', porte_av, 'doorfront|peinture'), ('c', trait(porte_av, J), 'noir'), ('c', porte_ar, 'doorrear|peinture'), ('c', trait(porte_ar, J), 'noir')] \
        + [('d', coffre, 'trunk|peinture'), ('d', trait(coffre[1:-1], J), 'noir')] + c.get('r_apres', [])
    H_ = haut_porte or [(jour[0][0] + .03, yb - .06), *[(z + (.028 if z > zh else -.028), y + .030) for z, y in jour[1:-1]], (jour[-1][0] - .02, yb - .06)]
    r = [('c', coupe(H_, *lig(0), 'av'), 'doorfront|peinture'), ('c', coupe(H_, *lig(0), 'ar'), 'doorrear|peinture'), ('d', coffre_haut, 'trunk|peinture')]
    cadre = grossi(arrondi(jour, .07, 5), .013)
    r += [('c', coupe(cadre, *lig(0), 'av'), 'doorfront|noir'), ('c', coupe(cadre, *lig(0), 'ar'), 'doorrear|noir')]
    J2 = arrondi(jour, .07, 5)
    av, ar = coupe(J2, *lig(l / 2), 'av'), coupe(J2, *lig(-l / 2), 'ar')
    if triangle:
        a, b = ((triangle[0], yb), (triangle[1], yh))
        r += [('c', coupe(av, a, b, 'av'), 'doorfront|vitre')]
        av = coupe(av, (a[0] - .030, a[1]), (b[0] - .030, b[1]), 'ar')
    if custode:
        a, b = ((custode[0], yb), (custode[1], yh))
        r += [('c', coupe(ar, a, b, 'ar'), 'doorrear|vitre')]
        ar = coupe(ar, (a[0] + custode[2], a[1]), (b[0] + custode[2], b[1]), 'av')
    r += [('c', av, 'doorfront|vitre'), ('c', ar, 'doorrear|vitre')]
    r += [('d', tour_lunette or grossi(lunette, .02), 'trunk|noir'), ('d', lunette, 'trunk|vitre'), ('f', grossi(pare, .022), 'noir'), ('f', pare, 'vitre')]
    c['r_pavillon'] = r
    c['lunette_y'] = min(p[1] for p in lunette)
    c['bas_vitre'] = [p for p in sorted([jour[0], jour[-1]])]


def feu(vue, pts, m, r=.03, bord=.007):
    """Optique et son joint noir."""
    p = arrondi(pts, r)
    return ([(vue, grossi(p, bord), 'noir')] if bord else []) + [(vue, p, m)]


def pare_chocs(y0, y1, z_av, z_ar, w=.006):
    """Joint entre l'aile et le bouclier, avant et arrière."""
    return [('c', trait([(z_av, y0), (z_av + .02, y1), (z_av + .14, y1 + .02)], w), 'noir'), ('c', trait([(z_ar, y0), (z_ar - .03, y1), (z_ar - .15, y1 + .02)], w), 'noir')]


def logo(P, B, y, dos, a, n, socle=None):
    p, nn = sur(B, 'd' if dos else 'f', 0, y)
    e2 = np.cross(nn, (1, 0, 0))
    e2 = e2 if e2[1] > 0 else -e2
    if socle:
        q = np.array(p) + nn * .002
        P(n).append((solide(barre(q - e2 * a * 1.75, q + e2 * a * 1.75, nn, a * 1.9, .012)), socle))
    P(n).append((losange(np.array(p) + nn * (.009 if socle else .002), (1, 0, 0), e2, nn, a, a * 1.33, .012), 'chrome'))


def lames(P, B, y0, y1, n, l, m='plastique', vue='f', x0=0., h=.010, e=.010):
    """Barrettes horizontales d'une calandre ; l(y) : demi-largeur."""
    for k in range(n):
        y = y0 + (y1 - y0) * (k + .5) / n
        x = l(y)
        P('caisse').append(jonc(B, vue, [(-x, y), (x, y)], h, e, m, .09) if x0 == 0 else deux_cotes(jonc(B, vue, [(x0, y), (x, y)], h, e, m, .07)))


# ------------------------------------------------------------------ Clio 2 (phase 2, 2001)
def facade2(C_, a, b, n, yt, zt, fw):
    for q in (-1, 1):
        grille_air(C_, q * .056, yt - .052, zt - .064, .100, .062, 'gris')
    touches(C_, b, .10, n, .19, 5, 'noir', 2)
    C_.append((solide(barre(b(-.09, .26), b(.09, .26), n, .050, .010)), 'laque'))      # autoradio
    for k in range(6):
        C_.append((solide(barre(b(-.075 + k * .03 - .010, .285), b(-.075 + k * .03 + .010, .285), n, .008, .014)), 'gris'))
    bouton(C_, b(.078, .24), n, .009, 'gris', 'noir', .012)
    for k in (-1, 0, 1):
        bouton(C_, b(k * .066, .56), n, .024, 'noir', 'gris')


def plus2(c, B, G, P):
    K = P('caisse')
    logo(P, B, .625, False, .036, 'caisse')
    logo(P, B, .853, True, .036, 'trunk')
    for q in texte(B, 'Clio', -.34, .655, .030, .020, .030, .006):
        P('trunk').append(q)
    # nid d'abeille des deux ouïes
    lames(P, B, .580, .668, 4, lambda y: .355, 'plastique', 'f', .075, .007, .008)
    for k in range(9):
        x = .095 + k * .031
        K.append(deux_cotes(jonc(B, 'f', [(x, .580), (x, .662)], .005, .007, 'plastique', .05)))
    lames(P, B, .270, .400, 4, lambda y: .44, 'bordure')
    # baguettes de caisse et de bouclier
    K.append(deux_cotes(jonc(B, 'sf', [(.30, .500), (1.13, .515)], .060, .012, 'bordure')))
    K.append(deux_cotes(jonc(B, 'sd', [(0, .525), (.86, .535)], .080, .014, 'bordure')))
    for z0, z1, d in ((1.10, 2.03, 'doorfront'), (.46, 1.00, 'doorrear')):
        q, m = jonc(B, 'c', [(z0, .500), (z1, .490)], .056, .011, 'bordure', .12)
        P(d + 'l').append((q, m)); P(d + 'r').append((miroir(q), m))
    for s_, y, r in ((.585, .635, .056), (.735, .650, .050)):
        for q, m in optique(B, 'sf', s_, y, r):
            P(LUMIERES[m] if m in LUMIERES else 'caisse').append((deux(q), m))
    for q, m in optique(B, 'f', .585, .335, .040, 'jour', 'noir'):
        P(LUMIERES[m] if m in LUMIERES else 'caisse').append((deux(q), m))
    for q, m in optique(B, 'sd', .665, .725, .044, 'recul'):
        P(LUMIERES[m] if m in LUMIERES else 'caisse').append((deux(q), m))
    for i, g in ((1, '_g'), (-1, '_d')):
        q = coussin(tuple(sur(B, 'c', 2.20, .775)[0]), (.008, .012, .024), 2.4, 12, 6)
        P('&cligno' + g).append((q if i > 0 else miroir(q), 'cligno'))


c2 = dict(
    mats={'plastique': (.075, .077, .083), 'siege': (.23, .225, .21), 'tissu': (.30, .295, .275), 'garniture': (.24, .235, .22)},
    ecran=(.215, .125), wb=2.472, ar=.55, arche=.330, capot=2.24, bombe=.052, toit=.030, aile=.016, plaque=(.485, .735), plaque_hayon=True, trappe=(-.16, .80, .075), poignee_ovale=True, m_poignee='noir', m_retro='noir', antenne=.12,
    caisse=dict(bas=[(-.55, .30), (-.3, .20), (.4, .165), (2.1, .165), (2.8, .19), (3.22, .24)],
                haut=[(-.55, .895), (-.2, .915), (.8, .905), (1.8, .89), (2.25, .878), (2.7, .822), (3.0, .748), (3.15, .700), (3.22, .680)],
                avant=[(0, 3.13), (.12, 3.20), (.35, 3.225), (.58, 3.200), (.75, 3.150), (.90, 3.075), (1, 2.99)],
                arriere=[(0, -.46), (.15, -.545), (.38, -.555), (.50, -.545), (.56, -.505), (.80, -.475), (1, -.440)],
                large=[(0, .74), (.1, .79), (.35, .818), (.6, .812), (.82, .795), (.93, .775), (1, .735)], pav=.60, par=.30, na=2.8, nr=3.0, galbe=.055, zm=1.15),
    pavillon=dict(bas=[(-.55, .892), (-.2, .912), (.8, .902), (1.8, .887), (2.25, .875), (2.5, .858)],
                  haut=[(-.4, 1.285), (-.1, 1.340), (.4, 1.382), (.9, 1.39), (1.3, 1.372), (1.65, 1.335)],
                  avant=[(0, 2.36), (.5, 1.97), (.88, 1.68), (.96, 1.615), (1, 1.545)], arriere=[(0, -.455), (.4, -.375), (.8, -.275), (.93, -.235), (1, -.17)],
                  large=[(0, .722), (.4, .68), (.8, .608), (.93, .57), (1, .515)], pav=.50, par=.26, na=2.9, nr=3.0, galbe=.055, zm=.85),
    r_avant=[('f', arrondi([(.065, .575), (.355, .560), (.395, .675), (.070, .668)], .016), 'noir'),
             ('f', mil([(0, .255), (.46, .255), (.47, .415), (0, .415)], .025), 'noir'), ('f', cercle((.585, .335), .062, 24), 'noir'),
             ('f', mil([(0, .19), (.60, .19), (.62, .225), (0, .225)], .01), 'bordure'),
             *feu('sf', [(.415, .565), (.62, .548), (.84, .585), (1.00, .690), (1.085, .815), (.93, .802), (.70, .752), (.50, .690), (.425, .640)], 'optique', .040),
             *feu('sf', [(.83, .655), (.93, .700), (1.03, .790), (.90, .772)], 'cligno_b', .015, 0),
             ('sf', trait([(.665, .565), (.675, .745)], .005), 'noir'), *pare_chocs(.46, .55, 2.80, -.33)],
    r_apres=[*feu('sd', [(.560, .585), (.80, .570), (.90, .620), (.875, .800), (.800, .905), (.640, .905), (.590, .760)], 'feu', .035),
             *feu('sd', [(.640, .800), (.815, .795), (.770, .870), (.660, .872)], 'cligno_b', .015, 0), ('d', mil([(0, .30), (.52, .30), (.46, .235), (0, .235)], .02), 'noir')],
    poignees=[(1.23, .765, 'doorfront'), (.30, .775, 'doorrear')], retro=(.765, .925, 1.90),
    hab=dict(z=1.80, y=.875, w=.66, x=.34, m='plastique', bas='siege', m_porte='siege', bandeau='alu', aer=(-.55, .57), cercle_aer='gris', facade=.120, m_facade='plastique', m_ecran='plastique', marge=.020, siege=1.04, volant=(.34, .835, 1.52), branche='noir', cercles='gris', facade_plus=facade2), plus=plus2)
ouvrants(c2, porte_av=arrondi([(2.00, .88), (2.09, .74), (2.08, .46), (1.98, .255), (1.12, .245), (1.035, .37), (1.025, .885)], [0, .1, .1, .1, .06, .06, 0]),
         porte_ar=arrondi([(1.015, .885), (1.025, .37), (.98, .245), (.60, .25), (.41, .44), (.29, .63), (.12, .76), (.05, .895)], [0, .06, .06, .1, .1, .1, .08, 0]),
         coffre=[(0, .580), (.50, .580), (.545, .60), (.575, .75), (.625, .90), (0, .91)],
         jour=[(2.03, .915), (1.86, 1.045), (1.58, 1.262), (1.38, 1.312), (.95, 1.325), (.50, 1.315), (.20, 1.220), (.10, 1.090), (.075, .930)], montant=(1.055, 1.075, .085),
         coffre_haut=[(0, .88), (.675, .88), (.585, 1.285), (0, 1.33)], lunette=mil([(0, .925), (.600, .925), (.590, .980), (.500, 1.225), (0, 1.262)], .05),
         tour_lunette=mil([(0, .890), (.665, .890), (.660, .960), (.560, 1.262), (0, 1.302)], .03), pare=mil([(0, .925), (.635, .925), (.52, 1.285), (0, 1.308)], .05))


# ------------------------------------------------------------------ Clio 3 (2005)
def facade3(C_, a, b, n, yt, zt, fw):
    C_.append((solide(tour(a(0, .45), (0, 0, -1), [(.052, -.01), (.052, .006), (.046, .010), (.044, .002)], 'x', 40)), 'gris'))
    C_[-1] = ([[(x * 2.05, y, z) for x, y, z in f] for f in C_[-1][0]], 'gris')
    for q in (-1, 1):
        grille_air(C_, q * .044, yt - .056, zt - .064, .066, .058, 'noir', .003)
    C_.append((solide(tour(a(0, .45), (0, 0, -1), [(.014, 0), (.014, .010), (0, .012)], 'x', 18)), 'laque'))
    bouton(C_, b(-.075, .13), n, .020, 'noir', 'gris')
    bouton(C_, b(.075, .13), n, .020, 'noir', 'gris')
    C_.append((solide(tour(b(0, .10), n, [(.028, -.004), (.028, .006), (.023, .007), (.022, .003), (0, .003)], 'x', 28)), 'chrome'))
    C_.append((solide(barre(b(-.016, .10), b(.016, .10), n, .018, .010)), 'cadran'))
    C_.append((solide(barre(b(-.092, .37), b(.092, .37), n, .058, .008)), 'laque'))
    for k in range(7):
        C_.append((solide(barre(b(-.078 + k * .026 - .009, .41), b(-.078 + k * .026 + .009, .41), n, .010, .013)), 'gris'))
    C_.append((solide(tour(b(-.055, .62), n, [(.016, -.002), (.015, .006), (0, .007)], 'x', 20)), 'rouge'))


def plus3(c, B, G, P):
    K = P('caisse')
    logo(P, B, .640, False, .044, 'caisse', 'laque')
    logo(P, B, .872, True, .044, 'trunk')
    for q in texte(B, 'CLIO', 0, .775, .034, .034, .056, .007):
        P('trunk').append(q)
    lames(P, B, .588, .680, 4, lambda y: .455 - (y - .588) * .15, 'plastique', 'f', .098, .009, .009)
    lames(P, B, .262, .432, 6, lambda y: .50, 'plastique', h=.012, e=.012)
    K.append(jonc(B, 'f', [(-.63, .470), (.63, .470)], .040, .012, 'bordure', .08))
    K.append(jonc(B, 'f', [(-.70, .205), (.70, .205)], .046, .012, 'bordure', .08))
    K.append(deux_cotes(jonc(B, 'sd', [(.55, .600), (.88, .610)], .042, .013, 'bordure')))
    for z0, z1, d in ((1.13, 2.02, 'doorfront'), (.50, 1.03, 'doorrear')):
        q, m = jonc(B, 'c', [(z0, .545), (z1, .520)], .038, .011, 'bordure', .12)
        P(d + 'l').append((q, m)); P(d + 'r').append((miroir(q), m))
    for s_, y, r in ((.690, .665, .062), (.860, .735, .054)):
        for q, m in optique(B, 'sf', s_, y, r):
            P(LUMIERES[m] if m in LUMIERES else 'caisse').append((deux(q), m))
    for q, m in optique(B, 'f', .590, .345, .046, 'jour'):
        P(LUMIERES[m] if m in LUMIERES else 'caisse').append((deux(q), m))
    for q, m in optique(B, 'sd', .755, .800, .042, 'recul'):
        P(LUMIERES[m] if m in LUMIERES else 'caisse').append((deux(q), m))
    for i, g in ((1, '_g'), (-1, '_d')):
        q = coussin(tuple(sur(B, 'c', 2.31, .800)[0]), (.007, .010, .024), 2.4, 12, 6)
        P('&cligno' + g).append((q if i > 0 else miroir(q), 'cligno'))


def epaule(yl, h, e=.022):
    """Arête de flanc : yl(z) sa hauteur, h son relief."""
    return lambda z, y: h * math.exp(-((y - yl(z)) / e) ** 2)


c3 = dict(
    mats={'plastique': (.055, .056, .060), 'siege': (.045, .046, .050), 'tissu': (.095, .097, .105), 'garniture': (.10, .10, .105)},
    ecran=(.225, .130), wb=2.575, ar=.58, arche=.342, capot=2.33, bombe=.060, toit=.030, aile=.022, plaque=(.545, .525), trappe=(-.17, .86, .075), m_poignee='chrome', galbe_portes=epaule(lambda z: .84 + .03 * (1 - z / 2.5), .006, .05), antenne=.10,
    caisse=dict(bas=[(-.58, .30), (-.3, .20), (.4, .165), (2.2, .165), (2.95, .185), (3.41, .22)],
                haut=[(-.58, .985), (-.2, .995), (.8, .970), (1.9, .945), (2.35, .93), (2.8, .880), (3.1, .812), (3.3, .748), (3.41, .715)],
                avant=[(0, 3.32), (.12, 3.385), (.35, 3.405), (.58, 3.390), (.78, 3.340), (.92, 3.265), (1, 3.17)],
                arriere=[(0, -.48), (.15, -.565), (.35, -.58), (.50, -.570), (.56, -.535), (.85, -.500), (1, -.470)],
                large=[(0, .765), (.1, .82), (.32, .848), (.6, .846), (.82, .832), (.93, .81), (1, .770)], pav=.62, par=.36, na=2.8, nr=2.8, galbe=.050, zm=1.15),
    pavillon=dict(bas=[(-.58, .982), (-.2, .992), (.8, .967), (1.9, .942), (2.35, .927), (2.6, .905)],
                  haut=[(-.4, 1.365), (-.1, 1.420), (.4, 1.462), (.95, 1.470), (1.4, 1.446), (1.75, 1.400)],
                  avant=[(0, 2.50), (.5, 2.08), (.88, 1.775), (.96, 1.70), (1, 1.63)], arriere=[(0, -.485), (.4, -.42), (.8, -.335), (.93, -.295), (1, -.23)],
                  large=[(0, .756), (.4, .712), (.8, .632), (.93, .59), (1, .535)], pav=.52, par=.30, na=2.9, nr=2.7, galbe=.060, zm=.95),
    r_avant=[('f', arrondi([(.090, .580), (.445, .575), (.470, .610), (.420, .688), (.110, .682)], .020), 'noir'),
             ('f', mil([(0, .245), (.62, .245), (.685, .33), (.655, .455), (0, .455)], .035), 'noir'),
             *feu('sf', [(.495, .575), (.66, .560), (.88, .625), (1.08, .755), (1.215, .880), (1.02, .862), (.78, .795), (.575, .700)], 'optique', .035),
             *feu('sf', [(.97, .725), (1.07, .785), (1.165, .858), (1.02, .840)], 'cligno_b', .015, 0), ('sf', trait([(.775, .605), (.760, .775)], .005), 'gris'), *pare_chocs(.46, .60, 2.93, -.33)],
    r_apres=[*feu('sd', [(.590, .655), (.690, .660), (.860, .735), (.985, .860), (.990, .975), (.80, .975), (.640, .860)], 'feu', .035),
             *feu('sd', [(.790, .880), (.930, .885), (.945, .945), (.815, .945)], 'cligno_b', .012, 0), ('d', mil([(0, .455), (.31, .455), (.34, .595), (0, .595)], .02), 'peinture'), ('d', trait([(0, .455), (.31, .455), (.34, .595)], .006), 'noir'),
             ('d', mil([(0, .285), (.60, .285), (.52, .235), (0, .235)], .02), 'noir')],
    poignees=[(1.28, .80, 'doorfront'), (.30, .825, 'doorrear')], retro=(.80, .985, 2.00), retro_cligno=False,
    hab=dict(z=1.88, y=.93, w=.69, x=.35, m='plastique', bandeau='alu', aer=(-.58, .60), aer_rond=True, cercle_aer='gris', facade=.130, m_facade='plastique', m_ecran='plastique', marge=.024, volant=(.35, .885, 1.60), branche='noir', cercle_moyeu=True, facade_plus=facade3), plus=plus3)
ouvrants(c3, porte_av=arrondi([(2.10, .95), (2.18, .80), (2.17, .48), (2.06, .265), (1.17, .255), (1.085, .39), (1.075, .955)], [0, .1, .1, .1, .06, .06, 0]),
         porte_ar=arrondi([(1.065, .955), (1.075, .39), (1.03, .255), (.62, .26), (.42, .46), (.30, .66), (.13, .82), (.06, .985)], [0, .06, .06, .1, .1, .1, .08, 0]),
         coffre=[(0, .655), (.52, .655), (.575, .70), (.600, .85), (.640, .985), (0, .99)],
         jour=[(2.18, .975), (1.96, 1.130), (1.64, 1.345), (1.42, 1.388), (1.00, 1.400), (.52, 1.375), (.20, 1.270), (.085, 1.140), (.075, 1.010)], montant=(1.105, 1.130, .100), triangle=(1.985, 1.90),
         coffre_haut=[(0, .97), (.70, .97), (.600, 1.36), (0, 1.41)], lunette=mil([(0, 1.015), (.60, 1.030), (.605, 1.085), (.510, 1.300), (0, 1.338)], .05),
         tour_lunette=mil([(0, .985), (.665, 1.000), (.665, 1.080), (.565, 1.335), (0, 1.378)], .03), pare=mil([(0, .985), (.665, .985), (.545, 1.352), (0, 1.375)], .05))


# ------------------------------------------------------------------ Clio 4 (2012)
def creux_portes(yc, prof, z0=.35, z1=2.15, plus=None):
    """Flancs creusés au-dessus du bas de caisse, comme sur les Clio récentes."""
    def f(z, y):
        k = min(1, max(0, (z - z0) / .35)) * min(1, max(0, (z1 - z) / .35))
        return -prof * k * math.exp(-((y - yc - .05 * (1.3 - z)) / .11) ** 2) + (plus(z, y) if plus else 0)
    return f


def facade4(C_, a, b, n, yt, zt, fw):
    for q in (-1, 1):
        grille_air(C_, q * .058, yt - .066, zt - .064, .104, .040, 'laque', .004, 3)
    touches(C_, b, .06, n, .16, 4, 'laque')
    for k in (-1, 0, 1):
        bouton(C_, b(k * .074, .30), n, .026, 'noir', 'chrome')
    C_.append((solide(barre(b(-.10, .60), b(.10, .60), n, .060, .006)), 'noir'))


def becquet(P, G, c, a=.055, l=.47, m='peinture'):
    """Aileron pris dans le haut du hayon, galbé vers les côtés, avec son feu."""
    z, y = float(G.arriere(.95)), float(G.haut(-.35)) + c['toit'] * .4
    U = np.linspace(-l, l, 15)
    k = lambda x: 1 - .55 * (abs(x) / l) ** 3
    h = lambda x: y - .055 * (x / l) ** 2
    pr = [(.012, .16), (.018, .02), (.006, -a * .75), (-.006, -a), (-.022, -a * .92), (-.030, .02), (-.040, .10)]
    F = nappe(lambda x, i: (x, h(x) + pr[int(i)][0], z + (pr[int(i)][1] if pr[int(i)][1] > 0 else pr[int(i)][1] * k(x)) + .05 * (x / l) ** 2), U, range(len(pr)))
    P('trunk').append(([f if np.cross(np.subtract(f[1], f[0]), np.subtract(f[2], f[0])) @ (np.mean(f, 0) - np.array([np.mean(f, 0)[0], h(np.mean(f, 0)[0]) - .008, z + .03])) > 0 else f[::-1] for f in F], m))
    P('&stop').append((solide(boite(-.15, y - .034, z - .012, .15, y - .020, z + .01, 'x', .003)), 'stop'))


def plus4(c, B, G, P):
    K = P('caisse')
    logo(P, B, .635, False, .070, 'caisse', 'laque')
    logo(P, B, .872, True, .056, 'trunk')
    for q in texte(B, 'CLIO', 0, .765, .030, .036, .060, .007):
        P('trunk').append(q)
    P('trunk').append(jonc(B, 'd', [(-.50, .652), (.50, .652)], .022, .010, 'chrome', .08))
    K.append(deux_cotes(jonc(B, 'sf', [(.115, .672), (.42, .690)], .013, .008, 'chrome')))          # filets de la calandre
    P('&jour').append(deux_cotes(jonc(B, 'sf', [(.36, .640), (.49, .652)], .022, .005, 'jour')))
    lames(P, B, .285, .445, 5, lambda y: .60 - (.445 - y) * .1, 'plastique', h=.013, e=.012)
    for s_, y, r in ((.700, .668, .056), (.850, .720, .048)):
        for q, m in optique(B, 'sf', s_, y, r):
            P(LUMIERES[m] if m in LUMIERES else 'caisse').append((deux(q), m))
    K.append(deux_cotes(jonc(B, 'sf', [(.56, .725), (.76, .775), (1.00, .840)], .020, .004, 'chrome')))   # paupière claire
    for q, m in optique(B, 'f', .625, .355, .046, 'jour'):
        P(LUMIERES[m] if m in LUMIERES else 'caisse').append((deux(q), m))
    becquet(P, G, c)
    q, m = jonc(B, 'c', [(1.10, .325), (2.00, .272)], .010, .009, 'chrome', .12)
    P('doorfrontl').append((q, m)); P('doorfrontr').append((miroir(q), m))
    q, m = jonc(B, 'c', [(.72, .365), (1.045, .330)], .022, .009, 'chrome', .12)
    P('doorrearl').append((q, m)); P('doorrearr').append((miroir(q), m))
    # poignée arrière cachée dans le montant
    for s in (1, -1):
        q = solide(tube([sur(G, 'c', .30, 1.13, .010)[0], sur(G, 'c', .325, 1.165, .020)[0], sur(G, 'c', .335, 1.215, .010)[0]], .012, 'x', 8))
        P('doorrear' + ('l' if s > 0 else 'r')).append((q if s > 0 else miroir(q), 'laque'))
    # nervures du bouclier arrière noir
    lames(P, B, .245, .40, 4, lambda y: .56 - (y - .245) * .4, 'bordure', 'd', .30, .010, .010)


c4 = dict(
    mats={'plastique': (.050, .051, .055), 'siege': (.040, .041, .045), 'tissu': (.24, .020, .022), 'garniture': (.085, .086, .09)},
    ecran=(.245, .150), wb=2.589, ar=.62, arche=.352, capot=2.36, bombe=.056, toit=.026, aile=.026, aile_ar=.036, plaque=(.355, .435), trappe=(-.19, .84, .072),
    galbe_portes=creux_portes(.45, .030, plus=epaule(lambda z: .80 + .10 * max(0, 1 - z / 1.2) ** 2, .010, .045)), retro_cligno=True, antenne=.09,
    caisse=dict(bas=[(-.62, .28), (-.3, .20), (.4, .160), (2.2, .160), (2.95, .175), (3.44, .20)],
                haut=[(-.62, 1.000), (-.2, 1.015), (.8, .975), (1.9, .930), (2.38, .918), (2.8, .885), (3.1, .830), (3.32, .765), (3.44, .725)],
                avant=[(0, 3.355), (.12, 3.415), (.35, 3.440), (.58, 3.435), (.78, 3.395), (.92, 3.325), (1, 3.23)],
                arriere=[(0, -.52), (.15, -.605), (.35, -.62), (.50, -.605), (.56, -.570), (.85, -.525), (1, -.495)],
                large=[(0, .785), (.1, .842), (.32, .866), (.6, .858), (.82, .836), (.93, .808), (1, .765)], pav=.56, par=.40, na=3.0, nr=2.7, galbe=.055, zm=1.15),
    pavillon=dict(bas=[(-.62, .997), (-.2, 1.012), (.8, .972), (1.9, .927), (2.38, .915), (2.65, .893)],
                  haut=[(-.45, 1.330), (-.1, 1.382), (.4, 1.418), (.95, 1.424), (1.4, 1.402), (1.75, 1.360)],
                  avant=[(0, 2.54), (.5, 2.10), (.88, 1.79), (.96, 1.71), (1, 1.63)], arriere=[(0, -.505), (.4, -.42), (.8, -.325), (.93, -.285), (1, -.21)],
                  large=[(0, .752), (.4, .690), (.8, .598), (.93, .556), (1, .500)], pav=.55, par=.34, na=2.9, nr=2.6, galbe=.085, zm=1.00),
    r_avant=[('sf', arrondi([(0, .500), (.075, .508), (.135, .590), (.36, .612), (.56, .600), (.62, .700), (.30, .715), (0, .720)], [0, .02, .02, .02, .02, .02, .02, 0]), 'laque'),
             ('f', mil([(0, .262), (.60, .262), (.690, .335), (.655, .465), (.30, .480), (0, .480)], .035), 'noir'), ('f', mil([(0, .16), (.72, .16), (.74, .215), (0, .215)], .01), 'bordure'),
             *feu('sf', [(.505, .610), (.70, .585), (.92, .655), (1.10, .770), (1.205, .885), (1.00, .858), (.74, .790), (.55, .735)], 'optique', .030),
             ('sf', arrondi([(.515, .600), (.70, .580), (.92, .650), (1.06, .745), (.90, .712), (.70, .628), (.56, .628)], .012), 'laque'),
             *feu('sf', [(.98, .745), (1.06, .790), (1.155, .865), (1.02, .842)], 'cligno_b', .012, 0), *pare_chocs(.48, .62, 2.96, -.37)],
    r_apres=[*feu('sd', [(.365, .730), (.62, .705), (.90, .700), (1.075, .800), (1.120, .885), (.86, .885), (.52, .868), (.395, .825)], 'feu', .022),
             *feu('sd', [(.44, .765), (.60, .755), (.60, .805), (.47, .812)], 'recul', .010, .004), *feu('sd', [(.72, .765), (.88, .762), (.97, .825), (.74, .822)], 'cligno_b', .012, .004), ('sd', trait([(.655, .715), (.665, .880)], .006), 'noir'),
             ('sd', trait([(.42, .725), (.64, .698), (.92, .692)], .012), 'laque'),
             ('d', mil([(0, .225), (.70, .225), (.60, .40), (.42, .505), (0, .505)], .03), 'noir'), ('d', arrondi([(.63, .30), (.735, .30), (.715, .345), (.62, .345)], .008), 'feu')],
    poignees=[(1.29, .80, 'doorfront')], retro=(.805, .960, 2.03), jonc_vitre=None,
    hab=dict(z=1.90, y=.915, w=.69, x=.35, m='plastique', bandeau='laque', aer=(-.58, .60), aer_rond=True, facade=.135, m_facade='laque', m_ecran='laque', marge=.022, filet='chrome', volant=(.35, .870, 1.61), branche='laque', meplat=.10, facade_plus=facade4), plus=plus4)
ouvrants(c4, porte_av=arrondi([(2.12, .93), (2.20, .78), (2.19, .46), (2.08, .245), (1.17, .240), (1.085, .37), (1.075, .965)], [0, .1, .1, .1, .06, .06, 0]),
         porte_ar=arrondi([(1.065, .965), (1.075, .37), (1.03, .240), (.62, .25), (.43, .46), (.31, .66), (.17, .82), (.12, 1.005)], [0, .06, .06, .1, .1, .1, .08, 0]),
         coffre=[(0, .640), (.52, .640), (.610, .70), (.640, .85), (.640, 1.00), (0, 1.01)],
         jour=[(2.23, .955), (1.99, 1.105), (1.64, 1.300), (1.42, 1.338), (1.00, 1.350), (.55, 1.322), (.27, 1.245), (.135, 1.135), (.190, 1.060)], montant=(1.110, 1.135, .100), triangle=(2.005, 1.91), custode=(.335, .335, .085),
         coffre_haut=[(0, .985), (.68, .985), (.545, 1.325), (0, 1.365)], lunette=mil([(0, 1.040), (.44, 1.052), (.565, 1.105), (.480, 1.255), (0, 1.285)], .05),
         tour_lunette=mil([(0, 1.012), (.46, 1.022), (.655, 1.100), (.560, 1.290), (0, 1.325)], .02), pare=mil([(0, .970), (.665, .970), (.525, 1.305), (0, 1.328)], .05))
c4['r_caisse'] = c4['r_caisse'][:len(c4['r_avant']) + 4] + [('c', arrondi([(1.085, .245), (2.04, .245), (2.02, .265), (1.085, .350)], .008), 'doorfront|bordure'), ('c', arrondi([(.63, .255), (1.065, .245), (1.065, .352), (.78, .395), (.70, .385)], .012), 'doorrear|bordure')] + c4['r_caisse'][len(c4['r_avant']) + 4:]


# ------------------------------------------------------------------ Clio 5 (2019)
def facade5(C_, a, b, n, yt, zt, fw):
    touches(C_, lambda x, k: a(x, .30), 0, (0, 0, -1), .20, 6, 'laque', 2)
    grille_air(C_, 0, yt - .074, zt - .064, .235, .034, 'gris', .004, 3)
    for k in (-1, 0, 1):
        bouton(C_, b(k * .078, .17), n, .027, 'laque', 'chrome', .020)
    touches(C_, b, .42, n, .18, 4, 'noir')


def plus5(c, B, G, P):
    K = P('caisse')
    logo(P, B, .640, False, .074, 'caisse', 'laque')
    logo(P, B, .845, True, .056, 'trunk')
    for q in texte(B, 'CLIO', 0, .735, .028, .034, .064, .006):
        P('trunk').append(q)
    bord = lambda y: .50 - max(0, .625 - y) * 1.7
    lames(P, B, .518, .712, 7, bord, 'plastique', h=.012, e=.012)
    K.append(jonc(B, 'sf', [(-.52, .728), (-.30, .738), (0, .742), (.30, .738), (.52, .728)], .013, .010, 'chrome', .07))
    K.append(jonc(B, 'f', [(-.505, .640), (-.36, .515), (-.20, .490), (.20, .490), (.36, .515), (.505, .640)], .010, .008, 'chrome', .06))
    lames(P, B, .240, .385, 5, lambda y: .46 + (y - .240) * .5, 'plastique', h=.013, e=.012)
    for s_, y, r in ((.640, .690, .034), (.745, .704, .036), (.855, .722, .034)):
        for q, m in optique(B, 'sf', s_, y, r):
            P(LUMIERES[m] if m in LUMIERES else 'caisse').append((deux(q), m))
    # signature en C : sous le phare, puis crochet dans le bouclier
    P('&jour').append(deux_cotes(jonc(B, 'sf', [(1.060, .772), (.930, .655), (.905, .560), (.760, .532), (.660, .540)], .021, .008, 'jour', .04)))
    for q, m in optique(B, 'f', .705, .355, .036, 'jour', 'noir'):
        P(LUMIERES[m] if m in LUMIERES else 'caisse').append((deux(q), m))
    becquet(P, G, c, .065, .48)
    for z0, z1, d in ((1.10, 2.04, 'doorfront'), (.64, 1.05, 'doorrear')):
        q, m = jonc(B, 'c', [(z0, .285), (z1, .270)], .034, .010, 'chrome', .12)
        P(d + 'l').append((q, m)); P(d + 'r').append((miroir(q), m))
    for s in (1, -1):
        q = solide(tube([sur(G, 'c', .30, 1.10, .010)[0], sur(G, 'c', .325, 1.140, .020)[0], sur(G, 'c', .335, 1.195, .010)[0]], .012, 'x', 8))
        P('doorrear' + ('l' if s > 0 else 'r')).append((q if s > 0 else miroir(q), 'laque'))
    # feux : trait lumineux en C
    P('&stop').append(deux_cotes(jonc(B, 'sd', [(.60, .860), (.42, .845), (.400, .800), (.60, .765)], .012, .005, 'stop', .05)))
    P('&stop').append(deux_cotes(jonc(B, 'sd', [(.68, .868), (.98, .882), (1.045, .845), (.98, .775), (.70, .752)], .012, .005, 'stop', .05)))
    K.append(jonc(B, 'd', [(-.56, .335), (.56, .335)], .012, .009, 'gris', .08))


def nervures(x, z):
    return .017 * math.exp(-((x - (.34 + (z - 2.4) * -.12)) / .034) ** 2) - .006 * math.exp(-(x / .16) ** 2)


c5 = dict(
    mats={'plastique': (.052, .053, .057), 'siege': (.043, .044, .048), 'tissu': (.13, .135, .15), 'garniture': (.09, .09, .095)},
    ecran=(.255, .160), wb=2.583, ar=.627, arche=.352, capot=2.35, bombe=.052, toit=.024, aile=.030, aile_ar=.040, plaque=(.285, .505), trappe=(-.19, .83, .072), m_poignee='peinture',
    galbe_portes=creux_portes(.44, .032, plus=epaule(lambda z: .79 + .11 * max(0, 1 - z / 1.2) ** 2, .012, .040)), nervure=nervures, retro_cligno=True, antenne=.09,
    caisse=dict(bas=[(-.627, .26), (-.3, .19), (.4, .155), (2.2, .155), (2.95, .170), (3.423, .19)],
                haut=[(-.627, .990), (-.2, 1.000), (.8, .965), (1.9, .925), (2.37, .915), (2.8, .892), (3.1, .845), (3.32, .785), (3.423, .745)],
                avant=[(0, 3.360), (.12, 3.410), (.35, 3.423), (.58, 3.420), (.78, 3.395), (.92, 3.335), (1, 3.24)],
                arriere=[(0, -.53), (.15, -.615), (.35, -.627), (.50, -.612), (.56, -.572), (.85, -.530), (1, -.495)],
                large=[(0, .800), (.1, .858), (.32, .884), (.6, .874), (.82, .850), (.93, .820), (1, .775)], pav=.50, par=.40, na=3.2, nr=2.8, galbe=.052, zm=1.15),
    pavillon=dict(bas=[(-.627, .987), (-.2, .997), (.8, .962), (1.9, .922), (2.37, .912), (2.65, .890)],
                  haut=[(-.45, 1.320), (-.1, 1.372), (.4, 1.410), (.95, 1.418), (1.4, 1.396), (1.75, 1.354)],
                  avant=[(0, 2.54), (.5, 2.10), (.88, 1.79), (.96, 1.71), (1, 1.63)], arriere=[(0, -.510), (.4, -.42), (.8, -.325), (.93, -.285), (1, -.21)],
                  large=[(0, .762), (.4, .700), (.8, .606), (.93, .564), (1, .508)], pav=.55, par=.34, na=2.9, nr=2.7, galbe=.080, zm=1.00),
    r_avant=[('f', arrondi([(0, .490), (.20, .490), (.36, .515), (.505, .640), (.500, .742), (0, .748)], [0, .03, .03, .03, .02, 0]), 'noir'),
             ('f', mil([(0, .225), (.50, .225), (.580, .395), (0, .400)], .025), 'noir'), ('f', mil([(0, .13), (.70, .13), (.74, .185), (0, .185)], .01), 'bordure'),
             ('f', arrondi([(.625, .275), (.780, .300), (.800, .430), (.690, .440), (.640, .390)], .020), 'noir'),
             *feu('sf', [(.520, .640), (.72, .640), (.93, .680), (1.07, .770), (1.190, .872), (.98, .840), (.72, .765), (.525, .745)], 'optique', .022),
             ('sf', arrondi([(.530, .638), (.72, .638), (.92, .676), (1.03, .742), (.86, .735), (.70, .700), (.535, .690)], .010), 'laque'),
             *feu('sf', [(.99, .750), (1.06, .792), (1.140, .856), (1.01, .826)], 'cligno_b', .010, 0), *pare_chocs(.50, .64, 2.95, -.37)],
    r_apres=[*feu('sd', [(.355, .760), (.62, .728), (.90, .725), (1.055, .800), (1.110, .888), (.86, .898), (.52, .880), (.375, .848)], 'feu', .020),
             *feu('sd', [(.46, .800), (.61, .788), (.61, .835), (.47, .830)], 'laque', .008, 0), *feu('sd', [(.49, .806), (.60, .796), (.60, .826), (.49, .824)], 'recul', .006, 0), *feu('sd', [(.72, .782), (.90, .785), (.98, .832), (.73, .842)], 'cligno_b', .010, .004), ('sd', trait([(.648, .730), (.655, .890)], .006), 'noir'),
             ('d', mil([(0, .425), (.32, .425), (.36, .585), (0, .585)], .02), 'peinture'), ('d', trait([(0, .425), (.32, .425), (.36, .585)], .006), 'noir'),
             ('d', mil([(0, .195), (.70, .195), (.665, .300), (.55, .330), (0, .330)], .02), 'noir'), ('d', arrondi([(.62, .345), (.765, .340), (.755, .372), (.615, .372)], .006), 'feu')],
    poignees=[(1.29, .80, 'doorfront')], retro=(.82, .950, 2.02),
    hab=dict(z=1.90, y=.910, w=.70, x=.35, m='plastique', bandeau='alu', aer=(-.58, .60), cercle_aer='alu', facade=.130, m_facade='plastique', m_ecran='laque', marge=.013, volant=(.35, .865, 1.61), branche='alu', meplat=.12, filet=None, facade_plus=facade5), plus=plus5)
ouvrants(c5, porte_av=arrondi([(2.12, .92), (2.20, .78), (2.19, .45), (2.08, .235), (1.17, .230), (1.085, .36), (1.075, .955)], [0, .1, .1, .1, .06, .06, 0]),
         porte_ar=arrondi([(1.065, .955), (1.075, .36), (1.03, .230), (.62, .24), (.43, .46), (.31, .66), (.17, .82), (.12, .995)], [0, .06, .06, .1, .1, .1, .08, 0]),
         coffre=[(0, .612), (.40, .612), (.590, .68), (.640, .85), (.640, .99), (0, 1.00)],
         jour=[(2.23, .945), (1.99, 1.098), (1.64, 1.293), (1.42, 1.332), (1.00, 1.344), (.55, 1.314), (.27, 1.232), (.135, 1.120), (.190, 1.045)], montant=(1.110, 1.135, .095), triangle=(2.005, 1.91), custode=(.335, .335, .085),
         coffre_haut=[(0, .975), (.68, .975), (.550, 1.315), (0, 1.355)], lunette=mil([(0, 1.030), (.46, 1.042), (.575, 1.095), (.485, 1.245), (0, 1.275)], .05),
         tour_lunette=mil([(0, 1.002), (.48, 1.012), (.665, 1.090), (.565, 1.280), (0, 1.315)], .02), pare=mil([(0, .965), (.67, .965), (.53, 1.297), (0, 1.320)], .05))


def roue(n, r=.302, l=.185, m='jante'):
    """Roue centrée, face visible vers +x : pneu, jante à n branches, disque."""
    o, h = [], l / 2
    rj = r - .078
    o.append((solide(tour((0, 0, 0), (1, 0, 0), [(rj, -h + .012), (rj + .012, -h), (r - .028, -h - .004), (r - .008, -h + .014), (r, -h + .034), (r, h - .034), (r - .008, h - .014), (r - .028, h + .004), (rj + .012, h), (rj, h - .012)], 'x', 40)), 'caoutchouc'))
    o.append((solide(tour((0, 0, 0), (1, 0, 0), [(rj + .002, h - .004), (rj - .008, h + .002), (rj - .020, h - .012), (rj - .022, -h + .02), (rj + .002, -h + .01)], 'x', 40)), m))
    o.append((solide(tour((0, 0, 0), (1, 0, 0), [(0, h - .075), (rj - .03, h - .075), (rj - .03, h - .085), (0, h - .085)], 'x', 32)), 'gris'))
    o.append((solide(tour((0, 0, 0), (1, 0, 0), [(0, h - .004), (.030, h - .006), (.050, h - .018), (.056, h - .055), (0, h - .06)], 'x', 24)), m))
    for k in range(n):
        a = 2 * math.pi * k / n
        for d in ((-.16, .16) if n == 5 else (0,)):
            u, v = (math.cos(a + d * .55), math.sin(a + d * .55)), (math.cos(a + d), math.sin(a + d))
            o.append((solide(barre((h - .026, .035 * u[1], .035 * u[0]), (h - .016, (rj - .012) * v[1], (rj - .012) * v[0]), (1, 0, 0), .034 if n < 8 else .024, .026)), m))
    o.append((losange((h - .004, 0, 0), (0, 0, 1), (0, 1, 0), (1, 0, 0), .012, .017, .003), 'noir'))
    return {'roue': o}


MODELES = {'clio2': c2, 'clio3': c3, 'clio4': c4, 'clio5': c5}
BRANCHES = {'clio2': 5, 'clio3': 9, 'clio4': 5, 'clio5': 6}

def moteur():
    """Quatre cylindres en travers, vu capot ouvert ; origine au milieu du bloc."""
    o = []
    b = lambda x0, y0, z0, x1, y1, z1, m, c=.012: o.append((solide(boite(x0, y0, z0, x1, y1, z1, m, c)), m))
    b(-.26, -.18, -.13, .22, .06, .13, 'gris', .02)
    b(-.24, .06, -.11, .20, .15, .11, 'alu')
    b(-.25, .15, -.09, .21, .205, .07, 'noir', .02)
    for k in range(4):
        x = -.19 + k * .11
        o.append((solide(cyl((x, .20, -.01), (x, .222, -.01), .020, 'rouge', 14)), 'rouge'))
        o.append((solide(tube([(x, .10, .10), (x, .13, .17), (x, .05, .21)], .021, 'noir', 10)), 'noir'))
    b(-.24, .00, .17, .20, .08, .24, 'plastique', .02)
    o.append((solide(tour((.12, .215, .02), (0, 1, 0), [(0, .014), (.024, .014), (.026, 0)], 'orange', 16)), 'orange'))
    for y, r in ((-.10, .075), (.10, .050), (.00, .032)):
        o.append((solide(tour((-.265, y, -.02 + y * .3), (-1, 0, 0), [(0, .022), (r * .5, .018), (r, .022), (r, -.004)], 'gris', 22)), 'gris'))
    b(.27, -.12, -.12, .45, .10, .06, 'noir')
    b(.27, .10, -.12, .45, .115, .06, 'plastique', .004)
    for z in (-.08, .02):
        o.append((solide(cyl((.32, .11, z), (.32, .135, z), .012, 'gris', 10)), 'gris'))
    o.append((solide(cyl((-.40, -.10, -.10), (-.40, .14, -.10), .060, 'blanc', 18, .012)), 'blanc'))
    o.append((solide(cyl((-.40, .14, -.10), (-.40, .165, -.10), .026, 'bleu', 14)), 'bleu'))
    return {'moteur': o}


if __name__ == '__main__':
    args = sys.argv[sys.argv.index('--') + 1:] if '--' in sys.argv else []
    vite = '--vite' in args
    if '--moteur' in args:
        cuit('moteur_clio', 'parts/engines', moteur(), {'': ('', (0, 0, 0))}, 256, S)
        sys.exit()
    for n in [a for a in args if a[0] != '-'] or MODELES:
        c = MODELES[n]
        objets = clio(c)
        os.makedirs(os.path.dirname(os.path.abspath(__file__)) + '/cotes', exist_ok=True)
        json.dump(c['cotes'], open(os.path.dirname(os.path.abspath(__file__)) + '/cotes/' + n + '.json', 'w', newline='\n'), indent=1)
        x, y, z = c['cotes']['siege']
        oeil = (x * S, y * S + .917, z * S)
        fant = [(roue(BRANCHES[n])['roue'], (s_ * (float(courbe(c['caisse']['large'])(.3)) - .10) * S, ROUES_Y * S, z_ * S), s_) for s_ in (1, -1) for z_ in (0, c['wb'])]
        if not vite:
            cuit('roue_' + n, 'parts/ground', roue(BRANCHES[n]), {'': ('', (0, 0, 0))}, 512, S)
        cuit(n, 'vehicles/voitures', objets, dict(list(PEINTURES.items())[:1]) if vite else PEINTURES, 1024, S, vite, not vite, [(oeil, (x * .55 * S, 1.02 * S, (z + .8) * S), 84), ((1.6, 1.9, z + .5), (0, .8, z + .3), 70)], fantomes=fant)

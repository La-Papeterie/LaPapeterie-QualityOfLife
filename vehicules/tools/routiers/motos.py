"""Motos, scooter et vélos. Repère : x gauche, y haut (sol à 0), z avant, essieu arrière à z = 0. Même commande que voitures.py.

COTES sert aussi à pack.py (pivots) : axe de direction, pédalier, selle, repose-pieds, poignées.
"""
import math, os, sys
sys.path[:0] = [os.path.dirname(os.path.abspath(__file__)), os.path.join(os.path.dirname(os.path.abspath(__file__)), '..', 'chantier')]

COTES = {  # r, l : rayon et largeur des roues ; ra : roue arrière ; d0, d1 : bas et haut de l'axe de direction ; dir et poignées en (y, z)
    'velo_ville': dict(emp=1.04, r=.345, l=.042, d0=(.73, .850), d1=(.90, .800), bb=(.300, .430), man=.155, selle=(.83, .235), poignee=(.26, 1.03, .600), buste=.10),
    'velo_vtt': dict(emp=1.08, r=.350, l=.058, d0=(.76, .850), d1=(.88, .810), bb=(.315, .420), man=.155, selle=(.84, .240), poignee=(.33, .97, .760), buste=.42),
    'velo_course': dict(emp=.99, r=.335, l=.026, d0=(.71, .830), d1=(.84, .792), bb=(.285, .410), man=.155, selle=(.84, .220), poignee=(.21, .90, .930), buste=.78),
    'moto_roadster': dict(emp=1.42, r=.310, l=.125, ra=.312, la=.175, d0=(.66, 1.105), d1=(.94, .990), selle=(.80, .420), pied=(.34, .420), poignee=(.36, 1.05, .860), buste=.24),
    'moto_sport': dict(emp=1.40, r=.305, l=.125, ra=.315, la=.190, d0=(.62, 1.110), d1=(.86, 1.005), selle=(.82, .350), pied=(.42, .280), poignee=(.30, .90, .960), buste=.72),
    'scooter': dict(emp=1.31, r=.245, l=.110, ra=.245, la=.125, d0=(.50, 1.110), d1=(.94, .945), selle=(.76, .330), pied=(.30, .760), poignee=(.33, 1.03, .800), buste=.02),
}
if __name__ == '__main__':
    import numpy as np
    from coque import *
    from atelier import *


    def loft(S_, n=3., nu=20, bouts=True):
        """Fuseau lisse le long de z : [(z, y, demi-largeur, demi-hauteur)], section en superellipse."""
        z = [s[0] for s in S_]
        f = [courbe([(s[0], s[i]) for s in S_]) for i in (1, 2, 3)]
        g = lambda v: math.copysign(abs(v) ** (2 / n), v)
        Z = np.linspace(min(z), max(z), max(10, int((max(z) - min(z)) / .035)))
        P = [[(float(f[1](q)) * g(math.cos(u)), float(f[0](q)) + float(f[2](q)) * g(math.sin(u)), float(q)) for u in np.linspace(0, 2 * math.pi, nu, False)] for q in Z]
        o = [[P[i][k], P[i][(k + 1) % nu], P[i + 1][(k + 1) % nu], P[i + 1][k]] for i in range(len(Z) - 1) for k in range(nu)]
        if bouts:
            o += [P[0][::-1], P[-1]]
        return solide_brut(o)


    def solide_brut(polys):
        t = bmesh.new()
        for p in polys:
            q = [t.verts.new(v) for v in p]
            t.faces.new(q)
        bmesh.ops.remove_doubles(t, verts=t.verts, dist=1e-5)
        bmesh.ops.recalc_face_normals(t, faces=t.faces)
        r = [[tuple(v.co) for v in f.verts] for f in t.faces]
        t.free()
        return r


    class M:
        def __init__(self):
            self.o = {}

        def __call__(self, n, polys, m):
            self.o.setdefault(n, []).append((polys, m))

        def tube(self, n, pts, r, m, k=12):
            self(n, solide(tube([np.array(p, float) for p in pts], r, m, k)), m)

        def cyl(self, n, a, b, r, m, k=14):
            self(n, solide(cyl(a, b, r, m, k)), m)

        def tour(self, n, c, d, pr, m, k=24):
            self(n, solide(tour(c, d, pr, m, k)), m)


    def P2(yz, x=0.):
        return (x, yz[0], yz[1])


    def pneu(m, r, l, mat='caoutchouc', k=44, flanc=None):
        h = l / 2
        if flanc:
            m.tour('roue', (0, 0, 0), (1, 0, 0), [(r - flanc, -h * .62), (r - flanc * .75, -h * .96), (r - flanc * .45, -h), (r - flanc * .14, -h * .62), (r, -h * .15), (r, h * .15), (r - flanc * .14, h * .62), (r - flanc * .45, h), (r - flanc * .75, h * .96), (r - flanc, h * .62)], mat, k)
            return
        pr = [(r - l * .95, -h * .72), (r - l * .55, -h), (r - l * .18, -h * .70), (r, -h * .22), (r, h * .22), (r - l * .18, h * .70), (r - l * .55, h), (r - l * .95, h * .72)]
        m.tour('roue', (0, 0, 0), (1, 0, 0), pr, mat, k)


    def roue_velo(nom, C):
        m = M()
        r, l = C['r'], C['l']
        pneu(m, r, l)
        rj = r - l * .90
        m.tour('roue', (0, 0, 0), (1, 0, 0), [(rj + .002, -l * .34), (rj - .016, -l * .22), (rj - .016, l * .22), (rj + .002, l * .34)], 'noir' if nom != 'velo_ville' else 'chrome', 44)
        m.tour('roue', (0, 0, 0), (1, 0, 0), [(.010, -.055), (.022, -.034), (.022, -.028), (.013, -.022), (.013, .022), (.022, .028), (.022, .034), (.010, .055)], 'chrome', 16)
        n = 24
        for k in range(n):
            a = 2 * math.pi * k / n
            s = 1 if k % 2 else -1
            b = a + (.62 if (k // 2) % 2 else -.62)
            m.cyl('roue', (s * .030, .020 * math.sin(b), .020 * math.cos(b)), (s * .004, (rj - .012) * math.sin(a), (rj - .012) * math.cos(a)), .0016, 'chrome', 4)
        if nom != 'velo_ville':
            m.tour('roue', (.040, 0, 0), (1, 0, 0), [(.062, -.0012), (.080, -.0012), (.080, .0012), (.062, .0012)], 'gris', 36)
        return m.o


    def velo(nom, C):
        m = M()
        T, bb, s = 'peinture', C['bb'], C['selle']
        ville, vtt = nom == 'velo_ville', nom == 'velo_vtt'
        d0, d1 = np.array(C['d0']), np.array(C['d1'])
        ax = (d1 - d0) / np.linalg.norm(d1 - d0)
        r = C['r']
        e = .016 if not vtt else .019
        st = np.array([s[0] - .16, s[1] + .055])       # haut du tube de selle
        b, S0 = np.array(bb), np.array([s[0], s[1]])
        # cadre
        m.tube('cadre', [P2(d0 - ax * .012), P2(d1 + ax * .012)], .023, T)
        m.tube('cadre', [P2(b), P2(st)], e, T)
        if ville:
            c = [P2(d0 + ax * .05), (0, .50, .66), (0, .40, .53), P2(b + (.05, .0))]
            m.tube('cadre', bezier(c), .021, T)
            m.tube('cadre', [P2(d1 - ax * .03), (0, .60, .60), P2(b + (.17, -.03))], .014, T)
        else:
            m.tube('cadre', [P2(d0 + ax * .02), P2(b)], e * 1.35, T)
            m.tube('cadre', [P2(d1 - ax * .025), P2(st - (.02, 0))], e * 1.05, T)
        for x in (1, -1):
            m.tube('cadre', [P2(b, x * .028), P2((b[0] * .5 + r * .5 - .01, b[1] * .5), x * .046), P2((r, 0), x * .056)], .0095, T, 10)
            m.tube('cadre', [P2(st - (.03, 0), x * .016), P2((st[0] * .5 + r * .5, st[1] * .55), x * .044), P2((r, 0), x * .056)], .0080, T, 10)
            m.cyl('cadre', P2((r, 0), x * .050), P2((r, 0), x * .068), .013, 'chrome')
        m.cyl('cadre', P2(b, -.042), P2(b, .042), .024, T, 18)
        # selle
        m.tube('cadre', [P2(st - (.03, 0)), P2(S0 - (.045, 0))], .0135, 'chrome' if ville else 'noir')
        w = .10 if ville else .070
        m('cadre', loft([(s[1] - .14, s[0] - .022, w * .75, .020), (s[1] - .10, s[0] - .018, w, .030), (s[1] - .02, s[0] - .022, w * .70, .026), (s[1] + .08, s[0] - .026, .030, .020), (s[1] + .135, s[0] - .034, .018, .012)], 2.6), 'cuir' if not ville else 'beige')
        for x in (.022, -.022):
            m.tube('cadre', [(x, s[0] - .045, s[1] - .10), (x, s[0] - .055, s[1] - .02), (x, s[0] - .045, s[1] + .08)], .0040, 'chrome', 6)
        # transmission, à droite (x négatif)
        P = 'pedalier'
        x = -.052
        R = .078 if ville else .070 if vtt else .098
        m.tour(P, P2(b, x), (1, 0, 0), [(R - .012, -.002), (R, -.002), (R, .002), (R - .012, .002)], 'gris' if not ville else 'chrome', 40)
        for k in range(5):
            a = 2 * math.pi * k / 5
            m(P, solide(barre((x, b[0], b[1]), (x, b[0] + (R - .008) * math.sin(a), b[1] + (R - .008) * math.cos(a)), (1, 0, 0), .012, .004)), 'gris')
        for k in range(36):
            a = 2 * math.pi * k / 36
            m(P, solide(barre((x, b[0] + (R - .003) * math.sin(a), b[1] + (R - .003) * math.cos(a)), (x, b[0] + (R + .006) * math.sin(a), b[1] + (R + .006) * math.cos(a)), (1, 0, 0), .006, .003)), 'gris')
        m.cyl(P, P2(b, -.085), P2(b, .085), .011, 'chrome')
        for sx, sy in ((1, 1), (-1, -1)):  # gauche en haut, droite en bas, à l'angle zéro
            m(P, solide(barre((sx * .080, b[0], b[1]), (sx * .092, b[0] + sy * C['man'], b[1]), (1, 0, 0), .024, .014)), 'chrome' if ville else 'noir')
            q = 'pedale_g' if sx > 0 else 'pedale_d'
            y = b[0] + sy * C['man']
            m.cyl(q, (sx * .092, y, b[1]), (sx * .195, y, b[1]), .006, 'chrome', 8)
            m(q, solide(boite(min(sx * .108, sx * .190), y - .011, b[1] - .045, max(sx * .108, sx * .190), y + .011, b[1] + .045, 'x', .006)), 'noir')
            for z in (-.046, .046):
                m(q, solide(boite(min(sx * .135, sx * .165), y - .006, b[1] + z - .002, max(sx * .135, sx * .165), y + .006, b[1] + z + .002, 'x', 0)), 'orange')
        rp = .036
        m.tour('cadre', P2((r, 0), x), (1, 0, 0), [(.012, -.012), (rp, -.004), (rp, .004), (.012, .012)], 'gris', 24)
        if not ville:
            for k in range(1, 7):
                m.tour('cadre', P2((r, 0), x + k * .0042), (1, 0, 0), [(.012, -.001), (rp + k * .0035, -.001), (rp + k * .0035, .001), (.012, .001)], 'gris', 26)
            m(('cadre'), solide(boite(x - .010, r - .125, -.012, x + .004, r - .035, .020, 'x', .005)), 'noir')
            for y_ in (.045, .110):
                m.tour('cadre', (x, r - y_, .012), (1, 0, 0), [(0, -.004), (.017, -.004), (.017, .004), (0, .004)], 'noir', 14)
        for sg in (1, -1):
            m('cadre', solide(barre((x, r + sg * rp, 0), (x, b[0] + sg * R, b[1]), (1, 0, 0), .007, .006)), 'gris')
        # direction : fourche, potence, guidon
        G = 'guidon'
        F0 = d0 - ax * .02
        if vtt:
            m(G, solide(boite(-.075, F0[0] - .030, F0[1] - .022, .075, F0[0] + .014, F0[1] + .024, 'x', .010)), 'noir')
            for sx in (1, -1):
                bas = np.array([r, C['emp'] - .004])
                h = F0 - (.005, -.004)
                mil_ = h * .52 + bas * .48
                m.cyl(G, P2(h, sx * .062), P2(mil_, sx * .062), .014, 'chrome')
                m.cyl(G, P2(mil_, sx * .062), P2(bas, sx * .062), .020, 'noir')
                m.cyl(G, P2(bas, sx * .046), P2(bas, sx * .082), .013, 'chrome')
            m.tube(G, [P2(mil_, .062), (0.050, r + C['r'] + .030, C['emp'] - .07), (-.050, r + C['r'] + .030, C['emp'] - .07), P2(mil_, -.062)], .010, 'noir', 8)
        else:
            for sx in (1, -1):
                m.tube(G, bezier([P2(F0, sx * .020), P2(F0 - ax * .06, sx * .048), P2((r + .12, C['emp'] - .065), sx * .048), P2((r, C['emp']), sx * .052)]), .0105, T if ville else 'noir', 10)
                m.cyl(G, P2((r, C['emp']), sx * .046), P2((r, C['emp']), sx * .066), .012, 'chrome')
        p = C['poignee']
        haut = d1 + ax * (.075 if ville else .030)
        m.tube(G, [P2(d1), P2(haut)], .015, 'chrome' if ville else 'noir')
        c0 = np.array([haut[0] + .015, haut[1] + (.05 if ville else .085)])
        m.tube(G, [P2(haut), P2(c0)], .014, 'chrome' if ville else 'noir')
        gm = 'chrome' if ville else 'noir'
        for sx in (1, -1):
            if nom == 'velo_course':
                pts = bezier([P2(c0), (sx * .20, c0[0], c0[1]), (sx * .205, c0[0] + .01, c0[1] + .02), (sx * .205, c0[0] + .012, c0[1] + .085)]) + bezier([(sx * .205, c0[0] + .012, c0[1] + .09), (sx * .21, c0[0] - .00, c0[1] + .150), (sx * .215, c0[0] - .115, c0[1] + .110), (sx * .215, c0[0] - .125, c0[1] - .02)])
                m.tube(G, pts, .0125, 'noir', 10)
                m(G, loft([(c0[1] + .055, c0[0] + .025, .014, .016), (c0[1] + .10, c0[0] + .040, .016, .020), (c0[1] + .135, c0[0] + .055, .013, .022), (c0[1] + .15, c0[0] + .06, .008, .012)], 2.4, 12) if False else [[tuple(np.array(v) + (sx * .206, 0, 0)) for v in f] for f in loft([(c0[1] + .055, c0[0] + .025, .014, .016), (c0[1] + .10, c0[0] + .040, .016, .020), (c0[1] + .135, c0[0] + .055, .013, .022), (c0[1] + .15, c0[0] + .06, .008, .012)], 2.4, 12)], 'caoutchouc')
                m.tube(G, [(sx * .207, c0[0] + .035, c0[1] + .135), (sx * .210, c0[0] - .03, c0[1] + .150), (sx * .212, c0[0] - .085, c0[1] + .125)], .0055, 'chrome', 6)
            else:
                pts = bezier([P2(c0), (sx * .10, c0[0], c0[1] + .02), (sx * (p[0] - .08), p[1], p[2] + (.16 if ville else .02)), (sx * (p[0] - .05), p[1], p[2] + .05), (sx * (p[0] + .055), p[1] - .003, p[2] - .045)] if ville else [P2(c0), (sx * .08, c0[0], c0[1]), (sx * .13, p[1], p[2] + .02), (sx * (p[0] + .05), p[1], p[2] - .015)])
                m.tube(G, pts, .0115, gm, 10)
                a, b_ = np.array(pts[-4]), np.array(pts[-1])
                m.cyl(G, a, b_ + (b_ - a) * .04, .0165, 'cuir' if not ville else 'beige', 12)
                m.tube(G, [a + (0, -.012, .012), (a + b_) / 2 + (0, -.022, .042), b_ + (0, -.020, .040)], .0050, 'chrome', 6)
        if ville:   # garde-boue, porte-bagages, panier, éclairage, béquille
            for z0, obj, a0, a1 in ((0, 'cadre', math.radians(-12), math.radians(172)), (C['emp'], 'guidon', math.radians(28), math.radians(190))):
                arc = [(r + (r + .020) * math.sin(t), z0 + (r + .020) * math.cos(t)) for t in np.linspace(a0, a1, 22)]
                q = [[(x0, *arc[i]), (x1, *arc[i]), (x1, *arc[i + 1]), (x0, *arc[i + 1])] for i in range(21) for x0, x1 in ((-.030, 0), (0, .030))]
                q = [[(v[0], v[1] + (r - v[1]) * abs(v[0]) * .7, v[2] + (z0 - v[2]) * abs(v[0]) * .7) for v in f] for f in q]
                q = [f if np.cross(np.subtract(f[1], f[0]), np.subtract(f[2], f[0])) @ (np.mean(f, 0) - (0, r, z0)) > 0 else f[::-1] for f in q]
                m(obj, q, T)
                m(obj, interieur(q, .002), 'noir')
            yp = r * 2 + .060
            for xx in (-.07, 0, .07):
                m.tube('cadre', [(xx, yp, .08), (xx, yp, -.30)], .006, 'noir', 8)
            m.tube('cadre', [(-.07, yp, .08), (.07, yp, .08)], .006, 'noir', 8)
            m.tube('cadre', [(-.07, yp, -.30), (.07, yp, -.30)], .006, 'noir', 8)
            for sx in (1, -1):
                m.tube('cadre', [(sx * .07, yp, -.10), (sx * .062, r, 0)], .005, 'noir', 8)
            m('&feux', solide(boite(-.030, yp - .045, -.318, .030, yp - .012, -.300, 'x', .006)), 'feu')
            m('&phares', solide(tour((0, r * 2 + .085, C['emp'] - .115), (0, -.12, 1), [(0, .032), (.024, .030), (.030, .022)], 'x', 18)), 'phare')
            m.tour(G, (0, r * 2 + .085, C['emp'] - .115), (0, -.12, 1), [(0, -.045), (.022, -.030), (.033, .010), (.033, .024), (.029, .026)], 'chrome', 18)
            m.tube(G, [(0, .775, C['emp'] - .15), (0, .74, .87)], .008, 'chrome', 8)
            # panier en osier
            ya, yb, za, zb = .86, 1.06, c0[1] + .045, c0[1] + .30
            for y_ in np.linspace(ya, yb, 6):
                k = .86 + .14 * (y_ - ya) / (yb - ya)
                m.tube(G, [(-.17 * k, y_, za), (.17 * k, y_, za), (.17 * k, y_, za + (zb - za) * k), (-.17 * k, y_, za + (zb - za) * k), (-.17 * k, y_, za)], .0055, 'bois', 5)
            for k in range(28):
                t = k / 28 * 4
                q = lambda f, y_: [(-.17 * f + .34 * f * (t % 1), y_, za), (.17 * f, y_, za + (zb - za) * f * (t % 1)), (.17 * f - .34 * f * (t % 1), y_, za + (zb - za) * f), (-.17 * f, y_, za + (zb - za) * f * (1 - t % 1))][int(t)]
                m.cyl(G, q(.86, ya), q(1, yb), .0035, 'bois', 4)
            m(G, solide(boite(-.146, ya - .004, za, .146, ya + .004, za + (zb - za) * .86, 'x', 0)), 'bois')
            m.tube('cadre', [(.040, .31, .33), (.085, .20, .24), (.12, .09, .17)], .008, 'gris', 8)
        return m.o


    def bezier(p, n=12):
        p = [np.array(q, float) for q in p]
        o = []
        for t in np.linspace(0, 1, n):
            q = p
            while len(q) > 1:
                q = [a + (b - a) * t for a, b in zip(q, q[1:])]
            o.append(q[0])
        return o


    # -------------------------------------------------------------- motos
    def roue_moto(nom, C, av):
        m = M()
        r, l = (C['r'], C['l']) if av else (C['ra'], C['la'])
        h, rj = l / 2, r - (.068 if nom != 'scooter' else .080)
        pneu(m, r, l, flanc=r - rj)
        jm = 'jante_noire' if nom != 'scooter' else 'jante'
        m.tour('roue', (0, 0, 0), (1, 0, 0), [(rj + .010, -h * .66), (rj - .012, -h * .55), (rj - .012, h * .55), (rj + .010, h * .66)], jm, 44)
        m.tour('roue', (0, 0, 0), (1, 0, 0), [(rj + .009, h * .67), (rj + .003, h * .67), (rj + .003, h * .63), (rj + .009, h * .63)], 'orange' if nom == 'moto_roadster' else jm, 44)
        m.tour('roue', (0, 0, 0), (1, 0, 0), [(.012, -h * .8), (.034, -h * .75), (.034, h * .75), (.012, h * .8)], 'gris', 20)
        n = 5
        for k in range(n):
            a = 2 * math.pi * k / n
            for d in (-.20, .20):
                m('roue', solide(barre((0, .030 * math.sin(a + d), .030 * math.cos(a + d)), (0, (rj - .004) * math.sin(a + d * .9), (rj - .004) * math.cos(a + d * .9)), (1, 0, 0), .020, .026)), jm)
        for x in ((h * .78 + .004, -h * .78 - .004) if av and nom != 'scooter' else (h * .72,)):
            R = .150 if av and nom != 'scooter' else .110
            m.tour('roue', (x, 0, 0), (1, 0, 0), [(R - .042, -.0025), (R, -.0025), (R, .0025), (R - .042, .0025)], 'chrome', 44)
            for k in range(6):
                a = 2 * math.pi * k / 6
                m('roue', solide(barre((x, .020 * math.sin(a), .020 * math.cos(a)), (x, (R - .034) * math.sin(a + .3), (R - .034) * math.cos(a + .3)), (1, 0, 0), .012, .004)), 'noir')
        return m.o


    def retros(m, C, x, y, z, base):
        for s in (1, -1):
            c = (s * x, y, z)
            m.tube('guidon', [(s * base[0], base[1], base[2]), (s * (x - .03), y - .05, z)], .006, 'noir', 8)
            m('guidon', coussin(c, (.066, .042, .022), 2.8, 16, 8), 'noir')
            g = [(c[0] + .054 * a, c[1] + .031 * b, c[2] - .0195) for a, b in arrondi([(-1, -1), (1, -1), (1, 1), (-1, 1)], .7, 5)]
            m('guidon', oriente([g], 'dos'), 'miroir')


    def aile(m, n, c, r, w, a0, a1, mat, e=.030):
        """Garde-boue bombé autour d'une roue de centre c (y, z)."""
        arc = [(math.sin(t), math.cos(t)) for t in np.linspace(math.radians(a0), math.radians(a1), 18)]
        xs = np.linspace(-1, 1, 9)
        f = lambda s, u: (u * w, c[0] + (r - e * abs(u) ** 2.5) * s[0], c[1] + (r - e * abs(u) ** 2.5) * s[1])
        q = [[f(arc[i], xs[j]), f(arc[i], xs[j + 1]), f(arc[i + 1], xs[j + 1]), f(arc[i + 1], xs[j])] for i in range(17) for j in range(8)]
        q = [p if np.cross(np.subtract(p[1], p[0]), np.subtract(p[2], p[0])) @ (np.mean(p, 0) - (0, *c)) > 0 else p[::-1] for p in q]
        m(n, q, mat)
        m(n, interieur(q, .004), 'noir')


    def fourche(m, C, ouv, inv=True):
        d0, d1 = np.array(C['d0']), np.array(C['d1'])
        ax = (d1 - d0) / np.linalg.norm(d1 - d0)
        bas = np.array([C['r'], C['emp']])
        dec = bas - (d0 + ax * ((bas - d0) @ ax))      # chasse : les tubes passent devant l'axe
        hb, ht = d0 + dec * .75, d1 + dec * .75
        for s in (1, -1):
            a, b, c = P2(ht + ax * .02, s * ouv), P2(hb - ax * .12, s * ouv), P2(bas + dec * -.05, s * ouv)
            m.cyl('guidon', a, b, .027 if inv else .020, 'alu' if inv else 'chrome', 18)
            m.cyl('guidon', b, c, .020 if inv else .028, 'chrome' if inv else 'noir', 18)
            m('guidon', solide(boite(s * ouv - .022, bas[0] - .035, bas[1] - .035, s * ouv + .022, bas[0] + .055, bas[1] + .030, 'x', .010)), 'noir')
            m('guidon', solide(boite(min(s * (ouv - .034), s * (ouv - .006)), bas[0] + .06, bas[1] - .155, max(s * (ouv - .034), s * (ouv - .006)), bas[0] + .15, bas[1] - .085, 'x', .010)), 'noir')
        for q in (hb, ht):
            m('guidon', solide(barre(P2(q, -ouv - .03), P2(q, ouv + .03), P2(ax), .055, .030)), 'noir')
        m.cyl('cadre', P2(d0 + ax * .02), P2(d1 - ax * .02), .034, 'noir', 18)
        return ax, ht


    def commandes(m, C, ax, haut, cintre=True):
        p = C['poignee']
        for s in (1, -1):
            g0, g1 = np.array([s * (p[0] - .055), p[1], p[2] + .012]), np.array([s * (p[0] + .070), p[1] - .006, p[2] - .018])
            if cintre:
                m.tube('guidon', bezier([(0, haut[0] + .045, haut[1]), (s * .11, haut[0] + .045, haut[1]), (s * .16, p[1], p[2] + .035), tuple(g0)]) + [g1], .0125, 'noir', 10)
            else:
                m.tube('guidon', [(s * .115, haut[0] + .010, haut[1] + .02), tuple(g0), tuple(g1)], .0135, 'noir', 10)
            m.cyl('guidon', g0, g1, .0185, 'caoutchouc', 14)
            m('guidon', solide(boite(min(s * (p[0] - .105), s * (p[0] - .062)), p[1] - .022, p[2] - .010, max(s * (p[0] - .105), s * (p[0] - .062)), p[1] + .026, p[2] + .050, 'x', .008)), 'noir')
            m.tube('guidon', [(s * (p[0] - .075), p[1] - .004, p[2] + .050), (s * p[0], p[1] - .010, p[2] + .085), (s * (p[0] + .085), p[1] - .014, p[2] + .068)], .0060, 'chrome', 8)


    def bloc(m, z, y, k=1.):
        """Bicylindre : carters, cylindres à ailettes, culasse."""
        m('cadre', loft([(z - .20 * k, y - .01, .10, .085), (z - .06 * k, y, .135, .115), (z + .10 * k, y + .005, .130, .105), (z + .20 * k, y + .02, .10, .070)], 4), 'gris')
        for s in (1, -1):
            m.tour('cadre', (s * .125, y, z - .05), (s, 0, 0), [(0, .036), (.055, .034), (.078, .018), (.082, -.02)], 'noir', 28)
            m.tour('cadre', (s * .120, y + .02, z + .11), (s, 0, 0), [(0, .026), (.040, .024), (.056, .010), (.058, -.02)], 'noir', 24)
        u = np.array([0, .94, .34])
        for i in range(9):
            c = np.array([0, y + .10, z + .10]) + u * i * .019
            m('cadre', solide(barre(c - (.112, 0, 0), c + (.112, 0, 0), u, .165 * k, .009)), 'noir')
        c = np.array([0, y + .10, z + .10])
        m('cadre', solide(barre(c - (.100, 0, 0) + u * .08, c + (.100, 0, 0) + u * .08, u, .145 * k, .17)), 'gris')
        c = c + u * .205
        m('cadre', solide(barre(c - (.108, 0, 0), c + (.108, 0, 0), u, .165 * k, .055)), 'noir')
        for x in (.05, -.05):
            m.tube('cadre', bezier([(x, c[1] - .05, c[2] + .06), (x, c[1] - .06, c[2] + .17), (x * .9, y - .05, z + .30), (x * .5, y - .155, z + .16), (x * .3, y - .165, z - .06)]), .021, 'chrome', 14)
        return y - .165


    def moto(nom, C):
        m = M()
        emp, s, sport = C['emp'], C['selle'], nom == 'moto_sport'
        ax, haut = fourche(m, C, .105)
        commandes(m, C, ax, haut, not sport)
        d0, d1 = np.array(C['d0']), np.array(C['d1'])
        ra = C['ra']
        # bras oscillant, chaîne, amortisseur
        piv = (.40, .52)
        for q in (1, -1):
            m('cadre', solide(barre((q * .125, ra, -.04), (q * .115, piv[0], piv[1]), (1, 0, 0), .055, .030)), 'alu')
            m.cyl('cadre', (q * .100, ra, 0), (q * .150, ra, 0), .020, 'chrome')
        m('cadre', solide(boite(-.12, .36, .40, .12, .43, .48, 'x', .015)), 'alu')
        m.tour('cadre', (.092, ra, 0), (1, 0, 0), [(.05, -.003), (.105, -.003), (.105, .003), (.05, .003)], 'gris', 36)
        for y0, y1 in ((ra + .102, piv[0] + .035), (ra - .102, piv[0] - .040)):
            m('cadre', solide(barre((.092, y0, 0), (.092, y1, piv[1] + .06), (1, 0, 0), .014, .012)), 'gris')
        m.tour('cadre', (0, .42, .40), (0, .93, -.10), [(0, 0), (.036, 0), (.036, .02), (.028, .03), (.036, .05), (.028, .07), (.036, .09), (.028, .11), (.036, .13), (.028, .15), (.036, .17), (.024, .19), (0, .20)], 'orange', 18)
        # cadre
        for q in (1, -1):
            m.tube('cadre', bezier([P2(d0 + (.12, -.02), q * .035), (q * .15, .74, .86), (q * .15, .60, .68), (q * .125, .42, .52)]), .021, 'peinture' if not sport else 'alu', 12)
            m.tube('cadre', [(q * .13, .56, .62), (q * .10, s[0] - .09, s[1] - .02), (q * .06, s[0] - .02, -.12)], .015, 'noir', 10)
        yb = bloc(m, .70, .42)
        # silencieux
        if sport:
            m.tube('cadre', bezier([(0, yb, .62), (-.05, yb, .45), (-.14, .30, .34), (-.165, .42, .16)]), .023, 'chrome', 14)
            m('cadre', solide(cyl((-.165, .41, .18), (-.185, .58, -.16), .050, 'x', 24, .01)), 'noir')
            m.cyl('cadre', (-.185, .578, -.158), (-.187, .592, -.186), .032, 'chrome', 20)
        else:
            m.tube('cadre', bezier([(0, yb, .62), (-.06, yb, .50), (-.13, .25, .40), (-.155, .30, .26)]), .023, 'chrome', 14)
            m('cadre', solide(cyl((-.155, .29, .30), (-.170, .40, -.06), .048, 'x', 24, .01)), 'noir')
            m.cyl('cadre', (-.170, .398, -.055), (-.171, .407, -.082), .030, 'chrome', 20)
        # réservoir
        zr, yr = s[1] + .14, s[0]
        m('cadre', loft([(zr, yr - .015, .085, .060), (zr + .08, yr + .045, .130, .095), (zr + .22, yr + .080, .165, .115), (zr + .34, yr + .070, .160, .105), (zr + .44, yr + .025, .105, .060)], 2.7, 26), 'peinture')
        m.tour('cadre', (0, yr + .190, zr + .26), (0, 1, .02), [(0, .012), (.030, .012), (.034, .004), (.034, -.02)], 'chrome', 22)
        # selle et coque arrière
        m('cadre', loft([(s[1] - .20, s[0] + (.055 if sport else .015), .105, .040), (s[1] - .10, s[0] + .000, .125, .045), (s[1], s[0] - .040, .125, .040), (s[1] + .12, s[0] - .045, .085, .040), (s[1] + .19, s[0] - .030, .070, .035)], 2.8), 'cuir')
        top = s[0] + (.10 if sport else .045)
        m('cadre', loft([(-.34, top + .035, .030, .014), (-.24, top + .010, .070, .032), (-.08, top - .040, .105, .055), (.10, s[0] - .070, .120, .055), (.30, s[0] - .115, .115, .045), (.44, s[0] - .125, .100, .030)], 3.0), 'peinture')
        m('cadre', loft([(-.30, top + .055, .050, .012), (-.16, top + .035, .095, .026), (-.02, top + .010, .105, .035), (.10, s[0] + .010, .100, .030)], 2.8), 'cuir')
        m('&feux', [[tuple(np.array(v)) for v in f] for f in solide(boite(-.050, top + .010, -.352, .050, top + .038, -.328, 'x', .008))], 'feu')
        # bavette, plaque, clignotants
        m.tube('cadre', [(0, top - .02, -.24), (0, .60, -.36), (0, .50, -.42)], .014, 'noir', 8)
        m('cadre', solide(barre((0, .60, -.385), (0, .47, -.440), (0, .35, -1), .20, .008)), 'noir')
        m('cadre', solide(barre((0, .593, -.396), (0, .477, -.445), (0, .35, -1), .185, .004)), 'blanc')
        for q in (1, -1):
            n = '&cligno' + ('_g' if q > 0 else '_d')
            m.cyl('cadre', (0, .62, -.36), (q * .10, .625, -.365), .006, 'noir', 8)
            m(n, coussin((q * .125, .626, -.370), (.030, .014, .018), 2.4, 12, 6), 'cligno')
            zc, yc = (emp - .16, .78) if not sport else (emp - .10, .80)
            if not sport:
                m.cyl('guidon', (q * .09, yc, zc), (q * .17, yc, zc), .006, 'noir', 8)
            m(n + ('v' if not sport else 'w'), coussin((q * .195, yc, zc) if not sport else (q * .200, .76, emp - .16), (.030, .014, .020), 2.4, 12, 6), 'cligno')
        # repose-pieds, sélecteur, béquille
        f = C['pied']
        for q in (1, -1):
            m('cadre', solide(barre((q * .135, f[0] + .10, f[1] + .10), (q * .150, f[0], f[1]), (1, 0, 0), .035, .014)), 'alu')
            m.cyl('cadre', (q * .150, f[0], f[1]), (q * .235, f[0], f[1]), .013, 'caoutchouc', 12)
            m.cyl('cadre', (q * .165, f[0] - .01, f[1] + .02), (q * .180, f[0] - .005, f[1] + .15), .007, 'chrome', 8)
            m.cyl('cadre', (q * .170, f[0] - .005, f[1] + .145), (q * .205, f[0] - .005, f[1] + .145), .009, 'caoutchouc', 8)
        m.tube('bequille', [(.125, .24, .55), (.16, .15, .52), (.20, .06, .49)], .012, 'noir', 8)
        aile(m, 'guidon', (C['r'], emp), C['r'] + .022, .072, 25, 150, 'peinture')
        for q in (1, -1):
            m('guidon', solide(barre((q * .070, C['r'] + .22, emp + .03), (q * .098, C['r'] + .10, emp - .035), (1, 0, 0), .05, .006)), 'peinture')
        if not sport:
            # phare rond, compteur, radiateur, ouïes
            y, z = .860, emp - .235
            m.tour('guidon', (0, y, z), (0, -.10, 1), [(0, -.075), (.055, -.055), (.088, .000), (.092, .045), (.086, .054), (.080, .050)], 'noir', 30)
            m('&phares', solide(tour((0, y, z), (0, -.10, 1), [(0, .062), (.045, .060), (.080, .048), (.080, .040), (0, .040)], 'x', 28)), 'phare')
            m('guidon', solide(barre((-.060, 1.005, z - .055), (.060, 1.005, z - .055), (0, .75, -.62), .070, .020)), 'cadran')
            for q in (1, -1):
                m('cadre', loft([(.84, .80, .010, .030), (.93, .77, .016, .062), (1.02, .73, .014, .060), (1.09, .70, .008, .020)], 2.6, 14) if False else [[(v[0] + q * .175, v[1], v[2]) for v in g] for g in loft([(.82, .82, .008, .025), (.92, .79, .018, .068), (1.01, .75, .016, .066), (1.08, .71, .008, .022)], 2.6, 14)], 'peinture')
            m('cadre', solide(boite(-.135, .46, 1.005, .135, .72, 1.040, 'x', .010)), 'noir')
            for k in range(12):
                m('cadre', solide(boite(-.125, .475 + k * .0195, 1.038, .125, .480 + k * .0195, 1.044, 'x', 0)), 'gris')
            m('cadre', loft([(.52, .245, .11, .030), (.70, .230, .13, .045), (.90, .260, .10, .035), (.98, .300, .06, .015)], 3), 'peinture')
            retros(m, C, .335, 1.215, .885, (.27, 1.05, .885))
        else:
            # carénage : tête de fourche et flancs, en coque découpée
            K = Coque(bas=[(.55, .27), (.80, .235), (1.0, .32), (1.10, .56), (1.30, .66), (1.52, .70)], haut=[(.55, .56), (.72, .80), (.95, .90), (1.15, .945), (1.35, .915), (1.52, .80)],
                      avant=[(0, 1.12), (.3, 1.30), (.55, 1.50), (.75, 1.46), (1, 1.30)], arriere=[(0, .60), (.5, .62), (1, .80)], large=[(0, .10), (.2, .165), (.5, .205), (.8, .195), (1, .130)], pav=.42, par=.10, na=2.2, nr=3, galbe=.0, zm=.9)
            reg = [('c', arrondi([(1.02, .30), (1.12, .52), (1.06, .60), (.86, .60), (.74, .50), (.80, .36)], .05), None), ('c', arrondi([(1.06, .64), (1.20, .70), (1.16, .78), (.92, .76)], .03), 'noir'),
                   *[('sf', p, e) for p, e in ((grossi(arrondi([(.045, .775), (.17, .800), (.215, .855), (.10, .835)], .02), .008), 'noir'), (arrondi([(.045, .775), (.17, .800), (.215, .855), (.10, .835)], .02), 'phare'), (mil([(0, .72), (.05, .73), (.06, .76), (0, .755)], .01), 'noir'))],
                   ('c', trait([(.62, .44), (.80, .66), (1.20, .845)], .030), 'blanc')]
            for e, q in decoupe(K, reg, 'peinture', 46, 14).items():
                q = [p if sum((np.cross(np.subtract(p[i], p[0]), np.subtract(p[i + 1], p[0])) for i in range(1, len(p) - 1)), np.zeros(3)) @ (np.mean(p, 0) - (0, .62, np.clip(np.mean(p, 0)[2], .7, 1.1))) > 0 else p[::-1] for p in q]
                q = deux(q)
                m('&phares' if e == 'phare' else 'cadre', q, e)
                m('cadre', interieur(q, .006), 'noir')
            m('cadre', deux(oriente(dessus(K, .98, 9, .02, 40, 6, fondu=(.3, .1)), 'haut')), 'peinture')
            # bulle
            B = [[(x, .935 + .165 * v - .10 * v * (x / .13) ** 2 + .0, 1.26 - .30 * v - (x / .13) ** 2 * .06) for x in np.linspace(-.13, .13, 13)] for v in np.linspace(0, 1, 9)]
            q = [[B[i][j], B[i][j + 1], B[i + 1][j + 1], B[i + 1][j]] for i in range(8) for j in range(12)]
            q = oriente(q, 'haut')
            m('translucent_bulle', q, 'vitre')
            m('translucent_bulle', interieur(q, .003), 'vitre')
            m('cadre', solide(barre((-.060, .925, 1.09), (.060, .925, 1.09), (0, .80, -.60), .075, .018)), 'cadran')
            for s_ in (1, -1):
                c = (s_ * .285, 1.045, 1.18)
                m.tube('cadre', [(s_ * .12, .925, 1.22), (s_ * .24, 1.03, 1.19)], .008, 'noir', 8)
                m('cadre', coussin(c, (.072, .040, .026), 2.6, 16, 8), 'peinture')
                g = [(c[0] + .058 * a, c[1] + .029 * b, c[2] - .0235) for a, b in arrondi([(-1, -1), (1, -1), (1, 1), (-1, 1)], .7, 5)]
                m('cadre', oriente([g], 'dos'), 'miroir')
        return m.o


    def scooter(nom, C):
        m = M()
        emp, s = C['emp'], C['selle']
        ax, haut = fourche(m, dict(C, d1=(.52, C['d0'][1] - .008)), .078, False)
        d0, d1 = np.array(C['d0']), np.array(C['d1'])
        m.cyl('guidon', P2(d0), P2(d1), .022, 'noir')
        commandes(m, C, ax, np.array([d1[0] + .02, d1[1] - .01]), True)
        aile(m, 'guidon', (C['r'], emp), C['r'] + .028, .075, 15, 165, 'peinture')
        # coque arrière, selle
        m('cadre', loft([(-.34, .640, .055, .045), (-.22, .600, .125, .095), (-.02, .555, .160, .130), (.20, .520, .165, .150), (.38, .480, .150, .165), (.50, .440, .120, .150), (.56, .410, .080, .110)], 2.8, 26), 'peinture')
        m('cadre', loft([(-.30, s[0] + .015, .075, .035), (-.16, s[0] + .020, .135, .050), (.02, s[0] + .005, .145, .050), (.12, s[0] - .025, .150, .050), (.34, s[0] - .040, .140, .050), (.50, s[0] - .060, .085, .045), (.56, s[0] - .070, .050, .025)], 2.8, 24), 'cuir')
        # plancher
        m('cadre', loft([(.42, .255, .150, .045), (.60, .245, .175, .040), (.85, .245, .175, .040), (1.00, .275, .150, .050)], 4.5, 24), 'peinture')
        m('cadre', solide(boite(-.165, .282, .50, .165, .292, .95, 'x', .003)), 'caoutchouc')
        for k in range(7):
            m('cadre', solide(boite(-.150, .291, .53 + k * .06, .150, .297, .555 + k * .06, 'x', 0)), 'noir')
        # tablier
        T = [(.27, .960, .150), (.42, 1.020, .200), (.60, 1.010, .215), (.78, .975, .200), (.92, .935, .155)]
        fz, fw = courbe([(y, z) for y, z, _ in T]), courbe([(y, w) for y, _, w in T])
        Y, U = np.linspace(.27, .92, 16), np.linspace(-1, 1, 13)
        g = lambda y, u, d: (float(fw(y)) * u, float(y), float(fz(y)) + d - .085 * abs(u) ** 2.2)
        av = [[g(Y[i], U[j], .055), g(Y[i], U[j + 1], .055), g(Y[i + 1], U[j + 1], .055), g(Y[i + 1], U[j], .055)] for i in range(15) for j in range(12)]
        ar = [[g(Y[i], U[j], .0), g(Y[i + 1], U[j], .0), g(Y[i + 1], U[j + 1], .0), g(Y[i], U[j + 1], .0)] for i in range(15) for j in range(12)]
        m('cadre', av, 'peinture')
        m('cadre', ar, 'plastique')
        bord = [(Y[i], u) for u in (1,) for i in range(16)] + [(Y[-1], u) for u in U[::-1]] + [(Y[i], -1) for i in range(15, -1, -1)]
        m('cadre', oriente([[g(*bord[i], .055), g(*bord[i + 1], .055), g(*bord[i + 1], 0), g(*bord[i], 0)] for i in range(len(bord) - 1)]), 'noir')
        # tête de guidon, phare, compteur
        m('guidon', loft([(d1[1] - .10, d1[0] + .055, .070, .035), (d1[1] - .02, d1[0] + .060, .120, .062), (d1[1] + .06, d1[0] + .045, .115, .068), (d1[1] + .12, d1[0] + .030, .075, .050)], 2.6, 22), 'peinture')
        m('guidon', solide(barre((-.060, d1[0] + .118, d1[1] - .045), (.060, d1[0] + .118, d1[1] - .045), (0, .85, -.5), .070, .014)), 'cadran')
        m.tour('guidon', (0, d1[0] + .035, d1[1] + .115), (0, -.05, 1), [(.030, -.02), (.062, -.01), (.066, .010), (.058, .018)], 'chrome', 26)
        m('&phares', solide(tour((0, d1[0] + .035, d1[1] + .115), (0, -.05, 1), [(0, .026), (.035, .024), (.058, .014), (.058, .004), (0, .004)], 'x', 26)), 'phare')
        for q in (1, -1):
            n = '&cligno' + ('_g' if q > 0 else '_d')
            m(n, coussin((q * .165, .735, 1.005), (.026, .038, .022), 2.6, 12, 6), 'cligno')
            m(n, coussin((q * .115, .615, -.255), (.030, .024, .030), 2.6, 12, 6), 'cligno')
        m('&feux', coussin((0, .640, -.335), (.060, .032, .024), 2.8, 14, 7), 'feu')
        # moteur, silencieux, béquille, porte-bagages, bavette
        m('cadre', loft([(-.06, C['ra'], .040, .075), (.10, .265, .055, .095), (.30, .300, .050, .080), (.42, .310, .035, .050)], 3.2, 18) if False else [[(v[0] + .118, v[1], v[2]) for v in f] for f in loft([(-.08, C['ra'], .034, .070), (.10, .260, .048, .092), (.30, .290, .044, .078), (.42, .300, .030, .045)], 3.2, 18)], 'gris')
        m.tour('cadre', (.165, .285, .28), (1, 0, 0), [(0, .012), (.045, .010), (.055, 0), (.055, -.02)], 'noir', 22)
        m.tube('cadre', bezier([(0, .32, .36), (-.08, .22, .36), (-.12, .22, .28), (-.135, .25, .20)]), .017, 'gris', 10)
        m('cadre', solide(cyl((-.140, .245, .23), (-.150, .320, -.14), .046, 'x', 22, .012)), 'noir')
        m.cyl('cadre', (-.150, .318, -.135), (-.151, .325, -.165), .022, 'chrome', 16)
        for q in (1, -1):
            m.cyl('cadre', (q * .115, C['ra'] + .02, -.02), (q * .10, .52, -.06), .017, 'orange', 12)
        m.tube('cadre', [(-.09, .77, -.24), (-.09, .775, -.40), (.09, .775, -.40), (.09, .77, -.24)], .010, 'chrome', 8)
        m('cadre', solide(barre((0, .555, -.350), (0, .425, -.395), (0, .35, -1), .20, .008)), 'noir')
        m('cadre', solide(barre((0, .547, -.361), (0, .433, -.401), (0, .35, -1), .185, .004)), 'blanc')
        m.tube('bequille', [(.07, .23, .40), (.13, .12, .35), (.15, .04, .33)], .011, 'noir', 8)
        aile(m, 'cadre', (C['ra'], 0), C['ra'] + .035, .070, 60, 175, 'noir')
        retros(m, C, .300, 1.200, .820, (.24, 1.03, .820))
        return m.o


    def bagues(m, n, a, b, ts, r, mat, l=.012):
        """Anneaux de couleur sur un tube de a à b (y, z)."""
        a, b = np.array(a), np.array(b)
        u = (b - a) / np.linalg.norm(b - a)
        for t in ts:
            c = a + (b - a) * t
            m.cyl(n, P2(c - u * l / 2), P2(c + u * l / 2), r, mat, 14)


    def details(nom, C, m):
        """Câbles, durites, boutons, décors : ce qui se voit de près."""
        p, emp = C['poignee'], C['emp']
        d0, d1 = np.array(C['d0']), np.array(C['d1'])
        if nom[:4] == 'velo':
            bb, st = np.array(C['bb']), np.array([C['selle'][0] - .16, C['selle'][1] + .055])
            ville = nom == 'velo_ville'
            bagues(m, 'cadre', bb, st, (.40, .44) if ville else (.36, .39, .62), .0178 if nom != 'velo_vtt' else .0205, 'blanc' if nom != 'velo_course' else 'noir', .010)
            c = d0 * .5 + d1 * .5
            m.tour('cadre', (0, c[0], c[1] + .0235), (0, .25, 1), [(0, .003), (.013, .002), (.015, -.002)], 'chrome', 16)
            q = st + np.array([.035, -.012])
            m('cadre', solide(boite(-.020, q[0] - .016, q[1] - .030, .020, q[0] + .016, q[1] - .020, 'x', .004)), 'rouge')
            for sx in (1, -1):      # câbles de frein
                a = (sx * (p[0] - (.09 if nom != 'velo_course' else 0)), p[1] - .010, p[2] + (.03 if nom != 'velo_course' else .06))
                m.tube('guidon', bezier([a, (sx * .10, p[1] + .02, p[2] + .13), (sx * .02, d1[0] + .02, d1[1] + .12), (sx * .014, d0[0] + .05, d0[1] + .012)], 9), .0028, 'noir', 5)
            if not ville:           # bidon et son support, sur le tube oblique
                u = (d0 - bb) / np.linalg.norm(d0 - bb)
                w = np.array([u[1], -u[0]]) * (1 if u[1] > 0 else -1)
                w = w if w[0] > 0 else -w
                c = bb + u * .20 + w * .068
                k = (d0 - bb) @ u * .26
                m.cyl('cadre', P2(c), P2(c + u * k), .034, 'blanc', 18)
                m.cyl('cadre', P2(c + u * k), P2(c + u * (k + .020)), .026, 'noir', 16)
                m.cyl('cadre', P2(c + u * (k + .020)), P2(c + u * (k + .038)), .010, 'noir', 10)
                bagues(m, 'cadre', c, c + u * k, (.42,), .0348, 'peinture', .040)
                for t in (.12, .72):
                    bagues(m, 'cadre', c, c + u * k, (t,), .0368, 'noir', .008)
                m('cadre', solide(barre(P2(c - w * .036 + u * .01), P2(c - w * .036 + u * k * .9), P2(w), .018, .004)), 'noir')
                bagues(m, 'cadre', bb, d0, (.80, .84), .0222 if nom == 'velo_course' else .0262, 'blanc', .014)
            else:                   # sonnette, antivol
                ax = (d1 - d0) / np.linalg.norm(d1 - d0)
                h = d1 + ax * .075
                q = bezier([P2(h + (.015, .05)), (.10, h[0] + .015, h[1] + .07), (p[0] - .08, p[1], p[2] + .16), (p[0] - .05, p[1], p[2] + .05), (p[0] + .055, p[1] - .003, p[2] - .045)])[6]
                m.tour('guidon', q + (0, .026, 0), (0, 1, 0), [(.004, -.020), (.022, -.006), (.022, .002), (.014, .012), (0, .016)], 'chrome', 18)
                m.tube('cadre', [(.028, .60, .27), (.050, .57, .19), (.050, .50, .15), (.040, .44, .20)], .009, 'noir', 8)
            return
        sport, scoot = nom == 'moto_sport', nom == 'scooter'
        r_ = C['r']
        for sx in ((1, -1) if not scoot else ()):        # durites de frein
            x = .105
            m.tube('guidon', bezier([(sx * (p[0] - .085), p[1] + .020, p[2] + .045), (sx * .13, p[1] - .02, p[2] + .15), (sx * (x + .035), .62, emp - .16), (sx * (x + .030), .48, emp - .09), (sx * (x + .004), r_ + .11, emp - .11)], 14), .0042, 'noir', 6)
        m.tour('guidon', (-(p[0] - .10), p[1] + .034, p[2] + .030), (0, 1, 0), [(0, .026), (.017, .026), (.019, .020), (.017, 0)], 'noir', 16)     # bocal
        m.tour('guidon', (-(p[0] - .10), p[1] + .034, p[2] + .030), (0, 1, 0), [(0, .0275), (.012, .0275), (.012, .024)], 'gris', 14)
        for sx, k, mat in ((1, 0, 'orange'), (1, 1, 'gris'), (-1, 0, 'rouge'), (-1, 1, 'gris')):   # boutons
            x, y, z = sx * (p[0] - .083), p[1] + .012 - k * .020, p[2] - .012
            m('guidon', solide(boite(x - .008, y - .006, z - .004, x + .008, y + .006, z + .002, 'x', .002)), mat)
        # tableau de bord : chiffres et barre de régime
        if scoot:
            c, n, e = np.array([0, d1[0] + .1255, d1[1] - .0490]), np.array([0, .85, -.5]), 'guidon'
        elif sport:
            c, n, e = np.array([0, .9325, 1.0843]), np.array([0, .80, -.60]), 'cadre'
        else:
            c, n, e = np.array([0, 1.0135, emp - .297]), np.array([0, .75, -.62]), 'guidon'
        n = n / np.linalg.norm(n)
        v = np.array([0, -n[2], n[1]])
        for k in range(9):
            q = c + v * .020 + (.040 - k * .010, 0, 0)
            m(e, solide(barre(q - (.0035, 0, 0), q + (.0035, 0, 0), n, .010, .003)), 'rouge' if k > 6 else 'orange' if k > 5 else 'blanc')
        for x, h in ((.016, .026), (-.004, .026), (-.034, .012)):
            q = c - v * .006 + (x, 0, 0)
            m(e, solide(barre(q - (.007, 0, 0), q + (.007, 0, 0), n, h, .003)), 'blanc')
        if scoot:
            for sx in (1, -1):
                m.tube('cadre', bezier([(sx * .150, .545, .43), (sx * .172, .60, .22), (sx * .168, .655, -.02), (sx * .122, .690, -.22)], 14), .0060, 'chrome', 8)
            m('cadre', solide(boite(-.085, .74, .884, .085, .745, .890, 'x', 0)), 'noir')
            m.cyl('cadre', (0, .80, .878), (0, .80, .895), .010, 'chrome', 14)
            m.tube('cadre', [(0, .690, .895), (0, .680, .862), (0, .700, .852)], .006, 'chrome', 8)
            return
        # contacteur, fils de bougie, visserie du carter, coutures de selle
        m.tour('guidon', (0, d1[0] + .030, d1[1] + .010), (0, .94, -.33), [(0, .012), (.012, .012), (.016, .004), (.016, -.01)], 'chrome', 16)
        for x in (.045, -.045) if not sport else ():
            m.tube('cadre', bezier([(x, .72, .87), (x, .77, .84), (x * .5, .74, .74), (x * .4, .69, .68)], 8), .0045, 'rouge', 6)
        for sx in (1, -1):
            for k in range(6):
                a = 2 * math.pi * k / 6
                m.cyl('cadre', (sx * .150, .42 + .066 * math.sin(a), .65 + .066 * math.cos(a)), (sx * .159, .42 + .066 * math.sin(a), .65 + .066 * math.cos(a)), .0055, 'chrome', 6)
            if not sport:          # filet de réservoir
                s_ = C['selle']
                m.tube('cadre', [(sx * .128, s_[0] + .095, s_[1] + .20), (sx * .168, s_[0] + .125, s_[1] + .32), (sx * .170, s_[0] + .125, s_[1] + .42), (sx * .150, s_[0] + .100, s_[1] + .52)], .0045, 'orange', 6)
        y0 = C['selle'][0]
        m.cyl('cadre', (-.158, .30, .30), (-.158, .305, .285), .0505, 'chrome', 22) if not sport else None


    def crampons(nom, C, m, av):
        """Pains de gomme ou rainures de la bande de roulement."""
        r, l = (C['r'], C['l']) if av else (C.get('ra', C['r']), C.get('la', C['l']))
        if nom == 'velo_vtt':
            for k in range(46):
                a = 2 * math.pi * k / 46
                for x, h, w in ((0, .0045, .016) if k % 2 else (.0, .0045, .010), (l * .30, -.002, .011), (-l * .30, -.002, .011)):
                    c = np.array([x, (r + h * .5) * math.sin(a), (r + h * .5) * math.cos(a)])
                    m('roue', solide(barre(c - (w / 2, 0, 0), c + (w / 2, 0, 0), (0, math.sin(a), math.cos(a)), .012, .010)), 'caoutchouc')
        elif nom[:4] != 'velo':
            for k in range(26):
                a = 2 * math.pi * k / 26
                for sx in (1, -1):
                    f = lambda x, b: (sx * x, (r - .012 * (x / (l * .5)) ** 2 * 2.2 + .0006) * math.sin(b), (r - .012 * (x / (l * .5)) ** 2 * 2.2 + .0006) * math.cos(b))
                    b = a + (.5 if sx > 0 else 0) * 2 * math.pi / 26
                    m('roue', solide(barre(f(l * .05, b), f(l * .30, b + .10), (0, math.sin(b), math.cos(b)), .007, .003)), 'dessous')
        else:
            for a in (.6, .6 + math.pi):
                c = np.array([0, r * .55 * math.sin(a), r * .55 * math.cos(a)])
                t = np.array([0, math.cos(a), -math.sin(a)]) * .040
                m('roue', solide(barre(c - t, c + t, (1, 0, 0), .018, .008)), 'orange')


    PE = {'velo_ville': {'creme': ('Crème', (.62, .53, .36)), 'bleu': ('Bleu ciel', (.18, .40, .55)), 'noir': ('Noir', (.015, .015, .018))},
          'velo_vtt': {'orange': ('Orange', (.75, .16, .01)), 'vert': ('Vert', (.10, .38, .06)), 'gris': ('Gris', (.13, .135, .145))},
          'velo_course': {'rouge': ('Rouge', (.50, .012, .016)), 'blanc': ('Blanc', (.80, .80, .79)), 'bleu': ('Bleu', (.015, .09, .40))},
          'moto_roadster': {'gris': ('Gris mat', (.10, .105, .115)), 'bleu': ('Bleu', (.01, .06, .36)), 'rouge': ('Rouge', (.42, .012, .016))},
          'moto_sport': {'vert': ('Vert', (.13, .50, .02)), 'rouge': ('Rouge', (.48, .010, .014)), 'noir': ('Noir', (.012, .012, .015))},
          'scooter': {'menthe': ('Menthe', (.28, .52, .43)), 'blanc': ('Blanc', (.78, .78, .76)), 'rouge': ('Rouge', (.42, .012, .016))}}
    FAB = {'velo_ville': velo, 'velo_vtt': velo, 'velo_course': velo, 'moto_roadster': moto, 'moto_sport': moto, 'scooter': scooter}

    args = sys.argv[sys.argv.index('--') + 1:] if '--' in sys.argv else []
    vite = '--vite' in args
    if '--moteurs' in args:  # icônes seulement : ces moteurs sont déjà dessinés sur les motos
        q = M()
        bloc(q, 0, 0)
        cuit('moteur_moto', 'parts/engines', {'m': q.o['cadre']}, {'': ('', (0, 0, 0))}, 256)
        q = M()
        q('m', loft([(-.24, .02, .045, .080), (-.06, .0, .060, .105), (.14, .03, .055, .090), (.26, .04, .040, .055)], 3.2, 18), 'gris')
        q.tour('m', (.055, .03, .12), (1, 0, 0), [(0, .016), (.050, .014), (.062, 0), (.062, -.03)], 'noir', 24)
        q.tour('m', (.052, .0, -.10), (1, 0, 0), [(0, .014), (.066, .012), (.078, 0), (.078, -.03)], 'noir', 24)
        cuit('moteur_scooter', 'parts/engines', q.o, {'': ('', (0, 0, 0))}, 256)
        q = velo('velo_vtt', COTES['velo_vtt'])
        cuit('pedalier', 'parts/engines', {k: q[k] for k in ('pedalier', 'pedale_g', 'pedale_d')}, {'': ('', (0, 0, 0))}, 256)
        for n in ('moteur_moto', 'moteur_scooter', 'pedalier'):
            os.remove(A + 'objmodels/parts/engines/%s.obj' % n)
            os.remove(A + 'textures/parts/engines/%s.png' % n)
        sys.exit()
    for n in [a for a in args if a[0] != '-'] or FAB:
        C = COTES[n]
        def roue(av):
            m = M()
            m.o = roue_velo(n, C) if n[:4] == 'velo' else roue_moto(n, C, av)
            crampons(n, C, m, av)
            return m.o
        va = roue(True)
        ar = va if n[:4] == 'velo' else roue(False)
        corps = M()
        corps.o = FAB[n](n, C)
        details(n, C, corps)
        p = PE[n]
        if '--roues' in args or not vite:
            cuit('roue_' + n, 'parts/ground', va, {'': ('', (0, 0, 0))}, 256 if n[:4] == 'velo' else 512, 1, vite, not vite)
            if ar is not va:
                cuit('roue_' + n + '_ar', 'parts/ground', ar, {'': ('', (0, 0, 0))}, 512, 1, vite, not vite)
        f = [(va['roue'], (0, C['r'], C['emp']), 1), (ar['roue'], (0, C.get('ra', C['r']), 0), 1)]
        cuit(n, 'vehicles/deux_roues', corps.o, dict(list(p.items())[:1]) if vite else p, 1024, 1, vite, not vite, [((.0, C['selle'][0] + .85, C['selle'][1]), (0, C['selle'][0] + .2, C['selle'][1] + 1.0), 80)], fantomes=f)

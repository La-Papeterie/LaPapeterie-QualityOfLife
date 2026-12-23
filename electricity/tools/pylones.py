"""Supports de ligne aérienne : maillages, texture commune et icônes. Usage : python tools/pylones.py (depuis electricity/).
Trop grands pour une cuisson Blender utile : la géométrie est calculée ici. Unités : blocs, x et z depuis le centre du pied, face au nord.
Les accroches des fils doivent rester celles de PylonStyle.java."""
import math, struct
import numpy as np
from PIL import Image, ImageDraw, ImageFilter

A = 'src/main/resources/assets/electricity/'
# zone de chaque matière dans la texture : u0, v0, largeur, hauteur, et teinte moyenne pour les icônes
MAT = dict(acier=(0, 0, .5, .5, (158, 166, 172)), bois=(.5, 0, .5, .5, (122, 92, 64)), beton=(0, .5, .5, .5, (170, 167, 158)), verre=(.5, .5, .25, .5, (92, 148, 140)), noir=(.75, .5, .25, .5, (52, 55, 60)))


def texture():
    r, n = np.random.default_rng(3), 128
    im = Image.new('RGB', (256, 256))

    def bruit(w, h, fx, fy, k):
        b = Image.fromarray((r.random((max(2, h // fy), max(2, w // fx))) * 255).astype(np.uint8)).resize((w, h), Image.BICUBIC)
        return (np.asarray(b, float) / 255 - .5)[..., None] * k

    def pose(x, y, w, h, c, *b):
        im.paste(Image.fromarray(np.clip(np.array(c, float) + sum(b) + (r.random((h, w)) - .5)[..., None] * 8, 0, 255).astype(np.uint8)), (x, y))
    pose(0, 0, n, n, MAT['acier'][4], bruit(n, n, 9, 9, 34), bruit(n, n, 40, 3, 14))  # galvanisation fleurie
    pose(n, 0, n, n, MAT['bois'][4], bruit(n, n, 3, 64, 60), bruit(n, n, 20, 30, 26))
    pose(0, n, n, n, MAT['beton'][4], bruit(n, n, 30, 30, 22), bruit(n, n, 3, 3, 16))
    pose(n, n, 64, n, MAT['verre'][4], bruit(64, n, 16, 16, 26))
    pose(n + 64, n, 64, n, MAT['noir'][4], bruit(64, n, 8, 8, 12))
    im.save(A + 'textures/block/pylon.png')
    fil = np.full((16, 16, 3), (44, 46, 50), float)
    fil[:, 5:9] += 26  # reflet le long du fil
    Image.fromarray(fil.astype(np.uint8)).save(A + 'textures/block/line.png')


class Forme:
    def __init__(s): s.q = []  # (4 points, 4 normales, 4 uv, matière)

    def quad(s, p, n, uv, m): s.q.append(([np.array(a, float) for a in p], [np.array(a, float) / max(1e-9, np.linalg.norm(a)) for a in n], uv, m))

    def fuseau(s, a, b, r0, r1, m, cotes=4, bouts=False, plat=None, tour=0.0):
        """Poutre ou mât de a à b. plat : (demi-largeur, demi-épaisseur) à la place d'un rayon."""
        a, b = np.array(a, float), np.array(b, float)
        d = b - a
        l = np.linalg.norm(d)
        d /= l
        u = np.cross(d, (0, 0, 1) if abs(d[2]) < .9 else (1, 0, 0))
        u /= np.linalg.norm(u)
        w = np.cross(d, u)
        lisse = cotes > 4

        def c(k):
            t = 2 * math.pi * (k + (0 if lisse else .5)) / cotes + tour
            return u * math.cos(t) + w * math.sin(t)
        k0 = 1 if lisse else math.sqrt(2)
        rep = max(.25, min(1, l / 4))
        for k in range(cotes):
            e, f = c(k), c(k + 1)
            n = (e, f, f, e) if lisse else (e + f,) * 4
            x0, x1 = (k / cotes, (k + 1) / cotes) if lisse else (.1 + .2 * k, .3 + .2 * k)
            s.quad([a + e * r0 * k0, a + f * r0 * k0, b + f * r1 * k0, b + e * r1 * k0], n, [(x0, rep), (x1, rep), (x1, 0), (x0, 0)], m)
        if bouts:
            for p, r, sens in ((a, r0, -1), (b, r1, 1)):
                for k in range(0, cotes, 2):
                    s.quad([p, p + c(k) * r * k0, p + c(k + 1) * r * k0, p + c(k + 2) * r * k0], (d * sens,) * 4, [(.5, .5), (.3, .3), (.5, .2), (.7, .3)], m)

    def boite(s, x0, y0, z0, x1, y1, z1, m):
        c = np.array([(x0 + x1) / 2, (y0 + y1) / 2, (z0 + z1) / 2])
        h = np.array([x1 - x0, y1 - y0, z1 - z0]) / 2
        for ax in range(3):
            for sg in (-1, 1):
                n = np.zeros(3)
                n[ax] = sg
                i, j = (ax + 1) % 3, (ax + 2) % 3
                p = []
                for a, b in ((-1, -1), (1, -1), (1, 1), (-1, 1)):
                    v = c.copy()
                    v[ax] += sg * h[ax]
                    v[i] += a * h[i]
                    v[j] += b * h[j]
                    p.append(v)
                k = (min(1, h[i]), min(1, h[j]))
                s.quad(p, (n,) * 4, [(0, 0), (k[0], 0), (k[0], k[1]), (0, k[1])], m)

    def chaine(s, x, y, z, l, dessous=True, cotes=8, r=.13):
        """Isolateur à assiettes : suspendu sous (x, y, z), ou rigide posé dessus."""
        sg = -1 if dessous else 1
        s.fuseau((x, y, z), (x, y + sg * l, z), .025, .025, 'noir')
        n = max(2, round(l / .16))
        for i in range(n):
            y0 = y + sg * (l * .12 + i * l * .78 / n)
            s.fuseau((x, y0, z), (x, y0 + sg * .07, z), r * (.35 if dessous else 1), r * (1 if dessous else .35), 'verre', cotes)
            s.fuseau((x, y0 + sg * .07, z), (x, y0 + sg * .085, z), r * (1 if dessous else .35), .03, 'verre', cotes)
        s.fuseau((x, y + sg * l, z - .1), (x, y + sg * l, z + .1), .035, .035, 'noir')

    def treillis(s, niveaux, w=.075, d=.04):
        """Corps à quatre montants : niveaux [(y, demi-largeur)], diagonales croisées sur chaque face."""
        co = ((-1, -1), (1, -1), (1, 1), (-1, 1))
        for i, ((y0, a), (y1, b)) in enumerate(zip(niveaux, niveaux[1:])):
            for k in range(4):
                (x, z), (x2, z2) = co[k], co[(k + 1) % 4]
                s.fuseau((x * a, y0, z * a), (x * b, y1, z * b), w, w, 'acier')
                s.fuseau((x * a, y0, z * a), (x2 * b, y1, z2 * b), d, d, 'acier')
                s.fuseau((x2 * a, y0, z2 * a), (x * b, y1, z * b), d, d, 'acier')
                s.fuseau((x * b, y1, z * b), (x2 * b, y1, z2 * b), d, d, 'acier')

    def bras(s, y, corps, bout, h, d=.045):
        """Console triangulaire du corps jusqu'à x = bout."""
        g = 1 if bout > 0 else -1
        t = (bout, y, 0)
        for z in (-corps, corps):
            s.fuseau((g * corps, y, z), t, d, d, 'acier')
            s.fuseau((g * corps, y + h, z), t, d, d, 'acier')
        for f in (.33, .62):
            x, e, k = g * corps + (bout - g * corps) * f, corps * (1 - f), h * (1 - f)
            for z in (-e, e): s.fuseau((x, y, z), (x, y + k, z), .025, .025, 'acier')
            s.fuseau((x, y, -e), (x, y, e), .025, .025, 'acier')
            s.fuseau((g * corps + (bout - g * corps) * (f - .33), y + h * (1.33 - f), corps * (1.33 - f)), (x, y, e), .022, .022, 'acier')
            s.fuseau((g * corps + (bout - g * corps) * (f - .33), y + h * (1.33 - f), -corps * (1.33 - f)), (x, y, -e), .022, .022, 'acier')

    def ecrit(s, nom):
        with open(A + f'meshes/{nom}.mesh', 'wb') as o:
            o.write(struct.pack('>i', len(s.q)))
            for p, n, uv, m in s.q:
                u0, v0, w, h, _ = MAT[m]
                g = np.cross(p[1] - p[0], p[2] - p[0]) + np.cross(p[2] - p[0], p[3] - p[0])
                ordre = range(4) if np.dot(g, sum(n)) >= 0 else (3, 2, 1, 0)
                for i in ordre:
                    o.write(struct.pack('>8f', p[i][0] + .5, p[i][1], p[i][2] + .5, u0 + w * (.02 + .96 * uv[i][0]), v0 + h * (.02 + .96 * uv[i][1]), *n[i]))
        print(nom, len(s.q), 'quads')

    def icone(s, nom, lacet=32, tangage=14, px=128):
        k = 4
        a, b = math.radians(lacet), math.radians(tangage)
        R = np.array([[1, 0, 0], [0, math.cos(b), -math.sin(b)], [0, math.sin(b), math.cos(b)]]) @ np.array([[-math.cos(a), 0, -math.sin(a)], [0, 1, 0], [math.sin(a), 0, -math.cos(a)]])
        Q = sorted((([R @ v for v in p], R @ (sum(n) / 4), m) for p, n, _, m in s.q), key=lambda t: sum(v[2] for v in t[0]))
        P = np.array([v for q in Q for v in q[0]])
        lo, hi = P.min(0), P.max(0)
        e = (px * k * .94) / max(hi[0] - lo[0], hi[1] - lo[1])
        im = Image.new('RGBA', (px * k, px * k))
        d = ImageDraw.Draw(im)
        L = np.array((.45, .7, .55)) / np.linalg.norm((.45, .7, .55))
        for p, n, m in Q:
            if n[2] < -.05: continue
            f = .55 + .55 * max(0, float(np.dot(n, L)))
            pt = [(px * k / 2 + (v[0] - (lo[0] + hi[0]) / 2) * e, px * k / 2 - (v[1] - (lo[1] + hi[1]) / 2) * e) for v in p]
            c = tuple(int(min(255, x * f)) for x in MAT[m][4]) + (255,)
            d.polygon(pt, fill=c)
            d.line(pt + pt[:1], fill=c, width=5)  # un treillis fin disparaîtrait à cette taille
        im.resize((px, px), Image.LANCZOS).save(A + f'textures/item/{nom}.png')


texture()
F = Forme()
F.boite(-.42, 0, -.42, .42, .25, .42, 'beton')
for x in (-2.1, 2.1):
    for z in (-2.1, 2.1): F.boite(x - .32, 0, z - .32, x + .32, .3, z + .32, 'beton')
F.treillis([(.2, 2.1), (3.6, 1.8), (6.6, 1.52), (9.2, 1.27), (11.4, 1.06), (13.2, .9), (14.5, .8), (16.4, .72), (18.5, .64), (20.5, .58), (22.5, .52), (23.4, .5)], .085, .042)
for x in (-1, 1):
    for z in (-1, 1): F.fuseau((x * .5, 23.4, z * .5), (0, 24.9, 0), .06, .03, 'acier')
for y, x in ((14.5, 4.5), (18.5, 5.5), (22.5, 3.8)):
    for g in (-1, 1):
        F.bras(y, .8 if y < 15 else .64 if y < 19 else .52, g * x, .95)
        F.chaine(g * x, y, 0, 1.3)
F.ecrit('pylon_giant')
F.icone('pylon_giant')

F = Forme()
F.boite(-.42, 0, -.42, .42, .25, .42, 'beton')
for x in (-1.1, 1.1):
    for z in (-1.1, 1.1): F.boite(x - .26, 0, z - .26, x + .26, .28, z + .26, 'beton')
F.treillis([(.2, 1.1), (2.8, .97), (5.2, .85), (7.4, .74), (9.4, .64), (11.2, .56), (13, .5), (13.9, .48)], .07, .036)
for g in (-1, 1):
    F.bras(13, .5, g * 4.2, .9)
    F.chaine(g * 4.2, 13, 0, 1.3)
    for z in (-.48, .48): F.fuseau((g * .48, 13.9, z), (g * 1.6, 15.7, 0), .045, .03, 'acier')
    F.fuseau((g * 1.75, 13.62, 0), (g * 1.6, 15.7, 0), .04, .03, 'acier')
F.fuseau((-.5, 13, 0), (.5, 13, 0), .05, .05, 'acier')
F.chaine(0, 13, 0, 1.3)
F.ecrit('pylon_lattice')
F.icone('pylon_lattice')

F = Forme()
F.boite(-.62, 0, -.62, .62, .2, .62, 'beton')
F.fuseau((0, .2, 0), (0, .3, 0), .5, .5, 'acier', 16, True)
for y0, y1, r0, r1 in ((.2, 6, .38, .32), (6, 12, .3, .23), (12, 16.6, .21, .14)): F.fuseau((0, y0, 0), (0, y1, 0), r0, r1, 'acier', 16, True)
for k in range(8):
    a = k * math.pi / 4
    F.fuseau((.44 * math.cos(a), .3, .44 * math.sin(a)), (.44 * math.cos(a), .4, .44 * math.sin(a)), .035, .035, 'noir', 6, True)
for g, y in ((-1, 13), (1, 14.7), (-1, 16.4)):
    pts = [(g * 2.6 * t, y - .55 + .55 * math.sin(t * math.pi / 2), 0) for t in np.linspace(0, 1, 7)]
    for i, (p, q) in enumerate(zip(pts, pts[1:])): F.fuseau(p, q, .13 - .011 * i, .13 - .011 * (i + 1), 'acier', 8, i == 5)
    F.chaine(g * 2.6, y, 0, 1.3, r=.15)
F.ecrit('pylon_tube')
F.icone('pylon_tube')

F = Forme()
for y0, y1, a, b in ((0, 5, .27, .215), (5, 10, .215, .16)):
    F.fuseau((0, y0, 0), (0, y1, 0), a, b, 'beton', 4, True, tour=math.pi / 2)
for z in (-.24, .24): F.boite(-1.45, 8.88, z - .05, 1.45, 9.02, z + .05, 'acier')
for x in (-1.3, 1.3):
    F.boite(x - .1, 8.94, -.3, x + .1, 9.03, .3, 'acier')
    F.chaine(x, 9.0, 0, .45, False, 10)
    for z in (-.24, .24): F.fuseau((x * .75, 8.9, z), (0, 8.1, z), .03, .03, 'acier')
F.chaine(0, 9.98, 0, .42, False, 10)
F.ecrit('pole_concrete')
F.icone('pole_concrete')

F = Forme()
for y0, y1, a, b in ((0, 4, .21, .18), (4, 7.95, .18, .15)): F.fuseau((0, y0, 0), (0, y1, 0), a, b, 'bois', 12, True)
F.boite(-1.25, 7.1, -.28, 1.25, 7.32, -.12, 'bois')
for g in (-1, 1): F.fuseau((g * .75, 7.12, -.3), (0, 6.4, -.2), .03, .03, 'acier')
for y in (1.6, 7.0): F.fuseau((0, y, 0), (0, y + .09, 0), .205 if y < 4 else .165, .2 if y < 4 else .162, 'noir', 12)
F.fuseau((0, 7.2, -.32), (0, 7.2, .2), .035, .035, 'noir', 6, True)
for x in (-1.1, .45, 1.1):
    F.fuseau((x, 7.32, -.2), (x, 7.4, 0), .025, .025, 'noir')
    F.chaine(x, 7.33, 0, .42, False, 10, .11)
F.ecrit('pole_wood')
F.icone('pole_wood')

F = Forme()
F.boite(-.12, .3, .42, .12, .72, .5, 'acier')
F.boite(-.05, .4, -.1, .05, .48, .44, 'acier')
F.fuseau((0, .34, .42), (0, .42, .02), .025, .025, 'acier')
F.boite(-.45, .32, -.16, .45, .4, -.08, 'acier')
for x in (-.36, 0, .36): F.chaine(x, .39, -.12, .24, False, 10, .075)
for x in (-.36, .36): F.fuseau((x, .6, -.12), (0, .5, .46), .014, .014, 'noir')
F.ecrit('line_anchor')
F.icone('line_anchor', 38, 24)

# bobine de câble
F = Forme()
for z in (-.36, .28): F.fuseau((0, 0, z), (0, 0, z + .08), .56, .56, 'bois', 24, True)
for i in range(9): F.fuseau((0, 0, -.28 + i * .062), (0, 0, -.28 + (i + 1) * .062), .43 if i % 2 else .4, .4 if i % 2 else .43, 'noir', 24)
F.fuseau((0, 0, -.42), (0, 0, .42), .1, .1, 'acier', 12, True)
F.fuseau((.42, -.06, .1), (.62, -.5, .1), .03, .03, 'noir', 6, True)
F.icone('overhead_line', 40, 20)

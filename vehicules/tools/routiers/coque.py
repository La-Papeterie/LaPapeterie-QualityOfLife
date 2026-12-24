"""Carrosseries lissées : deux coques (caisse et pavillon) montées par niveaux, dont les vitres, feux, joints et portières sont découpés au trait.

Repère : x gauche, y haut (sol à 0), z avant (essieu arrière à 0), en mètres. On ne décrit que la moitié gauche.
"""
import math
import bmesh, bpy
import numpy as np


def courbe(pts):
    """Interpolation cubique monotone : pas de bosse entre deux points."""
    p = sorted(pts)
    x, y = np.array([a for a, _ in p], float), np.array([b for _, b in p], float)
    if len(x) == 1:
        return lambda v: np.full_like(np.asarray(v, float), y[0])
    h, d = np.diff(x), np.diff(y) / np.diff(x)
    m = np.zeros(len(x))
    m[0], m[-1] = d[0], d[-1]
    for i in range(1, len(x) - 1):
        if d[i - 1] * d[i] > 0:
            a, b = 2 * h[i] + h[i - 1], h[i] + 2 * h[i - 1]
            m[i] = (a + b) / (a / d[i - 1] + b / d[i])

    def f(v):
        v = np.clip(np.asarray(v, float), x[0], x[-1])
        i = np.clip(np.searchsorted(x, v) - 1, 0, len(x) - 2)
        t = (v - x[i]) / h[i]
        return (2 * t ** 3 - 3 * t ** 2 + 1) * y[i] + (t ** 3 - 2 * t ** 2 + t) * h[i] * m[i] + (-2 * t ** 3 + 3 * t ** 2) * y[i + 1] + (t ** 3 - t ** 2) * h[i] * m[i + 1]
    return f


class Coque:
    """Niveaux t de 0 (bas) à 1 (haut) ; a de 0 (milieu avant) à 1 (milieu arrière)."""

    def __init__(self, bas, haut, avant, arriere, large, pav=.7, par=.35, na=2.5, nr=3.0, galbe=.03, zm=None, relief=None):
        """pav, par : profondeur des arrondis avant et arrière ; na, nr : plus grand, plus carré ; galbe : resserrement vers les bouts."""
        self.bas, self.haut, self.avant, self.arriere, self.large = map(courbe, (bas, haut, avant, arriere, large))
        self.pav, self.par = courbe(pav) if isinstance(pav, list) else courbe([(0, pav)]), courbe(par) if isinstance(par, list) else courbe([(0, par)])
        self.na, self.nr, self.galbe, self.zm = na, nr, galbe, zm
        self.relief = relief
        self.tables = {}

    def contour(self, t):
        k = round(float(t), 4)
        if k in self.tables:
            return self.tables[k]
        zf, zr, w, df, dr = (float(f(t)) for f in (self.avant, self.arriere, self.large, self.pav, self.par))
        th = np.linspace(0, math.pi / 2, 70)
        s, c = np.sin(th), np.cos(th)
        x1, z1 = s ** (2 / self.na), zf - df + df * c ** (2 / self.na)
        x3, z3 = s[::-1] ** (2 / self.nr), zr + dr - dr * c[::-1] ** (2 / self.nr)
        z2 = np.linspace(z1[-1], z3[0], 60)[1:-1]
        z = np.concatenate([z1, z2, z3])
        zm = self.zm if self.zm is not None else (zf + zr) / 2
        x = np.concatenate([x1, np.ones_like(z2), x3]) * w * (1 - self.galbe * ((z - zm) / ((zf - zr) / 2)) ** 2)
        l = np.concatenate([[0], np.cumsum(np.hypot(np.diff(x), np.diff(z)))])
        self.tables[k] = (l / l[-1], x, z)
        return self.tables[k]

    def long(self, t):
        _, x, z = self.contour(t)
        return float(np.hypot(np.diff(x), np.diff(z)).sum())

    def deroule(self, s, y, dos=False):
        """Point donné par sa distance au milieu, le long de la tôle, et sa hauteur."""
        z = float((self.arriere if dos else self.avant)(.5))
        for _ in range(12):
            t = float(np.clip(self.niveau(y, z), 0, 1))
            a = s / self.long(t)
            a = 1 - a if dos else a
            z = float(np.interp(a, *[self.contour(t)[i] for i in (0, 2)]))
        return a, t

    def xz(self, a, t):
        q, x, z = self.contour(t)
        return np.interp(a, q, x), np.interp(a, q, z)

    def p(self, a, t):
        x, z = self.xz(a, t)
        b = float(self.bas(z))
        y = b + t * (float(self.haut(z)) - b)
        if self.relief and x > .3:
            x = x + self.relief(float(z), y) * min(1, (x - .3) / .3)
        return np.array([x, y, z])

    def niveau(self, y, z):
        b = float(self.bas(z))
        return (y - b) / (float(self.haut(z)) - b)

    # un point donné de côté (z, y), de face ou de dos (x, y) : son (a, t)
    def cote(self, z, y):
        t = float(np.clip(self.niveau(y, z), 0, 1))
        q, _, Z = self.contour(t)
        return float(np.interp(-z, -Z, q)), t

    def face(self, x, y, dos=False):
        z = float((self.arriere if dos else self.avant)(.5))
        a = t = 0
        for _ in range(12):
            t = float(np.clip(self.niveau(y, z), 0, 1))
            q, X, Z = self.contour(t)
            n = 70
            a = float(np.interp(abs(x), X[:n], q[:n])) if not dos else float(np.interp(-abs(x), -X[-n:], q[-n:]))
            if x < 0:
                a = 2 - a if dos else -a
            z = float(np.interp(a, q, Z))
        return a, t


def fin(pts, pas=.05):
    r = []
    for i, p in enumerate(pts):
        q = pts[(i + 1) % len(pts)]
        n = max(1, int(math.hypot(q[0] - p[0], q[1] - p[1]) / pas))
        r += [(p[0] + (q[0] - p[0]) * k / n, p[1] + (q[1] - p[1]) * k / n) for k in range(n)]
    return r


def arrondi(pts, r, n=4):
    """Coins arrondis d'un contour ; r : un rayon, ou un par point."""
    out = []
    for i, p in enumerate(pts):
        a, b = np.array(pts[i - 1], float), np.array(pts[(i + 1) % len(pts)], float)
        p = np.array(p, float)
        q = r[i] if isinstance(r, (list, tuple)) else r
        u, v = a - p, b - p
        lu, lv = np.linalg.norm(u), np.linalg.norm(v)
        q = min(q, lu * .45, lv * .45)
        if q < 1e-4:
            out.append(tuple(p))
            continue
        u, v = p + u / lu * q, p + v / lv * q
        out += [tuple((1 - t) ** 2 * u + 2 * t * (1 - t) * p + t * t * v) for t in np.linspace(0, 1, n + 1)]
    return out


def mil(pts, r, n=4):
    """Contour posé sur le milieu de la voiture : ses points du milieu restent vifs."""
    return arrondi(pts, [0 if p[0] <= .011 else r for p in pts], n)


def grossi(pts, d):
    """Contour élargi de d (approché, vers l'extérieur)."""
    n = len(pts)
    P = np.array(pts, float)
    aire = sum(P[i][0] * P[(i + 1) % n][1] - P[(i + 1) % n][0] * P[i][1] for i in range(n))
    s = 1 if aire > 0 else -1
    out = []
    for i in range(n):
        a, b = P[i] - P[i - 1], P[(i + 1) % n] - P[i]
        a, b = a / (np.linalg.norm(a) + 1e-9), b / (np.linalg.norm(b) + 1e-9)
        m = np.array([a[1] + b[1], -a[0] - b[0]]) * s
        l = np.linalg.norm(m)
        out.append(tuple(P[i] + m / (l + 1e-9) * d * min(2.2, 2 / max(l, .5))))
    return out


def trait(pts, e=.006):
    """Ligne épaisse ouverte, en contour fermé."""
    P = np.array(pts, float)
    T = np.gradient(P, axis=0)
    T /= np.linalg.norm(T, axis=1)[:, None] + 1e-9
    N = np.stack([-T[:, 1], T[:, 0]], 1) * e / 2
    return [tuple(p) for p in P + N] + [tuple(p) for p in (P - N)[::-1]]


def cercle(c, r, n=36):
    return [(c[0] + r * math.cos(2 * math.pi * k / n), c[1] + r * math.sin(2 * math.pi * k / n)) for k in range(n)]


def dedans(P, x, y):
    c = False
    for i in range(len(P)):
        (x0, y0), (x1, y1) = P[i - 1], P[i]
        if (y0 > y) != (y1 > y) and x < (x1 - x0) * (y - y0) / (y1 - y0) + x0:
            c = not c
    return c


def decoupe(coque, regions, defaut, na=60, nt=12, ts=None, a0=0., a1=1., K=5.0):
    """regions : [(vue, contour, étiquette)], la dernière l'emporte ; vue : 'c' (z, y), 'f' de face ou 'd' de dos (x, y), 'sf' ou 'sd' déroulé depuis le milieu avant ou arrière.
    Rend {étiquette: [polygones de points 3D]}."""
    bm = bmesh.new()
    A = np.linspace(a0, a1, na + 1)
    T = np.linspace(0, 1, nt + 1) if ts is None else np.array(ts)
    V = [[bm.verts.new((a * K, t, 0)) for t in T] for a in A]
    for i in range(len(A) - 1):
        for j in range(len(T) - 1):
            bm.faces.new((V[i][j], V[i + 1][j], V[i + 1][j + 1], V[i][j + 1]))
    R = []
    for vue, c, e in regions:
        q = []
        for u, v in fin([(-.06 if vue != 'c' and u <= .011 else u, v) for u, v in c], .06):  # les tracés du milieu débordent de l'autre côté
            a, t = coque.cote(u, v) if vue == 'c' else coque.deroule(u, v, vue == 'sd') if vue[0] == 's' else coque.face(u, v, vue == 'd')
            q.append((a * K, t))
        q = [p for i, p in enumerate(q) if math.hypot(p[0] - q[i - 1][0], p[1] - q[i - 1][1]) > 1e-5]
        R.append((q, e))
        for i in range(len(q)):
            p0, p1 = q[i - 1], q[i]
            d = (p1[0] - p0[0], p1[1] - p0[1])
            l = math.hypot(*d)
            if l < 1e-6:
                continue
            x0, x1, y0, y1 = min(p0[0], p1[0]) - 1e-5, max(p0[0], p1[0]) + 1e-5, min(p0[1], p1[1]) - 1e-5, max(p0[1], p1[1]) + 1e-5
            pres = []
            for f in bm.faces:
                xs, ys = [w.co.x for w in f.verts], [w.co.y for w in f.verts]
                if max(xs) > x0 and min(xs) < x1 and max(ys) > y0 and min(ys) < y1:
                    pres.append(f)
            if pres:
                g = list({e_ for f in pres for e_ in f.edges}) + list({w for f in pres for w in f.verts}) + pres
                bmesh.ops.bisect_plane(bm, geom=g, dist=1e-6, plane_co=(p0[0], p0[1], 0), plane_no=(-d[1] / l, d[0] / l, 0))
    out = {}
    for f in bm.faces:
        c = f.calc_center_median()
        e = defaut
        for q, n in R:
            if dedans(q, c.x, c.y):
                e = n
        if e is None:
            continue
        out.setdefault(e, []).append([tuple(coque.p(w.co.x / K, w.co.y)) for w in f.verts])
    bm.free()
    return out


def dessus(coque, z0, z1, bombe, na=60, nx=8, creux=None, fondu=(.5, .3)):
    """Capot ou toit : du bord haut de la coque vers le milieu, entre z0 et z1 ; fondu : longueur où le bombé apparaît à l'avant et à l'arrière."""
    q, X, Z = coque.contour(1)
    zs = [float(z) for z in np.interp(np.linspace(0, 1, na + 1), q, Z) if z0 < z <= z1]
    if z0 > Z[-1]:
        zs.append(z0)
    else:
        zs.append(float(Z[-1]))
    lis = lambda v: (lambda k: k * k * (3 - 2 * k))(min(1, max(0, v)))
    P = []
    for z in zs:
        w = float(np.interp(-z, -Z, X))
        k = lis((Z[0] - z) / fondu[0]) * lis((z - Z[-1]) / fondu[1])
        r = []
        for v in np.linspace(0, 1, nx + 1):
            y = float(coque.haut(z)) + bombe * k * (1 - v ** 2.2)
            if creux:
                y += creux(v * w, z) * k
            r.append((v * w, y, z))
        P.append(r)
    out = []
    for i in range(len(P) - 1):
        for j in range(nx):
            f = [P[i][j], P[i][j + 1], P[i + 1][j + 1], P[i + 1][j]]
            f = [p for n, p in enumerate(f) if math.dist(p, f[n - 1]) > 1e-5]
            if len(f) > 2:
                out.append(f)
    return out


def anneau(bas, haut, zmax, n=60):
    """Épaulement entre la caisse et le pavillon, en arrière de zmax."""
    out, pr = [], None
    for a in np.linspace(0, 1, n + 1):
        x, z = haut.xz(a, 0)
        if z > zmax:
            continue
        # même direction sur la caisse
        q, X, Z = bas.contour(1)
        if a < .93:
            xb, zb = float(np.interp(-z, -Z, X)), z
        else:
            xb, zb = bas.xz(a, 1)
        p, r = (float(x), float(haut.bas(z)), float(z)), (float(xb), float(bas.haut(zb)), float(zb))
        if pr:
            out.append([pr[0], pr[1], r, p])
        pr = (p, r)
    return out

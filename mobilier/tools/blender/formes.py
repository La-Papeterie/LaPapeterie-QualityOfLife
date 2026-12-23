"""Briques de modélisation : tout est en pixels Minecraft (16 = 1 bloc), repère du jeu (x est, y haut, z sud), appareil face au nord (-z)."""
import math
import numpy as np


class Part:
    def __init__(self, verts, faces, mat, smooth=40.0):
        self.v, self.f, self.mat, self.smooth = [tuple(map(float, p)) for p in verts], [tuple(f) for f in faces], mat, smooth


def _frame(d):
    d = np.asarray(d, float)
    d /= np.linalg.norm(d)
    a = np.array([0, 1.0, 0]) if abs(d[1]) < 0.9 else np.array([1.0, 0, 0])
    u = np.cross(a, d)
    u /= np.linalg.norm(u)
    return d, u, np.cross(d, u)


def tube(points, r, mat, seg=12, caps=(True, True), radii=None):
    """Tube le long d'une polyligne, repère transporté (pas de vrille). radii : un rayon par point."""
    P = [np.asarray(p, float) for p in points]
    n = len(P)
    rad = radii or [r] * n
    T = []
    for i in range(n):
        a = P[min(i + 1, n - 1)] - P[max(i - 1, 0)]
        T.append(a / np.linalg.norm(a))
    _, u, _ = _frame(T[0])
    V, F = [], []
    for i in range(n):
        u = u - T[i] * np.dot(u, T[i])
        u /= np.linalg.norm(u)
        w = np.cross(T[i], u)
        for k in range(seg):
            t = 2 * math.pi * k / seg
            V.append(P[i] + rad[i] * (math.cos(t) * u + math.sin(t) * w))
    for i in range(n - 1):
        for k in range(seg):
            a, b = i * seg + k, i * seg + (k + 1) % seg
            F.append((a, b, b + seg, a + seg))
    if caps[0]:
        F.append(tuple(reversed(range(seg))))
    if caps[1]:
        F.append(tuple((n - 1) * seg + k for k in range(seg)))
    return Part(V, F, mat)


def arc(c, r, a0, a1, plane, n=8):
    """Points d'un arc. plane : (axe u, axe v) ; angles en degrés."""
    u, v = (np.asarray(p, float) for p in plane)
    return [np.asarray(c, float) + r * (math.cos(math.radians(t)) * u + math.sin(math.radians(t)) * v) for t in np.linspace(a0, a1, n + 1)]


def lathe(base, axis, profile, mat, seg=24, smooth=40.0):
    """Solide de révolution. profile : [(rayon, hauteur le long de l'axe)]. Un rayon nul ferme."""
    d, u, w = _frame(axis)
    base = np.asarray(base, float)
    V, F, rings = [], [], []
    for r, h in profile:
        if r <= 1e-6:
            rings.append([len(V)])
            V.append(base + d * h)
        else:
            rings.append(list(range(len(V), len(V) + seg)))
            V += [base + d * h + r * (math.cos(2 * math.pi * k / seg) * u + math.sin(2 * math.pi * k / seg) * w) for k in range(seg)]
    for a, b in zip(rings, rings[1:]):
        for k in range(seg):
            k2 = (k + 1) % seg
            if len(a) == 1 and len(b) == 1:
                continue
            if len(a) == 1:
                F.append((a[0], b[k2], b[k]))
            elif len(b) == 1:
                F.append((a[k], a[k2], b[0]))
            else:
                F.append((a[k], a[k2], b[k2], b[k]))
    return Part(V, F, mat, smooth)


def disc_plate(c, axis, r, h, bevel, mat, seg=32):
    """Disque épais aux bords adoucis, posé sur c, épaisseur h le long de l'axe."""
    b = bevel
    return lathe(c, axis, [(0, 0), (r - b, 0), (r - b * 0.3, b * 0.3), (r, b), (r, h - b), (r - b * 0.3, h - b * 0.3), (r - b, h), (0, h)], mat, seg)


def _round_rect(x0, y0, x1, y1, r, n):
    pts = []
    for cx, cy, a in ((x1 - r, y1 - r, 0), (x0 + r, y1 - r, 90), (x0 + r, y0 + r, 180), (x1 - r, y0 + r, 270)):
        for k in range(n + 1):
            t = math.radians(a + 90 * k / n)
            pts.append((cx + r * math.cos(t), cy + r * math.sin(t)))
    return pts


def slab(x0, z0, x1, z1, y0, y1, mat, corner=1.0, bevel=0.2, n=4, smooth=40.0, top=True, bottom=True):
    """Plaque horizontale aux coins arrondis et arêtes adoucies."""
    V, F = [], []
    rings = [(y0, bevel), (y0 + bevel, 0), (y1 - bevel, 0), (y1, bevel)] if bevel > 0 else [(y0, 0), (y1, 0)]
    m = 4 * (n + 1)
    for y, inset in rings:
        V += [(x, y, z) for x, z in _round_rect(x0 + inset, z0 + inset, x1 - inset, z1 - inset, max(corner - inset, 0.02), n)]
    for i in range(len(rings) - 1):
        for k in range(m):
            a, b = i * m + k, i * m + (k + 1) % m
            F.append((a, a + m, b + m, b))
    if bottom:
        F.append(tuple(range(m)))
    if top:
        F.append(tuple(reversed([(len(rings) - 1) * m + k for k in range(m)])))
    return Part(V, F, mat, smooth)


def box(x0, y0, z0, x1, y1, z1, mat, bevel=0.15):
    """Boîte aux arêtes biseautées (un seul chanfrein : peu de faces, mais l'arête accroche la lumière)."""
    b = min(bevel, (x1 - x0) / 2.01, (y1 - y0) / 2.01, (z1 - z0) / 2.01)
    if b <= 0:
        V = [(x, y, z) for x in (x0, x1) for y in (y0, y1) for z in (z0, z1)]
        F = [(0, 1, 3, 2), (4, 6, 7, 5), (0, 4, 5, 1), (2, 3, 7, 6), (0, 2, 6, 4), (1, 5, 7, 3)]
        return Part(V, F, mat, 30)
    V, idx = [], {}
    lo, hi = (x0, y0, z0), (x1, y1, z1)
    for s in np.ndindex(2, 2, 2):
        for ax in range(3):
            p = [hi[i] if s[i] else lo[i] for i in range(3)]
            for i in range(3):
                if i != ax:
                    p[i] += -b if s[i] else b
            idx[s, ax] = len(V)
            V.append(tuple(p))
    F = []

    def q(*k):
        F.append(tuple(idx[i] for i in k))
    for ax in range(3):
        u, w = (ax + 1) % 3, (ax + 2) % 3
        for side in (0, 1):
            c = []
            for a, d in ((0, 0), (1, 0), (1, 1), (0, 1)):
                s = [0, 0, 0]
                s[ax], s[u], s[w] = side, a, d
                c.append((tuple(s), ax))
            q(*(c if side else c[::-1]))
        for a in (0, 1):
            for d in (0, 1):
                s0, s1 = [0, 0, 0], [0, 0, 0]
                s0[u] = s1[u] = a
                s0[w] = s1[w] = d
                s1[ax] = 1
                k = [(tuple(s0), u), (tuple(s1), u), (tuple(s1), w), (tuple(s0), w)]
                q(*(k if a != d else k[::-1]))
    for s in np.ndindex(2, 2, 2):
        k = [(s, 0), (s, 1), (s, 2)]
        q(*(k if sum(s) % 2 else k[::-1]))
    return Part(V, F, mat, 30)


def sup(a, b, n, seg):
    """Contour superellipse (|x/a|^n + |z/b|^n = 1), points également répartis en angle."""
    out = []
    for k in range(seg):
        t = 2 * math.pi * k / seg
        c, s = math.cos(t), math.sin(t)
        r = (abs(c) ** n + abs(s) ** n) ** (-1.0 / n)
        out.append((a * r * c, b * r * s))
    return out


def loft(cx, cz, rings, mat, seg=40, close=(True, True), smooth=50.0):
    """Coque : anneaux superellipse [(a, b, n, y)] reliés dans l'ordre (dehors puis dedans pour une cuve)."""
    V, F = [], []
    for a, b, n, y in rings:
        V += [(cx + x, y, cz + z) for x, z in sup(a, b, n, seg)]
    for i in range(len(rings) - 1):
        for k in range(seg):
            p, q = i * seg + k, i * seg + (k + 1) % seg
            F.append((p, p + seg, q + seg, q))
    if close[0]:
        F.append(tuple(range(seg)))
    if close[1]:
        F.append(tuple(reversed([(len(rings) - 1) * seg + k for k in range(seg)])))
    return Part(V, F, mat, smooth)


def move(p, dx=0, dy=0, dz=0):
    return Part([(x + dx, y + dy, z + dz) for x, y, z in p.v], p.f, p.mat, p.smooth)


def spin_y(p, deg, cx=8.0, cz=8.0):
    c, s = math.cos(math.radians(deg)), math.sin(math.radians(deg))
    return Part([(cx + (x - cx) * c - (z - cz) * s, y, cz + (x - cx) * s + (z - cz) * c) for x, y, z in p.v], p.f, p.mat, p.smooth)


def spin_x(p, deg, cy, cz):
    c, s = math.cos(math.radians(deg)), math.sin(math.radians(deg))
    return Part([(x, cy + (y - cy) * c - (z - cz) * s, cz + (y - cy) * s + (z - cz) * c) for x, y, z in p.v], p.f, p.mat, p.smooth)


def bezier(p0, p1, p2, p3, n=12):
    P = [np.asarray(p, float) for p in (p0, p1, p2, p3)]
    return [(1 - t) ** 3 * P[0] + 3 * (1 - t) ** 2 * t * P[1] + 3 * (1 - t) * t * t * P[2] + t ** 3 * P[3] for t in np.linspace(0, 1, n + 1)]


def group(parts, name):
    """Range des pièces dans un groupe, exporté à part (<modèle>_<groupe>.mesh)."""
    for p in parts:
        p.group = name
    return parts


def ring_plate(out, inn, z0, z1, mat, bevel=0.15, smooth=40.0):
    """Cadre plat (vers -z) entre deux contours de même nombre de points, avec un petit chanfrein. z1 < z0 : face avant."""
    n = len(out)

    def shrink(c, k):
        cx, cy = sum(p[0] for p in c) / n, sum(p[1] for p in c) / n
        return [(x + (cx - x) / max(math.hypot(cx - x, cy - y), 1e-6) * k, y + (cy - y) / max(math.hypot(cx - x, cy - y), 1e-6) * k) for x, y in c]
    rings = [(out, z0), (out, z1 + bevel), (shrink(out, bevel), z1), (shrink(inn, -bevel * 0.6), z1), (inn, z1 + bevel * 0.6), (inn, z0)]
    V, F = [], []
    for c, z in rings:
        V += [(x, y, z) for x, y in c]
    for i in range(len(rings) - 1):
        for k in range(n):
            a, b = i * n + k, i * n + (k + 1) % n
            F.append((a, b, b + n, a + n))
    return Part(V, F, mat, smooth)


def square(cx, cy, h, r, n=8, w=None):
    """Contour carré aux coins ronds, réparti par angle pour se raccorder à un cercle."""
    w = w or h
    out = []
    for k in range(4 * n):
        t = 2 * math.pi * (k + 0.5) / (4 * n)
        c, s = math.cos(t), math.sin(t)
        p = 2 / (1 - min(0.93, 1 - r / max(h, w)))
        q = (abs(c) ** p + abs(s) ** p) ** (-1 / p)
        out.append((cx + w * q * c, cy + h * q * s))
    return out


def circle(cx, cy, r, n=32):
    return [(cx + r * math.cos(2 * math.pi * (k + 0.5) / n), cy + r * math.sin(2 * math.pi * (k + 0.5) / n)) for k in range(n)]


def decal(p0, p1, p2, p3, image):
    """Étiquette imprimée : image (fichier) posée sur un quadrilatère bas-gauche, bas-droite, haut-droite, haut-gauche, vu de face."""
    p = Part([p0, p1, p2, p3], [(0, 1, 2, 3)], 'img:' + image, 30)
    p.uv = [(0, 0), (1, 0), (1, 1), (0, 1)]
    return p


def pane(p0, p1, p2, p3):
    """Vitre vue des deux côtés : (x y z u v nx ny nz) en blocs."""
    P = [np.array(p, float) for p in (p0, p1, p2, p3)]
    n = np.cross(P[1] - P[0], P[3] - P[0])
    n /= np.linalg.norm(n)
    uv = [(0.02, 0.98), (0.98, 0.98), (0.98, 0.02), (0.02, 0.02)]
    a = [(*(p / 16), *t, *n) for p, t in zip(P, uv)]
    b = [(*(p / 16), *t, *-n) for p, t in zip(P, uv)][::-1]
    return [a, b]


def deux_faces(v, w, f, mat, smooth=60):
    """Tissu ou feuille : deux nappes parallèles (v, puis w derrière), chacune tournée vers l'extérieur. Garde ses normales telles quelles."""
    V, F, k = list(v) + list(w), [], len(v)
    A, B = np.array(v, float), np.array(w, float)
    for q in f:
        a = A[list(q)]
        n = np.cross(a[1] - a[0], a[2] - a[1]) + (np.cross(a[3] - a[2], a[0] - a[3]) if len(q) == 4 else 0)
        q = tuple(q) if np.dot(n, B[list(q)].mean(0) - a.mean(0)) < 0 else tuple(q[::-1])
        F += [q, tuple(k + i for i in q[::-1])]
    p = Part(V, F, mat, smooth)
    p.brut = True
    return p

# Exécuté par modeles.py après catalogue.py. Moteurs, batterie et commandes de bord. Le pilote est au nord (z < 0) et regarde vers le sud : sa droite est à l'ouest (x petit).
# Pivots et surfaces à garder égaux à ceux de Element.java, CommandeRenderer, HorsBordRenderer et EtabliRenderer.
MATS['blanc_marine'] = ((0.80, 0.82, 0.83), 0.0, 0.16, 0.9)
MATS['bleu_marine'] = ((0.012, 0.045, 0.13), 0.0, 0.20, 0.9)
MATS['orange_ht'] = ((0.90, 0.20, 0.01), 0.0, 0.40, 0.2)
MATS['cuir'] = ((0.030, 0.028, 0.027), 0.0, 0.62, 0.0)
MATS['teck'] = ((0.33, 0.16, 0.065), 0.0, 0.32, 0.7)
MATS['opale_marine'] = ((0.86, 0.88, 0.90), 0.0, 0.25, 0.6)


def pose_sur(parts, o, couche):
    """Pièces dessinées autour de l'origine (avant vers -z), posées sur une surface de centre o, couchée en arrière de « couche » degrés."""
    a = math.radians(couche)
    c, s = math.cos(a), math.sin(a)
    out = []
    for p in parts:
        q = Part([(o[0] + x, o[1] + y * c - z * s, o[2] + y * s + z * c) for x, y, z in p.v], p.f, p.mat, p.smooth)
        for k in ('uv', 'group'):
            if hasattr(p, k):
                setattr(q, k, getattr(p, k))
        out.append(q)
    return out


def anneau(r, e, mat, n=56, seg=12, c=(0, 0, 0)):
    """Tore dans le plan xy."""
    return tube([(c[0] + r * math.cos(t), c[1] + r * math.sin(t), c[2]) for t in np.linspace(0, 2 * math.pi, n + 1)], e, mat, seg, caps=(False, False))


def plaque(x, y, l, h, z, image):
    """Étiquette centrée en (x, y), vue depuis le nord."""
    return decal((x + l / 2, y - h / 2, z), (x - l / 2, y - h / 2, z), (x - l / 2, y + h / 2, z), (x + l / 2, y + h / 2, z), E_ + 'bord_' + image + '.png')


def coussin(x0, y0, z0, x1, y1, z1, mat, r=1.2):
    """Boîte aux angles verticaux bien arrondis."""
    return slab(x0, z0, x1, z1, y0, y1, mat, corner=r, bevel=min(0.45, r * 0.5), n=5)


# ================================================================== batterie marine
mb = [coussin(0.6, 0.2, 1.8, 15.4, 9.4, 14.2, 'noir_mat', 1.4), coussin(0.5, 9.3, 1.6, 15.5, 11.2, 14.4, 'noir', 1.5)]
mb += [box(0.35, 1.2 + k * 1.5, 3.4, 0.75, 1.9 + k * 1.5, 12.6, 'noir_mat', 0.1) for k in range(5)] + [box(15.25, 1.2 + k * 1.5, 3.4, 15.65, 1.9 + k * 1.5, 12.6, 'noir_mat', 0.1) for k in range(5)]
mb += [plaque(8, 5.9, 9.6, 3.2, 1.77, 'batterie'), box(3.0, 1.3, 1.6, 13.0, 3.2, 1.95, 'verre_noir', 0.1)]
mb += group([box(3.35 + k * 1.9, 1.65, 1.52, 5.0 + k * 1.9, 2.85, 1.68, 'verre_noir', 0.03) for k in range(5)], 'seg')
for x, col in ((4.2, 'orange_ht'), (11.8, 'noir_mat')):
    mb += [lathe((x, 11.2, 11.2), UP, [(1.15, 0), (1.15, 0.5), (0.9, 0.6), (0.55, 0.62), (0.55, 1.1), (0, 1.1)], 'laiton', 20), coussin(x - 1.4, 11.15, 9.8, x + 1.4, 11.75, 12.6, col, 0.6)]
    mb += [tube(bezier((x, 11.9, 11.2), (x, 12.6, 11.2), (x, 12.5, 14.0), (x, 10.2, 14.6), 12), 0.42, 'orange_ht' if x < 8 else 'noir', 12)]
mb += [tube([(3.4, 11.1, 5.2), (3.4, 12.0, 5.2)] + arc((4.0, 12.0, 5.2), 0.6, 180, 90, ((1, 0, 0), (0, 1, 0)), 5)[1:] + arc((12.0, 12.0, 5.2), 0.6, 90, 0, ((1, 0, 0), (0, 1, 0)), 5) + [(12.6, 11.1, 5.2)], 0.38, 'caoutchouc', 12)]
mb += [vis(x, 11.2, z, UP, 0.3) for x in (1.8, 14.2) for z in (3.0, 13.0)]
if not ONLY or 'marine_battery' in ONLY:
    asset('marine_battery', mb, 512, ('sol',), {'c': (8, 6, 8), 'span': 24, 'pitch': 24, 'yaw': 28})
    seg_ = read(A + 'meshes/marine_battery_seg.mesh')
    for k in range(5):
        # La jauge se remplit de la gauche du pilote vers sa droite.
        x0 = (3.35 + (4 - k) * 1.9) / 16
        write(A + f'meshes/marine_battery_seg{k + 1}.mesh', [[(c[0], c[1], c[2] - 0.0015, 0.5, 0.5, *c[5:]) for c in q] for q in seg_ if x0 - 0.01 < sum(c[0] for c in q) / 4 < x0 + 0.115])


# ================================================================== hors-bord : support fixe, tête qui pivote en (8, 12), hélice en y = -11,2
def pale(a, z):
    """Pale d'hélice vrillée, large et arrondie."""
    V, F, n, m = [], [], 9, 6
    for cote in (0, 1):
        for i in range(n):
            t = i / (n - 1)
            r = 0.75 + 3.0 * t
            large = 2.15 * math.sin(math.pi * min(1, 0.22 + 0.70 * t)) ** 0.8 + 0.12
            pas = math.radians(62 - 34 * t)
            for j in range(m):
                s = j / (m - 1) - 0.5
                e = 0.13 * (1 - 0.6 * t) * math.sqrt(max(0.0, 1 - (2 * s) ** 2)) * (1 if cote else -1)
                u, w = s * large * math.cos(pas) - e * math.sin(pas), s * large * math.sin(pas) + e * math.cos(pas)
                b = a + (u + 0.35 * t * t) / r
                V.append((8 + r * math.cos(b), -11.2 + r * math.sin(b), z + w))
    for c in (0, 1):
        for i in range(n - 1):
            for j in range(m - 1):
                k = c * n * m + i * m + j
                F.append((k, k + 1, k + m + 1, k + m) if c else (k, k + m, k + m + 1, k + 1))
    for j in range(m - 1):
        k = (n - 1) * m + j
        F.append((k, n * m + k, n * m + k + 1, k + 1))
    return Part(V, F, 'inox', 60)


def hors_bord():
    c, p = 'blanc_marine', 'bleu_marine'
    out = [box(5.2, -3.0, 14.2, 10.8, 9.2, 15.9, 'noir_mat', 0.25), box(4.6, 7.4, 13.6, 11.4, 9.8, 16.0, 'noir', 0.3), box(4.8, -2.6, 13.4, 6.0, 6.2, 15.0, 'noir', 0.25), box(10.0, -2.6, 13.4, 11.2, 6.2, 15.0, 'noir', 0.25)]
    out += [lathe((8, y, 12), UP, [(0, 0), (1.35, 0), (1.45, 0.15), (1.45, 1.5), (1.35, 1.65), (0, 1.65)], 'noir', 24) for y in (-2.6, 6.0)] + [box(6.9, y, 12.2, 9.1, y + 1.3, 14.6, 'noir', 0.2) for y in (-2.45, 6.15)]
    out += [vis(x, y, 14.2, FRONT, 0.42) for x in (5.9, 10.1) for y in (-1.4, 7.0)]
    t = [tube([(8, -2.7, 12), (8, 7.9, 12)], 0.85, 'inox', 20)]
    # Capot : deux coques, un jonc entre elles
    t += [loft(8, 7.6, [(3.1, 4.3, 3.0, 5.6), (3.75, 5.0, 3.2, 6.6), (3.95, 5.25, 3.2, 7.8), (3.95, 5.25, 3.2, 8.5)], p, 48)]
    t += [loft(8, 7.6, [(4.02, 5.32, 3.2, 8.45), (4.06, 5.36, 3.2, 8.62), (4.02, 5.32, 3.2, 8.8)], 'chrome', 48, (False, False))]
    t += [loft(8, 7.6, [(3.95, 5.25, 3.2, 8.75), (3.98, 5.3, 3.2, 11.0), (3.85, 5.15, 3.0, 13.4), (3.45, 4.7, 2.8, 15.0), (2.6, 3.8, 2.6, 15.9), (1.2, 2.0, 2.4, 16.25)], c, 48, smooth=70)]
    for s in (-1, 1):
        x = 8 + s * 4.02
        q = [(x, 9.7, 11.0), (x, 9.7, 4.4), (x, 11.1, 4.4), (x, 11.1, 11.0)]
        t.append(decal(*(q if s > 0 else [q[1], q[0], q[3], q[2]]), E_ + 'bord_moteur.png'))
        t += [box(min(x, x - s * 0.3), 12.2 + k * 0.45, 4.6, max(x - s * 0.05, x - s * 0.35), 12.4 + k * 0.45, 7.8, 'noir_mat', 0) for k in range(3)]
    t += [box(6.6, 13.9, 1.95, 9.4, 14.5, 2.8, 'noir_mat', 0.15)]
    # Jambe profilée, plaque anti-ventilation, torpille, aileron
    t += [loft(8, 7.9, [(1.9, 3.6, 2.4, 5.8), (1.35, 3.1, 2.2, 3.5), (1.05, 2.75, 2.1, -1.0), (0.95, 2.6, 2.0, -6.2), (0.9, 2.55, 2.0, -9.8), (0.95, 2.6, 2.0, -11.2)], p, 32)]
    t += [box(7.0, -2.4, 9.0, 9.0, 7.0, 12.4, p, 0.5)]
    t += [loft(8, 6.6, [(2.6, 4.6, 2.4, -7.35), (2.9, 5.0, 2.4, -7.15), (2.6, 4.6, 2.4, -6.95)], p, 40)]
    t += [lathe((8, -11.2, 12.9), FRONT, [(0, 0), (0.5, 0.15), (0.95, 0.7), (1.28, 1.7), (1.42, 3.2), (1.42, 6.6), (1.25, 8.4), (1.12, 9.2), (0, 9.2)], p, 32, 50)]
    V = [(8 + s * w, y, z) for s in (-1, 1) for w, y, z in ((0.32, -12.2, 10.2), (0.32, -12.2, 5.2), (0.10, -15.4, 5.6), (0.10, -15.4, 7.4))]
    t += [Part(V, [(0, 1, 2, 3), (7, 6, 5, 4), (0, 4, 5, 1), (1, 5, 6, 2), (2, 6, 7, 3), (3, 7, 4, 0)], p, 30)]
    t += [tube(bezier((8, 7.4, 11.6), (8, 8.2, 13.6), (9.8, 9.6, 14.2), (9.8, 9.9, 15.8), 12), 0.34, 'orange_ht', 12)]
    h = [lathe((8, -11.2, 4.0), FRONT, [(1.1, 0), (1.12, 0.3), (1.05, 2.0), (0.8, 2.7), (0.4, 3.1), (0, 3.2)], 'inox', 28, 50)] + [pale(2 * math.pi * k / 3, 2.7) for k in range(3)]
    return out + group(t, 'tete') + group(h, 'helice')


asset('outboard_motor', hors_bord(), 1024, (), {'c': (8, 1.2, 8.4), 'span': 36, 'yaw': 52, 'pitch': 12})


# ================================================================== moteur à arbre (Create)
def arbre():
    b, f = 'gris_bleu', 'alu'
    out = [lathe((8, 8, 2.4), BACK, [(5.2, 0), (5.7, 0.3), (5.7, 9.8), (5.2, 10.1)], b, 48, 35)]
    for k in range(36):
        a = 2 * math.pi * k / 36
        if math.sin(a) > 0.80 or math.sin(a) < -0.86:
            continue
        c, s = math.cos(a), math.sin(a)
        V = [(8 + r * c - w * s, 8 + r * s + w * c, z) for z in (3.2, 11.6) for r, w in ((5.6, -0.12), (6.5, -0.06), (6.5, 0.06), (5.6, 0.12))]
        out.append(Part(V, [(0, 1, 2, 3), (7, 6, 5, 4), (0, 4, 5, 1), (1, 5, 6, 2), (2, 6, 7, 3)], b, 30))
    out += [lathe((8, 8, 0.1), BACK, [(2.35, 2.2), (2.35, 0.1), (2.5, 0), (3.3, 0.05), (3.5, 0.5), (5.9, 1.2), (6.3, 1.5), (6.3, 2.5), (5.7, 2.7)], f, 48, 35), lathe((8, 8, 0.35), BACK, [(2.34, 0), (2.34, 6)], 'trou', 32)]
    out += [lathe((8 + 5.0 * math.cos(a), 8 + 5.0 * math.sin(a), 1.15), FRONT, [(0.45, 0), (0.45, 0.35), (0, 0.38)], 'inox', 6, 20) for a in np.linspace(0.3, 0.3 + 2 * math.pi, 7)[:-1]]
    out += [lathe((8, 8, 12.4), BACK, [(5.7, 0), (6.2, 0.1), (6.2, 2.4), (5.8, 3.2), (4.0, 3.5), (0, 3.55)], f, 48, 35)] + [plaque_dos(8, 8, 5.2, 1.0, 15.98)]
    out += [box(1.5, 0, 3.2, 5.0, 1.3, 12.0, b, 0.2), box(11.0, 0, 3.2, 14.5, 1.3, 12.0, b, 0.2), box(3.6, 0.6, 4.0, 5.4, 3.8, 11.2, b, 0.2), box(10.6, 0.6, 4.0, 12.4, 3.8, 11.2, b, 0.2)] + [vis(x, 1.3, z, UP, 0.42) for x in (2.5, 13.5) for z in (4.6, 10.6)]
    out += [coussin(3.8, 12.9, 3.6, 12.2, 15.9, 11.6, 'noir_mat', 0.9)] + [box(4.6 + k * 0.95, 15.8, 4.4, 5.0 + k * 0.95, 16.0, 10.8, 'noir', 0.05) for k in range(8)]
    for k in range(3):
        x = 5.6 + k * 2.4
        out += [lathe((x, 14.3, 11.5), BACK, [(0.75, 0), (0.75, 0.5), (0.55, 0.6), (0, 0.6)], 'noir', 16), tube(bezier((x, 14.3, 11.9), (x, 14.3, 14.6), (x, 13.4, 15.0), (x, 12.2, 14.2), 12), 0.42, 'orange_ht', 12)]
    return out


def plaque_dos(x, y, l, h, z):
    return decal((x - l / 2, y - h / 2, z), (x + l / 2, y - h / 2, z), (x + l / 2, y + h / 2, z), (x - l / 2, y + h / 2, z), E_ + 'bord_moteur.png')


asset('shaft_motor', arbre(), 512, ('sol',), {'c': (8, 8, 8), 'span': 23.5, 'yaw': 38, 'pitch': 22})


# ================================================================== établi à moteurs : plateau à y = 14, bras qui pivote en (2,2 ; 12,6)
def etabli():
    m, b = 'gris_bleu', 'noir_mat'
    out = [box(0, 12.4, 0, 16, 14, 16, 'inox', 0.25), box(0.3, 11.7, 0.5, 15.7, 12.5, 15.7, m, 0.1)]
    out += [box(x, 0, z, x + 1.5, 11.8, z + 1.5, m, 0.15) for x in (0.4, 14.1) for z in (0.6, 13.9)] + [box(0.8, 1.6, 1.0, 15.2, 2.4, 15.2, m, 0.1)]
    out += [box(8.6, 3.2, 0.7, 14.2, 11.7, 14.6, m, 0.15)]
    for k in range(3):
        y = 3.5 + k * 2.75
        out += [box(8.85, y, 0.35, 13.95, y + 2.5, 0.95, 'rouge', 0.12), tube([(9.9, y + 1.7, 0.4), (9.9, y + 1.7, -0.05), (12.9, y + 1.7, -0.05), (12.9, y + 1.7, 0.4)], 0.13, 'chrome', 8)]
    out += [coussin(2.2, 2.4, 3.0, 7.4, 6.6, 9.0, 'orange_ht', 0.5), tube([(3.2, 6.5, 6), (3.2, 7.4, 6), (6.4, 7.4, 6), (6.4, 6.5, 6)], 0.25, 'noir', 8), box(2.1, 4.9, 2.9, 7.5, 5.2, 9.1, b, 0.05)]
    out += [box(1.6, 7.6, 13.9, 14.4, 8.4, 14.5, m, 0.1), box(1.6, 3.6, 14.2, 14.4, 11.6, 14.5, b, 0)]
    # Berceau en V et tapis
    out += [slab(3.0, 2.6, 13.0, 12.2, 13.95, 14.15, 'caoutchouc', 0.8, 0.05)]
    for x in (4.9, 11.1):
        out += [box(x - 0.35, 14.1, 4.4, x + 0.35, 15.0, 10.6, 'orange_ht', 0.1)]
    out += [lathe((2.2, 14, 12.6), UP, [(0, 0), (1.15, 0), (1.15, 0.3), (0.8, 0.45), (0.8, 0.8), (0, 0.8)], 'noir', 24)]
    # Étau
    out += [box(12.9, 13.9, 11.6, 15.4, 15.5, 13.0, 'bleu', 0.15), box(12.9, 13.9, 13.8, 15.4, 15.5, 14.8, 'bleu', 0.15), tube([(14.15, 14.7, 11.4), (14.15, 14.7, 14.0)], 0.3, 'inox', 12), tube([(14.15, 13.8, 11.0), (14.15, 15.6, 11.0)], 0.14, 'inox', 8)]
    bras = [tube([(2.2, 14.6, 12.6), (2.2, 22.5, 12.6)], 0.5, 'alu', 16), lathe((2.2, 22.3, 12.6), UP, [(0.7, 0), (0.85, 0.2), (0.85, 1.0), (0.7, 1.2), (0, 1.2)], 'noir', 20)]
    bras += [tube([(2.2, 22.9, 12.6), (2.2, 22.9, 4.6)], 0.4, 'alu', 14), lathe((2.2, 22.9, 4.8), UP, [(0.65, -0.7), (0.65, 0.7), (0, 0.75)], 'noir', 18), tube([(2.2, 22.4, 4.8), (2.2, 19.8, 4.8)], 0.12, 'inox', 8), lathe((2.2, 19.9, 4.8), DOWN, [(0, 0), (0.42, 0.1), (0.62, 0.8), (0.62, 2.0), (0.35, 2.3), (0.2, 3.2), (0, 3.2)], 'orange_ht', 18)]
    bras += [tube(bezier((2.2, 22.9, 11.6), (2.9, 21.2, 9.5), (2.9, 21.2, 7.0), (2.2, 19.9, 5.1), 16), 0.14, 'caoutchouc', 8)]
    return out + group(bras, 'bras')


asset('motor_bench', etabli(), 1024, ('sol',), {'c': (8, 11, 8), 'span': 32, 'yaw': 30, 'pitch': 22})


# ================================================================== volant : moyeu en (8 ; 9 ; 5,5), couché de 25 degrés
def volant():
    r = pose_sur([anneau(5.7, 0.52, 'cuir', 72, 14)] + [anneau(5.7, 0.545, 'chrome', 6, 14, (0, 0, 0))][:0], (8, 9, 5.5), 25)
    p = []
    for k in range(3):  # trois branches, dont une vers le bas
        a = math.radians(-90 + 120 * k)
        c, s = math.cos(a), math.sin(a)
        V = [(q * c - w * s, q * s + w * c, z) for z in (-0.02, 0.32) for q, w in ((0.9, -0.62), (3.6, -0.42), (5.5, -0.60), (5.5, 0.60), (3.6, 0.42), (0.9, 0.62))]
        p.append(Part(V, [(0, 1, 2, 3, 4, 5), (11, 10, 9, 8, 7, 6)] + [(i, 6 + i, 6 + (i + 1) % 6, (i + 1) % 6) for i in range(6)], 'inox', 30))
        p += [tube([(5.7 * math.cos(a + t), 5.7 * math.sin(a + t), 0) for t in np.linspace(-0.16, 0.16, 7)], 0.60, 'noir', 14)]
    p += [tube([(5.7 * math.cos(math.pi / 2 + t), 5.7 * math.sin(math.pi / 2 + t), 0) for t in (-0.045, 0, 0.045)], 0.60, 'orange_ht', 14)]
    p += [lathe((0, 0, 0.5), FRONT, [(0, 0), (1.35, 0), (1.45, 0.2), (1.45, 0.75), (1.2, 1.1), (0.7, 1.3), (0, 1.35)], 'noir', 32, 50), lathe((0, 0, -0.62), FRONT, [(1.22, 0), (1.24, 0.12), (1.12, 0.2)], 'chrome', 32)]
    r = group(r + pose_sur(p, (8, 9, 5.5), 25), 'roue')
    corps = [loft(8, 9.4, [(5.6, 4.6, 4.0, 0), (5.6, 4.6, 4.0, 0.7), (4.9, 3.9, 3.6, 1.2)], 'noir_mat', 40), loft(8, 9.7, [(3.6, 3.2, 3.2, 1.0), (3.0, 2.8, 3.0, 3.5), (2.7, 2.6, 2.8, 6.0), (2.5, 2.2, 2.6, 8.6), (1.7, 1.5, 2.4, 10.0)], 'bleu_marine', 40, smooth=70)]
    corps += pose_sur([lathe((0, 0, 0.45), BACK, [(1.5, 0), (1.6, 0.2), (1.75, 1.6), (1.9, 3.4), (0, 3.4)], 'noir', 28, 50)], (8, 9, 5.5), 25)
    corps += [vis(x, 0.72, z, UP, 0.36) for x in (3.9, 12.1) for z in (6.6, 12.2)]
    return corps + r


asset('boat_wheel', volant(), 1024, ('sol',), {'c': (8, 7.6, 8), 'span': 22, 'yaw': 30, 'pitch': 18})


# ================================================================== manette des gaz : pivot en (8 ; 3,5 ; 8,5)
def manette():
    out = [coussin(4.6, 0, 3.2, 11.4, 3.6, 13.8, 'noir_mat', 1.0), coussin(4.9, 3.4, 3.6, 11.1, 4.3, 13.4, 'inox', 0.9)]
    # Dôme fendu où passe le levier, gradué
    out += [tube([(6.3, 3.5, 8.5), (9.7, 3.5, 8.5)], 3.0, 'noir', 48), box(7.45, 3.5, 5.6, 8.55, 6.56, 11.4, 'trou', 0.0)]
    out += [Part([(9.71, 3.5 + 3.0 * math.cos(math.radians(a)) * k, 8.5 + 3.0 * math.sin(math.radians(a)) * k) for a in (d - 1.4, d + 1.4) for k in (0.72, 0.96)], [(0, 1, 3, 2)], 'blanc_mat', 30) for d in range(-50, 51, 25)]
    out += [Part([(6.29, 3.5 + 3.0 * math.cos(math.radians(a)) * k, 8.5 + 3.0 * math.sin(math.radians(a)) * k) for a in (d - 1.4, d + 1.4) for k in (0.72, 0.96)], [(0, 1, 3, 2)], 'blanc_mat', 30) for d in range(-50, 51, 25)]
    out += [vis(x, 4.3, z, UP, 0.3) for x in (5.7, 10.3) for z in (4.5, 12.5)]
    out += group([lathe((8, 4.28, 4.5), UP, [(0.6, 0), (0.6, 0.18), (0.4, 0.28), (0, 0.3)], 'opale_marine', 20)], 'v0')
    l = [tube([(8, 3.5, 8.5), (8, 6.8, 8.5), (8, 9.6, 8.5)], 0, 'chrome', 16, radii=[0.5, 0.46, 0.40])]
    l += [tube([(5.4, 10.2, 8.5), (5.9, 10.2, 8.5), (8, 10.2, 8.5), (10.1, 10.2, 8.5), (10.6, 10.2, 8.5)], 0, 'cuir', 20, radii=[0.72, 0.98, 1.02, 0.98, 0.72])]
    l += [tube([(x, 10.2, 8.5), (x + 0.22, 10.2, 8.5)], 1.02, 'chrome', 20) for x in (5.85, 9.93)] + [lathe((5.42, 10.2, 8.5), (-1, 0, 0), [(0.7, 0), (0.45, 0.25), (0, 0.3)], 'orange_ht', 16), lathe((10.58, 10.2, 8.5), (1, 0, 0), [(0.7, 0), (0.45, 0.25), (0, 0.3)], 'noir', 16)]
    return out + group(l, 'levier')


asset('boat_throttle', manette(), 512, ('sol',), {'c': (8, 5.6, 8.5), 'span': 17, 'yaw': 48, 'pitch': 22})


# ================================================================== écran : dalle centrée en (8 ; 7,6 ; 6,2), couchée de 18 degrés
def ecran():
    p = [ring_plate(square(0, -0.55, 5.75, 0.9, 16, 7.75), square(0, 0, 4.35, 0.25, 16, 6.95), 0.9, -0.25, 'noir', 0.25)]
    p += [box(-7.7, -6.25, 0.25, 7.7, 5.15, 2.4, 'noir_mat', 0.7), box(-6.4, -4.8, 2.3, 6.4, 4.0, 3.6, 'noir_mat', 0.6), box(-6.96, -4.36, 0.02, 6.96, 4.36, 0.3, 'verre_noir', 0)]
    p += [box(-5.6 + k * 1.05, -3.6, 3.5, -5.1 + k * 1.05, 3.0, 3.95, 'noir', 0.08) for k in range(11)]
    for i in range(5):
        x = -(i - 2) * 2.7
        p += group([box(x - 1.05, -5.35 - 0.42, -0.42, x + 1.05, -5.35 + 0.42, 0.1, 'plastique_gris', 0.14)], f't{i}')
    out = pose_sur(p, (8, 7.6, 6.2), 18)
    for s in (-1, 1):
        out += [lathe((8 + s * 7.7, 7.0, 7.9), (s, 0, 0), [(1.0, 0), (1.0, 0.35), (0.85, 0.5), (0, 0.5)], 'noir', 16)]
    out += [coussin(4.0, 0, 6.6, 12.0, 0.8, 13.4, 'noir_mat', 1.2), loft(8, 10.0, [(2.4, 1.6, 2.6, 0.6), (1.7, 1.2, 2.4, 2.4), (1.6, 1.1, 2.4, 6.2)], 'noir', 28)]
    return out + [tube(bezier((6.5, 4.5, 10.5), (6.3, 4.0, 13.0), (6.2, 1.2, 13.2), (6.0, 0.3, 14.6), 10), 0.24, 'caoutchouc', 8)]


asset('boat_display', ecran(), 512, ('sol',), {'c': (8, 6.8, 8), 'span': 21.5, 'yaw': 26, 'pitch': 14})


# ================================================================== console : panneau centré en (8 ; 4,6 ; 7,6), couché de 55 degrés
def console():
    out = [profil([(3.0, 0), (3.0, 1.35), (3.25, 1.62), (11.35, 7.29), (11.8, 7.4), (14.0, 7.4), (14.3, 7.1), (14.3, 0)], 'noir_mat', 0.6, 15.4, smooth=40)]
    out += [profil([(2.8, 0), (2.8, 1.5), (3.15, 1.85), (11.3, 7.55), (11.8, 7.7), (14.1, 7.7), (14.55, 7.2), (14.55, 0)], 'bleu_marine', x, x + 0.75, smooth=40) for x in (0.2, 15.05)]
    p = [box(-6.9, -3.95, -0.12, 6.9, 4.15, 0.4, 'noir', 0.1)]
    noms = ['contact', 'feux', 'corne', 'ancre', 'cap', 'quille']
    for i, n in enumerate(noms):
        x, y = -(i % 3 - 1) * 4.3, 1.75 if i < 3 else -1.75
        p += [plaque(x, y + 1.76, 3.0, 0.5, -0.14, 'nom_' + n)]
        p += group([lathe((x, y, -0.1), FRONT, [(1.42, 0), (1.42, 0.22), (1.34, 0.30), (1.14, 0.30), (1.12, 0.1)], 'opale_marine', 36, 50)], f'v{i}')
        p += group([lathe((x, y, 0), FRONT, [(1.08, 0), (1.08, 0.62), (0.98, 0.74), (0.86, 0.76), (0, 0.72)], 'noir', 36, 50), plaque(x, y, 1.16, 1.16, -0.775, n)], f'b{i}')
    p += [vis(x, y, -0.12, FRONT, 0.22) for x in (-6.5, 6.5) for y in (-3.55, 3.75)]
    return out + pose_sur(p, (8, 4.6, 7.6), 55)


asset('boat_console', console(), 1024, ('sol',), {'c': (8, 3.6, 8), 'span': 21, 'yaw': 24, 'pitch': 34})


# ================================================================== pupitre : portes en (0,8 ; 0,9) et (15,2 ; 0,9)
def pupitre():
    m = 'blanc_marine'
    out = [box(0, 14.8, 0, 16, 16, 16, 'teck', 0.3), box(0.2, 0, 1.2, 0.9, 14.9, 15.8, m, 0.1), box(15.1, 0, 1.2, 15.8, 14.9, 15.8, m, 0.1), box(0.2, 0, 15.1, 15.8, 14.9, 15.8, m, 0.1)]
    out += [box(0.8, 1.5, 1.4, 15.2, 2.1, 15.2, m, 0.05), box(0.8, 8.0, 3.0, 15.2, 8.5, 15.2, m, 0.05), box(0.8, 14.0, 1.2, 15.2, 14.9, 15.2, m, 0.05), box(0.6, 0, 2.2, 15.4, 1.6, 2.7, 'noir_mat', 0.05)]
    out += [box(0.4, 15.25, -0.12, 15.6, 15.45, 0.1, 'chrome', 0.03)]
    pd = [box(0.85, 1.7, 0.45, 7.94, 14.55, 1.15, m, 0.14), ring_plate(square(4.4, 8.1, 5.6, 0.5, 12, 2.75), square(4.4, 8.1, 5.1, 0.4, 12, 2.25), 0.5, 0.25, 'teck', 0.08), tube([(7.2, 9.4, 0.5), (7.2, 9.4, -0.05), (7.2, 6.8, -0.05), (7.2, 6.8, 0.5)], 0.16, 'chrome', 10)]
    pg = [Part([(16 - x, y, z) for x, y, z in p.v], [f[::-1] for f in p.f], p.mat, p.smooth) for p in pd]
    return out + group(pd, 'pd') + group(pg, 'pg')


asset('boat_desk', pupitre(), 1024, ('sol',), {'c': (8, 8, 8), 'span': 25.5, 'yaw': 30, 'pitch': 24})

# ================================================================== feu de navigation
fe = [lathe((8, 0, 8), UP, [(0, 0), (2.9, 0), (2.9, 0.5), (2.6, 0.8), (1.2, 1.1), (1.0, 1.4), (1.0, 3.2), (1.6, 3.6), (2.5, 3.9), (2.5, 4.4), (1.9, 4.5), (0, 4.5)], 'noir', 36, 45), lathe((8, 7.9, 8), UP, [(1.9, 0), (2.5, 0.1), (2.5, 0.6), (2.0, 1.1), (0.8, 1.4), (0, 1.45)], 'noir', 36, 45)]
fe += [tube([(8 + 2.2 * math.cos(a), 4.3, 8 + 2.2 * math.sin(a)), (8 + 2.2 * math.cos(a), 8.0, 8 + 2.2 * math.sin(a))], 0.12, 'inox', 8) for a in (0.785, 2.356, 3.927, 5.498)]
fe += group([lathe((8, 4.45, 8), UP, [(1.75, 0)] + [(1.95 if k % 2 else 1.78, 0.25 + k * 0.32) for k in range(10)] + [(1.75, 3.5)], 'opale_marine', 36, 30)], 'lens')
asset('nav_light', fe, 256, ('sol',), {'c': (8, 4.7, 8), 'span': 13, 'pitch': 16})


# ================================================================== borne de quai
def borne():
    out = [coussin(4.0, 0, 4.4, 12.0, 0.9, 11.6, 'noir_mat', 1.0), coussin(4.6, 0.8, 5.0, 11.4, 13.4, 11.0, 'blanc_marine', 1.4), coussin(4.4, 13.3, 4.8, 11.6, 14.6, 11.2, 'noir', 1.5), coussin(4.9, 14.5, 5.3, 11.1, 15.7, 10.7, 'blanc_marine', 1.5)]
    out += [plaque(8, 5.0, 3.6, 5.4, 4.97, 'borne'), lathe((8, 10.2, 5.05), FRONT, [(1.75, 0), (1.75, 0.35), (1.55, 0.45), (1.35, 0.4), (1.3, 0.05), (0, 0.05)], 'noir', 32)]
    out += group([ring_ledger()], 'v0')
    out += group([lathe((8, 10.2, 4.95), FRONT, [(0, 0), (1.2, 0), (1.2, 0.9), (1.0, 1.1), (0.75, 1.2), (0.7, 2.4), (0.45, 2.6), (0, 2.6)], 'noir_mat', 28, 45), tube(bezier((8, 10.0, 2.6), (8, 9.0, 1.4), (8, 3.0, 2.0), (10.2, 1.6, 4.9), 20), 0.34, 'orange_ht', 12)], 'prise')
    return out


def ring_ledger():
    """Bandeau lumineux qui fait le tour de la tête."""
    return slab(4.35, 4.75, 11.65, 11.25, 13.7, 14.2, 'opale_marine', 1.55, 0.06, 5)


asset('dock_charger', borne(), 512, ('sol',), {'c': (8, 7.8, 8), 'span': 22, 'yaw': 28, 'pitch': 16})


# ================================================================== flotteur réglable : caisson à air cerclé, vanne et manomètre devant
def flotteur():
    out = [coussin(0.5, 0.5, 0.5, 15.5, 15.5, 15.5, 'orange_ht', 2.2)]
    out += [slab(0.1, 0.1, 15.9, 15.9, y, y + 1.5, 'gris_bleu', 2.5, 0.25, 5) for y in (0.0, 7.25, 14.5)]
    out += [vis(x, 8.0, 0.1, FRONT, 0.32) for x in (3.2, 12.8)] + [vis(x, 15.95, z, UP, 0.34) for x in (3.4, 12.6) for z in (3.4, 12.6)]
    out += [lathe((8, 11.7, 0.6), FRONT, [(2.0, 0), (2.0, 0.7), (1.8, 0.85), (1.62, 0.8), (1.55, 0.4), (0, 0.4)], 'laiton', 36), lathe((8, 11.7, 0.2), FRONT, [(1.5, 0), (0, 0.01)], 'cadran', 32)]
    out += [box(7.85, 11.6, -0.02, 8.15, 13.0, 0.1, 'rouge', 0.03), lathe((8, 11.7, 0.1), FRONT, [(0.3, 0), (0.3, 0.2), (0, 0.22)], 'noir', 16)]
    out += [lathe((8, 4.0, 0.6), FRONT, [(1.1, 0), (1.1, 0.4), (0.5, 0.45), (0.5, 0.9), (0, 0.9)], 'inox', 28)]
    return out + [anneau(1.7, 0.22, 'rouge', 40, 10, (8, 4.0, -0.35)), tube([(6.4, 4.0, -0.35), (9.6, 4.0, -0.35)], 0.18, 'rouge', 8), tube([(8, 2.4, -0.35), (8, 5.6, -0.35)], 0.18, 'rouge', 8)]


asset('ship_floater', flotteur(), 512, ('sol',), {'c': (8, 8, 8), 'span': 26, 'yaw': 30, 'pitch': 24})


# ================================================================== pompe de ballast : volute au centre (8 ; 7), volant devant qui tourne autour de z, brides de tous les côtés
def pompe():
    out = [coussin(1.4, 0, 1.6, 14.6, 1.3, 14.4, 'noir_mat', 1.0)]
    out += [lathe((8, 7, 4.2), (0, 0, 1), [(0, 0), (4.6, 0), (5.2, 0.5), (5.4, 1.4), (5.4, 4.0), (5.0, 4.8), (3.6, 5.2), (3.4, 5.4), (3.4, 9.0), (3.1, 9.4), (0, 9.5)], 'emaille_bleu', 48)]
    out += [lathe((8, 7, 9.8 + k * 0.75), (0, 0, 1), [(3.4, 0), (3.75, 0.06), (3.75, 0.3), (3.4, 0.36)], 'gris_bleu', 40) for k in range(5)]
    # Brides : un tuyau s'y raccorde quel que soit le côté
    for o, d in (((2.8, 7, 7), (-1, 0, 0)), ((13.2, 7, 7), (1, 0, 0)), ((8, 11.8, 7), (0, 1, 0))):
        l = 1.8 if d[1] == 0 else 2.2
        out += [lathe(o, d, [(1.9, 0), (1.9, l - 0.7), (2.9, l - 0.7), (2.9, l), (1.6, l), (1.6, l - 0.5), (0, l - 0.5)], 'inox', 32)]
    out += [box(4.0, 1.2, 5.4, 12.0, 3.2, 8.2, 'emaille_bleu', 0.4), box(5.4, 1.2, 10.2, 10.6, 4.2, 12.6, 'emaille_bleu', 0.4)]
    out += [vis(8 + 4.6 * math.cos(a), 7 + 4.6 * math.sin(a), 4.4, FRONT, 0.32) for a in np.linspace(0, 2 * math.pi, 9)[:-1]]
    r = [anneau(3.1, 0.38, 'rouge', 48, 12, (8, 7, 2.4)), lathe((8, 7, 4.3), FRONT, [(1.0, 0), (1.0, 1.4), (0.75, 2.3), (0, 2.4)], 'chrome', 28)]
    r += [tube([(8 + 0.7 * math.cos(a), 7 + 0.7 * math.sin(a), 2.5), (8 + 3.0 * math.cos(a), 7 + 3.0 * math.sin(a), 2.4)], 0.26, 'rouge', 10) for a in np.linspace(0, 2 * math.pi, 6)[:-1]]
    return out + group(r, 'roue')


asset('ballast_pump', pompe(), 512, ('sol',), {'c': (8, 7, 8), 'span': 23, 'yaw': 32, 'pitch': 22})


# ================================================================== main droite du pilote, fermée sur une barre : l'axe de la barre est x (le pouce vers -x), le poignet part vers +z
MATS['peau'] = ((0.74, 0.74, 0.74), 0.0, 0.55, 0.0)


def main_droite():
    """Volumes simples, fondus ensemble par « fond » : la peau n'a pas d'arête. La couleur est donnée par le jeu."""
    m, out = 'peau', []
    # Paume, du poignet aux jointures
    out += [loft(0, 0, [(0.98, 0.72, 2.3, -4.9), (0.98, 0.70, 2.3, -3.9), (1.25, 0.66, 2.4, -3.1), (1.72, 0.70, 2.6, -2.0), (1.86, 0.74, 2.6, -0.9), (1.80, 0.62, 2.4, -0.2)], m, 28, smooth=80)]
    out[0] = Part([(x, 0.62 - 0.30 * min(1, max(0, (-y - 1.0) / 3.0)) + z, -y - 0.35) for x, y, z in out[0].v], out[0].f, m, 80)
    for i, (x, r, l) in enumerate(((-1.38, 0.43, 0.96), (-0.47, 0.46, 1.06), (0.45, 0.44, 1.0), (1.32, 0.38, 0.84))):
        ecart = (i - 1.5) * 0.05
        p = [(x * 0.96, 0.80, 0.75)]
        for t in np.linspace(78, -168, 13):  # le doigt s'enroule sur la barre, avec ses phalanges
            a = math.radians(t)
            R = 1.12 + 0.10 * math.cos(math.radians((t - 78) * 3)) + (0.10 if t > 40 else 0)
            p.append((x + ecart * (78 - t) / 240, R * math.sin(a) * 0.98, -R * math.cos(a)))
        n = max(8, int(round(len(p) * l * 0.92)))
        p = p[:n]
        out.append(tube(p, 0, m, 12, radii=[r * 1.08] + [r * (1.04 - 0.22 * k / len(p) + (0.06 if k in (3, 7) else 0)) for k in range(1, len(p))]))
        out.append(globe(p[-1], r * 0.86, m, 8))
    th = bezier((-1.25, 0.10, 2.35), (-2.45, -0.25, 1.5), (-1.9, -1.25, 0.6), (-0.75, -1.45, -0.35), 10)
    out.append(tube(th, 0, m, 12, radii=list(np.linspace(0.66, 0.42, 11))))
    return out + [globe(th[-1], 0.41, m, 8)]


def fond(o):
    """Soude les volumes, lisse et allège."""
    for t, kw in (('REMESH', {'mode': 'VOXEL', 'voxel_size': 0.0085}), ('SMOOTH', {'factor': 0.6, 'iterations': 7}), ('DECIMATE', {'ratio': 0.16})):
        q = o.modifiers.new(t, t)
        for k, v in kw.items():
            setattr(q, k, v)
        bpy.ops.object.modifier_apply(modifier=t)
    me = o.data
    for n in ('bake', 'src'):
        if n not in me.uv_layers:
            me.uv_layers.new(name=n)
    me.uv_layers.active = me.uv_layers['bake']
    me.uv_layers['bake'].active_render = True
    if 'grp' in me.attributes:
        me.attributes.remove(me.attributes['grp'])
    me.attributes.new('grp', 'INT', 'FACE')
    bpy.ops.object.shade_smooth()


if not ONLY or 'helm_hand' in ONLY:
    asset('helm_hand', main_droite(), 256, (), False, sculpte=fond)
    # Main gauche : la même, en miroir
    write(A + 'meshes/helm_hand_g.mesh', [[(-c[0], *c[1:5], -c[5], c[6], c[7]) for c in q[::-1]] for q in read(A + 'meshes/helm_hand.mesh')])

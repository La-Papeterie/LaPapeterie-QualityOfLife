# Exécuté par modeles.py. Cotes en pixels (16 = 1 bloc), appareils face au nord (-z), mur au sud (z = 16), plafond en y = 16.
E_ = 'tools/blender/etiquettes/'
UP, DOWN, FRONT, BACK = (0, 1, 0), (0, -1, 0), (0, 0, -1), (0, 0, 1)


def face(x0, y0, x1, y1, z, image):
    """Étiquette sur une face avant (vue depuis le nord : la gauche est à l'est)."""
    return decal((x1, y0, z), (x0, y0, z), (x0, y1, z), (x1, y1, z), E_ + image + '.png')


def marque(cote, x, y, z, t, image):
    """Étiquette carrée de côté t, centrée, sur une face autre que l'avant : 'g' (gauche vue de face, est), 'd' (droite), 'h' (dessus), 'a' (arrière)."""
    h = t / 2
    p = {'g': [(x, y - h, z + h), (x, y - h, z - h), (x, y + h, z - h), (x, y + h, z + h)], 'd': [(x, y - h, z - h), (x, y - h, z + h), (x, y + h, z + h), (x, y + h, z - h)],
         'h': [(x + h, y, z - h), (x - h, y, z - h), (x - h, y, z + h), (x + h, y, z + h)], 'a': [(x - h, y, z), (x + h, y, z), (x + h, y + t, z), (x - h, y + t, z)]}[cote]
    return decal(*p, E_ + image + '.png')


def presse(c, axis, r=1.5):
    """Presse-étoupe : là où entre le câble."""
    return lathe(c, axis, [(r * 1.35, 0), (r * 1.35, 0.35), (r * 1.1, 0.5), (r, 0.9), (r * 0.72, 0.9), (r * 0.7, 0.2), (0, 0.2)], 'noir_mat', 20, 40)


def vis(x, y, z, axis=FRONT, r=0.28, mat='inox'):
    return lathe((x, y, z), axis, [(r, -0.05), (r, 0.08), (r * 0.7, 0.16), (0, 0.17)], mat, 10, 30)


def bulbe(c, axis, r=1.35, culot='laiton'):
    """Ampoule E27 : culot fileté (corps) et globe (groupe bulb). c = base du culot."""
    c, a = np.array(c, float), np.array(axis, float)
    pas = []
    for i in range(5):
        pas += [(0.62, i * 0.28), (0.70, i * 0.28 + 0.14)]
    out = [lathe(c, a, [(0, -0.25), (0.35, -0.2), (0.6, -0.02)] + pas + [(0.66, 1.42)], culot, 16, 60)]
    k = r / 1.35
    globe = [(0.68, 1.38), (0.74, 1.7), (1.0 * k, 2.35), (1.28 * k, 3.0), (1.35 * k, 3.55), (1.24 * k, 4.15), (0.92 * k, 4.6), (0.45 * k, 4.85), (0, 4.92)]
    return out + group([lathe(c, a, globe, 'opale', 20, 80)], 'bulb')


def pavillon(mat, r=2.3, h=1.0):
    """Cache de plafond d'une suspension."""
    return [lathe((8, 16, 8), DOWN, [(r, 0), (r, 0.15), (r * 0.94, h * 0.55), (r * 0.6, h * 0.9), (0.45, h), (0.34, h + 0.7), (0, h + 0.7)], mat, 28, 60)]


def globe(c, r, mat='opale', n=14, a0=0.0, a1=180.0, axis=UP):
    return lathe(c, axis, [(r * math.sin(math.radians(t)), -r * math.cos(math.radians(t))) for t in np.linspace(a0, a1, n + 1)], mat, 32, 80)


# ================================================================== plafond
asset('ceiling_light', [lathe((8, 16, 8), DOWN, [(5.45, 0), (5.45, 1.35), (5.3, 1.55), (4.95, 1.6), (4.9, 1.2)], 'alu', 48, 35), lathe((8, 14.55, 8), DOWN, [(4.9, 0.12), (4.98, 0.2), (4.98, 0.34)], 'noir_mat', 48)]
      + group([lathe((8, 14.5, 8), DOWN, [(4.88, 0), (4.8, 0.7), (4.4, 1.5), (3.6, 2.2), (2.4, 2.7), (1.2, 2.93), (0, 3.0)], 'opale', 48, 80)], 'glow'),
      256, ('plafond',), {'c': (8, 14.2, 8), 'span': 15.5, 'pitch': -26}, lit=1.25)

asset('ceiling_spot', [lathe((8, 16, 8), DOWN, [(3.35, 0), (3.35, 0.35), (3.2, 0.6), (2.6, 1.32), (2.42, 1.38), (2.36, 1.28)], 'alu', 40, 35),
                       lathe((8, 14.72, 8), UP, [(2.36, 0), (2.05, 0.5), (1.66, 0.9), (1.5, 0.98)], 'chrome', 40, 60)] + group([lathe((8, 15.62, 8), DOWN, [(1.62, 0), (1.45, 0.14), (0.8, 0.26), (0, 0.3)], 'opale', 32, 80)], 'glow'),
      256, ('plafond',), {'c': (8, 15.2, 8), 'span': 9.4, 'pitch': -32}, lit=1.4)


def spot_rail(x, yaw, tilt):
    """Projecteur cylindrique sur étrier."""
    a, t = math.radians(yaw), math.radians(tilt)
    d = np.array([math.sin(a) * math.sin(t), -math.cos(t), math.cos(a) * math.sin(t)])
    c = np.array([x, 12.2, 8.0])
    side = np.cross(d, UP)
    side /= np.linalg.norm(side)
    out = [box(x - 0.9, 14.55, 7.35, x + 0.9, 15.15, 8.65, 'noir_mat', 0.12), tube([(x, 14.6, 8), (x, 13.7, 8)], 0.3, 'noir', 12)]
    out += [tube([c + side * 1.62, c + side * 1.62 + (0, 1.0, 0), np.array([x, 13.65, 8]), c - side * 1.62 + (0, 1.0, 0), c - side * 1.62], 0.17, 'noir', 8)]
    out += [lathe(c + side * s * 1.45, side * s, [(0, 0), (0.42, 0), (0.42, 0.3), (0.3, 0.38), (0, 0.38)], 'laiton', 14) for s in (1, -1)]
    base = c - d * 1.7
    fins = []
    for k in range(4):
        fins += [(1.42, 0.35 + k * 0.42), (1.42, 0.52 + k * 0.42), (1.28, 0.56 + k * 0.42), (1.28, 0.73 + k * 0.42)]
    out += [lathe(base, d, [(0, 0), (1.15, 0), (1.42, 0.25)] + fins + [(1.45, 2.2), (1.45, 4.1), (1.36, 4.2), (1.28, 4.12), (1.2, 3.75)], 'noir', 28, 35)]
    out += [lathe(base + d * 3.75, d, [(1.24, 0.25), (1.05, 0.02), (0.95, 0)], 'laiton', 28)]
    return out + group([lathe(base + d * 3.72, d, [(1.0, 0), (0.8, 0.12), (0, 0.2)], 'opale', 24, 80)], 'glow')


asset('track_spots', [box(0.05, 15.1, 7.1, 15.95, 16, 8.9, 'noir_mat', 0.1), box(0.3, 14.98, 7.75, 15.7, 15.16, 8.25, 'trou', 0)] + [box(x, 15.0, 7.05, x + 0.18, 16, 8.95, 'noir', 0.03) for x in (0.0, 15.82)]
      + spot_rail(2.9, 200, 32) + spot_rail(8, 20, 24) + spot_rail(13.1, 160, 34), 256, ('plafond',), {'c': (8, 12.2, 8), 'span': 19.5, 'pitch': 10}, lit=1.5)

dome = [(1.05, 8.4), (1.3, 8.2), (2.2, 7.75), (3.5, 6.9), (4.6, 5.6), (5.2, 4.0), (5.42, 2.4), (5.5, 1.9)]
asset('pendant_dome', pavillon('noir_mat') + [tube([(8, 15, 8), (8, 10.2, 8)], 0.17, 'noir_mat', 10), lathe((8, 0, 8), UP, [(0, 10.5), (0.4, 10.45), (0.7, 9.9), (0.95, 9.7), (1.0, 8.3), (0, 8.3)], 'laiton', 24, 35),
      lathe((8, 0, 8), UP, dome, 'noir', 48, 80), lathe((8, 0, 8), UP, [(5.5, 1.9), (5.42, 1.8), (5.3, 1.9)], 'laiton', 48), lathe((8, 0, 8), UP, [(r - 0.18, y - 0.06) for r, y in dome[::-1]] + [(0, 8.2)], 'laiton', 48, 80)]
      + bulbe((8, 8.1, 8), DOWN, 1.5), 256, ('plafond',), {'c': (8, 7.6, 8), 'span': 19.5, 'pitch': 6}, lit=1.6)

asset('pendant_globe', pavillon('laiton', 2.0, 0.7) + [tube([(8, 15.2, 8), (8, 10.4, 8)], 0.16, 'laiton', 10),
      lathe((8, 0, 8), UP, [(0, 10.6), (0.32, 10.55), (0.42, 10.1), (0.95, 9.95), (1.5, 9.55), (1.62, 8.9), (1.55, 8.7)], 'laiton', 32, 40)] + group([globe((8, 4.95, 8), 4.2, a1=158)], 'glow'),
      256, ('plafond',), {'c': (8, 8, 8), 'span': 19, 'pitch': 12}, lit=1.15)


def lustre():
    m = 'laiton'
    out = pavillon(m, 1.9, 0.9)
    y = 14.9
    for k in range(5):  # chaîne
        ax = ((1, 0, 0), (0, 1, 0)) if k % 2 else ((0, 0, 1), (0, 1, 0))
        out.append(tube(arc((8, y - 0.62, 8), 0.5, 0, 360, ax, 10)[:-1] + [np.array((8, y - 0.62, 8), float) + 0.5 * np.array(ax[0], float)], 0.12, m, 6, caps=(False, False)))
        y -= 0.82
    out.append(lathe((8, 0, 8), UP, [(0, 1.2), (0.35, 1.3), (0.62, 1.75), (0.3, 2.2), (0.55, 2.5), (1.25, 3.1), (1.5, 3.8), (1.2, 4.5), (0.6, 5.0), (0.42, 5.8), (0.62, 6.5), (0.95, 7.2), (0.85, 8.0), (0.45, 8.7), (0.3, 9.6), (0.5, 10.1), (0.28, 10.6), (0, 10.7)], m, 28, 50))
    bul = []
    for k in range(5):
        a = 2 * math.pi * k / 5 + 0.3
        u = np.array([math.cos(a), 0, math.sin(a)])
        c = np.array([8, 0, 8], float)
        p = lambda r, h: c + u * r + np.array([0, h, 0])
        out.append(tube(bezier(p(1.1, 3.9), p(3.2, 1.0), p(6.0, 1.3), p(6.1, 3.7), 14), 0.24, m, 9, radii=list(np.linspace(0.32, 0.2, 15))))
        e = p(6.1, 3.6)
        out.append(lathe(e, UP, [(0, 0), (0.35, 0.05), (1.15, 0.45), (1.25, 0.6), (1.1, 0.62), (0.5, 0.5), (0.5, 0.8)], m, 20, 40))
        out.append(lathe(e, UP, [(0.5, 0.5), (0.5, 2.5), (0.42, 2.6), (0, 2.6)], 'ivoire', 14, 40))
        bul.append(lathe(e + np.array([0, 2.6, 0]), UP, [(0.34, 0), (0.55, 0.45), (0.62, 0.9), (0.5, 1.5), (0.28, 2.1), (0.1, 2.5), (0, 2.62)], 'opale', 14, 80))
    return out + group(bul, 'bulb')


asset('chandelier', lustre(), 256, ('plafond',), {'c': (8, 8, 8), 'span': 20.5, 'pitch': 14}, lit=1.8)

asset('led_bar', [box(0.7, 14.5, 6.6, 15.3, 16, 9.4, 'alu', 0.18)] + [box(x, 13.9, 6.45, x + 0.45, 16, 9.55, 'plastique', 0.15) for x in (0.55, 15.0)]
      + group([Part([(x, 14.62 - 1.15 * math.sin(math.pi * k / 8), 8 - 1.3 * math.cos(math.pi * k / 8)) for x in (1.0, 15.0) for k in range(9)], [(k, k + 1, k + 10, k + 9) for k in range(8)], 'opale', 80)], 'glow'),
      256, ('plafond',), {'c': (8, 14.6, 8), 'span': 18.5, 'pitch': -18}, lit=1.3)

# ================================================================== mur
asset('wall_cylinder', [box(6.3, 5.6, 15.2, 9.7, 10.4, 16, 'noir_mat', 0.18), box(7.3, 7.2, 13.4, 8.7, 8.8, 15.4, 'noir_mat', 0.12),
      lathe((8, 3.2, 12.1), UP, [(1.85, 0.7), (1.95, 0.08), (2.05, 0), (2.15, 0.08), (2.15, 9.52), (2.05, 9.6), (1.95, 9.52), (1.85, 8.9)], 'noir_mat', 36, 35),
      lathe((8, 3.9, 12.1), DOWN, [(1.9, 0), (1.35, -0.35)], 'chrome', 36), lathe((8, 12.1, 12.1), UP, [(1.9, 0), (1.35, -0.35)], 'chrome', 36)]
      + group([lathe((8, 4.2, 12.1), DOWN, [(1.5, 0), (1.1, 0.16), (0, 0.24)], 'opale', 28, 80), lathe((8, 11.8, 12.1), UP, [(1.5, 0), (1.1, 0.16), (0, 0.24)], 'opale', 28, 80)], 'glow'),
      256, view={'c': (8, 8, 12.8), 'span': 13, 'pitch': 32}, lit=2.2)

asset('wall_globe', [disc_plate((8, 7.2, 16), FRONT, 2.2, 0.6, 0.18, 'laiton', 32), lathe((8, 7.2, 15.4), FRONT, [(0.9, 0), (0.6, 0.35), (0.35, 0.5), (0, 0.5)], 'laiton', 20),
      tube(bezier((8, 7.2, 15.2), (8, 6.4, 12.5), (8, 4.4, 9.0), (8, 6.6, 9.0), 16), 0.3, 'laiton', 12), lathe((8, 6.3, 9), UP, [(0, 0), (0.45, 0.05), (0.6, 0.4), (1.3, 0.75), (1.55, 1.15), (1.45, 1.2), (0, 0.9)], 'laiton', 28, 40)]
      + group([globe((8, 10.35, 9), 3.15, a0=24)], 'glow'), 256, view={'c': (8, 9, 11.5), 'span': 14.5, 'pitch': 16}, lit=1.15)


def lanterne():
    m, c = 'noir_mat', (8, 0, 9)
    out = [box(6.2, 4.6, 15.3, 9.8, 13.4, 16, m, 0.2), box(6.7, 5.2, 15.1, 9.3, 12.8, 15.5, m, 0.15)] + [vis(8, y, 15.12) for y in (6.1, 11.9)]
    out += [tube(bezier((8, 11, 15.2), (8, 14.9, 13.4), (8, 15.2, 9.4), (8, 13.4, 9), 14), 0.34, m, 10), tube(arc((8, 9.6, 14.1), 1.0, -60, 200, ((0, 0, 1), (0, 1, 0)), 12), 0.16, m, 8)]
    out += [lathe(c, UP, [(0, 13.7), (0.4, 13.6), (0.55, 13.1), (0.9, 12.8), (1.3, 12.4), (3.6, 10.9), (3.9, 10.6), (3.9, 10.3), (3.4, 10.3), (0, 10.5)], m, 4, 20)]
    out[-1] = spin_y(out[-1], 45, 8, 9)
    q = 2.05
    out += [box(8 - q - 0.55, 3.0, 9 - q - 0.55, 8 + q + 0.55, 3.55, 9 + q + 0.55, m, 0.15), box(8 - q - 0.2, 2.5, 9 - q - 0.2, 8 + q + 0.2, 3.05, 9 + q + 0.2, m, 0.12), lathe((8, 2.55, 9), DOWN, [(0.8, 0), (0.5, 0.4), (0.3, 0.8), (0, 0.95)], m, 16)]
    for sx in (-1, 1):
        for sz in (-1, 1):
            out.append(box(8 + sx * q - 0.2, 3.5, 9 + sz * q - 0.2, 8 + sx * q + 0.2, 10.4, 9 + sz * q + 0.2, m, 0.06))
    for s in (-1, 1):  # croisillons
        out += [box(7.92, 3.5, 9 + s * q - 0.08, 8.08, 10.4, 9 + s * q + 0.08, m, 0), box(8 + s * q - 0.08, 3.5, 8.92, 8 + s * q + 0.08, 10.4, 9.08, m, 0)]
    return out + bulbe((8, 3.5, 9), UP, 1.3)


q = 2.0
asset('wall_lantern', lanterne(), 256, view={'c': (8, 8.2, 10.5), 'span': 17, 'pitch': 12}, lit=1.7,
      glass=pane((8 + q, 3.5, 9 - q), (8 - q, 3.5, 9 - q), (8 - q, 10.4, 9 - q), (8 + q, 10.4, 9 - q)) + pane((8 - q, 3.5, 9 + q), (8 + q, 3.5, 9 + q), (8 + q, 10.4, 9 + q), (8 - q, 10.4, 9 + q))
      + pane((8 - q, 3.5, 9 - q), (8 - q, 3.5, 9 + q), (8 - q, 10.4, 9 + q), (8 - q, 10.4, 9 - q)) + pane((8 + q, 3.5, 9 + q), (8 + q, 3.5, 9 - q), (8 + q, 10.4, 9 - q), (8 + q, 10.4, 9 + q)))

# ================================================================== à poser
pied = []
for k in range(3):
    a = 2 * math.pi * k / 3 + math.pi / 6
    b, t = (8 + 4.6 * math.cos(a), 0.0, 8 + 4.6 * math.sin(a)), (8 + 0.75 * math.cos(a), 18.6, 8 + 0.75 * math.sin(a))
    pied += [tube([b, t], 0.4, 'chene', 12, radii=[0.3, 0.5]), lathe(b, UP, [(0, 0), (0.42, 0), (0.42, 0.5), (0.3, 0.55)], 'laiton', 12)]
pied += [disc_plate((8, 17.6, 8), UP, 1.45, 0.9, 0.2, 'laiton', 28), tube([(8, 18.4, 8), (8, 22.6, 8)], 0.26, 'laiton', 12), lathe((8, 9.3, 8), UP, [(0, 0), (0.3, 0), (0.3, 0.3), (0, 0.3)], 'laiton', 10)]
for y, r in ((20.3, 4.82), (28.6, 4.12)):
    pied.append(tube([(8 + r * math.cos(t), y, 8 + r * math.sin(t)) for t in np.linspace(0, 2 * math.pi, 41)], 0.13, 'tissu', 6, caps=(False, False)))
for k in range(3):
    a = 2 * math.pi * k / 3
    pied.append(tube([(8, 27.9, 8), (8 + 4.1 * math.cos(a), 28.45, 8 + 4.1 * math.sin(a))], 0.09, 'laiton', 6))
asset('floor_lamp', pied + group([lathe((8, 20.3, 8), UP, [(4.82, 0), (4.1, 8.3), (4.0, 8.3), (4.7, 0)], 'tissu', 48, 60)], 'glow'), 256, ('sol',), {'c': (8, 14.4, 8), 'span': 31, 'pitch': 14}, lit=0.95)


def architecte():
    m, l = 'emaille_vert', 'laiton'
    A, B, C = np.array([8, 1.0, 9.6]), np.array([8, 7.6, 12.3]), np.array([8, 13.0, 6.9])
    out = [lathe((8, 0, 9.6), UP, [(0, 0), (3.3, 0), (3.4, 0.12), (3.4, 0.5), (3.2, 0.72), (1.1, 0.95), (0.7, 1.4), (0, 1.4)], m, 40, 40)]
    for dx in (-0.42, 0.42):
        d = np.array([dx, 0, 0])
        out += [tube([A + d, B + d], 0.17, l, 9), tube([B + d, C + d], 0.17, l, 9)]
    for p in (A + (0, 0.35, 0), B, C):
        out.append(tube([p + (-0.75, 0, 0), p + (0.75, 0, 0)], 0.42, m, 16))
        out += [lathe(p + (s * 0.75, 0, 0), (s, 0, 0), [(0.3, 0), (0.3, 0.18), (0, 0.22)], l, 12) for s in (-1, 1)]
    ressort = [A * (1 - t) + B * t + np.array([0.16 * math.cos(40 * t), 0, 0.16 * math.sin(40 * t)]) for t in np.linspace(0.18, 0.52, 60)]
    out.append(tube(ressort, 0.045, 'inox', 4))
    d = np.array([0, -0.86, -0.51])
    h = C + np.array([0, -0.1, -0.35])
    cone = [(0.55, 0), (0.8, 0.12), (0.85, 1.3), (1.2, 1.7), (2.35, 3.5), (2.5, 3.9)]
    out += [lathe(h, d, [(0, -0.35), (0.4, -0.3), (0.55, 0)] + cone, m, 36, 40), lathe(h, d, [(2.5, 3.9), (2.42, 3.97), (2.34, 3.9)], l, 36), lathe(h, d, [(r - 0.14, y - 0.03) for r, y in cone[::-1]] + [(0, 0.1)], 'blanc_mat', 36, 60)]
    out += group([lathe(h + d * 1.5, d, [(0.45, 0), (0.75, 0.5), (0.95, 1.2), (0.85, 1.75), (0.45, 2.1), (0, 2.2)], 'opale', 18, 80)], 'bulb')
    return out


asset('desk_lamp', architecte(), 256, ('sol',), {'c': (8, 6.9, 8.2), 'span': 17.5, 'yaw': 62, 'pitch': 14}, lit=1.7)

# ================================================================== rubans de LED (une ligne de blocs se touche : profils extrudés sur 16 px)
def profil(pts, mat, x0=0.0, x1=16.0, caps=True, smooth=30.0):
    """Extrusion le long de x d'un contour [(z, y)] ; caps : bouts fermés."""
    n = len(pts)
    V = [(x, y, z) for x in (x0, x1) for z, y in pts]
    F = [(k, (k + 1) % n, n + (k + 1) % n, n + k) for k in range(n if caps else n - 1)]
    if caps:  # contour creux : découpé en triangles, un éventail déborderait
        from mathutils import Vector
        from mathutils.geometry import tessellate_polygon
        T = tessellate_polygon([[Vector((z, y, 0)) for z, y in pts]])
        F += [tuple(t) for t in T] + [tuple(n + k for k in t[::-1]) for t in T]
    return Part(V, F, mat, smooth)


courbe = [(15.35 - 3.1 * math.sin(math.radians(t)) ** 1.15, 10.25 + 2.95 * (1 - math.cos(math.radians(t)))) for t in np.linspace(0, 90, 10)]
corniche = [profil([(16, 9.5), (15.45, 9.5), (15.35, 9.62), (15.35, 10.0)] + courbe + [(12.05, 13.35), (12.0, 13.5), (12.0, 13.9), (12.1, 14.0), (12.5, 14.0), (12.62, 13.9), (12.62, 13.05), (12.75, 12.9), (16, 12.9)], 'blanc_mat', smooth=45),
            profil([(13.1, 12.9), (13.1, 13.12), (15.0, 13.12), (15.0, 12.9)], 'alu')]
corniche += group([profil([(13.25, 13.13), (13.35, 13.34), (14.05, 13.42), (14.75, 13.34), (14.85, 13.13)], 'opale', smooth=80)], 'glow')
asset('led_cornice', corniche, 256, view={'c': (8, 12, 14), 'span': 19, 'pitch': 30, 'yaw': 30}, lit=2.4, suite=True)

bande = [profil([(2.4, 0), (2.4, 0.86), (2.3, 0.98), (1.05, 1.18), (0.72, 1.12), (0.62, 0.98), (0.2, 0.14), (0.12, 0)], 'bronze')] + [profil([(z, 1.02 + (2.05 - z) * 0.11), (z, 1.10 + (2.05 - z) * 0.11), (z - 0.22, 1.13 + (2.05 - z) * 0.11), (z - 0.22, 1.03 + (2.05 - z) * 0.11)], 'caoutchouc') for z in (2.1, 1.7, 1.3)]
bande += group([profil([(0.66, 1.0), (0.44, 0.92), (0.12, 0.30), (0.10, 0.10), (0.24, 0.10)], 'opale', smooth=80)], 'glow')
asset('led_step', bande, 128, ('sol',), {'c': (8, 0.6, 1.2), 'span': 17.5, 'pitch': 26, 'yaw': 28}, lit=2.0, suite=True)

nez = [profil([(1.7, 0), (1.7, 0.10), (1.55, 0.18), (-0.35, 0.28), (-0.75, 0.22), (-0.92, 0.06), (-0.92, -0.05), (-0.30, -1.30), (-0.05, -1.42), (0, -1.42), (0, 0)], 'bronze')] + [profil([(z, 0.10), (z, 0.285 - z * 0.05), (z - 0.2, 0.295 - z * 0.05), (z - 0.2, 0.10)], 'caoutchouc') for z in (1.35, 0.95, 0.55, 0.15)]
nez += group([profil([(-0.93, 0.0), (-1.06, -0.12), (-0.62, -1.12), (-0.40, -1.24), (-0.30, -1.24)], 'opale', smooth=80)], 'glow')
asset('led_step_nez', nez, 128, (), False, lit=2.0, suite=True)

# ================================================================== appareillage
CARRE = square(8, 8, 3, 0.8, 16)


def cadre(m='plastique'):
    return [ring_plate(CARRE, square(8, 8, 2.35, 0.35, 16), 16, 15.25, m, 0.16)]


puits = circle(8, 8, 1.95, 64)
prise = cadre() + [ring_plate(square(8, 8, 2.33, 0.35, 16), puits, 16, 15.12, 'plastique', 0.08), lathe((8, 8, 15.12), BACK, [(1.95, 0), (1.92, 0.75), (0, 0.75)], 'plastique', 32, 35)]
prise += [lathe((8 + dx, 8, 15.86), FRONT, [(0.30, 0), (0.30, 0.03), (0.0, 0.031)], 'trou', 14) for dx in (-0.85, 0.85)] + [lathe((8, 9.15, 15.87), FRONT, [(0.21, 0), (0.21, 0.6), (0.12, 0.74), (0, 0.76)], 'laiton', 12)]
prise += [box(8 + s * 1.93 - 0.06, 7.7, 15.2, 8 + s * 1.93 + 0.06, 8.3, 15.8, 'plastique_gris', 0) for s in (-1, 1)]
asset('outlet', prise, 256, view={'c': (8, 8, 15.4), 'span': 7.6, 'pitch': 14, 'yaw': 28})


def fiche():
    """Fiche 2P+T coudée, face avant ronde moulée : le cordon part vers le bas, le long du mur."""
    m, c = 'noir_mat', (8, 8, 15.9)
    out = [lathe(c, FRONT, [(0, 0), (1.72, 0), (1.80, 0.10), (1.80, 1.0), (2.02, 1.12), (2.10, 1.30), (2.10, 1.95), (2.00, 2.12), (1.62, 2.24), (1.50, 2.20), (1.42, 2.24), (0.62, 2.34), (0, 2.36)], m, 40, 35)]
    # Talon : la coque se resserre vers le presse-étoupe.
    out.append(tube([(8, 7.2, 14.42), (8, 6.1, 14.42), (8, 5.55, 14.46), (8, 5.2, 14.5)], 0, m, 20, radii=[0.92, 0.88, 0.66, 0.50]))
    # Manchon anti-pliure, annelé
    pr = []
    for k in range(6):
        y, r = 0.30 * k, 0.44 - 0.032 * k
        pr += [(r, y), (r, y + 0.17), (r - 0.09, y + 0.19), (r - 0.09, y + 0.28)]
    out.append(lathe((8, 5.25, 14.5), DOWN, [(0.0, 0)] + pr + [(0.2, 1.8), (0, 1.8)], 'caoutchouc', 18, 30))
    # Stries de prise en main sur les flancs et marquage en creux
    for sx in (-1, 1):
        for k in range(5):
            y = 7.0 + 0.5 * k
            x = math.sqrt(2.1 ** 2 - (y - 8) ** 2)
            out.append(box(8 + sx * x - 0.05, y - 0.11, 13.98, 8 + sx * x + 0.05, y + 0.11, 14.56, m, 0.04))
    out.append(lathe((8, 8, 13.57), FRONT, [(0.62, 0), (0.62, 0.03), (0.52, 0.03), (0.52, 0)], 'noir', 28, 30))
    return out


asset('plug', fiche(), 128, view=False)


def pose(deg, x0=None):
    """Bascule d'une touche autour de son axe horizontal (y = 8 px, z = 15,55 px)."""
    c, s = math.cos(math.radians(deg)), math.sin(math.radians(deg))
    cy, cz = 8 / 16, 15.55 / 16

    def f(v):
        x, y, z, u, w, nx, ny, nz = v
        y, z = y - cy, z - cz
        return (x, cy + y * c - z * s, cz + y * s + z * c, u, w, nx, ny * c - nz * s, ny * s + nz * c)
    return f


POSES = [('_on', pose(5)), ('_off', pose(-5))]
fond = [box(5.6, 5.6, 15.75, 10.4, 10.4, 15.95, 'noir_mat', 0)]
asset('switch_single', cadre() + fond + group([box(5.72, 5.72, 15.06, 10.28, 10.28, 15.6, 'plastique', 0.14), lathe((8, 6.3, 15.07), FRONT, [(0.13, 0), (0.13, 0.03), (0, 0.04)], 'orange', 10)], 'a'), 256, view={'c': (8, 8, 15.4), 'span': 7.6, 'pitch': 14, 'yaw': 28}, derive={'a': POSES})
# Vu de face, la gauche est à l'est (x grand) : touche « a ».
asset('switch_double', cadre() + fond + group([box(8.06, 5.72, 15.06, 10.28, 10.28, 15.6, 'plastique', 0.14), lathe((9.17, 6.3, 15.07), FRONT, [(0.13, 0), (0.13, 0.03), (0, 0.04)], 'orange', 10)], 'a')
      + group([box(5.72, 5.72, 15.06, 7.94, 10.28, 15.6, 'plastique', 0.14), lathe((6.83, 6.3, 15.07), FRONT, [(0.13, 0), (0.13, 0.03), (0, 0.04)], 'orange', 10)], 'b'), 256, view={'c': (8, 8, 15.4), 'span': 7.6, 'pitch': 14, 'yaw': 28}, derive={'a': POSES, 'b': POSES})


# ================================================================== maison connectée
def ondes(x, y, z, m='plastique_gris', k=1.0):
    """Petit symbole sans fil : un point et deux arcs, en léger relief."""
    pts = lambda r: [(x + k * r * math.cos(a), y + k * r * math.sin(a), z) for a in np.linspace(math.radians(45), math.radians(135), 7)]
    return [lathe((x, y, z + 0.02), FRONT, [(0.09 * k, 0), (0.09 * k, 0.05), (0, 0.06)], m, 10)] + [tube(pts(r), 0.045 * k, m, 6) for r in (0.27, 0.48)]


def fleche(y, haut, m='plastique_gris'):
    """Triangle de la touche, vers le haut ou vers le bas."""
    s = 1 if haut else -1
    V = [(8 - 0.5, y - s * 0.28, 15.04), (8 + 0.5, y - s * 0.28, 15.04), (8, y + s * 0.42, 15.04)]
    V += [(a, b, 15.2) for a, b, _ in V]
    return Part(V, [(0, 1, 2), (3, 5, 4), (0, 3, 4, 1), (1, 4, 5, 2), (2, 5, 3, 0)], m, 30)


def commande(connecte):
    out = cadre() + fond + [box(5.72, 8.08, 15.08, 10.28, 10.28, 15.7, 'plastique', 0.16), box(5.72, 5.72, 15.08, 10.28, 7.92, 15.7, 'plastique', 0.16), fleche(9.15, True), fleche(6.85, False)]
    return out + (ondes(9.55, 5.98, 15.05, k=0.8) + group([lathe((6.25, 6.2, 15.07), FRONT, [(0.13, 0), (0.13, 0.03), (0, 0.04)], 'vert_led', 12)], 'led') if connecte else [])


VUE = {'c': (8, 8, 15.4), 'span': 7.6, 'pitch': 14, 'yaw': 28}
asset('shutter_switch', commande(False), 256, view=VUE)
asset('shutter_switch_smart', commande(True), 256, view=VUE)
# Prise connectée : anneau gris autour du puits, bouton marche/arrêt et voyant dans les coins du bas
prise_c = prise + [ring_plate(circle(8, 8, 2.14, 64), circle(8, 8, 1.98, 64), 15.3, 15.06, 'plastique_gris', 0.04), lathe((6.02, 6.02, 15.14), FRONT, [(0.24, 0), (0.24, 0.10), (0.18, 0.14), (0, 0.14)], 'plastique_gris', 16)] + ondes(9.98, 9.72, 15.09, k=0.6)
prise_c += group([lathe((9.98, 6.02, 15.12), FRONT, [(0.12, 0), (0.12, 0.05), (0, 0.06)], 'vert_led', 12)], 'led')
asset('outlet_smart', prise_c, 256, view=VUE)

# Compteur d'eau, posé dans un tuyau : l'eau va du nord au sud, le cadran regarde vers le haut ; le jeu l'oriente (EauRenderer)
def axe_z(z0, z1, r, m, seg=24): return tube([(8, 8, z0), (8, 8, z1)], r, m, seg)


compteur = [axe_z(0, 16, 1.5, 'cuivre'), axe_z(2.6, 13.4, 1.95, 'laiton')]
for z0, z1 in ((1.0, 2.8), (13.2, 15.0)):  # écrous à six pans
    compteur.append(tube([(8, 8, z0), (8, 8, z1)], 2.75, 'laiton', 6))
compteur += [lathe((8, 6.0, 8), UP, [(0, 0), (2.6, 0), (3.5, 0.7), (3.7, 1.6), (3.7, 3.2), (3.95, 3.35), (3.95, 3.9), (3.6, 4.0)], 'laiton', 48),
             lathe((8, 9.9, 8), UP, [(3.75, 0), (3.75, 1.5), (3.5, 1.72), (3.1, 1.72), (3.1, 1.45), (0, 1.45)], 'bleu', 48),
             lathe((8, 11.36, 8), UP, [(3.08, 0), (0, 0.01)], 'cadran', 48)]
compteur += [box(5.9, 11.36, 6.6, 10.1, 11.42, 7.75, 'noir', 0), box(5.8, 11.37, 6.5, 10.2, 11.40, 7.85, 'plastique_gris', 0)]
compteur += [box(7.93 + 2.2 * math.sin(k * math.pi / 5) - 0.05, 11.36, 9.2 + 0.9 * math.cos(k * math.pi / 5) - 0.05, 7.93 + 2.2 * math.sin(k * math.pi / 5) + 0.05, 11.4, 9.2 + 0.9 * math.cos(k * math.pi / 5) + 0.05, 'noir', 0) for k in range(10)]
# Vanne d'arrêt en aval : la poignée est un groupe à part, tournée par le jeu
compteur += [lathe((8, 9.4, 12.6), UP, [(0.7, 0), (0.7, 1.3), (0.45, 1.4), (0.45, 1.8), (0, 1.8)], 'laiton', 16)]
manette = group([box(7.45, 11.1, 12.1, 8.55, 11.45, 15.4, 'rouge', 0.12), lathe((8, 11.0, 12.6), UP, [(0.6, 0), (0.6, 0.6), (0.3, 0.7), (0, 0.7)], 'inox', 12)], 'manette')
asset('water_meter', compteur + manette, 512, (), {'c': (8, 8.6, 8), 'span': 19, 'pitch': 38, 'yaw': 52})

# Volet roulant : coffre, coulisses, une lame et la lame finale. Le jeu empile les lames (ShutterRenderer).
coffre = [profil([(16, 10.9), (12.1, 10.9), (10.75, 12.0), (10.6, 12.3), (10.6, 15.65), (10.9, 15.95), (16, 15.95)], 'blanc_mat', smooth=30),
          profil([(10.62, 12.55), (10.52, 12.6), (10.52, 12.7), (10.62, 12.75)], 'plastique_gris')]


def coulisse(x0, x1):
    f = x1 if x0 < 8 else x0  # la gorge regarde l'intérieur
    return [box(x0, 0, 15.25, x1, 16, 16, 'blanc_mat', 0.05), box(x0, 0, 13.35, x1, 16, 14.05, 'blanc_mat', 0.08), box(min(x0, x1) if x0 < 8 else x1 - 0.35, 0, 14, x0 + 0.35 if x0 < 8 else x1, 16, 15.3, 'blanc_mat', 0),
            box(f - 0.16, 0, 14.03, f + 0.02 if x0 < 8 else f + 0.16, 16, 14.12, 'caoutchouc', 0)]


BAS = 4.0  # hauteur où la lame est cuite, loin de l'ombre du coffre
lame = [profil([(14.92, BAS + 0.02), (14.62, BAS + 0.0), (14.36, BAS + 0.16), (14.24, BAS + 0.5), (14.36, BAS + 0.84), (14.62, BAS + 0.98), (14.92, BAS + 0.98), (15.02, BAS + 0.5)], 'blanc_mat', smooth=50)]
finale = [profil([(15.1, BAS - 1.35), (14.2, BAS - 1.35), (14.05, BAS - 1.2), (14.05, BAS - 0.15), (14.2, BAS), (15.1, BAS)], 'blanc_mat', smooth=30), profil([(14.95, BAS - 1.6), (14.35, BAS - 1.6), (14.35, BAS - 1.35), (14.95, BAS - 1.35)], 'caoutchouc')]


def descend(d):
    return lambda v: (v[0], v[1] - d / 16, *v[2:])


asset('roller_shutter', coffre + group(coulisse(0, 1.1), 'gauche') + group(coulisse(14.9, 16), 'droite') + group(lame, 'lame') + group(finale, 'finale'), 512, view=False, suite=True, derive={'lame': [('', descend(BAS))], 'finale': [('', descend(BAS - 1.6))]})
if ONLY and 'roller_shutter' in ONLY or not ONLY:  # icône : un volet à moitié fermé
    vu = coffre + coulisse(0, 1.1) + coulisse(14.9, 16) + [move(p, dy=k - BAS) for k in range(5, 11) for p in lame] + [move(p, dy=5 - BAS) for p in finale]
    s_ = reset()
    img_ = bpy.data.images.new('icone', 64, 64, alpha=False)
    build(vu, 'icone', img_)
    icon(s_, 'roller_shutter', (8, 8, 14), 23, 28, 16)


def module(x, y, w=1.5, on=True, manette='bleu', z=13.6):
    """Disjoncteur modulaire : corps, nez, manette, vis de borne."""
    out = [box(x, y - 1.55, z, x + w - 0.05, y + 1.55, 15.2, 'plastique', 0.05), box(x, y - 0.75, z - 0.42, x + w - 0.05, y + 0.75, z + 0.1, 'plastique', 0.06)]
    h = 0.22 if on else -0.28
    out += [box(x + w * 0.27, y + h - 0.16, z - 0.8, x + w * 0.70, y + h + 0.2, z - 0.35, manette, 0.05)]
    return out + [lathe((x + w / 2, y + s * 1.2, z), FRONT, [(0.24, 0), (0.24, 0.02), (0, 0.021)], 'inox', 10) for s in (-1, 1)]


def coffret():
    m = 'plastique'
    out = [box(1.5, 0.5, 14.6, 14.5, 15.5, 16, m, 0.2), ring_plate(square(8, 8, 7.5, 0.5, 16, 6.5), square(8, 8, 6.7, 0.3, 16, 5.7), 14.7, 12.7, m, 0.2)]
    out += [box(2.2, 1.2, 14.2, 13.8, 14.8, 14.65, 'plastique_gris', 0)]
    out += [box(9.0, 11.2, 13.4, 13.4, 14.2, 14.4, 'plastique_gris', 0.1), face(9.4, 11.9, 13.0, 13.4, 13.38, 'compteur'), lathe((9.35, 11.6, 13.4), FRONT, [(0.12, 0), (0.12, 0.05), (0, 0.06)], 'vert_led', 10)]
    out += module(3.2, 12.7, 2.3, True, 'rouge') + module(5.6, 12.7, 2.3, True, 'noir')
    for r in range(2):
        for k in range(6):
            out += module(2.75 + k * 1.78, 8.4 - r * 4.4, 1.72, not (r == 1 and k == 0))
        out.append(face(2.75, 10.05 - r * 4.4, 13.4, 10.55 - r * 4.4, 13.5, 'reperes'))
    out += [box(2.35, 1.35, 13.6, 13.65, 2.1, 14.3, m, 0.08), face(11.6, 1.45, 12.2, 2.0, 13.58, 'danger')]
    out += [lathe((x, y, 12.72), FRONT, [(0.22, 0), (0.2, 0.06), (0, 0.07)], 'plastique_gris', 12) for x in (2.05, 13.95) for y in (1.05, 14.95)]
    out += [box(2.3, 7.4, 12.2, 2.75, 8.8, 12.75, m, 0.12)]
    out += [marque('g', 14.53, 11.3, 14.35, 2.9, 'entree400'), marque('d', 1.47, 11.3, 14.35, 2.9, 'sortie230'), marque('h', 11.6, 15.53, 14.35, 2.9, 'entree400')]
    return out


asset('electric_panel', coffret(), 1024, view={'c': (8, 8, 14), 'span': 18.5, 'pitch': 10, 'yaw': 28}, glass=pane((13.7, 1.3, 12.72), (2.3, 1.3, 12.72), (2.3, 14.7, 12.72), (13.7, 14.7, 12.72)))



def persienne(x0, x1, y0, y1, z, n, mat, dedans=1):
    """Grille à lames inclinées sur une face avant (dedans = 1) ou arrière (-1)."""
    out = [box(x0, y0, z + 0.25 * dedans - 0.02, x1, y1, z + 0.25 * dedans + 0.02, 'trou', 0)]
    p = (y1 - y0) / n
    for k in range(n):
        y = y0 + p * k
        V = [(x, y_, z_) for x in (x0, x1) for y_, z_ in ((y + p * 0.95, z + 0.22 * dedans), (y + p * 0.18, z - 0.18 * dedans), (y + p * 0.02, z - 0.18 * dedans), (y + p * 0.80, z + 0.22 * dedans))]
        out.append(Part(V, [(0, 1, 2, 3), (7, 6, 5, 4), (0, 4, 5, 1), (1, 5, 6, 2), (2, 6, 7, 3), (3, 7, 4, 0)], mat, 30))
    return out


def poste():
    """Poste de transformation compact : socle et toit en béton, caisson vert, deux portes à persiennes."""
    v, b = 'vert_poste', 'beton'
    out = [box(-7, 0, -3, 23, 2.4, 19, b, 0.35), box(-6.2, 2.3, -2.2, 22.2, 23.4, 18.2, v, 0.25)]
    out += [box(-7.6, 23.2, -3.8, 23.6, 24.6, 19.8, b, 0.4), box(-6.6, 24.5, -2.8, 22.6, 26.0, 18.8, b, 0.9)]
    for x0, x1 in ((-5.4, 7.75), (8.25, 21.4)):  # portes
        out += [box(x0, 3.2, -2.75, x1, 22.4, -2.1, v, 0.18), box(x0 + 0.9, 4.2, -2.86, x1 - 0.9, 9.6, -2.6, v, 0.08), box(x0 + 0.9, 16.0, -2.86, x1 - 0.9, 21.4, -2.6, v, 0.08)]
        out += persienne(x0 + 1.5, x1 - 1.5, 4.7, 9.1, -2.86, 7, v) + persienne(x0 + 1.5, x1 - 1.5, 16.5, 20.9, -2.86, 7, v)
        g = x0 - 0.15 if x0 < 0 else x1 + 0.15
        out += [lathe((g, y, -2.75), UP, [(0.34, 0), (0.34, 1.5), (0, 1.51)], 'inox', 12) for y in (5.0, 12.0, 19.0)]
    out += [box(7.0, 11.2, -3.05, 7.6, 14.0, -2.7, 'noir_mat', 0.1), tube([(7.3, 11.7, -3.0), (7.3, 11.9, -3.5), (7.3, 13.3, -3.5), (7.3, 13.5, -3.0)], 0.17, 'inox', 10), lathe((7.3, 10.7, -2.76), FRONT, [(0.32, 0), (0.32, 0.12), (0.12, 0.13), (0, 0.05)], 'laiton', 14)]
    out += [face(9.6, 10.8, 20.0, 14.6, -2.77, 'poste'), face(-3.0, 10.7, 1.4, 15.1, -2.77, 'danger')]
    for x in (-5.0, 9.5):  # aération arrière
        out += [Part([(a, y, c) for a, y, c in p.v], [tuple(reversed(f)) for f in p.f], p.mat, p.smooth) for p in persienne(x, x + 11.5, 15.5, 21.0, 18.2, 7, v, -1)]
    # Arrivée de la ligne, par le toit : trois isolateurs autour du câble
    out += [lathe((8, 25.9, 8), UP, [(3.0, 0), (3.0, 0.35), (2.7, 0.5), (0, 0.5)], 'inox', 28)]
    for k in range(3):
        a = 2 * math.pi * k / 3 + math.pi / 2
        c = (8 + 1.75 * math.cos(a), 26.3, 8 + 1.75 * math.sin(a))
        out.append(lathe(c, UP, [(0.62, 0), (0.62, 0.25), (0.34, 0.4), (0.72, 0.62), (0.34, 0.86), (0.66, 1.08), (0.3, 1.3), (0.18, 1.7), (0, 1.72)], 'emaille_vert', 18, 50))
    out += [box(x, 24.9, z, x + 0.9, 26.5, z + 0.9, 'inox', 0.15) for x in (-5.6, 20.7) for z in (-1.8, 16.9)]  # anneaux de levage
    out += [marque('g', 22.24, 15.5, 8, 9, 'entree48'), marque('d', -6.24, 15.5, 8, 9, 'sortie230'), marque('a', 8, 11.2, 18.27, 8, 'sortie230'), marque('h', 16.5, 26.03, 8, 7, 'entree48')]
    out += [presse((22.2, 8, 8), (1, 0, 0)), presse((-6.2, 8, 8), (-1, 0, 0)), presse((8, 8, 18.2), BACK)]
    return out


def tgbt():
    """Tableau général basse tension : armoire d'acier, disjoncteur général, départs derrière une vitre, centrale de mesure."""
    m = 'gris_armoire'
    out = [box(0.3, 0, 6.6, 15.7, 1.0, 16, 'noir_mat', 0.1), box(0.2, 0.9, 6.2, 15.8, 16, 16, m, 0.18)]
    out += [box(0.7, 1.4, 5.75, 15.3, 15.5, 6.3, m, 0.14)]                                  # porte
    out += [box(1.4, 9.6, 5.6, 6.6, 14.7, 5.85, 'noir_mat', 0.08), box(2.6, 10.6, 5.1, 5.4, 13.7, 5.7, 'noir', 0.12)]  # disjoncteur général
    out += [box(3.55, 11.2, 4.45, 4.45, 13.1, 5.2, 'rouge', 0.14), face(1.6, 14.0, 6.4, 14.6, 5.58, 'tgbt')]
    out += [box(9.3, 10.6, 5.55, 13.9, 14.7, 5.85, 'noir_mat', 0.1), face(9.7, 10.9, 13.5, 14.4, 5.54, 'mesure')]
    out += [box(1.5, 2.6, 5.72, 14.5, 8.9, 5.80, 'trou', 0)]                                    # fond de la fenêtre des départs
    for r in range(2):
        out += [box(1.8, 6.95 - r * 3.0, 5.55, 14.2, 7.15 - r * 3.0, 5.7, 'alu', 0.02)]
        for k in range(8):
            x = 2.0 + k * 1.52
            out += [box(x, 5.95 - r * 3.0, 5.30, x + 1.36, 8.15 - r * 3.0, 5.72, 'plastique', 0.06), box(x + 0.42, 6.7 - r * 3.0, 4.98, x + 0.94, 7.4 - r * 3.0, 5.35, 'noir' if (k + r) % 5 else 'bleu', 0.05)]
    out += ring_cadre(1.2, 2.3, 14.8, 9.2, 4.75, 5.8, m)
    out += [lathe((x, 1.95, 5.75), FRONT, [(0.24, 0), (0.24, 0.1), (0, 0.16)], c, 14) for x, c in ((2.0, 'vert_led'), (3.0, 'orange'), (4.0, 'rouge'))]
    out += [box(14.65, 9.5, 5.2, 15.05, 11.6, 5.8, 'noir_mat', 0.1), face(7.05, 10.4, 8.85, 12.2, 5.74, 'danger')]
    out += [lathe((8, 15.9, 11), UP, [(3.1, 0), (3.1, 0.1), (2.2, 0.1)], 'inox', 28)] + [vis(x, 15.95, z, UP, 0.24) for x in (1.2, 14.8) for z in (7.4, 14.8)]
    out += [marque('g', 15.83, 12.4, 11, 5.4, 'entree400'), marque('d', 0.17, 12.4, 11, 5.4, 'sortie230'), marque('a', 8, 9.7, 16.03, 5.4, 'sortie230'), marque('h', 13.2, 16.03, 11, 3.6, 'entree400')]
    out += [presse((15.8, 8, 11), (1, 0, 0), 1.1), presse((0.2, 8, 11), (-1, 0, 0), 1.1)]
    return out


def ring_cadre(x0, y0, x1, y1, z0, z1, m):
    return [box(x0, y0, z0, x1, y0 + 0.45, z1, m, 0.08), box(x0, y1 - 0.45, z0, x1, y1, z1, m, 0.08), box(x0, y0, z0, x0 + 0.45, y1, z1, m, 0.08), box(x1 - 0.45, y0, z0, x1, y1, z1, m, 0.08)]


asset('substation', poste(), 2048, ('sol',), {'c': (8, 12.5, 8), 'span': 46, 'pitch': 20, 'yaw': 32})
asset('main_switchboard', tgbt(), 1024, view={'c': (8, 8, 11), 'span': 21.5, 'pitch': 12, 'yaw': 28})

# ================================================================== production et stockage
pan = [box(0.1, 1.75, 0.1, 15.9, 3.3, 15.9, 'alu', 0.12), decal((0.55, 3.32, 15.45), (15.45, 3.32, 15.45), (15.45, 3.32, 0.55), (0.55, 3.32, 0.55), E_ + 'cellules.png')]
pan += [box(x, 0.0, 0.1, x + 1.0, 1.2, 15.9, 'alu', 0.1) for x in (2.6, 12.4)] + [box(x - 0.2, 1.1, z, x + 1.2, 1.85, z + 1.0, 'inox', 0.08) for x in (2.6, 12.4) for z in (1.2, 13.8)]
pan += [box(5.6, 0.5, 6.0, 10.4, 1.7, 10.0, 'noir_mat', 0.2), tube([(8, 1.1, 10), (8, 0.7, 12), (8, 0.4, 15.9)], 0.22, 'noir_mat', 8)]
asset('solar_panel', pan, 512, ('sol',), {'c': (8, 2, 8), 'span': 24.5, 'pitch': 38})

bat = [box(0.8, 0.15, 9.2, 15.2, 15.85, 15.6, 'blanc_mat', 0.9), box(1.5, 0.05, 10.2, 14.5, 15.95, 15.8, 'plastique_gris', 0.2), face(8.8, 2.0, 13.6, 3.5, 9.18, 'batterie')]
bat += [box(3.0, 3.0, 9.12, 3.9, 13.0, 9.35, 'verre_noir', 0.08)] + group([box(3.15, 3.2 + k * 1.95, 9.08, 3.75, 4.95 + k * 1.95, 9.2, 'verre_noir', 0.03) for k in range(5)], 'seg')
bat += [box(6.6, 15.75, 11.4, 9.4, 16, 14.2, 'noir_mat', 0.05)]
if not ONLY or 'battery' in ONLY:
    asset('battery', bat, 256, view={'c': (8, 8, 12.4), 'span': 22, 'pitch': 14})
    # Un maillage par segment allumé, posé juste devant l'éteint.
    seg = read(A + 'meshes/battery_seg.mesh')
    n = len(seg) // 5
    for k in range(5):
        write(A + f'meshes/battery_seg{k + 1}.mesh', [[(c[0], c[1], c[2] - 0.0012, 0.5, 0.5, *c[5:]) for c in q] for q in seg if 3.2 + k * 1.95 - 0.1 < sum(c[1] for c in q) * 4 < 5.0 + k * 1.95])


def dynamo():
    b, f = 'emaille_bleu', 'fonte'
    out = [lathe((8, 8, 2.6), BACK, [(5.6, 0), (6.0, 0.25), (6.0, 9.4), (5.6, 9.65)], b, 48, 35)]
    for k in range(28):  # ailettes de refroidissement
        a = 2 * math.pi * k / 28
        if abs(math.sin(a)) > 0.80 and math.sin(a) > 0 and abs(math.cos(a)) < 0.42:
            continue
        r = tube([(8 + 6.0 * math.cos(a), 8 + 6.0 * math.sin(a), 3.4), (8 + 6.0 * math.cos(a), 8 + 6.0 * math.sin(a), 11.4)], 0.1, b, 4)
        c, s = math.cos(a), math.sin(a)
        V = [(8 + r_ * c - w * s, 8 + r_ * s + w * c, z) for z in (3.3, 11.5) for r_, w in ((5.9, -0.13), (6.75, -0.07), (6.75, 0.07), (5.9, 0.13))]
        out.append(Part(V, [(0, 1, 2, 3), (7, 6, 5, 4), (0, 4, 5, 1), (1, 5, 6, 2), (2, 6, 7, 3)], b, 30))
    out += [lathe((8, 8, 0.1), BACK, [(2.35, 2.2), (2.35, 0.1), (2.5, 0), (3.2, 0.05), (3.4, 0.5), (4.6, 1.3), (6.35, 1.7), (6.5, 1.9), (6.5, 2.7), (6.0, 2.8)], f, 48, 35), lathe((8, 8, 0.35), BACK, [(2.34, 0), (2.34, 6)], 'trou', 32)]
    out += [lathe((8 + 5.75 * math.cos(a), 8 + 5.75 * math.sin(a), 1.75), FRONT, [(0.42, 0), (0.42, 0.35), (0, 0.38)], 'inox', 6, 20) for a in (0.785, 2.356, 3.927, 5.498)]
    out += [lathe((8, 8, 12.0), BACK, [(6.0, 0), (6.5, 0.1), (6.5, 2.6), (6.1, 3.3), (5.4, 3.7), (5.2, 3.7)], f, 48, 35), lathe((8, 8, 15.5), BACK, [(5.3, 0), (0, 0.02)], 'trou', 40)]
    for r in (1.2, 2.2, 3.2, 4.2, 5.2):
        out.append(tube([(8 + r * math.cos(t), 8 + r * math.sin(t), 15.72) for t in np.linspace(0, 2 * math.pi, 33)], 0.13, f, 5, caps=(False, False)))
    out += [box(7.75, 2.7, 15.62, 8.25, 13.3, 15.86, f, 0.05), box(2.7, 7.75, 15.62, 13.3, 8.25, 15.86, f, 0.05), disc_plate((8, 8, 15.6), BACK, 1.0, 0.38, 0.1, f, 20)]
    out += [box(1.4, 0, 3.4, 4.2, 1.1, 11.6, b, 0.15), box(11.8, 0, 3.4, 14.6, 1.1, 11.6, b, 0.15), box(3.4, 0.4, 4.2, 5.2, 3.4, 10.8, b, 0.15), box(10.8, 0.4, 4.2, 12.6, 3.4, 10.8, b, 0.15)]
    out += [vis(x, 1.1, z, UP, 0.4) for x in (2.3, 13.7) for z in (4.4, 10.6)]
    out += [box(5.3, 13.4, 4.6, 10.7, 15.7, 10.2, b, 0.2), box(5.0, 15.3, 4.3, 11.0, 15.95, 10.5, b, 0.15)] + [vis(x, 15.95, z, UP, 0.26) for x in (5.5, 10.5) for z in (4.8, 10.0)]
    out += [lathe((5.3, 14.4, 7.4), (-1, 0, 0), [(0.85, 0), (0.85, 0.5), (0.6, 0.55), (0.6, 1.1), (0.4, 1.2), (0, 1.2)], 'noir_mat', 14)]
    s = math.sin(math.radians(20)), math.cos(math.radians(20))
    # plaque signalétique sur le flanc est
    out += [box(14.0, 6.2, 5.0, 14.9, 9.8, 10.0, b, 0.1), decal((14.92, 6.5, 9.7), (14.92, 6.5, 5.3), (14.92, 9.5, 5.3), (14.92, 9.5, 9.7), E_ + 'plaque.png')]
    return out


asset('dynamo', dynamo(), 512, ('sol',), {'c': (8, 7.8, 8), 'span': 23, 'yaw': 40, 'pitch': 22})

four = [box(0.05, 0.05, 1.8, 15.95, 15.95, 15.95, 'inox', 0.15), box(0.1, 0.1, 1.2, 15.9, 12.4, 2.0, 'verre_noir', 0.15), box(0.1, 12.6, 1.2, 15.9, 15.9, 2.0, 'inox', 0.15)]
four += [face(5.4, 13.4, 10.6, 15.0, 1.18, 'four')]
for x in (2.7, 13.3):
    four += [lathe((x, 14.25, 1.2), FRONT, [(1.15, 0), (1.15, 0.12), (0.95, 0.15), (0.9, 0.95), (0.75, 1.1), (0, 1.1)], 'inox', 28, 35), box(x - 0.07, 14.4, 0.02, x + 0.07, 15.05, 0.14, 'noir', 0)]
four += [tube([(1.6, 11.3, 0.45), (14.4, 11.3, 0.45)], 0.36, 'inox', 14)] + [tube([(x, 11.3, 0.45), (x, 11.3, 1.3)], 0.28, 'inox', 10) for x in (2.6, 13.4)]
four += group([decal((13.2, 2.2, 1.17), (2.8, 2.2, 1.17), (2.8, 9.2, 1.17), (13.2, 9.2, 1.17), E_ + 'vitre.png')], 'vitre')
asset('electric_furnace', four, 256, ('sol',), {'c': (8, 8, 8), 'span': 25.5, 'pitch': 18, 'yaw': 28})

def icone(name, parts, **v):
    if ONLY and name not in ONLY:
        return
    s = reset()
    build(parts, name, None)
    icon(s, name, v.get('c', (8, 8, 8)), v.get('span', 20), v.get('yaw', 35), v.get('pitch', 28))
    print('== icone', name)


# ================================================================== objets : icône seule
f27 = []
for i in range(5):
    f27 += [(0.62, i * 0.28), (0.70, i * 0.28 + 0.14)]


def ampoule_led():
    return [lathe((8, 2.2, 8), UP, [(0, -0.5), (0.7, -0.4), (1.2, 0)] + [(r * 2, h * 2) for r, h in f27] + [(1.36, 2.8)], 'alu', 24, 60), lathe((8, 5.0, 8), UP, [(1.4, 0), (1.9, 0.15), (2.6, 2.3), (2.95, 3.4), (2.95, 3.7)], 'blanc_mat', 32, 50),
            lathe((8, 8.7, 8), UP, [(2.9, 0), (3.0, 0.5), (2.85, 1.7), (2.25, 2.9), (1.3, 3.6), (0, 3.85)], 'opale', 32, 80), lathe((8, 8.62, 8), UP, [(2.98, 0), (3.03, 0.1), (2.98, 0.2)], 'arc', 40)]


MATS['cadran_vert'] = ((0.36, 0.44, 0.33), 0.0, 0.45, 0.2)
MATS['arc'] = ((0.9, 0.2, 0.7), 0.0, 0.3, 0.2)
MATS['quartz_chaud'] = ((1.0, 0.55, 0.16), 0.0, 0.10, 0.6)
MATS['quartz_froid'] = ((0.55, 0.80, 1.0), 0.0, 0.10, 0.6)
MATS['bague_chaude'] = ((0.85, 0.38, 0.05), 0.0, 0.35, 0.3)
MATS['bague_froide'] = ((0.10, 0.36, 0.75), 0.0, 0.35, 0.3)


def ampoule_halogene(q, bague):
    return [lathe((8, 2.2, 8), UP, [(0, -0.5), (0.7, -0.4), (1.2, 0)] + [(r * 2, h * 2) for r, h in f27] + [(1.36, 2.8)], 'alu', 24, 60), lathe((8, 5.0, 8), UP, [(1.38, 0), (1.42, 0.1), (1.42, 0.7), (1.3, 0.8)], bague, 28),
            lathe((8, 5.7, 8), UP, [(1.32, 0), (1.5, 0.8), (2.3, 2.3), (2.85, 3.7), (2.9, 4.6), (2.5, 5.8), (1.7, 6.6), (0.8, 7.0), (0, 7.1)], q, 32, 80)]


icone('led_bulb', ampoule_led(), c=(8, 7, 8), span=13.5, yaw=30, pitch=14)
icone('halogen_bulb_warm', ampoule_halogene('quartz_chaud', 'bague_chaude'), c=(8, 7, 8), span=13.5, yaw=30, pitch=14)
icone('halogen_bulb_cool', ampoule_halogene('quartz_froid', 'bague_froide'), c=(8, 7, 8), span=13.5, yaw=30, pitch=14)

mm = [box(4.6, 1.0, 6.6, 11.4, 15.0, 9.6, 'jaune', 0.7), box(5.1, 1.5, 6.25, 10.9, 14.5, 7.0, 'noir_mat', 0.3), box(5.5, 10.6, 6.05, 10.5, 14.0, 6.4, 'plastique_gris', 0.12), face(5.75, 10.9, 10.25, 13.7, 6.03, 'multimetre')]
mm += [face(5.6, 3.9, 10.4, 8.7, 6.22, 'selecteur'), lathe((8, 6.3, 6.25), FRONT, [(1.35, 0), (1.35, 0.35), (1.2, 0.55), (0, 0.55)], 'noir', 28, 35), box(7.75, 5.2, 5.3, 8.25, 7.6, 5.8, 'plastique', 0.1)]
mm += [lathe((x, 2.6, 6.27), FRONT, [(0.62, 0), (0.62, 0.12), (0.36, 0.14), (0.34, -0.3), (0, -0.3)], c, 16) for x, c in ((6.2, 'rouge'), (8, 'noir_mat'), (9.8, 'rouge'))]
mm += [box(5.5 + k * 1.3, 9.35, 6.05, 6.4 + k * 1.3, 9.95, 6.3, 'plastique_gris', 0.08) for k in range(4)]
for x, c, dx in ((8, 'noir_mat', -1), (9.8, 'rouge', 1)):
    mm += [tube(bezier((x, 2.6, 6.0), (x, 2.0, 3.6), (x + dx * 3.6, -1.0, 4.0), (x + dx * 3.2, 5.5, 5.2), 18), 0.24, c, 8), tube([(x + dx * 3.2, 5.4, 5.2), (x + dx * 3.2, 9.6, 5.6)], 0.42, c, 12, radii=[0.34, 0.44]), tube([(x + dx * 3.2, 9.5, 5.6), (x + dx * 3.2, 11.6, 5.8)], 0.12, 'inox', 8, radii=[0.14, 0.05])]
icone('multimeter', mm, c=(8.4, 7.4, 7), span=17.5, yaw=24, pitch=16)

ml = [box(0.8, 1.2, 4.6, 15.2, 6.2, 11.4, 'noir_mat', 0.7), box(0.8, 6.3, 4.6, 15.2, 11.0, 11.4, 'jaune', 0.7), box(0.6, 5.9, 4.4, 15.4, 6.6, 11.6, 'noir_mat', 0.25)]
ml += [face(6.2, 6.95, 9.8, 10.55, 4.57, 'mallette'), tube([(5.0, 10.7, 8), (5.0, 12.4, 8)] + arc((5.7, 12.4, 8), 0.7, 180, 90, ((1, 0, 0), (0, 1, 0)), 5)[1:] + [(10.3, 13.1, 8)] + arc((10.3, 12.4, 8), 0.7, 90, 0, ((1, 0, 0), (0, 1, 0)), 5)[1:] + [(11.0, 10.7, 8)], 0.52, 'noir_mat', 14)]
ml += [box(x, 5.0, 3.95, x + 1.7, 7.6, 4.7, 'inox', 0.12) for x in (2.6, 11.7)] + [box(x + 0.3, 5.2, 3.75, x + 1.4, 6.2, 4.05, 'inox', 0.08) for x in (2.6, 11.7)]
ml += [box(x, 0.8, z, x + 1.4, 1.4, z + 1.2, 'caoutchouc', 0.15) for x in (1.6, 13.0) for z in (5.2, 9.6)] + [box(1.6 + k * 1.1, 2.0, 4.45, 2.1 + k * 1.1, 4.4, 4.7, 'noir_mat', 0.06) for k in range(12)]
icone('tool_case', ml, c=(8, 6.6, 8), span=20, yaw=28, pitch=20)

# ================================================================== câbles
SEGT = 12
MATS['gaine_bleue'] = ((0.03, 0.17, 0.55), 0.0, 0.42, 0.15)
MATS['gaine_rouge'] = ((0.60, 0.03, 0.02), 0.0, 0.34, 0.25)
MATS['gaine_jaune'] = ((0.83, 0.50, 0.012), 0.0, 0.34, 0.25)
MATS['gaine_marron'] = ((0.16, 0.055, 0.018), 0.0, 0.34, 0.25)
# Le tracé et la forme des câbles posés sont calculés en jeu (CablePath, CableModel) : ici, seulement leurs couronnes.
CABLES = {'cable_1_5': (0.42, 7, ['gaine_jaune']), 'cable_2_5': (0.52, 6, ['gaine_rouge']), 'cable_6': (0.70, 5, ['gaine_marron']), 'cable_25': (1.15, 3, ['gaine_jaune', 'gaine_rouge', 'gaine_marron', 'gaine_rouge'])}
for n_, (k_, tours, cols) in CABLES.items():
    pas, c_ = k_ * 1.9, []
    for i in range(tours):
        R_ = 5.6 - (i % 2) * k_ * 0.8
        c_ += [(8 + R_ * math.cos(a), 3.0 + (i + a / (2 * math.pi)) * pas, 8 + R_ * math.sin(a)) for a in np.linspace(0, 2 * math.pi, 41)[:-1]]
    y_ = c_[-1][1]
    c_ += [(13.6, y_ + 0.5, 8.6), (13.9, y_ + 1.4, 10.4), (13.8, y_ + 2.3, 12.4)]
    p_ = []
    if len(cols) == 1:
        p_ = [tube(c_, k_, cols[0], 14)]
        e_, f_ = np.array(c_[-1]), np.array(c_[-1]) - np.array(c_[-2])
        p_.append(tube([e_ - f_ * 0.1, e_ + f_ * 0.75], k_ * 0.55, 'cuivre', 10))
    else:
        P_, L_ = [np.array(p) for p in c_], 0.0
        brins = [[] for _ in cols]
        for i, p in enumerate(P_):
            t_ = P_[min(i + 1, len(P_) - 1)] - P_[max(i - 1, 0)]
            _, u_, w_ = _frame(t_)
            L_ += np.linalg.norm(p - P_[i - 1]) if i else 0
            for k in range(len(cols)):
                a = L_ / 7.0 * 2 * math.pi + k * math.pi / 2
                brins[k].append(p + k_ * 0.54 * (math.cos(a) * u_ + math.sin(a) * w_))
        for k, b_ in enumerate(brins):
            p_.append(tube(b_, k_ * 0.50, cols[k], 10))
            f_ = b_[-1] - b_[-2]
            p_.append(tube([b_[-1] - f_ * 0.1, b_[-1] + f_ * 0.6], k_ * 0.30, 'cuivre', 8))
    for a in (0.6, 2.7, 4.8):  # colliers
        q_ = np.array([8 + 5.35 * math.cos(a), 3.0 + tours * pas / 2, 8 + 5.35 * math.sin(a)])
        o_ = np.array([math.cos(a), 0, math.sin(a)])
        h_ = tours * pas / 2 + k_ * 0.9
        p_.append(tube([q_ + o_ * x + np.array([0, y, 0]) for x, y in ((k_ + 0.35, -h_), (k_ + 0.35, h_), (-k_ * 1.9, h_), (-k_ * 1.9, -h_), (k_ + 0.35, -h_))], 0.13, 'noir_mat', 6))
    icone(n_, p_, c=(8.8, 4.2 + tours * pas / 2, 8.8), span=17)

# Vitre du four chaude : même place que l'éteinte, à peine devant, avec l'image entière.
if not ONLY or 'electric_furnace' in ONLY:
    write(A + 'meshes/electric_furnace_chaud.mesh', [[(x / 16, y / 16, 1.165 / 16, u, v, 0, 0, -1) for x, y, u, v in ((13.2, 2.2, 0, 1), (2.8, 2.2, 1, 1), (2.8, 9.2, 1, 0), (13.2, 9.2, 0, 0))]])


# ================================================================== écran du tableau : vues de face, sans perspective
def vue(name, parts, x0, y0, x1, y1, px):
    """Image de l'interface : le rectangle (x0 y0 x1 y1), face au nord, rendu à px pixels par unité."""
    if ONLY and name not in ONLY and 'gui' not in ONLY:
        return
    from mathutils import Vector
    s = reset()
    build(parts, name, None)
    cam = bpy.data.objects.new('cam', bpy.data.cameras.new('cam'))
    cam.data.type = 'ORTHO'
    w, h = x1 - x0, y1 - y0
    cam.data.ortho_scale = max(w, h) / 16
    c = np.array(to_bl(((x0 + x1) / 2, (y0 + y1) / 2, 0)))
    cam.location = c + np.array([0, 4, 0])
    cam.rotation_euler = Vector((0, -1, 0)).to_track_quat('-Z', 'Y').to_euler()
    bpy.context.collection.objects.link(cam)
    s.camera = cam
    for pos, e, taille in (((1.4, 2.6, 2.2), 105, 0.8), ((-1.8, 2.4, 0.4), 30, 1.6)):
        l = bpy.data.objects.new('l', bpy.data.lights.new('l', 'AREA'))
        l.data.energy, l.data.size = e, taille
        l.location = c + np.array(pos)
        l.rotation_euler = Vector(c - np.array(l.location)).to_track_quat('-Z', 'Y').to_euler()
        bpy.context.collection.objects.link(l)
    s.world.node_tree.nodes['Background'].inputs[1].default_value = 0.55
    s.render.film_transparent = True
    s.render.resolution_x, s.render.resolution_y = round(w * px), round(h * px)
    s.render.image_settings.file_format = 'PNG'
    s.render.image_settings.color_mode = 'RGBA'
    s.render.filepath = os.path.abspath(A + 'textures/gui/' + name + '.png')
    s.cycles.samples = 48 if FAST else 256
    bpy.ops.render.render(write_still=True)
    print('== vue', name)


def fond_tableau():
    """Coffret ouvert de 22,8 x 23,6 unités : trois rails, plaque de fond, bornier."""
    m = 'plastique'
    W, H = 22.8, 23.6
    c = lambda h, w, r: square(W / 2, H / 2, h, r, 24, w)
    out = [ring_plate(c(11.75, 11.35, 0.9), c(11.0, 10.6, 0.5), 16, 11.6, m, 0.25), box(0.6, 0.6, 15.6, W - 0.6, H - 0.6, 16, 'plastique_gris', 0)]
    out += [box(0.75, 0.75, 15.2, W - 0.75, H - 0.75, 15.65, m, 0.05)]
    for y in (19.0, 12.2, 4.8):
        out += [box(1.2, y - 0.62, 14.7, W - 1.2, y + 0.62, 15.2, 'alu', 0.05), box(1.2, y - 0.85, 14.5, W - 1.2, y - 0.62, 15.2, 'alu', 0.04), box(1.2, y + 0.62, 14.5, W - 1.2, y + 0.85, 15.2, 'alu', 0.04)]
        out += [lathe((x, y, 14.68), FRONT, [(0.24, 0), (0.24, 0.02), (0, 0.021)], 'trou', 12) for x in np.arange(2.2, W - 1.5, 1.35)]
    out += [vis(x, y, 11.62, FRONT, 0.24, 'inox') for x in (0.42, W - 0.42) for y in (0.42, H - 0.42)]
    # fils qui arrivent en haut et repartent en bas de chaque rangée
    for r, (a, b) in enumerate(((16.0, 15.3), (8.7, 8.2))):
        for k in range(6):
            x = 2.75 + k * 3.45
            for dx, col in ((-0.32, 'gaine_bleue'), (0.32, 'gaine_rouge')):
                out.append(tube(bezier((x + dx, a + 0.2, 13.9), (x + dx, a + 0.9, 13.9), (x + dx, a + 0.6, 14.9), (x + dx, a + 1.4, 15.0), 8), 0.13, col, 8))
    return out


def gros_disjoncteur(w, h, ouvert, manette, fenetre=True):
    """Disjoncteur de w x h unités, vu de près : corps, nez, manette, voyant, bornes à vis, logements."""
    m, z = 'plastique', 13.4
    y = h / 2
    out = [box(0.05, 0.05, z, w - 0.05, h - 0.05, 15.2, m, 0.12), box(0.08, y - h * 0.26, z - 1.0, w - 0.08, y + h * 0.26, z + 0.1, m, 0.16)]
    out += [box(w * 0.20, y - h * 0.105, z - 1.06, w * 0.80, y + h * 0.105, z - 0.95, 'noir_mat', 0.02)]
    o = -h * 0.045 if ouvert else h * 0.045
    out += [box(w * 0.24, y + o - h * 0.055, z - 2.0, w * 0.76, y + o + h * 0.055, z - 1.0, manette, 0.12), box(w * 0.28, y + o - 0.05, z - 2.05, w * 0.72, y + o + 0.05, z - 1.96, 'noir_mat' if manette != 'noir_mat' else 'plastique_gris', 0)]
    if fenetre:
        out += [box(w * 0.34, y - h * 0.185, z - 1.05, w * 0.66, y - h * 0.145, z - 0.96, 'vert_led' if ouvert else 'rouge', 0.01)]
    for s_ in (-1, 1):
        n = 1 if w < 3 else 2
        for k in range(n):
            x = w * (k + 0.5) / n
            yy = y + s_ * h * 0.39
            out += [lathe((x, yy, z - 0.01), FRONT, [(0.46, 0), (0.46, 0.02), (0, 0.021)], 'trou', 20), lathe((x, yy, z), FRONT, [(0.38, 0.0), (0.38, 0.06), (0, 0.07)], 'inox', 20), box(x - 0.34, yy - 0.055, z - 0.10, x + 0.34, yy + 0.055, z - 0.06, 'trou', 0), box(x - 0.055, yy - 0.34, z - 0.10, x + 0.055, yy + 0.34, z - 0.06, 'trou', 0)]
    return out


vue('panel', fond_tableau(), 0, 0, 22.8, 23.6, 36)
# « ouvert » décrit ici la manette abaissée : en France, vers le haut = enclenché.
vue('breaker_on', gros_disjoncteur(2.7, 6.0, False, 'gaine_bleue', False), 0, 0, 2.7, 6.0, 64)
vue('breaker_off', gros_disjoncteur(2.7, 6.0, True, 'gaine_bleue', False), 0, 0, 2.7, 6.0, 64)
vue('main_on', gros_disjoncteur(5.0, 5.8, False, 'rouge', False), 0, 0, 5.0, 5.8, 64)
vue('main_off', gros_disjoncteur(5.0, 5.8, True, 'rouge', False), 0, 0, 5.0, 5.8, 64)
vue('meter', [box(0.05, 0.05, 13.4, 9.95, 5.35, 15.2, 'plastique', 0.2), box(0.5, 1.7, 13.2, 9.5, 4.8, 13.6, 'plastique_gris', 0.12), box(0.75, 1.95, 13.15, 9.25, 4.55, 13.3, 'cadran_vert', 0.04)] + [lathe((x, 0.95, 13.4), FRONT, [(0.36, 0), (0.36, 0.14), (0.28, 0.2), (0, 0.2)], 'plastique_gris', 20) for x in (7.6, 8.8)], 0, 0, 10.0, 5.4, 64)

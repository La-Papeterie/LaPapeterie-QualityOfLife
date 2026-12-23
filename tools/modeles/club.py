# Lumières, son et effets de club. Tout ce qui se pose aussi au plafond (retourné) est cuit en lumière neutre.
P4 = [(0, 1, 0), (0, -1, 0)]


def deplace(parts, dx=0, dy=0, dz=0, rx=0, ry=0, k=1.0):
    """Copie d'une pièce modélisée autour de l'origine, posée dans le bloc."""
    o = []
    for p in parts:
        q = Part([(x * k, y * k, z * k) for x, y, z in p.v], p.f, p.mat, p.smooth)
        q = spin_x(q, rx, 0, 0) if rx else q
        q = spin_y(q, ry, 0, 0) if ry else q
        q = move(q, dx, dy, dz)
        for a in ('uv', 'brut'):
            if hasattr(p, a):
                setattr(q, a, getattr(p, a))
        q.group = ''
        o.append(q)
    return o


# ------------------------------------------------------------------ lyre
socle = [slab(2.5, 2.5, 13.5, 13.5, .5, 3.7, 'coque', 1.6, .45), slab(2.9, 2.9, 13.1, 13.1, 0, .6, 'caoutchouc', 1.2, .1), slab(3.6, 3.6, 12.4, 12.4, 3.6, 4, 'coque_m', 2.4, .12)]
socle += [box(3.8, .95, 2.3, 10.2, 3.25, 2.7, 'coque_m', .1)] + devant('afficheur', 4.1, 1.15, 9.9, 3.05, 2.28) + [cyl((11.2 + (i % 2) * .9, 1.5 + (i // 2) * .95, 2.52), .3, .2, 'peint_g', FRONT, 12, .05) for i in range(4)]
for s in (0, 1):
    x = 2.45 if s == 0 else 13.55
    socle += [tube([(x, 1.4, 5.4), (x - .5 + s, 1.9, 5.8), (x - .5 + s, 1.9, 10.2), (x, 1.4, 10.6)], .28, 'graphite', 8)] + ailettes(5, 1, 13.45, 11, 3, 13.62, 6, 'coque_m', 'y', .16) * s
lyre_m = [cyl((0, -.05, 0), 2.6, .8, 'graphite', seg=28)]
for s in (-1, 1):
    pr = [(-1.35, .5), (1.35, .5), (1.35, 3.4), (.9, 6.2), (-.9, 6.2), (-1.35, 3.4)]
    a, b = s * 3.72, s * 4.95
    V = [(a, y, z) for z, y in pr] + [(b - s * .15 * (y > 4), y, z) for z, y in pr]
    F = [(0, 1, 2, 3, 4, 5), (11, 10, 9, 8, 7, 6)] + [(i, 6 + i, 6 + (i + 1) % 6, (i + 1) % 6) for i in range(6)]
    lyre_m += [Part(V, F, 'coque', 30), cyl((b - s * .1, 5.28, 0), .62, .18, 'inox', EST if s > 0 else OUEST, 16, .05), box(min(a, b), 2.2, -.9, max(a, b) - .02 + .04, 2.5, .9, 'graphite', .04)]
lyre_m += [box(-4.9, .55, -1.35, 4.9, 1.45, 1.35, 'coque', .25)]
tete_m = [loft(0, 0, [(2.3, 1.9, 3, -2.9), (2.95, 2.5, 3.2, -2.3), (3.15, 2.7, 3.2, 0), (3.0, 2.6, 2.8, 1.6), (2.62, 2.5, 2.2, 2.7)], 'coque', 28), lathe((0, 2.6, 0), UP, [(2.62, 0), (2.62, .55), (2.45, .62), (2.3, .5), (2.25, .2)], 'graphite', 28), lathe((0, 2.75, 0), UP, [(2.26, 0), (1.5, .3), (0, .4)], 'lentille', 24)]
tete_m += [cyl((s * 3.05, 0, 0), .75, .75, 'graphite', EST if s > 0 else OUEST, 14) for s in (-1, 1)] + [box(-2.1, -1.9 + i * .5, 2.35, 2.1, -1.65 + i * .5, 2.75, 'coque_m', 0) for i in range(6)] + [box(-2.1, -1.9 + i * .5, -2.75, 2.1, -1.65 + i * .5, -2.35, 'coque_m', 0) for i in range(6)]
asset('moving_head', socle + G('m_lyre', *lyre_m) + G('m_tete', *tete_m), 256, ('sol',), False, neutre=True)
asset('item_moving_head', socle + deplace(lyre_m, 8, 4, 8) + deplace(tete_m, 8, 9.28, 8, rx=-40), 256, ('sol',), neutre((8, 6.5, 8), 23), neutre=True)

# ------------------------------------------------------------------ projecteurs
asset('stage_light', [slab(3, 3, 13, 13, 0, .6, 'coque', 1.4, .12), box(3.2, .5, 7.2, 3.9, 8.6, 8.8, 'graphite', .15), box(12.1, .5, 7.2, 12.8, 8.6, 8.8, 'graphite', .15), box(3.2, .5, 7.2, 12.8, 1.2, 8.8, 'graphite', .15)] + [molette(3.2 if s < 0 else 12.8, 7.8, 8, .95, OUEST if s < 0 else EST) for s in (-1, 1)]
      + [tour((8, 2.2, 8), [(0, 0), (1.9, 0), (2.3, .3), (3.9, 2.4), (4, 3), (4, 9), (3.85, 9.35), (3.6, 9.4), (3.45, 9.1)], 'coque', seg=22), tour((8, 11.2, 8), [(3.5, 0), (3.3, .55), (0, .78)], 'lentille', seg=20)] + [lathe((8, 4.8 + i * .8, 8), UP, [(4.0, 0), (4.25, .1), (4.25, .3), (4.0, .4)], 'coque_m', 22) for i in range(4)]
      + [box(3.75, 9.6, 6.6, 4.2, 11.4, 9.4, 'coque', .08), box(11.8, 9.6, 6.6, 12.25, 11.4, 9.4, 'coque', .08)] + [lathe((6.4 + 1.6 * i, 11.6, 6.4 + 1.6 * j), UP, [(.62, 0), (.45, .28), (0, .34)], 'verre_c', 10) for i in range(3) for j in range(3)], 256, ('sol',), neutre((8, 6, 8), 21), neutre=True)
asset('spot_led', [lathe((8, 16, 8), DOWN, [(0, 0), (2.9, 0), (3, .1), (3, .5), (2.75, .8), (2.3, .72), (2.1, .3)], 'blanc', 32), lathe((8, 15.62, 8), DOWN, [(2.15, 0), (1.4, .18), (0, .24)], 'led_j', 24)], 128, (), neutre((8, 15, 8), 9, pitch=-25), neutre=True)
hexa = [(8 + 6.6 * math.cos(math.pi / 3 * k), 15.55, 8 + 6.6 * math.sin(math.pi / 3 * k)) for k in range(6)]
asset('panneau_led_hexagonal', [Part([(8 + r * math.cos(math.pi / 3 * k), y, 8 + r * math.sin(math.pi / 3 * k)) for r, y in ((7, 16), (7, 15.35), (6.75, 15.2), (6.4, 15.2), (6.15, 15.35), (6.15, 16)) for k in range(6)], [(j * 6 + k, j * 6 + (k + 1) % 6, j * 6 + 6 + (k + 1) % 6, j * 6 + 6 + k) for j in range(5) for k in range(6)], 'led_b', 10)], 64, (), neutre((8, 15, 8), 18, pitch=-35), neutre=True)
asset('strobe', [box(2, .4, 3, 14, 2.6, 13, 'coque', .35)] + ailettes(2.6, .8, 12.95, 13.4, 2.3, 13.15, 5, 'coque_m', 'y', .16) + [box(2.6, 2.5, 4.6, 13.4, 3.2, 11.4, 'graphite', .15), Part([(3, 3.2, 5), (13, 3.2, 5), (13, 3.2, 11), (3, 3.2, 11), (3.8, 2.7, 6.6), (12.2, 2.7, 6.6), (12.2, 2.7, 9.4), (3.8, 2.7, 9.4)], [(1, 0, 4, 5), (2, 1, 5, 6), (3, 2, 6, 7), (0, 3, 7, 4), (5, 4, 7, 6)], 'chrome', 10), tube([(3.4, 3.7, 8), (12.6, 3.7, 8)], .62, 'opale', 16)]
      + [box(x, 3, 6.9, x + .5, 4.4, 9.1, 'coque', .1) for x in (3, 12.5)] + ailettes(3.2, 4.35, 5, 12.8, 4.5, 11, 8, 'inox', 'z', .1) + [box(x, 3.1, 5, x + .16, 4.5, 11, 'inox', 0) for x in (3.2, 8, 12.65)] + pieds(3, 4, 13, 12, 0, .45, .6), 256, ('sol',), neutre((8, 2.5, 8), 20), neutre=True)


def laser(n, haut):
    if haut:
        o = [box(3, .3, 3, 13, 4, 13, 'coque', .3)] + ailettes(3.6, .9, 2.88, 12.4, 3.3, 3.1, 6, 'coque_m', 'y', .16) + ailettes(3.6, .9, 12.9, 12.4, 3.3, 13.12, 6, 'coque_m', 'y', .16)
        o += [cyl((8, 3.95, 8), 2, .7, 'graphite', seg=24), lathe((8, 4.6, 8), UP, [(1.7, 0), (1.55, .3), (.9, .45), (0, .48)], 'lentille', 22)] + [box(x, 1, 6.6, x + .6, 2.4, 9.4, 'graphite', .1) for x in (2.4, 13)] + [molette(2.45, 1.7, 8, .6), molette(13.55, 1.7, 8, .6, EST)]
        return o + [cyl((11.6 - i * .8, 4, 4.2), .2, .1, ('led_v', 'led_r')[i], UP, 8, .03) for i in range(2)]
    o = [box(3, .4, 3, 13, 6, 13, 'coque', .35), box(5.3, 1.4, 2.4, 10.7, 4.6, 3.2, 'graphite', .2), box(5.8, 1.8, 2.3, 10.2, 4.2, 2.6, 'verre_noir', .05), lathe((8, 3, 2.42), FRONT, [(1, 0), (1, .14), (.75, .2), (0, .24)], 'lentille', 22)]
    o += [q for i in range(7) for q in [box(3.4 + i * 1.4, 5.95, 4, 3.75 + i * 1.4, 6.5, 12, 'coque_m', .04)]] + ailettes(3.6, 1.2, 12.95, 12.4, 5, 13.15, 8, 'coque_m', 'y', .18)
    o += [box(2.6, 2, 7.1, 3.1, 8.4, 8.9, 'graphite', .12), box(12.9, 2, 7.1, 13.4, 8.4, 8.9, 'graphite', .12), box(2.6, 8, 7.1, 13.4, 8.6, 8.9, 'graphite', .15), molette(2.6, 3.4, 8, .85), molette(13.4, 3.4, 8, .85, EST), cyl((12.1, 5.1, 3), .2, .12, 'led_v', FRONT, 8, .03)]
    return o + pieds(4, 4, 12, 12, 0, .45, .6)


asset('laser', laser('laser', False), 256, ('sol',), neutre((8, 4, 8), 20), neutre=True)
asset('ceiling_laser', laser('ceiling_laser', True), 256, ('sol',), neutre((8, 2.5, 8), 18), neutre=True)
dome = [slab(2, 2, 14, 14, .3, 3.8, 'coque', 1.8, .4), slab(3, 3, 13, 13, 3.7, 4.2, 'graphite', 3, .15), tour((8, 4.1, 8), [(4.4, 0), (4.35, 1.4), (3.9, 2.9), (2.9, 4), (1.5, 4.7), (0, 4.9)], 'verre_noir', seg=32)]
for k, (th, n, dec) in enumerate(((22, 10, 0), (48, 8, .5), (74, 4, 0))):
    for i in range(n):
        a, t = 2 * math.pi * (i + dec) / n, math.radians(th)
        d = np.array((math.cos(t) * math.cos(a), math.sin(t), math.cos(t) * math.sin(a)))
        c = np.array((8, 4.1, 8)) + d * np.array((4.15, 4.7, 4.15))
        dome.append(lathe(c, d, [(.72, -.2), (.72, .12), (.5, .34), (0, .42)], ('led_r', 'led_v', 'led_c', 'led_j')[(i + k) % 4], 10))
asset('derby_light', dome + ailettes(4, 1, 1.9, 12, 3.2, 2.1, 5, 'coque_m', 'y', .16) + pieds(3.4, 3.4, 12.6, 12.6, 0, .4, .7), 256, ('sol',), neutre((8, 4, 8), 20), neutre=True)
uv = [box(2, 1.6, 4, 14, 9.4, 11.6, 'coque', .35), box(1.5, 1, 7, 2, 7, 9, 'graphite', .1), box(14, 1, 7, 14.5, 7, 9, 'graphite', .1), box(1.5, .4, 6, 14.5, 1, 10, 'graphite', .15), molette(1.5, 5.4, 8, .8), molette(14.5, 5.4, 8, .8, EST), box(2.4, 2, 3.85, 13.6, 9, 4.1, 'graphite', .08)]
uv += [lathe((3.5 + i * 1.8, 2.95 + j * 1.55, 3.9), FRONT, [(.68, 0), (.68, .1), (.45, .3), (0, .36)], 'led_uv', 12) for i in range(6) for j in range(4)] + ailettes(3, 2.4, 11.5, 13, 8.8, 12.1, 9, 'coque_m', 'y', .25)
asset('uv_cannon', uv + pieds(3.4, 6.6, 12.6, 9.4, 0, .45, .7), 256, ('sol',), neutre((8, 5, 8), 21), neutre=True)

# ------------------------------------------------------------------ boule à facettes, accroche : plaque et moteur dans le bloc
boule = []
for k, m in enumerate(('chrome', 'miroir', 'inox')):
    V, F, L, C = [], [], 13, 26
    for a in range(L):
        t0, t1 = -math.pi / 2 + math.pi * (a + .05) / L, -math.pi / 2 + math.pi * (a + .95) / L
        for b in range(C):
            if (a * 7 + b * 5) % 3 != k:
                continue
            p0, p1 = 2 * math.pi * (b + .05) / C, 2 * math.pi * (b + .95) / C
            i = len(V)
            V += [(4.78 * math.cos(t) * math.cos(p), 4.78 * math.sin(t), 4.78 * math.cos(t) * math.sin(p)) for t, p in ((t0, p0), (t0, p1), (t1, p1), (t1, p0))]
            F.append((i + 3, i + 2, i + 1, i))
    q = Part(V, F, m, 1)
    q.brut = True
    boule.append(q)
boule += [tour((0, 0, 0), [(0, -4.62), (2.3, -4.0), (4, -2.31), (4.62, 0), (4, 2.31), (2.3, 4), (0, 4.62)], 'coque', seg=24)]
accroche = [cyl((8, 16, 8), 2, .9, 'inox', DOWN, 24), cyl((8, 15.2, 8), 1.2, .9, 'graphite', DOWN, 18), tige((8, 14.4, 8), (8, 11.3, 8), .2, 'chrome'), cyl((8, 11.9, 8), .75, .6, 'chrome', DOWN, 14)]
asset('disco_ball', accroche + G('m_boule', *boule), 256, ('plafond',), False, neutre=True)
asset('item_disco_ball', accroche[:3] + deplace(boule, 8, 6.7, 8), 256, (), neutre((8, 9, 8), 20), neutre=True)

# ------------------------------------------------------------------ effets
fum = [box(2, 1, 2.4, 14, 7, 14, 'coque', .5), box(2.4, 1.6, 2.2, 13.6, 6.4, 2.6, 'coque_m', .15), lathe((8, 4, 2.5), FRONT, [(1.7, 0), (1.7, .5), (1.2, .9), (1.05, 1.9), (.8, 1.9), (.75, 1.2)], 'inox', 22)] + ailettes(3, 2, 2.05, 5.8, 5.8, 2.3, 7, 'coque_m', 'y', .2) + ailettes(10.2, 2, 2.05, 13, 5.8, 2.3, 7, 'coque_m', 'y', .2)
fum += [cyl((11, 6.9, 11), 2, 3, 'opale', seg=22), cyl((11, 9.8, 11), 1.5, .7, 'coque', seg=18), tube([(4, 6.8, 8), (4, 8.4, 8), (8.2, 8.4, 8), (8.2, 6.8, 8)], .4, 'caoutchouc', 10), cyl((12.6, 5.6, 2.1), .22, .12, 'led_v', FRONT, 8, .03)] + pieds(3.2, 3.4, 12.8, 12.8, 0, 1.1, .8)
asset('smoke_machine', fum, 256, ('sol',), neutre((8, 5, 8), 21))
danger = lambda y0, y1, x0, x1, z: devant('danger', x0, y0, x1, y1, z)
asset('co2_jet', [box(4.5, .3, 4.5, 11.5, 2.5, 11.5, 'coque', .25), cyl((8, 2.4, 8), 1.4, .5, 'graphite', seg=20), cyl((8, 2.8, 8), .95, 5, 'chrome', seg=18), lathe((8, 7.6, 8), UP, [(1, 0), (2, 1), (2.05, 2.3), (1.7, 2.35), (1.5, 1.1), (.4, .8)], 'inox', 24), tube([(9, 4.6, 8), (11, 4.6, 8), (11, 2.4, 9.6)], .4, 'chrome', 12), cyl((9.7, 4.6, 8), .7, .7, 'laiton', EST, 14)] + danger(.7, 2.1, 5, 11, 4.48) + pieds(5.2, 5.2, 10.8, 10.8, 0, .35, .5), 256, ('sol',), neutre((8, 5, 8), 17))
asset('flame_machine', [box(3, .8, 3, 13, 7, 13, 'coque', .35), box(2.5, 0, 2.5, 13.5, .9, 13.5, 'graphite', .2), cyl((8, 6.9, 8), 2.2, 1, 'inox', seg=24), lathe((8, 7.8, 8), UP, [(1.8, 0), (2.5, .5), (2.5, 1.2), (2.1, 1.2), (1.2, .3), (0, .3)], 'inox', 24), tube([(3, 5.4, 5), (2.4, 5.4, 5.4), (2.4, 5.4, 10.6), (3, 5.4, 11)], .3, 'graphite', 8), tube([(13, 5.4, 5), (13.6, 5.4, 5.4), (13.6, 5.4, 10.6), (13, 5.4, 11)], .3, 'graphite', 8), tige((9.6, 7, 8), (8.7, 8.5, 8), .12, 'laiton', 8)] + danger(1.3, 2.7, 3.4, 12.6, 2.98) + ailettes(4, 3.4, 2.9, 8, 6, 3.1, 5, 'coque_m', 'y', .2) + [cyl((11.4, 4.8, 3), .5, .3, 'rouge_v', FRONT, 14)], 256, ('sol',), neutre((8, 4.5, 8), 20))
asset('confetti_cannon', [cyl((8, 0, 8), 4, .7, 'graphite', seg=28), box(4.6, .6, 7.2, 5.1, 6, 8.8, 'graphite', .1), box(10.9, .6, 7.2, 11.4, 6, 8.8, 'graphite', .1), molette(4.6, 5, 8, .7), molette(11.4, 5, 8, .7, EST), cyl((8, 1.6, 8), 2.7, 9.3, 'coque', seg=28), lathe((8, 10.8, 8), UP, [(2.7, 0), (3, .1), (3, .7), (2.7, .8), (2.4, .7), (2.35, -.4), (0, -.4)], 'inox', 28)] + [lathe((8, y, 8), UP, [(2.7, 0), (2.8, .06), (2.8, .5), (2.7, .56)], m, 28) for y, m in ((3, 'jaune_s'), (4.6, 'rouge_v'), (6.2, 'led_c'), (7.8, 'jaune_s'))]
      + [cyl((8 + 1.5 * math.cos(a), 10.45, 8 + 1.5 * math.sin(a)), .42, .2, m, UP, 8, .04) for a, m in zip(np.linspace(0, 5.5, 7), ('rouge_v', 'jaune_s', 'turquoise', 'fraise', 'jaune_s', 'rouge_v', 'turquoise'))], 256, ('sol',), neutre((8, 6, 8), 19))
asset('pyro_fountain', [slab(4, 4, 12, 12, .3, 3.4, 'coque', 1.2, .3), cyl((8, 3.3, 8), 1.7, .5, 'graphite', seg=22), lathe((8, 3.7, 8), UP, [(1.3, 0), (1.3, 1.2), (1.05, 1.3), (.9, 1.1), (.9, .2), (0, .2)], 'cuivre', 20)] + danger(.9, 2.6, 4.9, 11.1, 3.98) + pieds(5, 5, 11, 11, 0, .4, .6) + [cyl((10.8, 3.35, 5.2), .2, .12, 'led_r', UP, 8, .03)], 128, ('sol',), neutre((8, 2.5, 8), 14))

# ------------------------------------------------------------------ son
asset('speaker', [box(2, .9, 2.02, 14, 16, 14, 'moquette', .3), box(2.35, 1.3, 1.9, 13.65, 15.6, 2.2, 'coque', .12)] + [q for q in hp(8, 13.12, 1.92, 1.3, .5, 'inox', bague='inox')] + [lathe((8, 6.4, 1.92), FRONT, [(4.75, 0), (4.75, .1), (4.45, .2), (4.3, .12), (4.25, -.6), (0, -.9)], 'graphite', 32)]
      + [cyl((x, 13.4, 1.95), .75, .1, 'trou', FRONT, 16, .02) for x in (4.4, 11.6)] + [vis(x, y, 1.92) for x in (2.9, 13.1) for y in (1.9, 15)] + [box(x, y, z, x + 1.3, y + 1.3, z + 1.3, 'inox', .4) for x in (1.8, 12.9) for y in (.75, 14.85) for z in (1.75, 12.95)] + [box(x, 9, 6, x + .25, 11, 10, 'graphite', .06) for x in (1.88, 13.87)] + pieds(3.4, 3.6, 12.6, 12.4, 0, 1, .8) + [cyl((8, 15.9, 8), 1.8, .5, 'graphite', seg=20), cyl((8, 16.2, 8), .9, .7, 'inox', seg=16)]
      + G('m_boomer', *hp(0, 0, 0, 3.9)[1:4]), 256, ('sol',), neutre((8, 8, 8), 24))
W = [(1, 0, 1), (1, 0, 15), (1, 11, 15), (1, 11, 10.2), (1, 3, 1)]
def coin(x, m='moquette', e=0):
    return [Part([(x0, y, z) for x0 in (x[0], x[1]) for _, y, z in W], [(4, 3, 2, 1, 0), (5, 6, 7, 8, 9)] + [(i, (i + 1) % 5, 5 + (i + 1) % 5, 5 + i) for i in range(5)], m, 20)]
grille = []
for i in range(17):
    t = (i + .5) / 17
    y, z = 3 + 8 * t, 1 + 9.2 * t
    grille.append(box(1.6, y - .12, z - .28, 14.4, y + .16, z, 'maille', 0))
asset('stage_monitor', coin((1, 15)) + [box(.5, .2, 1.4, 1.05, 2.8, 15, 'coque', .1), box(14.95, .2, 1.4, 15.5, 2.8, 15, 'coque', .1), Part([(1.5, 3.3, .95), (14.5, 3.3, .95), (14.5, 10.8, 9.6), (1.5, 10.8, 9.6)], [(0, 1, 2, 3)], 'coque_m', 10)] + grille + [box(5.5, 4.4, 14.9, 10.5, 7.4, 15.25, 'graphite', .15), tube([(1.0, 6, 9), (.5, 6.6, 9.4), (.5, 6.6, 12.6), (1, 6, 13)], .28, 'graphite', 8), tube([(15, 6, 9), (15.5, 6.6, 9.4), (15.5, 6.6, 12.6), (15, 6, 13)], .28, 'graphite', 8)], 256, ('sol',), neutre((8, 5.5, 8), 23))
module = [box(-7, -4.75, .2, 7, -.12, 11.5, 'moquette', .22), box(-6.8, -4.6, .02, 6.8, -.3, .4, 'coque', .1)] + [box(-6.6 + i * .52, -4.45, -.1, -6.38 + i * .52, -.45, .06, 'maille', 0) for i in range(26)] + [box(-6.7, y, -.14, 6.7, y + .16, .02, 'maille', 0) for y in (-3.5, -2.5, -1.5)]
module += [box(s * 7.35 - .25, -5.2, 7.6, s * 7.35 + .25, .5, 10.6, 'inox', .1) for s in (-1, 1)] + [cyl((s * 7.55, y, 9.1), .42, .25, 'graphite', EST if s > 0 else OUEST, 10, .05) for s in (-1, 1) for y in (-4.6, -.1)] + [box(-2.4, -3.2, 11.4, 2.4, -1.6, 11.7, 'graphite', .1)]
cadre = [box(1, 14.2, 2, 15, 15.6, 3, 'graphite', .15), box(1, 14.2, 12, 15, 15.6, 13, 'graphite', .15), box(1, 14.2, 2.6, 2, 15.6, 12.4, 'graphite', .15), box(14, 14.2, 2.6, 15, 15.6, 12.4, 'graphite', .15), box(7.2, 14.4, 2.6, 8.8, 15.4, 12.4, 'graphite', .12), cyl((8, 15.2, 7.5), .9, .8, 'inox', seg=16)]
asset('line_array', cadre + G('m_module', *module), 256, (), False, neutre=True)
arr, y, z, pr = [], 14, 3, 0
ar = []
for tilt in (2, 6, 13, 24):
    k = .72
    ar += deplace(module, 8, y, z, rx=tilt, k=k)
    r_ = math.radians(tilt)
    y -= 4.8 * k * math.cos(r_)
    z -= -4.8 * k * math.sin(r_)
asset('item_line_array', cadre + ar, 256, (), neutre((8, 8, 9), 25), neutre=True)

# table de DJ : plateau vivant (DjBooth) à y = 14, VU-mètres devant z = 1
dj = [box(0, 0, 1.0, 16, 12, 15, 'coque', .12), box(0, 12, .1, 16, 13.92, 15.9, 'graphite', .25), box(.7, 1, .96, 15.3, 5.6, 1.1, 'coque_m', .04)] + G('i_@dj_panel', decal((.06, 13.96, 15.94), (15.94, 13.96, 15.94), (15.94, 13.96, .06), (.06, 13.96, .06), os.path.abspath(A) + '/textures/block/dj_panel.png'))
dj += [box(x, 0, .8, x + .7, 12, 1.4, 'inox', .1) for x in (0, 15.3)] + [box(0, .02, .7, 16, .5, 1.2, 'inox', .08), box(.8, 11.55, .9, 15.2, 11.75, 1.02, 'led_c', 0)] + [box(1.2 + i * 2.3, 1.5, .93, 3 + i * 2.3, 5.1, 1, 'maille', 0) for i in range(6)] + devant('logo_dj', 4.4, 13 - .62, 11.6, 13.6, .08) + [box(1, 1.5, 14.9, 15, 11, 15.1, 'coque_m', .05)]
asset('dj_booth', dj, 512, ('sol',), neutre((8, 8, 8), 26), suite=[(-1, 0, 0), (1, 0, 0)])


def pied_micro():
    return [cyl((8, 0, 8), 4, .8, 'coque_m', seg=32, b=.25), tour((8, .7, 8), [(1.4, 0), (1.1, .5), (.8, .7), (.8, 1.2)], 'coque', seg=18), tige((8, 1, 8), (8, 10.6, 8), .55, 'chrome', 14), cyl((8, 10, 8), .85, 1.3, 'coque', seg=14), tige((8, 11, 8), (8, 16, 8), .4, 'chrome', 12)]


pince = [cyl((8, 15.4, 8), .7, 1, 'coque', seg=14), tube([(8, 15.9, 8), (8, 16.1, 6.6), (8, 15.8, 5.6)], .3, 'coque', 10)]
asset('mic_stand', pied_micro() + pince + [lathe((8, 15.8, 5.9), (0, .35, -1), [(.95, 0), (1.0, .2), (1.0, 2.1), (.8, 2.2), (.75, 1.6), (0, 1.6)], 'caoutchouc', 18)], 256, ('sol',), neutre((8, 8.5, 8), 25))


def micro(k=1.0):
    """Micro à main, tête en haut, posé sur l'origine."""
    return [tour((0, 0, 0), [(0, 0), (.75, 0), (.85, .15), (.95, 2), (1.25, 7), (1.45, 9.2), (1.5, 9.5)], 'coque_m', seg=22), tour((0, 9.4, 0), [(1.5, 0), (1.72, .15), (1.75, .7), (1.6, .8)], 'inox', seg=24), tour((0, 10, 0), [(1.6, 0), (2, .9), (2.05, 1.9), (1.85, 3), (1.3, 3.9), (.6, 4.3), (0, 4.35)], 'grille_m', seg=26), tour((0, 11.7, 0), [(2.05, 0), (2.14, .1), (2.14, .4), (2.05, .5)], 'inox', seg=26), box(-.35, 5.6, -1.42, .35, 7.4, -1.1, 'coque', .1), box(-.2, 6.3, -1.52, .2, 6.9, -1.3, 'peint_g', .06), cyl((0, 5.1, -1.02), .12, .12, 'led_v', FRONT, 8, .02)]


asset('mic_stand_mic', pied_micro() + pince + deplace(micro(), 8, 12.6, 8.6, rx=28, k=.92), 256, ('sol',), neutre((8, 13, 8), 32))
asset('item_microphone', deplace(micro(), 8, 0, 8), 256, (), neutre((8, 7, 8), 18), neutre=True)

# ------------------------------------------------------------------ structures
def barre(a, b, r, m='alu', seg=8):
    return tube([a, b], r, m, seg, caps=(False, False))


tr = [barre((x, 0, z), (x, 16, z), 1, seg=12) for x in (3, 13) for z in (3, 13)]
for a, b in (((3, 3), (13, 3)), ((13, 3), (13, 13)), ((13, 13), (3, 13)), ((3, 13), (3, 3))):
    tr += [barre((a[0], .6, a[1]), (b[0], .6, b[1]), .42), barre((a[0], 15.4, a[1]), (b[0], 15.4, b[1]), .42), barre((a[0], .8, a[1]), (b[0], 15.2, b[1]), .42)]
asset('truss', tr, 256, (), neutre((8, 8, 8), 25), suite=P4, neutre=True)
nd = [box(1.6, 1.6, 1.6, 14.4, 14.4, 14.4, 'alu', 1.2)][:0]
for x in (3, 13):
    for z in (3, 13):
        nd += [barre((x, 0, z), (x, 16, z), 1, seg=12), barre((0, x, z), (16, x, z), 1, seg=12), barre((x, z, 0), (x, z, 16), 1, seg=12)]
nd += [lathe((x, y, z), UP, [(0, -1.5), (1.1, -1.1), (1.5, 0), (1.1, 1.1), (0, 1.5)], 'inox', 12) for x in (3, 13) for y in (3, 13) for z in (3, 13)]
asset('truss_junction', nd, 256, (), neutre((8, 8, 8), 26), neutre=True)
asset('neon_tube', [tube([(0, 1.5, 8), (16, 1.5, 8)], .62, 'opale', 14, caps=(False, False)), box(0, 0, 7.3, 16, .5, 8.7, 'coque', 0)] + [box(x, .3, 7.1, x + .5, 2.25, 8.9, 'inox', .1) for x in (2, 13.5)], 128, (), neutre((8, 1.5, 8), 20), suite=[(-1, 0, 0), (1, 0, 0)], neutre=True)
asset('neon_sign', [box(1, 4, 15, 15, 12, 16, 'coque', .2), box(1.3, 4.3, 14.94, 14.7, 11.7, 15.1, 'verre_noir', .05)] + [cyl((x, y, 15), .5, .5, 'chrome', FRONT, 16) for x in (2, 14) for y in (5, 11)], 128, ('mur',), neutre((8, 8, 14), 20))
asset('neon_logo', [cyl((8, 8, 16), 3, .5, 'coque', FRONT, 28), cyl((8, 8, 15.6), 1.4, .3, 'chrome', FRONT, 22)] + [vis(8 + 2.2 * a, 8 + 2.2 * b, 15.5) for a, b in ((1, 0), (-1, 0), (0, 1), (0, -1))], 128, ('mur',), neutre((8, 8, 15), 9))
asset('mirror_panel', [box(0, 0, 14.3, 16, 16, 16, 'coque', 0), box(0, 0, 14, 16, 16, 14.32, 'miroir', 0)], 128, (), neutre((8, 8, 14), 23), suite=[(-1, 0, 0), (1, 0, 0), (0, 1, 0), (0, -1, 0)], neutre=True)
gaine = [tour((8, 0, 8), [(6.6, 0), (6.6, 16)], 'alu_g', seg=32)] + [lathe((8, 1 + i * 2, 8), UP, [(6.6, 0), (6.95, .25), (6.95, .55), (6.6, .8)], 'alu_g', 32) for i in range(8)]
dedans = tour((8, 0, 8), [(6.4, 16), (6.4, 0)], 'graphite', seg=24)
dedans.brut = True  # vu de l'intérieur
asset('vent_duct', gaine + [dedans], 256, (), neutre((8, 8, 8), 25), suite=P4, neutre=True)

# ------------------------------------------------------------------ barre de pole dance
fut = lambda: tour((8, 0, 8), [(.9, 0), (.9, 16)], 'chrome', seg=20)
asset('pole_shaft', [fut()], 64, (), neutre((8, 8, 8), 23), suite=P4, neutre=True)
asset('pole', [fut(), cyl((8, 0, 8), 2.5, .5, 'chrome', seg=28)], 64, ('sol',), neutre((8, 8, 8), 23), neutre=True)
podium = [cyl((8, 0, 8), 7.5, 1, 'coque', seg=48, b=.15), lathe((8, .35, 8), UP, [(7.5, 0), (7.58, .04), (7.58, .28), (7.5, .32)], 'led_uv', 48), lathe((8, 1, 8), UP, [(7.1, 0), (7.1, .06), (0, .06)], 'verre_noir', 48)]
bride = [lathe((8, 1, 8), UP, [(2.5, 0), (2.5, .35), (2, .6), (1.7, 1.4), (1.2, 1.5), (.9, 1.5)], 'chrome', 32)] + [vis(8 + 2.2 * math.cos(a), 1.3, 8 + 2.2 * math.sin(a), UP) for a in np.linspace(0, 5.24, 6)]
asset('pole_base', podium + bride, 256, ('sol',), neutre((8, 1.5, 8), 20))
asset('pole_top', [cyl((8, 16, 8), 2.5, .5, 'chrome', DOWN, 32), lathe((8, 15.6, 8), DOWN, [(1.9, 0), (1.7, .7), (1.2, 1.1), (.9, 1.1)], 'chrome', 28)], 128, (), neutre((8, 15, 8), 9, pitch=-20), neutre=True)
asset('item_pole', podium + bride + [tour((8, 2, 8), [(.9, 0), (.9, 13)], 'chrome', seg=20), cyl((8, 16, 8), 2.5, .5, 'chrome', DOWN, 32), lathe((8, 15.6, 8), DOWN, [(1.9, 0), (1.2, 1.1), (.9, 1.1)], 'chrome', 28)], 256, ('sol',), neutre((8, 8, 8), 26))

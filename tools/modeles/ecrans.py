# Écrans et informatique. Plans à garder : la dalle des télés (TvBlock), l'écran du moniteur (z = 7), les écrans d'ordinateur.
def tele(n, x0, x1, y0, h, zf, mur, plat=False, pied=True):
    """zf : plan de la dalle. L'image vivante est posée dessus par ScreenRenderer."""
    e = 1.0 if plat else 2.0
    b = .4 if plat else 1.0
    y1 = y0 + h
    m = 'alu' if plat else 'coque'
    cx = (x0 + x1) / 2
    o = [box(x0 + .05, y0 + .05, zf + .02, x1 - .05, y1 - .05, zf + (.5 if plat else .9), 'dalle', .02)]
    c = .12
    o += [box(x0, y0, zf - c, x1, y0 + b, zf + e * .55, m, .08), box(x0, y1 - b * .55, zf - c, x1, y1, zf + e * .55, m, .08), box(x0, y0, zf - c, x0 + b * .55, y1, zf + e * .55, m, .08), box(x1 - b * .55, y0, zf - c, x1, y1, zf + e * .55, m, .08)]
    p = 1.0 if plat else 1.4
    o += [box(x0 + (x1 - x0) * .16, y0 + h * .10, zf + e * .5, x1 - (x1 - x0) * .16, y0 + h * .74, zf + p, 'coque_m', .3), box(x0 + .4, y0 + .4, zf + e * .3, x1 - .4, y1 - .4, zf + e * .6, 'coque_m', .1)]
    o += [box(cx - .8, y0 + .22, zf - c - .06, cx + .8, y0 + b * .62, zf, 'inox', .04), cyl((cx + 1.7, y0 + b * .45, zf - c), .12, .05, 'led_r', FRONT, 8, .02)]
    if not mur:
        o += [slab(1.2, 4.2, 14.8, 11.8, 0, .55, 'graphite', 2.4, .18), box(6.6, .5, zf + p * .4, 9.4, y0 + h * .3, zf + p + .5, 'graphite', .25), box(7, .4, zf - .2, 9, 1.4, zf + p + .4, 'graphite', .2)]
    else:
        o += [box(cx - 4, y0 + h * .3, zf + p - .2, cx + 4, y0 + h * .3 + 8, 16, 'coque_m', .1)]
    return asset(n, o, 256, ('mur',) if mur else ('sol',), neutre((cx, y0 + h / 2, 8), (x1 - x0) * 1.3))


for n, x0, x1, h, p in (('tv', -8, 24, 18, False), ('tv_flat', -11.2, 27.2, 20.8, True), ('tv_large', -15.5, 31.5, 26, False), ('tv_small', -4.25, 20.25, 14, False)):
    tele(n, x0, x1, 5, h, 7.5 if p else 7, False, p)
    tele(n + '_wall', x0, x1, 0, h, 15 if p else 14, True, p)

asset('monitor', [slab(3.6, 5.6, 12.4, 11.4, 0, .5, 'graphite', 2.2, .15), box(7.1, .4, 8.8, 8.9, 5.4, 10, 'graphite', .2), box(1, 4, 7.02, 15, 13, 8.4, 'coque', .22), box(4, 5.4, 8.2, 12, 11.4, 9.5, 'coque_m', .3), box(1.4, 4.4, 6.97, 14.6, 12.6, 7.2, 'dalle', .02), cyl((13.6, 4.22, 7.05), .1, .05, 'led_v', FRONT, 8, .02)]
      , 256, ('sol',), neutre((8, 7, 8), 21))
asset('computer', [slab(4.8, 8.6, 11.2, 12.8, 0, .45, 'alu', 1.6, .12), box(7.1, .4, 10.6, 8.9, 5, 11.4, 'alu', .15), box(1.4, 3.4, 9.52, 14.6, 12, 10.5, 'alu', .3), box(1.6, 3.6, 9.48, 14.4, 11.8, 9.7, 'dalle', .05)] + devant('bureau', 1.8, 3.8, 14.2, 11.6, 9.46)
      + [slab(2.4, 3, 12.6, 6.6, 0, .42, 'alu', .5, .1), loft(14, 5.1, [(.62, 1.05, 2.4, 0), (.7, 1.15, 2.4, .2), (.55, .95, 2.4, .6), (.2, .4, 2, .72)], 'blanc', 18)] + dessus('clavier', 2.65, 3.25, 12.35, 6.35, .44) + [tige((14, .3, 6.1), (13.4, .1, 9), .07, 'blanc', 6)], 256, ('sol',), neutre((8, 6, 8), 21))
charniere = lambda: [cyl((3.4, 1, 12.7), .34, 9.2, 'coque_m', EST, 12, .05)]
asset('pc_laptop', [slab(2, 4, 14, 13, 0, .75, 'alu', .7, .18), slab(2.05, 12.2, 13.95, 13, .8, 1, 'alu', .1, .03)] + dessus('clavier_portable', 2.8, 7.2, 13.2, 12, .765) + [slab(5.8, 4.4, 10.2, 6.9, .75, .77, 'inox', .3, 0)] + charniere()
      + [box(2, 1, 12.35, 14, 10, 12.85, 'alu', .16), box(2.12, 1.1, 12.3, 13.88, 9.9, 12.5, 'dalle', .04)] + devant('portable', 2.4, 1.6, 13.6, 9.5, 12.285) + [lathe((8, 5.6, 12.85), BACK, [(1, 0), (1, .03), (0, .03)], 'chrome', 20)], 256, ('sol',), neutre((8, 4, 9), 18))
asset('pc_laptop_closed', [slab(2, 4, 14, 13, 0, .75, 'alu', .7, .18), slab(2, 4, 14, 13, .82, 1.35, 'alu', .7, .2), slab(2.2, 4.2, 13.8, 12.8, .7, .86, 'coque_m', .6, 0), lathe((8, 1.35, 8.5), UP, [(1, 0), (1, .03), (0, .03)], 'chrome', 20)], 256, ('sol',), neutre((8, 1, 8.5), 18))

bureau_regie = [box(0, 10, 2, 16, 11, 16, 'coque', .15), box(0, 0, 3.4, .9, 10, 15.4, 'coque', .1), box(15.1, 0, 3.4, 16, 10, 15.4, 'coque', .1), box(.9, 2, 14.4, 15.1, 10, 15, 'graphite', .05), box(0, 10.3, 1.86, 16, 10.6, 2.05, 'led_c', 0), box(10.4, 1, 5, 14.8, 9.4, 14, 'graphite', .12)]
bureau_regie += [box(10.7, 1.3 + i * 2, 4.8, 14.5, 3 + i * 2, 5.1, 'coque_m', .08) for i in range(4)] + [cyl((11.3, 2.15 + i * 2, 4.8), .16, .06, ('led_v', 'led_v', 'led_j', 'led_c')[i], FRONT, 8, .02) for i in range(4)]
bureau_regie += [box(1.4, 11, 2.7, 14.6, 11.6, 7.4, 'coque_m', .15)] + dessus('pupitre_regie', 1.7, 3, 14.3, 7.1, 11.615)
for a, b, n in ((.2, 7.8, 'regie1'), (8.2, 15.8, 'regie2')):
    bureau_regie += [box(a, 13, 10.85, b, 19, 11.4, 'coque', .12)] + devant(n, a + .25, 13.25, b - .25, 18.75, 10.83)
bureau_regie += [slab(5, 10.2, 11, 13.6, 11, 11.3, 'graphite', 1, .08), tube([(8, 11.2, 12.4), (8, 15.6, 12.4)], .4, 'graphite', 12), box(3.5, 15.2, 11.3, 12.5, 15.9, 12.1, 'graphite', .1)]
asset('cinema_computer', bureau_regie, 512, ('mur', 'sol'), neutre((8, 9.5, 9), 28))


def imprimante():
    o = [box(1, .5, 4, 15, 6.2, 15, 'blanc', .5), box(.8, 6.1, 3.8, 15.2, 7.3, 15.2, 'blanc', .45), box(.95, 5.98, 3.95, 15.05, 6.14, 15.05, 'coque_m', 0), box(1.05, 2.5, 3.95, 14.95, 2.62, 4.2, 'peint_g', 0)]
    o += [box(1.9, .8, 3.7, 12.1, 2.3, 4.6, 'coque', .06)] + [slab(2, .3, 12, 4.4, .75, 1, 'blanc', .5, .08), box(1.8, .8, .4, 2.3, 1.5, 4.2, 'blanc', .1), box(11.7, .8, .4, 12.2, 1.5, 4.2, 'blanc', .1), box(2, .8, .3, 12, 1.5, .7, 'blanc', .12)]
    o += [box(3, 7.2, 12.2, 13, 7.7, 14.6, 'coque', .08), box(3.2, 7.6, 13.6, 12.8, 15.2, 14.1, 'blanc', .3), box(4.5, 15, 13.62, 11.5, 15.9, 14.08, 'blanc', .25), box(3.6, 7.8, 13.1, 12.4, 15.5, 13.56, 'papier', .02), box(2.9, 7.6, 12.6, 3.5, 9.4, 13.7, 'coque_m', .1), box(12.5, 7.6, 12.6, 13.1, 9.4, 13.7, 'coque_m', .1)]
    o += [box(3.4, 2.7, 3.45, 9.7, 5.8, 4.2, 'coque', .15)] + [box(2, 7.25, 5, 14, 7.36, 11.6, 'peint_g', .04), cyl((10.75, 4.6, 3.95), .5, .25, 'coque_m', FRONT, 16, .06), cyl((10.75, 4.6, 3.72), .16, .06, 'led_v', FRONT, 8, .02), box(12.2, 4.4, 3.88, 14.2, 4.8, 4.05, 'peint_g', .04)]
    o += ailettes(14.98, 2.6, 7.6, 15.08, 5, 11.6, 6, 'peint_g', 'z', .28) + ailettes(.92, 2.6, 7.6, 1.02, 5, 11.6, 6, 'peint_g', 'z', .28)
    return o + pieds(2.4, 5.4, 13.6, 13.6, -.05, .6, .7)


asset('imprimante', imprimante(), 256, ('sol',), neutre((8, 7.5, 8), 24))
asset('box_internet', [slab(3, 5, 13, 11, .15, 3.4, 'blanc', 1.4, .35), box(3.4, .9, 4.95, 12.6, 1.0, 5.1, 'peint_g', 0)] + devant('box', 4.6, 1.5, 11.4, 2.9, 4.985) + [cyl((3.9 + i * .0, 0, 0), .1, .1, 'led_v') for i in range(0)]
      + [cyl((4 + i * .5, .62, 5.03), .13, .06, ('led_v', 'led_v', 'led_c', 'led_j')[i], FRONT, 8, .02) for i in range(4)] + ailettes(4.4, 3.36, 6.6, 11.6, 3.46, 9.6, 6, 'peint_g', 'z', .22)
      + [q for x in (4.5, 11.5) for q in (cyl((x, 3, 10.4), .42, .9, 'peint_g', UP, 12), tube([(x, 3.6, 10.4), (x + (.25 if x > 8 else -.25), 8.9, 10.4)], .3, 'blanc', 12, radii=[.36, .24]))] + pieds(4, 6, 12, 10, 0, .2, .4), 128, ('sol',), neutre((8, 4, 8), 16))

# Caméra : le socle est dans le bloc ; le corps (m_corps) est dessiné autour de son pivot, tourné par l'opérateur.
corps_cam = G('m_corps', box(-1.7, -1.55, -3.0, 1.7, 1.55, 3.0, 'blanc', .5), box(-2.0, 1.5, -4.0, 2.0, 1.85, 2.4, 'blanc', .16), box(-1.45, -1.3, -3.12, 1.45, 1.3, -2.8, 'coque', .3), lathe((0, 0, -3.0), FRONT, [(1.05, 0), (1.05, .35), (.85, .45), (.8, .2)], 'graphite', 22), lathe((0, 0, -3.1), FRONT, [(.8, 0), (.55, .16), (0, .2)], 'lentille', 20),
              *[cyl((.0 + 1.12 * math.cos(a), 1.12 * math.sin(a) * .95, -3.1), .1, .06, 'verre_noir', FRONT, 8, .02) for a in np.linspace(0, 2 * math.pi, 9)[:-1]], cyl((1.28, .95, -3.1), .13, .07, 'led_r', FRONT, 8, .02), box(-.6, -1.9, -.7, .6, -1.4, .7, 'graphite', .1))
asset('camera', [cyl((8, 0, 8), 3, .7, 'blanc', seg=28, b=.2), tour((8, .6, 8), [(1.3, 0), (.75, .6), (.6, 5), (.85, 5.5), (0, 5.6)], 'blanc', seg=18), *[vis(8 + 2.2 * a, .7, 8 + 2.2 * b, UP) for a, b in ((1, 0), (-1, 0), (0, 1), (0, -1))]] + corps_cam, 128, ('sol',), False)
asset('camera_wall', [box(5.2, 3.6, 15.2, 10.8, 10.4, 16, 'blanc', .25), tube([(8, 7, 15.4), (8, 7, 10.4), (8, 7.2, 9.4)], .6, 'blanc', 14), cyl((8, 7, 15.3), 1.3, .7, 'blanc', FRONT, 18), *[vis(x, y, 15.2) for x in (5.9, 10.1) for y in (4.3, 9.7)]], 128, ('mur',), False)


def enceinte(on):
    o = [slab(4, 4.4, 12, 11.6, 1, 14, 'coque', 1.6, .7), *pieds(5.3, 5.8, 10.7, 10.2, 0, 1.2, .7)]
    o += [box(4.8, 1.7, 4.0, 11.2, 13.4, 4.6, 'maille', .35)] + ailettes(5, 1.9, 3.95, 11, 13.2, 4.1, 26, 'coque_m', 'y', .16)
    o += [lathe((8, 5.5, 4.05), FRONT, [(2.75, 0), (2.75, .28), (2.45, .36), (2.4, .1)], 'chrome' if not on else 'led_c', 32), lathe((8, 10.8, 4.05), FRONT, [(1.75, 0), (1.75, .25), (1.5, .33), (1.45, .1)], 'chrome' if not on else 'led_c', 28)]
    o += [lathe((8, 5.5, 4.0), FRONT, [(2.42, 0), (2.2, .3), (1.9, .1), (.9, -.0), (.85, .12), (0, .3)], 'cone', 28), lathe((8, 10.8, 4.0), FRONT, [(1.46, 0), (1.3, .22), (1.05, .05), (.5, .0), (.45, .12), (0, .22)], 'cone', 24)]
    o += [slab(4.9, 5.4, 11.1, 10.6, 14, 14.3, 'caoutchouc', 1, .1)] + [cyl((6 + i * 2, 14.25, 7.6), .55, .28, 'peint_g', UP, 14, .06) for i in range(3)] + [cyl((8, 14.25, 9.4), .16, .1, 'led_c' if on else 'peint_g', UP, 8, .02)]
    o += [tube([(5, 12.4, 11.4), (5, 13.2, 12.1), (11, 13.2, 12.1), (11, 12.4, 11.4)], .3, 'caoutchouc', 10)] + devant('logo_enceinte', 6.4, 1.9, 9.6, 2.7, 3.9)
    return o


asset('enceinte_bluetooth', enceinte(False), 256, ('sol',), neutre((8, 7, 8), 21))
asset('enceinte_bluetooth_on', enceinte(True), 256, ('sol',), False)

# Cinéma. Repères : objectif du projecteur (y = 10,5, z = -0,3), rubans lumineux des marches et corniches, dalles d'écran assemblées.
LR = [(-1, 0, 0), (1, 0, 0)]
Q4 = LR + [(0, 1, 0), (0, -1, 0)]
asset('screen', [box(0, 0, 14, 16, 16, 16, 'coque', 0)], 64, (), False, suite=Q4)
asset('video_screen', [box(0, 0, 14, 16, 16, 15, 'coque_m', 0), box(1, 1, 14.9, 15, 15, 16, 'graphite', .2)] + ailettes(3, 3, 15.9, 13, 13, 16, 9, 'coque', 'y', .4), 64, (), False, suite=Q4)
asset('imax_screen', [box(0, 1.5, 14.2, 16, 16, 16, 'coque', 0), box(0, 0, 14, 16, 1.5, 16, 'graphite', 0), box(6.5, .5, 13.9, 9.5, .9, 14.05, 'led_c', 0)], 64, (), neutre((8, 8, 14), 23), suite=LR)

pj = [slab(2, 2, 14, 15, 0, .9, 'coque', 1.2, .2), tour((8, .8, 8.5), [(3.4, 0), (2.4, .8), (2.2, 3), (3.2, 3.9)], 'graphite', seg=28), box(1.5, 4.5, 1.6, 14.5, 15, 16, 'blanc', .9), box(2.4, 5.2, 1.1, 13.6, 14.3, 2, 'coque', .5)]
pj += [lathe((8, 10.5, 1.3), FRONT, [(3.1, 0), (3.1, .5), (2.7, .8), (2.6, 1.6), (2.3, 1.75), (2.2, 1.5), (2.1, .9)], 'graphite', 36), lathe((8, 10.5, .4), FRONT, [(2.15, 0), (1.5, .4), (.7, .6), (0, .65)], 'lentille', 30)] + [lathe((8, 10.5, .95 - i * .28), FRONT, [(2.68, 0), (2.8, .04), (2.8, .14), (2.68, .18)], 'coque_m', 32) for i in range(3)]
pj += ailettes(1.42, 6.4, 5, 1.6, 13.4, 14, 13, 'coque', 'z', .34) + ailettes(14.4, 6.4, 5, 14.58, 13.4, 14, 13, 'coque', 'z', .34) + ailettes(3, 6, 15.9, 13, 13.4, 16.2, 10, 'coque', 'y', .3)
pj += [box(3.4, 14.8, 4, 12.6, 15.5, 14, 'peint_g', .25)] + [cyl((10.4 + i * .9, 15.45, 5.4), .3, .15, ('led_v', 'peint_g')[i > 0], UP, 12, .04) for i in range(2)] + [box(3.2, 5.7, 1.02, 5.4, 6.4, 1.2, 'coque_m', .05), cyl((12.6, 6.2, 1.12), .24, .1, 'led_v', FRONT, 8, .03)]
asset('cinema_projector', pj, 256, ('sol',), neutre((8, 7.8, 8), 26))


def fauteuil():
    o = [box(2, .4, 3.4, 14, 2.6, 11, 'coque', .2), box(2.05, 3, 1.1, 13.95, 7.2, 13, 'velours_r', .9), box(2.05, 5.6, 1, 13.95, 7.5, 4, 'velours_r', .8), box(2.05, 5, 12.3, 13.95, 15.4, 15, 'velours_r', 1.0), box(2.3, 13.6, 11.9, 13.7, 16.5, 15.1, 'velours_r', 1.1), box(2.1, 3.4, 14.8, 13.9, 15.6, 15.5, 'coque', .4)]
    o += [q for x in (4.0, 8, 12) for q in [tube([(x, 7.4, 12.36), (x, 13.4, 12.28)], .12, 'velours_n', 6)]]
    for s in (0, 1):
        x0, x1 = (0, 2) if s == 0 else (14, 16)
        o += [box(x0 + .1, 0, 1.6, x1 - .1, 8.9, 14.6, 'coque', .25), box(x0, 8.7, 1, x1, 10, 14.9, 'velours_r', .55), lathe(((x0 + x1) / 2, 9.7, 3), UP, [(.85, 0), (.85, .42), (.68, .42), (.62, -.5), (0, -.5)], 'coque', 20), box((1.95 if s == 0 else 13.95), 3, 3, (2.05 if s == 0 else 14.05), 5, 5, 'coque', 0), box(x0 + .3, 0, 1.4, x1 - .3, .4, 14.8, 'graphite', .1)]
    return o + [box(14.35, 6.2, 1.48, 15.65, 7.4, 1.66, 'or', .05)]


asset('cinema_seat', fauteuil(), 256, ('sol',), neutre((8, 8, 8), 26))
f4 = [slab(1.6, 2.6, 14.4, 14.4, 0, 1, 'coque', 1.6, .2)] + [q for x in (4.4, 11.6) for z in (5, 12) for q in (cyl((x, .9, z), .9, 1.2, 'coque', seg=16), cyl((x, 2, z), .55, 1.2, 'chrome', seg=16))] + [box(1, 3, 2, 15, 4.4, 14.6, 'graphite', .25)]
f4 += [box(2.6, 4.3, 1.5, 13.4, 8.3, 13, 'simili', 1.1), box(2.9, 6.9, 1.7, 13.1, 8.5, 12.8, 'simili', .7), spin_x(box(3, 1.6, .3, 13, 6.4, 1.8, 'simili', .6), 22, 4, 1), box(2.6, 6, 12.2, 13.4, 18.4, 15.4, 'simili', 1.1), box(3.1, 8.4, 11.5, 12.9, 11.4, 13, 'simili', .7), box(3.1, 11.5, 11.6, 12.9, 14.6, 13, 'simili', .7), box(3.8, 14.8, 11.2, 12.2, 18.6, 13, 'simili', .9)]
for x0, x1, s in ((.4, 2.6, -1), (13.4, 15.6, 1)):
    f4 += [box(x0, 4.3, 2.2, x1, 10.4, 14, 'coque', .35), box(x0, 10.2, 1.9, x1, 11.4, 13.7, 'simili', .5), box(x0 - .02 if s < 0 else x1 - .08, 5, 3, x0 + .1 if s < 0 else x1 + .02, 5.3, 13.4, 'led_c', 0), lathe(((x0 + x1) / 2, 11.25, 4), UP, [(.95, 0), (.95, .25), (.75, .28), (.7, -.4), (0, -.4)], 'coque', 20)]
    f4 += [cyl(((x0 + x1) / 2 - .35 + i * .7, 11.35, 7), .22, .14, ('led_c', 'peint_g')[i], UP, 10, .03) for i in range(2)]
asset('cinema_seat_4d', f4, 256, ('sol',), neutre((8, 9.2, 8), 28))
asset('cinema_board', [box(0, 4, 14.95, 16, 12, 16, 'coque', .15)] + devant('seance', .4, 4.35, 15.6, 11.65, 14.93), 128, ('mur',), neutre((8, 8, 14), 21))
bb = [box(0, 5, 6.7, 16, 16, 9.3, 'graphite', .2)] + [q for s in (devant, derriere) for q in (s('affiche1', *((.6, 5.6, 7.7, 15.4) if s is devant else (8.3, 5.6, 15.4, 15.4)), 6.66 if s is devant else 9.34) + s('affiche2', *((8.3, 5.6, 15.4, 15.4) if s is devant else (.6, 5.6, 7.7, 15.4)), 6.66 if s is devant else 9.34))]
bb += [q for x in (3, 13) for q in (box(x - .55, .3, 7.4, x + .55, 5.2, 8.6, 'graphite', .12), slab(x - 1.4, 6.6, x + 1.4, 9.4, 0, .5, 'coque', .5, .08))] + [box(0, 15.7, 6.5, 16, 16, 6.72, 'led_j', 0)]
asset('cinema_billboard', bb, 256, ('sol',), neutre((8, 8, 8), 24))
cadre = [box(2, 0, 14.6, 14, .75, 16, 'or', .12), box(2, 15.25, 14.6, 14, 16, 16, 'or', .12), box(2, 0, 14.6, 2.75, 16, 16, 'or', .12), box(13.25, 0, 14.6, 14, 16, 16, 'or', .12), box(2.4, .4, 15, 13.6, 15.6, 16, 'coque', 0)]
asset('cinema_poster', cadre + devant('affiche1', 2.7, .7, 13.3, 15.3, 14.96), 256, ('mur',), neutre((8, 8, 14), 23))
asset('cinema_curtain', [box(0, 0, 6.4, 16, 1.2, 9.6, 'coque', .15), tube([(0, .9, 8), (16, .9, 8)], .5, 'or', 14, caps=(False, False)), box(5, 1.1, 6.8, 11, 1.95, 9.2, 'or', .3), lathe((8, 1.5, 6.8), FRONT, [(.6, 0), (.6, .12), (0, .2)], 'coque', 18)], 128, ('sol',), neutre((8, 1, 8), 20))
asset('cinema_downlight', [lathe((8, 16, 8), DOWN, [(0, 0), (4.3, 0), (4.45, .12), (4.45, .45), (4.1, .75), (3.6, .85), (3.45, .6)], 'coque', 36), lathe((8, 15.35, 8), DOWN, [(3.5, 0), (3.3, .5), (0, .55)], 'diffuseur', 30)], 128, (), neutre((8, 15, 8), 12, pitch=-25))
asset('cinema_led_cornice', [Part([(x, y, z) for x in (0, 16) for y, z in ((9, 16), (9, 13.2), (9.6, 12.6), (13.4, 12.6), (14, 12.9), (14, 13.4), (10.2, 13.6), (10.2, 16))], [(i, (i + 1) % 8, 8 + (i + 1) % 8, 8 + i) for i in range(8)], 'coque', 25), box(0, 10, 12.35, 16, 10.5, 12.62, 'or', 0), box(0, 12.9, 13.45, 16, 13.5, 14.9, 'diffuseur', 0)], 128, (), neutre((8, 12, 14), 20), suite=LR)
R1 = lambda y, z: [box(0, y, z, 16, y + 1.1, z + 1, 'graphite', 0), box(0, y + .1, z - .06, 16, y + 1, z + .05, 'diffuseur', 0)]
NZ = lambda y, z, e: [Part([(x, a, b) for x in (0, 16) for a, b in ((y, z), (y + e * .6, z), (y + e, z + .3), (y + e, z + 2), (y, z + 2))], [(i, (i + 1) % 5, 5 + (i + 1) % 5, 5 + i) for i in range(5)], 'inox', 20)] + [box(0, y + e - .02, z + .6 + i * .45, 16, y + e + .05, z + .8 + i * .45, 'caoutchouc', 0) for i in range(3)]
asset('cinema_led_step', [Part([(x, a, b) for x in (0, 16) for a, b in ((0, 0), (.6, 0), (1.2, .5), (1.2, .95), (.4, 1.7), (0, 1.7))], [(i, (i + 1) % 6, 6 + (i + 1) % 6, 6 + i) for i in range(6)], 'graphite', 20), box(0, .7, .02, 16, 1.18, .6, 'diffuseur', 0)], 64, (), neutre((8, .6, 1), 18), suite=LR)
asset('cinema_led_step_slab', R1(-9.6, -1) + NZ(-8.5, -1, .5), 64, (), neutre((8, -9, 0), 18), suite=LR)
asset('cinema_led_step_stair', R1(-9.6, -1) + NZ(-8, -1, .4) + R1(-1.6, 7) + NZ(0, 7, .4), 64, (), False, suite=LR)
ap = [box(5, 2.5, 15, 11, 14.5, 16, 'or', .3), lathe((8, 4, 13), UP, [(0, .1), (1.9, .1), (1.95, 0), (2.05, 0), (2.05, 9), (1.95, 9), (1.9, 8.9), (0, 8.9)], 'coque', 30), lathe((8, 12.6, 13), UP, [(0, .3), (1.7, .3), (1.8, .5), (0, .55)], 'diffuseur', 26), lathe((8, 4.4, 13), DOWN, [(0, .3), (1.7, .3), (1.8, .5), (0, .55)], 'diffuseur', 26)]
ap += [lathe((8, y, 13), UP, [(2.05, 0), (2.25, .1), (2.25, .5), (2.05, .6)], 'or', 30) for y in (4.3, 8.2, 12.1)] + [box(7.2, 6, 14.7, 8.8, 11, 15.2, 'or', .1)]
asset('cinema_sconce', ap, 128, ('mur',), neutre((8, 8.5, 13), 17))
asset('exit_sign', [box(1, 5, 14.7, 15, 12, 16, 'blanc', .25), box(.8, 11.9, 14.4, 15.2, 12.5, 16, 'peint_g', .12)] + devant('sortie', 1.3, 5.25, 14.7, 11.8, 14.67), 128, ('mur',), neutre((8, 8.5, 14), 20))
asset('acoustic_panel', [box(0, 0, 15.2, 16, 16, 16, 'coque', 0)] + [box(x + .12, .12, 14.4, x + 7.88, 15.88, 15.4, 'velours_r', .5) for x in (0, 8)], 128, (), neutre((8, 8, 14), 23), suite=Q4)

# ------------------------------------------------------------------ son de la salle
def hauts(x, y, z, r):
    return [q for q in hp(x, y, z, r, .4, 'cone', bague='graphite') if True][:4]


asset('atmos_speaker', [slab(2.4, 3.4, 13.6, 13.6, 0, .9, 'verre_noir', 1.2, .15), box(3, .8, 4.4, 13, 16, 13, 'coque', .55), box(3.4, 1.4, 4.15, 12.6, 15.6, 4.6, 'coque_m', .2)] + hauts(8, 4.6, 4.2, 2.6) + hauts(8, 10.4, 4.2, 2.3) + hauts(8, 14, 4.15, .95) + [box(x, 1.2, 4.42, x + .18, 15.6, 4.7, 'led_c', 0) for x in (2.9, 12.92)] + [box(6.6, 7.35, 4.05, 9.4, 7.6, 4.2, 'inox', .04)], 256, ('sol',), neutre((8, 8, 8), 24))
asset('atmos_speaker_top', [slab(2, 2, 14, 14, 14.8, 16, 'coque', 1.6, .25), slab(2.6, 2.6, 13.4, 13.4, 14.2, 14.9, 'coque_m', 1.3, .15)] + hp(8, 14.2, 8, 3.5, axe=DOWN)[:4] + [box(2.8, 14.1, z, 13.2, 14.22, z + .22, 'led_c', 0) for z in (2.8, 12.98)], 256, (), neutre((8, 15, 8), 18, pitch=-35))
incl = lambda P: [spin_x(p, 22.5, 8, 14) for p in P]
asset('atmos_speaker_wall', [box(6, 5, 14.2, 10, 11, 16, 'graphite', .2), tube([(8, 8, 15), (8, 8, 13)], .7, 'graphite', 12)] + incl([box(3.5, 1.6, 9.6, 12.5, 14.4, 14.2, 'coque', .5), box(3.9, 2, 9.4, 12.1, 14, 9.8, 'coque_m', .15)] + hauts(8, 5.8, 9.45, 2.7) + hauts(8, 11.4, 9.45, 1.5) + [box(4.2, 2.1, 9.3, 11.8, 2.3, 9.5, 'led_c', 0)]), 256, ('mur',), neutre((8, 8, 12), 21))
asset('atmos_sub', [slab(1.2, 1.6, 14.8, 14.8, 0, .9, 'verre_noir', .8, .12), box(.6, .8, 1.4, 15.4, 15, 15.4, 'coque', .5), box(1.1, 1.3, 1.15, 14.9, 14.5, 1.6, 'coque_m', .2)] + hp(8, 7.9, 1.2, 5.2) + [box(1.3, .95, 1.05, 14.7, 1.2, 1.4, 'led_c', 0)], 256, ('sol',), neutre((8, 7.5, 8), 25))

# ------------------------------------------------------------------ hall : confiserie et billetterie
rs = np.random.RandomState(5)


def pop(n, x0, z0, x1, z1, y0, y1, r=.62, bosse=1.0):
    """Tas de pop-corn : grains gonflés, plus haut au milieu."""
    o = []
    for i in range(n):
        x, z = x0 + (x1 - x0) * rs.rand(), z0 + (z1 - z0) * rs.rand()
        u, v = (2 * (x - x0) / (x1 - x0) - 1), (2 * (z - z0) / (z1 - z0) - 1)
        y = y0 + (y1 - y0) * max(0, 1 - max(u * u, v * v) * bosse) * (.75 + .25 * rs.rand())
        k = r * (.75 + .5 * rs.rand())
        d = rs.rand(3) * 2 - 1
        o.append(lathe((x, y, z), d, [(0, -k), (k * .8, -k * .55), (k, 0), (k * .55, k * .25), (k * .75, k * .7), (0, k)], 'mais', 6))
    return o


vit = lambda x0, x1, y0, y1, z0, z1: pane((x1, y0, z0), (x0, y0, z0), (x0, y1, z0), (x1, y1, z0)) + pane((x0, y0, z0), (x0, y0, z1), (x0, y1, z1), (x0, y1, z0)) + pane((x1, y0, z1), (x1, y0, z0), (x1, y1, z0), (x1, y1, z1))
mp = [box(1, 0, 2, 15, .8, 14, 'coque', .1), box(1.5, .7, 2.5, 14.5, 8.1, 13.5, 'rouge_v', .2), box(1, 8, 2, 15, 9, 14, 'or', .2)] + devant('popcorn', 1.7, 1.2, 14.3, 7.6, 2.47)
mp += [box(x, 9, z, x + .8, 21, z + .8, 'or', .15) for x in (1.5, 13.7) for z in (2.5, 12.7)] + [box(2.3, 9, 3.3, 13.7, 11.2, 12.7, 'mais', 0)] + pop(110, 2.5, 3.5, 13.5, 12.5, 11.1, 13.8)
mp += [tour((8, 15.4, 8), [(0, 0), (1.8, 0), (2.5, .5), (2.7, 2.6), (2.4, 2.9), (0, 3)], 'chrome', seg=28), tige((8, 18.2, 8), (8, 21, 8), .35, 'chrome'), tige((5.3, 17, 8), (2.4, 17, 8), .22, 'chrome')]
mp += [box(.8, 20.8, 1.8, 15.2, 21.4, 14.2, 'or', .15), box(1, 21.3, 2, 15, 24, 14, 'rouge_v', .15), box(2.5, 23.9, 3.5, 13.5, 25.3, 12.5, 'rouge_v', .5), tour((8, 25.2, 8), [(1.4, 0), (1.2, .3), (.6, .5), (.5, .8), (0, .85)], 'or', seg=20)] + devant('fronton_popcorn', 1.2, 21.4, 14.8, 23.9, 1.97) + [box(x, 9, 2.6, x + .3, 21, 2.75, 'or', 0) for x in (7.85,)]
asset('popcorn_machine', mp, 512, ('sol',), neutre((8, 13, 8), 34), glass=vit(1.9, 14.1, 9, 21, 2.8, 13.1))
ds = [box(0, 0, 2.2, 16, 32, 15, 'rouge_v', .25), box(.3, .5, 1.0, 15.7, 31.6, 2.4, 'coque', .15), box(.9, 5, 1.05, 11.9, 30.9, 1.35, 'graphite', .1)][:2]
ds += [box(1, 4.8, 1.8, 11.8, 31, 12, 'coque_m', 0)][:0] + [box(.9, 4.9, 1.0, 1.4, 31, 1.4, 'inox', .08), box(11.4, 4.9, 1.0, 11.9, 31, 1.4, 'inox', .08), box(.9, 30.5, 1.0, 11.9, 31, 1.4, 'inox', .08), box(.9, 4.9, 1.0, 11.9, 5.4, 1.4, 'inox', .08)]
ds[1] = box(.3, .5, 1.9, 15.7, 31.6, 2.4, 'coque', .1)
ds[0:1] = [box(0, 0, 14, 16, 32, 15, 'rouge_v', .2), box(0, 0, 1.6, .5, 32, 14.2, 'rouge_v', .12), box(15.5, 0, 1.6, 16, 32, 14.2, 'rouge_v', .12), box(0, 31.3, 1.6, 16, 32, 14.2, 'rouge_v', .15), box(0, 0, 1.6, 16, .5, 14.2, 'coque', .1), box(.5, .5, 7, 15.5, 31.4, 7.4, 'blanc', 0), box(.5, .5, 1.4, 11.9, 4.9, 7, 'coque', .1), box(11.9, .5, 1.3, 15.5, 31.4, 7, 'coque', .12)]
del ds[8]
cols = ('rouge_v', 'jaune_s', 'turquoise', 'vert_b', 'fraise', 'bleu', 'jus_o', 'aubergine')
for r in range(5):
    y = 6.4 + r * 4.9
    ds += [box(1.2, y - .45, 2, 11.7, y, 7, 'inox', .04)]
    for c in range(4):
        x, m = 2.75 + c * 2.5, cols[(r * 3 + c * 2) % 8]
        if r in (0, 1):
            ds += [tour((x, y, 3.6), [(0, 0), (.9, 0), (1, .15), (1, 2.7), (.8, 3.0), (0, 3.0)], m, seg=16), lathe((x, y + 1, 3.6), UP, [(1.01, 0), (1.03, .02), (1.03, .9), (1.01, .92)], 'blanc', 16)]
        else:
            ds += [box(x - 1.05, y, 3, x + 1.05, y + 3.4, 4.2, m, .4), box(x - .75, y + 1.2, 2.92, x + .75, y + 2.3, 3.1, 'blanc', .06)]
ds += devant('pave_snack', 12.4, 12.5, 15.1, 18.6, 1.27) + devant('snacks', 12.2, 27, 15.3, 28.3, 1.27) + [box(12.6, 9.6, 1.1, 14.9, 11, 1.4, 'inox', .08), box(13.2, 10.15, 1.0, 14.3, 10.4, 1.2, 'trou', 0), box(1.6, 1.4, 1.2, 11.2, 4.2, 1.5, 'graphite', .1), box(2, 1.7, 1.1, 10.8, 3.6, 1.3, 'trou', .05), box(.3, 31, .9, 15.7, 31.9, 1.7, 'diffuseur', .1), box(.7, 5.4, 6.8, .85, 30.5, 7, 'led_b', 0), box(11.5, 5.4, 1.9, 11.7, 30.5, 2.1, 'led_b', 0)]
asset('snack_machine', ds, 512, ('sol', 'mur'), neutre((8, 16, 8), 40), glass=pane((11.5, 5.3, 1.3), (1.3, 5.3, 1.3), (1.3, 30.6, 1.3), (11.5, 30.6, 1.3)))
tm = [box(1.5, 0, 1.5, 14.5, 1, 14.5, 'graphite', .15), box(2, .9, 2, 14, 16, 14, 'rouge_v', .6), box(3.4, 8.6, 1.8, 12.6, 14.6, 2.2, 'coque', .2)] + devant('ecran_billets', 3.9, 9.1, 12.1, 14.1, 1.78) + [box(4, 6, 1.5, 12, 7, 2.2, 'inox', .15), box(4.8, 6.4, 1.42, 11.2, 6.65, 1.6, 'trou', 0), box(3.4, 2.6, 1.8, 8.2, 4.8, 2.2, 'coque', .12), box(3.9, 3.1, 1.7, 7.7, 4.3, 2, 'trou', .05), box(9.6, 2.6, 1.7, 12.4, 5, 2.2, 'inox', .12), box(10.85, 3, 1.62, 11.15, 4.6, 1.8, 'trou', 0), cyl((12.9, 8, 1.95), .25, .12, 'led_v', FRONT, 10, .03)]
asset('ticket_machine', tm, 256, ('sol',), neutre((8, 8, 8), 25))
for n, im, l in (('ticket_scanner', 'scan_non', 'led_r'), ('ticket_scanner_on', 'scan_oui', 'led_v')):
    asset(n, [slab(5, 5, 11, 11, 0, .8, 'graphite', 1.4, .2), tige((8, .6, 8), (8, 12.4, 8), .85, 'inox', 18), box(5, 11.9, 4.7, 11, 16, 11, 'coque', .5), box(5.4, 12.3, 4.55, 10.6, 15.6, 4.9, 'verre_noir', .1), box(5.3, 15.9, 5, 10.7, 16.06, 10.6, l, .02)] + devant(im, 5.7, 12.55, 10.3, 15.35, 4.53), 128, ('sol',), neutre((8, 8.5, 8), 23))
asset('pupitre', [box(1, 11.6, 1, 15, 12.6, 13, 'chene_h', .15), box(1, 12.4, 12, 15, 13.4, 14, 'chene_h', .15), box(1.6, 8.2, 2, 14.4, 11.6, 13, 'chene', .1), box(2, 8, 2.5, 14, 8.3, 12.5, 'graphite', .05), box(2.4, 8.6, 1.9, 13.6, 11.2, 2.1, 'trou', 0)][:4] + [q for x in (2, 14) for z in (2, 13) for q in (tube([(x, 0, z), (x, 8.4, z)], .55, 'emaille_bleu', 14), cyl((x, -.05, z), .75, .5, 'caoutchouc', seg=14))] + [tube([(x, 2.4, 2), (x, 2.4, 13)], .4, 'emaille_bleu', 12) for x in (2, 14)] + [tube([(2, 2.4, 11), (14, 2.4, 11)], .4, 'emaille_bleu', 12)]
      + [box(4, 12.55, 4, 9, 13.1, 10, 'livre_r', .1), box(4.1, 12.62, 3.95, 9.1, 13.0, 9.9, 'papier', .02), box(3.1, 13.35, 12.7, 8.3, 13.6, 13.2, 'jaune_s', .08), tour((12.2, 13.3, 13), [(0, 0), (.7, 0), (.75, .1), (.75, 1.4), (.6, 1.4), (.55, .3)], 'bleu', seg=16)] + [tige((12.2 + dx, 13.6, 13 + dz), (12.2 + dx * 2, 15.0, 13 + dz * 2), .11, m, 6) for dx, dz, m in ((.2, .1, 'rouge_v'), (-.2, .15, 'vert_b'), (.05, -.2, 'jaune_s'))], 256, ('sol',), neutre((8, 7.5, 8), 23))

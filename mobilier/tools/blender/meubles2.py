# Suite de la gamme : luminaires, enfants, et compléments de chaque pièce. Mêmes règles que meubles.py.
VS = ('sol',)
VT = {'c': (8, 15, 8), 'span': 38, 'pitch': 18}
VP = {'c': (8, 5, 8), 'span': 17}
GL = lambda *p: group(list(p), 'glow')


def tour(c, prof, mat, seg=28, ax=UP): return lathe(c, ax, prof, mat, seg)
def pot(x, y, z, r, h, mat): return tour((x, y, z), [(0, 0), (r * .8, 0), (r, h), (r * .88, h), (r * .8, h * .85), (0, h * .85)], mat)
def fil(*p, r=.3, m='noir_mat'): return tube(list(p), r, m, 10)
def abat(x, y, z, r0, r1, h, mat='opale'): return tour((x, y, z), [(r0, 0), (r1, h), (r1 - .25, h), (r0 - .25, 0)], mat, 32)
def pieds(x0, z0, x1, z1, h, m='chene', r=.55, dx=1.2):
    return [tube([(x + (dx if x < 8 else -dx), h, z + (dx if z < 8 else -dx)), (x, 0, z)], r, m, 12) for x in (x0, x1) for z in (z0, z1)]


# ------------------------------------------------------------------ luminaires
LUM = dict(lit=7.0)
asset('lampadaire_arc', [tour((12.4, 0, 12), [(0, 0), (3, 0), (3, .8), (0, 1)], 'marbre'), tube(bezier((12.4, .8, 12), (13.6, 34, 13), (10, 34, 9), (4, 25, 5), 24), .4, 'laiton', 12), tour((4, 21.4, 5), [(4, 0), (3.4, 2.4), (1, 3.6), (.7, 3.6), (3.2, 2.2), (3.8, 0)], 'laiton')] + GL(tour((4, 21.6, 5), [(0, 0), (1.4, .5), (1.6, 1.6), (0, 2.4)], 'opale')), 256, VS, VT, **LUM)
asset('lampadaire_trepied', [tube([(8 + 4.4 * math.cos(a), 0, 8 + 4.4 * math.sin(a)), (8 + .5 * math.cos(a), 20, 8 + .5 * math.sin(a))], .45, 'chene', 12) for a in (.5, 2.6, 4.7)] + [tour((8, 19.6, 8), [(0, 0), (.9, 0), (.9, 1), (0, 1.2)], 'laiton')] + GL(abat(8, 20.4, 8, 5, 3.8, 7, 'opale'), tour((8, 23, 8), [(0, -1.4), (1.2, 0), (0, 1.4)], 'opale')), 256, VS, VT, **LUM)
asset('lampadaire_droit', [tour((8, 0, 8), [(0, 0), (3, 0), (3, .5), (.6, .8), (0, .8)], 'noir_mat'), fil((8, .6, 8), (8, 24, 8))] + GL(abat(8, 22, 8, 4.4, 3.4, 6.4), tour((8, 24, 8), [(0, -1.4), (1.2, 0), (0, 1.4)], 'opale')), 256, VS, VT, **LUM)
asset('lampadaire_papier', [tour((8, 0, 8), [(0, 0), (3, 0), (3, .5), (0, .6)], 'noir_mat')] + GL(tour((8, .6, 8), [(0, 0)] + sum([[(3, k * 2.6 + .2), (3.5, k * 2.6 + 1.3), (3, k * 2.6 + 2.4)] for k in range(10)], []) + [(0, 26.2)], 'opale', 28)), 256, VS, VT, **LUM)
asset('lampe_table', [tour((8, 0, 8), [(0, 0), (2, 0), (3, 1.6), (3.1, 3.4), (1.6, 6), (.6, 6.8), (.5, 8), (0, 8)], 'emaille_vert')] + GL(abat(8, 7.6, 8, 4.4, 3, 5.4)), 256, VS, VP, **LUM)
asset('lampe_champignon', [tour((8, 0, 8), [(0, 0), (2.4, 0), (1.6, 1.4), (1.3, 6), (0, 6)], 'orange')] + GL(tour((8, 5.4, 8), [(0, .4), (4.2, 0), (4.4, .6), (3.6, 3), (1.8, 4.2), (0, 4.5)], 'opale', 32)), 256, VS, VP, **LUM)
asset('lampe_boule', [tour((8, 0, 8), [(0, 0), (2.2, 0), (2.2, .8), (1, 1.2), (0, 1.2)], 'laiton')] + GL(tour((8, 1, 8), [(0, 0), (1.8, .5), (3.1, 2), (3.4, 3.6), (3.1, 5.2), (1.8, 6.7), (0, 7.2)], 'opale', 36)), 256, VS, VP, **LUM)
asset('lampe_architecte', [tour((10, 0, 10), [(0, 0), (2.4, 0), (2.4, .7), (0, .9)], 'noir_mat'), fil((10, .6, 10), (12, 7, 11), (6.4, 12, 7), r=.28), tour((12, 7, 11), [(0, -.5), (.6, -.5), (.6, .5), (0, .5)], 'laiton', 14), lathe((6.4, 12.4, 7), (-.3, -1, -.25), [(0, -.6), (.8, -.5), (2.6, 2.4), (2.4, 2.4), (.7, 0), (0, 0)], 'noir_mat', 28)] + GL(lathe((6, 11.4, 6.7), (-.3, -1, -.25), [(0, 0), (1.2, .3), (1, 1), (0, 1.3)], 'opale', 18)), 256, VS, VP, **LUM)
HAUT = {'c': (8, 9, 8), 'span': 22, 'pitch': -14}
CAB = lambda y: [tour((8, 15.4, 8), [(0, .6), (1.4, .6), (1.4, .2), (0, 0)], 'noir_mat'), fil((8, 15.6, 8), (8, y, 8), r=.12)]
AMP = lambda y, r=1.2: tour((8, y, 8), [(0, -r), (r * .8, -r * .6), (r, 0), (r * .6, r * .8), (0, r * 1.2)], 'opale')
asset('suspension_osier', CAB(11) + [tour((8, 3, 8), [(6.6, 0), (6.9, 1.6), (6, 4.6), (3.6, 7), (1, 8.2), (.8, 8), (3.4, 6.7), (5.7, 4.4), (6.6, 1.6), (6.3, 0)], 'osier', 36)] + GL(AMP(6)), 256, ('plafond',), HAUT, **LUM)
asset('suspension_globe', CAB(10) + [tour((8, 9.6, 8), [(0, 1), (.9, .9), (1.2, 0), (0, 0)], 'laiton')] + GL(tour((8, 3, 8), [(0, 0), (2, .5), (3.4, 2), (3.7, 3.6), (3.2, 5.2), (1.4, 6.7), (0, 7)], 'opale', 36)), 256, ('plafond',), HAUT, **LUM)
asset('suspension_atelier', CAB(9) + [tour((8, 3.4, 8), [(6, 0), (5.6, 1.4), (3, 3.6), (1.2, 4.4), (1, 6), (0, 6), (.8, 5), (2.8, 3.4), (5.4, 1.2), (5.8, 0)], 'noir_mat', 36)] + GL(AMP(5.4)), 256, ('plafond',), HAUT, **LUM)
asset('suspension_triple', [box(1, 15.4, 7, 15, 16, 9, 'noir_mat', .1)] + sum([[fil((x, 15.6, 8), (x, y + 4, 8), r=.1), tour((x, y + 2.4, 8), [(0, 1.8), (.8, 1.6), (.8, 0), (0, 0)], 'laiton', 16)] for x, y in ((3.4, 4), (8, 1.4), (12.6, 5))], []) + GL(*[tour((x, y, 8), [(0, -1), (1.5, -.4), (2, 1), (1.5, 2.2), (0, 2.6)], 'opale', 24) for x, y in ((3.4, 4), (8, 1.4), (12.6, 5))]), 256, ('plafond',), HAUT, **LUM)
asset('suspension_papier', CAB(14) + GL(tour((8, 1.6, 8), [(0, 0), (1.4, 0), (3.8, 1.4), (5.6, 3.8), (6.2, 6.2), (5.6, 8.6), (3.8, 11), (1.4, 12.4), (0, 12.4)], 'opale', 36)), 256, ('plafond',), HAUT, **LUM)
asset('lustre', CAB(9) + [tour((8, 6, 8), [(0, 0), (1, .6), (1.3, 1.6), (.6, 3), (0, 4)], 'laiton')] + [tube(bezier((8, 7, 8), (8 + 3 * math.cos(a), 5, 8 + 3 * math.sin(a)), (8 + 6 * math.cos(a), 5, 8 + 6 * math.sin(a)), (8 + 6 * math.cos(a), 7.6, 8 + 6 * math.sin(a)), 10), .22, 'laiton', 8) for a in np.arange(0, 6.2, 1.047)] + GL(*[tour((8 + 6 * math.cos(a), 7.6, 8 + 6 * math.sin(a)), [(0, 0), (.5, 0), (.75, .8), (.3, 2), (0, 2.4)], 'opale', 12) for a in np.arange(0, 6.2, 1.047)]), 256, ('plafond',), HAUT, **LUM)
asset('plafonnier', [tour((8, 14, 8), [(0, 2), (5.6, 2), (5.8, 1), (5.5, .6), (0, .8)], 'laiton', 40)] + GL(tour((8, 13, 8), [(0, 0), (3, .2), (5, .9), (5.3, 1.8), (0, 1.8)], 'opale', 40)), 256, ('plafond',), HAUT, **LUM)
asset('applique', [tour((8, 8, 16), [(0, 0), (1.8, 0), (1.8, .8), (0, 1)], 'laiton', 24, FRONT), fil((8, 8, 15.4), (8, 8, 12.6), (8, 9, 12.6), r=.3, m='laiton')] + GL(abat(8, 8.8, 12.6, 2.6, 1.8, 4)), 256, view=VP, **LUM)
asset('guirlande', [tube(bezier((0, 14, 8), (5, 8.4, 8), (11, 8.4, 8), (16, 14, 8), 18), .14, 'noir', 6)] + GL(*[tour((x, y - 2, 8), [(0, 0), (.7, .3), (.8, 1), (.35, 1.8), (0, 1.9)], 'opale', 14) for x, y in ((2, 12.3), (5, 10.4), (8, 9.8), (11, 10.4), (14, 12.3))]), 256, (), {'c': (8, 10, 8), 'span': 19}, **LUM)
asset('lanterne', [box(4, 0, 4, 12, .9, 12, 'noir_mat', .15), box(4.4, 9.4, 4.4, 11.6, 10.2, 11.6, 'noir_mat', .15), tour((8, 10, 8), [(4.4, 0), (1, 2.4), (0, 2.4)], 'noir_mat', 4), tube(arc((8, 12.6, 8), 1.4, 0, 180, ((1, 0, 0), (0, 1, 0)), 10), .2, 'noir_mat', 8)] + [box(x, .8, z, x + .5, 9.6, z + .5, 'noir_mat', .04) for x in (4.4, 11.1) for z in (4.4, 11.1)] + GL(tour((8, .9, 8), [(0, 0), (1.6, 0), (1.6, 4.4), (1.2, 4.7), (0, 4.5)], 'ivoire'), tour((8, 5.4, 8), [(0, 0), (.4, .5), (0, 1.7)], 'opale', 10)), 256, VS, VP, **LUM)
asset('borne_jardin', [box(6.6, 0, 6.6, 9.4, 10, 9.4, 'noir_mat', .15), box(6.4, 12.6, 6.4, 9.6, 13.4, 9.6, 'noir_mat', .15)] + GL(box(6.9, 10, 6.9, 9.1, 12.6, 9.1, 'opale', .1)), 128, VS, VP, **LUM)
asset('neon', [box(.4, 6.8, 14.6, 15.6, 9.2, 16, 'blanc_mat', .15)] + GL(lathe((.9, 8, 14.2), (1, 0, 0), [(0, 0), (.7, 0), (.7, 14.2), (0, 14.2)], 'opale', 14)), 128, view=V1, **LUM)

# ------------------------------------------------------------------ salon
asset('canape_angle', T(box(0, 3.2, 2, 16, 5.4, 15.8, 'velours', .05), box(.2, 3.2, 0, 14, 5.4, 4, 'velours', .05), coussin(2.9, 5.2, .1, 15.9, 8.8, 12, b=1.1), coussin(3, 8.2, 9.8, 15.9, 16.4, 13.6, b=1.3), box(0, 5, 12.8, 16, 15, 15.9, 'velours', .1), box(.1, 5, 0, 3.2, 15, 15.9, 'velours', .1), coussin(2.4, 8.2, .1, 6.2, 16.4, 9.8, b=1.3)) + [box(0, 1.6, 0, 16, 3.4, 15.6, 'noyer_h', .1), pied(1.4, 14.4, 1.8)], 256, VS, VC)
def meri():
    return [box(0, 1.6, -14, 16, 3.4, 15.6, 'noyer_h', .1)] + [pied(x, z, 1.8) for x in (1.4, 14.6) for z in (-13, 14.4)] + T(coussin(.2, 3.2, -14.6, 15.8, 8.8, 11.6, b=1.2), coussin(.3, 8.2, 9.8, 15.7, 16.4, 13.6, b=1.3), box(0, 5, 12.8, 16, 15, 15.9, 'velours', .5))
asset('meridienne', meri(), 256, VS, VL)
def scandi(g, d):
    o = [box(0, 5, z, 16, 6, z + 1, 'chene_h', .1) for z in (1.6, 13.6)]
    for ok, x in ((g, .2), (d, 14.6)):
        if ok: o += [tube([(x + .6, 0, 1.6), (x + .6, 10.6, 2)], .55, 'chene', 12), tube([(x + .6, 0, 15), (x + .6, 14.6, 14.6)], .55, 'chene', 12), box(x - .1, 10.4, .8, x + 1.4, 11.3, 14.8, 'chene', .25)]
    a, b = (2 if g else .1), (14 if d else 15.9)
    return o + T(coussin(a, 5.6, 1, b, 8.8, 12.6, b=.9), coussin(a, 8.4, 10.8, b, 16.6, 14.2, b=1.2))
for n, k in (('fauteuil_scandi', (1, 1)), ('scandi_gauche', (0, 1)), ('scandi_droite', (1, 0)), ('scandi_milieu', (0, 0))): asset(n, scandi(*k), 256, VS, VC)
asset('fauteuil_oreilles', quatre(3, 3, 13, 13.4, 4, 'noyer', .7) + T(coussin(1.6, 3.8, 2, 14.4, 9, 13, b=1.2), coussin(1.6, 8.6, 11.4, 14.4, 23.4, 14.8, b=1.4), coussin(.6, 8, 8.6, 3, 21.6, 14, b=1), coussin(13, 8, 8.6, 15.4, 21.6, 14, b=1), coussin(.6, 4, 2.4, 3.2, 11.8, 12, b=1), coussin(12.8, 4, 2.4, 15.4, 11.8, 12, b=1)), 256, VS, {'c': (8, 11, 8), 'span': 30})
asset('fauteuil_bascule', [tube(bezier((x, 1.8, -.6), (x, -.6, 5), (x, -.6, 11), (x, 2.4, 16.6), 14), .5, 'chene', 10) for x in (2.4, 13.6)] + [fil((x, .6, z), (x, 11 if z < 6 else 8, z + .4), r=.45, m='chene') for x in (2.4, 13.6) for z in (3, 12)] + [box(x - .7, 10.8, 2, x + .7, 11.6, 13, 'chene', .25) for x in (2.4, 13.6)] + T(coussin(2.8, 6.4, 2.2, 13.2, 9, 12.6, b=.8), spin_x(coussin(2.8, 9, 11.8, 13.2, 23, 14, b=.8), 10, 9, 12)), 256, VS, {'c': (8, 11, 8), 'span': 30})
asset('table_ronde_basse', [lathe((8, 6.4, 8), UP, [(0, 0), (7.4, 0), (7.7, .4), (7.4, .9), (0, .9)], 'noyer_h', 40)] + pieds(3, 3, 13, 13, 6.5, 'noyer', .55), 256, VS, VB)
asset('table_marbre', [lathe((8, 6.6, 8), UP, [(0, 0), (7.4, 0), (7.7, .4), (7.4, .9), (0, .9)], 'marbre', 40), tour((8, 0, 8), [(0, 0), (3.6, 0), (3.6, .4), (.8, .8), (.6, 6.6), (0, 6.6)], 'laiton')], 256, VS, VB)
asset('tables_gigognes', [box(1, 7.4, 4, 13, 8.2, 15, 'chene_h', .2), box(6, 4.8, 1, 15.6, 5.6, 10, 'noyer_h', .2)] + [fil((x, 0, z), (x, 7.5, z), r=.25) for x in (1.6, 12.4) for z in (4.6, 14.4)] + [fil((x, 0, z), (x, 4.9, z), r=.25) for x in (6.6, 15) for z in (1.6, 9.4)], 256, VS, VB)
asset('table_appoint', [lathe((8, 9.4, 8), UP, [(0, 0), (4.8, 0), (5, .3), (5, 1.2), (4.7, 1.2), (4.7, .5), (0, .5)], 'emaille_vert', 36), tour((8, 0, 8), [(0, 0), (3.2, 0), (3.2, .4), (.4, .6), (.4, 9.4), (0, 9.4)], 'emaille_vert')], 256, VS, VB)
def tvlong(m):
    return [box(-15.6, 2.4, 3.4, 31.6, 3.2, 15.8, m + '_h', .1), box(-16, 9, 3, 32, 10, 16, m + '_h', .15), box(-16, 2.4, 3, -15.2, 9.2, 16, m, .1), box(31.2, 2.4, 3, 32, 9.2, 16, m, .1), box(-15.4, 3, 15, 31.4, 9.2, 15.8, m + '_h', .05), box(0, 3, 3.6, .8, 9.2, 15.4, m, .05), box(15.2, 3, 3.6, 16, 9.2, 15.4, m, .05)] + [pied(x, z, 2.6, m, .6) for x in (-13, 8, 29) for z in (4.6, 14.4)]
asset('meuble_tv_long', decale(tvlong('chene'), 0) + vantail('porte', -15.1, 3.1, -.1, 9.1, 2.6, -2, cadre=False) + tiroir('tiroir', .9, 3.1, 15.1, 9.1, 2.6) + vantail('porte2', 16.1, 3.1, 31.1, 9.1, 2.6, 18, cadre=False), 512, ('mur', 'sol'), {'c': (8, 5, 8), 'span': 54})
asset('mur_tv', [box(0, 0, 14.6, 16, 32, 16, 'noyer', .05)] + [box(x, 0, 14.2, x + .9, 32, 14.8, 'noyer', .1) for x in np.arange(.55, 15.5, 1.6)], 256, view=VT, suite=True)
asset('vitrine', caisse(0, 0, 3, 16, 32, 16, 'noir_mat') + [box(.7, y, 4, 15.3, y + .3, 15.3, 'verre_ampoule', .02) for y in (8, 16, 24)] + [pot(x, y, 10, r, h, k) for x, y, r, h, k in ((4, .7, 1.6, 4, 'terracotta'), (11, .7, 2, 2.6, 'ceramique'), (5, 8.3, 2, 3, 'emaille_bleu'), (11, 8.3, 1.4, 5, 'laiton'), (4.4, 16.3, 1.5, 4, 'ceramique'), (11, 16.3, 2, 3, 'emaille_vert'), (8, 24.3, 2.2, 4, 'marbre'))] + G('porte', box(.1, .2, 2.2, .9, 31.8, 3, 'noir_mat', .05), box(15.1, .2, 2.2, 15.9, 31.8, 3, 'noir_mat', .05), box(.1, .2, 2.2, 15.9, 1, 3, 'noir_mat', .05), box(.1, 31, 2.2, 15.9, 31.8, 3, 'noir_mat', .05), *poignee(14.6, 14.6, 18, 2.2, vert=False)), 512, ('mur', 'sol'), VT)
def cubes(h, m, items):
    o = caisse(0, 0, 3, 16, h, 16, m, .9) + [box(7.6, .5, 3.2, 8.4, h - .5, 15.6, m, .05)] + [box(.6, y - .4, 3.2, 15.4, y + .4, 15.6, m, .05) for y in np.arange(8, h - 1, 8)]
    random.seed(h)
    for y in np.arange(.9, h - 1, 8):
        for x in (1, 8.5):
            k = random.random()
            if k < .35: o += T(box(x + .2, y, 4, x + 6.3, y + 6.2, 15, 'drap', .3))
            elif k < .7:
                q = x + .2
                while q < x + 5.4:
                    w = random.uniform(.6, 1.2); o.append(box(q, y, 7, q + w, y + random.uniform(4.4, 6), 14.6, random.choice(('livre_v', 'livre_b', 'livre_r', 'papier', 'cuir')), .08)); q += w
            else: o.append(pot(x + 3.2, y, 9, 1.8, 3.6, random.choice(('terracotta', 'ceramique', 'emaille_bleu', 'laiton'))))
    return o
asset('etagere_cubes', cubes(16, 'blanc_mat', 0), 256, ('mur', 'sol'), V1)
asset('etagere_cubes_haute', cubes(32, 'chene', 0), 512, ('mur', 'sol'), VT)
asset('etagere_echelle', [tube([(x, 0, 6), (x, 31.6, 15.4)], .5, 'noir_mat', 10) for x in (1, 15)] + [box(1, y, 6 + y * .3, 15, y + .7, 16, 'chene_h', .1) for y in (4, 11.6, 19.2, 26.8)] + [pot(5, 12.3, 13, 1.6, 3, 'terracotta'), pot(10, 19.9, 14, 1.5, 3, 'ceramique'), box(9, 4.7, 9, 13, 6.4, 14, 'livre_b', .1), box(9.4, 6.4, 9.4, 12.8, 7.6, 13.6, 'livre_r', .1)] + feuilles(5, 15, 13, 7, 3, 4, 4), 256, ('mur', 'sol'), VT)
asset('etagere_tubes', [fil((x, 0, z), (x, 31.6, z), r=.35) for x in (.6, 15.4) for z in (7, 15.4)] + [box(.2, y, 6.6, 15.8, y + .8, 15.8, 'noyer_h', .1) for y in (2, 11, 20, 29)] + [box(2, 2.8, 8, 8, 7.6, 15, 'osier', .4), pot(11.6, 2.8, 11, 2, 4.4, 'emaille_bleu'), pot(4, 11.8, 11, 1.6, 4, 'ceramique')] + [box(8 + k * 1.2, 11.8, 9, 9.1 + k * 1.2, 16.6 + k % 2, 14.6, c, .08) for k, c in enumerate(('livre_v', 'papier', 'livre_r', 'cuir', 'livre_b'))], 512, ('mur', 'sol'), VT)
asset('cheminee', [box(0, 0, 6, 3, 14, 16, 'pierre', .2), box(13, 0, 6, 16, 14, 16, 'pierre', .2), box(2.8, 11.6, 6.4, 13.2, 14, 16, 'pierre', .2), box(-.4, 14, 5, 16.4, 15.8, 16, 'marbre', .25), box(2.8, 0, 14.6, 13.2, 11.8, 15.6, 'noir', .05), box(2.8, 0, 7, 13.2, .8, 15, 'noir', .05)] + [lathe((4, y, z), (1, 0, 0), [(0, 0), (.9, 0), (.9, 8), (0, 8)], 'noyer', 12) for y, z in ((1.7, 9.6), (1.7, 12), (3.2, 10.8))] + GL(*[tour((x, 3, 11 + (k % 2)), [(0, 0), (1, .8), (.7, 2.6), (0, h)], 'orange', 10) for k, (x, h) in enumerate(((5, 4), (6.6, 6), (8.2, 7), (9.8, 5.4), (11.2, 4)))]), 256, ('mur', 'sol'), V1, lit=5.0)
asset('tapis_rond', T(lathe((8, 0, 8), UP, [(0, 0), (15, 0), (15.2, .3), (15, .7), (0, .7)], 'velours', 56)), 256, VS, {'c': (8, 0, 8), 'span': 40})
def raye():
    o = T(box(0, 0, -16, 16, .55, 16, 'velours', .05))
    return o + [box(0, .3, z, 16, .62, z + 1.1, 'papier', .02) for z in np.arange(-14.6, 15, 4.2)]
asset('tapis_raye', raye(), 256, VS, VL)
def rideau(cote):
    v, f = [], []
    n = 40
    for j, y in enumerate((0, 16, 31)):
        for i in range(n + 1):
            v.append((.2 + 15.6 * i / n * (1 if j else 1), y, 13.6 + .9 * math.sin(i * 1.26) * (1 - .25 * j)))
    for j in range(2):
        for i in range(n):
            a = j * (n + 1) + i
            f.append((a, a + 1, a + n + 2, a + n + 1))
    return T(deux_faces(v, [(x, y, z + .3) for x, y, z in v], f, 'drap')) + [lathe((0, 31.2, 13.8), (1, 0, 0), [(0, 0), (.4, 0), (.4, 16), (0, 16)], 'laiton', 14)]
asset('rideau', rideau(0), 256, view=VT, suite=True)
def cadre(x0, y0, x1, y1, motif, m='chene'):
    o = [box(x0, y0, 15.2, x1, y1, 15.7, m, .12), box(x0 + .7, y0 + .7, 15.06, x1 - .7, y1 - .7, 15.4, 'papier', .02)]
    cx, cy, r = (x0 + x1) / 2, (y0 + y1) / 2, min(x1 - x0, y1 - y0) / 2 - 1.8
    if motif == 0: o += [lathe((cx, cy + r * .2, 15.07), FRONT, [(0, -.03), (r * .7, 0), (0, .03)], 'orange', 32), box(x0 + 1.6, y0 + 1.6, 15.0, x1 - 1.6, cy - r * .2, 15.1, 'emaille_bleu', .01)]
    elif motif == 1: o += [lathe((cx + a * r, cy + b * r, 15.08 - k * .01), FRONT, [(0, -.03), (r * c, 0), (0, .03)], q, 28) for k, (a, b, c, q) in enumerate(((-.3, .3, .5, 'terracotta'), (.35, -.1, .55, 'jaune'), (-.2, -.5, .4, 'livre_v')))]
    else: o += [tube([(cx, y0 + 1.8, 14.98), (cx + s * r * .5, cy + d, 14.98)], .16, 'feuille', 6) for s, d in ((-1, 1), (1, 2), (0, 3), (-.6, 3), (.6, 0))]
    return o
coffret = lambda x0, y0, x1, y1: [box(x0 + .8, y0 + .8, 15.75, x1 - .8, y1 - .8, 16, 'fonte', .02)]
asset('cadre_soleil', coffret(2, 1, 14, 15) + G('porte', *cadre(2, 1, 14, 15, 0)), 256, view=V1)
asset('cadre_formes', coffret(1, 3, 15, 13) + G('porte', *cadre(1, 3, 15, 13, 1, 'noir_mat')), 256, view=V1)
asset('cadres_trio', coffret(.4, 5.4, 6.4, 13.4) + coffret(7.2, 8.6, 15.4, 15.6) + coffret(8, 1, 13.6, 7.8) + G('porte', *cadre(.4, 5.4, 6.4, 13.4, 1)) + G('porte2', *cadre(7.2, 8.6, 15.4, 15.6, 0, 'noir_mat')) + G('tiroir', *cadre(8, 1, 13.6, 7.8, 2, 'laiton')), 256, view=V1)
asset('horloge', [lathe((8, 8, 16), FRONT, [(0, 0), (6.4, 0), (6.6, .5), (6.4, 1.2), (5.9, 1.2), (5.8, .7), (0, .7)], 'noyer', 44), lathe((8, 8, 15.29), FRONT, [(0, -.02), (5.8, 0), (0, .02)], 'cadran', 36)] + [box(7.8, 8, 15.05, 8.2, 11.4, 15.2, 'noir', .02), box(4.2, 7.85, 15, 8, 8.15, 15.15, 'noir', .02)] + [spin for a in range(12) for spin in [lathe((8 + 5 * math.sin(a * math.pi / 6), 8 + 5 * math.cos(a * math.pi / 6), 15.3), FRONT, [(0, -.08), (.25, 0), (0, .08)], 'noir', 8)]], 256, view=V1)
random.seed(4)
def bouquet(x, y, z, n, h, cs):
    o = []
    for i in range(n):
        a, r = i * 2.4, random.uniform(.6, 2.4)
        e = (x + r * math.cos(a), y + h * random.uniform(.75, 1.1), z + r * math.sin(a))
        o += [tube([(x, y, z), e], .1, 'feuille', 5), lathe(e, UP, [(0, -.3), (.9, .1), (1, .6), (.4, .5), (0, .7)], random.choice(cs), 8)]
    return o
asset('vase_fleurs', [tour((8, 0, 8), [(0, 0), (1.6, 0), (2.4, 2), (2, 4.4), (1.1, 5.4), (1.4, 6), (1.1, 6), (0, 5)], 'emaille_bleu')] + bouquet(8, 5.4, 8, 11, 6, ('rose', 'blanc_mat', 'jaune')), 256, VS, {'c': (8, 6.4, 8), 'span': 17})
asset('vase_pampa', [tour((8, 0, 8), [(0, 0), (2, 0), (2.8, 3), (1.3, 7), (1.6, 7.8), (1.3, 7.8), (0, 6)], 'terracotta')] + sum([[tube([(8, 7, 8), (8 + 2.6 * math.cos(a), 14, 8 + 2.6 * math.sin(a))], .12, 'osier', 5), lathe((8 + 2.6 * math.cos(a), 13, 8 + 2.6 * math.sin(a)), (.3 * math.cos(a), 1, .3 * math.sin(a)), [(0, 0), (.9, 1.4), (.7, 4), (0, 6.4)], 'ivoire', 10)] for a in np.arange(0, 6, 1.1)], []), 256, VS, {'c': (8, 9.6, 8), 'span': 23})
asset('bougies', [slab(3, 5, 13, 11, 0, .7, 'marbre', 1.4, .2)] + [tour((x, .7, 8), [(0, 0), (r, 0), (r, h), (r * .8, h - .2), (0, h - .3)], 'ivoire', 22) for x, r, h in ((5, 1.2, 3), (8, 1.4, 5), (11, 1.1, 2.2))] + GL(*[tour((x, h + .6, 8), [(0, 0), (.35, .5), (0, 1.5)], 'orange', 10) for x, h in ((5, 3), (8, 5), (11, 2.2))]), 128, VS, {'c': (8, 3, 8), 'span': 13}, lit=8.0)
asset('cactus', [pot(8, 0, 8, 3, 4.4, 'terracotta')] + G('vie', tour((8, 3.8, 8), [(0, 0), (1.7, .4), (1.9, 6), (1.3, 7.8), (0, 8.4)], 'feuille', 16), tube([(9.4, 7.4, 8), (12, 7.8, 8), (12.2, 11, 8)], .9, 'feuille', 12), tube([(6.6, 6, 8), (4.4, 6.4, 8), (4.2, 9, 8)], .8, 'feuille', 12)), 256, VS, {'c': (8, 6, 8), 'span': 17})
asset('grande_plante', [tour((8, 0, 8), [(0, 0), (3.8, 0), (4.8, 6.4), (5, 6.6), (4.7, 7), (4.2, 6.2), (0, 6)], 'osier'), tube(bezier((8, 6, 8), (8.4, 12, 8), (7.4, 14, 8.4), (8, 19, 8), 8), .5, 'noyer', 10)] + G('vie', *feuilles(8, 18, 8, 18, 9.4, 11, 7), *feuilles(8, 12, 8, 6, 6, 7, 8)), 512, VS, VT)
asset('plante_suspendue', [fil((8, 16, 8), (8, 11, 8), r=.1), pot(8, 7.4, 8, 3.2, 3.8, 'ceramique')] + [tube([(8, 11.4, 8), (8 + 3 * math.cos(a), 11, 8 + 3 * math.sin(a))], .08, 'noir', 5) for a in (0, 2.1, 4.2)] + G('vie', *feuilles(8, 10.4, 8, 14, 7, -7, 12)), 256, ('plafond',), {'c': (8, 8, 8), 'span': 23})

# ------------------------------------------------------------------ cuisine et repas
asset('ilot', [box(0, 14.4, 0, 16, 16, 16, 'chene_h', .15), socle()] + caisse(0, 1.6, 1.6, 16, 14.4, 14.6, 'emaille_bleu') + vantail('porte', .15, 1.8, 7.92, 14.2, .8, 6.9) + vantail('porte2', 8.08, 1.8, 15.85, 14.2, .8, 9.1), 256, VS, V1)
asset('coin_cuisine', [socle(), plan(), box(0, 1.6, 1.6, 16, 14.4, 16, 'blanc_mat', .05)] + T(box(.1, 1.8, .8, 15.9, 14.2, 1.7, 'peint', .12)), 256, view=V1)
asset('table_ronde', [lathe((8, 14.2, 8), UP, [(0, 0), (11, 0), (11.4, .5), (11, 1.2), (0, 1.2)], 'chene_h', 48), tour((8, 0, 8), [(0, 0), (4.6, 0), (4.6, .6), (1.4, 1.6), (1, 14.2), (0, 14.2)], 'blanc_mat')], 256, VS, {'c': (8, 8, 8), 'span': 33})
asset('table_longue', [box(-.0, 14, -16, 16, 15.4, 16, 'noyer', .2)] + [tube([(x, 14, z), (8 + (x - 8) * 1.25, 0, z * 1.05)], .6, 'noir_mat', 10) for x in (3, 13) for z in (-13, 13)], 512, VS, VL)
asset('tabouret_bar', [lathe((8, 12, 8), UP, [(0, 0), (4, 0), (4.3, .4), (4, .8), (0, .8)], 'chene_h', 32)] + pieds(3.4, 3.4, 12.6, 12.6, 12.2, 'noir_mat', .35, 2) + [tube(arc((8, 4.4, 8), 5.2, 0, 360, ((1, 0, 0), (0, 0, 1)), 24)[:-1] + [(13.2, 4.4, 8)], .25, 'laiton', 8)], 256, VS, V1)
asset('tabouret_velours', T(coussin(3.4, 12, 3.4, 12.6, 14.2, 12.6, b=1), coussin(3.6, 14, 11, 12.4, 18.6, 12.8, b=.8)) + [tour((8, 0, 8), [(0, 0), (4.2, 0), (4.2, .5), (.6, .9), (.6, 12), (0, 12)], 'laiton')], 256, VS, {'c': (8, 9, 8), 'span': 25})
asset('chaise_coque', T(slab(2.4, 2.4, 13.6, 13.6, 8.4, 9.6, 'peint', 3, .4), spin_x(slab(2.6, 0, 13.4, 1.2, 0, 1, 'peint', .4, .2), 0, 0, 0) if False else coussin(2.6, 9, 12.2, 13.4, 18.6, 13.4, 'peint', .5)) + pieds(3, 3, 13, 13, 8.6, 'chene', .5), 256, VS, {'c': (8, 9, 8), 'span': 26})
asset('chaise_bistrot', [tube([(x, 0, z), (x + (.6 if x < 8 else -.6), 8.4, z + (.4 if z < 8 else -.4))], .4, 'noyer', 10) for x in (3, 13) for z in (3, 13)] + [lathe((8, 8.2, 8), UP, [(0, 0), (5.4, 0), (5.7, .5), (5.4, 1), (0, .9)], 'osier', 36), tube(bezier((3.4, 8.4, 12.4), (3, 24, 14.6), (13, 24, 14.6), (12.6, 8.4, 12.4), 20), .45, 'noyer', 10), tube(bezier((5.4, 9, 12.6), (5.4, 19, 14), (10.6, 19, 14), (10.6, 9, 12.6), 16), .35, 'noyer', 10)], 256, VS, {'c': (8, 9.6, 8), 'span': 27})
asset('chaise_haute', [tube([(x, 0, z), (8 + (x - 8) * .6, 14, 8 + (z - 8) * .6)], .5, 'chene', 10) for x in (2, 14) for z in (2, 14)] + T(coussin(3.6, 13.4, 4, 12.4, 15, 12.6, 'peint', .4), coussin(3.8, 14.6, 11.6, 12.2, 22, 12.8, 'peint', .4)) + [slab(2.6, .4, 13.4, 6, 17.4, 18.2, 'blanc_mat', 1.6, .2)], 256, VS, {'c': (8, 11, 8), 'span': 29})
asset('micro_ondes', [box(1, 0, 4, 15, 8, 5, 'noir_mat', .1)][:0] + caisse(1, 0, 4, 15, 8, 14.6, 'noir_mat') + [box(11.4, .2, 3.4, 15, 7.8, 4.4, 'inox', .1), box(11.9, 5.6, 3.3, 14.5, 7, 3.5, 'verre_noir', .02), lathe((13.2, 2.6, 3.4), FRONT, [(.8, 0), (.7, .5), (0, .5)], 'chrome', 18), lathe((6.4, .7, 9), UP, [(0, 0), (3.6, 0), (3.6, .2), (0, .2)], 'verre_ampoule', 28)] + G('porte', box(1, .2, 3.2, 11.3, 7.8, 4, 'inox', .1), box(1.9, 1.2, 3.1, 9.6, 6.8, 3.3, 'verre_noir', .03), *poignee(10.5, 10.5, 4, 3.2)) + GL(box(2, 6.9, 13.6, 10, 7.2, 13.9, 'opale', .02)), 256, view={'c': (8, 4, 8), 'span': 19}, lit=4.0)
asset('lave_vaisselle', [socle(), plan()] + caisse(0, 1.6, 1.6, 16, 14.4, 16, 'inox') + [tube([(1, y, z), (15, y, z)], .12, 'chrome', 6) for y in (4, 8.4) for z in range(3, 15, 2)] + [lathe((3 + k * 2.4, 6.4, 8), (1, 0, .1), [(0, 0), (2, 0), (2.1, .2), (0, .2)], 'ceramique', 22) for k in range(5)] + G('porte_t', box(.15, 1.8, .8, 15.85, 14.2, 1.7, 'peint', .15)) + G('porte', fil((2, 12.8, .8), (2, 12.8, 0), (14, 12.8, 0), (14, 12.8, .8), r=.22, m='laiton')), 256, view=V1)
asset('gaziniere', [box(0, 0, 1.6, 16, 15.4, 16, 'noir_mat', .15)][:0] + caisse(0, 1.4, 1.6, 16, 15.4, 16, 'emaille_bleu') + [socle(), box(.3, 15.3, 1.8, 15.7, 15.7, 15.8, 'inox', .1), box(0, 15.4, 15, 16, 19, 16, 'inox', .15), box(.2, 12.4, 1, 15.8, 15, 1.8, 'inox', .1)] + [lathe((x, 13.7, 1), FRONT, [(.75, 0), (.65, .8), (0, .8)], 'laiton', 16) for x in (2.6, 5.3, 8, 10.7, 13.4)] + sum([[tour((x, 15.7, z), [(0, 0), (1.5, 0), (1.3, .5), (0, .5)], 'noir', 20), tube([(x - 2.6, 16.5, z), (x + 2.6, 16.5, z)], .2, 'fonte', 6), tube([(x, 16.5, z - 2.6), (x, 16.5, z + 2.6)], .2, 'fonte', 6)] for x in (4.2, 11.8) for z in (5, 11.4)], []) + GL(*[tour((x, 16.1, z), [(1.3, 0), (1.7, .3), (1.3, .5)], 'bleu', 20) for x in (4.2, 11.8) for z in (5, 11.4)]) + G('porte', box(.2, 1.9, .9, 15.8, 12, 1.8, 'emaille_bleu', .15), box(2.6, 3.6, .8, 13.4, 9, 1.1, 'verre_noir', .06), fil((2, 10.8, .9), (2, 10.8, -.2), (14, 10.8, -.2), (14, 10.8, .9), r=.26, m='laiton')), 512, view=V1, lit=6.0)
asset('cafetiere', [box(4.4, 0, 5, 11.6, 1.2, 12, 'noir_mat', .2), box(4.4, 1, 9.4, 11.6, 9, 12, 'noir_mat', .3), box(4.4, 7.4, 5, 11.6, 10, 12, 'inox', .3), tour((8, 1.2, 7.2), [(0, 0), (1.8, 0), (2, 2.4), (1.4, 4), (1.1, 4), (0, .4)], 'verre_ampoule'), tour((8, 1.4, 7.2), [(0, 0), (1.7, 0), (1.8, 1.6), (0, 1.6)], 'cuir')], 128, VS, {'c': (8, 5, 8), 'span': 15})
asset('grille_pain', T(box(3.6, .4, 5.4, 12.4, 6, 10.6, 'peint', .9)) + [box(4.6, 5.8, 6.4, 11.4, 6.1, 7.3, 'noir', .02), box(4.6, 5.8, 8.7, 11.4, 6.1, 9.6, 'noir', .02), box(5, 4.8, 6.5, 11, 7.2, 7.2, 'osier', .3), box(5, 4.8, 8.8, 11, 7.2, 9.5, 'osier', .3), box(3, 3.6, 7.2, 3.8, 4.4, 8.8, 'noir', .1), box(4, 0, 6, 12, .5, 10, 'noir', .1)], 128, VS, {'c': (8, 3.4, 8), 'span': 14})
asset('bouilloire', T(tour((8, .8, 8), [(0, 0), (2.8, 0), (2.9, 1), (2, 5.4), (1.7, 5.8), (0, 6)], 'peint')) + [tour((8, 0, 8), [(0, 0), (3, 0), (3, .7), (0, .8)], 'noir'), tour((8, 6.7, 8), [(0, 0), (.5, 0), (.5, .6), (0, .8)], 'laiton'), tube(bezier((10, 6, 8), (13.6, 6.4, 8), (13, 2, 8), (10.7, 2, 8), 12), .35, 'noir', 10), tube([(5.8, 4, 8), (4, 6.2, 8)], .45, 'laiton', 10)], 128, VS, {'c': (8, 3.6, 8), 'span': 13})
asset('bloc_couteaux', [box(5.6, 0, 6, 10.4, 6, 10.6, 'chene', .3)] + [box(6.2 + k * 1.3, 5.6, 7, 6.8 + k * 1.3, 9, 8, 'noir', .15) for k in range(3)] + [box(6.2 + k * 1.3, 5.6, 9, 6.8 + k * 1.3, 8.2, 9.8, 'noir', .15) for k in range(3)], 128, VS, {'c': (8, 4, 8), 'span': 13})
asset('corbeille_fruits', [tour((8, 0, 8), [(0, 0), (2, 0), (4.6, 2.6), (4.8, 3), (4.4, 3), (1.8, .6), (0, .6)], 'osier', 32)] + [lathe((x, y, z), UP, [(0, -1.3), (1.1, -.8), (1.4, 0), (1.1, .9), (0, 1.2)], q, 16) for x, y, z, q in ((6.4, 2.6, 7, 'rouge'), (9.4, 2.7, 7.4, 'orange'), (8, 2.6, 10, 'emaille_vert'), (7.8, 4, 8.2, 'jaune'))], 128, VS, {'c': (8, 2.4, 8), 'span': 13})
asset('vaisselle', [lathe((5, .1 + k * .35, 8), UP, [(0, 0), (1.6, 0), (3, .5), (2.9, .6), (0, .25)], 'ceramique', 30) for k in range(5)] + [tour((11.4, 0, 6), [(0, 0), (1, 0), (1.4, 2.4), (1.2, 2.4), (.8, .4), (0, .4)], 'emaille_bleu', 22), tour((11.4, 0, 10.4), [(0, 0), (1, 0), (1.4, 2.4), (1.2, 2.4), (.8, .4), (0, .4)], 'terracotta', 22)], 128, VS, {'c': (8, 1.4, 8), 'span': 13})
asset('poubelle', T(tour((8, 0, 8), [(0, 0), (4, 0), (4.2, .4), (4.2, 12), (0, 12)], 'peint', 36)) + [box(6.6, .2, 2.6, 9.4, .8, 4.4, 'chrome', .15)] + G('porte', tour((8, 12, 8), [(4.3, 0), (4.3, .5), (3.2, 1.6), (0, 2)], 'chrome', 36)), 128, VS, {'c': (8, 7, 8), 'span': 19})
asset('porte_bouteilles', [box(x, 0, 4, x + .9, 15, 15.6, 'noyer', .1) for x in (1, 14.1)] + [box(1.6, y, z, 14.4, y + .7, z + .9, 'noyer_h', .1) for y in (2, 6.6, 11.2) for z in (5, 13.4)] + [p for y in (3.9, 8.5, 13.1) for x in (4, 8, 12) for p in (lathe((x, y, 14.6), FRONT, [(0, 0), (1.3, 0), (1.3, 6.6), (.5, 8.6), (.5, 11), (0, 11)], random.choice(('livre_v', 'livre_v', 'cuir')), 16), lathe((x, y, 4.2), FRONT, [(.56, -1.6), (.56, .5), (0, .5)], 'rouge', 12))], 256, ('mur', 'sol'), V1)
asset('desserte', [fil((x, 1.6, z), (x, 13.6, z), r=.3) for x in (2, 14) for z in (3, 13)] + T(*[q for y in (2, 7.4, 12.6) for q in (box(1.8, y, 2.8, 14.2, y + .4, 13.2, 'peint', .08), box(1.8, y, 2.8, 14.2, y + 2, 3.2, 'peint', .08), box(1.8, y, 12.8, 14.2, y + 2, 13.2, 'peint', .08), box(1.8, y, 2.8, 2.2, y + 2, 13.2, 'peint', .08), box(13.8, y, 2.8, 14.2, y + 2, 13.2, 'peint', .08))]) + [lathe((x, .9, z - .5), BACK, [(0, 0), (.9, 0), (.9, 1), (0, 1)], 'noir', 14) for x in (2, 14) for z in (3, 13)] + [pot(5, 13, 6, 1.6, 3.4, 'terracotta'), box(8, 7.8, 5, 12, 10, 11, 'papier', .3)], 256, VS, V1)

# ------------------------------------------------------------------ salle de bain
asset('wc', [loft(8, 7.4, [(2.6, 4.4, 2.6, 0), (2.4, 4, 2.6, 1), (2.6, 4.2, 2.6, 4), (4.4, 5.6, 2.4, 6.6), (4.6, 5.9, 2.4, 7.4)], 'ceramique'), loft(8, 7.2, [(4.7, 6, 2.4, 7.4), (4.8, 6.1, 2.4, 7.8), (4.6, 5.9, 2.4, 8.3)], 'plastique'), box(3, 6, 12.8, 13, 15, 16, 'ceramique', .5), box(2.8, 14.8, 12.6, 13.2, 15.7, 16, 'ceramique', .3), lathe((8, 15.7, 14.3), UP, [(1, 0), (.9, .3), (0, .3)], 'chrome', 20)], 256, ('mur', 'sol'), V1)
asset('double_vasque', [box(-15, 2, 3.4, 31, 9.8, 16, 'noyer_h', .15), box(-16, 9.8, 2.6, 32, 11, 16, 'marbre', .2)] + sum([[tour((x, 11, 8.6), [(0, .3), (3.8, .3), (5, 2.6), (5.3, 2.8), (5, 3), (3.8, .9), (0, .7)], 'ceramique', 36)] + robinet(x, 11, 14.4, k=.75) for x in (-4, 20)], []) + tiroir('tiroir', -14.8, 2.2, 7.9, 9.6, 2.6) + tiroir('tiroir2', 8.1, 2.2, 30.8, 9.6, 2.6), 512, view={'c': (8, 8, 8), 'span': 54})
asset('colonne_bain', caisse(1, 0, 5, 15, 32, 16, 'blanc_mat') + [box(1.6, y, 5.6, 14.4, y + .5, 15.4, 'blanc_mat', .05) for y in (8, 16, 24)] + [coussin(3, y, 7, 13, y + 2.6, 14.6, q, .5) for y, q in ((16.6, 'emaille_bleu'), (.8, 'papier'), (24.6, 'drap'))] + vantail('porte', 1.1, .2, 14.9, 15.8, 4.2, 13) + vantail('porte2', 1.1, 16.2, 14.9, 31.8, 4.2, 13), 256, ('mur', 'sol'), VT)
asset('seche_serviettes', [fil((x, 1, 14.4), (x, 15.4, 14.4), r=.4, m='chrome') for x in (2.4, 13.6)] + [fil((2.4, y, 14.4), (13.6, y, 14.4), r=.3, m='chrome') for y in np.arange(2, 15, 1.7)] + [fil((x, y, 14.4), (x, y, 16), r=.25, m='chrome') for x in (2.4, 13.6) for y in (3, 13)] + T(box(4, 4, 13.4, 12, 12.6, 13.9, 'drap', .2)), 256, view=V1)
asset('miroir_rond', [lathe((8, 8, 16), FRONT, [(0, 0), (7, 0), (7.2, .4), (7, .9), (6.5, .9), (6.4, .6), (0, .6)], 'laiton', 52), lathe((8, 8, 15.36), FRONT, [(0, -.02), (6.4, 0), (0, .02)], 'miroir', 48)], 256, view=V1)
asset('tapis_bain', T(slab(1, 3, 15, 13, 0, .9, 'velours', 1.4, .3)), 128, VS, VB)
asset('savon', [slab(4, 5.6, 12, 10.4, 0, .5, 'marbre', 1, .15), tour((6.2, .5, 8), [(0, 0), (1.3, 0), (1.3, 3), (.5, 3.6), (.5, 4.4), (0, 4.4)], 'emaille_vert', 22), fil((6.2, 4.6, 8), (6.2, 5.4, 8), (4.8, 5.4, 8), r=.2, m='laiton'), tour((9.8, .5, 8), [(0, 0), (1.2, 0), (1.2, 2.8), (1, 2.8), (1, .4), (0, .4)], 'ceramique', 22), fil((9.6, 1, 8), (10.6, 5, 8.3), r=.16, m='bleu'), fil((10, 1, 8.2), (8.8, 4.8, 8.4), r=.16, m='rose')], 128, VS, {'c': (8, 2.4, 8), 'span': 12})
asset('derouleur', [fil((5, 9, 16), (5, 9, 13.6), (11, 9, 13.6), r=.3, m='laiton'), lathe((5.6, 9, 13.6), (1, 0, 0), [(.6, 0), (1.9, 0), (1.9, 5), (.6, 5)], 'papier', 28), box(5.6, 5.4, 11.7, 10.6, 9, 11.85, 'papier', .02)], 128, view={'c': (8, 8, 14), 'span': 12})
asset('tabouret_bain', [slab(3, 4, 13, 12, 7.4, 8.6, 'chene_h', 1, .2)] + pieds(3.6, 4.6, 12.4, 11.4, 7.6, 'chene', .5, .5), 128, VS, VB)

# ------------------------------------------------------------------ chambre
def lit_metal():
    o = [fil((x, 0, z), (x, h, z), r=.45, m='noir_mat') for x, z, h in ((.6, 15.2, 19), (15.4, 15.2, 19), (.6, -15.4, 10), (15.4, -15.4, 10))] + [fil((.6, h, z), (15.4, h, z), r=.4) for h, z in ((19, 15.2), (13, 15.2), (10, -15.4), (4.6, -15.4), (4.6, 15.2))] + [fil((x, 13, 15.2), (x, 19, 15.2), r=.25) for x in np.arange(3, 14, 2.4)] + [fil((x, 4.6, -15.4), (x, 4.6, 15.2), r=.4) for x in (.6, 15.4)]
    return o + [coussin(.9, 4.8, -14.8, 15.1, 8.4, 14.6, 'drap', .9), coussin(2, 8.2, 8, 14, 10.6, 14, 'drap', 1.1)] + T(coussin(.4, 5.6, -15, 15.6, 9.3, 5.6, 'velours', 1))
asset('lit_metal', lit_metal(), 512, VS, VL)
def lit_hopital():  # lit médicalisé : châssis sur roulettes, têtes pleines, barrières, potence de perfusion
    o = [box(1.2, 3.6, -14.6, 14.8, 4.6, 14.8, 'blanc_mat', .2), box(1.6, 4.6, -14.4, 14.4, 5.4, 14.6, 'plastique_gris', .15)]
    for x in (2, 14):
        for z in (-12.6, 12.8):
            o += [fil((x, 3.8, z), (x, 2.1, z), r=.4, m='inox'), lathe((x - .45, 1.2, z), (1, 0, 0), [(0, 0), (1.15, 0), (1.2, .15), (1.2, .75), (1.15, .9), (0, .9)], 'caoutchouc', 20), lathe((x - .5, 1.2, z), (1, 0, 0), [(0, 0), (.55, 0), (.55, 1), (0, 1)], 'inox', 14)]
    for z0, z1, h in ((14.6, 15.8, 16.4), (-15.8, -14.6, 12)):
        o += [box(.7, 4.4, z0, 15.3, h, z1, 'plastique', .5), box(3.4, h - 2.6, z0 - .06, 12.6, h - 1.2, z1 + .06, 'emaille_bleu', .3)]
    for x in (.5, 15.5):  # barrières
        o += [fil((x, 12, -5), (x, 12, 10), r=.34, m='inox'), fil((x, 9.9, -5), (x, 9.9, 10), r=.22, m='inox')] + [fil((x, 5, z), (x, 12, z), r=.26, m='inox') for z in (-5, 0, 5, 10)]
    o += [fil((14.4, 4.6, 13.6), (14.4, 30, 13.6), r=.28, m='inox'), fil((12.2, 29.2, 13.6), (12.2, 30, 13.6), (14.4, 30.2, 13.6), r=.2, m='inox')]
    o += [box(11.2, 24.4, 13.2, 13.2, 28.8, 14, 'opale', .35), fil((12.2, 24.6, 13.6), (12.2, 23, 13.6), r=.3, m='plastique'), tube(bezier((12.2, 23, 13.6), (12.4, 15, 14), (13.4, 14, 9), (12.4, 9.8, 6), 14), .1, 'opale', 6)]
    return o + [coussin(1, 5.2, -14.4, 15, 9, 14.4, 'drap', .8), coussin(2.6, 8.8, 8.2, 13.4, 11, 13.8, 'drap', 1)] + T(coussin(.8, 6.4, -14.6, 15.2, 9.5, 4.6, 'velours', .8), box(.9, 9.2, 3.2, 15.1, 9.9, 5.4, 'velours', .3))
asset('lit_hopital', lit_hopital(), 512, VS, {**VL, 'c': (8, 12, 0), 'span': 52})
def lit_capi():
    a, b = -7, 23
    o = T(coussin(a - .4, 0, 13.6, b + .4, 22, 16, 'velours', .9), box(a, 1.4, -15.6, b, 5.6, 14, 'velours', .6), *[lathe((x, y, 13.7), FRONT, [(0, -.3), (.4, 0), (0, .3)], 'velours', 10) for x in np.arange(a + 4, b - 2, 5.5) for y in (13, 18)])
    o += [coussin(a + .6, 5, -14.8, b - .6, 8.6, 13.6, 'drap', 1)] + [coussin(a + 1.4 + k * 14, 8.4, 7.4, a + 14 + k * 14, 11, 13.2, 'drap', 1.1) for k in (0, 1)] + [coussin(a + .1, 5.8, -15.2, b - .1, 9.6, 3.4, 'papier', 1), coussin(a, 9, -12, b, 10.1, -5, 'terracotta', .5)]
    return decale(o, 8)
asset('lit_capitonne', lit_capi(), 512, VS, {**VL, 'c': (16, 8, 0), 'span': 60})
asset('commode_haute', [box(0, 0, 3, 16, 1.4, 15.8, 'noir_mat', .05)] + caisse(0, 1.2, 2.4, 16, 27, 16, 'chene') + [box(-.0, 26.8, 1.4, 16, 28, 16, 'chene_h', .15)] + tiroir('tiroir', .2, 18.8, 15.8, 26.6, 1.6) + tiroir('tiroir2', .2, 10.2, 15.8, 18.6, 1.6) + tiroir('tiroir3', .2, 1.5, 15.8, 10, 1.6), 512, ('mur', 'sol'), VT)
asset('coiffeuse', [box(0, 11, 3, 16, 12, 16, 'noyer_h', .15), box(.4, 7.6, 3.6, 1.2, 11, 15.8, 'noyer', .05), box(14.8, 7.6, 3.6, 15.6, 11, 15.8, 'noyer', .05), box(.4, 7.4, 3.6, 15.6, 8, 15.8, 'noyer_h', .05)] + pieds(1.2, 4, 14.8, 15, 7.6, 'noyer', .5, .4) + [lathe((8, 20, 15.8), FRONT, [(0, 0), (6, 0), (6.2, .4), (5.8, .7), (0, .5)], 'laiton', 44), lathe((8, 20, 15.08), FRONT, [(0, -.02), (5.75, 0), (0, .02)], 'miroir', 40), pot(3, 12, 13, .9, 2, 'rose'), pot(12.8, 12, 12.6, 1, 1.4, 'laiton')] + tiroir('tiroir', .6, 7.7, 15.4, 10.9, 2.8, 9), 512, ('mur', 'sol'), {'c': (8, 13, 8), 'span': 34})
asset('miroir_pied', [box(2, 1, 11.4, 14, 31, 12.6, 'chene', .3), box(3, 2, 11.24, 13, 30, 11.6, 'miroir', .05), fil((4, 26, 12.4), (4, 0, 16), r=.4, m='chene'), fil((12, 26, 12.4), (12, 0, 16), r=.4, m='chene')], 256, ('mur', 'sol'), VT)
asset('portant', [fil((x, 0, 3), (x, .8, 8), (x, 0, 13), r=.4) for x in (1, 15)] + [fil((1, .6, 8), (1, 28, 8), (15, 28, 8), (15, .6, 8), r=.4)] + [q for k, c in enumerate(('livre_b', 'papier', 'terracotta', 'emaille_vert', 'cuir')) for q in (fil((3 + k * 2.4, 28, 8), (3 + k * 2.4, 26.4, 8), r=.12, m='chrome'), coussin(2.4 + k * 2.4, 11 + k % 2 * 3, 4, 3.9 + k * 2.4, 26.6, 12, c, .5))], 256, VS, VT)
asset('banc_lit', T(coussin(0, 5, 3, 16, 9, 13, b=1.1)) + [fil((x, 0, 4), (x, 5.4, 4), (x, 5.4, 12), (x, 0, 12), r=.35, m='laiton') for x in (2, 14)], 256, VS, VB)
def coulissante():
    o = [box(0, 0, 2.6, 32, 1.4, 15.8, 'noir_mat', .1), box(31.3, 1.2, 2, 32, 32, 16, 'blanc_mat', .1), box(0, 1.2, 2, .7, 32, 16, 'blanc_mat', .1), box(0, 31.3, 2, 32, 32, 16, 'blanc_mat', .1), box(0, 1.2, 15.3, 32, 32, 16, 'blanc_mat', .05), box(15.6, 1.2, 3.6, 16.4, 31.4, 15.4, 'blanc_mat', .05), box(.6, 1.2, 3.6, 31.4, 1.9, 15.4, 'blanc_mat', .05), box(.6, 23, 3.6, 31.4, 23.7, 15.4, 'blanc_mat', .05)] + [fil((a, 21.6, 9), (a + 15, 21.6, 9), r=.3, m='chrome') for a in (.7, 16.3)]
    o += [coussin(x, 8, 5, x + 1.5, 21, 13, c, .4) for x, c in ((3, 'livre_b'), (5.6, 'papier'), (8.4, 'terracotta'), (20, 'livre_v'), (22.6, 'cuir'), (25, 'rose'))]
    return o + G('porte_t', box(.2, 1.6, 2.2, 16.2, 31.4, 2.9, 'peint', .1)) + G('porte', box(15.2, 1.6, 2.05, 16, 31.4, 2.3, 'laiton', .05)) + G('porte2', box(15.8, 1.6, 1.2, 31.8, 31.4, 1.9, 'alu', .1), box(16.4, 2.2, 1.1, 31.2, 30.8, 1.3, 'miroir', .03))
asset('armoire_coulissante', coulissante(), 512, ('mur', 'sol'), {'c': (16, 16, 8), 'span': 50, 'pitch': 16})
asset('coffre', caisse(.4, 0, 3, 15.6, 9, 15, 'chene', .8, haut=False) + [box(.4, 0, 3, 15.6, 9, 3.8, 'chene_h', .1)] + G('porte', box(.2, 9, 2.6, 15.8, 10.2, 15.2, 'chene_h', .2)) + G('porte_t', coussin(.8, 10, 3.2, 15.2, 11.4, 14.8, b=.6)), 256, VS, VB)

# ------------------------------------------------------------------ bureau
asset('bureau_treteaux', [box(-16, 13.6, 1, 16, 14.8, 16, 'blanc_mat', .15)] + [tube([(x + d, 0, z), (x, 13.6, z)], .45, 'chene', 10) for x in (-11, 11) for d in (-2.6, 2.6) for z in (3, 14)] + [box(x - 2, 5, z - .3, x + 2, 5.8, z + .3, 'chene_h', .1) for x in (-11, 11) for z in (3, 14)], 256, ('sol',), {'c': (0, 8, 8), 'span': 44})
asset('caisson', [lathe((x, .8, z - .4), BACK, [(0, 0), (.8, 0), (.8, .8), (0, .8)], 'noir', 14) for x in (4.6, 11.4) for z in (4, 13.4)] + caisse(3, 1.6, 2.4, 13, 12.6, 15, 'blanc_mat') + tiroir('tiroir', 3.1, 9, 12.9, 12.4, 1.6) + tiroir('tiroir2', 3.1, 5.4, 12.9, 8.85, 1.6) + tiroir('tiroir3', 3.1, 1.8, 12.9, 5.25, 1.6), 256, VS, VB)
asset('fauteuil_direction', rou + [fil((8, 2, 8), (8, 7.6, 8), r=.7, m='chrome'), coussin(2, 7.4, 2, 14, 10.6, 13.4, 'cuir', 1.2), coussin(2.6, 10, 12, 13.4, 26, 15.4, 'cuir', 1.4)] + [q for x in (1.2, 13.2) for q in (fil((x + .8, 8.6, 9), (x + .8, 13, 9), r=.4, m='chrome'), coussin(x, 12.6, 4, x + 1.7, 14, 12.4, 'cuir', .5))], 256, VS, {'c': (8, 12, 8), 'span': 32})
asset('tableau_liege', [box(0, 2, 15.2, 16, 14, 16, 'chene_h', .15), box(.8, 2.8, 15, 15.2, 13.2, 15.3, 'terre' if False else 'osier', .02)] + [box(x, y, 14.86, x + w, y + h, 14.98, q, .01) for x, y, w, h, q in ((2, 8, 3, 4, 'papier'), (6, 5, 4, 3, 'jaune'), (11, 8.4, 3, 3.6, 'emaille_bleu'), (6.6, 9.4, 3, 3, 'rose'))], 256, view=V1)
asset('tableau_blanc', [box(0, 2, 15.4, 16, 14, 16, 'alu', .1), box(.5, 2.5, 15.3, 15.5, 13.5, 15.5, 'email', .02), box(3, 1.6, 14.4, 13, 2.2, 16, 'alu', .05), lathe((4, 2.5, 14.9), (1, 0, 0), [(0, 0), (.3, 0), (.3, 3), (0, 3)], 'rouge', 10), lathe((8, 2.5, 14.9), (1, 0, 0), [(0, 0), (.3, 0), (.3, 3), (0, 3)], 'bleu', 10)], 256, view=V1)
asset('imprimante', [box(1.6, 0, 3, 14.4, 6, 14, 'plastique', .6), box(2.6, 6, 4, 13.4, 7.4, 13, 'plastique_gris', .3), box(3.6, 1.6, 1, 12.4, 2, 4, 'plastique_gris', .05), box(4.4, 2, 1.2, 11.6, 2.3, 4, 'papier', .02), box(10, 6.8, 3.4, 13, 7.6, 5, 'verre_noir', .1), spin_x(box(4, 7, 11, 12, 13, 11.4, 'papier', .02), 14, 7, 11)], 128, VS, {'c': (8, 5, 8), 'span': 19})
asset('organiseur', [box(3, 0, 5, 7, 5, 9, 'noir_mat', .15), box(8, 0, 5, 13, 1.4, 11, 'papier', .1), box(8.2, 1.4, 5.2, 12.8, 2.2, 10.8, 'livre_b', .08)] + [fil((4 + k, 1, 7), (3.4 + k * 1.3, 8 - k % 2, 7.4), r=.16, m=q) for k, q in enumerate(('jaune', 'rouge', 'bleu', 'noir'))], 128, VS, {'c': (8, 3, 8), 'span': 14})
asset('globe', [tour((8, 0, 8), [(0, 0), (3, 0), (3, .5), (.6, 1.4), (.5, 2.4), (0, 2.4)], 'noyer'), tube(arc((8, 7, 8), 4.6, -110, 80, ((1, 0, 0), (0, 1, 0)), 20), .25, 'laiton', 8), tour((8, 3, 8), [(0, 0), (2.4, .8), (3.8, 2.6), (4, 4), (3.8, 5.4), (2.4, 7.2), (0, 8)], 'emaille_bleu', 32)] + [lathe((8 + 3.7 * a, 7 + 3.7 * b, 8 - 3.7 * c), (a, b, -c), [(r, -.35), (r * .6, .28), (0, .34)], 'livre_v' if r > 1 else 'osier', 9) for a, b, c, r in ((.2, .4, .89, 1.6), (-.6, 0, .8, 1.2), (.7, -.4, .6, .9), (-.2, -.6, .77, 1.1))], 128, VS, {'c': (8, 6, 8), 'span': 16})

# ------------------------------------------------------------------ entrée
asset('console', [box(0, 13, 8, 16, 14, 16, 'noyer_h', .15), box(0, 4, 8.6, 16, 4.6, 15.6, 'noyer_h', .1)] + [fil((x, 0, z), (x, 13.2, z), r=.35) for x in (.6, 15.4) for z in (8.8, 15.4)] + [box(2, 4.6, 9.4, 8, 9, 15, 'osier', .4)], 256, ('mur', 'sol'), V1)
asset('pateres', [box(0, 9, 15.2, 16, 11.4, 16, 'chene_h', .15)] + [lathe((x, 10.2, 15.2), FRONT, [(.4, 0), (.4, 1.2), (.9, 1.6), (.8, 2.2), (0, 2.4)], 'noir_mat', 18) for x in (2.4, 6.1, 9.9, 13.6)], 128, view=V1)
asset('arbre_manteaux', [tour((8, 0, 8), [(0, 0), (4.4, 0), (4.4, .6), (.8, 1.2), (.6, 28), (0, 29)], 'noyer')] + [tube([(8, 25 - k % 2 * 3, 8), (8 + 3.4 * math.cos(k * 1.05), 28 - k % 2 * 3, 8 + 3.4 * math.sin(k * 1.05))], .35, 'noyer', 10) for k in range(6)] + T(coussin(3.4, 9, 6, 6.8, 26.4, 10, 'drap', .9)) + [lathe((11.6, 27, 9.6), UP, [(3.2, 0), (3.2, .3), (1.6, .6), (1.5, 2.4), (0, 2.6)], 'osier', 28)], 256, VS, VT)
asset('porte_parapluies', [tour((8, 0, 8), [(0, 0), (3, 0), (3.2, .3), (3.2, 9.4), (2.9, 9.4), (2.8, .7), (0, .7)], 'cuivre', 32)] + [q for x, z, c in ((7, 7.2, 'livre_b'), (9.2, 8.6, 'rouge')) for q in (lathe((x, .8, z), UP, [(0, 0), (.5, 1), (.95, 9), (.5, 11), (0, 11.4)], c, 12), tube([(x, 11, z), (x, 14, z)] + arc((x + .9, 14, z), .9, 180, 10, ((1, 0, 0), (0, 1, 0)), 8), .22, 'noyer', 8))], 128, VS, {'c': (8, 7, 8), 'span': 20})
asset('vestiaire', [box(x, 0, 4, x + .8, 32, 16, 'chene', .1) for x in (0, 15.2)] + [box(.6, 0, 15, 15.4, 32, 16, 'chene', .05), box(.6, 6.4, 3.6, 15.4, 7.6, 15.6, 'chene_h', .15), box(.6, 25, 4, 15.4, 25.8, 15.6, 'chene_h', .1), box(2, .6, 5, 7.4, 4.6, 14, 'osier', .4), box(8.6, .6, 5, 14, 4.6, 14, 'osier', .4), box(2, 25.8, 6, 7, 29.6, 14, 'osier', .4)] + [fil((x, 20, 15), (x, 19.6, 13), (x, 21, 12.6), r=.25, m='laiton') for x in (4, 8, 12)] + T(coussin(.9, 7.5, 4, 15.1, 9, 14.8, b=.6), coussin(2.4, 10.4, 11.6, 6, 19.8, 14, 'drap', .7)), 512, ('mur', 'sol'), VT)
asset('vide_poche', [lathe((8, 0, 8), UP, [(0, 0), (2.4, 0), (3.6, 1.2), (3.4, 1.4), (2.2, .4), (0, .4)], 'terracotta', 32), tube(arc((7.6, 1, 8), .7, 0, 340, ((1, 0, 0), (0, 0, 1)), 14), .12, 'chrome', 6), box(8.2, .7, 7.8, 10, 1, 8.3, 'laiton', .05)], 128, VS, {'c': (8, 1, 8), 'span': 9})

# ------------------------------------------------------------------ garage
asset('panneau_outils', [box(0, 0, 15.2, 16, 16, 16, 'noir_mat', .05)] + [q for q in (fil((2.4, 3, 14.8), (2.4, 12, 14.8), r=.4, m='chrome'), box(1.4, 11.6, 14.3, 3.4, 13.6, 15.2, 'chrome', .3), box(5, 3, 14.4, 5.9, 9, 15.2, 'rouge', .3), fil((5.45, 9, 14.8), (5.45, 13, 14.8), r=.25, m='chrome'), box(8, 3, 14.4, 9.1, 10, 15.2, 'chene', .3), box(7, 10, 14.2, 10.6, 12.4, 15.2, 'fonte', .25), box(12, 2, 14.7, 14.6, 10, 15.1, 'alu', .05), box(12.4, 10, 14.4, 14.4, 13.6, 15.2, 'orange', .3))], 256, view=V1)
asset('caisse_outils', T(box(2, 0, 4.6, 14, 6, 11.4, 'peint', .4), box(1.8, 5.8, 4.4, 14.2, 7.6, 11.6, 'peint', .5)) + [fil((5, 7.4, 8), (5, 9.4, 8), (11, 9.4, 8), (11, 7.4, 8), r=.35), box(4, 5, 4.1, 5.4, 7, 4.8, 'chrome', .1), box(10.6, 5, 4.1, 12, 7, 4.8, 'chrome', .1)], 128, VS, VB)
asset('bidon_huile', T(box(4, 0, 5.6, 12, 10, 10.4, 'peint', .7)) + [box(4.6, 2.4, 5.5, 11.4, 7.6, 5.7, 'papier', .02), tour((6, 10, 8), [(0, 0), (.9, 0), (.9, 1.2), (0, 1.3)], 'rouge', 18), fil((8, 9.8, 8), (8.4, 11.6, 8), (11, 11.6, 8), (11.4, 9.8, 8), r=.35, m='plastique_gris')], 128, VS, {'c': (8, 6, 8), 'span': 17})
asset('cric', [box(4, 0, 0, 5, 2.4, 15, 'rouge', .2), box(11, 0, 0, 12, 2.4, 15, 'rouge', .2), box(5, 1, 8, 11, 3.4, 13, 'rouge', .2), tube([(8, 2, 11), (8, 4.6, 2.4)], .9, 'rouge', 10), tour((8, 4.6, 2.4), [(0, 0), (1.7, 0), (1.7, .7), (0, .7)], 'caoutchouc'), tube([(8, 2.4, 13), (8, 14, 18)], .45, 'chrome', 10), lathe((8, 13, 17.6), (0, 1, .4), [(0, 0), (.7, 0), (.7, 3), (0, 3)], 'noir', 14)] + [lathe((x, 1.1, z), (1, 0, 0), [(0, -.4), (1.1, -.4), (1.1, .4), (0, .4)], 'fonte', 16) for x in (3.6, 12.4) for z in (1.6, 13.4)], 256, VS, {'c': (8, 6, 8), 'span': 25})
asset('extincteur', [tour((8, 1, 12.6), [(0, 0), (2, 0), (2.2, .4), (2.2, 9), (1.2, 10.8), (.7, 11.4), (0, 11.4)], 'rouge', 30), box(7, 12, 11, 9, 13, 14.4, 'noir', .2), tube(bezier((8, 12.4, 11.4), (3.6, 13, 11), (4.4, 6, 11), (5.6, 4, 11.4), 14), .3, 'noir', 8), box(6.4, 5, 15, 9.6, 9, 16, 'noir_mat', .1), box(6.6, 4.4, 10.3, 9.4, 8, 10.6, 'papier', .05)], 128, view={'c': (8, 7.6, 12), 'span': 19})
asset('cone', [slab(2.6, 2.6, 13.4, 13.4, 0, .8, 'noir', .6, .2), tour((8, .8, 8), [(3.8, 0), (.9, 11.4), (0, 11.6)], 'orange', 32), tour((8, .8, 8), [(3.02, 3.4), (2.2, 6.6), (2.1, 6.6), (2.9, 3.4)], 'email', 32)], 128, VS, VB)
asset('tabouret_atelier', rou + T(coussin(3.4, 9.4, 3.4, 12.6, 11.4, 12.6, 'velours', .9)) + [fil((8, 2, 8), (8, 9.6, 8), r=.6, m='chrome')], 128, VS, VB)
asset('pneus_mur', [box(0, 4, 15, 16, 5, 16, 'fonte', .05), fil((2, 4.6, 15.6), (2, 4.6, 4), r=.4), fil((14, 4.6, 15.6), (14, 4.6, 4), r=.4)] + [q for x in (1, 6, 11) for q in (lathe((x, 10.6, 9.6), (1, 0, 0), [(3.2, .3), (5.4, 0), (6, .6), (6.1, 3.4), (5.4, 4), (3.2, 3.7), (3.2, .3)], 'pneu', 36), lathe((x + .6, 10.6, 9.6), (1, 0, 0), [(3.2, 0), (3.2, 2.8), (0, 2.2)], 'alu', 28))], 256, view=V1)

# ------------------------------------------------------------------ jardin
def tresse(g, d):
    o = [box(0, 0, 1.6, 16, 5.4, 15.4, 'osier', .3), box(0, 5, 12.6, 16, 13.4, 15.8, 'osier', .4)]
    if g: o.append(box(0, 0, 1.4, 2.6, 10.6, 15.4, 'osier', .4))
    if d: o.append(box(13.4, 0, 1.4, 16, 10.6, 15.4, 'osier', .4))
    a, b = (2.7 if g else .1), (13.3 if d else 15.9)
    return o + T(coussin(a, 5.2, 1.6, b, 8.4, 12.4, 'drap', 1), coussin(a, 8, 10, b, 15.4, 13, 'drap', 1.1))
for n, k in (('jardin_fauteuil', (1, 1)), ('jardin_gauche', (0, 1)), ('jardin_droite', (1, 0)), ('jardin_milieu', (0, 0))): asset(n, tresse(*k), 256, VS, VC)
asset('jardin_table_basse', [box(0, 0, 1, 16, 6.4, 15, 'osier', .4), box(-.2, 6.4, .8, 16.2, 7, 15.2, 'verre_noir', .1)], 256, VS, VB)
asset('brasero', [tour((8, 3.4, 8), [(0, 0), (3, .2), (6, 2.6), (6.8, 5), (6.5, 5), (5.6, 2.9), (0, 1.2)], 'fonte', 36)] + [fil((8 + 5 * math.cos(a), 6.4, 8 + 5 * math.sin(a)), (8 + 5.6 * math.cos(a), 0, 8 + 5.6 * math.sin(a)), r=.4, m='fonte') for a in (.5, 2.6, 4.7)] + [lathe((8 - 4 * math.cos(a), 6, 8 - 4 * math.sin(a)), (math.cos(a), .12, math.sin(a)), [(0, 0), (.9, 0), (.9, 8), (0, 8)], 'noyer', 12) for a in (.3, 1.4, 2.5)] + GL(*[tour((8 + 2 * math.cos(a), 6.6, 8 + 2 * math.sin(a)), [(0, 0), (1.1, .9), (.7, 3), (0, h)], 'orange', 10) for a, h in ((0, 5), (1.3, 6.6), (2.6, 5.4), (3.9, 7.4), (5.1, 6))]), 256, VS, {'c': (8, 6.6, 8), 'span': 23}, lit=5.0)
asset('coffre_jardin', [box(.4, 0, 2.4, 15.6, 9.6, 3.2, 'plastique_gris', .1)] + caisse(.4, 0, 3, 15.6, 9.6, 14.6, 'plastique_gris', haut=False) + G('porte', box(0, 9.6, 2, 16, 10.8, 15, 'gris_bleu', .3)), 256, VS, VB)
random.seed(8)
asset('bac_potager', [box(0, y, z, 16, y + 3, z + .8, 'chene_h', .1) for y in (4.6, 7.8) for z in (2, 13.2)] + [box(x, y, 2, x + .8, y + 3, 14, 'chene', .1) for y in (4.6, 7.8) for x in (0, 15.2)] + [box(x, 0, z, x + 1.2, 11, z + 1.2, 'chene', .1) for x in (.4, 14.4) for z in (2.4, 12.4)] + G('terre', box(.8, 5, 2.8, 15.2, 10, 13.2, 'terre', .02)), 256, VS, {'c': (8, 7, 8), 'span': 24})
asset('arrosoir', T(tour((8, 0, 8), [(0, 0), (3, 0), (2.8, 6.4), (2.5, 6.4), (2.6, .5), (0, .5)], 'peint', 30)) + [tube([(5.4, 1.6, 8), (1, 7, 8)], .45, 'laiton', 10), lathe((1.2, 6.8, 8), (-.63, .77, 0), [(0, 0), (.6, 0), (1.3, 1), (0, 1.1)], 'laiton', 16), tube(bezier((10.6, 1.6, 8), (15, 3, 8), (14.4, 11.4, 8), (10.35, 6.1, 8), 14), .3, 'laiton', 8)], 128, VS, {'c': (7.6, 4.6, 8), 'span': 17})
def hamac():
    v, f, n = [], [], 16
    for i in range(n + 1):
        z = -14 + 28 * i / n; y = 4 + 7.4 * ((z) / 14) ** 2; w = 6 - 2.2 * (z / 14) ** 2
        for k in range(5): v.append((8 - w + 2 * w * k / 4, y + 1.1 * abs(k - 2) ** 1.5 * .5, z))
    for i in range(n):
        for k in range(4): a = i * 5 + k; f.append((a, a + 1, a + 6, a + 5))
    return T(deux_faces(v, [(x, y - .3, z) for x, y, z in v], f, 'drap')) + [tube(bezier((8, 14, s * 17), (8, -4, s * 16), (8, -1, s * 8), (8, .8, 0), 14), .6, 'chene', 12) for s in (-1, 1)] + [fil((3, .5, s * 9), (13, .5, s * 9), r=.55, m='chene') for s in (-1, 1)] + [fil((8, 13.6, s * 16.6), (8 + d, 11.6, s * 14), r=.1, m='ivoire') for s in (-1, 1) for d in (-3.6, 0, 3.6)]
asset('hamac', hamac(), 256, VS, {'c': (8, 7, 0), 'span': 48, 'yaw': 60})
asset('grand_pot', T(tour((8, 0, 8), [(0, 0), (4, 0), (6, 6), (6.2, 10), (6.6, 10.4), (6.2, 11), (5.6, 10.2), (0, 9.6)], 'terracotta' if False else 'peint', 36)) + [tour((8, 9.6, 8), [(0, -.3), (5.6, 0), (0, .3)], 'terre'), tour((8, 10, 8), [(.6, 0), (.6, 6), (0, 6)], 'noyer', 10)] + G('vie', *sum([feuilles(8, 13 + k * 3, 8, 13, 6.4 - k * .9, 4.6, 40 + k) for k in range(4)], [])), 256, VS, VT)
asset('boite_lettres', [fil((8, 0, 8), (8, 11, 8), r=.7), box(4, 11, 3, 12, 17, 13, 'noir_mat', .1)][:1] + caisse(4, 11, 3, 12, 18, 13, 'gris_bleu', .6) + [box(12, 14, 6, 12.6, 18.6, 7, 'rouge', .1)] + G('porte_t', box(4, 11, 2.2, 12, 18, 3, 'peint', .2)) + G('porte', box(6, 15.6, 2, 10, 16.2, 2.3, 'noir', .02), lathe((8, 13, 2.2), FRONT, [(.5, 0), (.4, .5), (0, .5)], 'laiton', 12)), 128, VS, {'c': (8, 9.6, 8), 'span': 25})

# ------------------------------------------------------------------ enfants
def lit_enf():
    return [box(.6, 0, 14.6, 15.4, 13, 16, 'chene', .4), box(.6, 0, -16, 15.4, 8.4, -14.8, 'chene', .4)] + [box(x, 3, -15, x + .9, 6.4, 15, 'chene', .2) for x in (.8, 14.3)] + [box(x, 6, 4, x + .9, 10, 14.8, 'chene', .3) for x in (.8, 14.3)] + [coussin(1.6, 4, -14.6, 14.4, 7.6, 14.4, 'drap', .9), coussin(3, 7.4, 8.4, 13, 9.6, 13.8, 'drap', 1)] + T(coussin(1.4, 4.8, -14.8, 14.6, 8.4, 6, 'velours', 1))
asset('lit_enfant', lit_enf(), 512, VS, VL)
asset('lit_bebe', [box(.4, 0, z, 1.6, 15, z + 1.2, 'chene', .2) for z in (1, 13.8)] + [box(14.4, 0, z, 15.6, 15, z + 1.2, 'chene', .2) for z in (1, 13.8)] + [box(.6, y, z, 15.4, y + .9, z + .8, 'chene_h', .15) for y in (3, 13.6) for z in (1.2, 14)] + [box(x, y, 2, x + .8, y + .9, 14, 'chene', .15) for y in (3, 13.6) for x in (.6, 14.6)] + [fil((x, 3.4, z), (x, 14, z), r=.28, m='chene') for x in np.arange(2.8, 14, 1.7) for z in (1.6, 14.4)] + [fil((x, 3.4, z), (x, 14, z), r=.28, m='chene') for z in np.arange(3.4, 13.6, 1.8) for x in (1, 15)] + [coussin(1.6, 3.6, 2.2, 14.4, 6, 13.8, 'drap', .7)] + T(coussin(1.7, 5.2, 2.4, 14.3, 7, 9, 'velours', .8)), 512, VS, V1)
asset('coffre_jouets', caisse(1, 0, 3, 15, 8, 14, 'blanc_mat', .8, haut=False) + [box(1, 0, 3, 15, 8, 3.8, 'blanc_mat', .1)] + [lathe((x, y, z), UP, [(0, -1.8), (1.4, -1.1), (1.8, 0), (1.4, 1.1), (0, 1.8)], q, 20) for x, y, z, q in ((4.4, 6, 7, 'rouge'), (8.4, 5.6, 10, 'bleu'), (11.6, 6, 7.4, 'jaune'))] + G('porte_t', box(.8, 8, 2.6, 15.2, 9, 14.2, 'peint', .25)), 256, VS, VB)
asset('table_enfant', T(slab(1, 1, 15, 15, 7.4, 8.4, 'peint', 1.8, .25)) + pieds(2, 2, 14, 14, 7.6, 'chene', .7, .4) + [box(4, 8.4, 5, 9, 8.5, 11, 'papier', .01), fil((10.6, 8.7, 6), (12, 8.7, 9.6), r=.2, m='rouge'), fil((11.6, 8.7, 5), (13.4, 8.7, 8), r=.2, m='bleu')], 256, VS, VB)
asset('chaise_enfant', T(slab(4, 4, 12, 12, 5, 6, 'peint', 1.6, .25), coussin(4.2, 7.6, 11, 11.8, 12, 12, 'peint', .4)) + pieds(4, 4, 12, 12, 5.2, 'chene', .5, .3) + [fil((x, 5.6, 11.4), (x, 11, 11.6), r=.4, m='chene') for x in (5, 11)], 128, VS, VB)
def boule(c, r, m, k=1): return lathe((c[0], c[1] - r * k, c[2]), UP, [(0, 0), (r * .7, r * .29 * k), (r, r * k), (r * .7, r * 1.71 * k), (0, 2 * r * k)], m, 22, 70)
asset('ours', T(boule((8, 4, 8.4), 3.4, 'velours', 1.1), boule((8, 9.4, 8), 2.8, 'velours'), boule((5.8, 11.8, 8.2), 1.1, 'velours'), boule((10.2, 11.8, 8.2), 1.1, 'velours'), boule((5.4, 1.6, 4.8), 1.5, 'velours'), boule((10.6, 1.6, 4.8), 1.5, 'velours'), boule((4.6, 5, 6.6), 1.2, 'velours'), boule((11.4, 5, 6.6), 1.2, 'velours')) + [boule((8, 8.8, 5.6), 1.2, 'ivoire', .8), boule((8, 9.2, 4.5), .4, 'noir'), boule((6.9, 10.2, 5.5), .3, 'noir'), boule((9.1, 10.2, 5.5), .3, 'noir')], 256, VS, {'c': (8, 6, 8), 'span': 17})
asset('cubes_jeu', [box(x, y, z, x + 3.4, y + 3.4, z + 3.4, q, .35) for x, y, z, q in ((3, 0, 6, 'rouge'), (6.8, 0, 7.4, 'jaune'), (10.4, 0, 5.4, 'bleu'), (5, 3.4, 6.8, 'emaille_vert'), (8.8, 3.4, 6.4, 'orange'), (7, 6.8, 6.8, 'rose'))], 128, VS, {'c': (8, 4.6, 8), 'span': 15})
def tipi():
    o = [tube([(8 + 7.2 * a, 0, 8 + 7.2 * b), (8 - 1.4 * a, 30, 8 - 1.4 * b)], .35, 'chene', 8) for a in (-1, 1) for b in (-1, 1)]
    A = [(8 + 7 * a, .1, 8 + 7 * b) for a, b in ((-1, -1), (1, -1), (1, 1), (-1, 1))]; H = [(8 + .5 * a, 25, 8 + .5 * b) for a, b in ((-1, -1), (1, -1), (1, 1), (-1, 1))]
    q = []
    for i in (1, 2, 3):
        j = (i + 1) % 4; q.append([A[i], A[j], H[j], H[i]])
    q += [[A[0], (4.4, .1, 1.2), (7.7, 18, 5.8), H[0]], [(11.6, .1, 1.2), A[1], H[1], (8.3, 18, 5.8)]]
    return o + T(*[deux_faces(z, [(8 + (x - 8) * .96, y - .05, 8 + (w - 8) * .96) for x, y, w in z], [(0, 1, 2, 3)], 'drap', 30) for z in q]) + [coussin(3, 0, 4, 13, 1.6, 13, 'jaune', .7)]
asset('tipi', tipi(), 256, VS, VT)
asset('bibli_enfant', [box(x, 0, 8, x + .9, 14, 16, 'blanc_mat', .3) for x in (0, 15.1)] + [box(.6, y, z, 15.4, y + 3, z + .6, 'chene_h', .1) for y, z in ((1, 8.4), (5.6, 10.6), (10.2, 12.8))] + [box(x, y, z + .8, x + 4, y + 5, z + 1.3, q, .08) for (y, z), qs in zip(((1.2, 8.4), (5.8, 10.6), (10.4, 12.8)), (('rouge', 'jaune', 'bleu'), ('emaille_vert', 'rose', 'orange'), ('bleu', 'papier', 'rouge'))) for x, q in zip((1.2, 5.8, 10.4), qs)], 256, ('mur', 'sol'), V1)
def route():
    return T(box(0, 0, -16, 16, .5, 16, 'velours', .05)) + [box(5.6, .4, -16, 10.4, .54, 16, 'gris_bleu', .01)] + [box(7.7, .5, z, 8.3, .58, z + 2, 'papier', .01) for z in np.arange(-15, 15, 4)] + [box(1, .4, z, 4, .56, z + 3.4, q, .01) for z, q in ((-13, 'rouge'), (-3, 'jaune'), (9, 'bleu'))] + [lathe((13, .45, z), UP, [(0, -.12), (1.6, 0), (0, .12)], 'feuille', 18) for z in (-10, -1, 8)]
asset('tapis_route', route(), 256, VS, VL)
asset('fusee', T(tour((8, 2, 8), [(0, 0), (2, 0), (2.8, 3), (2.6, 8), (1.4, 11), (0, 12.6)], 'peint', 30)) + [box(7.7, .4, z0, 8.3, 5.4, z1, 'rouge', .15) for z0, z1 in ((3.4, 6), (10, 12.6))] + [box(x0, .4, 7.7, x1, 5.4, 8.3, 'rouge', .15) for x0, x1 in ((3.4, 6), (10, 12.6))] + [lathe((8, 8, 5.5), FRONT, [(1.1, 0), (1.1, .3), (.8, .4), (0, .3)], 'bleu', 20)], 128, VS, {'c': (8, 7, 8), 'span': 19})

# ------------------------------------------------------------------ objet « catalogue »
asset('catalogue', [box(3, 0, 1.6, 13, .9, 14.4, 'papier', .05), box(2.8, .85, 1.4, 13.2, 1.1, 14.6, 'emaille_bleu', .05), box(2.8, -.15, 1.4, 13.2, .1, 14.6, 'emaille_bleu', .05), box(2.7, -.1, 1.4, 3.1, 1.05, 14.6, 'emaille_bleu', .1), box(4.6, 1.08, 3, 11.8, 1.16, 6, 'jaune', .01), box(5, 1.08, 8.4, 11.4, 1.18, 11, 'terracotta', .01), box(5, 1.08, 11, 11.4, 1.18, 12.6, 'papier', .01)], 128, VS, {'c': (8, .5, 8), 'span': 17, 'pitch': 45})


# ------------------------------------------------------------------ table de craft : un établi, vu de tous les côtés, et ses outils
def _etabli():
    o = [box(.0, 13.3, 4 * i + .04, 16, 15.55, 4 * i + 3.96, 'chene_h', .14) for i in range(4)]
    o += [box(x, 0, z, x + 2, 13.3, z + 2, 'chene', .18) for x in (.7, 13.3) for z in (.7, 13.3)]
    o += [box(2.7, 10.2, z, 13.3, 13.3, z + .8, 'noyer_h', .08) for z in (1.1, 14.1)] + [box(x, 10.2, 2.7, x + .8, 13.3, 13.3, 'noyer', .08) for x in (1.1, 14.1)]
    # tiroirs devant et derrière, bouton en laiton
    for z, s in ((1.1, -1), (14.9, 1)):
        a, b = sorted((z, z + .45 * s))
        o += [box(4, 10.7, a, 12, 12.8, b, 'chene_h', .12), lathe((8, 11.75, z + .45 * s), (0, 0, s), [(.22, 0), (.2, .35), (.5, .6), (.45, .95), (0, 1.05)], 'laiton', 14)]
    # tablette du bas, avec ses caisses et ses planches
    o += [box(1.2, 2.6, 1.2, 14.8, 3.4, 14.8, 'chene_h', .1)]
    o += caisse(2.9, 3.4, 3.4, 7.6, 6.8, 12.6, 'noyer_h', .4, haut=False) + [tube([(4 + i * 1.1, 4, 4.2 + i), (4.3 + i, 8.4, 5 + i * 1.4)], .22, 'chrome' if i % 2 else 'fonte', 8) for i in range(3)]
    o += [box(8.6, 3.4 + i * .75, 3 + i * .3, 13 - i * .4, 4.1 + i * .75, 13 - i * .5, m, .08) for i, m in enumerate(('chene_h', 'noyer_h', 'chene_h', 'noyer_h'))]
    # marteau et scie pendus sur les côtés
    o += [tube([(15.35, 11.6, 5.2), (15.35, 5.2, 5.2)], .32, 'chene', 10), tube([(15.35, 11.9, 3.9), (15.35, 11.9, 6.7)], .55, 'fonte', 12), tube([(14.8, 11.2, 5.7), (15.7, 11.2, 5.7)], .14, 'laiton', 8)]
    o += [box(.45, 5, 5.2, .6, 8, 11.4, 'inox', .03), box(.25, 4.7, 10.6, .85, 8.3, 12.6, 'noyer', .2), tube([(1.1, 8.3, 11.6), (.2, 8.3, 11.6)], .14, 'laiton', 8)]
    # étau au coin
    o += [box(12.2, 11.6, -1.1, 15.6, 15.2, -.1, 'fonte', .2), box(12.2, 11.6, -.1, 15.6, 13.2, 1, 'fonte', .15), tube([(13.9, 12.6, 1), (13.9, 12.6, -2.6)], .36, 'inox', 12), tube([(12.4, 12.6, -2.5), (15.4, 12.6, -2.5)], .17, 'chrome', 8)]
    # tapis de travail : neuf cases, filets de laiton
    o += [slab(2.9, 2.9, 13.1, 13.1, 15.5, 15.72, 'cuir', .5, .06)]
    for k in (6.3, 9.7):
        o += [box(3.2, 15.7, k - .05, 12.8, 15.76, k + .05, 'laiton', 0), box(k - .05, 15.7, 3.2, k + .05, 15.76, 12.8, 'laiton', 0)]
    return o


asset('etabli_craft', _etabli(), 512, ('sol',), {'c': (8, 8, 8), 'span': 22})


def _dents(x0, x1, y, h, n, ep):
    """Dents de scie sous une lame."""
    V, F, l = [], [], (x1 - x0) / n
    for i in range(n):
        k, a = len(V), x0 + i * l
        V += [(a, y, 8 - ep), (a + l, y, 8 - ep), (a + l * .5, y - h, 8 - ep * .5), (a, y, 8 + ep), (a + l, y, 8 + ep), (a + l * .5, y - h, 8 + ep * .5)]
        F += [(k, k + 1, k + 2), (k + 3, k + 5, k + 4), (k, k + 2, k + 5, k + 3), (k + 1, k + 4, k + 5, k + 2)]
    return Part(V, F, 'inox', 20)


# Outils : la main tient à droite (+x) ou en haut, ils travaillent vers le bas. Points utiles : voir AtelierVue.Outil.
asset('outil_marteau', [tube([(15.6, 8, 8), (12, 8, 8), (9, 8, 8), (2, 8, 8)], .5, 'chene', 14, radii=[.62, .7, .5, .46]), tube([(2, 9.2, 8), (2, 6.4, 8)], .8, 'fonte', 18), tube([(2, 6.5, 8), (2, 5.9, 8), (2, 5.2, 8)], .8, 'inox', 20, radii=[.62, 1.05, 1.0]), tube(bezier((2, 9, 8), (2, 10.2, 8), (1.6, 11, 8), (.4, 11.2, 8), 8), .5, 'fonte', 12, radii=[.75, .72, .68, .6, .52, .44, .36, .28, .2])], 128, (), {'c': (8, 8, 8), 'span': 22})
asset('outil_scie', [box(-1, 6.2, 7.9, 11.6, 9.6, 8.1, 'inox', .03), _dents(-1, 11.6, 6.21, .42, 21, .08), box(-1, 9.4, 7.75, 11.6, 9.9, 8.25, 'laiton', .06), box(11.2, 5.9, 7.5, 12.4, 10.4, 8.5, 'noyer', .3), box(14.4, 5.9, 7.5, 15.6, 10.4, 8.5, 'noyer', .35), box(11.6, 9.2, 7.5, 15.4, 10.5, 8.5, 'noyer', .35), box(11.6, 5.8, 7.5, 15.4, 7, 8.5, 'noyer', .35), tube([(11.8, 9.8, 7.4), (11.8, 9.8, 8.6)], .22, 'laiton', 10)], 128, (), {'c': (8, 8, 8), 'span': 22})
asset('outil_burin', [box(7.35, 1, 7.8, 8.65, 6.4, 8.2, 'inox', .06), tube([(8, 6, 8), (8, 7.6, 8)], .5, 'laiton', 16, radii=[.42, .68]), tube([(8, 7.6, 8), (8, 9, 8), (8, 11.4, 8), (8, 12.6, 8)], .7, 'chene', 16, radii=[.66, .8, .9, .74]), tube([(8, 12.6, 8), (8, 13.1, 8)], .78, 'laiton', 16)], 128, (), {'c': (8, 8, 8), 'span': 22})
asset('outil_tournevis', [tube([(8, .6, 8), (8, 1.4, 8), (8, 1.9, 8), (8, 7.6, 8)], .26, 'chrome', 12, radii=[.1, .34, .24, .24]), tube([(8, 7.4, 8), (8, 8, 8), (8, 9.2, 8), (8, 12, 8), (8, 12.8, 8)], .9, 'rouge', 10, radii=[.45, .9, .74, .95, .6])], 128, (), {'c': (8, 8, 8), 'span': 22})
asset('outil_pinceau', [tube([(8, .8, 8), (8, 1.8, 8), (8, 3.6, 8)], .5, 'tissu', 14, radii=[.16, .62, .5]), tube([(8, 3.5, 8), (8, 5.2, 8)], .5, 'laiton', 14, radii=[.52, .44]), tube([(8, 5.2, 8), (8, 7, 8), (8, 13.4, 8)], .4, 'bleu', 12, radii=[.44, .5, .2])], 128, (), {'c': (8, 8, 8), 'span': 22})
asset('outil_couteau', [Part([(-.5, 7.2, 8), (1.5, 6.1, 8), (10.6, 6, 8), (10.6, 8.6, 7.86), (2, 8.6, 7.86), (10.6, 8.6, 8.14), (2, 8.6, 8.14)], [(0, 4, 3, 2, 1), (0, 1, 2, 5, 6), (0, 6, 4), (4, 6, 5, 3), (2, 3, 5)], 'inox', 25), box(10.4, 6.4, 7.6, 11, 8.7, 8.4, 'laiton', .1), box(10.9, 6.6, 7.55, 16, 8.4, 8.45, 'noyer', .32)], 128, (), {'c': (8, 8, 8), 'span': 22})


def _lame(s):
    """Une moitié de ciseaux, pivot en (8, 8, 8), lames vers -x."""
    z = 8 + .13 * s
    a = [(8.6, 8 + .55 * s, z), (.6, 8, z), (8.6, 8 - .5 * s, z)]
    w = .1
    return [Part([(x, y, q + d) for d in (-w, w) for x, y, q in a], [(0, 1, 2), (3, 5, 4), (0, 3, 4, 1), (1, 4, 5, 2), (2, 5, 3, 0)] if s > 0 else [(0, 2, 1), (3, 4, 5), (0, 1, 4, 3), (1, 2, 5, 4), (2, 0, 3, 5)], 'inox', 25), tube([(8.4, 8, z), (11.2, 8 - 1.1 * s, z)], .3, 'inox', 10), tube([(12.9 + 1.7 * math.cos(math.radians(t)), 8 - 1.75 * s + 1.15 * math.sin(math.radians(t)), z) for t in range(0, 361, 20)], .34, 'rouge', 10)]


asset('outil_ciseaux', G('a', *_lame(1)) + G('b', *_lame(-1), tube([(8, 8, 7.6), (8, 8, 8.4)], .36, 'laiton', 12)), 128, (), {'c': (8, 8, 8), 'span': 22})


def _grand_etabli():
    """L'établi de deux blocs : avant au nord, x de 0 à 32. Devant lui, le tapis de travail est à gauche (x = 23)."""
    o = [box(0, 13.2, 4 * i + .04 - (.6 if i == 0 else 0), 32, 15.55, 4 * i + 3.96, 'chene_h', .16) for i in range(4)]
    o += [box(x, 0, z, x + 2.4, 13.2, z + 2.4, 'chene', .2) for x in (.8, 28.8) for z in (.8, 12.6)]
    o += [box(3.2, 10, z, 28.8, 13.2, z + .8, 'noyer_h', .08) for z in (1.2, 13.8)] + [box(x, 10, 3.2, x + .8, 13.2, 12.6, 'noyer', .08) for x in (1.4, 29.8)]
    for x0, x1 in ((5, 15.2), (16.8, 27)):
        o += [box(x0, 10.3, .5, x1, 12.9, 1.3, 'chene_h', .16), tube([((x0 + x1) / 2 - 2, 11.6, .5), ((x0 + x1) / 2 - 1.8, 11.6, -.35), ((x0 + x1) / 2 + 1.8, 11.6, -.35), ((x0 + x1) / 2 + 2, 11.6, .5)], .24, 'laiton', 10)]
    # tablette du bas : caisse d'outils, planches, pots
    o += [box(1.4, 2.4, 1.4, 30.6, 3.3, 14.6, 'chene_h', .12)]
    o += caisse(4.4, 3.3, 3.4, 12.4, 7.6, 12.8, 'noyer_h', .45, haut=False) + [tube([(5.4 + i * 1.3, 3.8, 4.4 + i * .9), (5.1 + i * 1.5, 9.2, 5 + i)], .25, ('chrome', 'fonte', 'chene', 'laiton')[i % 4], 8) for i in range(4)]
    o += [box(14, 3.3 + i * .8, 2.6 + i * .35, 23.6 - i * .5, 4.05 + i * .8, 13.4 - i * .4, m, .08) for i, m in enumerate(('chene_h', 'noyer_h', 'chene_h', 'noyer_h', 'chene_h'))]
    o += [lathe((26.6, 3.3, z), UP, [(0, 0), (1.5, 0), (1.5, 3.4), (1.62, 3.5), (1.62, 3.8), (0, 3.8)], m, 20) for z, m in ((5, 'emaille_vert'), (9.2, 'emaille_bleu'))]
    # râtelier du fond, outils accrochés
    o += [box(.8, 15.5, 15.1, 31.2, 22.6, 15.9, 'chene_h', .14), box(.4, 22.5, 14.7, 31.6, 23.2, 16, 'noyer_h', .12)]
    cr = lambda x, y: [tube([(x, y, 15.1), (x, y, 14.3), (x, y + .35, 14.2)], .13, 'laiton', 8)]
    z = 14.6
    o += [box(16.6, 18.2, z - .06, 25, 20.8, z + .06, 'inox', .02), box(25, 17.4, z - .4, 28, 21.4, z + .4, 'noyer', .3)] + cr(26.4, 21.4)                      # scie
    o += [tube([(13.2, 21.4, z), (13.2, 16.3, z)], .34, 'chene', 12), tube([(12, 21.2, z), (14.6, 21.2, z)], .58, 'fonte', 14)] + cr(13.2, 21.7)                 # marteau
    for x, m in ((10.4, 'rouge'), (8.9, 'jaune')):                                                                                                                  # tournevis
        o += [tube([(x, 21.6, z), (x, 19.4, z)], .42, m, 12), tube([(x, 19.4, z), (x, 16.8, z)], .13, 'chrome', 8)] + cr(x, 21.9)
    for x in (6.9, 5.4):                                                                                                                                             # ciseaux à bois
        o += [tube([(x, 21.6, z), (x, 19.2, z)], .4, 'chene', 12), box(x - .4, 16.8, z - .1, x + .4, 19.3, z + .1, 'inox', .03)] + cr(x, 21.9)
    # sur le plateau, côté droit : pot à pinceaux, boîte de clous, étau
    o += [lathe((3.4, 15.5, 11.6), UP, [(0, 0), (1.35, 0), (1.45, 3), (1.2, 3), (1.15, .4), (0, .4)], 'terracotta', 22)] + [tube([(3.4 + a * .3, 16, 11.6 + b * .3), (3.4 + a, 20.6 + a * .4, 11.6 + b)], .17, m, 8) for a, b, m in ((.8, .3, 'bleu'), (-.7, .5, 'rouge'), (.1, -.8, 'chene'))]
    o += caisse(6.6, 15.55, 8.6, 11.2, 17.1, 13, 'noyer', .3, haut=False) + [tube([(7.4 + (i * 1.37) % 3, 15.95, 9.4 + (i * .83) % 2.8), (8.1 + (i * 1.37) % 2.6, 16.15, 9.2 + (i * 1.21) % 3)], .1, 'inox', 6) for i in range(9)]
    o += [box(1.2, 11.4, -1.6, 5, 15.3, -.6, 'fonte', .22), box(1.2, 11.4, -.7, 5, 13.1, .9, 'fonte', .15), box(1.2, 12.4, -2.8, 5, 15.3, -1.9, 'fonte', .22), tube([(3.1, 12.6, 1), (3.1, 12.6, -4.2)], .4, 'inox', 12), tube([(1.4, 12.6, -4), (4.8, 12.6, -4)], .18, 'chrome', 8)]
    # tapis de travail
    o += [slab(17.4, 2, 28.6, 13.2, 15.5, 15.74, 'cuir', .5, .06)]
    for k in (-1.7, 1.7):
        o += [box(17.8, 15.72, 7.6 + k - .05, 28.2, 15.78, 7.6 + k + .05, 'laiton', 0), box(23 + k - .05, 15.72, 2.4, 23 + k + .05, 15.78, 12.8, 'laiton', 0)]
    return o


asset('etabli_grand', _grand_etabli(), 512, ('sol', 'mur'), {'c': (16, 11, 8), 'span': 38})


# ------------------------------------------------------------------ borne d'accueil : elle lance la cinématique de présentation
def _borne():
    o = [slab(1.5, 3, 14.5, 13, 0, 1, 'noir_mat', 2, .25), slab(2.2, 3.7, 13.8, 12.3, .95, 1.5, 'laiton', 1.6, .12)]
    o += [box(3, 1.4, 6, 13, 30, 10, 'gris_bleu', .8), box(3.7, 9, 5.6, 12.3, 29.2, 6.4, 'noir', .4), box(4.1, 9.5, 5.45, 11.9, 28.7, 5.75, 'ecran_b', .2)]
    o += [box(2.7, 29.8, 5.7, 13.3, 30.6, 10.3, 'laiton', .2), box(5.4, 4.2, 5.7, 10.6, 5, 6.2, 'laiton', .15)]
    o += [Part([(10.2, 16.2, 5.3), (6, 19.2, 5.3), (10.2, 22.2, 5.3), (10.2, 16.2, 5.44), (6, 19.2, 5.44), (10.2, 22.2, 5.44)], [(0, 1, 2), (3, 5, 4)], 'blanc_b', 30)]
    return o


MATS['ecran_b'] = ((0.10, 0.42, 0.75), 0.0, 0.25, 0.6)
EMIS['ecran_b'] = 1.6
MATS['blanc_b'] = ((0.95, 0.96, 1.0), 0.0, 0.3, 0.6)
EMIS['blanc_b'] = 2.2
asset('borne_accueil', _borne(), 512, ('sol',), {'c': (8, 15, 8), 'span': 38})

# Magasin et banque. Repères de ShopRenderer et ShelfStyle : écrans plats à z = 10 / 12 (caisse), z = 7 (TPE), z = 4 (monnayeur), tablettes aux mêmes hauteurs.
def caisse_(z0=0):
    o = [box(2, .3, 3, 14, 4, 13, 'anthracite', .3), box(2.6, .5, 2.4, 13.4, 3.4, 3.2, 'coque', .2), box(6.6, 1.9, 2.1, 9.4, 2.35, 2.6, 'inox', .1), cyl((12.2, 2.1, 2.45), .35, .15, 'inox', FRONT, 14, .04)]
    o += [box(3.4, 3.9, 3.7, 9.4, 4.5, 8.4, 'coque_m', .15)] + dessus('clavier_caisse', 3.7, 3.95, 9.1, 8.1, 4.52)
    o += [box(10, 4, 4, 13.2, 6.1, 8.3, 'coque', .25), box(10.5, 6, 5.3, 12.7, 6.15, 5.9, 'inox', .04), box(10.6, 5.9, 5.55, 12.6, 8.0, 5.65, 'papier', .02)]
    o += [box(7, 3.9, 10.4, 9, 4.6, 11.6, 'graphite', .15), box(3, 4, 10.06, 13, 12, 11.94, 'coque', .3), box(3.25, 4.2, 10.02, 12.75, 11.8, 10.2, 'verre_noir', .02), box(3.25, 4.2, 11.8, 12.75, 11.8, 11.98, 'verre_noir', .02)]
    return o + pieds(3, 4, 13, 12, 0, .4, .6)


def tpe_(k=1.0, dx=0, dz=0):
    P = [box(5, .25, 7.04, 11, 6, 10, 'coque', .45), box(5.4, .5, 7.0, 10.6, 5.8, 7.2, 'anthracite', .08), box(5.5, 0, 9.4, 10.5, 1, 11, 'coque', .3), box(5.6, 5.9, 7.7, 10.4, 6.4, 9.3, 'coque_m', .2), box(6, 6.3, 8.2, 10, 6.5, 8.6, 'trou', .05), box(6, .2, 6.8, 10, .5, 7.3, 'trou', .05), cyl((9.9, 5.75, 7.0), .13, .06, 'led_v', FRONT, 8, .02)]
    o = []
    for p in P:
        q = Part([((x - 8) * k + 8 + dx, y * k, (z - 8) * k + 8 + dz) for x, y, z in p.v], p.f, p.mat, p.smooth)
        o.append(q)
    return o


asset('caisse', caisse_(), 256, ('sol',), neutre((8, 6, 7.5), 21))
asset('caisse_tpe', caisse_() + tpe_(.65, 7.95, .17), 256, ('sol',), neutre((9.5, 6, 7.5), 24))
asset('tpe', tpe_(), 128, ('sol',), neutre((8, 3.2, 8.5), 11))
ca = [slab(.5, 1, 15.5, 13, 0, .6, 'graphite', 1.4, .12), box(5, .5, 7, 11, 22.6, 12, 'peint', .5), box(5.5, 1, 6.7, 10.5, 10, 7.2, 'anthracite', .2), box(5.9, 6, 6.55, 10.1, 9.6, 6.8, 'coque', .1), box(6.4, 7, 6.48, 9.6, 8.6, 6.6, 'trou', .03)]
ca += [box(4, 12, 2, 12, 13, 9, 'peint_g', .25), box(4, 13, 6, 12, 21, 9, 'anthracite', .4), box(5, 13, 3.04, 11, 19, 6.2, 'coque', .5), box(5.4, 13.4, 3.0, 10.6, 18.8, 3.2, 'anthracite', .06), box(5.6, 18.9, 3.6, 10.4, 19.4, 5.4, 'coque_m', .2), box(6, 13.1, 2.8, 10, 13.5, 3.2, 'trou', .03)]
for s, x0, x1 in ((0, 0, 4.6), (1, 11.4, 16)):
    ca += [box(x0, 11, 1.5, x1, 12, 10, 'inox', .2), box(x0 + .3, 11.95, 1.8, x1 - .3, 12.06, 9.7, 'verre_noir', 0), tige(((x0 + x1) / 2, .5, 8.5), ((x0 + x1) / 2, 11, 8.5), .55, 'inox', 14)]
ca += [box(6.6, 22, 8, 9.4, 23.5, 10.5, 'graphite', .2), box(1, 22.5, 6.06, 15, 31, 7.6, 'coque', .35), box(1.25, 22.75, 6.02, 14.75, 30.75, 6.2, 'verre_noir', .02), box(1.6, 23, 7.4, 14.4, 30.5, 8.4, 'peint', .4), box(5, 30.9, 6.5, 11, 32, 7.5, 'led_v', .3)]
asset('caisse_auto', ca, 512, ('sol',), neutre((8, 16, 7), 40))
bd = [box(2, 0, 3, 14, 14, 13, 'peint', .3), box(2.6, 1, 2.85, 13.4, 12.6, 3.2, 'peint_g', .15), box(3.2, 7, 2.7, 12.8, 9.4, 3, 'inox', .12), box(4, 7.8, 2.62, 12, 8.4, 2.8, 'trou', 0), cyl((12.4, 11.4, 2.85), .4, .2, 'inox', FRONT, 14, .05)]
bd += [Part([(x, y, z) for x in (1.5, 14.5) for y, z in ((14, 13), (14, .9), (14.6, .4), (15.4, .8), (16.4, 3), (16.4, 13))], [tuple(range(6)), tuple(range(11, 5, -1))] + [(i, 6 + i, 6 + (i + 1) % 6, (i + 1) % 6) for i in range(6)], 'inox', 20)]
kb = decal((11.6, 14.86, .62 + .1), (7.2, 14.86, .62 + .1), (7.2, 16.3, 2.86), (11.6, 16.3, 2.86), img('clavier_dab'))
kb.v = [(x, y + .1, z) for x, y, z in ((11.6, 15.0, 1.1), (7.2, 15.0, 1.1), (7.2, 16.0, 2.75), (11.6, 16.0, 2.75))]
bd += G('i_clavier_dab', kb) + [box(2.6, 14.95, 1.0, 6.2, 15.6, 2.4, 'coque', .1), box(3, 15.5, 1.5, 5.8, 15.75, 1.75, 'led_v', 0)]
bd += [box(2, 16, 3, 14, 30, 13, 'peint', .3), box(2.7, 17.2, 2.8, 13.3, 26.2, 3.2, 'coque', .2)] + devant('ecran_dab', 3.2, 17.7, 12.8, 25.7, 2.78) + [box(2, 26.8, 2.5, 14, 30, 13, 'bleu_p', .25)] + devant('bandeau_dab', 2.6, 27.4, 13.4, 29.4, 2.47)
bd += [box(2, 30, 2, 14, 32, 13, 'peint', .4), box(2.6, 29.85, 2.3, 13.4, 30.05, 3.2, 'led_b', 0), lathe((8, 31, 2.05), FRONT, [(.55, 0), (.55, .12), (0, .3)], 'verre_noir', 16)]
asset('borne_dab', bd, 512, ('sol', 'mur'), neutre((8, 16, 8), 40))
di = [box(0, 0, .6, 16, 16, 16, 'anthracite', .25), box(.5, .5, .25, 15.5, 15.5, .9, 'peint_g', .2), box(.8, 12.6, .05, 15.2, 15.2, .5, 'bleu_p', .12)] + devant('bandeau_retrait', 1.4, 12.95, 14.6, 14.95, .03) + [box(1.2, 6, 0.02, 10.4, 12, .5, 'coque', .15)] + devant('ecran_dab', 1.6, 6.3, 10, 11.7, 0) + [box(11, 9.4, .05, 14.9, 11.8, .5, 'coque', .12), box(11.5, 10.4, -.02, 14.4, 10.75, .2, 'trou', 0), box(11.5, 11.2, 0, 14.4, 11.4, .1, 'led_v', 0)]
di += [box(1.2, 1, .1, 7.2, 5.4, .5, 'coque', .12)] + devant('clavier_dab', 1.5, 1.25, 6.9, 5.15, .08) + [box(8, 2, .05, 14.9, 5, .5, 'inox', .15), box(8.6, 2.9, -.02, 14.3, 3.9, .3, 'trou', .03), box(11, 6.6, .1, 14.9, 8.8, .5, 'coque', .1), cyl((12.95, 7.7, .1), .7, .15, 'inox', FRONT, 20, .04)] + ailettes(15.95, 3, 4, 16.0, 12, 12, 9, 'coque', 'y', .3) + ailettes(0, 3, 4, .05, 12, 12, 9, 'coque', 'y', .3)
asset('distributeur', di, 512, (), neutre((8, 8, 8), 26))
mo = [box(2, 1, 4.04, 14, 14, 12, 'anthracite', .35), box(2.4, 1.4, 4.0, 13.6, 13.7, 4.3, 'coque', .1), box(1.4, 0, 3.5, 14.6, 1.1, 12.6, 'graphite', .2), box(1.5, 14, 3.6, 14.5, 15, 12.4, 'graphite', .3), box(4, 15, 5, 12, 15.1, 11, 'peint_g', .05)] + [box(x, 1.6, 3.92, x + .2, 13.5, 4.1, 'led_v', 0) for x in (2.1, 13.7)]
asset('monnayeur', mo, 256, ('sol',), neutre((8, 7.5, 8), 23))
po = []
for x0, x1 in ((0, 2), (14, 16)):
    xm = (x0 + x1) / 2
    po += [box(x0, 0, 5.1, x1, 1, 10.9, 'graphite', .25), box(x0 + .1, .9, 6.5, x1 - .1, 16, 9.5, 'verre_c', .3), box(x0 + .02, 1, 6.3, x1 - .02, 15.8, 6.75, 'inox', .12), box(x0 + .02, 1, 9.25, x1 - .02, 15.8, 9.7, 'inox', .12), box(x0, 15.4, 6.1, x1, 16.1, 9.9, 'coque', .25)]
    po += [box(xm - .92, 4 + i * 4, 6.75, xm + .92, 4.3 + i * 4, 9.25, 'inox', .05) for i in range(3)]
asset('portique_antivol', po, 256, ('sol',), neutre((8, 8, 8), 25))

# ------------------------------------------------------------------ rayons, d'un bloc à l'autre
LR = [(-1, 0, 0), (1, 0, 0)]
def tab(x0, x1, y, z0=2, z1=15, m='chene_h', regl='blanc', e=1):
    return [box(x0, y, z0, x1, y + e, z1, m, 0), box(x0, y + .15, z0 - .2, x1, y + e + .2, z0 + .02, regl, 0)]


def et_corps(x0, x1):
    return [box(x0, 1, 15.2, x1, 15, 16, 'chene', 0), box(x0, 15, 2, x1, 16, 15.9, 'chene_h', 0)] + tab(x0, x1, 0) + tab(x0, x1, 7.5)


joue = lambda x0, x1: [box(x0, 0, 1.95, x1, 16, 16, 'chene', .06)]
asset('etagere', et_corps(1, 15), 256, ('sol',), False)
asset('etagere_complet', et_corps(1, 15) + joue(0, 1) + joue(15, 16), 256, ('sol',), neutre((8, 8, 9), 25))
for n, x in (('gauche', 0), ('droite', 15)):
    asset('etagere_' + n, joue(x, x + 1), 128, ('sol',), False)
    asset('etagere_raccord_' + n, et_corps(x, x + 1), 64, ('sol',), False)
def go_corps(x0, x1, bout=0):
    o = [box(x0, 1, 14.6, x1, 15, 15.4, 'peint', 0), box(x0, 0, 2, x1, 1, 16, 'blanc', 0)] + tab(x0, x1, 5, 2, 14.6, 'blanc', 'peint_g') + tab(x0, x1, 10, 2, 14.6, 'blanc', 'peint_g') + [box(x0, .1, 1.8, x1, 1.2, 2.02, 'peint_g', 0)]
    return o


perfo = lambda x0, x1: [box(x, y, 14.52, x + .35, y + 1.1, 14.62, 'coque', 0) for x in np.arange(x0 + .8, x1 - .5, 2.1) for y in (2.4, 7.4, 12.4)]
mont = lambda x0, x1: [box(x0, 0, 13, x1, 16, 16, 'peint_g', .06), box(x0 + .3, 1.5, 12.94, x1 - .3, 14.5, 13.05, 'coque', 0)]
fro = [box(0, 15, 12, 16, 16, 16, 'peint', 0), box(0, 15.1, 11.9, 16, 15.9, 12.05, 'rouge_v', 0)]
asset('gondole', go_corps(0, 16)[:2] + go_corps(1, 15)[2:] + perfo(1, 15) + fro, 256, ('sol',), False)
asset('gondole_complet', go_corps(0, 16)[:2] + go_corps(1, 15)[2:] + perfo(1, 15) + fro + mont(0, 1) + mont(15, 16), 256, ('sol',), neutre((8, 8, 9), 25))
for n, x in (('gauche', 0), ('droite', 15)):
    asset('gondole_' + n, mont(x, x + 1), 128, ('sol',), False)
    asset('gondole_raccord_' + n, go_corps(x, x + 1)[:1] + go_corps(x, x + 1)[2:], 64, ('sol',), False)
rm = [box(0, 0, 14.1, 1.5, 16, 15, 'peint_g', .06), box(14.5, 0, 14.1, 16, 16, 15, 'peint_g', .06), box(1.4, 1, 14.4, 14.6, 15, 14.9, 'peint', 0), box(1.5, 14, 14, 14.5, 15, 15, 'emaille_vert', .1)] + [box(x + .45, 1.2, 14.02, x + 1.05, 14.8, 14.15, 'coque', 0) for x in (0, 14.5)]
for y in (0, 5, 10):
    rm += tab(0, 16, y, 2, 14.2, 'chene_h', 'emaille_vert') + [Part([(x, a, b) for x in (x0, x0 + .4) for a, b in ((y + .02, 14.2), (y + .02, 3), (y - (1.4 if y else 0) + .0, 14.2))], [(0, 1, 2), (5, 4, 3), (0, 3, 4, 1), (1, 4, 5, 2), (2, 5, 3, 0)], 'peint_g', 10) for x0 in (.5, 15.1) if y]
asset('rayonnage_mural', rm, 256, ('mur', 'sol'), neutre((8, 8, 9), 25), suite=LR)
def pt_corps(x0, x1):
    return [tube([(x0, 22.4, 8), (x1, 22.4, 8)], .42, 'chrome', 14, caps=(False, False)), box(x0, 1, 2.6, x1, 1.9, 13, 'noyer_h', 0), box(x0, 1.05, 1.8, x1, 2.2, 2.7, 'graphite', 0), box(x0, 22.8, 1.8, x1, 23.8, 9, 'graphite', 0)]


pt_mont = lambda x0, x1: [box(x0 + .1, 0, 7.1, x1 - .1, 24, 8.9, 'graphite', .15), box(x0 + .02, 0, 2, x1 - .02, 1, 14, 'graphite', .2)]
asset('portant', pt_corps(0, 16), 256, ('sol',), False)
asset('portant_complet', pt_corps(0, 16) + pt_mont(0, 1) + pt_mont(15, 16), 256, ('sol',), neutre((8, 12, 8), 33))
for n, x in (('gauche', 0), ('droite', 15)):
    asset('portant_' + n, pt_mont(x, x + 1), 128, ('sol',), False)
    asset('portant_raccord_' + n, pt_corps(x, x + 1)[1:], 64, ('sol',), False)
el = [box(x, 0, z, x + 1, h, z + 1, 'chene', .12) for x in (.5, 14.5) for z, h in ((1, 13), (14, 14))] + [box(x, y, 2, x + 1, y + 1, 14, 'chene', .1) for x in (.5, 14.5) for y in (2, 8)] + [box(1.4, 2, 1.5, 14.6, 3, 2.5, 'chene', .1), box(1.4, 8, 14, 14.6, 9, 15, 'chene', .1)]
def cagette(y, z0, z1, zf):
    o = [box(1.5, y, z0, 14.5, y + .9, z1, 'chene_h', .05)] + [box(1.5, y + 1.1 + k * 1.15, z, 14.5, y + 2.0 + k * 1.15, z + .5, 'chene', .08) for k in range(3) for z in (z0 + .1, z1 - .6)]
    o += [box(x, y + .9, z0 + .4, x + .45, y + 4, z1 - .4, 'chene', .06) for x in (1.5, 14.05)] + [box(x, y + .9, z0 + .4, x + .4, y + 3, z1 - .4, 'chene', .05) for x in (5.65, 9.95)]
    return o


el += cagette(3, 2, 7.8, 2.1) + cagette(9, 8.5, 14, 8.6) + [box(1.6, 4.4, 1.5, 14.4, 7.3, 1.85, 'ardoise', .08), box(1.6, 10.4, 8.0, 14.4, 13.3, 8.35, 'ardoise', .08)]
asset('etal', el, 256, ('sol',), neutre((8, 7, 8), 23))


def frigo_(ouvert):
    o = [box(0, 0, 15, 16, 32, 16, 'blanc', .1), box(0, 0, 1, 1, 32, 15.1, 'blanc', .15), box(15, 0, 1, 16, 32, 15.1, 'blanc', .15), box(.5, 30.5, 1, 15.5, 32, 15.1, 'blanc', .1), box(.5, 0, 1, 15.5, 1.5, 15.1, 'peint_g', .1), box(1, 1.5, 14.8, 15, 30.5, 15.02, 'plastique', 0), box(1.4, 30.7, .7, 14.6, 31.9, 1.2, 'bleu_p', .1)] + devant('bandeau_frigo', 1.8, 30.75, 14.2, 31.85, .68)
    o += ailettes(2, .3, .9, 14, 1.3, 1.1, 4, 'coque', 'y', .14)
    for y in (8.5, 16, 23.5):
        o += [box(1, y + .28, 2, 15, y + .5, 15, 'verre_c', 0), box(1, y - .05, 1.9, 15, y + .5, 2.15, 'inox', .04)] + [tube([(x, y + .2, 2.2), (x, y + .2, 14.8)], .1, 'inox', 6) for x in np.arange(2.4, 14.5, 1.6)]
    return o + [box(1.02, 2, 2.2, 1.25, 30, 2.5, 'led_b', 0), box(14.75, 2, 2.2, 14.98, 30, 2.5, 'led_b', 0)]


def cadre_porte(f):
    """Cadre de porte décrit fermé, puis placé par f(x, y, z)."""
    P = [box(1, 1.5, .5, 2, 30.5, 1, 'coque', .08), box(14, 1.5, .5, 15, 30.5, 1, 'coque', .08), box(1, 1.5, .5, 15, 2.5, 1, 'coque', .08), box(1, 29.5, .5, 15, 30.5, 1, 'coque', .08), tube([(13.6, 10, .6), (13.6, 10.2, -.1), (13.6, 21.8, -.1), (13.6, 22, .6)], .25, 'inox', 10)]
    return [Part([f(*v) for v in p.v], p.f, p.mat, p.smooth) for p in P]


asset('frigo', frigo_(False) + cadre_porte(lambda x, y, z: (x, y, z)), 512, ('sol', 'mur'), neutre((8, 16, 8), 40), glass=pane((14, 2.5, .75), (2, 2.5, .75), (2, 29.5, .75), (14, 29.5, .75)))
asset('frigo_ouvert', frigo_(True) + cadre_porte(lambda x, y, z: (z, y, .5 + 1 - x)), 512, ('sol', 'mur'), False, glass=pane((.75, 2.5, -.5), (.75, 2.5, -12.5), (.75, 29.5, -12.5), (.75, 29.5, -.5)))
# cintre dessiné par ShelfRenderer, autour de l'origine
asset('cintre', G('m_cintre', tube(arc((0, 6.55, 0), .42, -60, 200, ((1, 0, 0), (0, 1, 0)), 12) + [(-.05, 6.0, 0), (0, 5.6, 0)], .09, 'chrome', 8), *[tube([(0, 5.75, 0), (s * 1.6, 5.5, 0), (s * 3.6, 4.85, 0), (s * 4.5, 4.35, 0)], .26, 'noyer', 10, radii=[.3, .28, .24, .2]) for s in (-1, 1)], tube([(-4.2, 4.4, 0), (4.2, 4.4, 0)], .12, 'noyer', 8)), 128, (), False, neutre=True)

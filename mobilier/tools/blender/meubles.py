# Meubles. Cotes en pixels (16 = 1 bloc), face avant au nord (-z), mur au sud (z = 16).
# Groupes : 'teinte' = partie que le rouleau ou un colorant recolore ; 'porte', 'porte2', 'tiroir', 'tiroir2', 'tiroir3' = pièces mobiles
# (suffixe '_t' : la partie teintée de cette pièce).
UP, DOWN, FRONT, BACK = (0, 1, 0), (0, -1, 0), (0, 0, -1), (0, 0, 1)
T = lambda *p: group(list(p), 'teinte')
G = lambda n, *p: group(list(p), n)


def pied(x, z, h, m='noyer', r=0.7):
    return lathe((x, 0, z), UP, [(0, 0), (r * 0.6, 0), (r, h), (0, h)], m, 14, 40)


def quatre(x0, z0, x1, z1, h, m='noyer', r=0.7):
    return [pied(x, z, h, m, r) for x in (x0, x1) for z in (z0, z1)]


def poignee(x0, x1, y, z, m='laiton', vert=False):
    a, b = ((x0, y, z), (x1, y, z)) if not vert else ((x0, y, z), (x0, x1, z))
    a, b = np.array(a, float), np.array(b, float)
    o = np.array((0, 0, -0.75))
    return [tube([a, a + o, b + o, b], 0.2, m, 8)]


def coussin(x0, y0, z0, x1, y1, z1, m='velours', b=0.9):
    return box(x0, y0, z0, x1, y1, z1, m, b)


def caisse(x0, y0, z0, x1, y1, z1, m, e=0.7, fond=True, haut=True):
    """Meuble creux ouvert devant."""
    o = [box(x0, y0, z0, x0 + e, y1, z1, m, 0.08), box(x1 - e, y0, z0, x1, y1, z1, m, 0.08), box(x0, y0, z0, x1, y0 + e, z1, m, 0.08), box(x0, y0, z1 - e, x1, y1, z1, m, 0.05)]
    return o + ([box(x0, y1 - e, z0, x1, y1, z1, m, 0.08)] if haut else [])


def tiroir(n, x0, y0, x1, y1, z, prof=11, m='peint', h='laiton', corps='chene'):
    e = 0.4
    c = [box(x0 + .5, y0 + .5, z + .8, x0 + .5 + e, y1 - 1, z + prof, corps, .04), box(x1 - .5 - e, y0 + .5, z + .8, x1 - .5, y1 - 1, z + prof, corps, .04), box(x0 + .5, y0 + .5, z + .8, x1 - .5, y0 + .5 + e, z + prof, corps, .04), box(x0 + .5, y0 + .5, z + prof - e, x1 - .5, y1 - 1, z + prof, corps, .04)]
    mx = (x0 + x1) / 2
    return G(n, *c, *poignee(mx - 1.8, mx + 1.8, (y0 + y1) / 2, z)) + G(n + '_t', box(x0, y0, z, x1, y1, z + .8, m, .15))


def vantail(n, x0, y0, x1, y1, z, px, m='peint', h='laiton', cadre=True):
    p = [box(x0, y0, z, x1, y1, z + .8, m, .12)]
    if cadre:
        p += [box(x0 + .1, y0 + .1, z - .18, x0 + 1.5, y1 - .1, z + .1, m, .08), box(x1 - 1.5, y0 + .1, z - .18, x1 - .1, y1 - .1, z + .1, m, .08), box(x0 + 1.4, y0 + .1, z - .18, x1 - 1.4, y0 + 1.5, z + .1, m, .08), box(x0 + 1.4, y1 - 1.5, z - .18, x1 - 1.4, y1 - .1, z + .1, m, .08)]
    c = (y0 + y1) / 2
    return G(n + '_t', *p) + G(n, *poignee(px, c + 1.6, c - 1.6, z - .15, h, True))


def decale(parts, dx):
    o = []
    for p in parts:
        q = move(p, dx)
        q.group = getattr(p, 'group', '')
        o.append(q)
    return o


V1 = {'c': (8, 8, 8), 'span': 25}
V2 = {'c': (8, 15, 8), 'span': 40, 'pitch': 18}
VL = {'c': (8, 8, 0), 'span': 48, 'pitch': 32, 'yaw': 40}
VB = {'c': (8, 5, 8), 'span': 22}
plan = lambda y0=14.4, m='marbre': box(0, y0, 0.2, 16, 16, 16, m, .15)
socle = lambda: box(0.3, 0, 2.4, 15.7, 1.6, 15.8, 'noir_mat', .05)

# ================================================================== cuisine
base = [socle()] + caisse(0, 1.6, 1.6, 16, 14.4, 16, 'blanc_mat')
asset('cuisine_placard', base + [plan(), box(.7, 7.6, 3, 15.3, 8.1, 15.3, 'blanc_mat', .05)] + vantail('porte', .15, 1.8, 7.92, 14.2, .8, 6.9) + vantail('porte2', 8.08, 1.8, 15.85, 14.2, .8, 9.1), 256, view=V1)
asset('cuisine_tiroirs', base + [plan()] + tiroir('tiroir', .15, 10.3, 15.85, 14.2, .8) + tiroir('tiroir2', .15, 6.1, 15.85, 10.15, .8) + tiroir('tiroir3', .15, 1.8, 15.85, 5.95, .8), 256, view=V1)
asset('cuisine_haut', caisse(0, 1, 7, 16, 16, 16, 'blanc_mat') + [box(.7, 8, 7.8, 15.3, 8.5, 15.3, 'blanc_mat', .05)] + vantail('porte', .15, 1.1, 7.92, 15.9, 6.2, 6.9) + vantail('porte2', 8.08, 1.1, 15.85, 15.9, 6.2, 9.1), 256, view=V1)


def robinet(x, y, z, m='chrome', k=1.0):
    return [lathe((x, y, z), UP, [(0, 0), (1.0 * k, 0), (1.0 * k, .3), (.6 * k, .6), (.5 * k, 1.2), (0, 1.2)], m, 20), tube(bezier((x, y + 1, z), (x, y + 7 * k, z), (x, y + 7 * k, z - 5 * k), (x, y + 3.6 * k, z - 5 * k), 18), .38 * k, m, 12), tube([(x + .5 * k, y + .9, z), (x + 2 * k, y + 1.7, z)], .22 * k, m, 8)]


asset('cuisine_evier', base + [ring_plate(square(8, 8.1, 7.98, .3, 8), square(8, 7.4, 5, .9, 8), 0, 1.6, 'marbre', .1)][:0]
      + [box(0, 14.4, .2, 16, 16, 2.6, 'marbre', .1), box(0, 14.4, 12.2, 16, 16, 16, 'marbre', .1), box(0, 14.4, 2.6, 2.4, 16, 12.2, 'marbre', .05), box(13.6, 14.4, 2.6, 16, 16, 12.2, 'marbre', .05)]
      + [box(2.2, 10.4, 2.4, 13.8, 10.9, 12.4, 'inox', .1), box(2.2, 10.4, 2.4, 2.7, 16.15, 12.4, 'inox', .08), box(13.3, 10.4, 2.4, 13.8, 16.15, 12.4, 'inox', .08), box(2.2, 10.4, 2.4, 13.8, 16.15, 2.9, 'inox', .08), box(2.2, 10.4, 11.9, 13.8, 16.15, 12.4, 'inox', .08), lathe((8, 10.9, 7.4), UP, [(0, 0), (.9, 0), (.9, .1), (0, .12)], 'noir', 18)]
      + robinet(8, 16, 13.8) + vantail('porte', .15, 1.8, 7.92, 14.2, .8, 6.9) + vantail('porte2', 8.08, 1.8, 15.85, 14.2, .8, 9.1), 256, view={'c': (8, 10, 8), 'span': 28})
foyers = [G('glow', tube(arc((x, 16.13, z), r, 0, 360, ((1, 0, 0), (0, 0, 1)), 28)[:-1], .1, 'rouge', 5)) for x, z, r in ((4.4, 4.8, 2.5), (11.6, 4.8, 2), (4.4, 11.3, 2), (11.6, 11.3, 2.5))]
asset('cuisine_plaque', base + [plan()] + [box(.8, 15.9, 1.2, 15.2, 16.12, 14.8, 'verre_noir', .05)] + sum(foyers, []) + tiroir('tiroir', .15, 9.1, 15.85, 14.2, .8) + tiroir('tiroir2', .15, 1.8, 15.85, 8.95, .8), 256, view=V1, lit=6.0)
asset('cuisine_four', [socle(), plan()] + caisse(0, 1.6, 1.6, 16, 14.4, 16, 'noir_mat') + [box(.2, 11.9, .8, 15.8, 14.2, 1.8, 'inox', .1), box(5.5, 12.4, .72, 10.5, 13.7, .9, 'verre_noir', .03)] + [lathe((x, 13.05, .8), FRONT, [(.8, 0), (.75, .7), (0, .75)], 'noir', 18) for x in (2.6, 13.4)]
      + [tube([(1, y, z), (15, y, z)], .1, 'chrome', 6) for y in (6.5,) for z in range(3, 15, 2)] + G('glow', tube([(2, 13.6, 12), (14, 13.6, 12)], .3, 'orange', 8))
      + G('porte', box(.2, 1.9, .8, 15.8, 11.6, 1.8, 'inox', .12), box(2, 3.2, .7, 14, 9.4, 1.0, 'verre_noir', .06), tube([(2, 10.5, .8), (2, 10.5, -.5), (14, 10.5, -.5), (14, 10.5, .8)], .28, 'chrome', 10)), 256, view=V1, lit=5.0)
asset('cuisine_hotte', [box(0.4, 0, 5, 15.6, 1.4, 16, 'inox', .15), loft(8, 10.5, [(7.6, 5.5, 1.4), (3, 2.8, 6.5)] if False else [], 'inox') if False else box(3.5, 1.4, 8.4, 12.5, 4, 16, 'inox', .2), box(5, 4, 10, 11, 16, 16, 'inox', .15), box(1.4, -.1, 6, 14.6, .1, 15, 'plastique_gris', .02)] + G('glow', lathe((4, 0, 8), DOWN, [(.9, 0), (.8, .15), (0, .2)], 'opale', 16), lathe((12, 0, 8), DOWN, [(.9, 0), (.8, .15), (0, .2)], 'opale', 16)), 256, view=V1, lit=3.0)
frigo = [box(.4, 0, 3, 15.6, 1, 15.6, 'noir_mat', .05)] + caisse(0, 1, 2.6, 16, 31.6, 16, 'plastique', 1.0) + [box(1, y, 4, 15, y + .25, 15, 'verre_ampoule', .02) for y in (17.5, 22, 26.5)] + [box(1, 11.4, 3, 15, 12.4, 15, 'plastique', .05), box(1.6, 5.5, 4, 14.4, 5.8, 15, 'plastique', .02)]
asset('frigo', frigo + G('porte_t', box(.1, 12, 1, 15.9, 31.6, 2.6, 'peint', .3)) + G('porte', tube([(2, 15, 1), (2, 15, .1), (2, 26, .1), (2, 26, 1)], .3, 'chrome', 10), box(1.4, 14, 2.5, 14.6, 15, 4, 'plastique', .1), box(1.4, 20, 2.5, 14.6, 21, 4, 'plastique', .1)) + G('porte2_t', box(.1, 1.1, 1, 15.9, 11.8, 2.6, 'peint', .3)) + G('porte2', tube([(2, 4, 1), (2, 4, .1), (2, 10, .1), (2, 10, 1)], .3, 'chrome', 10)), 512, ('mur', 'sol'), V2)
epices = []
for i, m in enumerate(('rouge', 'jaune', 'livre_v', 'osier', 'terracotta', 'papier')):
    x = 2.2 + i * 2.3
    epices += [lathe((x, 5, 13), UP, [(0, 0), (.85, 0), (.85, 2), (.6, 2.3)], m, 14), lathe((x, 7.3, 13), UP, [(.7, 0), (.7, .8), (0, .85)], 'noyer', 14)]
asset('etagere_epices', [box(.5, 4.2, 10.5, 15.5, 5, 16, 'chene_h', .1), box(.5, 10.6, 10.5, 15.5, 11.4, 16, 'chene_h', .1)] + [tube([(x, 4.4, 15.4), (x, 11.2, 15.4)], .2, 'noir', 8) for x in (1.2, 14.8)] + epices + [lathe((x, 11.4, 13), UP, [(0, 0), (1.3, 0), (1.5, 1.5), (1.4, 2), (0, 1.8)], 'ceramique', 20) for x in (4, 8, 12)], 256, view=V1)
asset('table', [box(-.0, 14.4, 0, 16, 15.6, 16, 'chene_h', .2)] + [box(1, 13, 1, 15, 14.4, 15, 'noyer_h', .1)] + quatre(2.2, 2.2, 13.8, 13.8, 13.4, 'noyer', 1.0), 256, ('sol',), V1)
asset('chaise', quatre(3, 3, 13, 13, 8, 'noyer', .7) + T(coussin(2.4, 7.8, 2.2, 13.6, 9.8, 13.6)) + [tube([(x, 8, 13.2), (x, 19.5, 14.6)], .6, 'noyer', 12) for x in (3.2, 12.8)] + T(coussin(2.8, 13, 13, 13.2, 19.8, 14.8, b=.7)), 256, ('sol',), {'c': (8, 9.5, 8), 'span': 27})

# ================================================================== salle de bain
asset('lavabo', [box(1, 2, 3.4, 15, 9.8, 16, 'chene_h', .15)] + [box(0, 11, 2.6, 16, 14.4, 4, 'ceramique', .5), box(0, 11, 13, 16, 14.4, 16, 'ceramique', .3), box(0, 11, 2.6, 2, 14.4, 16, 'ceramique', .4), box(14, 11, 2.6, 16, 14.4, 16, 'ceramique', .4), box(.4, 9.8, 3, 15.6, 11.6, 16, 'ceramique', .3), lathe((8, 11.6, 8.4), UP, [(0, 0), (.8, 0), (.8, .12), (0, .14)], 'chrome', 18)] + robinet(8, 14.4, 14.4, k=.7) + tiroir('tiroir', 1, 2.1, 15, 9.7, 2.6), 256, view={'c': (8, 9, 9), 'span': 25})
def bain():
    o = [slab(.2, -15.8, 15.8, 15.8, 0, 9.6, 'ceramique', 3.0, .5), slab(-.1, -16, 16, 16, 9.4, 10.6, 'ceramique', 3.2, .4, top=False)]
    r = [loft(8, 0, [], 'ceramique')] if False else []
    bord = [box(0, 9.6, -16, 2, 11, 16, 'ceramique', .5), box(14, 9.6, -16, 16, 11, 16, 'ceramique', .5), box(1, 9.6, -16, 15, 11, -13.6, 'ceramique', .5), box(1, 9.6, 13.4, 15, 11, 16, 'ceramique', .5)]
    return o[:1] + bord + [box(2, 9.6, -13.6, 14, 9.9, 13.4, 'eau', .02)] + robinet(8, 11, 14.9, k=.8)
asset('baignoire', bain(), 256, ('sol',), VL)
asset('douche', [box(0, 0, 0, 16, 1.4, 16, 'ceramique', .3), lathe((8, 1.4, 8), UP, [(0, 0), (1, 0), (1, .1), (0, .12)], 'chrome', 20), tube([(8, 14, 15.2), (8, 30, 15.2), (8, 31, 14), (8, 31, 9)], .35, 'chrome', 12), lathe((8, 30.6, 8.4), DOWN, [(0, -.4), (.6, -.3), (3, .1), (3, .5), (0, .5)], 'chrome', 32), box(5.6, 15.4, 14.6, 10.4, 16.8, 16, 'chrome', .3)] + [box(x, 1.4, 0, x + .5, 30, .5, 'alu', .05) for x in (0, 15.5)] + [box(0, 29.6, 0, 16, 30.2, .5, 'alu', .05)], 256, ('mur', 'sol'), V2,
      glass=pane((15.5, 1.4, .25), (.5, 1.4, .25), (.5, 29.6, .25), (15.5, 29.6, .25)))
asset('miroir', [box(1, 0, 15, 15, 16, 16, 'noyer', .25), box(1.9, .9, 14.86, 14.1, 15.1, 15.1, 'miroir', .05)], 256, view=V1)
asset('armoire_toilette', caisse(1, 1, 10.6, 15, 15, 16, 'blanc_mat') + [box(1.7, 7.6, 11, 14.3, 7.9, 15.3, 'verre_ampoule', .02)] + G('porte', box(1, 1, 9.8, 15, 15, 10.6, 'alu', .1), box(1.6, 1.6, 9.66, 14.4, 14.4, 9.9, 'miroir', .05)), 256, view=V1)
asset('porte_serviette', [tube([(1.5, 12, 16), (1.5, 12, 13.4), (14.5, 12, 13.4), (14.5, 12, 16)], .32, 'chrome', 12)] + T(box(3.4, 3, 12.6, 12.6, 12.6, 13.1, 'drap', .2), box(3.4, 5, 13.7, 12.6, 12.6, 14.2, 'drap', .2), box(3.4, 12.2, 12.7, 12.6, 12.9, 14.1, 'drap', .3)), 256, view=V1)
asset('panier_linge', [lathe((8, 0, 8), UP, [(0, 0), (4.6, 0), (5.6, 12), (5.9, 12.2), (5.6, 12.6), (5, 12.4), (4.2, 2), (0, 2)], 'osier', 32)] + T(coussin(4, 10.5, 4.4, 9.5, 13.4, 9, 'drap'), coussin(7, 10.2, 7, 12, 12.9, 11.6, 'drap')), 256, ('sol',), VB)
asset('lave_linge', [box(.3, 0, 1.6, 15.7, 16, 15.8, 'email', .3), box(.8, 13, 1.45, 15.2, 15.4, 1.7, 'plastique_gris', .05), box(9.6, 13.5, 1.36, 14.4, 14.9, 1.5, 'verre_noir', .03), lathe((5.6, 14.2, 1.5), FRONT, [(.95, 0), (.85, .7), (0, .75)], 'chrome', 20), lathe((8, 7, 1.7), FRONT, [(4.4, 0), (4.4, .3), (3.7, .5), (3.6, .2)], 'chrome', 36), lathe((8, 7, 1.7), BACK, [(3.7, 0), (3.6, 6), (0, 6)], 'inox', 28)]
      + G('porte', lathe((8, 7, 1.5), FRONT, [(3.6, 0), (3.6, .4), (3, .7), (0, 1.0)], 'verre_noir', 32), box(3.9, 6.2, .4, 4.7, 7.8, 1.2, 'chrome', .15)), 256, view=V1)

# ================================================================== chambre
def lit(w, m='noyer'):
    a, b = 8 - w / 2, 8 + w / 2
    o = [box(a, 2.4, -15, b, 5, 15, m, .3), box(a, 0, 14, b, 15.5, 16, m, .4), box(a, 1, -16, b, 6.4, -14.8, m, .3)] + [pied(x, z, 3, m, .9) for x in (a + 1.2, b - 1.2) for z in (-14.6, 13)]
    o += [coussin(a + .6, 5, -14.6, b - .6, 8.4, 14, 'drap', .9)]
    n = 1 if w < 20 else 2
    pw = (w - 2) / n
    for i in range(n):
        o.append(coussin(a + 1.4 + i * pw, 8.2, 7.6, a + .6 + (i + 1) * pw, 10.6, 13.6, 'drap', 1.1))
    c = [coussin(a + .1, 5.4, -14.9, b - .1, 9.3, 5.4, 'velours', 1.0), coussin(a, 8.6, 3.2, b, 9.9, 6.6, 'velours', .6)]
    return o + T(*c)
asset('lit_simple', lit(15.4), 512, ('sol',), VL)
asset('lit_double', decale(lit(30), 8), 512, ('sol',), {**VL, 'c': (16, 8, 0), 'span': 58})
asset('chevet', quatre(3, 4, 13, 14.4, 4, 'noyer', .6) + caisse(1.6, 4, 3, 14.4, 13, 15.4, 'noyer') + [box(1.2, 12.6, 2, 14.8, 13.6, 15.8, 'noyer_h', .2)] + tiroir('tiroir', 1.8, 8.5, 14.2, 12.5, 2.2) + tiroir('tiroir2', 1.8, 4.3, 14.2, 8.35, 2.2), 256, ('mur', 'sol'), VB)
asset('commode', quatre(1.6, 3.6, 14.4, 14.6, 2.4, 'noyer', .6) + caisse(.2, 2, 2.4, 15.8, 15, 15.8, 'noyer') + [box(0, 14.8, 1.4, 16, 16, 16, 'noyer_h', .15)] + tiroir('tiroir', .4, 10.8, 15.6, 14.7, 1.6) + tiroir('tiroir2', .4, 6.6, 15.6, 10.65, 1.6) + tiroir('tiroir3', .4, 2.2, 15.6, 6.45, 1.6), 256, view=V1)
asset('armoire', [box(.3, 0, 2.6, 15.7, 1.4, 15.8, 'noyer_h', .1)] + caisse(0, 1.4, 2, 16, 31.6, 16, 'noyer') + [box(.7, 21, 3, 15.3, 21.6, 15.3, 'noyer_h', .05), tube([(.7, 20, 9), (15.3, 20, 9)], .3, 'chrome', 10)] + [coussin(x, 7, 5, x + 1.5, 19.4, 13, m, .4) for x, m in ((3, 'livre_b'), (5.4, 'rouge'), (7.6, 'papier'), (10, 'livre_v'))] + vantail('porte', .15, 1.6, 7.92, 31.4, 1.2, 6.9) + vantail('porte2', 8.08, 1.6, 15.85, 31.4, 1.2, 9.1), 512, ('mur', 'sol'), V2)

# ================================================================== salon
def canape(g, d):
    x0, x1 = (2.8 if g else 0), (13.2 if d else 16)
    o = [box(0, 1.6, 2.4, 16, 3.4, 15.6, 'noyer_h', .1)] + [pied(x, z, 1.8, 'noyer', .7) for x in ([1.4] if g else []) + ([14.6] if d else []) for z in (3.4, 14.4)]
    c = [box(0, 3.2, 2, 16, 5.4, 15.8, 'velours', .3 if g and d else .05), coussin(x0 + .1, 5.2, .8, x1 - .1, 8.8, 11.6, b=1.1), coussin(x0 + .1, 8.2, 9.8, x1 - .1, 16.4, 13.6, b=1.3), box(0, 5, 12.8, 16, 15, 15.9, 'velours', .5 if g and d else .05)]
    if g: c.append(coussin(0, 3.2, 1.4, 2.9, 11.6, 15.6, b=.9))
    if d: c.append(coussin(13.1, 3.2, 1.4, 16, 11.6, 15.6, b=.9))
    return o + T(*c)
VC = {'c': (8, 8, 8), 'span': 26}
asset('fauteuil', canape(True, True), 256, ('sol',), VC)
asset('canape_gauche', canape(False, True), 256, ('sol',), VC)
asset('canape_droite', canape(True, False), 256, ('sol',), VC)
asset('canape_milieu', canape(False, False), 256, ('sol',), VC, suite=True)
asset('pouf', T(slab(2.4, 2.4, 13.6, 13.6, 1, 8, 'velours', 3, 1.2)) + quatre(4, 4, 12, 12, 1.4, 'noyer', .6), 256, ('sol',), VB)
asset('table_basse', [box(0, 6.4, 1.6, 16, 7.4, 14.4, 'chene_h', .25), box(1.4, 2.6, 3, 14.6, 3.1, 13, 'chene_h', .1)] + [tube([(x, 0, z), (x, 6.6, z)], .4, 'noir_mat', 10) for x in (1.4, 14.6) for z in (3, 13)], 256, ('sol',), VB)
asset('meuble_tv', quatre(1.4, 5, 14.6, 14.4, 2.4, 'noyer', .55) + caisse(0, 2.2, 3.4, 16, 9.6, 15.8, 'chene') + vantail('porte', .15, 2.3, 7.92, 9.5, 2.6, 6.9, cadre=False) + vantail('porte2', 8.08, 2.3, 15.85, 9.5, 2.6, 9.1, cadre=False), 256, ('mur', 'sol'), VB)
import random
random.seed(5)
liv = []
for y in (1.4, 9.2, 17, 24.6):
    x = 1
    while x < 13.6:
        w, h = random.uniform(.7, 1.5), random.uniform(4.2, 6)
        liv.append(box(x, y, random.uniform(7.2, 8.2), x + w, y + h, 14.6, random.choice(('livre_v', 'livre_b', 'livre_r', 'papier', 'cuir', 'gris_bleu')), .1)); x += w + .04
asset('bibliotheque', caisse(0, 0, 6, 16, 32, 16, 'noyer') + [box(.7, y, 6.4, 15.3, y + .7, 15.4, 'noyer', .08) for y in (8.5, 16.3, 24)] + liv, 512, ('mur', 'sol'), V2)
asset('tapis', T(box(0, 0, 0, 16, .7, 16, 'velours', .1)), 128, ('sol',), VB, suite=True)


def feuilles(cx, cy, cz, n, r, h, seed):
    random.seed(seed); o = []
    for i in range(n):
        a = i * 2.4 + random.uniform(-.3, .3); k = random.uniform(.55, 1)
        u = np.array([math.cos(a), 0, math.sin(a)]); c = np.array([cx, cy, cz], float)
        p = bezier(c, c + (0, h * k * .8, 0), c + u * r * k * .7 + (0, h * k * 1.1, 0), c + u * r * k + (0, h * k * .75, 0), 7)
        s = np.cross(u, UP); v = []
        for j, q in enumerate(p):
            w = 1.25 * math.sin(math.pi * min(1, (j + .4) / (len(p) - .4))) + .06
            v += [tuple(np.array(q) - s * w), tuple(np.array(q) + (0, -.18, 0)), tuple(np.array(q) + s * w)]
        f = []
        for j in range(len(p) - 1):
            b = j * 3; f += [(b, b + 1, b + 4, b + 3), (b + 1, b + 2, b + 5, b + 4)]
        m = len(v); v2 = v + [(x, y - .06, z) for x, y, z in v]
        o.append(deux_faces(v, v2[m:], f, 'feuille'))
    return o
asset('plante', [lathe((8, 0, 8), UP, [(0, 0), (2.8, 0), (3.6, 5.6), (3.9, 5.8), (3.8, 6.4), (3.3, 6.4), (3.1, 5.4), (0, 5.4)], 'ceramique', 28), lathe((8, 5.3, 8), UP, [(0, -.3), (3.1, 0), (0, .3)], 'terre', 20)] + feuilles(8, 5.4, 8, 16, 8.6, 14, 3), 256, ('sol',), {'c': (8, 9.5, 8), 'span': 27})

# ================================================================== bureau
asset('bureau', [box(0, 13.6, 1, 16, 14.8, 16, 'chene_h', .15)] + [box(0, 0, 2, .9, 13.6, 15.6, 'noir_mat', .1)] + caisse(9, 0, 3.2, 16, 13.6, 15.6, 'noir_mat') + tiroir('tiroir', 9.1, 9, 15.9, 13.4, 2.4) + tiroir('tiroir2', 9.1, 4.6, 15.9, 8.85, 2.4) + tiroir('tiroir3', 9.1, .3, 15.9, 4.45, 2.4), 256, ('mur', 'sol'), V1)
rou = []
for k in range(5):
    a = 2 * math.pi * k / 5; e = (8 + 5.4 * math.cos(a), 1.6, 8 + 5.4 * math.sin(a))
    rou += [tube([(8, 2.4, 8), e], .5, 'noir_mat', 10), lathe((e[0], .8, e[2] - .5), BACK, [(0, 0), (.8, 0), (.8, 1), (0, 1)], 'noir', 14)]
asset('chaise_bureau', rou + [tube([(8, 2, 8), (8, 7.6, 8)], .6, 'chrome', 14)] + T(coussin(2.6, 7.4, 2.4, 13.4, 9.8, 13.2), coussin(3, 12, 13, 13, 22, 15, b=.9)) + [tube([(8, 8, 12), (8, 8, 15.6), (8, 16, 15.4)], .5, 'noir_mat', 10)] + [tube([(x, 8.4, 9), (x, 12.4, 9), (x, 12.4, 4.6)], .45, 'noir_mat', 10) for x in (1.8, 14.2)], 256, ('sol',), {'c': (8, 10.5, 8), 'span': 29})
asset('classeur', caisse(1.6, 0, 2.4, 14.4, 16, 15.8, 'gris_bleu') + tiroir('tiroir', 1.8, 10.8, 14.2, 15.8, 1.6, h='chrome', corps='gris_bleu') + tiroir('tiroir2', 1.8, 5.5, 14.2, 10.65, 1.6, corps='gris_bleu') + tiroir('tiroir3', 1.8, .2, 14.2, 5.35, 1.6, corps='gris_bleu'), 256, view=V1)
asset('etagere_murale', [box(0, 7, 8, 16, 8, 16, 'chene_h', .15)] + [tube([(x, 7, 9), (x, 4, 15.6), (x, 8, 15.6)], .25, 'noir_mat', 8) for x in (2, 14)] + [box(x, 8, 10, x + 1.1, 8 + h, 15, m, .1) for x, h, m in ((2, 5, 'livre_b'), (3.2, 5.6, 'livre_r'), (4.4, 4.7, 'papier'), (5.6, 5.3, 'livre_v'))] + [lathe((11.5, 8, 12), UP, [(0, 0), (1.3, 0), (1.7, 1.6), (.8, 3.4), (1, 4), (0, 3.6)], 'terracotta', 22)], 256, view=V1)
asset('corbeille', [lathe((8, 0, 8), UP, [(0, 0), (3.2, 0), (4.2, 9), (4.4, 9.1), (4.2, 9.4), (3.9, 9), (3, .6), (0, .6)], 'noir_mat', 28), coussin(5.6, 5, 6, 9, 8.2, 9, 'papier'), coussin(7.6, 5.4, 7.4, 10.6, 8.6, 10.4, 'papier')], 128, ('sol',), VB)

# ================================================================== garage
asset('etabli_garage', [box(0, 13.4, 1, 16, 15.6, 16, 'chene_h', .15)] + [box(x, 0, z, x + 1.6, 13.4, z + 1.6, 'rouge', .15) for x in (0, 14.4) for z in (1.6, 14)] + caisse(1.6, 8, 2.4, 14.4, 13.2, 15.4, 'rouge') + tiroir('tiroir', 1.7, 8.1, 14.3, 13.1, 1.6) + [box(1, 2.4, 2, 15, 3.2, 15.4, 'chene_h', .1), box(10.6, 15.6, 3, 14.4, 17.4, 6, 'fonte', .2), box(10.6, 17, 2, 14.4, 18.8, 3, 'fonte', .15), tube([(12.5, 16.6, 6), (12.5, 16.6, 8.6)], .4, 'chrome', 10), box(2, 3.2, 5, 7, 6.6, 12, 'plastique_gris', .3)], 256, ('mur', 'sol'), V1)
asset('servante', [lathe((x, .9, z - .5), BACK, [(0, 0), (.9, 0), (.9, 1), (0, 1)], 'caoutchouc', 16) for x in (2.4, 13.6) for z in (4, 13.6)] + caisse(1, 1.8, 2.6, 15, 15, 15.4, 'noir_mat') + [box(.8, 14.6, 2, 15.2, 15.6, 15.6, 'caoutchouc', .2), tube([(15, 13, 4), (16.2, 13, 4), (16.2, 13, 14), (15, 13, 14)], .3, 'chrome', 10)] + tiroir('tiroir', 1.2, 11.4, 14.8, 14.4, 1.8) + tiroir('tiroir2', 1.2, 7.4, 14.8, 11.25, 1.8) + tiroir('tiroir3', 1.2, 2, 14.8, 7.25, 1.8), 256, ('sol',), V1)
pn = []
for k in range(3):
    y = k * 4.6
    pn += [lathe((8, y, 8), UP, [(3.6, .3), (4.2, .1), (6.6, 0), (7.2, .6), (7.3, 1.4), (7.1, 1.5), (7.1, 1.8), (7.3, 1.9), (7.3, 2.6), (7.1, 2.7), (7.1, 3), (7.3, 3.1), (7.2, 3.9), (6.6, 4.5), (4.2, 4.4), (3.6, 4.2), (3.6, .3)], 'pneu', 40), lathe((8, y + .6, 8), UP, [(3.6, 0), (3.6, 3.2), (3, 3), (1.4, 2.2), (0, 2.2)], 'alu', 32)]
asset('pneus', pn, 256, ('sol',), VB)
asset('etagere_metal', [box(x, 0, z, x + .8, 32, z + .8, 'fonte', .05) for x in (0, 15.2) for z in (4, 15.2)] + [box(0, y, 4, 16, y + .7, 16, 'fonte', .08) for y in (1, 11, 21, 31)] + [box(1.4, 1.7, 5.6, 7.4, 7, 14, 'papier', .2), box(8.4, 11.7, 5.4, 14.6, 17, 14.6, 'plastique_gris', .4), box(1.6, 11.7, 6.4, 6, 18, 12, 'rouge', .5), lathe((4, 21.7, 9), UP, [(0, 0), (2, 0), (2, 4.4), (1.8, 4.6), (0, 4.6)], 'inox', 22), lathe((9, 21.7, 10), UP, [(0, 0), (2, 0), (2, 4.4), (1.8, 4.6), (0, 4.6)], 'bleu', 22), box(8.6, 1.7, 6, 14.4, 5.4, 13, 'chene_h', .15)], 512, ('mur', 'sol'), V2)
asset('compresseur', [lathe((1.2, 5.4, 8), (1, 0, 0), [(0, 0), (2, .2), (3.6, 1), (3.8, 2), (3.8, 11.6), (3.6, 12.6), (2, 13.4), (0, 13.6)], 'rouge', 32), box(4, 9, 5.6, 9.6, 13, 10.6, 'fonte', .3), lathe((10, 11, 8), (1, 0, 0), [(0, 0), (2, 0), (2.2, .4), (2.2, 3), (1.8, 3.4), (0, 3.4)], 'noir', 24), lathe((13.4, 10, 5.4), FRONT, [(1, 0), (1, .5), (0, .5)], 'cadran', 20), tube([(1.6, 9, 8), (.2, 13, 8), (4.6, 14.4, 8)], .3, 'noir_mat', 10)] + [lathe((3, 1.7, z), (0, 0, 1), [(0, 0), (1.7, 0), (1.7, 1), (0, 1)], 'caoutchouc', 22) for z in (3.4, 11.6)] + [box(12, 0, 6, 13, 2.4, 10, 'caoutchouc', .2), tube(arc((8, 6, 3.6), 2.2, 0, 330, ((1, 0, 0), (0, 1, 0)), 22), .35, 'orange', 8)], 256, ('sol',), VB)

# ================================================================== entrée
asset('porte_manteau', [box(.6, 10.4, 14.8, 15.4, 13.4, 16, 'noyer_h', .2)] + [tube([(x, 12, 14.8), (x, 11.4, 13), (x, 12.6, 12.4)], .3, 'laiton', 10) for x in (3, 6.4, 9.8, 13.2)] + T(coussin(1.6, -2, 12.4, 5, 11.6, 14.6, 'drap', .8)) + [coussin(8.4, 0, 12.6, 11.4, 11.4, 14.6, 'livre_b', .8)], 256, view={'c': (8, 6, 13), 'span': 25})
asset('meuble_chaussures', [box(.4, 0, 8.4, 15.6, 1, 15.8, 'noir_mat', .05)] + caisse(0, 1, 8, 16, 15, 16, 'chene') + [box(0, 14.6, 7, 16, 15.8, 16, 'chene_h', .15)] + G('porte_t', box(.2, 8, 7.2, 15.8, 14.4, 8, 'peint', .12)) + G('porte', *poignee(6.4, 9.6, 13, 7.2)) + G('porte2_t', box(.2, 1.2, 7.2, 15.8, 7.8, 8, 'peint', .12)) + G('porte2', *poignee(6.4, 9.6, 6.4, 7.2)), 256, view=V1)
asset('banc', [box(0, 7, 2.4, 16, 8.2, 14, 'chene_h', .2)] + [box(x, 0, 3, x + 1.2, 7, 13.4, 'noir_mat', .1) for x in (1, 13.8)] + T(coussin(.2, 8, 2.6, 15.8, 9.6, 13.8, b=.7)), 256, ('sol',), VB)
asset('paillasson', [box(.4, 0, 3, 15.6, .6, 13, 'osier', .1), box(1.2, .55, 3.8, 14.8, .7, 12.2, 'terre', .02)], 128, ('sol',), VB)

# ================================================================== jardin
asset('table_jardin', [box(-.0, 13.4, z, 16, 14.4, z + 2.4, 'chene_h', .15) for z in (.2, 3, 5.8, 8.6, 11.2, 13.6)] + [tube([(x, 0, z), (16 - x, 13.4, z)], .6, 'noir_mat', 10) for x in (2, 14) for z in (3, 13)], 256, ('sol',), V1)
asset('chaise_jardin', [tube([(x, 0, 2.6), (x, 11.6, 3), (x, 11.6, 13), (x, 0, 14)], .5, 'noir_mat', 10) for x in (1.8, 14.2)] + [box(2, 6.8, z, 14, 7.6, z + 1.7, 'chene_h', .12) for z in (2.6, 4.7, 6.8, 8.9, 11)] + [box(2, y, 13 + (y - 9) * .12, 14, y + 1.7, 13.8 + (y - 9) * .12, 'chene_h', .12) for y in (9, 11.2, 13.4, 15.6, 17.8)] + T(coussin(2.4, 7.6, 2.8, 13.6, 9, 12.6, b=.6)), 256, ('sol',), {'c': (8, 9.5, 8), 'span': 27})
asset('transat', [tube([(x, 0, -13), (x, 5, -13.6), (x, 5, 5), (x, 0, 6)], .5, 'chene', 10) for x in (1.6, 14.4)] + [tube([(x, 5, 3), (x, 13, 14.6)], .5, 'chene', 10) for x in (1.6, 14.4)] + T(coussin(2, 5, -13.8, 14, 7, 4, b=.7), spin_x(coussin(2, 5, 3, 14, 7, 17, b=.7), -34, 5.4, 3.4)), 256, ('sol',), VL)
bq = [lathe((8, 9, 8), UP, [(0, 0), (3, .3), (5.6, 1.8), (6.6, 4.2), (6.8, 4.4), (6.4, 4.6), (5.2, 2.2), (0, 1.4)], 'noir', 36)] + [tube([(8 + 4 * math.cos(a), 10.4, 8 + 4 * math.sin(a)), (8 + 6 * math.cos(a), 0, 8 + 6 * math.sin(a))], .4, 'inox', 10) for a in (.5, 2.6, 4.7)]
bq += [tube([(8 - math.sqrt(max(0, 41 - d * d)), 13.7, 8 + d), (8 + math.sqrt(max(0, 41 - d * d)), 13.7, 8 + d)], .13, 'chrome', 6) for d in np.linspace(-5.6, 5.6, 13)] + [tube([(1.4, 12, 8), (0, 12.4, 8)], .4, 'chene', 10)]
random.seed(2)
asset('barbecue', bq + G('glow', *[coussin(x, 11, z, x + 1.6, 12.4, z + 1.6, 'braise', .3) for x, z in [(random.uniform(4, 10.4), random.uniform(4, 10.4)) for _ in range(12)]]), 256, ('sol',), V1, lit=3.0)
fl = []
random.seed(9)
for i in range(9):
    x, z, h = random.uniform(2, 14), random.uniform(4, 12), random.uniform(3.4, 6)
    fl += [tube([(x, 6, z), (x + .3, 6 + h, z)], .13, 'feuille', 6), lathe((x + .3, 6 + h, z), UP, [(0, 0), (1.2, .5), (1.4, 1.1), (.5, .8), (0, 1)], random.choice(('rose', 'jaune', 'blanc_mat', 'rouge')), 8)]
asset('jardiniere', [box(0, 0, 2.6, 16, 6.6, 3.6, 'chene_h', .15), box(0, 0, 12.4, 16, 6.6, 13.4, 'chene_h', .15), box(0, 0, 2.6, 1, 6.6, 13.4, 'chene', .1), box(15, 0, 2.6, 16, 6.6, 13.4, 'chene', .1), box(1, .4, 3.6, 15, 6, 12.4, 'terre', .02)] + fl + feuilles(4.4, 6, 8, 6, 3.4, 4, 1) + feuilles(11.4, 6, 8, 6, 3.4, 4, 2), 256, ('sol',), {'c': (8, 6, 8), 'span': 24})
toile = [lathe((8, 0, 8), UP, [(0, 33.4), (.6, 33), (22, 27), (22, 26.2), (21.7, 26.6), (.6, 32.6), (0, 32.6)], 'drap', 8, 20)]
asset('parasol', [lathe((8, 0, 8), UP, [(0, 0), (4.4, 0), (4.4, .8), (1.2, 1.6), (.9, 3), (0, 3)], 'pierre', 32), tube([(8, 1, 8), (8, 33, 8)], .55, 'chene', 12), lathe((8, 33.2, 8), UP, [(.5, 0), (.3, 1.2), (0, 1.3)], 'laiton', 12)] + T(*toile), 256, ('sol',), {'c': (8, 17, 8), 'span': 58, 'pitch': 12})

# ================================================================== peinture et établi
asset('etabli_meubles', [box(0, 12.4, 0, 16, 15, 16, 'chene_h', .2)] + [box(x, 0, z, x + 2, 12.4, z + 2, 'chene', .15) for x in (.6, 13.4) for z in (.6, 13.4)] + [box(1, 3, 1.4, 15, 4, 14.6, 'chene_h', .1), box(2, 15, 9, 10, 15.4, 14, 'papier', .02), box(10.6, 15, 3, 14, 16.4, 8, 'noyer_h', .2), tube([(3, 15.3, 3), (8, 15.3, 6)], .35, 'laiton', 8), box(3, 4, 4, 12, 8, 11, 'noyer_h', .2)], 256, ('sol',), V1)
asset('etabli_peinture', [box(0, 12.6, 0, 16, 14, 16, 'inox', .15)] + [box(x, 0, z, x + 1.2, 12.6, z + 1.2, 'noir_mat', .1) for x in (.4, 14.4) for z in (.4, 14.4)] + [box(.8, 4, 1, 15.2, 4.8, 15, 'inox', .1)] + sum([[lathe((x, y, z), UP, [(0, 0), (1.8, 0), (1.8, 3.4), (1.95, 3.5), (1.95, 3.8), (1.5, 3.8), (1.5, 3.4)], 'alu', 24), lathe((x, y + 3.2, z), UP, [(0, -.01), (1.6, 0), (0, .01)], m, 20)] for x, y, z, m in ((3, 14, 12.6, 'rouge'), (7, 14, 12.8, 'jaune'), (11, 14, 12.6, 'bleu'), (4, 4.8, 8, 'livre_v'), (9, 4.8, 9, 'orange'))], []) + [tube([(12.6, 14.4, 3), (6.4, 14.4, 5)], .3, 'chene', 8), box(2, 14, 3, 5, 14.3, 8, 'papier', .01)], 256, ('sol',), V1)
asset('bac_peinture', [box(3, 0, 1, 13, .6, 15, 'noir_mat', .1), box(3, 0, 1, 3.5, 2.4, 15, 'noir_mat', .1), box(12.5, 0, 1, 13, 2.4, 15, 'noir_mat', .1), box(3, 0, 1, 13, 2.4, 1.5, 'noir_mat', .1), box(3, 0, 14.5, 13, 2.4, 15, 'noir_mat', .1)] + T(box(3.5, .6, 1.5, 12.5, 1.4, 9, 'email', .02)) + [box(4 + k * 1.5, .6, 9.6, 4.8 + k * 1.5, .9, 14, 'noir_mat', .05) for k in range(6)], 128, ('sol',), {'c': (8, 1, 8), 'span': 19, 'pitch': 40})
asset('pot_peinture', [lathe((8, 0, 8), UP, [(0, 0), (4, 0), (4, 8), (4.3, 8.2), (4.3, 8.8), (3.5, 8.8), (3.5, 8)], 'alu', 32), tube(bezier((3.8, 7.6, 8), (2, 14, 8), (14, 14, 8), (12.2, 7.6, 8), 16), .16, 'chrome', 8)] + T(lathe((8, 7.9, 8), UP, [(0, -.02), (3.6, 0), (0, .02)], 'email', 28), lathe((8, 2, 8), UP, [(4.06, 0), (4.06, 4.6), (4, 4.6), (4, 0)], 'peint', 32)), 128, ('sol',), {'c': (8, 6, 8), 'span': 14})
asset('pot_vide', [lathe((8, 0, 8), UP, [(0, 0), (4, 0), (4, 8), (4.3, 8.2), (4.3, 8.8), (3.5, 8.8), (3.5, .5), (0, .5)], 'alu', 32), tube(bezier((3.8, 7.6, 8), (2, 14, 8), (14, 14, 8), (12.2, 7.6, 8), 16), .16, 'chrome', 8)], 128, ('sol',), {'c': (8, 6, 8), 'span': 14})
asset('rouleau', T(lathe((3.4, 13, 8), (1, 0, 0), [(0, 0), (1.5, 0), (1.7, .3), (1.7, 8.9), (1.5, 9.2), (0, 9.2)], 'drap', 24)) + [tube([(12.4, 13, 8), (14, 13, 8), (14, 9.6, 8), (8, 9, 8), (8, 7, 8)], .28, 'chrome', 10), lathe((8, 0, 8), UP, [(0, 0), (.8, .1), (.9, 1.2), (.7, 3), (.9, 5), (.7, 7), (0, 7.2)], 'rouge', 18)], 128, ('sol',), {'c': (8, 7.6, 8), 'span': 16, 'yaw': 20})

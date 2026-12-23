# Bar et salon VIP. Repères à garder : bandeaux lumineux des comptoirs (z = 2, y 1,2-1,7 et 13,2-13,8), planches des étagères à y = 1, 8 et 15.
LR = [(-1, 0, 0), (1, 0, 0)]


def capitons(x0, x1, y0, y1, z, n, m, pas=4.0, prof=.9):
    """Panneau capitonné continu d'un bloc à l'autre, face avant (-z)."""
    R = 2
    nx, ny = round((x1 - x0) / pas * 2 * R), round((y1 - y0) / pas * 2 * R)
    V, F = [], []
    for j in range(ny + 1):
        for i in range(nx + 1):
            x, y = x0 + (x1 - x0) * i / nx, y0 + (y1 - y0) * j / ny
            a, b = math.pi * x / pas, math.pi * y / pas
            h = abs(math.sin(a + b) * math.sin(a - b)) ** .45
            V.append((x, y, z + prof * (1 - h)))
    for j in range(ny):
        for i in range(nx):
            a = j * (nx + 1) + i
            F.append((a, a + nx + 1, a + nx + 2, a + 1))
    p = Part(V, F, m, 60)
    p.brut = True
    return [p]


def facade(genre, x0, x1):
    """Façade entre x0 et x1, plan z = 2 à 2,6."""
    if genre in ('noir', 'lounge'):
        o = capitons(x0, x1, 2, 13, 2.1, 4, 'capitons' if genre == 'noir' else 'velours_r')
    elif genre in ('marbre', 'marbre_noir'):
        o = [box(x0, 1.9, 2.08, x1, 13, 2.6, 'marbre' if genre == 'marbre' else 'marbre_n', 0)]
    elif genre == 'clair':
        n = round((x1 - x0) / 2)
        w = (x1 - x0) / n
        o = [box(x0 + i * w + .1, 1.9, 2.08, x0 + (i + 1) * w - .1, 13, 2.6, 'chene', .1) for i in range(n)]
    else:
        n = round((x1 - x0) / 2)
        w = (x1 - x0) / n
        o = [lathe((x0 + (i + .5) * w, 1.9, 2.9), UP, [(w / 2, 0), (w / 2, 11.1)], 'graphite', 12) for i in range(n)]
    plinthe = {'marbre': 'or', 'marbre_noir': 'or', 'lounge': 'or'}.get(genre, 'chrome')
    return o + [box(x0, 0, 2.2, x1, 1.0, 2.6, plinthe, 0), box(x0, 13, 2.2, x1, 14, 2.6, 'coque', 0)]


def comptoir(n, genre, plan):
    creux = .45 if genre in ('noir', 'lounge') else 0
    top = lambda: [box(0, 14.05, .06, 16, 15.94, 16, plan, 0), box(0, 14, .3, 16, 14.1, 16, 'coque', 0)]
    if genre == 'industriel':
        top = lambda: [box(0, 14.05, .06, 16, 15.94, 16, 'beton', 0), box(0, 14.3, 0, 16, 15.7, .1, 'inox', 0)]
    asset(n, top() + [box(0, 0, 2.55 + creux, 16, 14, 16, 'coque', 0)] + facade(genre, 0, 16), 256, ('sol',), neutre((8, 8, 8), 26), suite=LR)
    c = 13.96
    tourne = lambda P: [_t(spin_y(p, 90, 8, 8), p) for p in P]

    def _t(q, p):
        for a in ('brut', 'uv'):
            if hasattr(p, a):
                setattr(q, a, getattr(p, a))
        return q
    # angle saillant : deux façades ; angle rentrant : la façade du voisin revient jusqu'au coin
    asset(n + '_outer', lambda: top() + [box(0, 0, 2.55 + creux, 13.45 - creux, 14, 16, 'coque', 0)] + facade(genre, 0, 14) + tourne(facade(genre, 2, 16)), 256, ('sol',), neutre((8, 8, 8), 26))
    asset(n + '_inner', lambda: top() + [box(0, 0, 2.55 + creux, 16, 14, 16, 'coque', 0), box(0, 0, 0, 13.45 - creux, 14, 3.1, 'coque', 0)] + facade(genre, 14, 16) + retour(genre), 256, ('sol',), neutre((8, 8, 8), 26))


def retour(genre):
    """Bout de façade perpendiculaire (z 0 à 2, x = 14)."""
    P = [p for p in facade(genre, 0, 2)]
    o = []
    for p in P:
        q = Part([(16 - z, y, x) for x, y, z in p.v], [f[::-1] for f in p.f], p.mat, p.smooth)
        if hasattr(p, 'brut'):
            q.brut = True
        o.append(q)
    return o


for n, g, pl in (('bar_counter', 'noir', 'noyer_h'), ('bar_counter_lounge', 'lounge', 'noyer_h'), ('bar_counter_marble', 'marbre', 'marbre'), ('bar_counter_marble_black', 'marbre_noir', 'marbre_n'), ('bar_counter_light', 'clair', 'chene_h'), ('bar_counter_industrial', 'industriel', 'beton')):
    comptoir(n, g, pl)

asset('bar_stool', [tour((8, 0, 8), [(0, 0), (4.1, 0), (4.1, .2), (3.8, .4), (1.4, .8), (.9, 1.3), (.85, 2)], 'chrome', seg=36), tige((8, 1, 8), (8, 11.2, 8), .75, 'chrome', 18), tour((8, 3, 8), [(.75, 0), (1.05, .1), (1.05, 3.4), (.75, 3.5)], 'inox', seg=18), tube(arc((8, 4.3, 8), 3, 0, 360, ((1, 0, 0), (0, 0, 1)), 28), .28, 'chrome', 10), tige((8, 4.3, 8), (8, 4.3, 5), .28, 'chrome', 10), tige((8, 4.3, 8), (8, 4.3, 11), .28, 'chrome', 10),
      cyl((8, 10.8, 8), 2.2, .4, 'graphite', seg=20), tour((8, 11.1, 8), [(0, 0), (4.1, 0), (4.4, .3), (4.5, 1), (4.3, 1.9), (3.6, 2.35), (0, 2.45)], 'simili_r', seg=36), lathe((8, 11.35, 8), UP, [(4.4, 0), (4.6, .1), (4.6, .35), (4.4, .45)], 'chrome', 36)], 256, ('sol',), neutre((8, 7, 8), 21))


def etagere(verre):
    o = [box(0, 0, 15.2, 16, 16, 16, 'noyer_h', 0), box(0, 0, 9, .8, 16, 15.3, 'noyer', 0), box(15.2, 0, 9, 16, 16, 15.3, 'noyer', 0)]
    for y in (1, 8, 15):
        o += [box(.7, y + .02, 9.05, 15.3, y + .98, 15.3, 'noyer_h', 0)]
    if verre:
        o += [box(.8, y, 15.0, 15.2, y + 5.6, 15.22, 'miroir', 0) for y in (2.2, 9.2)] + [cyl((x, y - .02, 12), .3, .5, 'chrome', DOWN, 10) for y in (8, 15) for x in (3, 8, 13)]
    else:
        o += [box(.8 + i * 2.88, y, 15.05, .8 + (i + 1) * 2.88 - .12, y + 5.9, 15.25, 'noyer', .05) for y in (2.02, 9.02) for i in range(5)]
    return o


asset('bar_shelf', etagere(False), 256, ('mur',), neutre((8, 8, 12), 24), suite=LR)
asset('glass_shelf', etagere(True), 256, ('mur',), neutre((8, 8, 12), 24), suite=LR)
cave = [box(0, 0, 15.3, 16, 16, 16, 'noyer_h', 0), box(0, 0, 8, .9, 16, 15.4, 'noyer', .06), box(15.1, 0, 8, 16, 16, 15.4, 'noyer', .06)] + [box(.8, y, 8.1, 15.2, y + .55, 15.4, 'noyer_h', .05) for y in (0, 5.3, 10.6, 15.45)]
for j, y in enumerate((2.45, 7.75, 13.05)):
    for i, x in enumerate((3.35, 8, 12.65)):
        cave += [lathe((x, y, 15), FRONT, [(0, 0), (1.75, .1), (1.8, .4), (1.8, 3.9), (1.5, 4.6), (.7, 5.3), (.62, 6.4)], ('verre_v', 'verre_b', 'verre_v')[(i + j) % 3], 18), lathe((x, y, 9.2), FRONT, [(.7, 0), (.72, .9), (.6, 1.1), (0, 1.1)], ('or', 'rouge_v', 'bleu_p')[(i * 2 + j) % 3], 14)]
        cave += [box(x - 2.2, y - 1.95, 9.6, x + 2.2, y - 1.6, 10.2, 'noyer', .06)]
asset('wine_rack', cave, 256, ('mur',), neutre((8, 8, 12), 24))
tireuse = [slab(3, 5, 13, 11, 0, .9, 'inox', 1, .2)] + ailettes(4, .85, 5.6, 12, .98, 8.4, 8, 'coque_m', 'x', .5) + [tour((8, .8, 9.6), [(1.6, 0), (1.3, .5), (1.05, 1), (1.05, 8.4)], 'chrome', seg=24), tube([(3.2, 9.6, 9), (12.8, 9.6, 9)], 1.15, 'chrome', 22), lathe((3.2, 9.6, 9), OUEST, [(1.15, 0), (1, .2), (0, .25)], 'or', 22), lathe((12.8, 9.6, 9), EST, [(1.15, 0), (1, .2), (0, .25)], 'or', 22), lathe((8, 9.6, 7.9), FRONT, [(1.3, 0), (1.3, .2), (1, .35), (0, .35)], 'or', 24)]
for x, m in ((4.6, 'noyer'), (11.4, 'simili_r')):
    tireuse += [tube([(x, 9.4, 8), (x, 9.2, 7), (x, 7.4, 6.9)], .38, 'chrome', 12), cyl((x, 10.5, 9), .5, .6, 'chrome', seg=14), tour((x, 11, 9), [(.3, 0), (.35, .4), (.7, 1.4), (.75, 2.8), (.5, 3.4), (0, 3.5)], m, seg=16)]
tireuse += [tour((4.6, .95, 6.9), [(0, 0), (.95, 0), (1.05, .3), (1.3, 3.4)], 'ambre', seg=20), tour((4.6, 4.3, 6.9), [(1.3, 0), (1.36, .5), (1.1, .85), (0, .95)], 'mousse', seg=20)]
asset('beer_tap', tireuse, 256, ('sol',), neutre((8, 7, 8), 20))

def deplace_bt(P, dy):
    o = []
    for p in P:
        q = move(p, 0, dy, 0)
        if hasattr(p, 'uv'):
            q.uv = p.uv
            q.group = getattr(p, 'group', '')
        o.append(q)
    return o


BT = dict(biere=(1.8, 11.8, 'verre_b', 'or', 'et_biere'), champagne=(2.4, 14.8, 'verre_v', 'or', 'et_champagne'), cola=(2.3, 12.7, 'cola', 'rouge_v', 'et_cola'), grenadine=(2.4, 13.3, 'grenadine', 'blanc', 'et_grenadine'), jus_orange=(2.3, 12.7, 'jus_o', 'vert_b', 'et_jus_orange'), jus_pomme=(2.3, 12.7, 'jus_p', 'vert_b', 'et_jus_pomme'),
          limonade=(2.3, 12.7, 'verre_c', 'bleu', 'et_limonade'), pastis=(2.1, 14.4, 'pastis', 'jaune_s', 'et_pastis'), rhum=(2.4, 13.3, 'verre_b', 'coque', 'et_rhum'), soda_orange=(2.3, 12.7, 'jus_o', 'bleu', 'et_soda_orange'), vodka=(2.1, 14.4, 'verre_c', 'bleu_p', 'et_vodka'), whisky=(2.5, 13.8, 'ambre', 'coque', 'et_whisky'))
for n, (r, h, v, b, e) in BT.items():
    vide = {'cola': 'verre_c', 'grenadine': 'verre_c', 'jus_o': 'verre_c', 'jus_p': 'verre_c', 'pastis': 'verre_c', 'ambre': 'verre_c'}
    asset('item_bottle_' + n, bouteille(8, 8, r, h, v, b, et=e), 128, (), neutre((8, 7.4, 8), 18), neutre=True)
    asset('item_bottle_' + n + '_empty', bouteille(8, 8, r, h, vide.get(v, 'vide_' + v[-1]), b, et=e), 128, (), False, neutre=True)
B = lambda n, x, z, k: bouteille(x, z, BT[n][0] * k, BT[n][1] * k, BT[n][2], BT[n][3], et=BT[n][4], seg=16, k=k)
asset('bottles', B('whisky', 3.5, 7.4, .62) + B('vodka', 7.2, 7.8, .7) + B('champagne', 10.7, 7.4, .72) + B('biere', 13.6, 10.2, .74) + B('rhum', 4.6, 11.6, .6), 256, ('sol',), neutre((8.5, 5, 9), 18))
asset('spirits', [slab(1, 5, 15, 11, 0, .5, 'chrome', 1, .15)] + [_m for i, n in enumerate(('pastis', 'vodka', 'rhum', 'limonade', 'whisky')) for _m in deplace_bt(B(n, 2.8 + i * 2.6, 8, .52 + .1 * (i % 2)), .5)], 256, ('sol',), neutre((8, 5, 8), 19))


def verre_martini(x, z, m, y=0):
    return [tour((x, y, z), [(0, 0), (1.15, 0), (1.15, .08), (.15, .3), (.12, 2.2), (.2, 2.4), (1.75, 4.5), (1.68, 4.5), (.16, 2.5)], 'verre_c', seg=24), tour((x, y, z), [(0, 2.6), (.15, 2.62), (1.35, 4.05), (0, 4.06)], m, seg=22)]


olive = [tige((3.0, 3.7, 6.6), (4.6, 5.2, 8.0), .06, 'inox', 6), lathe((3.55, 4.2, 7.1), UP, [(0, -.3), (.26, -.15), (.3, 0), (.26, .15), (0, .3)], 'vert_b', 10)]
asset('cocktails', verre_martini(3.5, 7.5, 'curacao') + olive + [tour((7.7, 0, 7.2), [(0, 0), (1.15, 0), (1.25, .3), (1.32, 3.1), (1.22, 3.1), (1.12, .5), (0, .45)], 'verre_c', seg=22), tour((7.7, .45, 7.2), [(0, 0), (1.1, 0), (1.17, 1.9), (0, 1.92)], 'ambre', seg=20), box(7.0, 1.7, 6.6, 7.9, 2.7, 7.5, 'glace', .15), box(7.7, 1.9, 7.2, 8.6, 2.8, 8, 'glace', .15), lathe((8.7, 3.0, 7.2), (1, .3, 0), [(.6, -.08), (.6, .08), (0, .08)], 'jus_o', 16)]
      + [tour((12, 0, 8), [(0, 0), (.85, 0), (.95, .2), (1.1, 3.4), (1.0, 4), (.6, 4.9), (.55, 5.3), (.5, 5.9), (0, 6)], 'inox', seg=24), lathe((12, 3.4, 8), UP, [(1.1, 0), (1.14, .06), (1.14, .2), (1.08, .26)], 'chrome', 24)], 256, ('sol',), neutre((7.6, 2.6, 7.8), 14))
seau = [tour((8, 0, 8), [(0, 0), (2.9, 0), (3.1, .3), (3.9, 7.4), (4.15, 7.6), (4.15, 8), (3.85, 8), (3.7, 7.5), (3.0, 1), (0, .9)], 'chrome', seg=36)]
for s in (-1, 1):
    seau += [lathe((8 + s * 3.85, 6.4, 8), EST if s > 0 else OUEST, [(.6, -.1), (.6, .2), (0, .25)], 'or', 16), tube(arc((8 + s * 4.25, 5.6, 8), .8, 0, 360, ((0, 1, 0), (0, 0, 1)), 18), .15, 'or', 8)]
random_g = np.random.RandomState(3)
for i in range(16):
    a, r = random_g.rand() * 6.28, 2.9 * random_g.rand() ** .5
    x, z, y = 8 + r * math.cos(a), 8 + r * math.sin(a), 6.7 + random_g.rand() * .7
    seau.append(spin_y(spin_x(box(x - .65, y - .6, z - .65, x + .65, y + .65, z + .65, 'glace', .18), random_g.rand() * 50, y, z), random_g.rand() * 90, x, z))
seau += [spin_x(p, 20, 6, 8) for p in deplace_bt(bouteille(8, 8.6, 1.35, 11.4, 'verre_v', 'or', et=None, seg=18, k=.8), 3)]
asset('champagne_bucket', seau, 256, ('sol',), neutre((8, 7, 8), 20))


def coupe(x, z, y, k=1.0):
    return [tour((x, y, z), [(0, 0), (.95 * k, 0), (.95 * k, .07), (.12, .22), (.1, 1.3 * k), (.3, 1.5 * k), (1.45 * k, 2.1 * k), (1.5 * k, 2.75 * k), (1.42 * k, 2.75 * k), (1.35 * k, 2.2 * k), (.2, 1.6 * k)], 'verre_c', seg=14), tour((x, y, z), [(.2, 1.65 * k), (1.36 * k, 2.25 * k), (0, 2.27 * k)], 'champagne', seg=14)]


pyr = [slab(2, 2, 14, 14, 0, .5, 'chrome', 1.4, .12)]
for et_, (nb, y) in enumerate(((4, .5), (3, 3.3), (2, 6.1), (1, 8.9))):
    for i in range(nb):
        for j in range(nb):
            if nb == 4 and 0 < i < 3 and 0 < j < 3:
                continue
            pyr += coupe(8 + (i - (nb - 1) / 2) * 3, 8 + (j - (nb - 1) / 2) * 3, y)
asset('champagne_tower', pyr, 256, ('sol',), neutre((8, 6, 8), 20))

# ------------------------------------------------------------------ salon VIP
def assise(x0, x1, joint=True):
    o = [box(x0, .6, .4, x1, 3, 13, 'simili', 0), box(x0 + (.12 if joint else 0), 3, .3, x1 - (.12 if joint else 0), 7, 12.6, 'aubergine', .7), box(x0, 2.8, 12, x1, 15.2, 16, 'aubergine', 0 if not joint else .02)]
    o += [lathe((x0, 15.2, 14), EST, [(1.6, 0), (1.6, x1 - x0)], 'aubergine', 18)]
    dos = capitons(x0, x1, 7, 15, 11.5, 4, 'aubergine', 4, .8)
    return o + dos


pied_or = [box(x, 0, z, x + 1, .7, z + 1, 'or', .15) for x in (1, 14) for z in (1, 14)]
asset('vip_sofa_base', assise(0, 16) + pied_or, 256, ('sol',), neutre((8, 8, 8), 26), suite=LR)
bras = lambda x0, x1: [box(x0, .6, 0, x1, 10.6, 12.6, 'aubergine', .5), box(x0 + .1, 10.5, .1, x1 - .1, 11.4, 12.4, 'noyer', .3), box(x0 + .1, 10.35, .05, x1 - .1, 10.6, 12.4, 'or', .05), box(x0, .55, .02, x1, .9, 12.5, 'or', .05)]
asset('vip_sofa_arm_left', bras(0, 3), 128, ('sol',), neutre((2, 6, 6), 16))
asset('vip_sofa_arm_right', bras(13, 16), 128, ('sol',), False)
cote_dos = lambda x0, x1, s: [box(x0, .6, 0, x1, 15.2, 12.2, 'aubergine', 0), lathe(((x0 + x1) / 2 + (-.4 if s < 0 else .4), 15.2, 0), BACK, [(1.6, 0), (1.6, 14)], 'aubergine', 18)]
asset('vip_sofa_back_left', cote_dos(0, 4, -1), 128, ('sol',), False)
asset('vip_sofa_back_right', cote_dos(12, 16, 1), 128, ('sol',), False)
asset('vip_sofa_end', assise(0, 16) + pied_or + bras(0, 3), 256, ('sol',), neutre((8, 8, 8), 26))
asset('vip_table', [tour((8, 0, 8), [(0, 0), (4.2, 0), (4.2, .25), (3.6, .6), (1.2, 1.1), (.9, 1.6), (.8, 5), (1.6, 5.8), (3, 6.05)], 'or', seg=36), slab(1, 1, 15, 15, 6, 7, 'marbre_n', 3.2, .22), slab(.9, .9, 15.1, 15.1, 6.3, 6.6, 'or', 3.3, .08)], 256, ('sol',), neutre((8, 3.5, 8), 21))
corde = lambda s: tube([(8 + s * t * 8, 13.6 - 3.3 * math.sin(t * math.pi / 2), 8) for t in np.linspace(.12, 1, 13)], .62, 'velours_r', 14, caps=(False, False))
asset('rope_post', [tour((8, 0, 8), [(0, 0), (3, 0), (3, .3), (2.7, .6), (1.1, 1.1), (.7, 1.8), (.6, 2.2), (.6, 13)], 'or', seg=32), tour((8, 12.8, 8), [(.6, 0), (1.2, .15), (1.2, 1.4), (.6, 1.6), (.5, 1.8), (.9, 2.1), (1, 2.6), (.7, 3.2), (0, 3.4)], 'or', seg=24)] + [corde(s) for s in (-1, 1)] + [q for s in (-1, 1) for q in (lathe((8 + s * 1.1, 13.45, 8), (s, -.35, 0), [(.7, 0), (.75, .2), (.75, .8), (.62, .95)], 'or', 16),)], 256, ('sol',), neutre((8, 8, 8), 24))


def lames(n, m):
    asset(n, [box(0, 0, 15.6, 16, 16, 16, 'moquette', 0)] + [box(.35 + i * 3.2, 0, 14.5, 2.85 + i * 3.2, 16, 15.7, m, 0) for i in range(5)], 256, (), neutre((8, 8, 14), 23), suite=[(-1, 0, 0), (1, 0, 0), (0, 1, 0), (0, -1, 0)])


lames('wood_slats', 'chene')
lames('wood_slats_dark', 'noyer')

# ------------------------------------------------------------------ sanitaires
asset('sink', [box(1.2, .8, 7.4, 14.8, 11.6, 16, 'noyer_h', .12), box(1.6, 0, 8, 14.4, .9, 16, 'coque', 0), box(1.35, 1, 7.05, 7.92, 11.3, 7.5, 'noyer', .12), box(8.08, 1, 7.05, 14.65, 11.3, 7.5, 'noyer', .12)] + [tube([(x, 7, 7.1), (x, 7, 6.6), (x, 10, 6.6), (x, 10, 7.1)], .18, 'chrome', 8) for x in (7.2, 8.8)]
      + [box(1, 11.6, 7, 15, 12.4, 16, 'ceramique', .3), loft(8, 10.8, [(4.6, 2.6, 2.6, 12.2), (5.9, 3.4, 2.8, 13.5), (6, 3.5, 2.8, 14), (5.7, 3.2, 2.8, 14), (5.4, 3, 2.7, 13.4), (3.6, 1.9, 2.4, 12.5)], 'ceramique', 40), cyl((8, 12.5, 10.8), .5, .1, 'chrome', seg=16), cyl((8, 12.3, 15), .7, .4, 'chrome', seg=18), tube([(8, 12.5, 15), (8, 15.2, 15), (8, 15.8, 14.2), (8, 15.7, 12.2), (8, 15.1, 12)], .34, 'chrome', 14), tube([(8.3, 14.2, 15), (9.6, 14.7, 15)], .2, 'chrome', 10)], 256, ('mur', 'sol'), neutre((8, 8, 11), 22))


def cuvette(z=0.0, chasse=(3.2, 12.8, 7, 15.8)):
    o = [loft(8, 7.8 + z, [(2.9, 3.7, 2.6, 0), (2.6, 3.3, 2.6, .8), (2.6, 3.3, 2.6, 3.4), (3.9, 5, 2.4, 6.4), (4.15, 5.4, 2.3, 7.4)], 'ceramique', 34), loft(8, 7.4 + z, [(4.25, 5.6, 2.3, 7.4), (4.35, 5.7, 2.3, 7.75), (4.2, 5.5, 2.3, 8.1), (0.1, .1, 2, 8.15)], 'blanc', 34), box(3.5, 6.6, 11.6 + z, 12.5, 14.8, 15.4 + z, 'ceramique', .7), box(3.2, 14.6, 11.3 + z, 12.8, 15.7, 15.6 + z, 'ceramique', .45), cyl((8, 15.6, 13.4 + z), .95, .4, 'chrome', seg=20, b=.1), box(5, 7.2, 11 + z, 11, 8, 12 + z, 'ceramique', .2)]
    return o + [cyl((x, 7.9, 11.1 + z), .35, .5, 'chrome', seg=12) for x in (6, 10)] + [vis(8 + s * 2.75, 1.2, 9.2 + z, EST if s > 0 else OUEST, .3, 'chrome') for s in (-1, 1)]


asset('toilettes', cuvette(), 256, ('mur', 'sol'), neutre((8, 8, 8.6), 22))
asset('toilet', cuvette(.3), 256, ('mur', 'sol'), neutre((8, 8, 8.6), 22))
asset('urinal', [loft(8, 12.2, [(2, 2.2, 2.2, 2), (3.4, 3.6, 2.3, 2.6), (4.2, 4.6, 2.5, 4.4), (4.4, 4.5, 2.8, 6.4), (4.2, 3.9, 3, 7), (3.7, 3.4, 3, 6.6), (3.1, 2.8, 2.6, 4.6), (1.4, 1.2, 2, 3.8), (.1, .1, 2, 3.7)], 'ceramique', 36), box(3.7, 5.8, 13.6, 12.3, 13.8, 16, 'ceramique', .9), box(3.6, 6.2, 10.4, 4.6, 13.2, 15, 'ceramique', .5), box(11.4, 6.2, 10.4, 12.4, 13.2, 15, 'ceramique', .5), tube([(8, 13.6, 14.8), (8, 16, 14.8)], .4, 'chrome', 14), cyl((8, 14.4, 14.4), .7, .5, 'chrome', FRONT, 18), cyl((8, 4.1, 11.6), .5, .1, 'chrome', seg=14)], 256, ('mur',), neutre((8, 8, 12), 19))

deplace_v = lambda P, dx, dz: [move(p, dx, 0, dz) for p in P]


# ------------------------------------------------------------------ verres : la boisson est teintée en jeu
def vitre(p):
    """Paroi d'une pièce en vrai verre : les faces, en blocs, pour le maillage translucide."""
    o = []
    for q in p.f:
        P = [np.array(p.v[k], float) for k in q]
        P = P + [P[-1]] * (4 - len(P))
        n = np.cross(P[1] - P[0], P[2] - P[0])
        n = n / max(np.linalg.norm(n), 1e-9)
        o.append([(*(v / 16), .3 + .4 * (k in (1, 2)), .3 + .4 * (k > 1), *n) for k, v in enumerate(P)])
    return o


def paroi(prof):
    """Paroi vue de dehors et de dedans."""
    a = tour((8, 0, 8), prof, 'verre_c', seg=20)
    b = Part(a.v, [q[::-1] for q in a.f], a.mat)
    return [x for u, w in zip(vitre(a), vitre(b)) for x in (u, w)]


verre = lambda: [tour((8, 0, 8), [(0, 0), (2.05, 0), (2.2, .15), (2.23, .6), (0, .62)], 'verre_c', seg=20), tour((8, 5.4, 8), [(2.4, 0), (2.44, .06), (2.36, .12), (2.32, .02)], 'verre_c', seg=20)]
verre_p = paroi([(2.22, .5), (2.4, 5.45)])
flute = lambda: [tour((8, 0, 8), [(0, 0), (1.5, 0), (1.5, .1), (.3, .35), (.18, .6), (.18, 2.9), (.45, 3.3), (0, 3.4)], 'verre_c', seg=20), tour((8, 8.9, 8), [(.98, 0), (1.02, .05), (.96, .1), (.92, .02)], 'verre_c', seg=20)]
flute_p = paroi([(.45, 3.3), (1.0, 4.4), (1.1, 6.5), (.98, 8.95)])
asset('item_drink_glass', verre(), 128, (), neutre((8, 2.8, 8), 9), neutre=True, glass=verre_p)
asset('item_champagne_flute', flute(), 128, (), neutre((8, 4.5, 8), 12), neutre=True, glass=flute_p)
for i, (h, hf) in enumerate(((1.8, 4.6), (2.9, 6.1), (4, 7.5), (4.9, 8.5)), 1):
    asset('item_drink_glass_filled_%d' % i, verre() + T(tour((8, 0, 8), [(0, .65), (2.1, .7), (2.12 + .18 * h / 5.5, h), (0, h + .03)], 'liquide', seg=20)), 128, (), neutre((8, 2.8, 8), 9) if i == 3 else False, neutre=True, glass=verre_p)
    asset('item_champagne_flute_filled_%d' % i, flute() + T(tour((8, 0, 8), [(0, 3.45), (.36, 3.5), (.86, 4.5) if hf > 4.6 else (.8, 4.4), (.97, min(6.4, hf - .1)), (.93, hf), (0, hf + .02)], 'liquide', seg=20)), 128, (), False, neutre=True, glass=flute_p)
# posés sur une table ou une étagère, autour de l'origine (GlassRenderer)
centre = lambda g: [[(c[0] - .5, c[1], c[2] - .5, *c[3:]) for c in q] for q in g]
asset('verre_pose', G('m_base', *deplace_v(verre(), -8, -8)), 64, (), False, neutre=True, glass=centre(verre_p))
asset('flute_pose', G('m_base', *deplace_v(flute(), -8, -8)), 64, (), False, neutre=True, glass=centre(flute_p))

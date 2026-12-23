# Objets tenus en main. Les poses viennent des anciens modèles : garder les mêmes encombrements.
def incline(P, deg, axe='z', c=(8, 8, 8)):
    a = math.radians(deg)
    o = []
    for p in P:
        V = []
        for x, y, z in p.v:
            if axe == 'z':
                dx, dy = x - c[0], y - c[1]
                V.append((c[0] + dx * math.cos(a) - dy * math.sin(a), c[1] + dx * math.sin(a) + dy * math.cos(a), z))
            else:
                dy, dz = y - c[1], z - c[2]
                V.append((x, c[1] + dy * math.cos(a) - dz * math.sin(a), c[2] + dy * math.sin(a) + dz * math.cos(a)))
        q = Part(V, p.f, p.mat, p.smooth)
        for k in ('uv', 'group', 'brut'):
            if hasattr(p, k):
                setattr(q, k, getattr(p, k))
        o.append(q)
    return o


# téléphone : dos et appareils photo devant (-z), écran vivant posé à z = 8,4 par HeldPhoneScreen
def plaque_z(x0, y0, x1, y1, z0, z1, m, r, b=.12, n=6):
    """Plaque verticale aux coins ronds, épaisseur le long de z."""
    p = slab(x0, -y1, x1, -y0, z0, z1, m, r, b, n)
    return Part([(x, -z, y) for x, y, z in p.v], p.f, m, 40)


for n, dos, tr in (('noir', 'tel_noir', 'graphite'), ('argent', 'tel_argent', 'inox'), ('bleu', 'tel_bleu', 'tel_bleu_t'), ('bordeaux', 'tel_bordeaux', 'tel_bordeaux_t'), ('rose', 'tel_rose', 'tel_rose_t')):
    P = [plaque_z(4.8, 1.5, 11.2, 14.5, 7.64, 8.36, tr, 1.35, .16), plaque_z(4.92, 1.62, 11.08, 14.38, 7.58, 7.7, dos, 1.25, .05), plaque_z(4.95, 1.65, 11.05, 14.35, 8.3, 8.39, 'verre_noir', 1.2, .03), plaque_z(7.6, 10.6, 10.9, 14.1, 7.3, 7.66, dos, .95, .12)]
    P += [q for x, y in ((10, 13.2), (10, 11.55), (8.55, 12.4)) for q in (lathe((x, y, 7.34), FRONT, [(.68, 0), (.68, .24), (.6, .32), (.52, .32), (.5, .16)], tr, 24), lathe((x, y, 7.2), FRONT, [(.52, 0), (.3, .07), (0, .09)], 'lentille', 20))] + [lathe((8.3, 13.55, 7.3), FRONT, [(.22, 0), (.18, .05), (0, .06)], 'led_j', 12), lathe((8.3, 11.2, 7.3), FRONT, [(.14, 0), (.12, .03), (0, .03)], 'trou', 10)]
    P += [box(4.7, 10.2, 7.82, 4.85, 11.6, 8.18, tr, .05), box(4.7, 8.4, 7.82, 4.85, 9.8, 8.18, tr, .05), box(11.15, 9.3, 7.82, 11.3, 11.2, 8.18, tr, .05), box(7.3, 1.44, 7.86, 8.7, 1.6, 8.14, 'trou', .05)] + [cyl((8 + s * (1.15 + i * .28), 1.56, 8), .09, .08, 'trou', DOWN, 8, .02) for s in (-1, 1) for i in range(4)]
    P += devant('logo_tel' + ('_fonce' if n == 'argent' else ''), 7.05, 6.1, 8.95, 8.0, 7.565)
    asset('item_iphone_' + n, P, 256, (), neutre((8, 8, 8), 16, yaw=25, pitch=12), neutre=True)

# écouteurs : un étui ouvert n'est pas utile en main, juste la paire
def oreille(x, s):
    return [loft(x, 8, [(.4, .4, 2, 0)], 'blanc', 8)][:0] + [lathe((x, 12, 7.6), (s * .25, .1, 1), [(0, -2.1), (1.4, -1.7), (2.1, -.5), (2.1, .5), (1.5, 1.6), (1.05, 2.1)], 'blanc', 26), lathe((x, 12, 7.6), (s * .25, .1, 1), [(1.05, 2.0), (1.5, 2.3), (1.55, 2.9), (1.1, 3.4), (.5, 3.5), (.45, 3.0), (0, 3.0)], 'plastique_gris', 22), tube([(x - s * .3, 11.8, 6.4), (x - s * .5, 9.6, 6.2), (x - s * .5, 1.6, 6.4), (x - s * .5, .7, 6.4)], .85, 'blanc', 18), lathe((x - s * .5, .8, 6.4), DOWN, [(.85, 0), (.85, .25), (.6, .35), (0, .35)], 'chrome', 18), box(x - s * .5 - .25, 6.4, 5.45, x - s * .5 + .25, 8.6, 5.62, 'peint_g', .06), box(x - .5, 12.6, 5.35, x + .5, 13.0, 5.7, 'trou', .05)]


asset('item_airpods', oreille(3.6, 1) + oreille(12.4, -1), 256, (), neutre((8, 7.5, 7.6), 20), neutre=True)
tl = [slab(5.4, 1, 10.6, 15, 0, 1, 'coque', 1.3, .3)]
tl = [Part([(x, z, 8.5 - y) for x, y, z in p.v], p.f, p.mat, p.smooth) for p in tl]
tl += [cyl((9.7, 14, 7.55), .42, .14, 'led_r', FRONT, 16, .04), lathe((8, 10.9, 7.52), FRONT, [(1.9, 0), (1.9, .1), (1.7, .18), (1.1, .14), (1.05, .05)], 'graphite', 30), lathe((8, 10.9, 7.52), FRONT, [(.95, 0), (.9, .12), (0, .16)], 'peint_g', 22)] + [box(x - .55, y - .3, 7.36, x + .55, y + .3, 7.6, 'peint_g', .14) for x in (6.6, 8, 9.4) for y in (8, 7)] + [box(6, 4.2, 7.36, 6.9, 6, 7.6, 'graphite', .2), box(9.1, 4.2, 7.36, 10, 6, 7.6, 'graphite', .2), box(7.4, 4.7, 7.36, 8.6, 5.5, 7.6, 'rouge_v', .15)] + devant('logo_enceinte', 6.7, 2, 9.3, 2.65, 7.47)
for p in tl:
    p.v = [(16 - x, y, 16 - z) for x, y, z in p.v]  # touches vers +z : c'est le côté que voit la main
asset('item_remote', tl, 128, (), neutre((8, 8, 8), 17, yaw=20, pitch=10), neutre=True)
cas = [tube(arc((8, 9.6, 8), 8.3, 0, 180, ((1, 0, 0), (0, .85, 0)), 22), .55, 'coque', 12), tube(arc((8, 9.5, 8), 7.7, 30, 150, ((1, 0, 0), (0, .85, 0)), 16), .75, 'simili', 14)]
for s in (-1, 1):
    X = 8 + s * 7.9
    cas += [box(X - .45, 8, 7.2, X + .45, 11.6, 8.8, 'graphite', .2)]
cas += [lathe((15.4, 8.5, 8), EST, [(0, 0), (1.9, 0), (2.4, .2), (2.4, .9), (2.2, 1.5), (1.6, 1.9), (0, 1.95)], 'coque', 26), lathe((15.5, 8.5, 8), OUEST, [(2.35, 0), (2.5, .3), (2.3, .9), (1.3, .95), (1.2, .4), (0, .4)], 'simili', 26), box(-.8, 6.9, 6.2, .1, 10.1, 9.8, 'simili', .4)]
cas += [tube(bezier((16.6, 7.4, 7), (16.9, 3.6, 4.6), (16.8, 2.4, 1), (13.4, 2.5, -.5), 16), .28, 'graphite', 10), lathe((12.6, 2.6, -.7), (-1, 0, -.12), [(0, -1), (.7, -.9), (1.05, -.2), (1.1, .8), (.9, 1.7), (.4, 2.2), (0, 2.25)], 'caoutchouc', 18)]
asset('item_headset', cas, 256, (), neutre((8, 9, 5), 23), neutre=True)
cm = [cyl((8, 0, 8), 3, .7, 'blanc', seg=28, b=.2), tour((8, .6, 8), [(1.3, 0), (.75, .6), (.6, 5), (.85, 5.5), (0, 5.6)], 'blanc', seg=18), box(6, 6.2, 4.4, 10, 9.5, 12, 'blanc', .5), box(5.7, 9.4, 3.2, 10.3, 9.8, 11, 'blanc', .16), box(6.3, 6.5, 4.25, 9.7, 9.2, 4.6, 'coque', .3), lathe((8, 7.85, 4.35), FRONT, [(1.05, 0), (1.05, .35), (.85, .45), (.8, .2)], 'graphite', 22), lathe((8, 7.85, 4.25), FRONT, [(.8, 0), (.55, .16), (0, .2)], 'lentille', 20)]
asset('item_camera', cm, 128, (), neutre((8, 5, 8), 17), neutre=True)

# ------------------------------------------------------------------ friandises
rs = np.random.RandomState(8)


def mais(n, cx, cz, r, y0, y1):
    o = []
    for i in range(n):
        a, q = rs.rand() * 6.28, r * rs.rand() ** .5
        k = .72 * (.75 + .5 * rs.rand())
        y = y0 + (y1 - y0) * (1 - (q / r) ** 2) * (.7 + .3 * rs.rand())
        o.append(lathe((cx + q * math.cos(a), y, cz + q * math.sin(a)), rs.rand(3) * 2 - 1, [(0, -k), (k * .8, -k * .55), (k, 0), (k * .55, k * .25), (k * .75, k * .7), (0, k)], 'mais', 6))
    return o


def seau_pop(x0, y0, y1, r0, r1, n):
    return manchon('popcorn', 8, 8, y0, y1, r0, r1, 28) + [tour((8, y0, 8), [(0, 0), (r0, 0), (r0 + .0, .02)], 'blanc', seg=28), lathe((8, y1, 8), UP, [(r1 - .05, -.15), (r1 + .18, 0), (r1 + .18, .2), (r1 - .1, .25), (r1 - .2, -.4), (0, -.4)], 'blanc', 28)] + mais(n, 8, 8, r1 - .5, y1 + .1, y1 + 1.9)


asset('item_popcorn_large', seau_pop(8, 2, 10.6, 3.0, 3.8, 74), 256, (), neutre((8, 7, 8), 16), neutre=True)
asset('item_popcorn_small', seau_pop(8, 2, 8, 2.2, 2.8, 44), 256, (), neutre((8, 6, 8), 12), neutre=True)
asset('item_cinema_soda', manchon('soda', 8, 8, 2, 11.4, 2.3, 3.1, 28) + [tour((8, 2, 8), [(0, 0), (2.3, 0)], 'blanc', seg=28), tour((8, 11.3, 8), [(3.1, 0), (3.35, .1), (3.35, .5), (3.0, .75), (2.7, 1.2), (.5, 1.25), (0, 1.2)], 'blanc', seg=28), tube([(8.2, 10, 8), (8.2, 13.6, 8), (8.6, 14.4, 7.6), (9.9, 15.8, 6.6)], .38, 'rouge_v', 12)], 256, (), neutre((8, 9, 8), 18), neutre=True)
sachet = Part([(x, y, z) for x, y, z in ((4, 2.6, 8), (12, 2.6, 8), (12, 3.4, 8), (4, 3.4, 8))], [(0, 1, 2, 3)], 'blanc', 20)
V, F = [], []
for j in range(9):
    for i in range(9):
        u, v = i / 8, j / 8
        V.append((4 + 8 * u, 3 + 10 * v, 8 - 1.6 * (math.sin(math.pi * u) * math.sin(math.pi * v)) ** .5))
F = [(j * 9 + i, j * 9 + 9 + i, j * 9 + 10 + i, j * 9 + 1 + i) for j in range(8) for i in range(8)]
av = Part(V, F, 'img:' + img('bonbons'), 70)
av.uv = [(1 - (x - 4) / 8, (y - 3) / 10) for x, y, z in V]
ar_ = Part([(x, y, 16 - z) for x, y, z in V], [f[::-1] for f in F], 'img:' + img('bonbons'), 70)
ar_.uv = [((x - 4) / 8, (y - 3) / 10) for x, y, z in V]
asset('item_candy_bag', G('i_bonbons', av, ar_) + [q for y0, y1 in ((2.2, 3.05), (12.95, 14)) for q in [box(3.8, y0, 7.75, 12.2, y1, 8.25, 'fraise', .1)] + [box(3.8, y0 + .2 + k * .28, 7.66, 12.2, y0 + .32 + k * .28, 8.34, 'fraise', 0) for k in range(3)]], 256, (), neutre((8, 8, 8), 16, yaw=20, pitch=10), neutre=True)
pain = lambda s: loft(8, 8 + s * 1.55, [(.1, .1, 2.2, 4.5), (4.2, .8, 2.4, 4.7), (5.1, 1.25, 2.6, 5.7), (5.2, 1.3, 2.6, 6.8), (4.9, 1.05, 2.4, 7.7), (.1, .1, 2, 8.0)], 'pain', 30)
asset('item_hotdog', [pain(-1), pain(1), box(3.4, 4.6, 6.8, 12.6, 5.6, 9.2, 'pain', .4), tube([(2.1, 7.0, 8), (2.4, 7.0, 8), (3.1, 7, 8), (12.9, 7, 8), (13.6, 7.0, 8), (13.9, 7.0, 8)], 1.15, 'saucisse', 20, radii=[.4, .85, 1.15, 1.15, .85, .4]), tube([(3 + i * .25, 8.12 + .1 * math.cos(i), 8 + .62 * math.sin(i * .9)) for i in range(41)], .25, 'moutarde', 8)], 256, (), neutre((8, 6.6, 8), 15), neutre=True)
boules = lambda x, z, y, r, m: lathe((x, y, z), UP, [(0, -r * .7), (r * .9, -r * .45), (r * 1.04, -r * .1), (r * .98, r * .2), (r * .8, r * .62), (r * .4, r * .93), (0, r)], m, 22)
asset('item_ice_cream_cup', [tour((8, 4, 8), [(0, 0), (2.1, 0), (2.8, 4.1), (3.05, 4.2), (3.05, 4.5), (2.8, 4.5), (2.7, 4.1), (0, 4.0)], 'turquoise', seg=30), lathe((8, 5.2, 8), UP, [(2.31, 0), (2.34, .02), (2.55, 1.5), (2.52, 1.52)], 'blanc', 30), boules(6.7, 7.4, 9.2, 1.75, 'vanille'), boules(9.3, 7.6, 9.2, 1.75, 'fraise'), boules(8, 8.9, 10, 1.7, 'chocolat'), tube([(9, 9, 9.4), (10.5, 14, 9.8)], .22, 'rouge_v', 10), boules(8, 7.4, 11.4, .55, 'rouge_v')], 256, (), neutre((8, 8.5, 8), 14), neutre=True)
nc = [box(2, 4, 3, 14, 4.5, 13, 'carton', .1), box(2, 4.3, 3, 14, 6.4, 3.45, 'carton', .1), box(2, 4.3, 12.55, 14, 6.4, 13, 'carton', .1), box(2, 4.3, 3, 2.45, 6.4, 13, 'carton', .1), box(13.55, 4.3, 3, 14, 6.4, 13, 'carton', .1), box(9.6, 4.3, 3.2, 10, 6.4, 12.8, 'carton', .08), box(9.9, 4.4, 3.4, 13.6, 5.7, 12.6, 'fromage', .3)]
for i in range(15):
    x, z, y, a, t = 3.2 + rs.rand() * 5.2, 4.2 + rs.rand() * 7.6, 5.0 + (i % 4) * .55, rs.rand() * 360, rs.rand() * 40 - 20
    tri = Part([(x + 1.75 * math.cos(k * 2.094), y + h + .15 * math.cos(k * 2.09), z + 1.75 * math.sin(k * 2.094)) for h in (0, .22) for k in range(3)], [(0, 1, 2), (5, 4, 3), (0, 3, 4, 1), (1, 4, 5, 2), (2, 5, 3, 0)], 'nacho', 10)
    nc.append(spin_x(spin_y(tri, a, x, z), t, y, z))
nc += [lathe((5.2 + i * 1.3, 7.1 - i * .15, 6.5 + i * 1.5), UP, [(0, .3), (.7, .2), (.9, 0), (.6, -.1), (0, -.1)], 'fromage', 12) for i in range(3)]
asset('item_nachos', nc, 256, (), neutre((8, 5.5, 8), 17), neutre=True)
# moulure du cadre photo : un bloc de long, étirée à la taille du cadre par PhotoFrameRenderer
asset('cadre_photo', G('m_barre', Part([(x, y, z) for x in (0, 16) for y, z in ((0, 0), (0, -1.3), (3, -1.7), (7, -1.7), (10, -1.0), (13, -1.15), (16, -.55), (16, 0))], [(i, (i + 1) % 8, 8 + (i + 1) % 8, 8 + i) for i in range(8)], 'noyer_h', 30)), 128, (), False, neutre=True)

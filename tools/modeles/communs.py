# Outils communs aux modèles des modules multimedia, economie, vehicules et persomanager. Exécuté par mobilier/tools/blender/modeles.py.
# Cotes en pixels, avant au nord (-z). Groupes : m_<pièce> = mobile, dessinée par un moteur ; i_<image> = image nette, posée sans cuisson ; teinte = colorée en jeu.
UP, DOWN, FRONT, BACK, EST, OUEST = (0, 1, 0), (0, -1, 0), (0, 0, -1), (0, 0, 1), (1, 0, 0), (-1, 0, 0)
IMG = os.path.abspath(A) + '/textures/block/b3d/img/'
G = lambda n, *p: group([q for x in p for q in (x if isinstance(x, list) else [x])], n)
T = lambda *p: G('teinte', *p)
MATS.update({
    'coque': ((0.030, 0.031, 0.034), 0.0, 0.38, 0.2), 'coque_m': ((0.055, 0.057, 0.062), 0.0, 0.62, 0.0), 'graphite': ((0.10, 0.105, 0.115), 0.5, 0.40, 0.0),
    'dalle': ((0.010, 0.011, 0.013), 0.0, 0.10, 0.8), 'moquette': ((0.024, 0.024, 0.026), 0.0, 0.95, 0.0), 'maille': ((0.035, 0.036, 0.039), 0.4, 0.55, 0.0),
    'cone': ((0.022, 0.022, 0.024), 0.0, 0.70, 0.0), 'suspension': ((0.014, 0.014, 0.015), 0.0, 0.45, 0.1), 'aubergine': ((0.17, 0.035, 0.30), 0.0, 0.9, 0.0),
    'velours_r': ((0.36, 0.018, 0.022), 0.0, 0.9, 0.0), 'simili': ((0.030, 0.030, 0.033), 0.0, 0.38, 0.15), 'simili_r': ((0.42, 0.025, 0.022), 0.0, 0.36, 0.2),
    'or': ((0.86, 0.62, 0.24), 1.0, 0.18, 0.0), 'blanc': ((0.80, 0.80, 0.79), 0.0, 0.28, 0.25), 'rouge_v': ((0.60, 0.022, 0.025), 0.0, 0.25, 0.5),
    'jaune_s': ((0.88, 0.56, 0.02), 0.0, 0.4, 0.2), 'beton': ((0.40, 0.39, 0.37), 0.0, 0.85, 0.0), 'bleu_p': ((0.02, 0.05, 0.26), 0.0, 0.32, 0.4), 'vert_f': ((0.055, 0.10, 0.045), 0.0, 0.4, 0.2),
    'verre_v': ((0.018, 0.115, 0.040), 0.0, 0.05, 1.0), 'verre_b': ((0.14, 0.050, 0.012), 0.0, 0.05, 1.0), 'verre_c': ((0.70, 0.78, 0.82), 0.0, 0.05, 1.0), 'verre_bl': ((0.10, 0.28, 0.62), 0.0, 0.05, 1.0),
    'ambre': ((0.75, 0.33, 0.03), 0.0, 0.10, 0.8), 'mousse': ((0.86, 0.82, 0.72), 0.0, 0.8, 0.0), 'glace': ((0.72, 0.85, 0.92), 0.0, 0.10, 0.8), 'liege': ((0.50, 0.32, 0.17), 0.0, 0.8, 0.0),
    'pain': ((0.62, 0.34, 0.11), 0.0, 0.55, 0.1), 'saucisse': ((0.42, 0.10, 0.05), 0.0, 0.30, 0.4), 'moutarde': ((0.88, 0.60, 0.03), 0.0, 0.35, 0.4), 'mais': ((0.92, 0.80, 0.50), 0.0, 0.75, 0.0), 'nacho': ((0.86, 0.53, 0.12), 0.0, 0.65, 0.0),
    'fromage': ((0.92, 0.55, 0.04), 0.0, 0.20, 0.6), 'vanille': ((0.88, 0.80, 0.62), 0.0, 0.55, 0.1), 'fraise': ((0.85, 0.38, 0.45), 0.0, 0.55, 0.1), 'turquoise': ((0.16, 0.55, 0.62), 0.0, 0.4, 0.2), 'carton': ((0.62, 0.02, 0.025), 0.0, 0.6, 0.0),
    'led_b': ((0.85, 0.95, 1.0), 0.0, 0.4, 0.0), 'led_c': ((0.05, 0.75, 1.0), 0.0, 0.4, 0.0), 'led_j': ((1.0, 0.80, 0.48), 0.0, 0.4, 0.0), 'led_r': ((1.0, 0.05, 0.04), 0.0, 0.4, 0.0), 'led_v': ((0.10, 1.0, 0.30), 0.0, 0.4, 0.0), 'led_uv': ((0.42, 0.10, 1.0), 0.0, 0.4, 0.0),
    'grille_m': ((0.45, 0.46, 0.48), 1.0, 0.42, 0.0), 'alu_g': ((0.62, 0.63, 0.65), 1.0, 0.34, 0.0),
    'cola': ((0.030, 0.010, 0.006), 0.0, 0.05, 1.0), 'grenadine': ((0.45, 0.010, 0.030), 0.0, 0.05, 1.0), 'jus_o': ((0.90, 0.36, 0.02), 0.0, 0.08, 0.8), 'jus_p': ((0.80, 0.58, 0.08), 0.0, 0.08, 0.8), 'pastis': ((0.85, 0.72, 0.12), 0.0, 0.06, 1.0), 'champagne': ((0.88, 0.68, 0.28), 0.0, 0.08, 0.8), 'curacao': ((0.05, 0.42, 0.72), 0.0, 0.06, 0.9), 'vert_b': ((0.05, 0.30, 0.07), 0.0, 0.35, 0.3),
    'vide_v': ((0.16, 0.34, 0.20), 0.0, 0.05, 1.0), 'vide_b': ((0.36, 0.22, 0.12), 0.0, 0.05, 1.0), 'vide_c': ((0.78, 0.84, 0.87), 0.0, 0.05, 1.0),
    'liquide': ((0.80, 0.80, 0.80), 0.0, 0.15, 0.4),
    'velours_n': ((0.10, 0.10, 0.105), 0.0, 0.8, 0.0), 'chocolat': ((0.12, 0.050, 0.025), 0.0, 0.5, 0.1),
    'tel_noir': ((0.040, 0.041, 0.045), 0.0, 0.30, 0.3), 'tel_argent': ((0.74, 0.75, 0.76), 0.0, 0.28, 0.3), 'tel_bleu': ((0.10, 0.20, 0.42), 0.0, 0.28, 0.3), 'tel_bleu_t': ((0.16, 0.28, 0.52), 1.0, 0.28, 0.0), 'tel_bordeaux': ((0.26, 0.025, 0.055), 0.0, 0.28, 0.3), 'tel_bordeaux_t': ((0.40, 0.06, 0.10), 1.0, 0.28, 0.0), 'tel_rose': ((0.80, 0.46, 0.54), 0.0, 0.28, 0.3), 'tel_rose_t': ((0.88, 0.58, 0.64), 1.0, 0.28, 0.0),
    'ardoise': ((0.030, 0.034, 0.036), 0.0, 0.85, 0.0), 'pierre_c': ((0.30, 0.29, 0.28), 0.0, 0.8, 0.0), 'prune': ((0.20, 0.09, 0.26), 0.0, 0.40, 0.2), 'brique': ((0.32, 0.075, 0.065), 0.0, 0.40, 0.2),
    'lentille': ((0.16, 0.24, 0.40), 0.3, 0.05, 1.0), 'diffuseur': ((0.90, 0.88, 0.82), 0.0, 0.5, 0.1), 'granit': ((0.030, 0.030, 0.034), 0.0, 0.10, 0.7), 'marbre_n': ((0.024, 0.024, 0.028), 0.0, 0.10, 0.7),
    'peint_g': ((0.36, 0.38, 0.41), 0.0, 0.42, 0.1), 'anthracite': ((0.070, 0.076, 0.085), 0.0, 0.45, 0.1), 'toile': ((0.55, 0.55, 0.54), 0.0, 0.9, 0.0), 'capitons': ((0.032, 0.030, 0.034), 0.0, 0.36, 0.2),
})
EMIS.update(led_b=2.6, led_c=2.2, led_j=2.2, led_r=1.8, led_v=1.6, led_uv=2.4)


def img(n):
    return IMG + n + '.png'


def _face(n, p, cuit):
    d = decal(*p, img(n))
    return [d] if cuit else G('i_' + n, d)


def devant(n, x0, y0, x1, y1, z, cuit=False):
    return _face(n, [(x1, y0, z), (x0, y0, z), (x0, y1, z), (x1, y1, z)], cuit)


def derriere(n, x0, y0, x1, y1, z, cuit=False):
    return _face(n, [(x0, y0, z), (x1, y0, z), (x1, y1, z), (x0, y1, z)], cuit)


def dessus(n, x0, z0, x1, z1, y, cuit=False):
    """Lisible depuis l'avant."""
    return _face(n, [(x1, y, z0), (x0, y, z0), (x0, y, z1), (x1, y, z1)], cuit)


def cote(n, s, y0, z0, y1, z1, x, cuit=False):
    """Côté est (s = 1) ou ouest (s = -1)."""
    a, b = (z1, z0) if s > 0 else (z0, z1)
    return _face(n, [(x, y0, a), (x, y0, b), (x, y1, b), (x, y1, a)], cuit)


def manchon(n, cx, cz, y0, y1, r0, r1, seg=24, cuit=False):
    """Étiquette qui fait le tour ; le milieu de chaque moitié regarde l'avant et l'arrière."""
    V, U, Q = [], [], []
    for k in range(seg + 1):
        t = 2 * math.pi * k / seg
        for r, y, v in ((r0, y0, 0), (r1, y1, 1)):
            V.append((cx + r * math.cos(t), y, cz - r * math.sin(t)))
            U.append((k / seg, v))
    for k in range(seg):
        a = 2 * k
        Q.append((a + 2, a, a + 1, a + 3))
    p = Part(V, Q, 'img:' + img(n), 60)
    A3 = np.array([V[i] for i in Q[0]])
    nrm = np.cross(A3[1] - A3[0], A3[3] - A3[0])
    c = A3.mean(0) - np.array((cx, A3.mean(0)[1], cz))
    if np.dot(nrm, c) < 0:
        p.f = [q[::-1] for q in p.f]
    p.uv = U
    return [p] if cuit else G('i_' + n, p)


def tour(c, prof, m, axe=UP, seg=24, smooth=40.0):
    return lathe(c, axe, prof, m, seg, smooth)


def cyl(c, r, h, m, axe=UP, seg=20, b=.12):
    return lathe(c, axe, [(0, 0), (r - b, 0), (r, b), (r, h - b), (r - b, h), (0, h)], m, seg, 40)


def tige(a, b, r, m, seg=10):
    return tube([a, b], r, m, seg)


def vis(x, y, z, axe=FRONT, r=.28, m='inox'):
    return lathe((x, y, z), axe, [(r, 0), (r, .06), (r * .6, .14), (0, .14)], m, 8)


def pieds(x0, z0, x1, z1, y=0, h=.7, r=.8, m='caoutchouc'):
    return [cyl((x, y, z), r, h, m, seg=12) for x in (x0, x1) for z in (z0, z1)]


def hp(x, y, z, r, dome=.42, m='cone', axe=FRONT, seg=28, bague='graphite'):
    """Haut-parleur : saladier, suspension en bourrelet, cône creux, cache-noyau."""
    o = [lathe((x, y, z), axe, [(r * 1.12, 0), (r * 1.12, .22), (r * 1.05, .34), (r * .98, .30), (r * .96, .12)], bague, seg),
         lathe((x, y, z), axe, [(r * .97, .10), (r * .92, .32), (r * .85, .32), (r * .80, .08)], 'suspension', seg),
         lathe((x, y, z), axe, [(r * .81, .10), (r * dome, -r * .28), (r * dome * .95, -r * .26)], m, seg),
         lathe((x, y, z), axe, [(r * dome, -r * .28), (r * dome * .8, -r * .12), (r * dome * .4, -r * .03), (0, 0)], 'suspension', 18)]
    return o + [vis(x + r * 1.05 * math.cos(a) * .99, y + r * 1.05 * math.sin(a) * .99, z - .3, axe, r * .045, 'inox') for a in (math.pi / 4 + k * math.pi / 2 for k in range(4))] if axe == FRONT else o


def ailettes(x0, y0, z0, x1, y1, z1, n, m='coque_m', sens='y', e=.35):
    """Persiennes d'aération, en relief."""
    o = []
    for i in range(n):
        t = (i + .5) / n
        if sens == 'y':
            y = y0 + (y1 - y0) * t
            o.append(box(x0, y - e / 2, z0, x1, y + e / 2, z1, m, 0))
        elif sens == 'x':
            x = x0 + (x1 - x0) * t
            o.append(box(x - e / 2, y0, z0, x + e / 2, y1, z1, m, 0))
        else:
            z = z0 + (z1 - z0) * t
            o.append(box(x0, y0, z - e / 2, x1, y1, z + e / 2, m, 0))
    return o


def lyre(x0, x1, y0, y1, z, m='graphite', l=1.6, e=.5):
    """Étrier en U : deux joues et une traverse en haut."""
    return [box(x0, y0, z - l / 2, x0 + e, y1, z + l / 2, m, .1), box(x1 - e, y0, z - l / 2, x1, y1, z + l / 2, m, .1), box(x0, y1 - e, z - l / 2, x1, y1, z + l / 2, m, .1)]


def molette(x, y, z, r=.9, axe=OUEST, m='coque'):
    return lathe((x, y, z), axe, [(0, 0), (r, 0), (r, .5), (r * .7, .8), (0, .8)], m, 12)


def coussin(x0, y0, z0, x1, y1, z1, m, b=.9):
    return box(x0, y0, z0, x1, y1, z1, m, b)


def neutre(c=(8, 8, 8), span=25, **k):
    return dict(c=c, span=span, **k)


def bouteille(x, z, r, h, verre, bouchon, y=0, et=None, seg=20, col=.42, haut=.62, k=1.0, bouch=None):
    """Bouteille : fond creusé, épaule ronde, col, bague, bouchon et étiquette."""
    rc, he = r * col, h * haut
    o = [tour((x, y, z), [(0, .2 * k), (r * .7, .05 * k), (r * .92, 0), (r, .3 * k), (r, he), (r * .95, he + r * .35), (r * .72, he + r * .8), (rc * 1.15, he + r * 1.3), (rc, he + r * 1.7), (rc, h - .9 * k), (rc * 1.22, h - .85 * k), (rc * 1.22, h - .5 * k), (rc, h - .45 * k), (0, h - .45 * k)], verre, seg=seg)]
    o.append(tour((x, y + h - .75 * k, z), [(rc * 1.25, 0), (rc * 1.3, .1 * k), (rc * 1.3, .95 * k), (rc * 1.1, 1.1 * k), (0, 1.1 * k)], bouchon, seg=14))
    if et:
        o += manchon(et, x, z, y + he * .2, y + he * .86, r + .04, r + .04, seg)
    return o

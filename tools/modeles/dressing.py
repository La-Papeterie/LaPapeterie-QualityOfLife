# Armoires de PersoManager : deux blocs de haut, un modèle par moitié. Pleines sur les côtés et derrière.
def moitie(haut, m, plaque, image, miroir=False):
    o = [box(0, 0, 1.2, 16, 16, 16, m, 0)]
    y0, y1 = (0, 14.4) if haut else (1.4, 16)
    if haut:
        o += [box(-.0, 14.4, .15, 16, 16, 16, m, .12), box(.2, 14.2, .5, 15.8, 14.5, 1.4, m, .05)]
    else:
        o += [box(0, 0, .9, 16, 1.4, 1.4, m, .1)]
    for x0, x1 in ((.25, 7.92), (8.08, 15.75)):
        a, b = y0 + (0 if haut else .15), y1 - (.15 if haut else 0)
        o += [box(x0, a, .55, x1, b, 1.3, m, 0)]
        # montants continus d'une moitié à l'autre, traverses aux deux bouts
        o += [box(x0, a, .2, x0 + 1.4, b, .6, m, .06), box(x1 - 1.4, a, .2, x1, b, .6, m, .06)]
        ty = b - 1.4 if haut else a
        o += [box(x0 + 1.35, ty, .2, x1 - 1.35, ty + 1.4, .6, m, .06), box(x0 + 1.35, (a if haut else b - 1), .2, x1 - 1.35, (a + 1 if haut else b), .6, m, .06)]
    px = (7.1, 8.9)
    if haut:
        o += [tube([(x, .0, .25), (x, .0, -.35), (x, 3.4, -.35), (x, 3.4, .25)], .2, 'or', 10) for x in px]
        if miroir:
            o += [box(9.6, 1.2, .42, 14.2, 12.7, .6, 'miroir', .03)]
        elif image:
            o += [box(4.1, 4.4, -.02, 11.9, 9.9, .5, plaque, .15)] + devant(image, 4.6, 4.85, 11.4, 9.45, -.04)
    else:
        o += [tube([(x, 16, -.35), (x, 13.2, -.35), (x, 13.2, .25)], .2, 'or', 10) for x in px]
    return o


for n, m, im in (('armoire', 'noyer', None), ('dressing_bas', 'emaille_vert', 'bas'), ('dressing_chapeaux', 'prune', 'chapeau'), ('dressing_chaussures', 'brique', 'chaussure'), ('dressing_hauts', 'emaille_bleu', 'haut')):
    asset(n + '_lower', moitie(False, m, 'or', im), 256, ('sol',), neutre((8, 8, 8), 26), suite=[(0, 1, 0)])
    asset(n + '_upper', moitie(True, m, 'or', im, im is None), 256, (), neutre((8, 8, 8), 26), suite=[(0, -1, 0)])

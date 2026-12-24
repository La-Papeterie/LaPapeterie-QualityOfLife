"""Clio 2, 3, 4 et 5 : modèles, textures cuites par couleur, icônes, définitions MTS et place de l'écran et des rétroviseurs.

Depuis vehicules/ : "C:/Program Files/Blender Foundation/Blender 5.3/blender.exe" -b --factory-startup -P tools/routiers/voitures.py -- [noms...] [--vite]
"""
import json, math, os, sys
sys.path[:0] = [os.path.dirname(os.path.abspath(__file__)), os.path.join(os.path.dirname(os.path.abspath(__file__)), '..', 'chantier')]
import numpy as np
from coque import *
from atelier import *

S = 1.2    # comme dans les autres packs : les joueurs de Minecraft sont larges : toutes les voitures des packs sont un peu agrandies

ROUES_Y = .302


def ailes(c):
    """Ailes légèrement gonflées autour des roues, plus le galbe propre au modèle."""
    def f(z, y):
        d = 0
        for q in (0, c['wb']):
            r = math.hypot(z - q, (y - ROUES_Y) * .95) - c['arche']
            d = max(d, c.get('aile', .018) * math.exp(-(r / .085) ** 2))
        return d + (c['galbe_portes'](z, y) if 'galbe_portes' in c else 0)
    return f


def clio(c):
    c['cotes'] = {}
    zav, L = c['wb'], dict(c['caisse'], relief=ailes(c))
    B = Coque(**L)
    G = Coque(**c['pavillon'])
    o = {}
    P = lambda n: o.setdefault(n, [])

    def range_(d, ref=None, double=True):
        for e, polys in d.items():
            n, m = e.split('|') if '|' in e else ('caisse', e)
            polys = oriente(polys, ref)
            vitre = m in ('vitre',)
            for g in ('', 'd'):
                q = polys if not g else miroir(polys)
                nom = n if not n.startswith('door') else n + ('l' if not g else 'r')
                if vitre:
                    nom = 'translucent_' + nom
                elif m in LUMIERES:
                    nom = LUMIERES[m] + ('' if m not in ('cligno',) else ('_g' if not g else '_d'))
                P(nom).append((q, m))
                if double and m in ('peinture', 'noir') and (n != 'caisse' or ref == 'pav'):
                    P(nom).append((interieur(q, .028), 'garniture'))
                if vitre:
                    P(nom).append((interieur(q, .004), 'vitre'))
    # ---- caisse : passages de roues, joints, optiques
    r = [('c', cercle((z, ROUES_Y + .005), c['arche'] + .022, 40), 'bordure') for z in (0, zav)] + c['r_caisse'] + [('c', cercle((z, ROUES_Y + .005), c['arche'], 40), None) for z in (0, zav)]
    range_(decoupe(B, r, 'peinture', 66, 0, ts=[0, .05, .12, .2, .3, .4, .5, .6, .7, .8, .88, .94, .98, 1]))
    q, X, Z = B.contour(1)
    zc = c['capot']
    P('caisse' if False else 'hood').append((deux(oriente(dessus(B, zc, 9, c['bombe'], 66, 10, c.get('nervure')), 'haut')), 'peinture'))
    P('hood').append((interieur(deux(oriente(dessus(B, zc, 9, c['bombe'], 24, 6), 'haut')), .02), 'garniture'))
    P('caisse').append((deux(oriente(anneau(B, G, zc + .02), 'haut')), 'peinture'))
    P('caisse').append((interieur(P('caisse')[-1][0], .012), 'garniture'))
    # ---- pavillon
    range_(decoupe(G, c['r_pavillon'], 'peinture', 60, 0, ts=[0, .06, .15, .3, .45, .6, .75, .87, .94, .98, 1]), 'pav')
    toit = deux(oriente(dessus(G, -9, 9, c['toit'], 60, 8, fondu=(.45, .35)), 'haut'))
    P('caisse').append((toit, c.get('m_toit', 'peinture')))
    P('caisse').append((interieur(toit, .03), 'ciel'))
    # ---- dessous et passages de roues
    b0 = [B.p(a, 0) for a in np.linspace(0, 1, 40)]
    P('caisse').append((deux([[tuple(b0[i]), tuple(b0[i + 1]), (0, b0[i + 1][1], b0[i + 1][2]), (0, b0[i][1], b0[i][2])] for i in range(39)]), 'dessous'))
    P('caisse').append((interieur(P('caisse')[-1][0], .03), 'moquette'))
    for z in (0, zav):
        A = c['arche'] + .004
        arc = [(ROUES_Y + .005 + A * math.sin(t), z + A * math.cos(t)) for t in np.linspace(-.30, math.pi + .30, 26)]
        bord = [float(B.p(*B.cote(q, y))[0]) - .006 for y, q in arc]
        P('caisse').append((deux([[(bord[i], *arc[i]), (.52, *arc[i]), (.52, *arc[i + 1]), (bord[i + 1], *arc[i + 1])] for i in range(25)]), 'dessous'))
        P('caisse').append((interieur(P('caisse')[-1][0], .012), 'moquette'))
        P('caisse').append((deux([[(.52, *arc[i]), (.52, *arc[i + 1]), (.52, ROUES_Y, z)] for i in range(25)]), 'dessous'))
        P('caisse').append((interieur(P('caisse')[-1][0], .012), 'moquette'))
    habitacle(c, B, G, P)
    c['plus'](c, B, G, P)
    w = float(B.large(.5))
    c['cotes'].update(S=S, wb=zav, ar=c['ar'], long=float(B.avant(.35)), larg=w, voie=float(B.large(.3)) - .10, capot=[float(B.haut(zc)), zc], hayon=[float(G.haut(-.3)) - .03, -.27], bas=float(B.bas(1)), ceinture=float(B.haut(1)), toit=float(G.haut(.9)) + c['toit'],
                      charniere_av=[float(B.p(*B.cote(2.15, .7))[0]), 2.17 * zav / 2.58], charniere_ar=[w, 1.065 * zav / 2.58], siege=[c['hab']['x'], .30 + .115, c['hab'].get('siege', 1.10) - .06], phare=[.60, .64, float(B.avant(.6)) - .10], feu=[.62, .80, -c['ar'] + .06])
    return o


def habitacle(c, B, G, P):
    """Plancher, planche de bord, volant, console, seuils : ce que voit le conducteur."""
    H = c['hab']
    zt, yt, w = H['z'], H['y'], H['w']
    f = lambda pts, x0, x1, m, b=.012: P('caisse').append((solide(profil([(y, z) for y, z in pts], x0, x1, m, b)), m))
    f([(.24, -.35), (.24, .40), (.27, .40), (.27, -.35)], -.51, .51, 'moquette', 0)
    f([(.24, .40), (.24, zt + .30), (.27, zt + .30), (.27, .40)], -.76, .76, 'moquette', 0)
    f([(.24, zt + .24), (.24, zt + .30), (yt - .05, zt + .42), (yt - .05, zt + .36)], -.76, .76, 'moquette', 0)  # tablier
    f([(.27, -.42), (.27, -.2), (.62, -.25), (.62, -.42)], -.62, .62, 'moquette')                     # derrière la banquette
    # planche de bord : dessus souple, bandeau, bas
    f([(yt - .30, zt + .10), (yt - .10, zt - .02), (yt - .02, zt - .03), (yt + .015, zt + .02), (yt + .03, zt + .16), (yt + .02, zt + .46), (yt - .30, zt + .46)], -w, w, H['m'], .02)
    f([(yt - .145, zt + .0), (yt - .075, zt - .036), (yt - .055, zt - .036), (yt - .055, zt + .05), (yt - .145, zt + .05)], -w + .02, w - .02, H['bandeau'], .006)
    f([(yt - .52, zt + .16), (yt - .30, zt + .06), (yt - .22, zt + .04), (yt - .22, zt + .4), (yt - .52, zt + .4)], -w + .03, w - .03, 'plastique', .02)
    # casquette des compteurs
    x = H['x']
    f([(yt + .005, zt - .05), (yt + .085, zt - .02), (yt + .10, zt + .06), (yt + .04, zt + .2), (yt, zt + .2)], x - .175, x + .175, H['m'], .022)
    f([(yt - .045, zt - .030), (yt + .072, zt - .012), (yt + .072, zt + .03), (yt - .045, zt + .03)], x - .155, x + .155, 'cadran', .004)
    for dx, r in ((-.075, .052), (.075, .052)):
        P('caisse').append((solide(tour((x + dx, yt + .014, zt - .030), (0, .15, -1), [(r, 0), (r + .006, .004), (r + .006, .012), (r, .012)], 'chrome', 28)), 'chrome'))
        P('caisse').append((solide(tour((x + dx, yt + .014, zt - .034), (0, .15, -1), [(0, .003), (r, .003), (r, 0)], 'cadran', 28)), 'cadran'))
        for k in range(9):
            a = math.radians(225 - k * 33.75)
            u = np.array([math.cos(a) * -1, math.sin(a), .15 * math.sin(a)])
            p0 = np.array([x + dx, yt + .014, zt - .0395])
            P('caisse').append((solide(cyl(p0 + u * (r - .012), p0 + u * (r - .003), .0016, 'blanc', 6, 0)), 'blanc'))
        a = math.radians(225)
        u = np.array([-math.cos(a), math.sin(a), .15 * math.sin(a)])
        P('aiguille_v' if dx < 0 else 'aiguille_r').append((solide(cyl(p0, p0 + u * (r - .014), .0018, 'rouge', 6, 0)), 'rouge'))
    # aérateurs
    for ax in H['aer']:
        if H.get('aer_rond'):
            P('caisse').append((solide(tour((ax, yt - .02, zt - .032), (0, .1, -1), [(0, .004), (.036, .004), (.040, .012), (.048, .010), (.050, -.01)], 'chrome', 24)), H['bandeau']))
            P('caisse').append((solide(boite(ax - .034, yt - .023, zt - .042, ax + .034, yt - .017, zt - .036, 'noir', 0)), 'noir'))
        else:
            P('caisse').append((solide(boite(ax - .062, yt - .048, zt - .040, ax + .062, yt + .002, zt + .01, 'noir', .006)), 'noir'))
            for k in range(4):
                P('caisse').append((solide(boite(ax - .056, yt - .043 + k * .0115, zt - .046, ax + .056, yt - .039 + k * .0115, zt - .036, 'gris', 0)), 'gris'))
    # console centrale
    f([(.27, .95), (.27, zt + .2), (yt - .30, zt + .2), (yt - .30, zt + .055), (.52, zt - .06), (.47, zt - .22), (.44, 1.0), (.40, .92)], -.115, .115, 'plastique', .02)
    P('caisse').append((solide(boite(-.10, yt - .30, zt + .015, .10, yt - .155, zt + .06, 'noir', .008)), 'noir'))
    for k in (-1, 0, 1):
        P('caisse').append((solide(cyl((k * .062, yt - .255, zt + .02), (k * .062, yt - .255, zt - .006), .021, 'gris', 20)), 'gris'))
    zl = zt - .20
    P('shifter').append((solide(cyl((0, .46, zl), (0, .60, zl - .01), .008, 'chrome', 10)), 'chrome'))
    P('shifter').append((solide(tour((0, .585, zl - .01), (0, 1, 0), [(0, 0), (.017, .004), (.024, .025), (.020, .042), (0, .048)], 'noir', 18)), 'noir'))
    P('caisse').append((solide(tour((0, .455, zl), (0, 1, 0), [(.055, 0), (.040, .02), (.014, .06)], 'siege', 14)), 'siege'))
    P('pbrake').append((solide(cyl((.045, .46, 1.02), (.045, .50, 1.20), .013, 'noir', 12)), 'noir'))
    # volant
    vx, vy, vz = H['volant']
    d = np.array([0, .42, -1.0]); d /= np.linalg.norm(d)
    e1, e2 = np.array([1., 0, 0]), np.cross(d, [1., 0, 0])
    e2 = -e2 if e2[1] < 0 else e2
    C = np.array([vx, vy, vz])
    d_ = d.copy()
    R = .182
    P('steeringwheel').append((solide(tube([C + R * (math.cos(t) * e1 + math.sin(t) * e2) for t in np.linspace(0, 2 * math.pi, 40)], .0155, 'cuir', 10)), 'cuir'))
    P('steeringwheel').append((solide(tour(C - d * .02, d, [(0, .030), (.045, .030), (.068, .018), (.070, -.01), (0, -.02)], 'noir', 24)), 'noir'))
    for t in (math.pi, 0, -math.pi / 2):
        u = math.cos(t) * e1 + math.sin(t) * e2
        P('steeringwheel').append((solide(barre(C + u * .05, C + u * (R - .006), d, .040, .014)), H.get('branche', 'gris')))
    P('steeringwheel').append((losange(C + d * .013, e1, e2, d, .020, .027), 'chrome'))
    P('caisse').append((solide(cyl(C - d * .02, C - d * .26, .035, 'plastique', 16)), 'plastique'))
    for s_, nom in ((1, 'noir'), (-1, 'noir')):
        P('caisse').append((solide(cyl(C - d * .05, C - d * .05 + e1 * s_ * .16 + e2 * .01, .008, 'noir', 8)), nom))
    # pédales
    for px, nom in ((vx - .09, 'throttle'), (vx, 'brake'), (vx + .10, 'clutch')):
        P(nom).append((solide(boite(px - .028, .38, zt + .22, px + .028, .45, zt + .235, 'noir', .004)), 'noir'))
        P(nom).append((solide(cyl((px, .44, zt + .235), (px, .60, zt + .32), .008, 'gris', 8)), 'gris'))
    # sièges avant, banquette
    zs, ys = H.get('siege', 1.10), .30
    for x0 in (.36, -.36):
        for f_, m in (((-.235, .235), 'siege'),):
            P('caisse').append((solide(profil([(ys, zs - .20), (ys + .115, zs - .22), (ys + .125, zs + .12), (ys + .155, zs + .30), (ys + .10, zs + .335), (ys, zs + .28)], x0 - .235, x0 + .235, m, .030)), m))
            P('caisse').append((solide(profil([(ys + .10, zs - .13), (ys + .13, zs - .26), (ys + .68, zs - .44), (ys + .69, zs - .36), (ys + .40, zs - .23)], x0 - .225, x0 + .225, m, .035)), m))
            P('caisse').append((solide(profil([(ys + .74, zs - .455), (ys + .73, zs - .375), (ys + .87, zs - .400), (ys + .89, zs - .470)], x0 - .115, x0 + .115, m, .030)), m))
        for q in (-.05, .05):
            P('caisse').append((solide(cyl((x0 + q, ys + .66, zs - .405), (x0 + q, ys + .78, zs - .425), .006, 'chrome', 6)), 'chrome'))
        for q in (-.235, .185):   # bourrelets
            P('caisse').append((solide(profil([(ys + .13, zs - .20), (ys + .62, zs - .385), (ys + .60, zs - .325), (ys + .34, zs - .17), (ys + .16, zs - .10)], x0 + q, x0 + q + .05, 'cuir', .015)), 'cuir'))
            P('caisse').append((solide(profil([(ys + .10, zs - .14), (ys + .165, zs - .10), (ys + .185, zs + .28), (ys + .10, zs + .30)], x0 + q, x0 + q + .05, 'cuir', .015)), 'cuir'))
        P('caisse').append((solide(boite(x0 - .20, .26, zs - .18, x0 + .20, ys + .01, zs + .26, 'noir', .01)), 'noir'))
    zb = .18
    P('caisse').append((solide(profil([(.27, zb - .10), (.40, zb - .12), (.425, zb + .20), (.45, zb + .36), (.38, zb + .39), (.27, zb + .36)], -.63, .63, 'siege', .030)), 'siege'))
    P('caisse').append((solide(profil([(.40, zb - .02), (.42, zb - .16), (.92, zb - .33), (.94, zb - .25), (.66, zb - .12)], -.63, .63, 'siege', .035)), 'siege'))
    for x0 in (-.38, 0, .38):
        P('caisse').append((solide(profil([(.93, zb - .335), (.93, zb - .265), (1.03, zb - .285), (1.045, zb - .345)], x0 - .10, x0 + .10, 'siege', .025)), 'siege'))
    for x0 in (-.205, .205):
        P('caisse').append((solide(profil([(.41, zb - .04), (.43, zb + .20), (.455, zb + .35), (.435, zb + .36), (.40, zb + .19)], x0 - .008, x0 + .008, 'cuir', 0)), 'cuir'))
    # contre-portes : accoudoir et poignée
    for q, n in ((1, 'l'), (-1, 'r')):
        for z0, z1, d in ((1.25, 1.80, 'doorfront'), (.62, 1.00, 'doorrear')):
            xi = float(B.p(*B.cote((z0 + z1) / 2, .66))[0]) - .03
            P(d + n).append((solide(boite(min(q * (xi - .055), q * xi), .625, z0, max(q * (xi - .055), q * xi), .675, z1, 'plastique', .014)), 'plastique'))
            P(d + n).append((solide(boite(min(q * (xi - .022), q * xi), .76, z1 - .16, max(q * (xi - .022), q * xi), .785, z1 - .04, 'chrome', .005)), 'chrome'))
    # écran central, sur la planche de bord
    w_, h_ = c['ecran']
    y0, zE, t = yt + .010, zt - .040, .14
    e = [(q * w_ / 2, y0 + k * h_ * math.cos(t), zE + k * h_ * math.sin(t)) for q, k in ((1, 1), (-1, 1), (-1, 0), (1, 0))]
    n = np.array([0, math.sin(t), -math.cos(t)])
    o = np.mean(e, 0)
    P('caisse').append((solide(barre(o + (w_ / 2 + .012, 0, 0) - n * .010, o - (w_ / 2 + .012, 0, 0) - n * .010, n, h_ + .024, .018)), 'laque'))
    P('caisse').append((solide(cyl(o - n * .012, o - n * .05 - (0, h_ * .45, 0), .030, 'noir', 12)), 'noir'))
    c['cotes']['ecran'] = [round(float(v) * S, 4) for p in e for v in np.array(p) + n * .0012]
    c['cotes']['volant'] = [vx, vy, vz]
    c['cotes']['volant_axe'] = [0, float(-d_[1]), float(-d_[2])]
    c['cotes']['aiguilles'] = [[x - .075, yt + .014, zt - .0395], [x + .075, yt + .014, zt - .0395]]
    c['cotes']['pedales'] = [vx, .60, zt + .32]


# ------------------------------------------------------------------ optiques, poignées, rétroviseurs, communs aux quatre
def commun(c, B, G, P):
    # poignées
    for z, y, n in c['poignees']:
        a, t = B.cote(z, y)
        p = B.p(a, t)
        for s in (1, -1):
            P(n + ('l' if s > 0 else 'r')).append((solide(boite(s * (p[0] - .012), y - .014, z - .075, s * (p[0] + .022), y + .014, z + .075, 'x', .010)), c.get('m_poignee', 'peinture')))
    # rétroviseurs
    x, y, z = c['retro']
    for s in (1, -1):
        n = 'doorfront' + ('l' if s > 0 else 'r')
        V = coussin((s * (x + .088), y + .055, z + .015), (.105, .070, .062), 3.0)
        P(n).append((V, c.get('m_retro', 'peinture')))
        P(n).append((solide(cyl((s * (x - .02), y - .01, z), (s * (x + .05), y + .02, z + .01), .022, 'noir', 12)), 'noir'))
        g = [(s * (x + .088) + .082 * a, y + .055 + .050 * b, z - .047) for a, b in arrondi([(-1, -1), (1, -1), (1, 1), (-1, 1)], .55, 5)]
        P(n).append((oriente([g], 'dos'), 'miroir'))
        o_ = (s * (x + .088), y + .055, z - .0485)
        c['cotes']['g' if s > 0 else 'd'] = dict(o=[round(v * S, 4) for v in o_], x=[-1., 0., 0.], y=[0., 1., 0.], f=[round(v * S, 4) for px, py, _ in g for v in (-(px - o_[0]), py - o_[1])])
        P(n).append((oriente([[(px + (px - s * (x + .088)) * .10, py + (py - y - .055) * .12, pz + .002) for px, py, pz in g]], 'dos'), 'noir'))
    # essuie-glaces, couchés au bas du pare-brise
    yb = float(B.haut(c['capot'])) + .035
    for x0, x1, dy in ((.46, -.10, .035), (-.02, -.54, .05)):
        L = []
        for k in np.linspace(0, 1, 6):
            x_ = x0 + (x1 - x0) * k
            q = G.p(*G.face(abs(x_), yb + dy * k + .01))
            L.append((x_, float(q[1]) + .012, float(q[2]) + .012))
        P('caisse').append((solide(tube(L, .007, 'noir', 6)), 'noir'))
    # plaques, antenne
    for z_, y_, dos in ((0, c['plaque'][0], False), (0, c['plaque'][1], True)):
        q = B.p(*B.face(.2, y_, dos))
        k = -1 if dos else 1
        P('trunk' if dos and c.get('plaque_hayon') else 'caisse').append((solide(boite(-.27, y_ - .062, q[2] - .012, .27, y_ + .062, q[2] + k * .014 + .012, 'noir', .006)), 'noir'))
        n_ = 'trunk' if dos and c.get('plaque_hayon') else 'caisse'
        zp = q[2] + k * .026
        for x0, x1, m in ((-.255, .255, 'plaque'), (-.255, -.222, 'bleu'), (.222, .255, 'bleu')):
            P(n_).append((oriente([[(x0, y_ - .050, zp + k * (.002 + .001 * (m == 'bleu'))), (x1, y_ - .050, zp + k * (.002 + .001 * (m == 'bleu'))), (x1, y_ + .050, zp + k * (.002 + .001 * (m == 'bleu'))), (x0, y_ + .050, zp + k * (.002 + .001 * (m == 'bleu')))]], 'dos' if dos else 'nez'), m))
        c['cotes']['plaque_' + ('ar' if dos else 'av')] = [0, y_, float(zp + k * .004)]
    # rétroviseur intérieur
    zi = float(np.interp(1.30, [float(G.haut(1.4)) * 0 + 1.0, 1.45], [2.1, 1.75]))
    yi = float(G.haut(G.avant(1))) - .105
    zi = float(G.p(*G.face(0, yi + .03))[2]) - .09
    P('caisse').append((coussin((0, yi, zi + .014), (.125, .036, .018), 3.2, 18, 8), 'noir'))
    P('caisse').append((solide(cyl((0, yi + .02, zi + .02), (0, yi + .075, zi + .05), .009, 'noir', 8)), 'noir'))
    g = [(.114 * a, yi + .028 * b, zi - .0045) for a, b in arrondi([(-1, -1), (1, -1), (1, 1), (-1, 1)], .5, 4)]
    P('caisse').append((oriente([g], 'dos'), 'miroir'))
    c['cotes']['c'] = dict(o=[0, round(yi * S, 4), round((zi - .0055) * S, 4)], x=[-1., 0., 0.], y=[0., 1., 0.], f=[round(v * S, 4) for px, py, _ in g for v in (-px, py - yi)])
    zt = float(G.arriere(1)) + .16
    yt = float(G.haut(zt)) + c['toit'] * .5
    P('caisse').append((solide(cyl((0, yt - .02, zt), (0, yt + .13, zt - .13), .005, 'noir', 6)), 'noir'))
    # pot d'échappement
    P('caisse').append((solide(tour((-.48, .24, -c['ar'] + .06), (0, 0, -1), [(.0, .02), (.024, .02), (.026, .07), (.030, .07), (.030, -.12)], 'chrome', 16)), 'chrome'))


PEINTURES = {'rouge': ('Rouge flamme', (.42, .012, .016)), 'bleu': ('Bleu iron', (.02, .075, .20)), 'gris': ('Gris titanium', (.16, .165, .175)), 'blanc': ('Blanc glacier', (.80, .80, .79)), 'noir': ('Noir étoilé', (.012, .012, .015))}


# ------------------------------------------------------------------ Clio 3 (2005)
def plus3(c, B, G, P):
    commun(c, B, G, P)
    a, t = B.face(0, .655)
    p = B.p(a, t)
    P('caisse').append((losange(p + (0, 0, .004), (1, 0, 0), (0, 1, .0), (0, .15, 1), .042, .056, .010), 'chrome'))
    a, t = B.face(0, .86, True)
    p = B.p(a, t)
    P('trunk').append((losange(p - (0, 0, .004), (1, 0, 0), (0, 1, 0), (0, 0, -1), .040, .053, .010), 'chrome'))


def portes(av, ar, hayon):
    """Lignes des ouvrants, côté gauche."""
    return av, ar, hayon


def ouvrants(c, porte_av, porte_ar, coffre, haut_av, haut_ar, vitre_av, vitre_ar, coffre_haut, lunette, pare, custode=None):
    J = .0075
    c['r_caisse'] = c.get('r_avant', []) + [('c', porte_av, 'doorfront|peinture'), ('c', trait(porte_av, J), 'noir'), ('c', porte_ar, 'doorrear|peinture'), ('c', trait(porte_ar, J), 'noir')] \
        + [('d', coffre, 'trunk|peinture'), ('d', trait(coffre[1:-1], J), 'noir')] + c.get('r_apres', []) \
        + [('c', [(z0, y0), (z1, y0), (z1, y1), (z0, y1)], n + m) for y0, y1, m, lim in c.get('bandes', []) for (z0, z1), n in zip(lim, ('doorfront|', 'doorrear|', '', ''))]
    r = [('c', haut_av, 'doorfront|peinture'), ('c', haut_ar, 'doorrear|peinture'), ('d', coffre_haut, 'trunk|peinture')]
    r += [('c', grossi(vitre_av, .014), 'doorfront|noir'), ('c', vitre_av, 'doorfront|vitre'), ('c', grossi(vitre_ar, .014), 'doorrear|noir'), ('c', vitre_ar, 'doorrear|vitre')]
    if custode:
        r += [('c', grossi(custode, .012), 'noir'), ('c', custode, 'vitre')]
    r += [('d', grossi(lunette, .02), 'trunk|noir'), ('d', lunette, 'trunk|vitre'), ('f', grossi(pare, .022), 'noir'), ('f', pare, 'vitre')]
    c['r_pavillon'] = r


def feu(vue, pts, m, r=.03, bord=.007):
    """Optique et son joint noir."""
    p = arrondi(pts, r)
    return ([(vue, grossi(p, bord), 'noir')] if bord else []) + [(vue, p, m)]


def lentilles(L):
    return [q for s_, y, r in L for q in (('sf', cercle((s_, y), r, 20), 'chrome'), ('sf', cercle((s_, y), r * .80, 20), 'phare'))]


def pare_chocs(y0, y1, z_av, z_ar, w=.006):
    """Joint entre l'aile et le bouclier, avant et arrière."""
    return [('c', trait([(z_av, y0), (z_av + .02, y1), (z_av + .14, y1 + .02)], w), 'noir'), ('c', trait([(z_ar, y0), (z_ar - .03, y1), (z_ar - .15, y1 + .02)], w), 'noir')]


def logo(P, B, y, dos, a, n, bande=0):
    p = B.p(*B.face(0, y, dos))
    k = -1 if dos else 1
    P(n).append((losange(p + (0, 0, .003 * k), (1, 0, 0), (0, 1, 0), (0, 0, k), a, a * 1.33, .012), 'chrome'))


# ------------------------------------------------------------------ Clio 2 (phase 2, 2001)
def plus2(c, B, G, P):
    commun(c, B, G, P)
    logo(P, B, .665, False, .034, 'caisse')
    logo(P, B, .87, True, .032, 'trunk')


c2 = dict(
    ecran=(.215, .125), wb=2.472, ar=.55, arche=.330, capot=2.24, bombe=.050, toit=.028, aile=.014, plaque=(.395, .50),
    caisse=dict(bas=[(-.55, .30), (-.3, .20), (.4, .165), (2.1, .165), (2.8, .19), (3.22, .24)],
                haut=[(-.55, .895), (-.2, .915), (.8, .905), (1.8, .89), (2.25, .875), (2.7, .815), (3.0, .735), (3.15, .685), (3.22, .665)],
                avant=[(0, 3.13), (.12, 3.20), (.35, 3.225), (.6, 3.195), (.8, 3.14), (.93, 3.075), (1, 3.01)],
                arriere=[(0, -.45), (.15, -.54), (.35, -.55), (.55, -.53), (.62, -.50), (.85, -.465), (1, -.44)],
                large=[(0, .74), (.1, .79), (.35, .815), (.6, .808), (.82, .79), (.93, .77), (1, .735)], pav=.62, par=.34, na=2.7, nr=2.8, galbe=.055, zm=1.15),
    pavillon=dict(bas=[(-.55, .892), (-.2, .912), (.8, .902), (1.8, .887), (2.25, .872), (2.5, .855)],
                  haut=[(-.4, 1.295), (-.1, 1.345), (.4, 1.382), (.9, 1.39), (1.3, 1.372), (1.65, 1.335)],
                  avant=[(0, 2.36), (.5, 1.97), (.88, 1.68), (.96, 1.615), (1, 1.545)], arriere=[(0, -.455), (.4, -.40), (.8, -.315), (.93, -.27), (1, -.20)],
                  large=[(0, .722), (.4, .68), (.8, .605), (.93, .565), (1, .51)], pav=.50, par=.30, na=2.9, nr=2.7, galbe=.06, zm=.85),
    r_avant=[('f', mil([(0, .215), (.44, .215), (.50, .29), (.44, .33), (0, .33)], .035), 'noir'),
             ('f', arrondi([(.06, .600), (.33, .592), (.36, .645), (.06, .655)], .015), 'noir'),
             *feu('sf', [(.40, .575), (.66, .555), (.84, .625), (.97, .765), (.80, .745), (.56, .690), (.42, .640)], 'optique', .045), *lentilles([(.60, .612, .046), (.725, .640, .046)]),
             *feu('sf', [(.79, .640), (.85, .665), (.93, .745), (.81, .725)], 'cligno', .015, 0),
             ('f', cercle((.60, .30), .042, 20), 'noir'), ('f', cercle((.60, .30), .034, 20), 'jour'),
             ('sf', [(.42, .455), (1.02, .47), (1.02, .515), (.42, .50)], 'bordure'), ('sd', [(.30, .60), (.95, .56), (.95, .60), (.30, .64)], 'bordure')],
    r_apres=[*feu('sd', [(.60, .67), (.76, .655), (.83, .72), (.80, .895), (.63, .905), (.585, .78)], 'feu', .04),
             *feu('sd', [(.625, .69), (.75, .68), (.79, .735), (.615, .745)], 'recul', .012, 0), *feu('sd', [(.615, .755), (.795, .745), (.795, .80), (.62, .81)], 'cligno', .012, 0),
             ('d', mil([(0, .30), (.40, .30), (.35, .235), (0, .235)], .02), 'noir')],
    bandes=[(.46, .515, 'bordure', [(1.045, 2.055), (.40, 1.02)])], poignees=[(1.23, .765, 'doorfront'), (.30, .775, 'doorrear')], retro=(.765, .925, 1.90),
    hab=dict(z=1.80, y=.875, w=.63, x=.34, m='plastique', bandeau='plastique', aer=(-.085, .085, -.55, .57), aer_rond=True, siege=1.04, volant=(.34, .835, 1.52), branche='noir'), plus=plus2)
ouvrants(c2, porte_av=arrondi([(2.00, .88), (2.08, .74), (2.07, .46), (1.97, .265), (1.12, .255), (1.035, .38), (1.025, .885)], [0, .1, .1, .1, .06, .06, 0]),
         porte_ar=arrondi([(1.015, .885), (1.025, .38), (.98, .255), (.60, .26), (.41, .44), (.29, .63), (.12, .76), (.05, .895)], [0, .06, .06, .1, .1, .1, .08, 0]),
         coffre=[(0, .56), (.47, .56), (.535, .65), (.545, .80), (.555, .90), (0, .91)],
         haut_av=[(2.08, .86), (1.90, 1.02), (1.54, 1.315), (1.04, 1.34), (1.02, .87)], haut_ar=[(1.01, .87), (1.03, 1.34), (.38, 1.325), (.12, 1.18), (.02, .89)],
         vitre_av=arrondi([(1.96, .915), (1.83, 1.045), (1.55, 1.265), (1.09, 1.29), (1.075, .915)], [.02, .06, .08, .02, .02]),
         vitre_ar=arrondi([(.97, .915), (.98, 1.29), (.45, 1.272), (.22, 1.155), (.13, .93)], [.02, .02, .08, .08, .03]),
         coffre_haut=[(0, .88), (.58, .88), (.52, 1.285), (0, 1.32)], lunette=mil([(0, .955), (.52, .955), (.455, 1.235), (0, 1.255)], .08),
         pare=mil([(0, .925), (.635, .925), (.52, 1.275), (0, 1.295)], .05))


# ------------------------------------------------------------------ Clio 3 (2005)
def plus3(c, B, G, P):
    commun(c, B, G, P)
    logo(P, B, .665, False, .042, 'caisse')
    logo(P, B, .87, True, .040, 'trunk')


c3 = dict(
    ecran=(.230, .135), wb=2.575, ar=.58, arche=.342, capot=2.33, bombe=.055, toit=.028, aile=.018, plaque=(.45, .52),
    caisse=dict(bas=[(-.58, .30), (-.3, .20), (.4, .165), (2.2, .165), (2.95, .185), (3.41, .24)],
                haut=[(-.58, .965), (-.2, .985), (.8, .965), (1.9, .945), (2.35, .93), (2.8, .87), (3.1, .795), (3.3, .725), (3.41, .69)],
                avant=[(0, 3.30), (.12, 3.375), (.35, 3.41), (.6, 3.385), (.8, 3.335), (.93, 3.26), (1, 3.18)],
                arriere=[(0, -.47), (.15, -.56), (.35, -.58), (.55, -.565), (.62, -.545), (.85, -.51), (1, -.48)],
                large=[(0, .765), (.1, .82), (.32, .845), (.6, .84), (.82, .822), (.93, .80), (1, .765)], pav=.66, par=.36, na=2.7, nr=2.8, galbe=.045, zm=1.2),
    pavillon=dict(bas=[(-.58, .962), (-.2, .982), (.8, .962), (1.9, .942), (2.35, .927), (2.6, .905)],
                  haut=[(-.4, 1.365), (-.1, 1.415), (.4, 1.455), (.95, 1.465), (1.4, 1.445), (1.75, 1.405)],
                  avant=[(0, 2.47), (.5, 2.07), (.88, 1.775), (.96, 1.70), (1, 1.63)], arriere=[(0, -.495), (.4, -.45), (.8, -.375), (.93, -.33), (1, -.26)],
                  large=[(0, .752), (.4, .708), (.8, .628), (.93, .585), (1, .53)], pav=.52, par=.28, na=2.9, nr=3.0, galbe=.05, zm=.9),
    r_avant=[('f', mil([(0, .225), (.50, .225), (.58, .31), (.50, .375), (0, .375)], .05), 'noir'),
             ('f', arrondi([(.07, .595), (.38, .585), (.43, .635), (.07, .650)], .014), 'noir'),
             *feu('sf', [(.52, .560), (.72, .565), (.95, .645), (1.10, .745), (1.18, .850), (1.00, .825), (.78, .760), (.58, .665)], 'optique', .04), *lentilles([(.70, .620, .050), (.855, .685, .050)]),
             *feu('sf', [(.95, .685), (1.07, .755), (1.145, .828), (1.00, .805)], 'cligno', .015, 0),
             ('f', cercle((.655, .33), .050, 20), 'noir'), ('f', cercle((.655, .33), .040, 20), 'jour'), *pare_chocs(.46, .60, 2.93, -.33)],
    r_apres=[*feu('sd', [(.63, .72), (.82, .70), (.93, .78), (.95, .95), (.82, .955), (.655, .87)], 'feu', .04),
             *feu('sd', [(.69, .74), (.81, .727), (.865, .775), (.70, .79)], 'recul', .012, 0), *feu('sd', [(.70, .80), (.875, .785), (.905, .84), (.72, .845)], 'cligno', .012, 0),
             ('d', mil([(0, .315), (.46, .315), (.40, .235), (0, .235)], .02), 'noir')],
    poignees=[(1.28, .80, 'doorfront'), (.30, .815, 'doorrear')], retro=(.80, .985, 2.00),
    hab=dict(z=1.88, y=.93, w=.66, x=.35, m='plastique', bandeau='gris', aer=(-.085, .085, -.58, .60), volant=(.35, .885, 1.60)), plus=plus3)
ouvrants(c3, porte_av=arrondi([(2.10, .95), (2.17, .80), (2.16, .48), (2.05, .275), (1.17, .265), (1.085, .40), (1.075, .955)], [0, .1, .1, .1, .06, .06, 0]),
         porte_ar=arrondi([(1.065, .955), (1.075, .40), (1.03, .265), (.62, .27), (.42, .46), (.30, .66), (.13, .80), (.06, .965)], [0, .06, .06, .1, .1, .1, .08, 0]),
         coffre=[(0, .60), (.50, .60), (.565, .70), (.585, .85), (.595, .97), (0, .98)],
         haut_av=[(2.18, .93), (1.99, 1.10), (1.62, 1.385), (1.09, 1.41), (1.07, .94)], haut_ar=[(1.06, .94), (1.08, 1.41), (.40, 1.395), (.13, 1.26), (.03, .96)],
         vitre_av=arrondi([(2.06, .985), (1.93, 1.115), (1.63, 1.335), (1.14, 1.362), (1.125, .985)], [.02, .06, .08, .02, .02]),
         vitre_ar=arrondi([(1.02, .985), (1.03, 1.362), (.46, 1.345), (.22, 1.225), (.13, 1.00)], [.02, .02, .08, .08, .03]),
         coffre_haut=[(0, .95), (.62, .95), (.56, 1.35), (0, 1.39)], lunette=mil([(0, 1.035), (.545, 1.035), (.49, 1.295), (0, 1.315)], .06),
         pare=mil([(0, .985), (.665, .985), (.545, 1.345), (0, 1.365)], .05))


# ------------------------------------------------------------------ Clio 4 (2012)
def creux_portes(yc, prof, z0=.35, z1=2.15):
    """Flancs creusés au-dessus du bas de caisse, comme sur les Clio récentes."""
    def f(z, y):
        k = min(1, max(0, (z - z0) / .35)) * min(1, max(0, (z1 - z) / .35))
        return -prof * k * math.exp(-((y - yc) / .11) ** 2) + .010 * k * math.exp(-((y - .80) / .05) ** 2)
    return f


def plus4(c, B, G, P):
    commun(c, B, G, P)
    logo(P, B, .655, False, .066, 'caisse')
    logo(P, B, .86, True, .050, 'trunk')
    # becquet
    z, y = float(G.arriere(.93)) , float(G.haut(-.35))
    P('trunk').append((solide(profil([(y - .050, z + .06), (y - .012, z - .070), (y - .004, z - .066), (y + .016, z + .10)], -.45, .45, 'x', .006)), 'peinture'))


c4 = dict(
    ecran=(.245, .150), wb=2.589, ar=.62, arche=.352, capot=2.36, bombe=.050, toit=.024, aile=.022, plaque=(.40, .55), galbe_portes=creux_portes(.46, .026), m_retro='laque',
    caisse=dict(bas=[(-.62, .31), (-.3, .20), (.4, .160), (2.2, .160), (2.95, .175), (3.44, .22)],
                haut=[(-.62, .985), (-.2, 1.000), (.8, .965), (1.9, .925), (2.38, .915), (2.8, .875), (3.1, .815), (3.32, .745), (3.44, .705)],
                avant=[(0, 3.345), (.12, 3.415), (.35, 3.44), (.6, 3.425), (.8, 3.385), (.93, 3.32), (1, 3.24)],
                arriere=[(0, -.50), (.15, -.60), (.35, -.62), (.50, -.605), (.58, -.575), (.85, -.525), (1, -.495)],
                large=[(0, .775), (.1, .83), (.32, .856), (.6, .848), (.82, .826), (.93, .80), (1, .762)], pav=.60, par=.40, na=2.9, nr=2.7, galbe=.05, zm=1.2),
    pavillon=dict(bas=[(-.62, .982), (-.2, .997), (.8, .962), (1.9, .922), (2.38, .912), (2.65, .89)],
                  haut=[(-.45, 1.335), (-.1, 1.385), (.4, 1.418), (.95, 1.424), (1.4, 1.402), (1.75, 1.362)],
                  avant=[(0, 2.53), (.5, 2.10), (.88, 1.79), (.96, 1.71), (1, 1.63)], arriere=[(0, -.51), (.4, -.455), (.8, -.385), (.93, -.345), (1, -.27)],
                  large=[(0, .750), (.4, .690), (.8, .600), (.93, .560), (1, .505)], pav=.55, par=.30, na=2.9, nr=2.8, galbe=.065, zm=.95),
    r_avant=[('f', mil([(0, .195), (.46, .195), (.52, .30), (.40, .47), (0, .47)], .03), 'noir'),
             ('sf', arrondi([(0, .600), (.42, .610), (.60, .655), (.60, .705), (.30, .700), (0, .705)], [0, .02, .02, .02, .02, 0]), 'laque'),
             *feu('sf', [(.47, .585), (.70, .570), (.93, .650), (1.12, .815), (.94, .800), (.68, .745), (.52, .695)], 'optique', .035), *lentilles([(.66, .650, .052), (.815, .690, .050)]),
             *feu('sf', [(.90, .665), (.98, .705), (1.075, .795), (.94, .780)], 'cligno', .015, 0),
             ('sf', arrondi([(.60, .27), (.80, .30), (.80, .47), (.72, .46)], .02), 'laque'), ('sf', arrondi([(.735, .315), (.765, .32), (.765, .45), (.735, .44)], .008), 'jour'),
             *pare_chocs(.46, .60, 2.96, -.37)],
    r_apres=[*feu('sd', [(.36, .775), (.62, .745), (.86, .715), (1.06, .85), (1.10, .955), (.80, .925), (.50, .885), (.40, .85)], 'feu', .03),
             *feu('sd', [(.44, .79), (.60, .772), (.60, .81), (.46, .825)], 'recul', .010, 0), *feu('sd', [(.72, .765), (.86, .75), (.95, .82), (.75, .825)], 'cligno', .012, 0),
             ('d', mil([(0, .40), (.50, .40), (.56, .30), (.46, .235), (0, .235)], .02), 'noir')],
    bandes=[(.265, .315, 'laque', [(1.10, 2.06), (.62, 1.06)])], poignees=[(1.29, .80, 'doorfront')], retro=(.80, .960, 2.03),
    hab=dict(z=1.90, y=.915, w=.66, x=.35, m='plastique', bandeau='laque', aer=(-.20, .10, -.58, .60), volant=(.35, .870, 1.61), branche='chrome'), plus=plus4)
ouvrants(c4, porte_av=arrondi([(2.12, .93), (2.19, .78), (2.18, .46), (2.07, .255), (1.17, .250), (1.085, .38), (1.075, .955)], [0, .1, .1, .1, .06, .06, 0]),
         porte_ar=arrondi([(1.065, .955), (1.075, .38), (1.03, .250), (.62, .26), (.43, .46), (.31, .66), (.14, .80), (.06, .985)], [0, .06, .06, .1, .1, .1, .08, 0]),
         coffre=[(0, .60), (.52, .60), (.60, .70), (.60, .85), (.60, .99), (0, 1.00)],
         haut_av=[(2.20, .91), (2.01, 1.08), (1.62, 1.342), (1.09, 1.372), (1.07, .945)], haut_ar=[(1.06, .945), (1.08, 1.372), (.42, 1.352), (.12, 1.21), (.00, .985)],
         vitre_av=arrondi([(2.07, .962), (1.94, 1.085), (1.63, 1.292), (1.14, 1.322), (1.125, .990)], [.02, .06, .08, .02, .02]),
         vitre_ar=arrondi([(1.02, .995), (1.03, 1.322), (.50, 1.300), (.20, 1.170), (.14, 1.045)], [.02, .02, .10, .05, .03]),
         coffre_haut=[(0, .97), (.61, .97), (.55, 1.31), (0, 1.345)], lunette=mil([(0, 1.045), (.51, 1.045), (.455, 1.255), (0, 1.275)], .05),
         pare=mil([(0, .970), (.665, .970), (.525, 1.300), (0, 1.322)], .05))


# ------------------------------------------------------------------ Clio 5 (2019)
def plus5(c, B, G, P):
    commun(c, B, G, P)
    logo(P, B, .625, False, .062, 'caisse')
    logo(P, B, .85, True, .050, 'trunk')
    z, y = float(G.arriere(.93)), float(G.haut(-.35))
    P('trunk').append((solide(profil([(y - .050, z + .06), (y - .014, z - .080), (y - .006, z - .076), (y + .016, z + .10)], -.45, .45, 'x', .006)), 'peinture'))


def nervures(x, z):
    return .014 * math.exp(-((x - (.30 + (z - 2.4) * -.10)) / .030) ** 2)


c5 = dict(
    ecran=(.255, .170), wb=2.583, ar=.627, arche=.352, capot=2.35, bombe=.046, toit=.022, aile=.024, plaque=(.365, .40), galbe_portes=creux_portes(.44, .024), nervure=nervures, m_retro='peinture',
    caisse=dict(bas=[(-.627, .30), (-.3, .19), (.4, .155), (2.2, .155), (2.95, .170), (3.423, .21)],
                haut=[(-.627, .975), (-.2, .985), (.8, .950), (1.9, .918), (2.37, .910), (2.8, .880), (3.1, .830), (3.32, .765), (3.423, .725)],
                avant=[(0, 3.345), (.12, 3.405), (.35, 3.423), (.6, 3.415), (.8, 3.39), (.93, 3.33), (1, 3.25)],
                arriere=[(0, -.51), (.15, -.61), (.35, -.627), (.50, -.612), (.58, -.575), (.85, -.535), (1, -.50)],
                large=[(0, .785), (.1, .84), (.32, .862), (.6, .856), (.82, .834), (.93, .81), (1, .772)], pav=.56, par=.42, na=3.0, nr=2.8, galbe=.048, zm=1.2),
    pavillon=dict(bas=[(-.627, .972), (-.2, .982), (.8, .947), (1.9, .915), (2.37, .907), (2.65, .885)],
                  haut=[(-.45, 1.325), (-.1, 1.375), (.4, 1.410), (.95, 1.417), (1.4, 1.396), (1.75, 1.356)],
                  avant=[(0, 2.53), (.5, 2.10), (.88, 1.79), (.96, 1.71), (1, 1.63)], arriere=[(0, -.52), (.4, -.46), (.8, -.385), (.93, -.345), (1, -.27)],
                  large=[(0, .758), (.4, .698), (.8, .605), (.93, .565), (1, .51)], pav=.55, par=.30, na=2.9, nr=2.8, galbe=.065, zm=.95),
    r_avant=[('f', mil([(0, .190), (.56, .190), (.60, .27), (.52, .335), (0, .335)], .02), 'noir'),
             ('sf', arrondi([(0, .475), (.36, .475), (.50, .56), (.56, .690), (.40, .715), (0, .720)], [0, .03, .03, .02, .02, 0]), 'laque'),
             *[('sf', trait([(0, y), (w, y)], .008), 'chrome') for y, w in ((.515, .40), (.555, .46), (.595, .49), (.635, .51), (.675, .53))],
             *feu('sf', [(.56, .615), (.80, .600), (.98, .660), (1.13, .795), (.94, .780), (.70, .740), (.56, .720)], 'optique', .03), *lentilles([(.70, .665, .040), (.81, .688, .040), (.90, .712, .034)]),
             ('sf', trait([(.60, .605), (.66, .535), (.80, .53), (.86, .60)], .022), 'jour'),
             *feu('sf', [(.94, .670), (1.01, .705), (1.09, .775), (.96, .760)], 'cligno', .012, 0),
             ('sf', arrondi([(.70, .26), (.84, .27), (.84, .40), (.76, .39)], .02), 'laque'),
             *pare_chocs(.46, .58, 2.95, -.37)],
    r_apres=[*feu('sd', [(.34, .790), (.62, .765), (.86, .735), (1.05, .84), (1.09, .940), (.80, .915), (.50, .885), (.38, .860)], 'feu', .025),
             ('sd', trait([(.44, .875), (.42, .815), (.62, .790), (.88, .765), (1.0, .85)], .016), 'stop'),
             *feu('sd', [(.50, .825), (.62, .812), (.62, .845), (.50, .855)], 'recul', .010, 0), *feu('sd', [(.72, .805), (.86, .790), (.93, .84), (.74, .850)], 'cligno', .012, 0),
             ('d', mil([(0, .48), (.36, .48), (.40, .335), (0, .335)], .02), 'bordure'), ('d', mil([(0, .315), (.52, .315), (.44, .225), (0, .225)], .02), 'noir')],
    bandes=[(.255, .305, 'laque', [(1.10, 2.06), (.62, 1.06)])], poignees=[(1.29, .79, 'doorfront')], retro=(.81, .950, 2.02),
    hab=dict(z=1.90, y=.910, w=.665, x=.35, m='plastique', bandeau='alu', aer=(-.20, .12, -.58, .60), volant=(.35, .865, 1.61), branche='chrome'), plus=plus5)
ouvrants(c5, porte_av=arrondi([(2.12, .92), (2.19, .78), (2.18, .45), (2.07, .245), (1.17, .240), (1.085, .37), (1.075, .945)], [0, .1, .1, .1, .06, .06, 0]),
         porte_ar=arrondi([(1.065, .945), (1.075, .37), (1.03, .240), (.62, .25), (.43, .46), (.31, .66), (.14, .80), (.06, .970)], [0, .06, .06, .1, .1, .1, .08, 0]),
         coffre=[(0, .54), (.50, .54), (.59, .68), (.60, .85), (.60, .98), (0, .99)],
         haut_av=[(2.20, .90), (2.01, 1.07), (1.62, 1.336), (1.09, 1.366), (1.07, .935)], haut_ar=[(1.06, .935), (1.08, 1.366), (.42, 1.346), (.12, 1.20), (.00, .97)],
         vitre_av=arrondi([(2.07, .955), (1.94, 1.078), (1.63, 1.285), (1.14, 1.315), (1.125, .982)], [.02, .06, .08, .02, .02]),
         vitre_ar=arrondi([(1.02, .985), (1.03, 1.315), (.50, 1.293), (.20, 1.160), (.14, 1.032)], [.02, .02, .10, .05, .03]),
         coffre_haut=[(0, .96), (.61, .96), (.55, 1.30), (0, 1.335)], lunette=mil([(0, 1.035), (.51, 1.035), (.455, 1.245), (0, 1.265)], .05),
         pare=mil([(0, .965), (.67, .965), (.53, 1.293), (0, 1.315)], .05))


def roue(n, r=.302, l=.185, m='jante'):
    """Roue centrée, face visible vers +x : pneu, jante à n branches, disque."""
    o, h = [], l / 2
    rj = r - .078
    o.append((solide(tour((0, 0, 0), (1, 0, 0), [(rj, -h + .012), (rj + .012, -h), (r - .028, -h - .004), (r - .008, -h + .014), (r, -h + .034), (r, h - .034), (r - .008, h - .014), (r - .028, h + .004), (rj + .012, h), (rj, h - .012)], 'x', 40)), 'caoutchouc'))
    o.append((solide(tour((0, 0, 0), (1, 0, 0), [(rj + .002, h - .004), (rj - .008, h + .002), (rj - .020, h - .012), (rj - .022, -h + .02), (rj + .002, -h + .01)], 'x', 40)), m))
    o.append((solide(tour((0, 0, 0), (1, 0, 0), [(0, h - .075), (rj - .03, h - .075), (rj - .03, h - .085), (0, h - .085)], 'x', 32)), 'gris'))
    o.append((solide(tour((0, 0, 0), (1, 0, 0), [(0, h - .004), (.030, h - .006), (.050, h - .018), (.056, h - .055), (0, h - .06)], 'x', 24)), m))
    for k in range(n):
        a = 2 * math.pi * k / n
        for d in ((-.16, .16) if n == 5 else (0,)):
            u, v = (math.cos(a + d * .55), math.sin(a + d * .55)), (math.cos(a + d), math.sin(a + d))
            o.append((solide(barre((h - .026, .035 * u[1], .035 * u[0]), (h - .016, (rj - .012) * v[1], (rj - .012) * v[0]), (1, 0, 0), .034 if n < 8 else .024, .026)), m))
    o.append((losange((h - .004, 0, 0), (0, 0, 1), (0, 1, 0), (1, 0, 0), .012, .017, .003), 'noir'))
    return {'roue': o}


MODELES = {'clio2': c2, 'clio3': c3, 'clio4': c4, 'clio5': c5}
BRANCHES = {'clio2': 7, 'clio3': 5, 'clio4': 10, 'clio5': 5}

def moteur():
    """Quatre cylindres en travers, vu capot ouvert ; origine au milieu du bloc."""
    o = []
    b = lambda x0, y0, z0, x1, y1, z1, m, c=.012: o.append((solide(boite(x0, y0, z0, x1, y1, z1, m, c)), m))
    b(-.26, -.18, -.13, .22, .06, .13, 'gris', .02)
    b(-.24, .06, -.11, .20, .15, .11, 'alu')
    b(-.25, .15, -.09, .21, .205, .07, 'noir', .02)
    for k in range(4):
        x = -.19 + k * .11
        o.append((solide(cyl((x, .20, -.01), (x, .222, -.01), .020, 'rouge', 14)), 'rouge'))
        o.append((solide(tube([(x, .10, .10), (x, .13, .17), (x, .05, .21)], .021, 'noir', 10)), 'noir'))
    b(-.24, .00, .17, .20, .08, .24, 'plastique', .02)
    o.append((solide(tour((.12, .215, .02), (0, 1, 0), [(0, .014), (.024, .014), (.026, 0)], 'orange', 16)), 'orange'))
    for y, r in ((-.10, .075), (.10, .050), (.00, .032)):
        o.append((solide(tour((-.265, y, -.02 + y * .3), (-1, 0, 0), [(0, .022), (r * .5, .018), (r, .022), (r, -.004)], 'gris', 22)), 'gris'))
    b(.27, -.12, -.12, .45, .10, .06, 'noir')
    b(.27, .10, -.12, .45, .115, .06, 'plastique', .004)
    for z in (-.08, .02):
        o.append((solide(cyl((.32, .11, z), (.32, .135, z), .012, 'gris', 10)), 'gris'))
    o.append((solide(cyl((-.40, -.10, -.10), (-.40, .14, -.10), .060, 'blanc', 18, .012)), 'blanc'))
    o.append((solide(cyl((-.40, .14, -.10), (-.40, .165, -.10), .026, 'bleu', 14)), 'bleu'))
    return {'moteur': o}


if __name__ == '__main__':
    args = sys.argv[sys.argv.index('--') + 1:] if '--' in sys.argv else []
    vite = '--vite' in args
    if '--moteur' in args:
        cuit('moteur_clio', 'parts/engines', moteur(), {'': ('', (0, 0, 0))}, 256, S)
        sys.exit()
    for n in [a for a in args if a[0] != '-'] or MODELES:
        c = MODELES[n]
        objets = clio(c)
        os.makedirs(os.path.dirname(os.path.abspath(__file__)) + '/cotes', exist_ok=True)
        json.dump(c['cotes'], open(os.path.dirname(os.path.abspath(__file__)) + '/cotes/' + n + '.json', 'w', newline='\n'), indent=1)
        x, y, z = c['cotes']['siege']
        oeil = (x * S, y * S + .917, z * S)
        fant = [(roue(BRANCHES[n])['roue'], (s_ * (float(courbe(c['caisse']['large'])(.3)) - .10) * S, ROUES_Y * S, z_ * S), s_) for s_ in (1, -1) for z_ in (0, c['wb'])]
        if not vite:
            cuit('roue_' + n, 'parts/ground', roue(BRANCHES[n]), {'': ('', (0, 0, 0))}, 512, S)
        cuit(n, 'vehicles/voitures', objets, dict(list(PEINTURES.items())[:1]) if vite else PEINTURES, 1024, S, vite, not vite, [(oeil, (x * .55 * S, 1.02 * S, (z + .8) * S), 84), ((1.6, 1.9, z + .5), (0, .8, z + .3), 70)], fantomes=fant)

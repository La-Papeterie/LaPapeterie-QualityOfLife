"""Catalogue des meubles : écrit catalogue.json (lu par le jeu), états, tables de butin, étiquettes, recettes, noms et scènes Diegesis.
Usage : python tools/catalogue.py   (depuis mobilier/)"""
import json, os
R = 'src/main/resources/'
NS = 'lapapeterie_mobilier'
CATS = ['Cuisine', 'Salle de bain', 'Chambre', 'Salon', 'Bureau', 'Garage', 'Entrée', 'Jardin', 'Peinture']
L = []
PLEIN = [[0, 0, 0, 16, 16, 16]]
BAS = [[0, 0, 1, 16, 16, 16]]


def m(id, nom, cat, boites, cout, modele=None, **k):
    d = dict(id=id, nom=nom, cat=CATS.index(cat), modele=modele or id, boites=boites, cout=cout)
    d.update(k)
    L.append(d)


def porte(g, x, z, a, prises=None): return dict(g=g, m='y', a=a, p=[x, 0, z], c=prises)
def lid(g, y, z, a, c): return dict(g=g, m='x', a=a, p=[0, y, z], c=c)
def tir(g, x0, y0, x1, y1, z, a=-9): return dict(g=g, m='z', a=a, p=[0, 0, 0], c=[x0, y0, z - 1, x1, y1, z + 1])


def deux(y0, y1, z, x0=.15, x1=15.85): return [porte('porte', x0, z + .8, 100, [x0, y0, z - 1, 7.92, y1, z + 1]), porte('porte2', x1, z + .8, -100, [8.08, y0, z - 1, x1, y1, z + 1])]


def et(y, z0, z1, x0=1, x1=15, h=5): return [x0, z0, x1, z1, y, h]


BOIS, LAINE, FER, VERRE, PIERRE, OR_ = '#minecraft:planks', '#minecraft:wool', 'minecraft:iron_ingot', 'minecraft:glass', 'minecraft:smooth_stone', 'minecraft:gold_nugget'
C, T3 = 'Cuisine', lambda z, *y: [tir(g, .15, a, 15.85, b, z) for g, (a, b) in zip(('tiroir', 'tiroir2', 'tiroir3'), y)]
BL = 0xF2F0EB
m('cuisine_placard', 'Meuble bas de cuisine', C, BAS, {BOIS: 4, PIERRE: 1, OR_: 2}, teinte=BL, cases=27, pieces=deux(1.8, 14.2, .8), etageres=[et(2.4, 3, 15), et(8.1, 3, 15)], son='kitchen_cabinet')
m('cuisine_tiroirs', 'Meuble à tiroirs', C, BAS, {BOIS: 4, PIERRE: 1, OR_: 3}, teinte=BL, cases=27, pieces=T3(.8, (10.3, 14.2), (6.1, 10.15), (1.8, 5.95)), etageres=[et(11.3, 2, 11, h=3), et(7.1, 2, 11, h=3), et(2.8, 2, 11, h=3)], son='kitchen_drawer')
m('cuisine_haut', 'Meuble haut de cuisine', C, [[0, 1, 6, 16, 16, 16]], {BOIS: 4, OR_: 2}, teinte=BL, cases=27, pieces=deux(1.1, 15.9, 6.2), etageres=[et(1.8, 8, 15), et(8.6, 8, 15)], son='kitchen_cabinet')
m('kitchen_sink', 'Évier', C, BAS, {BOIS: 3, FER: 3, PIERRE: 1}, 'cuisine_evier', teinte=BL, cases=9, pieces=deux(1.8, 14.2, .8), etageres=[et(2.4, 3, 15)], son='kitchen_cabinet', eau=True)
m('stove_hob', 'Plaque à induction', C, BAS, {BOIS: 3, FER: 3, 'minecraft:redstone': 4, VERRE: 1}, 'cuisine_plaque', teinte=BL, cases=18, pieces=T3(.8, (9.1, 14.2), (1.8, 8.95)), etageres=[et(10, 2, 11), et(2.8, 2, 11)], son='kitchen_drawer', courant=True, chaleur=True, bouton='haut')
m('oven', 'Four encastré', C, BAS, {FER: 5, 'minecraft:redstone': 3, VERRE: 1, PIERRE: 1}, 'cuisine_four', cases=9, pieces=[lid('porte', 1.9, 1.8, -88, [.2, 1.9, -.6, 15.8, 11.6, 1.8])], etageres=[et(6.7, 3, 14, 2, 14)], son='oven', courant=True, four=True, bouton='bandeau')
m('range_hood', 'Hotte aspirante', C, [[.4, 0, 5, 15.6, 1.4, 16], [4, 1.4, 9, 12, 16, 16]], {FER: 4, 'minecraft:redstone': 1}, 'cuisine_hotte', courant=True, lumiere=11, bouton='tout')
m('fridge', 'Réfrigérateur', C, [[0, 0, 1, 16, 32, 16]], {FER: 6, 'minecraft:redstone': 2, 'minecraft:packed_ice': 1}, 'frigo', teinte=0xDDE0E3, parties=[[0, 1, 0]], cases=54, pieces=[porte('porte', 15.9, 2.6, -105, [0, 12, 0, 16, 31.6, 2.6]), porte('porte2', 15.9, 2.6, -105, [0, 1, 0, 16, 11.8, 2.6])], etageres=[et(12.4, 5, 15), et(17.75, 5, 15, h=4), et(22.25, 5, 15, h=4), et(26.75, 5, 15, h=4), et(2, 5, 15, h=3), et(5.8, 5, 15)], son='fridge', courant=True)
m('etagere_epices', 'Étagère à épices', C, [[.5, 4, 10, 15.5, 14, 16]], {BOIS: 2, 'minecraft:glass_bottle': 3})
m('table', 'Table', C, [[0, 14.4, 0, 16, 15.6, 16], [1.2, 0, 1.2, 3.2, 14.4, 3.2], [12.8, 0, 1.2, 14.8, 14.4, 3.2], [1.2, 0, 12.8, 3.2, 14.4, 14.8], [12.8, 0, 12.8, 14.8, 14.4, 14.8]], {BOIS: 3})
m('chaise', 'Chaise', C, [[2.4, 0, 2.2, 13.6, 9.6, 13.6], [2.4, 9.6, 12.8, 13.6, 19.8, 15]], {BOIS: 2, LAINE: 1}, teinte=0x5E7A6B, assise=9.4)
S = 'Salle de bain'
m('lavabo', 'Lavabo', S, [[0, 2, 2.6, 16, 14.4, 16]], {BOIS: 2, 'minecraft:quartz': 3, FER: 1}, teinte=0xE6DCCB, cases=9, pieces=[tir('tiroir', 1, 2.1, 15, 9.7, 2.6, -8)], etageres=[et(3.2, 4, 12, 2, 14)], son='drawer', eau=True)
m('baignoire', 'Baignoire', S, [[0, 0, -16, 16, 10, 16]], {'minecraft:quartz': 6, FER: 2}, parties=[[0, 0, -1]], eau=True, couche=6.5, bain=True)
m('douche', 'Douche', S, [[0, 0, 0, 16, 1.4, 16], [0, 1.4, 0, 16, 30, .6]], {'minecraft:quartz': 2, VERRE: 4, FER: 3}, parties=[[0, 1, 0]], eau=True, verre=True, bouton='tout', douche=True)
m('miroir', 'Miroir', S, [[1, 0, 15, 15, 16, 16]], {VERRE: 2, BOIS: 1})
m('armoire_toilette', 'Armoire de toilette', S, [[1, 1, 9.8, 15, 15, 16]], {VERRE: 2, FER: 1, BOIS: 1}, cases=18, pieces=[porte('porte', 1, 10.6, 105, [1, 1, 9, 15, 15, 11])], etageres=[et(1.7, 11, 15, 2, 14), et(7.9, 11, 15, 2, 14)], son='storage_cabinet')
m('porte_serviette', 'Porte-serviettes', S, [[1.5, 3, 12.6, 14.5, 13, 16]], {FER: 1, LAINE: 1}, teinte=0x8FB3C4)
m('panier_linge', 'Panier à linge', S, [[2.4, 0, 2.4, 13.6, 13, 13.6]], {'minecraft:stick': 6, LAINE: 1}, teinte=0xE8E2D6, cases=27, coffre=True)
m('washing_machine', 'Lave-linge', S, BAS, {FER: 6, 'minecraft:redstone': 2, VERRE: 1}, 'lave_linge', cases=9, pieces=[porte('porte', 11.7, 1.5, -110, [4, 3, 0, 12, 11, 2])], etageres=[et(4, 4, 7, 5, 11, 4)], son='storage_cabinet', courant=True, bouton='bandeau', laver=True)
H = 'Chambre'
m('lit_simple', 'Lit simple', H, [[0, 0, -16, 16, 9.4, 16], [0, 9.4, 14, 16, 15.5, 16]], {BOIS: 3, LAINE: 3}, teinte=0x6E88A6, parties=[[0, 0, -1]], couche=9.4, dort=True)
m('lit_double', 'Lit double', H, [[1, 0, -16, 31, 9.4, 16], [1, 9.4, 14, 31, 15.5, 16]], {BOIS: 5, LAINE: 6}, teinte=0x9A8574, parties=[[0, 0, -1], [1, 0, 0], [1, 0, -1]], couche=9.4, dort=True)
m('chevet', 'Table de chevet', H, [[1.2, 0, 2, 14.8, 13.6, 15.8]], {BOIS: 3, OR_: 2}, teinte=BL, cases=18, pieces=[tir('tiroir', 1.8, 8.5, 14.2, 12.5, 2.2), tir('tiroir2', 1.8, 4.3, 14.2, 8.35, 2.2)], etageres=[et(9.5, 4, 12, 3, 13, 3), et(5.3, 4, 12, 3, 13, 3)], son='drawer')
m('commode', 'Commode', H, BAS, {BOIS: 5, OR_: 3}, teinte=BL, cases=27, pieces=T3(1.6, (10.8, 14.7), (6.6, 10.65), (2.2, 6.45)), etageres=[et(11.8, 3, 12, h=3), et(7.6, 3, 12, h=3), et(3.2, 3, 12, h=3)], son='drawer')
m('armoire', 'Armoire', H, [[0, 0, 1.2, 16, 32, 16]], {BOIS: 8, OR_: 2}, teinte=BL, parties=[[0, 1, 0]], cases=54, pieces=deux(1.6, 31.4, 1.2), etageres=[et(2.1, 4, 14), et(21.6, 4, 14, h=8)], son='storage_cabinet')
O = 'Salon'
SO = [[0, 0, 1, 16, 8.6, 16], [0, 8.6, 10.5, 16, 16, 16]]
CO = {BOIS: 2, LAINE: 3}
m('fauteuil', 'Fauteuil', O, SO + [[0, 8.6, 1.4, 2.9, 11.6, 16], [13.1, 8.6, 1.4, 16, 11.6, 16]], CO, teinte=0x7C8B6F, assise=8.6)
m('canape_gauche', "Canapé, bout gauche", O, SO + [[13.1, 8.6, 1.4, 16, 11.6, 16]], CO, teinte=0x8A8F98, assise=8.6, canape=True, couche=8.8)
m('canape_milieu', 'Canapé, milieu', O, SO, CO, teinte=0x8A8F98, assise=8.6, canape=True, couche=8.8)
m('canape_droite', 'Canapé, bout droit', O, SO + [[0, 8.6, 1.4, 2.9, 11.6, 16]], CO, teinte=0x8A8F98, assise=8.6, canape=True, couche=8.8)
m('pouf', 'Pouf', O, [[2.4, 0, 2.4, 13.6, 8, 13.6]], {LAINE: 2, BOIS: 1}, teinte=0xB98B4E, assise=7.8)
m('table_basse', 'Table basse', O, [[0, 6.4, 1.6, 16, 7.4, 14.4], [1, 0, 2.4, 15, 3.1, 13.6]], {BOIS: 3, FER: 1})
m('meuble_tv', 'Meuble TV', O, [[0, 0, 2.6, 16, 9.6, 16]], {BOIS: 4}, teinte=BL, cases=18, pieces=deux(2.3, 9.5, 2.6), etageres=[et(3, 5, 15)], son='storage_cabinet')
m('bibliotheque', 'Bibliothèque', O, [[0, 0, 6, 16, 32, 16]], {BOIS: 6, 'minecraft:book': 4}, parties=[[0, 1, 0]])
m('tapis', 'Tapis épais', O, [[0, 0, 0, 16, .7, 16]], {LAINE: 1}, teinte=0xCFC5B4)
m('plante', "Plante d'intérieur", O, [[4, 0, 4, 12, 14, 12]], {'minecraft:flower_pot': 1, '#minecraft:saplings': 1})
B = 'Bureau'
m('bureau', 'Bureau', B, [[0, 13.6, 1, 16, 14.8, 16], [9, 0, 2.4, 16, 13.6, 16], [0, 0, 2, .9, 13.6, 16]], {BOIS: 4, FER: 1}, teinte=BL, cases=27, pieces=[tir(g, 9.1, a, 15.9, b, 2.4) for g, a, b in (('tiroir', 9, 13.4), ('tiroir2', 4.6, 8.85), ('tiroir3', .3, 4.45))], etageres=[et(10, 4, 12, 10, 15, 3), et(5.6, 4, 12, 10, 15, 3), et(1.3, 4, 12, 10, 15, 3)], son='drawer')
m('chaise_bureau', 'Chaise de bureau', B, [[2.6, 0, 2.4, 13.4, 9.6, 13.2], [3, 9.6, 12.6, 13, 22, 15.4]], {FER: 3, LAINE: 2}, teinte=0x3C4048, assise=9.4)
m('classeur', 'Classeur métallique', B, [[1.6, 0, 1.6, 14.4, 16, 16]], {FER: 4}, teinte=0x8C98A4, cases=54, pieces=[tir('tiroir', 1.8, 10.8, 14.2, 15.8, 1.6), tir('tiroir2', 1.8, 5.5, 14.2, 10.65, 1.6), tir('tiroir3', 1.8, .2, 14.2, 5.35, 1.6)], etageres=[et(11.8, 3, 12, 3, 13, 4), et(6.5, 3, 12, 3, 13, 4), et(1.2, 3, 12, 3, 13, 4)], son='drawer')
m('etagere_murale', 'Étagère murale', B, [[0, 4, 8, 16, 13.6, 16]], {BOIS: 2, 'minecraft:book': 1})
m('corbeille', 'Corbeille à papier', B, [[3.6, 0, 3.6, 12.4, 9.4, 12.4]], {FER: 1}, cases=9, coffre=True, jette=True)
G = 'Garage'
m('etabli_garage', 'Établi de garage', G, BAS, {BOIS: 3, FER: 4}, cases=27, teinte=0xC4362B, pieces=[tir('tiroir', 1.7, 8.1, 14.3, 13.1, 1.6)], etageres=[et(9.1, 3, 12, 3, 13, 4)], son='drawer', repare=True, bouton='haut')
m('servante', "Servante d'atelier", G, [[.8, 0, 1.8, 16, 15.6, 15.6]], {FER: 6}, teinte=0xC4362B, cases=54, pieces=[tir('tiroir', 1.2, 11.4, 14.8, 14.4, 1.8), tir('tiroir2', 1.2, 7.4, 14.8, 11.25, 1.8), tir('tiroir3', 1.2, 2, 14.8, 7.25, 1.8)], etageres=[et(12.4, 3, 12, 3, 13, 3), et(8.4, 3, 12, 3, 13, 3), et(3, 3, 12, 3, 13, 4)], son='drawer', repare=True, bouton='haut')
m('etagere_metal', 'Étagère de garage', G, [[0, 0, 4, 16, 32, 16]], {FER: 5}, parties=[[0, 1, 0]], cases=54, coffre=True)
m('pneus', 'Pile de pneus', G, [[.7, 0, .7, 15.3, 13.7, 15.3]], {'minecraft:black_dye': 2, FER: 2, 'minecraft:leather': 2}, cases=9, coffre=True)
m('compresseur', "Compresseur d'air", G, [[1, 0, 3, 15, 14, 13]], {FER: 5, 'minecraft:redstone': 2}, courant=True, gonfle=True, bouton='tout')
N = 'Entrée'
m('porte_manteau', 'Porte-manteau', N, [[.6, 0, 12.4, 15.4, 13.4, 16]], {BOIS: 1, LAINE: 1, OR_: 4}, teinte=0x9C7A55, cases=9, coffre=True)
m('meuble_chaussures', 'Meuble à chaussures', N, [[0, 0, 7, 16, 15.8, 16]], {BOIS: 4}, teinte=BL, cases=18, pieces=[lid('porte', 8, 8, -38, [.2, 8, 6, 15.8, 14.4, 8]), lid('porte2', 1.2, 8, -38, [.2, 1.2, 6, 15.8, 7.8, 8])], etageres=[et(8.4, 8.6, 15), et(2, 8.6, 15)], son='storage_cabinet')
m('banc', "Banc d'entrée", N, [[0, 0, 2.6, 16, 9.4, 13.8]], {BOIS: 2, FER: 1, LAINE: 1}, teinte=0x7A6A5C, assise=9.2)
m('paillasson', 'Paillasson', N, [[.4, 0, 3, 15.6, .7, 13]], {'minecraft:stick': 4})
J = 'Jardin'
m('table_jardin', 'Table de jardin', J, [[0, 13.4, 0, 16, 14.4, 16], [1.4, 0, 2.4, 14.6, 13.4, 13.6]], {BOIS: 3, FER: 1})
m('chaise_jardin', 'Chaise de jardin', J, [[1.8, 0, 2.6, 14.2, 8.8, 13], [1.8, 8.8, 12.6, 14.2, 19.5, 15]], {BOIS: 2, FER: 1, LAINE: 1}, teinte=0xE4DAC4, assise=8.6)
m('transat', 'Transat', J, [[1.6, 0, -14, 14.4, 7, 14]], {BOIS: 3, LAINE: 2}, teinte=0x5E93AE, parties=[[0, 0, -1]], couche=7)
m('parasol', 'Parasol', J, [[3.6, 0, 3.6, 12.4, 2, 12.4], [7, 2, 7, 9, 33, 9]], {BOIS: 2, LAINE: 3, PIERRE: 1}, teinte=0xD9C39A, parties=[[0, 1, 0]])
m('barbecue', 'Barbecue', J, [[1.4, 0, 1.4, 14.6, 13.8, 14.6]], {FER: 4, 'minecraft:coal': 2}, chaleur=True, bouton='haut')
m('jardiniere', 'Jardinière', J, [[0, 0, 2.6, 16, 6.6, 13.4]], {BOIS: 2, 'minecraft:dirt': 1})
P = 'Peinture'
m('etabli_peinture', 'Établi de peinture', P, [[0, 0, 0, 16, 14, 16]], {FER: 3, '#minecraft:planks': 1}, atelier='couleur')
m('bac_peinture', 'Bac à peinture', P, [[3, 0, 1, 13, 2.4, 15]], {FER: 1}, teinte=0x1C1D20, bac=True)
m('etabli_meubles', "Établi d'aménagement", P, [[0, 0, 0, 16, 15, 16]], {BOIS: 6, FER: 1}, atelier='meubles')
# La table de craft de Minecraft se pose ainsi, sur deux blocs (EtabliPoseMixin) ; ni catalogue ni onglet.
m('grand_etabli', 'Établi', P, [[0, 0, 0, 32, 16, 16]], {BOIS: 4}, 'etabli_grand', atelier='craft', parties=[[1, 0, 0]])


exec(open(os.path.join(os.path.dirname(os.path.abspath(__file__)), 'plantes.py'), encoding='utf-8').read())
exec(open(os.path.join(os.path.dirname(os.path.abspath(__file__)), 'catalogue2.py'), encoding='utf-8').read())
L.sort(key=lambda d: d['cat'])


def ecrit(p, o):
    p = R + p
    os.makedirs(os.path.dirname(p), exist_ok=True)
    open(p, 'w', encoding='utf8', newline='\n').write(json.dumps(o, ensure_ascii=False, indent=1 if 'scenes' in p or 'recipes' in p else None))


if __name__ == '__main__':
    ecrit('mobilier/catalogue.json', dict(categories=CATS, meubles=L))
    lang = {'itemGroup.' + NS: 'La Papeterie - Mobilier', 'block.%s.partie' % NS: 'Meuble', 'item.%s.pot_peinture' % NS: 'Pot de peinture', 'item.%s.pot_vide' % NS: 'Pot vide', 'item.%s.rouleau' % NS: 'Rouleau à peinture', 'block.%s.borne_accueil' % NS: "Borne d'accueil", 'item.%s.catalogue' % NS: "Catalogue d'aménagement"}
    A, D = 'assets/%s/' % NS, 'data/%s/' % NS
    rot = dict(north=0, east=90, south=180, west=270)
    for d in L:
        i, mo = d['id'], d['modele']
        lang['block.%s.%s' % (NS, i)] = d['nom']
        on = mo + ('--on' if os.path.exists(R + A + 'textures/block/%s_on.png' % mo) else '')
        if d.get('geste') in ('rideau', 'parasol'): on = mo + '--plie'
        ecrit(A + 'blockstates/%s.json' % i, dict(variants={f'baisse={b},facing={f},lit={l}': dict(model=f'{NS}:meuble/{"vide" if b == "true" else on if l == "true" else mo}', y=y) for f, y in rot.items() for l in ('true', 'false') for b in ('true', 'false')}))
        ecrit(D + 'loot_tables/blocks/%s.json' % i, dict(type='minecraft:block', pools=[dict(rolls=1, entries=[dict(type='minecraft:item', name='minecraft:crafting_table' if d.get('atelier') == 'craft' else f'{NS}:{i}')])]))
        if d.get('pieces') or d.get('etal'):
            d.setdefault('pieces', [])
            haut = max(b[4] for b in d['boites'])
            etal = not d['pieces']
            tiroirs = etal or d['pieces'][0]['m'] == 'z'
            surf = [{'from': [e[0], e[1]], 'to': [e[2], e[3]], 'height': e[4], 'clearance': e[5], **({'headroom': 12, 'flat_rest': 'lie'} if tiroirs and not (etal and len(d['etageres']) > 2) else {'aim_height': 3, 'wall': 15, 'open': ['front']})} for e in d['etageres']]
            noeuds = []
            for q in d['pieces']:
                c, p = q['c'], q['p']
                noeuds.append(dict(id=q['g'], pos=p, pickable=True, collider={'from': [round(c[k] - p[k], 2) for k in range(3)], 'to': [round(c[k + 3] - p[k], 2) for k in range(3)]}))
            y = haut - 2 if etal else (min(q['c'][1] for q in d['pieces']) + max(q['c'][4] for q in d['pieces'])) / 2
            large = etal and max(e[2] - e[0] for e in d['etageres']) > 20 or etal and max(e[3] - e[1] for e in d['etageres']) > 20
            if etal and len(d['etageres']) > 2: tiroirs = False
            cam = dict(position=[8, round(y + 30, 1), -44], target=[8, round(y, 1), 4], fov=46, interactive_at=.6) if large else dict(position=[8, round(y + 22, 1), -24], target=[8, round(y - 1, 1), 0], fov=42, interactive_at=.6) if tiroirs else dict(position=[11, round(y + 5, 1), -26 - haut * .75], target=[8, round(y - .5, 1), 4], fov=36, interactive_at=.6)
            ecrit(A + 'diegesis/scenes/%s.json' % i, dict(work_plane=8, idle_visible=True, camera=cam, interface=dict(hide_player=True, inventory_panel=False, highlight_color='#26FFFFFF', counts_on_top=True),
                  inventory_drawer=dict(layout='hotbar', always_open=True, carry_size=3.2), placing=dict(group='items', item_size=5.0 if etal else 3.0 if tiroirs else 2.4, scale_range=[.5, 1.6], counts='hover', physics={}, light_color='#00FFC888', surfaces=surf),
                  player=dict(walk=dict(stand=[8, 0, -15]), reach=dict(lean=20)), nodes=noeuds))
    # L'arrosoir cassé garde son eau et sa couleur
    f = 'loot_tables/blocks/arrosoir.json'
    ecrit(D + f, dict(type='minecraft:block', pools=[dict(rolls=1, entries=[dict(type='minecraft:item', name=NS + ':arrosoir', functions=[dict(function='minecraft:copy_nbt', source='block_entity',
          ops=[dict(source=q, target='BlockEntityTag.' + q, op='replace') for q in ('Litres', 'Couleur')])])])]))
    ecrit('mobilier/plantes.json', PLANTES)
    for i, (nom, base) in FLEURS.items():
        lang['block.%s.%s' % (NS, i)] = nom
        ecrit(A + 'blockstates/%s.json' % i, dict(variants={'': dict(model=f'{NS}:fleur/{i}')}))
        mure = dict(condition='minecraft:block_state_property', block=f'{NS}:{i}', properties=dict(age='3'))
        ecrit(D + 'loot_tables/blocks/%s.json' % i, dict(type='minecraft:block', pools=[dict(rolls=1, entries=[dict(type='minecraft:item', name=f'{NS}:{i}', functions=[dict(function='minecraft:set_count', count=2, conditions=[mure])])])]))
        ecrit(D + 'recipes/%s.json' % i, dict(type='minecraft:crafting_shapeless', category='misc', ingredients=[dict(item='minecraft:' + base), dict(item='minecraft:bone_meal')], result=dict(item=f'{NS}:{i}', count=2)))
    ecrit(A + 'blockstates/partie.json', dict(variants={'': dict(model=NS + ':meuble/vide')}))
    ecrit(A + 'lang/fr_fr.json', lang)
    ecrit(A + 'lang/en_us.json', lang)
    ch = [f'{NS}:{d["id"]}' for d in L if d.get('chaleur')]
    ecrit('data/farmersdelight/tags/blocks/heat_sources.json', dict(replace=False, values=ch))
    ecrit('data/farmersdelight/tags/blocks/tray_heat_sources.json', dict(replace=False, values=ch))
    ecrit(D + 'recipes/etabli_meubles.json', dict(type='minecraft:crafting_shaped', category='misc', pattern=['FF', 'PP', 'PP'], key=dict(F=dict(item=FER), P=dict(tag='minecraft:planks')), result=dict(item=NS + ':etabli_meubles')))
    ecrit(D + 'recipes/rouleau.json', dict(type='minecraft:crafting_shaped', category='misc', pattern=['LL', ' F', ' B'], key=dict(L=dict(tag='minecraft:wool'), F=dict(item=FER), B=dict(item='minecraft:stick')), result=dict(item=NS + ':rouleau')))
    ecrit(D + 'recipes/pot_vide.json', dict(type='minecraft:crafting_shaped', category='misc', pattern=['F F', ' F '], key=dict(F=dict(item=FER)), result=dict(item=NS + ':pot_vide', count=4)))
    ecrit(D + 'recipes/catalogue.json', dict(type='minecraft:crafting_shapeless', category='misc', ingredients=[dict(item='minecraft:book'), dict(tag='minecraft:wool')], result=dict(item=NS + ':catalogue')))
    print(len(L), 'meubles')

# Suite du catalogue. Boîtes et blocs occupés déduits du maillage quand ils ne sont pas donnés.
import struct, math
CATS.insert(8, 'Enfants')
CATS.insert(9, 'Luminaires')
CATS.insert(10, 'Décoration')
for d in L:
    if d['cat'] == 8: d['cat'] = 11
CATS.extend(('Multimédia', 'Bricolage'))  # objets des autres modules : tools/articles.py ; toujours à la fin, l'onglet créatif compte les rayons
MA = dict(b=BOIS, l=LAINE, f=FER, v=VERRE, p=PIERRE, o=OR_, q='minecraft:quartz', r='minecraft:redstone', t='minecraft:terracotta', g='minecraft:glowstone_dust', s='minecraft:stick', c='minecraft:leather', a='#minecraft:saplings', e='#minecraft:small_flowers', x='minecraft:paper', d='minecraft:dirt', w='minecraft:book')


def bornes(mo):
    import glob
    lo, hi = [1e9] * 3, [-1e9] * 3
    for f in glob.glob(R + 'assets/%s/meshes/%s*.mesh' % (NS, mo)):
        reste = os.path.basename(f)[len(mo):-5]
        if reste and reste not in SUFF: continue
        b = open(f, 'rb').read()
        n = struct.unpack('>i', b[:4])[0]
        if not n: continue
        v = struct.unpack('>%df' % (n * 32), b[4:])
        for k in range(3):
            c = v[k::8]
            lo[k], hi[k] = min(lo[k], min(c) * 16), max(hi[k], max(c) * 16)
    return [round(x, 1) for x in lo + hi]


SUFF = {'_teinte', '_glow', '_verre', '_terre', '_vie'} | {'_' + g + t for g in ('porte', 'porte2', 'tiroir', 'tiroir2', 'tiroir3') for t in ('', '_t')}


def n(id, nom, cat, cout, **k):
    c = {}
    for i in range(0, len(cout), 2): c[MA[cout[i]]] = int(cout[i + 1])
    b = bornes(id)
    if b[0] > 1e8:
        print('maillage absent :', id)
        return
    seul = k.pop('seul', False)
    if 'boites' not in k: k['boites'] = [[max(b[j], -16.0) if j != 1 else max(b[1], 0) for j in range(3)] + b[3:]]
    if not seul:
        P = [[x, y, z] for x in range(-2, 3) for y in range(0, 3) for z in range(-2, 2)
             if b[0] < x * 16 + 13 and b[3] > x * 16 + 3 and b[1] < y * 16 + 13 and b[4] > y * 16 + 3 and b[2] < z * 16 + 13 and b[5] > z * 16 + 3 and (x, y, z) != (0, 0, 0)]
        if P: k['parties'] = P
    k.setdefault('teinte', None)
    if k['teinte'] is None: del k['teinte']
    m(id, nom, cat, k.pop('boites'), c, **k)


U = 'Luminaires'
for i, nom, c, lum in (('lampadaire_arc', 'Lampadaire arc', 'f3p1g2', 14), ('lampadaire_trepied', 'Lampadaire trépied', 's3l1g2', 14), ('lampadaire_droit', 'Lampadaire droit', 'f2l1g2', 14), ('lampadaire_papier', 'Lampadaire en papier', 'x5g2', 13), ('lampe_table', 'Lampe de table', 't1l1g1', 12), ('lampe_champignon', 'Lampe champignon', 'v1g2', 12), ('lampe_boule', 'Lampe boule', 'v1o3g1', 12), ('lampe_architecte', "Lampe d'architecte", 'f2g1', 13), ('suspension_osier', 'Suspension en osier', 's5g1', 14), ('suspension_globe', 'Suspension globe', 'v2o2g1', 14), ('suspension_atelier', 'Suspension atelier', 'f3g1', 14), ('suspension_triple', 'Suspension triple', 'f2v2g3', 15), ('suspension_papier', 'Boule en papier', 'x4g1', 14), ('lustre', 'Lustre à six branches', 'o9g4', 15), ('plafonnier', 'Plafonnier', 'v1o2g1', 14), ('applique', 'Applique murale', 'o3l1g1', 12), ('guirlande', 'Guirlande guinguette', 's1v1g2', 10), ('lanterne', 'Lanterne', 'f3v1', 11), ('borne_jardin', 'Borne de jardin', 'f2g1', 11), ('neon', "Tube d'atelier", 'f1v1g1', 15)):
    n(i, nom, U, c, lumiere=lum, courant=i not in ('lanterne', 'guirlande', 'borne_jardin'), bouton='tout', seul=i in ('guirlande',))
O = 'Salon'
sofa = lambda **k: dict(assise=8.6, canape=True, couche=8.8, **k)
n('canape_angle', "Canapé, angle", O, 'b2l4', teinte=0x8A8F98, seul=True, boites=[[0, 0, 0, 16, 8.6, 16], [0, 8.6, 10.5, 16, 16, 16], [0, 8.6, 0, 5, 16, 16]], **sofa())
n('meridienne', 'Méridienne', O, 'b3l5', teinte=0x8A8F98, assise=8.6, couche=8.8, boites=[[0, 0, -14.6, 16, 8.8, 16], [0, 8.8, 10.5, 16, 16, 16]])
n('fauteuil_scandi', 'Fauteuil scandinave', O, 'b2l2', teinte=0xB7793C, assise=8.6, seul=True, boites=[[0, 0, 1, 16, 8.6, 15], [0, 8.6, 10.5, 16, 16, 15]])
for i, nom in (('gauche', 'bout gauche'), ('milieu', 'milieu'), ('droite', 'bout droit')):
    n('scandi_' + i, 'Canapé scandinave, ' + nom, O, 'b2l2', teinte=0xB7793C, seul=True, boites=[[0, 0, 1, 16, 8.6, 15], [0, 8.6, 10.5, 16, 16, 15]], **sofa())
n('fauteuil_oreilles', 'Fauteuil à oreilles', O, 'b1l4', teinte=0x4E6E62, assise=8.8, seul=True, boites=[[.6, 0, 2, 15.4, 9, 14.8], [.6, 9, 11, 15.4, 23.4, 14.8]])
n('fauteuil_bascule', 'Fauteuil à bascule', O, 'b3l2', teinte=0xD8CDB8, assise=8.8, seul=True, boites=[[1.7, 0, 1, 14.3, 9, 15], [1.7, 9, 11.4, 14.3, 23, 15]])
for i, nom, c in (('table_ronde_basse', 'Table basse ronde', 'b3'), ('table_marbre', 'Table basse marbre', 'p1o4q1'), ('tables_gigognes', 'Tables gigognes', 'b3f1'), ('table_appoint', "Bout de canapé", 'f2')): n(i, nom, O, c)
n('meuble_tv_long', 'Grand meuble TV', O, 'b8o2', teinte=BL, cases=54, pieces=[porte('porte', -15.1, 3.4, 95, [-15.1, 3.1, 1.6, -.1, 9.1, 3.6]), tir('tiroir', .9, 3.1, 15.1, 9.1, 2.6), porte('porte2', 31.1, 3.4, -95, [16.1, 3.1, 1.6, 31.1, 9.1, 3.6])], etageres=[et(3.4, 5, 14, -14, -1), et(4, 4, 13, 2, 14), et(3.4, 5, 14, 17, 30)], son='storage_cabinet')
n('mur_tv', 'Panneau mural à lattes', O, 'b4')
n('vitrine', 'Vitrine', O, 'f3v4', cases=36, pieces=[porte('porte', .1, 3, 100, [0, 0, 1, 16, 32, 3])], etageres=[et(y, 5, 15) for y in (.8, 8.4, 16.4, 24.4)], son='storage_cabinet')
n('etagere_cubes', 'Étagère quatre cases', O, 'b4w1', teinte=0xC98F5A, cases=27, coffre=True)
n('etagere_cubes_haute', 'Étagère huit cases', O, 'b8w2', teinte=0x6B8794, cases=54, coffre=True)
n('etagere_echelle', 'Étagère échelle', O, 'b3f2')
n('etagere_tubes', 'Étagère industrielle', O, 'b4f4', cases=36, coffre=True)
n('cheminee', 'Cheminée', O, 'p5q1', lumiere=14, bouton='tout', chaleur=True)
n('tapis_rond', 'Tapis rond', O, 'l3', teinte=0xC9B79C, seul=True, boites=[[0, 0, 0, 16, .7, 16]])
n('tapis_raye', 'Tapis rayé', O, 'l3', teinte=0x3F5A73)
D_ = 'Décoration'
n('rideau', 'Rideau long', D_, 'l3o1', teinte=0xD9CDB9, passe=True)
for i, nom, c in (('cadre_soleil', 'Affiche Soleil', 'b1x1'), ('cadre_formes', 'Affiche Formes', 'b1x1'), ('cadres_trio', 'Trio de cadres', 'b1x3'), ('horloge', 'Horloge murale', 'b1o2'), ('vase_fleurs', 'Vase fleuri', 't1e3'), ('vase_pampa', 'Vase et herbes sèches', 't1s3'), ('cactus', 'Cactus en pot', 't1d1'), ('grande_plante', 'Grande plante', 't1a2'), ('plante_suspendue', 'Plante suspendue', 't1a1'), ('vide_poche', 'Vide-poche', 't1'), ('globe', 'Globe terrestre', 'b1o2')): n(i, nom, D_, c)
n('bougies', 'Trio de bougies', D_, 'p1s1', lumiere=8, bouton='tout', courant=False)
C = 'Cuisine'
n('ilot', 'Îlot central', C, 'b5o2', cases=27, teinte=0x2F4A5E, pieces=deux(1.8, 14.2, .8), etageres=[et(2.4, 3, 14)], son='kitchen_cabinet')
n('coin_cuisine', "Panneau d'angle de cuisine", C, 'b3p1', teinte=BL)
n('table_ronde', 'Table ronde', C, 'b4', seul=True, boites=[[-3, 14.2, -3, 19, 15.4, 19], [6.6, 0, 6.6, 9.4, 14.2, 9.4]])
n('table_longue', 'Grande table', C, 'b6f2', boites=[[0, 14, -16, 16, 15.4, 16]])
for i, nom, c, t, h in (('tabouret_bar', 'Tabouret de bar', 'b1f2', None, 12.8), ('tabouret_velours', 'Tabouret velours', 'l2o3', 0x7A3B46, 14), ('chaise_coque', 'Chaise coque', 'b1q1', 0xE3E0D8, 9.4), ('chaise_bistrot', 'Chaise bistrot', 'b2s2', None, 9), ('chaise_haute', 'Chaise haute', 'b2f1', 0x9FBFB3, 15)):
    n(i, nom, C, c, teinte=t, assise=h, seul=True, boites=[[3, 0, 3, 13, h, 13]])
n('micro_ondes', 'Micro-ondes', C, 'f3r2v1', cases=4, pieces=[porte('porte', 1, 4, 100, [1, 0, 2.4, 11.3, 8, 4])], etageres=[et(1, 6, 12, 3, 10)], son='microwave', courant=True, four=True, bouton='droite')
n('lave_vaisselle', 'Lave-vaisselle', C, 'f5r2p1', teinte=BL, cases=18, pieces=[lid('porte', 1.8, 1.7, -86, [.1, 1.8, -.4, 15.9, 14.2, 1.7])], etageres=[et(4.2, 3, 14), et(8.6, 3, 14)], son='oven', courant=True)
n('gaziniere', 'Cuisinière', C, 'f6o3', cases=9, pieces=[lid('porte', 1.9, 1.8, -88, [.2, 1.9, -.4, 15.8, 12, 1.8])], etageres=[et(2.4, 3, 14, 2, 14)], son='oven', chaleur=True, four=True, bouton='haut')
for i, nom, c, t in (('cafetiere', 'Cafetière', 'f2v1', None), ('grille_pain', 'Grille-pain', 'f2', 0xC94F3D), ('bouilloire', 'Bouilloire', 'f2', 0xE8DFC8), ('bloc_couteaux', 'Bloc à couteaux', 'b1f2', None), ('corbeille_fruits', 'Corbeille de fruits', 's3', None), ('vaisselle', 'Pile de vaisselle', 'q1t1', None), ('desserte', 'Desserte à roulettes', 'f4', 0x6E8C8A)): n(i, nom, C, c, teinte=t, **(dict(cases=27, coffre=True) if i == 'desserte' else dict(cafe=True) if i == 'cafetiere' else {}))
n('poubelle', 'Poubelle à pédale', C, 'f3', teinte=0xBFC4C6, cases=9, pieces=[lid('porte', 12.2, 12.2, 75, [3.6, 11.6, 3.6, 12.4, 14, 12.4])], etageres=[et(1, 5, 11, 5, 11, 9)], son='storage_cabinet', jette=True)
n('porte_bouteilles', 'Casier à bouteilles', C, 'b3', cases=18, coffre=True)
S = 'Salle de bain'
n('wc', 'Toilettes', S, 'q4f1', toilettes=True, assise=8.3)
n('double_vasque', 'Double vasque', S, 'b5q4f2', teinte=BL, cases=36, pieces=[tir('tiroir', -14.8, 2.2, 7.9, 9.6, 2.6, -8), tir('tiroir2', 8.1, 2.2, 30.8, 9.6, 2.6, -8)], etageres=[et(3.2, 4, 12, -13, 7), et(3.2, 4, 12, 9, 30)], son='drawer', eau=True)
n('colonne_bain', 'Colonne de rangement', S, 'b6o2', teinte=BL, cases=36, pieces=[porte('porte', 1, 5, 100, [1, .2, 3, 15, 15.8, 5]), porte('porte2', 1, 5, 100, [1, 16.2, 3, 15, 31.8, 5])], etageres=[et(.8, 6, 15), et(8.6, 6, 15), et(16.6, 6, 15), et(24.6, 6, 15)], son='storage_cabinet')
n('seche_serviettes', 'Sèche-serviettes', S, 'f4l1', teinte=0xE9E4DA)
n('miroir_rond', 'Miroir rond', S, 'v2o3')
n('tapis_bain', 'Tapis de bain', S, 'l1', teinte=0x9FB9B2)
n('savon', 'Savon et brosses', S, 'q1')
n('derouleur', 'Porte-papier', S, 'o2x1')
n('tabouret_bain', 'Tabouret de bain', S, 'b1', assise=8.6)
H = 'Chambre'
n('lit_metal', 'Lit en métal', H, 'f5l3', teinte=0xC2A78B, couche=9.4, dort=True)
n('lit_capitonne', 'Grand lit capitonné', H, 'b4l9', teinte=0x3E5560, couche=9.6, dort=True, boites=[[1, 0, -16, 31, 9.4, 16], [1, 9.4, 13.6, 31, 22, 16]])
n('lit_hopital', "Lit d'hôpital", H, 'f6l3', teinte=0x7FA9C4, couche=9.4, dort=True, soin=True, seul=True, parties=[[0, 0, -1]], boites=[[0, 0, -16, 16, 9.4, 16], [0, 9.4, 14.4, 16, 16.4, 16], [0, 9.4, -16, 16, 12, -14.4]])
n('commode_haute', 'Commode haute', H, 'b7o3', teinte=BL, cases=54, pieces=[tir('tiroir', .2, 18.8, 15.8, 26.6, 1.6), tir('tiroir2', .2, 10.2, 15.8, 18.6, 1.6), tir('tiroir3', .2, 1.5, 15.8, 10, 1.6)], etageres=[et(19.8, 3, 12, h=5), et(11.2, 3, 12, h=5), et(2.5, 3, 12, h=5)], son='drawer')
n('coiffeuse', 'Coiffeuse', H, 'b4v1o2', teinte=0xE6C9C4, cases=9, pieces=[tir('tiroir', .6, 7.7, 15.4, 10.9, 2.8, -7)], etageres=[et(8.7, 4, 11, 2, 14, 2)], son='drawer')
n('miroir_pied', 'Miroir sur pied', H, 'b2v3')
n('portant', 'Portant à vêtements', H, 'f4l2', cases=27, coffre=True)
n('banc_lit', 'Banc de lit', H, 'l3o4', teinte=0xCDBFAE, assise=8.8)
n('armoire_coulissante', 'Armoire à portes coulissantes', H, 'b9v4', teinte=BL, cases=54, pieces=[dict(g='porte', m='g', a=15.2, p=[0, 0, 0], c=[.2, 1.6, 1.6, 15.7, 31.4, 3]), dict(g='porte2', m='g', a=-15.2, p=[0, 0, 0], c=[16, 1.6, .8, 31.8, 31.4, 2])], etageres=[et(2.1, 5, 14, 1, 15), et(2.1, 5, 14, 17, 31), et(23.9, 5, 14, 1, 31)], son='storage_cabinet')
n('coffre', 'Coffre de bout de lit', H, 'b4l1', teinte=0xA4552F, cases=27, pieces=[lid('porte', 9, 15, 70, [.2, 9, 2.6, 15.8, 11.4, 15.2])], etageres=[et(1, 5, 13, h=7)], son='storage_cabinet')
B = 'Bureau'
n('bureau_treteaux', 'Bureau à tréteaux', B, 'b5')
n('caisson', 'Caisson à roulettes', B, 'b3o2', teinte=0xE0A93B, cases=27, pieces=[tir('tiroir', 3.1, 9, 12.9, 12.4, 1.6), tir('tiroir2', 3.1, 5.4, 12.9, 8.85, 1.6), tir('tiroir3', 3.1, 1.8, 12.9, 5.25, 1.6)], etageres=[et(10, 3, 11, 4, 12, 2), et(6.4, 3, 11, 4, 12, 2), et(2.8, 3, 11, 4, 12, 2)], son='drawer')
n('fauteuil_direction', 'Fauteuil de direction', B, 'f3c4', assise=10.2, seul=True, boites=[[2, 0, 2, 14, 10.4, 13.4], [2.6, 10.4, 12, 13.4, 26, 15.4]])
for i, nom, c in (('tableau_liege', 'Tableau en liège', 'b2x2'), ('tableau_blanc', 'Tableau blanc', 'f2q1'), ('imprimante', 'Imprimante', 'f3r2x2'), ('organiseur', 'Range-stylos', 'f1x1')): n(i, nom, B, c)
N = 'Entrée'
n('console', "Console d'entrée", N, 'b3f2', cases=9, coffre=True)
n('pateres', 'Patères', N, 'b1f1')
n('arbre_manteaux', 'Porte-manteau sur pied', N, 'b3l1', teinte=0x5B6B7C)
n('porte_parapluies', 'Porte-parapluies', N, 'f2l1')
n('vestiaire', 'Vestiaire', N, 'b8l1', teinte=0xC2B59F, cases=27, coffre=True)
G = 'Garage'
n('panneau_outils', "Panneau d'outils", G, 'f4b1')
n('caisse_outils', 'Caisse à outils', G, 'f4', teinte=0xC4362B, cases=18, coffre=True)
n('bidon_huile', "Bidon d'huile", G, 'f1', teinte=0x2F6FB0)
n('cric', 'Cric rouleur', G, 'f5', repare=True, bouton='tout')
n('extincteur', 'Extincteur', G, 'f3')
n('cone', 'Cône de chantier', G, 'f1')
n('tabouret_atelier', "Tabouret d'atelier", G, 'f2l1', teinte=0x2B2D31, assise=11.2)
n('pneus_mur', 'Pneus au mur', G, 'f3c2')
J = 'Jardin'
JS = [[0, 0, 1.4, 16, 8.4, 16], [0, 8.4, 10.5, 16, 15.4, 16]]
n('jardin_fauteuil', 'Fauteuil tressé', J, 's6l2', teinte=0xE9E2D2, assise=8.3, seul=True, boites=JS)
for i, nom in (('gauche', 'bout gauche'), ('milieu', 'milieu'), ('droite', 'bout droit')): n('jardin_' + i, 'Canapé tressé, ' + nom, J, 's6l2', teinte=0xE9E2D2, seul=True, boites=JS, **sofa())
n('jardin_table_basse', 'Table basse tressée', J, 's6v1')
n('brasero', 'Brasero', J, 'f4', lumiere=14, chaleur=True, bouton='tout')
n('coffre_jardin', 'Coffre de jardin', J, 'b4f1', cases=54, pieces=[lid('porte', 9.6, 15, 70, [0, 9, 2, 16, 10.8, 15])], etageres=[et(1, 5, 13, h=8)], son='cooler')
n('bac_potager', 'Bac potager', J, 'b4d2')
n('arrosoir', 'Arrosoir', J, 'f3', teinte=0x4F7A5C)
n('pot_fleur', 'Pot de fleur', J, 't1d1', teinte=0xB5643C)
n('pot_jardin', 'Grand pot de jardin', J, 't3d1', teinte=0xB5643C)
n('hamac', 'Hamac', J, 'b4l3', teinte=0xD98F4E, couche=5, boites=[[2, 0, -14, 14, 6, 14]])
n('grand_pot', 'Arbuste en pot', J, 't3a1', teinte=0xB5674A)
n('boite_lettres', 'Boîte aux lettres', J, 'b1f3', teinte=0x3F6E8C, cases=9, pieces=[porte('porte', 4, 3, 105, [4, 11, 1.6, 12, 18, 3])], etageres=[et(11.7, 4, 12, 5, 11, 5)], son='storage_cabinet')
K = 'Enfants'
n('lit_enfant', 'Lit enfant', K, 'b3l3', teinte=0x7FB2C9, couche=8.6, dort=True)
n('lit_bebe', 'Lit à barreaux', K, 'b3s6l1', teinte=0xF0D9A8)
n('coffre_jouets', 'Coffre à jouets', K, 'b4', teinte=0xE8857A, cases=27, pieces=[lid('porte', 8, 14, 70, [.8, 8, 2.6, 15.2, 9, 14.2])], etageres=[et(1, 5, 12, 3, 13, 6)], son='storage_cabinet')
n('table_enfant', 'Table à dessin', K, 'b2x1', teinte=0xF2C14E)
n('chaise_enfant', 'Petite chaise', K, 'b1', teinte=0x6FB7A0, assise=6)
n('ours', 'Ours en peluche', K, 'l3', teinte=0xB07B4A)
n('cubes_jeu', 'Cubes de jeu', K, 'b1')
n('tipi', 'Tipi', K, 's4l5', teinte=0xF1E9DA, boites=[[0, 0, 0, 16, .6, 16]], passe=True)
n('bibli_enfant', 'Présentoir à livres', K, 'b2w3')
n('tapis_route', 'Tapis circuit', K, 'l3', teinte=0x7DAE6B)
n('fusee', 'Fusée', K, 'f2', teinte=0xF3F1EC)


# ------------------------------------------------------------------ chaque meuble sert à quelque chose
def cherche(id): return next(d for d in L if d['id'] == id)


# Plateaux : on y pose ses objets à la main (Diegesis), ils restent visibles. [x0, z0, x1, z1, hauteur, place]
for i, s in dict(
        table=[et(15.6, 1, 15, h=8)], table_basse=[et(7.4, 2.4, 13.6, h=8), et(3.1, 3.6, 12.4, 2, 14, 3)], table_ronde=[et(15.4, 0, 16, 0, 16, 8)], table_longue=[et(15.4, -15, 15, h=8)],
        table_ronde_basse=[et(7.3, 3, 13, 3, 13, 8)], table_marbre=[et(7.5, 3, 13, 3, 13, 8)], tables_gigognes=[et(8.2, 5, 14, 2, 12, 8)], table_appoint=[et(9.9, 5, 11, 5, 11, 8)],
        table_jardin=[et(14.4, 1, 15, h=8)], jardin_table_basse=[et(7, 2, 14, h=8)], bureau_treteaux=[et(14.8, 2, 15, -15, 15, 8)], table_enfant=[et(8.4, 3, 13, 3, 13, 8)], console=[et(14, 9, 15, h=8), et(4.6, 9.4, 15, 9, 15, 7)],
        coin_cuisine=[et(16, 2, 15, h=8)], desserte=[et(13, 4, 12, 3, 13, 6), et(7.8, 4, 12, 3, 13, 4), et(2.4, 4, 12, 3, 13, 4)], etagere_murale=[et(8, 9, 15, 7, 15, 7)], etagere_epices=[et(11.4, 11, 15, h=5)],
        etagere_echelle=[et(4.7, 8, 15, 2, 14, 6), et(12.3, 10, 15, 2, 14, 6), et(19.9, 12, 15, 2, 14, 6), et(27.5, 13, 15.6, 2, 14, 5)], etagere_tubes=[et(2.8, 8, 15, h=7), et(11.8, 8, 15, h=7), et(20.8, 8, 15, h=7), et(29.8, 8, 15, h=6)],
        etagere_metal=[et(1.7, 5, 15, h=8), et(11.7, 5, 15, h=8), et(21.7, 5, 15, h=8), et(31.7, 5, 15, h=6)], etagere_cubes=[et(8.9, 4, 14, 9, 15, 6), et(.9, 4, 14, 1, 7, 6), et(16, 4, 15, h=7)], etagere_cubes_haute=[et(16.9, 4, 14, h=6), et(24.9, 4, 14, h=6), et(32, 4, 15, h=6)],
        bibliotheque=[et(32, 7, 15, h=6), et(1.4, 6.4, 7.2, h=6), et(9.2, 6.4, 7.2, h=6), et(17, 6.4, 7.2, h=6)], bibli_enfant=[et(1.4, 8.6, 10, h=4)], vestiaire=[et(9, 5, 12, h=9), et(25.8, 5, 14, 8, 15, 5)], corbeille_fruits=[et(1.2, 6, 10, 6, 10, 5)], vide_poche=[et(.5, 6.4, 9.6, 6.4, 9.6, 3)],
        organiseur=[et(2.2, 6, 10, 9, 12, 5)], savon=[et(.5, 6, 10, 7, 9, 3)], tabouret_bain=[et(8.6, 5, 11, 4, 12, 7)], porte_bouteilles=[et(11.9, 5, 14, 2, 14, 4)], cheminee=[et(15.8, 6, 15, h=7)], panier_linge=[et(11, 4, 12, 4, 12, 6)], corbeille=[et(5, 6, 10, 6, 10, 6)],
        etabli_meubles=None, chevet=None).items():
    d = cherche(i)
    if s is None: continue
    d['etageres'], d['etal'] = s, True
    d.setdefault('cases', 9 if len(s) < 3 else 18)
    d.pop('coffre', None)
# Petits rangements ouverts : on y pose à la main, comme sur une table
for i, s in dict(bloc_couteaux=[et(6, 7, 10, 6, 10, 4)], vaisselle=[et(1.9, 6, 10, 2, 8, 6)], porte_serviette=[et(13, 12.6, 14.2, 3.4, 12.6, 3)], portant=[et(.8, 4, 12, 2, 14, 10)], pneus=[et(13.7, 3, 13, 3, 13, 6)], panneau_outils=[et(1, 11, 15, 1, 15, 14)],
        caisse_outils=[et(7.6, 5, 11, 3, 13, 5)], pneus_mur=[et(16.7, 6, 13, 2, 15, 6)], porte_manteau=[et(13.4, 14.4, 16, 1, 15, 5)], paillasson=[et(.7, 4, 12, 2, 14, 3)], pateres=[et(11.4, 14.4, 16, 1, 15, 5)], arbre_manteaux=[et(1, 5, 11, 5, 11, 8)],
        porte_parapluies=[et(1, 6, 10, 6, 10, 12)], lit_bebe=[et(7, 4, 13, 3, 13, 6)]).items():
    d = cherche(i)
    d['etageres'], d['etal'] = s, True
    d['cases'] = max(9, d.get('cases', 9) // 9 * 9)
    d.pop('coffre', None)
# Un cadre pivote et cache un petit coffre
for i, q in dict(cadre_soleil=[(2, 1, 14, 15)], cadre_formes=[(1, 3, 15, 13)], cadres_trio=[(.4, 5.4, 6.4, 13.4), (7.2, 8.6, 15.4, 15.6), (8, 1, 13.6, 7.8)]).items():
    d = cherche(i)
    d['cases'], d['pieces'] = 9, [dict(g=g, m='y', a=-105, p=[x1, 0, 15.9], c=[x0, y0, 14.6, x1, y1, 15.9]) for g, (x0, y0, x1, y1) in zip(('porte', 'porte2', 'tiroir'), q)]
    d['etageres'], d['son'] = [et(y0 + .8, 14.4, 15.9, x0 + .8, x1 - .8, y1 - y0 - 1.6) for x0, y0, x1, y1 in q], 'storage_cabinet'
cherche('micro_ondes')['cases'] = 9
cherche('mur_tv').update(lumiere=9, bouton='tout', courant=True)
for i in ('lampe_table', 'lampe_champignon', 'lampe_boule', 'lampe_architecte', 'bougies', 'lanterne', 'vase_fleurs', 'vase_pampa', 'cactus', 'plante', 'globe', 'savon', 'organiseur', 'imprimante', 'vaisselle', 'corbeille_fruits', 'bloc_couteaux', 'grille_pain', 'bouilloire', 'cafetiere',
          'vide_poche', 'ours', 'cubes_jeu', 'fusee', 'bac_peinture', 'caisse_outils', 'bidon_huile', 'corbeille', 'arrosoir', 'pot_fleur'): cherche(i)['petit'] = True
# Gestes : ce que fait un clic
for i, a in dict(plante='plante', cactus='plante', grande_plante='plante', plante_suspendue='plante', grand_pot='plante', vase_fleurs='fleurs', vase_pampa='fleurs', horloge='heure', globe='globe',
        miroir='miroir', miroir_rond='miroir', miroir_pied='miroir', coiffeuse='', armoire_toilette='', imprimante='copie', tableau_blanc='tableau', tableau_liege='tableau', derouleur='papier', savon='', grille_pain='pain', bouilloire='the',
        extincteur='eteint', arrosoir='arrose', ours='calin', cubes_jeu='jeu', fusee='fusee', tapis_route='jeu', seche_serviettes='seche', bidon_huile='', cone='cone', rideau='rideau', parasol='', tapis='tapis', tapis_rond='tapis', tapis_raye='tapis', tapis_bain='tapis', tipi='tipi').items():
    if a: cherche(i)['geste'] = a
# Bacs et pots à garnir : places des plantes (x, y, z en pixels, échelle)
for i, t in dict(bac_potager=[(x, 9.9, 8, .6) for x in (3.4, 8, 12.6)], jardiniere=[(x, 5.9, 8, .62) for x in (3.4, 8, 12.6)], pot_fleur=[(8, 5.5, 8, .72)], pot_jardin=[(8, 8.8, 5.2, .8), (5.2, 8.8, 9.8, .8), (10.8, 8.8, 9.8, .8)]).items():
    cherche(i)['trous'] = [list(q) for q in t]
cherche('bidon_huile').update(repare=True, bouton='tout')
cherche('seche_serviettes').update(courant=True)
cherche('rideau').update(bouton='')
cherche('caisse_outils').update(repare=True, bouton='haut')
# Un parasol se plie, un rideau s'ouvre : la forme change avec l'état allumé
cherche('parasol')['geste'] = 'parasol'
# Cuves creuses : on vise le robinet ou la bonde, et l'eau tient dedans
cherche('kitchen_sink')['boites'] = [[0, 0, 1, 16, 10.9, 16], [0, 10.9, 1, 2.6, 16, 16], [13.4, 10.9, 1, 16, 16, 16], [2.6, 10.9, 1, 13.4, 16, 2.8], [2.6, 10.9, 12, 13.4, 16, 16]]
cherche('lavabo')['boites'] = [[0, 2, 2.6, 16, 11.6, 16], [0, 11.6, 2.6, 2, 14.4, 16], [14, 11.6, 2.6, 16, 14.4, 16], [2, 11.6, 2.6, 14, 14.4, 4], [2, 11.6, 13, 14, 14.4, 16]]
cherche('baignoire').update(boites=[[0, 0, -16, 16, 2.4, 16], [0, 2.4, -16, 2, 11, 16], [14, 2.4, -16, 16, 11, 16], [2, 2.4, -16, 14, 11, -14], [2, 2.4, 14, 14, 11, 16]], couche=2.6)
cherche('double_vasque')['boites'] = [[-16, 2, 2.6, 32, 11, 16]] + [b for x in (-4, 20) for b in ([x - 4.4, 11, 4.2, x + 4.4, 11.5, 13], [x - 5.2, 11, 5, x - 4.2, 14, 12.2], [x + 4.2, 11, 5, x + 5.2, 14, 12.2], [x - 4.2, 11, 3.4, x + 4.2, 14, 4.4], [x - 4.2, 11, 12.8, x + 4.2, 14, 13.8])]
cherche('lave_vaisselle').update(laver=True, bouton='haut')
for i in ('cafetiere', 'grille_pain', 'bouilloire', 'imprimante'): cherche(i)['courant'] = True
# Luminaires : des supports. L'ampoule, le câble et l'interrupteur viennent d'Electricity. (style voisin, pose, ampoules, foyer)
for i, (st, po, na, fo) in dict(lampadaire_arc=('FLOOR_LAMP', 'sol', 1, (4, 22, 5)), lampadaire_trepied=('FLOOR_LAMP', 'sol', 1, (8, 23, 8)), lampadaire_droit=('FLOOR_LAMP', 'sol', 1, (8, 24, 8)), lampadaire_papier=('FLOOR_LAMP', 'sol', 1, (8, 13, 8)),
        lampe_table=('DESK_LAMP', 'sol', 1, (8, 10, 8)), lampe_champignon=('DESK_LAMP', 'sol', 1, (8, 7, 8)), lampe_boule=('DESK_LAMP', 'sol', 1, (8, 4.6, 8)), lampe_architecte=('DESK_LAMP', 'sol', 1, (5.7, 10.4, 6.5)),
        suspension_osier=('PENDANT_DOME', 'plafond', 1, (8, 5.5, 8)), suspension_globe=('PENDANT_GLOBE', 'plafond', 1, (8, 6.5, 8)), suspension_atelier=('PENDANT_DOME', 'plafond', 1, (8, 5, 8)), suspension_triple=('TRACK_SPOTS', 'plafond', 3, (8, 3, 8)),
        suspension_papier=('PENDANT_GLOBE', 'plafond', 1, (8, 7.8, 8)), lustre=('CHANDELIER', 'plafond', 6, (8, 9, 8)), plafonnier=('CEILING_LIGHT', 'plafond', 1, (8, 12.8, 8)), applique=('WALL_GLOBE', 'mur', 1, (8, 10.8, 12.6)),
        guirlande=('LED_CORNICE', 'tout', 1, (8, 9, 8)), borne_jardin=('WALL_LANTERN', 'sol', 1, (8, 11.3, 8)), neon=('LED_BAR', 'mur', 2, (8, 8, 13.6))).items():
    cherche(i).update(lampe=st, pose=po, ampoules=na, foyer=list(fo), courant=True)
RESTE = [d['id'] for d in L if not any(d.get(k) for k in ('cases', 'assise', 'couche', 'eau', 'bouton', 'atelier', 'bac', 'geste', 'cafe', 'toilettes', 'chaleur', 'lumiere', 'trous'))]
print('sans fonction :', RESTE)
print('coffre simple :', [d['id'] for d in L if d.get('cases') and not d.get('pieces') and not d.get('etal')], '· pas des rangées :', [d['id'] for d in L if d.get('cases', 0) % 9])

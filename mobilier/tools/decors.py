"""Pièces mises en scène du catalogue. Unités : blocs. x grandit vers la gauche de l'image, z vers le fond ; rot 0 = dos au mur du fond, 90 = dos au mur de gauche.
Ligne : 'id x y z rot [couleur hexa]'."""
import json
D = []


def d(cat, titre, texte, mur, sol, objets, l=5, p=4, dehors=False, mur2=None):
    o = []
    for x in objets.strip().split('\n'):
        a = x.split()
        o.append(dict(id=a[0], x=float(a[1]), y=float(a[2]), z=float(a[3]), r=float(a[4]), c=int(a[5], 16) if len(a) > 5 else -1))
    D.append(dict(cat=cat, titre=titre, texte=texte, mur=mur, mur2=mur2 or mur, sol=sol, l=l, p=p, dehors=dehors, objets=o))


d('Salon', 'Le dimanche, on ne bouge pas.', "Un canapé où tout le monde tient, une lampe qui se penche, et rien d'urgent.", 0xC9D2C4, 'spruce_planks', '''
canape_droite 1 0 3 0
canape_milieu 2 0 3 0
canape_gauche 3 0 3 0
lampadaire_arc 0 0 3 0
grande_plante 4 0 3 0
tapis_rond 2 0 1.2 0
table_ronde_basse 2 0.05 1.4 0
bougies 2 0.53 1.4 0
fauteuil_scandi 4 0 1.2 70
cadres_trio 1.5 1.6 3 0
cadre_soleil 3 1.6 3 0
pouf 0.2 0 1 0''', mur2=0xB9C4B4)
d('Salon', 'Une bonne série, une bonne flambée.', 'Des rangements qui ferment, un écran bien posé, un fauteuil à oreilles.', 0x3E4F55, 'dark_oak_planks', '''
mur_tv 1 0 3 0
mur_tv 2 0 3 0
mur_tv 3 0 3 0
meuble_tv_long 2 0 3 0
multimedia:tv_flat 2 0.62 3 0
vase_pampa 0.6 0.62 3 0
lampe_boule 3.4 0.62 3 0
etagere_cubes_haute 0 0 3 0
cheminee 4 0 2 90
horloge 4 1.4 2 90
fauteuil_oreilles 3.4 0 0.6 140
table_appoint 2.3 0 0.5 0
tapis_raye 1.7 0 1.5 0
plante 4 0 3 0''', mur2=0x46585E)
d('Cuisine', 'Ça mijote, ça discute.', "Tiroirs, four, plaque : tout est là, à portée de main, et l'îlot sert de comptoir.", 0xE4DDCF, 'oak_planks', '''
fridge 4 0 3 0
cuisine_tiroirs 3 0 3 0 5F7C6D
stove_hob 2 0 3 0 5F7C6D
kitchen_sink 1 0 3 0 5F7C6D
oven 0 0 3 0
range_hood 2 1.9 3 0
cuisine_haut 3 1.9 3 0 5F7C6D
cuisine_haut 1 1.9 3 0 5F7C6D
etagere_epices 0 1.7 3 0
bouilloire 3 1 3.1 -30
bloc_couteaux 0.2 1 3.1 0
ilot 2.6 0 0.8 180
ilot 1.6 0 0.8 180
corbeille_fruits 2.2 1 0.8 0
suspension_atelier 2.6 1.9 0.8 0
suspension_atelier 1.6 1.9 0.8 0
tabouret_bar 0.5 0 0.4 0''')
d('Cuisine', 'À table !', 'Une grande table, des chaises qui ne se ressemblent pas, et du pain chaud.', 0xD9A48A, 'birch_planks', '''
table_longue 2 0 2 90
table_longue 3 0 2 -90
chaise_coque 1.3 0 2.9 0 E9C46A
chaise_bistrot 2.4 0 2.9 0
chaise_coque 3.5 0 2.9 0 7FA08E
chaise 1.7 0 0.9 180
chaise_coque 2.9 0 0.9 180
vaisselle 1.6 0.97 2 20
vase_fleurs 2.6 0.97 2 0
suspension_osier 2.5 1.8 2 0
desserte 0 0 3 0
gaziniere 4.2 0 3 0
cadre_formes 1 1.6 3 0
cadre_soleil 3 1.6 3 0''', mur2=0xD49C81)
d('Salle de bain', 'Dix minutes rien que pour toi.', "L'eau est chaude, les serviettes aussi.", 0xB8CFCB, 'smooth_quartz', '''
baignoire 4 0 3 0
lavabo 1 0 3 0
lavabo 2 0 3 0
miroir_rond 1 1.4 3 0
miroir_rond 2 1.4 3 0
savon 1.5 0.9 3 0
colonne_bain 0 0 3 0
seche_serviettes 4 0.9 1.4 90
tapis_bain 3 0 1.4 0
tabouret_bain 2.8 0 2.6 0
bougies 2.8 0.54 2.6 0
panier_linge 0.2 0 1.6 0
plante_suspendue 3 2 3 0
applique 1.5 1.5 3 0''')
d('Chambre', 'Encore cinq minutes.', 'Un grand lit capitonné, des tables de chevet, des rideaux lourds. Bonne nuit.', 0x6F7F8E, 'oak_planks', '''
lit_capitonne 2 0 3 0
chevet 0.6 0 3 0
chevet 4 0 3 0
lampe_table 0.6 0.85 3 0
lampe_table 4 0.85 3 0
tapis_rond 1.8 0 0.6 0 E8DFD0
banc_lit 1.8 0 0.9 0
banc_lit 2.8 0 0.9 0
suspension_papier 2.4 2 1.4 0
cadre_formes 2.4 1.7 3 0
rideau 4 0 1.6 90
rideau 4 0 0.6 90
miroir_pied -0.2 0 2 -30''')
d('Chambre', 'Chaque chose à sa place.', 'Portes coulissantes, grands tiroirs, portant : la tenue du jour est vite trouvée.', 0xE3D3C8, 'spruce_planks', '''
armoire_coulissante 3 0 3 0
commode_haute 2 0 3 0
coiffeuse 1 0 3 0
pouf 1 0 2 0 C98F94
portant 0 0 3 0
lampe_champignon 2.05 1.75 3.1 0
tapis_raye 2.4 0 1.4 90
coffre 4 0 0.8 90
lampadaire_trepied 4 0 1.8 0
panier_linge 0 0 1.8 0''')
d('Bureau', 'De grandes idées, un petit coin.', 'Un plateau, une bonne chaise et de la lumière au bon endroit.', 0xCBB994, 'birch_planks', '''
bureau_treteaux 3 0 3 0
caisson 3.2 0 3 0
fauteuil_direction 2.4 0 1.7 160
lampe_architecte 3.3 0.93 3.1 0
globe 1.9 0.93 3.1 0
organiseur 2.6 0.93 3.1 0
tableau_liege 2 1.5 3 0
tableau_blanc 3 1.5 3 0
etagere_tubes 0.8 0 3 0
classeur 0 0 3 0
imprimante 0 1 3.1 0
etagere_murale 4 1.4 2 90
grande_plante 4 0 2 0
corbeille 1.4 0 2.3 0''')
d('Garage', 'Les mains dans le moteur.', "Répare, regonfle, range : l'atelier travaille avec tes véhicules.", 0x8C9194, 'smooth_stone', '''
etabli_garage 3 0 3 0
etabli_garage 2 0 3 0
panneau_outils 3 1.2 3 0
panneau_outils 2 1.2 3 0
neon 2.5 2.1 3 0
etagere_metal 0 0 3 0
servante 1 0 2.6 20
compresseur 4 0 2.4 60
pneus_mur 4 1.4 3 0
pneus 4 0 1.2 0
cric 2.2 0 1 30
bidon_huile 1.4 0 1.4 0
caisse_outils 3.1 0 1.4 -20
extincteur 1 1 3 0
cone 0.2 0 1 0
tabouret_atelier 3.1 0 2.1 0''')
d('Entrée', 'Bienvenue chez toi.', 'Un crochet pour le manteau, un banc pour les chaussures.', 0xA9B79A, 'dark_oak_planks', '''
vestiaire 3 0 3 0
vestiaire 2 0 3 0
console 0.8 0 3 0
miroir_rond 0.8 1.4 3 0
vide_poche 0.5 0.88 3.2 0
lampe_champignon 1.1 0.88 3.2 0
arbre_manteaux 4 0 3 0
porte_parapluies 4 0 2 0
meuble_chaussures 4 0 1 90
plante 0 0 3 0
paillasson 2 0 1.2 0
plafonnier 2 1.9 1.5 0''')
d('Jardin', 'Dehors, il fait encore jour.', "Coussins, guirlande et brasero : on reste jusqu'aux étoiles.", 0x9CC4DE, 'grass', '''
jardin_droite 1 0 3 0
jardin_milieu 2 0 3 0
jardin_gauche 3 0 3 0
jardin_fauteuil 4 0 1.6 80
jardin_table_basse 2 0 1.8 0
lanterne 2 0.44 1.8 0
brasero 0.4 0 1.4 0
guirlande 0 2 3.6 0
guirlande 1 2 3.6 0
guirlande 2 2 3.6 0
guirlande 3 2 3.6 0
guirlande 4 2 3.6 0
grand_pot 0 0 3 0
grand_pot 4.2 0 3 0
jardiniere 1 0 4 0
jardiniere 3 0 4 0
borne_jardin 4.2 0 0.4 0''', p=5, dehors=True)
d('Jardin', 'Le potager et la sieste.', 'Trois tomates, un hamac, et le barbecue qui chauffe.', 0xA9CFE2, 'grass', '''
hamac 3.4 0 2 90
bac_potager 1 0 3.4 0
bac_potager 0 0 3.4 0
arrosoir 1.2 0 2.2 30
barbecue 0 0 1.2 0
table_jardin 4 0 3.6 0
chaise_jardin 3 0 3.6 -90
parasol 4 0.9 3.6 0
coffre_jardin 2 0 4 0
boite_lettres 4.2 0 0.4 0
grand_pot 1.9 0 0.6 0''', p=5, dehors=True)
d('Enfants', "Ici, c'est chez les explorateurs.", 'Un tipi pour les secrets, un coffre pour tout ranger. Enfin, presque.', 0xF1D59B, 'birch_planks', '''
lit_enfant 4 0 3 0
tipi 2.4 0 3 0
bibli_enfant 1 0 3 0
coffre_jouets 0 0 3 0
ours 3 0 1.4 30
table_enfant 1 0 1.4 0
chaise_enfant 0.1 0 1.4 -90
chaise_enfant 1.1 0 2.3 0 E8857A
tapis_route 3 0 1.2 90
cubes_jeu 2.2 0 0.8 0
fusee 0.1 1 3.2 0
suspension_globe 2.2 1.9 1.6 0
cadre_soleil 1 1.6 3 0''')
d('Luminaires', 'La bonne lumière au bon moment.', "Tout s'allume d'un clic, et tout se branche sur ton réseau électrique.", 0x2F3A46, 'dark_oak_planks', '''
lampadaire_arc 0 0 3 0
lampadaire_papier 1 0 3 0
lampadaire_trepied 4 0 3 0
console 2 0 3 0
console 3 0 3 0
lampe_boule 1.8 0.88 3.1 0
lampe_champignon 2.5 0.88 3.1 0
lampe_table 3.2 0.88 3.1 0
suspension_osier 1 1.9 1.4 0
suspension_triple 2.4 1.9 1.6 0
lustre 3.8 1.9 1.4 0
applique 2.5 1.6 3 0
fauteuil_oreilles 3.8 0 1.2 40 B5653F''', mur2=0x36434F)
d('Décoration', 'Les petits riens qui changent tout.', 'Une plante, un cadre, une bougie : une pièce devient la tienne.', 0xD8B7A5, 'oak_planks', '''
cheminee 2 0 3 0
vase_pampa 1.7 0.99 3.1 0
bougies 2.4 0.99 3.1 0
horloge 2 1.8 3 0
etagere_echelle 0 0 3 0
vitrine 4 0 3 0
grande_plante 3 0 3 0
cactus 1.1 0 2.8 0
plante_suspendue 1 2 2.6 0
cadre_formes 1 1.5 3 0
cadre_soleil 3 1.7 3 0
tapis_rond 2 0 1 0 C06B4D
fauteuil_bascule 3.4 0 1 60
rideau 4 0 1.6 90 E9DDC8''')
d('Peinture', 'Change de murs sans déménager.', "Mélange ta couleur à l'établi, verse le pot dans le bac, trempe le rouleau, et vas-y.", 0x5E8C86, 'spruce_planks', '''
etabli_peinture 2 0 3 0
etabli_meubles 3 0 3 0
bac_peinture 1 0 1.4 20 C9704B
cone 4 0 2 0
table 0 0 3 0
plante 4 0 3 0
tabouret_atelier 1 0 2.6 0''', mur2=0xC9704B)
d('Multimédia', 'Tout est connecté.', 'La télé, le son, le Wi-Fi : on pose, on branche, on lance.', 0x2C3440, 'spruce_planks', '''
mur_tv 1 0 3 0
mur_tv 2 0 3 0
mur_tv 3 0 3 0
meuble_tv_long 2 0 3 0
multimedia:tv_large 2 0.62 3 0
multimedia:box_internet 0.6 0.62 3 0
multimedia:speaker 0 0 3 0
multimedia:speaker 4 0 3 0
pouf 0.9 0 0.9 0
tapis_rond 2.2 0 1.6 0
table_ronde_basse 2.2 0.05 1.6 0
multimedia:pc_laptop 2.2 0.47 1.6 20
lampadaire_arc 4.2 0 1.6 0''', mur2=0x343E4C)
d('Multimédia', 'Le bureau qui répond.', 'Un ordinateur, une imprimante, et un écran au mur.', 0xC7D3DA, 'birch_planks', '''
bureau 2 0 3 0
multimedia:pc_laptop 2 0.93 3 0
multimedia:imprimante 3.2 0.93 3 0
bureau 3 0 3 0
chaise_bureau 2.2 0 1.8 160
cadre_soleil 4 1.6 3 0
multimedia:tv_flat_wall 2 1.6 3 0
multimedia:box_internet 0 1 3 0
etagere_cubes 0 0 3 0
grande_plante 4 0 3 0
tapis_raye 2 0 1.4 0''', mur2=0xB9C7D0)
d('Bricolage', 'Le courant, sans court-circuit.', 'Un tableau, des câbles, une mallette : le reste suit.', 0xD9C08A, 'smooth_stone', '''
electricity:electric_panel 1 1.2 3 0
electricity:battery 0 0.6 3 0
electricity:switch_single 2 1.2 3 0
electricity:outlet 3 0.6 3 0
etabli_garage 2 0 3 0
electricity:tool_case 2 1 3 0
etagere_metal 4 0 3 0
servante 0.4 0 1.4 30
cone 1.6 0 1 0
neon 2 1.9 3 0
bidon_huile 1 0 2.6 0''', mur2=0xC9AF78)
d('Bricolage', "L'eau, du robinet au bassin.", 'Tu branches le tuyau sur la pompe, tu choisis la pression, et ça remplit.', 0xA9CFE2, 'grass', '''
flowcraft:pressure_pump 2 0 3 0
flowcraft:hose_reel 2.9 0 1.3 0
flowcraft:junction_box 1 0 3.2 0
flowcraft:water_recycler 0 0 3.2 0
bac_potager 1 0 1.8 0
arrosoir 4 0 1.5 30
pot_jardin 4 0 3 0
jardiniere 3.4 0 4 0
jardiniere 0.4 0 4.2 0''', p=5, dehors=True)
# hors du catalogue (la catégorie n'existe pas) : cinématique d'accueil
d('Atelier', "L'établi", '', 0xB9A88C, 'spruce_planks', '''
grand_etabli 1.4 0 3 0
etagere_metal 0 0 3 0
panneau_outils 1.6 1.45 3 0
panneau_outils 2.6 1.45 3 0
grande_plante 4 0 3 0''')
open('src/main/resources/mobilier/decors.json', 'w', encoding='utf8', newline='\n').write(json.dumps(D, ensure_ascii=False))
ids = {m['id'] for m in json.load(open('src/main/resources/mobilier/catalogue.json', encoding='utf8'))['meubles']} | {m['id'] for m in json.load(open('src/main/resources/mobilier/articles.json', encoding='utf8'))}
print(len(D), 'décors', {o['id'] for x in D for o in x['objets']} - ids)

> Module de **[La Papeterie - Quality of Life](../README.md)** depuis la 2.14.0. Installation, compilation et versions : voir le README principal. L'ancien dépôt `LaPapeterie-Electricity` ne sert plus.

# ⚡ La Papeterie — Electricity

Installation électrique réaliste en 230 V : production avec Create ou le soleil, câbles cachés dans les murs, tableau à disjoncteurs, interrupteurs, prises et éclairage connecté au téléphone.

## Monter une installation

1. **Produire.** Dynamo : 24 W par tour/minute, de 8 à 256 tr/min, pour 8 unités de contrainte par tour/minute. Panneau solaire : 220 W en plein soleil, moins le matin, le soir et sous la pluie.
2. **Stocker.** Batterie murale : 10 kWh, 5 kW. Batteries et panneaux solaires voisins se raccordent entre eux.
3. **Câbler.** Un clic avec un bloc plein cache le câble : il prend l'apparence du bloc. Les appareils muraux se raccordent par leur dos, les plafonniers par le dessus.
4. **Protéger.** Un tableau par logement : le réseau à gauche ou en haut, le logement à droite, au dos ou en bas. Il trouve seul ses appareils ; clique sur « » » puis sur un disjoncteur pour en changer un de circuit.
5. **Éclairer.** Visse une ampoule dans chaque luminaire, y compris ceux du module Mobilier. Avec la mallette, clique sur l'interrupteur puis sur ses lampes. Pour une lampe à poser, clique sur la prise puis sur la lampe (6 blocs au plus).

| Câble | Couleur | Courant admissible | Usage |
|---|---|---|---|
| 1,5 mm² | Jaune | 16 A | Éclairage |
| 2,5 mm² | Rouge | 24 A | Prises |
| 6 mm² | Marron | 40 A | Four |
| 25 mm² | Torsade des trois | 100 A | Arrivée, entre les sources et le tableau |

## Une ville : usine, poste, TGBT, compteur

1. **Poste électrique** : reçoit la ligne aérienne, porte un nom et alimente un quartier. Il peut desservir des maisons directement.
2. **Tableau général (TGBT)** : entre le poste et les compteurs d'un immeuble.
3. **Compteur** : le tableau du logement. Il ne compte que ce qui est branché après lui. Un appareil branché avant n'est pas alimenté.

- Vu de face, l'**entrée** est à gauche et en haut, la **sortie** à droite, au dos et en bas. C'est écrit sur l'appareil : 48 kV ou 400 V à l'entrée, 230 V à la sortie. Le courant ne passe que dans ce sens.
- **Réglages du compteur** (clic sur l'afficheur) : puissance souscrite de 3 à 36 kVA, prix du kWh, limite de consommation qui coupe le logement, relevé. Dans un logement habité de l'appli Immobilier, la consommation est facturée à l'occupant à ce prix ; il la paie à la banque, **rien n'est débité tout seul**. Impayée, le compteur est coupé (voir Banque, module Multimédia).
- Couper un poste ou un TGBT coupe tout ce qui suit.
- **Le câble d'arrivée et ceux du logement ne doivent pas se toucher** : deux câbles voisins se rejoignent toujours.
- **Puissance** : avant un poste, la ligne est en haute tension (48 kV) et suffit à tout un quartier. Après lui, un câble de 25 mm² porte 100 A, soit 23 kW : un par immeuble, trois départs par poste. Trop chargé, le poste ou le TGBT disjoncte avant que ses câbles fondent.
- **Tableaux posés avant cette version** : ils marchent comme avant, sans séparation. Le bouton « Séparer entrée et sortie » de leur écran les convertit.
- **Réseau électrique**, application de l'ordinateur (Store, Espaces Professionnels) : carte, schéma et compteurs en direct, incidents avec leur cause (circuit, appareils, puissance), réarmement, coupures et réglages à distance, dans le monde où l'on se trouve. Réservée aux administrateurs et aux entreprises de type « Électricité ».

## Comportement

- **Tension** : elle baisse avec la longueur des câbles, et quand la demande dépasse la production. Sous 160 V, les appareils s'arrêtent.
- **Disjoncteurs** : 10, 16, 20 ou 32 A. Un circuit qui dépasse son calibre saute tout de suite, seul. Le général du compteur saute si le reste dépasse encore la puissance souscrite : elle n'est jamais franchie. Un poste ou un TGBT supporte un léger dépassement quelques secondes.
- **Câbles** : ils chauffent si le disjoncteur est trop gros pour leur section. Ils fument à 95 °C et fondent à 160 °C ; le mur qui les cachait reste en place.
- **Outils** : multimètre et mallette montrent le réseau à travers les murs, coloré par circuit, avec le sens du courant.
- **Câble dans un bloc déjà posé** : multimètre en main gauche, câble en main droite, clic sur le bloc. Le câble prend l'apparence de n'importe quel bloc (dalle, barrière, vitre, bloc d'un mod), ou devient invisible dans l'air (accroupi). Le multimètre le montre ; casser le bloc avec le multimètre en main retire le câble et rend le bloc. Exclus : portes, lits, coffres, machines, blocs lumineux.
- **Temps** : l'énergie suit l'heure du monde (un tick = 3,6 s).
- Le réseau est sauvegardé à part : le courant traverse les chunks déchargés. Une dynamo déchargée garde sa dernière puissance.

## Ampoules

| Ampoule | Puissance | Réglages |
|---|---|---|
| LED connectée | 9 W | Couleur, blanc de 2 000 à 6 500 K, intensité, durée d'allumage et d'extinction (0 à 20 s) |
| Halogène blanc chaud | 42 W | 2 800 K |
| Halogène blanc froid | 42 W | 4 300 K |

Corniche LED et bande LED de marche ont leurs LED intégrées (5 W par bloc). Une ligne de blocs qui se touchent s'alimente par un seul câble et se règle comme une seule lampe.

La couleur teinte vraiment les murs, sans les traverser. Elle est calculée sur l'image, donc sans dépendre d'un pack de shaders.

## Appli « Maison connectée » (ancienne « Ambiance »)

À télécharger dans le Store du téléphone, connecté au Wi-Fi d'une box. « Ajouter » trouve les appareils connectés, sous tension, à moins de 40 blocs de la box : ampoules LED, prises connectées, boutons de volet connectés. Chaque appareil appartient à une seule box : les voisins ne le voient pas.

- **Groupes** : le joueur les crée (salon, chambre…) et y range ses appareils. Un groupe s'allume, s'éteint ou se ferme d'un geste.
- **Horaires** : à une heure, au lever ou au coucher du soleil ; tous les jours ou une fois ; un groupe ou toute la maison. L'appareil doit être chargé à ce moment-là.
- Intensité, couleurs, blancs, fondus et douze scènes. Près de son cinéma ou de sa boîte de nuit, le gérant a aussi l'onglet « Salles ».
- **Lumi** : « allume la lumière du salon », « mets la chambre en bleu », « ferme les volets à moitié », « coupe la prise de la cuisine », « ferme les volets tous les soirs à 22 heures ». Sans pièce précisée, elle agit là où l'on se trouve.
- L'identifiant de l'appli reste `ambiance` (enregistré dans les téléphones). Groupes et horaires : `electricity_maison`, par dimension.

## Compteurs d'eau (avec Liquids+)

- **Compteur d'eau** (`water_meter`) : à poser sur le tuyau d'arrivée de chaque logement, avant le premier robinet. Il s'aligne sur le tuyau et trouve seul le sens de l'eau. Un clic à main vide ouvre ou ferme sa vanne.
- Il compte tout ce qui coule derrière lui : robinets, douches, éviers, baignoires, appareils du mobilier. Un compteur placé devant d'autres devient un compteur général.
- Un robinet débite 12 L/min. Comme l'électricité, le volume suit l'heure du monde : une seconde de jeu compte pour 72.
- **Logiciel « Réseau d'eau »** (Store de l'ordinateur, Espaces Professionnels) : carte, liste et historique ; couper ou remettre l'eau à distance, même loin du logement ; relevé, prix du m³, limite, alerte de fuite. Réservé aux administrateurs et aux entreprises MineBusiness de type « Eau ». L'eau d'un logement habité est facturée à l'occupant, comme l'électricité ; rien n'est débité automatiquement.
- Limites : l'eau tirée au tuyau d'arrosage n'est comptée que comme un robinet ouvert. Sur un serveur dédié, une arrivée faite seulement d'eau simulée ne se voit pas : le compteur la croit présente.
- Données dans `electricity_eau`, par dimension. Rien n'est changé dans Liquids+ : fermé, le compteur se détache de ses tuyaux (`com.electricity.eau`).

## Volets et prises

- **Volet roulant** : à poser dehors, contre le haut de la fenêtre ou sur le linteau. Il descend jusqu'au rebord (8 blocs au plus). Des volets côte à côte de même hauteur n'en font qu'un. Il lui faut un câble ; sans courant, un clic à main vide actionne la manivelle.
- Chaque case entièrement couverte arrête toute la lumière, celle du ciel comprise. Toute ouverture de 0 à 100 % est possible.
- **Bouton de volet** : haut, bas, un appui pendant la course arrête. À relier avec la mallette (bouton, puis volet), sur la même installation. **Bouton connecté** : même usage, par radio jusqu'à 40 blocs, et visible dans l'appli.
- **Prise connectée** : se coupe à la main, dans l'appli ou par Lumi, avec tout ce qui y est branché. La prise simple ne change pas.
## Cinéma et boîte de nuit (Quality of Life)

- Nos luminaires suivent la régie : fondu au noir au début du film, pause, générique. Ils restent alimentés par le réseau et gardent leur couleur.
- Une lampe posée dans une salle, devant l'écran, la rejoint toute seule. Pour celles déjà posées : bouton « Relier toutes les lampes de la salle » du logiciel de gestion, ou mallette : Maj + clic sur l'ordinateur, puis sur les lampes.
- Les quatre lampes de cinéma de Quality of Life restent disponibles, sans câble. Un clic de mallette les remplace par les nôtres, avec leur salle, leur groupe et leur couleur. Il reste à les câbler.
- Lasers, lyres, projecteurs, boules à facettes, stroboscopes, néons et dalles colorent les surfaces qu'ils touchent, en rythme. Tout se fait ici par mixins (`compat/mixin`), sans toucher à Quality of Life.
- Les blocs lumineux des autres mods de la suite ont une couleur fixe : `client/FixedLights`. Immersive Vehicles a son propre éclairage, laissé tel quel.

## Télés et appareils

- Les télés et l'électroménager des autres modules (`qualityoflife/courant/Appareil`) se branchent avec la mallette : un clic sur la prise, un sur l'appareil (6 blocs au plus). Un câble qui touche l'appareil l'alimente aussi.
- Les écrans de cinéma et de DJ n'ont pas besoin de courant. Les meubles de MrCrayfish ne sont plus alimentés par notre réseau.

## Lignes aériennes

- Cinq supports (grand pylône à six fils, treillis, tubulaire, béton, bois) et une ferrure murale. Bobine en main : un clic sur un support, un clic sur le suivant. Les mêmes clics retirent la ligne. 96 blocs au plus, une bobine tous les 16 blocs, 8 lignes par support.
- Le courant y passe comme dans un câble ; un câble ordinaire se raccorde au pied. Les lignes sont enregistrées dans le réseau (`Node.lines`), le bloc n'en garde qu'une copie pour l'affichage.
- Le support est dans le maillage des chunks, une tranche par bloc du mât (`PylonModel`) ; seuls les fils sont dessinés à chaque image.

## Bateaux

Demande Valkyrien Skies pour naviguer. Marche sur tout vaisseau, qu'il soit assemblé par notre console, par Eureka ou par Clockwork.

1. **Établi à moteurs** : choisir la sorte (hors-bord ou à arbre), les chevaux (5 à 400) et la vitesse maximale (10 à 120 km/h, ou 16 à 256 tr/min). Le moteur se monte sur l'établi, un clic le prend. Reposé dessus, il se règle de nouveau : seule la différence de matériaux est demandée.
2. **Hors-bord** : à accrocher derrière la coque, l'hélice un bloc plus bas, dans l'eau. **Moteur à arbre** : à l'intérieur, il entraîne Create, donc aussi les hélices et les paliers de Clockwork (1 SU = 3 W).
3. **Batterie marine** : 20 kWh et 100 kW chacune. Toutes celles du bateau s'additionnent, en autonomie et en puissance. La charge reste dans l'objet cassé.
4. **Commandes**, chacune à poser où l'on veut : volant, manette des gaz, écran (radar, carte, moteurs, flottaison), console, pupitre avec rangement, feux de navigation. Rien à relier : tout ce qui est sur le même bateau va ensemble. À terre, les éléments à moins de 6 blocs aussi.
5. **Mettre à l'eau** : bouton « À l'eau » de la console. Il prend tous les blocs qui se touchent, sauf le terrain (étiquette `electricity:not_a_hull`). Le même bouton remet à sec (demande Eureka).
6. **Piloter** : clic sur le volant. La caméra se place, la main gauche prend le volant et la droite la manette ; avancer et reculer règlent les gaz, gauche et droite le volant, « s'accroupir » lâche la barre. Une manette posée à gauche du volant va dans la main gauche. Sans prendre la barre, on peut maintenir le clic sur le volant ou la manette et les bouger du regard. Un siège de Valkyrien Skies, la barre d'Eureka et le siège de commande de Clockwork pilotent aussi nos moteurs.
7. **Recharger** : borne de quai, câblée comme une prise ; un clic branche le bateau (12 blocs au plus), Maj + clic passe de 3,2 à 7 kW. À terre, une batterie marine se recharge aussi au solaire ou à la dynamo par un câble.
8. **Flotter** : la coque porte seule tout l'air qu'elle contient sous son bord, cale ouverte comprise. Un trou dans la coque fait perdre l'air qui est au-dessus de lui ; portes, vitres, tuyaux, câbles et arbres de Create ne la percent pas. Si le poids dépasse ce que la coque peut porter, le bateau coule. Le poids compte les blocs et le contenu des coffres (0,1 t par pile complète).
9. **Flotteur réglable** : un seul suffit, n'importe où à bord. Il porte juste ce qui manque pour tenir le milieu des deux seuils, sans dépasser sa force (0 à 50 000 t, au plus au départ). On peut aussi lui donner une force constante, limitée à une fois et demie le poids du bateau. Les flotteurs d'Eureka comptent aussi, sans barre d'Eureka.
10. **Ballast** : la **pompe de ballast** verse de l'eau de mer dans un compartiment à l'abri de l'eau, pour alourdir un bateau vide, et la rejette quand il est chargé. Avec les tuyaux de cuivre ou PER de Flowcraft : un bout ouvert dans la mer (ou contre la coque), un autre dans le compartiment. Sans tuyau, elle prend la mer à travers la coque (deux blocs au plus) et remplit le compartiment où elle est posée. Elle marche sur les batteries du bateau. En **Auto**, elle garde le bateau entre les seuils.
11. **Seuils** : page Flottaison de l'écran, ou un clic sur le flotteur ou la pompe. Au départ, 35 % et 75 % de la hauteur de la coque, sans compter les cabines.

- La consommation suit le cube des gaz : à mi-régime, huit fois moins. Les moteurs se vident en temps réel, la recharge suit l'heure du monde.
- Manette et volant donnent un signal de comparateur (0 à 15 ; volant au centre : 8).

## Développer

- Ne jamais changer : l'espace de noms `electricity`, le nom de sauvegarde `electricity_grid`, et les classes de blocs `lampe` du module Mobilier (`compat/MeubleLampe`).
- Bateaux : paquet `bord/`. `NavireVs` est la seule classe qui touche à Valkyrien Skies ; le calcul physique tourne sur un autre fil et ne lit que `Navire.Pousse`. `Releve` lit les blocs par lots, `Coque` calcule l'air (sans Minecraft, testé), `Flottaison` règle seuils, flotteurs et ballast. La portance passe par le `buoyantFactor` du navire. Les pivots de `tools/blender/bord.py`, d'`Element` et des classes de `client/bord` doivent rester égaux.
- `grid/` : `Solver`, `Net`, `Node`, `Panel` n'utilisent aucune classe de Minecraft et sont testés par `./gradlew test`.
- Depuis `electricity/`. Supports de ligne : `python tools/pylones.py`. Autres modèles : `python tools/blender/etiquettes.py`, `bash tools/blender/go.sh [--vite] [noms]`, puis `python tools/gen_assets.py` (étiquettes des bateaux : `python tools/blender/etiquettes_bord.py`). Modifier les scripts, pas les fichiers produits. `python tools/planche.py sortie.png` pour tout voir d'un coup.

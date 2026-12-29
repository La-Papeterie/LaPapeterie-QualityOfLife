> Module de **[La Papeterie - Quality of Life](../README.md)**. Installation, touches, compilation et versions : voir le README principal.

<div align="center">

# 🚗 La Papeterie - Véhicules

**Addon pour [Immersive Vehicles](https://www.curseforge.com/minecraft/mc-mods/minecraft-transport-simulator) : radars automatiques, cartes grises et vraies stations-service payantes en euros.**

![Minecraft](https://img.shields.io/badge/Minecraft-1.20.1-62B47A)
![Fabric](https://img.shields.io/badge/Loader-Fabric-DBD0B4)
![Langue](https://img.shields.io/badge/langue-fran%C3%A7ais-1F3E8C)

</div>

---

## Sommaire

- [Fonctionnalités](#-fonctionnalités)
- [Prise en main](#-prise-en-main)
- [Commandes et configuration](#-commandes-et-configuration)
- [Fonctionnement technique](#-fonctionnement-technique)
- [Crédits et licence](#-crédits-et-licence)

## ✨ Fonctionnalités

### ⛽ Station-service
- **Pompe à essence** de 2 blocs de haut, avec un **écran animé** : prix au litre, **montant et litres qui défilent pendant le plein**, et le tableau des prix de la station. Au repos, l'écran fait défiler les carburants.
- **Pistolet animé** : après le choix du carburant, l'écran se ferme et le pistolet passe dans la main, relié à la pompe par son tuyau. Approchez de l'**arrière du véhicule** : il se branche et le carburant coule. Rapportez-le ensuite à la pompe ; il revient seul au bout de 8 secondes. Pour les électriques, c'est une **prise de recharge**. Sans branchement en 60 secondes, il est reposé et l'argent rendu.
- **Totem de prix** plein et **personnalisable** : 2 × 5 blocs à la pose, de **1 à 4 blocs de large** et **2 à 12 de haut** (par exemple 2 × 8), enseigne au nom de la station, une ligne lumineuse par carburant façon « 1.820 », **prix sur une face ou sur les deux** et couleur d'accent au choix (orange, bleu, rouge, vert, jaune, violet, gris).
- **Totem et pompe détaillés** (dessinés par le mod) : socle en pierre, montants en aluminium boulonnés, chapeau de couleur, logo goutte et afficheurs encadrés ; sur la pompe, écran à visière, clavier, lecteur de carte et pistolets avec flexibles.
- **Pompe à la couleur de la station** (celle choisie au totem) : cinq pistolets étiquetés **B7, E10, E5 (SP98), E85** et prise **électrique**, emplacement pour la **carte bancaire** à droite du prix.
- Les radars se posent **tournés vers vous au pas de 22,5°** (16 directions).
- **Trois autres radars** : **tourelle** et **double caisson** (2 blocs de haut, ils verbalisent comme le radar fixe) et **radar pédagogique** « Vous roulez à » (vitesse en vert, en rouge au-dessus de la limite ; clic droit du propriétaire pour changer la limite, sans amende).
- **Radar fixe** en cabine grise à cadre hachuré sur pied, avec vitres de mesure et de flash.
- Le **radar fixe** et la **borne de la préfecture** acceptent des modèles 3D de pack de ressources (blocs non occultants, même zone de collision).
- **Clé d'Immersive Vehicles** (`mts:mts.wrench`) : clic droit sur le totem (gérant ou admin) pour changer sa taille, le passer en double face et choisir sa couleur, avec un aperçu. Le totem s'agrandit vers la droite et vers le haut ; s'il n'y a pas la place, la taille ne change pas.
- **Prix par station avec l'outil de liaison** : chaque totem forme une station avec ses propres prix. Avec l'**outil de liaison**, clic droit sur un totem pour le sélectionner, puis clic droit sur les pompes à relier (accroupi + clic droit sur une pompe pour la délier). Changer un prix au totem, ou depuis une pompe reliée, met à jour **le totem et toutes les pompes de cette station**, et uniquement elles. Une pompe non reliée garde ses propres prix.
- **Totems reliés entre eux, sans limite de distance** : totem sélectionné avec l'outil de liaison, clic droit sur un autre totem (même à 1000 blocs ou plus) pour l'ajouter au réseau. Tous les totems du réseau, et leurs pompes, partagent **les mêmes prix et le même nom de station** ; la taille et la couleur restent propres à chaque totem. Un totem non chargé au moment d'un changement se met à jour au chargement de son chunk. Accroupi + clic droit sur un totem pour le retirer du réseau.
- La pompe détecte le véhicule Immersive Vehicles le plus proche (8 blocs par défaut) et affiche son **modèle**, sa **plaque** et sa **jauge**, avec le nom du carburant contenu (SP95, Gazole... ou « Lave » pour le carburant de base d'Immersive Vehicles).
- Carburants **Gazole, SP95-E10, SP98, E85, recharge électrique** (configurables). Les carburants que le véhicule n'accepte pas sont grisés.
- **Chaque véhicule n'accepte que son carburant** : gazole (ou biodiesel), SP95-E10 et SP98, SP98 seul pour les sportives, ou électricité. Le moteur monté décide ; lave et huile sont refusées. Vaut aussi pour les pompes et chargeurs d'Immersive Vehicles, les jerricans et les citernes embarquées. Liste : [CARBURANTS.md](CARBURANTS.md). L'essence d'un jerrican n'a pas d'indice : les sportives la prennent.
- **Conversion à l'E85** à la pompe, pour un moteur essence : 800 €, retour à l'essence 300 € (`prixConversionE85` et `prixRetourEssence`), par carte. Le réservoir est vidé, et le véhicule n'accepte plus que l'E85. Réservé au titulaire de la carte grise.
- **Plein progressif** (1,5 L/s par défaut), arrêtable à tout moment ; on paie **uniquement ce qui a été servi** :
  - **par carte** : carte et code vérifiés avant de servir, montant réel débité à la fin ;
  - **en espèces** : l'estimation est réglée d'avance et la monnaie est rendue à la fin.
- **Vidange** du réservoir quand il contient un autre carburant (par exemple de la lave). Un véhicule immatriculé ne peut être vidangé que par son titulaire.
- **Entreprise MineBusiness** : dans les réglages du totem, choisissez une de vos entreprises (appli MineBusiness de Multimédia and More) ; les ventes de la station vont sur le compte de l'entreprise et apparaissent dans son onglet « Ventes ». Seul le gérant qui a relié la station (ou un admin) peut changer ses prix.
- **Écran de paiement à bulles** : une bulle par carburant de la station ; en bas de la pompe, un pistolet de couleur par carburant (E85, E10, 98, B7, électrique).
- **Espace gérant** (accroupi + clic droit sur une pompe, ou clic droit sur son totem) : prix de la station, **nom de la station** (totem) et **chiffre d'affaires**. Chaque vente est **créditée sur le compte du gérant**.

### 👁️ Aide à la visée
- Sur **tous les véhicules** des packs : un **cadre doré** autour de la poignée, du coffre, du capot, du siège ou du bouton visé, et sous le viseur ce que fera le clic (« Ouvrir la porte », « Fermer le coffre », « Prendre le volant », « Demander l'arrêt »...). Rien ne s'affiche sur ce qu'on ne vise pas.
- Le texte suit l'état (ouvert ou fermé, place occupée, véhicule verrouillé) et l'objet tenu (clé, seau, pièce à monter, outil).

### 📱 CarPlay
- L'écran central de **256 véhicules** des packs devient un vrai CarPlay ; ceux qui n'en avaient pas ont une tablette au milieu du tableau de bord. Il n'y en a pas sur les deux-roues, le jet-ski, le quad et l'aéroglisseur.
- **Visez l'écran et cliquez** : le téléphone se relie en Bluetooth, puis se reconnecte seul à cette voiture. Un second clic ouvre CarPlay en grand sur le côté, avec la souris ; on continue de conduire au clavier. **Échap** revient à la route.
- Tableau de bord, Plans avec guidage, Téléphone, Messages, YouTube Music, **Radio** (41 stations en direct), Météo et réglages de la voiture. Le **volume** se règle à la molette ou sur l'écran.
- Les passagers voient l'écran et entendent la musique.

- **Mercedes Classe V** : le grand écran des places arrière montre aussi CarPlay, et on peut l'utiliser depuis ces places. Quand un morceau joue, il passe à son **clip YouTube** ; à la radio ou en pause, CarPlay revient.
- La musique suit la voiture à toutes les vitesses, pour ceux qui sont à bord comme pour ceux qui la regardent passer.

### 🗂️ Inventaire créatif
- Tous les véhicules des packs sont dans l'onglet « Quality of Life », catégorie **Véhicules** : les voitures **par marque**, puis motos, vélos, bus, camions, engins et remorques, puis les pièces, l'atelier et la route. La molette fait défiler la liste.

### 🪞 Rétroviseurs
- Les glaces montrent la route, les véhicules, les joueurs et les animaux derrière vous, jusqu'à 64 blocs. Un rétroviseur intérieur est ajouté aux voitures qui n'en ont pas.
- L'image ne se calcule que pour votre véhicule, à la première personne : les autres ne coûtent rien.

### 🚗 Voitures, motos et vélos
- **Renault Clio 2, 3, 4 et 5**, en cinq couleurs : portes, capot et coffre qui s'ouvrent, compteurs qui bougent, feux, clignotants, plaques, quatre places, CarPlay et trois rétroviseurs.
- **Moto roadster**, **moto sportive** et **scooter 125**, deux places, qui penchent en virage.
- **Vélo de ville** (avec une place sur le porte-bagages), **VTT** et **vélo de course** : avancer fait pédaler, sans carburant ni permis, de 23 à 28 km/h. Les pieds suivent les pédales et les mains le guidon.
- Ils se fabriquent à l'établi à véhicules d'Immersive Vehicles, ou se prennent en créatif, dans l'onglet « Quality of Life », catégorie **Véhicules**.

### 🚜 Engins de chantier
- **Pelleteuse** à chenilles, conduite comme une voiture d'Immersive Vehicles. Le bras se commande au **pavé numérique** : 4 / 6 tourner, 8 / 2 lever et baisser la flèche, 9 / 3 tendre et ramener le bras, 1 creuser (fermer le godet), 7 vider. Tout se change dans les commandes, l'aide est à l'écran.
- Le godet **creuse de vrais blocs** (terre, sable, gravier, argile, boue) : 8 blocs au plus. La roche l'arrête. Les zones protégées (WorldGuard) sont respectées, comme pour un bloc cassé à la main.
- **Semi-remorque benne** de 256 blocs, qui s'attelle aux tracteurs à sellette. On la charge en vidant le godet au-dessus. Depuis le camion, 8 lève la benne et 2 la baisse ; elle se vide par l'arrière.
- Vidé au sol, le chargement forme un **tas** qui contient le nombre exact de blocs. Un **clic droit** en rend un ; le tas baisse jusqu'à disparaître. Le casser fait tomber tout ce qu'il contient, et la pelleteuse peut le reprendre.

### 🚒 Pompiers
- **Citerne** : 32 seaux dans le camion de pompiers Hyundai Megatruck, 64 dans la **semi-remorque citerne**. Elle se remplit au **seau** (clic droit sur le camion) ou au **tuyau de remplissage** : clic sur une borne, une cuve (Create, boîte de jonction...) ou de l'eau, puis clic sur le camion. Recliquer arrête le remplissage.
- **Borne d'incendie** : elle ne donne de l'eau que reliée à un réseau de tuyaux **Flowcraft** alimenté.
- **Lance à incendie** : clic sur une borne ou un camion pour la brancher, clic maintenu pour arroser, 32 blocs de tuyau. L'eau est celle de Flowcraft ; elle éteint le feu, les feux de camp et les joueurs en flammes.
- **Canon** du Megatruck : même eau, prise dans la citerne. À vide, il ne tire plus.

### 📸 Radars automatiques
- **Radar fixe** à poser au bord de la route, réglable par son propriétaire ou un admin : **limitation** (30 à 130 km/h, ou au pas de 5) et **portée** de détection.
- Ne flashe que les véhicules **devant sa face avant** (faisceau de 60° de part et d'autre de son axe), jamais ceux qui sont derrière ou sur le côté.
- Mesure la vitesse des véhicules Immersive Vehicles qui passent, avec la **marge technique française** (5 km/h jusqu'à 100 km/h, 5 % au-delà).
- **Barème inspiré du barème français** (configurable) :

  | Excès retenu | Amende | Majorée |
  |---|---|---|
  | < 20 km/h, limite ≤ 50 km/h | 135 € | 375 € |
  | < 20 km/h, limite > 50 km/h | 68 € | 180 € |
  | 20 à 49 km/h | 135 € | 375 € |
  | ≥ 50 km/h | 1 500 € | × 2,5 |
  | Véhicule sans carte grise | +135 € | +375 € |

- **Rien n'est prélevé directement** : chaque flash crée un **avis de contravention** (voir ci-dessous).
- **📷 Photo d'infraction** prise **depuis le radar**, tournée vers le véhicule, avec un bandeau date / vitesse / plaque. Elle est calculée sur le PC du conducteur flashé (ou du joueur le plus proche) puis stockée sur le serveur. **Haute qualité** : 1280 × 720, téléobjectif serré sur le véhicule, réduction lissée et JPEG 92 % pour reconnaître le conducteur.
- **Flash blanc à l'écran** du conducteur, particule de flash et déclic au niveau du radar.
- Un même radar ne flashe pas deux fois le même véhicule pendant 10 s (configurable).
- **Radar mobile** (jumelles laser) pour la police : visez un véhicule et clic droit pour lire sa **vitesse**, sa **distance** et sa **plaque**.

### ✉️ Avis de contravention et appli « Amendes »
- L'avis est adressé au **titulaire de la carte grise**, avec une notification.
- **Véhicule sans carte grise** : l'avis est **« à identifier »**. La police regarde la **photo** pour identifier le conducteur, puis lui **attribue** l'avis.
- Depuis l'appli, le destinataire peut :
  - voir la **photo du radar** et le détail (lieu, date, vitesse mesurée et retenue, montant, échéance) ;
  - **payer par carte bancaire** (avec son code) ;
  - **désigner le conducteur** : la désignation est **vérifiée**, elle n'est acceptée que si le joueur désigné était vraiment au volant. L'avis lui est alors transmis.
- **Délais** (configurables, en heures réelles) : 7 jours pour payer ou désigner, puis l'amende est **majorée**, puis **prélevée automatiquement** 7 jours plus tard (le compte peut devenir négatif).
- **Police et admins** : liste des impayés avec leur ancienneté et leur échéance, détail avec le conducteur réel, attribution des avis « à identifier ». Les admins peuvent **ajouter du délai** ou **annuler** un avis.
- **Avec Multimédia and More** : l'appli **« Amendes »** est fournie par Multimédia and More lui-même, qui s'appuie sur l'API [`AmendesClientApi`](src/main/java/fr/lapapeterie/vehicules/api/AmendesClientApi.java) de cet addon (notifications à chaque nouvel avis).

### 🪪 Carte grise (certificat d'immatriculation)
- **Borne de la préfecture** : elle liste les véhicules garés à proximité.
- **Immatriculation** au format **SIV** (`AB-123-CD`, sans I, O ni U), unique sur le serveur.
- Les **plaques européennes** (`gvp.eu_plate`, réglable) sont **posées automatiquement à l'avant et à l'arrière** à l'immatriculation, avec le numéro et le code pays « F » ; le réservoir est vidangé à cette occasion.
- Les noms affichés (titulaire, gérant, acheteur…) sont les **noms RP de PersoManager** ; la borne liste les joueurs à proximité pour choisir l'acheteur, ou on tape son nom RP.
- La plaque est **écrite automatiquement sur le véhicule** quand son modèle possède un champ texte de plaque (`plate`, `license`, `plaque`, `immat`...).
- L'objet **Carte grise** reprend les rubriques du vrai document : A. Immatriculation, B. Date, C.1 Titulaire, D.3 Modèle, numéro de formule.
- **Duplicata** en cas de perte, **cession** du véhicule à un autre joueur (nouvelle carte grise remise à l'acheteur).
- Anti-vol : pour immatriculer un véhicule, il faut **l'avoir conduit** (ou être admin).
- Paiement par **carte bancaire avec code** des frais (immatriculation, duplicata, cession).
- **Date commune** : amendes, carte grise et fichier des immatriculations affichent la date du calendrier du monde de Multimédia and More (jour/mois/année du monde, heure du jeu).
- La **position** de chaque véhicule immatriculé est retenue par le serveur, même après un redémarrage, et montrée à son seul titulaire sur les cartes du téléphone et de CarPlay.
- `/immat <plaque>` permet aux forces de l'ordre (admins) de consulter le **fichier des immatriculations**.

### 🔑 Clés de voiture
- Page **Mes clés** de la borne de la préfecture, réservée au titulaire de la carte grise : la première clé est gratuite, un **double** coûte 80 € (3 au plus). Un véhicule immatriculé avant les clés a droit à la sienne.
- **Clé perdue** : 120 €, une clé neuve, et **toutes les anciennes sont annulées**. Une cession les annule aussi.
- Clic droit, clé en main : **verrouille ou déverrouille** à 30 blocs, avec bip et clignotants. C'est le verrou d'Immersive Vehicles : portes, coffre et places.
- Clés en 3D avec l'emblème de la marque : Audi, BMW, Mercedes, Porsche, Tesla (une carte), Renault, Ferrari, Lamborghini, Maserati, McLaren ; un modèle pour les motos et un pour les autres.
- Prix, portée et nombre de doubles : `prixDoubleCle`, `prixClePerdue`, `porteeCle` et `doublesClesMax`.

### 🚚 Se faire livrer son véhicule
- Appli **Voiture** du téléphone, bouton **Faire livrer** : le véhicule arrive en 60 secondes au bord de la rue du GPS la plus proche ; sans rue enregistrée, sur la route FlenixRoads ou le chemin de terre le plus proche.
- **150 €**, débités seulement à l'arrivée. Carburant, dégâts, pièces, coffre et verrou sont conservés ; il arrive frein à main serré.
- Refusé s'il est occupé, attelé ou en train de rouler, si quelqu'un fouille son coffre, s'il est dans un autre monde, sans place libre, ou si c'est un aéronef. Une livraison à la fois.
- Réglages : `livraison.prix`, `livraison.delaiSecondes` et `livraison.distanceRoute` (rayon de recherche, 64 blocs).

### 🏁 Compteur des voitures
- Au volant d'une **voiture**, un compteur remplace l'affichage d'Immersive Vehicles : **compte-tours** et **vitesse** à aiguille, et au milieu la vitesse en chiffres, le rapport, le carburant ou la batterie, la température, les clignotants, les phares et le frein à main.
- **Alertes** avec un son : réserve sous 15 %, surchauffe au-dessus de 115 °C.
- Le cadran passe de 240 à 400 km/h quand la voiture dépasse 240.
- **Compteurs numériques par marque**, inspirés des vrais, avec l'emblème de la marque et les mêmes informations. Les autres voitures gardent le compteur par défaut :

  | Compteur | Véhicules |
  |---|---|
  | Audi | A6, Quattro, R8 (2), e-tron GT, Q8, RS3 |
  | BMW | E36, E46 M3 et M3 GTR, Série 3, M4, X6 M, Z4 |
  | Mercedes | 300 SL, GLC (2), Classe S, Sprinter, AMG GT, C63, G63, Classe V |
  | Porsche | 911 E, 911 Turbo S, Cayenne, Panamera, Taycan (2) |
  | Tesla | Model 3, Model S, Model X |
  | Ferrari, Lamborghini, Maserati, McLaren | Ferrari (4), Lamborghini (4), Maserati MC20, McLaren (2) : même disposition, chacune son emblème |

  Liste exacte, à modifier pour en changer : `assets/lapapeterie_vehicules/compteurs.json`.
- **Ordinateur de bord**, au-dessus du compteur et dans la page « Voiture » de CarPlay : consommation instantanée et moyenne, autonomie, distance et durée du trajet. En kWh pour les électriques ; à l'arrêt, la consommation instantanée passe en L/h (ou kW).
  - Touche **I** : appui court pour le montrer ou le cacher, appui long pour remettre le trajet à zéro. CarPlay a aussi un bouton. Seul le conducteur peut remettre à zéro.
  - Le trajet est gardé avec chaque véhicule. L'autonomie suit la consommation des deux derniers kilomètres environ ; elle s'affiche après 100 m.
  - Calculé par le serveur, d'après ce que le moteur prend vraiment dans le réservoir. Les moteurs des packs consomment bien plus que les vrais : `fuelUsageFactor`, dans `config/mtsconfig.json`, règle la consommation de tous les véhicules.
- Les options d'affichage d'Immersive Vehicles (vue intérieure, vue extérieure) valent aussi pour lui. Les motos, bus, camions et engins gardent l'affichage d'origine.

### 🚦 Régulateur et limiteur de vitesse
- **Régulateur** (touche `Fin`) : maintient la vitesse choisie ; il se coupe au freinage, au frein à main ou quand le conducteur descend.
- **Limiteur** (touche `Début`) : l'accélérateur est bridé au-dessus de la vitesse choisie.
- Consigne réglable par pas de **5 km/h** (`Inser` / `Suppr`), de 10 à 250 km/h.
- En voiture, le mode et la consigne sont dans le compteur. Sur les autres véhicules, un **compteur supplémentaire** s'affiche en bas à droite.

### 📻 Autoradio Bluetooth (Multimédia and More)
- Avec Multimédia and More, chaque véhicule doté d'une radio apparaît dans *Réglages → Bluetooth* sous le nom « Autoradio · <modèle> » (à 10 blocs).
- La musique du téléphone sort de l'autoradio et suit le véhicule ; le volume est celui de la radio MTS. Rallumer la radio MTS coupe la connexion.

## 🎮 Prise en main

**Faire le plein**
1. Garez-vous à côté d'une pompe et faites clic droit dessus.
2. Choisissez votre carburant, la quantité (ou laissez vide pour le plein).
3. Payez par carte (gardez-la dans l'inventaire) ou en espèces.
4. Le pistolet en main, allez à l'arrière du véhicule, puis rapportez-le à la pompe. Un clic droit sur la pompe pendant le plein permet de l'arrêter.

**Ouvrir sa station-service**
1. Posez des pompes : vous en êtes le gérant.
2. Accroupi + clic droit sur une pompe pour fixer vos prix et voir votre chiffre d'affaires.
3. L'argent des ventes arrive directement sur votre compte en banque.
4. Posez un totem, puis faites clic droit dessus avec la **clé d'Immersive Vehicles** pour choisir sa taille (ex. 2 × 8), le **double face** et sa couleur.

**Immatriculer un véhicule**
1. Conduisez votre véhicule jusqu'à une borne de la préfecture.
2. Clic droit sur la borne puis **Immatriculer** : la plaque est générée, posée sur le véhicule et la carte grise vous est remise.
3. Pour vendre le véhicule : saisissez le pseudo de l'acheteur (connecté) puis **Céder**.

**Poser un radar**
1. Posez un radar automatique au bord de la route.
2. Clic droit (propriétaire ou admin) pour régler la limitation et la portée.

## 💬 Commandes et configuration

### Commandes

| Commande | Permission | Effet |
|---|---|---|
| `/mescartesgrises` | tous | Liste de vos véhicules immatriculés. |
| `/immat <plaque>` | 2 | Consulte le fichier : modèle, titulaire, date, n° de formule. |
| `/immat duplicata <plaque>` | 2 | Délivre une carte grise pour cette plaque. |
| `/immat supprimer <plaque>` | 2 | Annule une immatriculation. |
| `/amendes` | tous | Ouvre ses avis de contravention (même écran que l'appli du téléphone). |
| `/amendes impayees` | police | Avis non réglés : destinataire, montant, ancienneté, échéance. |
| `/amendes voir <n°>` | police | Détail d'un avis, avec le conducteur réel. |
| `/amendes attribuer <n°> <joueur>` | police | Attribue un avis « à identifier » (véhicule sans carte grise). |
| `/amendes delai <n°> <heures>` | 2 | Ajoute du délai à l'échéance en cours. |
| `/amendes annuler <n°>` | 2 | Annule un avis. |
| `/amendes police ajouter <joueur>` / `retirer <joueur>` | 2 | Gère les policiers (les opérateurs ont déjà tous les droits). |
| `/amendes police liste` | 2 | Liste des policiers. |

> Dans Quality of Life, `/amendes` et `/mescartesgrises` sont désactivées pour les joueurs : tout passe par l'appli du téléphone. Les commandes administrateur (permission 2) restent disponibles.

Les commandes bancaires (`/solde`, `/virement`, `/eco ...`) sont fournies par *La Papeterie - Économie*.

### Configuration

Fichier : `config/lapapeterie_vehicules.json`. Les noms des réglages :

**Station** : `carburants` (liste `"Nom|fluide|prix|unité"`), `mbParLitre` (1000 mB = 1 L par défaut), `porteePompe`, `debitParSeconde` (1,5), `attentePistolet` (60 s pour brancher le pistolet), `reservePourcent` (15 : la station la plus proche est proposée en dessous ; 0 : jamais), `distanceMaxLiaison` (64 blocs entre une pompe et son totem).

```toml
carburants = [
  "Gazole|diesel|1.79|L",
  "SP95-E10|gasoline|1.82|L",
  "SP98|gasoline|1.93|L",
  "E85 (Superéthanol)|ethanol|0.84|L",
  "Recharge électrique|electricity|0.45|kWh"
]
```

Le **fluide** doit correspondre aux carburants acceptés par les moteurs dans la config d'Immersive Vehicles (section `fuels`).

**Préfecture** : `prixImmatriculation` (150 €), `prixDuplicata` (30 €), `prixCession` (50 €), `porteeBorne`.

**Radar** : `limiteParDefaut`, `porteeParDefaut`, `delaiEntreFlashs`, montants des amendes, `porteeRadarMobile`.

**Amendes** : `delaiPaiementHeures` (168), `delaiPrelevementHeures` (168), `prelevementAutomatique` (true), `majoree68` (180 €), `majoree135` (375 €), `coefficientMajorationGrandExces` (2,5).

Les cartes grises sont sauvegardées dans `<monde>/data/lapapeterie_immatriculations.dat`, les avis dans `<monde>/data/lapapeterie_amendes.dat` et les photos dans `<monde>/lapapeterie_photos/`.

## 🔧 Fonctionnement technique

- Toutes les interactions avec Immersive Vehicles passent par une seule classe, [`MtsBridge`](src/main/java/fr/lapapeterie/vehicules/mts/MtsBridge.java) : lister les véhicules, lire la vitesse et le conducteur, remplir le réservoir, écrire la plaque. Si l'API d'Immersive Vehicles évolue, c'est le seul fichier à adapter.
- Le pack Immersive Vehicles des engins (`assets/lapapeterie_engins`) est dans ce jar. Ses fichiers sont écrits par `tools/chantier/pack.py` et ses modèles par `tools/chantier/engins.py` (Blender) : modifier les scripts, pas les fichiers. Les pivots du bras sont aussi dans `chantier/Bras.java`, ceux de la benne dans `chantier/Engins.java`.
- Angles, chargement et eau sont des variables de véhicule MTS, changées par le serveur seul. L'eau versée de Flowcraft n'existe que chez les joueurs : celui qui tient le tuyau l'annonce au serveur (`pompiers/Reseau`).
- Le remplissage passe par le réservoir officiel du véhicule, donc la synchronisation client est gérée par Immersive Vehicles lui-même.
- Toute la logique (paiements, amendes, immatriculations) s'exécute côté serveur ; les écrans ne font qu'envoyer des demandes qui sont revérifiées par le serveur (distance, droits, solde).

### 🖼️ Qualité des textures

Les textures livrées dans le mod sont en **64x64**. Pour une autre définition, ajoutez un pack de ressources **La Papeterie** (dépôt [LaPapeterie-Packs](https://github.com/La-Papeterie/LaPapeterie-Packs), section Releases) : **Low 32x32**, **High 128x128**, **Very High 256x256** ou **Ultra 512x512**. Ils couvrent tous les mods La Papeterie ; un seul suffit.

## 📄 Crédits et licence

© Yahiito — Tous droits réservés.

Ce projet est un **addon indépendant** : il ne contient **aucun code ni fichier d'Immersive Vehicles** et ne le redistribue pas. Immersive Vehicles (anciennement *Minecraft Transport Simulator*) est la propriété de don_bruce, sous l'*Immersive Vehicles General Public License*, et doit être téléchargé depuis sa [page CurseForge officielle](https://www.curseforge.com/minecraft/mc-mods/minecraft-transport-simulator).

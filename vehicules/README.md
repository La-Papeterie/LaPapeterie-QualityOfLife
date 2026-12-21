> Module de [La Papeterie - Quality of Life](../README.md). Il n'a plus de jar séparé : l'installation, la compilation et les versions sont décrites dans le README principal. Les indications d'avant la fusion (Forge, dossier `fabric/`, jars séparés) ne valent plus.

<div align="center">

# 🚗 La Papeterie - Véhicules

**Addon pour [Immersive Vehicles](https://www.curseforge.com/minecraft/mc-mods/minecraft-transport-simulator) : radars automatiques, cartes grises et vraies stations-service payantes en euros.**

![Minecraft](https://img.shields.io/badge/Minecraft-1.20.1-62B47A)
![Forge](https://img.shields.io/badge/Forge-47.x-E04E14)
![Immersive Vehicles](https://img.shields.io/badge/Immersive%20Vehicles-24.0.0%2B-1f8cff)
![Langue](https://img.shields.io/badge/langue-fran%C3%A7ais-1F3E8C)

</div>


---

## Sommaire

- [Fonctionnalités](#-fonctionnalités)
- [Installation](#-installation)
- [Prise en main](#-prise-en-main)
- [Commandes et configuration](#-commandes-et-configuration)
- [Fonctionnement technique](#-fonctionnement-technique)
- [Compiler depuis les sources](#-compiler-depuis-les-sources)
- [La suite La Papeterie](#-la-suite-la-papeterie)
- [Crédits et licence](#-crédits-et-licence)

## ✨ Fonctionnalités

### ⛽ Station-service
- **Pompe à essence** de 2 blocs de haut, avec un **écran animé** : prix au litre, **montant et litres qui défilent pendant le plein**, et le tableau des prix de la station. Au repos, l'écran fait défiler les carburants.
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
- Carburants **Gazole, SP95-E10, SP98, E85, recharge électrique** (configurables). Les carburants que le moteur n'accepte pas sont grisés.
- **Plein progressif** (1,5 L/s par défaut), arrêtable à tout moment ; on paie **uniquement ce qui a été servi** :
  - **par carte** : carte et code vérifiés avant de servir, montant réel débité à la fin ;
  - **en espèces** : l'estimation est réglée d'avance et la monnaie est rendue à la fin.
- **Vidange** du réservoir quand il contient un autre carburant (par exemple de la lave).
- **Entreprise MineBusiness** : dans les réglages du totem, choisissez une de vos entreprises (appli MineBusiness de Multimédia and More) ; les ventes de la station vont sur le compte de l'entreprise et apparaissent dans son onglet « Ventes ». Seul le gérant qui a relié la station (ou un admin) peut changer ses prix.
- **Écran de paiement à bulles** : une bulle par carburant compatible avec le véhicule ; en bas de la pompe, un pistolet de couleur par carburant (E85, E10, 98, B7, électrique).
- **Espace gérant** (accroupi + clic droit sur une pompe, ou clic droit sur son totem) : prix de la station, **nom de la station** (totem) et **chiffre d'affaires**. Chaque vente est **créditée sur le compte du gérant**.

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
- **Avec Multimédia and More** : l'appli **« Amendes »** est fournie par Multimédia and More lui-même, qui s'appuie sur l'API [`AmendesClientApi`](src/main/java/fr/lapapeterie/vehicules/api/AmendesClientApi.java) de cet addon (notifications à chaque nouvel avis). **Sans Multimédia and More** : la même interface s'ouvre avec la commande `/amendes`.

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
- **Date commune** : amendes, carte grise et fichier des immatriculations affichent la date du calendrier du monde de Multimédia and More (jour/mois/année du monde, heure du jeu) ; sans Multimédia and More, la date réelle.
- `/immat <plaque>` permet aux forces de l'ordre (admins) de consulter le **fichier des immatriculations**.

### 🚦 Régulateur et limiteur de vitesse
- **Régulateur** (touche `J`) : maintient la vitesse choisie ; il se coupe au freinage, au frein à main ou quand le conducteur descend.
- **Limiteur** (touche `K`) : l'accélérateur est bridé au-dessus de la vitesse choisie.
- Consigne réglable par pas de **5 km/h** (`Page haut` / `Page bas`), de 10 à 250 km/h.
- **Compteur supplémentaire** en bas à droite : mode, consigne, vitesse et barre avec repère de consigne.

### 📻 Autoradio Bluetooth (Multimédia and More)
- Avec Multimédia and More, chaque véhicule doté d'une radio apparaît dans *Réglages → Bluetooth* sous le nom « Autoradio · <modèle> » (à 10 blocs).
- La musique du téléphone sort de l'autoradio et suit le véhicule ; le volume est celui de la radio MTS. Rallumer la radio MTS coupe la connexion.

## 📦 Installation

| Mod | Version |
|---|---|
| Minecraft Forge | 1.20.1 (47.x) |
| [Immersive Vehicles](https://www.curseforge.com/minecraft/mc-mods/minecraft-transport-simulator) | 24.0.0 ou plus |
| [La Papeterie - Économie](https://github.com/La-Papeterie/LaPapeterie-Economie) | 1.1.0 ou plus |
| Un pack de véhicules pour Immersive Vehicles | au choix |
| [MinePhone](https://github.com/La-Papeterie/LaPapeterie-MinePhone) *(optionnel)* | 1.4.0, pour l'appli « Amendes » |

Placer les trois jars dans le dossier `mods/` **du serveur et des clients**. Les blocs sont dans l'onglet créatif **« La Papeterie - Véhicules »**.

**Version Fabric** : incluse dans [Quality of Life](https://github.com/La-Papeterie/LaPapeterie-QualityOfLife), à installer à la place du jar séparé `lapapeterie_vehicules-fabric-<version>.jar`. Il faut Fabric Loader 0.15+ et Fabric API 0.92+ pour 1.20.1, Trinkets et le portage Fabric d'Immersive Vehicles ; *La Papeterie - Économie* est déjà dans Quality of Life. Les packs de véhicules s'utilisent tels quels. La configuration est alors dans `config/lapapeterie_vehicules.json` (mêmes réglages que ci-dessous).

## 🎮 Prise en main

**Faire le plein**
1. Garez-vous à côté d'une pompe et faites clic droit dessus.
2. Choisissez votre carburant, la quantité (ou laissez vide pour le plein).
3. Payez par carte (gardez-la dans l'inventaire) ou en espèces.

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

> **Avec Multimédia and More installé**, les commandes joueurs (`/amendes`, `/mescartesgrises`) sont désactivées : tout passe par l'appli du téléphone. Seules les commandes administrateur (permission 2) restent disponibles.

Les commandes bancaires (`/solde`, `/virement`, `/eco ...`) sont fournies par *La Papeterie - Économie*.

### Configuration

Fichier : `<monde>/serverconfig/lapapeterie_vehicules-server.toml`

**Station** : `carburants` (liste `"Nom|fluide|prix|unité"`), `mbParLitre` (1000 mB = 1 L par défaut), `porteePompe`, `debitParSeconde` (1,5), `distanceMaxLiaison` (64 blocs entre une pompe et son totem).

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
- Le remplissage passe par le réservoir officiel du véhicule, donc la synchronisation client est gérée par Immersive Vehicles lui-même.
- Toute la logique (paiements, amendes, immatriculations) s'exécute côté serveur ; les écrans ne font qu'envoyer des demandes qui sont revérifiées par le serveur (distance, droits, solde).

### 🖼️ Qualité des textures

Les textures livrées dans le mod sont en **64x64**. Pour une autre définition, ajoutez un pack de ressources **La Papeterie** (dépôt [LaPapeterie-Packs](https://github.com/La-Papeterie/LaPapeterie-Packs), section Releases) : **Low 32x32**, **High 128x128**, **Very High 256x256** ou **Ultra 512x512**. Ils couvrent tous les mods La Papeterie ; un seul suffit.

## 🛠️ Compiler depuis les sources

Prérequis : un JDK 17 ou plus récent (Gradle télécharge automatiquement un JDK 17 si besoin).

```bash
# 1. Publier l'économie en local (une seule fois, et à chaque mise à jour de l'économie)
git clone https://github.com/La-Papeterie/LaPapeterie-Economie
cd LaPapeterie-Economie && ./gradlew publishToMavenLocal && cd ..
# (compile contre Économie 1.4.1 : voir economie_version dans gradle.properties)

# 2. Compiler l'addon
git clone https://github.com/La-Papeterie/LaPapeterie-Vehicules
cd LaPapeterie-Vehicules && ./gradlew build
# → build/libs/lapapeterie_vehicules-1.0.0.jar
```

Immersive Vehicles est récupéré automatiquement depuis CurseForge (via [CurseMaven](https://www.cursemaven.com/)), uniquement pour la compilation.

**Version Fabric** : le sous-projet [`fabric/`](../README.md) compile les mêmes sources (seuls le point d'entrée, les registres, la configuration, le réseau et les événements sont réécrits). Il faut d'abord publier *Économie* Fabric (`cd LaPapeterie-Economie/fabric && ./gradlew publishToMavenLocal`) et compiler le portage Fabric d'Immersive Vehicles à côté de ce dépôt (`../MTS-Fabric`, voir `mts_fabric_jar` dans `fabric/gradle.properties`), puis `cd fabric && ./gradlew build` → `fabric/build/libs/lapapeterie_vehicules-fabric-<version>.jar`.

**Tester avec MinePhone** : déposez `minephone-1.4.0.jar` et `mcef-forge-2.1.6-1.20.1.jar` dans [`libs/`](../README.md) ; ils sont alors chargés par `runClient` (jamais inclus dans le jar de l'addon).

## 🧩 La suite La Papeterie

La Papeterie est une suite de mods développée par **Bready**, en collaboration avec **Yahiito**. Les projets restent indépendants : leurs dépendances sont indiquées dans chaque dépôt.

| Mod | Auteur | Description |
|---|---|---|
| [La Papeterie - ArchitectureCraft](https://github.com/Bready214/LaPapeterie-ArchitectureCraft) | Bready | Portage 1.20.1 d'ArchitectureCraft : toits, colonnes, arches, fenêtres, escaliers… |
| [La Papeterie - Casino](https://github.com/Bready214/LaPapeterie-Casino) | Bready | Jetons de casino et caisse de change pour MineVegas Casino. |
| [La Papeterie - Multimédia and More](https://github.com/La-Papeterie/LaPapeterie-MultimediaAndMore) | Bready | Téléphones, ordinateurs, télévisions et écrans de cinéma avec un vrai navigateur (ex-MinePhone et CinemaTV). |
| [La Papeterie - ColonyLife](https://github.com/Bready214/LaPapeterie-ColonyLife) | Bready | Citoyens MineColonies vivants : discussions par IA, mémoire, affinité. |
| [La Papeterie - EarthHudFix](https://github.com/Bready214/LaPapeterie-EarthHudFix) | Bready | Masque les lignes de debug d'Earth Platform quand l'écran F3 est fermé. |
| [La Papeterie - Économie](https://github.com/La-Papeterie/LaPapeterie-Economie) | Yahiito | Euros, comptes bancaires, cartes bancaires avec code, distributeurs. |
| [La Papeterie - Electricity](https://github.com/Bready214/LaPapeterie-Electricity) | Bready | Électricité réaliste : volts, ampères, câbles, générateurs, batteries et machines. |
| [La Papeterie - EssentialsX](https://github.com/La-Papeterie/LaPapeterie-EssentialsX) | Yahiito | Commandes essentielles (téléportation, admin, chat, modération) avec rôles et permissions. |
| [La Papeterie - FlenixRoads](https://github.com/Bready214/LaPapeterie-FlenixRoads) | Bready | Portage 1.20.1 de FlenixRoads : routes à hauteur variable, peintures au sol, trottoirs. |
| [La Papeterie - MalisisDoors](https://github.com/Bready214/LaPapeterie-MalisisDoors) | Bready | Portage 1.20.1 de MalisisDoors : portes animées et coulissantes, rideaux, digicode… |
| [La Papeterie - MTR](https://github.com/La-Papeterie/LaPapeterie-MTR) | Yahiito | Addon Minecraft Transit Railway : rails tout droit et rapides, styles de voie, rames, écrans et annonces de gare. |
| [La Papeterie - NoCraft](https://github.com/La-Papeterie/LaPapeterie-NoCraft) | Yahiito | Désactivation des recettes de craft en jeu, par recette ou par mod. |
| [La Papeterie - PersoManager](https://github.com/Bready214/LaPapeterie-PersoManager) | Bready | Création et personnalisation du personnage (taille, carrure, tête, couleur, nom RP). |
| [La Papeterie - Qualité](https://github.com/La-Papeterie/LaPapeterie-Qualite) | Yahiito | Un seul écran pour choisir la qualité des textures de chaque mod, de 16x16 à 512x512. |
| [La Papeterie - Temps](https://github.com/La-Papeterie/LaPapeterie-Temps) | Yahiito | Durée des journées réglable, soleil qui se couche plus tard l'été, calendrier du monde commun aux mods. |
| [La Papeterie - Véhicules](https://github.com/La-Papeterie/LaPapeterie-Vehicules) | Yahiito | Addon Immersive Vehicles : stations-service, radars, avis de contravention, cartes grises. |
| [La Papeterie - WorldGuard](https://github.com/La-Papeterie/LaPapeterie-WorldGuard) | Yahiito | Régions protégées avec flags, membres et règles pour chaque mod installé. |

## 📄 Crédits et licence

© Yahiito — Tous droits réservés.

Ce projet est un **addon indépendant** : il ne contient **aucun code ni fichier d'Immersive Vehicles** et ne le redistribue pas. Immersive Vehicles (anciennement *Minecraft Transport Simulator*) est la propriété de don_bruce, sous l'*Immersive Vehicles General Public License*, et doit être téléchargé depuis sa [page CurseForge officielle](https://www.curseforge.com/minecraft/mc-mods/minecraft-transport-simulator).

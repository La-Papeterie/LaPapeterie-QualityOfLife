> Module de **[La Papeterie - Quality of Life](../README.md)**. Installation, touches, compilation et versions : voir le README principal.

<div align="center">

# 🧍 La Papeterie — PersoManager

**Créez votre identité de jeu et un vrai skin sur mesure : visage, coiffure 3D, silhouette homme/femme, vêtements de marque portables par les joueurs comme par les PNJ.**

![Minecraft](https://img.shields.io/badge/Minecraft-1.20.1-62B47A)
![Fabric](https://img.shields.io/badge/Loader-Fabric-DBD0B4)
![Java](https://img.shields.io/badge/Java-17-007396)
![Version](https://img.shields.io/badge/version-1.16.0-6C5CE7)
![Licence](https://img.shields.io/badge/licence-All%20Rights%20Reserved-lightgrey)

</div>

---

## Sommaire

- [Fonctionnalités](#-fonctionnalités)
- [Prise en main](#-prise-en-main)
- [Commandes et configuration](#-commandes-et-configuration)
- [Données et compatibilité](#-données-et-compatibilité)
- [Crédits et licence](#-crédits-et-licence)

## ✨ Fonctionnalités

### 🪪 Identité et création
- L’éditeur de personnage s’ouvre à la première connexion, avec aperçu 3D zoomable pendant la personnalisation.
- Prénom et nom RP, date de naissance (les « / » se placent tout seuls), lieu de naissance, sexe (M, F ou X).
- Nom RP affiché en jeu et dans la liste des joueurs, accompagné du pseudo Minecraft.
- Modifications après la création contrôlées par les administrateurs (`/perso autoriser`, `ouvrir`, `retirer`, `reset`, `voir`).
- Changement de sexe par `/perso ouvrir` seulement : les vêtements qui ne conviennent plus sont remplacés par un équivalent (les originaux restent à l’armoire) et la carte d’identité est mise à jour.

### 📐 Morphologie
- Taille, carrure, taille de la tête et taille de la poitrine ; préréglage « Petit gabarit ».
- Deux silhouettes : homme (bras larges) et femme (bras fins, poitrine en relief, sous-vêtements féminins).
- **Musculature** : le corps change avec le sport, zone par zone (bras, épaules, pectoraux, dos, jambes, fessiers), en volume et en relief sur la peau. Au départ, le corps est celui d'origine. Visible aussi à la première personne et dans les aperçus.
- **Vêtements et armures à la forme du corps** : poitrine, muscles et fessiers ne traversent plus. Les armures gardent leur texture, leur teinture, leurs ornements et leur reflet d'enchantement. Sous une armure au modèle spécial, le volume est réduit. Jupes, robes et bas de manteau suivent les jambes.
- **Écran titre** : après une connexion à `minecolonies.boxtoplay.com`, votre personnage apparaît en entier dans la moitié droite du menu et suit la souris. Il est gardé sur votre PC (`config/persomanager_menu/`), par compte et par serveur ; le solo n'y touche pas.
- Hitbox et hauteur des yeux à la taille du personnage : moins de 1,5 bloc passe debout sous un plafond de 1,5 bloc ; 85 % ou moins passe accroupi sous un bloc.
- Plus de passage automatique en position « crawl » sous un plafond bas.

### 🙂 Visage et peau
- Couleur de peau réglable ; visage en haute définition, 512x512 de près et 256x256 au-delà de 16 blocs, dessiné en arrière-plan.
- Yeux : 12 formes, couleur (différente pour chaque œil si on veut), taille, hauteur et écart réglables.
- 8 sourcils, 9 nez (hauteur réglable), 14 bouches (taille, hauteur et rouge à lèvres) et 9 barbes, à la couleur des cheveux ou à une autre.
- Âge du visage, et signes particuliers : taches de rousseur, grains de beauté, cicatrices, fossettes, vitiligo, pansement, cernes.
- **Style** : 6 maquillages et 7 bijoux (oreilles, nez, arcade, labret), couleur au choix.
- Menu à vignettes pour chaque choix, au style des menus de La Papeterie.
- La bouche bouge quand on parle dans Simple Voice Chat (si ce mod est installé).

### 💇 Coiffures
- 24 coiffures en relief 3D, mèche par mèche ; les cheveux longs suivent le buste : court, frange, mi-long, long, bouclé, chignon, crête, queue de cheval, dégradé, tresses, plaqué, carré, afro, ondulé, couettes, undercut, mulet, et d’autres.
- Couleur des cheveux libre ; sous un chapeau, seule la partie couverte disparaît.

### 👕 Vêtements
- Plus de 130 vêtements (hauts, bas, chaussures, couvre-chefs, robes, crop tops…), dont des marques fictives (Le Lézard, Volta, Félin, Comète, Nordik, Rivage, Urbain).
- Volumes en relief (visières, bords de chapeau, capuches, semelles) ; les hauts suivent la poitrine et couvrent la tête et les jambes de près.
- Choix dans l’éditeur par catégorie, avec bouton Aléatoire ; main et manche de la tenue visibles à la première personne.
- 4 emplacements : tête, haut, bas, pieds (Trinkets). Les vêtements sont gardés à la mort.
- PNJ habillables par les admins : zombies, villageois zombies, citoyens MineColonies et PNJ de Multimédia and More. Clic droit avec un vêtement pour habiller, accroupi main vide pour retirer.

### 🚪 Armoire et dressings
- **Armoire** (8 planches autour d’un coffre, ou créatif) : ta collection, la même dans toutes les armoires. Mettre, retirer, capuche, visière, et 10 tenues enregistrées et nommées.
- **Couches** : les sous-vêtements (slip, boxer, caleçon, culotte, shorty ; soutien-gorge, brassière de sport, maillot de corps) sont la couche de base. On les change à l'armoire (onglet « Dessous ») sans pouvoir les retirer : le bas est obligatoire, le haut l'est pour un personnage féminin. Par-dessus : t-shirt (ou chemise, polo, robe…), pull ou sweat, puis doudoune, veste ou manteau, tous retirables.
- À la création du personnage, le joueur choisit ses premiers vêtements et sous-vêtements ; ils entrent dans sa collection. Les sous-vêtements ne sont pas vendus dans les dressings : les suivants s'ajoutent avec leur objet.
- **Ranger un vêtement** : clic droit sur l'armoire (ou dans le vide) avec le vêtement en main ; l'objet est consommé et le vêtement rejoint la collection. S'il est déjà possédé, l'objet est gardé.
- **Dressings** (hauts, bas, chaussures, chapeaux) : boutiques posées et cassées par les admins seulement, avec aperçu du personnage. Un achat va directement dans l’armoire, sans objet.
- Réglages admin dans le dressing : prix, catégorie (ville, sport, chic, été, hiver) et mise en vente de chaque modèle ; catégorie vendue par ce dressing.
- Paiement sur le compte [La Papeterie - Économie](../economie/README.md).
- Hors de l’armoire, un joueur ne peut ni mettre, ni changer, ni retirer un vêtement. Les vêtements ne se fabriquent plus.
- Un objet vêtement (créatif, don) rejoint la collection avec un clic droit. À la mise à jour, les vêtements portés, en inventaire et dans le coffre de l’Ender sont repris automatiquement.

### 🖼️ Qualité des textures

Les textures livrées dans le mod sont en **64x64**. Pour une autre définition, ajoutez un pack de ressources **La Papeterie** (dépôt [LaPapeterie-Packs](https://github.com/La-Papeterie/LaPapeterie-Packs), section Releases) : **Low 32x32**, **High 128x128**, **Very High 256x256** ou **Ultra 512x512**. Ils couvrent tous les mods La Papeterie ; un seul suffit.

## 🎮 Prise en main

1. Lors de votre première connexion, l’éditeur de personnage s’ouvre si aucune identité n’a encore été créée.
2. Choisissez votre apparence et votre nom RP; renseignez les autres champs affichés à la création.
3. Validez pour enregistrer le personnage. Les données sont conservées dans le monde et synchronisées par le serveur.
4. Après la création, demandez à un administrateur l’autorisation de modifier votre personnage.

Les champs d’état civil sont définis à la création; ils ne font pas partie de l’édition ordinaire du personnage.

## 💬 Commandes et configuration

| Commande | Permission | Effet |
|---|---:|---|
| `/perso` | Joueur autorisé | Ouvre l’éditeur du personnage. |
| `/perso autoriser <joueur>` | 2 | Autorise un joueur à modifier son personnage. |
| `/perso retirer <joueur>` | 2 | Retire cette autorisation. |
| `/perso ouvrir <joueur>` | 2 | Autorise le joueur et lui ouvre directement l’éditeur, avec le choix Homme / Femme (onglet Informations). |
| `/perso reset <joueur>` | 2 | Réinitialise le personnage et démarre le processus de création. |
| `/perso voir <joueur>` | 2 | Affiche un résumé des données et de l’état du personnage. |

L’autorisation de modification est consommée à l’enregistrement. L’administrateur doit la réaccorder pour une modification ultérieure.

Aucun fichier de configuration : les droits de modification se gèrent avec les commandes ci-dessus.

## 💾 Données et compatibilité

- Les données sont enregistrées dans les données persistantes du joueur, sous la clé `persomanager`.
- Le serveur valide et synchronise les changements; les dimensions affectent notamment la taille de la hitbox et la hauteur des yeux.
- Les valeurs sont limitées par le mod : taille 70–130 %, carrure 80–125 %, tête 80–130 %.
- ⚠️ **Incompatible avec Smooth Player Animations** (`spa_packs`) : ne pas installer les deux.

## 📄 Crédits et licence

Mod développé par **Bready** pour la suite La Papeterie.

Tous droits réservés.

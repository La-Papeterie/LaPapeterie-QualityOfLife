> Module de [La Papeterie - Quality of Life](../README.md). Il n'a plus de jar séparé : l'installation, la compilation et les versions sont décrites dans le README principal. Les indications d'avant la fusion (Forge, dossier `fabric/`, jars séparés) ne valent plus.

<div align="center">

# 💶 La Papeterie - Économie

**Un vrai système bancaire en euros pour Minecraft : pièces, billets, cartes bancaires, distributeurs et gestion admin.**

![Minecraft](https://img.shields.io/badge/Minecraft-1.20.1-62B47A)
![Forge](https://img.shields.io/badge/Forge-47.x-E04E14)
![Java](https://img.shields.io/badge/Java-17-007396)
![Langue](https://img.shields.io/badge/langue-fran%C3%A7ais-1F3E8C)

</div>

> [!IMPORTANT]

---

## Sommaire

- [Fonctionnalités](#-fonctionnalités)
- [Installation](#-installation)
- [Prise en main](#-prise-en-main)
- [Commandes et configuration](#-commandes-et-configuration)
- [API pour les autres mods](#-api-pour-les-autres-mods)
- [Compiler depuis les sources](#-compiler-depuis-les-sources)
- [La suite La Papeterie](#-la-suite-la-papeterie)
- [Crédits et licence](#-crédits-et-licence)

## ✨ Fonctionnalités

### L'euro, comme en France

| Pièces | Billets |
|---|---|
| 1, 2, 5 centimes (cuivre) | 5 €, 10 €, 20 €, 50 € |
| 10, 20, 50 centimes (or nordique) | 100 €, 200 €, 500 € |
| 1 € et 2 € (bimétalliques) | |

- Chaque pièce et billet affiche sa valeur (et la valeur de la pile) dans l'infobulle.
- La **monnaie est rendue automatiquement** quand on paie en espèces, avec le moins de pièces et billets possible.
- L'argent n'est **pas craftable** : il ne sort que des distributeurs, des paiements ou des administrateurs.

### Comptes bancaires
- Chaque joueur a un compte ouvert automatiquement à sa première connexion, avec un solde de départ configurable.
- Montants gérés **au centime près** (aucune erreur d'arrondi).
- **Historique** des 20 dernières opérations par compte (retraits, dépôts, virements, amendes, achats...).
- Le solde peut devenir négatif uniquement pour les dettes forcées (amendes) : on ne peut jamais dépenser plus que ce qu'on a.

### Carte bancaire
- **Code secret à 4 chiffres** choisi par le joueur quand il commande sa carte (stocké uniquement sous forme d'empreinte SHA-256, jamais en clair).
- **Le code est demandé à chaque paiement par carte** (distributeur, station-service, préfecture, amendes...). Comme une vraie carte, elle fonctionne pour quiconque la possède **et** connaît le code : le compte débité est toujours celui du titulaire.
- **3 codes faux = carte bloquée** : il faut en commander une nouvelle.
- **Opposition** : commander une nouvelle carte au distributeur désactive immédiatement toutes les anciennes.

### Distributeur automatique de billets (DAB)
Un bloc orientable avec un écran dédié, aussi décliné en **distributeur de billets sur pied** (borne autonome) :
- **Commande de carte** avec choix et confirmation du code secret (frais configurables).
- **Saisie du code** (masqué) avant d'accéder au compte.
- **Retrait** avec boutons rapides (10, 20, 50, 100, 200 €) ou montant libre. Comme un vrai DAB, il ne délivre que des **billets** (multiples de 5 €), réglable dans la config.
- **Dépôt** de tout l'argent liquide porté en un clic.
- Affichage du titulaire, du numéro de carte masqué, du solde, du liquide porté et des **dernières opérations**.
- Plafond de retrait par opération configurable.

### Magasins : caisse, TPE, monnayeur, étagères, frigo, portique antivol
- **Caisse enregistreuse** : celui qui la pose en est le gérant. Écran client à l'avant (bienvenue, total, « payé » ou « refusé ») et écran caissier à l'arrière (client, articles, total).
- **Étiqueteuse antivol** : accroupi + clic sur la caisse pour la relier, accroupi + clic dans le vide pour régler le prix. Un clic sur un coffre étiquette tout son contenu ; un clic dans le vide étiquette l'objet tenu en main gauche. Avec un prix à 0 €, elle retire les étiquettes.
- **Caisse automatique** : borne libre-service de 2 blocs (grand écran, TPE intégré) : le client scanne ses articles et paie par carte.
- **Clé de gérant** : en mode liaison, clic sur une caisse puis sur une étagère, un frigo, un TPE, un monnayeur ou un portique pour le relier, sans limite de distance (une étagère peut être reliée à plusieurs caisses). En mode taille, clic sur une étagère pour l'allonger (jusqu'à 8 blocs), accroupi pour la raccourcir. Accroupi + clic dans le vide : changer de mode.
- **Présentoirs** : étagères, gondoles et portants se raccordent quand ils sont côte à côte. Portant de 1,5 bloc (vêtements de profil sur des cintres), étal à paniers réservé à ce qui se mange (fruits en volume), frigo de 2 blocs dont on ouvre la porte d'un clic avant de prendre l'article visé.
- **Encaissement** : le caissier scanne le client le plus proche ou ajoute des montants à la main. Sans caissier, le client clique lui-même sur la caisse (libre-service).
- **Caisse avec TPE intégré** : le client paie par carte directement sur la caisse, sans TPE à relier (accroupi = écran de caisse). L'écran affiche le prix, puis « Accepté » ou « Refusé ».
- **Option « Boîte de nuit »** (avec Multimédia and More) : dans les réglages de la caisse, active la carte du bar et la saisie des prix des verres et bouteilles ; le barman de Multimédia and More sert à ces prix.
- **TPE** : paiement par carte avec le code. **Monnayeur** : paiement en espèces, la monnaie est rendue. Les deux se relient tout seuls à la caisse la plus proche (10 blocs) et affichent le montant en direct.
- **Portique antivol** : on passe entre les deux poteaux. S'il reste un article étiqueté non payé, l'alarme sonne, les voyants clignotent en rouge et les employés sont prévenus.
- **Étagères** : étagère en bois (2 niveaux), gondole de supermarché (3 niveaux), rayonnage mural (3 niveaux) et portant à vêtements (chaussures en bas, vêtements suspendus). Le gérant ou un employé remplit une case en cliquant avec les articles en main (jusqu'à 512). Le prix se règle avec l'étiqueteuse. Le rayon se remplit à l'écran selon le stock et se vide quand il en reste peu. Le prix est écrit sur la réglette, et une fiche (nom, prix, stock) s'affiche quand on vise la case. Le client prend 1 article par clic (8 accroupi), déjà étiqueté.
- **Prix automatique** : la caisse retient le prix de chaque article. Un même article posé dans une autre case reçoit son prix tout seul.
- **Frigo vitré** (2 blocs de haut) : 27 places et 4 clayettes visibles derrière la vitre. Les articles rangés sont étiquetés au prix connu ; le client ouvre le frigo et se sert.
- **Réglages du gérant** : nom du magasin, employés, et compte qui encaisse (le sien ou celui d'une entreprise MineBusiness).

### Administration
Les opérateurs (niveau 2) peuvent **ajouter, retirer ou fixer** l'argent de n'importe quel joueur, même hors ligne, consulter son compte et son historique, voir le classement des fortunes, et donner des cartes ou du liquide. Toutes les opérations d'admin sont journalisées dans les logs du serveur.

## 📦 Installation

### Forge

1. Installer **Minecraft Forge 1.20.1** (47.x).
2. Placer `lapapeterie_economie-<version>.jar` dans le dossier `mods/` **du serveur et des clients**.

### Fabric

1. Installer **Fabric Loader** (0.15 ou plus récent) pour Minecraft 1.20.1, avec **Fabric API**.
2. Placer le jar de [La Papeterie - Quality of Life](https://github.com/La-Papeterie/LaPapeterie-QualityOfLife), qui contient Économie (et Fabric API) dans le dossier `mods/` **du serveur et des clients**. Ne pas ajouter `lapapeterie_economie-fabric-<version>.jar` en plus.

Un serveur Forge demande des clients Forge, un serveur Fabric des clients Fabric. Lancer ensuite le jeu. Les objets se trouvent dans l'onglet créatif **« La Papeterie - Économie »**.

## 🎮 Prise en main

1. Un admin pose un **Distributeur automatique de billets** (onglet créatif).
2. Le joueur fait clic droit sur le distributeur, **choisit son code secret** et **commande sa carte bancaire** (payée avec son solde de départ).
3. Il tape son code, puis peut **retirer** des billets, **déposer** son liquide et suivre ses opérations.
4. Il paie ensuite en carte ou en espèces partout où un mod de la suite le propose (ex. les stations-service de *La Papeterie - Véhicules*).

## 💬 Commandes et configuration

### Commandes

#### Joueurs

| Commande | Effet |
|---|---|
| `/solde` | Affiche le solde du compte et l'argent liquide porté. |
| `/virement <joueur> <montant>` | Virement vers un joueur connecté (ex : `/virement Steve 25.50`). |

> **Avec Multimédia and More installé**, `/solde` et `/virement` sont désactivées : les joueurs gèrent leur argent depuis le téléphone. Les commandes administrateur ci-dessous restent disponibles.

#### Administrateurs (permission 2)

| Commande | Effet |
|---|---|
| `/eco ajouter <joueurs> <montant>` | Crédite le compte d'un ou plusieurs joueurs. |
| `/eco retirer <joueurs> <montant>` | Débite le compte (peut le rendre négatif). |
| `/eco definir <joueurs> <montant>` | Fixe le solde exact. |
| `/eco voir <joueur>` | Solde et 10 dernières opérations. |
| `/eco classement` | Les 10 comptes les plus riches. |
| `/eco carte <joueur> <code>` | Donne une nouvelle carte avec ce code à 4 chiffres (les anciennes passent en opposition). |
| `/eco liquide <joueur> <montant>` | Donne de l'argent liquide (pièces et billets). |

`<joueurs>` accepte un pseudo (même hors ligne s'il est déjà venu sur le serveur) ou un sélecteur (`@a`, `@p`...). Les montants s'écrivent avec un point décimal : `12.50`.

### Configuration

Fichier : `<monde>/serverconfig/lapapeterie_economie-server.toml` (Forge) ou `config/lapapeterie_economie.json` (Fabric, mêmes clés)

| Option | Défaut | Description |
|---|---|---|
| `banque.soldeDeDepart` | `500.0` | Solde offert à l'ouverture d'un compte (€). |
| `banque.prixCarte` | `10.0` | Prix d'une carte bancaire ou d'un remplacement (€). |
| `distributeur.retraitMaximum` | `1000.0` | Plafond par retrait (€). |
| `distributeur.billetsUniquement` | `true` | Retraits uniquement en billets (multiples de 5 €). |

Les comptes sont sauvegardés dans `<monde>/data/lapapeterie_banque.dat`.

## 🧩 API pour les autres mods

Toute la logique est exposée via `fr.lapapeterie.economie.bank.EconomyAPI` (côté serveur, montants en **centimes**) :

```java
// Solde et opérations
long solde = EconomyAPI.getBalance(uuid);
EconomyAPI.deposit(uuid, 1500, "Salaire");             // +15,00 €
EconomyAPI.openAccount(entrepriseId, "Entreprise X", 0);     // compte ouvert sans solde de départ (entreprises)
boolean ok = EconomyAPI.withdraw(uuid, 990, "Achat");   // -9,90 € si le solde suffit
EconomyAPI.forceWithdraw(uuid, 13500, "Amende");        // peut rendre le solde négatif
EconomyAPI.transfer(from, to, 2000, "Loyer");
EconomyAPI.renameAccount(uuid, "Jean Dupont");          // changement de nom du personnage
EconomyAPI.closeAccount(uuid);                          // identité révoquée : compte fermé

// Paiements d'un joueur
EconomyAPI.PaymentResult r = EconomyAPI.payByCard(serverPlayer, 4999, "Courses", code); // OK, NO_CARD, WRONG_PIN, CARD_BLOCKED, INSUFFICIENT_FUNDS
String texte = EconomyAPI.describe(r, serverPlayer);   // message prêt à afficher
EconomyAPI.PaymentResult r2 = EconomyAPI.payInCash(serverPlayer, 250); // monnaie rendue

// Liquide et affichage
long liquide = CashHelper.countCash(player);
CashHelper.giveCash(player, 12345, false);
String euros = MoneyFormat.format(123456);              // "1 234,56 €"
```

Pour compiler un autre mod contre celui-ci : lancer `./gradlew publishToMavenLocal` ici, puis dans l'autre projet :

```groovy
repositories { mavenLocal() }
dependencies { implementation fg.deobf("fr.lapapeterie:lapapeterie_economie:1.0.0") }
```

## 🛠️ Compiler depuis les sources

Prérequis : un JDK 17 ou plus récent (Gradle télécharge automatiquement un JDK 17 si besoin).

```bash
./gradlew build                 # → build/libs/lapapeterie_economie-<version>.jar (Forge)
./gradlew publishToMavenLocal   # nécessaire pour compiler « La Papeterie - Véhicules »
./gradlew runClient             # lancer un client de test
./gradlew -p fabric build       # → fabric/build/libs/lapapeterie_economie-fabric-<version>.jar (Fabric)
```

La version Fabric (`fabric/`) réutilise le code de `src/` : seuls l'enregistrement des objets, le réseau, la configuration et les événements sont propres à Fabric. L'API `EconomyAPI` est la même sur les deux loaders.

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

Mod développé par **Yahiito** pour la suite La Papeterie.

© Yahiito — Tous droits réservés.

> Les étagères n'ont pas de prix imprimés : le prix affiché est celui que le mod pose sur la réglette quand un article est rangé. Les étagères et la clé de gérant sont déclinées à chaque niveau, de Très basse à Réaliste.
>
> **Réaliste** : toutes les textures sont redessinées de zéro en 512 px (billets avec bande holographique, pièces bimétal en relief, carte à puce, distributeur, caisse, TPE, frigo vitré, gondoles, étal, caisse automatique, clé de gérant…), dans `lapapeterie_quality/realistic/`.

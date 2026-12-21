# La Papeterie - Quality of Life

Un seul mod pour **Minecraft 1.20.1 (Fabric)**, qui réunit cinq anciens mods La Papeterie : un seul projet, un seul jar.

| Module | Contenu | Version | Code et documentation |
|---|---|---|---|
| Multimédia and More | Téléphones, ordinateurs, télévisions, cinéma, métiers, compétences et sport | 1.1.0 | [`multimedia/`](multimedia/README.md) |
| PersoManager | Création du personnage, vêtements, armoire | 1.10.4 | [`persomanager/`](persomanager/README.md) |
| Économie | Euros, comptes et cartes bancaires, distributeurs | 1.6.5 | [`economie/`](economie/README.md) |
| Véhicules | Stations-service, radars, amendes, préfecture | 1.9.0 | [`vehicules/`](vehicules/README.md) |
| Temps | Durée des journées, saisons, météo, calendrier | 1.0.4 | [`temps/`](temps/README.md) |

## Les données du monde sont gardées

Chaque module garde ses blocs, ses objets, ses onglets, ses commandes, ses réglages et ses sauvegardes, avec les mêmes identifiants qu'avant. Un monde créé avec les mods séparés s'ouvre sans conversion. Les autres mods qui demandent Économie, Temps, MinePhone ou un autre des anciens mods trouvent Quality of Life à la place.

## Installation (joueurs et serveur, en même temps)

1. Faire une sauvegarde du monde.
2. Retirer du dossier `mods` les anciens jars Multimédia, PersoManager, Économie, Véhicules et Temps, et l'ancien jar Quality of Life.
3. Ajouter `lapapeterie_qualityoflife-fabric-<version>.jar`.

Il faut aussi : Fabric API, Trinkets et Immersive Vehicles (MTS). Le chat vocal (Simple Voice Chat) est facultatif. Il n'y a pas de version Forge.

## Compiler

JDK 17, puis `gradlew build`. Le jar est dans `build/libs/`. Deux choses ne sont pas dans Git :

- **Mods tiers :** Immersive Vehicles, chat vocal, player-animation-lib et Emotecraft, cherchés dans `../../Modpacks/Fabric/Client`. Autre dossier : `gradlew build -Ptiers=chemin`.
- **Voix de Lumi :** les 5 fichiers de `assets/multimedia/lumi/` (dans le jar publié), à mettre dans `lumi_assets/assets/multimedia/lumi/` à la racine du projet. La compilation s’arrête s’ils manquent. Attention : l’ancien dossier `lumi_assets` les rangeait sous `assets/minephone/`, ce qui ne marche plus.

## Publier une version

1. Augmenter `mod_version` dans `gradle.properties`, et la version du module modifié dans `src/main/resources/fabric.mod.json` (`lapapeterie:modules`) et dans le tableau ci-dessus.
2. `gradlew build`, puis `python tools/comparer.py nouveau.jar ancien.jar` : rien ne doit être perdu sans le vouloir.
3. Mettre à jour `JOURNAL.md`, pousser, et publier le jar.

## Anciens dépôts

L'historique d'avant la fusion et les dernières versions Forge restent consultables : [Multimédia](https://github.com/La-Papeterie/LaPapeterie-MultimediaAndMore), [PersoManager](https://github.com/La-Papeterie/LaPapeterie-PersoManager), [Économie](https://github.com/La-Papeterie/LaPapeterie-Economie), [Véhicules](https://github.com/La-Papeterie/LaPapeterie-Vehicules), [Temps](https://github.com/La-Papeterie/LaPapeterie-Temps).

# La Papeterie - Quality of Life

Un seul fichier à installer à la place de cinq mods La Papeterie, pour **Minecraft 1.20.1 (Fabric)**.

| Module | Contenu | Version incluse (1.0.0) |
|---|---|---|
| [Multimédia and More](https://github.com/La-Papeterie/LaPapeterie-MultimediaAndMore) | Téléphones, ordinateurs, télévisions, cinéma, métiers, compétences et sport | 1.1.0 |
| [PersoManager](https://github.com/La-Papeterie/LaPapeterie-PersoManager) | Création du personnage, vêtements, armoire | 1.10.4 |
| [Économie](https://github.com/La-Papeterie/LaPapeterie-Economie) | Euros, comptes et cartes bancaires, distributeurs | 1.6.5 |
| [Véhicules](https://github.com/La-Papeterie/LaPapeterie-Vehicules) | Stations-service, radars, amendes, préfecture | 1.9.0 |
| [Temps](https://github.com/La-Papeterie/LaPapeterie-Temps) | Durée des journées, saisons, météo, calendrier | 1.0.4 |

## Les données du monde sont gardées

Les cinq mods sont inclus tels quels. Chacun garde son nom, sa page, son identifiant, ses blocs, ses objets, ses réglages et ses sauvegardes. Un monde créé avec les mods séparés s'ouvre avec Quality of Life sans conversion.

## Installation (joueurs et serveur)

1. Faire une sauvegarde du monde.
2. Retirer du dossier `mods` les jars séparés de Multimédia, PersoManager, Économie, Véhicules et Temps.
3. Ajouter `lapapeterie_qualityoflife-fabric-<version>.jar`.

Il faut aussi, dans le dossier `mods` : Fabric API, Trinkets et Immersive Vehicles (MTS). S'il en manque un, le jeu refuse de démarrer et l'indique, au lieu de charger le monde avec des blocs en moins.

Il n'existe pas de version Forge, car Multimédia n'est plus disponible que sur Fabric.

## Modifier un module

Le code de chaque module reste dans son propre dépôt (liens ci-dessus). Pour livrer un changement :

1. Publier la nouvelle version du module dans son dépôt.
2. Ici, augmenter `version` dans `modules.json`, puis lancer `python tools/construire.py` (il faut `gh` connecté). Le script prend la dernière release Fabric de chaque module et vérifie son identifiant.
3. Mettre à jour ce README et `JOURNAL.md`, pousser, et publier le jar de `build/`.

# Journal des modifications - Quality of Life

Entrées les plus récentes en haut. Avant la fusion : voir le `JOURNAL.md` de chaque module.

## 22/12/2026 - PersoManager (Yahiito, avec Claude) : muscles, poitrine, fessiers et armures

- Une seule forme du corps (`BodyShape`), appliquée au moment où un membre est dessiné (`Morph`, mixin sur `ModelPart.render`) à toutes les couches : peau, vêtements, armure, ornements, enchantement. Les couches gardent donc leur écart. `Bust` et `BustLayer` sont supprimés.
- Muscles lus dans `Musculature.client`, zone par zone ; 0 partout = rendu de Minecraft, inchangé. Relief peint sur la peau par paliers d'un huitième. Fessiers complets pour les personnages féminins, légers pour les autres.
- Poitrine refaite en deux volumes doux, même réglage de taille ; aussi sur les PNJ. Cape et élytres reculent avec le dos et les fessiers. Culottes et slips couvrent le haut des cuisses, derrière.
- Armures au modèle spécial (rendu Fabric propre, GeckoLib) : volume réduit dessous.
- Prévu pour Sodium (mixin de priorité 500, donc avant le sien) et pour les emotes d'Emotecraft (pliage de bendy-lib repris dans `Bend`).
- Commun : trois lignes de plus dans l'accesswidener (faces des boîtes de modèle).
- Contrôle hors jeu : `persomanager/tools/apercu_corps` dessine le corps avec les mêmes calculs et compte ce qui traverse dans 8 poses. **Non testé en jeu** : ni les mixins, ni Sodium, Iris ou Emotecraft.
- Jupes, robes et bas de manteau suivent maintenant les cuisses (`Skirt`) en courant, accroupi, assis ou en nageant. Restent de petits bouts de cuisse visibles assis jambes écartées ou en pleine course, surtout avec un manteau court.

## 21/12/2026 - Version 2.0.1 (Yahiito, avec Claude) : une touche par action

- `J` et `K` servaient chacune à deux actions du mod, et aussi à MalisisDoors (verrouiller, toquer). Nouvelles touches par défaut : compétences `F9`, couvre-chef `F8`, régulateur `Fin`, limiteur `Début`, vitesse + et - `Inser` et `Suppr`.
- Commun : `TouchesParDefaut` fait passer une seule fois les joueurs déjà installés sur les nouvelles touches, seulement pour celles restées sur l'ancien réglage. Repère : `config/lapapeterie_qualityoflife_touches.txt`.
- PersoManager 1.10.5, Véhicules 1.9.1. Multimédia reste en 1.1.0, pour ne pas imposer une mise à jour de MineOS à tous les téléphones.
- Avant de choisir une touche : vérifier aussi celles d'Immersive Vehicles (`config/mtsconfigclient.json`), par exemple `G` pour les phares.
- Compilé et comparé à la 2.0.0 : rien de perdu. Non testé en jeu.

## 21/12/2026 - Documentation (Yahiito, avec Claude)

- README principal complet (contenu des cinq modules, touches, commandes, réglages, compilation). README des modules nettoyés : plus d'installation séparée ni de Forge, noms de commandes et de fichiers corrigés d'après le code (`/multimedia` au lieu de `/minephone`, `cinematv-common.properties`, `multimedia.dat`). Aucun changement de code.
- À savoir : les touches `J` et `K` servent chacune à deux actions par défaut (couvre-chef et régulateur, compétences et limiteur).

## 21/12/2026 - Version 2.0.0 (Yahiito, avec Claude) : vraie fusion

- Le code des cinq mods est réuni dans ce projet, un dossier par module, et compilé en un seul mod et un seul jar. La 1.0.0 emballait encore cinq jars.
- Base : Multimédia 1.1.0, PersoManager 1.10.4, Économie 1.6.5, Véhicules 1.9.0, Temps 1.0.4. Seul changement de code : la version affichée par MineOS et la table de DJ vient de `lapapeterie:modules` dans `fabric.mod.json`.
- Les anciens noms de mods sont déclarés dans `provides` : Casino, MTR et MineColonies les demandent.
- Fabric uniquement. Le code Économie et Véhicules est la version Fabric, qui était traduite depuis le code Forge à chaque compilation. Il se modifie maintenant directement.
- Vérifié avec `tools/comparer.py` : aucun fichier, identifiant ni mixin perdu par rapport aux cinq jars séparés.
- Non testé en jeu ni sur le serveur.
- Attention : retirer les anciens jars du dossier `mods`, et faire une sauvegarde du monde avant.

## 21/12/2026 - Version 1.0.0 (Yahiito, avec Claude)

- Un seul jar pour Multimédia 1.1.0, PersoManager 1.10.4, Économie 1.6.5, Véhicules 1.9.0 et Temps 1.0.4, inclus sans modification.
- Vérifié : les cinq jars inclus sont identiques à leurs releases, et Multimédia 1.1.0 garde tous les blocs et objets de la 1.0.25.
- Non testé en jeu ni sur le serveur.
- Attention : retirer les cinq jars séparés du dossier `mods`, et faire une sauvegarde du monde avant.

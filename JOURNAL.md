# Journal des modifications - Quality of Life

Entrées les plus récentes en haut. Avant la fusion : voir le `JOURNAL.md` de chaque module.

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

> Module de **[La Papeterie - Quality of Life](../README.md)**. Installation, touches, compilation et versions : voir le README principal.

# 🛋️ La Papeterie — Mobilier

**194 meubles, luminaires et objets, un catalogue à feuilleter et la peinture des murs.**

- **Meubles** : cuisine, salle de bain, chambre, salon, bureau, garage, entrée, jardin, enfants, luminaires, décoration. Chacun a son usage. Avec Diegesis, les rangements s'ouvrent à la main ; sans lui, par un menu.
- **Catalogue** : des pages qui se tournent et 16 pièces décorées. Ouvert depuis l'établi d'aménagement, il fabrique les meubles.
- **Peinture** : mélange à l'établi de peinture, pot, bac, rouleau. Accroupi, le rouleau enlève la peinture. Un bloc posé devant le mur ne gêne pas.
- **Lits et canapés** : nuit, sieste, et position allongée avec la touche « S'asseoir / s'allonger ».
- **Liens** : courant (MrCrayfish's Furniture Refurbished, Electricity), eau par tuyaux, Farmer's Delight, Croptopia, Immersive Vehicles.

## Pour les développeurs

- `tools/blender` : modèles et cuisson (`go.sh`) ; `tools/catalogue.py` et `catalogue2.py` : données, recettes, scènes ; `tools/decors.py` : pièces du catalogue.
- **Ne jamais changer** : l'espace de noms `lapapeterie_mobilier`, les noms des meubles, et la sauvegarde `lapapeterie_peinture`.
- `client/Remplace` affiche aussi les modèles Blender des autres modules (voir `tools/modeles/README.md`).

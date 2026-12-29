> Module de **[La Papeterie - Quality of Life](../README.md)**. Installation, touches, compilation et versions : voir le README principal.

# 🛋️ La Papeterie — Mobilier

**197 meubles, luminaires et objets, un jardin, un catalogue à feuilleter et la peinture des murs.**

- **Meubles** : cuisine, salle de bain, chambre, salon, bureau, garage, entrée, jardin, enfants, luminaires, décoration. Chacun a son usage. Avec Diegesis, les rangements s'ouvrent à la main ; sans lui, par un menu.
- **Catalogue** : des pages qui se tournent et 20 pièces décorées. Ouvert depuis l'établi d'aménagement, il fabrique les meubles.
- **Peinture** : mélange à l'établi de peinture, pot, bac, rouleau. Accroupi, le rouleau enlève la peinture. Un bloc posé devant le mur ne gêne pas.
- **Lits et canapés** : nuit, sieste, et position allongée avec la touche « S'asseoir / s'allonger ». Le **lit d'hôpital** soigne (voir Santé, module Multimédia).
- **Jardin** : clic avec une graine, un légume ou une fleur pour planter (3 places dans le bac, la jardinière et le grand pot, 1 dans le petit pot) ; clic pour récolter ; accroupi, main vide, pour arracher. Les fleurs se plantent aussi en pleine terre et dans le pot en terre cuite du jeu.
- **Arrosoir** (4 L) : clic sur un robinet, un chaudron ou un point d'eau pour le remplir, clic sur une plante ou un champ pour arroser, accroupi pour le poser. La pluie arrose aussi.
- **Poubelle à pédale** : posée dehors, elle se remplit et entre dans les tournées des éboueurs (voir MineTravail, module Multimédia).
- **Borne d'accueil** : clic droit pour revoir la cinématique, sous-titrée ; un administrateur y règle aussi la zone.
- **Liens** : courant (module Electricity), eau (Flowcraft), Farmer's Delight, Croptopia, Immersive Vehicles.

## Pour les développeurs

- `tools/blender` : modèles et cuisson (`go.sh`) ; `tools/catalogue.py` et `catalogue2.py` : données, recettes, scènes ; `tools/decors.py` : pièces du catalogue.
- Rayons Multimédia et Bricolage : `tools/articles.py` (objets des autres modules et de Flowcraft, coût lu dans leur recette ; le relancer quand une recette change), dessinés par `client/ArticleVue`.
- Jardin : `tools/plantes.py` (ce qui se plante, couleurs), `tools/blender/plantes.py` (modèles par famille), `Culture` (règles), `client/PlantesVue` (dans le maillage du tronçon ; demande Indium avec Sodium). L'identifiant d'une plante est celui de l'objet récolté.
- Arrosoir : le serveur mène le geste (`Arrosoir.avance`), `client/ArrosoirVue` le montre. L'eau est dans `BlockEntityTag.Litres`, la même clé posé ou en main.
- Un bac ou une jardinière sans donnée `Humide` date d'avant : il reçoit ses anciennes plantes (`MeubleEntity.garni`).
- Cinématique d'accueil : `Accueil` (borne, zone), `client/AccueilVue` (déclenchement, réglage), `client/Cinematique` (chapitres). Narration découpée et mélangée à la musique par `tools/accueil/voix.py`, à la racine (voix de synthèse, une phrase par chapitre) : les durées des chapitres doivent être les mêmes des deux côtés. Sous-titres : `PAROLES` et `VOIX`, à changer avec la narration.
- **Ne jamais changer** : l'espace de noms `lapapeterie_mobilier`, les noms des meubles, et la sauvegarde `lapapeterie_peinture`.
- `client/Remplace` affiche aussi les modèles Blender des autres modules (voir `tools/modeles/README.md`).

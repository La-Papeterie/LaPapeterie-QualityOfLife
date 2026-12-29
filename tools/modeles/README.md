# Modèles Blender des modules

Tous les modèles de `multimedia`, `economie`, `vehicules` et `persomanager` viennent d'ici (les meubles, eux, de `mobilier/tools`).

- `images.py` : écrans, affiches, étiquettes et textures des blocs pleins (Python + Pillow).
- `communs.py` : matières et outils ; `ecrans`, `club`, `bar`, `cinema`, `objets`, `sport` (multimedia), `magasin` (economie), `routes` et `cles` (vehicules), `dressing` (persomanager).
- `cuire.sh <module> <script> [--vite] [noms...]` : cuit dans Blender. Sorties : `assets/<module>/meshes/*.mesh` et `textures/block/b3d/*.png` ; aperçus dans `<module>/build/apercus`.
- `index.py` : à lancer après chaque cuisson. Écrit `meshes/index.json` et signale les modèles sans maillage ou d'une autre taille que l'ancien.

En jeu, `Remplace` (module mobilier) met ces formes à la place des anciennes. **Les fichiers JSON d'origine restent nécessaires** : pose en main, variantes, particules. Les groupes `m_…` sont les pièces mobiles dessinées par les moteurs (lyre, boule, caméra, sac de frappe, pompe…).

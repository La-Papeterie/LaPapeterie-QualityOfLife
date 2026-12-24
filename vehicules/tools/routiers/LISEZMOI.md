# Clio, motos, scooter et vélos

Il faut Blender 5 et Python avec Pillow. Tout se lance depuis `vehicules/`.

1. `blender -b --factory-startup -P tools/routiers/voitures.py -- clio3` (ou `motos.py -- velo_ville`) : modèle, une texture par couleur, icônes, aperçus dans `build/apercus`. `--vite` pour un essai. `bash tools/routiers/apercu.sh clio3` fait une planche.
2. `python tools/routiers/pack_routiers.py` : définitions MTS, écrans, rétroviseurs, cotes de la pose du pilote, images allégées.

- `coque.py` : une carrosserie est une surface lisse découpée au trait. `c` : contour vu de côté (z, y) ; `f`, `d` : de face, de dos (x, y) ; `sf`, `sd` : déroulé depuis le milieu.
- `voitures.py` : un dictionnaire par Clio, en mètres, agrandi de `S` = 1,2 comme dans les autres packs. `cotes/` garde les pivots pour l'étape 2.
- `motos.py` : `COTES` est la seule source des pivots, de la selle, des pédales et des poignées, pour le modèle comme pour le jeu.
- Repère : x à gauche, y en haut, z vers l'avant, essieu arrière à z = 0.

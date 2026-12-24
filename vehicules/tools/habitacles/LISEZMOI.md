# Écrans et rétroviseurs des véhicules

Fabrique `assets/lapapeterie_vehicules/habitacles.json` : où est l'écran central et où sont les glaces sur chaque modèle des packs MTS.

À relancer quand un pack change ou qu'un véhicule est ajouté. Il faut Blender 5 et Python avec numpy et Pillow. Travailler dans un dossier à part : les modèles des packs y sont copiés et ne vont pas dans le dépôt.

1. `python extrait.py pack1.jar pack2.jar .` : modèles, textures et sièges, dans `vehicules.json`.
2. `blender -b -P rendu.py -- . 0 1 vue` puis `python planche.py vue 0 9 3` : ce que voit le conducteur.
3. `notes.txt` : l'écran de chaque véhicule, en pixels sur la planche. `g` : face plate visée ; `p` : quatre coins ; `c` : pas d'écran, tablette au milieu de la planche de bord.
4. `bash pose.sh`, puis `bash zoom.sh` et `notes_zoom.txt` pour les coins précis. `cameras/` (à copier à côté, `fige_*.json`) garde les caméras de ces gros plans : ne pas les refaire sans refaire les notes.
5. `bash retro.sh` : glaces trouvées toutes seules. `pare_brise.py` : rétroviseur intérieur pour les voitures qui n'en ont pas.
6. `python arriere.py`, puis `python donnees.py <habitacles.json>`.

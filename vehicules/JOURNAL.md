# Journal des modifications - LaPapeterie-Vehicules-main

> Historique d'avant la fusion. Les nouvelles entrées vont dans le `JOURNAL.md` principal.

Entrées les plus récentes en haut. Voir `CLAUDE.md` : lire après chaque pull, compléter après chaque push.

## 21/12/2026 - documentation - Yahiito

- Sur Fabric, Véhicules (1.9.0) est livré dans La Papeterie - Quality of Life : ne pas installer les deux jars ensemble. MTS reste à part, la version Forge reste séparée.
- README mis à jour ; aucun changement de code ni de version.

## 20/12/2026 - 1.9.0 - Yahiito

- Les quatre radars s'orientent au pas de 22,5° (propriété angle ; les radars déjà posés gardent leur orientation).
- Faisceau, photo et écran pédagogique suivent le même angle ; la zone de collision ne tourne que par quarts de tour.
- Packs : modèles tournés *_a1, _a2, _a3 à côté du modèle de base.
- Non testé en jeu.

## 20/12/2026 - 1.8.0 - Yahiito

- Nouveaux blocs : radar_tourelle, radar_double (2 blocs de haut, même fonctionnement que radar_fixe) et radar_pedagogique (affiche la vitesse, pas d'amende).
- radar_fixe : cadre hachuré jaune et noir.
- Non testé en jeu (pose des radars de 2 blocs et affichage pédagogique en particulier).

## 20/12/2026 - 1.7.1 - Yahiito

- Pompe : montant et litres bien allumés aussi au repos.
- Non testé en jeu.

## 20/12/2026 - 1.7.0 - Yahiito

- Pompe entièrement dessinée par le code, teintée à la couleur du totem (rouge sans totem) ; pistolets B7, E10, E5, E85 et prise électrique ; lecteur de carte à droite du prix.
- Aucun carburant ni prix modifié : le pistolet E5 sert le SP98.
- Radar : modèle radar_fixe_cabine (textures radar_gris, sombre, vitre, flash, pied).
- Non testé en jeu (aperçu hors jeu seulement).
- Packs : les anciens modèles pompe_a_essence et radar_fixe ne sont plus affichés sur le bloc posé.

## 20/12/2026 - 1.6.0 - Yahiito

- Totem et façade de pompe redessinés en détail (TotemArt, PumpArt, Canvas) ; corrige la 5e ligne de prix de la pompe cachée par les pistolets.
- radar_fixe et borne_prefecture : noOcclusion + rendu cutout, pour les modèles 3D du pack (hitbox inchangée).
- Non testé en jeu : rendu vérifié hors jeu seulement (aperçu 2D), ni Forge ni Fabric lancés.
- Packs : la façade de la pompe doit rester à z=4px (face nord), sinon écran et pistolets flottent.

## Reprise du journal (historique récent tiré de git)

- 15/12/2026 - Yahiito : Vehicules 1.5.4 : textures 64x64 seulement, les autres définitions passent par les packs La Papeterie
- 15/12/2026 - Yahiito : README : corrige la mention des anciens mods
- 14/12/2026 - Yahiito : README : l'intégration téléphone citée reste MinePhone
- 14/12/2026 - Yahiito : README : MinePhone et CinemaTV réunis dans Multimédia and More
- 09/12/2026 - Bready214 : Version 1.5.3 : les pompes se relient au totem le plus proche du réseau
- 09/12/2026 - Bready : Version 1.5.2 : - Icônes d'items plafonnées à 128x128
- 08/12/2026 - Bready : Version 1.5.1 : panneau de prix, plus de blocage serveur au chargement du chunk
- 08/12/2026 - Yahiito : Version 1.5.0 : régulateur, limiteur et autoradio Bluetooth
- 08/12/2026 - Yahiito : Pompe : lecture du totem au premier tick, plus au chargement du chunk
- 08/12/2026 - Yahiito : Régulateur / limiteur de vitesse et autoradio Bluetooth MinePhone

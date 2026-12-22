# Visages en images

Dessine les visages de PersoManager sans lancer Minecraft, avec le vrai code du mod.

    ./gradlew compileJava
    sh persomanager/tools/apercu_visages/lancer.sh

Images dans `build/apercu/visages` : `personnages.png` (de près et de loin), `choix.png` (chaque choix et réglage extrême), `profils.png` (oreilles et barbes de côté), `distances.png` (chaque version réduite, de la plus simple à la plus fine). Le temps de dessin d'une texture complète est affiché pour les deux finesses.

Ajouter un choix : l'ajouter **à la fin** de sa liste (`FaceBuilder`), augmenter le compte dans `CharacterData`, le dessiner dans `FaceHD`. Ne jamais changer l'ordre : les personnages enregistrent le numéro.

# Aperçu des écrans de PersoManager

`sh lancer.sh` (après `./gradlew compileJava`) dessine les vrais écrans (création, modification, armoire, boutique) dans `build/apercu/ecrans`, sans lancer Minecraft.
La mise en page, les couleurs, les textes et les cadres viennent du code du mod ; seuls l'affichage, le personnage et quelques classes du jeu sont remplacés.
Limites : les vêtements en 3D ne sont pas dessinés sur le personnage, et la police est rendue par Java (largeurs très proches de celles du jeu, pas identiques).

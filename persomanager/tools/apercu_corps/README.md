# Aperçu du corps

Dessine le corps à 0, 50 et 100 % de muscles (homme et femme, sous-vêtements, vêtements, armure ; cols, capuches et ceintures non dessinés), une jupe en mouvement, et compte ce qui traverse, sans lancer Minecraft. Depuis ce dossier :

```
C=../../src/main/java/com/persomanager/client
javac -encoding UTF-8 -d ../../../build/apercu/classes $C/BodyMesh.java $C/BodyPaint.java $C/BodyShape.java $C/Skirt.java com/persomanager/client/ApercuCorps.java
java -cp ../../../build/apercu/classes com.persomanager.client.ApercuCorps <jar de Minecraft> ../../src/main/resources/assets/persomanager/textures/clothing ../../../build/apercu
```

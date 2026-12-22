#!/bin/sh
# Vrais écrans de PersoManager en images, sans lancer Minecraft (dans build/apercu/ecrans). Compiler le mod avant (./gradlew compileJava).
cd "$(dirname "$0")" || exit 1
sh ../apercu_cheveux/lancer.sh rien > /dev/null 2>&1 # classes communes et liste des bibliothèques
R=../../..; O=$R/build/apercu; T=$O/ecrans_src; K=$O/ecrans_classes
rm -rf "$O/ecrans_src" "$O/ecrans_classes"; mkdir -p "$T" "$K"
# HudDraw du mod, dont les triangles partent dans l'image au lieu de la carte graphique
sed -e '/^import com.mojang/d' -e '/RenderSystem\./d' -e '/BufferBuilder buf;/d' -e '/buf = Tesselator/d' -e '/buf\.begin(/d' -e '/Tesselator.getInstance().end/d' \
    -e 's|buf\.vertex(.*|com.persomanager.client.ApercuEcrans.v(mat, x, y, c);|' $R/multimedia/src/main/java/com/minephone/skills/client/HudDraw.java > "$T/HudDraw.java"
sed "/RenderSystem\./d" ../../src/main/java/com/persomanager/client/Ui.java > "$T/Ui.java"
M=$(find $R/.gradle -name "trinkets-3.7.2.jar" | head -1)
sed "s|^\"|\"$K;$M;../../src/main/resources;|" $O/cheveux_cp.txt > $O/ecrans_cp.txt
javac -nowarn -proc:none -encoding UTF-8 -d "$K" @$O/ecrans_cp.txt "$T/HudDraw.java" "$T/Ui.java" $(find com net dev -name "*.java") 2>&1 | grep -v "^Note\|warning\|sun.misc\|\^" | head -30
java -Dstdout.encoding=UTF-8 @$O/ecrans_cp.txt com.persomanager.client.ApercuEcrans ../../src/main/resources/assets "$O/ecrans"

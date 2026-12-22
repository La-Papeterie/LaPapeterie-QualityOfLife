#!/bin/sh
# Visages de PersoManager en images, sans lancer Minecraft (dans build/apercu/visages). Compiler le mod avant (./gradlew compileJava).
cd "$(dirname "$0")" || exit 1
sh ../apercu_cheveux/lancer.sh rien > /dev/null 2>&1 # classes communes et liste des bibliothèques
O=../../../build/apercu; K=$O/visages_classes; mkdir -p "$K"
sed "s|^\"|\"$K;|" $O/cheveux_cp.txt > $O/visages_cp.txt
javac -nowarn -proc:none -encoding UTF-8 -d "$K" @$O/visages_cp.txt com/persomanager/client/ApercuVisages.java 2>&1 | grep -v "^Note" | head -20
java -Dstdout.encoding=UTF-8 @$O/visages_cp.txt com.persomanager.client.ApercuVisages ../../src/main/resources/assets "$O/visages"

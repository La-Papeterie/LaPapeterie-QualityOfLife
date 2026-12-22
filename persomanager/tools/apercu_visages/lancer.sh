#!/bin/sh
# Visages de PersoManager en images, sans lancer Minecraft (dans build/apercu/visages). Compiler le mod avant (./gradlew compileJava).
# Argument facultatif : un dossier de classes à essayer à la place (ancienne version), images dans build/apercu/anciens_visages.
cd "$(dirname "$0")" || exit 1
sh ../apercu_cheveux/lancer.sh rien > /dev/null 2>&1 # classes communes et liste des bibliothèques
O=../../../build/apercu; K=$O/visages_classes; mkdir -p "$K"
sed "s|^\"|\"${1:+$1;}$K;|" $O/cheveux_cp.txt > $O/visages_cp.txt
javac -nowarn -proc:none -encoding UTF-8 -d "$K" @$O/visages_cp.txt com/persomanager/client/ApercuVisages.java 2>&1 | grep -v "^Note" | head -20
D=visages; [ -n "$1" ] && D=anciens_visages
java -Dstdout.encoding=UTF-8 @$O/visages_cp.txt com.persomanager.client.ApercuVisages ../../src/main/resources/assets "$O/$D"

#!/bin/sh
# Images et mesure des coiffures, sans lancer Minecraft. Compiler le mod avant (./gradlew compileJava).
# Arguments : ce qu'il faut dessiner (tout, scenes, temps), puis un dossier de classes à essayer à la place (ancienne version).
cd "$(dirname "$0")" || exit 1
R=../../..; O=$R/build/apercu; K=$O/cheveux_classes
mkdir -p "$K"
C="$R/build/classes/java/main;"
J=$(find $R/.gradle/loom-cache \( -name "minecraft-merged-*.jar" -o -path "*fabric*" -name "fabric-*.jar" \) ! -name "*sources*" | tr "\n" ";")
L=$(find ~/.gradle/caches/modules-2/files-2.1 \( -path "*org.joml*" -o -path "*com.mojang*" -o -path "*com.google.guava*" -o -path "*it.unimi.dsi*" -o -path "*org.slf4j*" -o -path "*org.apache.logging*" -o -path "*org.apache.commons*" -o -path "*com.google.code.gson*" -o -path "*org.lwjgl*/3.3.1/*" -o -path "*io.netty*" -o -path "*sponge-mixin*" -o -path "*net.fabricmc/fabric-loader*" -o -path "*commons-io*" -o -path "*com.ibm.icu*" \) -name "*.jar" ! -name "*sources*" ! -path "*datafixerupper/[4578]*" ! -path "*datafixerupper/6.0.[0-7]/*" | sed 's|^/\([a-z]\)/|\1:/|' | tr '\n' ';')
printf -- '-cp\n"%s"\n' "${2:+$2;}$K;$C$J$L" | sed 's|\\|/|g' > $O/cheveux_cp.txt
[ "$K/fait" -nt com/persomanager/client/ApercuCheveux.java ] || { javac -nowarn -proc:none -encoding UTF-8 -d "$K" @$O/cheveux_cp.txt com/persomanager/client/ApercuCheveux.java 2>&1 | grep -v "^Note" | head -30; touch "$K/fait"; }
java -Dstdout.encoding=UTF-8 @$O/cheveux_cp.txt com.persomanager.client.ApercuCheveux ../../src/main/resources/assets "$O/${2:+ancien_}cheveux" "${1:-tout}"

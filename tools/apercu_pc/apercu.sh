#!/bin/bash
# Aperçu des logiciels de l'ordinateur, après ./gradlew compileJava processResources. Usage : apercu.sh dossier LxH nom=page:clics…
cd "$(dirname "$0")/../.."
J="/c/Program Files/Eclipse Adoptium/jdk-21.0.13.10002-hotspot/bin"
CP="build/classes/java/main;build/resources/main;$(ls .gradle/loom-cache/minecraftMaven/net/minecraft/*/*/*.jar | head -1);$(find "$HOME/.gradle/caches/modules-2" -name 'fastutil-8.5*.jar' -o -name 'slf4j-api-2*.jar' -o -name 'datafixerupper-*.jar' -o -name 'guava-3*.jar' -o -name 'gson-2*.jar' -o -name 'joml-1*.jar' -o -name 'logging-1*.jar' -o -name 'commons-lang3-3*.jar' -o -name 'netty-buffer-4*.jar' -o -name 'netty-common-4*.jar' -o -name 'lwjgl-3*.jar' -o -name 'lwjgl-stb-3*.jar' | grep -v sources | xargs -I{} cygpath -w {} | tr '\n' ';')"
# Fabric : seulement pour que les classes clientes se chargent
CP="$CP;$(find .gradle/loom-cache/remapped_mods -name '*.jar' | grep -v sources | tr '\n' ';')$(find "$HOME/.gradle/caches" -name 'fabric-loader-0*.jar' -o -name 'authlib-*.jar' -o -name 'commons-io-2*.jar' -o -name 'brigadier-1*.jar' -o -name 'sponge-mixin-*.jar' -o -name 'mixinextras-fabric-*.jar' | grep -v sources | xargs -I{} cygpath -w {} | tr '\n' ';')"
D="${TMPDIR:-/tmp}/apercu_pc"; mkdir -p "$D"
[ -n "$JAVA_SEUL" ] || "$J/javac" -encoding UTF-8 -proc:none -nowarn -cp "$(cygpath -w "$D");$CP" -d "$(cygpath -w "$D")" tools/apercu_pc/Apercu.java $(find tools/apercu_pc/faux -name "*.java") 2>&1 | grep -A2 error
"$J/java" -Djava.awt.headless=true -cp "$(cygpath -w "$D");$CP" Apercu "$@"

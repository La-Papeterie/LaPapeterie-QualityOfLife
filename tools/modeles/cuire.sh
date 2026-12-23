#!/bin/bash
# cuire.sh <module> <script> [--vite] [noms...] : cuit une famille de modèles, en trois Blender à la fois. Modules : multimedia, economie, vehicules, persomanager.
D="$(cd "$(dirname "$0")" && pwd)"; M=$1; S=$2; shift 2
declare -A NS=([multimedia]=multimedia [economie]=lapapeterie_economie [vehicules]=lapapeterie_vehicules [persomanager]=persomanager)
cd "$D/../../$M" || exit 1
W=$(cygpath -m "$D")
export MODELES_ASSETS="src/main/resources/assets/${NS[$M]}/" MODELES_TEX=b3d/ MODELES_SCRIPTS="$W/communs.py;$W/$S.py"
for k in 0 1 2; do
  MODELES_PART=$k/3 "/c/Program Files/Blender Foundation/Blender 5.3/blender.exe" -b --factory-startup -P ../mobilier/tools/blender/modeles.py -- "$@" 2>&1 | grep "^==\|Error\|line [0-9]" | grep -v HIPEW &
done
wait; echo fini

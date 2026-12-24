#!/bin/bash
# go.sh [--vite] [nom...] : cuit les meubles, en trois Blender à la fois. À lancer depuis n'importe où.
cd "$(dirname "$0")/../.."
B="/c/Program Files/Blender Foundation/Blender 5.3/blender.exe"
V=""; [ "$1" = --vite ] && { V=--vite; shift; }
N=("$@"); [ $# -eq 0 ] && N=($(grep -o -E "^(asset|PL)\('[a-z_0-9]*'" tools/blender/meubles.py tools/blender/meubles2.py tools/blender/plantes.py -h | cut -d"'" -f2) fauteuil_scandi scandi_gauche scandi_droite scandi_milieu jardin_fauteuil jardin_gauche jardin_droite jardin_milieu)
for k in 0 1 2; do
  L=(); for i in "${!N[@]}"; do [ $((i % 3)) = $k ] && L+=("${N[$i]}"); done
  [ ${#L[@]} -gt 0 ] && "$B" -b --factory-startup -P tools/blender/modeles.py -- "${L[@]}" $V 2>&1 | grep "^==\|Error\|line [0-9]" &
done
wait; echo fini

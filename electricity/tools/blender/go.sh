#!/bin/bash
# go.sh [--vite] : tous les modèles, en trois Blender à la fois. go.sh [--vite] nom... : seulement ceux-là. À lancer depuis electricity/.
cd "$(dirname "$0")/../.."
B="/c/Program Files/Blender Foundation/Blender 5.3/blender.exe"
V=""; [ "$1" = --vite ] && { V=--vite; shift; }
run() { "$B" -b --factory-startup -P tools/blender/modeles.py -- "$@" $V 2>&1 | grep "^==\|Error\|line [0-9]" ; }
if [ $# -gt 0 ]; then run "$@"; exit; fi
run ceiling_light ceiling_spot track_spots pendant_dome pendant_globe chandelier led_bar cables cable_1_5 cable_2_5 cable_6 cable_25 &
run wall_cylinder wall_globe wall_lantern floor_lamp desk_lamp outlet switch_single switch_double electric_panel shutter_switch shutter_switch_smart outlet_smart roller_shutter water_meter &
run solar_panel battery dynamo electric_furnace led_bulb halogen_bulb_warm halogen_bulb_cool multimeter tool_case &
wait

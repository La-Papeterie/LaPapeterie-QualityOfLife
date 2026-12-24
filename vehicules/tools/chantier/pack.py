"""Définitions MTS du pack « lapapeterie_engins ». Depuis vehicules/ : python tools/chantier/pack.py. Pivots : mêmes cotes que engins.py."""
import json, os
R = 'src/main/resources/assets/'
P = 'lapapeterie_engins'
AY, AZ, X = 1.55, .75, -.25
BZ, CZ = AZ + 4.3, AZ + 6.6
CHY, CHZ = 1.08, -2.0


def ecrit(chemin, d):
    p = R + chemin
    os.makedirs(os.path.dirname(p), exist_ok=True)
    with open(p, 'w', encoding='utf8', newline='\n') as f:
        json.dump(d, f, ensure_ascii=False, indent=1)
        f.write('\n')


def rot(v, c, axe):
    return {"animationType": "rotation", "variable": v, "centerPoint": list(c), "axis": list(axe)}


def tra(v, axe, **k):
    return {"animationType": "translation", "variable": v, "axis": list(axe), **k}


def vis(v, a, b):
    return {"animationType": "visibility", "variable": v, "clampMin": a, "clampMax": b}


def obj(n, anims, apres=None):
    return {"objectName": n, **({"applyAfter": apres} if apres else {}), "animations": anims}


def u(P0, Q0):
    n = ((Q0[0] - P0[0]) ** 2 + (Q0[1] - P0[1]) ** 2) ** .5
    return [0, round((Q0[0] - P0[0]) / n, 6), round((Q0[1] - P0[1]) / n, 6)]


def boites(l, types, apres=None, **k):
    return {**({"applyAfter": apres} if apres else {}), "collisionTypes": types, "collisions": [{"pos": [x, y, z], "width": w, "height": h} for x, y, z, w, h in l], **k}


TOUT = ["block", "entity", "click", "attack", "vehicle"]
CORPS = ["entity", "click", "attack"]


def objet(dossier, nom, d):
    ecrit(f'{P}/jsondefs/{dossier}/{nom}.json', d)
    ecrit(f'mts/models/item/{P}.{nom}.json', {"parent": "mts:item/basic", "textures": {"layer0": f"{P}:item/{dossier}/{nom}"}})


def defs(nom, desc=''):
    return [{"subName": "", "name": nom, "description": desc, "extraMaterialLists": [[]]}]


ecrit(P + '/packdefinition.json', {"packID": P, "packName": "La Papeterie - Véhicules", "packItem": "pelleteuse", "fileStructure": 1})

# ------------------------------------------------------------------ pièces
AUDIO = lambda n, v, a, **k: {"name": n, "activeAnimations": [vis(v, a, a)], **k}
objet('parts/engines', 'moteur_engin', {
    "generic": {"type": "engine_engin"},
    "engine": {"type": "normal", "starterPower": 12, "shiftSpeed": 5, "clutchTime": 5, "revResistance": 14, "maxRPM": 2600, "maxSafeRPM": 2200, "idleRPM": 750, "startRPM": 500, "stallRPM": 300,
               "engineWinddownRate": 25, "heatingCoefficient": .6, "coolingCoefficient": 1.3, "engineWearFactor": .3, "fuelConsumption": 8.0, "gearRatios": [-1.6, 0.0, 1.6], "fuelType": "diesel"},
    "definitions": defs("Moteur diesel d'engin"),
    "rendering": {"sounds": [
        AUDIO("gvp:man_i6_start", "engine_running", 1), 
        {"name": "gvp:man_i6_idle", "activeAnimations": [vis("engine_running", 1, 1)], "looping": True, "pitchAnimations": [tra("engine_rpm_percent_safe", [0, 1.2, 0], offset=.55)], "volumeAnimations": [tra("engine_rpm_percent_safe", [0, .5, 0], offset=.5)]}],
        "modelType": "obj"},
    "general": {"health": 200, "materialLists": [["minecraft:iron_block:0:3", "minecraft:piston:0:4", "minecraft:redstone:0:8"]]}})
objet('parts/ground', 'chenille_pelleteuse', {
    "generic": {"type": "ground_chenille"},
    "ground": {"isTread": True, "width": .55, "height": .8, "climbHeight": 1.25, "motiveFriction": 1.6, "lateralFriction": 1.6, "spacing": .19, "frictionModifiers": {"snow": -.1, "ice": -.2}},
    "definitions": defs("Chenille de pelleteuse"), "rendering": {"modelType": "obj"},
    "general": {"health": 400, "materialLists": [["minecraft:iron_ingot:0:16", "minecraft:chain:0:4"]]}})
objet('parts/ground', 'roue_benne', {
    "generic": {"type": "ground_benne", "movementAnimations": [rot("ground_rotation", (0, 0, 0), (1, 0, 0))]},
    "ground": {"isWheel": True, "width": .5, "height": 1.0, "climbHeight": 1.5, "motiveFriction": .9, "lateralFriction": .8, "wetFrictionPenalty": -.1, "frictionModifiers": {"snow": -.2, "ice": -.2}},
    "definitions": defs("Roues jumelées de semi-remorque"), "rendering": {"modelType": "obj"},
    "general": {"health": 100, "materialLists": [["minecraft:iron_ingot:0:4", "minecraft:dried_kelp:0:8"]]}})

# ------------------------------------------------------------------ pelleteuse
V = [((AY - .4, AZ + .6), (AY + .5, AZ + 1.9), 'tourelle'), ((AY + .95, AZ + 2), (AY + .35, BZ - .45), 'fleche'), ((AY + .32, BZ + .25), (AY + .3, CZ - .05), 'bras')]
anims = [obj('chassis', []),
         obj('g_avant', [rot('ground_rotation_1', (0, .42, 1.45), (.468, 0, 0))]), obj('g_arriere', [rot('ground_rotation_1', (0, .42, -1.45), (.468, 0, 0))]),
         obj('tourelle', [rot('vue_tourelle', (0, 0, 0), (0, 1, 0))])]
for n in ('phares', 'gyrophare', 'window_cabine'):
    anims.append(obj(n, [], 'tourelle'))
anims += [obj('fleche', [rot('vue_fleche', (0, AY, AZ), (-1, 0, 0))], 'tourelle'), obj('bras', [rot('vue_bras', (0, AY, BZ), (-1, 0, 0))], 'fleche'), obj('godet', [rot('vue_godet', (0, AY, CZ), (-1, 0, 0))], 'bras')]
for i, (p, q, sur) in enumerate(V):
    k = f'v{i + 1}'
    anims += [obj(k + '_corps', [rot(f'vue_{k}_angle', (0, *p), (-1, 0, 0))], sur), obj(k + '_tige', [tra(f'vue_{k}_sortie', u(p, q))], k + '_corps')]
for i in range(4):
    anims.append(obj(f'terre_{i}', [vis('vrac_total', 1, 99), vis('vrac_aspect', i, i), {"animationType": "scaling", "variable": "vrac_total", "centerPoint": [0, AY + .5, 0], "axis": [0, .125, 0]}], 'godet'))
chenille = lambda s: {"pos": [s * 1.09, .4, -1.2], "maxValue": 1.0, "extraCollisionBoxOffset": 2.4, "defaultPart": P + ":chenille_pelleteuse", "types": ["ground_chenille"], "turnsWithSteer": True, "treadPath": ["g_avant", "g_arriere"], **({"isMirrored": True} if s < 0 else {})}
objet('vehicles/engins', 'pelleteuse', {
    "motorized": {"hasSkidSteer": True, "hasRunningLights": True, "hasHeadlights": True, "emptyMass": 9000, "fuelCapacity": 20000, "defaultFuelQty": 10000, "batteryCapacity": 14, "axleRatio": 3.0, "brakingFactor": 6.0,
                  "overSteer": 1.0, "dragCoefficient": 2.0, "climbSpeed": .1, "steeringForceIgnoresSpeed": True, "steeringForceFactor": 1.0, "litVariable": "running_light", "panel": "mts:default_car"},
    "parts": [  # linkedParts : le moteur entraîne les 3e et 4e pièces, les chenilles ; sans cela l'engin n'avance pas
        {"pos": [0, 1.2, -.8], "maxValue": 100, "defaultPart": P + ":moteur_engin", "types": ["engine_engin"], "applyAfter": "tourelle", "linkedParts": [3, 4]},
        {"pos": [.71, 1.52, .04], "isController": True, "isPermanent": True, "defaultPart": "mts:invisible_seat", "types": ["seat"], "applyAfter": "tourelle", "dismountPos": [2.0, .5, .3]},
        chenille(1), chenille(-1)],
    "collisionGroups": [
        # Le bas ne heurte pas les blocs : ce sont les chenilles qui franchissent les marches.
        boites([(x, 1.35, z, 1.0, .5) for x in (-.6, .6) for z in (-.7, .3)], TOUT),
        boites([(x, .6, z, 1.0, .8) for x in (-.75, .75) for z in (-1.1, 0, 1.1)], CORPS),
        boites([(x, 1.5, z, 1.0, .8) for x in (-.7, .2) for z in (-1.5, -.75)] + [(.71, 1.45, .3, .95, .5), (.71, 2.72, .3, .95, .12), (-.9, 1.4, .3, .6, .6)], CORPS, 'tourelle', animations=[])],
    "definitions": defs("Pelleteuse", "Creuse la terre, le sable, le gravier et l'argile. Commandes : pavé numérique."),
    "rendering": {"animatedObjects": anims,
                  "lightObjects": [{"objectName": "phares", "emissive": True, "color": "FFF4DC", "brightnessAnimations": [tra("headlight", [0, 1, 0])], "blendableComponents": [{"pos": [x, 2.82, .90], "axis": [0, -.35, 1], "flareWidth": .5, "flareHeight": .5, "beamDiameter": 6, "beamLength": 14} for x in (.43, .99)]},
                                   {"objectName": "gyrophare", "emissive": True, "color": "FF8A00", "brightnessAnimations": [vis("engine_running_1", 1, 1), tra("0_10_10_cycle", [0, 1, 0])]}],
                  "sounds": [{"name": "mts:backup_beeper", "looping": True, "activeAnimations": [vis("engine_reversed_1", 1, 1), vis("engine_running_1", 1, 1)], "volumeAnimations": [tra("engine_running_1", [0, .5, 0])]}], "modelType": "obj"},
    "general": {"description": "Pelleteuse à chenilles", "health": 1500, "materialLists": [["minecraft:iron_block:0:24", "minecraft:piston:0:8", "minecraft:glass_pane:0:8", "minecraft:yellow_dye:0:8"]]}})

# ------------------------------------------------------------------ semi-remorque benne
FEU = lambda n, c, a: {"objectName": n, "emissive": True, "color": c, "brightnessAnimations": a}
roue = lambda s, z: {"pos": [s * .86, 0, z], "rot": [0, 0 if s > 0 else 180, 0], "maxValue": 1.2, "defaultPart": P + ":roue_benne", "types": ["ground_benne"], **({"isMirrored": True} if s < 0 else {})}
anims = [obj('chassis', []), obj('bequilles', [tra('!connection_1_1_connected', [0, -.0, 0]), tra('connection_1_1_connected', [0, .42, 0], duration=30)]),
         obj('benne', [rot('vue_levee', (0, CHY, CHZ), (-1, 0, 0))]), obj('hayon', [rot('vue_hayon', (0, 2.75, -2.12), (1, 0, 0))], 'benne'),
         obj('v1_corps', [rot('vue_v1_angle', (0, .85, 6.0), (-1, 0, 0))])]
anims += [obj(f'v1_tige{k}', [tra('vue_v1_sortie', [0, k / 4, 0])], 'v1_corps') for k in range(1, 5)]
for i in range(4):
    anims.append(obj(f'terre_{i}', [vis('vrac_total', 1, 9999), vis('vrac_aspect', i, i), {"animationType": "scaling", "variable": "vrac_total", "centerPoint": [0, 1.25, 0], "axis": [0, 1 / 256, 0]}], 'benne'))
benne = {
    "motorized": {"isTrailer": True, "emptyMass": 7000, "axleRatio": 3.7, "overSteer": 8.0, "overSteerAccel": .5, "overSteerDecel": -.2, "dragCoefficient": .2, "litVariable": "running_light", "brakingFactor": 3.8, "panel": "mts:default_car",
                  "hookupVariables": ["right_turn_signal", "running_light", "left_turn_signal", "engine_reversed_1", "electric_power", "headlight", "engines_on"]},
    "parts": [roue(s, z) for z in (-1.25, 0, 1.25) for s in (1, -1)] + [{"pos": [s * .62, .4, 3.91], "maxValue": 1.2, "isPermanent": True, "applyAfter": "bequilles", "defaultPart": "mts:invisible_wheel", "types": ["ground_wheel"]} for s in (1, -1)],
    "collisionGroups": [
        boites([(0, .88, z, 1.1, .3) for z in (-1.8, -.7, .4, 1.5, 2.6, 3.7, 4.8)], TOUT),
        boites([(s * 1.13, 2.0, z, .5, 1.5) for s in (1, -1) for z in (-1.85, -1.1, -.35, .4, 1.15, 1.9, 2.65, 3.4, 4.15, 4.9, 5.6)] + [(x, 2.0, 5.8, .5, 1.5) for x in (-.6, 0, .6)] + [(x, 1.12, z, 1.1, .25) for x in (-.6, .6) for z in (-1.5, -.4, .7, 1.8, 2.9, 4.0, 5.1)], CORPS, 'benne', animations=[])],
    "connectionGroups": [{"groupName": "ATTELAGE", "isHookup": True, "connections": [{"type": "trailer_fifthwheel", "pos": [0, .7, 5.0], "distance": 2.0}]}],
    "definitions": defs("Semi-remorque benne", "256 blocs de terre, sable, gravier ou argile. S'attelle aux tracteurs à sellette."),
    "rendering": {"animatedObjects": anims,
                  "lightObjects": [FEU('feux_stop', 'FA0000', [tra('running_light', [0, .6, 0]), tra('brake', [0, 1, 0])]), FEU('feux_recul', 'FFEFC9', [tra('engine_reversed_1', [0, 1, 0])]),
                                   FEU('clignotant_g', 'FF9700', [vis('left_turn_signal', 1, 1), tra('0_8_8_cycle', [0, 1, 0])]), FEU('clignotant_d', 'FF9700', [vis('right_turn_signal', 1, 1), tra('0_8_8_cycle', [0, 1, 0])])],
                  "sounds": [], "modelType": "obj"},
    "general": {"description": "Benne basculante", "health": 800, "materialLists": [["minecraft:iron_block:0:16", "minecraft:piston:0:4", "minecraft:blue_dye:0:8"]]}}
objet('vehicles/engins', 'semi_benne', benne)

# ------------------------------------------------------------------ semi-remorque citerne : même train roulant
cit = json.loads(json.dumps(benne))
cit["collisionGroups"][1] = boites([(x, 2.0, z, 1.1, 1.5) for x in (-.55, .55) for z in (-1.6, -.5, .6, 1.7, 2.8, 3.9, 5.0, 5.4)], CORPS)
cit["definitions"] = defs("Semi-remorque citerne", "64 seaux d'eau. Se remplit au seau ou au tuyau ; alimente les lances.")
cit["rendering"]["animatedObjects"] = anims[:2] + [obj('niveau', [vis('eau_citerne', 1, 1e9), {"animationType": "scaling", "variable": "eau_citerne", "centerPoint": [0, 1.27, 0], "axis": [0, 1 / 64000, 0]}])]
cit["general"] = {"description": "Citerne à eau", "health": 800, "materialLists": [["minecraft:iron_block:0:16", "minecraft:bucket:0:4", "minecraft:white_dye:0:8"]]}
objet('vehicles/engins', 'semi_citerne', cit)

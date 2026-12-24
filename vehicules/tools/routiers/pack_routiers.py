"""Définitions MTS des Clio, motos, scooter et vélos, plus leurs écrans et rétroviseurs. Depuis vehicules/ : python tools/routiers/pack_routiers.py (après voitures.py et motos.py)."""
import ast, json, os, re, sys
ICI = os.path.dirname(os.path.abspath(__file__))
src = open(ICI + '/../chantier/pack.py', encoding='utf8').read()
exec(src[:src.index("ecrit(P + '/packdefinition.json'")])           # mêmes petites fonctions que les engins
m = open(ICI + '/motos.py', encoding='utf8').read()
COTES = eval(m[m.index('COTES = ') + 8:m.index("\nif __name__")])
PE = ast.literal_eval(re.search(r"PE = (\{.*?\})\n    FAB", m, re.S).group(1))
v = open(ICI + '/voitures.py', encoding='utf8').read()
PC = ast.literal_eval(re.search(r"PEINTURES = (\{.*\})", v).group(1))
ACT = lambda n, *a, **k: {"name": n, "activeAnimations": list(a), **k}
TEINTE = {'rouge': 'red', 'bleu': 'blue', 'gris': 'gray', 'blanc': 'white', 'noir': 'black', 'creme': 'yellow', 'orange': 'orange', 'vert': 'lime', 'menthe': 'cyan'}


def peintures(nom, p, desc):
    return [{"subName": '_' + k, "name": f"{nom} · {n}", "description": desc, "extraMaterialLists": [[f"minecraft:{TEINTE[k]}_dye:0:4"]]} for k, (n, _) in p.items()]


def modele(dossier, nom, d):
    """Un objet par couleur."""
    ecrit(f'{P}/jsondefs/{dossier}/{nom}.json', d)
    for q in d['definitions']:
        n = nom + q['subName']
        ecrit(f'mts/models/item/{P}.{n}.json', {"parent": "mts:item/basic", "textures": {"layer0": f"{P}:item/{dossier}/{n}"}})


# ------------------------------------------------------------------ moteurs
def boucle(son, a, pente, base=0., vol=.8, clampMin=None):
    """Son tenu entre deux régimes (part du maximum), qui monte avec le moteur."""
    return {"name": son, "looping": True, "activeAnimations": [vis("engine_running", 1, 1), vis("engine_rpm_percent_safe", *a)],
            "pitchAnimations": [tra("engine_rpm_percent_safe", [0, pente, 0], offset=base)], "volumeAnimations": [tra("engine_running", [0, vol, 0])]}


def moteur(nom, typ, titre, eng, sons, mat, sante=100, modele='none'):
    objet('parts/engines', nom, {"generic": {"type": typ}, "engine": eng, "definitions": defs(titre), "rendering": {"sounds": sons, "modelType": modele},
                                 "general": {"health": sante, "materialLists": [mat]}})


BASE = {"type": "normal", "starterPower": 60, "shiftSpeed": 5, "clutchTime": 6, "revResistance": 9, "engineWinddownRate": 60, "heatingCoefficient": 1.0, "coolingCoefficient": 1.4, "engineWearFactor": .3, "fuelType": "gasoline", "isAutomatic": True}
moteur('moteur_clio', 'engine_car', "Moteur essence 4 cylindres", {**BASE, "maxRPM": 7500, "maxSafeRPM": 6400, "idleRPM": 750, "startRPM": 600, "stallRPM": 250, "revlimitRPM": 6600, "revlimitBounce": 8, "fuelConsumption": 1.5, "gearRatios": [-2.4, 0.0, 2.4, 1.45, 1.0, .74, .58]},
       [ACT("gvp:generic_i4_starting", vis("engine_running", 1, 1)), {"name": "gvp:generic_i4_cranking", "looping": True, "activeAnimations": [vis("engine_starter", 1, 1), vis("engine_running", 0, 0)]},
        boucle("gvp:generic_i4_idle", (0, .22), 1.6, .80, .7), boucle("gvp:generic_i4_low", (.18, .48), 1.9, .40, .8), boucle("gvp:generic_i4_mid", (.44, .76), 1.2, .30, .8), boucle("gvp:generic_i4_high", (.72, 9), .9, .25, .85)],
       ["minecraft:iron_block:0:2", "minecraft:piston:0:4", "minecraft:redstone:0:4"], modele='obj')
KAWA = [ACT("gvp:kawasaki_twin2_starting", vis("engine_running", 1, 1)), boucle("gvp:kawasaki_twin2_idle", (0, .20), 4.0, .5, .7), boucle("gvp:kawasaki_twin2_low", (.16, .42), 4.4, .15, .8), boucle("gvp:kawasaki_twin2_mid", (.38, .74), 1.5, 0, .85), boucle("gvp:kawasaki_twin2_high", (.70, 9), 1.25, 0, .9)]
moteur('moteur_moto', 'engine_moto', "Bicylindre de moto", {**BASE, "maxRPM": 10500, "maxSafeRPM": 9000, "idleRPM": 1100, "startRPM": 900, "stallRPM": 400, "revlimitRPM": 9400, "revlimitBounce": 8, "revResistance": 7, "fuelConsumption": .48, "gearRatios": [-2.5, 0.0, 2.2, 1.5, 1.12, .88, .72, .60]}, KAWA,
       ["minecraft:iron_block:0:1", "minecraft:piston:0:2", "minecraft:redstone:0:2"])
DKW = [ACT("gvp:dkw_49cc_starting", vis("engine_running", 1, 1)), boucle("gvp:dkw_49cc_idle", (0, .24), 1.5, .75, .6), boucle("gvp:dkw_49cc_low", (.20, .55), 1.4, .45, .7), boucle("gvp:dkw_49cc_mid", (.50, 9), 1.0, .35, .75)]
moteur('moteur_scooter', 'engine_scooter', "Moteur 125 de scooter", {**BASE, "maxRPM": 8500, "maxSafeRPM": 7500, "idleRPM": 1100, "startRPM": 900, "stallRPM": 400, "revlimitRPM": 7800, "revlimitBounce": 8, "revResistance": 7, "fuelConsumption": .45, "gearRatios": [-3.0, 0.0, 2.2, 1.3, .78]}, DKW,
       ["minecraft:iron_ingot:0:6", "minecraft:piston:0:1", "minecraft:redstone:0:1"])
# Le « moteur » du vélo, ce sont les jambes : ni carburant, ni bruit, ni marche arrière motorisée.
moteur('pedalier', 'engine_pedalier', "Pédalier", {"type": "magic", "starterPower": 1, "shiftSpeed": 3, "clutchTime": 2, "revResistance": 6, "maxRPM": 1000, "maxSafeRPM": 1000, "idleRPM": 1, "startRPM": 1, "stallRPM": 0, "revlimitRPM": -1, "revlimitBounce": 1, "engineWinddownRate": 100, "fuelConsumption": .95, "gearRatios": [-1.2, 0.0, 1.05, .70, .47], "isAutomatic": True},
       [], ["minecraft:iron_ingot:0:2", "minecraft:chain:0:1"])


# ------------------------------------------------------------------ roues
def pneu(nom, titre, typ, l, h, mot, lat, grimpe=1.5):
    objet('parts/ground', nom, {"generic": {"type": typ, "movementAnimations": [rot("ground_rotation", (0, 0, 0), (1, 0, 0))]},
                                "ground": {"isWheel": True, "width": l, "height": h, "climbHeight": grimpe, "motiveFriction": mot, "lateralFriction": lat, "frictionModifiers": {"snow": -.2, "ice": -.2, "dirt_wet": -.1, "sand_wet": -.1, "normal_wet": -.1}},
                                "definitions": defs(titre), "rendering": {"modelType": "obj"}, "general": {"health": 100, "materialLists": [["minecraft:iron_ingot:0:2", "minecraft:dried_kelp:0:4"]]}})


CL = {n: json.load(open(f'{ICI}/cotes/{n}.json')) for n in ('clio2', 'clio3', 'clio4', 'clio5')}
for n, c in CL.items():
    pneu('roue_' + n, 'Roue de Clio ' + n[-1], 'ground_wheel', .22, round(.604 * c['S'], 3), .9, 1.0)

BRAQUE = {"animationType": "rotation", "variable": "rudder", "centerPoint": [0, 0, 0], "axis": [0, -.7, 0]}
PORTE = lambda n, c, sg: obj(n, [{**rot(n, c, (0, -2 * sg, 0)), "duration": 1, "reverseDelay": 22, "forwardsStartSound": "gvp:dooropen", "reverseEndSound": "gvp:doorclose"},
                                 {**rot(n, c, (0, -58 * sg, 0)), "duration": 20, "forwardsEasing": "easeinoutcubic", "reverseEasing": "easeincubic", "forwardsDelay": 4}])
FEU = lambda n, c, a, **k: {"objectName": n, "emissive": True, "color": c, "brightnessAnimations": a, **k}
CLIGNO = lambda n, v: FEU(n, 'FF8A00', [vis(v, 1, 1), tra('0_8_8_cycle', [0, 1, 0])])
SONS = [{"name": "gvp:horn_3", "looping": True, "activeAnimations": [vis("horn", 1, 1)]}, ACT("gvp:blinker_on", vis("left_turn_signal", 1, 1), vis("0_8_8_cycle", 1, 1)), ACT("gvp:blinker_on", vis("right_turn_signal", 1, 1), vis("0_8_8_cycle", 1, 1))]
CLIC = lambda l, var, **k: {"collisionTypes": CORPS, "collisions": [{"pos": [round(q, 3) for q in p], "width": w, "height": h, "variableName": var, "variableType": "toggle"} for *p, w, h in l], **k}
habit = {}


def clio(nom, c, titre, desc, axle, masse):
    S = c['S']
    s = lambda *p: [round(q * S, 4) for q in p]
    w, wb, L, ar = c['larg'], c['wb'], c['long'], c['ar']
    r = .302
    anims = [obj('caisse', []), obj('steeringwheel', [{**rot('rudder', s(*c['volant']), [round(-8 * q, 4) for q in c['volant_axe']])}])]
    for n, z, dx in (('throttle', 'throttle', -.09), ('brake', 'brake', 0), ('clutch', 'engine_clutch_1', .10)):
        x, y, q = c['pedales']
        anims.append(obj(n, [{**rot(z, s(x + dx, y, q), (14, 0, 0)), "duration": 3}]))
    anims += [obj('aiguille_v', [rot('speed', s(*c['aiguilles'][0]), (0, 0, 5.0))]), obj('aiguille_r', [rot('engine_rpm_percent_safe_1', s(*c['aiguilles'][1]), (0, 0, 250))]),
              obj('hood', [{**rot('hood', s(0, *c['capot']), (-46, 0, 0)), "duration": 18, "forwardsEasing": "easeinoutcubic", "reverseEasing": "easeincubic", "forwardsStartSound": "gvp:modern_hood_release"}]),
              obj('trunk', [{**rot('hatchback', s(0, *c['hayon']), (78, 0, 0)), "duration": 20, "forwardsEasing": "easeinoutcubic", "reverseEasing": "easeincubic", "forwardsStartSound": "gvp:dooropen", "reverseEndSound": "gvp:doorclose"}]), obj('translucent_trunk', [], 'trunk')]
    for i, g in ((1, 'l'), (-1, 'r')):
        for d, k in (('doorfront', 'charniere_av'), ('doorrear', 'charniere_ar')):
            x, z = c[k]
            anims += [PORTE(d + g, s(i * x, 0, z), i), obj('translucent_' + d + g, [], d + g)]
    x, y, z = c['siege']
    siege = lambda x, z, y=y, **k: {"pos": s(x, y, z), "isPermanent": True, "defaultPart": "mts:invisible_seat", "types": ["seat"], "playerScale": [.88, .88, .88], "dismountPos": [1.7 if x >= 0 else -1.7, .2, s(z)[0]], **k}
    porte = lambda n: {"interactableVariables": [[n]]}
    roue = lambda i, z, **k: {"pos": s(i * c['voie'], r, z), "rot": [0, 0 if i > 0 else 180, 0], **({"isMirrored": True} if i < 0 else {}), "maxValue": 1.2, "defaultPart": f"{P}:roue_{nom}", "types": ["ground_wheel"], **k}
    parts = [roue(1, wb, turnsWithSteer=True, animations=[BRAQUE]), roue(-1, wb, turnsWithSteer=True, animations=[BRAQUE]), roue(1, 0), roue(-1, 0),
             {"pos": s(0, .55, wb + .12), "maxValue": 100, "defaultPart": P + ":moteur_clio", "types": ["engine_car"], "linkedParts": [1, 2]},
             siege(x, z, isController=True, **porte('doorfrontl')), siege(-x, z, **porte('doorfrontr')), siege(.36, .13, .435, **porte('doorrearl')), siege(-.36, .13, .435, **porte('doorrearr')),
             {"pos": s(0, .50, -.33), "maxValue": 100, "types": ["interactable_luggage", "interactable_crate"]}]
    yb, yh = .42, c['ceinture']
    H = round((yh - .30) * S, 3)
    zs = lambda a, b, n: [a + (b - a) * (i + .5) / n for i in range(n)]
    corps = [(*s(q * (w - .22), (yh + .34) / 2, z), .50, H) for q in (1, -1) for z in zs(2.20, L - .25, 3) + zs(-ar + .1, .05, 2)]
    corps += [(*s(0, .62, z), .75, .55) for z in zs(2.30, L - .15, 2)] + [(*s(q * .42, .62, -ar + .22), .60, .55) for q in (1, -1)] + [(*s(q * .40, c['toit'] - .03, z), .80, .08) for q in (1, -1) for z in zs(-.05, 1.45, 3)]
    groupes = [boites([(*s(q * .45, .50, z), .85, .42) for q in (1, -1) for z in zs(-ar + .15, L - .15, 6)], ["block", "vehicle"]), boites(corps, CORPS)]
    groupes += [CLIC([(*s(q * .40, float(c['capot'][0]) - .02 - i * .05, c['capot'][1] + .22 + i * .32), .66, .12) for q in (1, -1) for i in range(2)], 'hood', applyAfter='hood'),
                CLIC([(*s(q * .33, yh - .12, -ar + .06), .68, .52) for q in (1, -1)] + [(*s(q * .30, yh + .20, -ar + .18), .60, .40) for q in (1, -1)], 'hatchback', applyAfter='trunk')]
    for i, g in ((1, 'l'), (-1, 'r')):
        for d, a, b, n in (('doorfront', 1.09, 2.12, 4), ('doorrear', .42, 1.05, 3)):
            groupes.append(CLIC([(*s(i * (w - .06), .64, q), .30, .78) for q in zs(a, b, n)] + [(*s(i * (w - .17), 1.14, q), .24, .42) for q in zs(a, b - (.35 if d == 'doorfront' else 0), n - 1)], d + g, applyAfter=d + g))
    px, py, pz = c['phare']
    qx, qy, qz = c['feu']
    faisceau = [{"pos": s(i * px, py, pz + .12), "axis": [0, -.06, 1], "flareWidth": .55, "flareHeight": .55, "beamDiameter": 7, "beamLength": 16} for i in (1, -1)]
    halo = lambda y, t: [{"pos": s(i * qx, y, qz - .08), "axis": [0, 0, -1], "flareWidth": t, "flareHeight": t} for i in (1, -1)]
    lum = [FEU('&phares', 'FFF6E0', [tra('running_light', [0, .35, 0]), tra('headlight', [0, .65, 0])], blendableComponents=faisceau), FEU('&jour', 'F4F8FF', [tra('running_light', [0, 1, 0])]),
           FEU('&feux', 'FF1010', [tra('running_light', [0, .55, 0]), tra('brake', [0, 1, 0])], blendableComponents=halo(qy, .35)), FEU('&stop', 'FF2010', [tra('running_light', [0, .8, 0]), tra('brake', [0, 1, 0])]),
           FEU('&recul', 'FFFFFF', [tra('engine_reversed_1', [0, 1, 0])]), CLIGNO('&cligno_g', 'left_turn_signal'), CLIGNO('&cligno_d', 'right_turn_signal')]
    noms = set(re.findall(r'^o (\S+)', open(f'{R}{P}/objmodels/vehicles/voitures/{nom}.obj').read(), re.M))
    lum = [q for q in lum if q['objectName'] in noms]
    # ce qui est fixé à un ouvrant le suit
    TXT = lambda k, ry, **a: {"fieldName": "plaque", "defaultText": "AA-123-AA", "maxLength": 10, "color": "101010", "scale": .15, "pos": [0, round(c[k][1] * S + .034, 4), round(c[k][2] * S, 4)], "rot": [0, ry, 0], "renderPosition": 0, "lightsUp": False, **a}
    modele('vehicles/voitures', nom, {
        "motorized": {"hasRunningLights": True, "hasHeadlights": True, "hasTurnSignals": True, "emptyMass": masse, "fuelCapacity": 9000, "defaultFuelQty": 4500, "batteryCapacity": 14, "overSteer": 1.0, "underSteer": .01, "overSteerAccel": .1, "overSteerDecel": -.1,
                      "axleRatio": axle, "brakingFactor": 2.2, "dragCoefficient": .09, "litVariable": "running_light", "panel": "mts:default_car"},
        "parts": parts, "collisionGroups": groupes, "definitions": peintures(titre, PC, desc),
        "rendering": {"animatedObjects": [a for a in anims if a['objectName'] in noms], "lightObjects": lum, "textObjects": [TXT('plaque_av', 0), TXT('plaque_ar', 180)], "sounds": SONS, "modelType": "obj"},
        "general": {"description": desc, "health": 900, "materialLists": [["minecraft:iron_block:0:8", "minecraft:glass_pane:0:8", "minecraft:redstone:0:8", "minecraft:leather:0:4"]]}})
    habit[f'{P}:{nom}'] = {"ecran": c['ecran'], **{k: c[k] for k in 'gcd'}, "ar": round(-ar * S, 3)}


clio('clio2', CL['clio2'], "Renault Clio 2", "2001, 1.4 essence", 3.6, 2000)
clio('clio3', CL['clio3'], "Renault Clio 3", "2005, 1.6 essence", 3.5, 2200)
clio('clio4', CL['clio4'], "Renault Clio 4", "2012, 1.2 TCe", 3.4, 2250)
clio('clio5', CL['clio5'], "Renault Clio 5", "2019, 1.3 TCe", 3.3, 2300)


# ------------------------------------------------------------------ deux-roues
def deux_roues(nom, titre, desc, moteur_, typ, k):
    c = COTES[nom]
    velo = nom[:4] == 'velo'
    obj_ = set(re.findall(r'^o (\S+)', open(f'{R}{P}/objmodels/vehicles/deux_roues/{nom}.obj').read(), re.M))
    d0, d1 = c['d0'], c['d1']
    n = ((d1[0] - d0[0]) ** 2 + (d1[1] - d0[1]) ** 2) ** .5
    ax = [0, (d1[0] - d0[0]) / n, (d1[1] - d0[1]) / n]
    tourne = rot('rudder', (0, *d0), [round(-.75 * q, 5) for q in ax])
    anims = [obj('cadre', []), obj('guidon', [tourne])]
    if velo:
        b = (0, *c['bb'])
        anims.append(obj('pedalier', [rot('velo_manivelle', b, (1, 0, 0))]))
        for q, sg in (('pedale_g', 1), ('pedale_d', -1)):
            anims.append(obj(q, [rot('velo_manivelle', (0, c['bb'][0] + sg * c['man'], c['bb'][1]), (-1, 0, 0))], 'pedalier'))
    if 'bequille' in obj_:
        anims.append(obj('bequille', [{**rot('engines_on', (0, .24 if nom != 'scooter' else .23, .55 if nom != 'scooter' else .40), (75, 0, 0)), "duration": 8}]))
    ra, la = c.get('ra', c['r']), c.get('la', c['l'])
    g = f'ground_{nom}'
    pneu('roue_' + nom, 'Roue de ' + titre.lower() + ('' if velo else ' (avant)'), g, max(.10, c['l']), c['r'] * 2, .7, 2.0)
    if not velo:
        pneu('roue_' + nom + '_ar', 'Roue de ' + titre.lower() + ' (arrière)', g + '_ar', la, ra * 2, .9, 2.0)
    ry, rz = c['selle']
    parts = [{"pos": [0, c['r'], c['emp']], "turnsWithSteer": True, "applyAfter": "guidon", "maxValue": 1.2, "defaultPart": f"{P}:roue_{nom}", "types": [g]},
             {"pos": [0, ra, 0], "maxValue": 1.2, "defaultPart": f"{P}:roue_{nom}" + ('' if velo else '_ar'), "types": [g + ('' if velo else '_ar')]},
             {"pos": [0, .40, .45], "maxValue": 100, "isPermanent": velo, "defaultPart": f"{P}:{moteur_}", "types": [typ], "linkedParts": [2]},
             {"pos": [0, ry, rz], "isController": True, "isPermanent": True, "defaultPart": "mts:invisible_seat", "types": ["seat"], "dismountPos": [.9, 0, rz]}]
    if not velo:
        parts.append({"pos": [0, ry + (.14 if nom == 'moto_sport' else .08), rz - .42], "isPermanent": True, "defaultPart": "mts:invisible_seat", "types": ["seat"], "dismountPos": [.9, 0, rz - .4]})
    elif nom == 'velo_ville':
        parts.append({"pos": [0, c['r'] * 2 + .07, -.14], "isPermanent": True, "defaultPart": "mts:invisible_seat", "types": ["seat"], "dismountPos": [.9, 0, -.2]})
    w = .30 if velo else .42
    emp = c['emp']
    groupes = [boites([(0, .62, emp * f, w, .40) for f in (.1, .5, .9)], ["block", "vehicle"]), boites([(0, y, z, w, h) for y, z, h in ((.42, 0, .75), (.60, emp * .33, .60), (.60, emp * .62, .60), (.62, emp * .92, 1.0))], CORPS)]
    lum = [FEU('&phares', 'FFF6E0', [tra('running_light', [0, .5, 0]), tra('headlight', [0, .5, 0])], blendableComponents=[{"pos": [0, .80, emp - .05], "axis": [0, -.10, 1], "flareWidth": .4, "flareHeight": .4, "beamDiameter": 6, "beamLength": 13}]),
           FEU('&feux', 'FF1010', [tra('running_light', [0, .55, 0]), tra('brake', [0, 1, 0])], blendableComponents=[{"pos": [0, .80, -.36], "axis": [0, 0, -1], "flareWidth": .25, "flareHeight": .25}]),
           CLIGNO('&cligno_g', 'left_turn_signal'), CLIGNO('&cligno_d', 'right_turn_signal'), CLIGNO('&cligno_gv', 'left_turn_signal'), CLIGNO('&cligno_dv', 'right_turn_signal'), CLIGNO('&cligno_gw', 'left_turn_signal'), CLIGNO('&cligno_dw', 'right_turn_signal')]
    lum = [q for q in lum if q['objectName'] in obj_]
    # ce qui est sur le guidon tourne avec lui
    anims += [obj(q, [], 'guidon') for q in ('&phares', '&cligno_gv', '&cligno_dv') if q in obj_ and nom != 'moto_sport']
    txt = []
    if not velo:
        y, z = (.535, -.426) if nom != 'scooter' else (.490, -.387)
        txt = [{"fieldName": "plaque", "defaultText": "AA-123-AA", "maxLength": 10, "color": "101010", "scale": .052, "pos": [0, y + .011, z - .006], "rot": [-24 if nom != 'scooter' else -19, 180, 0], "renderPosition": 0}]
    sons = [] if velo else SONS
    modele('vehicles/deux_roues', nom, {
        "motorized": {"isFrontWheelDrive": False, "isRearWheelDrive": True, "hasRunningLights": '&phares' in obj_, "hasHeadlights": '&phares' in obj_, "hasTurnSignals": not velo, "emptyMass": k['masse'], "fuelCapacity": 0 if velo else 4000, "defaultFuelQty": 0 if velo else 2000,
                      "batteryCapacity": 14, "overSteer": -.5, "underSteer": 0, "maxTiltAngle": k['penche'], "axleRatio": k['axle'], "brakingFactor": k['frein'], "dragCoefficient": k['air'], "litVariable": "running_light", "panel": "mts:default_car"},
        "parts": parts, "collisionGroups": groupes, "definitions": peintures(titre, PE[nom], desc),
        "rendering": {"animatedObjects": anims, "lightObjects": lum, "textObjects": txt, "sounds": sons, "modelType": "obj"},
        "general": {"description": desc, "health": 60 if velo else 300, "materialLists": [["minecraft:iron_ingot:0:" + ('5' if velo else '16'), "minecraft:leather:0:1"] + ([] if velo else ["minecraft:redstone:0:4"])]}})


V = dict(masse=110, penche=22, axle=4.0, frein=1.0, air=.35)
deux_roues('velo_ville', 'Vélo de ville', "Panier, porte-bagages pour un passager. Avancer pour pédaler.", 'pedalier', 'engine_pedalier', V)
deux_roues('velo_vtt', 'VTT', "Pneus larges et fourche suspendue. Avancer pour pédaler.", 'pedalier', 'engine_pedalier', V)
deux_roues('velo_course', 'Vélo de course', "Léger et rapide. Avancer pour pédaler.", 'pedalier', 'engine_pedalier', {**V, 'axle': 3.2, 'air': .22})
deux_roues('moto_roadster', 'Moto roadster', "Bicylindre 700, deux places", 'moteur_moto', 'engine_moto', dict(masse=420, penche=32, axle=3.8, frein=1.4, air=.12))
deux_roues('moto_sport', 'Moto sportive', "Carénée, deux places", 'moteur_moto', 'engine_moto', dict(masse=400, penche=36, axle=3.3, frein=1.5, air=.08))
deux_roues('scooter', 'Scooter 125', "Automatique, deux places", 'moteur_scooter', 'engine_scooter', dict(masse=260, penche=26, axle=3.6, frein=1.2, air=.18))

# glaces fixes de la sportive : sur le carénage
g = lambda q: {"o": [q * .285, 1.045, 1.1555], "x": [-1., 0., 0.], "y": [0., 1., 0.], "f": [-.045, -.029, .045, -.029, .058, -.015, .058, .015, .045, .029, -.045, .029, -.058, .015, -.058, -.015]}
def guidon(n, x, y, z, base=0.):
    c = COTES[n]
    d = [c['d1'][i] - c['d0'][i] for i in (0, 1)]
    k = (d[0] ** 2 + d[1] ** 2) ** .5
    f = [round(q * e, 4) for a, b in ((-.75, -1), (.75, -1), (1, -.5), (1, .5), (.75, 1), (-.75, 1), (-1, .5), (-1, -.5)) for q, e in ((a, .054), (b, .031))]
    return {**{('g' if q > 0 else 'd'): {"o": [q * x, y, round(z - .0205, 4)], "x": [-1., 0., 0.], "y": [0., 1., 0.], "f": f, "t": [*c['d0'], round(d[0] / k, 5), round(d[1] / k, 5)]} for q in (1, -1)}, "ar": -.35}


habit[P + ':moto_roadster'] = guidon('moto_roadster', .335, 1.215, .885)
habit[P + ':scooter'] = guidon('scooter', .300, 1.200, .820)
habit[P + ':moto_sport'] = {"g": g(1), "d": g(-1), "ar": -.35}
# cotes dont le jeu a besoin pour asseoir le pilote : pieds sur les pédales ou les cale-pieds, mains au guidon
json.dump(COTES, open(R + 'lapapeterie_vehicules/deux_roues.json', 'w', newline='\n'), indent=1)
f = R + 'lapapeterie_vehicules/habitacles.json'
t = json.load(open(f, encoding='utf8'))
t = {k: q for k, q in t.items() if k not in habit} | habit
json.dump(t, open(f, 'w', encoding='utf8', newline='\n'), separators=(',', ':'))
print(len(t), 'habitacles')

# images plus légères : le grain de la cuisson coûte cher et ne se voit pas
import glob
from PIL import Image
avant = apres = 0
for d in ('vehicles/voitures', 'vehicles/deux_roues', 'parts/ground', 'parts/engines'):
    for q in glob.glob(f'{R}{P}/textures/{d}/*.png'):
        if 'chenille' in q or 'benne' in q or 'moteur_engin' in q:
            continue
        i = Image.open(q).convert('RGBA')
        r = Image.merge('RGBA', [c.point(lambda x: x & 254) for c in i.split()[:3]] + [i.split()[3]])
        avant += os.path.getsize(q)
        if r.tobytes() != i.tobytes():
            r.save(q, optimize=True)
        apres += os.path.getsize(q)
print('images', avant >> 20, '->', apres >> 20, 'Mo')

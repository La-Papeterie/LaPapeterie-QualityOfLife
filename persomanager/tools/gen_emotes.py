"""Poses de musculation pour Emotecraft (assets/persomanager/emotes/*.json). Lancer : python tools/gen_emotes.py
Angles en degrés. Bras droit donné, le gauche est son miroir sauf mention contraire.
pitch = lever devant (négatif), roll = écarter, yaw = tourner le bras sur lui-même, bend = coude (négatif = plié)."""
import json, os, uuid
OUT = os.path.join(os.path.dirname(__file__), '..', 'src', 'main', 'resources', 'assets', 'persomanager', 'emotes')

def mirror(p): return {k: (-v if k in ('yaw', 'roll') else v) for k, v in p.items()}
def arm(pitch=0, yaw=0, roll=0, bend=0): return dict(pitch=pitch, yaw=yaw, roll=roll, bend=bend)
def leg(pitch=0, yaw=0, roll=0, bend=0, x=0, y=0, z=0): return dict(pitch=pitch, yaw=yaw, roll=roll, bend=bend, x=x, y=y, z=z)

def pose(right, left=None, head=(0, 0, 0), torso=(0, 0, 0), rleg=None, lleg=None, turn=0):
    r, l = dict(rleg or leg(roll=5)), dict(lleg or mirror(rleg or leg(roll=5)))
    r['x'], l['x'] = -1.9 - abs(r.get('x', 0)), 1.9 + abs(l.get('x', 0))
    r['y'] += 12; l['y'] += 12
    return {'rightArm': right, 'leftArm': left or mirror(right), 'head': dict(zip(('pitch', 'yaw', 'roll'), head)),
            'torso': dict(zip(('pitch', 'yaw', 'roll'), torso)), 'rightLeg': r, 'leftLeg': l, 'body': {'yaw': turn}}

UP = arm(yaw=90, roll=98, bend=-122)          # biceps levé
HIP = arm(pitch=8, yaw=-90, roll=46, bend=-96) # poing sur la hanche
WIDE = leg(roll=7, x=0.6)
POSES = {
    'double': pose(UP, head=(-6, 0, 0), torso=(-3, 0, 0), rleg=WIDE),
    'droite': pose(UP, mirror(HIP), head=(-4, 38, 0), torso=(-2, 10, 4), rleg=WIDE),
    'gauche': pose(HIP, mirror(UP), head=(-4, -38, 0), torso=(-2, -10, -4), rleg=WIDE),
    'crabe': pose(arm(pitch=-34, yaw=-62, roll=34, bend=-74), head=(14, 0, 0), torso=(15, 0, 0),
                  rleg=leg(pitch=-14, roll=8, bend=22, x=0.8, z=2.6, y=-0.5)),
    'profil': pose(arm(pitch=-12, yaw=-58, roll=8, bend=-98), arm(pitch=-34, yaw=52, roll=-4, bend=-80), head=(-4, -44, 0), torso=(-4, 18, 0),
                   rleg=leg(pitch=-30, bend=52), lleg=leg(roll=-3), turn=42),
    'dos': pose(HIP, head=(6, 0, 0), torso=(5, 0, 0), rleg=WIDE, turn=180),
    'repos': pose(arm(roll=14, bend=-22), torso=(0, 0, 0), rleg=WIDE),
}

def flat(p): return {k: dict(v) for k, v in p.items()}

def squeeze(p, k):
    """Contraction : coudes un peu plus fermés, buste qui gonfle."""
    q = flat(p)
    for a in ('rightArm', 'leftArm'): q[a]['bend'] += -9 * k; q[a]['roll'] += (2 if a == 'rightArm' else -2) * k
    q['torso']['pitch'] += -2.5 * k
    return q

def emote(name, title, desc, steps, loop_from, end):
    """steps : (tick, pose, courbe). La boucle repart de loop_from."""
    moves = []
    for tick, p, ease in steps:
        for part, v in p.items():
            moves.append({'tick': tick, 'easing': ease, 'turn': 0, part: {k: round(x, 2) for k, x in v.items()}})
    d = {'name': title, 'author': 'La Papeterie', 'description': desc, 'uuid': str(uuid.uuid5(uuid.NAMESPACE_URL, 'persomanager:emote/' + name)),
         'emote': {'beginTick': 0, 'endTick': end, 'stopTick': end + 8, 'isLoop': True, 'returnTick': loop_from, 'nsfw': False, 'degrees': True, 'moves': moves}}
    os.makedirs(OUT, exist_ok=True)
    json.dump(d, open(os.path.join(OUT, name + '.json'), 'w', encoding='utf8'), ensure_ascii=False, indent=1)

def hold(name, title, desc, p):
    s, e = 'INOUTSINE', 'OUTBACK'
    emote(name, title, desc, [(9, p, e), (16, squeeze(p, 1), s), (24, p, s), (32, squeeze(p, 1.2), s), (40, squeeze(p, 0.3), s), (48, p, s)], 9, 48)

hold('flex_double_biceps', 'Flex : double biceps', 'Les deux bras levés, biceps contractés', POSES['double'])
hold('flex_crabe', 'Flex : crabe', 'Penché en avant, tout le haut du corps contracté', POSES['crabe'])
hold('flex_profil', 'Flex : pectoraux de profil', 'De trois quarts, une main tient le poignet', POSES['profil'])
hold('flex_dos', 'Flex : dos', 'De dos, poings sur les hanches, dorsaux ouverts', POSES['dos'])
S, B = 'INOUTSINE', 'OUTBACK'
d, g = POSES['droite'], POSES['gauche']
emote('flex_biceps', 'Flex : un bras puis l’autre', 'Montre un biceps, puis l’autre',
      [(9, d, B), (17, squeeze(d, 1), S), (25, d, S), (33, squeeze(d, 1.2), S), (43, g, B), (51, squeeze(g, 1), S), (59, g, S), (67, squeeze(g, 1.2), S), (77, d, B)], 9, 77)
seq, t = [], 0
for n in ('double', 'profil', 'crabe', 'dos', 'droite', 'gauche'):
    p = POSES[n]
    seq += [(t + 10, p, B), (t + 19, squeeze(p, 1), S), (t + 27, squeeze(p, 0.2), S), (t + 35, squeeze(p, 1.2), S)]
    t += 35
seq += [(t + 10, POSES['double'], B)]
emote('flex_concours', 'Flex : enchaînement de concours', 'Toutes les poses à la suite', seq, 10, t + 10)
print(sorted(os.listdir(OUT)))

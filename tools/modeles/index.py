"""Relie les modèles du jeu aux maillages Blender : python tools/modeles/index.py. Écrit meshes/index.json de chaque module, et compare les encombrements avec les anciens."""
import glob, json, os, struct

R = os.path.join(os.path.dirname(os.path.abspath(__file__)), '..', '..')
NS = dict(multimedia='multimedia', persomanager='persomanager', economie='lapapeterie_economie', vehicules='lapapeterie_vehicules')
# un modèle qui en réutilise un autre : (maillage, décalage y, rotation)
MEME = {k + '_low': (k, -9, 0) for k in ('bottles', 'spirits', 'cocktails', 'champagne_bucket', 'champagne_tower')}
MEME.update({r + a: (r, 0, d) for r in ('radar_double', 'radar_fixe_cabine', 'radar_pedagogique', 'radar_tourelle') for a, d in (('_a1', -22.5), ('_a2', -45), ('_a3', 22.5))})
MEME.update(vip_sofa_item=('vip_sofa_base', 0, 0), vip_sofa=('vip_sofa_base', 0, 0), item_pompe_a_essence=('item_pompe', 0, 0))
# restent des cubes pleins, dont le jeu cache les faces entre voisins
CUBES = {'cinema_carpet', 'polished_concrete', 'polished_concrete_slab', 'polished_concrete_slab_top', 'led_floor'}
# modèles volontairement vides ou plats
SANS = {'cle', 'cadre_photo', 'drink_glass', 'borne_dab_haut', 'caisse_auto_haut', 'frigo_haut', 'partie_structure', 'totem_prix', 'radar_fixe'}


def bornes(p):
    d = open(p, 'rb').read()
    n = struct.unpack('>i', d[:4])[0]
    f = struct.unpack(f'>{n * 32}f', d[4:])
    return n, [min(f[i::8], default=99) * 16 for i in range(3)] + [max(f[i::8], default=-99) * 16 for i in range(3)]


for mod, ns in NS.items():
    A = os.path.join(R, mod, 'src/main/resources/assets', ns)
    if not os.path.isdir(A + '/meshes'):
        continue
    fich = sorted(os.path.basename(f)[:-5] for f in glob.glob(A + '/meshes/*.mesh'))
    tex = {os.path.basename(f)[:-4] for f in glob.glob(A + '/textures/block/b3d/*.png')}
    base = {t for t in tex}

    def groupes(m):
        g = []
        for f in fich:
            if f != m and not f.startswith(m + '_'):
                continue
            s = f[len(m) + 1:]
            if f == m:
                g.append([f, 'b3d/' + m, '-1'])
            elif s.startswith('i_'):
                g.append([f, s[3:] if s[2] == '@' else 'b3d/img/' + s[2:], '-1'])
            elif s == 'teinte':
                g.append([f, 'b3d/' + m, '0'])
            elif s == 'verre':
                g.append([f, 'lapapeterie_mobilier:verre', '-1'])
        return g
    idx, manque, ecarts = {}, [], []
    charge = {}
    for k in ('block', 'item'):
        for f in glob.glob(A + '/models/' + k + '/*.json'):
            charge[k + '/' + os.path.basename(f)[:-5]] = json.load(open(f, encoding='utf8'))
    for cle, d in sorted(charge.items()):
        k, n = cle.split('/')
        cible = ('item_' if k == 'item' else '') + n
        m, y, r = MEME.get(cible, (cible, 0, 0))
        if m not in base and k == 'item':
            q = d
            while q and not q.get('elements') and q.get('parent', '').startswith(ns + ':'):  # hérite d'un bloc
                p = q['parent'].split(':')[1]
                m, y, r = MEME.get(p.split('/')[1], (p.split('/')[1], 0, 0)) if p.startswith('block/') else ('item_' + p.split('/')[1], 0, 0)
                if m in base:
                    break
                q = charge.get(p)
        if m not in base or n in CUBES:
            if n not in CUBES | SANS and (d.get('elements') or k == 'block'):
                manque.append(cle)
            continue
        e = dict(g=groupes(m))
        if y:
            e['y'] = y
        if r:
            e['r'] = r
        idx[cle] = e
        if d.get('elements') and not any('rotation' in x for x in d['elements']):
            a = [min(min(x['from'][i], x['to'][i]) for x in d['elements']) for i in range(3)] + [max(max(x['from'][i], x['to'][i]) for x in d['elements']) for i in range(3)]
            b = [99] * 3 + [-99] * 3
            for g in e['g']:
                q = bornes(A + '/meshes/' + g[0] + '.mesh')[1]
                b = [min(b[i], q[i]) for i in range(3)] + [max(b[i + 3], q[i + 3]) for i in range(3)]
            b[1] += y
            b[4] += y
            z = [round(q - p, 1) for p, q in zip(a, b)]
            if max(map(abs, z)) > .8:
                ecarts.append((cle, z))
    if mod == 'persomanager':  # objets : les deux moitiés empilées, à la place de l'ancienne icône plate
        for n in ('armoire', 'dressing_bas', 'dressing_chapeaux', 'dressing_chaussures', 'dressing_hauts'):
            idx['item/' + n] = dict(g=groupes(n + '_lower') + [g + ['16'] for g in groupes(n + '_upper')], p=1)
    json.dump(idx, open(A + '/meshes/index.json', 'w', encoding='utf8', newline='\n'), separators=(',', ':'))
    total = sum(bornes(A + '/meshes/' + f + '.mesh')[0] for f in fich)
    print(f'{mod} : {len(idx)} modèles reliés, {total} quads ; sans maillage : {manque}')
    for c, z in ecarts:
        print('   écart', c, z)

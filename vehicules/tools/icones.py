"""Fiches d'icône des objets de packs qui n'en ont pas (cases violettes en 1.20). Depuis vehicules/ : python tools/icones.py <jar des packs>
Seules les fiches sont écrites : les images restent dans les packs."""
import io, json, os, re, struct, sys, zipfile

Z = zipfile.ZipFile(sys.argv[1])
N = set(Z.namelist())
R = 'src/main/resources/assets/'
MOTEUR, ROUE = 'lapapeterie_engins:item/parts/engines/moteur_clio', 'lapapeterie_engins:item/parts/ground/roue_clio4'
VITESSE, TOURS = 'new_cars:items/instruments/amg_speedometer', 'new_cars:items/instruments/amg_tachometer'
images = {}
for n in sorted(N):
    m = re.match(r'assets/([^/]+)/textures/(items?/.+)\.png$', n)
    if m:
        images.setdefault((m[1], n.split('/')[-1][:-4]), m[1] + ':' + m[2])


def secours(n):
    """Objet sans aucune image dans son pack : une icône du même genre."""
    if re.search('tacho', n): return TOURS
    if re.search('speed|spd|gauge|lcd|led', n): return VITESSE
    return ROUE if 'wheel' in n else MOTEUR if re.search('engine|motor', n) else 'minecraft:item/bucket' if 'cannon' in n else 'minecraft:item/minecart' if 'seat' in n else 'minecraft:item/barrier'


faits, atlas = 0, set()
for n in sorted(N):
    m = re.match(r'assets/(new_cars|blue_seoul_vehicles|gvp)/jsondefs/([^/]+)/(?:.+/)?([^/]+)\.json$', n)
    if not m:
        continue
    t = Z.read(n).decode('utf-8-sig', 'replace')
    noms = re.findall(r'"subName"\s*:\s*"([^"]*)"', t) or ['']
    for s in noms:
        nom = m[3] + s
        fiche = 'mts/models/item/%s.%s.json' % (m[1], nom.lower())
        if 'assets/' + fiche in N or nom.startswith('default'):
            continue
        im = images.get((m[1], nom)) or secours(nom)
        if ':items/' in im:
            atlas.add(im)
        os.makedirs(os.path.dirname(R + fiche), exist_ok=True)
        json.dump({'parent': 'mts:item/basic', 'textures': {'layer0': im}}, open(R + fiche, 'w', newline='\n'), separators=(',', ':'))
        faits += 1
# le jeu ne range d'office que textures/item/ dans ses images d'objets ; en puissances de deux, sinon tous les blocs perdent leur lissage au loin
bon, tailles = [], {}
for a in sorted(atlas):
    d = Z.read('assets/%s/textures/%s.png' % tuple(a.split(':')))
    w, h = struct.unpack('>II', d[16:24])
    bon.append(a)
    tailles[w, h] = tailles.get((w, h), 0) + 1
    if w % 16 or h % 16:
        print('taille', a, w, h)
f = '../src/main/resources/assets/minecraft/atlases/blocks.json'
S = [x for x in json.load(open(f))['sources'] if ':items/' not in x['resource']]
S += [{'type': 'single', 'resource': a} for a in bon]
with open(f, 'w', newline='\n') as o:
    o.write('{\n  "sources": [\n    ' + ',\n    '.join(json.dumps(x) for x in S) + '\n  ]\n}\n')
print(faits, 'fiches', len(bon), 'images', tailles)

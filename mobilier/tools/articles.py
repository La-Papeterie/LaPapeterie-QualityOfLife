"""Articles du catalogue qui ne sont pas des meubles : objets des autres modules et de Flowcraft. Écrit mobilier/articles.json.
Le coût est lu dans la recette de l'objet : relancer ce script quand une recette change. Usage : python tools/articles.py   (depuis mobilier/)"""
import json, os
from collections import Counter
CATS = json.load(open('src/main/resources/mobilier/catalogue.json', encoding='utf8'))['categories']
RACINES = dict(multimedia='../multimedia/src/main/resources/data/multimedia/recipes/', electricity='../electricity/src/main/resources/data/electricity/recipes/',
               flowcraft='../../Flowcraft-Port/src/main/resources/data/flowcraft/recipes/', lapapeterie_mobilier='src/main/resources/data/lapapeterie_mobilier/recipes/')
A = []


def cle(i):
    if isinstance(i, list): i = i[0]
    return '#' + i['tag'] if 'tag' in i else i['item']


def rayon(cat, ns, lignes):
    for l in lignes.strip().split('\n'):
        i, phrase = l.split(' ', 1)
        f = RACINES[ns] + i + '.json'
        if not os.path.exists(f):
            print('sans recette :', ns, i)
            continue
        r = json.load(open(f, encoding='utf8'))
        c = Counter(cle(q) for q in r['ingredients']) if 'ingredients' in r else Counter(cle(r['key'][k]) for m in r['pattern'] for k in m if k != ' ')
        res = r['result']
        A.append(dict(id=f'{ns}:{i}', cat=CATS.index(cat), phrase=phrase.strip(), n=res.get('count', 1) if isinstance(res, dict) else 1, cout=dict(c)))


rayon('Multimédia', 'multimedia', '''
tv_flat Écran plat à poser sur un meuble
tv_flat_wall Écran plat à accrocher au mur
tv_large La grande, pour les soirées film
tv_large_wall La grande, accrochée au mur
tv Télé connectée, à poser
tv_wall Télé connectée, murale
tv_small Pour la cuisine ou la chambre
tv_small_wall La petite, au mur
remote Commande la télé de loin
box_internet Met la maison en Wi-Fi
airpods La musique rien que pour toi
iphone_noir Appels, messages, photos, applis
iphone_bleu Le même, en bleu océan
iphone_rose Le même, en rose
sim_card Donne un numéro au téléphone
pc_laptop Se pose partout
imprimante Imprime photos et documents
camera Surveille l'entrée
monitor Montre ce que voient les caméras
cinema_projector Le cinéma à la maison
speaker Du gros son
''')
rayon('Bricolage', 'electricity', '''
tool_case Relie prises, lampes et interrupteurs
multimeter Mesure la tension et le courant
electric_panel Le départ de toute l'installation
battery Garde le courant pour la nuit
solar_panel Du courant quand il fait jour
dynamo Du courant avec Create
outlet Pour brancher les appareils
switch_single Allume et éteint
switch_double Deux circuits, un seul boîtier
cable_1_5 Pour les lampes
cable_2_5 Pour les prises
cable_6 Pour le four et la plaque
cable_25 Du compteur au tableau
led_bulb Couleur et intensité au choix
halogen_bulb_warm Lumière chaude
overhead_line Se tend de poteau en poteau
line_anchor Accroche la ligne à la maison
pole_wood Porte la ligne dans la rue
''')
rayon('Bricolage', 'flowcraft', '''
pipe_wrench Démonte les tuyaux proprement
pvc_pipe L'arrivée d'eau
pvc_pipe_small Plus fin, pour la maison
waste_pipe Emporte l'eau usée
faucet Au mur, sur un tuyau
junction_box Relie Create à la plomberie
floor_drain Pour les sols mouillés
water_recycler Nettoie l'eau usée
hose Se branche au robinet, 32 blocs de long
hose_reel Range le tuyau d'arrosage
pressure_pump Cinq pressions, pour remplir vite
''')
rayon('Bricolage', 'lapapeterie_mobilier', '''
rouleau Peint les murs, face par face
pot_vide À remplir à l'établi de peinture
''')
open('src/main/resources/mobilier/articles.json', 'w', encoding='utf8', newline='\n').write(json.dumps(A, ensure_ascii=False))
print(len(A), 'articles')

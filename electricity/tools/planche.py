"""Planche des icônes, pour contrôler les modèles d'un coup d'œil. Usage : python tools/planche.py sortie.png [noms...]"""
import os, sys
from PIL import Image, ImageDraw
D = 'src/main/resources/assets/electricity/textures/item/'
noms = sys.argv[2:] or sorted(f[:-4] for f in os.listdir(D) if f.endswith('.png'))
k = 2 if len(noms) > 12 else 3
c = 128 * k
n = 7 if k == 2 else 4
im = Image.new('RGB', (n * c, -(-len(noms) // n) * (c + 16)), (118, 122, 128))
d = ImageDraw.Draw(im)
for i, x in enumerate(noms):
    t = Image.open(D + x + '.png').convert('RGBA').resize((c, c), Image.LANCZOS)
    im.paste(t, (i % n * c, i // n * (c + 16)), t)
    d.text((i % n * c + 6, i // n * (c + 16) + c), x, fill='white')
im.save(sys.argv[1])

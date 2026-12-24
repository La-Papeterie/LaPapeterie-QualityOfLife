# Ce qu'on peut planter dans les bacs et les pots. Modèle partagé par famille (tools/blender/plantes.py), couleur propre à chacun.
# Fleurs : nom, et la fleur du jeu dont on part (avec de la poudre d'os).
FLEURS = dict(rose=('Rose', 'poppy'), tulipe=('Tulipe', 'red_tulip'), lavande=('Lavande', 'allium'), marguerite=('Marguerite', 'oxeye_daisy'), hortensia=('Hortensia', 'blue_orchid'),
              tournesol=('Tournesol', 'sunflower'), lys=('Lys', 'lily_of_the_valley'), pensee=('Pensée', 'cornflower'))
PLANTES = [dict(id=f'{NS}:{i}', modele='fleur_' + i, fleur=True, vivace=True, n=1, graines=[f'{NS}:{i}']) for i in FLEURS]
VIVACES = ('rond', 'long', 'fin', 'baies')


def legume(id, modele, couleur, *graines, n=2):
    PLANTES.append(dict(id=id, modele='plante_' + modele, couleur=couleur, n=n, graines=[*graines, id], **(dict(vivace=True) if modele in VIVACES else {})))


M_, F_ = 'minecraft:', 'farmersdelight:'
for a in ((M_ + 'carrot', 'racine', 0xE8782A), (M_ + 'potato', 'tubercule', 0xC89A5E), (M_ + 'beetroot', 'racine', 0x8E1F3C, M_ + 'beetroot_seeds'), (M_ + 'wheat', 'epi', 0xDDB45A, M_ + 'wheat_seeds'),
          (M_ + 'pumpkin', 'courge', 0xE07A1E, M_ + 'pumpkin_seeds'), (M_ + 'melon', 'courge', 0x5E8F3A, M_ + 'melon_seeds'), (M_ + 'sweet_berries', 'baies', 0xC2202C),
          (F_ + 'tomato', 'rond', 0xD8301E, F_ + 'tomato_seeds'), (F_ + 'cabbage', 'chou', 0x9CC46A, F_ + 'cabbage_seeds'), (F_ + 'onion', 'bulbe', 0xD9A05A), (F_ + 'rice', 'epi', 0xE6D9A2)): legume(*a, **(dict(n=1) if a[1] == 'courge' else {}))
for f, l in dict(
        rond=dict(tomato=0xD8301E, tomatillo=0x9DBB3C, kiwi=0x8A6B3C), long=dict(bellpepper=0xD9351E, cucumber=0x4E8A34, eggplant=0x4A2456, zucchini=0x4F7F33),
        fin=dict(chile_pepper=0xC8281E, greenbean=0x5E9E3A, blackbean=0x3A2E36, soybean=0xB4B85A, pepper=0x3E3A34, coffee=0x9A2E22, olive=0x6E7A34, hops=0xA9C25E),
        salade=dict(lettuce=0x8DBB4A, spinach=0x3F7A34, kale=0x4B7750, basil=0x57963A, tea=0x5E8F42, mustard=0xC2B53A, rhubarb=0xB4524A),
        chou=dict(cabbage=0x9CC46A, artichoke=0x7C9A5E), fleurette=dict(broccoli=0x4F8A38, cauliflower=0xF0EAD6),
        racine=dict(radish=0xD0304E, turnip=0xE4D3E0, rutabaga=0xC9A15A), tubercule=dict(sweetpotato=0xB5562E, yam=0x8A5A3A, ginger=0xD2AA6A, turmeric=0xD98A20, peanut=0xC79A60),
        bulbe=dict(onion=0xD9A05A, garlic=0xF0E8DC, leek=0xE9EFD8, greenonion=0xDCE8C2, celery=0xA9CC74, asparagus=0x6E9E48), mais=dict(corn=0xF2C230),
        baies=dict(strawberry=0xD0202A, raspberry=0xC72E52, blackberry=0x2C1A34, blueberry=0x3E4F96, cranberry=0xA81C2C, currant=0xC4202E, elderberry=0x32203E, grape=0x5E2E6E),
        courge=dict(squash=0xE2B23C, cantaloupe=0xD9A968, honeydew=0xBBD07C, pineapple=0xD9A032), epi=dict(barley=0xD6BC6A, oat=0xDCC58A, rice=0xE6D9A2)).items():
    for i, c in l.items(): legume('croptopia:' + i, f, c, f'croptopia:{i}_seed', **(dict(n=1) if f == 'courge' else {}))

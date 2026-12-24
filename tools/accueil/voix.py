"""Voix qui raconte la cinématique d'accueil. Usage : python tools/accueil/voix.py   (edge-tts, numpy, soundfile ; Internet nécessaire)
Une phrase par chapitre de Cinematique.java, posée au début du chapitre. CHAP doit rester égal aux durées de Cinematique.java."""
import asyncio, io, pathlib
import edge_tts, numpy as np, soundfile as sf

VOIX, DEBIT = "fr-FR-RemyMultilingualNeural", "+0%"
AVANT, APRES = .6, .5  # silence en début et en fin de chapitre : le rideau passe
CHAP = [9.6, 9.6, 9.6, 7.2, 7.2, 9.6, 9.6, 7.2, 9.6, 7.2, 9.6, 7.2, 9.6, 14.4, 9.6, 7.2]
TEXTE = [
    "Bonjour, je suis Claude, et je vais vous expliquer votre potentiel dans votre nouvelle vie. Bienvenue à Los Peritos.",
    "Ici, vous choisissez qui vous êtes : votre nom, votre visage, votre coiffure, et votre style, parmi des centaines de vêtements.",
    "Votre téléphone fait presque tout : appels, messages, photos, GPS, banque. Il vous faut juste une carte SIM.",
    "Vous avez un compte en banque à votre nom, une carte et un code secret, pour payer dans tous les magasins.",
    "Trouvez un métier, formez-vous à l'école, ou devenez patron de votre propre entreprise.",
    "Prenez le volant, en voiture, à moto ou en camion. Immatriculez votre véhicule, faites le plein, et attention aux radars.",
    "Aménagez votre maison, avec près de deux cents meubles qui servent vraiment. Peignez les murs, choisissez les lumières : vous êtes chez vous.",
    "Raccordez l'eau et le courant, du compteur jusqu'à la prise : sans eux, rien ne marche.",
    "Fabriquez de vos mains, à l'établi, avec de vrais outils. Le livre des objets vous guide, et votre liste de courses reste à l'écran.",
    "Plantez, arrosez, récoltez, au rythme des quatre saisons, puis passez en cuisine.",
    "Et le soir, sortez : cinéma, boîte de nuit, casino, ou un tour au parc d'attractions. La ville ne dort jamais.",
    "Mangez, buvez, dormez, et gardez le moral : sortez, et voyez du monde.",
    "Ensuite, à vous de choisir : rester à Los Peritos, ou partir à la conquête de nouvelles terres, et y fonder votre propre ville.",
    "Avec MineColonies, posez votre hôtel de ville, et des colons arrivent. Logez-les, nourrissez-les, donnez-leur un métier : ils travaillent pour vous. Et formez des gardes, contre les pillards.",
    "Pour bien commencer, quatre choses : une carte bancaire, une carte SIM, un travail, puis une voiture en règle.",
    "Voilà, vous savez tout. Votre nouvelle vie commence maintenant.",
]


async def dit(s):
    b = b"".join([m["data"] async for m in edge_tts.Communicate(s, VOIX, rate=DEBIT).stream() if m["type"] == "audio"])
    x, sr = sf.read(io.BytesIO(b))
    x = x if x.ndim == 1 else x.mean(1)
    fort = np.flatnonzero(np.abs(x) > .01)
    return x[fort[0]:fort[-1] + 1], sr


async def tout(): return await asyncio.gather(*map(dit, TEXTE))

assert len(TEXTE) == len(CHAP)
sons = asyncio.run(tout())
SR = sons[0][1]
piste, debut, trop = np.zeros(int((sum(CHAP) + .5) * SR)), 0, []
for i, ((x, _), d) in enumerate(zip(sons, CHAP)):
    v = len(x) / SR
    print(f"{i:2} chapitre {d:4} s, voix {v:5.2f} s, reste {d - AVANT - APRES - v:5.2f}")
    if v > d - AVANT - APRES: trop.append(i)
    p = int((debut + AVANT) * SR)
    piste[p:p + len(x)] += x[:len(piste) - p]
    debut += d
piste *= .9 / np.abs(piste).max()
assert not trop, f"voix trop longue pour les chapitres {trop} : allonger CHAP ici et dans Cinematique.java"
sortie = pathlib.Path(__file__).parents[2] / "mobilier/src/main/resources/assets/lapapeterie_mobilier/sounds/accueil.ogg"
with sf.SoundFile(sortie, "w", SR, 1, format="OGG", subtype="VORBIS") as f:
    for i in range(0, len(piste), SR): f.write(piste[i:i + SR])  # d'un seul bloc, libsndfile plante sous Windows
print(SR, "Hz", sortie.stat().st_size // 1024, "Ko")

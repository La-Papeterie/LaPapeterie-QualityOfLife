"""Voix qui raconte la cinématique d'accueil. Usage : python tools/accueil/voix.py [voix] [sortie.ogg]   (edge-tts, numpy, soundfile ; Internet nécessaire)
Une phrase par chapitre de Cinematique.java, posée au début du chapitre, sur la musique. CHAP doit rester égal aux durées de Cinematique.java."""
import asyncio, io, pathlib, sys
import edge_tts, numpy as np, soundfile as sf

VOIX = sys.argv[1] if len(sys.argv) > 1 else "en-US-BrianMultilingualNeural"  # parle français
DEBIT, HAUTEUR = "+6%", "+5Hz"  # un peu plus vif et plus haut : plus joyeux
MUSIQUE = pathlib.Path(__file__).with_name("funin-and-sunin.mp3")  # hors de Git : https://incompetech.com, Kevin MacLeod, CC BY 4.0
SR = 44100
CHAP = [9.6, 9.6, 9.6, 7.2, 7.2, 9.6, 9.6, 7.2, 9.6, 7.2, 9.6, 7.2, 9.6, 14.4, 9.6, 7.2]
AVANT, APRES = .6, .5  # silence en début et en fin de chapitre : le rideau passe
TEXTE = [
    "Bonjour ! Je suis Claude, et je vais vous expliquer votre potentiel dans votre nouvelle vie ! Bienvenue à Los Peritos !",
    "Alors, qui allez-vous devenir ? Nom, visage, coiffure, style : amusez-vous, c'est vous qui décidez !",
    "Votre téléphone, c'est votre meilleur ami ! Appelez, repérez-vous, et gérez même votre argent !",
    "Et oui, vous avez un vrai compte en banque, avec une carte pour vous faire plaisir !",
    "Côté travail, apprenez un métier à l'école, ou lancez votre propre entreprise !",
    "Envie de bouger ? Allez, en voiture ! Pensez juste à l'immatriculer, et souriez aux radars !",
    "Et le soir, quel bonheur de rentrer chez soi, dans une maison décorée exactement comme vous l'aimez !",
    "Pensez à l'eau et au courant, sinon la soirée sera un peu sombre !",
    "Vous aimez bricoler ? Super ! À l'établi, un livre vous guide pas à pas, et tout devient facile !",
    "Dehors, les saisons défilent, et votre jardin change avec elles !",
    "Et pour s'amuser, la ville ne dort jamais ! Cinéma, casino, boîte de nuit, il y en a pour tous les goûts !",
    "Mais prenez soin de vous ! Mangez bien, dormez bien, et voyez du monde !",
    "Et maintenant, le grand choix ! Rester vivre à Los Peritos, ou partir fonder votre propre ville !",
    "Si l'aventure vous tente, MineColonies est là pour ça ! Posez votre hôtel de ville, et des colons vous rejoindront ! Offrez-leur un toit et un métier, et ils feront grandir la ville avec vous ! Et prévoyez quelques gardes !",
    "Pour bien démarrer, allez à la banque, puis à la mairie pour faire vos papiers ! Ensuite, explorez le monde, et faites votre choix !",
    "Voilà, vous savez tout ! Amusez-vous bien, et très belle vie à vous !",
]


async def dit(s):
    for essai in range(5):  # le service refuse parfois une phrase
        try:
            b = b"".join([m["data"] async for m in edge_tts.Communicate(s, VOIX, rate=DEBIT, pitch=HAUTEUR).stream() if m["type"] == "audio"])
            break
        except edge_tts.exceptions.NoAudioReceived:
            if essai == 4: raise
            await asyncio.sleep(1 + essai)
    x, sr = sf.read(io.BytesIO(b))
    x = x if x.ndim == 1 else x.mean(1)
    fort, bord = np.flatnonzero(np.abs(x) > .01), int(.1 * sr)
    x = x[max(0, fort[0] - bord):fort[-1] + bord].copy()  # garde le souffle : une coupe nette s'entend
    x[:bord // 2] *= np.linspace(0, 1, bord // 2)
    x[-bord // 2:] *= np.linspace(1, 0, len(x[-bord // 2:]))
    n = round(len(x) * SR / sr)
    x = np.fft.irfft(np.fft.rfft(x), n)  # passe à la fréquence de la musique
    return x * .1 / np.sqrt((x ** 2).mean())  # même volume d'une phrase à l'autre


async def tout(): return await asyncio.gather(*map(dit, TEXTE))

assert len(TEXTE) == len(CHAP)
sons = asyncio.run(tout())
piste, debut, trop = np.zeros(int((sum(CHAP) + .5) * SR)), 0, []
for i, (x, d) in enumerate(zip(sons, CHAP)):
    v = len(x) / SR
    print(f"{i:2} chapitre {d:4} s, voix {v:5.2f} s, reste {d - AVANT - APRES - v:5.2f}")
    if v > d - AVANT - APRES: trop.append(i)
    p = int((debut + AVANT) * SR)
    piste[p:p + len(x)] += x[:len(piste) - p]
    debut += d
assert not trop, f"voix trop longue pour les chapitres {trop} : allonger CHAP ici et dans Cinematique.java"
# la musique reste légère, et baisse encore pendant qu'il parle
k = int(.35 * SR)
somme = np.cumsum(np.pad((np.abs(piste) > .01).astype(float), (k, k)))
parle = np.clip((somme[k + k // 2:-(k - k // 2)] - somme[k // 2:-(k + k - k // 2)]) / k * 1.6, 0, 1)
S = sf.read(MUSIQUE, frames=len(piste))[0] * (.2 - .11 * parle[:, None])
S *= np.clip((len(S) - np.arange(len(S))) / (3 * SR), 0, 1)[:, None]  # s'éteint avec l'image
S += piste[:, None] * .9 / np.abs(piste).max()
S *= min(1, .95 / np.abs(S).max())
sortie = pathlib.Path(sys.argv[2]) if len(sys.argv) > 2 else pathlib.Path(__file__).parents[2] / "mobilier/src/main/resources/assets/lapapeterie_mobilier/sounds/accueil.ogg"
with sf.SoundFile(sortie, "w", SR, 2, format="OGG", subtype="VORBIS") as f:
    for i in range(0, len(S), SR): f.write(S[i:i + SR])  # d'un seul bloc, libsndfile plante sous Windows
print(SR, "Hz", sortie.stat().st_size // 1024, "Ko")

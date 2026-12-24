"""Bande son de la cinématique d'accueil : narration (ElevenLabs, voix « Hugo - Punchy French Creator ») sur la musique. Usage : python tools/accueil/voix.py   (numpy, soundfile)
Un paragraphe par chapitre de Cinematique.java, posé au début du chapitre. CHAP doit rester égal aux durées de Cinematique.java.
Les deux MP3 ne sont pas dans Git : narration.mp3 est l'enregistrement de Bready, funin-and-sunin.mp3 vient de https://incompetech.com (Kevin MacLeod, CC BY 4.0)."""
import pathlib
import numpy as np, soundfile as sf

ICI, SR = pathlib.Path(__file__).parent, 44100
AVANT, APRES = .6, .5  # silence en début et en fin de chapitre : le rideau passe
CHAP = [9.6, 9.6, 9.6, 7.2, 9.6, 9.6, 9.6, 9.6, 7.2, 9.6, 7.2, 9.6, 7.2, 9.6, 9.6, 9.6, 14.4, 9.6, 7.2]
# fin de chaque paragraphe dans narration.mp3, au milieu du silence ; paragraphes dans l'ordre des chapitres
COUPES = [0, 6.33, 12.35, 17.54, 21.71, 29.25, 35.32, 41.33, 46.61, 50.02, 55.56, 59.35, 65.32, 69.35, 74.73, 79.62, 85.24, 96.1, 102.34, 1e9]
# Bonjour, je suis Claude... | qui allez-vous devenir | téléphone | banque | métier | voiture | logement | maison | eau et courant | établi | saisons
# | la ville ne dort jamais | prenez soin de vous | un accident | la police | le grand choix | MineColonies | banque, mairie, explorer, choisir | belle vie à vous

voix, sr = sf.read(ICI / "narration.mp3")
assert sr == SR and len(COUPES) == len(CHAP) + 1
voix = voix if voix.ndim == 1 else voix.mean(1)
voix *= .1 / np.sqrt((voix ** 2).mean())
piste, debut, trop, bord = np.zeros(int((sum(CHAP) + .5) * SR)), 0, [], int(.05 * SR)
for i, d in enumerate(CHAP):
    x = voix[int(COUPES[i] * SR):int(min(COUPES[i + 1] * SR, len(voix)))]
    fort = np.flatnonzero(np.abs(x) > .01)
    x = x[max(0, fort[0] - 2 * bord):fort[-1] + 2 * bord].copy()  # garde le souffle
    x[:bord] *= np.linspace(0, 1, bord)
    x[-bord:] *= np.linspace(1, 0, bord)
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
S = sf.read(ICI / "funin-and-sunin.mp3", frames=len(piste))[0] * (.2 - .11 * parle[:, None])
S *= np.clip((len(S) - np.arange(len(S))) / (3 * SR), 0, 1)[:, None]  # s'éteint avec l'image
S += piste[:, None] * 1.2
S = np.where(np.abs(S) > .7, np.sign(S) * (.7 + .25 * np.tanh((np.abs(S) - .7) / .25)), S)  # arrondit les rares crêtes
sortie = ICI.parents[1] / "mobilier/src/main/resources/assets/lapapeterie_mobilier/sounds/accueil.ogg"
with sf.SoundFile(sortie, "w", SR, 2, format="OGG", subtype="VORBIS") as f:
    for i in range(0, len(S), SR): f.write(S[i:i + SR])  # d'un seul bloc, libsndfile plante sous Windows
print(SR, "Hz", sortie.stat().st_size // 1024, "Ko, crêtes arrondies : %.3f %%" % (100 * (np.abs(piste) * 1.2 > .7).mean()))

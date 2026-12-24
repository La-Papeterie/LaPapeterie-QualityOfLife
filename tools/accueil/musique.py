"""Musique de la cinématique d'accueil, composée ici (aucun son repris ailleurs). Usage : python tools/accueil/musique.py   (numpy et soundfile)
100 à la minute : un temps = 0,6 s, une mesure = 2,4 s. Les chapitres de Cinematique.java tombent sur ces mesures."""
import numpy as np, soundfile as sf
SR, T = 44100, .6
CHAP = [9.6, 9.6, 9.6, 7.2, 7.2, 9.6, 9.6, 7.2, 9.6, 7.2, 9.6, 7.2, 9.6, 14.4, 9.6, 7.2]
FIN = sum(CHAP)
N = int((FIN + 3) * SR)
G, D = np.zeros(N), np.zeros(N)
rng = np.random.default_rng(7)


def pose(s, t, vol=1, pan=0):
    i = int(t * SR)
    s = s[:max(0, N - i)]
    G[i:i + len(s)] += s * vol * np.cos((pan + 1) * np.pi / 4) * 1.41
    D[i:i + len(s)] += s * vol * np.sin((pan + 1) * np.pi / 4) * 1.41


def hz(n): return 440 * 2 ** ((n - 69) / 12)
def axe(d): return np.arange(int(d * SR)) / SR


def doux(x, k):
    """Passe-bas léger, par moyenne glissante répétée."""
    for _ in range(2):
        x = np.convolve(x, np.ones(k) / k, 'same')
    return x


def nappe(n, d):
    t = axe(d + .8)
    s = sum(((t * hz(n) * (1 + e)) % 1 * 2 - 1) for e in (-.004, .0005, .005)) / 3
    env = np.minimum(1, t / .5) * np.clip((d + .8 - t) / .8, 0, 1)
    return doux(s, 26) * env


def corde(n, d=.9):
    """Note pincée, ronde."""
    t = axe(d)
    f = hz(n)
    return (np.sin(2 * np.pi * f * t) + .45 * np.sin(4 * np.pi * f * t) * np.exp(-t * 9) + .2 * np.sin(6 * np.pi * f * t) * np.exp(-t * 16)) * np.exp(-t * 5) * np.minimum(1, t / .004)


def basse(n, d):
    t = axe(d)
    f = hz(n)
    return np.tanh(1.6 * (np.sin(2 * np.pi * f * t) + .25 * np.sin(4 * np.pi * f * t))) * np.minimum(1, t / .01) * np.clip((d - t) / .06, 0, 1)


def grosse():
    t = axe(.38)
    return np.sin(2 * np.pi * (48 * t + 9.5 * (1 - np.exp(-t * 28)))) * np.exp(-t * 9)


def claque():
    t = axe(.26)
    b = rng.standard_normal(len(t))
    return (b - doux(b, 9)) * np.exp(-t * 20) * .7


def charley(d=.05):
    t = axe(d)
    b = rng.standard_normal(len(t))
    return (b - doux(b, 3)) * np.exp(-t * 90)


def souffle(d=1.1):
    """Montée d'air avant un changement de chapitre."""
    t = axe(d)
    b = rng.standard_normal(len(t))
    return (doux(b, 5) - doux(b, 60)) * (t / d) ** 2.6 * np.clip((d - t) / .05, 0, 1)


def impact():
    t = axe(1.8)
    return np.sin(2 * np.pi * (38 * t + 5 * (1 - np.exp(-t * 14)))) * np.exp(-t * 2.6) + doux(rng.standard_normal(len(t)), 7) * np.exp(-t * 6) * .5


# la mineur, fa, do, sol ; puis ré mineur, fa, la mineur, sol
A = [(57, 60, 64, 71), (53, 57, 60, 67), (55, 60, 64, 67), (55, 59, 62, 69)]
B = [(50, 57, 60, 65), (53, 57, 60, 64), (57, 60, 64, 67), (55, 59, 62, 67)]
MEL = [76, 79, 81, 79, 76, 74, 72, 74, 76, 72, 69, 72, 74, 76, 74, 71]
debuts = np.concatenate([[0], np.cumsum(CHAP)])
mesures = int(round(FIN / 2.4))
for m in range(mesures):
    t0 = m * 2.4
    c = int(np.searchsorted(debuts, t0 + .01) - 1)
    intro, sortie = c == 0, c == len(CHAP) - 1
    accord = (B if c in (5, 6, 9, 10, 12) else A)[m % 4]
    fort = c in (4, 5, 8, 10, 13, 14)
    for n in accord:
        pose(nappe(n, 2.4), t0, .085 if not fort else .1, (n % 5 - 2) * .22)
        pose(nappe(n + 12, 2.4), t0, .03, (n % 3 - 1) * .5)
    # arpège
    if not (intro and m < 2):
        for k in range(8):
            n = accord[(k * 3 + (k // 4)) % 4] + 12 * (1 + (k % 3 == 2))
            pose(corde(n), t0 + k * T / 2, .1 if k % 2 == 0 else .07, np.sin(k * 1.3) * .5)
    if not intro and not sortie:
        r = accord[0] - 24 if accord[0] > 52 else accord[0] - 12
        for d, l in ((0, .8), (1.5, .4), (2, .5), (3, .7)):
            pose(basse(r, l * T), t0 + d * T, .2)
        for b in range(4):
            if b % 2 == 0 or fort and b == 3: pose(grosse(), t0 + b * T, .5)
            if b % 2 == 1: pose(claque(), t0 + b * T, .16)
            for q in (0, .5):
                pose(charley(.09 if q else .04), t0 + (b + q) * T, .1 if q else .06, .3)
        if fort:
            for k in range(4):
                pose(corde(MEL[(m * 4 + k) % 16], 1.2), t0 + (k + (.5 if k % 2 else 0)) * T, .12, -.15)
                pose(corde(MEL[(m * 4 + k) % 16], 1.2), t0 + (k + (.5 if k % 2 else 0)) * T + .45, .04, .5)
    elif intro and m >= 2:
        for k in range(8): pose(charley(), t0 + k * T / 2, .02 * k)
for i, t in enumerate(debuts[1:-1]):
    pose(souffle(), t - 1.05, .22, (-1) ** i * .4)
    pose(impact(), t, .3)
pose(impact(), 1.2, .35)
for n in (57, 64, 69, 72, 76): pose(nappe(n, 2), FIN - 1, .07)
S = np.stack([G, D], 1)
# écho court, puis limiteur doux
e = np.zeros_like(S)
for r, g in ((.093, .16), (.151, .12), (.243, .09), (.391, .06)):
    k = int(r * SR)
    e[k:] += S[:-k, ::-1] * g
S = np.tanh((S + e) * 1.5) * .82
f = np.minimum(1, np.arange(N) / (.05 * SR)) * np.clip((N - np.arange(N)) / (3 * SR), 0, 1)
S *= f[:, None]
print('durée', N / SR, 'fin', FIN, 'crête', abs(S).max(), 'rms', (S ** 2).mean() ** .5)
with sf.SoundFile('mobilier/src/main/resources/assets/lapapeterie_mobilier/sounds/accueil.ogg', 'w', SR, 2, format='OGG', subtype='VORBIS') as o:
    for i in range(0, N, SR): o.write(S[i:i + SR].astype('float32'))

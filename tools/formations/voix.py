"""Voix des livres de formation. Usage : python tools/formations/voix.py [metier ...]   (numpy, soundfile) ; « essai » vérifie la découpe.
Bready enregistre chaque narration/<metier>.txt d'un bloc et pose narration/<metier>.mp3 à côté (hors de Git). Un paragraphe = une double page.
Écrit sounds/formation/<metier>_<page>.ogg et les événements formation.<metier>.<page> de sounds.json. Un livre sans MP3 garde ses pistes, ou reste muet."""
import json, pathlib, re, sys
import numpy as np, soundfile as sf

ICI = pathlib.Path(__file__).parent
TEXTES = ICI / "narration"
ASSETS = ICI.parents[1] / "multimedia/src/main/resources/assets/multimedia"


def paragraphes(p): return re.split(r"\n\s*\n", re.sub(r"\[[^\]]*\] ?", "", p.read_text(encoding="utf-8")).strip())  # sans les tons [entre crochets] d'ElevenLabs, qui ne se disent pas


def silences(x, sr):
    """(début, fin) en secondes des silences de plus de 0,3 s, hors bords."""
    pas = int(.02 * sr)
    e = np.sqrt((x[:len(x) // pas * pas].reshape(-1, pas) ** 2).mean(1))
    calme = np.concatenate([[False], e < max(.004, e.max() * .02), [False]])
    d, f = np.flatnonzero(~calme[:-1] & calme[1:]), np.flatnonzero(calme[:-1] & ~calme[1:])
    return [(a * .02, b * .02) for a, b in zip(d, f) if b - a >= 15 and a > 0 and b < len(e)]


def coupes(x, sr, textes):
    """Une coupe entre deux paragraphes : près de l'endroit attendu d'après la longueur du texte, et dans un long silence."""
    s, total = silences(x, sr), len(x) / sr
    n = len(textes) - 1
    if len(s) < n: raise SystemExit(f"{len(s)} silences pour {n} coupes")
    fin = np.cumsum([len(t) for t in textes]) / sum(map(len, textes)) * total
    cout = np.array([[(abs((a + b) / 2 - fin[k]) / total * len(textes)) ** 2 * 4 - min(b - a, 2.5) for a, b in s] for k in range(n)])
    best, vient = np.full((n, len(s)), np.inf), np.zeros((n, len(s)), int)
    best[0] = cout[0]
    for k in range(1, n):
        for j in range(k, len(s)):
            i = int(best[k - 1][:j].argmin())
            best[k][j], vient[k][j] = best[k - 1][i] + cout[k][j], i
    j, r = int(best[-1].argmin()), []
    for k in range(n - 1, -1, -1):
        r.append(s[j]); j = vient[k][j]
    return r[::-1]


def livre(m):
    t = paragraphes(TEXTES / f"{m}.txt")
    x, sr = sf.read(TEXTES / f"{m}.mp3")
    x = x if x.ndim == 1 else x.mean(1)
    c = coupes(x, sr, t)
    bords = [0] + [int((a + b) / 2 * sr) for a, b in c] + [len(x)]
    x = x * (.1 / np.sqrt((x ** 2).mean()))
    (ASSETS / "sounds/formation").mkdir(parents=True, exist_ok=True)
    debits = []
    for i, p in enumerate(t):
        y = x[bords[i]:bords[i + 1]]
        fort = np.flatnonzero(np.abs(y) > .01)
        b = int(.05 * sr)
        y = y[max(0, fort[0] - 2 * b):fort[-1] + 4 * b].copy()
        y[:b] *= np.linspace(0, 1, b); y[-b:] *= np.linspace(1, 0, b)
        y = np.where(np.abs(y) > .7, np.sign(y) * (.7 + .25 * np.tanh((np.abs(y) - .7) / .25)), y)
        y = np.concatenate([np.zeros(int(.35 * sr)), y])  # la page finit de se poser
        with sf.SoundFile(ASSETS / f"sounds/formation/{m}_{i}.ogg", "w", sr, 1, format="OGG", subtype="VORBIS", compression_level=.7) as f:
            for k in range(0, len(y), sr): f.write(y[k:k + sr])
        debits.append(len(p) / (len(y) / sr))
        coupe = f", silence de {c[i][1] - c[i][0]:.1f} s" if i < len(c) else ""
        print(f"{m} {i} : {len(y) / sr:5.1f} s, {debits[-1]:4.1f} caractères/s{coupe}")
    moyen = float(np.median(debits))
    for i, d in enumerate(debits):
        if not .7 < d / moyen < 1.4: print(f"  À ÉCOUTER : {m} {i}, débit inhabituel, la coupe est peut-être mal placée")


def evenements():
    p = ASSETS / "sounds.json"
    s = {k: v for k, v in json.loads(p.read_text(encoding="utf-8")).items() if not k.startswith("formation.")}
    for f in sorted((ASSETS / "sounds/formation").glob("*.ogg")):
        m, i = f.stem.rsplit("_", 1)
        s[f"formation.{m}.{i}"] = {"sounds": [{"name": f"multimedia:formation/{f.stem}", "stream": True}]}
    p.write_text(json.dumps(s, indent=1, ensure_ascii=False) + "\n", encoding="utf-8", newline="\n")


def essai():
    sr, g = 8000, np.random.default_rng(1)
    textes, x, vrai = ["a" * 100, "b" * 300, "c" * 60, "d" * 200], [], []
    for i, t in enumerate(textes):
        for k in range(0, len(t), 50):  # des phrases, séparées par des pauses courtes
            x += [g.normal(0, .1, int(3.3 * sr)), np.zeros(int(.45 * sr))]
        x[-1] = np.zeros(int(1.0 * sr))
        vrai.append(sum(map(len, x)) / sr - .5)
    r = [(a + b) / 2 for a, b in coupes(np.concatenate(x[:-1]), sr, textes)]
    assert np.allclose(r, vrai[:-1], atol=.1), (r, vrai)
    print("découpe vérifiée")


if __name__ == "__main__":
    a = sys.argv[1:]
    if a == ["essai"]: essai()
    else:
        for m in a or sorted(f.stem for f in TEXTES.glob("*.mp3")): livre(m)
        evenements()

"""Voix des livres de formation. Usage : python tools/formations/voix.py [metier ...]   (numpy, soundfile, vosk) ; « essai » vérifie la découpe.
Bready enregistre chaque narration/<metier>.txt d'un bloc et pose narration/<metier>.mp3 à côté (hors de Git). Un paragraphe = une double page.
Écrit sounds/formation/<metier>_<page>.ogg et les événements formation.<metier>.<page> de sounds.json. Un livre sans MP3 garde ses pistes, ou reste muet."""
import difflib, json, pathlib, re, sys, unicodedata, zipfile
import numpy as np, soundfile as sf

ICI = pathlib.Path(__file__).parent
TEXTES = ICI / "narration"
ASSETS = ICI.parents[1] / "multimedia/src/main/resources/assets/multimedia"


def paragraphes(p): return re.split(r"\n\s*\n", re.sub(r"\[[^\]]*\] ?", "", p.read_text(encoding="utf-8")).strip())  # sans les tons [entre crochets] d'ElevenLabs, qui ne se disent pas


def mots(s): return re.findall(r"[a-z0-9]+", unicodedata.normalize("NFD", s.lower()).encode("ascii", "ignore").decode())


def ecoute(x, sr):
    """[(mot, début, fin)] reconnus par le modèle français de Lumi. Les pauses entre pages sont trop courtes pour couper au seul silence."""
    from vosk import KaldiRecognizer, Model, SetLogLevel
    SetLogLevel(-1)
    ou = ICI.parents[1] / "build/vosk"
    if not ou.exists(): zipfile.ZipFile(ICI.parents[1] / "lumi_assets/assets/multimedia/lumi/model.zip").extractall(ou)
    r = KaldiRecognizer(Model(str(next(d.parent for d in ou.rglob("am")))), 16000)
    r.SetWords(True)
    y = np.interp(np.arange(0, len(x), sr / 16000), np.arange(len(x)), np.convolve(x, np.ones(3) / 3, "same"))
    b, l = (np.clip(y / np.abs(y).max() * .9, -1, 1) * 32767).astype("<i2").tobytes(), []
    for k in range(0, len(b), 8000):
        if r.AcceptWaveform(b[k:k + 8000]): l += json.loads(r.Result()).get("result", [])
    l += json.loads(r.FinalResult()).get("result", [])
    return [(t, w["start"], w["end"]) for w in l for t in mots(w["word"])]


def calme(x, sr, a, b):
    """Milieu du plus long passage calme entre deux instants."""
    pas = int(.01 * sr)
    y = x[int(a * sr):int(b * sr)]
    e = np.sqrt((y[:len(y) // pas * pas].reshape(-1, pas) ** 2).mean(1))
    if not len(e): return (a + b) / 2
    bas = np.concatenate([[False], e < max(.004, np.abs(x).max() * .02), [False]])
    d, f = np.flatnonzero(~bas[:-1] & bas[1:]), np.flatnonzero(bas[:-1] & ~bas[1:])
    if not len(d): return a + int(e.argmin()) * .01
    k = int((f - d).argmax())
    return a + (d[k] + f[k]) / 2 * .01


def coupes(x, sr, textes, entendus):
    """Une coupe entre deux paragraphes : entre le dernier mot de l'un et le premier de l'autre."""
    dits = [(m, i) for i, t in enumerate(textes) for m in mots(t)]
    blocs = difflib.SequenceMatcher(None, [m for m, _ in dits], [h[0] for h in entendus], autojunk=False).get_matching_blocks()
    ou = {a + k: entendus[b + k] for a, b, n in blocs for k in range(n)}
    print(f"mots reconnus : {len(ou)} sur {len(dits)}")
    r = []
    for i in range(1, len(textes)):
        debut = next(k for k, d in enumerate(dits) if d[1] == i)
        a, b = max(k for k in ou if k < debut), min(k for k in ou if k >= debut)
        if b - a > 5: print(f"  À ÉCOUTER : début de la page {i}, {b - a - 1} mots non reconnus autour de la coupe")
        r.append(calme(x, sr, ou[a][2] - .05, ou[b][1] + .05))
    return r


def livre(m):
    t = paragraphes(TEXTES / f"{m}.txt")
    x, sr = sf.read(TEXTES / f"{m}.mp3")
    x = x if x.ndim == 1 else x.mean(1)
    bords = [0] + [int(c * sr) for c in coupes(x, sr, t, ecoute(x, sr))] + [len(x)]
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
        print(f"{m} {i} : {len(y) / sr:5.1f} s, {debits[-1]:4.1f} caractères/s")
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
    textes, x, vus, vrai, t = ["un deux trois", "quatre cinq six sept", "huit neuf"], [], [], [], 0
    for i, p in enumerate(textes):
        if i: vrai.append(t - .15)
        for m in p.split():
            if m not in ("trois", "six"): vus.append((m, t, t + .4))  # un mot mal entendu juste avant la coupe
            x += [g.normal(0, .1, int(.4 * sr)), np.zeros(int(.1 * sr))]
            t += .5
        x.append(np.zeros(int(.2 * sr)))  # la pause entre deux pages est à peine plus longue
        t += .2
    r = coupes(np.concatenate(x), sr, textes, vus)
    assert np.allclose(r, vrai, atol=.05), (r, vrai)
    print("découpe vérifiée")


if __name__ == "__main__":
    a = sys.argv[1:]
    if a == ["essai"]: essai()
    else:
        for m in a or sorted(f.stem for f in TEXTES.glob("*.mp3")): livre(m)
        evenements()

"""Vérifie qu'un nouveau jar Quality of Life ne perd rien par rapport à d'anciens jars.

Usage : python tools/comparer.py nouveau.jar ancien1.jar [ancien2.jar ...]
Compare les fichiers, le contenu des ressources, les classes, les identifiants écrits dans le code
(blocs, objets, noms de sauvegarde), les mixins et leur refmap.
"""
import json, re, struct, sys, zipfile

sys.stdout.reconfigure(encoding="utf-8")
new = zipfile.ZipFile(sys.argv[1])
names = {n for n in new.namelist() if not n.endswith("/")}
IGNORE = re.compile(r"^(META-INF/|fabric\.mod\.json$|pack\.mcmeta$|.*\.accesswidener$|.*refmap\.json$)")
bad = 0


def strings(data):
    """Chaînes constantes d'une classe Java (celles que le programme utilise vraiment)."""
    n = struct.unpack(">H", data[8:10])[0]
    p, i, utf, refs = 10, 1, {}, []
    while i < n:
        t = data[p]
        if t == 1:
            size = struct.unpack(">H", data[p + 1:p + 3])[0]
            utf[i] = data[p + 3:p + 3 + size].decode("utf-8", "replace")
            p += 3 + size
        elif t in (3, 4, 9, 10, 11, 12, 17, 18):
            p += 5
        elif t in (5, 6):
            p += 9
            i += 1
        elif t == 15:
            p += 4
        else:
            if t == 8:
                refs.append(struct.unpack(">H", data[p + 1:p + 3])[0])
            p += 3
        i += 1
    return {utf[r] for r in refs}


def norm(name, data):
    if name.endswith(".json"):
        try:
            d = json.loads(data.decode("utf-8-sig"), strict=False)
            if name.endswith("mixins.json"):
                d.pop("refmap", None)
            return d
        except ValueError:
            pass
    return data.replace(b"\r\n", b"\n") if name.endswith((".txt", ".json", ".mcmeta", ".lang")) else data


for path in sys.argv[2:]:
    old = zipfile.ZipFile(path)
    meta = json.loads(old.read("fabric.mod.json").decode("utf-8"), strict=False)
    missing, changed, texts, count = [], [], [], 0
    for n in old.namelist():
        if n.endswith("/") or IGNORE.match(n):
            continue
        count += 1
        if n not in names:
            missing.append(n)
        elif n.endswith(".class"):
            lost = strings(old.read(n)) - strings(new.read(n))
            if lost:
                texts.append((n, sorted(lost)[:3]))
        elif "/tags/" in n:
            if not set(map(str, json.loads(old.read(n))["values"])) <= set(map(str, json.loads(new.read(n))["values"])):
                changed.append(n)
        elif norm(n, old.read(n)) != norm(n, new.read(n)):
            changed.append(n)
    ref = [n for n in old.namelist() if n.endswith("refmap.json")]
    new_ref = json.loads(new.read(next(n for n in names if n.endswith("refmap.json"))))["mappings"]
    lost_ref = [c for r in ref for c, v in json.loads(old.read(r))["mappings"].items() if new_ref.get(c) != v]
    nested = [j["file"] for j in meta.get("jars", [])]
    lost_nested = [j for j in nested if j not in names]
    print(f"{meta['id']} {meta['version']} : {count} fichiers, absents {len(missing)}, ressources différentes {len(changed)}, "
          f"textes de code perdus {len(texts)}, mixins différents {len(lost_ref)}, bibliothèques absentes {len(lost_nested)}")
    for x in (missing + changed + texts + lost_ref + lost_nested)[:15]:
        print("   ", x)
    bad += len(missing) + len(changed) + len(texts) + len(lost_ref) + len(lost_nested)
print("Rien de perdu." if not bad else f"{bad} différence(s) à examiner.")
sys.exit(bool(bad))

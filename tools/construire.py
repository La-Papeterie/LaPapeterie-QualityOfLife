"""Fabrique le jar Quality of Life à partir de la dernière release Fabric de chaque module.

Usage : python tools/construire.py   (il faut `gh` connecté à GitHub)
Résultat : build/lapapeterie_qualityoflife-fabric-<version>.jar et build/versions.md
Les jars des modules sont inclus sans aucune modification : identifiants et données du monde restent les mêmes.
"""
import hashlib, io, json, pathlib, subprocess, sys, zipfile

sys.stdout.reconfigure(encoding="utf-8")
ROOT = pathlib.Path(__file__).resolve().parent.parent
BUILD = ROOT / "build"
conf = json.loads((ROOT / "modules.json").read_text(encoding="utf-8"))
version = conf["version"]


def gh(*args):
    return subprocess.run(["gh", *args], check=True, capture_output=True).stdout


found = []
for m in conf["modules"]:
    repo = "La-Papeterie/" + m["depot"]
    rel = json.loads(gh("release", "view", "-R", repo, "--json", "tagName,assets"))
    names = [a["name"] for a in rel["assets"] if "-fabric-" in a["name"] and a["name"].endswith(".jar")]
    if len(names) != 1:
        sys.exit(f"{repo} {rel['tagName']} : un seul jar Fabric attendu, trouvé {names}")
    dest = BUILD / "modules" / rel["tagName"] / names[0]
    if not dest.exists():
        dest.parent.mkdir(parents=True, exist_ok=True)
        gh("release", "download", rel["tagName"], "-R", repo, "-p", names[0], "-D", str(dest.parent))
    data = dest.read_bytes()
    meta = json.loads(zipfile.ZipFile(io.BytesIO(data)).read("fabric.mod.json").decode("utf-8"), strict=False)
    if meta["id"] != m["id"]:
        sys.exit(f"{names[0]} : identifiant {meta['id']} au lieu de {m['id']}. Les blocs du monde seraient perdus.")
    found.append((m, meta["version"], names[0], data))
    print(f"{m['id']} {meta['version']}")

mod = {
    "schemaVersion": 1,
    "id": "lapapeterie_qualityoflife",
    "version": version,
    "name": "La Papeterie - Quality of Life",
    "description": "Un seul fichier pour Multimédia and More, PersoManager, Économie, Véhicules et Temps. Chaque mod garde son nom, sa page et ses données.",
    "authors": ["Bready", "Yahiito"],
    "contact": {"sources": "https://github.com/La-Papeterie/LaPapeterie-QualityOfLife"},
    "license": "All Rights Reserved",
    "environment": "*",
    "jars": [{"file": "META-INF/jars/" + f} for _, _, f, _ in found],
    # Sans ces lignes, Fabric ignorerait en silence un module qui ne peut pas démarrer, et ses blocs
    # disparaîtraient du monde. Avec, le jeu refuse de démarrer et dit ce qui manque.
    "depends": {
        "fabricloader": ">=0.15.0", "fabric-api": "*", "minecraft": "~1.20.1", "java": ">=17",
        "trinkets": "*", "mts": "*",
        **{m["id"]: ">=" + v for m, v, _, _ in found},
    },
}
out = BUILD / f"lapapeterie_qualityoflife-fabric-{version}.jar"
with zipfile.ZipFile(out, "w", zipfile.ZIP_STORED) as z:
    z.writestr("META-INF/MANIFEST.MF", "Manifest-Version: 1.0\r\n\r\n")
    z.writestr("fabric.mod.json", json.dumps(mod, ensure_ascii=False, indent=2))
    for _, _, f, data in found:
        z.writestr("META-INF/jars/" + f, data)

# Contrôle : chaque module inclus est identique à sa release.
with zipfile.ZipFile(out) as z:
    for _, _, f, data in found:
        assert hashlib.sha256(z.read("META-INF/jars/" + f)).digest() == hashlib.sha256(data).digest(), f

rows = "\n".join(f"| {m['nom']} | {v} |" for m, v, _, _ in found)
(BUILD / "versions.md").write_text(f"| Module | Version |\n|---|---|\n{rows}\n", encoding="utf-8")
print(f"{out}  {out.stat().st_size / 1048576:.0f} Mo, modules identiques à leurs releases")

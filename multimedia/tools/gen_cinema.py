"""Cinéma : textures, modèles, blockstates, butins, recettes, langues et tags. Relancer : python tools/gen_cinema.py [aperçu.png]"""
import json, math, os, random, sys
from PIL import Image, ImageDraw, ImageFilter, ImageChops
HERE = os.path.dirname(os.path.abspath(__file__))
R = os.path.join(HERE, "..", "src", "main", "resources")
A, D = os.path.join(R, "assets", "multimedia"), os.path.join(R, "data", "multimedia")
COMMON = os.path.join(HERE, "..", "..", "src", "main", "resources", "data", "minecraft", "tags", "blocks", "mineable")
rnd = random.Random(7)
N = 128

def out(p, j):
    os.makedirs(os.path.dirname(p), exist_ok=True)
    open(p, "w", encoding="utf8", newline="\n").write(json.dumps(j, ensure_ascii=False, indent=1) + "\n")

def save(im, name):
    im.convert("RGBA").save(os.path.join(A, "textures", "block", name + ".png"), optimize=True)

def noise(im, amt):
    px = im.load()
    for y in range(im.height):
        for x in range(im.width):
            k = rnd.randint(-amt, amt); c = px[x, y]
            px[x, y] = tuple(max(0, min(255, v + k)) for v in c[:3]) + (255,)
    return im

def flat(c, amt=4):
    return noise(Image.new("RGBA", (N, N), c + (255,)), amt)

# ---------------------------------------------------------------- textures
def textures():
    # velours : fibres verticales, sans couture en largeur
    im = Image.new("RGBA", (N, N)); d = ImageDraw.Draw(im)
    for x in range(N):
        k = 1 + 0.05 * math.sin(x / N * 2 * math.pi * 9) + rnd.uniform(-.05, .05)
        d.line([(x, 0), (x, N)], fill=(int(140 * k), int(20 * k), int(28 * k), 255))
    save(noise(im, 5), "cinema_curtain")
    # moquette : losanges dorés sur bordeaux, raccord dans les deux sens
    im = Image.new("RGBA", (N, N), (74, 16, 24, 255)); d = ImageDraw.Draw(im)
    for ox in (0, N):
        for oy in (0, N):
            d.polygon([(ox, oy - 46), (ox + 46, oy), (ox, oy + 46), (ox - 46, oy)], outline=(196, 142, 58, 255), width=4)
            d.ellipse([ox - 13, oy - 13, ox + 13, oy + 13], fill=(196, 142, 58, 255))
    d.polygon([(64, 28), (100, 64), (64, 100), (28, 64)], fill=(104, 26, 34, 255), outline=(150, 100, 44, 255), width=3)
    d.ellipse([54, 54, 74, 74], fill=(214, 164, 80, 255))
    save(noise(im, 9), "cinema_carpet")
    # panneau acoustique : tissu tendu, cadre foncé
    im = flat((92, 26, 32), 10); d = ImageDraw.Draw(im)
    for i in range(0, N, 4): d.line([(i, 0), (i, N)], fill=(80, 20, 27, 255)); d.line([(0, i), (N, i)], fill=(101, 32, 38, 255))
    d.rectangle([0, 0, N - 1, N - 1], outline=(38, 12, 14, 255), width=4); d.rectangle([62, 0, 65, N], fill=(38, 12, 14, 255))
    save(im, "acoustic_panel")
    save(flat((28, 27, 29)), "cinema_black"); save(flat((62, 62, 66), 5), "cinema_grey"); save(flat((205, 168, 92), 7), "cinema_brass")
    save(flat((232, 226, 214), 2), "cinema_diffuser"); save(flat((168, 30, 34), 5), "cinema_red"); save(flat((238, 232, 222), 3), "cinema_white")
    # verre : léger reflet
    im = Image.new("RGBA", (N, N), (205, 228, 235, 46)); d = ImageDraw.Draw(im)
    d.polygon([(20, 0), (46, 0), (0, 70), (0, 30)], fill=(255, 255, 255, 80)); d.rectangle([0, 0, N - 1, N - 1], outline=(235, 245, 248, 130), width=3)
    im.save(os.path.join(A, "textures", "block", "cinema_glass.png"))
    # pop-corn
    im = flat((214, 160, 70), 8); d = ImageDraw.Draw(im)
    for _ in range(170):
        x, y, r = rnd.randint(0, N), rnd.randint(0, N), rnd.randint(6, 11); k = rnd.randint(-14, 8)
        for ox in (-N, 0, N):
            for oy in (-N, 0, N):
                d.ellipse([x + ox - r, y + oy - r, x + ox + r, y + oy + r], fill=(204 + k, 158 + k, 78, 255))
                d.ellipse([x + ox - r + 1, y + oy - r, x + ox + r - 2, y + oy + r - 3], fill=(250 + min(0, k), 238 + min(0, k), 200 + k, 255))
    save(im, "popcorn")
    # rayures rouges et blanches
    im = Image.new("RGBA", (N, N), (240, 233, 222, 255)); d = ImageDraw.Draw(im)
    for i in range(0, N, 32): d.rectangle([i, 0, i + 15, N], fill=(184, 32, 36, 255))
    save(noise(im, 4), "popcorn_stripes")
    # panneau sortie
    im = Image.new("RGBA", (N, N), (10, 122, 74, 255)); d = ImageDraw.Draw(im); w = (240, 255, 246, 255)
    d.rectangle([4, 4, 123, 123], outline=(120, 220, 170, 255), width=2)
    d.ellipse([36, 18, 50, 32], fill=w); d.line([(43, 34), (38, 62)], fill=w, width=11); d.line([(40, 40), (58, 52)], fill=w, width=6); d.line([(40, 42), (24, 56)], fill=w, width=6)
    d.line([(39, 62), (54, 80), (50, 102)], fill=w, width=8, joint="curve"); d.line([(38, 62), (28, 84), (12, 88)], fill=w, width=8, joint="curve")
    d.rectangle([74, 16, 116, 104], outline=w, width=6)
    save(im, "exit_sign")
    # écrans de la régie : chronologie et tables de réglage
    def screen(name, k):
        im = Image.new("RGBA", (N, N), (18, 15, 14, 255)); d = ImageDraw.Draw(im)
        d.rectangle([0, 0, 26, N], fill=(28, 24, 22, 255))
        for i in range(6): d.rectangle([5, 12 + i * 15, 21, 16 + i * 15], fill=(242, 179, 61, 255) if i == k else (90, 78, 70, 255))
        if k == 0:
            d.rectangle([34, 12, 120, 62], fill=(90, 34, 26, 255)); d.polygon([(70, 26), (70, 48), (88, 37)], fill=(246, 239, 232, 255))
            for i in range(3): d.rectangle([34, 70 + i * 10, 120, 76 + i * 10], fill=(40, 34, 31, 255))
        else:
            for i in range(6): d.rectangle([37 + i * 14, 16, 40 + i * 14, 88], fill=(55, 47, 43, 255)); y = 28 + (i * 37) % 48; d.rectangle([37 + i * 14, y, 40 + i * 14, 88], fill=(242, 179, 61, 255)); d.rectangle([33 + i * 14, y - 3, 44 + i * 14, y + 3], fill=(246, 239, 232, 255))
        d.rectangle([34, 106, 62, 116], fill=(70, 58, 52, 255)); d.rectangle([64, 106, 120, 116], fill=(150, 108, 34, 255)); d.rectangle([84, 102, 86, 120], fill=(255, 255, 255, 255))
        save(im, name)
    screen("cinema_ui1", 0); screen("cinema_ui2", 3)
    # pupitre : boutons et curseurs
    im = flat((36, 34, 36), 3); d = ImageDraw.Draw(im)
    for i in range(8):
        d.rectangle([10 + i * 14, 14, 13 + i * 14, 70], fill=(12, 12, 13, 255)); y = 22 + (i * 29) % 40; d.rounded_rectangle([5 + i * 14, y, 18 + i * 14, y + 9], 2, fill=(205, 200, 194, 255))
        d.rounded_rectangle([5 + i * 14, 84, 17 + i * 14, 94], 2, fill=[(242, 179, 61), (90, 86, 84), (184, 60, 48), (90, 86, 84)][i % 4] + (255,)); d.rounded_rectangle([5 + i * 14, 102, 17 + i * 14, 112], 2, fill=(74, 70, 70, 255))
    save(im, "cinema_console")
    # façade du distributeur : rangées de snacks derrière la vitre
    im = Image.new("RGBA", (N, N * 2), (24, 22, 24, 255)); d = ImageDraw.Draw(im)
    for r in range(5):
        y = 14 + r * 40; d.rectangle([8, y, 92, y + 34], fill=(58, 52, 50, 255))
        for c in range(4):
            x = 12 + c * 20; col = [(196, 40, 40), (232, 178, 60), (60, 130, 190), (110, 160, 80), (210, 110, 160)][(r + c) % 5] + (255,)
            d.rounded_rectangle([x, y + 7, x + 16, y + 32], 3, fill=col); d.rectangle([x + 3, y + 14, x + 13, y + 20], fill=(245, 238, 228, 255)); d.line([(x + 2, y + 9), (x + 2, y + 30)], fill=tuple(min(255, v + 50) for v in col[:3]) + (255,), width=2)
        d.rectangle([8, y + 32, 92, y + 35], fill=(150, 146, 142, 255))
    d.rectangle([8, 218, 92, 244], fill=(10, 10, 11, 255)); d.rectangle([14, 224, 86, 238], fill=(44, 42, 44, 255))
    d.rounded_rectangle([100, 40, 120, 62], 2, fill=(242, 179, 61, 255))
    for i in range(9): d.rectangle([101 + i % 3 * 7, 72 + i // 3 * 8, 105 + i % 3 * 7, 77 + i // 3 * 8], fill=(205, 200, 194, 255))
    d.rounded_rectangle([102, 108, 118, 124], 2, fill=(12, 12, 13, 255)); d.rectangle([105, 114, 115, 116], fill=(127, 176, 105, 255))
    save(im, "snack_front")
    im = flat((30, 30, 33), 2); d = ImageDraw.Draw(im)
    for r, c in ((60, (12, 12, 14)), (52, (44, 44, 48)), (46, (10, 14, 26)), (34, (26, 44, 86)), (20, (70, 110, 170))): d.ellipse([64 - r, 64 - r, 64 + r, 64 + r], fill=c + (255,))
    d.ellipse([40, 34, 58, 50], fill=(210, 230, 255, 255)); save(im, "cinema_lens")
    # snacks
    save(flat((226, 158, 58), 12), "nacho"); save(flat((248, 190, 50), 5), "cheese"); save(flat((206, 136, 66), 8), "bun"); save(flat((160, 62, 40), 7), "sausage"); save(flat((240, 200, 60), 3), "mustard")
    im = Image.new("RGBA", (N, N), (222, 70, 130, 255)); d = ImageDraw.Draw(im)
    for _ in range(26):
        x, y = rnd.randint(8, 120), rnd.randint(8, 120); d.ellipse([x - 7, y - 7, x + 7, y + 7], fill=rnd.choice([(255, 214, 80), (110, 200, 240), (150, 220, 120), (255, 255, 255)]) + (255,))
    d.rounded_rectangle([22, 44, 106, 84], 12, fill=(255, 246, 236, 255)); d.rounded_rectangle([32, 56, 96, 72], 6, fill=(200, 40, 100, 255)); save(im, "candy")
    im = Image.new("RGBA", (N, N), (176, 28, 32, 255)); d = ImageDraw.Draw(im)
    d.pieslice([-40, 50, 168, 210], 180, 360, fill=(240, 234, 224, 255)); d.pieslice([-40, 66, 168, 226], 180, 360, fill=(130, 18, 22, 255)); save(noise(im, 3), "soda_cup")
    im = flat((250, 226, 190), 5); d = ImageDraw.Draw(im)
    for _ in range(40): x, y = rnd.randint(0, 124), rnd.randint(0, 124); d.rectangle([x, y, x + 5, y + 5], fill=(96, 56, 34, 255))
    save(im, "ice_cream"); save(flat((120, 200, 214), 4), "ice_cup")
    # IMAX : enceintes, siège 4D
    im = Image.new("RGBA", (N, N), (20, 20, 22, 255)); d = ImageDraw.Draw(im)
    for y in range(0, N, 5):
        for x in range(0, N, 5):
            o = 2 if y // 5 % 2 else 0; d.ellipse([x + o, y, x + o + 2, y + 2], fill=(44, 44, 48, 255))
    save(im, "atmos_grille")
    im = flat((24, 24, 27), 3); d = ImageDraw.Draw(im)
    for r, c in ((60, (12, 12, 14)), (55, (52, 53, 58)), (51, (16, 16, 18)), (44, (34, 34, 38)), (38, (27, 27, 30)), (20, (46, 47, 52)), (16, (30, 30, 33))): d.ellipse([64 - r, 64 - r, 64 + r, 64 + r], fill=c + (255,))
    d.arc([68 - 60, 68 - 60, 60 + 60, 60 + 60], 200, 290, fill=(86, 88, 96, 255), width=2); save(im, "atmos_cone")
    im = Image.new("RGBA", (N, N), (30, 214, 232, 255)); save(im, "atmos_led")
    im = flat((34, 34, 38), 5); d = ImageDraw.Draw(im)
    for i in range(0, N, 32): d.line([(i, 0), (i, N)], fill=(20, 20, 23, 255), width=2); d.line([(i + 2, 0), (i + 2, N)], fill=(50, 50, 55, 255)); d.line([(0, i), (N, i)], fill=(20, 20, 23, 255), width=2); d.line([(0, i + 2), (N, i + 2)], fill=(50, 50, 55, 255))
    save(im, "seat_4d_leather")
    # affiche et panneau de salle, pour les objets (dans le monde : CineSignRenderer)
    im = Image.new("RGBA", (N, N)); d = ImageDraw.Draw(im)
    for y in range(N): d.line([(0, y), (N, y)], fill=(int(18 + y * .9), int(22 + y * .35), int(58 + y * .5), 255))
    d.ellipse([34, 18, 94, 78], fill=(255, 214, 150, 255)); d.polygon([(0, 98), (30, 66), (52, 88), (84, 54), (128, 96), (128, 128), (0, 128)], fill=(14, 16, 34, 255))
    d.rectangle([24, 100, 104, 108], fill=(245, 243, 238, 255)); d.rectangle([40, 113, 88, 117], fill=(227, 174, 79, 255)); save(im, "cinema_poster_art")
    F = lambda s: __import__("PIL.ImageFont", fromlist=["x"]).truetype(os.path.join(A, "font", "outfit.ttf"), s)
    im = Image.new("RGBA", (N, N), (14, 17, 25, 255)); d = ImageDraw.Draw(im); d.rectangle([0, 0, 50, N], fill=(227, 174, 79, 255)); d.text((25, 64), "1", font=F(84), fill=(20, 17, 10, 255), anchor="mm")
    d.rounded_rectangle([60, 24, 100, 38], 7, fill=(95, 208, 138, 255)); d.rectangle([60, 50, 118, 58], fill=(245, 243, 238, 255)); d.rectangle([60, 64, 104, 72], fill=(245, 243, 238, 255)); d.text((60, 98), "20h30", font=F(24), fill=(227, 174, 79, 255), anchor="lm"); save(im, "cinema_board_art")

# ---------------------------------------------------------------- modèles
FACES = ("north", "south", "east", "west", "up", "down")
class Model:
    def __init__(s): s.e, s.t = [], {}
    def tex(s, t):
        k = t.replace("minecraft:block/", "mc_").replace("/", "_"); s.t[k] = t if ":" in t else "multimedia:block/" + t; return "#" + k
    def box(s, a, b, t, only=None, uv=None, rot=None, **per):
        f = {}
        for n in only or FACES:
            tt = per.get(n, t)
            if tt is None: continue
            x0, y0, z0, x1, y1, z1 = *a, *b
            w, h = {"north": (x1 - x0, y1 - y0), "south": (x1 - x0, y1 - y0), "east": (z1 - z0, y1 - y0), "west": (z1 - z0, y1 - y0)}.get(n, (x1 - x0, z1 - z0))
            full = isinstance(tt, tuple); name = tt[0] if full else tt
            f[n] = {"uv": list(tt[1]) if full else [0, 0, round(min(16, max(.25, w)), 3), round(min(16, max(.25, h)), 3)], "texture": s.tex(name)}
        el = {"from": [round(v, 3) for v in a], "to": [round(v, 3) for v in b], "faces": f}
        if rot: el["rotation"] = {"origin": rot[0], "axis": rot[1], "angle": rot[2]}
        s.e.append(el); return s
    def round(s, cx, cz, r, y0, y1, t, **per):  # octogone : quatre boîtes tournées
        k = r * math.tan(math.pi / 8)
        for ang in (0, 45):
            for sx, sz in ((r, k), (k, r)):
                e = 0.004 * (1 if ang else 0) + 0.002 * (sx > sz)
                s.box((cx - sx, y0 + e, cz - sz), (cx + sx, y1 - e, cz + sz), t, rot=([cx, 0, cz], "y", ang) if ang else None, **per)
        return s
    def json(s, particle, display=None):
        j = {"parent": "minecraft:block/block", "render_type": "minecraft:cutout", "textures": {**s.t, "particle": "multimedia:block/" + particle}, "elements": s.e}
        if display: j["display"] = display
        return j
FULL = (0, 0, 16, 16)
BLOCKS = {}
def models():
    B = BLOCKS
    # bandes de marche : profilé alu et diffuseur
    def strip(m, y, z, front):
        m.box((0, y, z), (16, y + 1.1, z + 1), "cinema_grey", north=None); m.box((0, y + .1, z - .02), (16, y + 1, z + .1), "cinema_diffuser", only=("north",))
    m = Model(); m.box((0, 0, 0), (16, .5, 1.6), "cinema_grey"); m.box((0, .5, .1), (16, 1.2, .9), "cinema_diffuser", south="cinema_grey"); B["cinema_led_step"] = (m, "cinema_grey")
    m = Model(); strip(m, -9.6, -1, 1); m.box((0, -8.5, -1), (16, -8, 1), "cinema_grey"); B["cinema_led_step_slab"] = (m, "cinema_grey")
    m = Model(); strip(m, -9.6, -1, 1); m.box((0, -8, -1), (16, -7.6, 1), "cinema_grey"); strip(m, -1.6, 7, 1); m.box((0, 0, 7), (16, .4, 9), "cinema_grey"); B["cinema_led_step_stair"] = (m, "cinema_grey")
    m = Model(); m.box((0, 9, 12.6), (16, 10, 16), "cinema_black"); m.box((0, 10, 12.6), (16, 14, 13.4), "cinema_black"); m.box((0, 10, 12.2), (16, 10.6, 12.6), "cinema_brass"); m.box((0, 13, 13.4), (16, 13.5, 15), "cinema_diffuser"); B["cinema_led_cornice"] = (m, "cinema_black")
    # applique art déco
    m = Model(); m.box((5, 2.5, 15), (11, 14.5, 16), "cinema_brass"); m.box((6, 4, 11.2), (10, 13, 15), "cinema_black", up="cinema_diffuser", down="cinema_diffuser")
    m.box((5, 4.6, 12.2), (6, 12.4, 15), "cinema_brass"); m.box((10, 4.6, 12.2), (11, 12.4, 15), "cinema_brass"); m.box((7.3, 3.4, 10.6), (8.7, 13.6, 11.2), "cinema_brass"); m.box((6, 8.2, 10.9), (10, 8.8, 11.2), "cinema_brass"); B["cinema_sconce"] = (m, "cinema_brass")
    m = Model(); m.round(8, 8, 4.4, 15.4, 16, "cinema_black"); m.round(8, 8, 3.4, 14.8, 15.5, "cinema_grey", down="cinema_diffuser"); B["cinema_downlight"] = (m, "cinema_black")
    # projecteur numérique sur pied
    m = Model(); m.box((2, 0, 2), (14, 1, 15), "cinema_black"); m.box((5, 1, 5), (11, 4.5, 12), "cinema_grey"); m.box((1.5, 4.5, 1.5), (14.5, 15, 16), "cinema_white"); m.box((1.3, 6, 2.5), (1.5, 13.5, 15), "cinema_black"); m.box((14.5, 6, 2.5), (14.7, 13.5, 15), "cinema_black")
    m.box((1.5, 15, 3), (14.5, 15.6, 14), "cinema_grey"); m.box((2.2, 5, 1.1), (13.8, 14.4, 1.5), "cinema_black"); m.box((5.4, 7.9, -.6), (10.6, 13.1, 1.2), "cinema_grey"); m.box((6, 8.5, -.8), (10, 12.5, -.6), "cinema_black", north=("cinema_lens", FULL))
    for i in range(5): m.box((3, 6 + i * 1.5, 16), (13, 6.6 + i * 1.5, 16.2), "cinema_black")
    m.box((11.6, 5.6, 1), (13, 6.6, 1.2), "cinema_diffuser"); B["cinema_projector"] = (m, "cinema_white")
    m = Model(); m.box((0, 0, 6), (16, 1.6, 10), "cinema_black"); m.box((5, 1.6, 6.6), (11, 2, 9.4), "cinema_brass"); B["cinema_curtain"] = (m, "cinema_black")
    m = Model(); m.box((0, 0, 0), (16, 16, 16), "cinema_carpet", **{f: ("cinema_carpet", FULL) for f in FACES}); B["cinema_carpet"] = (m, "cinema_carpet")
    m = Model(); m.box((0, 0, 14.5), (16, 16, 16), "cinema_black", north=("acoustic_panel", FULL)); B["acoustic_panel"] = (m, "acoustic_panel")
    m = Model(); m.box((1, 5, 14.6), (15, 12, 16), "cinema_white", north=("exit_sign", (0, 1, 16, 15))); m.box((1, 12, 14.4), (15, 12.4, 16), "cinema_grey"); B["exit_sign"] = (m, "cinema_white")
    # poteau et cordon : le cordon rejoint celui du poteau voisin
    m = Model(); m.round(8, 8, 3, 0, .8, "cinema_brass"); m.round(8, 8, 2, .8, 1.4, "cinema_brass"); m.round(8, 8, .7, 1.4, 14.4, "cinema_brass"); m.round(8, 8, 1.1, 14.4, 15.6, "cinema_brass"); m.round(8, 8, .6, 15.6, 16.2, "cinema_brass")
    for i in range(7):
        for s in (-1, 1):
            x0, x1 = 8 + s * (1 + i), 8 + s * (2 + i); y = 9.3 + 4 * ((6.5 - i) / 6.5) ** 2; m.box((min(x0, x1), y - .7, 7.35), (max(x0, x1), y + .7, 8.65), "cinema_curtain")
    B["rope_post"] = (m, "cinema_brass")
    # machine à pop-corn
    m = Model(); m.box((1.5, 0, 2.5), (14.5, 8, 13.5), "cinema_red", north=("popcorn_stripes", (0, 0, 16, 10))); m.box((1, 8, 2), (15, 9, 14), "cinema_brass"); m.box((1, 0, 2), (15, .8, 14), "cinema_black")
    for x in (1.5, 13.7):
        for z in (2.5, 12.7): m.box((x, 9, z), (x + .8, 21, z + .8), "cinema_brass")
    m.box((2.3, 9, 3.3), (13.7, 12.2, 12.7), "popcorn"); m.box((3.4, 12.2, 5), (12.2, 13.6, 11.8), "popcorn"); m.box((5, 13.6, 6.6), (10.4, 14.5, 10.8), "popcorn")
    m.round(8, 8, 2.6, 16, 18.4, "cinema_grey"); m.box((7.6, 18.4, 7.6), (8.4, 21, 8.4), "cinema_grey")
    m.box((2.2, 9, 2.7), (13.8, 21, 2.9), "cinema_glass", only=("north", "south"), north=("cinema_glass", FULL), south=("cinema_glass", FULL)); m.box((1.7, 9, 3.2), (1.9, 21, 12.8), "cinema_glass", only=("east", "west"), east=("cinema_glass", FULL), west=("cinema_glass", FULL)); m.box((14.1, 9, 3.2), (14.3, 21, 12.8), "cinema_glass", only=("east", "west"), east=("cinema_glass", FULL), west=("cinema_glass", FULL))
    m.box((1, 21, 2), (15, 24, 14), "cinema_red", north=("popcorn_stripes", (0, 0, 16, 4))); m.box((.8, 20.8, 1.8), (15.2, 21.3, 14.2), "cinema_brass"); m.box((2.5, 24, 3.5), (13.5, 25.4, 12.5), "cinema_red"); m.box((6.6, 25.4, 6.6), (9.4, 26, 9.4), "cinema_brass"); B["popcorn_machine"] = (m, "cinema_red")
    m = Model(); m.box((0, 0, 1.6), (16, 32, 15), "cinema_red", north=None); m.box((0, 0, 1), (16, 32, 1.6), "cinema_black", north=("snack_front", FULL)); m.box((1, 5, .8), (11.7, 30.8, 1), "cinema_glass", only=("north",), north=("cinema_glass", FULL)); m.box((.2, 31, .6), (15.8, 31.8, 1), "cinema_diffuser"); B["snack_machine"] = (m, "cinema_red")
    # régie : bureau, deux écrans, pupitre
    m = Model(); m.box((0, 10, 2), (16, 11, 16), "cinema_black"); m.box((0, 0, 3), (1, 10, 15.5), "cinema_black"); m.box((15, 0, 3), (16, 10, 15.5), "cinema_black"); m.box((1, 2, 14.5), (15, 10, 15.2), "cinema_grey"); m.box((10.5, 1, 5), (14.6, 9.4, 14), "cinema_grey", north=("cinema_console", (0, 9, 16, 16)))
    m.box((1.5, 11, 2.8), (14.5, 11.7, 7.4), "cinema_grey", up=("cinema_console", FULL)); m.box((7.4, 11, 11.4), (8.6, 14, 12.4), "cinema_grey"); m.box((5, 11, 10.4), (11, 11.3, 13.4), "cinema_grey")
    m.box((.2, 13, 10.8), (7.8, 19, 11.4), "cinema_black", north=("cinema_ui1", FULL)); m.box((8.2, 13, 10.8), (15.8, 19, 11.4), "cinema_black", north=("cinema_ui2", FULL)); m.box((6.5, 14.6, 11.4), (9.5, 16, 12), "cinema_grey"); B["cinema_computer"] = (m, "cinema_black")

    # affiches et panneaux : modèles des objets, le bloc posé est dessiné par CineSignRenderer
    m = Model(); m.box((2, 0, 15), (14, 16, 16), "cinema_black", north=None); m.box((2, 0, 14.6), (14, 16, 15), "cinema_brass"); m.box((2.6, .6, 14.5), (13.4, 15.4, 14.6), "cinema_black", only=("north",), north=("cinema_poster_art", FULL)); B["cinema_poster"] = (m, "cinema_brass")
    m = Model(); m.box((0, 5, 6.6), (16, 16, 9.4), "cinema_grey"); m.box((.5, 5.5, 6.5), (7.8, 15.5, 6.6), "cinema_black", only=("north",), north=("cinema_poster_art", FULL)); m.box((8.2, 5.5, 6.5), (15.5, 15.5, 6.6), "cinema_black", only=("north",), north=("cinema_poster_art", FULL))
    for x in (2.4, 12.4): m.box((x, 0, 7.4), (x + 1.2, 5, 8.6), "cinema_grey"); m.box((x - .8, 0, 6.6), (x + 2, .5, 9.4), "cinema_black")
    B["cinema_billboard"] = (m, "cinema_grey")
    m = Model(); m.box((0, 4, 14.8), (16, 12, 16), "cinema_black"); m.box((.4, 4.4, 14.7), (15.6, 11.6, 14.8), "cinema_black", only=("north",), north=("cinema_board_art", FULL)); B["cinema_board"] = (m, "cinema_black")
    # ---- salle IMAX
    m = Model(); m.box((0, 0, 14), (16, 1.5, 16), "cinema_grey"); m.box((0, 1.5, 14.2), (16, 16, 16), "cinema_black"); m.box((6.5, .5, 13.9), (9.5, .9, 14), "atmos_led", only=("north",)); B["imax_screen"] = (m, "cinema_black")
    def cone(m, x, y, z, r, face="north"): m.box((x - r, y - r, z), (x + r, y + r, z + .4), "cinema_black", only=("north",), north=("atmos_cone", FULL))
    # au sol : colonne avant à deux boomers et pavillon
    m = Model(); m.box((2.6, 0, 3.6), (13.4, .8, 13.4), "cinema_black"); m.box((3, .8, 4.4), (13, 16, 13), "cinema_black"); m.box((3.4, 1.4, 4), (12.6, 15.6, 4.4), "atmos_grille"); cone(m, 8, 4.7, 3.8, 3); cone(m, 8, 10.4, 3.8, 2.6)
    m.box((5.6, 13.4, 3.7), (10.4, 15, 4), "cinema_grey"); m.box((6.2, 13.8, 3.6), (9.8, 14.6, 3.7), "cinema_black"); m.box((2.8, 1.2, 4.5), (3, 15.6, 4.8), "atmos_led"); m.box((13, 1.2, 4.5), (13.2, 15.6, 4.8), "atmos_led"); B["atmos_speaker"] = (m, "cinema_black")
    # au mur : caisson incliné vers la salle
    m = Model(); m.box((6, 5, 15), (10, 11, 16), "cinema_grey"); m.box((3.5, 1.4, 10), (12.5, 14.6, 15), "cinema_black", rot=([8, 14, 15], "x", -22.5)); m.box((4, 2, 9.6), (12, 14, 10), "atmos_grille", rot=([8, 14, 15], "x", -22.5))
    m.box((5, 3, 9.4), (11, 9, 9.6), "cinema_black", only=("north",), north=("atmos_cone", FULL), rot=([8, 14, 15], "x", -22.5)); m.box((6.4, 10.4, 9.4), (9.6, 13.2, 9.6), "cinema_black", only=("north",), north=("atmos_cone", FULL), rot=([8, 14, 15], "x", -22.5)); m.box((4, 1.5, 9.7), (12, 1.8, 10), "atmos_led", rot=([8, 14, 15], "x", -22.5)); B["atmos_speaker_wall"] = (m, "cinema_black")
    m = Model(); m.box((2, 14.8, 2), (14, 16, 14), "cinema_black"); m.box((2.6, 14.2, 2.6), (13.4, 14.8, 13.4), "atmos_grille"); m.round(8, 8, 4.4, 13.9, 14.2, "cinema_grey"); m.box((4.2, 13.8, 4.2), (11.8, 13.9, 11.8), "cinema_black", only=("down",), down=("atmos_cone", FULL)); m.box((2.6, 14.1, 2.6), (13.4, 14.2, 3), "atmos_led"); m.box((2.6, 14.1, 13), (13.4, 14.2, 13.4), "atmos_led"); B["atmos_speaker_top"] = (m, "cinema_black")
    m = Model(); m.box((1.2, 0, 1.6), (14.8, .8, 14.8), "cinema_black"); m.box((.6, .8, 1.4), (15.4, 15, 15.4), "cinema_black"); m.box((1.2, 1.4, 1), (14.8, 14.4, 1.4), "atmos_grille"); cone(m, 8, 7.9, .8, 5.8); m.box((1.2, .9, .9), (14.8, 1.2, 1.1), "atmos_led"); B["atmos_sub"] = (m, "cinema_black")
    # siège 4D : assise sur vérins, repose-pieds, appuie-tête
    L = "seat_4d_leather"; m = Model(); m.box((2, 0, 3), (14, 1, 14), "cinema_black")
    for x in (3.4, 10.6):
        for z in (4, 11): m.box((x, 1, z), (x + 2, 3, z + 2), "cinema_grey")
    m.box((1, 3, 2), (15, 4.4, 14.6), "cinema_black"); m.box((2.6, 4.4, 1.4), (13.4, 7.6, 13), L); m.box((3, 7.6, 1.8), (13, 8.3, 12.6), L); m.box((3, 1.6, .2), (13, 6.4, 1.6), L, rot=([8, 6.4, 1.6], "x", 22.5))
    m.box((2.6, 6, 12.4), (13.4, 18.6, 15.4), L, rot=([8, 6, 14], "x", 0)); m.box((3.2, 8.4, 11.6), (12.8, 14, 12.4), L); m.box((4, 15.2, 11.5), (12, 18.2, 12.4), L)
    for x in (.4, 13.4): m.box((x, 4.4, 2.4), (x + 2.2, 10.4, 14), "cinema_black"); m.box((x, 10.4, 2), (x + 2.2, 11.3, 13.6), L); m.box((x + (0 if x < 1 else 2.1), 5, 3), (x + (.1 if x < 1 else 2.2), 5.3, 13.4), "atmos_led")
    m.round(1.5, 4, .9, 11.3, 11.4, "cinema_black"); B["cinema_seat_4d"] = (m, "seat_4d_leather")

HAND = lambda s, up=2: {"gui": {"rotation": [25, 35, 0], "translation": [0, 0, 0], "scale": [s] * 3}, "ground": {"translation": [0, 2, 0], "scale": [.5] * 3}, "fixed": {"rotation": [0, 180, 0], "scale": [1] * 3},
    "thirdperson_righthand": {"rotation": [0, 0, 0], "translation": [0, up, 1.5], "scale": [.5] * 3}, "thirdperson_lefthand": {"rotation": [0, 0, 0], "translation": [0, up, 1.5], "scale": [.5] * 3},
    "firstperson_righthand": {"rotation": [0, 35, 0], "translation": [0, up + 1, 0], "scale": [.55] * 3}, "firstperson_lefthand": {"rotation": [0, 35, 0], "translation": [0, up + 1, 0], "scale": [.55] * 3}}
ITEMS = {}
def items():
    def bucket(w, h):
        m = Model(); a, b = 8 - w / 2, 8 + w / 2
        m.box((a + .6, 2, a + .6), (b - .6, 2 + h * .5, b - .6), "popcorn_stripes", **{f: ("popcorn_stripes", (0, 8, 16, 16)) for f in ("north", "south", "east", "west")}); m.box((a + .2, 2 + h * .5, a + .2), (b - .2, 2 + h, b - .2), "popcorn_stripes", **{f: ("popcorn_stripes", (0, 0, 16, 8)) for f in ("north", "south", "east", "west")})
        m.box((a, 1.6 + h, a), (b, 2.1 + h, b), "cinema_white"); m.box((a + .5, 2.1 + h, a + .5), (b - .5, 3.1 + h, b - .5), "popcorn"); m.box((a + 1.4, 3.1 + h, a + 1.2), (b - 1.6, 4 + h, b - 1.4), "popcorn")
        for x, z in ((.9, 1.2), (w - 2.4, .8), (1, w - 2.6), (w - 2.6, w - 2.4)): m.box((a + x, 3 + h, a + z), (a + x + 1.5, 4.1 + h, a + z + 1.5), "popcorn")
        return m
    ITEMS["popcorn_small"] = (bucket(6, 6), "popcorn", HAND(1.05)); ITEMS["popcorn_large"] = (bucket(8, 8.6), "popcorn", HAND(.9))
    m = Model(); m.box((2, 4, 3), (14, 4.6, 13), "cinema_red")
    for a, b in (((2, 4.6, 3), (14, 6.4, 3.5)), ((2, 4.6, 12.5), (14, 6.4, 13)), ((2, 4.6, 3.5), (2.5, 6.4, 12.5)), ((13.5, 4.6, 3.5), (14, 6.4, 12.5)), ((9.6, 4.6, 3.5), (10.1, 6.4, 12.5))): m.box(a, b, "cinema_red")
    m.box((10.1, 4.6, 3.5), (13.5, 5.8, 12.5), "cheese")
    for i, (x, z, r) in enumerate(((3, 4, 22.5), (5.4, 4.4, -22.5), (3.4, 7, 0), (6, 7.2, 22.5), (3, 9.6, -22.5), (5.8, 9.8, 0), (4.6, 5.8, 45))): m.box((x, 5 + i % 3 * .7, z), (x + 3, 5.35 + i % 3 * .7, z + 2.6), "nacho", rot=([x + 1.5, 6, z + 1.3], "x" if i % 2 else "z", r))
    m.box((4.6, 7.4, 6), (7.8, 7.7, 9), "cheese"); ITEMS["nachos"] = (m, "nacho", HAND(.95))
    m = Model(); m.box((3, 5, 5.4), (13, 7.6, 7), "bun"); m.box((3, 5, 9), (13, 7.6, 10.6), "bun"); m.box((3, 4.6, 5.8), (13, 5.6, 10.2), "bun"); m.box((2.2, 5.8, 7), (13.8, 8.2, 9), "sausage")
    for i in range(8): m.box((3.2 + i * 1.2, 8.2, 7.2 + (i % 2) * .8), (4.5 + i * 1.2, 8.6, 8 + (i % 2) * .8), "mustard")
    ITEMS["hotdog"] = (m, "bun", HAND(1.05))
    m = Model(); m.box((4, 3, 6.6), (12, 13, 9.4), "candy", **{f: ("candy", FULL) for f in ("north", "south")}); m.box((3.8, 13, 7.6), (12.2, 14, 8.4), "candy"); m.box((3.8, 2.2, 7.6), (12.2, 3, 8.4), "candy"); ITEMS["candy_bag"] = (m, "candy", HAND(1))
    m = Model(); s = {f: ("soda_cup", FULL) for f in ("north", "south", "east", "west")}; m.box((5.4, 2, 5.4), (10.6, 6.5, 10.6), "soda_cup", **{f: ("soda_cup", (1, 8, 15, 16)) for f in s}); m.box((5, 6.5, 5), (11, 11.4, 11), "soda_cup", **{f: ("soda_cup", (0, 0, 16, 8)) for f in s}); m.box((4.6, 11.4, 4.6), (11.4, 12.1, 11.4), "cinema_white"); m.box((5.3, 12.1, 5.3), (10.7, 12.6, 10.7), "cinema_white"); m.box((7.6, 12.6, 7.6), (8.4, 16, 8.4), "cinema_red"); ITEMS["cinema_soda"] = (m, "soda_cup", HAND(.95))
    m = Model(); m.box((5.2, 4, 5.2), (10.8, 8, 10.8), "ice_cup"); m.box((4.9, 8, 4.9), (11.1, 8.5, 11.1), "cinema_white"); m.box((5.4, 8.5, 5.4), (10.6, 10, 10.6), "ice_cream"); m.box((6, 10, 6), (10, 11.2, 10), "ice_cream"); m.box((6.8, 11.2, 6.8), (9.2, 11.8, 9.2), "ice_cream"); m.box((9.6, 8.5, 9), (10.2, 14, 10), "cinema_red", rot=([9.9, 9, 9.5], "z", -22.5)); ITEMS["ice_cream_cup"] = (m, "ice_cream", HAND(1.1))

ROT = {"north": 0, "east": 90, "south": 180, "west": 270}
def var(model, y):
    v = {"model": "multimedia:block/" + model}
    if y: v["y"] = y
    return v
NAMES = {"cinema_computer": ("Régie de cinéma", "Cinema Control Desk"), "cinema_led_step": ("Bande LED de marche", "LED Step Strip"), "cinema_led_cornice": ("Corniche LED", "LED Cornice"), "cinema_sconce": ("Applique de cinéma", "Cinema Sconce"),
    "cinema_downlight": ("Spot de salle", "Cinema Downlight"), "cinema_projector": ("Projecteur de cinéma", "Cinema Projector"), "cinema_curtain": ("Rideau motorisé", "Motorized Curtain"), "cinema_carpet": ("Moquette de cinéma", "Cinema Carpet"),
    "acoustic_panel": ("Panneau acoustique", "Acoustic Panel"), "exit_sign": ("Panneau de sortie", "Exit Sign"), "rope_post": ("Poteau à cordon", "Rope Post"), "popcorn_machine": ("Machine à pop-corn", "Popcorn Machine"), "snack_machine": ("Distributeur de snacks", "Snack Machine"),
    "imax_screen": ("Écran IMAX courbé", "Curved IMAX Screen"), "atmos_speaker": ("Enceinte Atmos", "Atmos Speaker"), "atmos_sub": ("Caisson de basses Atmos", "Atmos Subwoofer"), "cinema_seat_4d": ("Fauteuil 4D", "4D Seat"),
    "cinema_poster": ("Affiche de cinéma", "Movie Poster"), "cinema_billboard": ("Panneau d'affiches extérieur", "Outdoor Movie Billboard"), "cinema_board": ("Panneau de salle", "Cinema Room Display")}
FOOD = {"popcorn_small": ("Pop-corn moyen", "Medium Popcorn"), "popcorn_large": ("Grand pop-corn", "Large Popcorn"), "nachos": ("Nachos au fromage", "Cheese Nachos"), "hotdog": ("Hot-dog", "Hot Dog"), "candy_bag": ("Sachet de bonbons", "Candy Bag"), "cinema_soda": ("Grand soda", "Large Soda"), "ice_cream_cup": ("Pot de glace", "Ice Cream Cup")}
RECIPES = {"cinema_computer": ("CGC", "IRI", "III", {"C": "multimedia:computer", "G": "minecraft:glowstone_dust", "I": "minecraft:iron_ingot", "R": "minecraft:redstone"}, 1), "cinema_led_step": ("GGG", "III", None, {"G": "minecraft:glowstone_dust", "I": "minecraft:iron_nugget"}, 8),
    "cinema_led_cornice": ("GGG", "WWW", None, {"G": "minecraft:glowstone_dust", "W": "#minecraft:planks"}, 6), "cinema_sconce": ("N", "G", "N", {"G": "minecraft:glowstone", "N": "minecraft:gold_nugget"}, 2), "cinema_downlight": ("III", " G ", None, {"G": "minecraft:glowstone", "I": "minecraft:iron_nugget"}, 4),
    "cinema_projector": ("IRI", "LGI", "III", {"I": "minecraft:iron_ingot", "R": "minecraft:redstone", "L": "minecraft:spyglass", "G": "minecraft:glowstone"}, 1), "cinema_curtain": ("III", "WRW", "W W", {"I": "minecraft:iron_ingot", "W": "minecraft:red_wool", "R": "minecraft:redstone"}, 1), "cinema_carpet": ("WNW", "NWN", "WNW", {"W": "minecraft:red_wool", "N": "minecraft:gold_nugget"}, 8),
    "acoustic_panel": ("WW", "WW", "PP", {"W": "minecraft:red_wool", "P": "#minecraft:planks"}, 6), "exit_sign": ("GGG", "GLG", None, {"G": "minecraft:green_stained_glass_pane", "L": "minecraft:glowstone_dust"}, 2), "rope_post": ("RNR", " N ", " I ", {"R": "minecraft:red_wool", "N": "minecraft:gold_nugget", "I": "minecraft:gold_ingot"}, 2),
    "popcorn_machine": ("RRR", "GFG", "RIR", {"R": "minecraft:red_concrete", "G": "minecraft:glass", "F": "minecraft:furnace", "I": "minecraft:iron_ingot"}, 1), "snack_machine": ("RGR", "RCR", "RIR", {"R": "minecraft:red_concrete", "G": "minecraft:glass", "C": "minecraft:chest", "I": "minecraft:redstone"}, 1),
    "imax_screen": ("BBB", "BSB", "GGG", {"B": "minecraft:black_concrete", "S": "multimedia:video_screen", "G": "minecraft:glowstone_dust"}, 1), "atmos_speaker": ("IBI", "INI", "IBI", {"I": "minecraft:iron_ingot", "B": "minecraft:black_wool", "N": "minecraft:note_block"}, 2),
    "atmos_sub": ("III", "NBN", "III", {"I": "minecraft:iron_ingot", "B": "minecraft:black_wool", "N": "minecraft:note_block"}, 1), "cinema_seat_4d": (" L ", "LSL", "PRP", {"L": "minecraft:leather", "S": "multimedia:cinema_seat", "P": "minecraft:piston", "R": "minecraft:redstone"}, 1),
    "cinema_poster": ("NNN", "NPN", "NNN", {"N": "minecraft:gold_nugget", "P": "minecraft:paper"}, 2), "cinema_billboard": ("IPI", "GLG", "I I", {"I": "minecraft:iron_ingot", "P": "minecraft:paper", "G": "minecraft:glass", "L": "minecraft:glowstone"}, 1), "cinema_board": ("III", "GRG", "III", {"I": "minecraft:iron_nugget", "G": "minecraft:glowstone_dust", "R": "minecraft:redstone"}, 1)}

def data():
    for n, (m, p) in BLOCKS.items(): out(f"{A}/models/block/{n}.json", m.json(p))
    for n, (m, p, d) in ITEMS.items():
        j = m.json(p, d); out(f"{A}/models/item/{n}.json", j)
    for n in NAMES:
        disp = {"popcorn_machine": .5, "snack_machine": .42, "cinema_computer": .52, "cinema_projector": .58, "atmos_speaker": .6, "atmos_sub": .55, "cinema_seat_4d": .5}.get(n)
        j = {"parent": f"multimedia:block/{n}"}
        if disp: j["display"] = {"gui": {"rotation": [30, 225, 0], "translation": [0, -2.5 if n != "cinema_projector" else 0, 0], "scale": [disp] * 3}}
        if n in ("cinema_led_step", "cinema_led_cornice", "cinema_downlight", "cinema_sconce", "exit_sign", "acoustic_panel", "cinema_poster", "cinema_board"): j["display"] = {"gui": {"rotation": [-25 if n == "cinema_downlight" else 25, 215, 0], "translation": [0, {"cinema_led_step": 3, "cinema_downlight": -5}.get(n, 0), 0], "scale": [.75] * 3}}
        out(f"{A}/models/item/{n}.json", j)
        if n == "cinema_led_step": v = {f"facing={f},base={b}": var(n + ("", "_slab", "_stair")[b], y) for f, y in ROT.items() for b in range(3)}
        elif n == "atmos_speaker": v = {f"facing={f},hanging={h},wall={w}": var(n + ("_wall" if w == "true" else "_top" if h == "true" else ""), y) for f, y in ROT.items() for h in ("false", "true") for w in ("false", "true")}
        elif n == "cinema_carpet": v = {"": var(n, 0)}
        else: v = {f"facing={f}": var(n, y) for f, y in ROT.items()}
        out(f"{A}/blockstates/{n}.json", {"variants": v})
        out(f"{D}/loot_tables/blocks/{n}.json", {"type": "minecraft:block", "pools": [{"rolls": 1, "entries": [{"type": "minecraft:item", "name": f"multimedia:{n}"}], "conditions": [{"condition": "minecraft:survives_explosion"}]}]})
        *rows, key, c = RECIPES[n]
        out(f"{D}/recipes/{n}.json", {"type": "minecraft:crafting_shaped", "category": "misc", "pattern": [r for r in rows if r], "key": {k: {"tag": v[1:]} if v[0] == "#" else {"item": v} for k, v in key.items()}, "result": {"item": f"multimedia:{n}", "count": c}})
    for i, lang in enumerate(("fr_fr", "en_us")):
        p = f"{A}/lang/{lang}.json"; j = json.load(open(p, encoding="utf8")); before = dict(j)
        for n, t in NAMES.items(): j["block.multimedia." + n] = t[i]
        for n, t in FOOD.items(): j["item.multimedia." + n] = t[i]
        if j != before: open(p, "w", encoding="utf8", newline="\n").write(json.dumps(j, ensure_ascii=False, indent=2) + "\n")
    p = f"{COMMON}/pickaxe.json"; j = json.load(open(p, encoding="utf8")); add = [f"multimedia:{n}" for n in NAMES if n not in ("cinema_carpet", "acoustic_panel") and f"multimedia:{n}" not in j["values"]]
    if add: j["values"] += add; open(p, "w", encoding="utf8", newline="\n").write(json.dumps(j, ensure_ascii=False, indent=2) + "\n")

# ---------------------------------------------------------------- aperçu (petit rendu 3D, pour contrôler les modèles sans le jeu)
def preview(path):
    import numpy as np
    S = 300; cells = [(n, m) for n, (m, _) in BLOCKS.items()] + [(n, m) for n, (m, _, _) in ITEMS.items()]; cols = 6
    sheet = Image.new("RGB", (cols * S, math.ceil(len(cells) / cols) * S), (70, 74, 82)); cache = {}
    yaw, pit = math.radians(-32), math.radians(-26)
    def tex(t):
        if t not in cache: cache[t] = np.asarray(Image.open(os.path.join(A, "textures", t.split(":")[1] + ".png")).convert("RGBA")).astype(float)
        return cache[t]
    for i, (name, m) in enumerate(cells):
        img = np.zeros((S, S, 3)) + (70, 74, 82); zb = np.full((S, S), 1e9)
        pts = [c for e in m.e for c in (e["from"], e["to"])]; lo = [min(p[k] for p in pts) for k in range(3)]; hi = [max(p[k] for p in pts) for k in range(3)]; ctr = [(a + b) / 2 for a, b in zip(lo, hi)]; sc = S * .78 / max(14, math.dist(lo, hi) * .82)
        def proj(p):
            x, y, z = (p[k] - ctr[k] for k in range(3)); x, z = -x, z; X = x * math.cos(yaw) + z * math.sin(yaw); Z = -x * math.sin(yaw) + z * math.cos(yaw); Y = y * math.cos(pit) - Z * math.sin(pit) * -1; return S / 2 + X * sc, S / 2 - (y * math.cos(pit) - Z * math.sin(pit)) * sc, Z * math.cos(pit) + y * -math.sin(pit)
        quads = []
        for e in m.e:
            (x0, y0, z0), (x1, y1, z1) = e["from"], e["to"]; F = {"north": ((x1, y1, z0), (x0, y1, z0), (x0, y0, z0), .8), "south": ((x0, y1, z1), (x1, y1, z1), (x1, y0, z1), .8), "west": ((x0, y1, z0), (x0, y1, z1), (x0, y0, z1), .62), "east": ((x1, y1, z1), (x1, y1, z0), (x1, y0, z0), .62), "up": ((x0, y1, z0), (x1, y1, z0), (x1, y1, z1), 1), "down": ((x0, y0, z1), (x1, y0, z1), (x1, y0, z0), .5)}
            for f, d in e["faces"].items():
                a, b, c, sh = F[f]; r = e.get("rotation"); ps = [a, b, c]
                if r:
                    o, ax, an = r["origin"], r["axis"], math.radians(r["angle"]); q = []
                    for p in ps:
                        v = [p[k] - o[k] for k in range(3)]; u, w = {"x": (1, 2), "y": (2, 0), "z": (0, 1)}[ax]; v[u], v[w] = v[u] * math.cos(an) - v[w] * math.sin(an), v[u] * math.sin(an) + v[w] * math.cos(an); q.append([v[k] + o[k] for k in range(3)])
                    ps = q
                quads.append((m.t[d["texture"][1:]], d["uv"], [proj(p) for p in ps], sh))
        quads.sort(key=lambda q: "glass" in q[0])
        for t, uv, (a, b, c), sh in quads:
            T = tex(t); ux, uy, uz = b[0] - a[0], b[1] - a[1], b[2] - a[2]; vx, vy, vz = c[0] - b[0], c[1] - b[1], c[2] - b[2]; det = ux * vy - uy * vx
            if abs(det) < 1e-6: continue
            xs = [a[0], b[0], c[0], a[0] + vx]; ys = [a[1], b[1], c[1], a[1] + vy]; X0, X1, Y0, Y1 = max(0, int(min(xs))), min(S, int(max(xs)) + 2), max(0, int(min(ys))), min(S, int(max(ys)) + 2)
            if X0 >= X1 or Y0 >= Y1: continue
            gx, gy = np.meshgrid(np.arange(X0, X1) + .5, np.arange(Y0, Y1) + .5); dx, dy = gx - a[0], gy - a[1]; s = (dx * vy - dy * vx) / det; q = (dy * ux - dx * uy) / det; ok = (s >= 0) & (s <= 1) & (q >= 0) & (q <= 1); z = a[2] + s * uz + q * vz; ok &= z < zb[Y0:Y1, X0:X1] - 1e-4
            H, W = T.shape[:2]; tu = np.clip(((uv[0] + s * (uv[2] - uv[0])) / 16 * W).astype(int), 0, W - 1); tv = np.clip(((uv[1] + q * (uv[3] - uv[1])) / 16 * H).astype(int), 0, H - 1); px = T[tv, tu]; al = px[..., 3:] / 255; reg = img[Y0:Y1, X0:X1]; reg[ok] = (px[..., :3] * sh * al + reg * (1 - al))[ok]
            if "glass" not in t: zb[Y0:Y1, X0:X1][ok] = z[ok]
        im = Image.fromarray(img.clip(0, 255).astype("uint8")); ImageDraw.Draw(im).text((8, 6), name, fill=(255, 255, 255)); sheet.paste(im, (i % cols * S, i // cols * S))
    sheet.save(path)

textures(); models(); items(); data()
if len(sys.argv) > 1: preview(sys.argv[1])

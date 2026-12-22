"""Images de JEI au style des menus (pack intégré multimedia:hud). Dessinées 4 fois plus fines que celles de JEI.
Usage : python tools/pack_jei.py"""
import json
import math
import os
from PIL import Image, ImageDraw

HUD = 'multimedia/src/main/resources/resourcepacks/hud/assets/'
OUT = HUD + 'jei/textures/gui/sprites/'
K, S = 4, 4  # finesse de l'image, puis surdessin avant réduction
BLANC, GRIS, OR, OR_HAUT, OR_BAS, ENCRE = (245, 243, 238), (169, 174, 187), (227, 174, 79), (237, 187, 96), (221, 164, 67), (26, 20, 8)
NUIT, FOND, CASE = (12, 16, 24), (18, 23, 33), (40, 46, 58)


class T:
    """Toile d'un sprite, mesures en pixels d'origine de JEI."""
    def __init__(self, w, h):
        self.w, self.h = w, h
        self.i = Image.new('RGBA', (w * K * S, h * K * S), (0, 0, 0, 0))

    def _pose(self, f):
        c = Image.new('RGBA', self.i.size, (0, 0, 0, 0))
        f(ImageDraw.Draw(c))
        self.i = Image.alpha_composite(self.i, c)
        return self

    def rond(self, x, y, w, h, r, c, a=255):
        k = K * S
        return self._pose(lambda d: d.rounded_rectangle([x * k, y * k, (x + w) * k - 1, (y + h) * k - 1], r * k, fill=c + (a,)))

    def ligne(self, pts, e, c, a=255):
        k = K * S

        def f(d):
            p = [(x * k, y * k) for x, y in pts]
            d.line(p, fill=c + (a,), width=max(1, round(e * k)), joint='curve')
            for x, y in (p[0], p[-1]):
                q = e * k / 2
                d.ellipse([x - q, y - q, x + q, y + q], fill=c + (a,))
        return self._pose(f)

    def forme(self, pts, c, a=255):
        return self._pose(lambda d: d.polygon([(x * K * S, y * K * S) for x, y in pts], fill=c + (a,)))

    def cercle(self, x, y, r, c, e=0, a=255):
        k = K * S
        b = [(x - r) * k, (y - r) * k, (x + r) * k, (y + r) * k]
        return self._pose(lambda d: d.ellipse(b, outline=c + (a,), width=round(e * k)) if e else d.ellipse(b, fill=c + (a,)))

    def degrade(self, haut, bas):
        """Recolore la dernière forme pleine : dégradé vertical, opacité gardée."""
        g = Image.new('RGBA', self.i.size)
        d = ImageDraw.Draw(g)
        for y in range(self.i.height):
            t = y / self.i.height
            d.line([0, y, self.i.width, y], fill=tuple(round(p + (q - p) * t) for p, q in zip(haut, bas)) + (255,))
        g.putalpha(self.i.getchannel('A'))
        self.i = g
        return self

    def garde(self, nom):
        f = OUT + nom + '.png'
        os.makedirs(os.path.dirname(f), exist_ok=True)
        self.i.resize((self.w * K, self.h * K), Image.LANCZOS).save(f)


def panneau(nom, taille, r, fond=FOND, a=250, bord=70):
    T(taille, taille).rond(0, 0, taille, taille, r, (255, 255, 255), bord).rond(.5, .5, taille - 1, taille - 1, r - .5, fond, 255).garde(nom) if a == 255 else \
        T(taille, taille).rond(0, 0, taille, taille, r, tuple(round(c + (255 - c) * bord / 400) for c in fond), a).rond(.5, .5, taille - 1, taille - 1, r - .5, fond, a).garde(nom)


for n in ('gui_background', 'ingredient_list_background', 'bookmark_list_background', 'recipe_preview_background', 'interactive_ingredient_tooltip_background'):
    panneau(n, 64, 9)
panneau('single_recipe_background', 64, 7, (29, 35, 47), 255, 40)
panneau('completion_overlay_background', 20, 1, NUIT, 235)

for n in ('slot', 'ingredient_list_slot_background', 'bookmark_list_slot_background', 'recipe_catalyst_slot_background'):
    T(18, 18).rond(.5, .5, 17, 17, 4, CASE).garde(n)
T(26, 26).rond(0, 0, 26, 26, 6.5, OR).degrade(OR_HAUT, OR_BAS).rond(1.1, 1.1, 23.8, 23.8, 5.4, (31, 28, 22)).garde('output_slot')

T(20, 20).rond(.5, .5, 19, 19, 5, (30, 35, 45)).garde('button_disabled')
T(20, 20).rond(.5, .5, 19, 19, 5, (52, 59, 73)).garde('button_enabled')
T(20, 20).rond(.5, .5, 19, 19, 5, OR).rond(1.4, 1.4, 17.2, 17.2, 4.1, (66, 74, 91)).garde('button_highlight')
T(20, 20).rond(.5, .5, 19, 19, 5, (104, 84, 45)).garde('button_pressed')
T(20, 20).rond(.5, .5, 19, 19, 5, OR).rond(1.4, 1.4, 17.2, 17.2, 4.1, (124, 100, 54)).garde('button_pressed_highlight')
T(20, 20).rond(0, 0, 20, 20, 6, (62, 68, 82)).rond(.7, .7, 18.6, 18.6, 5.3, (7, 9, 13)).garde('search_background')
T(14, 50).rond(1, 0, 12, 50, 5.5, (30, 35, 45)).garde('scrollbar_background')
T(12, 15).rond(1, 0, 10, 15, 4.5, OR).degrade(OR_HAUT, OR_BAS).garde('scrollbar_marker')

# Onglets de catégories (au-dessus de la fenêtre), catalyseurs (à gauche) et options (à gauche, au bord)
T(24, 24).rond(.5, 1, 23, 22, 6, OR).degrade(OR_HAUT, OR_BAS).rond(1.7, 2.2, 20.6, 19.6, 4.8, (31, 28, 22)).garde('tab_selected')
T(24, 24).rond(.5, 1, 23, 22, 6, (40, 46, 58)).rond(1, 1.5, 22, 21, 5.5, FOND).garde('tab_unselected')
for n in ('catalyst_tab', 'recipe_options_tab'):
    T(28, 28).rond(0, 0, 36, 28, 8, (52, 58, 71), 250).rond(.5, .5, 36, 27, 7.5, FOND, 250).garde(n)


def fleche(c):
    return T(22, 16).ligne([(2, 8), (18.6, 8)], 2.6, c).ligne([(13.4, 2.8), (19, 8), (13.4, 13.2)], 2.6, c)


fleche((78, 85, 101)).garde('recipe_arrow')
fleche(OR).garde('recipe_arrow_filled')
T(13, 13).ligne([(6.5, 1.8), (6.5, 11.2)], 2.4, GRIS).ligne([(1.8, 6.5), (11.2, 6.5)], 2.4, GRIS).garde('recipe_plus_sign')

I = 'icons/'
T(9, 9).ligne([(3.3, 1.8), (6, 4.5), (3.3, 7.2)], 1.3, BLANC).garde(I + 'arrow_next')
T(9, 9).ligne([(5.7, 1.8), (3, 4.5), (5.7, 7.2)], 1.3, BLANC).garde(I + 'arrow_previous')


def signet(t, x, y, w, h, c, plein):
    p = [(x, y), (x + w, y), (x + w, y + h), (x + w / 2, y + h * .72), (x, y + h)]
    return t.forme(p, c) if plein else t.ligne(p + [p[0], p[1]], 1.3, c)


signet(T(16, 16), 4.3, 2.8, 7.4, 10.6, GRIS, False).garde(I + 'bookmark_button_disabled')
signet(T(16, 16), 4, 2.4, 8, 11.4, OR, True).garde(I + 'bookmark_button_enabled')
signet(T(9, 9), 2, 1, 5, 7, OR, True).garde(I + 'recipe_bookmark')
signet(T(16, 16), 2, 3, 5.6, 9.5, OR, True).ligne([(10, 5), (14, 5)], 1.3, BLANC).ligne([(10, 8), (14, 8)], 1.3, BLANC).ligne([(10, 11), (14, 11)], 1.3, BLANC).garde(I + 'bookmarks_first')


def etabli(t, c, d):
    for i in range(4):
        t.rond(2 + i % 2 * 4, 4 + i // 2 * 4, 3.3, 3.3, .8, c)
    return t.ligne([(10.6, 8), (14.2, 8)], 1.3, d).ligne([(12.6, 6), (14.4, 8), (12.6, 10)], 1.3, d)


etabli(T(16, 16), OR, BLANC).garde(I + 'craftable_first')


def horloge(c):
    return T(16, 16).cercle(8, 8, 5.9, c, 1.3).ligne([(8, 4.8), (8, 8.2), (10.4, 9.6)], 1.3, c)


horloge(GRIS).garde(I + 'history_button_disabled')
horloge(OR).garde(I + 'history_button_enabled')


def engrenage(c):
    t = T(16, 16)
    for i in range(8):
        a = i * math.pi / 4
        t.ligne([(8 + math.cos(a) * 4.4, 8 + math.sin(a) * 4.4), (8 + math.cos(a) * 6.2, 8 + math.sin(a) * 6.2)], 1.9, c)
    return t.cercle(8, 8, 4.7, c, 1.6)


engrenage(BLANC).garde(I + 'config_button')
engrenage((229, 115, 95)).garde(I + 'config_button_cheat')
T(16, 16).cercle(8, 8, 6.2, OR, 1.3).cercle(8, 4.9, .95, OR).ligne([(8, 7.3), (8, 11.2)], 1.5, OR).garde(I + 'info')
T(7, 7).ligne([(3.5, 1.1), (3.5, 5.9)], 1.2, BLANC).ligne([(1.1, 3.5), (5.9, 3.5)], 1.2, BLANC).garde(I + 'recipe_transfer')
T(36, 36).ligne([(5, 11), (12, 11), (23, 26), (30, 26)], 2.6, GRIS).ligne([(5, 26), (12, 26), (23, 11), (30, 11)], 2.6, GRIS) \
    .ligne([(26, 7), (31, 11), (26, 15)], 2.6, GRIS).ligne([(26, 22), (31, 26), (26, 30)], 2.6, GRIS).garde(I + 'shapeless_icon')

# Seulement les textes : JEI garde ses autres couleurs
textes = {'anvilExperienceCostText': '0xFFE3AE4F', 'grindstoneExperienceRewardText': '0xFFE3AE4F', 'bookmarkedRecipeOverlay': '0x18E3AE4F',
          'ghostIngredientDragHoverHighlight': '0x80E3AE4F', 'ghostIngredientDragTargetHighlight': '0x40E3AE4F',
          'bookmarkDragPageFlipHighlight': '0x80E3AE4F', 'bookmarkDragPageFlipHint': '0x40E3AE4F', 'lookupHistoryLine': '0xFF4A5264',
          'pageNavigationBackground': '0x00090C12', 'pageNavigationText': '0xFFF5F3EE', 'recipeCategoryIconText': '0xFFF5F3EE', 'recipeCategoryTitleText': '0xFFF5F3EE',
          'recipeScrollBoxText': '0xFFF5F3EE', 'recipeTextWidgetText': '0xFFF5F3EE', 'searchFieldText': '0xFFF5F3EE', 'searchFieldErrorText': '0xFFE5735F',
          'tagInformationText': '0xFFC9CCD3', 'tagInformationIdentifierText': '0xFFA9AEBB', 'tagContentTooltipCountText': '0xFFA9AEBB'}
for n in ('BrewingSteps', 'CompostingChance', 'CookingExperience', 'CookingTime', 'FuelSmeltCount'):
    textes['recipe' + n + 'Text'] = '0xFFA9AEBB'
os.makedirs(HUD + 'jei/gui', exist_ok=True)
with open(HUD + 'jei/gui/colors.json', 'w', encoding='utf8', newline='\n') as f:
    json.dump(textes, f, indent=2)
    f.write('\n')

# Flèches de page de l'inventaire créatif (Fabric) : normal, survolé, coupé ; deux boutons de 11 x 12 côte à côte
im = T(64, 64)
for i, (x, y, fond, c) in enumerate(((0, 0, (52, 59, 73), BLANC), (22, 0, OR, ENCRE), (0, 12, (24, 29, 39), (92, 99, 115)))):
    for d in (0, 1):
        a = x + d * 11
        im.rond(a + .4, y + .8, 10.2, 10.4, 3, fond)
        m, s = a + 5.5, 1.5 if d else -1.5
        im.ligne([(m - s * .6, y + 3.6), (m + s * .8, y + 6), (m - s * .6, y + 8.4)], 1.2, c)
petit = im.i.resize((64 * K, 64 * K), Image.LANCZOS)
tout = Image.new('RGBA', (256 * K, 256 * K), (0, 0, 0, 0))
tout.paste(petit, (0, 0))
os.makedirs(HUD + 'fabric/textures/gui', exist_ok=True)
tout.save(HUD + 'fabric/textures/gui/creative_buttons.png', optimize=True)

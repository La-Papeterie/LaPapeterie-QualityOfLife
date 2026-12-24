package fr.lapapeterie.mobilier.client;

import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.platform.Window;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.math.Axis;
import fr.lapapeterie.mobilier.Def;
import fr.lapapeterie.mobilier.Mobilier;
import fr.lapapeterie.mobilier.Reseau;
import fr.lapapeterie.qualityoflife.client.menu.Rendu;
import fr.lapapeterie.qualityoflife.client.menu.ui.Toile;
import fr.lapapeterie.qualityoflife.client.menu.ui.Ui;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.ItemStack;
import org.joml.Matrix4f;
import org.lwjgl.glfw.GLFW;
import org.lwjgl.opengl.GL11;

/** Catalogue La Papeterie : un vrai magazine. Pièces décorées en 3D, pages de produits, onglets par rayon, pages qui se tournent. */
public class CatalogueScreen extends Screen {
    private static final int PAPIER = 0xFFF7F4EC, ENCRE = 0xFF1C2230, SOURD = 0xFF6C7280, BLEU = 0xFF1F4E79, SOLEIL = 0xFFF0B429;
    private static final int COL = 3, LIG = 4;
    private static final float DUREE = .75f;
    private static final String[] ONGLETS = {"Cuisine", "Bain", "Chambre", "Salon", "Bureau", "Garage", "Entrée", "Jardin", "Enfants", "Lumière", "Déco", "Peinture", "Multi", "Brico"};
    private static int derniere;

    /** Une page : couverture, sommaire, décor ou produits. */
    private record Page(int genre, int cat, Decor decor, List<Def> produits, int n) {}

    private final BlockPos atelier;
    private final List<Page> pages = new ArrayList<>();
    private final int[] rayon = new int[Def.CATEGORIES.length];
    private int vue, vers = -1;
    private float tourne, entree;
    private long image;
    private Ui ui;
    private Toile t;
    private Def fiche;
    private float ouvre;
    private boolean ouverte, arrete;
    /** Les deux doubles pages qui se croisent sont dessinées une fois, au départ du mouvement. */
    private boolean cuites;
    private TextureTarget avant, apres;
    /** Livre à l'écran, en unités de toile. */
    private float lx, ly, pw, ph;
    private final List<Runnable> dessus = new ArrayList<>();

    public CatalogueScreen(BlockPos atelier) {
        super(Component.literal("Catalogue d'aménagement"));
        this.atelier = atelier;
        pages.add(new Page(0, -1, Decor.TOUS.isEmpty() ? null : Decor.TOUS.get(0), null, 0));
        pages.add(new Page(1, -1, null, null, 0));
        for (int c = 0; c < Def.CATEGORIES.length; c++) {
            int k = c;
            List<Decor> d = Decor.TOUS.stream().filter(x -> x.cat.equals(Def.CATEGORIES[k])).toList();
            List<Def> p = rayon(k);
            List<Page> prod = new ArrayList<>();
            int feuilles = Math.max(d.size(), (p.size() + COL * LIG - 1) / (COL * LIG)); // articles répartis : aucune page presque vide
            for (int i = 0; i < feuilles; i++) prod.add(new Page(3, c, null, p.subList(p.size() * i / feuilles, p.size() * (i + 1) / feuilles), i));
            rayon[c] = pages.size() / 2;
            for (int i = 0; i < Math.max(d.size(), prod.size()); i++) { // photo à gauche, produits à droite
                if (i < d.size()) pages.add(new Page(2, c, d.get(i), null, i));
                if (i < prod.size()) pages.add(prod.get(i));
            }
            if (pages.size() % 2 == 1) pages.add(new Page(4, c, null, null, 0));
        }
        vue = Math.min(derniere, pages.size() / 2 - 1);
    }

    /** Meubles du rayon, puis articles des mods présents. */
    private static List<Def> rayon(int c) {
        List<Def> l = new ArrayList<>(Def.TOUS.stream().filter(x -> x.cat == c).toList());
        for (Def d : Def.ARTICLES) if (d.cat == c && !d.article().isEmpty()) {
            d.nom = d.article().getHoverName().getString();
            l.add(d);
        }
        return l;
    }

    // ------------------------------------------------------------------ navigation

    private void va(int v) {
        v = Math.max(0, Math.min(pages.size() / 2 - 1, v));
        if (vers >= 0 || v == vue) return;
        fiche = null;
        vers = v;
        cuites = false;
        tourne = 0;
        minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.BOOK_PAGE_TURN, .92f + (float) Math.random() * .12f, 1));
    }

    private void montre(Def d) {
        fiche = d;
        ouvre = 0;
        ouverte = false;
        ui.force("fiche", 0);
    }

    @Override
    public boolean keyPressed(int k, int scan, int mods) {
        if (k == GLFW.GLFW_KEY_RIGHT || k == GLFW.GLFW_KEY_PAGE_DOWN) va(vue + 1);
        else if (k == GLFW.GLFW_KEY_LEFT || k == GLFW.GLFW_KEY_PAGE_UP) va(vue - 1);
        else if (k == GLFW.GLFW_KEY_ESCAPE && fiche != null) fiche = null;
        else if (minecraft.options.keyInventory.matches(k, scan)) onClose();
        else return super.keyPressed(k, scan, mods);
        return true;
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double d) {
        va(vue + (d < 0 ? 1 : -1));
        return true;
    }

    @Override
    public boolean mouseClicked(double mx, double my, int b) {
        double k = minecraft.getWindow().getGuiScale();
        return b == 0 && ui != null && vers < 0 && ui.clic((float) (mx * k), (float) (my * k));
    }

    @Override
    public boolean mouseReleased(double mx, double my, int b) {
        return ui != null && ui.lache();
    }

    @Override public boolean isPauseScreen() { return false; }

    @Override
    public void removed() {
        derniere = vue;
        if (avant != null) avant.destroyBuffers();
        if (apres != null) apres.destroyBuffers();
        avant = apres = null;
    }

    // ------------------------------------------------------------------ dessin

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float pt) {
        if (arrete) return;
        try {
            t = Rendu.toile();
            if (ui == null) ui = new Ui(t);
            long now = System.nanoTime();
            float dt = image == 0 ? 0 : Math.min(.05f, (now - image) / 1e9f);
            image = now;
            entree = Math.min(1, entree + dt / .6f);
            Window w = minecraft.getWindow();
            float sx = (float) (mouseX * w.getGuiScale()), sy = (float) (mouseY * w.getGuiScale());
            ui.debut(w.getWidth(), w.getHeight(), sx, sy, dt);
            ph = Math.min(t.h - 90, (t.w - 250) / 2 * 1.32f);
            pw = ph / 1.32f;
            lx = t.w / 2;
            ly = (t.h - ph) / 2 + 40 * (1 - doux(entree));
            table(g);
            if (vers >= 0) {
                tourne += dt / DUREE;
                if (tourne >= 1) {
                    vue = vers;
                    vers = -1;
                }
            }
            if (vers < 0) double_(g, vue, true);
            else feuille(g);
        } catch (Exception e) {
            arrete = true;
            Mobilier.LOG.error("Catalogue", e);
            minecraft.execute(this::onClose);
        }
    }

    private static float doux(float x) {
        return x * x * (3 - 2 * x);
    }

    private float u() {
        return t.u;
    }

    /** Fond, ombre du livre et tranche des pages. */
    private void table(GuiGraphics g) {
        t.rect(0, 0, t.w, t.h, 0xB0080A10);
        t.ombre(lx - pw, ly + 14, pw * 2, ph, 10, 46, 0xC0000000);
        t.rond(lx - pw - 9, ly - 7, pw * 2 + 18, ph + 14, 8, BLEU);
        for (int i = 4; i > 0; i--) {
            t.rect(lx - pw - i * 1.6f, ly + i, pw, ph - i * 2, i % 2 == 0 ? 0xFFE6E1D4 : 0xFFD8D2C3);
            t.rect(lx + i * 1.6f, ly + i, pw, ph - i * 2, i % 2 == 0 ? 0xFFE6E1D4 : 0xFFD8D2C3);
        }
        envoie(g);
    }

    /** Nouvelle couche de dessin, sans perdre les zones de clic. */
    private void nouveau() {
        t.debut(minecraft.getWindow().getWidth(), minecraft.getWindow().getHeight());
    }

    private void double_(GuiGraphics g, int v, boolean actif) {
        dessus.clear();
        page(g, pages.get(v * 2), lx - pw, actif);
        page(g, pages.get(v * 2 + 1), lx, actif);
        // creux de la reliure
        t.degrade(lx - 46, ly, 46, ph, 0, 0, 0x50000000, 0x50000000);
        t.degrade(lx, ly, 46, ph, 0x46000000, 0x46000000, 0, 0);
        if (actif) commandes();
        envoie(g);
        dessus.forEach(Runnable::run);
        if (actif && fiche != null) fiche(g);
        if (!t.lots.isEmpty()) envoie(g);
    }

    private void commandes() {
        for (int i = 0; i < ONGLETS.length; i++) { // onglets par rayon, sur la tranche
            int k = i;
            boolean ici = pages.get(vue * 2 + 1).cat == i || pages.get(vue * 2).cat == i;
            float h = (ph - 40) / ONGLETS.length, y = ly + 20 + i * h, x = lx + pw + 6;
            float a = ui.anim("o" + i, ui.zone("o" + i, x, y, 116, h - 5, () -> va(rayon[k])) || ici);
            t.rond(x - 12, y, 96 + 26 * a, h - 5, 9, ici ? SOLEIL : Toile.melange(0xFF2C5F8C, 0xFF3B78AC, a));
            t.texte(ONGLETS[i], x + 8, y + (h - 5) / 2, 17, 600, ici ? ENCRE : 0xFFFFFFFF);
        }
        if (vue > 0) ui.rondIcone("moins", "gauche", lx - pw - 46, ly + ph / 2, 24, Ui.BLANC, () -> va(vue - 1));
        ui.zone("sommaire", lx - pw - 70, ly, 48, 48, () -> va(0));
        t.rond(lx - pw - 70, ly, 48, 48, 24, 0x40FFFFFF);
        for (int i = 0; i < 3; i++) t.rond(lx - pw - 57, ly + 16 + i * 7, 22, 2.5f, 1, Ui.BLANC);
        if (fiche == null) {
            if (vue < pages.size() / 2 - 1) ui.zone("coin", lx + pw - 74, ly + ph - 74, 74, 74, () -> va(vue + 1));
            if (vue > 0) ui.zone("coin2", lx - pw, ly + ph - 74, 74, 74, () -> va(vue - 1));
        }
        float c = 26 + 22 * ui.anim("coin", ui.mx > lx + pw - 74 && ui.mx < lx + pw && ui.my > ly + ph - 74 && ui.my < ly + ph);
        if (vue < pages.size() / 2 - 1) for (int i = 0; i < c; i++) t.rect(lx + pw - c + i, ly + ph - i, 1.2f, i, i < 3 ? 0x60000000 : Toile.melange(0xFFD9D3C4, 0xFFFFFFFF, i / c)); // coin corné
    }

    // ------------------------------------------------------------------ pages

    private void page(GuiGraphics g, Page p, float x, boolean actif) {
        t.rect(x, ly, pw, ph, PAPIER);
        boolean gauche = x < lx;
        switch (p.genre) {
            case 0 -> couverture(g, p, x, actif);
            case 1 -> sommaire(x, actif);
            case 2 -> photo(g, p, x, actif);
            case 3 -> produits(g, p, x, actif);
            default -> {
                t.rect(x, ly, pw, ph, SOLEIL);
                String s = Def.CATEGORIES[p.cat];
                t.centre(s, x + pw / 2, ly + ph / 2 - 14, 46, 600, ENCRE);
                t.centre("La Papeterie · chez toi", x + pw / 2, ly + ph / 2 + 34, 20, 400, ENCRE);
            }
        }
        int n = pages.indexOf(p) + 1;
        if (p.genre == 3) {
            if (gauche) t.texte(String.valueOf(n), x + 26, ly + ph - 24, 15, 600, SOURD);
            else t.droite(String.valueOf(n), x + pw - 60, ly + ph - 24, 15, 600, SOURD);
        }
    }

    /** Envoie la couche en cours ; les trois méthodes suivantes sont remplacées par le banc d'aperçu hors jeu. */
    protected void envoie(GuiGraphics g) {
        Rendu.envoie(g, t);
        nouveau();
    }

    protected void decor(GuiGraphics g, Decor d, float x, float y, float w, float h, boolean actif) {
        envoie(g);
        float mx = actif ? Math.max(-1, Math.min(1, (ui.mx - t.w / 2) / (t.w / 2))) : 0, my = actif ? Math.max(-1, Math.min(1, (ui.my - t.h / 2) / (t.h / 2))) : 0;
        d.dessine(x * u(), y * u(), w * u(), h * u(), mx, my);
    }

    private void couverture(GuiGraphics g, Page p, float x, boolean actif) {
        if (p.decor != null) decor(g, p.decor, x, ly, pw, ph, actif);
        t.degrade(x, ly, pw, ph * .34f, 0xD0102A43, 0x00102A43, 0x00102A43, 0xD0102A43);
        t.texte("LA PAPETERIE", x + 34, ly + 52, 21, 600, SOLEIL);
        t.texte("Chez toi", x + 32, ly + 104, 66, 600, 0xFFFFFFFF);
        t.texte(Def.TOUS.size() + " meubles, luminaires et objets", x + 34, ly + 156, 20, 400, 0xFFFFFFFF);
        t.disque(x + pw - 84, ly + ph - 90, 58, SOLEIL);
        t.centre("Nouveau", x + pw - 84, ly + ph - 100, 21, 600, ENCRE);
        t.centre("catalogue", x + pw - 84, ly + ph - 77, 17, 400, ENCRE);
    }

    private void sommaire(float x, boolean actif) {
        t.texte("Au sommaire", x + 44, ly + 66, 40, 600, ENCRE);
        float y = ly + 118, h = (ph - 210) / Def.CATEGORIES.length;
        for (int i = 0; i < Def.CATEGORIES.length; i++, y += h) {
            int k = i, n = 0;
            n = rayon(i).size();
            float a = actif ? ui.anim("s" + i, ui.zone("s" + i, x + 36, y, pw - 72, h, () -> va(rayon[k]))) : 0;
            t.rond(x + 36, y + 2, pw - 72, h - 4, 10, Toile.voile(SOLEIL, a * .55f));
            t.texte(Def.CATEGORIES[i], x + 50 + 6 * a, y + h / 2, 23, 600, ENCRE);
            t.droite(n + " articles   p. " + (rayon[i] * 2 + 1), x + pw - 50, y + h / 2, 17, 400, SOURD);
            t.trait(x + 44, y + h, pw - 88, 0x22000000);
        }
        String s = atelier == null ? "Fabrication : ouvre ce catalogue depuis un établi d'aménagement." : "Clique sur un article pour le fabriquer ici.";
        for (String l : t.lignes(s, 16, 400, pw - 88)) {
            t.texte(l, x + 44, y + 28, 16, 400, SOURD);
            y += 21;
        }
    }

    private void photo(GuiGraphics g, Page p, float x, boolean actif) {
        Decor d = p.decor;
        decor(g, d, x, ly, pw, ph, actif);
        t.degrade(x, ly, pw, 190, 0xB0101722, 0x00101722, 0x00101722, 0xB0101722);
        t.texte(Def.CATEGORIES[p.cat].toUpperCase(java.util.Locale.FRENCH), x + 34, ly + 40, 16, 600, SOLEIL);
        float y = ly + 74;
        for (String l : t.lignes(d.titre, 34, 600, pw - 68)) {
            t.texte(l, x + 34, y, 34, 600, 0xFFFFFFFF);
            y += 38;
        }
        t.degrade(x, ly + ph - 110, pw, 110, 0x00101722, 0xB0101722, 0xB0101722, 0x00101722);
        List<String> l = t.lignes(d.texte, 17, 400, pw - 130);
        for (int i = 0; i < l.size(); i++) t.texte(l.get(i), x + 34, ly + ph - 34 - (l.size() - 1 - i) * 22, 17, 400, 0xFFFFFFFF);
        if (!actif) return;
        Decor.Objet pres = null;
        float[] ou = null;
        float min = 34;
        for (Decor.Objet o : d.objets) { // pastilles à survoler, comme sur une photo de magasin
            float[] e = o.def() == null ? null : d.ecran(o);
            if (e == null) continue;
            float ex = e[0] / u(), ey = e[1] / u(), dist = (float) Math.hypot(ex - ui.mx, ey - ui.my);
            t.disque(ex, ey, 6.5f, 0x90000000);
            t.disque(ex, ey, 5, 0xFFFFFFFF);
            if (dist < min) {
                min = dist;
                pres = o;
                ou = new float[]{ex, ey};
            }
        }
        if (pres == null || fiche != null) return;
        Def f = pres.def();
        float[] q = ou;
        ui.zone("p" + d.objets.indexOf(pres), ou[0] - 30, ou[1] - 30, 60, 60, () -> montre(f));
        dessus.add(() -> {
            float w = Math.max(150, t.largeur(f.nom, 18, 600) + 32), bx = Math.max(x + 8, Math.min(x + pw - w - 8, q[0] - w / 2)), by = q[1] - 78 < ly ? q[1] + 18 : q[1] - 78;
            t.disque(q[0], q[1], 9, SOLEIL);
            t.ombre(bx, by + 3, w, 58, 8, 14, 0x70000000);
            t.rond(bx, by, w, 58, 8, 0xFFFFFFFF);
            t.texte(f.nom, bx + 16, by + 20, 18, 600, ENCRE);
            t.texte("Voir l'article", bx + 16, by + 42, 14, 400, BLEU);
        });
    }

    private void produits(GuiGraphics g, Page p, float x, boolean actif) {
        t.texte(Def.CATEGORIES[p.cat], x + 34, ly + 40, 28, 600, ENCRE);
        int n = p.produits.size(), col = n <= 6 ? 2 : COL, lig = Math.max(2, (n + col - 1) / col);
        float cw = (pw - 56) / col, ch = (ph - 122) / lig;
        for (int i = 0; i < p.produits.size(); i++) {
            Def d = p.produits.get(i);
            float cx = x + 28 + i % col * cw, cy = ly + 66 + i / col * ch;
            float a = actif && fiche == null ? ui.anim("c" + i, ui.zone("c" + i, cx, cy, cw, ch, () -> montre(d))) : 0;
            t.rond(cx + 5, cy + 4, cw - 10, ch - 52, 8, Toile.melange(0xFFEBE6DA, 0xFFF9E3AE, a));
            t.texte(t.coupe(d.nom, 15.5f, 600, cw - 14), cx + 8, cy + ch - 34, 15.5f, 600, ENCRE);
            t.texte(t.coupe(resume(d), 12.5f, 400, cw - 14), cx + 8, cy + ch - 16, 12.5f, 400, SOURD);
        }
        envoie(g);
        for (int i = 0; i < p.produits.size(); i++) {
            Def d = p.produits.get(i);
            boolean sur = actif && fiche == null && ui.mx >= x + 28 + i % col * cw && ui.mx < x + 28 + (i % col + 1) * cw && ui.my >= ly + 66 + i / col * ch && ui.my < ly + 66 + (i / col + 1) * ch;
            float a = actif ? ui.vers("m" + i, sur ? 1 : 0, 6) : 0;
            modele(g, d, x + 28 + (i % col + .5f) * cw, ly + 66 + i / col * ch + (ch - 48) / 2, Math.min(cw - 30, ch - 72), 35 + 50 * a, 24, MobilierClient.teinte(d), a, d.lumiere > 0 || a > .3f);
        }
        profondeur();
    }

    protected void profondeur() {
        RenderSystem.clear(GL11.GL_DEPTH_BUFFER_BIT, Minecraft.ON_OSX);
    }

    /** Ce que fait le meuble, en deux mots. */
    private static String resume(Def d) {
        if (d.objet != null) return d.phrase;
        if (d.trous.length > 0) return "À garnir de légumes ou de fleurs";
        if (d.geste != null) switch (d.geste) {
            case "plante": return "À arroser à l'arrosoir";
            case "fleurs": return "À cueillir et à arroser";
            case "heure": return "Donne la date et le moment";
            case "globe": return "Dit où tu es";
            case "miroir": return "On se voit dedans";
            case "copie": return "Copie livres et cartes";
            case "tableau": return "Garde une note";
            case "papier": return "Donne du papier";
            case "pain": return "Grille le pain";
            case "the": return "Prépare le thé";
            case "eteint": return "Éteint les feux autour";
            case "arrose": return "Se remplit au robinet, arrose plantes et cultures";
            case "calin": return "Pour les câlins";
            case "jeu": return "Pour jouer";
            case "fusee": return "Tire un feu d'artifice";
            case "seche": return "Serviettes chaudes";
            case "cone": return "Se porte sur la tête";
            case "rideau": return "S'ouvre et se ferme";
            case "parasol": return "S'ouvre et se replie";
            case "tapis": return "Pour s'asseoir par terre";
            case "tipi": return "On s'y cache";
            default: break;
        }
        if (d.cafe) return "Prépare le café";
        if (d.toilettes) return "Soulage la vessie";
        if (d.atelier != null) return d.atelier.equals("couleur") ? "Mélange ta couleur" : "Fabrique les meubles";
        if (d.bac) return "Pour tremper le rouleau";
        if (d.dort) return "On y dort vraiment";
        if (d.canape || d.couche > 0) return "Pour s'allonger";
        if (d.chaleur) return "Chauffe tes casseroles";
        if (d.four) return "Cuit les plats";
        if (d.repare) return "Répare les véhicules";
        if (d.gonfle) return "Regonfle les pneus";
        if (d.eau) return "Eau courante";
        if (d.lumiere > 0) return d.lampe != null ? "Support d'ampoule : à visser, puis à relier au courant" : "S'allume d'un clic";
        if (d.assise > 0) return "Pour s'asseoir";
        if (d.cases > 0) return "Rangement, " + d.cases + " cases";
        return d.teinte >= 0 ? "Se peint et se teint" : "Décoration";
    }

    /** Meuble seul, cadré dans un carré (unités de toile). */
    protected void modele(GuiGraphics g, Def d, float cx, float cy, float taille, float lacet, float tangage, int couleur, float ouvert, boolean on) {
        float[] b = Modeles.bornes(d);
        float dx = b[3] - b[0], dy = b[4] - b[1], dz = b[5] - b[2], k = taille * u() / (float) minecraft.getWindow().getGuiScale() / Math.max(dy + .35f * (float) Math.hypot(dx, dz), (float) Math.hypot(dx, dz) * .95f);
        k = Math.min(k, taille * u() / (float) minecraft.getWindow().getGuiScale() * 1.6f);
        PoseStack p = g.pose();
        p.pushPose();
        p.translate(cx * u() / minecraft.getWindow().getGuiScale(), cy * u() / minecraft.getWindow().getGuiScale(), 200);
        p.mulPoseMatrix(new Matrix4f().scaling(k, -k, k));
        p.mulPose(Axis.XP.rotationDegrees(tangage));
        p.mulPose(Axis.YP.rotationDegrees(180 + lacet));
        p.translate(-(b[0] + b[3]) / 2, -(b[1] + b[4]) / 2, -(b[2] + b[5]) / 2);
        RenderSystem.enableDepthTest();
        MeubleRenderer.entier(d, on, ouvert * ouvert * (3 - 2 * ouvert), couleur, p, g.bufferSource(), 0xF000F0);
        g.flush();
        p.popPose();
    }

    // ------------------------------------------------------------------ fiche d'un article

    private void fiche(GuiGraphics g) {
        Def d = fiche;
        float a = doux(ui.vers("fiche", 1, 9)), w = Math.min(980, pw * 1.72f), h = Math.min(620, ph * .86f), x = lx - w / 2, y = ly + (ph - h) / 2 + 26 * (1 - a);
        ui.zone("fond", 0, 0, t.w, t.h, () -> fiche = null);
        ui.zone("carte", x, y, w, h, () -> {});
        t.alpha = a;
        t.rect(lx - pw, ly, pw * 2, ph, 0x70101722);
        t.ombre(x, y + 10, w, h, 18, 34, 0x90000000);
        t.rond(x, y, w, h, 18, 0xFFFFFFFF);
        float iw = w * .54f;
        t.rond(x + 14, y + 14, iw - 14, h - 28, 12, 0xFFF1ECDF, 0xFFDCD5C4);
        float cx = x + iw + 28, cw = w - iw - 54, cy = y + 50;
        t.texte(Def.CATEGORIES[d.cat].toUpperCase(java.util.Locale.FRENCH), cx, cy, 14, 600, BLEU);
        cy += 32;
        for (String l : t.lignes(d.nom, 30, 600, cw)) {
            t.texte(l, cx, cy, 30, 600, ENCRE);
            cy += 34;
        }
        for (String l : t.lignes(phrase(d), 16, 400, cw)) {
            t.texte(l, cx, cy, 16, 400, SOURD);
            cy += 21;
        }
        cy += 18;
        t.texte("Matériaux", cx, cy, 18, 600, ENCRE);
        cy += 16;
        List<Object[]> objets = new ArrayList<>();
        boolean assez = true;
        for (Map.Entry<String, Integer> c : d.cout.entrySet()) {
            int ai = possede(c.getKey());
            boolean ok = ai >= c.getValue() || creatif();
            assez &= ok;
            ItemStack s = exemple(c.getKey());
            objets.add(new Object[]{s, cx, cy});
            t.texte(t.coupe(nomDe(c.getKey(), s), 16, 400, cw - 110), cx + 44, cy + 17, 16, 400, ENCRE);
            t.droite(ai + " / " + c.getValue(), cx + cw, cy + 17, 16, 600, ok ? 0xFF2E8B57 : 0xFFC0392B);
            cy += 36;
        }
        boolean peut = atelier != null && assez;
        float by = y + h - 72;
        if (atelier == null) for (String l : t.lignes("À fabriquer depuis un établi d'aménagement.", 15, 400, cw)) t.texte(l, cx, by + 22, 15, 400, SOURD);
        else {
            float s = ui.anim("fab", peut && ui.zone("fab", cx, by, cw, 50, () -> ClientPlayNetworking.send(Reseau.MEUBLE, Reseau.meuble(atelier, d.id))));
            t.rond(cx, by, cw, 50, 25, peut ? Toile.melange(BLEU, 0xFF2F6DA6, s) : 0xFFC9CDD4);
            t.centre(peut ? d.n > 1 ? "Fabriquer (" + d.n + ")" : "Fabriquer" : "Il manque des matériaux", cx + cw / 2, by + 25, 19, 600, 0xFFFFFFFF);
        }
        if (d.pieces.length > 0) {
            ui.zone("ouvrir", x + 30, y + h - 70, 130, 40, () -> ouverte = !ouverte);
            t.rond(x + 30, y + h - 70, 130, 40, 20, 0xFFFFFFFF);
            t.centre(ouverte ? "Fermer" : "Ouvrir", x + 95, y + h - 50, 16, 600, ENCRE);
        }
        t.alpha = 1;
        envoie(g);
        profondeur();
        ouvre = Math.max(0, Math.min(1, ouvre + (ouverte ? 1 : -1) * ui.dt / .6f));
        modele(g, d, x + iw / 2 + 7, y + h / 2 - 12, Math.min(iw, h) * .74f * (.9f + .1f * a), 35 + ui.temps * 14 % 360, 20, MobilierClient.teinte(d), ouvre, true);
        icones(g, objets);
    }

    protected int possede(String cle) {
        return Reseau.possede(minecraft.player.getInventory(), cle);
    }

    protected boolean creatif() {
        return minecraft.player.getAbilities().instabuild;
    }

    protected void icones(GuiGraphics g, List<Object[]> objets) {
        float gs = (float) minecraft.getWindow().getGuiScale();
        for (Object[] o : objets) {
            g.pose().pushPose();
            g.pose().translate((float) o[1] * u() / gs, (float) o[2] * u() / gs, 300);
            float k = 34 * u() / gs / 16;
            g.pose().scale(k, k, 1);
            g.renderItem((ItemStack) o[0], 0, 0);
            g.pose().popPose();
        }
        g.flush();
    }

    private static String phrase(Def d) {
        StringBuilder s = new StringBuilder(resume(d)).append('.');
        if (d.pieces.length > 0) s.append(" Portes et tiroirs s'ouvrent à la main.");
        if (d.teinte >= 0) s.append(" Couleur au choix : colorant ou rouleau.");
        if (d.courant) s.append(" Se branche sur le courant.");
        if (d.canape) s.append(" Touche S'asseoir pour s'allonger.");
        return s.toString();
    }

    protected ItemStack exemple(String cle) {
        if (!cle.startsWith("#")) return new ItemStack(BuiltInRegistries.ITEM.get(new ResourceLocation(cle)));
        var l = BuiltInRegistries.ITEM.getTag(TagKey.create(Registries.ITEM, new ResourceLocation(cle.substring(1))));
        return l.isEmpty() || l.get().size() == 0 ? ItemStack.EMPTY : new ItemStack(l.get().get((int) (System.currentTimeMillis() / 1200 % l.get().size())));
    }

    protected String nomDe(String cle, ItemStack s) {
        return switch (cle) {
            case "#minecraft:planks" -> "Planches, au choix";
            case "#minecraft:wool" -> "Laine, au choix";
            case "#minecraft:saplings" -> "Pousse d'arbre";
            case "#minecraft:small_flowers" -> "Fleurs";
            default -> s.getHoverName().getString();
        };
    }

    // ------------------------------------------------------------------ page qui se tourne

    private TextureTarget tampon(TextureTarget c, GuiGraphics g, int v) {
        Window w = minecraft.getWindow();
        if (c == null) c = new TextureTarget(w.getWidth(), w.getHeight(), true, Minecraft.ON_OSX);
        else if (c.width != w.getWidth() || c.height != w.getHeight()) c.resize(w.getWidth(), w.getHeight(), Minecraft.ON_OSX);
        c.setClearColor(0, 0, 0, 0);
        c.clear(Minecraft.ON_OSX);
        c.bindWrite(true);
        double_(g, v, false);
        g.flush();
        // les voiles transparents ont troué l'opacité de l'image : elle redevient pleine
        RenderSystem.colorMask(false, false, false, true);
        RenderSystem.clearColor(0, 0, 0, 1);
        RenderSystem.clear(GL11.GL_COLOR_BUFFER_BIT, Minecraft.ON_OSX);
        RenderSystem.colorMask(true, true, true, true);
        return c;
    }

    private void feuille(GuiGraphics g) {
        g.flush();
        Window f = minecraft.getWindow();
        if (!cuites || avant.width != f.getWidth() || avant.height != f.getHeight()) {
            avant = tampon(avant, g, vue);
            apres = tampon(apres, g, vers);
            minecraft.getMainRenderTarget().bindWrite(true);
            cuites = true;
        }
        boolean av = vers > vue;
        float p = doux(tourne), q = av ? p : 1 - p;
        // Q = 0 : feuille à droite, 1 : à gauche. « Droite » montre le recto (ancienne page), « gauche » le verso (nouvelle).
        TextureTarget recto = av ? avant : apres, verso = av ? apres : avant;
        moitie(g, recto, -1);
        moitie(g, verso, 1);
        RenderSystem.enableDepthTest();
        RenderSystem.disableCull();
        RenderSystem.clear(GL11.GL_DEPTH_BUFFER_BIT, Minecraft.ON_OSX);
        int n = 48;
        float[] px = new float[n + 1], pz = new float[n + 1], an = new float[n + 1];
        for (int i = 0; i <= n; i++) { // le bord extérieur part le premier : la feuille se courbe
            float s = i / (float) n;
            an[i] = (float) Math.PI * doux(Math.max(0, Math.min(1, q * 1.55f - .55f * (q < .5f ? 1 - s : s * .4f + .3f))));
            if (i > 0) {
                px[i] = px[i - 1] + (float) Math.cos(an[i]) / n;
                pz[i] = pz[i - 1] + (float) Math.sin(an[i]) / n;
            }
        }
        ombre(g, px[n], pz[n]);
        RenderSystem.disableBlend();
        RenderSystem.enableDepthTest();
        RenderSystem.disableCull();
        for (int i = 0; i < n; i++) {
            float a = (an[i] + an[i + 1]) / 2;
            boolean face = Math.cos(a) >= 0 && px[i + 1] >= px[i] - 1e-6;
            RenderSystem.setShader(GameRenderer::getPositionTexColorShader);
            RenderSystem.setShaderTexture(0, (face ? recto : verso).getColorTextureId());
            BufferBuilder b = Tesselator.getInstance().getBuilder();
            b.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);
            int k = Math.round(255 * (.66f + .34f * (float) Math.abs(Math.cos(a)) - (face ? 0 : .05f * (float) Math.sin(a))));
            bande(g, b, px[i], pz[i], i / (float) n, face, k, false);
            bande(g, b, px[i + 1], pz[i + 1], (i + 1) / (float) n, face, k, true);
            BufferUploader.drawWithShader(b.end());
        }
        RenderSystem.enableCull();
        RenderSystem.clear(GL11.GL_DEPTH_BUFFER_BIT, Minecraft.ON_OSX);
    }

    private void bande(GuiGraphics g, BufferBuilder b, float px, float pz, float s, boolean face, int k, boolean retour) {
        float z = 1 + .16f * pz, gs = (float) minecraft.getWindow().getGuiScale(), x = (lx + px * pw * z) * u() / gs, m = ly + ph / 2;
        float tu = (lx + (face ? s : -s) * pw) / t.w, haut = (m - ph / 2 * z - pz * 16) * u() / gs, bas = (m + ph / 2 * z - pz * 16) * u() / gs;
        Matrix4f mat = g.pose().last().pose();
        float vh = 1 - ly / t.h, vb = 1 - (ly + ph) / t.h;
        if (!retour) {
            b.vertex(mat, x, haut, 100 + pz * 60).uv(tu, vh).color(k, k, k, 255).endVertex();
            b.vertex(mat, x, bas, 100 + pz * 60).uv(tu, vb).color(k, k, k, 255).endVertex();
        } else {
            b.vertex(mat, x, bas, 100 + pz * 60).uv(tu, vb).color(k, k, k, 255).endVertex();
            b.vertex(mat, x, haut, 100 + pz * 60).uv(tu, vh).color(k, k, k, 255).endVertex();
        }
    }

    /** Page immobile, sous la feuille : à gauche ({@code -1}) ou à droite. */
    private void moitie(GuiGraphics g, TextureTarget c, int cote) {
        float gs = (float) minecraft.getWindow().getGuiScale(), x0 = cote < 0 ? lx - pw : lx, x1 = x0 + pw;
        RenderSystem.disableDepthTest();
        RenderSystem.disableBlend();
        RenderSystem.setShader(GameRenderer::getPositionTexColorShader);
        RenderSystem.setShaderTexture(0, c.getColorTextureId());
        BufferBuilder b = Tesselator.getInstance().getBuilder();
        Matrix4f m = g.pose().last().pose();
        b.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);
        float k = u() / gs, vh = 1 - ly / t.h, vb = 1 - (ly + ph) / t.h;
        b.vertex(m, x0 * k, ly * k, 0).uv(x0 / t.w, vh).color(255, 255, 255, 255).endVertex();
        b.vertex(m, x0 * k, (ly + ph) * k, 0).uv(x0 / t.w, vb).color(255, 255, 255, 255).endVertex();
        b.vertex(m, x1 * k, (ly + ph) * k, 0).uv(x1 / t.w, vb).color(255, 255, 255, 255).endVertex();
        b.vertex(m, x1 * k, ly * k, 0).uv(x1 / t.w, vh).color(255, 255, 255, 255).endVertex();
        BufferUploader.drawWithShader(b.end());
    }

    /** Ombre que la feuille levée jette sur la page d'en dessous. */
    private void ombre(GuiGraphics g, float bord, float haut) {
        nouveau();
        int c = Math.round(110 * Math.min(1, haut * 1.4f)) << 24;
        float x = lx + bord * pw, l = 60 + 160 * haut;
        t.entre(lx - pw, ly, pw * 2, ph);
        if (bord > 0) {
            t.rect(lx, ly, x - lx, ph, c);
            t.degrade(x, ly, l, ph, c, c, 0, 0);
        } else {
            t.rect(x, ly, lx - x, ph, c);
            t.degrade(x - l, ly, l, ph, 0, 0, c, c);
        }
        t.sort();
        Rendu.envoie(g, t);
        nouveau();
    }
}

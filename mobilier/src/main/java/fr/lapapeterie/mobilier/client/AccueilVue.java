package fr.lapapeterie.mobilier.client;

import fr.lapapeterie.mobilier.Accueil;
import fr.lapapeterie.qualityoflife.client.menu.Rendu;
import fr.lapapeterie.qualityoflife.client.menu.ui.Toile;
import fr.lapapeterie.qualityoflife.client.menu.ui.Ui;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;

/** Borne d'accueil chez le joueur : lance la cinématique à l'entrée dans la zone, tient la caméra pendant les plans de la ville, et montre l'écran de réglage. */
public final class AccueilVue {
    private AccueilVue() {}

    static void init() {
        com.persomanager.client.PersoClientApi.apresCreation = AccueilVue::joue; // premier personnage créé : la cinématique suit, où qu'il soit
        WorldRenderEvents.AFTER_ENTITIES.register(c -> { // zone visible pendant le réglage
            if (!(Minecraft.getInstance().screen instanceof Reglage r) || c.consumers() == null) return;
            var cam = c.camera().getPosition();
            var p = c.matrixStack();
            var o = r.borne.getBlockPos();
            p.pushPose();
            p.translate(o.getX() + .5 - cam.x, o.getY() - cam.y, o.getZ() + .5 - cam.z);
            var b = c.consumers().getBuffer(RenderType.lightning());
            var m = p.last().pose();
            int n = 64;
            for (int i = 0; i < n; i++) {
                float a0 = i * Mth.TWO_PI / n, a1 = (i + 1) * Mth.TWO_PI / n, x0 = Mth.cos(a0) * r.rayon, z0 = Mth.sin(a0) * r.rayon, x1 = Mth.cos(a1) * r.rayon, z1 = Mth.sin(a1) * r.rayon;
                b.vertex(m, x0, 0, z0).color(240, 180, 41, 120).endVertex();
                b.vertex(m, x1, 0, z1).color(240, 180, 41, 120).endVertex();
                b.vertex(m, x1, r.hauteur, z1).color(240, 180, 41, 10).endVertex();
                b.vertex(m, x0, r.hauteur, z0).color(240, 180, 41, 10).endVertex();
            }
            p.popPose();
        });
    }

    /** À chaque tic, pour chaque borne chargée. */
    public static void surveille(Accueil.Entite e) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return;
        if (!e.contient(mc.player.position())) {
            e.dedans = false;
            return;
        }
        if (actif()) e.dedans = true; // lancée juste après la création du personnage : la borne ne la rejoue pas
        // déjà vue depuis l'entrée ; ou pas encore le moment (création du personnage, chargement, au volant) : elle attend
        if (e.dedans || !com.persomanager.client.PersoClientApi.arrive() || mc.screen != null || mc.getOverlay() != null || mc.player.tickCount < 40 || mc.player.isPassenger() || !mc.player.isAlive() || mc.player.isSpectator()) return;
        e.dedans = true;
        joue();
    }

    static void joue() {
        Minecraft.getInstance().setScreen(new Cinematique());
    }

    public static boolean actif() {
        return Minecraft.getInstance().screen instanceof Cinematique;
    }

    public static double[] camera(Entity e, float pt) {
        return Minecraft.getInstance().screen instanceof Cinematique c && e != null ? c.camera(e, pt) : null;
    }

    /** Tout le monde peut revoir la cinématique ; les admins règlent aussi la zone. */
    public static void ouvre(Accueil.Entite e, boolean admin) {
        if (Minecraft.getInstance().player.isPassenger()) return;
        Minecraft.getInstance().setScreen(admin ? new Reglage(e) : new Revoir(e));
    }

    private static final class Revoir extends Screen {
        private final Accueil.Entite borne;
        private Ui ui;
        private long avant;

        Revoir(Accueil.Entite e) {
            super(Component.literal("Borne d'accueil"));
            borne = e;
        }

        @Override
        public void render(GuiGraphics g, int mx, int my, float pt) {
            try {
                Toile t = Rendu.toile();
                if (ui == null) ui = new Ui(t);
                var f = minecraft.getWindow();
                long n = System.nanoTime();
                ui.debut(f.getWidth(), f.getHeight(), px(mx), px(my), Math.min(.05f, (n - avant) / 1e9f));
                avant = n;
                float w = 520, h = 250, x = (t.w - w) / 2, y = (t.h - h) / 2;
                t.ombre(x, y + 8, w, h, 20, 30, 0x90000000);
                t.rond(x, y, w, h, 20, 0xF012161F);
                t.texte("Bienvenue à Los Peritos", x + 30, y + 46, 28, 600, Ui.BLANC);
                float cy = y + 86;
                for (String l : t.lignes("Revois la présentation de la ville quand tu veux. Elle dure trois minutes, avec des sous-titres.", 17, 400, w - 60)) {
                    t.texte(l, x + 30, cy, 17, 400, Ui.GRIS);
                    cy += 23;
                }
                ui.bouton("voir", "Revoir la cinématique", x + 30, y + h - 82, 290, 52, true, () -> {
                    borne.dedans = true; // elle ne se relance pas à la fin
                    joue();
                });
                ui.bouton("ferme", "Fermer", x + 336, y + h - 82, 154, 52, false, this::onClose);
                Rendu.envoie(g, t);
            } catch (java.io.IOException e) {
                minecraft.execute(this::onClose);
            }
        }

        private float px(double v) { return (float) (v * minecraft.getWindow().getGuiScale()); }

        @Override public boolean mouseClicked(double x, double y, int b) { return b == 0 && ui != null && ui.clic(px(x), px(y)); }
        @Override public boolean mouseReleased(double x, double y, int b) { return ui != null && ui.lache(); }
        @Override public boolean isPauseScreen() { return false; }
    }

    // ------------------------------------------------------------------ réglage, pour les admins

    private static final class Reglage extends Screen {
        final Accueil.Entite borne;
        int rayon, hauteur;
        private Ui ui;
        private long avant;

        Reglage(Accueil.Entite e) {
            super(Component.literal("Borne d'accueil"));
            borne = e;
            rayon = e.rayon;
            hauteur = e.hauteur;
        }

        @Override
        public void render(GuiGraphics g, int mx, int my, float pt) {
            try {
                Toile t = Rendu.toile();
                if (ui == null) ui = new Ui(t);
                var f = minecraft.getWindow();
                long n = System.nanoTime();
                ui.debut(f.getWidth(), f.getHeight(), (float) (mx * f.getGuiScale()), (float) (my * f.getGuiScale()), Math.min(.05f, (n - avant) / 1e9f));
                avant = n;
                float w = 460, x = t.w - w - 40, y = 110;
                t.ombre(x, y + 8, w, 424, 20, 30, 0x90000000);
                t.rond(x, y, w, 424, 20, 0xF012161F);
                t.texte("Borne d'accueil", x + 30, y + 42, 28, 600, Ui.BLANC);
                float cy = y + 76;
                for (String l : t.lignes("La cinématique se lance quand un joueur entre dans la zone dorée. Elle ne repart que s'il sort puis revient.", 16, 400, w - 60)) {
                    t.texte(l, x + 30, cy, 16, 400, Ui.GRIS);
                    cy += 21;
                }
                glissiere("rayon", "Rayon", rayon, x + 30, y + 160, w - 60, v -> rayon = v);
                glissiere("hauteur", "Hauteur", hauteur, x + 30, y + 240, w - 60, v -> hauteur = v);
                ui.bouton("voir", "Voir la cinématique", x + 30, y + 340, 240, 52, false, AccueilVue::joue);
                ui.bouton("ok", "Valider", x + 286, y + 340, 144, 52, true, this::onClose);
                Rendu.envoie(g, t);
            } catch (java.io.IOException e) {
                minecraft.execute(this::onClose);
            }
        }

        private void glissiere(String id, String nom, int valeur, float x, float y, float w, java.util.function.IntConsumer regle) {
            ui.curseur(id, x - 8, y + 18, w + 16, 40, f -> regle.accept(1 + (int) Math.round(Math.max(0, Math.min(1, (f * (w + 16) - 8) / w)) * 63)), () -> {});
            ui.t.texte(nom, x, y, 19, 600, Ui.BLANC);
            ui.t.droite(valeur + (valeur > 1 ? " blocs" : " bloc"), x + w, y, 19, 600, Ui.OR);
            float k = (valeur - 1) / 63f;
            ui.t.rond(x, y + 34, w, 8, 4, 0x30FFFFFF);
            ui.t.rond(x, y + 34, Math.max(8, w * k), 8, 4, Ui.OR);
            ui.t.disque(x + w * k, y + 38, 13, 0xFFFFFFFF);
        }

        private float px(double v) {
            return (float) (v * minecraft.getWindow().getGuiScale());
        }

        @Override public boolean mouseClicked(double x, double y, int b) { return b == 0 && ui != null && ui.clic(px(x), px(y)); }
        @Override public boolean mouseDragged(double x, double y, int b, double dx, double dy) { return ui != null && ui.glisse(px(x)); }
        @Override public boolean mouseReleased(double x, double y, int b) { return ui != null && ui.lache(); }
        @Override public boolean isPauseScreen() { return false; }

        @Override
        public void removed() {
            if (rayon == borne.rayon && hauteur == borne.hauteur) return;
            var b = PacketByteBufs.create();
            b.writeBlockPos(borne.getBlockPos());
            b.writeVarInt(rayon);
            b.writeVarInt(hauteur);
            ClientPlayNetworking.send(Accueil.REGLAGE, b);
            borne.dedans = true; // l'admin qui agrandit la zone autour de lui ne la déclenche pas
        }
    }
}

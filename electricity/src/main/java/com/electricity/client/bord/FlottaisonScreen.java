package com.electricity.client.bord;

import com.electricity.bord.Flottaison;
import com.electricity.bord.FlotteurEntity;
import com.electricity.bord.PompeEntity;
import com.electricity.client.Board;
import com.electricity.client.Paint;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.entity.BlockEntity;

/** Réglages de la flottaison, ouverts depuis un flotteur ou une pompe de ballast. */
final class FlottaisonScreen extends Board {
    private static final float W = 330;
    private final BlockEntity be;
    /** Réglage en cours, envoyé dix fois par seconde au plus ; montré tel quel en attendant la réponse. */
    private CompoundTag attente;
    private long envoi, touche;
    private float force, min, max;

    FlottaisonScreen(BlockEntity be) {
        super(be instanceof FlotteurEntity ? "block.electricity.ship_floater" : "block.electricity.ballast_pump", W, be instanceof FlotteurEntity ? 232 : 192);
        this.be = be;
    }

    private void change(String k, float v) {
        if (attente == null) attente = new CompoundTag();
        if (k.equals("force")) attente.putInt(k, Math.round(v));
        else attente.putFloat(k, v);
        touche = System.nanoTime();
    }

    private void envoie(CompoundTag t) { BordClient.envoie("flot", be.getBlockPos(), t); }

    private void vide() {
        if (attente == null) return;
        envoie(attente);
        attente = null;
        envoi = System.nanoTime();
    }

    @Override
    public void removed() {
        vide();
        super.removed();
    }

    /** Espace ordinaire entre les milliers : la police de l'écran n'a pas l'espace fine. */
    private static String milliers(float v) { return String.format("%,d", Math.round(v)).replaceAll("[\\u202f\\u00a0]", " "); }

    static String tonnes(float t) { return Math.abs(t) < 9.95F ? String.format("%.1f t", t) : milliers(t) + " t"; }

    private static void ligne(GuiGraphics g, String nom, String valeur, float x, float y, float w) {
        Paint.text(g, nom, x, y, 0.82F, SOFT, 0);
        Paint.text(g, valeur, x + w, y, 0.88F, INK, 2);
    }

    @Override
    protected void paint(GuiGraphics g, float mx, float my) {
        if (be.isRemoved()) {
            onClose();
            return;
        }
        if (System.nanoTime() - envoi > 100_000_000L) vide();
        BordClient.Etat e = BordClient.etat(be);
        CompoundTag f = e == null ? new CompoundTag() : e.flot;
        FlotteurEntity fl = be instanceof FlotteurEntity x ? x : null;
        // Pendant qu'un curseur bouge, sa valeur passe avant celle du serveur.
        if (System.nanoTime() - touche > 600_000_000L) {
            if (fl != null) force = fl.force;
            min = f.getFloat("min");
            max = f.getFloat("max");
        }
        float h = fl != null ? 232 : 192, y = 34;
        Paint.round(g, 0, 0, W, h, 12, 0xF2181B20);
        Paint.text(g, fl != null ? "Flotteur réglable" : "Pompe de ballast", 14, 11, 1.25F, INK, 0);
        if (fl != null) {
            Paint.text(g, "Force au plus", 14, y, 0.9F, SOFT, 0);
            Paint.text(g, tonnes(force), 158, y - 2, 1.15F, INK, 2);
            // Échelle logarithmique : aussi fine pour une barque que pour un paquebot.
            double top = Math.log(FlotteurEntity.MAX + 1);
            slider(g, 14, y + 12, 144, (float) (Math.log(force + 1) / top), v -> {
                double t = Math.exp(v * top) - 1, pas = t < 20 ? 1 : Math.pow(10, Math.floor(Math.log10(t)) - 1);
                force = (float) Math.min(FlotteurEntity.MAX, Math.round(t / pas) * pas);
                change("force", force);
            });
            Paint.text(g, fl.fixe ? "Force constante" : "Tient seul la ligne de flottaison", 206, y + 4, 0.8F, INK, 0);
            toggle(g, 172, y + 1, !fl.fixe, () -> {
                CompoundTag t = new CompoundTag();
                t.putBoolean("fixe", !fl.fixe);
                envoie(t);
            });
            Paint.text(g, "Porte en ce moment " + tonnes(f.getFloat("porte")), 172, y + 22, 0.72F, SOFT, 0);
            y += 40;
        }
        if (!f.contains("hauteur")) {
            Paint.text(g, message(f), W / 2, y + 40, 0.95F, SOFT, 1);
            return;
        }
        // Seuils
        float H = Math.max(0.5F, f.getFloat("hauteur"));
        for (int i = 0; i < 2; i++) {
            boolean haut = i == 0;
            float v = haut ? max : min, sy = y + i * 34;
            Paint.text(g, haut ? "Seuil haut (trop chargé)" : "Seuil bas (trop léger)", 14, sy, 0.82F, SOFT, 0);
            Paint.text(g, String.format("%.1f", v), 158, sy - 1, 1, INK, 2);
            slider(g, 14, sy + 11, 144, Math.max(0, Math.min(1, v / H)), z -> {
                if (haut) max = z * H;
                else min = z * H;
                change(haut ? "max" : "min", z * H);
            }, haut ? 0xFF5040 : 0xFFB62E);
        }
        button(g, "Seuils de la coque", 14, y + 68, 144, 18, 0xFF3A404A, in(mx, my, 14, y + 68, 144, 18), () -> {
            CompoundTag t = new CompoundTag();
            t.putBoolean("defaut", true);
            touche = 0;
            envoie(t);
        });
        // Mesures
        float x = 172, w = W - x - 14, vu = f.getFloat("w");
        Paint.round(g, x, y - 4, w, 90, 9, CARD);
        ligne(g, "Enfoncement", vu < 0 ? "à sec" : String.format("%.1f blocs", vu), x + 9, y + 3, w - 18);
        ligne(g, "Poids", tonnes(f.getFloat("masse") + f.getFloat("fret")), x + 9, y + 17, w - 18);
        ligne(g, "Air dans la coque", milliers(f.getFloat("air")) + " m³", x + 9, y + 31, w - 18);
        ligne(g, "Ballast", tonnes(f.getFloat("ballast")) + " / " + tonnes(f.getFloat("capacite")), x + 9, y + 45, w - 18);
        float reste = f.getFloat("reste");
        ligne(g, reste >= 0 ? "Encore à charger" : "En trop", tonnes(Math.abs(reste)), x + 9, y + 59, w - 18);
        Paint.fit(g, message(f), x + w / 2, y + 74, 0.75F, w - 14, f.getInt("alerte") == Flottaison.LOURD ? BAD : WARN, 1);
        // Ballast
        String[] noms = {"Arrêt", "Remplir", "Vider", "Auto"};
        float bw = (W - 28 - 18) / 4;
        boolean pompe = f.getInt("pompes") > 0;
        for (int i = 0; i < 4; i++) {
            int k = i;
            float bx = 14 + i * (bw + 6), by = y + 100;
            button(g, noms[i], bx, by, bw, 24, f.getInt("mode") == i ? ACCENT : 0xFF3A404A, pompe && in(mx, my, bx, by, bw, 24), () -> {
                CompoundTag t = new CompoundTag();
                t.putInt("mode", k);
                envoie(t);
            });
        }
        Paint.text(g, pompe ? be instanceof PompeEntity ? "L'eau remplit le compartiment relié à la pompe" : "Ballast d'eau de mer" : "Pose une pompe de ballast pour charger de l'eau de mer", W / 2, y + 130, 0.72F, SOFT, 1);
    }

    static String message(CompoundTag f) {
        return switch (f.getInt("alerte")) {
            case Flottaison.LOURD -> f.getFloat("ballast") > 0 ? "Trop enfoncé : vide le ballast" : "Trop chargé";
            case Flottaison.LEGER -> "Trop léger : remplis le ballast";
            case Flottaison.SANS_CUVE -> "Aucun compartiment étanche relié à la pompe";
            case Flottaison.SANS_MER -> "La prise de la pompe ne touche pas la mer";
            case Flottaison.SANS_COURANT -> "Batteries vides : la pompe est arrêtée";
            case Flottaison.TROP_GRAND -> "Bateau trop grand pour être mesuré";
            case Flottaison.MESURE -> "Mesure de la coque...";
            default -> f.contains("hauteur") ? "" : "Le bateau n'est pas à l'eau";
        };
    }
}

package com.electricity.client.bord;

import com.electricity.ElectricityMod;
import com.electricity.bord.ArbreEntity;
import com.electricity.bord.BatterieEntity;
import com.electricity.bord.Bord;
import com.electricity.bord.EtabliEntity;
import com.electricity.bord.Reglage;
import com.electricity.client.Board;
import com.electricity.client.ElectricityClient;
import com.electricity.client.Paint;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/** Conception d'un moteur : sorte, chevaux, vitesse maximale, et ce que cela demande en batteries et en matériaux. */
final class EtabliScreen extends Board {
    private static final float W = 372, H = 226;
    private final EtabliEntity be;
    private boolean arbre;
    private Reglage r;

    EtabliScreen(EtabliEntity be) {
        super("block.electricity.motor_bench", W, H);
        this.be = be;
        arbre = be.moteur.is(ElectricityMod.ARBRE.asItem());
        r = be.moteur.isEmpty() ? Reglage.defaut(arbre) : Reglage.lit(be.moteur, arbre);
    }

    private void change(boolean a) {
        if (!be.moteur.isEmpty() || a == arbre) return;
        arbre = a;
        r = new Reglage(r.ch(), Reglage.defaut(a).vmax());
    }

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
        Paint.round(g, 0, 0, W, H, 12, 0xF2181B20);
        Paint.text(g, be.moteur.isEmpty() ? "Nouveau moteur" : "Régler ce moteur", 14, 11, 1.25F, INK, 0);

        // Sorte de moteur
        for (int i = 0; i < 2; i++) {
            boolean a = i == 1, sel = a == arbre;
            float x = 14 + i * 88;
            Paint.round(g, x, 32, 84, 72, 9, sel ? 0xFF27406B : in(mx, my, x, 32, 84, 72) && be.moteur.isEmpty() ? 0xFF343A44 : FIELD);
            g.pose().pushPose();
            g.pose().translate(x + 20, 35, 0);
            g.pose().scale(2.75F, 2.75F, 2.75F);
            g.renderItem(new ItemStack(a ? ElectricityMod.ARBRE : ElectricityMod.HORS_BORD), 0, 0);
            g.pose().popPose();
            Paint.text(g, a ? "À arbre (Create)" : "Hors-bord", x + 42, 91, 0.8F, sel ? INK : SOFT, 1);
            hit(x, 32, 84, 72, () -> change(a));
        }

        // Réglages
        Paint.text(g, "Puissance", 14, 114, 0.9F, SOFT, 0);
        Paint.text(g, r.ch() + " ch", 186, 111, 1.3F, INK, 2);
        // Échelle au carré : autant de finesse pour une annexe que pour un yacht.
        slider(g, 14, 126, 172, (float) Math.sqrt((r.ch() - Reglage.CH_MIN) / (double) (Reglage.CH_MAX - Reglage.CH_MIN)), v -> r = Reglage.de(arbre, 5 * Math.round((Reglage.CH_MIN + v * v * (Reglage.CH_MAX - Reglage.CH_MIN)) / 5F), r.vmax()));
        int min = arbre ? Reglage.TR_MIN : Reglage.KMH_MIN, max = arbre ? Reglage.TR_MAX : Reglage.KMH_MAX, pas = arbre ? 8 : 5;
        Paint.text(g, arbre ? "Régime maximal" : "Vitesse maximale", 14, 150, 0.9F, SOFT, 0);
        Paint.text(g, r.vmax() + (arbre ? " tr/min" : " km/h"), 186, 147, 1.3F, INK, 2);
        slider(g, 14, 162, 172, (r.vmax() - min) / (float) (max - min), v -> r = Reglage.de(arbre, r.ch(), pas * Math.round((min + v * (max - min)) / pas)));

        // Fiche technique
        float x = 200, w = W - x - 14;
        Paint.round(g, x, 32, w, 72, 9, CARD);
        double kw = r.watts() / Reglage.RENDEMENT / 1000;
        int batteries = (int) Math.ceil(kw * 1000 / Bord.DEBIT);
        double min_ = BatterieEntity.CAPACITE * batteries / (kw * 1000) * 60;
        ligne(g, "Puissance tirée à fond", String.format("%.0f kW", kw), x + 9, 40, w - 18);
        ligne(g, arbre ? "Contrainte fournie" : "Économique à mi-gaz", arbre ? String.format("%,d SU", Math.round(ArbreEntity.capacite(r) * r.vmax())) : String.format("%.1f kW", kw / 8), x + 9, 55, w - 18);
        ligne(g, "Batteries au minimum", String.valueOf(batteries), x + 9, 70, w - 18);
        ligne(g, "Autonomie à fond avec " + batteries, min_ >= 100 ? Math.round(min_ / 60) + " h" : Math.round(min_) + " min", x + 9, 85, w - 18);

        // Matériaux
        Paint.round(g, x, 110, w, 68, 9, CARD);
        var p = Minecraft.getInstance().player;
        boolean libre = p.getAbilities().instabuild, assez = true;
        Map<Item, Integer> prix = EtabliEntity.prix(be.moteur, arbre, r);
        int i = 0;
        for (var m : prix.entrySet()) {
            float px = x + 8 + i % 2 * 76, py = 117 + i / 2 * 28;
            int a = EtabliEntity.possede(p, m.getKey());
            boolean ok = libre || a >= m.getValue();
            assez &= ok;
            g.pose().pushPose();
            g.pose().translate(px, py, 0);
            g.renderItem(new ItemStack(m.getKey()), 0, 0);
            g.pose().popPose();
            Paint.text(g, String.valueOf(m.getValue()), px + 21, py, 1, ok ? INK : BAD, 0);
            Paint.text(g, libre ? "créatif" : "tu en as " + a, px + 21, py + 10, 0.62F, SOFT, 0);
            i++;
        }
        if (prix.isEmpty()) Paint.text(g, "Aucun matériau à ajouter", x + w / 2, 140, 0.85F, SOFT, 1);

        boolean pret = assez && be.monte(be.getLevel()), pareil = !be.moteur.isEmpty() && r.equals(Reglage.lit(be.moteur, arbre));
        String s = !be.monte(be.getLevel()) ? "Montage en cours..." : pareil ? "Déjà réglé ainsi" : !assez ? "Il manque des matériaux" : be.moteur.isEmpty() ? "Fabriquer" : "Changer le réglage";
        float bx = 14, by = 190, bw = W - 28;
        button(g, s, bx, by, bw, 24, pret && !pareil ? ACCENT : 0xFF3A404A, pret && !pareil && in(mx, my, bx, by, bw, 24), () -> {
            if (!pret || pareil) return;
            CompoundTag t = new CompoundTag();
            t.putLong("pos", be.getBlockPos().asLong());
            t.putBoolean("arbre", arbre);
            t.putInt("ch", r.ch());
            t.putInt("vmax", r.vmax());
            ElectricityClient.send("etabli", t);
            onClose();
        });
    }
}

package com.minephone.sante.client;

import com.minephone.MinePhone;
import com.minephone.sante.Blessure;
import com.minephone.sante.Sante;
import com.mojang.blaze3d.platform.Window;
import fr.lapapeterie.qualityoflife.client.menu.Rendu;
import fr.lapapeterie.qualityoflife.client.menu.ui.Toile;
import fr.lapapeterie.qualityoflife.client.menu.ui.Ui;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** Secourir quelqu'un, ou se soigner : état, blessures et gestes. Le serveur vérifie tout. Fermer l'écran arrête le geste. */
public class SoinsScreen extends Screen {
    private final UUID id;
    private CompoundTag v;
    private Ui ui;
    private long image;
    private int ticks;
    private float entree;

    public SoinsScreen(UUID id) {
        super(Component.literal("Soins"));
        this.id = id;
    }

    void recoit(CompoundTag t) {
        if (t.getUUID("id").equals(id)) v = t;
    }

    @Override
    public void tick() {
        if (ticks++ % 10 == 0) ClientSante.envoie("sante_vue", id, "");
        if (v == null && ticks > 40 || ticks > 5 && ClientSante.ko > 0) onClose(); // trop loin
        else if (v != null && v.getInt("ko") > 1) v.putInt("ko", v.getInt("ko") - 1);
    }

    @Override public boolean isPauseScreen() { return false; }

    @Override
    public void removed() {
        if (!ClientSante.acte.isEmpty()) ClientSante.envoie("sante_stop", null, "");
    }

    @Override
    public boolean keyPressed(int k, int scan, int mods) {
        if (ClientSante.SECOURIR.matches(k, scan) || minecraft.options.keyInventory.matches(k, scan)) {
            onClose();
            return true;
        }
        return super.keyPressed(k, scan, mods);
    }

    @Override
    public boolean mouseClicked(double mx, double my, int b) {
        double k = minecraft.getWindow().getGuiScale();
        return b == 0 && ui != null && ui.clic((float) (mx * k), (float) (my * k));
    }

    @Override
    public boolean mouseReleased(double mx, double my, int b) {
        return ui != null && ui.lache();
    }

    private int combien(Item i) {
        return minecraft.player.getInventory().countItem(i);
    }

    private void demande(String a, String quoi) {
        ClientSante.envoie(a, id, quoi);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float pt) {
        if (v == null) return;
        try {
            dessine(g, mouseX, mouseY);
        } catch (Exception x) {
            MinePhone.LOGGER.error("Écran de soins", x);
            minecraft.execute(this::onClose);
        }
    }

    private void dessine(GuiGraphics g, int mouseX, int mouseY) throws Exception {
        Toile t = Rendu.toile();
        if (ui == null) ui = new Ui(t);
        long n = System.nanoTime();
        float dt = image == 0 ? 0 : Math.min(.05f, (n - image) / 1e9f);
        image = n;
        entree = Math.min(1, entree + dt / .25f);
        Window win = minecraft.getWindow();
        ui.debut(win.getWidth(), win.getHeight(), (float) (mouseX * win.getGuiScale()), (float) (mouseY * win.getGuiScale()), dt);

        boolean ko = v.getInt("ko") > 0, moi = id.equals(minecraft.player.getUUID()), occupe = !ClientSante.acte.isEmpty(), porte = v.getBoolean("porte");
        CompoundTag b = v.getCompound("b");
        int gestes = !ko ? 0 : 2 + (v.getBoolean("lit") ? 1 : 0) + (v.getBoolean("vehicule") ? 1 : 0);
        float w = 560, marge = 34, li = 84;
        float h = 190 + Math.max(1, b.size()) * li + (ko ? 78 + (gestes + 1) / 2 * 72 + 20 : 0) + 74;
        float x = t.w - w - 60 + 40 * (1 - entree) * (1 - entree), y = (t.h - h) / 2;
        t.ombre(x, y + 10, w, h, 26, 40, 0x90000000);
        t.rond(x, y, w, h, 26, 0xF0141823);
        x += marge;
        float in = w - 2 * marge;
        t.texte(t.coupe(moi ? "Mes blessures" : v.getString("nom"), 36, 600, in), x, y + 52, 36, 600, 0xFFFFFFFF);
        t.texte(ko ? v.getBoolean("aulit") ? "Inconscient, pris en charge à l'hôpital" : "Inconscient" : "Conscient", x, y + 92, 22, 400, ko ? 0xFFFF8A7C : 0xFF7FD6A0);
        if (ko) t.droite(InconscientScreen.temps(v.getInt("ko")), x + in, y + 92, 30, 600, v.getInt("ko") < 1200 ? 0xFFFF7A6B : Ui.OR);
        t.rond(x, y + 122, in, 10, 5, 0x26FFFFFF);
        float vie = ko ? 0 : Math.min(1, v.getFloat("vie"));
        if (vie > .02f) t.rond(x, y + 122, in * vie, 10, 5, 0xFFD9594A);
        y += 160;

        List<Runnable> objets = new ArrayList<>();
        if (b.isEmpty()) {
            t.texte("Aucune blessure", x, y + 34, 22, 400, Ui.GRIS);
            y += li;
        }
        for (Blessure k : Blessure.values()) {
            if (!b.contains(k.name())) continue;
            int nb = combien(Sante.objet(k));
            t.rond(x, y, in, li - 12, 16, 0x14FFFFFF);
            t.rond(x, y + 14, 6, li - 40, 3, k.couleur);
            float oy = y + (li - 12) / 2;
            objets.add(() -> objet(g, t, new ItemStack(Sante.objet(k)), x0(t, w, marge) + 46, oy));
            t.texte(k.nom, x + 84, oy - 13, 24, 600, 0xFFFFFFFF);
            String nom = Sante.objet(k).getDescription().getString();
            t.texte(nb == 0 ? "Il te faut : " + nom.toLowerCase(java.util.Locale.ROOT) : nom + " : " + nb, x + 84, oy + 15, 18, 400, nb == 0 ? 0xFFFF9C8F : Ui.GRIS);
            ui.bouton("b" + k.name(), "Soigner", x + in - 152, y + 11, 140, li - 34, nb > 0 && !occupe, nb > 0 && !occupe ? () -> demande("sante_acte", k.name()) : null);
            y += li;
        }
        if (ko) {
            float bw = (in - 12) / 2;
            boolean dea = combien(Sante.DEFIBRILLATEUR.get()) > 0, peut = v.getBoolean("ranime");
            ui.bouton("choc", dea ? "Défibrillateur" : "Il faut un défibrillateur", x, y + 6, in, 60, dea && peut && !occupe, dea && peut && !occupe ? () -> demande("sante_acte", "choc") : null);
            if (dea && !peut) t.centre("Réservé aux secours en service : appelle le 15", x + in / 2, y + 78, 17, 400, 0xFFFF9C8F);
            y += 92;
            List<String[]> l = new ArrayList<>();
            l.add(new String[]{"Massage cardiaque", "sante_acte", "massage"});
            l.add(new String[]{porte ? "Poser" : "Porter", "sante_porte", ""});
            if (v.getBoolean("lit")) l.add(new String[]{"Allonger sur le lit", "sante_lit", ""});
            if (v.getBoolean("vehicule")) l.add(new String[]{"Installer dans le véhicule", "sante_vehicule", ""});
            for (int i = 0; i < l.size(); i++) {
                String[] q = l.get(i);
                boolean ok = !occupe && !(porte && q[2].equals("massage"));
                ui.bouton("g" + q[1] + q[2], q[0], x + i % 2 * (bw + 12), y + i / 2 * 72, bw, 60, false, ok ? () -> {
                    demande(q[1], q[2]);
                    if (q[1].equals("sante_porte") && !porte) onClose(); // les mains sont prises : on marche
                } : null);
            }
            y += (l.size() + 1) / 2 * 72 + 6;
        }
        if (occupe) {
            float k = Math.min(1, (ClientSante.fait + minecraft.getFrameTime()) / Math.max(1, ClientSante.duree));
            t.texte(ClientSante.acte + "…", x, y + 14, 20, 600, 0xFFFFFFFF);
            t.rond(x, y + 34, in, 12, 6, 0x26FFFFFF);
            t.rond(x, y + 34, Math.max(12, in * k), 12, 6, Ui.OR);
        } else t.texte("Reste à côté pendant le soin", x, y + 22, 18, 400, 0x80FFFFFF);
        Rendu.envoie(g, t);
        objets.forEach(Runnable::run);
    }

    private float x0(Toile t, float w, float marge) {
        return t.w - w - 60 + 40 * (1 - entree) * (1 - entree) + marge;
    }

    private void objet(GuiGraphics g, Toile t, ItemStack s, float cx, float cy) {
        float e = t.u / (float) minecraft.getWindow().getGuiScale();
        g.pose().pushPose();
        g.pose().translate(cx * e, cy * e, 0);
        g.pose().scale(54 * e / 16, 54 * e / 16, 1);
        g.renderItem(s, -8, -8);
        g.pose().popPose();
        g.flush();
    }
}

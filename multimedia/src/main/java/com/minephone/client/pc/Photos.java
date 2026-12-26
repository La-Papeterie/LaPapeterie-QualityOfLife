package com.minephone.client.pc;

import com.minephone.client.ClientPhone;
import com.minephone.client.ClientWifi;
import com.minephone.network.Net;
import fr.lapapeterie.qualityoflife.client.menu.ui.Toile;
import fr.lapapeterie.qualityoflife.client.menu.ui.Ui;
import net.minecraft.nbt.CompoundTag;

/** Photos reçues du téléphone par le Wi-Fi, ou importées du vrai PC du joueur. */
final class Photos extends Planche {
    private final ComputerScreen os;
    private long vue;
    private final Ui.Defile defile = new Ui.Defile();

    Photos(ComputerScreen os) {
        this.os = os;
        ClientWifi.pcPhotos = os.set.getLongArray("photos");
        actualise();
    }

    private void actualise() {
        CompoundTag t = new CompoundTag();
        t.putLong("pc", os.pos.asLong());
        ClientWifi.send("pc_photos", t);
    }

    @Override
    protected void dessine() {
        t.rect(X, Y, W, H, FOND);
        if (vue != 0) {
            grande();
            return;
        }
        long[] l = ClientWifi.pcPhotos;
        t.texte("Galerie", X + 28, Y + 38, 30, 600, TEXTE);
        t.texte(l.length + (l.length > 1 ? " photos" : " photo"), X + 28, Y + 68, 17, 400, DOUX);
        bouton("import", "Importer depuis mon PC", X + W - 262, Y + 28, 234, 42, 0, () -> ImageImport.pick(os, false));
        icone("maj", "actualise", X + W - 294, Y + 49, 20, TEXTE, this::actualise);
        if (!ImageImport.status.isEmpty()) t.droite(ImageImport.status, X + W - 330, Y + 49, 16, 400, DOUX);
        float haut = Y + 92, h = H - 92;
        int n = Math.max(2, (int) ((W - 40) / 230));
        float c = (W - 56 - (n - 1) * 10) / n;
        if (l.length == 0) {
            t.icone("image", X + W / 2, haut + h / 2 - 60, 70, 1.8f, PALE);
            t.centre("Aucune photo", X + W / 2, haut + h / 2, 24, 600, TEXTE);
            float y = haut + h / 2 + 34;
            for (String s : t.lignes("Importe une image, ou envoie-la du téléphone : même Wi-Fi, ouvre la photo, puis « Envoyer au PC ».", 18, 400, 560)) {
                t.centre(s, X + W / 2, y, 18, 400, DOUX);
                y += 26;
            }
            return;
        }
        t.entre(X, haut, W, h);
        for (int i = 0; i < l.length; i++) {
            long id = l[l.length - 1 - i];
            float x = X + 28 + i % n * (c + 10), y = haut + i / n * (c + 10) - defile.pos;
            if (y > haut + h || y < haut - c) continue;
            float k = ui.anim("p" + id, ui.zone("p" + id, x, y, c, c, () -> vue = id));
            Jeu.Image p = Jeu.photo(id);
            if (p != null) couvre(t, p.tex(), p.w(), p.h(), x, y, c, c);
            else {
                t.rect(x, y, c, c, CARTE2);
                t.icone("image", x + c / 2, y + c / 2, 40, 1.8f, PALE);
            }
            if (k > .02f) t.rect(x, y, c, c, Toile.voile(0xFFFFFFFF, .16f * k));
        }
        t.sort();
        ui.defile("galerie", defile, X + W - 14, haut + 4, h - 8, (l.length + n - 1) / n * (c + 10) + 20);
    }

    private void grande() {
        t.rect(X, Y, W, H, 0xFF0A0C10);
        long id = vue;
        Jeu.joue(id);
        Jeu.Image p = Jeu.photo(id);
        float h = H - 76;
        if (p != null) {
            float s = Math.min((W - 40) / p.w(), (h - 24) / p.h()), pw = p.w() * s, ph = p.h() * s;
            t.image(p.tex(), true, X + (W - pw) / 2, Y + 12 + (h - 24 - ph) / 2, pw, ph, 0, 0, 1, 1, 0xFFFFFFFF);
        } else t.centre("Chargement…", X + W / 2, Y + h / 2, 20, 400, 0xFFB8C0CC);
        t.rect(X, Y + h, W, 76, PANNEAU);
        float y = Y + h + 17, x = X + 20;
        bouton("retour", "Retour", x, y, 110, 42, 1, () -> vue = 0);
        bouton("fond", "Fond d'écran", X + W - 170, y, 150, 42, 0, () -> {
            os.set.putLong("wallPhoto", id);
            os.save();
        });
        bouton("imprime", "Imprimer", x + 122, y, 120, 42, 1, () -> ClientWifi.print(os.pos.asLong(), "photo", "Photo", "", id));
        bouton("tel", "Vers le téléphone", x + 254, y, 180, 42, 1, () -> {
            CompoundTag t = ClientPhone.action("photo_bt");
            t.putLong("pid", id);
            Net.toServer(t);
        });
        bouton("supprime", "Supprimer", x + 446, y, 130, 42, 2, () -> {
            CompoundTag t = new CompoundTag();
            t.putLong("pc", os.pos.asLong());
            t.putLong("pid", id);
            ClientWifi.send("pc_photo_del", t);
            vue = 0;
        });
    }

    @Override public void molette(float x, float y, double d) { if (vue == 0) defile.molette(d); }
}

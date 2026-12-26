package com.minephone.client.pc.sites;

import com.minephone.client.ClientWifi;
import com.minephone.client.pc.PcField;
import com.minephone.client.pc.Planche;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;

/** Interface d'administration de la box (192.1.1.18) : connexion, nom du réseau, clé, identifiants, appareils. */
final class BoxSite extends Page {
    private final PcField id = new PcField("Admin").max(24), passe = new PcField("Mot de passe").max(24), ssid = new PcField("Nom du réseau").max(24), cle = new PcField("Clé Wi-Fi").max(40),
            nId = new PcField("Laisser vide pour ne pas changer").max(24), nPasse = new PcField("Laisser vide pour ne pas changer").max(24);
    private boolean dedans, rempli;
    private String cId = "", cPasse = "";
    private long vu;

    BoxSite() {
        passe.secret = nPasse.secret = true;
        passe.onEnter = v -> connecte();
    }

    @Override public String titre() { return "MineBox - Administration"; }
    @Override public int couleur() { return 0xFFE8590C; }

    private void connecte() {
        cId = id.value;
        cPasse = passe.value;
        demande("info");
    }

    private void demande(String op) {
        if (n.ordi() == null) return;
        CompoundTag t = new CompoundTag();
        t.putLong("pc", n.ordi().pos.asLong());
        t.putString("id", cId);
        t.putString("pass", cPasse);
        t.putString("op", op);
        if (op.equals("set")) {
            t.putString("ssid", ssid.value);
            t.putString("key", cle.value);
            t.putString("newId", nId.value);
            t.putString("newPass", nPasse.value);
        }
        vu = ClientWifi.boxAt;
        ClientWifi.send("box_admin", t);
    }

    @Override
    protected float dessine(float x, float y, float w, float h) {
        CompoundTag i = ClientWifi.box;
        boolean neuf = ClientWifi.boxAt > vu;
        if (neuf && !i.contains("err") && i.contains("ssid")) {
            if (!dedans || i.contains("ok")) { // identifiants éventuellement changés
                dedans = true;
                cId = i.getString("id");
                cPasse = i.getString("pass");
                nId.value = nPasse.value = "";
            }
            if (!rempli) {
                ssid.value = i.getString("ssid");
                cle.value = i.getString("key");
                rempli = true;
            }
        }
        float m = marge(w, 760), ix = x + m, iw = w - 2 * m;
        t.rect(x, y, w, 80, 0xFF1F2229);
        t.rond(ix, y + 20, 40, 40, 11, 0xFFFF8A3C, 0xFFD94E08);
        t.icone("wifi", ix + 20, y + 40, 25, 2.3f, 0xFFFFFFFF);
        float f = t.texte("Mine", ix + 54, y + 34, 24, 600, 0xFFFFFFFF);
        t.texte("Box", f, y + 34, 24, 600, 0xFFFF9A55);
        t.texte("Interface de gestion · 192.1.1.18", ix + 54, y + 58, 15, 400, 0xFFAEB4C0);
        String err = neuf || vu > 0 ? i.getString("err") : "";
        float cy = y + 110;
        if (n.ordi() == null) return n.texte("La box se règle depuis un ordinateur relié à son Wi-Fi.", ix, cy, iw, Planche.DOUX) + 200;
        if (!dedans) {
            float cw = Math.min(480, iw), cx = x + (w - cw) / 2;
            n.bloc(cx, cy, cw, 320);
            gros("Connexion", cx + 28, cy + 38);
            float b = n.champ("bx/id", "Identifiant", id, cx + 28, cy + 66, cw - 56);
            b = n.champ("bx/passe", "Mot de passe", passe, cx + 28, b, cw - 56);
            if (!err.isEmpty()) t.texte(err, cx + 28, b + 6, 16, 500, 0xFFC62828);
            n.bouton("bx/va", "Se connecter", cx + 28, b + 24, cw - 56, 46, 0, this::connecte);
            t.centre("Identifiants par défaut : Admin / Admin", cx + cw / 2, b + 92, 15, 400, Planche.DOUX);
            return cy + 360;
        }
        n.bloc(ix, cy, iw, 236);
        t.icone("wifi", ix + 38, cy + 36, 25, 2, Planche.BLEU);
        t.texte("Réseau Wi-Fi", ix + 62, cy + 36, 21, 600, Planche.TEXTE);
        float b = n.champ("bx/ssid", "Nom du réseau (SSID)", ssid, ix + 26, cy + 62, iw - 52);
        b = n.champ("bx/cle", "Clé Wi-Fi", cle, ix + 26, b, iw - 52);
        t.texte("Changer la clé déconnecte les autres appareils.", ix + 26, b + 6, 15, 400, Planche.DOUX);
        cy += 252;
        n.bloc(ix, cy, iw, 212);
        t.icone("cadenas", ix + 38, cy + 36, 25, 2, Planche.BLEU);
        t.texte("Compte administrateur", ix + 62, cy + 36, 21, 600, Planche.TEXTE);
        b = n.champ("bx/nid", "Nouvel identifiant", nId, ix + 26, cy + 62, iw - 52);
        n.champ("bx/npasse", "Nouveau mot de passe", nPasse, ix + 26, b, iw - 52);
        cy += 230;
        if (!err.isEmpty()) t.texte(err, ix, cy + 23, 17, 500, 0xFFC62828);
        else if (i.contains("ok") && neuf) t.texte(i.getString("ok"), ix, cy + 23, 17, 500, 0xFF1D7A3C);
        n.bouton("bx/garde", "Enregistrer", ix + iw - 170, cy, 170, 46, 0, () -> demande("set"));
        cy += 76;
        gros("Appareils connectés", ix, cy);
        cy += 28;
        ListTag l = i.getList("clients", Tag.TAG_COMPOUND);
        if (l.isEmpty()) t.texte("Aucun appareil", ix, cy + 12, 18, 400, Planche.DOUX);
        for (Tag g : l) {
            CompoundTag c = (CompoundTag) g;
            n.bloc(ix, cy, iw, 54);
            t.icone(c.getString("type").equals("pc") ? "graphismes" : "telephone", ix + 34, cy + 27, 23, 1.9f, Planche.DOUX);
            t.texte(c.getString("name"), ix + 62, cy + 27, 18, 500, Planche.TEXTE);
            n.puce("Connecté", ix + iw - 118, cy + 27, Planche.VERT);
            cy += 62;
        }
        n.bouton("bx/sort", "Se déconnecter", ix, cy + 24, 180, 42, 1, () -> {
            dedans = rempli = false;
            passe.value = "";
        });
        return cy + 110;
    }
}

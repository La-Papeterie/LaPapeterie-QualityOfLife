package com.minephone.client.pc;

import com.minephone.client.ClientWifi;
import fr.lapapeterie.qualityoflife.client.menu.ui.Toile;
import fr.lapapeterie.qualityoflife.client.menu.ui.Ui;
import net.minecraft.nbt.CompoundTag;

/** Paramètres de l'ordinateur : réseau, écran, son, personnalisation, compte, à propos. */
final class Reglages extends Planche {
    private static final String[][] PAGES = {{"system", "Système", "graphismes"}, {"network", "Réseau et Internet", "wifi"}, {"display", "Écran", "lune"}, {"sound", "Son", "son"},
            {"perso", "Personnalisation", "palette"}, {"accounts", "Compte", "personne"}, {"about", "À propos", "info"}};
    private static final String[] FONDS = {"Bloom", "Nuit", "Lagune", "Coucher", "Forêt"};
    private static final int[] ACCENTS = {0xFF3B82F6, 0xFF0067C0, 0xFF8764B8, 0xFF00A88A, 0xFFE0392B, 0xFFF07C0C, 0xFF4E8F1F};

    private final ComputerScreen os;
    private String page = "system";
    private final PcField cle = new PcField("Clé écrite sur la box").max(40), nom = new PcField("Nom de l'ordinateur").max(24);
    private long rejoint;
    private final Ui.Defile defile = new Ui.Defile();

    Reglages(ComputerScreen os) {
        this.os = os;
        cle.secret = true;
        nom.value = os.set.getString("name");
        nom.onEnter = v -> renomme();
    }

    void page(String p) {
        page = p;
        defile.zero();
        foyer = null;
        if (p.equals("network")) cherche();
    }

    private void bascule(String k) {
        os.set.putBoolean(k, !os.set.getBoolean(k));
        os.save();
    }

    private void met(String k, int v) {
        os.set.putInt(k, v);
        os.save();
    }

    private void renomme() {
        os.set.putString("name", nom.value.strip());
        os.save();
        foyer = null;
    }

    private void envoie(String a, long box, String k) {
        CompoundTag t = new CompoundTag();
        t.putLong("pc", os.pos.asLong());
        if (box != 0) t.putLong("box", box);
        if (k != null) t.putString("key", k);
        ClientWifi.send(a, t);
    }

    private void cherche() {
        ClientWifi.scanned = true;
        envoie("wifi_scan", 0, null);
    }

    private void rejoins(long box) {
        envoie("wifi_join", box, cle.value);
        rejoint = 0;
        foyer = null;
    }

    private String nomPc() {
        String n = os.set.getString("name");
        return n.isEmpty() ? (os.laptop ? "PORTABLE-" : "PC-") + Math.abs(os.pos.hashCode() % 9999) : n;
    }

    @Override
    protected void dessine() {
        t.rect(X, Y, W, H, FOND);
        float m = 290;
        t.rect(X, Y, m, H, PANNEAU);
        t.rect(X + m, Y, 1, H, BORD);
        String moi = Jeu.pseudo();
        initiale(moi, X + 44, Y + 46, 24, BLEU);
        t.texte(t.coupe(moi, 20, 600, m - 96), X + 80, Y + 36, 20, 600, TEXTE);
        t.texte("Compte local", X + 80, Y + 60, 16, 400, DOUX);
        float y = Y + 96;
        for (String[] p : PAGES) {
            boolean ici = p[0].equals(page);
            float k = ui.anim("p" + p[0], ui.zone("p" + p[0], X + 12, y, m - 24, 46, () -> page(p[0]))), a = ui.anim("p" + p[0] + "/a", ici);
            t.rond(X + 12, y, m - 24, 46, 10, Toile.melange(Toile.voile(TEXTE, .06f * k), SELECT, a));
            if (ici) t.rond(X + 12, y + 13, 4, 20, 2, BLEU);
            t.icone(p[2], X + 38, y + 23, 23, 1.9f, ici ? BLEU : DOUX);
            t.texte(p[1], X + 62, y + 23, 18, ici ? 600 : 500, ici ? TEXTE : DOUX);
            y += 50;
        }
        float x = X + m + 34, w = Math.min(820, W - m - 76);
        t.entre(X + m + 1, Y, W - m - 1, H);
        y = Y + 24 - defile.pos;
        float debut = y;
        String titre = "";
        for (String[] p : PAGES) if (p[0].equals(page)) titre = p[1];
        t.texte(titre, x, y + 18, 32, 600, TEXTE);
        y += 58;
        y = switch (page) {
            case "network" -> reseau(x, y, w);
            case "display" -> ecran(x, y, w);
            case "sound" -> curseur("vol", "Volume principal", "son", 70, 0, x, y, w);
            case "perso" -> perso(x, y, w);
            case "accounts" -> {
                float b = ligne("personne", moi, "Administrateur · compte local", x, y, w, null);
                yield b;
            }
            case "about" -> apropos(x, y, w);
            default -> {
                for (String[] p : new String[][]{{"display", "lune", "Écran", "Luminosité, éclairage nocturne, mode sombre"}, {"sound", "son", "Son", "Volume principal"}, {"network", "wifi", "Réseau et Internet", os.online ? "Connecté à " + os.ssid : "Non connecté"},
                        {"perso", "palette", "Personnalisation", "Fond d'écran, couleur"}, {"about", "info", "À propos", nomPc()}}) y = ligne(p[1], p[2], p[3], x, y, w, () -> page(p[0]));
                yield y;
            }
        };
        t.sort();
        ui.defile("page", defile, X + W - 14, Y + 8, H - 16, y - debut + 40);
    }

    /** Carte avec icône, titre et explication ; rend le bas. */
    private float ligne(String icone, String titre, String note, float x, float y, float w, Runnable r) {
        bloc(x, y, w, 72);
        float k = r == null ? 0 : ui.anim("l" + titre, ui.zone("l" + titre, x, y, w, 72, r));
        if (k > .02f) t.rond(x + 1, y + 1, w - 2, 70, 13, Toile.voile(TEXTE, .05f * k));
        t.rond(x + 18, y + 16, 40, 40, 11, Toile.voile(BLEU, .16f));
        t.icone(icone, x + 38, y + 36, 24, 1.9f, BLEU);
        t.texte(t.coupe(titre, 19, 600, w - 130), x + 76, y + 26, 19, 600, TEXTE);
        t.texte(t.coupe(note, 16, 400, w - 130), x + 76, y + 49, 16, 400, DOUX);
        if (r != null) t.icone("droite", x + w - 30 + 3 * k, y + 36, 22, 2, DOUX);
        return y + 84;
    }

    private float interrupteur(String icone, String titre, String note, boolean on, float x, float y, float w, Runnable r) {
        float b = ligne(icone, titre, note, x, y, w, null);
        bascule("i" + titre, "", on, x + w - 68, y + 19, 60, r);
        return b;
    }

    private float curseur(String cle, String titre, String icone, int def, int min, float x, float y, float w) {
        bloc(x, y, w, 96);
        int v = os.setting(cle, def);
        t.icone(icone, x + 36, y + 32, 24, 1.9f, BLEU);
        t.texte(titre, x + 62, y + 32, 19, 600, TEXTE);
        t.droite(v + " %", x + w - 24, y + 32, 18, 600, DOUX);
        float bx = x + 28, bw = w - 56, by = y + 68, k = (v - min) / (100f - min);
        ui.curseur("c" + cle, bx, by - 16, bw, 32, f -> os.set.putInt(cle, (int) Math.round(min + Math.max(0, Math.min(1, f)) * (100 - min))), os::save);
        t.rond(bx, by - 3, bw, 6, 3, CARTE2);
        t.rond(bx, by - 3, Math.max(6, bw * k), 6, 3, BLEU);
        t.disque(bx + bw * k, by, 12, BLEU);
        t.disque(bx + bw * k, by, 6, 0xFFFFFFFF);
        return y + 108;
    }

    private float ecran(float x, float y, float w) {
        y = curseur("bright", "Luminosité", "lampe", 100, 15, x, y, w);
        y = interrupteur("lune", "Éclairage nocturne", "Teinte plus chaude pour reposer les yeux", os.set.getBoolean("night"), x, y, w, () -> bascule("night"));
        return interrupteur("palette", "Mode sombre", "Thème des fenêtres et des applications", os.dark(), x, y, w, () -> bascule("light"));
    }

    private float reseau(float x, float y, float w) {
        float b = ligne(os.online ? "wifi" : "horsligne", os.online ? os.ssid : "Non connecté", os.online ? "Connecté, sécurisé · Internet disponible" : "Aucun accès à Internet", x, y, w, null);
        if (os.online) bouton("quitte", "Déconnecter", x + w - 156, y + 16, 138, 40, 1, () -> envoie("wifi_leave", 0, null));
        y = b + 10;
        t.texte("Réseaux disponibles", x + 2, y + 14, 19, 600, TEXTE);
        lien("scan", "Actualiser", x + w - 2 - t.largeur("Actualiser", 17, 500), y + 14, 17, this::cherche);
        y += 38;
        if (!ClientWifi.scanned) cherche();
        if (ClientWifi.networks.isEmpty()) return texte("Aucun réseau à portée. Pose une box internet à moins de 40 blocs.", x + 2, y, w, DOUX);
        for (CompoundTag n : ClientWifi.networks) {
            long box = n.getLong("box");
            boolean ouvert = rejoint == box, connecte = os.online && n.getString("ssid").equals(os.ssid);
            float h = ouvert ? 126 : 60;
            bloc(x, y, w, h);
            if (!connecte) ui.zone("n" + box, x, y, w, 60, () -> {
                rejoint = ouvert ? 0 : box;
                cle.value = "";
                cle.onEnter = v -> rejoins(box);
                foyer = ouvert ? null : cle;
            });
            for (int i = 0; i < 4; i++) t.rond(x + 24 + i * 7, y + 38 - 5 * (i + 1), 5, 5 * (i + 1), 1.5f, i < n.getInt("signal") ? TEXTE : BORD);
            t.texte(t.coupe(n.getString("ssid"), 19, 600, w - 230), x + 68, y + 30, 19, 600, TEXTE);
            if (connecte) puce("Connecté", x + w - 116, y + 30, VERT);
            else t.icone("cadenas", x + w - 32, y + 30, 20, 1.8f, DOUX);
            if (ouvert) {
                champ("cle", null, cle, x + 20, y + 68, w - 196);
                bouton("va", "Se connecter", x + w - 164, y + 68, 144, 40, 0, () -> rejoins(box));
            }
            y += h + 10;
        }
        return y;
    }

    private float perso(float x, float y, float w) {
        float tw = (w - 48) / 5, th = tw * .6f;
        y = section("Arrière-plan", x, y, w);
        long photo = os.set.getLong("wallPhoto");
        for (int i = 0; i < 5; i++) {
            int n = i;
            float tx = x + i * (tw + 12), k = ui.anim("f" + i, ui.zone("f" + i, tx, y, tw, th, () -> {
                os.set.putLong("wallPhoto", 0);
                met("wall", n);
            }));
            if (photo == 0 && os.setting("wall", 0) == i) t.rond(tx - 4, y - 4, tw + 8, th + 8, 8, BLEU);
            else if (k > .02f) t.rond(tx - 3, y - 3, tw + 6, th + 6, 7, Toile.voile(TEXTE, .3f * k));
            Jeu.Image f = Jeu.fond(i);
            if (f != null) couvre(t, f.tex(), f.w(), f.h(), tx, y, tw, th);
            else t.rect(tx, y, tw, th, 0xFF1B4C8F);
            t.centre(FONDS[i], tx + tw / 2, y + th + 18, 16, 400, DOUX);
        }
        y += th + 42;
        bouton("photo", "Choisir une photo", x, y, 190, 42, 1, () -> os.openApp("photos"));
        bouton("import", "Importer depuis mon PC", x + 202, y, 230, 42, 0, () -> ImageImport.pick(os, true));
        if (photo > 0) bouton("retire", "Retirer la photo", x + 444, y, 170, 42, 1, () -> {
            os.set.putLong("wallPhoto", 0);
            os.save();
        });
        y += 54;
        if (!ImageImport.status.isEmpty()) y = texte(ImageImport.status, x, y, w, DOUX);
        y = section("Couleur", x, y + 8, w);
        for (int i = 0; i < ACCENTS.length; i++) {
            int c = ACCENTS[i];
            float cx = x + 22 + i * 54, k = ui.anim("a" + i, ui.zone("a" + i, cx - 22, y, 44, 44, () -> met("accent", c)));
            if (BLEU == c) t.disque(cx, y + 22, 22, TEXTE);
            if (BLEU == c) t.disque(cx, y + 22, 19.5f, FOND);
            t.disque(cx, y + 22, 16 + 1.5f * k, c);
        }
        y += 60;
        return interrupteur("palette", "Mode sombre", "Thème des fenêtres et des applications", os.dark(), x, y, w, () -> bascule("light"));
    }

    private float apropos(float x, float y, float w) {
        String[][] l = {{"Appareil", os.laptop ? "Ordinateur portable MineBook 14\"" : "PC de bureau " + (os.tower ? "MineTower" : "(sans tour !)")}, {"Processeur", os.laptop || os.tower ? "Redstone Core i7 à 4,2 GHz" : "—"},
                {"Mémoire", "16 Go"}, {"Système", "MineOS 11 Famille"}, {"Version", "23H2"}};
        y = ligne("graphismes", nomPc(), "Cet ordinateur", x, y, w, null);
        bloc(x, y, w, l.length * 44 + 12);
        for (int i = 0; i < l.length; i++) {
            float cy = y + 28 + i * 44;
            if (i > 0) t.rect(x + 20, cy - 22, w - 40, 1, BORD);
            t.texte(l[i][0], x + 22, cy, 18, 400, DOUX);
            t.droite(l[i][1], x + w - 22, cy, 18, 500, TEXTE);
        }
        y += l.length * 44 + 26;
        champ("nom", "Renommer ce PC", nom, x, y, w - 152);
        bouton("renomme", "Renommer", x + w - 140, y + 22, 140, 40, 0, this::renomme);
        return y + 80;
    }

    @Override public void molette(float x, float y, double d) { defile.molette(d); }
}

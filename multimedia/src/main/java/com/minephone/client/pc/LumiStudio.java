package com.minephone.client.pc;

import com.minephone.client.Gps;
import com.minephone.client.Lumi;
import com.minephone.client.gui.Apps;
import com.minephone.network.Net;
import fr.lapapeterie.qualityoflife.client.menu.ui.Toile;
import fr.lapapeterie.qualityoflife.client.menu.ui.Ui;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import net.minecraft.nbt.CompoundTag;

/**
 * Lumi Studio : les admins apprennent de nouvelles demandes à Lumi. Phrases et réponses en listes,
 * actions choisies dans des menus (applis du téléphone, lieux du GPS, commandes du jeu…), texte libre partout.
 * Format enregistré : phrases « a | b », réponses « a | b », actions « type:valeur ; … ».
 */
final class LumiStudio extends Planche {
    private static final int VIOLET = 0xFF8B5CF6, CYAN = 0xFF22B8E0, ROSE = 0xFFEC4899;

    /** Un type d'action : nom, explication, icône et couleur. */
    private record Type(String id, String nom, String aide, String icone, int couleur) {}

    private static final List<Type> TYPES = List.of(
            new Type("app", "Ouvrir une application", "Ouvre une appli du téléphone (proposée au téléchargement si elle manque).", "mods", 0xFF3B82F6),
            new Type("musique", "Lancer une musique", "Cherche et joue un titre sur YouTube Music.", "musique", 0xFFE11D48),
            new Type("gps", "Guidage GPS", "Lance l'itinéraire vers un lieu, une adresse ou un contact.", "fleche", 0xFF10B981),
            new Type("appel", "Appeler un contact", "Passe un appel au contact nommé.", "telephone", 0xFF22C55E),
            new Type("message", "Envoyer un message", "Envoie un SMS à un contact.", "lettre", 0xFF0EA5E9),
            new Type("lampe", "Lampe torche", "Allume ou éteint la lampe.", "lampe", 0xFFF59E0B),
            new Type("volume", "Volume", "Règle le volume des médias.", "son", 0xFF8B5CF6),
            new Type("stop", "Arrêter la musique", "Coupe YouTube Music.", "carre", 0xFF64748B),
            new Type("dire", "Dire une phrase", "Lumi prononce un texte, en plus de la réponse.", "discussion", 0xFFEC4899),
            new Type("question", "Poser une question oui ou non", "Les actions suivantes ne partent que si le joueur répond oui.", "question", 0xFFF97316),
            new Type("cmd", "Commande du serveur", "Exécutée par le serveur avec les droits admin (ex. /give, /tp, /effect).", "code", 0xFF475569));

    private final PcField nom = new PcField("Nom de la commande (ex. Météo)").max(40), phrase = new PcField("Ajouter une phrase… (ex. mets {x} en boucle)").max(120), reponse = new PcField("Ajouter une réponse… (ex. C'est parti, {joueur} !)").max(160),
            cherche = new PcField("Rechercher").max(40), mot = new PcField("Mot (ex. MineGram)").max(40), dit = new PcField("Se prononce (ex. mine gramme)").max(60), valeur = new PcField("").max(200), filtre = new PcField("Rechercher").max(40);
    private final List<String> phrases = new ArrayList<>(), reponses = new ArrayList<>();
    private final List<String[]> actions = new ArrayList<>(); // {type, valeur}
    private long id;
    private boolean coupe, aide, vocabulaire;
    private String erreur = "", commande = "";
    /** Menu d'action ouvert : null = fermé, "" = choix du type, sinon type en cours de réglage. */
    private String menu;
    private int place = -1;
    private final Ui.Defile dForm = new Ui.Defile(), dListe = new Ui.Defile(), dMenu = new Ui.Defile();

    LumiStudio() {
        CompoundTag t = new CompoundTag();
        t.putString("a", "lumi_sync");
        Net.toServer(t);
        phrase.onEnter = v -> ajoute(phrases, phrase);
        reponse.onEnter = v -> ajoute(reponses, reponse);
        valeur.onEnter = v -> valide();
    }

    private static Type type(String id) {
        for (Type t : TYPES) if (t.id.equals(id)) return t;
        return new Type(id, id, "", "question", 0xFF6B7280);
    }

    private static String enClair(String type, String v) {
        switch (type) {
            case "app" -> { return Apps.ALL.get(v) == null ? v : Apps.name(v); }
            case "lampe" -> { return v.equals("off") ? "éteindre" : "allumer"; }
            case "message" -> {
                int k = v.indexOf(':');
                return k < 0 ? v : v.substring(0, k) + ", « " + v.substring(k + 1) + " »";
            }
            default -> { return v; }
        }
    }

    private void ajoute(List<String> l, PcField f) {
        String v = f.value.strip().replace("|", "/");
        if (!v.isEmpty() && !l.contains(v)) l.add(v);
        f.value = "";
    }

    // ================================================================ dessin

    @Override
    protected void dessine() {
        t.rect(X, Y, W, H, FOND);
        t.degrade(X, Y, W, 76, 0xFF6D3BE8, 0xFF5B2FD0, 0xFF159CC6, 0xFF22B8E0);
        t.disque(X + 46, Y + 38, 24, 0xFF2A1A5E);
        t.disque(X + 46, Y + 38, 19 + (float) Math.sin(ui.temps * 2) * 1.2f, CYAN);
        t.disque(X + 50, Y + 41, 11, ROSE);
        t.disque(X + 48, Y + 39, 4.5f, 0xFFFFFFFF);
        t.texte("Lumi Studio", X + 86, Y + 28, 25, 600, 0xFFFFFFFF);
        t.texte("Apprends de nouvelles demandes à ton assistante", X + 86, Y + 54, 16, 400, 0xFFE6E0FF);
        String r = Lumi.admin ? "Administrateur" : "Lecture seule";
        float rw = t.largeur(r, 16, 600) + 30;
        t.rond(X + W - rw - 20, Y + 22, rw, 32, 16, 0x40FFFFFF);
        t.centre(r, X + W - 20 - rw / 2, Y + 38, 16, 600, Lumi.admin ? 0xFFCFFFDD : 0xFFFFE9B0);
        float lw = Math.min(900, W * .56f);
        formulaire(X + 20, Y + 92, lw - 30, H - 108);
        if (vocabulaire) vocabulaire(X + lw + 10, Y + 92, W - lw - 30, H - 108);
        else liste(X + lw + 10, Y + 92, W - lw - 30, H - 108);
        if (menu != null) choixAction();
    }

    private float partie(String titre, String note, int c, float x, float y) {
        t.rond(x, y + 4, 4, 20, 2, c);
        t.texte(titre, x + 14, y + 14, 19, 600, TEXTE);
        t.texte(note, x + 26 + t.largeur(titre, 19, 600), y + 15, 15, 400, PALE);
        return y + 36;
    }

    private void formulaire(float x, float y, float w, float h) {
        bloc(x, y, w, h);
        float ix = x + 22, iw = w - 44;
        titre(id > 0 ? "Modifier la commande" : "Nouvelle commande", ix, y + 30);
        if (Lumi.admin) lien("aide", aide ? "Formulaire" : "Aide", ix + iw - t.largeur(aide ? "Formulaire" : "Aide", 17, 500), y + 30, 17, () -> aide = !aide);
        float haut = y + 56, bas = y + h - 70;
        if (!Lumi.admin || aide) {
            float cy = haut;
            if (!Lumi.admin) cy = texte("Seuls les administrateurs du serveur peuvent modifier ce que Lumi comprend.", ix, cy, iw, ROUGE) + 8;
            for (String s : new String[]{"1. Phrases : ce que le joueur dit après « Lumi ». Ajoute plusieurs variantes. {x} capture un morceau libre : « mets {x} en boucle ».",
                    "2. Réponses : Lumi en dit une au hasard. Variables : {x}, {heure}, {date}, {joueur}.",
                    "3. Actions : exécutées dans l'ordre. « Poser une question » bloque la suite tant que le joueur n'a pas dit oui.",
                    "Les commandes du serveur sont relues par le serveur : un joueur ne peut pas les modifier. Attention : tout joueur qui dit la phrase les déclenche."}) cy = texte(s, ix, cy, iw, TEXTE) + 8;
            return;
        }
        t.entre(x, haut, w, bas - haut);
        float cy = haut + 2 - dForm.pos, debut = cy;
        cy = champ("nom", null, nom, ix, cy, iw) + 6;
        cy = partie("Phrases", "ce que dit le joueur, {x} = morceau libre", CYAN, ix, cy);
        cy = saisie("phrase", phrases, phrase, true, ix, cy, iw);
        cy = partie("Réponses", "une au hasard : {x} {heure} {date} {joueur}", ROSE, ix, cy);
        cy = saisie("reponse", reponses, reponse, false, ix, cy, iw);
        cy = partie("Actions", "dans l'ordre", VIOLET, ix, cy);
        for (int i = 0; i < actions.size(); i++) {
            int n = i;
            String[] a = actions.get(i);
            Type ty = type(a[0]);
            float k = ui.anim("act" + i, ui.zone("act" + i, ix, cy, iw - 120, 46, () -> regle(n)));
            t.rond(ix, cy, iw, 46, 10, Toile.melange(CARTE, CARTE2, k));
            tuile(t, ty.icone, ty.couleur, Toile.melange(ty.couleur, 0xFF000000, .25f), ix + 8, cy + 7, 32);
            float fx = t.texte(ty.nom, ix + 52, cy + 23, 17, 600, TEXTE);
            if (!a[1].isEmpty()) t.texte(t.coupe(enClair(a[0], a[1]), 17, 400, ix + iw - 130 - fx), fx + 12, cy + 23, 17, 400, DOUX);
            if (i > 0) icone("haut" + i, "haut", ix + iw - 100, cy + 23, 15, DOUX, () -> Collections.swap(actions, n, n - 1));
            if (i < actions.size() - 1) icone("bas" + i, "bas", ix + iw - 64, cy + 23, 15, DOUX, () -> Collections.swap(actions, n, n + 1));
            icone("ote" + i, "croix", ix + iw - 26, cy + 23, 15, ROUGE, () -> actions.remove(n));
            cy += 52;
        }
        bouton("ajout", "Ajouter une action", ix, cy, iw, 42, 1, () -> ouvre("", -1));
        cy += 52;
        t.sort();
        ui.defile("form", dForm, x + w - 12, haut, bas - haut, cy - debut + 10);
        t.rect(x + 1, bas, w - 2, 1, BORD);
        bascule("active", coupe ? "Désactivée" : "Activée", !coupe, ix, bas + 18, 180, () -> coupe = !coupe);
        if (!erreur.isEmpty()) t.texte(t.coupe(erreur, 16, 500, iw - 480), ix + 190, bas + 35, 16, 500, ROUGE);
        bouton("enregistre", id > 0 ? "Mettre à jour" : "Enregistrer", ix + iw - 160, bas + 14, 160, 42, 0, this::enregistre);
        if (id > 0 || !phrases.isEmpty()) bouton("annule", "Annuler", ix + iw - 276, bas + 14, 106, 42, 1, this::vide);
    }

    /** Étiquettes supprimables et champ d'ajout ; rend le bas. */
    private float saisie(String cle, List<String> l, PcField f, boolean guillemets, float x, float y, float w) {
        float cx = x;
        for (int i = 0; i < l.size(); i++) {
            int n = i;
            String s = t.coupe(guillemets ? "« " + l.get(i) + " »" : l.get(i), 16, 500, w - 60);
            float tw = t.largeur(s, 16, 500) + 46;
            if (cx + tw > x + w && cx > x) {
                cx = x;
                y += 36;
            }
            t.rond(cx, y, tw, 30, 15, Toile.voile(BLEU, .18f));
            t.texte(s, cx + 14, y + 15, 16, 500, TEXTE);
            float k = ui.anim(cle + n, ui.zone(cle + n, cx + tw - 30, y, 30, 30, () -> l.remove(n)));
            t.icone("croix", cx + tw - 17, y + 15, 16, 2, Toile.melange(DOUX, ROUGE, k));
            cx += tw + 8;
        }
        if (!l.isEmpty()) y += 38;
        champ(cle, null, f, x, y, w - 50);
        bouton(cle + "+", "+", x + w - 42, y, 42, 40, 0, () -> ajoute(l, f));
        return y + 56;
    }

    private void liste(float x, float y, float w, float h) {
        bloc(x, y, w, h);
        champ("cherche", null, cherche, x + 18, y + 16, w - 216);
        bouton("voc", "Vocabulaire (" + Lumi.vocab().size() + ")", x + w - 188, y + 16, 170, 40, 1, () -> {
            vocabulaire = true;
            dListe.zero();
        });
        t.texte(Lumi.CUSTOM.size() + (Lumi.CUSTOM.size() > 1 ? " commandes apprises" : " commande apprise"), x + 20, y + 76, 16, 400, DOUX);
        float haut = y + 94, hh = h - 106, cy = haut - dListe.pos, debut = cy;
        t.entre(x, haut, w, hh);
        String q = cherche.value.strip().toLowerCase();
        for (CompoundTag c : List.copyOf(Lumi.CUSTOM)) {
            String titre = c.getString("name").isEmpty() ? c.getString("phrases").split("[|]")[0].strip() : c.getString("name");
            if (!q.isEmpty() && !(titre + " " + c.getString("phrases")).toLowerCase().contains(q)) continue;
            long n = c.getLong("id");
            float ly = cy, k = ui.anim("c" + n, Lumi.admin && ui.zone("c" + n, x + 14, cy, w - 74, 78, () -> modifie(c)));
            String[] acts = c.getString("actions").isBlank() ? new String[0] : c.getString("actions").split(";");
            t.rond(x + 14, ly, w - 34, 78, 12, n == id ? SELECT : Toile.melange(CARTE, CARTE2, k));
            Type ty = acts.length == 0 ? new Type("", "", "", "discussion", ROSE) : type(acts[0].strip().split(":")[0].strip().toLowerCase());
            boolean off = c.getBoolean("off");
            tuile(t, ty.icone, off ? 0xFF6B7280 : ty.couleur, off ? 0xFF4B5563 : Toile.melange(ty.couleur, 0xFF000000, .25f), x + 28, ly + 19, 40);
            t.texte(t.coupe(titre, 18, 600, w - 190), x + 84, ly + 21, 18, 600, off ? DOUX : TEXTE);
            t.texte(t.coupe("« " + c.getString("phrases").replace(" | ", " » « ") + " »", 15, 400, w - 190), x + 84, ly + 42, 15, 400, DOUX);
            t.texte((off ? "Désactivée · " : "") + acts.length + (acts.length > 1 ? " actions" : " action"), x + 84, ly + 62, 14, 400, PALE);
            if (Lumi.admin) icone("sup" + n, "poubelle", x + w - 48, ly + 39, 18, DOUX, () -> {
                CompoundTag d = new CompoundTag();
                d.putString("a", "lumi_del");
                d.putLong("id", n);
                Net.toServer(d);
                if (id == n) vide();
            });
            cy += 86;
        }
        if (Lumi.CUSTOM.isEmpty()) cy = texte("Aucune commande pour l'instant. Remplis le formulaire à gauche pour apprendre une nouvelle demande à Lumi.", x + 22, cy + 8, w - 50, DOUX);
        t.sort();
        ui.defile("liste", dListe, x + w - 12, haut, hh, cy - debut);
    }

    private void vocabulaire(float x, float y, float w, float h) {
        bloc(x, y, w, h);
        titre("Vocabulaire de Lumi", x + 20, y + 32);
        lien("retourVoc", "Commandes", x + w - 20 - t.largeur("Commandes", 17, 500), y + 32, 17, () -> {
            vocabulaire = false;
            dListe.zero();
        });
        float cy = texte("Ajoute les mots qu'elle comprend mal, partagés avec tous les joueurs. Indique comment tu les dis s'ils ne s'écrivent pas comme ils se prononcent.", x + 20, y + 56, w - 40, DOUX) + 8;
        float cw = (w - 172) / 2;
        List<String[]> voc = Lumi.vocab();
        champ("mot", null, mot, x + 20, cy, cw);
        champ("dit", null, dit, x + 30 + cw, cy, cw);
        bouton("ajouteMot", "Ajouter", x + w - 122, cy, 102, 40, 0, !Lumi.admin ? null : () -> {
            String m = mot.value.strip();
            if (m.isEmpty()) return;
            voc.removeIf(v -> v[0].equalsIgnoreCase(m));
            voc.add(new String[]{m, dit.value.strip()});
            Lumi.saveVocab();
            mot.value = dit.value = "";
        });
        float haut = cy + 56, hh = y + h - 12 - haut, ry = haut - dListe.pos;
        t.entre(x, haut, w, hh);
        for (int i = 0; i < voc.size(); i++) {
            int n = i;
            String[] v = voc.get(i);
            t.rond(x + 20, ry, w - 46, 46, 10, CARTE);
            t.texte(t.coupe(v[0], 18, 600, w / 2 - 50), x + 36, ry + 23, 18, 600, TEXTE);
            if (!v[1].isEmpty()) t.texte(t.coupe("se dit « " + v[1] + " »", 16, 400, w / 2 - 80), x + w / 2, ry + 23, 16, 400, DOUX);
            if (Lumi.admin) icone("mot" + i, "croix", x + w - 48, ry + 23, 15, ROUGE, () -> {
                voc.remove(n);
                Lumi.saveVocab();
            });
            ry += 52;
        }
        if (voc.isEmpty()) t.texte("Aucun mot ajouté.", x + 22, ry + 14, 17, 400, DOUX);
        t.sort();
        ui.defile("voc", dListe, x + w - 12, haut, hh, voc.size() * 52);
    }

    // ================================================================ choix d'une action

    private void ouvre(String type, int i) {
        menu = type;
        place = i;
        valeur.value = "";
        filtre.value = "";
        commande = "";
        foyer = null;
        dMenu.zero();
    }

    private void regle(int i) {
        String[] a = actions.get(i);
        if (a[0].equals("stop")) return;
        ouvre(a[0], i);
        valeur.value = a[1];
        if (a[0].equals("cmd")) commande = a[1].replaceFirst("^/", "").split(" ")[0];
    }

    private void pose(String type, String v) {
        String[] a = {type, v.strip().replace(";", ",")};
        if (place >= 0 && place < actions.size()) actions.set(place, a);
        else actions.add(a);
        menu = null;
        foyer = null;
    }

    private void valide() {
        if (menu == null || menu.isEmpty()) return;
        String v = valeur.value.strip();
        if (v.isEmpty()) return;
        pose(menu, menu.equals("cmd") && !v.startsWith("/") ? "/" + v : v);
    }

    private void choixAction() {
        ui.zone("voile", X, Y, W, H, () -> {});
        t.rect(X, Y, W, H, 0xA0000000);
        float w = Math.min(W - 60, 760), h = H - 60, x = X + (W - w) / 2, y = Y + 30;
        t.ombre(x, y + 10, w, h, 16, 40, 0x80000000);
        t.rond(x, y, w, h, 16, PANNEAU);
        Type ty = menu.isEmpty() ? new Type("", "Ajouter une action", "", "plus", VIOLET) : type(menu);
        tuile(t, ty.icone, ty.couleur, Toile.melange(ty.couleur, 0xFF000000, .25f), x + 22, y + 20, 42);
        t.texte(ty.nom, x + 78, y + 41, 23, 600, TEXTE);
        icone("fermeMenu", "croix", x + w - 38, y + 41, 19, DOUX, () -> menu = null);
        if (!menu.isEmpty() && place < 0) icone("retourMenu", "gauche", x + w - 84, y + 41, 19, DOUX, () -> ouvre("", -1));
        float ix = x + 24, iw = w - 48, haut = y + 82, bas = y + h - 16;
        switch (menu) {
            case "" -> {
                t.entre(x, haut, w, bas - haut);
                float cy = haut - dMenu.pos;
                for (Type a : TYPES) {
                    float k = ui.anim("t" + a.id, ui.zone("t" + a.id, ix, cy, iw - 14, 62, () -> {
                        if (a.id.equals("stop")) pose("stop", "");
                        else ouvre(a.id, place);
                    }));
                    t.rond(ix, cy, iw - 14, 62, 12, Toile.melange(CARTE, CARTE2, k));
                    tuile(t, a.icone, a.couleur, Toile.melange(a.couleur, 0xFF000000, .25f), ix + 12, cy + 11, 40);
                    t.texte(a.nom, ix + 68, cy + 22, 18, 600, TEXTE);
                    t.texte(t.coupe(a.aide, 15, 400, iw - 100), ix + 68, cy + 43, 15, 400, DOUX);
                    cy += 68;
                }
                t.sort();
                ui.defile("types", dMenu, x + w - 14, haut, bas - haut, TYPES.size() * 68);
            }
            case "app" -> {
                champ("filtre", null, filtre, ix, haut, iw);
                String q = filtre.value.strip().toLowerCase();
                haut += 54;
                int n = Math.max(3, (int) (iw / 118)), i = 0;
                float cw = (iw - 14) / n;
                t.entre(x, haut, w, bas - haut);
                for (var a : Apps.ALL.values()) {
                    if (!q.isEmpty() && !(a.name() + " " + a.id() + " " + a.category()).toLowerCase().contains(q)) continue;
                    float ax = ix + i % n * cw, ay = haut + i / n * 104 - dMenu.pos;
                    i++;
                    if (ay > bas || ay < haut - 104) continue;
                    float k = ui.anim("a" + a.id(), ui.zone("a" + a.id(), ax, ay, cw, 100, () -> pose("app", a.id())));
                    if (a.id().equals(valeur.value) || k > .02f) t.rond(ax + 4, ay, cw - 8, 100, 12, a.id().equals(valeur.value) ? SELECT : Toile.voile(TEXTE, .08f * k));
                    Jeu.appli(t, a.id(), ax + cw / 2 - 24, ay + 12, 48);
                    t.centre(t.coupe(a.name(), 15, 500, cw - 12), ax + cw / 2, ay + 80, 15, 500, TEXTE);
                }
                t.sort();
                ui.defile("apps", dMenu, x + w - 14, haut, bas - haut, (i + n - 1) / n * 104);
            }
            case "gps" -> {
                haut = libre("Écris un lieu, une adresse, un contact ou {x}, ou choisis une adresse du GPS.", ix, haut, iw);
                t.entre(x, haut, w, bas - haut);
                float cy = haut - dMenu.pos;
                for (CompoundTag p : Gps.PLACES) {
                    String s = p.getString("name");
                    float k = ui.anim("g" + p.getLong("id"), ui.zone("g" + p.getLong("id"), ix, cy, iw - 14, 44, () -> pose("gps", s)));
                    t.rond(ix, cy, iw - 14, 44, 10, Toile.melange(CARTE, CARTE2, k));
                    t.texte(t.coupe(s, 18, 500, iw / 2), ix + 16, cy + 22, 18, 500, TEXTE);
                    t.droite(p.getString("cat"), ix + iw - 30, cy + 22, 15, 400, DOUX);
                    cy += 50;
                }
                if (Gps.PLACES.isEmpty()) t.texte("Aucune adresse dans le GPS Studio.", ix, cy + 14, 17, 400, DOUX);
                t.sort();
                ui.defile("lieux", dMenu, x + w - 14, haut, bas - haut, Gps.PLACES.size() * 50);
            }
            case "lampe" -> {
                bouton("on", "Allumer", ix, haut, iw / 2 - 6, 50, 1, () -> pose("lampe", "on"));
                bouton("off", "Éteindre", ix + iw / 2 + 6, haut, iw / 2 - 6, 50, 1, () -> pose("lampe", "off"));
            }
            case "volume" -> {
                String[] v = {"0", "25", "50", "75", "100", "+20", "-20"};
                float bw = (iw - 48) / 7;
                for (int i = 0; i < 7; i++) {
                    String s = v[i];
                    bouton("v" + s, i < 5 ? s + " %" : s, ix + i * (bw + 8), haut, bw, 46, 1, () -> pose("volume", s));
                }
                libre("Ou écris un nombre (50) ou une variation (+20, -20).", ix, haut + 62, iw);
            }
            case "cmd" -> commande(x, w, ix, iw, haut, bas);
            case "appel" -> libre("Nom du contact tel qu'il est enregistré dans le téléphone du joueur, ou {x}.", ix, haut, iw);
            case "message" -> libre("Nom du contact, deux-points, puis le texte. Exemple : Paul:J'arrive dans 5 minutes", ix, haut, iw);
            case "musique" -> libre("Titre ou artiste à jouer. {x} reprend le morceau dit par le joueur.", ix, haut, iw);
            case "question" -> libre("Question posée au joueur. Si sa réponse n'est pas « oui », les actions suivantes sont annulées.", ix, haut, iw);
            default -> libre("Texte prononcé par Lumi. Variables : {x}, {heure}, {date}, {joueur}.", ix, haut, iw);
        }
    }

    /** Explication, champ libre et bouton Valider ; rend le bas. */
    private float libre(String s, float x, float y, float w) {
        y = texte(s, x, y, w, DOUX) + 4;
        champ("valeur", null, valeur, x, y, w - 126);
        bouton("valide", "Valider", x + w - 116, y, 116, 40, 0, this::valide);
        return y + 56;
    }

    private void commande(float x, float w, float ix, float iw, float haut, float bas) {
        if (commande.isEmpty()) {
            champ("filtre", null, filtre, ix, haut, iw);
            String q = filtre.value.strip().toLowerCase().replaceFirst("^/", "");
            List<String> l = Jeu.commandes().stream().filter(c -> c.contains(q)).toList();
            haut += 54;
            float fin = bas - 62, cw = (iw - 14) / 3;
            t.entre(x, haut, w, fin - haut);
            for (int i = 0; i < l.size(); i++) {
                String c = l.get(i);
                float cx = ix + i % 3 * cw, cy = haut + i / 3 * 44 - dMenu.pos;
                if (cy > fin || cy < haut - 44) continue;
                float k = ui.anim("k" + c, ui.zone("k" + c, cx, cy, cw - 8, 38, () -> {
                    commande = c;
                    valeur.value = "/" + c + " ";
                    foyer = valeur;
                    dMenu.zero();
                }));
                t.rond(cx, cy, cw - 8, 38, 9, Toile.melange(CARTE, CARTE2, k));
                t.texte(t.coupe("/" + c, 16, 500, cw - 28), cx + 12, cy + 19, 16, 500, TEXTE);
            }
            t.sort();
            ui.defile("cmds", dMenu, x + w - 14, haut, fin - haut, (l.size() + 2) / 3 * 44);
            champ("valeur", null, valeur, ix, fin + 14, iw - 126);
            bouton("valide", "Valider", ix + iw - 116, fin + 14, 116, 40, 0, this::valide);
            return;
        }
        t.texte("/" + commande, ix, haut + 12, 21, 600, ORANGE);
        lien("autre", "Autre commande", ix + iw - t.largeur("Autre commande", 17, 500), haut + 12, 17, () -> commande = "");
        haut = libre("Complète la commande. {joueur} = celui qui parle à Lumi, {x} = morceau libre de la phrase.", ix, haut + 36, iw);
        List<String> u = Jeu.usages(commande);
        if (u.isEmpty()) return;
        haut = section("Utilisations possibles", ix, haut, iw);
        t.entre(x, haut, w, bas - haut);
        float cy = haut - dMenu.pos;
        for (String s0 : u) {
            String s = "/" + commande + " " + s0;
            float k = ui.anim("u" + s, ui.zone("u" + s, ix, cy, iw - 14, 34, () -> {
                valeur.value = s.replaceAll("<[^>]*targets?[^>]*>", "{joueur}").replaceAll("[\\[<][^\\]>]*[\\]>]", "").replaceAll("\\s+", " ").strip() + " ";
                foyer = valeur;
            }));
            if (k > .02f) t.rond(ix - 6, cy, iw - 8, 34, 8, Toile.voile(TEXTE, .07f * k));
            t.texte(t.coupe(s, 16, 400, iw - 30), ix, cy + 17, 16, 400, TEXTE);
            cy += 36;
        }
        t.sort();
        ui.defile("usages", dMenu, x + w - 14, haut, bas - haut, u.size() * 36);
    }

    // ================================================================ données

    private void modifie(CompoundTag c) {
        vide();
        aide = false;
        id = c.getLong("id");
        nom.value = c.getString("name");
        for (String p : c.getString("phrases").split("[|\n]")) if (!p.isBlank()) phrases.add(p.strip());
        for (String p : c.getString("replies").split("[|\n]")) if (!p.isBlank()) reponses.add(p.strip());
        for (String a : c.getString("actions").split(";")) {
            a = a.strip();
            if (a.isEmpty()) continue;
            int k = a.indexOf(':');
            actions.add(new String[]{(k < 0 ? a : a.substring(0, k)).strip().toLowerCase(), k < 0 ? "" : a.substring(k + 1).strip()});
        }
        coupe = c.getBoolean("off");
    }

    private void vide() {
        id = 0;
        nom.value = phrase.value = reponse.value = "";
        phrases.clear();
        reponses.clear();
        actions.clear();
        coupe = false;
        erreur = "";
        dForm.zero();
    }

    private void enregistre() {
        if (!phrase.value.isBlank()) ajoute(phrases, phrase);
        if (!reponse.value.isBlank()) ajoute(reponses, reponse);
        if (phrases.isEmpty() || reponses.isEmpty() && actions.isEmpty()) {
            erreur = phrases.isEmpty() ? "Ajoute au moins une phrase" : "Ajoute une réponse ou une action";
            return;
        }
        StringBuilder acts = new StringBuilder();
        for (String[] a : actions) acts.append(acts.length() > 0 ? " ; " : "").append(a[0]).append(a[1].isEmpty() ? "" : ":" + a[1]);
        CompoundTag t = new CompoundTag();
        t.putString("a", "lumi_save");
        t.putLong("id", id);
        t.putString("name", nom.value.strip());
        t.putString("phrases", String.join(" | ", phrases));
        t.putString("replies", String.join(" | ", reponses));
        t.putString("actions", acts.toString());
        t.putBoolean("off", coupe);
        Net.toServer(t);
        vide();
    }

    @Override
    public void molette(float x, float y, double d) { (menu != null ? dMenu : x < X + Math.min(900, W * .56f) ? dForm : dListe).molette(d); }
}

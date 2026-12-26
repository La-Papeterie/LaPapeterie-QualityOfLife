package com.minephone.client.pc.sites;

import com.minephone.client.ClientEco;
import com.minephone.client.ClientJobs;
import com.minephone.client.pc.Jeu;
import com.minephone.client.pc.PcField;
import com.minephone.client.pc.Planche;
import fr.lapapeterie.qualityoflife.client.menu.ui.Toile;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.nbt.CompoundTag;

/**
 * minetravail.fr : offres d'emploi de la ville et des entreprises, candidature, mon poste, et gestion des postes de mes entreprises MineBusiness
 * (nom et adresse viennent de MineBusiness). admin.minetravail.fr : espace des agents de la ville (op). Compte : MineConnect.
 */
final class MineTravailSite extends Page {
    private static final int NUIT = 0xFF14213D, SARCELLE = 0xFF0FA3A3, ORANGE = 0xFFF26A0F, OK = 0xFF22A35A, NON = 0xFFD64545, ATTENTE = 0xFFD98A00;
    private final boolean admin;
    private final Connexion connexion = new Connexion();
    private long vue; // offre ouverte (0 = liste)
    private String onglet = "offres", biz = ""; // entreprise dont je gère les postes ("" = aucune)
    private long modifie = -1; // offre en cours de modification (0 = nouvelle)
    private final PcField lettre = new PcField("Pourquoi toi ? Tes qualités, tes disponibilités…").max(400), nom = new PcField("Policier").max(32), prefixe = new PcField("Police").max(20),
            desc = new PcField("Missions, conditions…").max(600), lieu = new PcField("Commissariat").max(40), salaire = new PcField("150").max(10), places = new PcField("0 = illimité").max(2);
    private boolean publiee = true;
    private final Map<Long, PcField> notes = new HashMap<>();

    MineTravailSite(boolean admin) {
        this.admin = admin;
        places.digits = true;
        lettre.onEnter = v -> lettre.value += " ";
        desc.onEnter = v -> desc.value += " ";
    }

    @Override public String titre() { return admin ? "MineTravail - Espace agents" : "MineTravail - Offres d'emploi"; }
    @Override public int couleur() { return ORANGE; }

    @Override
    public void ouverte() {
        ClientEco.request();
        ClientJobs.request();
    }

    private static String argent(long c) { return ClientEco.money(c); }

    @Override
    protected float dessine(float x, float y, float w, float h) {
        boolean mob = etroit(w);
        float m = marge(w, 1080), ix = x + m, iw = w - 2 * m, hh = admin ? 118 : mob ? 236 : 206;
        t.degrade(x, y, w, hh, NUIT, 0xFF1D3557, 0xFF264D78, 0xFF1B3358);
        t.rect(x, y + hh - 5, w / 3, 5, SARCELLE);
        t.rect(x + w / 3, y + hh - 5, w / 3, 5, ORANGE);
        t.rect(x + w * 2 / 3, y + hh - 5, w / 3 + 1, 5, 0xFFFFC300);
        t.rond(ix, y + 24, 44, 44, 12, 0xFFFF9A4A, 0xFFE86410);
        t.icone("mallette", ix + 22, y + 46, 27, 2.2f, 0xFFFFFFFF);
        float f = t.texte("Mine", ix + 58, y + 46, 28, 600, 0xFFFFFFFF);
        t.texte("Travail", f, y + 46, 28, 600, 0xFFFF9A4A);
        if (ClientEco.logged() && !mob) t.droite(ClientEco.email, ix + iw, y + 46, 16, 500, 0xFF9FE3C1);
        if (admin) t.texte("Espace des agents de la ville", ix, y + 90, 18, 500, 0xFFFFC300);
        else {
            t.texte("Trouve ton métier en ville", ix, y + 114, mob ? 28 : 38, 600, 0xFFFFFFFF);
            int nb = ClientJobs.published().size();
            float ty = y + 150;
            for (String s : t.lignes(nb + (nb > 1 ? " offres" : " offre") + " de la mairie et des entreprises. Le salaire est versé chaque jour sur CréditCraft.", 18, 400, iw)) {
                t.texte(s, ix, ty, 18, 400, 0xFFC3CFE2);
                ty += 25;
            }
        }
        float cy = y + hh + 28;
        if (!ClientJobs.loaded || !ClientEco.loaded) {
            t.texte("Chargement…", ix, cy + 14, 18, 400, Planche.DOUX);
            return cy + 200;
        }
        if (!ClientEco.logged()) {
            cy = connexion.dessine(n, ix, cy, iw, admin ? "l'espace des agents" : "MineTravail : postuler et suivre tes candidatures") + 34;
            if (admin) return cy;
        }
        cy = admin ? agents(ix, cy, iw) : !biz.isEmpty() ? entreprise(ix, cy, iw) : vue != 0 ? offre(ix, cy, Math.min(iw, 860)) : accueil(ix, cy, iw);
        return pied("MineTravail · Service de la mairie", x, Math.max(cy + 10, y + h - 80), w);
    }

    // ---------------------------------------------------------------- public

    /** Bandeau à liseré de couleur, avec un bouton à droite ; rend le bas. */
    private float bandeau(String id, String sur, String titre, String note, int c, String bouton, int genre, Runnable r, float x, float y, float w) {
        n.bloc(x, y, w, 104);
        t.rond(x + 12, y + 18, 5, 68, 2.5f, c);
        float bw = bouton == null ? 0 : t.largeur(bouton, 19, 600) + 40;
        t.texte(sur, x + 34, y + 25, 14, 600, c);
        t.texte(t.coupe(titre, 22, 600, w - bw - 70), x + 34, y + 51, 22, 600, Planche.TEXTE);
        t.texte(t.coupe(note, 16, 400, w - bw - 70), x + 34, y + 79, 16, 400, Planche.DOUX);
        if (bouton != null) n.bouton(id, bouton, x + w - bw - 20, y + 30, bw, 44, genre, r);
        return y + 118;
    }

    private float accueil(float x, float y, float w) {
        for (CompoundTag c : ClientJobs.companies) {
            String id = c.getString("id");
            long p = ClientJobs.offers.stream().filter(o -> o.getString("biz").equals(id)).count(), a = ClientJobs.apps.stream().filter(o -> o.getString("status").equals("wait") && dans(o.getLong("job"), id)).count();
            y = bandeau("mt/b" + id, "MON ENTREPRISE", c.getString("name"), (c.getString("addr").isEmpty() ? "Adresse à renseigner dans MineBusiness" : c.getString("addr")) + " · " + p + (p > 1 ? " postes" : " poste") + " · " + a + (a > 1 ? " candidatures" : " candidature") + " à traiter",
                    ORANGE, "Gérer les postes", 0, () -> {
                        biz = id;
                        onglet = "offres";
                        modifie = -1;
                    }, x, y, w);
        }
        if (ClientEco.logged() && ClientJobs.myJob.contains("job")) {
            CompoundTag o = ClientJobs.offer(ClientJobs.myJob.getLong("job"));
            y = bandeau("mt/quitte", "MON POSTE", o == null ? "Métier" : o.getString("name"), o == null ? "" : "#" + o.getString("tag") + " · " + argent(o.getLong("salary")) + " par jour travaillé · depuis le " + Jeu.date(ClientJobs.myJob.getLong("since")),
                    SARCELLE, "Démissionner", 2, () -> ClientJobs.send("job_quit", new CompoundTag()), x, y, w);
        }
        gros("Offres d'emploi", x, y + 16);
        y += 46;
        List<CompoundTag> l = ClientJobs.published();
        if (l.isEmpty()) {
            n.bloc(x, y, w, 100);
            t.centre("Aucune offre pour le moment. Reviens bientôt !", x + w / 2, y + 50, 18, 400, Planche.DOUX);
            y += 114;
        }
        int col = w > 760 ? 2 : 1;
        float cw = (w - (col - 1) * 18) / col;
        for (int i = 0; i < l.size(); i++) carte(l.get(i), x + i % col * (cw + 18), y + i / col * 218, cw, 200);
        y += (l.size() + col - 1) / col * 218;
        if (!ClientEco.logged() || ClientJobs.myApps.isEmpty()) return y;
        gros("Mes candidatures", x, y + 24);
        y += 54;
        for (int i = ClientJobs.myApps.size() - 1; i >= 0; i--) {
            CompoundTag a = ClientJobs.myApps.get(i), o = ClientJobs.offer(a.getLong("job"));
            long id = a.getLong("id");
            boolean attend = a.getString("status").equals("wait");
            n.bloc(x, y, w, 64);
            t.texte(t.coupe(o == null ? "Offre retirée" : o.getString("name"), 18, 600, w - 280), x + 24, y + 32, 18, 600, Planche.TEXTE);
            etat(a.getString("status"), x + w - (attend ? 250 : 130), y + 32);
            if (attend) n.bouton("mt/r" + id, "Retirer", x + w - 116, y + 12, 96, 40, 1, () -> {
                CompoundTag t = new CompoundTag();
                t.putLong("app", id);
                ClientJobs.send("job_cancel", t);
            });
            y += 74;
        }
        return y;
    }

    private void etat(String s, float x, float cy) { n.puce(ClientJobs.status(s), x, cy, s.equals("ok") ? OK : s.equals("no") ? NON : ATTENTE); }

    private void carte(CompoundTag o, float x, float y, float w, float h) {
        long id = o.getLong("id");
        float k = ui.anim("mt/o" + id, ui.zone("mt/o" + id, x, y, w, h, () -> vue = id));
        t.ombre(x, y + 4 + 4 * k, w, h, 16, 14 + 8 * k, Toile.voile(0xFF14213D, .1f + .08f * k));
        t.rond(x, y, w, h, 16, Toile.melange(Planche.BORD, ORANGE, k));
        t.rond(x + 1, y + 1, w - 2, h - 2, 15, 0xFFFFFFFF);
        String nom = o.getString("name");
        t.rond(x + 22, y + 22, 50, 50, 14, 0xFF17B3B3, 0xFF0B7F86);
        t.centre(nom.isEmpty() ? "?" : nom.substring(0, 1).toUpperCase(), x + 47, y + 47, 26, 600, 0xFFFFFFFF);
        String s = argent(o.getLong("salary")) + " / jour";
        float sw = t.largeur(s, 15, 600) + 22;
        t.texte(t.coupe(nom, 21, 600, w - sw - 120), x + 88, y + 36, 21, 600, Planche.TEXTE);
        t.texte(t.coupe(ClientJobs.where(o), 15, 400, w - 110), x + 88, y + 61, 15, 400, Planche.DOUX);
        n.puce(s, x + w - sw - 20, y + 36, ORANGE);
        List<String> d = t.lignes(o.getString("desc"), 16, 400, w - 44);
        for (int i = 0; i < Math.min(3, d.size()); i++) t.texte(i == 2 && d.size() > 3 ? t.coupe(d.get(i) + " ……", 16, 400, w - 60) : d.get(i), x + 22, y + 94 + i * 22, 16, 400, 0xFF46536B);
        int p = o.getInt("places"), pris = o.getInt("taken"), libre = Math.max(0, p - pris);
        t.texte(p == 0 ? "Postes illimités" : libre + (libre > 1 ? " postes libres" : " poste libre"), x + 22, y + h - 24, 16, 600, p != 0 && libre == 0 ? NON : OK);
        t.droite("Voir l'offre", x + w - 44, y + h - 24, 16, 600, ORANGE);
        t.icone("droite", x + w - 30 + 3 * k, y + h - 24, 18, 2.2f, ORANGE);
    }

    private float offre(float x, float y, float w) {
        CompoundTag o = ClientJobs.offer(vue);
        n.lien("mt/retour", "Toutes les offres", x, y + 8, 17, () -> vue = 0);
        y += 34;
        if (o == null) return n.texte("Cette offre n'existe plus.", x, y, w, Planche.DOUX);
        List<String> d = t.lignes(o.getString("desc"), 18, 400, w - 64);
        boolean employe = ClientJobs.myJob.getLong("job") == vue, attend = ClientJobs.myApps.stream().anyMatch(a -> a.getLong("job") == vue && a.getString("status").equals("wait")), postule = ClientEco.logged() && !employe && !attend;
        float h = 176 + d.size() * 27 + (postule ? 256 : 70);
        n.bloc(x, y, w, h);
        t.texte(t.coupe(o.getString("name"), 32, 600, w - 64), x + 32, y + 46, 32, 600, Planche.TEXTE);
        n.puce("#" + o.getString("tag"), n.puce(argent(o.getLong("salary")) + " par jour", x + 32, y + 88, ORANGE), y + 88, SARCELLE);
        t.texte(t.coupe(ClientJobs.where(o), 17, 500, w - 64), x + 32, y + 124, 17, 500, Planche.DOUX);
        float cy = y + 160;
        for (String s : d) {
            t.texte(s, x + 32, cy, 18, 400, 0xFF2D3748);
            cy += 27;
        }
        t.rect(x + 32, cy, w - 64, 1, Planche.CARTE2);
        cy += 32;
        if (!ClientEco.logged()) t.texte("Connecte-toi plus haut pour postuler.", x + 32, cy, 18, 400, Planche.DOUX);
        else if (employe) t.texte("Tu occupes déjà ce poste.", x + 32, cy, 18, 500, OK);
        else if (attend) n.texte("Candidature envoyée : la réponse arrivera par MineMail.", x + 32, cy - 14, w - 64, ATTENTE);
        else {
            t.texte("Postuler", x + 32, cy, 21, 600, Planche.TEXTE);
            n.zoneTexte("mt/lettre", lettre, x + 32, cy + 22, w - 64, 120, 18);
            n.bouton("mt/postule", "Envoyer ma candidature", x + 32, cy + 156, 260, 46, 0, () -> {
                CompoundTag t = new CompoundTag();
                t.putLong("job", o.getLong("id"));
                t.putString("text", lettre.value);
                ClientJobs.send("job_apply", t);
                lettre.value = "";
            });
        }
        return y + h + 14;
    }

    // ---------------------------------------------------------------- agents et patrons

    private float agents(float x, float y, float w) {
        if (ClientJobs.admin) return gestion(x, y, w);
        return bandeau("", "ACCÈS REFUSÉ", "Cet espace est réservé aux agents de la ville", "Connecte-toi avec un compte autorisé.", NON, null, 0, null, x, y, w);
    }

    /** Patron : les postes d'une de mes entreprises. */
    private float entreprise(float x, float y, float w) {
        CompoundTag c = ClientJobs.company(biz);
        if (c == null) { // entreprise fermée entre-temps
            biz = "";
            return y;
        }
        n.lien("mt/retour", "Toutes les offres", x, y + 8, 17, () -> {
            biz = "";
            modifie = -1;
        });
        boolean sans = c.getString("addr").isEmpty();
        y = bandeau("", "MON ENTREPRISE", c.getString("name"), c.getString("act") + (sans ? "" : " · " + c.getString("addr")) + " · salaires payés par le compte de l'entreprise : " + argent(c.getLong("bal")) + " disponibles", ORANGE, null, 0, null, x, y + 34, w);
        if (!sans) return gestion(x, y, w);
        t.texte("Adresse manquante", x, y + 12, 20, 600, NON);
        return n.texte("Ouvre MineBusiness sur ton téléphone, choisis ton entreprise, puis « Ajouter » à côté de l'adresse. Tu pourras ensuite publier tes postes ici.", x, y + 34, w, Planche.DOUX);
    }

    private static boolean dans(long job, String id) {
        CompoundTag o = ClientJobs.offer(job);
        return o != null && o.getString("biz").equals(id);
    }

    /** Lignes à gérer ici : tout pour les agents, seulement mon entreprise pour un patron. */
    private List<CompoundTag> miennes(List<CompoundTag> l, String cle) { return biz.isEmpty() ? l : l.stream().filter(o -> dans(o.getLong(cle), biz)).toList(); }

    private float gestion(float x, float y, float w) {
        long a = miennes(ClientJobs.apps, "job").stream().filter(o -> o.getString("status").equals("wait")).count();
        y = onglets("mt", new String[][]{{"offres", "Métiers (" + miennes(ClientJobs.offers, "id").size() + ")"}, {"cand", "Candidatures (" + a + ")"}, {"staff", "Employés (" + miennes(ClientJobs.staff, "job").size() + ")"}}, onglet, x, y, w, o -> {
            onglet = o;
            modifie = -1;
        }) + 6;
        return switch (onglet) {
            case "cand" -> candidatures(x, y, w);
            case "staff" -> employes(x, y, w);
            default -> modifie >= 0 ? formulaire(x, y, Math.min(w, 860)) : metiers(x, y, w);
        };
    }

    private float metiers(float x, float y, float w) {
        n.bouton("mt/neuf", "Nouveau métier", x, y, 190, 44, 0, () -> ouvre(null));
        y += 60;
        for (CompoundTag o : miennes(ClientJobs.offers, "id")) {
            long id = o.getLong("id");
            boolean on = o.getBoolean("open");
            boolean mob = etroit(w);
            float tw = mob ? w - 60 : w - 290, by = mob ? y + 74 : y + 19;
            n.bloc(x, y, w, mob ? 130 : 80);
            t.rond(x + 12, y + 16, 5, 48, 2.5f, on ? OK : Planche.PALE);
            t.texte(t.coupe(o.getString("name") + (admin && o.contains("company") ? " (" + o.getString("company") + ")" : ""), 19, 600, tw), x + 34, y + 29, 19, 600, Planche.TEXTE);
            t.texte(t.coupe("#" + o.getString("tag") + " · " + argent(o.getLong("salary")) + " / jour · " + o.getInt("taken") + (o.getInt("places") == 0 ? "" : " sur " + o.getInt("places")) + (o.getInt("taken") > 1 ? " employés" : " employé") + " · " + (on ? "publiée" : "masquée"), 16, 400, tw), x + 34, y + 54, 16, 400, Planche.DOUX);
            n.bouton("mt/m" + id, "Modifier", x + w - 242, by, 104, 42, 1, () -> ouvre(o));
            n.bouton("mt/s" + id, "Supprimer", x + w - 130, by, 112, 42, 2, () -> {
                CompoundTag t = new CompoundTag();
                t.putLong("id", id);
                ClientJobs.send("job_delete", t);
            });
            y += mob ? 140 : 90;
        }
        return y;
    }

    private void ouvre(CompoundTag o) {
        modifie = o == null ? 0 : o.getLong("id");
        nom.value = o == null ? "" : o.getString("name");
        prefixe.value = o == null ? "" : o.getString("tag");
        desc.value = o == null ? "" : o.getString("desc");
        lieu.value = o == null ? "" : o.getString("place");
        salaire.value = o == null ? "" : String.valueOf(o.getLong("salary") / 100.0).replaceFirst("\\.0$", "");
        places.value = o == null ? "1" : String.valueOf(o.getInt("places"));
        publiee = o == null || o.getBoolean("open");
    }

    private float formulaire(float x, float y, float w) {
        CompoundTag ma = ClientJobs.company(biz), avant = ClientJobs.offer(modifie);
        String fixe = ma != null ? ma.getString("name") + " · " + ma.getString("addr") : avant != null && avant.contains("company") ? ClientJobs.where(avant) : null;
        boolean mob = etroit(w);
        n.bloc(x, y, w, mob ? 656 : 600);
        float ix = x + 30, iw = w - 60, d = (iw - 18) / 2;
        gros(modifie == 0 ? "Nouveau métier" : "Modifier le métier", ix, y + 40);
        float cy = y + 74;
        n.champ("mt/nom", "Métier", nom, ix, cy, d);
        cy = n.champ("mt/tag", "Préfixe du pseudo", prefixe, ix + d + 18, cy, d);
        String p = (prefixe.value.isBlank() ? nom.value : prefixe.value).replace("#", "");
        t.texte("Aperçu : ", ix + d + 18, cy + 2, 15, 400, Planche.DOUX);
        t.texte("#" + p + " - Pseudo", ix + d + 18 + t.largeur("Aperçu : ", 15, 400), cy + 2, 15, 600, 0xFFB36B00);
        cy += 20;
        n.champ("mt/salaire", "Salaire par jour (€)", salaire, ix, cy, d);
        cy = n.champ("mt/places", "Nombre de postes (0 = illimité)", places, ix + d + 18, cy, d);
        if (fixe == null) cy = n.champ("mt/lieu", "Lieu", lieu, ix, cy, iw);
        else { // repris de MineBusiness
            t.texte("Lieu", ix, cy + 9, 16, 400, Planche.DOUX);
            t.texte(t.coupe(fixe, 18, 500, iw), ix, cy + 38, 18, 500, Planche.TEXTE);
            cy += 72;
        }
        t.texte("Description", ix, cy + 9, 16, 400, Planche.DOUX);
        n.zoneTexte("mt/desc", desc, ix, cy + 22, iw, 120, 17);
        cy += 160;
        n.bascule("mt/pub", publiee ? "Offre publiée" : "Offre masquée", publiee, ix, cy + 6, 240, () -> publiee = !publiee);
        if (mob) cy += 56;
        n.bouton("mt/annule", "Annuler", ix + iw - 292, cy, 116, 46, 1, () -> modifie = -1);
        n.bouton("mt/garde", "Enregistrer", ix + iw - 166, cy, 166, 46, 0, () -> {
            CompoundTag t = new CompoundTag();
            t.putLong("id", modifie);
            t.putString("biz", biz);
            t.putString("name", nom.value);
            t.putString("tag", prefixe.value);
            t.putString("desc", desc.value);
            t.putString("place", lieu.value);
            t.putLong("salary", ClientEco.parse(salaire.value));
            t.putInt("places", places.value.isBlank() ? 0 : Integer.parseInt(places.value));
            t.putBoolean("open", publiee);
            ClientJobs.send("job_save", t);
            modifie = -1;
        });
        return y + (mob ? 676 : 620);
    }

    private float candidatures(float x, float y, float w) {
        List<CompoundTag> l = miennes(ClientJobs.apps, "job");
        if (l.isEmpty()) return n.texte("Aucune candidature.", x, y, w, Planche.DOUX) + 20;
        for (int i = l.size() - 1; i >= 0; i--) {
            CompoundTag a = l.get(i), o = ClientJobs.offer(a.getLong("job"));
            long id = a.getLong("id");
            boolean attend = a.getString("status").equals("wait");
            List<String> d = t.lignes(a.getString("text").isEmpty() ? "Pas de message." : "« " + a.getString("text") + " »", 17, 400, w - 52);
            float h = 88 + d.size() * 25 + (attend ? etroit(w) ? 112 : 62 : 0);
            n.bloc(x, y, w, h);
            n.initiale(a.getString("name"), x + 44, y + 40, 21, SARCELLE);
            t.texte(t.coupe(a.getString("name"), 19, 600, w - 220), x + 78, y + 29, 19, 600, Planche.TEXTE);
            t.texte(t.coupe("pour " + (o == null ? "une offre retirée" : o.getString("name")) + " · " + Jeu.date(a.getLong("ts")) + " · " + a.getString("email") + (a.getString("tenue").isEmpty() ? "" : " · " + a.getString("tenue")), 15, 400, w - 220), x + 78, y + 53, 15, 400, Planche.DOUX);
            etat(a.getString("status"), x + w - 124, y + 36);
            float cy = y + 88;
            for (String s : d) {
                t.texte(s, x + 26, cy, 17, 400, 0xFF46536B);
                cy += 25;
            }
            if (attend) {
                PcField c = notes.computeIfAbsent(id, k -> new PcField("Message au candidat (facultatif)").max(200));
                n.champ("mt/n" + id, null, c, x + 26, cy, etroit(w) ? w - 52 : w - 312);
                if (etroit(w)) cy += 50;
                n.bouton("mt/oui" + id, "Embaucher", x + w - 276, cy, 130, 40, 0, () -> decide(id, true, c));
                n.bouton("mt/non" + id, "Refuser", x + w - 136, cy, 110, 40, 2, () -> decide(id, false, c));
            }
            y += h + 12;
        }
        return y;
    }

    private static void decide(long id, boolean oui, PcField c) {
        CompoundTag t = new CompoundTag();
        t.putLong("app", id);
        t.putBoolean("accept", oui);
        t.putString("note", c.value);
        ClientJobs.send("job_decide", t);
    }

    private float employes(float x, float y, float w) {
        List<CompoundTag> l = miennes(ClientJobs.staff, "job");
        if (l.isEmpty()) return n.texte("Personne n'est encore embauché.", x, y, w, Planche.DOUX) + 20;
        for (int i = 0; i < l.size(); i++) {
            CompoundTag e = l.get(i), o = ClientJobs.offer(e.getLong("job"));
            boolean mob = etroit(w);
            n.bloc(x, y, w, mob ? 126 : 76);
            n.initiale(e.getString("name"), x + 42, y + 38, 20, SARCELLE);
            float f = t.texte("#" + (o == null ? "?" : o.getString("tag")) + " ", x + 76, y + 27, 18, 600, 0xFFB36B00);
            t.texte(e.getString("name"), f, y + 27, 18, 600, Planche.TEXTE);
            t.texte((o == null ? "" : argent(o.getLong("salary")) + " / jour · ") + "depuis le " + Jeu.date(e.getLong("since")), x + 76, y + 51, 15, 400, Planche.DOUX);
            n.bouton("mt/v" + i, "Retirer du poste", x + w - 186, mob ? y + 70 : y + 17, 166, 42, 2, () -> {
                CompoundTag t = new CompoundTag();
                t.putUUID("player", e.getUUID("player"));
                ClientJobs.send("job_fire", t);
            });
            y += mob ? 136 : 86;
        }
        return y;
    }
}

package com.minephone.client.pc.sites;

import com.minephone.client.ClientEco;
import com.minephone.client.pc.Navigateur;
import com.minephone.client.pc.PcField;
import com.minephone.client.pc.Planche;
import net.minecraft.nbt.CompoundTag;

/** MineConnect, commun aux sites : connexion avec l'adresse MineMail, ou création d'un compte (particulier, ou professionnel si autorisé). */
final class Connexion {
    private final PcField adresse = new PcField("adresse@minemail.fr").max(50), passe = new PcField("Mot de passe").max(30), nom = new PcField("prenom.nom").max(20),
            passe1 = new PcField("4 caractères au moins").max(30), passe2 = new PcField("Encore une fois").max(30);
    private boolean cree;
    private String role = "", erreur = "";

    /** Rend le bas. */
    float dessine(Navigateur n, float x, float y, float w, String service) {
        passe.secret = passe1.secret = passe2.secret = true;
        float cw = Math.min(520, w), ix = x + (w - cw) / 2 + 28, iw = cw - 56;
        String[][] types = {{"", "Particulier"}, {"agent", "Agent de l'État"}, {"banquier", "Banquier"}};
        boolean pro = !ClientEco.allowed.isEmpty();
        String aide = "Ton adresse MineMail donne accès à " + service + ".";
        float h = 184 + n.t.lignes(aide, 18, 400, iw).size() * 25 + (cree ? pro ? 288 : 216 : 144) + (erreur.isEmpty() ? 0 : 28);
        n.bloc(x + (w - cw) / 2, y, cw, h);
        float cy = y + 38;
        n.t.rond(ix, cy - 16, 34, 34, 10, Planche.BLEU);
        n.t.icone("cadenas", ix + 17, cy + 1, 21, 2, 0xFFFFFFFF);
        n.t.texte(cree ? "Créer un compte MineConnect" : "Se connecter", ix + 48, cy + 1, 23, 600, Planche.TEXTE);
        cy = n.texte(aide, ix, cy + 26, iw, Planche.DOUX) + 6;
        if (!cree) {
            cy = n.champ("co/adresse", "Adresse e-mail", adresse, ix, cy, iw);
            passe.onEnter = v -> connecte();
            cy = n.champ("co/passe", "Mot de passe", passe, ix, cy, iw);
        } else {
            String dom = role.equals("agent") ? "@ants.gouv.fr" : role.equals("banquier") ? "@creditcraft.fr" : "@minemail.fr";
            float dw = n.t.largeur(dom, 17, 500) + 12;
            n.champ("co/nom", "Adresse", nom, ix, cy, iw - dw);
            n.t.texte(dom, ix + iw - dw + 8, cy + 42, 17, 500, Planche.DOUX);
            cy += 72;
            cy = n.champ("co/passe1", "Mot de passe", passe1, ix, cy, iw);
            cy = n.champ("co/passe2", "Confirmation", passe2, ix, cy, iw);
            if (pro) {
                n.t.texte("Type de compte", ix, cy + 9, 16, 400, Planche.DOUX);
                float bx = ix;
                for (String[] ty : types) {
                    if (!ty[0].isEmpty() && !ClientEco.allowed.equals("op") && !ClientEco.allowed.equals(ty[0])) continue;
                    float bw = n.t.largeur(ty[1], 19, 600) + 26;
                    n.bouton("co/r" + ty[0], ty[1], bx, cy + 22, bw, 38, role.equals(ty[0]) ? 0 : 1, () -> role = ty[0]);
                    bx += bw + 8;
                }
                cy += 72;
            }
        }
        if (!erreur.isEmpty()) {
            n.t.texte(n.t.coupe(erreur, 16, 500, iw), ix, cy + 8, 16, 500, 0xFFC62828);
            cy += 28;
        }
        n.bouton("co/va", cree ? "Créer le compte" : "Se connecter", ix, cy + 6, iw, 46, 0, cree ? this::inscrit : this::connecte);
        String autre = cree ? "J'ai déjà un compte" : "Créer un compte";
        n.lien("co/autre", autre, ix + iw / 2 - n.t.largeur(autre, 17, 500) / 2, cy + 76, 17, () -> {
            cree = !cree;
            erreur = "";
        });
        return y + h;
    }

    private void connecte() {
        if (adresse.value.isBlank() || passe.value.isEmpty()) {
            erreur = "Adresse et mot de passe obligatoires";
            return;
        }
        erreur = "";
        CompoundTag t = new CompoundTag();
        t.putString("email", adresse.value.trim());
        t.putString("pass", passe.value);
        ClientEco.send("mail_login", t);
        passe.value = "";
    }

    private void inscrit() {
        erreur = !nom.value.trim().toLowerCase().matches("[a-z0-9._-]{3,20}") ? "Adresse : 3 à 20 caractères (a-z, 0-9, . _ -)"
                : passe1.value.length() < 4 ? "Mot de passe : 4 caractères minimum" : !passe1.value.equals(passe2.value) ? "Les mots de passe ne correspondent pas" : "";
        if (!erreur.isEmpty()) return;
        CompoundTag t = new CompoundTag();
        t.putString("user", nom.value.trim());
        t.putString("pass", passe1.value);
        t.putString("role", role);
        ClientEco.send("mail_register", t);
        passe1.value = passe2.value = "";
    }

    /** Compte connecté et lien de déconnexion ; rend le bas. */
    static float connecte(Navigateur n, float x, float y, float w) {
        String r = ClientEco.role.equals("agent") ? " · Agent" : ClientEco.role.equals("banquier") ? " · Banquier" : "";
        float d = n.t.largeur("Se déconnecter", 16, 500);
        n.initiale(ClientEco.email, x + 15, y + 15, 15, Planche.BLEU);
        n.t.texte(n.t.coupe(ClientEco.email + r, 16, 500, w - d - 60), x + 40, y + 15, 16, 500, Planche.TEXTE);
        n.lien("co/sort", "Se déconnecter", x + w - d, y + 15, 16, () -> ClientEco.send("mail_logout", new CompoundTag()));
        return y + 42;
    }
}

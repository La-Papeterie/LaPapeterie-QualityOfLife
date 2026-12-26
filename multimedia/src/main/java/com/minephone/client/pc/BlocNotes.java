package com.minephone.client.pc;

import com.minephone.client.ClientWifi;

/** Bloc-notes : le texte est gardé dans l'ordinateur. */
final class BlocNotes extends Planche {
    private final ComputerScreen os;
    private final PcField texte = new PcField("Écris ici…").max(4000);
    private String garde;
    private int attente;

    BlocNotes(ComputerScreen os) {
        this.os = os;
        texte.value = garde = os.set.getString("notes");
        texte.onEnter = v -> texte.value += "\n";
        foyer = texte;
    }

    @Override
    protected void dessine() {
        t.rect(X, Y, W, H, FOND);
        t.rect(X, Y, W, 52, PANNEAU);
        t.rect(X, Y + 52, W, 1, BORD);
        t.icone("document", X + 28, Y + 26, 22, 1.9f, BLEU);
        t.texte("Mes notes", X + 50, Y + 26, 19, 600, TEXTE);
        t.texte(garde.equals(texte.value) ? "Enregistré" : "Modification…", X + 160, Y + 26, 16, 400, DOUX);
        icone("imprimer", "imprimer", X + W - 34, Y + 26, 19, TEXTE, () -> {
            String t1 = texte.value.split("\n", -1)[0];
            ClientWifi.print(os.pos.asLong(), "text", t1.length() > 40 ? t1.substring(0, 40) : t1, texte.value, 0);
        });
        icone("vide", "poubelle", X + W - 80, Y + 26, 19, TEXTE, () -> texte.value = "");
        zoneTexte("texte", texte, X + 16, Y + 68, W - 32, H - 112, 20);
        int mots = texte.value.isBlank() ? 0 : texte.value.strip().split("\\s+").length;
        t.texte(mots + (mots > 1 ? " mots" : " mot") + " · " + texte.value.length() + " / 4000 caractères", X + 20, Y + H - 22, 16, 400, DOUX);
    }

    @Override public void tic() { if (++attente % 10 == 0) enregistre(); }
    @Override public void ferme() { enregistre(); }

    private void enregistre() {
        if (garde.equals(texte.value)) return;
        garde = texte.value;
        os.set.putString("notes", garde);
        os.save();
    }
}

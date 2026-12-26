package com.minephone.client;

import com.minephone.MinePhone;
import com.minephone.client.gui.PhoneScreen;
import com.minephone.client.pc.sites.Sites;
import com.minephone.lumi.Recherche;
import com.minephone.lumi.Savoir;
import com.minephone.network.Net;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.function.BooleanSupplier;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraft.client.Minecraft;
import net.minecraft.nbt.CompoundTag;

/**
 * Ce que Lumi répond aux questions : les données du joueur (banque, mails, amendes, emploi), les sites et les livres de la ville,
 * l'IA du serveur s'il y en a une, et le vrai Internet seulement sur « recherche sur Internet ».
 */
final class LumiCerveau {
    private static final Pattern INTERNET = Pattern.compile("^(?:(?:fais|fait|lance|peux tu|tu peux|une|faire) )*(?:re)?cherche[rsz]?(?: moi)? (?:sur|dans) (?:l |le )?(internet|web|google|chrome|intranet)\\b(?: (?:pour|que|la question))?");
    private static final Pattern MONTRE = Pattern.compile("^(?:montre|affiche|ouvre)(?: moi)? (?:la page|le resultat|les resultats|la recherche)$");
    private static final Pattern ORDRE = Pattern.compile("^(?:envoie|appelle|ouvre|lance|mets|emmene|amene|va|ecris|dis a|vire|transfere|supprime)\\b.*");

    private static Savoir savoir;
    private static String page = "", question = "", precedent = "";
    /** Action qui attend des données du serveur. */
    private static Runnable suite, secours;
    private static BooleanSupplier pret;
    private static long des, avant;
    /** Question posée à l'IA du serveur. */
    private static int numero;
    private static long limite;
    private static Runnable sansIA;

    private LumiCerveau() {}

    static void tick() {
        long t = System.currentTimeMillis();
        if (suite != null && t > des && (pret.getAsBoolean() || t > avant)) {
            Runnable r = pret.getAsBoolean() ? suite : secours;
            suite = null;
            r.run();
        }
        if (sansIA != null && t > limite) {
            Runnable r = sansIA;
            sansIA = null;
            r.run();
        }
    }

    // ---------- Recherches ----------

    /** « Recherche sur Internet : … », « recherche sur l'intranet : … », « montre-moi les résultats ». */
    static boolean recherche(String cmd) {
        String c = Lumi.plain(cmd);
        if (!page.isEmpty() && MONTRE.matcher(c).matches()) {
            Lumi.needApp("chrome", () -> Minecraft.getInstance().setScreen(PhoneScreen.openApp("chrome", page)));
            return true;
        }
        Matcher m = INTERNET.matcher(c);
        if (!m.find()) return false;
        boolean ville = m.group(1).equals("intranet");
        String q = reste(cmd, c.substring(m.end()).trim());
        if (q.isEmpty()) Lumi.ask("Que veux-tu que je cherche ?", s -> cherche(s, ville));
        else cherche(q, ville);
        return true;
    }

    /** Fin de la phrase d'origine, avec ses accents : même nombre de mots que {@code fin}. */
    private static String reste(String cmd, String fin) {
        if (fin.isEmpty()) return "";
        String[] l = cmd.strip().split("\\s+");
        for (int i = l.length - 1; i >= 0; i--) {
            String s = String.join(" ", java.util.Arrays.copyOfRange(l, i, l.length));
            if (Lumi.plain(s).equals(fin)) return s;
        }
        return fin;
    }

    private static void cherche(String q, boolean ville) {
        if (Lumi.needPhone()) return;
        if (!ClientPhone.internet()) {
            Lumi.reply("Je n'ai pas de réseau : connecte le téléphone au Wi-Fi ou active les données.");
            return;
        }
        if (ville) intranet(q);
        else Lumi.needApp("chrome", () -> internet(q));
    }

    private static void internet(String q) {
        page = Recherche.adresse(q);
        Lumi.show("speaking", null, "Recherche : " + q);
        Lumi.say("Je regarde sur Internet.", null);
        CompletableFuture.supplyAsync(() -> {
            try {
                return Recherche.cherche(q);
            } catch (Exception e) {
                MinePhone.LOGGER.warn("Lumi : recherche impossible ({})", e.toString());
                return null;
            }
        }).thenAccept(l -> Lumi.onGame(() -> {
            if (l == null) {
                Lumi.reply("Internet ne répond pas pour le moment.");
                return;
            }
            Runnable simple = () -> repond(q, Recherche.reponse(q, l));
            if (l.isEmpty()) simple.run();
            else demande(q, "Extraits trouvés sur Internet :\n" + Recherche.contexte(l, 2200), 10, simple);
            var mc = Minecraft.getInstance();
            if (mc.screen instanceof PhoneScreen) mc.setScreen(PhoneScreen.openApp("chrome", page));
            else ClientPhone.notify("chrome", "Recherche : " + q, "Dis « Lumi, montre-moi les résultats »");
        }));
    }

    private static void intranet(String q) {
        if (ville(Lumi.plain(q))) return;
        List<Savoir.Trouve> l = savoir().cherche(q, 1);
        List<Sites.Entree> sites = Sites.cherche(q);
        if (!l.isEmpty() && l.get(0).score() >= .6) {
            repond(q, Savoir.extrait(q, l.get(0).passage().texte(), 230));
            return;
        }
        if (sites.isEmpty()) {
            Lumi.reply("Je n'ai rien trouvé sur l'intranet pour « " + q + " ».");
            return;
        }
        Lumi.needApp("internet", () -> {
            Minecraft.getInstance().setScreen(PhoneScreen.openApp("internet", sites.size() == 1 ? sites.get(0).hote() : "recherche?q=" + q));
            Lumi.reply(sites.get(0).nom() + " : " + sites.get(0).desc() + ".");
        });
    }

    // ---------- Données du joueur ----------

    /** Solde, amendes, permis, mails, emploi. {@code c} : phrase sans accents. */
    static boolean ville(String c) {
        if (ORDRE.matcher(c).matches()) return false;
        if (c.matches(".*\\b(solde|mon compte|argent sur|combien (j ai )?d argent|combien il me reste)\\b.*")) eco(() -> {
            Lumi.reply(ClientEco.bank.isEmpty() ? "Tu n'as pas encore de compte en banque." : "Tu as " + argent(ClientEco.balance()) + " sur ton compte.");
        });
        else if (c.matches(".*\\b(mes|mon|combien|j ai|d|des|une)\\b.*\\b(amendes?|amandes?|contraventions?)\\b.*")) eco(() -> {
            long n = ClientEco.fines.stream().filter(f -> !f.getBoolean("paid")).count() + ClientEco.vfines.stream().filter(f -> f.getBoolean("open")).count();
            Lumi.reply(n == 0 ? "Tu n'as aucune amende à payer." : "Tu as " + n + (n > 1 ? " amendes" : " amende") + " à payer, pour " + argent(ClientEco.unpaidTotal()) + ". Ça se règle sur le site de l'ANTS.");
        });
        else if (c.matches(".*\\b(mon permis|points? (sur|de) (mon |le )?permis|combien (de|j ai de) points)\\b.*")) eco(() -> {
            int p = ClientEco.permit.getInt("points");
            Lumi.reply(ClientEco.permit.isEmpty() ? "Tu n'as pas le permis de conduire." : ClientEco.hasPermit() ? "Ton permis est valide, il te reste " + p + (p > 1 ? " points." : " point.") : "Ton permis n'est plus valide.");
        });
        else if (c.matches(".*\\b(mails?|e mails?|boite mail|courriels?)\\b.*")) eco(LumiCerveau::mails);
        else if (c.matches(".*\\b(offres? d emploi|offres? de travail|du travail|un travail|un metier|un emploi|qui recrute|on recrute)\\b.*")) {
            ClientJobs.request();
            attend(() -> ClientJobs.loaded, () -> {
                var l = ClientJobs.published();
                if (l.isEmpty()) {
                    Lumi.reply("Il n'y a pas d'offre d'emploi en ce moment.");
                    return;
                }
                StringBuilder b = new StringBuilder("Il y a " + l.size() + (l.size() > 1 ? " offres" : " offre") + " d'emploi : ");
                for (int i = 0; i < Math.min(3, l.size()); i++) b.append(i > 0 ? ", " : "").append(l.get(i).getString("name")).append(" (").append(ClientJobs.where(l.get(i)).replace(" · ", ", ")).append(")");
                Lumi.reply(b.append(l.size() > 3 ? "… " : ". ").append("Pour postuler, va sur MineTravail.").toString());
            });
        } else return false;
        return true;
    }

    private static void mails() {
        if (!ClientEco.logged()) {
            Lumi.reply("Connecte-toi d'abord à MineMail, dans Internet.");
            return;
        }
        int n = ClientEco.unread();
        if (n == 0) {
            Lumi.reply("Tu n'as pas de nouveau mail.");
            return;
        }
        StringBuilder b = new StringBuilder("Tu as " + n + (n > 1 ? " nouveaux mails. " : " nouveau mail. "));
        int k = 0;
        for (CompoundTag m : ClientEco.inbox) if (!m.getBoolean("read") && k++ < 3) b.append("De ").append(m.getString("from").replaceAll("@.*", "")).append(" : ").append(m.getString("subj")).append(". ");
        Lumi.reply(b.toString().strip());
    }

    private static String argent(long c) {
        long e = Math.abs(c) / 100, r = Math.abs(c) % 100;
        return (c < 0 ? "moins " : "") + e + (e > 1 ? " euros" : " euro") + (r > 0 ? " et " + r + (r > 1 ? " centimes" : " centime") : "");
    }

    private static void eco(Runnable r) {
        ClientEco.request();
        attend(() -> ClientEco.loaded, r);
    }

    /** Laisse arriver les données fraîches (0,4 s), 3 s au plus. */
    private static void attend(BooleanSupplier ok, Runnable r) {
        if (Lumi.needPhone()) return;
        if (!ClientPhone.internet()) {
            Lumi.reply("Je n'ai pas de réseau : connecte le téléphone au Wi-Fi ou active les données.");
            return;
        }
        pret = ok;
        suite = r;
        secours = () -> Lumi.reply("Le site ne répond pas, réessaie dans un instant.");
        des = System.currentTimeMillis() + 400;
        avant = des + 2600;
    }

    // ---------- Questions libres ----------

    /** « Comment… », « à quoi sert… » : réponse immédiate si un livre de la ville en parle clairement. */
    static boolean livre(String q) {
        if (!Lumi.plain(q).matches("^(comment|pourquoi|a quoi|qu est ce|c est quoi|explique|quand|que faire|quoi faire|que faut il|quel|quelle)\\b.*")) return false;
        var l = savoir().cherche(q, 1);
        if (l.isEmpty() || l.get(0).score() < .85 || Savoir.nombre(q) < 2) return false;
        repond(q, Savoir.extrait(q, l.get(0).passage().texte(), 230));
        return true;
    }

    /** Tout ce qu'aucune commande n'a reconnu. */
    static void question(String q) {
        if (q == null || q.strip().split("\\s+").length < 3) { // du bruit, ou un mot isolé : elle le montre sans parler
            Lumi.show("idle", q, "Je n'ai pas compris.");
            return;
        }
        var l = savoir().cherche(q, 3);
        StringBuilder b = new StringBuilder();
        for (var t : l) if (t.score() >= .35) b.append("- ").append(t.passage().titre()).append(" : ").append(t.passage().texte()).append('\n');
        Lumi.show("thinking", q, "…");
        demande(q, b.isEmpty() ? "" : "Livres de la ville :\n" + b, 14, () -> {
            if (!l.isEmpty() && l.get(0).score() >= .6) repond(q, Savoir.extrait(q, l.get(0).passage().texte(), 230));
            else Lumi.reply("Je ne sais pas. Pour que je cherche, dis : recherche sur Internet, puis ta question.");
        });
    }

    private static void demande(String q, String contexte, int secondes, Runnable sans) {
        question = q;
        CompoundTag t = new CompoundTag();
        t.putString("a", "lumi_ask");
        t.putInt("n", ++numero);
        t.putString("q", q);
        t.putString("c", contexte);
        t.putString("p", precedent);
        sansIA = sans;
        limite = System.currentTimeMillis() + secondes * 1000L;
        Net.toServer(t);
    }

    /** Réponse de l'IA du serveur ; vide : il n'y en a pas. */
    static void recu(CompoundTag t) {
        if (sansIA == null || t.getInt("n") != numero) return;
        String s = t.getString("t").strip();
        if (s.isEmpty()) limite = 0;
        else {
            sansIA = null;
            repond(question, s);
        }
    }

    private static void repond(String q, String r) {
        precedent = q + "\n" + r;
        Lumi.reply(r);
    }

    private static Savoir savoir() {
        if (savoir != null) return savoir;
        List<Savoir.Passage> l = new ArrayList<>();
        for (Sites.Entree e : Sites.TOUS) l.add(new Savoir.Passage("Site " + e.nom(), e.nom() + " : " + e.desc() + ". Adresse : " + e.hote() + "."));
        Minecraft.getInstance().getResourceManager().listResources("formations", r -> r.getNamespace().equals("multimedia") && r.getPath().endsWith(".txt")).forEach((id, r) -> {
            try (var in = r.open()) {
                l.addAll(Savoir.livre(new String(in.readAllBytes(), StandardCharsets.UTF_8)));
            } catch (java.io.IOException e) {
                MinePhone.LOGGER.warn("Lumi : livre {} illisible", id);
            }
        });
        return savoir = new Savoir(l);
    }
}

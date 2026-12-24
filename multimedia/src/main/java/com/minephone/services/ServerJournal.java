package com.minephone.services;

import com.minephone.api.BusinessApi;
import com.minephone.compat.Names;
import com.minephone.network.Net;
import com.minephone.server.PhoneData;
import com.minephone.server.ServerBusiness;
import com.minephone.server.ServerJobs;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.server.level.ServerPlayer;

import java.text.Normalizer;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

/** Journal local : articles écrits par les journalistes de la ville et les entreprises de presse, lus par tous. Données : PhoneData.eco.presse. */
public final class ServerJournal {
    private ServerJournal() {}

    private static final int MAX = 60;
    private static final long ATTENTE = 5 * 60_000L;
    private static final Map<UUID, Long> DERNIER = new HashMap<>();

    private static boolean presse(String s, String mots) {
        return Normalizer.normalize(s, Normalizer.Form.NFD).replaceAll("\\p{M}", "").toLowerCase(Locale.ROOT).matches("(?s).*(" + mots + ").*");
    }

    /** Nom du journal pour lequel ce joueur peut écrire, ou "". */
    private static String journal(ServerPlayer p) {
        for (BusinessApi.Business b : BusinessApi.businessesOf(p.server, p.getUUID())) if (presse(b.activity() + " " + b.name(), "\\bjourna|\\bpresse\\b|\\bmedia|\\bgazette")) return b.name();
        String biz = ServerJobs.entreprise(p.server, p.getUUID());
        if (!presse(ServerJobs.metier(p.server, p.getUUID()), "\\bjournalis|\\bredact|\\breporter")) return ServerBusiness.canModerate(p) ? "La Gazette" : "";
        return biz.isEmpty() ? "La Gazette" : BusinessApi.name(p.server, biz);
    }

    public static void handle(ServerPlayer p, CompoundTag t) {
        ListTag l = Services.liste(Services.root(p.server, "presse"), "l");
        switch (t.getString("a")) {
            case "presse_publie" -> {
                String journal = journal(p), titre = Services.clip(t.getString("titre").replace('\n', ' '), 80), texte = Services.clip(t.getString("texte"), 1500);
                if (journal.isEmpty()) return;
                long now = System.currentTimeMillis();
                if (titre.length() < 4 || texte.length() < 20) {
                    Services.dit(p, "journal", "Il faut un titre et un vrai texte");
                    return;
                }
                if (now - DERNIER.getOrDefault(p.getUUID(), 0L) < ATTENTE) {
                    Services.dit(p, "journal", "Un article toutes les 5 minutes au plus");
                    return;
                }
                DERNIER.put(p.getUUID(), now);
                CompoundTag c = new CompoundTag();
                c.putLong("id", PhoneData.get(p.server).id());
                c.putLong("ts", now);
                c.putString("titre", titre);
                c.putString("texte", texte);
                c.putString("journal", journal);
                c.putUUID("auteur", p.getUUID());
                c.putString("nom", Names.of(p));
                c.putString("date", fr.lapapeterie.temps.WorldCalendar.today(p.server.overworld()).full());
                l.add(c);
                while (l.size() > MAX) l.remove(0);
                for (ServerPlayer o : p.server.getPlayerList().getPlayers()) if (o != p) Services.dit(o, "journal", journal + " : " + titre);
            }
            case "presse_retire" -> l.removeIf(x -> ((CompoundTag) x).getLong("id") == t.getLong("article")
                    && (((CompoundTag) x).getUUID("auteur").equals(p.getUUID()) || ServerBusiness.canModerate(p)));
            default -> {
                envoie(p, l);
                return;
            }
        }
        PhoneData.get(p.server).setDirty();
        for (ServerPlayer o : p.server.getPlayerList().getPlayers()) envoie(o, l);
    }

    private static void envoie(ServerPlayer p, ListTag l) {
        CompoundTag t = new CompoundTag();
        t.putString("a", "presse");
        t.putString("journal", journal(p));
        ListTag out = new ListTag();
        for (var x : l) {
            CompoundTag c = (CompoundTag) x.copy();
            c.putBoolean("retire", c.getUUID("auteur").equals(p.getUUID()) || ServerBusiness.canModerate(p));
            c.remove("auteur");
            out.add(c);
        }
        t.put("l", out);
        Net.toPlayer(p, t);
    }
}

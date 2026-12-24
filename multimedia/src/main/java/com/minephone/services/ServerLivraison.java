package com.minephone.services;

import com.minephone.api.Economy;
import com.minephone.compat.Names;
import com.minephone.immo.Logements;
import com.minephone.network.Net;
import com.minephone.server.PhoneData;
import com.minephone.server.ServerEco;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

import java.util.LinkedHashSet;
import java.util.Set;
import java.util.UUID;

/**
 * Livraison entre joueurs : l'expéditeur confie ce qu'il tient et paie d'avance ; un livreur vient le chercher, puis le remet en main propre
 * ou au logement du destinataire (boîte aux lettres, sinon à retirer sur place). L'objet reste dans la sauvegarde du monde, jamais dans les
 * poches du livreur : il ne peut être ni perdu ni volé. Données : PhoneData.eco.livraisons.
 */
public final class ServerLivraison {
    private ServerLivraison() {}

    private static final int ATTENTE = 0, PRISE = 1, A_RETIRER = 2;
    private static final long REPRISE = 30 * 60_000L;

    private static ListTag liste(MinecraftServer s) {
        return Services.liste(Services.root(s, "livraisons"), "l");
    }

    private static void rend(ServerPlayer p, CompoundTag c) {
        p.getInventory().placeItemBackInInventory(ItemStack.of(c.getCompound("objet")));
    }

    public static void handle(ServerPlayer p, CompoundTag t) {
        MinecraftServer s = p.server;
        UUID moi = p.getUUID();
        ListTag l = liste(s);
        if (t.getString("a").equals("liv_envoie")) envoi(p, t, l);
        CompoundTag c = null;
        for (Tag x : l) if (((CompoundTag) x).getLong("id") == t.getLong("colis")) c = (CompoundTag) x;
        if (c != null) {
            UUID exp = c.getUUID("exp"), dest = c.getUUID("dest"), livreur = c.contains("livreur") ? c.getUUID("livreur") : null;
            int statut = c.getInt("statut");
            switch (t.getString("a")) {
                case "liv_prend" -> {
                    if (statut != ATTENTE || moi.equals(exp) || moi.equals(dest)) break;
                    if (!Services.ici(p, c, 10)) {
                        Services.dit(p, "livraison", "Va d'abord chercher le colis sur place");
                        break;
                    }
                    c.putInt("statut", PRISE);
                    c.putUUID("livreur", moi);
                    c.putLong("ts", System.currentTimeMillis());
                    Services.dit(p, "livraison", "Colis pris en charge pour " + c.getString("destNom"));
                    Services.dit(s, exp, "livraison", Names.of(p) + " a pris ton colis");
                    Services.dit(s, dest, "livraison", "Un colis de " + c.getString("expNom") + " arrive");
                }
                case "liv_livre" -> {
                    if (statut != PRISE || !moi.equals(livreur)) break;
                    ServerPlayer d = s.getPlayerList().getPlayer(dest);
                    CompoundTag chez = Logements.entreeDe(s, dest);
                    boolean main = d != null && d.isAlive() && d.level() == p.level() && d.distanceToSqr(p) <= 64;
                    if (main) rend(d, c);
                    else if (chez == null || !Services.ici(p, chez, 12)) {
                        Services.dit(p, "livraison", "Va jusqu'au destinataire ou à son logement");
                        break;
                    }
                    boolean boite = !main && Logements.depose(s, chez, ItemStack.of(c.getCompound("objet")));
                    long prix = c.getLong("prix");
                    c.putLong("prix", 0); // payé une seule fois, même si le colis attend d'être retiré
                    Services.paie(s, moi, prix, "livraison", "Livraison - " + c.getString("destNom"));
                    Services.dit(p, "livraison", "Livré : " + ServerEco.money(prix));
                    Services.dit(s, exp, "livraison", "Ton colis pour " + c.getString("destNom") + " est livré");
                    Services.dit(d, "livraison", main ? "Colis reçu de " + c.getString("expNom") : boite ? "Colis déposé dans ta boîte aux lettres" : "Un colis t'attend chez toi : retire-le dans l'appli Livraison");
                    if (main || boite) l.remove(c);
                    else c.putInt("statut", A_RETIRER);
                }
                case "liv_retire" -> {
                    if (statut != A_RETIRER || !moi.equals(dest)) break;
                    CompoundTag chez = Logements.entreeDe(s, dest);
                    if (chez != null && !Services.ici(p, chez, 24)) {
                        Services.dit(p, "livraison", "Ton colis t'attend chez toi");
                        break;
                    }
                    l.remove(c);
                    rend(p, c);
                }
                case "liv_annule" -> {
                    if (!moi.equals(exp) || statut == A_RETIRER) break;
                    if (statut == PRISE && System.currentTimeMillis() - c.getLong("ts") < REPRISE) {
                        Services.dit(p, "livraison", "Le livreur a 30 minutes pour livrer");
                        break;
                    }
                    l.remove(c);
                    rend(p, c);
                    if (c.getLong("prix") > 0) Economy.deposit(s, moi, c.getLong("prix"), "Livraison annulée");
                    if (livreur != null) Services.dit(s, livreur, "livraison", "Livraison annulée par l'expéditeur");
                }
                default -> {}
            }
        }
        PhoneData.get(s).setDirty();
        if (t.getString("a").equals("liv_sync")) envoie(p);
        else for (ServerPlayer o : s.getPlayerList().getPlayers()) envoie(o);
    }

    private static void envoi(ServerPlayer p, CompoundTag t, ListTag l) {
        ItemStack m = p.getMainHandItem();
        long prix = t.getLong("prix");
        UUID dest = t.hasUUID("dest") ? t.getUUID("dest") : null;
        if (dest == null || dest.equals(p.getUUID()) || !gens(p).contains(dest)) return;
        if (m.isEmpty()) {
            Services.dit(p, "livraison", "Tiens en main ce que tu veux envoyer");
            return;
        }
        if (prix < Tarifs.LIVRAISON_MIN || prix > Tarifs.LIVRAISON_MAX) {
            Services.dit(p, "livraison", "Prix de la course : de 1 € à 1 000 €");
            return;
        }
        if (l.stream().filter(x -> ((CompoundTag) x).getUUID("exp").equals(p.getUUID())).count() >= 5) {
            Services.dit(p, "livraison", "Cinq colis à la fois au plus");
            return;
        }
        if (!Economy.withdraw(p.server, p.getUUID(), prix, "Livraison")) {
            Services.dit(p, "livraison", "Solde insuffisant : " + ServerEco.money(prix));
            return;
        }
        CompoundTag c = new CompoundTag();
        c.putLong("id", PhoneData.get(p.server).id());
        c.putUUID("exp", p.getUUID());
        c.putString("expNom", Names.of(p));
        c.putUUID("dest", dest);
        c.putString("destNom", ServerEco.name(p.server, dest));
        c.put("objet", m.save(new CompoundTag()));
        c.putString("quoi", m.getCount() + " × " + m.getHoverName().getString());
        c.putLong("prix", prix);
        c.putInt("statut", ATTENTE);
        c.putLong("ts", System.currentTimeMillis());
        Services.place(c, p);
        l.add(c);
        p.getInventory().setItem(p.getInventory().selected, ItemStack.EMPTY);
        Services.dit(p, "livraison", "Colis enregistré : un livreur viendra le chercher ici");
        for (ServerPlayer o : p.server.getPlayerList().getPlayers())
            if (o != p && !o.getUUID().equals(dest)) Services.dit(o, "livraison", "Course à prendre : " + ServerEco.money(prix) + " pour " + c.getString("destNom"));
    }

    /** Destinataires possibles : joueurs connectés, et ceux qui ont un logement. */
    private static Set<UUID> gens(ServerPlayer p) {
        Set<UUID> s = new LinkedHashSet<>();
        for (ServerPlayer o : p.server.getPlayerList().getPlayers()) s.add(o.getUUID());
        s.addAll(Logements.habitants(p.server));
        s.remove(p.getUUID());
        return s;
    }

    public static void envoie(ServerPlayer p) {
        MinecraftServer s = p.server;
        CompoundTag t = new CompoundTag();
        t.putString("a", "livraison");
        ListTag out = new ListTag(), g = new ListTag();
        for (Tag x : liste(s)) {
            CompoundTag c = (CompoundTag) x;
            boolean exp = c.getUUID("exp").equals(p.getUUID()), dest = c.getUUID("dest").equals(p.getUUID()), liv = c.contains("livreur") && c.getUUID("livreur").equals(p.getUUID());
            int st = c.getInt("statut");
            if (!exp && !dest && !liv && st != ATTENTE || liv && !exp && !dest && st == A_RETIRER) continue;
            CompoundTag o = new CompoundTag();
            for (String k : new String[]{"id", "expNom", "destNom", "prix", "statut", "ts", "dim", "x", "y", "z"}) o.put(k, c.get(k).copy());
            if (exp || dest) o.putString("quoi", c.getString("quoi")); // le livreur ne sait pas ce qu'il transporte
            o.putBoolean("exp", exp);
            o.putBoolean("dest", dest);
            o.putBoolean("liv", liv);
            CompoundTag chez = liv ? Logements.entreeDe(s, c.getUUID("dest")) : null;
            if (chez != null) o.put("chez", chez);
            out.add(o);
        }
        for (UUID u : gens(p)) {
            CompoundTag o = new CompoundTag();
            o.putUUID("id", u);
            o.putString("nom", ServerEco.name(s, u));
            g.add(o);
        }
        t.put("l", out);
        t.put("gens", g);
        Net.toPlayer(p, t);
    }
}

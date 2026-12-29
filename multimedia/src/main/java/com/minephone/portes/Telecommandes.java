package com.minephone.portes;

import com.minephone.immo.Logements;
import com.minephone.server.PhoneData;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import com.minephone.reg.RegistryObject;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Télécommandes, côté serveur. Chaque porte associée a un code (PhoneData.eco.portes : « dimension|position ») que la télécommande doit
 * connaître : en changer (porte oubliée, serrures changées, nouvel occupant) rend toutes les anciennes télécommandes inutiles.
 */
public final class Telecommandes {
    private Telecommandes() {}

    public static final int MAX = 8, PORTEE = 64;
    public static final RegistryObject<Item> ITEM = com.minephone.MinePhone.ITEMS.register("telecommande", () -> new TelecommandeItem(new Item.Properties().stacksTo(1)));
    private static final Map<UUID, Long> DERNIER = new HashMap<>();

    public static void init() {
        fr.lapapeterie.qualityoflife.Onglet.ajoute(out -> out.accept(ITEM.get()));
    }

    private static CompoundTag codes(MinecraftServer s) {
        CompoundTag e = PhoneData.get(s).eco;
        if (!e.contains("portes")) e.put("portes", new CompoundTag());
        return e.getCompound("portes");
    }

    private static String cle(String dim, long pos) { return dim + "|" + pos; }

    private static void dit(ServerPlayer p, String s) { p.displayClientMessage(Component.literal(s), true); }

    /** Habitant du logement, porteur de la clé, ou administrateur. */
    public static boolean droit(ServerPlayer p, BlockPos porte) {
        return p.hasPermissions(2) || Logements.habite(p, porte) || Portes.cle(p, p.level(), porte);
    }

    static void associe(ServerPlayer p, ItemStack s, BlockPos touche) {
        BlockPos m = Portes.maitre(p.level(), touche);
        if (m == null) return;
        if (!droit(p, m)) {
            dit(p, "Il faut habiter ici ou avoir la clé de cette porte");
            return;
        }
        String dim = p.level().dimension().location().toString();
        ListTag l = TelecommandeItem.portes(s);
        CompoundTag codes = codes(p.server);
        String k = cle(dim, m.asLong());
        for (int i = 0; i < l.size(); i++) {
            CompoundTag c = l.getCompound(i);
            if (!cle(c.getString("dim"), c.getLong("p")).equals(k)) continue;
            if (codes.getLong(k) == c.getLong("c") && c.getLong("c") != 0) {
                s.getOrCreateTag().putInt("choix", i);
                dit(p, c.getString("n") + " est déjà associée : c'est maintenant elle que le bouton ouvre");
                return;
            }
            l.remove(i--); // code périmé
        }
        if (l.size() >= MAX) {
            dit(p, "La télécommande connaît déjà " + MAX + " portes : retires-en une");
            return;
        }
        if (!codes.contains(k)) {
            codes.putLong(k, ThreadLocalRandom.current().nextLong(1, Long.MAX_VALUE));
            PhoneData.get(p.server).setDirty();
        }
        CompoundTag c = new CompoundTag();
        c.putString("dim", dim);
        c.putLong("p", m.asLong());
        c.putLong("c", codes.getLong(k));
        String lieu = Logements.nomDe(p.serverLevel(), m), nom = Portes.genre(p.level(), m) + (lieu.isEmpty() ? "" : " · " + lieu);
        c.putString("n", nom.length() > 32 ? nom.substring(0, 32) : nom);
        l.add(c);
        s.getOrCreateTag().put("portes", l);
        s.getOrCreateTag().putInt("choix", l.size() - 1);
        p.level().playSound(null, p.blockPosition(), SoundEvents.NOTE_BLOCK_BIT.value(), SoundSource.PLAYERS, .5f, 1.8f);
        dit(p, c.getString("n") + " : associée (" + l.size() + " / " + MAX + ")");
    }

    /** Raison pour laquelle la porte {@code c} ne répond pas, ou null. */
    private static String refus(ServerPlayer p, CompoundTag c) {
        BlockPos m = BlockPos.of(c.getLong("p"));
        ServerLevel w = p.serverLevel();
        if (!w.dimension().location().toString().equals(c.getString("dim")) || m.distSqr(p.blockPosition()) > PORTEE * PORTEE || !w.isLoaded(m)) return "hors de portée";
        long code = codes(p.server).getLong(cle(c.getString("dim"), c.getLong("p")));
        if (code == 0 || code != c.getLong("c")) return "cette télécommande n'est plus reconnue";
        return Portes.maitre(w, m) == null ? "porte introuvable" : null;
    }

    private static boolean tropVite(ServerPlayer p) {
        long now = p.level().getGameTime(), d = DERNIER.getOrDefault(p.getUUID(), Long.MIN_VALUE / 2);
        if (now >= d && now - d < 8) return true;
        DERNIER.put(p.getUUID(), now);
        return false;
    }

    static void appuie(ServerPlayer p, ItemStack s, int i) {
        ListTag l = TelecommandeItem.portes(s);
        if (l.isEmpty()) {
            dit(p, "Aucune porte : accroupis-toi et clique sur une porte pour l'associer");
            return;
        }
        if (i < 0 || i >= l.size() || tropVite(p)) return;
        CompoundTag c = l.getCompound(i);
        String non = refus(p, c);
        p.level().playSound(null, p.blockPosition(), SoundEvents.STONE_BUTTON_CLICK_ON, SoundSource.PLAYERS, .35f, 1.7f);
        dit(p, c.getString("n") + " : " + (non != null ? non : Portes.bascule(p.level(), BlockPos.of(c.getLong("p"))) ? "s'ouvre" : "se ferme"));
    }

    /** Touche du clavier, pratique au volant : la porte associée la plus proche, avec n'importe quelle télécommande sur soi. */
    private static void touche(ServerPlayer p) {
        CompoundTag mieux = null;
        double min = Double.MAX_VALUE;
        boolean une = false;
        for (int i = 0; i < p.getInventory().getContainerSize(); i++) {
            ItemStack s = p.getInventory().getItem(i);
            if (!(s.getItem() instanceof TelecommandeItem)) continue;
            une = true;
            for (var x : TelecommandeItem.portes(s)) {
                CompoundTag c = (CompoundTag) x;
                double d = BlockPos.of(c.getLong("p")).distSqr(p.blockPosition());
                if (d < min && refus(p, c) == null) {
                    min = d;
                    mieux = c;
                }
            }
        }
        if (mieux == null) dit(p, une ? "Aucune de tes portes n'est à portée" : "Tu n'as pas de télécommande sur toi");
        else if (!tropVite(p)) {
            p.level().playSound(null, p.blockPosition(), SoundEvents.STONE_BUTTON_CLICK_ON, SoundSource.PLAYERS, .35f, 1.7f);
            dit(p, mieux.getString("n") + (Portes.bascule(p.level(), BlockPos.of(mieux.getLong("p"))) ? " : s'ouvre" : " : se ferme"));
        }
    }

    public static void handle(ServerPlayer p, CompoundTag t) {
        String a = t.getString("a");
        if (a.equals("porte_touche")) {
            touche(p);
            return;
        }
        ItemStack s = TelecommandeItem.tenue(p);
        ListTag l = TelecommandeItem.portes(s);
        int i = t.getInt("i");
        if (s.isEmpty() || i < 0 || i >= l.size()) return;
        CompoundTag c = l.getCompound(i);
        switch (a) {
            case "porte_ouvre" -> appuie(p, s, i);
            case "porte_choix" -> s.getTag().putInt("choix", i);
            case "porte_nom" -> {
                String n = t.getString("nom").replaceAll("[\\p{Cntrl}§]", " ").trim();
                if (!n.isEmpty()) c.putString("n", n.length() > 32 ? n.substring(0, 32) : n);
            }
            case "porte_retire" -> l.remove(i);
            case "porte_oublie" -> { // toutes les télécommandes de cette porte
                String k = cle(c.getString("dim"), c.getLong("p"));
                if (!p.level().dimension().location().toString().equals(c.getString("dim")) || !droit(p, BlockPos.of(c.getLong("p")))) {
                    dit(p, "Il faut habiter là ou avoir la clé de cette porte");
                    return;
                }
                if (codes(p.server).getLong(k) == c.getLong("c")) {
                    codes(p.server).remove(k);
                    PhoneData.get(p.server).setDirty();
                }
                dit(p, c.getString("n") + " : toutes ses télécommandes sont oubliées");
                l.remove(i);
            }
            default -> {}
        }
        if (l.isEmpty()) s.setTag(null);
    }

    /** Serrures changées ou nouvel occupant : les télécommandes des portes du logement ne servent plus. */
    public static void oublie(MinecraftServer s, String dim, Logements.Zone z) {
        CompoundTag codes = codes(s);
        for (String k : java.util.List.copyOf(codes.getAllKeys())) {
            int x = k.lastIndexOf('|');
            if (k.substring(0, x).equals(dim) && z.distance(BlockPos.of(Long.parseLong(k.substring(x + 1)))) <= Logements.BOITE) codes.remove(k);
        }
        PhoneData.get(s).setDirty();
    }
}

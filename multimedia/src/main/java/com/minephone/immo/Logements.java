package com.minephone.immo;

import com.minephone.api.BusinessApi;
import com.minephone.api.Economy;
import com.minephone.immo.compat.Colonies;
import com.minephone.immo.compat.Regions;
import com.minephone.immo.compat.Serrures;
import com.minephone.network.Net;
import com.minephone.server.PhoneData;
import com.minephone.server.ServerBusiness;
import com.minephone.server.ServerEco;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;
import java.util.function.Predicate;

/**
 * Logements : vente, location au loyer, colocataires, serrures, courrier. Données dans PhoneData.eco.immo :
 * { list: [logement…], day: dernier jour traité }. Un logement : id, nom, desc, dim, ax…bz (zone), px py pz (entrée),
 * proprio (uuid, "" = la ville), agence (entreprise), prix et loyer (centimes, 0 = non), locataire, colocs, caution,
 * jours (présents depuis le dernier loyer), vu, retard, preavis, serrure.
 */
public final class Logements {
    private Logements() {}

    /** Coins opposés, le plus petit d'abord. */
    public record Zone(BlockPos a, BlockPos b) {
        public static Zone de(BlockPos p, BlockPos q) {
            return new Zone(new BlockPos(Math.min(p.getX(), q.getX()), Math.min(p.getY(), q.getY()), Math.min(p.getZ(), q.getZ())),
                    new BlockPos(Math.max(p.getX(), q.getX()), Math.max(p.getY(), q.getY()), Math.max(p.getZ(), q.getZ())));
        }

        boolean touche(Zone o) {
            return a.getX() <= o.b.getX() && b.getX() >= o.a.getX() && a.getY() <= o.b.getY() && b.getY() >= o.a.getY() && a.getZ() <= o.b.getZ() && b.getZ() >= o.a.getZ();
        }

        /** Carré de la distance à la zone, 0 dedans. */
        public double distance(BlockPos p) {
            double x = Math.max(0, Math.max(a.getX() - p.getX(), p.getX() - b.getX())), y = Math.max(0, Math.max(a.getY() - p.getY(), p.getY() - b.getY())),
                    z = Math.max(0, Math.max(a.getZ() - p.getZ(), p.getZ() - b.getZ()));
            return x * x + y * y + z * z;
        }
    }

    public static final int COTE = 96;
    /** Sonnette et panneau peuvent être un peu en dehors de la zone ; la boîte aux lettres, à peine, sinon on prendrait celle du voisin. */
    static final double MARGE = 8 * 8;
    public static final double BOITE = 2 * 2;
    private static final double SUR_PLACE = 48 * 48;
    private static final boolean REGIONS = com.minephone.Plat.loaded("lapapeterie_worldguard"), PORTES = com.minephone.Plat.loaded("malisisdoors");

    /** Côté client : boîtes aux lettres où je ne peux que déposer ; posé par ClientImmo. */
    public static Predicate<BlockPos> visiteurClient = p -> false;

    // ------------------------------------------------ données

    private static CompoundTag root(PhoneData d) {
        if (!d.eco.contains("immo")) d.eco.put("immo", new CompoundTag());
        CompoundTag r = d.eco.getCompound("immo");
        if (!r.contains("list")) r.put("list", new ListTag());
        return r;
    }

    static List<CompoundTag> liste(MinecraftServer s) {
        List<CompoundTag> l = new ArrayList<>();
        for (Tag t : root(PhoneData.get(s)).getList("list", Tag.TAG_COMPOUND)) l.add((CompoundTag) t);
        return l;
    }

    static CompoundTag trouve(MinecraftServer s, long id) {
        for (CompoundTag l : liste(s)) if (l.getLong("id") == id) return l;
        return null;
    }

    public static Zone zone(CompoundTag l) {
        return new Zone(new BlockPos(l.getInt("ax"), l.getInt("ay"), l.getInt("az")), new BlockPos(l.getInt("bx"), l.getInt("by"), l.getInt("bz")));
    }

    private static BlockPos entree(CompoundTag l) {
        return new BlockPos(l.getInt("px"), l.getInt("py"), l.getInt("pz"));
    }

    static ServerLevel monde(MinecraftServer s, CompoundTag l) {
        return s.getLevel(ResourceKey.create(Registries.DIMENSION, new ResourceLocation(l.getString("dim"))));
    }

    private static UUID uuid(CompoundTag l, String k) {
        return l.getString(k).isEmpty() ? null : UUID.fromString(l.getString(k));
    }

    static Set<UUID> occupants(CompoundTag l) {
        Set<UUID> s = new LinkedHashSet<>();
        UUID chef = chef(l);
        if (chef == null) return s;
        s.add(chef);
        for (Tag t : l.getList("colocs", Tag.TAG_STRING)) s.add(UUID.fromString(t.getAsString()));
        return s;
    }

    /** Celui qui habite là : le locataire, sinon le propriétaire tant qu'il ne propose pas son bien. */
    static UUID chef(CompoundTag l) {
        UUID loc = uuid(l, "locataire");
        return loc != null ? loc : l.getLong("prix") > 0 || l.getLong("loyer") > 0 ? null : uuid(l, "proprio");
    }

    /** Propriétaire, ou mairie et administrateurs pour les biens de la ville. */
    private static boolean gere(ServerPlayer p, CompoundTag l) {
        return p.getUUID().equals(uuid(l, "proprio")) || p.hasPermissions(2) || l.getString("proprio").isEmpty() && ServerBusiness.canModerate(p);
    }

    /** Seuls la mairie et celui qui l'a enregistré, s'il l'a encore, suppriment un logement : un acheteur perdrait sa maison sans pouvoir la refaire. */
    private static boolean retirable(ServerPlayer p, CompoundTag l) {
        return ServerBusiness.canModerate(p) || p.getUUID().equals(uuid(l, "proprio")) && p.getUUID().equals(uuid(l, "createur"));
    }

    /** Logement dont fait partie un bloc : dedans, sinon le plus proche dans la marge (carré de la distance). */
    static CompoundTag autour(ServerLevel w, BlockPos p, double marge) {
        CompoundTag r = null;
        double min = marge + 1;
        String dim = w.dimension().location().toString();
        for (CompoundTag l : liste(w.getServer())) {
            double d = l.getString("dim").equals(dim) ? zone(l).distance(p) : 1e9;
            if (d < min) {
                min = d;
                r = l;
            }
        }
        return r;
    }

    /** Boîte aux lettres de quelqu'un d'autre : on y dépose, on ne l'ouvre pas. */
    public static boolean visiteur(Player p, BlockPos pos) {
        if (!(p instanceof ServerPlayer s)) return visiteurClient.test(pos);
        CompoundTag l = autour(s.serverLevel(), pos, BOITE);
        return l != null && !occupants(l).isEmpty() && !occupants(l).contains(p.getUUID());
    }

    /** Vrai si ce joueur habite le logement dont ce bloc fait partie. */
    public static boolean habite(ServerPlayer p, BlockPos pos) {
        CompoundTag l = autour(p.serverLevel(), pos, BOITE);
        return l != null && occupants(l).contains(p.getUUID());
    }

    /** Nom du logement dont ce bloc fait partie, "" sinon. */
    public static String nomDe(ServerLevel w, BlockPos pos) {
        CompoundTag l = autour(w, pos, BOITE);
        return l == null ? "" : l.getString("nom");
    }

    /** Entreprise d'immobilier acceptée, d'après son activité. */
    private static boolean agence(BusinessApi.Business b) {
        return b != null && Normalizer.normalize(b.activity() + " " + b.name(), Normalizer.Form.NFD).replaceAll("\\p{M}", "").toLowerCase(Locale.ROOT).contains("immobili");
    }

    // ------------------------------------------------ livraisons

    /** Entrée du logement où habite ce joueur ({ dim, x, y, z }), ou null. */
    public static CompoundTag entreeDe(MinecraftServer s, UUID u) {
        for (CompoundTag l : liste(s)) {
            if (!occupants(l).contains(u)) continue;
            CompoundTag t = new CompoundTag();
            t.putString("dim", l.getString("dim"));
            t.putInt("x", l.getInt("px"));
            t.putInt("y", l.getInt("py"));
            t.putInt("z", l.getInt("pz"));
            t.putLong("logement", l.getLong("id"));
            return t;
        }
        return null;
    }

    public static Set<UUID> habitants(MinecraftServer s) {
        Set<UUID> r = new LinkedHashSet<>();
        for (CompoundTag l : liste(s)) r.addAll(occupants(l));
        return r;
    }

    /** Glisse un objet dans la boîte aux lettres du logement ; false s'il n'y en a pas ou si elle est pleine. */
    public static boolean depose(MinecraftServer s, CompoundTag entree, ItemStack objet) {
        CompoundTag l = trouve(s, entree.getLong("logement"));
        ServerLevel w = l == null ? null : monde(s, l);
        if (w == null) return false;
        Zone z = zone(l);
        for (int cx = z.a().getX() - 2 >> 4; cx <= z.b().getX() + 2 >> 4; cx++) for (int cz = z.a().getZ() - 2 >> 4; cz <= z.b().getZ() + 2 >> 4; cz++)
            for (var e : List.copyOf(w.getChunk(cx, cz).getBlockEntities().values())) {
                if (!(e.getBlockState().getBlock() instanceof fr.lapapeterie.mobilier.MeubleBlock b) || !b.def.id.equals("boite_lettres")
                        || !(e instanceof Container c) || z.distance(e.getBlockPos()) > BOITE) continue;
                for (int i = 0; i < c.getContainerSize(); i++) if (c.getItem(i).isEmpty()) {
                    c.setItem(i, objet);
                    c.setChanged();
                    return true;
                }
            }
        return false;
    }

    // ------------------------------------------------ messages

    private static void dit(ServerPlayer p, String s) {
        if (p == null) return;
        CompoundTag t = new CompoundTag();
        t.putString("a", "eco_msg");
        t.putString("app", "immobilier");
        t.putString("text", s);
        Net.toPlayer(p, t);
    }

    private static void dit(MinecraftServer s, UUID id, String texte) {
        if (id != null) dit(s.getPlayerList().getPlayer(id), texte);
    }

    private static String clip(String s, int n) {
        s = s.replaceAll("[\\p{Cntrl}§]", " ").trim();
        return s.length() > n ? s.substring(0, n) : s;
    }

    // ------------------------------------------------ clés et protection

    private static void protege(MinecraftServer s, CompoundTag l) {
        ServerLevel w = monde(s, l);
        Set<UUID> membres = occupants(l);
        boolean libre = membres.isEmpty();
        if (libre && uuid(l, "proprio") != null) membres.add(uuid(l, "proprio")); // il prépare son logement et garde ses affaires
        if (REGIONS && w != null) Regions.pose(w, l.getLong("id"), zone(l), membres, libre, membres.isEmpty());
    }

    /** Nouvelles serrures pour l'occupant ; le logement libre n'en a plus, pour les visites. */
    private static int serrures(MinecraftServer s, CompoundTag l) {
        boolean habite = chef(l) != null;
        l.putString("serrure", habite ? UUID.randomUUID().toString() : "");
        ServerLevel w = monde(s, l);
        com.minephone.portes.Telecommandes.oublie(s, l.getString("dim"), zone(l));
        return PORTES && w != null ? Serrures.change(w, zone(l), habite ? l.getString("serrure") : null) : 0;
    }

    private static void cle(ServerPlayer p, CompoundTag l) {
        if (PORTES && !l.getString("serrure").isEmpty()) Serrures.cle(p, l.getString("serrure"), entree(l), l.getString("nom"));
    }

    /** Un nouvel occupant s'installe : anciens colocataires, serrures et clés. */
    private static void installe(ServerPlayer p, CompoundTag l) {
        l.put("colocs", new ListTag());
        serrures(p.server, l);
        cle(p, l);
        protege(p.server, l);
    }

    private static void libere(MinecraftServer s, CompoundTag l, String texte) {
        UUID loc = uuid(l, "locataire"), pro = uuid(l, "proprio");
        long caution = l.getLong("caution");
        UUID pour = l.getInt("retard") > 0 ? pro : loc;
        if (caution > 0 && pour != null) Economy.deposit(s, pour, caution, "Caution - " + l.getString("nom"));
        dit(s, loc, l.getString("nom") + " : " + texte + (caution > 0 && pour == loc ? ", caution rendue" : ""));
        dit(s, pro, l.getString("nom") + " : " + texte + (caution > 0 && pour == pro && pro != null ? ", caution gardée" : ""));
        l.putString("locataire", "");
        l.put("colocs", new ListTag());
        for (String k : new String[]{"caution", "jours", "vu", "retard", "preavis"}) l.remove(k);
        serrures(s, l);
        protege(s, l);
    }

    // ------------------------------------------------ loyers

    public static void tick(MinecraftServer s) {
        if (s.getTickCount() % 20 != 7) return;
        PhoneData d = PhoneData.get(s);
        CompoundTag r = root(d);
        long jour = s.overworld().getDayTime() / 24000;
        boolean nouveau = r.contains("day") && jour > r.getLong("day");
        if (!r.contains("day") || jour != r.getLong("day")) {
            r.putLong("day", jour);
            d.setDirty();
        }
        boolean change = false;
        for (CompoundTag l : liste(s)) {
            if (uuid(l, "locataire") == null) continue;
            if (!l.getBoolean("vu") && occupants(l).stream().anyMatch(u -> s.getPlayerList().getPlayer(u) != null)) {
                l.putBoolean("vu", true);
                d.setDirty();
            }
            if (nouveau) {
                jour(s, l);
                change = true;
            }
        }
        if (change) {
            d.setDirty();
            envoie(s);
        }
    }

    private static void jour(MinecraftServer s, CompoundTag l) {
        String nom = l.getString("nom");
        UUID loc = uuid(l, "locataire"), pro = uuid(l, "proprio");
        if (l.contains("preavis")) {
            int p = l.getInt("preavis") - 1;
            l.putInt("preavis", p);
            if (p <= 0) {
                libere(s, l, "le bail est terminé");
                return;
            }
        }
        if (l.getBoolean("vu")) l.putInt("jours", l.getInt("jours") + 1);
        l.remove("vu");
        if (!Bail.echeance(l.getInt("jours"))) return;
        long loyer = l.getLong("bail");
        if (Economy.withdraw(s, loc, loyer, "Loyer - " + nom)) {
            encaisse(s, l, loyer, "Loyer - " + nom);
            l.putInt("jours", 0);
            l.remove("retard");
            dit(s, loc, "Loyer payé : " + ServerEco.money(loyer) + " (" + nom + ")");
            dit(s, pro, "Loyer reçu : " + nom);
        } else {
            l.putInt("retard", l.getInt("retard") + 1);
            dit(s, loc, "Loyer impayé : il te faut " + ServerEco.money(loyer) + " pour " + nom);
            dit(s, pro, nom + " : loyer impayé depuis " + l.getInt("retard") + " jour(s)");
        }
    }

    /** Verse au propriétaire, moins la part de son agence. Un bien de la ville ne crédite personne : l'argent sort du jeu. */
    private static void encaisse(MinecraftServer s, CompoundTag l, long somme, String label) {
        String ag = l.getString("agence");
        long part = Bail.commission(somme);
        if (part > 0 && agence(BusinessApi.get(s, ag)) && BusinessApi.recordSale(s, ag, "agence:" + l.getString("nom"), part, "Commission - " + l.getString("nom"))) somme -= part;
        UUID pro = uuid(l, "proprio");
        if (pro != null && somme > 0) Economy.deposit(s, pro, somme, label);
    }

    // ------------------------------------------------ actions « immo_* »

    public static void handle(ServerPlayer p, CompoundTag t) {
        String a = t.getString("a");
        MinecraftServer s = p.server;
        if (!p.isAlive() || p.isSpectator()) return;
        switch (a) {
            case "immo_sync" -> {
                envoie(p);
                return;
            }
            case "immo_sonne" -> {
                sonne(p, BlockPos.of(t.getLong("pos")));
                return;
            }
            case "immo_poste" -> {
                poste(p, BlockPos.of(t.getLong("pos")));
                return;
            }
            case "immo_cree" -> cree(p, t);
            default -> {
                CompoundTag l = trouve(s, t.getLong("id"));
                if (l != null) agit(p, l, a, t);
            }
        }
        PhoneData.get(s).setDirty();
        envoie(s);
    }

    private static final java.util.Map<UUID, Long> SONNE = new java.util.HashMap<>();

    /** La sonnette de MalisisDoors tinte déjà ; en plus, les occupants connectés sont prévenus. */
    private static void sonne(ServerPlayer p, BlockPos pos) {
        long now = System.currentTimeMillis();
        if (p.distanceToSqr(pos.getCenter()) > 64 || now - SONNE.getOrDefault(p.getUUID(), 0L) < 4000) return;
        SONNE.put(p.getUUID(), now);
        CompoundTag l = autour(p.serverLevel(), pos, MARGE);
        if (l == null || occupants(l).isEmpty()) return;
        boolean visite = !occupants(l).contains(p.getUUID());
        Sonnettes.appuie(p, l, pos, visite);
        if (!visite) return;
        for (UUID u : occupants(l)) {
            ServerPlayer o = p.server.getPlayerList().getPlayer(u);
            if (o == null) continue;
            CompoundTag t = new CompoundTag();
            t.putString("a", "eco_msg");
            t.putString("app", "sonnette");
            t.putString("text", "On sonne : " + com.minephone.compat.Names.of(p) + " est devant " + Conso.nom(l));
            Net.toPlayer(o, t);
        }
    }

    private static void poste(ServerPlayer p, BlockPos pos) {
        if (p.distanceToSqr(pos.getCenter()) > 64 || !(p.level().getBlockState(pos).getBlock() instanceof fr.lapapeterie.mobilier.MeubleBlock b)
                || !b.def.id.equals("boite_lettres") || !(p.level().getBlockEntity(pos) instanceof Container c) || !visiteur(p, pos)) return;
        ItemStack m = p.getMainHandItem();
        if (m.isEmpty()) {
            p.displayClientMessage(net.minecraft.network.chat.Component.literal("Tiens une lettre ou un colis pour le déposer"), true);
            return;
        }
        for (int i = 0; i < c.getContainerSize(); i++) {
            if (!c.getItem(i).isEmpty()) continue;
            c.setItem(i, m.copy());
            p.getInventory().setItem(p.getInventory().selected, ItemStack.EMPTY);
            c.setChanged();
            p.level().playSound(null, pos, net.minecraft.sounds.SoundEvents.BOOK_PUT, net.minecraft.sounds.SoundSource.BLOCKS, .8f, 1);
            p.displayClientMessage(net.minecraft.network.chat.Component.literal("Déposé dans la boîte aux lettres"), true);
            CompoundTag l = autour(p.serverLevel(), pos, BOITE);
            for (UUID u : occupants(l)) dit(p.server, u, "Tu as du courrier : " + l.getString("nom"));
            return;
        }
        p.displayClientMessage(net.minecraft.network.chat.Component.literal("La boîte aux lettres est pleine"), true);
    }

    private static void cree(ServerPlayer p, CompoundTag t) {
        BlockPos[] c = MetreItem.coins(p);
        if (c == null) {
            dit(p, "Mesure d'abord le logement avec le mètre laser");
            return;
        }
        Zone z = Zone.de(c[0], c[1]);
        BlockPos k = z.b().subtract(z.a());
        if (k.getX() >= COTE || k.getY() >= COTE || k.getZ() >= COTE || k.getX() < 1 || k.getY() < 1 || k.getZ() < 1) {
            dit(p, "La zone doit faire de 2 à " + COTE + " blocs de côté");
            return;
        }
        boolean mairie = ServerBusiness.canModerate(p);
        if (z.distance(p.blockPosition()) > SUR_PLACE) {
            dit(p, "Reste à côté du logement pour l'enregistrer");
            return;
        }
        if (!mairie) {
            boolean colonie = true;
            for (int i = 0; i < 4; i++) colonie &= Colonies.dirige(p, new BlockPos(i % 2 == 0 ? z.a().getX() : z.b().getX(), z.a().getY(), i < 2 ? z.a().getZ() : z.b().getZ()));
            if (REGIONS && Regions.chezAutrui(p, z) || !colonie && !(REGIONS && Regions.chezLui(p, z))) {
                dit(p, "Tu ne peux enregistrer un logement que chez toi : dans ta colonie, ou dans une région qui t'appartient");
                return;
            }
        }
        String dim = p.level().dimension().location().toString();
        for (CompoundTag o : liste(p.server)) if (o.getString("dim").equals(dim) && zone(o).touche(z)) {
            dit(p, "La zone touche déjà « " + o.getString("nom") + " »");
            return;
        }
        CompoundTag l = new CompoundTag();
        if (!annonce(p, l, t)) return;
        l.putLong("id", PhoneData.get(p.server).id());
        l.putString("dim", dim);
        l.putInt("ax", z.a().getX());
        l.putInt("ay", z.a().getY());
        l.putInt("az", z.a().getZ());
        l.putInt("bx", z.b().getX());
        l.putInt("by", z.b().getY());
        l.putInt("bz", z.b().getZ());
        l.putInt("px", p.getBlockX());
        l.putInt("py", p.getBlockY());
        l.putInt("pz", p.getBlockZ());
        l.putString("createur", p.getUUID().toString());
        l.putString("proprio", mairie && t.getBoolean("ville") ? "" : p.getUUID().toString());
        l.putString("locataire", "");
        l.put("colocs", new ListTag());
        root(PhoneData.get(p.server)).getList("list", Tag.TAG_COMPOUND).add(l);
        MetreItem.vide(p);
        serrures(p.server, l);
        if (p.getUUID().equals(chef(l))) cle(p, l);
        protege(p.server, l);
        dit(p, "Logement enregistré : " + l.getString("nom") + (REGIONS ? "" : " (sans protection : WorldGuard absent)"));
    }

    /** Nom, description, prix, loyer, agence ; false si un champ est refusé. */
    private static boolean annonce(ServerPlayer p, CompoundTag l, CompoundTag t) {
        String nom = clip(t.getString("nom"), 32);
        long prix = t.getLong("prix"), loyer = t.getLong("loyer");
        if (nom.length() < 2 || prix < 0 || loyer < 0 || prix > Bail.MAX || loyer > Bail.MAX) {
            dit(p, nom.length() < 2 ? "Donne un nom au logement" : "Montant refusé");
            return false;
        }
        l.putString("nom", nom);
        l.putString("desc", clip(t.getString("desc"), 200));
        l.putLong("prix", prix);
        l.putLong("loyer", loyer);
        l.putString("agence", agence(BusinessApi.get(p.server, t.getString("agence"))) ? t.getString("agence") : "");
        return true;
    }

    private static void agit(ServerPlayer p, CompoundTag l, String a, CompoundTag t) {
        MinecraftServer s = p.server;
        UUID moi = p.getUUID(), loc = uuid(l, "locataire"), pro = uuid(l, "proprio");
        String nom = l.getString("nom");
        boolean gere = gere(p, l), chef = moi.equals(chef(l));
        boolean place = l.getString("dim").equals(p.level().dimension().location().toString()) && zone(l).distance(p.blockPosition()) <= SUR_PLACE;
        // Ces actions touchent aux portes ou donnent une clé : le logement doit être chargé et le joueur devant
        if (List.of("immo_achete", "immo_loue", "immo_serrure", "immo_cle").contains(a) && !place) {
            dit(p, "Rends-toi d'abord sur place : " + nom);
            return;
        }
        switch (a) {
            case "immo_modifie" -> {
                if (!gere) return;
                UUID avant = chef(l);
                if (loc != null) { // le bail en cours garde son loyer ; on ne vend pas un logement occupé
                    t.putLong("prix", 0);
                }
                if (!annonce(p, l, t)) return;
                if (!java.util.Objects.equals(avant, chef(l))) {
                    l.put("colocs", new ListTag());
                    serrures(s, l);
                    if (moi.equals(chef(l)) && place) cle(p, l);
                    protege(s, l);
                }
                dit(p, "Annonce enregistrée");
            }
            case "immo_achete" -> {
                long prix = l.getLong("prix");
                if (prix <= 0 || prix != t.getLong("prix") || loc != null || moi.equals(pro)) {
                    dit(p, "Cette offre n'est plus valable");
                    return;
                }
                if (!Economy.withdraw(s, moi, prix, "Achat - " + nom)) {
                    dit(p, "Solde insuffisant : " + ServerEco.money(prix));
                    return;
                }
                encaisse(s, l, prix, "Vente - " + nom);
                dit(s, pro, nom + " est vendu à " + com.minephone.compat.Names.of(p));
                l.putString("proprio", moi.toString());
                l.putString("agence", "");
                l.putLong("prix", 0);
                l.putLong("loyer", 0);
                installe(p, l);
                dit(p, "Félicitations, " + nom + " est à toi !");
            }
            case "immo_loue" -> {
                long loyer = l.getLong("loyer");
                if (loyer <= 0 || loyer != t.getLong("prix") || loc != null || moi.equals(pro)) {
                    dit(p, "Cette offre n'est plus valable");
                    return;
                }
                if (!Economy.withdraw(s, moi, loyer * 2, "Premier loyer et caution - " + nom)) {
                    dit(p, "Il te faut " + ServerEco.money(loyer * 2) + " : un loyer et la caution");
                    return;
                }
                encaisse(s, l, loyer, "Loyer - " + nom);
                l.putString("locataire", moi.toString());
                l.putLong("bail", loyer);
                l.putLong("caution", loyer);
                l.putInt("jours", 0);
                l.putLong("prix", 0);
                installe(p, l);
                dit(s, pro, nom + " est loué à " + com.minephone.compat.Names.of(p));
                dit(p, "Bienvenue chez toi : " + nom);
            }
            case "immo_part" -> {
                if (moi.equals(loc)) libere(s, l, "le locataire est parti");
                else if (l.getList("colocs", Tag.TAG_STRING).remove(StringTag.valueOf(moi.toString()))) {
                    protege(s, l);
                    dit(s, chef(l), com.minephone.compat.Names.of(p) + " a quitté " + nom + ". Il garde sa clé : change les serrures si besoin");
                }
            }
            case "immo_conge" -> {
                if (!gere || loc == null || l.contains("preavis")) return;
                if (l.getInt("retard") >= Bail.RETARD) {
                    libere(s, l, "le locataire est expulsé pour loyer impayé");
                    return;
                }
                l.putInt("preavis", Bail.PREAVIS);
                dit(s, loc, nom + " : le propriétaire met fin au bail dans " + Bail.PREAVIS + " jours de jeu");
            }
            case "immo_coloc" -> {
                if (!chef || !t.hasUUID("joueur")) return;
                UUID u = t.getUUID("joueur");
                ListTag c = l.getList("colocs", Tag.TAG_STRING);
                l.put("colocs", c);
                if (c.remove(StringTag.valueOf(u.toString()))) {
                    dit(s, u, "Tu n'habites plus à " + nom);
                    dit(p, "Retiré. Il garde sa clé : change les serrures si besoin");
                }
                else {
                    ServerPlayer o = s.getPlayerList().getPlayer(u);
                    if (o == null || u.equals(moi) || o.level() != p.level() || o.distanceToSqr(p) > 400 || c.size() >= 8) return;
                    c.add(StringTag.valueOf(u.toString()));
                    cle(o, l);
                    dit(o, com.minephone.compat.Names.of(p) + " t'installe à " + nom + " : voici ta clé");
                }
                protege(s, l);
            }
            case "immo_cle" -> {
                if (!occupants(l).contains(moi)) return;
                if (!PORTES) dit(p, "Il faut le mod MalisisDoors pour les clés");
                else cle(p, l);
            }
            case "immo_serrure" -> {
                if (!chef) return;
                int n = serrures(s, l);
                cle(p, l);
                dit(p, n == 0 ? "Aucune porte trouvée dans le logement" : n + " porte(s) : serrures changées, les anciennes clés et télécommandes n'ouvrent plus");
            }
            case "immo_supprime" -> {
                if (!retirable(p, l) || loc != null) return;
                Factures.supprime(s, l);
                ServerLevel w = monde(s, l);
                if (w != null) {
                    if (PORTES) Serrures.change(w, zone(l), null);
                    if (REGIONS) Regions.retire(w, l.getLong("id"));
                }
                root(PhoneData.get(s)).getList("list", Tag.TAG_COMPOUND).remove(l);
                dit(p, nom + " n'est plus un logement");
            }
            default -> {}
        }
    }

    // ------------------------------------------------ réseau

    public static void envoie(MinecraftServer s) {
        for (ServerPlayer p : s.getPlayerList().getPlayers()) envoie(p);
    }

    public static void envoie(ServerPlayer p) {
        MinecraftServer s = p.server;
        CompoundTag t = new CompoundTag();
        t.putString("a", "immo");
        t.putBoolean("mairie", ServerBusiness.canModerate(p));
        ListTag out = new ListTag(), ag = new ListTag();
        for (CompoundTag l : liste(s)) {
            boolean gere = gere(p, l), habite = occupants(l).contains(p.getUUID()), prive = gere || habite;
            CompoundTag o = new CompoundTag();
            for (String k : new String[]{"id", "nom", "desc", "dim", "ax", "ay", "az", "bx", "by", "bz", "px", "py", "pz", "prix", "loyer", "agence"}) o.put(k, l.get(k).copy());
            o.putString("agenceNom", BusinessApi.name(s, l.getString("agence")));
            o.putString("vendeur", uuid(l, "proprio") == null ? "La ville" : ServerEco.name(s, uuid(l, "proprio")));
            o.putBoolean("occupe", chef(l) != null);
            o.putBoolean("loue", uuid(l, "locataire") != null);
            o.putBoolean("gere", gere);
            o.putBoolean("retirable", retirable(p, l));
            o.putBoolean("habite", habite);
            o.putBoolean("chef", p.getUUID().equals(chef(l)));
            o.putBoolean("proprio", p.getUUID().equals(uuid(l, "proprio")));
            if (prive && uuid(l, "locataire") != null) {
                o.putString("locataire", ServerEco.name(s, uuid(l, "locataire")));
                o.putLong("bail", l.getLong("bail"));
                o.putInt("jours", Math.max(0, Bail.SEMAINE - l.getInt("jours")));
                o.putInt("retard", l.getInt("retard"));
                o.putInt("preavis", l.getInt("preavis"));
            }
            if (habite) {
                ListTag c = new ListTag();
                for (Tag x : l.getList("colocs", Tag.TAG_STRING)) {
                    CompoundTag q = new CompoundTag();
                    q.putUUID("id", UUID.fromString(x.getAsString()));
                    q.putString("nom", ServerEco.name(s, UUID.fromString(x.getAsString())));
                    c.add(q);
                }
                o.put("colocs", c);
            }
            out.add(o);
        }
        for (BusinessApi.Business b : BusinessApi.all(s)) if (agence(b)) {
            CompoundTag q = new CompoundTag();
            q.putString("id", b.id());
            q.putString("nom", b.name());
            ag.add(q);
        }
        t.put("l", out);
        t.put("agences", ag);
        Net.toPlayer(p, t);
    }
}

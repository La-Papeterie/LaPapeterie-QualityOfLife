package com.minephone.justice;

import com.minephone.api.Economy;
import com.minephone.compat.Names;
import com.minephone.network.Net;
import com.minephone.reg.RegistryObject;
import com.minephone.sante.ServerSante;
import com.minephone.server.PhoneData;
import com.minephone.server.ServerBusiness;
import com.minephone.server.ServerEco;
import com.minephone.server.ServerPermit;
import com.minephone.server.ServerUrgences;
import com.minephone.skills.SkillData;
import fr.lapapeterie.vehicules.mts.MtsBridge;
import net.fabricmc.fabric.api.event.player.AttackBlockCallback;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.fabricmc.fabric.api.event.player.UseItemCallback;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.Item;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Police et justice : menottes, escorte, fouille, garde à vue (état du joueur dans SkillData, « justice »), plaintes, casier
 * judiciaire et cellules (PhoneData.eco.justice). Police : la même que pour les appels au 17.
 */
public final class ServerJustice {
    private ServerJustice() {}

    /** Ticks de jeu : les menottes s'ouvrent seules si personne ne s'occupe de l'interpellé. */
    private static final int MENOTTES = 10 * 60 * 20;
    /** Garde à vue : minutes au plus, et repos avant une nouvelle (ms). */
    private static final int GAV_MAX = 20;
    private static final long REPOS = 10 * 60_000L;
    private static final double RAYON = 5, PORTEE = 5;
    private static final long AMENDE_MAX = 5_000_00;

    public static final RegistryObject<Item> ITEM = com.minephone.MinePhone.ITEMS.register("menottes", () -> new MenottesItem(new Item.Properties().stacksTo(1)));

    /** Agent → personne escortée. */
    private static final Map<UUID, UUID> ESCORTES = new HashMap<>();

    public static void init() {
        fr.lapapeterie.qualityoflife.Onglet.ajoute(out -> out.accept(ITEM.get()));
    }

    public static void vide() {
        ESCORTES.clear();
    }

    // ------------------------------------------------ état

    private static CompoundTag etat(ServerPlayer p) {
        CompoundTag d = SkillData.get(p.server).of(p.getUUID());
        if (!d.contains("justice")) d.put("justice", new CompoundTag());
        return d.getCompound("justice");
    }

    public static boolean menotte(ServerPlayer p) {
        return etat(p).getInt("menottes") > 0;
    }

    private static boolean gav(ServerPlayer p) {
        return etat(p).getInt("gav") > 0;
    }

    public static boolean police(ServerPlayer p) {
        return ServerUrgences.services(p).contains("17");
    }

    private static CompoundTag root(MinecraftServer s) {
        CompoundTag e = PhoneData.get(s).eco;
        if (!e.contains("justice")) e.put("justice", new CompoundTag());
        CompoundTag r = e.getCompound("justice");
        for (String k : new String[]{"plaintes", "cellules"}) if (!r.contains(k)) r.put(k, new ListTag());
        if (!r.contains("casiers")) r.put("casiers", new CompoundTag());
        return r;
    }

    private static ListTag liste(MinecraftServer s, String k) {
        ListTag l = root(s).getList(k, Tag.TAG_COMPOUND);
        root(s).put(k, l);
        return l;
    }

    private static ListTag casier(MinecraftServer s, UUID u) {
        CompoundTag c = root(s).getCompound("casiers");
        if (!c.contains(u.toString())) return new ListTag();
        return c.getList(u.toString(), Tag.TAG_COMPOUND);
    }

    private static void inscrit(ServerPlayer agent, UUID u, String motif, String peine) {
        ListTag l = casier(agent.server, u);
        CompoundTag e = new CompoundTag();
        e.putLong("ts", System.currentTimeMillis());
        e.putString("motif", motif);
        e.putString("peine", peine);
        e.putString("agent", Names.of(agent));
        l.add(e);
        while (l.size() > 60) l.remove(0);
        root(agent.server).getCompound("casiers").put(u.toString(), l);
        PhoneData.get(agent.server).setDirty();
    }

    // ------------------------------------------------ messages

    private static void dit(ServerPlayer p, String s) {
        p.displayClientMessage(Component.literal(s), true);
    }

    private static void notifie(ServerPlayer p, String s) {
        if (p == null) return;
        CompoundTag t = new CompoundTag();
        t.putString("a", "eco_msg");
        t.putString("app", "police");
        t.putString("text", s);
        Net.toPlayer(p, t);
    }

    private static String clip(String s, int n) {
        s = s.replaceAll("[\\p{Cntrl}§]", " ").trim();
        return s.length() > n ? s.substring(0, n) : s;
    }

    // ------------------------------------------------ interdictions

    /** Téléphone refusé à une personne menottée ou en garde à vue. */
    public static boolean bloque(ServerPlayer p, String a) {
        return (menotte(p) || gav(p)) && !a.startsWith("sante_") && !a.endsWith("_sync") && !a.equals("sync") && !a.equals("look_get");
    }

    private static InteractionResult refuse(Player p, boolean gavAussi) {
        return p instanceof ServerPlayer s && (menotte(s) || gavAussi && gav(s)) ? InteractionResult.FAIL : InteractionResult.PASS;
    }

    public static void register() {
        UseBlockCallback.EVENT.register((p, l, h, hit) -> refuse(p, !p.getItemInHand(h).isEmpty())); // en cellule, on peut s'asseoir et s'allonger
        UseEntityCallback.EVENT.register((p, l, h, e, hit) -> refuse(p, false));
        AttackBlockCallback.EVENT.register((p, l, h, b, d) -> refuse(p, true));
        AttackEntityCallback.EVENT.register((p, l, h, e, hit) -> refuse(p, false));
        UseItemCallback.EVENT.register((p, l, h) -> new InteractionResultHolder<>(refuse(p, !p.getItemInHand(h).isEdible()), p.getItemInHand(h)));
    }

    /** Ni /home ni /spawn pour s'échapper, inconscient, menotté ou en garde à vue ; les messages privés restent permis. */
    public static boolean commandeRefusee(ServerPlayer p, String commande) {
        if (p.hasPermissions(2) || commande.matches("/?(msg|tell|w|r|reply)\\b.*") || !ServerSante.inconscient(p) && !menotte(p) && !gav(p)) return false;
        dit(p, "Impossible dans ton état");
        return true;
    }

    // ------------------------------------------------ menottes et escorte

    static void menotte(ServerPlayer a, ServerPlayer o) {
        if (!police(a)) {
            dit(a, "Réservé à la police");
            return;
        }
        if (o == a || menotte(a) || ServerSante.inconscient(a) || !pres(a, o)) return;
        if (menotte(o)) {
            libere(o);
            dit(a, "Menottes retirées");
            dit(o, "Tu n'es plus menotté");
            return;
        }
        if (o.isCreative() || o.isSpectator() || ServerSante.inconscient(o) || gav(o)) {
            dit(a, ServerSante.inconscient(o) ? "Cette personne a besoin de soins" : "Impossible");
            return;
        }
        if (o.isSprinting()) {
            dit(a, "Trop rapide : arrête-le d'abord");
            return;
        }
        etat(o).putInt("menottes", MENOTTES);
        o.closeContainer();
        o.stopUsingItem();
        o.level().playSound(null, o.blockPosition(), SoundEvents.CHAIN_PLACE, SoundSource.PLAYERS, 1, 1.5f);
        dit(o, Names.of(a) + " te passe les menottes");
        dit(a, "Menotté. Main vide, clic droit sur lui : escorte, fouille, garde à vue");
        envoie(a); // embauché depuis sa connexion : son menu de policier doit s'ouvrir
        etats(a.server);
    }

    /** Retire les menottes et arrête l'escorte. */
    private static void libere(ServerPlayer o) {
        etat(o).remove("menottes");
        ESCORTES.values().removeIf(o.getUUID()::equals);
        o.removeEffect(MobEffects.MOVEMENT_SLOWDOWN);
        o.level().playSound(null, o.blockPosition(), SoundEvents.CHAIN_BREAK, SoundSource.PLAYERS, 1, 1.5f);
        etats(o.server);
    }

    private static boolean pres(ServerPlayer a, ServerPlayer o) {
        return a.level() == o.level() && a.distanceToSqr(o) <= PORTEE * PORTEE;
    }

    public static void tick(MinecraftServer s) {
        int t = s.getTickCount();
        ESCORTES.entrySet().removeIf(e -> !suit(s.getPlayerList().getPlayer(e.getKey()), s.getPlayerList().getPlayer(e.getValue()), t));
        for (ServerPlayer p : s.getPlayerList().getPlayers()) {
            CompoundTag e = etat(p);
            int m = e.getInt("menottes"), g = e.getInt("gav");
            if (m == 0 && g == 0 || !p.isAlive()) continue;
            if (m > 0) {
                if (m == 1 || p.isCreative()) {
                    libere(p);
                    dit(p, "Tes menottes s'ouvrent : personne ne s'occupe de toi");
                } else e.putInt("menottes", m - 1);
                p.setSprinting(false);
                if (MtsBridge.conduit(p)) MtsBridge.descend(p); // les sièges de MTS ne passent pas par les événements refusés plus haut
                if (t % 20 == 0) p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 40, 1, true, false, false));
            }
            if (g > 0) cellule(p, e, g, t);
        }
    }

    /** L'interpellé suit l'agent, comme tenu par le bras. False : l'escorte s'arrête. */
    private static boolean suit(ServerPlayer a, ServerPlayer o, int t) {
        if (a == null || o == null || !a.isAlive() || !o.isAlive() || a.level() != o.level() || !menotte(o) || ServerSante.inconscient(a) || ServerSante.inconscient(o)) return false;
        etat(o).putInt("menottes", MENOTTES);
        if (o.isPassenger()) return false;
        double d = a.distanceTo(o);
        if (d > 24) return false;
        if (d < 2.2 || a.isPassenger()) return true;
        if (d > 7) { // coincé derrière un obstacle
            o.teleportTo(a.serverLevel(), a.getX(), a.getY(), a.getZ(), o.getYRot(), o.getXRot());
            return true;
        }
        if (t % 2 == 0) {
            Vec3 v = a.position().subtract(o.position()).multiply(1, 0, 1).normalize().scale(Math.min(.42, .12 + (d - 2) * .16));
            o.setDeltaMovement(v.x, o.onGround() && a.getY() > o.getY() + .6 ? .42 : o.getDeltaMovement().y, v.z);
            o.hurtMarked = true;
        }
        return true;
    }

    // ------------------------------------------------ garde à vue

    private static ServerLevel monde(MinecraftServer s, String dim) {
        return s.getLevel(ResourceKey.create(Registries.DIMENSION, new ResourceLocation(dim)));
    }

    private static void cellule(ServerPlayer p, CompoundTag e, int g, int t) {
        if (p.isCreative() || g == 1) {
            sort(p);
            return;
        }
        e.putInt("gav", g - 1);
        if (t % 20 != 0) return;
        ServerLevel w = monde(p.server, e.getString("dim"));
        double x = e.getInt("x") + .5, y = e.getInt("y"), z = e.getInt("z") + .5;
        if (w == null) {
            sort(p);
            return;
        }
        if (!ServerSante.inconscient(p) && (p.level() != w || p.distanceToSqr(x, y, z) > RAYON * RAYON)) { // inconscient, il peut partir à l'hôpital
            p.stopRiding();
            p.teleportTo(w, x, y, z, p.getYRot(), p.getXRot());
        }
        int s = g / 20;
        dit(p, "Garde à vue : " + s / 60 + ":" + (s % 60 < 10 ? "0" : "") + s % 60);
    }

    private static void sort(ServerPlayer p) {
        CompoundTag e = etat(p);
        ServerLevel w = monde(p.server, e.getString("dim"));
        e.remove("gav");
        e.putLong("fin", System.currentTimeMillis());
        if (w != null && !ServerSante.inconscient(p)) {
            p.stopRiding();
            p.teleportTo(w, e.getDouble("sx"), e.getDouble("sy"), e.getDouble("sz"), p.getYRot(), 0);
        }
        dit(p, "Ta garde à vue est terminée, tu es libre");
        etats(p.server);
    }

    /** Commande d'administrateur. */
    public static void liberer(ServerPlayer p) {
        if (gav(p)) sort(p);
        if (menotte(p)) libere(p);
    }

    private static CompoundTag celluleProche(ServerPlayer p) {
        for (Tag x : liste(p.server, "cellules")) {
            CompoundTag c = (CompoundTag) x;
            if (c.getString("dim").equals(p.level().dimension().location().toString())
                    && p.distanceToSqr(c.getInt("x") + .5, c.getInt("y"), c.getInt("z") + .5) <= 8 * 8) return c;
        }
        return null;
    }

    private static void enferme(ServerPlayer a, ServerPlayer o, int minutes, String motif) {
        CompoundTag c = celluleProche(a), e = etat(o);
        if (c == null) {
            dit(a, "Aucune cellule à moins de 8 blocs : la mairie les définit dans l'appli Police");
            return;
        }
        if (a.distanceToSqr(c.getInt("x") + .5, c.getInt("y"), c.getInt("z") + .5) < 2.5 * 2.5) {
            dit(a, "Sors de la cellule : il sera relâché là où tu te tiens");
            return;
        }
        long reste = e.getLong("fin") + REPOS - System.currentTimeMillis();
        if (reste > 0) {
            dit(a, "Il sort de garde à vue : attends encore " + (reste / 60_000 + 1) + " min");
            return;
        }
        if (motif.length() < 3) {
            dit(a, "Il faut un motif");
            return;
        }
        minutes = Math.max(1, Math.min(GAV_MAX, minutes));
        libere(o);
        for (String k : new String[]{"dim", "x", "y", "z"}) e.put(k, c.get(k).copy());
        e.putDouble("sx", a.getX());
        e.putDouble("sy", a.getY());
        e.putDouble("sz", a.getZ());
        e.putInt("gav", minutes * 1200);
        MtsBridge.descend(o);
        o.teleportTo(o.serverLevel(), c.getInt("x") + .5, c.getInt("y"), c.getInt("z") + .5, o.getYRot(), 0);
        inscrit(a, o.getUUID(), motif, "Garde à vue, " + minutes + " min");
        notifie(o, "Garde à vue de " + minutes + " min : " + motif);
        dit(a, Names.of(o) + " est en garde à vue pour " + minutes + " min");
        etats(a.server);
    }

    // ------------------------------------------------ fouille

    /** Les poches de la personne, en direct : ce que l'agent prend est vraiment confisqué. */
    private static void fouille(ServerPlayer a, ServerPlayer o) {
        a.openMenu(new SimpleMenuProvider((id, inv, p) -> new ChestMenu(MenuType.GENERIC_9x4, id, inv, new Poches(a, o), 4), Component.literal("Fouille : " + Names.of(o))));
        dit(o, Names.of(a) + " te fouille");
    }

    private record Poches(ServerPlayer agent, ServerPlayer o) implements net.minecraft.world.Container {
        /** Sac d'abord, barre d'objets sur la dernière ligne, comme dans l'inventaire. */
        private static int place(int i) {
            return i < 27 ? i + 9 : i - 27;
        }

        @Override public int getContainerSize() { return 36; }
        @Override public boolean isEmpty() { return o.getInventory().items.stream().allMatch(net.minecraft.world.item.ItemStack::isEmpty); }
        @Override public net.minecraft.world.item.ItemStack getItem(int i) { return o.getInventory().getItem(place(i)); }
        @Override public net.minecraft.world.item.ItemStack removeItem(int i, int n) { return o.getInventory().removeItem(place(i), n); }
        @Override public net.minecraft.world.item.ItemStack removeItemNoUpdate(int i) { return o.getInventory().removeItemNoUpdate(place(i)); }
        @Override public void setItem(int i, net.minecraft.world.item.ItemStack s) { o.getInventory().setItem(place(i), s); }
        @Override public void setChanged() { o.getInventory().setChanged(); }
        @Override public boolean stillValid(Player p) { return !o.hasDisconnected() && o.isAlive() && menotte(o) && pres(agent, o); }
        @Override public void clearContent() {}
    }

    // ------------------------------------------------ actions « justice_* »

    public static void handle(ServerPlayer p, CompoundTag t) {
        String a = t.getString("a");
        MinecraftServer s = p.server;
        boolean police = police(p);
        ServerPlayer o = t.hasUUID("id") ? s.getPlayerList().getPlayer(t.getUUID("id")) : null;
        if (ServerSante.inconscient(p)) return;
        switch (a) {
            case "justice_plainte" -> {
                plainte(p, t);
                envoie(s);
            }
            case "justice_statut" -> {
                if (!police) return;
                for (Tag x : liste(s, "plaintes")) {
                    CompoundTag c = (CompoundTag) x;
                    if (c.getLong("id") != t.getLong("plainte") || c.getString("statut").startsWith("Class")) continue;
                    c.putString("agent", Names.of(p));
                    c.putString("statut", t.getBoolean("classe") ? "Classée" : "Enquête en cours");
                    notifie(s.getPlayerList().getPlayer(c.getUUID("joueur")), "Ta plainte : " + c.getString("statut").toLowerCase(java.util.Locale.ROOT) + " (" + Names.of(p) + ")");
                }
                PhoneData.get(s).setDirty();
                envoie(s);
            }
            case "justice_casier" -> {
                if (police && t.hasUUID("id")) dossier(p, t.getUUID("id"));
            }
            case "justice_plaque" -> {
                if (police) notifie(p, com.minephone.services.ServerAuto.plaque(s, clip(t.getString("plaque"), 12)));
            }
            case "justice_inscrit" -> {
                String motif = clip(t.getString("motif"), 80);
                long amende = Math.max(0, Math.min(AMENDE_MAX, t.getLong("amende")));
                if (!police || !t.hasUUID("id") || motif.length() < 3 || t.getUUID("id").equals(p.getUUID())) return;
                UUID u = t.getUUID("id");
                if (o == null && !root(s).getCompound("casiers").contains(u.toString())) return; // personne de connu
                if (amende > 0) Economy.addFine(s, u, motif, amende, Names.of(p));
                inscrit(p, u, motif, amende > 0 ? "Amende de " + ServerEco.money(amende) : "Rappel à la loi");
                notifie(o, motif + (amende > 0 ? " : amende de " + ServerEco.money(amende) + ", à payer sur le site ANTS (ordinateur)" : " : rappel à la loi"));
                dossier(p, u);
                envoie(p);
            }
            case "justice_cellule" -> {
                if (!ServerBusiness.canModerate(p)) return;
                ListTag l = liste(s, "cellules");
                if (t.getLong("cellule") != 0) l.removeIf(x -> ((CompoundTag) x).getLong("id") == t.getLong("cellule"));
                else if (l.size() < 30) {
                    BlockPos b = p.blockPosition();
                    CompoundTag c = new CompoundTag();
                    c.putLong("id", PhoneData.get(s).id());
                    c.putString("dim", p.level().dimension().location().toString());
                    c.putInt("x", b.getX());
                    c.putInt("y", b.getY());
                    c.putInt("z", b.getZ());
                    l.add(c);
                }
                PhoneData.get(s).setDirty();
                envoie(s);
            }
            case "justice_sync" -> envoie(p);
            default -> {
                if (!police || o == null || o == p || !menotte(o) || menotte(p) || !pres(p, o)) return;
                switch (a) {
                    case "justice_escorte" -> {
                        if (o.getUUID().equals(ESCORTES.get(p.getUUID()))) ESCORTES.remove(p.getUUID());
                        else {
                            MtsBridge.descend(o);
                            ESCORTES.values().removeIf(o.getUUID()::equals);
                            ESCORTES.put(p.getUUID(), o.getUUID());
                        }
                    }
                    case "justice_fouille" -> {
                        fouille(p, o);
                        return;
                    }
                    case "justice_vehicule" -> {
                        ESCORTES.values().removeIf(o.getUUID()::equals);
                        if (!MtsBridge.installe(o, p.position(), PORTEE)) dit(p, "Aucune place libre dans un véhicule ouvert à côté");
                    }
                    case "justice_retire" -> menotte(p, o);
                    case "justice_gav" -> enferme(p, o, t.getInt("minutes"), clip(t.getString("motif"), 80));
                    default -> {}
                }
                vue(p, o);
            }
        }
    }

    private static void plainte(ServerPlayer p, CompoundTag t) {
        ListTag l = liste(p.server, "plaintes");
        String motif = clip(t.getString("motif"), 40), texte = clip(t.getString("texte"), 300);
        long ouvertes = l.stream().filter(x -> ((CompoundTag) x).getUUID("joueur").equals(p.getUUID()) && !((CompoundTag) x).getString("statut").startsWith("Class")).count();
        if (motif.length() < 3 || texte.length() < 10) {
            notifie(p, "Explique ce qui s'est passé en quelques mots");
            return;
        }
        if (ouvertes >= 3) {
            notifie(p, "Tu as déjà trois plaintes en cours");
            return;
        }
        CompoundTag c = new CompoundTag();
        c.putLong("id", PhoneData.get(p.server).id());
        c.putLong("ts", System.currentTimeMillis());
        c.putUUID("joueur", p.getUUID());
        c.putString("nom", Names.of(p));
        c.putString("contre", clip(t.getString("contre"), 40));
        c.putString("motif", motif);
        c.putString("texte", texte);
        c.putString("statut", "Déposée");
        l.add(c);
        for (int i = 0; l.size() > 200 && i < l.size(); ) { // les plus vieilles plaintes classées partent d'abord
            if (l.getCompound(i).getString("statut").startsWith("Class")) l.remove(i);
            else i++;
        }
        PhoneData.get(p.server).setDirty();
        notifie(p, "Plainte déposée : la police est prévenue");
        for (ServerPlayer o : p.server.getPlayerList().getPlayers()) if (o != p && police(o)) notifie(o, "Nouvelle plainte de " + Names.of(p) + " : " + motif);
    }

    // ------------------------------------------------ réseau

    /** Qui est menotté : pour l'animation et le menu, chez tout le monde. */
    private static void etats(MinecraftServer s) {
        CompoundTag t = etatsTag(s);
        for (ServerPlayer p : s.getPlayerList().getPlayers()) Net.toPlayer(p, t.copy());
    }

    private static CompoundTag etatsTag(MinecraftServer s) {
        CompoundTag t = new CompoundTag();
        t.putString("a", "justice_etats");
        StringBuilder b = new StringBuilder();
        for (ServerPlayer p : s.getPlayerList().getPlayers()) if (menotte(p)) b.append(p.getUUID()).append(' ');
        t.putString("l", b.toString());
        return t;
    }

    public static void join(ServerPlayer p) {
        p.server.execute(() -> etats(p.server)); // il n'est pas encore dans la liste des joueurs
        envoie(p);
    }

    /** Un écran de surveillance vient d'être relié ou délié. */
    public static void actualise(MinecraftServer s) {
        envoie(s);
    }

    private static void envoie(MinecraftServer s) {
        for (ServerPlayer p : s.getPlayerList().getPlayers()) envoie(p);
    }

    private static CompoundTag personne(ServerPlayer p, UUID u) {
        CompoundTag c = new CompoundTag();
        c.putUUID("id", u);
        c.putString("nom", ServerEco.name(p.server, u));
        c.putInt("n", casier(p.server, u).size());
        c.putBoolean("la", p.server.getPlayerList().getPlayer(u) != null);
        return c;
    }

    private static void envoie(ServerPlayer p) {
        MinecraftServer s = p.server;
        boolean police = police(p), mairie = ServerBusiness.canModerate(p);
        CompoundTag t = new CompoundTag();
        t.putString("a", "justice");
        t.putBoolean("police", police);
        t.putBoolean("mairie", mairie);
        ListTag pl = new ListTag(), gens = new ListTag();
        for (Tag x : liste(s, "plaintes")) if (police || ((CompoundTag) x).getUUID("joueur").equals(p.getUUID())) {
            CompoundTag c = (CompoundTag) x.copy();
            c.putBoolean("moi", c.getUUID("joueur").equals(p.getUUID()));
            pl.add(c);
        }
        if (police) {
            java.util.Set<UUID> l = new java.util.LinkedHashSet<>();
            for (ServerPlayer o : s.getPlayerList().getPlayers()) if (o != p) l.add(o.getUUID());
            for (String k : root(s).getCompound("casiers").getAllKeys()) if (!k.equals(p.getUUID().toString())) l.add(UUID.fromString(k));
            for (UUID u : l) gens.add(personne(p, u));
        }
        t.put("plaintes", pl);
        t.put("gens", gens);
        if (police) t.put("ecrans", com.cinematv.vue.Vues.resume(s));
        if (mairie) t.put("cellules", liste(s, "cellules").copy());
        Net.toPlayer(p, t);
    }

    private static void dossier(ServerPlayer p, UUID u) {
        CompoundTag t = personne(p, u);
        t.putString("a", "justice_dossier");
        t.put("casier", casier(p.server, u).copy());
        CompoundTag pm = ServerPermit.permit(PhoneData.get(p.server), u);
        t.put("vehicules", com.minephone.services.ServerAuto.vehicules(p.server, u));
        t.putString("permis", pm.isEmpty() ? "Aucun" : pm.getBoolean("valid") ? pm.getInt("points") + " / 12 points" : "Annulé");
        Net.toPlayer(p, t);
    }

    private static void vue(ServerPlayer p, ServerPlayer o) {
        CompoundTag t = personne(p, o.getUUID());
        t.putString("a", "justice_vue");
        t.putBoolean("menotte", menotte(o));
        t.putBoolean("escorte", o.getUUID().equals(ESCORTES.get(p.getUUID())));
        t.putBoolean("assis", o.isPassenger());
        t.putBoolean("vehicule", !o.isPassenger() && MtsBridge.place(p.serverLevel(), p.position(), PORTEE) != null);
        t.putBoolean("cellule", celluleProche(p) != null);
        Net.toPlayer(p, t);
    }

}

package com.electricity.client.bord;

import com.electricity.ElectricityMod;
import com.electricity.bord.CommandeBlock;
import com.electricity.bord.CommandeEntity;
import com.electricity.bord.Element;
import com.electricity.bord.EtabliBlock;
import com.electricity.bord.EtabliEntity;
import com.electricity.bord.FlottaisonBlock;
import com.electricity.bord.HorsBordEntity;
import com.electricity.bord.Moteur;
import com.electricity.bord.Navire;
import com.electricity.bord.Piece;
import com.electricity.client.ElectricityClient;
import fr.lapapeterie.qualityoflife.client.Visee;
import fr.lapapeterie.qualityoflife.client.Visee.Cible;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientBlockEntityEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.particle.v1.ParticleFactoryRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.Input;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderers;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.Vec3;

/** Côté joueur : état des bords, gestes à la main sur les commandes, conduite au clavier, sons et sillage. */
public final class BordClient {
    /** Tours du volant d'une butée à l'autre, divisés par deux. */
    static final double TOURS = 1.25;
    static final double COURSE = 50;

    public record Etage(long pos, int ch, int vmax, float regime, boolean arbre, boolean eau) {}

    /** Ce que l'on sait d'un bord, et ce que l'on en montre (en douceur). */
    public static final class Etat {
        public float gaz, barre, wh, whMax, kw, kwMax, part = 1, kmh, cap, cible;
        public float gazVu, barreVue, kwVu, kmhVu;
        public int drapeaux, pilote = -1;
        public long navire = -1;
        public List<Etage> moteurs = List.of();
        /** Flottaison, telle que l'écrit {@code Flottaison.vue}. */
        public CompoundTag flot = new CompoundTag();
        private long image, recu;

        public boolean a(int bit) { return (drapeaux & bit) != 0; }
        public boolean contact() { return a(1); }

        Etage moteur(BlockPos p) {
            for (Etage m : moteurs) if (m.pos == p.asLong()) return m;
            return null;
        }

        /** Une fois par image. */
        void avance() {
            long t = System.nanoTime();
            float dt = image == 0 ? 1 : Math.min(0.1F, (t - image) / 1e9F);
            if (dt < 0.0005F) return;
            image = t;
            float k = 1 - (float) Math.exp(-dt * 14), l = 1 - (float) Math.exp(-dt * 6);
            gazVu += (gaz - gazVu) * k;
            barreVue += (barre - barreVue) * k;
            kwVu += (kw - kwVu) * l;
            kmhVu += (kmh - kmhVu) * l;
        }
    }

    private static final Map<Integer, Etat> BORDS = new HashMap<>();
    static final Set<HorsBordEntity> HORS_BORD = new LinkedHashSet<>();
    private static final Set<BlockEntity> SONNE = new LinkedHashSet<>();

    /** Commande tenue à la main. */
    private static BlockPos tenue;
    private static Element element;
    private static double angle, ecart, parcours;
    private static int depuis;
    private static int ticks;
    /** Bouton enfoncé : console, bouton, instant. */
    static BlockPos presse;
    static int bouton;
    static long instant;

    private BordClient() {}

    public static void init() {
        CommandeBlock.geste = BordClient::geste;
        EtabliBlock.ecran = p -> { if (Minecraft.getInstance().level.getBlockEntity(p) instanceof EtabliEntity e) Minecraft.getInstance().setScreen(new EtabliScreen(e)); };
        BlockEntityRenderers.register(ElectricityMod.COMMANDE_ENTITY, c -> new CommandeRenderer());
        BlockEntityRenderers.register(ElectricityMod.HORS_BORD_ENTITY, c -> new HorsBordRenderer());
        BlockEntityRenderers.register(ElectricityMod.ETABLI_ENTITY, c -> new EtabliRenderer());
        FlottaisonBlock.ecran = p -> { if (Minecraft.getInstance().level.getBlockEntity(p) instanceof Piece e) Minecraft.getInstance().setScreen(new FlottaisonScreen(e.entite())); };
        BlockEntityRenderers.register(ElectricityMod.POMPE_ENTITY, c -> new PompeRenderer());
        BlockEntityRenderers.register(ElectricityMod.BORNE_ENTITY, c -> new BorneRenderer());
        ParticleFactoryRegistry.getInstance().register(ElectricityMod.ECUME, Ecume.Fabrique::new);
        ClientBlockEntityEvents.BLOCK_ENTITY_LOAD.register((be, l) -> {
            if (be instanceof HorsBordEntity h) HORS_BORD.add(h);
            if (be instanceof Moteur) SONNE.add(be);
            if (be instanceof CommandeEntity c) Conduite.COMMANDES.add(c);
        });
        ClientBlockEntityEvents.BLOCK_ENTITY_UNLOAD.register((be, l) -> {
            HORS_BORD.remove(be);
            SONNE.remove(be);
        });
        ClientPlayConnectionEvents.DISCONNECT.register((h, mc) -> mc.execute(() -> {
            BORDS.clear();
            HORS_BORD.clear();
            SONNE.clear();
            Ecran.vide();
            tenue = null;
            Conduite.oublie();
        }));
        ClientTickEvents.END_CLIENT_TICK.register(BordClient::tick);
        WorldRenderEvents.START.register(c -> suit());
        Visee.ajoute(v -> {
            var be = v.monde().getBlockEntity(v.pos());
            if (be instanceof CommandeEntity c) return Cible.de(texte(c, v.main().isEmpty()));
            if (be instanceof com.electricity.bord.BatterieEntity) return Cible.de(v.main().isEmpty() ? "Voir la charge" : null);
            if (be instanceof com.electricity.bord.FlotteurEntity || be instanceof com.electricity.bord.PompeEntity) return Cible.de(v.main().isEmpty() ? "Régler la flottaison" : null);
            if (be instanceof HorsBordEntity) return Cible.de(v.main().isEmpty() ? "Voir le réglage" : null);
            if (be instanceof com.electricity.bord.BorneEntity b) return Cible.de(!v.main().isEmpty() ? null : v.joueur().isShiftKeyDown() ? b.forte ? "Charge normale (3,2 kW)" : "Charge renforcée (7 kW)" : b.batterie != 0 ? "Débrancher le bateau" : "Brancher le bateau");
            if (be instanceof EtabliEntity e) return Cible.de(e.moteur.isEmpty() ? EtabliEntity.moteur(v.main()) ? "Poser le moteur" : "Concevoir un moteur" : !e.monte(v.monde()) ? "Montage en cours" : v.main().isEmpty() && !v.joueur().isShiftKeyDown() ? "Prendre le moteur" : "Changer son réglage");
            return null;
        });
        HudRenderCallback.EVENT.register((g, pt) -> Conduite.hud(g));
        WorldRenderEvents.AFTER_ENTITIES.register(Conduite::dessineMains);
    }

    static Etat etat(BlockEntity be) {
        Etat e = be instanceof Piece p ? BORDS.get(p.lien().numero) : null;
        if (e != null) e.avance();
        return e;
    }

    /** Bord que tient ce joueur, ou null. */
    static Etat pilote(int joueur) {
        for (Etat e : BORDS.values()) if (e.pilote == joueur && System.nanoTime() - e.recu < 3_000_000_000L) {
            e.avance();
            return e;
        }
        return null;
    }

    public static void receive(CompoundTag t) {
        Etat e = BORDS.computeIfAbsent(t.getInt("n"), k -> new Etat());
        e.recu = System.nanoTime();
        boolean moi = tenue != null && Minecraft.getInstance().level.getBlockEntity(tenue) instanceof CommandeEntity c && c.lien().numero == t.getInt("n");
        // La main du joueur passe avant la réponse du serveur : la commande ne tremble pas.
        if (!moi || element != Element.GAZ) e.gaz = t.getFloat("gaz");
        if (!moi || element != Element.VOLANT) e.barre = t.getFloat("barre");
        e.wh = t.getFloat("wh");
        e.whMax = t.getFloat("whMax");
        e.kw = t.getFloat("kw");
        e.kwMax = t.getFloat("kwMax");
        e.part = t.getFloat("part");
        e.kmh = t.getFloat("kmh");
        e.cap = t.getFloat("cap");
        e.cible = t.getFloat("cible");
        e.drapeaux = t.getInt("drapeaux");
        e.navire = t.getLong("navire");
        e.pilote = t.getInt("pilote");
        List<Etage> l = new ArrayList<>();
        for (Tag x : t.getList("moteurs", Tag.TAG_COMPOUND)) {
            CompoundTag m = (CompoundTag) x;
            l.add(new Etage(m.getLong("p"), m.getInt("Ch"), m.getInt("Vmax"), m.getFloat("r"), m.getBoolean("arbre"), m.getBoolean("eau")));
        }
        e.moteurs = l;
        e.flot = t.getCompound("flot");
    }

    // ---------------------------------------------------------------- à la main

    /** Où le regard touche la surface de cette commande, en pixels du modèle. */
    static double[] regard(BlockPos pos, Element e) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null) return null;
        var cam = mc.gameRenderer.getMainCamera();
        Vec3 o = Navire.bloc(mc.level, pos, cam.getPosition()).subtract(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5), d = Navire.dirBloc(mc.level, pos, new Vec3(cam.getLookVector()));
        var s = mc.level.getBlockState(pos);
        if (!s.hasProperty(HorizontalDirectionalBlock.FACING)) return null;
        Direction f = s.getValue(HorizontalDirectionalBlock.FACING);
        return e.touche(tourne(o, f).scale(16).add(8, 0, 8), tourne(d, f));
    }

    /** Repère du bloc vers celui du modèle, face au nord. */
    private static Vec3 tourne(Vec3 v, Direction f) {
        return switch (f) {
            case SOUTH -> new Vec3(-v.x, v.y, -v.z);
            case EAST -> new Vec3(v.z, v.y, -v.x);
            case WEST -> new Vec3(-v.z, v.y, v.x);
            default -> v;
        };
    }

    /** Hauteur du regard sur la course de la manette, de -1 à 1. */
    private static double manette(double[] p) { return Math.toDegrees(Math.atan2(p[1], 6.5)) / COURSE; }

    private static void geste(BlockPos pos, Element e) {
        if (tenue != null) return;
        double[] p = regard(pos, e);
        if (p == null || !(Minecraft.getInstance().level.getBlockEntity(pos) instanceof CommandeEntity c)) return;
        Etat s = etat(c);
        switch (e) {
            case VOLANT, GAZ -> {
                tenue = pos.immutable();
                element = e;
                depuis = 0;
                parcours = 0;
                angle = Math.atan2(p[1], p[0]);
                ecart = (s == null ? 0 : s.gaz) - manette(p);
            }
            case CONSOLE -> {
                Element.Bouton b = Element.bouton(p);
                if (b == null) return;
                presse = pos.immutable();
                bouton = b.ordinal();
                instant = System.nanoTime();
                CompoundTag t = new CompoundTag();
                t.putInt("b", bouton);
                envoie("bouton", pos, t);
            }
            case ECRAN -> {
                int i = Element.touche(p);
                if (i < 0) {
                    CompoundTag t = Ecran.de(pos).reglage(p, s);
                    if (t == null) return;
                    envoie("flot", pos, t);
                } else {
                    presse = pos.immutable();
                    bouton = i;
                    instant = System.nanoTime();
                    Ecran.de(pos).touche(i);
                }
                Minecraft.getInstance().level.playLocalSound(Minecraft.getInstance().player.blockPosition(), ElectricityMod.CLICK, net.minecraft.sounds.SoundSource.BLOCKS, 0.25F, 1.8F, false);
            }
            default -> {}
        }
    }

    static void envoie(String op, BlockPos pos, CompoundTag t) {
        t.putString("op", op);
        t.putLong("pos", pos.asLong());
        ElectricityClient.send("bord", t);
    }

    /** À chaque image : la commande tenue suit le regard. */
    private static void suit() {
        Conduite.regarde();
        if (tenue == null) return;
        Minecraft mc = Minecraft.getInstance();
        if (!(mc.level != null && mc.level.getBlockEntity(tenue) instanceof CommandeEntity c)) {
            tenue = null;
            return;
        }
        Etat e = etat(c);
        double[] p = regard(tenue, element);
        if (e == null || p == null) return;
        if (element == Element.GAZ) {
            double v = Mth.clamp(manette(p) + ecart, -1, 1);
            if (Math.abs(v) < 0.06) v = 0; // cran du point mort
            parcours += Math.abs(v - e.gaz);
            e.gaz = (float) v;
        } else {
            // Trop près du moyeu, un petit geste ferait un grand angle.
            if (Math.hypot(p[0], p[1]) < 1.2) return;
            double a = Math.atan2(p[1], p[0]), d = angle - a;
            angle = a;
            d -= 2 * Math.PI * Math.round(d / (2 * Math.PI));
            parcours += Math.abs(d);
            if (parcours > 0.06) e.barre = (float) Mth.clamp(e.barre + d / (2 * Math.PI * TOURS), -1, 1);
        }
    }

    private static void tick(Minecraft mc) {
        if (mc.level == null || mc.player == null) return;
        ticks++;
        if (tenue != null && mc.level.getBlockEntity(tenue) instanceof CommandeEntity c) {
            Etat e = etat(c);
            depuis++;
            boolean lache = !mc.options.keyUse.isDown() || mc.screen != null;
            if (e != null && parcours > 0.06 && (lache || depuis % 2 == 0)) {
                CompoundTag t = new CompoundTag();
                t.putFloat("v", element == Element.GAZ ? e.gaz : e.barre);
                envoie(element == Element.GAZ ? "gaz" : "barre", tenue, t);
            }
            if (lache) {
                if (element == Element.VOLANT && parcours <= 0.06 && depuis < 8) Conduite.prend(tenue);
                tenue = null;
            }
        }
        Conduite.tick(mc);
        if (ticks % 40 == 0) BORDS.values().removeIf(e -> System.nanoTime() - e.recu > 10_000_000_000L);
        for (HorsBordEntity h : HORS_BORD) if (!h.isRemoved()) Ecume.sillage(h, ticks);
        for (BlockEntity m : SONNE) if (!m.isRemoved()) MoteurSon.veille(m);
        SONNE.removeIf(BlockEntity::isRemoved);
        HORS_BORD.removeIf(BlockEntity::isRemoved);
    }

    // ---------------------------------------------------------------- textes

    private static String texte(CommandeEntity c, boolean vide) {
        Etat e = etat(c);
        double[] p = regard(c.getBlockPos(), c.element());
        return switch (c.element()) {
            case VOLANT -> Conduite.active() ? null : "Clic : prendre la barre · maintenir : tourner";
            case GAZ -> e == null || tenue == null ? "Maintenir et regarder devant ou derrière" : e.gaz == 0 ? "Point mort" : (e.gaz > 0 ? "Avant " : "Arrière ") + Math.round(Math.abs(e.gaz) * 100) + " %";
            case CONSOLE -> {
                Element.Bouton b = Element.bouton(p);
                yield b == null || e == null ? null : switch (b) {
                    case CONTACT -> e.contact() ? "Couper les moteurs" : "Démarrer les moteurs";
                    case FEUX -> e.a(2) ? "Éteindre les feux" : "Allumer les feux";
                    case CORNE -> "Corne de brume";
                    case ANCRE -> e.a(8) ? "Lever l'ancre" : "Mouiller l'ancre";
                    case CAP -> e.a(16) ? "Couper l'autopilote" : "Tenir ce cap";
                    case QUILLE -> e.a(32) ? "Remettre à sec" : "Mettre le bateau à l'eau";
                };
            }
            case ECRAN -> Element.touche(p) < 0 ? Ecran.de(c.getBlockPos()).aide(p, e) : Element.TOUCHES[Element.touche(p)];
            case PUPITRE -> vide ? "Ouvrir le rangement" : null;
        };
    }
}

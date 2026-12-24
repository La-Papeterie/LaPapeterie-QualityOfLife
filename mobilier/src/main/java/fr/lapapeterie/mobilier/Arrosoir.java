package fr.lapapeterie.mobilier;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import net.fabricmc.fabric.api.event.Event;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.transfer.v1.fluid.FluidConstants;
import net.fabricmc.fabric.api.transfer.v1.fluid.FluidStorage;
import net.fabricmc.fabric.api.transfer.v1.fluid.FluidVariant;
import net.fabricmc.fabric.api.transfer.v1.storage.StorageUtil;
import net.fabricmc.fabric.api.transfer.v1.transaction.Transaction;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** Arrosoir : on le remplit au robinet, puis on arrose. Accroupi, on le pose. L'eau suit l'objet, posé ou en main. */
public final class Arrosoir extends BlockItem {
    /** En millilitres : contenance, dose versée et dose prise au robinet, tous les 4 ticks. */
    public static final int PLEIN = 4000, VERSE = 100, PRISE = 334;
    private static final String CLE = "Litres";

    /** Où en est l'arrosoir d'un joueur : montré à tous par {@code client/ArrosoirVue}. */
    public static final int RANGE = 0, REMPLIT = 1, VERSE_EAU = 2;
    /** Ticks pour poser l'arrosoir, ou l'amener au-dessus de la plante ; puis durée du jet. */
    public static final int AMENE = 8, JET = 34;

    /**
     * Arrivée d'eau visée. {@code tire} : null si l'eau est venue, sinon la raison (vrai en entrée quand un seau entier vient de passer) ;
     * {@code pied} : où se pose l'arrosoir ; {@code jet} : hauteur au-dessus du pied d'où l'eau tombe, 0 s'il plonge dans l'eau.
     */
    public record Prise(Function<Boolean, String> tire, Vec3 pied, float jet) {}

    /** Remplissage ou arrosage en cours : le serveur le mène à son terme, un seul clic suffit. */
    private static final class Geste {
        final ServerPlayer p;
        final int genre, place;
        final BlockPos b;
        final Vec3 v;
        final Prise prise;
        int age, doses;

        Geste(ServerPlayer p, int genre, BlockPos b, Vec3 v, Prise prise) {
            this.p = p;
            this.genre = genre;
            this.b = b;
            this.v = v;
            this.prise = prise;
            place = p.getInventory().selected;
        }
    }

    private static final Map<UUID, Geste> GESTES = new HashMap<>();

    Arrosoir(Block b) {
        super(b, new Item.Properties().stacksTo(1));
    }

    public static int eau(ItemStack s) {
        var t = BlockItem.getBlockEntityData(s);
        return t == null ? 0 : Mth.clamp(t.getInt(CLE), 0, PLEIN);
    }

    static void eau(ItemStack s, int ml) {
        s.getOrCreateTagElement(BLOCK_ENTITY_TAG).putInt(CLE, Mth.clamp(ml, 0, PLEIN));
    }

    static void init() {
        // Après les autres : une protection de terrain qui refuse le clic passe d'abord.
        var phase = Mobilier.id("jardin");
        UseBlockCallback.EVENT.addPhaseOrdering(Event.DEFAULT_PHASE, phase);
        UseBlockCallback.EVENT.register(phase, Arrosoir::clic);
        ServerTickEvents.END_WORLD_TICK.register(l -> {
            avance(l);
        });
        ServerLifecycleEvents.SERVER_STOPPING.register(s -> GESTES.clear());
    }

    private static InteractionResult clic(Player p, Level l, InteractionHand hand, BlockHitResult hit) {
        ItemStack s = p.getItemInHand(hand);
        if (hand != InteractionHand.MAIN_HAND || p.isSpectator() || p.isShiftKeyDown()) return InteractionResult.PASS;
        Plante g = Plante.graine(s);
        if (g != null && g.fleur && l.getBlockState(hit.getBlockPos()).is(Blocks.FLOWER_POT)) {
            if (p instanceof ServerPlayer sp) FleurBlock.empote(sp, hit.getBlockPos(), s);
            return InteractionResult.SUCCESS;
        }
        if (!(s.getItem() instanceof Arrosoir)) return InteractionResult.PASS;
        BlockPos m = PartieBlock.maitre(l, hit.getBlockPos()), b = m == null ? hit.getBlockPos() : m;
        Prise r = prise(p, l, b, hit.getLocation());
        if (r != null) {
            if (p instanceof ServerPlayer sp) {
                if (eau(s) >= PLEIN) Gestes.dit(sp, "L'arrosoir est plein");
                else commence(new Geste(sp, REMPLIT, b, r.pied, r));
            }
            return InteractionResult.SUCCESS;
        }
        if (!Culture.arrosable(l, b)) return InteractionResult.PASS;
        if (p instanceof ServerPlayer sp) {
            if (!sp.getAbilities().instabuild && eau(s) < VERSE) MeubleBlock.refuse(l, b, sp, "L'arrosoir est vide : remplis-le à un robinet");
            else if (Culture.manque(l, b) == 0) Gestes.dit(sp, "La terre est déjà bien humide");
            else commence(new Geste(sp, VERSE_EAU, b, Culture.vise(l, b, hit.getLocation()), null));
        }
        return InteractionResult.SUCCESS;
    }

    /** Robinet, évier, douche, cuve ou eau visible au bout du regard ; null s'il n'y en a pas. */
    public static Prise prise(Player p, Level l, BlockPos b, Vec3 v) {
        BlockHitResult w = Item.getPlayerPOVHitResult(l, p, ClipContext.Fluid.SOURCE_ONLY);
        if (w.getType() == HitResult.Type.BLOCK && l.getFluidState(w.getBlockPos()).is(FluidTags.WATER)) return new Prise(x -> null, w.getLocation().add(0, -.12, 0), 0); // il trempe un peu
        BlockState s = l.getBlockState(b);
        if (Mobilier.FLOWCRAFT) {
            Prise r = fr.lapapeterie.mobilier.compat.RobinetEau.prise(p, l, b, s, v);
            if (r != null) return r;
        } else if (l.getBlockEntity(b) instanceof MeubleEntity e && e.def().eau) return new Prise(x -> e.tire(PRISE) ? null : "La réserve d'eau est vide", v, .55f);
        if (s.getBlock() instanceof MeubleBlock) return null;
        // chaudron, citerne, évier d'un autre mod : tout ce dont on peut tirer de l'eau
        var cuve = FluidStorage.SIDED.find(l, b, null, null, null);
        if (cuve == null) return null;
        FluidVariant eau = FluidVariant.of(Fluids.WATER);
        if (StorageUtil.simulateExtract(cuve, eau, FluidConstants.BOTTLE, null) < FluidConstants.BOTTLE) return null;
        return new Prise(x -> {
            try (Transaction t = Transaction.openOuter()) {
                if (cuve.extract(eau, FluidConstants.BOTTLE, t) < FluidConstants.BOTTLE) return "Il n'y a plus d'eau";
                t.commit();
                return null;
            }
        }, new Vec3(b.getX() + .5, b.getY() + .62, b.getZ() + .5), 0);
    }

    private static void commence(Geste g) {
        Geste a = GESTES.get(g.p.getUUID());
        if (a != null && a.genre == g.genre && a.b.equals(g.b)) return; // clic gardé : le geste suit son cours
        if (a != null) pose(a);
        GESTES.put(g.p.getUUID(), g);
        // posé, le bec est à gauche du joueur, d'équerre avec le robinet 
        double a0 = g.genre == REMPLIT ? Math.toRadians(Math.round(g.p.getYRot() / 90) * 90) : Math.toRadians(g.p.getYRot()) + .45; // de côté : on voit l'eau tomber et la terre foncer
        montre(g, (float) a0);
    }

    private static void montre(Geste g, float angle) {
        Reseau.arrosoir(g.p, g.genre, g.b, g.v, angle, g.prise == null ? 0 : g.prise.jet);
    }

    /** Fait avancer les gestes des joueurs de ce monde. */
    static void avance(ServerLevel l) {
        GESTES.values().removeIf(g -> {
            if (g.p.serverLevel() != l && !g.p.isRemoved()) return false;
            boolean fini = g.p.isRemoved() || !g.p.isAlive() || g.p.hasDisconnected() || g.p.getInventory().selected != g.place || !(g.p.getMainHandItem().getItem() instanceof Arrosoir)
                    || g.p.distanceToSqr(g.v) > 49 || (g.genre == REMPLIT ? remplit(g) : verse(g));
            if (!fini) return false;
            if (g.genre == VERSE_EAU && l == g.p.serverLevel()) mouille(g);
            if (g.genre == REMPLIT && g.prise.jet > 0 && g.age >= AMENE) l.playSound(null, g.b, SoundEvents.LEVER_CLICK, SoundSource.BLOCKS, .5f, .5f);
            Reseau.arrosoir(g.p, RANGE, g.b, g.v, 0, 0);
            return true;
        });
    }

    /** Un autre geste commence : ce qui a déjà coulé compte. */
    private static void pose(Geste g) {
        if (g.genre == VERSE_EAU) mouille(g);
    }

    /** Vrai quand c'est fini. */
    private static boolean remplit(Geste g) {
        if (++g.age < AMENE || (g.age - AMENE) % 4 != 0) return false;
        ServerLevel l = g.p.serverLevel();
        ItemStack s = g.p.getMainHandItem();
        int a = eau(s);
        if (a >= PLEIN) return true;
        String non = g.prise.tire.apply(a / 1000 != (a + PRISE) / 1000);
        if (non != null) {
            MeubleBlock.refuse(l, g.b, g.p, non);
            return true;
        }
        eau(s, a + PRISE);
        if (g.age == AMENE && g.prise.jet > 0) l.playSound(null, g.b, SoundEvents.LEVER_CLICK, SoundSource.BLOCKS, .5f, .7f);
        l.playSound(null, g.b, SoundEvents.BOTTLE_FILL, SoundSource.PLAYERS, .5f, .6f + .7f * eau(s) / PLEIN); // le son monte avec le niveau
        return false;
    }

    private static boolean verse(Geste g) {
        int t = ++g.age - AMENE;
        if (t < 0) return false;
        ServerLevel l = g.p.serverLevel();
        ItemStack s = g.p.getMainHandItem();
        boolean gratuit = g.p.getAbilities().instabuild;
        if (t % 11 == 4 && g.doses < Culture.manque(l, g.b)) {
            if (!gratuit && eau(s) < VERSE) return true;
            if (!gratuit) eau(s, eau(s) - VERSE);
            g.doses++;
        }
        if (t % 5 == 0) l.sendParticles(Mobilier.GOUTTE, g.v.x, g.v.y + .06, g.v.z, 6, .09, .02, .09, .05);
        if (t % 10 == 0) l.playSound(null, g.b, SoundEvents.WEATHER_RAIN, SoundSource.PLAYERS, .25f, 1.5f);
        return t >= JET;
    }

    /** La terre a bu : son état change une fois l'eau tombée, l'animation l'assombrit d'ici là. */
    private static void mouille(Geste g) {
        if (g.doses > 0) Culture.arrose(g.p.serverLevel(), g.b, g.p, g.doses);
        g.doses = 0;
    }

    public static String litres(ItemStack s) {
        return String.format(java.util.Locale.FRANCE, "%.1f L sur %d", eau(s) / 1000f, PLEIN / 1000);
    }

    /** L'eau qui monte ou descend ne fait pas ressortir l'arrosoir de la main. */
    @Override
    public boolean allowNbtUpdateAnimation(Player p, InteractionHand h, ItemStack avant, ItemStack apres) {
        return false;
    }

    @Override public boolean isBarVisible(ItemStack s) { return eau(s) > 0; }
    @Override public int getBarWidth(ItemStack s) { return Math.max(1, Math.round(13f * eau(s) / PLEIN)); }
    @Override public int getBarColor(ItemStack s) { return 0x4FA3E0; }

    @Override
    public void appendHoverText(ItemStack s, Level l, List<Component> t, TooltipFlag f) {
        t.add(Component.literal(litres(s)).withStyle(net.minecraft.ChatFormatting.AQUA));
        t.add(Component.literal("Clic droit : remplir au robinet, arroser · accroupi : poser").withStyle(net.minecraft.ChatFormatting.GRAY));
    }
}

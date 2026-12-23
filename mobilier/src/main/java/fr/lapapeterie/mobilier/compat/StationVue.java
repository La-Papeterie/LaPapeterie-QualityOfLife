package fr.lapapeterie.mobilier.compat;

import com.pockyl.diegesis.api.client.DiegesisClient;
import com.pockyl.diegesis.api.client.StationBehavior;
import com.pockyl.diegesis.api.client.StationView;
import com.pockyl.diegesis.api.event.SceneEvent;
import com.pockyl.diegesis.api.state.SlotRef;
import fr.lapapeterie.mobilier.Def;
import fr.lapapeterie.mobilier.MeubleEntity;
import fr.lapapeterie.mobilier.MeubleBlock;
import fr.lapapeterie.mobilier.Mobilier;
import fr.lapapeterie.mobilier.PartieBlock;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.BlockHitResult;
import org.joml.Matrix4f;

/** Côté image de la station : le meuble reste dessiné par notre moteur, Diegesis montre les objets rangés et prend les clics sur les portes. */
public final class StationVue implements StationBehavior {
    private final Def d;
    private float cam;
    private String main = "";
    private float tenu;

    private StationVue(Def d) {
        this.d = d;
    }

    public static void init() {
        for (Def d : Def.TOUS) if (d.station()) DiegesisClient.registerBehavior(Mobilier.id(d.id), v -> new StationVue(d));
        // Diegesis n'ouvre que sur le bloc maître : un clic sur le haut d'un grand meuble est rejoué sur lui.
        UseBlockCallback.EVENT.register((p, l, hand, hit) -> {
            BlockPos m = l.isClientSide && hand == InteractionHand.MAIN_HAND && !p.isSpectator() && !p.isSecondaryUseActive() ? PartieBlock.maitre(l, hit.getBlockPos()) : null;
            if (m == null || !((MeubleBlock) l.getBlockState(m).getBlock()).def.station() || !MeubleBlock.ouvre(p, m, l.getBlockState(m))) return InteractionResult.PASS;
            if (!Minecraft.getInstance().gameMode.useItemOn((LocalPlayer) p, hand, new BlockHitResult(hit.getLocation(), hit.getDirection(), m, hit.isInside())).consumesAction()) return InteractionResult.PASS;
            p.swing(hand);
            return InteractionResult.CONSUME; // SUCCESS enverrait en plus le clic d'origine au serveur, qui ouvrirait l'ancien menu
        });
    }

    @Override
    public void onEvent(StationView v, SceneEvent e) {
        if (!(e instanceof SceneEvent.Click c) || c.button() != 0 || !(v.level().getBlockEntity(v.pos()) instanceof MeubleEntity m)) return;
        for (int i = 0; i < d.pieces.length; i++)
            if (d.pieces[i].g.equals(c.node())) {
                boolean ouvre = (m.ouvert() >> i & 1) == 0;
                CompoundTag t = new CompoundTag();
                t.putInt("n", i);
                t.putBoolean("ouvre", ouvre);
                v.sendAction("porte", t);
                m.devine(m.ouvert() ^ 1 << i);
                if (v.holdNode(c.node())) { // la main suit la poignée
                    main = c.node();
                    tenu = d.pieces[i].m.equals("z") ? .8f : .3f;
                }
                return;
            }
    }

    @Override
    public boolean onInventoryShiftClick(StationView v, int slot, ItemStack s) {
        boolean place = v.hasRoomFor(s);
        for (int i = 0; i < d.cases && !place; i++) {
            ItemStack la = v.state().getItem(SlotRef.of("items", i));
            place = !la.isEmpty() && la.getCount() < la.getMaxStackSize() && ItemStack.isSameItemSameTags(la, s);
        }
        if (place) {
            CompoundTag t = new CompoundTag();
            t.putInt("slot", slot);
            v.sendAction("range", t);
        }
        return true;
    }

    @Override
    public void frame(StationView v, float dt) {
        if (!main.isEmpty() && (tenu -= dt) <= 0) {
            v.releaseNode();
            main = "";
        }
        if (d.petit) v.setLift((float) fr.lapapeterie.mobilier.MeubleBlock.descente(v.level(), v.pos()) * 16);
        if (d.pieces.length == 0) { // plateau, étagère ouverte : tout est toujours à portée
            v.setPlacingVisible(true);
            v.setPlacingReachable(true);
            return;
        }
        if (!(v.level().getBlockEntity(v.pos()) instanceof MeubleEntity e) || e.pose.length != d.pieces.length) return;
        e.anime();
        int voit = 0;
        float sort = 0;
        for (int i = 0; i < d.pieces.length; i++) {
            Def.Piece p = d.pieces[i];
            float o = Math.max(0, e.pose[i]);
            if (o > .02f) voit |= 1 << i;
            v.node(p.g).ifPresent(n -> {
                switch (p.m) {
                    case "z" -> n.moveTo(0, 0, p.a * o, 0);
                    case "g" -> n.moveTo(p.a * o, 0, 0, 0);
                    case "x" -> n.rotateTo(p.a * o, 0, 0, 0);
                    default -> n.rotateTo(0, p.a * o, 0, 0);
                }
            });
            if (p.m.equals("z")) { // un tiroir emporte ce qu'il contient
                v.setSurfaceTransform(i, new Matrix4f().translation(0, 0, p.a * o));
                v.setSurfaceVisible(i, o > .02f);
                sort = Math.max(sort, o);
            }
        }
        if (!d.pieces[0].m.equals("z")) for (int i = 0; i < d.etageres.length; i++) { // une étagère derrière une porte fermée reste hors de portée
            int m = d.devant(i);
            v.setSurfaceVisible(i, m == 0 ? voit != 0 : (voit & m) != 0);
        }
        v.setPlacingVisible(voit != 0);
        v.setPlacingReachable(voit != 0);
        cam += (sort - cam) * Math.min(1, dt * 6);
        v.moveCamera(0, 0, -4 * cam);
    }

    @Override
    public boolean holdsBlock(StationView v) {
        return false;
    }
}

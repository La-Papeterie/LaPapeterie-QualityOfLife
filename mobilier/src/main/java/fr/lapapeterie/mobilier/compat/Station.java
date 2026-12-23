package fr.lapapeterie.mobilier.compat;

import com.pockyl.diegesis.api.Diegesis;
import com.pockyl.diegesis.api.state.ControlSpec;
import com.pockyl.diegesis.api.state.SlotRef;
import com.pockyl.diegesis.api.state.SlotRules;
import com.pockyl.diegesis.api.state.SlotStorage;
import com.pockyl.diegesis.api.state.StationSchema;
import com.pockyl.diegesis.api.station.StationContext;
import com.pockyl.diegesis.api.station.StationLogic;
import com.pockyl.diegesis.api.station.StationType;
import fr.lapapeterie.mobilier.Def;
import fr.lapapeterie.mobilier.MeubleBlock;
import fr.lapapeterie.mobilier.MeubleEntity;
import fr.lapapeterie.mobilier.Mobilier;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/** Nos rangements vus par Diegesis : on ouvre à la main et on pose les objets sur l'étagère, comme avec Hands-On Furniture. */
public final class Station {
    private Station() {}

    public static void init() {
        for (Def d : Def.TOUS) {
            if (!d.station()) continue;
            StationSchema.Builder s = StationSchema.builder().slots("items", d.cases, SlotRules.DEFAULT.placed().kept());
            for (Def.Piece p : d.pieces) s.control(p.g, ControlSpec.toggle(false));
            Diegesis.station(Mobilier.id(d.id)).orientation(StationType.Orientation.BLOCK).schema(s.build())
                    .openWhen((p, pos, state) -> StationType.OpenCondition.DEFAULT.test(p, pos, state) && p.level().getBlockEntity(pos) instanceof MeubleEntity /* sans lui, ce qu'on range serait perdu */ && MeubleBlock.ouvre(p, pos, state))
                    .logic(Logique::new).blocks(Mobilier.BLOCS.get(d.id)).register();
        }
    }

    static final class Logique implements StationLogic {
        private final MeubleEntity e;

        Logique(StationContext c) {
            e = c.blockEntity() instanceof MeubleEntity m ? m : null;
            if (e == null) return;
            c.state().bindSlots("items", SlotStorage.of(e, 0, e.getContainerSize()));
            for (int i = 0; i < e.getContainerSize(); i++) {
                SlotRef r = SlotRef.of("items", i);
                if (c.state().getItem(r).isEmpty() && c.state().getPose(r) != null) c.state().setPose(r, null);
            }
            for (Def.Piece p : e.def().pieces) c.state().setControl(p.g, 0);
        }

        @Override
        public void onClose(StationContext c, Player p) {
            if (e == null) return;
            for (Def.Piece x : e.def().pieces) c.state().setControl(x.g, 0);
            e.ouvrir(0);
            if (e.def().jette) for (int i = 0; i < e.getContainerSize(); i++) c.state().setItem(SlotRef.of("items", i), ItemStack.EMPTY);
        }

        @Override
        public void onCustomAction(StationContext c, Player p, String action, CompoundTag t) {
            if (e == null) return;
            if (action.equals("porte")) {
                int i = t.getInt("n");
                if (i < 0 || i >= e.def().pieces.length) return;
                int m = t.getBoolean("ouvre") ? e.ouvert() | 1 << i : e.ouvert() & ~(1 << i);
                c.state().setControl(e.def().pieces[i].g, m >> i & 1);
                e.ouvrir(m);
            } else if (action.equals("range")) {
                Inventory inv = p.getInventory();
                int n = t.getInt("slot");
                if (n < 0 || n >= inv.items.size() || inv.items.get(n).isEmpty()) return;
                inv.items.set(n, range(c, inv.items.get(n).copy()));
                inv.setChanged();
            }
        }

        private ItemStack range(StationContext c, ItemStack s) {
            for (int tour = 0; tour < 2; tour++)
                for (int i = 0; i < e.getContainerSize() && !s.isEmpty(); i++) {
                    SlotRef r = SlotRef.of("items", i);
                    ItemStack la = c.state().getItem(r);
                    if (tour == 0 ? la.isEmpty() || !ItemStack.isSameItemSameTags(la, s) : !la.isEmpty()) continue;
                    int k = Math.min(s.getMaxStackSize() - la.getCount(), s.getCount());
                    if (k <= 0) continue;
                    c.state().setItem(r, s.copyWithCount(la.getCount() + k));
                    s.shrink(k);
                }
            return s;
        }
    }
}

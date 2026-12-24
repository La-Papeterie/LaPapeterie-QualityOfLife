package fr.lapapeterie.mobilier;

import fr.lapapeterie.vehicules.mts.MtsBridge;
import minecrafttransportsimulator.entities.instances.APart;
import minecrafttransportsimulator.entities.instances.EntityVehicleF_Physics;
import minecrafttransportsimulator.entities.instances.PartGroundDevice;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;

/** Garage : répare la carrosserie et regonfle les pneus des véhicules d'Immersive Vehicles. */
final class Garage {
    private Garage() {}

    static void agit(MeubleEntity e, ServerPlayer p) {
        ServerLevel l = p.serverLevel();
        EntityVehicleF_Physics v = null;
        double min = 1e9;
        Vec3 c = Vec3.atCenterOf(e.getBlockPos());
        for (EntityVehicleF_Physics x : MtsBridge.vehiclesNear(l, c, 9)) {
            double d = MtsBridge.position(x).distanceTo(c);
            if (d < min) {
                min = d;
                v = x;
            }
        }
        String m = v == null ? "Aucun véhicule à moins de 9 blocs" : e.def().gonfle ? gonfle(e, v) : repare(l, e, p, v);
        p.displayClientMessage(Component.literal(m), true);
    }

    private static String gonfle(MeubleEntity e, EntityVehicleF_Physics v) {
        if (!e.alimente()) return fr.lapapeterie.qualityoflife.courant.Appareil.SANS_COURANT;
        int n = 0;
        for (APart a : v.allParts)
            if (a instanceof PartGroundDevice g && g.flatVar.isActive) {
                g.flatVar.setTo(0, true);
                n++;
            }
        e.getLevel().playSound(null, e.getBlockPos(), SoundEvents.FIRE_EXTINGUISH, SoundSource.BLOCKS, .5f, .7f);
        return n == 0 ? "Pneus déjà gonflés" : n + (n > 1 ? " pneus regonflés" : " pneu regonflé");
    }

    /** Un lingot de fer rend 10 % de la solidité. */
    private static String repare(ServerLevel l, MeubleEntity e, ServerPlayer p, EntityVehicleF_Physics v) {
        double max = v.definition.general.health, d = v.damageVar.currentValue;
        if (d <= 0) return "Véhicule en parfait état";
        if (com.minephone.services.ServerAuto.priseEnCharge(l.getServer(), MtsBridge.id(v))) {
            v.damageVar.setTo(0, true);
            l.playSound(null, e.getBlockPos(), SoundEvents.ANVIL_USE, SoundSource.BLOCKS, .4f, 1.3f);
            return "Pris en charge par l'assurance : carrosserie remise à neuf";
        }
        if (!p.getAbilities().instabuild) {
            ItemStack fer = ItemStack.EMPTY;
            for (ItemStack s : p.getInventory().items) if (s.is(Items.IRON_INGOT)) fer = s;
            if (fer.isEmpty()) return "Il faut un lingot de fer pour réparer";
            fer.shrink(1);
        }
        d = Math.max(0, d - max / 10);
        v.damageVar.setTo(d, true);
        l.playSound(null, e.getBlockPos(), SoundEvents.ANVIL_USE, SoundSource.BLOCKS, .4f, 1.3f);
        return "Carrosserie : " + Math.round(100 - 100 * d / max) + " %";
    }
}

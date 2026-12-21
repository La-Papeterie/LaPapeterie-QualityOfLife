package fr.lapapeterie.vehicules.item;

import fr.lapapeterie.vehicules.config.VehiclesConfig;
import fr.lapapeterie.vehicules.mts.MtsBridge;
import fr.lapapeterie.vehicules.registration.RegistrationData;
import minecrafttransportsimulator.entities.instances.EntityVehicleF_Physics;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Locale;

/**
 * Radar mobile (jumelles laser) : viser un véhicule et clic droit pour mesurer
 * sa vitesse et lire sa plaque.
 */
public class RadarMobileItem extends Item {
    /** Cône de visée : environ 6°. */
    private static final double MIN_COS = Math.cos(Math.toRadians(6));

    public RadarMobileItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (level.isClientSide || !(player instanceof ServerPlayer serverPlayer)) {
            return InteractionResultHolder.success(stack);
        }
        player.getCooldowns().addCooldown(this, 20);
        Vec3 eye = player.getEyePosition();
        Vec3 look = player.getLookAngle();
        int range = VehiclesConfig.MOBILE_RADAR_RANGE.get();

        EntityVehicleF_Physics best = null;
        double bestCos = MIN_COS;
        for (EntityVehicleF_Physics vehicle : MtsBridge.vehiclesNear((ServerLevel) level, eye, range)) {
            Vec3 toVehicle = MtsBridge.position(vehicle).add(0, 0.8, 0).subtract(eye);
            double distance = toVehicle.length();
            if (distance < 1) {
                continue;
            }
            double cos = toVehicle.scale(1 / distance).dot(look);
            if (cos > bestCos) {
                bestCos = cos;
                best = vehicle;
            }
        }

        level.playSound(null, player.blockPosition(), SoundEvents.NOTE_BLOCK_PLING.value(), SoundSource.PLAYERS, 0.5F, 2.0F);
        if (best == null) {
            serverPlayer.displayClientMessage(Component.literal("Aucun véhicule dans le viseur.").withStyle(ChatFormatting.GRAY), true);
            return InteractionResultHolder.consume(stack);
        }

        RegistrationData.Registration registration = RegistrationData.get(serverPlayer.server).byVehicle(MtsBridge.id(best));
        double speed = MtsBridge.speedKmh(best);
        int distance = (int) Math.round(MtsBridge.position(best).distanceTo(eye));
        fr.lapapeterie.vehicules.util.Chat.send(serverPlayer, Component.literal("Radar : ").withStyle(ChatFormatting.AQUA)
                .append(Component.literal(String.format(Locale.ROOT, "%.0f km/h", speed)).withStyle(ChatFormatting.YELLOW))
                .append(Component.literal(" à " + distance + " m — " + MtsBridge.modelName(best) + " — ").withStyle(ChatFormatting.GRAY))
                .append(registration != null
                        ? Component.literal(registration.plate).withStyle(ChatFormatting.WHITE)
                        : Component.literal("NON IMMATRICULÉ").withStyle(ChatFormatting.RED)));
        return InteractionResultHolder.consume(stack);
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.literal("Visez un véhicule et faites clic droit").withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.literal("pour mesurer sa vitesse et lire sa plaque.").withStyle(ChatFormatting.GRAY));
    }
}

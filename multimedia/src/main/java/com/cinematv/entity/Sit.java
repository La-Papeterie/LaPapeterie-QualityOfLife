package com.cinematv.entity;

import com.cinematv.CinemaTV;
import com.minephone.skills.ServerSkills;
import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

/** S'asseoir n'importe où (touche X), et les toilettes. Remplace le mod Sitting Plus. */
public final class Sit {
    private Sit() {}

    public static final ResourceLocation PACKET = new ResourceLocation(CinemaTV.MODID, "sit");
    public static final String KEY_NAME = "key.multimedia.sit";
    /** KEY : touche X. NEXT, PREVIOUS : change de position. */
    public static final int KEY = 0, NEXT = 1, PREVIOUS = 2;
    public static final SoundEvent FART = SoundEvent.createVariableRangeEvent(new ResourceLocation(CinemaTV.MODID, "toilet.fart"));

    public static void register() {
        Registry.register(BuiltInRegistries.SOUND_EVENT, FART.getLocation(), FART);
        ServerPlayNetworking.registerGlobalReceiver(PACKET, (server, p, h, buf, rs) -> {
            int a = buf.readByte();
            server.execute(() -> handle(p, a));
        });
    }

    public static FriendlyByteBuf packet(int action) {
        FriendlyByteBuf b = PacketByteBufs.create();
        b.writeByte(action);
        return b;
    }

    private static void handle(ServerPlayer p, int action) {
        if (com.minephone.sante.ServerSante.inconscient(p) || com.minephone.justice.ServerJustice.menotte(p)) return;
        if (p.getVehicle() instanceof SeatEntity seat) {
            if (action == KEY) {
                if (seat.style() == SeatEntity.TOILET) fart(p, seat);
                else if (!change(p, seat)) p.stopRiding();
            } else if (seat.lying()) seat.style(SeatEntity.BACK + Math.floorMod(seat.style() - SeatEntity.BACK + (action == NEXT ? 1 : -1), 3));
            else if (seat.style() >= SeatEntity.TAILOR && seat.style() <= SeatEntity.KNEES)
                seat.style(Math.floorMod(seat.style() - 1 + (action == NEXT ? 1 : -1), 3) + 1);
            return;
        }
        if (action != KEY || p.isPassenger() || p.isSpectator() || p.isSleeping() || !p.isAlive() || !p.onGround() || p.isInWater()) return;
        if (p.pick(4, 1, false) instanceof net.minecraft.world.phys.BlockHitResult h && h.getType() != net.minecraft.world.phys.HitResult.Type.MISS && lieOn(p, h.getBlockPos())) return;
        boolean edge = edge(p);
        if (!SeatEntity.ground(p, edge ? SeatEntity.EDGE : SeatEntity.TAILOR + p.getRandom().nextInt(3))) return;
        Component up = Component.keybind(KEY_NAME).append(" : se lever");
        ((SeatEntity) p.getVehicle()).hint(edge ? up : Component.keybind("key.left").append(" / ").append(Component.keybind("key.right")).append(" : changer de position · ").append(up));
    }

    /** Meuble où l'on peut s'allonger. */
    private static boolean lieOn(ServerPlayer p, BlockPos at) {
        BlockPos b = p.level().getBlockEntity(at) instanceof fr.lapapeterie.mobilier.PartieBlock.Entite e && e.maitre() != null ? e.maitre() : at;
        return fr.lapapeterie.mobilier.MeubleBlock.allonge(p.level().getBlockState(b), p.level(), b, p, at);
    }

    /** Assis sur un canapé : on s'allonge ; allongé sur un canapé : on se rassoit. */
    private static boolean change(ServerPlayer p, SeatEntity seat) {
        BlockPos at = seat.blockPosition();
        var s = p.level().getBlockState(at);
        if (!(s.getBlock() instanceof fr.lapapeterie.mobilier.MeubleBlock m) || m.def.couche <= 0 || m.def.assise <= 0) return false;
        boolean lying = seat.lying();
        p.stopRiding();
        seat.discard();
        if (lying ? !SeatEntity.sit(p.level(), at, p, m.def.assise / 16, s.getValue(fr.lapapeterie.mobilier.MeubleBlock.FACING)) : !lieOn(p, at))
            SeatEntity.sit(p.level(), at, p, m.def.assise / 16, s.getValue(fr.lapapeterie.mobilier.MeubleBlock.FACING));
        return true;
    }

    /** Le vide commence juste devant les pieds : on laisse pendre ses jambes. */
    private static boolean edge(ServerPlayer p) {
        Vec3 f = p.position().add(Vec3.directionFromRotation(0, p.getYRot()).scale(0.55));
        BlockPos below = BlockPos.containing(f.x, p.getY() - 0.4, f.z);
        return p.level().getBlockState(below).getCollisionShape(p.level(), below).isEmpty()
                && p.level().getBlockState(below.above()).getCollisionShape(p.level(), below.above()).isEmpty();
    }

    // ------------------------------------------------------------------ toilettes

    public static void toilet(Level level, BlockPos pos, ServerPlayer p, double height, Direction facing) {
        if (!SeatEntity.sit(level, pos, p, height, facing, SeatEntity.TOILET)) return;
        boolean went = ServerSkills.relieve(p);
        if (went) {
            level.playSound(null, pos, SoundEvents.WATER_AMBIENT, SoundSource.PLAYERS, 0.5f, 1.5f);
            fart(p, (SeatEntity) p.getVehicle());
        }
        ((SeatEntity) p.getVehicle()).hint(Component.literal(went ? "Ça va mieux ! " : "").append(Component.keybind(KEY_NAME)).append(" : péter · ")
                .append(Component.keybind("key.sneak")).append(" : se lever"));
    }

    private static void fart(ServerPlayer p, SeatEntity seat) {
        if (!seat.push()) return;
        ServerLevel l = p.serverLevel();
        l.playSound(null, seat.getX(), seat.getY(), seat.getZ(), FART, SoundSource.PLAYERS, 1, 0.85f + p.getRandom().nextFloat() * 0.35f);
        Vec3 b = Vec3.directionFromRotation(0, seat.getYRot()).scale(-0.25);
        l.sendParticles(new net.minecraft.core.particles.DustParticleOptions(new Vector3f(0.62f, 0.66f, 0.32f), 1.3f),
                seat.getX() + b.x, seat.getY() + 0.1, seat.getZ() + b.z, 9, 0.16, 0.06, 0.16, 0.01);
    }
}

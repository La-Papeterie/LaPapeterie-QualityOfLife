package com.cinematv.entity;

import com.cinematv.CinemaTV;
import com.cinematv.block.DecorBlock;
import com.minephone.skills.ToiletBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundAddEntityPacket;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Entité invisible sur laquelle le joueur "s'assoit" : siège du décor, toilettes, ou le sol. Disparaît dès qu'il se lève. */
public class SeatEntity extends Entity {
    /** Position du joueur (voir {@code Sitting}, PersoManager). De TAILOR à KNEES : au sol. EDGE : au bord du vide. */
    public static final int CHAIR = 0, TAILOR = 1, STRETCHED = 2, KNEES = 3, EDGE = 4, TOILET = 5;
    /** Allongé : sur le dos, sur le côté, sur le ventre. L'entité est sous la tête, les pieds vers son avant. */
    public static final int BACK = 6, SIDE = 7, BELLY = 8;
    /** Dans la baignoire : hanches au fond, dos incliné, nuque sur le rebord. L'entité est sous les hanches, les pieds vers son avant. */
    public static final int BATH = 9;
    /** Durée d'un pet (ticks), animation comprise. */
    public static final int PUSH = 26;

    private static final EntityDataAccessor<Integer> STYLE = SynchedEntityData.defineId(SeatEntity.class, EntityDataSerializers.INT);
    /** Compte les pets : chaque changement lance l'animation. */
    private static final EntityDataAccessor<Integer> PUSHES = SynchedEntityData.defineId(SeatEntity.class, EntityDataSerializers.INT);

    private int pushedAt = -1000;
    private Component hint;

    public SeatEntity(EntityType<?> type, Level level) {
        super(type, level);
        noPhysics = true;
    }

    /** Assoit le joueur sur le siège en pos (hauteur de l'assise en blocs). */
    public static boolean sit(Level level, BlockPos pos, Player player, double seatHeight, Direction facing) {
        return sit(level, pos, player, seatHeight, facing, CHAIR);
    }

    public static boolean sit(Level level, BlockPos pos, Player player, double seatHeight, Direction facing, int style) {
        if (player.isPassenger()) return false;
        if (!level.getEntitiesOfClass(SeatEntity.class, new AABB(pos)).isEmpty()) return false;
        player.setYRot(facing.toYRot());
        player.setYHeadRot(facing.toYRot());
        return put(level, new Vec3(pos.getX() + 0.5, pos.getY() + seatHeight, pos.getZ() + 0.5), player, facing.toYRot(), style);
    }

    /** Assoit le joueur sur le sol, là où il est ; au bord du vide, les hanches reculent sur le bloc. */
    public static boolean ground(Player player, int style) {
        if (player.isPassenger()) return false;
        Vec3 at = player.position(), back = Vec3.directionFromRotation(0, player.getYRot()).scale(-0.05);
        for (int i = 0; style == EDGE && i < 10 && !solid(player.level(), at.subtract(back.scale(3))); i++) at = at.add(back);
        return put(player.level(), at, player, player.getYRot(), style);
    }

    private static boolean solid(Level level, Vec3 at) {
        BlockPos below = BlockPos.containing(at.x, at.y - 0.1, at.z);
        return !level.getBlockState(below).getCollisionShape(level, below).isEmpty();
    }

    private static boolean put(Level level, Vec3 at, Player player, float yaw, int style) {
        SeatEntity seat = new SeatEntity(CinemaTV.SEAT.get(), level);
        seat.setPos(at);
        seat.setYRot(yaw);
        seat.entityData.set(STYLE, style);
        level.addFreshEntity(seat);
        return player.startRiding(seat);
    }

    /** Allonge le joueur, la tête en {@code at} (dessus du matelas). */
    public static boolean lie(Level level, Vec3 at, Player player, float yaw) {
        if (player.isPassenger() || !level.getEntitiesOfClass(SeatEntity.class, new AABB(at, at).inflate(0.3)).isEmpty()) return false;
        player.setYRot(yaw);
        player.setYHeadRot(yaw);
        return put(level, at, player, yaw, BACK);
    }

    /** Installe le joueur dans une baignoire, les hanches en {@code at}. */
    public static boolean bath(Level level, Vec3 at, Player player, float yaw) {
        if (player.isPassenger() || !level.getEntitiesOfClass(SeatEntity.class, new AABB(at, at).inflate(0.5)).isEmpty()) return false;
        player.setYRot(yaw);
        player.setYHeadRot(yaw);
        return put(level, at, player, yaw, BATH);
    }

    public boolean lying() {
        return style() >= BACK && style() <= BELLY;
    }

    /** Client : passage de la position debout à allongée, 0 à 1. */
    public float lying(float partial) {
        float p = Mth.clamp((tickCount + partial) / 14, 0, 1);
        return lying() ? p * p * (3 - 2 * p) : 0;
    }

    /** Touches utiles, montrées au joueur une fois assis. */
    public void hint(Component text) {
        hint = text;
    }

    public int style() {
        return entityData.get(STYLE);
    }

    public void style(int s) {
        entityData.set(STYLE, s);
    }

    /** Assis par terre (et non sur un meuble). */
    public boolean onGroundSeat() {
        return style() >= TAILOR && style() <= EDGE;
    }

    /** Vrai si un nouveau pet part. */
    public boolean push() {
        if (tickCount - pushedAt < PUSH) return false;
        pushedAt = tickCount;
        entityData.set(PUSHES, entityData.get(PUSHES) + 1);
        return true;
    }

    /** Avancement du pet, 0 à 1 ; 0 au repos. */
    public float push(float partial) {
        float p = (tickCount - pushedAt + partial) / PUSH;
        return p < 0 || p >= 1 ? 0 : p;
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        super.onSyncedDataUpdated(key);
        if (PUSHES.equals(key) && level().isClientSide && entityData.get(PUSHES) > 0) pushedAt = tickCount;
    }

    private boolean held() {
        if (onGroundSeat()) // toute l'emprise du joueur : au bord, le bloc n'est pas sous son centre
            return level().getBlockCollisions(this, new AABB(getX() - 0.3, getY() - 0.1, getZ() - 0.3, getX() + 0.3, getY() + 0.01, getZ() + 0.3)).iterator().hasNext();
        var b = level().getBlockState(blockPosition()).getBlock();
        return b instanceof DecorBlock || b instanceof ToiletBlock || b instanceof fr.lapapeterie.mobilier.MeubleBlock || b instanceof fr.lapapeterie.mobilier.PartieBlock;
    }

    @Override
    public void tick() {
        super.tick();
        // Minecraft affiche son propre message quand on monte : le nôtre passe juste après
        if (hint != null && tickCount == 4 && getFirstPassenger() instanceof Player p) p.displayClientMessage(hint, true);
        if (style() == BATH && !level().isClientSide && getFirstPassenger() instanceof Player p) p.setAirSupply(p.getMaxAirSupply()); // la tête est hors de l'eau, même baignoire pleine
        if (!level().isClientSide && (getPassengers().isEmpty() || !held())) {
            ejectPassengers();
            discard();
        }
    }

    @Override
    public double getPassengersRidingOffset() {
        // Le joueur assis a les cuisses ~0,625 au-dessus de ses pieds, et Minecraft le décale déjà de -0,35.
        return lying() ? -1.025 : -0.275; // allongé, les yeux sont au ras de l'oreiller
    }

    /** Par terre et aux toilettes, le corps reste tourné comme le siège : seule la tête suit le regard. */
    private void face(Entity e) {
        if (style() == CHAIR) return;
        e.setYBodyRot(getYRot());
        float d = Mth.wrapDegrees(e.getYRot() - getYRot()), turn = Mth.clamp(d, -105, 105) - d;
        e.yRotO += turn;
        e.setYRot(e.getYRot() + turn);
        e.setYHeadRot(e.getYRot());
    }

    @Override
    protected void positionRider(Entity e, MoveFunction move) {
        super.positionRider(e, move);
        face(e);
    }

    @Override
    public void onPassengerTurned(Entity e) {
        face(e);
    }

    @Override
    public Vec3 getDismountLocationForPassenger(LivingEntity e) {
        return onGroundSeat() ? position() : super.getDismountLocationForPassenger(e);
    }

    @Override
    protected void defineSynchedData() {
        entityData.define(STYLE, CHAIR);
        entityData.define(PUSHES, 0);
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {}

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {}

    @Override
    public boolean shouldBeSaved() {
        return false;
    }

    @Override
    public Packet<ClientGamePacketListener> getAddEntityPacket() {
        return new ClientboundAddEntityPacket(this);
    }
}

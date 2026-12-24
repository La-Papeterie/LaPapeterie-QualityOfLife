package com.electricity.bord;

import com.electricity.ElectricityMod;
import com.electricity.block.Synced;
import java.util.Map;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Clearable;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

public class EtabliEntity extends Synced implements Clearable {
    /** Durée du montage, en ticks. */
    public static final int MONTAGE = 50;
    /** Moteur posé sur le berceau. */
    public ItemStack moteur = ItemStack.EMPTY;
    /** Heure du jeu où le montage a commencé. */
    public long debut = -MONTAGE;

    public EtabliEntity(BlockPos p, BlockState s) { super(ElectricityMod.ETABLI_ENTITY, p, s); }

    public static boolean moteur(ItemStack s) { return s.is(ElectricityMod.HORS_BORD.asItem()) || s.is(ElectricityMod.ARBRE.asItem()); }

    public boolean monte(Level l) { return l.getGameTime() - debut >= MONTAGE; }

    void pose(ItemStack s, boolean montage) {
        moteur = s;
        debut = montage ? level.getGameTime() : level.getGameTime() - MONTAGE;
        sync();
    }

    public static int possede(Player p, Item i) {
        int n = 0;
        for (ItemStack s : p.getInventory().items) if (s.is(i) && !s.hasTag()) n += s.getCount();
        return n;
    }

    /** Demande d'un joueur : fabrique un moteur, ou change le réglage de celui du berceau en ne payant que la différence. */
    public static void handle(ServerPlayer p, CompoundTag t) {
        BlockPos pos = BlockPos.of(t.getLong("pos"));
        if (!p.level().isLoaded(pos) || !(p.level().getBlockEntity(pos) instanceof EtabliEntity e) || Navire.monde(p.level(), pos, Vec3.atCenterOf(pos)).distanceTo(p.getEyePosition()) > 8 || !e.monte(p.level())) return;
        boolean arbre = e.moteur.isEmpty() ? t.getBoolean("arbre") : e.moteur.is(ElectricityMod.ARBRE.asItem());
        Reglage r = Reglage.de(arbre, t.getInt("ch"), t.getInt("vmax"));
        Map<Item, Integer> prix = prix(e.moteur, arbre, r);
        if (!p.getAbilities().instabuild) {
            for (var x : prix.entrySet()) if (possede(p, x.getKey()) < x.getValue()) {
                Bord.dit(p, "Il manque des matériaux", ChatFormatting.RED);
                return;
            }
            for (var x : prix.entrySet()) {
                int reste = x.getValue();
                for (ItemStack s : p.getInventory().items) if (reste > 0 && s.is(x.getKey()) && !s.hasTag()) {
                    int n = Math.min(reste, s.getCount());
                    s.shrink(n);
                    reste -= n;
                }
            }
        }
        e.pose(r.pose(new ItemStack(arbre ? ElectricityMod.ARBRE : ElectricityMod.HORS_BORD)), true);
        p.level().playSound(null, pos, SoundEvents.SMITHING_TABLE_USE, SoundSource.BLOCKS, 0.7F, 0.9F);
    }

    public static Map<Item, Integer> prix(ItemStack pose, boolean arbre, Reglage r) {
        Map<Item, Integer> m = r.prix(arbre);
        if (!pose.isEmpty()) {
            Map<Item, Integer> deja = Reglage.lit(pose, arbre).prix(arbre);
            m.replaceAll((i, n) -> Math.max(0, n - deja.getOrDefault(i, 0)));
            m.values().removeIf(n -> n == 0);
        }
        return m;
    }

    @Override public void clearContent() { moteur = ItemStack.EMPTY; }

    @Override
    protected void saveAdditional(CompoundTag t) {
        super.saveAdditional(t);
        t.put("Moteur", moteur.save(new CompoundTag()));
        t.putLong("Debut", debut);
    }

    @Override
    public void load(CompoundTag t) {
        moteur = ItemStack.of(t.getCompound("Moteur"));
        debut = t.getLong("Debut");
        super.load(t);
    }
}

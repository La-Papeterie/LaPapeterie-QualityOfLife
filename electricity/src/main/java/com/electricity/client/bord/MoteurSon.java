package com.electricity.client.bord;

import com.electricity.ElectricityMod;
import com.electricity.bord.Navire;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.Vec3;

/** Sifflement d'un moteur électrique : plus aigu et plus fort avec le régime. */
final class MoteurSon extends AbstractTickableSoundInstance {
    private static final Map<BlockEntity, MoteurSon> EN_COURS = new WeakHashMap<>();
    private final BlockEntity be;

    private MoteurSon(BlockEntity be) {
        super(ElectricityMod.MOTEUR, SoundSource.BLOCKS, SoundInstance.createUnseededRandom());
        this.be = be;
        looping = true;
        delay = 0;
        volume = 0.01F;
        place();
    }

    private static float regime(BlockEntity be) {
        BordClient.Etat e = BordClient.etat(be);
        BordClient.Etage m = e == null ? null : e.moteur(be.getBlockPos());
        return m == null ? 0 : Math.abs(m.regime());
    }

    static void veille(BlockEntity be) {
        MoteurSon s = EN_COURS.get(be);
        if (s != null && !s.isStopped() || regime(be) < 0.02F) return;
        EN_COURS.put(be, s = new MoteurSon(be));
        Minecraft.getInstance().getSoundManager().play(s);
    }

    private void place() {
        Vec3 p = Navire.monde(be.getLevel(), be.getBlockPos(), Vec3.atCenterOf(be.getBlockPos()));
        x = p.x;
        y = p.y;
        z = p.z;
    }

    @Override
    public void tick() {
        if (be.isRemoved() || Minecraft.getInstance().level != be.getLevel()) {
            stop();
            return;
        }
        float r = regime(be);
        volume += ((r < 0.02F ? 0 : 0.10F + 0.32F * r) - volume) * 0.25F;
        pitch += (0.55F + 1.05F * r - pitch) * 0.3F;
        place();
        if (r < 0.02F && volume < 0.01F) stop();
    }
}

package com.electricity.client.bord;

import com.electricity.ElectricityMod;
import com.electricity.bord.HorsBordEntity;
import com.electricity.bord.Navire;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Camera;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.particle.TextureSheetParticle;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/** Écume du sillage : une nappe lisse posée à plat sur l'eau, qui s'étale et s'efface. */
final class Ecume extends TextureSheetParticle {
    private final float grand, tourne;

    private Ecume(ClientLevel l, double x, double y, double z, double dx, double force, double dz) {
        super(l, x, y, z);
        xd = dx;
        zd = dz;
        yd = 0;
        hasPhysics = false;
        lifetime = 30 + random.nextInt(35);
        grand = (float) (0.35 + 0.75 * force) * (0.8F + random.nextFloat() * 0.5F);
        quadSize = 0.18F;
        tourne = random.nextFloat() * Mth.TWO_PI;
        alpha = 0;
    }

    @Override
    public void tick() {
        xo = x;
        yo = y;
        zo = z;
        if (age++ >= lifetime) {
            remove();
            return;
        }
        x += xd;
        z += zd;
        xd *= 0.93;
        zd *= 0.93;
        float t = age / (float) lifetime;
        quadSize = 0.18F + (grand - 0.18F) * (float) Math.sqrt(t);
        alpha = 0.62F * Math.min(1, t * 8) * (1 - t) * (1 - t);
    }

    @Override
    public void render(VertexConsumer v, Camera c, float pt) {
        Vec3 o = c.getPosition();
        float px = (float) (Mth.lerp(pt, xo, x) - o.x), py = (float) (y - o.y), pz = (float) (Mth.lerp(pt, zo, z) - o.z);
        int light = getLightColor(pt);
        float[][] uv = {{getU0(), getV0()}, {getU0(), getV1()}, {getU1(), getV1()}, {getU1(), getV0()}};
        for (int i = 0; i < 4; i++) {
            float a = tourne + i * Mth.HALF_PI;
            v.vertex(px + Mth.cos(a) * quadSize * 1.414F, py, pz - Mth.sin(a) * quadSize * 1.414F).uv(uv[i][0], uv[i][1]).color(rCol, gCol, bCol, alpha).uv2(light).endVertex();
        }
    }

    @Override public ParticleRenderType getRenderType() { return ParticleRenderType.PARTICLE_SHEET_TRANSLUCENT; }

    record Fabrique(SpriteSet images) implements ParticleProvider<SimpleParticleType> {
        @Override
        public Particle createParticle(SimpleParticleType t, ClientLevel l, double x, double y, double z, double dx, double dy, double dz) {
            Ecume e = new Ecume(l, x, y, z, dx, dy, dz);
            e.pickSprite(images);
            return e;
        }
    }

    /** Remous derrière l'hélice et moustaches du sillage, plus larges avec la vitesse. */
    static void sillage(HorsBordEntity h, int ticks) {
        BordClient.Etat e = BordClient.etat(h);
        BordClient.Etage m = e == null ? null : e.moteur(h.getBlockPos());
        if (m == null || !m.eau() || Math.abs(m.regime()) < 0.04F) return;
        var l = (ClientLevel) h.getLevel();
        Vec3 p = Navire.monde(l, h.getBlockPos(), h.helice()), d = Navire.dirMonde(l, h.getBlockPos(), h.direction(e.barre)).scale(-Math.signum(m.regime()));
        BlockPos b = BlockPos.containing(p);
        for (int i = 0; i < 4 && l.getFluidState(b.above()).is(FluidTags.WATER); i++) b = b.above();
        var f = l.getFluidState(b);
        if (!f.is(FluidTags.WATER)) return;
        double y = b.getY() + f.getHeight(l, b) + 0.015, r = Math.abs(m.regime()), v = Math.min(1, Math.abs(e.kmh) / 45);
        Vec3 c = new Vec3(-d.z, 0, d.x);
        int n = r > 0.5 ? 3 : r > 0.2 ? 2 : ticks % 2;
        for (int i = 0; i < n; i++) {
            double w = (l.random.nextDouble() - 0.5) * 0.9, s = 0.4 + l.random.nextDouble() * 0.5;
            l.addParticle(ElectricityMod.ECUME, p.x + d.x * s + c.x * w, y + l.random.nextDouble() * 0.01, p.z + d.z * s + c.z * w, d.x * 0.10 * r + c.x * w * 0.04, r, d.z * 0.10 * r + c.z * w * 0.04);
        }
        if (v > 0.15) for (int k = -1; k <= 1; k += 2)
            l.addParticle(ElectricityMod.ECUME, p.x + c.x * k * 0.9, y, p.z + c.z * k * 0.9, c.x * k * (0.05 + 0.12 * v), v * 0.8, c.z * k * (0.05 + 0.12 * v));
    }
}

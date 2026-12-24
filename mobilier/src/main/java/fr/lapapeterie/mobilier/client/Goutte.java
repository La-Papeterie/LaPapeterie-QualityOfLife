package fr.lapapeterie.mobilier.client;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.particle.TextureSheetParticle;

/** Goutte de l'arrosoir : fine et lisse, elle tombe et s'efface au sol. */
final class Goutte extends TextureSheetParticle {
    Goutte(ClientLevel l, double x, double y, double z, double dx, double dy, double dz, SpriteSet s) {
        super(l, x, y, z);
        pickSprite(s);
        setSize(.02f, .02f);
        quadSize = .014f + random.nextFloat() * .016f;
        gravity = .9f;
        lifetime = 14 + random.nextInt(8);
        alpha = .8f;
        xd = dx;
        yd = dy - .05;
        zd = dz;
    }

    @Override
    public void tick() {
        super.tick();
        if (onGround) remove();
    }

    @Override
    public ParticleRenderType getRenderType() {
        return ParticleRenderType.PARTICLE_SHEET_TRANSLUCENT;
    }
}

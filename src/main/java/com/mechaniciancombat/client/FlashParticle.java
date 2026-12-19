package com.mechaniciancombat.client;

import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.TextureSheetParticle;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.particles.SimpleParticleType;

/** Five-frame authored Veritas flash, played across the one-second lifetime. */
public final class FlashParticle extends TextureSheetParticle {
	private static final int FRAME_COUNT = 5;
	private static final int LIFETIME = 20;

	private final SpriteSet provider;

	private FlashParticle(ClientLevel world, double x, double y, double z,
						  SpriteSet provider) {
		super(world, x, y, z);
		this.provider = provider;
		this.lifetime = LIFETIME;
		this.quadSize = 3.0F;
		this.xd = 0.0D;
		this.yd = 0.0D;
		this.zd = 0.0D;
		this.gravity = 0.0F;
		this.hasPhysics = false;
		updateSprite();
	}

	private void updateSprite() {
		int frame = Math.min(FRAME_COUNT - 1,
				(int) ((long) this.age * FRAME_COUNT / LIFETIME));
		this.setSprite(this.provider.get(frame, FRAME_COUNT - 1));
	}

	@Override
	public void tick() {
		super.tick();
		updateSprite();
	}

	@Override
	public ParticleRenderType getRenderType() {
		return ParticleRenderType.PARTICLE_SHEET_TRANSLUCENT;
	}

	@Override
	protected int getLightColor(float tickDelta) {
		return LightTexture.FULL_BRIGHT;
	}

	public record Factory(SpriteSet provider)
			implements ParticleProvider<SimpleParticleType> {
		@Override
		public FlashParticle createParticle(SimpleParticleType type,
											ClientLevel world,
											double x, double y, double z,
											double vx, double vy, double vz) {
			return new FlashParticle(world, x, y, z, this.provider);
		}
	}
}

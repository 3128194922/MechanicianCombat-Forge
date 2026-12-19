package com.mechaniciancombat.client;

import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.TextureSheetParticle;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.particles.SimpleParticleType;

/**
 * Legacy nine-frame thunder used at the hammer locator while GH-EX charges.
 * This is deliberately separate from the new big_thunder1/2 impact variants.
 */
public final class ThunderBigChargeParticle
		extends TextureSheetParticle {
	private static final int FRAME_COUNT = 9;
	private static final int FRAMES_PER_SECOND = 12;
	private static final int LIFETIME = 20;

	private final SpriteSet provider;
	private final TextureAtlasSprite[] frames;

	private ThunderBigChargeParticle(ClientLevel world, double x,
			double y, double z, SpriteSet provider, TextureAtlasSprite[] frames) {
		super(world, x, y, z);
		this.provider = provider;
		this.frames = frames;
		this.lifetime = LIFETIME;
		this.quadSize = 16.0F;
		this.xd = 0.0D;
		this.yd = 0.0D;
		this.zd = 0.0D;
		this.gravity = 0.0F;
		this.hasPhysics = false;
		updateSprite();
	}

	private void updateSprite() {
		int frame = Math.min(FRAME_COUNT - 1,
				this.age * FRAMES_PER_SECOND / 20);
		TextureAtlasSprite sprite = this.frames == null ? null : this.frames[frame];
		this.setSprite(sprite == null
				? this.provider.get(frame, FRAME_COUNT - 1)
				: sprite);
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
		public ThunderBigChargeParticle createParticle(
				SimpleParticleType type, ClientLevel world,
				double x, double y, double z,
				double vx, double vy, double vz) {
			return new ThunderBigChargeParticle(world, x, y, z,
					this.provider, loadFrames(this.provider));
		}
	}

	private static TextureAtlasSprite[] loadFrames(SpriteSet provider) {
		TextureAtlasSprite[] result = new TextureAtlasSprite[FRAME_COUNT];
		for (int frame = 0; frame < FRAME_COUNT; frame++) {
			result[frame] = provider.get(frame, FRAME_COUNT - 1);
		}
		return result;
	}
}

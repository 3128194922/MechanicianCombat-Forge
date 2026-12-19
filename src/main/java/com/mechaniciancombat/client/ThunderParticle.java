package com.mechaniciancombat.client;

import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.TextureSheetParticle;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.particles.SimpleParticleType;

/** Veritas ATK_3 thunder flash using the authored 7-frame sheet. */
public final class ThunderParticle extends TextureSheetParticle {
	private static final int FRAME_COUNT = 7;
	private static final int FRAME_STEP_TICKS = 2; // 10 FPS at 20 TPS
	private static final int LIFETIME = 20;

	private final SpriteSet provider;
	private final TextureAtlasSprite[] frames;

	private ThunderParticle(ClientLevel world, double x, double y, double z,
							SpriteSet provider, TextureAtlasSprite[] frames) {
		super(world, x, y, z);
		this.provider = provider;
		this.frames = frames;
		this.lifetime = LIFETIME;
		this.quadSize = 6.0F;
		this.xd = 0.0D;
		this.yd = 0.0D;
		this.zd = 0.0D;
		this.gravity = 0.0F;
		this.hasPhysics = false;
		updateSprite();
	}

	private void updateSprite() {
		int frame = Math.min(FRAME_COUNT - 1, this.age / FRAME_STEP_TICKS);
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

	public record Factory(SpriteSet provider) implements ParticleProvider<SimpleParticleType> {
		@Override
		public ThunderParticle createParticle(SimpleParticleType type, ClientLevel world,
											  double x, double y, double z,
											  double vx, double vy, double vz) {
			return new ThunderParticle(world, x, y, z, this.provider,
					loadFrames(this.provider,
							world.getRandom().nextInt(2)));
		}
	}

	private static TextureAtlasSprite[] loadFrames(SpriteSet provider,
			int variant) {
		TextureAtlasSprite[] result = new TextureAtlasSprite[FRAME_COUNT];
		int base = 7 + variant * FRAME_COUNT;
		for (int frame = 0; frame < FRAME_COUNT; frame++) {
			result[frame] = provider.get(base + frame, 20);
		}
		return result;
	}
}

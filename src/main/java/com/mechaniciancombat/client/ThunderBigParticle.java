package com.mechaniciancombat.client;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.particle.TextureSheetParticle;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.core.particles.SimpleParticleType;

/** GH-EX 命中/落地的大雷击，9 帧、12 FPS，随机使用两套大雷贴图。 */
public final class ThunderBigParticle extends TextureSheetParticle {
	private static final int FRAME_COUNT = 9;
	private static final int FRAMES_PER_SECOND = 12;
	private final SpriteSet sprites;
	private final int baseFrame;

	private ThunderBigParticle(ClientLevel level, double x, double y, double z,
							   SpriteSet sprites, int variant) {
		super(level, x, y, z);
		this.sprites = sprites;
		this.baseFrame = 9 + variant * FRAME_COUNT;
		lifetime = 20;
		quadSize = 16.0F;
		xd = yd = zd = 0.0D;
		gravity = 0.0F;
		hasPhysics = false;
		updateSprite();
	}

	private void updateSprite() {
		int frame = Math.min(FRAME_COUNT - 1, age * FRAMES_PER_SECOND / 20);
		setSprite(sprites.get(baseFrame + frame, 26));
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
	protected int getLightColor(float partialTick) {
		return LightTexture.FULL_BRIGHT;
	}

	public record Factory(SpriteSet sprites) implements ParticleProvider<SimpleParticleType> {
		@Override
		public ThunderBigParticle createParticle(SimpleParticleType type, ClientLevel level,
												 double x, double y, double z,
												 double vx, double vy, double vz) {
			return new ThunderBigParticle(level, x, y, z, sprites,
					level.random.nextInt(2));
		}
	}
}

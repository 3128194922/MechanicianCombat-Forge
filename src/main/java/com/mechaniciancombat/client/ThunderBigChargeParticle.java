package com.mechaniciancombat.client;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.particle.TextureSheetParticle;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.core.particles.SimpleParticleType;

/** GH-EX 蓄力阶段附着在锤头的 9 帧雷光。 */
public final class ThunderBigChargeParticle extends TextureSheetParticle {
	private static final int FRAME_COUNT = 9;
	private static final int FRAMES_PER_SECOND = 12;
	private final SpriteSet sprites;

	private ThunderBigChargeParticle(ClientLevel level, double x, double y, double z,
									 SpriteSet sprites) {
		super(level, x, y, z);
		this.sprites = sprites;
		lifetime = 20;
		quadSize = 16.0F;
		xd = yd = zd = 0.0D;
		gravity = 0.0F;
		hasPhysics = false;
		updateSprite();
	}

	private void updateSprite() {
		int frame = Math.min(FRAME_COUNT - 1, age * FRAMES_PER_SECOND / 20);
		setSprite(sprites.get(frame, FRAME_COUNT - 1));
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
		public ThunderBigChargeParticle createParticle(SimpleParticleType type, ClientLevel level,
													   double x, double y, double z,
													   double vx, double vy, double vz) {
			return new ThunderBigChargeParticle(level, x, y, z, sprites);
		}
	}
}

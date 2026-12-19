package com.mechaniciancombat.client;

import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.TextureSheetParticle;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.particles.SimpleParticleType;

/**
 * Vanilla {@code DUST_PILLAR} physics tinted with the Kinetic Sword EX pull
 * ring's three signature cyan/mint/ice colors.
 */
public final class KineticSwordDustPillarParticle extends TextureSheetParticle {
	private static final float[][] PALETTE = {
			{77.0F / 255.0F, 190.0F / 255.0F, 190.0F / 255.0F},
			{125.0F / 255.0F, 215.0F / 255.0F, 190.0F / 255.0F},
			{216.0F / 255.0F, 237.0F / 255.0F, 237.0F / 255.0F}
	};

	private KineticSwordDustPillarParticle(ClientLevel world, double x, double y,
										   double z, double vy,
										   SpriteSet provider) {
		super(world, x, y, z);
		this.setSpriteFromAge(provider);
		this.gravity = 1.0F;
		/** 1 MC pixel square (1/16 block full width = 1/32 block half-extent). */
		this.quadSize = 1.0F / 32.0F;
		this.hasPhysics = true;
		this.xd = this.random.nextGaussian() / 30.0D;
		this.yd = vy + this.random.nextGaussian() / 2.0D;
		this.zd = this.random.nextGaussian() / 30.0D;
		this.lifetime = 20 + this.random.nextInt(20);
		float[] rgb = PALETTE[this.random.nextInt(PALETTE.length)];
		float shade = 0.94F + this.random.nextFloat() * 0.12F;
		this.rCol = Math.min(1.0F, rgb[0] * shade);
		this.gCol = Math.min(1.0F, rgb[1] * shade);
		this.bCol = Math.min(1.0F, rgb[2] * shade);
	}

	@Override
	public ParticleRenderType getRenderType() {
		return ParticleRenderType.PARTICLE_SHEET_OPAQUE;
	}

	@Override
	protected int getLightColor(float tickDelta) {
		return LightTexture.FULL_BRIGHT;
	}

	public record Factory(SpriteSet provider)
			implements ParticleProvider<SimpleParticleType> {
		@Override
		public KineticSwordDustPillarParticle createParticle(
				SimpleParticleType type, ClientLevel world,
				double x, double y, double z,
				double vx, double vy, double vz) {
			return new KineticSwordDustPillarParticle(
					world, x, y, z, vy, this.provider);
		}
	}
}

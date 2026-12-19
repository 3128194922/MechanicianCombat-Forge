package com.mechaniciancombat.client;

import com.mechaniciancombat.TkGun;
import net.minecraft.client.Minecraft;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.TextureSheetParticle;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.world.phys.Vec3;

/**
 * Looping converge marker used by GH-EX launched entities.
 *
 * <p>The particle is client-side visual state only. It follows the target's
 * interpolated center each frame, loops all six authored frames every six
 * ticks, and ends with the launch window or immediately if the target dies.
 */
public final class ExLaunchConvergeParticle
		extends TextureSheetParticle {
	private static final int FRAME_COUNT = 6;
	private static final int LIFETIME =
			TkGun.THUNDER_HAMMER_EX_LAUNCH_TICKS;
	private static volatile SpriteSet activeProvider;

	private final SpriteSet provider;
	private final int targetEntityId;

	private ExLaunchConvergeParticle(ClientLevel world, Entity target,
			SpriteSet provider) {
		this(world, target.getX(), centerY(target), target.getZ(),
				target.getId(), provider);
	}

	private ExLaunchConvergeParticle(ClientLevel world, double x, double y,
			double z, int targetEntityId, SpriteSet provider) {
		super(world, x, y, z);
		this.provider = provider;
		this.targetEntityId = targetEntityId;
		this.lifetime = LIFETIME;
		this.quadSize = 2.0F;
		this.xd = 0.0D;
		this.yd = 0.0D;
		this.zd = 0.0D;
		this.gravity = 0.0F;
		this.hasPhysics = false;
		updateSprite();
	}

	@Override
	public void tick() {
		super.tick();
		if (!this.removed) {
			updateTargetPosition(0.0F);
			updateSprite();
		}
	}

	@Override
	public void render(com.mojang.blaze3d.vertex.VertexConsumer consumer,
			net.minecraft.client.Camera camera, float tickDelta) {
		if (!this.removed && updateTargetPosition(tickDelta)) {
			super.render(consumer, camera, tickDelta);
		}
	}

	private boolean updateTargetPosition(float tickDelta) {
		if (targetEntityId < 0 || this.level == null) {
			return true;
		}
		Entity target = this.level.getEntity(targetEntityId);
		if (target == null || !target.isAlive()) {
			remove();
			return false;
		}
		Vec3 position = target.getPosition(tickDelta);
		setPos(position.x, position.y + target.getBbHeight() * 0.5D,
				position.z);
		return true;
	}

	private void updateSprite() {
		int frame = this.age % FRAME_COUNT;
		setSprite(this.provider.get(frame, FRAME_COUNT - 1));
	}

	@Override
	public ParticleRenderType getRenderType() {
		return ParticleRenderType.PARTICLE_SHEET_TRANSLUCENT;
	}

	@Override
	protected int getLightColor(float tickDelta) {
		return LightTexture.FULL_BRIGHT;
	}

	/** Attaches the looping marker to a launched entity on this client. */
	public static boolean spawnForEntity(int entityId) {
		Minecraft client = Minecraft.getInstance();
		SpriteSet provider = activeProvider;
		if (client.level == null || provider == null) {
			return false;
		}
		Entity target = client.level.getEntity(entityId);
		if (target == null || !target.isAlive()) {
			return false;
		}
		client.particleEngine.add(
				new ExLaunchConvergeParticle(client.level, target, provider));
		return true;
	}

	private static double centerY(Entity entity) {
		return entity.getY() + entity.getBbHeight() * 0.5D;
	}

	public record Factory(SpriteSet provider)
			implements ParticleProvider<SimpleParticleType> {
		public Factory {
			activeProvider = provider;
		}

		@Override
		public ExLaunchConvergeParticle createParticle(SimpleParticleType type,
				ClientLevel world, double x, double y, double z,
				double vx, double vy, double vz) {
			return new ExLaunchConvergeParticle(world, x, y, z, -1,
					this.provider);
		}
	}
}

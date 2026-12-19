package com.mechaniciancombat.client;

import com.mechaniciancombat.client.rig.BowgunRigRenderer;
import com.mechaniciancombat.client.rig.BowgunRigClient;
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

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/** Generic skill spark fallback, five frames at the authored 18 FPS. */
public final class SkillSparkParticle extends TextureSheetParticle {
	private static final int FRAME_COUNT = 5;
	private static final int FRAMES_PER_SECOND = 18;
	private static final int LIFETIME = 10;
	private static volatile SpriteSet activeProvider;
	private static final Map<Integer, SkillSparkParticle> ACTIVE =
			new ConcurrentHashMap<>();

	private final SpriteSet provider;
	private int attachedEntityId = -1;
	private String attachedLocator = "aim";
	private String ownerAnimation;

	private SkillSparkParticle(ClientLevel world, double x, double y,
			double z, SpriteSet provider) {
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
		// The source flipbook is authored at 18 FPS. Use the real age so the
		// last frame is selected; getSprite(frame, FRAME_COUNT) would cap at
		// frameCount - 2.
		int frame = Math.min(FRAME_COUNT - 1,
				this.age * FRAMES_PER_SECOND / 20);
		this.setSprite(this.provider.get(frame, FRAME_COUNT - 1));
	}

	@Override
	public void tick() {
		String currentAnimation = BowgunRigClient.activeAnimation(
				attachedEntityId);
		if (ownerAnimation != null && !ownerAnimation.equals(currentAnimation)) {
			// Network state and the GeckoLib controller update one tick apart.
			// Keep two ticks for the authored special clip to become active.
			if (this.age >= 2) {
				remove();
				ACTIVE.remove(attachedEntityId, this);
				return;
			}
		}
		if (attachedEntityId >= 0) {
			Vec3 locator = switch (attachedLocator) {
				case "aim" -> BowgunRigRenderer.aimPosition(attachedEntityId);
				case "effects" -> BowgunRigRenderer.effectsPosition(
						attachedEntityId);
				default -> BowgunRigRenderer.locatorPosition(attachedEntityId);
			};
			if (locator != null) {
				setPos(locator.x, locator.y, locator.z);
			}
		}
		super.tick();
		updateSprite();
		if (this.removed && attachedEntityId >= 0) {
			ACTIVE.remove(attachedEntityId, this);
		}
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
		public Factory {
			activeProvider = provider;
		}

		@Override
		public SkillSparkParticle createParticle(SimpleParticleType type,
				ClientLevel world, double x, double y, double z,
				double vx, double vy, double vz) {
			return new SkillSparkParticle(
					world, x, y, z, this.provider);
		}
	}

	public static boolean spawnAttached(Entity entity, Vec3 position,
			String locator, String ownerAnimation) {
		Minecraft client = Minecraft.getInstance();
		if (entity == null || position == null || client.level == null) {
			return false;
		}
		return SkillSparkClientState.spawn(
				entity, position, locator, ownerAnimation);
	}

	public static void clearForEntity(int entityId) {
		SkillSparkClientState.clearForEntity(entityId);
		SkillSparkParticle previous = ACTIVE.remove(entityId);
		if (previous != null) {
			previous.remove();
		}
	}

}

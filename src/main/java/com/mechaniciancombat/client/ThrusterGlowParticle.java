package com.mechaniciancombat.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.TextureSheetParticle;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.Camera;
import net.minecraft.client.renderer.LightTexture;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.world.phys.Vec3;

import java.util.Iterator;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Self-illuminated blue plasma thruster nozzle flash modeled after
 * {@link MuzzleGlowParticle} using the official thruster flame palette
 * ({@code #FFFFFF -> #74DAFF -> #399BFA -> #225DDE}).
 *
 * <p>Attached instances stay locked to their live backpack/boot nozzle world
 * coordinates every tick and render frame so flashes pulse continuously on
 * moving thrusters without trailing behind the player.
 */
public class ThrusterGlowParticle extends TextureSheetParticle {
	public enum NozzleSlot {
		JET_MAIN(0.50F),
		JET_LEFT(0.30F),
		JET_RIGHT(0.30F),
		BOOT_LEFT(0.30F),
		BOOT_RIGHT(0.30F);

		final float baseScale;

		NozzleSlot(float baseScale) {
			this.baseScale = baseScale;
		}
	}

	private record NozzleKey(int entityId, NozzleSlot slot) {
	}

	private static final class NozzleSample {
		Vec3 worldPos;
		Vec3 entityOffset;
		long worldTick;
		long frameNs;

		NozzleSample(Vec3 worldPos, Vec3 entityOffset, long worldTick, long frameNs) {
			this.worldPos = worldPos;
			this.entityOffset = entityOffset;
			this.worldTick = worldTick;
			this.frameNs = frameNs;
		}
	}

	private static final int DEFAULT_LIFETIME = 3;
	private static final float DEFAULT_SCALE = 0.48F;
	private static final long NOZZLE_STALE_TICKS = 2L;
	private static final long LIVE_FRAME_WINDOW_NS = 25_000_000L;

	private static volatile SpriteSet activeProvider;
	private static final ConcurrentHashMap<NozzleKey, NozzleSample> ACTIVE_NOZZLES =
			new ConcurrentHashMap<>();

	private final SpriteSet provider;
	private final int attachedEntityId;
	private final NozzleSlot attachedSlot;
	private final float initialScale;
	private final float peakAlpha;
	private Vec3 lastOffset;

	protected ThrusterGlowParticle(ClientLevel world,
								   double x, double y, double z,
								   double vx, double vy, double vz,
								   SpriteSet provider) {
		this(world, x, y, z, vx, vy, vz, provider, -1, null, DEFAULT_LIFETIME, DEFAULT_SCALE, 0.92F, null);
	}

	private ThrusterGlowParticle(ClientLevel world,
								 double x, double y, double z,
								 double vx, double vy, double vz,
								 SpriteSet provider,
								 int attachedEntityId,
								 NozzleSlot attachedSlot,
								 int lifetime,
								 float initialScale,
								 float peakAlpha,
								 Vec3 initialOffset) {
		super(world, x, y, z, vx, vy, vz);
		this.provider = provider;
		this.attachedEntityId = attachedEntityId;
		this.attachedSlot = attachedSlot;
		this.initialScale = initialScale;
		this.peakAlpha = peakAlpha;
		this.lastOffset = initialOffset;
		this.lifetime = Math.max(2, lifetime);
		this.quadSize = initialScale;
		this.xd = attachedEntityId >= 0 ? 0.0D : vx;
		this.yd = attachedEntityId >= 0 ? 0.0D : vy;
		this.zd = attachedEntityId >= 0 ? 0.0D : vz;
		this.friction = attachedEntityId >= 0 ? 0.0F : 0.82F;
		// Preserve the baked #FFFFFF -> #74DAFF -> #399BFA -> #225DDE nozzle palette at peak flash.
		this.setColor(1.0F, 1.0F, 1.0F);
		this.setAlpha(peakAlpha);
		this.hasPhysics = false;
		this.gravity = 0.0F;
		this.setSpriteFromAge(provider);
	}

	public static void recordNozzlePosition(LivingEntity entity,
											NozzleSlot slot,
											Vec3 worldPos,
											float tickDelta) {
		if (entity == null || slot == null || worldPos == null || entity.level() == null) {
			return;
		}
		if (!Double.isFinite(worldPos.x) || !Double.isFinite(worldPos.y)
				|| !Double.isFinite(worldPos.z)) {
			return;
		}
		Vec3 entityPos = entity.getPosition(tickDelta);
		Vec3 offset = worldPos.subtract(entityPos);
		long tick = entity.level().getGameTime();
		long nowNs = System.nanoTime();
		ACTIVE_NOZZLES.put(new NozzleKey(entity.getId(), slot),
				new NozzleSample(worldPos, offset, tick, nowNs));
	}

	public static void tickActiveNozzles(Minecraft client) {
		if (client == null || client.level == null || client.isPaused()) {
			return;
		}
		SpriteSet provider = activeProvider;
		if (provider == null || ACTIVE_NOZZLES.isEmpty()) {
			return;
		}
		ClientLevel world = client.level;
		long now = world.getGameTime();
		boolean localFirstPerson = client.player != null
				&& client.options.getCameraType().isFirstPerson();
		int localId = client.player != null ? client.player.getId() : Integer.MIN_VALUE;

		Iterator<Map.Entry<NozzleKey, NozzleSample>> iterator =
				ACTIVE_NOZZLES.entrySet().iterator();
		while (iterator.hasNext()) {
			Map.Entry<NozzleKey, NozzleSample> entry = iterator.next();
			NozzleKey key = entry.getKey();
			NozzleSample sample = entry.getValue();
			Entity entity = world.getEntity(key.entityId());
			if (entity == null || !entity.isAlive()
					|| now - sample.worldTick > NOZZLE_STALE_TICKS) {
				iterator.remove();
				continue;
			}
			if (localFirstPerson && key.entityId() == localId) {
				continue;
			}
			// Continuous rapid muzzle-flash-like flicker anchored to each active nozzle.
			boolean isMain = key.slot() == NozzleSlot.JET_MAIN;
			if (!isMain && ((now + key.slot().ordinal()) & 1L) != 0L
					&& world.random.nextFloat() < 0.35F) {
				continue;
			}
			Vec3 pos = entity.position().add(sample.entityOffset);
			float pulse = 0.78F + world.random.nextFloat() * 0.44F;
			float scale = key.slot().baseScale * pulse;
			float alpha = (isMain ? 0.82F : 0.74F) + world.random.nextFloat() * 0.18F;
			int lifetime = world.random.nextBoolean() ? 2 : 3;
			ThrusterGlowParticle particle = new ThrusterGlowParticle(
					world, pos.x, pos.y, pos.z,
					0.0D, 0.0D, 0.0D,
					provider,
					key.entityId(), key.slot(),
					lifetime, scale, Math.min(1.0F, alpha),
					sample.entityOffset);
			client.particleEngine.add(particle);
		}
	}

	public static void clearSession() {
		ACTIVE_NOZZLES.clear();
	}

	@Override
	public void tick() {
		if (this.attachedEntityId >= 0) {
			if (!syncToNozzle(1.0F)) {
				this.remove();
				return;
			}
		}
		super.tick();
		float t = this.lifetime <= 1 ? 1.0F : (float) this.age / (float) this.lifetime;
		// Cool from crisp white-ice core to deep cobalt blue as each flash pulse decays.
		this.setColor(1.0F - 0.28F * t, 1.0F - 0.14F * t, 1.0F);
		this.setAlpha(this.peakAlpha * (1.0F - t * t));
		this.quadSize = this.initialScale * (1.0F - 0.24F * t);
		this.setSpriteFromAge(this.provider);
	}

	@Override
	public void render(VertexConsumer vertexConsumer, Camera camera, float tickDelta) {
		if (this.attachedEntityId >= 0) {
			if (!syncToNozzle(tickDelta)) {
				return;
			}
		}
		super.render(vertexConsumer, camera, tickDelta);
	}

	private boolean syncToNozzle(float tickDelta) {
		if (this.attachedSlot == null) {
			return false;
		}
		Minecraft client = Minecraft.getInstance();
		if (client == null || client.level == null) {
			return false;
		}
		if (client.player != null
				&& this.attachedEntityId == client.player.getId()
				&& client.options.getCameraType().isFirstPerson()) {
			return false;
		}
		Entity entity = client.level.getEntity(this.attachedEntityId);
		if (entity == null || !entity.isAlive()) {
			return false;
		}
		NozzleSample sample = ACTIVE_NOZZLES.get(
				new NozzleKey(this.attachedEntityId, this.attachedSlot));
		Vec3 target;
		if (sample != null) {
			this.lastOffset = sample.entityOffset;
			long ageNs = System.nanoTime() - sample.frameNs;
			if (ageNs >= 0L && ageNs <= LIVE_FRAME_WINDOW_NS) {
				target = sample.worldPos;
			} else {
				target = entity.getPosition(tickDelta).add(sample.entityOffset);
			}
		} else if (this.lastOffset != null) {
			target = entity.getPosition(tickDelta).add(this.lastOffset);
		} else {
			return false;
		}
		this.xo = target.x;
		this.yo = target.y;
		this.zo = target.z;
		this.setPos(target.x, target.y, target.z);
		return true;
	}

	@Override
	protected int getLightColor(float tickDelta) {
		return LightTexture.FULL_BRIGHT;
	}

	@Override
	public ParticleRenderType getRenderType() {
		return ParticleRenderType.PARTICLE_SHEET_TRANSLUCENT;
	}

	public record Factory(SpriteSet provider)
			implements ParticleProvider<SimpleParticleType> {
		public Factory {
			activeProvider = provider;
		}

		@Override
		public ThrusterGlowParticle createParticle(SimpleParticleType type,
												   ClientLevel world,
												   double x, double y, double z,
												   double vx, double vy, double vz) {
			return new ThrusterGlowParticle(world, x, y, z, vx, vy, vz, this.provider);
		}
	}
}

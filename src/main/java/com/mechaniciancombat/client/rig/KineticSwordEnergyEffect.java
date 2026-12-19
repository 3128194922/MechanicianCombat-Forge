package com.mechaniciancombat.client.rig;

import com.mechaniciancombat.TkGun;
import com.mechaniciancombat.client.GunClientState;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.resources.ResourceLocation;
import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.cache.object.GeoCube;
import software.bernie.geckolib.cache.object.GeoQuad;
import software.bernie.geckolib.cache.object.GeoVertex;

import java.util.HashMap;
import java.util.Map;

/** Six-frame energy texture played on the authored Kinetic Sword energy plane. */
public final class KineticSwordEnergyEffect {
	public static final ResourceLocation TEXTURE =
			TkGun.id("textures/entity/kinetic_sword_energy_effect.png");
	public static final String BONE = "energy_effect";
	private static final int FRAMES = 6;
	private static final int FRAMES_PER_SECOND = 9;
	private static final int HOLD_TICKS = 30;
	private static final int FADE_TICKS = 10;
	private static final int HIDE_TICKS = HOLD_TICKS + FADE_TICKS;
	private static final float FRAME_SIZE = 48.0F;
	private static final float MODEL_TEXTURE_SIZE = 64.0F;
	// The authored energy group also contains thin detail cubes whose visible
	// faces span exactly one texture pixel. Keep sub-pixel rounding tolerance,
	// while still filtering genuinely degenerate faces.
	private static final float MIN_UV_SPAN = 0.5F / MODEL_TEXTURE_SIZE;
	private static final Map<Integer, State> STATES = new HashMap<>();

	public static boolean isEnergyBone(String name) {
		return BONE.equals(name);
	}

	public static int colorFor(Entity entity, String animation,
			float partialTick) {
		if (entity == null || entity.level() == null) {
			return 0;
		}
		if (KineticSwordRotateEffect.isVisible(entity, animation,
				partialTick)) {
			return 0;
		}
		int id = entity.getId();
		long now = entity.level().getGameTime();
		boolean attacking = entity instanceof Player player
				&& TkGun.isKineticSword(player)
				&& isAttackState(id);
		State state = STATES.get(id);
		if (attacking) {
			if (state == null) {
				state = new State(now, now);
			} else {
				state = new State(state.startedAt(), now);
			}
			STATES.put(id, state);
			return 0xFFFFFFFF;
		}
		if (state == null) {
			return 0;
		}
		long elapsed = now - state.lastAttackAt();
		if (elapsed >= HIDE_TICKS) {
			STATES.remove(id);
			return 0;
		}
		if (elapsed < HOLD_TICKS) {
			return 0xFFFFFFFF;
		}
		float fade = 1.0F
				- (elapsed - HOLD_TICKS) / (float) FADE_TICKS;
		int alpha = Math.max(0, Math.min(255,
				Math.round(fade * 255.0F)));
		return alpha << 24 | 0x00FFFFFF;
	}

	public static boolean applyVisibility(GeoBone bone, Entity entity,
			String animation, float partialTick) {
		int colour = colorFor(entity, animation, partialTick);
		boolean visible = (colour >>> 24) > 0;
		float scale = visible ? 1.0F : 1.0E-4F;
		bone.setScaleX(scale);
		bone.setScaleY(scale);
		bone.setScaleZ(scale);
		return visible;
	}

	public static int frameFor(Entity entity) {
		if (entity == null || entity.level() == null) {
			return 0;
		}
		State state = STATES.get(entity.getId());
		if (state == null) {
			return 0;
		}
		long elapsed = entity.level().getGameTime() - state.startedAt();
		long animationFrame = elapsed * FRAMES_PER_SECOND / 20L;
		return (int) Math.floorMod(animationFrame, (long) FRAMES);
	}

	public static GeoCube remapUv(GeoCube cube, int frame) {
		GeoQuad[] source = cube.quads();
		GeoQuad[] remapped = new GeoQuad[source.length];
		for (int index = 0; index < source.length; index++) {
			GeoQuad quad = source[index];
			if (quad == null) {
				continue;
			}
			GeoVertex[] vertices = quad.vertices();
			float u0 = Float.POSITIVE_INFINITY;
			float u1 = Float.NEGATIVE_INFINITY;
			float v0 = Float.POSITIVE_INFINITY;
			float v1 = Float.NEGATIVE_INFINITY;
			for (GeoVertex vertex : vertices) {
				u0 = Math.min(u0, vertex.texU());
				u1 = Math.max(u1, vertex.texU());
				v0 = Math.min(v0, vertex.texV());
				v1 = Math.max(v1, vertex.texV());
			}
			if (u1 - u0 < MIN_UV_SPAN
					|| v1 - v0 < MIN_UV_SPAN) {
				continue;
			}
			GeoVertex[] updated = new GeoVertex[vertices.length];
			for (int vertexIndex = 0;
					vertexIndex < vertices.length; vertexIndex++) {
				GeoVertex vertex = vertices[vertexIndex];
				updated[vertexIndex] = vertex.withUVs(
						vertex.texU() * MODEL_TEXTURE_SIZE / FRAME_SIZE,
						(frame + vertex.texV()
								* MODEL_TEXTURE_SIZE / FRAME_SIZE)
								/ FRAMES);
			}
			remapped[index] = new GeoQuad(updated, quad.normal(),
					quad.direction());
		}
		return new GeoCube(remapped, cube.pivot(), cube.rotation(),
				cube.size(), cube.inflate(), cube.mirror());
	}

	private static boolean isAttackState(int playerId) {
		GunClientState.Entry entry = GunClientState.get(playerId);
		return entry != null && entry.state == TkGun.State.MELEE;
	}

	private record State(long startedAt, long lastAttackAt) {
	}

	private KineticSwordEnergyEffect() {
	}
}

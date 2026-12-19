package com.mechaniciancombat.client.rig;

import com.mechaniciancombat.TkGun;
import com.mechaniciancombat.client.GunClientState;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.cache.object.GeoCube;
import software.bernie.geckolib.cache.object.GeoQuad;
import software.bernie.geckolib.cache.object.GeoVertex;

/** 动能剑能量面：只在分解立场开启期间显示并持续播放 6 帧动画。 */
public final class KineticSwordEnergyEffect {
	public static final ResourceLocation TEXTURE =
			TkGun.id("textures/entity/kinetic_sword_energy_effect.png");
	public static final String BONE = "energy_effect";
	private static final int FRAMES = 6;
	private static final int FRAMES_PER_SECOND = 9;
	private static final float FRAME_SIZE = 48.0F;
	private static final float MODEL_TEXTURE_SIZE = 64.0F;
	private static final float MIN_UV_SPAN = 0.5F / MODEL_TEXTURE_SIZE;

	public static boolean isEnergyBone(String name) {
		return BONE.equals(name);
	}

	public static int colorFor(Entity entity, String animation, float partialTick) {
		if (entity == null || entity.level() == null) {
			return 0;
		}
		if (KineticSwordRotateEffect.isVisible(entity, animation, partialTick)) {
			return 0;
		}
		// 用户要求：未开启分解立场时不得显示能量面（攻击挥砍由
		// KineticSwordRotateEffect 的 ATK_* 特效面负责）。
		return entity instanceof Player player
				&& TkGun.isKineticSword(player)
				&& GunClientState.kineticStance(entity.getId())
				? 0xFFFFFFFF : 0;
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
		if (!(entity instanceof Player player) || !TkGun.isKineticSword(player)
				|| !GunClientState.kineticStance(entity.getId())) {
			return 0;
		}
		// 立场开启期间必须持续走帧；旧实现只在攻击时记录起始 tick，
		// 常驻立场会永远停在第 0 帧，看起来就是“能量面动画停滞”。
		long elapsed = entity.level().getGameTime();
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
			float minU = Float.POSITIVE_INFINITY;
			float maxU = Float.NEGATIVE_INFINITY;
			float minV = Float.POSITIVE_INFINITY;
			float maxV = Float.NEGATIVE_INFINITY;
			for (GeoVertex vertex : vertices) {
				minU = Math.min(minU, vertex.texU());
				maxU = Math.max(maxU, vertex.texU());
				minV = Math.min(minV, vertex.texV());
				maxV = Math.max(maxV, vertex.texV());
			}
			if (maxU - minU < MIN_UV_SPAN || maxV - minV < MIN_UV_SPAN) {
				continue;
			}
			GeoVertex[] updated = new GeoVertex[vertices.length];
			for (int vertexIndex = 0; vertexIndex < vertices.length; vertexIndex++) {
				GeoVertex vertex = vertices[vertexIndex];
				updated[vertexIndex] = vertex.withUVs(
						vertex.texU() * MODEL_TEXTURE_SIZE / FRAME_SIZE,
						(frame + vertex.texV() * MODEL_TEXTURE_SIZE / FRAME_SIZE) / FRAMES);
			}
			remapped[index] = new GeoQuad(updated, quad.normal(), quad.direction());
		}
		return new GeoCube(remapped, cube.pivot(), cube.rotation(), cube.size(),
				cube.inflate(), cube.mirror());
	}

	private KineticSwordEnergyEffect() {
	}
}

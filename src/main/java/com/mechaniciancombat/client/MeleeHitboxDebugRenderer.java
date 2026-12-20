package com.mechaniciancombat.client;

import com.mechaniciancombat.CombatTargeting;
import com.mechaniciancombat.TkGun;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderType;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.debug.DebugRenderer;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * F3+B visualization of the server-authored melee volumes. This intentionally
 * reconstructs the same box/cylinder tests used by TkGunServer instead of
 * drawing a generic Better Combat-style approximation.
 */
public final class MeleeHitboxDebugRenderer {
	private enum Shape {
		ORIENTED_BOX,
		RADIAL,
		SPHERE
	}

	private record HitVolume(Shape shape, Vec3 center, Vec3 right,
							 Vec3 up, Vec3 forward, double firstExtent,
							 double secondExtent, double thirdExtent,
							 String label) {
	}

	private record DashSample(int shotSeq, int elapsed, Vec3 position) {
	}

	private static final Map<Integer, DashSample> DASH_SAMPLES =
			new HashMap<>();
	private static final int[] BOX_EDGES = {
			0, 1, 1, 2, 2, 3, 3, 0,
			4, 5, 5, 6, 6, 7, 7, 4,
			0, 4, 1, 5, 2, 6, 3, 7
	};

	private MeleeHitboxDebugRenderer() {
	}

	public static void register() {
		WorldRenderEvents.AFTER_ENTITIES.register(
				MeleeHitboxDebugRenderer::render);
	}

	private static void render(WorldRenderContext context) {
		Minecraft client = Minecraft.getInstance();
		if (context.world() == null || context.consumers() == null
				|| client.player == null
				|| !client.getEntityRenderDispatcher()
						.shouldRenderHitBoxes()
				|| !TkGun.supportsManualMelee(
						TkGun.activeWeaponStack(client.player))) {
			return;
		}
		GunClientState.Entry entry =
				GunClientState.get(client.player.getId());
		if (entry == null || entry.state != TkGun.State.MELEE
				|| entry.meleeReturning) {
			DASH_SAMPLES.remove(client.player.getId());
			return;
		}

		HitVolume volume = buildVolume(client.player, entry,
				context.tickCounter().getGameTimeDeltaPartialTick(false));
		if (volume == null) {
			DASH_SAMPLES.remove(client.player.getId());
			return;
		}
		List<Entity> targets = intersectingTargets(client.player, volume);
		boolean intersects = !targets.isEmpty();

		PoseStack matrices = context.matrixStack();
		Vec3 camera = context.camera().position();
		matrices.pushPose();
		try {
			matrices.translate(-camera.x, -camera.y, -camera.z);
			Matrix4f matrix = matrices.last().pose();
			VertexConsumer lines =
					context.consumers().getBuffer(RenderType.lines());
			switch (volume.shape()) {
				case ORIENTED_BOX ->
						drawOrientedBox(lines, matrix, volume, intersects);
				case RADIAL ->
						drawRadialVolume(lines, matrix, volume, intersects);
				case SPHERE ->
						drawSphere(lines, matrix, volume, intersects);
			}
			for (Entity target : targets) {
				drawWorldBox(lines, matrix, target.getBoundingBox(),
						1.0F, 0.12F, 0.12F, 1.0F);
			}
			if (context.consumers()
					instanceof MultiBufferSource.BufferSource immediate) {
				immediate.endBatch(RenderType.lines());
			}
			Vec3 labelPosition = volume.center().add(0.0D,
					volume.shape() != Shape.RADIAL
							? volume.secondExtent() + 0.2D
							: volume.secondExtent() + 0.2D,
					0.0D);
			DebugRenderer.renderFloatingText(matrices, context.consumers(),
					volume.label(), labelPosition.x, labelPosition.y,
					labelPosition.z, 0xFFFFFFFF);
		} finally {
			matrices.popPose();
		}

		if (!entry.dashMeleeActive) {
			DASH_SAMPLES.remove(client.player.getId());
		}
	}

	private static HitVolume buildVolume(Player player,
			GunClientState.Entry entry, float tickDelta) {
		float pitch = Mth.lerp(tickDelta, player.xRotO, player.getXRot());
		float yawDegrees = Mth.rotLerp(tickDelta, player.yRotO,
				player.getYRot());
		Vec3 forward = Vec3.directionFromRotation(pitch, yawDegrees).normalize();
		Vec3 up = Vec3.directionFromRotation(pitch + 90.0F,
				yawDegrees).normalize();
		Vec3 right = forward.cross(up).normalize();
		Vec3 feet = player.getPosition(tickDelta);

		if (TkGun.isKineticSword(player)) {
			if (entry.kineticSwordSpecial == TkGun.KINETIC_SWORD_SPECIAL_EX2) {
				return null;
			}
			if (entry.kineticSwordSpecial == 6
					|| entry.kineticSwordSpecial
							== TkGun.KINETIC_SWORD_SPECIAL_EX3) {
				return new HitVolume(Shape.SPHERE,
						player.getBoundingBox().getCenter(),
						new Vec3(1.0D, 0.0D, 0.0D),
						new Vec3(0.0D, 1.0D, 0.0D),
						new Vec3(0.0D, 0.0D, 1.0D),
						TkGun.KINETIC_SWORD_EX_RADIUS,
						TkGun.KINETIC_SWORD_EX_RADIUS,
						TkGun.KINETIC_SWORD_EX_RADIUS,
						net.minecraft.network.chat.Component.translatable(
								"item.mechaniciancombat.kinetic_sword")
								.getString()
								+ (entry.kineticSwordSpecial
										== TkGun.KINETIC_SWORD_SPECIAL_EX3
										? " EX3 9-block radius centered"
										: " EX6 9-block radius centered"));
			}
			if (entry.kineticSwordAccelerationAttack) {
				double radius = TkGun.KINETIC_SWORD_RUN_ATTACK_RADIUS;
				return new HitVolume(Shape.SPHERE,
						player.getBoundingBox().getCenter(),
						new Vec3(1.0D, 0.0D, 0.0D),
						new Vec3(0.0D, 1.0D, 0.0D),
						new Vec3(0.0D, 0.0D, 1.0D),
						radius, radius, radius,
						net.minecraft.network.chat.Component.translatable(
								"item.mechaniciancombat.kinetic_sword")
								.getString()
								+ " GS_run_ATK center D=6");
			}
			int step = kineticSwordStep(entry);
			boolean finisher = entry.kineticSwordSpecial <= 0
					&& step == 6 && entry.elapsed >=
							TkGun.KINETIC_SWORD_DAMAGE_TICKS[5][1];
			double attackRange = finisher
					? TkGun.KINETIC_SWORD_FINISHER_RANGE
					: TkGun.kineticSwordAttackRange(step);
			Vec3 origin = feet.add(0.0D, 1.0D, 0.0D);
			Vec3 center = origin.add(
					forward.scale(attackRange * 0.5D));
			return new HitVolume(Shape.ORIENTED_BOX, center, right, up,
					forward,
					finisher ? TkGun.KINETIC_SWORD_FINISHER_HALF_WIDTH
							: TkGun.KINETIC_SWORD_ATTACK_HALF_WIDTH,
					TkGun.KINETIC_SWORD_ATTACK_HALF_HEIGHT,
					attackRange * 0.5D,
					kineticSwordLabel(entry, step, finisher));
		}
		if (TkGun.isThunderHammer(player)) {
			yawDegrees = ThunderHammerExAimController.renderYaw(
					player, tickDelta);
			Vec3 hammerForward = Vec3.directionFromRotation(0.0F,
					yawDegrees).normalize();
			Vec3 hammerUp = Vec3.directionFromRotation(90.0F,
					yawDegrees).normalize();
			Vec3 hammerRight = hammerForward
					.cross(hammerUp).normalize();
			if (entry.thunderHammerExHolding) {
				return null;
			}
			if (entry.thunderHammerExAttack
					&& entry.thunderHammerExStage > 0) {
				if (entry.thunderHammerExStage > 2) {
					double radius = TkGun.THUNDER_HAMMER_EX_STAGE34_RADIUS;
					Vec3 center = feet
							.add(0.0D, TkGun.THUNDER_HAMMER_EX_STAGE34_CENTER_Y_OFFSET, 0.0D)
							.add(hammerForward.scale(
									TkGun.THUNDER_HAMMER_EX_STAGE34_FORWARD_OFFSET));
					return new HitVolume(Shape.SPHERE, center,
							new Vec3(1.0D, 0.0D, 0.0D),
							new Vec3(0.0D, 1.0D, 0.0D),
							new Vec3(0.0D, 0.0D, 1.0D),
							radius, radius, radius,
							"Thunder Hammer GH-EX stage "
									+ entry.thunderHammerExStage
									+ " sphere D=8");
				}
				double halfSize = TkGun.THUNDER_HAMMER_ATTACK_RANGES[3] * 0.5D;
				double halfWidth = TkGun.THUNDER_HAMMER_ATTACK_HALF_WIDTH;
				double halfHeight = TkGun.THUNDER_HAMMER_ATTACK_HALF_HEIGHT;
				Vec3 center = feet.add(0.0D, 1.0D, 0.0D)
						.add(hammerForward.scale(halfSize));
				return new HitVolume(Shape.ORIENTED_BOX, center,
						hammerRight, hammerUp, hammerForward,
						halfWidth, halfHeight,
						halfSize, "Thunder Hammer GH-EX stage "
								+ entry.thunderHammerExStage
								+ " front 3x3x2");
			}
			int step = Math.max(1, Math.min(4, entry.shotIndex));
			double attackRange = TkGun.thunderHammerAttackRange(step);
			Vec3 origin = feet.add(0.0D, 1.0D, 0.0D);
			Vec3 center = origin.add(
					hammerForward.scale(attackRange * 0.5D));
			String label = net.minecraft.network.chat.Component.translatable(
					"item.mechaniciancombat.thunder_hammer").getString()
					+ " ATK_" + step
					+ (step == 4 ? " double impact" : "");
			return new HitVolume(Shape.ORIENTED_BOX, center,
					hammerRight, hammerUp, hammerForward,
					TkGun.THUNDER_HAMMER_ATTACK_HALF_WIDTH,
					TkGun.THUNDER_HAMMER_ATTACK_HALF_HEIGHT,
					attackRange * 0.5D, label);
		}

		double range = TkGun.MELEE_RANGE;
		if (entry.dashMeleeActive) {
			Vec3 origin = feet.add(0.0D,
					player.getEyeHeight() * 0.15D, 0.0D);
			Vec3 current = origin.add(forward.scale(range * 0.5D));
			double halfDepth = range * 0.5D;
			String label = "Dash attack OBB";
			DashSample previous = DASH_SAMPLES.get(player.getId());
			if (previous != null
					&& previous.shotSeq() == entry.shotSeq
					&& entry.elapsed >= TkGun.MELEE_DASH_MOVE_TICKS
					&& entry.elapsed != previous.elapsed()) {
				Vec3 segmentCenter = previous.position()
						.add(feet).scale(0.5D)
						.add(0.0D, player.getEyeHeight()
								* 0.15D, 0.0D);
				double pathLength = Math.hypot(
						feet.x - previous.position().x,
						feet.z - previous.position().z);
				current = segmentCenter.add(
						forward.scale(range * 0.5D));
				halfDepth += pathLength * 0.5D;
				label = "Dash hard-stop sweep";
			}
			if (previous == null
					|| previous.shotSeq() != entry.shotSeq
					|| entry.elapsed != previous.elapsed()) {
				DASH_SAMPLES.put(player.getId(),
						new DashSample(entry.shotSeq,
								entry.elapsed, feet));
			}
			return new HitVolume(Shape.ORIENTED_BOX, current, right, up,
					forward, range, range / 6.0D, halfDepth, label);
		}

		Vec3 origin = feet.add(0.0D, 0.9D, 0.0D);
		int step = Math.max(1, Math.min(4, entry.shotIndex));
		if (entry.meleeHoldOver) {
			return new HitVolume(Shape.RADIAL, origin, right, up, forward,
					range, 2.5D, 0.0D, "ATK_hold_over radial");
		}
		if (step == 3 || step == 4) {
			return new HitVolume(Shape.RADIAL, origin, right, up, forward,
					range, 2.5D, 0.0D,
					"ATK_" + step + " radial");
		}
		if (step == 2) {
			return new HitVolume(Shape.ORIENTED_BOX,
					origin.add(forward.scale(2.0D)), right, up, forward,
					TkGun.MELEE_LATERAL_RADIUS, 1.5D, 2.0D,
					"ATK_2 forward OBB");
		}
		return new HitVolume(Shape.ORIENTED_BOX,
				origin.add(forward.scale(1.875D)), right, up, forward,
				TkGun.MELEE_LATERAL_RADIUS, 1.8D, 2.125D,
				"ATK_1 forward OBB");
	}

	private static int kineticSwordStep(GunClientState.Entry entry) {
		int step = Math.max(1, Math.min(6, entry.shotIndex));
		if (entry.kineticSwordSpecial <= 0) {
			return step;
		}
		if (entry.kineticSwordSpecial >= 6) {
			return 6;
		}
		int currentStep = entry.kineticSwordSpecial;
		int[] damageTicks = TkGun.kineticSwordSpecialDamageTicks(
				entry.kineticSwordSpecial);
		for (int damageTick : damageTicks) {
			if (entry.elapsed >= damageTick) {
				currentStep++;
			}
		}
		return Math.min(5, currentStep);
	}

	private static String kineticSwordLabel(GunClientState.Entry entry,
			int step, boolean finisher) {
		String suffix = entry.kineticSwordAccelerationAttack
				? " sprint attack OBB"
				: entry.kineticSwordSpecial == 6
						? " / EX OBB"
				: entry.kineticSwordSpecial > 0
						? " / special " + entry.kineticSwordSpecial
								+ "-5 OBB"
						: " OBB";
		return net.minecraft.network.chat.Component.translatable(
				"item.mechaniciancombat.kinetic_sword").getString()
				+ " ATK_" + step + suffix
				+ (finisher ? " finisher" : "")
				+ " reach=" + (finisher
						? TkGun.KINETIC_SWORD_FINISHER_RANGE
						: TkGun.kineticSwordAttackRange(step));
	}

	private static List<Entity> intersectingTargets(Player player,
			HitVolume volume) {
		List<Entity> targets = new ArrayList<>();
		double horizontal = Math.max(14.0D,
				Math.max(volume.firstExtent(), volume.thirdExtent()) + 1.0D);
		double vertical = Math.max(6.0D,
				volume.secondExtent() + 1.0D);
		AABB search = player.getBoundingBox().inflate(
				horizontal, vertical, horizontal);
		for (Entity entity : player.level().getEntities(player, search,
				candidate -> candidate.isAlive() && candidate.isPickable()
						&& !candidate.isSpectator()
						&& CombatTargeting.isTargetable(candidate))) {
			boolean hit = switch (volume.shape()) {
				case ORIENTED_BOX -> orientedBoxOverlaps(
						entity.getBoundingBox(), volume);
				case RADIAL -> radialOverlaps(
						entity.getBoundingBox(), volume);
				case SPHERE -> sphericalOverlaps(
						entity.getBoundingBox(), volume);
			};
			if (hit) {
				targets.add(entity);
			}
		}
		return targets;
	}

	private static boolean radialOverlaps(AABB bounds, HitVolume volume) {
		Vec3 offset = bounds.getCenter().subtract(volume.center());
		double radial = Math.hypot(offset.dot(volume.right()),
				offset.dot(volume.forward()));
		double halfHeight = (bounds.maxY - bounds.minY) * 0.5D;
		return radial <= volume.firstExtent()
				+ (bounds.maxX - bounds.minX) * 0.5D
				&& Math.abs(offset.dot(volume.up()))
						<= volume.secondExtent() + halfHeight;
	}

	private static boolean sphericalOverlaps(AABB bounds, HitVolume volume) {
		Vec3 center = volume.center();
		double dx = Math.max(Math.max(bounds.minX - center.x, 0.0D),
				center.x - bounds.maxX);
		double dy = Math.max(Math.max(bounds.minY - center.y, 0.0D),
				center.y - bounds.maxY);
		double dz = Math.max(Math.max(bounds.minZ - center.z, 0.0D),
				center.z - bounds.maxZ);
		return dx * dx + dy * dy + dz * dz
				<= volume.firstExtent() * volume.firstExtent();
	}

	private static boolean orientedBoxOverlaps(AABB bounds,
			HitVolume volume) {
		Vec3 aabbCenter = bounds.getCenter();
		Vec3 aabbHalf = new Vec3(
				(bounds.maxX - bounds.minX) * 0.5D,
				(bounds.maxY - bounds.minY) * 0.5D,
				(bounds.maxZ - bounds.minZ) * 0.5D);
		Vec3 delta = aabbCenter.subtract(volume.center());
		Vec3[] worldAxes = {
				new Vec3(1.0D, 0.0D, 0.0D),
				new Vec3(0.0D, 1.0D, 0.0D),
				new Vec3(0.0D, 0.0D, 1.0D)
		};
		Vec3[] boxAxes = {
				volume.right(), volume.up(), volume.forward()
		};
		for (Vec3 axis : worldAxes) {
			if (separatedOnAxis(delta, axis, aabbHalf, volume)) {
				return false;
			}
		}
		for (Vec3 axis : boxAxes) {
			if (separatedOnAxis(delta, axis, aabbHalf, volume)) {
				return false;
			}
		}
		for (Vec3 worldAxis : worldAxes) {
			for (Vec3 boxAxis : boxAxes) {
				Vec3 axis = worldAxis.cross(boxAxis);
				if (axis.lengthSqr() > 1.0E-8D
						&& separatedOnAxis(delta, axis, aabbHalf, volume)) {
					return false;
				}
			}
		}
		return true;
	}

	private static boolean separatedOnAxis(Vec3 delta, Vec3 axis,
			Vec3 aabbHalf, HitVolume volume) {
		double aabbRadius = aabbHalf.x * Math.abs(axis.x)
				+ aabbHalf.y * Math.abs(axis.y)
				+ aabbHalf.z * Math.abs(axis.z);
		double boxRadius = volume.firstExtent()
				* Math.abs(axis.dot(volume.right()))
				+ volume.secondExtent()
				* Math.abs(axis.dot(volume.up()))
				+ volume.thirdExtent()
				* Math.abs(axis.dot(volume.forward()));
		return Math.abs(delta.dot(axis))
				> aabbRadius + boxRadius + 1.0E-6D;
	}

	private static void drawOrientedBox(VertexConsumer lines,
			Matrix4f matrix, HitVolume volume, boolean intersects) {
		Vec3[] corners = corners(volume);
		float red = intersects ? 1.0F : 0.15F;
		float green = intersects ? 0.12F : 1.0F;
		float blue = intersects ? 0.12F : 0.25F;
		for (int index = 0; index < BOX_EDGES.length; index += 2) {
			line(lines, matrix, corners[BOX_EDGES[index]],
					corners[BOX_EDGES[index + 1]],
					red, green, blue, 1.0F);
		}
	}

	private static Vec3[] corners(HitVolume volume) {
		Vec3 x = volume.right().scale(volume.firstExtent());
		Vec3 y = volume.up().scale(volume.secondExtent());
		Vec3 z = volume.forward().scale(volume.thirdExtent());
		Vec3 center = volume.center();
		return new Vec3[]{
				center.subtract(x).subtract(y).subtract(z),
				center.add(x).subtract(y).subtract(z),
				center.add(x).add(y).subtract(z),
				center.subtract(x).add(y).subtract(z),
				center.subtract(x).subtract(y).add(z),
				center.add(x).subtract(y).add(z),
				center.add(x).add(y).add(z),
				center.subtract(x).add(y).add(z)
		};
	}

	private static void drawRadialVolume(VertexConsumer lines,
			Matrix4f matrix, HitVolume volume, boolean intersects) {
		float red = intersects ? 1.0F : 0.15F;
		float green = intersects ? 0.12F : 1.0F;
		float blue = intersects ? 0.12F : 0.25F;
		Vec3 bottom = volume.center().subtract(
				0.0D, volume.secondExtent(), 0.0D);
		Vec3 top = volume.center().add(
				0.0D, volume.secondExtent(), 0.0D);
		Vec3[] previousBottom = {null};
		Vec3[] previousTop = {null};
		for (int segment = 0; segment <= 32; segment++) {
			double angle = Math.PI * 2.0D * segment / 32.0D;
			Vec3 radial = volume.right().scale(Math.cos(angle)
							* volume.firstExtent())
					.add(volume.forward().scale(Math.sin(angle)
							* volume.firstExtent()));
			Vec3 currentBottom = bottom.add(radial);
			Vec3 currentTop = top.add(radial);
			if (previousBottom[0] != null) {
				line(lines, matrix, previousBottom[0], currentBottom,
						red, green, blue, 1.0F);
				line(lines, matrix, previousTop[0], currentTop,
						red, green, blue, 1.0F);
			}
			if ((segment & 7) == 0) {
				line(lines, matrix, currentBottom, currentTop,
						red, green, blue, 1.0F);
			}
			previousBottom[0] = currentBottom;
			previousTop[0] = currentTop;
		}
	}

	private static void drawSphere(VertexConsumer lines, Matrix4f matrix,
			HitVolume volume, boolean intersects) {
		float red = intersects ? 1.0F : 0.15F;
		float green = intersects ? 0.12F : 1.0F;
		float blue = intersects ? 0.12F : 0.25F;
		double radius = volume.firstExtent();
		Vec3 center = volume.center();
		for (int segment = 0; segment < 32; segment++) {
			double a = Math.PI * 2.0D * segment / 32.0D;
			double b = Math.PI * 2.0D * (segment + 1) / 32.0D;
			Vec3 xyA = center.add(Math.cos(a) * radius, Math.sin(a) * radius,
					0.0D);
			Vec3 xyB = center.add(Math.cos(b) * radius, Math.sin(b) * radius,
					0.0D);
			Vec3 xzA = center.add(Math.cos(a) * radius, 0.0D,
					Math.sin(a) * radius);
			Vec3 xzB = center.add(Math.cos(b) * radius, 0.0D,
					Math.sin(b) * radius);
			Vec3 yzA = center.add(0.0D, Math.cos(a) * radius,
					Math.sin(a) * radius);
			Vec3 yzB = center.add(0.0D, Math.cos(b) * radius,
					Math.sin(b) * radius);
			line(lines, matrix, xyA, xyB, red, green, blue, 1.0F);
			line(lines, matrix, xzA, xzB, red, green, blue, 1.0F);
			line(lines, matrix, yzA, yzB, red, green, blue, 1.0F);
		}
	}

	private static void drawWorldBox(VertexConsumer lines, Matrix4f matrix,
			AABB box, float red, float green, float blue, float alpha) {
		Vec3[] corners = {
				new Vec3(box.minX, box.minY, box.minZ),
				new Vec3(box.maxX, box.minY, box.minZ),
				new Vec3(box.maxX, box.maxY, box.minZ),
				new Vec3(box.minX, box.maxY, box.minZ),
				new Vec3(box.minX, box.minY, box.maxZ),
				new Vec3(box.maxX, box.minY, box.maxZ),
				new Vec3(box.maxX, box.maxY, box.maxZ),
				new Vec3(box.minX, box.maxY, box.maxZ)
		};
		for (int index = 0; index < BOX_EDGES.length; index += 2) {
			line(lines, matrix, corners[BOX_EDGES[index]],
					corners[BOX_EDGES[index + 1]],
					red, green, blue, alpha);
		}
	}

	private static void line(VertexConsumer buffer, Matrix4f matrix,
			Vec3 start, Vec3 end, float red, float green,
			float blue, float alpha) {
		float normalX = (float) (end.x - start.x);
		float normalY = (float) (end.y - start.y);
		float normalZ = (float) (end.z - start.z);
		float length = (float) Math.sqrt(normalX * normalX
				+ normalY * normalY + normalZ * normalZ);
		if (length <= 1.0E-5F) {
			normalY = 1.0F;
		} else {
			normalX /= length;
			normalY /= length;
			normalZ /= length;
		}
		vertex(buffer, matrix, start, red, green, blue, alpha,
				normalX, normalY, normalZ);
		vertex(buffer, matrix, end, red, green, blue, alpha,
				normalX, normalY, normalZ);
	}

	private static void vertex(VertexConsumer buffer, Matrix4f matrix,
			Vec3 point, float red, float green, float blue, float alpha,
			float normalX, float normalY, float normalZ) {
		buffer.vertex(matrix, (float) point.x, (float) point.y,
						(float) point.z)
				.color(red, green, blue, alpha)
				.normal(normalX, normalY, normalZ)
				.endVertex();
	}
}

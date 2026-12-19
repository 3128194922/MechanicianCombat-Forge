package com.mechaniciancombat.client;

import com.mechaniciancombat.TkGunServer;
import com.mechaniciancombat.item.MechanicianHunterSpearItem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.RenderType;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3d;
import software.bernie.geckolib.cache.object.BakedGeoModel;
import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.renderer.GeoReplacedEntityRenderer;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** Draws the hunter spear from the authored deployment animation. */
public final class HunterSpearHeldRenderer
		extends GeoReplacedEntityRenderer<
				AbstractClientPlayer, MechanicianHunterSpearItem> {
	private static EntityRendererProvider.Context context;
	private static final Map<UUID, HunterSpearHeldRenderer> INSTANCES =
			new HashMap<>();
	private AbstractClientPlayer activePlayer;
	private double seconds;

	private HunterSpearHeldRenderer(EntityRendererProvider.Context context,
			MechanicianHunterSpearItem item) {
		super(context, new HunterSpearDeployGeoModel(), item);
	}

	public static void setContext(EntityRendererProvider.Context context) {
		HunterSpearHeldRenderer.context = context;
		INSTANCES.clear();
	}

	public static void clearSession() {
		INSTANCES.clear();
	}

	public static void renderIfActive(AbstractClientPlayer player,
			float yaw, float tickDelta, PoseStack matrices,
			MultiBufferSource consumers, int light) {
		if (context == null || player.level() == null
				|| !HunterSpearSkillClientState.isActive(player.getId())
				|| !(TkGunServer.HUNTER_SPEAR
				instanceof MechanicianHunterSpearItem item)) {
			return;
		}
		HunterSpearHeldRenderer instance = INSTANCES.get(player.getUUID());
		if (instance == null) {
			instance = new HunterSpearHeldRenderer(context, item);
			INSTANCES.put(player.getUUID(), instance);
		}
		instance.activePlayer = player;
		instance.seconds = HunterSpearSkillClientState.animationSeconds(
				player.getId(), player.level().getGameTime(), tickDelta);
		try {
			EntityRenderer<AbstractClientPlayer> renderer = instance;
			renderer.render(player, yaw, tickDelta, matrices, consumers, light);
		} finally {
			instance.activePlayer = null;
		}
	}

	@Override
	public void actuallyRender(PoseStack matrices,
			MechanicianHunterSpearItem animatable, BakedGeoModel model,
			RenderType renderType, MultiBufferSource consumers,
			VertexConsumer buffer, boolean isReRender, float tickDelta,
			int packedLight, int packedOverlay, float red, float green, float blue, float alpha) {
		super.actuallyRender(matrices, animatable, model, renderType,
				consumers, buffer, true, tickDelta,
				LightTexture.FULL_BRIGHT,
				packedOverlay, red, green, blue, alpha);
	}

	@Override
	public void renderRecursively(PoseStack matrices,
			MechanicianHunterSpearItem animatable, GeoBone bone,
			RenderType renderType, MultiBufferSource consumers,
			VertexConsumer buffer, boolean isReRender, float tickDelta,
			int packedLight, int packedOverlay, float red, float green, float blue, float alpha) {
		if (activePlayer != null) {
			HunterSpearHeldPose.apply(bone, seconds);
			if ("flag_maker".equals(bone.getName())
					&& activePlayer == Minecraft.getInstance().player) {
				Vector3d world = bone.getWorldPosition();
				HunterSpearSkillClientState.updateMarker(
						activePlayer.getId(),
						new Vec3(world.x, world.y, world.z));
			}
		}
		super.renderRecursively(matrices, animatable, bone, renderType,
				consumers, buffer, isReRender, tickDelta,
				LightTexture.FULL_BRIGHT,
				packedOverlay, red, green, blue, alpha);
	}

	@Override
	public void renderCubesOfBone(PoseStack matrices, GeoBone bone,
			VertexConsumer buffer, int packedLight, int packedOverlay,
			float red, float green, float blue, float alpha) {
		if ("spear".equals(bone.getName())) {
			super.renderCubesOfBone(
					matrices, bone, buffer, packedLight, packedOverlay, red, green, blue, alpha);
		}
	}
}

package com.mechaniciancombat.mixin;

import com.mechaniciancombat.TkGun;
import com.mechaniciancombat.client.ArmorDressingClientState;
import com.mechaniciancombat.client.HelmetClientState;
import com.mechaniciancombat.client.HunterSpearHeldRenderer;
import com.mechaniciancombat.client.JumpBackpackClientState;
import com.mechaniciancombat.client.WarBannerHeldRenderer;
import com.mechaniciancombat.client.MechanicianArmorGeometry;
import com.mechaniciancombat.client.PlayerLocomotionAnimation;
import com.mechaniciancombat.client.rig.BowgunRigClient;
import com.mechaniciancombat.client.rig.PlayerLocomotionRigClient;
import com.mechaniciancombat.item.MechanicianUndersuitItem;
import com.mechaniciancombat.item.MechanicianArmorPiece;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import com.mojang.blaze3d.vertex.PoseStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.Unique;

/**
 * 持枪时先让 GeckoLib 绘制枪械并采集身体姿势，然后继续原版 PlayerRenderer。
 * <ol>
 *   <li>把 {@code EntityRendererFactory.Context} 记下来 —— GeckoLib 的渲染器构造要用；</li>
 *   <li>渲染玩家时，如果手里是破垒重炮 → GeckoLib 绘制枪械，原版继续绘制身体与装备。</li>
 * </ol>
 */
@Mixin(PlayerRenderer.class)
public abstract class PlayerEntityRendererRigMixin {
	@Unique
	private boolean[] mechaniciancombat$modelVisibility = new boolean[10];

	@Inject(method = "<init>(Lnet/minecraft/client/renderer/entity/EntityRendererProvider$Context;Z)V", at = @At("TAIL"))
	private void mechaniciancombat$rememberContext(EntityRendererProvider.Context ctx, boolean slim, CallbackInfo ci) {
		BowgunRigClient.setContext(ctx);
		PlayerLocomotionRigClient.setContext(ctx);
		WarBannerHeldRenderer.setContext(ctx);
		HunterSpearHeldRenderer.setContext(ctx);
	}

	@Inject(method = "render(Lnet/minecraft/client/player/AbstractClientPlayer;FFLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V",
			at = @At("HEAD"), cancellable = true)
	private void mechaniciancombat$renderRig(AbstractClientPlayer player, float yaw, float tickDelta,
								 PoseStack matrices, MultiBufferSource consumers, int light, CallbackInfo ci) {
		if (ArmorDressingClientState.hidesPlayerRenderer(player.getId())) {
			ci.cancel();
			return;
		}
		PlayerRenderer renderer = (PlayerRenderer) (Object) this;
		{ PlayerModel model = renderer.getModel();
			mechaniciancombat$modelVisibility = new boolean[]{
					model.body.visible,
					model.leftArm.visible,
					model.rightArm.visible,
					model.leftLeg.visible,
					model.rightLeg.visible,
					model.leftSleeve.visible,
					model.rightSleeve.visible,
					model.leftPants.visible,
					model.rightPants.visible,
					model.jacket.visible
			};
		}
		if (!PlayerLocomotionAnimation.isFixedIdlePreview(
				player.getId())) {
			PlayerLocomotionRigClient.renderIfActive(
					player, yaw, tickDelta, matrices, consumers, light);
			BowgunRigClient.renderIfHolding(
					player, yaw, tickDelta, matrices, consumers, light);
			WarBannerHeldRenderer.renderIfActive(
					player, yaw, tickDelta, matrices, consumers, light);
			HunterSpearHeldRenderer.renderIfActive(
					player, yaw, tickDelta, matrices, consumers, light);
		}
	}

	@Inject(method = "render(Lnet/minecraft/client/player/AbstractClientPlayer;FFLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V",
			at = @At("RETURN"))
	private void mechaniciancombat$restoreUndersuitBody(AbstractClientPlayer player,
											 float yaw, float tickDelta,
											 PoseStack matrices,
											 MultiBufferSource consumers,
											 int light, CallbackInfo ci) {
		PlayerRenderer renderer = (PlayerRenderer) (Object) this;
		{ PlayerModel model = renderer.getModel();
			boolean[] visible = mechaniciancombat$modelVisibility;
			model.body.visible = visible[0];
			model.leftArm.visible = visible[1];
			model.rightArm.visible = visible[2];
			model.leftLeg.visible = visible[3];
			model.rightLeg.visible = visible[4];
			model.leftSleeve.visible = visible[5];
			model.rightSleeve.visible = visible[6];
			model.leftPants.visible = visible[7];
			model.rightPants.visible = visible[8];
			model.jacket.visible = visible[9];
		}
	}

	/**
	 * The gun rig already contains the authored crouch/focus pose. Letting the
	 * vanilla player model also enable its sneak pose applies two crouch rotations
	 * and body offsets to the same limbs.
	 */
	@Inject(method = "setModelProperties(Lnet/minecraft/client/player/AbstractClientPlayer;)V", at = @At("TAIL"))
	private void mechaniciancombat$suppressStackedVanillaCrouch(AbstractClientPlayer player,
													CallbackInfo ci) {
		boolean backpackPose = JumpBackpackClientState
				.suppressSneakPose(player.getId());
		boolean fixedIdlePreview = PlayerLocomotionAnimation
				.isFixedIdlePreview(player.getId());
		if (!fixedIdlePreview && !TkGun.holdingGun(player)
				&& !backpackPose) {
			mechaniciancombat$hideUndersuitBody(player);
			mechaniciancombat$updateHelmetHair(player);
			return;
		}
		PlayerRenderer renderer = (PlayerRenderer) (Object) this;
		PlayerModel model = renderer.getModel();
		if (fixedIdlePreview || TkGun.holdingGun(player)
				|| backpackPose) {
			model.crouching = false;
		}
		mechaniciancombat$hideUndersuitBody(player);
		mechaniciancombat$updateHelmetHair(player);
	}

	/**
	 * The first-person arm pass renders the vanilla skin directly. Hide those
	 * two model parts so the Accessories undersuit arm can replace them at the
	 * same hand transform.
	 */
	@Inject(method = "renderHand(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;ILnet/minecraft/client/player/AbstractClientPlayer;Lnet/minecraft/client/model/geom/ModelPart;Lnet/minecraft/client/model/geom/ModelPart;)V",
			at = @At("HEAD"))
	private void mechaniciancombat$replaceUndersuitFirstPersonArm(
			PoseStack matrices, MultiBufferSource consumers, int light,
			AbstractClientPlayer player, ModelPart arm,
			ModelPart sleeve, CallbackInfo ci) {
		if (MechanicianUndersuitItem.isEquipped(player)) {
			arm.visible = false;
			sleeve.visible = false;
			PlayerRenderer renderer =
					(PlayerRenderer) (Object) this;
			{ PlayerModel model = renderer.getModel();
				MechanicianArmorGeometry.Part part =
						arm == model.rightArm
								? MechanicianArmorGeometry.Part.RIGHT_ARM
								: MechanicianArmorGeometry.Part.LEFT_ARM;
				MechanicianArmorGeometry.render(
						MechanicianArmorPiece.UNDERSUIT, matrices,
						consumers, model, light, player, 0.0F, 0.0F,
						0.0F, part);
			}
		}
	}

	@Unique
	private void mechaniciancombat$hideUndersuitBody(AbstractClientPlayer player) {
		if (!MechanicianUndersuitItem.isEquipped(player)) {
			return;
		}
		PlayerRenderer renderer = (PlayerRenderer) (Object) this;
		{ PlayerModel model = renderer.getModel();
			// setModelPose() re-enables every body part. Hide the authored player
			// body after that reset so only the Accessories undersuit is visible.
			model.body.visible = false;
			model.leftArm.visible = false;
			model.rightArm.visible = false;
			model.leftLeg.visible = false;
			model.rightLeg.visible = false;
			model.leftSleeve.visible = false;
			model.rightSleeve.visible = false;
			model.leftPants.visible = false;
			model.rightPants.visible = false;
			model.jacket.visible = false;
		}
	}

	@Unique
	private void mechaniciancombat$updateHelmetHair(AbstractClientPlayer player) {
		if (!MechanicianUndersuitItem.isWearingOuterSet(player)) {
			return;
		}
		PlayerRenderer renderer = (PlayerRenderer) (Object) this;
		{ PlayerModel model = renderer.getModel();
			model.hat.visible = !HelmetClientState.shouldHideHair(player);
		}
	}
}

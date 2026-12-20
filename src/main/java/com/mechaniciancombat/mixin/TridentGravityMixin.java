package com.mechaniciancombat.mixin;

import com.mechaniciancombat.TkGunServer;
import com.mechaniciancombat.entity.MoltenTridentEntity;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.entity.projectile.ThrownTrident;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** 1.20.1 在箭矢 tick 内直接扣除重力；仅对本模组指定弹体调整该 Y 分量。 */
@Mixin(AbstractArrow.class)
public abstract class TridentGravityMixin {
	@ModifyArg(
			method = "tick",
			at = @At(value = "INVOKE",
					target = "Lnet/minecraft/world/entity/projectile/AbstractArrow;setDeltaMovement(DDD)V"),
			index = 1)
	private double mechaniciancombat$adjustArrowGravity(double nextY) {
		Entity entity = (Entity) (Object) this;
		if (TkGunServer.isBackpackProjectile(entity)) {
			if (entity instanceof ThrownTrident trident
					&& TkGunServer.BOLT != null
					&& ((TridentEntityAccessor) trident)
							.mechaniciancombat$getTridentItem().is(TkGunServer.BOLT)) {
				return nextY + 0.05D - 0.017D;
			}
			return nextY + 0.05D - (0.05D / 3.0D);
		}
		if (entity instanceof MoltenTridentEntity molten && molten.isGunFired()) {
			return nextY + 0.05D;
		}
		if (entity instanceof ThrownTrident trident
				&& TkGunServer.BOLT != null
				&& ((TridentEntityAccessor) trident)
						.mechaniciancombat$getTridentItem().is(TkGunServer.BOLT)) {
			return nextY + 0.05D - 0.017D;
		}
		return nextY;
	}

	@Inject(method = "tick", at = @At("TAIL"))
	private void mechaniciancombat$orientFloatingTrident(CallbackInfo ci) {
		if (!((Object) this instanceof ThrownTrident trident)
				|| (Object) this instanceof MoltenTridentEntity
				|| !trident.isNoGravity()
				|| !trident.isNoPhysics()) {
			return;
		}
		if (trident.isSilent()) {
			// 待机环绕玩家：垂直竖立，尖端朝天。
			trident.setXRot(90.0F);
			trident.xRotO = 90.0F;
			return;
		}
		// 突刺/滞留/收回：抵消 noPhysics 导致的水平 180° 倒飞翻转。
		Vec3 velocity = trident.getDeltaMovement();
		if (velocity.lengthSqr() <= 1.0E-6D) {
			return;
		}
		double horizontal = Math.sqrt(
				velocity.x * velocity.x + velocity.z * velocity.z);
		float forwardYaw = (float) (
				Mth.atan2(velocity.x, velocity.z) * (180.0D / Math.PI));
		float forwardPitch = (float) (
				Mth.atan2(velocity.y, horizontal) * (180.0D / Math.PI));
		trident.setYRot(forwardYaw);
		trident.setXRot(forwardPitch);
		if (Math.abs(Mth.wrapDegrees(
				forwardYaw - trident.yRotO)) > 90.0F) {
			trident.yRotO = forwardYaw;
		}
		if (Math.abs(forwardPitch - trident.xRotO) > 45.0F) {
			trident.xRotO = forwardPitch;
		}
	}
}

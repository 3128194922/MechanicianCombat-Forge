package com.mechaniciancombat.mixin;

import com.mechaniciancombat.client.FallbackShoulderCamera;
import com.mechaniciancombat.client.CameraPerspectiveTransition;
import net.minecraft.client.Camera;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.BlockGetter;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = Camera.class, priority = 2000)
public abstract class FallbackShoulderCameraMixin {
	@Shadow
	protected abstract void setPosition(double x, double y, double z);

	@Shadow
	protected abstract void setRotation(float yaw, float pitch);

	@Inject(method = "setup(Lnet/minecraft/world/level/BlockGetter;Lnet/minecraft/world/entity/Entity;ZZF)V",
			at = @At("TAIL"))
	private void mechaniciancombat$applyFallbackShoulder(BlockGetter view, Entity focusedEntity,
											  boolean thirdPerson, boolean inverseView,
											  float tickDelta, CallbackInfo ci) {
		if (thirdPerson && !inverseView) {
			FallbackShoulderCamera.Pose pose =
					FallbackShoulderCamera.computePose(view, focusedEntity, tickDelta);
			if (pose != null) {
				this.setPosition(pose.position().x, pose.position().y,
						pose.position().z);
				this.setRotation(pose.yaw(), pose.pitch());
			}
		}
		Camera camera = (Camera) (Object) this;
		CameraPerspectiveTransition.Pose transition =
				CameraPerspectiveTransition.apply(camera.getPosition(),
						camera.getYRot(), camera.getXRot());
		if (transition != null) {
			this.setPosition(transition.position().x,
					transition.position().y, transition.position().z);
			this.setRotation(transition.yaw(), transition.pitch());
		}
	}
}

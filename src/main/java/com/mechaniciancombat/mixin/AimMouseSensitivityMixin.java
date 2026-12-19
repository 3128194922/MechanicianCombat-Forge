package com.mechaniciancombat.mixin;

import com.mechaniciancombat.client.GunCamera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.MouseHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.lang.reflect.Field;

/** 瞄准状态下把每帧鼠标位移减半，不改玩家保存的鼠标灵敏度。 */
@Mixin(MouseHandler.class)
public abstract class AimMouseSensitivityMixin {
	private static Field mechaniciancombat$deltaX;
	private static Field mechaniciancombat$deltaY;

	@Inject(method = "turnPlayer", at = @At("HEAD"))
	private void mechaniciancombat$halveAimMouseDelta(double timeDelta, CallbackInfo ci) {
		Minecraft client = Minecraft.getInstance();
		if (client.player == null || !GunCamera.aiming(client)) {
			return;
		}
		try {
			// Mouse 是 intermediary 类；字段名不使用 named 名称，避免无 refmap 时错位。
			if (mechaniciancombat$deltaX == null || mechaniciancombat$deltaY == null) {
				Field x = MouseHandler.class.getDeclaredField("accumulatedDX");
				Field y = MouseHandler.class.getDeclaredField("accumulatedDY");
				x.setAccessible(true);
				y.setAccessible(true);
				mechaniciancombat$deltaX = x;
				mechaniciancombat$deltaY = y;
			}
			mechaniciancombat$deltaX.setDouble(this, mechaniciancombat$deltaX.getDouble(this) * 0.5D);
			mechaniciancombat$deltaY.setDouble(this, mechaniciancombat$deltaY.getDouble(this) * 0.5D);
		} catch (ReflectiveOperationException ignored) {
			// 输入表现失败不影响游戏运行。
		}
	}
}

package com.mechaniciancombat.client;

import com.mechaniciancombat.TkGun;
import com.mechaniciancombat.TkGunParticles;
import com.mechaniciancombat.client.rig.BowgunRigRenderer;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/** 雷锤动画粒子关键帧的客户端桥接。 */
public final class ThunderHammerParticleEvents {
	private record LastEvent(long tick, String effect, String locator) {
	}

	private static final Map<UUID, LastEvent> LAST_EVENTS = new ConcurrentHashMap<>();

	/**
	 * 公共侧 `ThunderHammerFpaItem` 的关键帧回调只能经由这里取本机玩家。
	 *
	 * <p>`Minecraft.player` 的声明类型是 `LocalPlayer`，一旦这个字段访问出现在公共类里，
	 * 专用服务端在注册物品（类校验）阶段就会去加载 `LocalPlayer` 并崩溃。
	 */
	public static boolean playForLocalPlayer(String effect, String locator) {
		Player player = Minecraft.getInstance().player;
		return player != null && play(player, effect, locator);
	}

	public static boolean play(Player player, String effect, String locator) {
		String key = effect == null ? "" : effect.trim();
		if (player == null || player.level() == null || !TkGun.isThunderHammer(player)) {
			return false;
		}
		String marker = locator == null || locator.isBlank() ? "effects" : locator.trim();
		if (!"thunder".equals(key) && !"thunder_big".equals(key)
				&& !"energy_converge".equals(key) && !"energy_xplo".equals(key)
				&& !"skill_spark".equals(key)) {
			return false;
		}
		long now = player.level().getGameTime();
		LastEvent previous = LAST_EVENTS.get(player.getUUID());
		if (previous != null && previous.tick() == now
				&& previous.effect().equals(key) && previous.locator().equals(marker)) {
			return true;
		}
		LAST_EVENTS.put(player.getUUID(), new LastEvent(now, key, marker));
		Vec3 position = resolvePosition(player, marker);
		switch (key) {
			case "thunder" -> player.level().addParticle(TkGunParticles.THUNDER,
					position.x, position.y, position.z, 0.0D, 0.0D, 0.0D);
			case "thunder_big" -> {
				boolean charge = "EFFECT_1".equals(marker) || "EFFECT_2".equals(marker);
				player.level().addParticle(charge ? TkGunParticles.THUNDER_BIG_CHARGE
								: TkGunParticles.THUNDER_BIG,
						position.x, position.y, position.z, 0.0D, 0.0D, 0.0D);
			}
			case "energy_converge" -> {
				if (!EnergyParticle.spawnAttached(player, position, marker)) {
					player.level().addParticle(TkGunParticles.ENERGY_CONVERGE,
							position.x, position.y, position.z, 0.0D, 0.0D, 0.0D);
				}
			}
			case "energy_xplo" -> player.level().addParticle(TkGunParticles.ENERGY_XPLO,
					position.x, position.y, position.z, 0.0D, 0.0D, 0.0D);
			case "skill_spark" -> player.level().addParticle(TkGunParticles.SKILL_SPARK,
					position.x, position.y, position.z, 0.0D, 0.0D, 0.0D);
			default -> {
				return false;
			}
		}
		return true;
	}

	public static void clear() {
		LAST_EVENTS.clear();
	}

	public static void clearConverge(Player player) {
		if (player == null) {
			return;
		}
		LAST_EVENTS.remove(player.getUUID());
	}

	private static Vec3 resolvePosition(Player player, String locator) {
		Vec3 position = "effects".equals(locator) || "EFFECT_1".equals(locator)
				|| "EFFECT_2".equals(locator)
				? BowgunRigRenderer.effectsPosition(player.getId())
				: BowgunRigRenderer.locatorPosition(player.getId());
		if (position != null) {
			return position;
		}
		return player.getEyePosition().add(player.getViewVector(1.0F).scale(0.75D));
	}

	private ThunderHammerParticleEvents() {
	}
}

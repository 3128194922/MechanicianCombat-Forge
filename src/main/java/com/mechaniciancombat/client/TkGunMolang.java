package com.mechaniciancombat.client;

import com.mechaniciancombat.TkGun;
import com.mechaniciancombat.client.rig.BowgunRig;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import software.bernie.geckolib.core.molang.MolangParser;

import java.util.HashMap;
import java.util.Map;
import java.util.function.DoubleSupplier;

/**
 * Registers the view queries used by the upstream animations on GeckoLib
 * 4.8.4, which predates {@code MolangQueries.Actor}.
 */
public final class TkGunMolang {
	private static boolean installed;
	private static final boolean VERBOSE =
			System.getProperty("mechaniciancombat.demo") != null
					|| System.getProperty("mechaniciancombat.verbose") != null;
	private static final Map<String, Long> PROBE_TICK = new HashMap<>();
	private static FortressBackAnimatable activeBack;

	private TkGunMolang() {
	}

	public static void setActiveBack(FortressBackAnimatable back) {
		activeBack = back;
	}

	public static void clearActiveBack() {
		activeBack = null;
	}

	public static void install() {
		if (installed) {
			return;
		}
		installed = true;
		set("query.head_x_rotation", TkGunMolang::headXRotation);
		set("query.body_x_rotation", TkGunMolang::bodyXRotation);
		set("query.head_y_rotation", TkGunMolang::headYRotation);
		set("query.body_y_rotation", TkGunMolang::bodyYRotation);
		set("query.ground_speed", TkGunMolang::groundSpeed);
		set("query.fortress_back_pitch", TkGunMolang::fortressBackPitch);
		set("query.fortress_back_comp_y", TkGunMolang::fortressBackCompY);
		set("query.fortress_back_roll", TkGunMolang::fortressBackRoll);
		set("query.fortress_back_sag", TkGunMolang::fortressBackSag);
		set("query.fortress_back_gun_rx", TkGunMolang::fortressBackGunRx);
		set("query.fortress_back_gun_rz", TkGunMolang::fortressBackGunRz);
		set("query.fortress_back_lc1_rx", TkGunMolang::fortressBackLc1Rx);
		set("query.fortress_back_lc1_rz", TkGunMolang::fortressBackLc1Rz);
		set("query.fortress_back_lc_bend", TkGunMolang::fortressBackLcBend);
		set("query.fortress_back_lc_sy", TkGunMolang::fortressBackLcSy);
		set("query.fortress_back_rc1_rx", TkGunMolang::fortressBackRc1Rx);
		set("query.fortress_back_rc1_rz", TkGunMolang::fortressBackRc1Rz);
		set("query.fortress_back_rc_bend", TkGunMolang::fortressBackRcBend);
		set("query.fortress_back_rc_sy", TkGunMolang::fortressBackRcSy);
		TkGun.LOGGER.info(
				"[mechaniciancombat] Molang 视角与 FortressBack 查询已注册（GeckoLib 4.8.4 兼容）");
	}

	private static void set(String name, DoubleSupplier supplier) {
		MolangParser.INSTANCE.setValue(name, probe(name, supplier));
	}

	private static DoubleSupplier probe(String name, DoubleSupplier supplier) {
		return () -> {
			double value = supplier.getAsDouble();
			if (VERBOSE) {
				long now = System.currentTimeMillis();
				Long last = PROBE_TICK.get(name);
				if (last == null || now - last >= 1000L) {
					PROBE_TICK.put(name, now);
					TkGun.LOGGER.info(
							"[mechaniciancombat] Molang query {} = {}",
							name, Math.round(value * 100.0D) / 100.0D);
				}
			}
			return value;
		};
	}

	private static LivingEntity currentPlayer() {
		LivingEntity player = BowgunRig.CURRENT_PLAYER;
		return player != null ? player : null;
	}

	private static float partialTick() {
		Minecraft client = Minecraft.getInstance();
		return client.getFrameTime();
	}

	private static double groundSpeed() {
		if (activeBack != null) {
			return activeBack.smoothedGroundSpeed();
		}
		LivingEntity player = currentPlayer();
		return player == null ? 0.0D
				: player.getDeltaMovement().horizontalDistance() * 20.0D;
	}

	private static double headXRotation() {
		LivingEntity player = currentPlayer();
		if (player == null) {
			return 0.0D;
		}
		Minecraft client = Minecraft.getInstance();
		if (player == client.player && GunCamera.active(client)) {
			return -client.gameRenderer.getMainCamera().getXRot();
		}
		return -Mth.lerp(partialTick(), player.xRotO, player.getXRot());
	}

	private static double bodyXRotation() {
		LivingEntity player = currentPlayer();
		if (player != null && GunClientState.isMortar(player.getId())) {
			return 0.0D;
		}
		if (player != null && player == Minecraft.getInstance().player
				&& GunCamera.hasFocusBodyXRotation()) {
			return GunCamera.focusBodyXRotation(partialTick());
		}
		return headXRotation();
	}

	private static double headYRotation() {
		LivingEntity player = currentPlayer();
		if (player == null
				|| isLocalAiming(player)
				|| GunClientState.isMortar(player.getId())) {
			return 0.0D;
		}
		return -Mth.wrapDegrees(player.getYHeadRot() - player.yBodyRot);
	}

	private static double bodyYRotation() {
		LivingEntity player = currentPlayer();
		return player == null ? 0.0D
				: Mth.lerp(partialTick(), player.yBodyRotO, player.yBodyRot);
	}

	private static boolean isLocalAiming(LivingEntity player) {
		Minecraft client = Minecraft.getInstance();
		if (client.player != player) {
			return false;
		}
		if (client.options.keyUse.isDown()) {
			return GunCamera.aimAllowed(client);
		}
		return GunClientState.focused(player.getId());
	}

	private static FortressBackAnimatable back() {
		return activeBack;
	}

	private static double fortressBackPitch() {
		return back() == null ? 0.0D : back().primaryPitchDeg();
	}

	private static double fortressBackCompY() {
		return back() == null ? 0.0D : back().compYDeg();
	}

	private static double fortressBackRoll() {
		return back() == null ? 0.0D : back().rollDeg();
	}

	private static double fortressBackSag() {
		return back() == null ? 0.0D : back().sagPx();
	}

	private static double fortressBackGunRx() {
		return back() == null ? 0.0D : back().gunRxDeg();
	}

	private static double fortressBackGunRz() {
		return back() == null ? 0.0D : back().gunRzDeg();
	}

	private static double fortressBackLc1Rx() {
		return back() == null ? 0.0D : back().leftChain1RxDeg();
	}

	private static double fortressBackLc1Rz() {
		return back() == null ? 0.0D : back().leftChain1RzDeg();
	}

	private static double fortressBackLcBend() {
		return back() == null ? 0.0D : back().leftChainBendDeg();
	}

	private static double fortressBackLcSy() {
		return back() == null ? 1.0D : back().leftChainScaleY();
	}

	private static double fortressBackRc1Rx() {
		return back() == null ? 0.0D : back().rightChain1RxDeg();
	}

	private static double fortressBackRc1Rz() {
		return back() == null ? 0.0D : back().rightChain1RzDeg();
	}

	private static double fortressBackRcBend() {
		return back() == null ? 0.0D : back().rightChainBendDeg();
	}

	private static double fortressBackRcSy() {
		return back() == null ? 1.0D : back().rightChainScaleY();
	}
}

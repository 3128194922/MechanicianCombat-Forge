package com.mechaniciancombat.client;

import com.mechaniciancombat.TkGun;
import com.mechaniciancombat.CombatRollHook;
import com.mechaniciancombat.TkGunParticles;
import com.mechaniciancombat.net.GunFocusPayload;
import com.mechaniciancombat.net.GunFallAttackPayload;
import com.mechaniciancombat.net.GunFirePayload;
import com.mechaniciancombat.net.GunJumpPayload;
import com.mechaniciancombat.net.GunReloadPayload;
import com.mechaniciancombat.net.GunRollPayload;
import com.mechaniciancombat.net.GunStatePayload;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import com.mechaniciancombat.client.ClientNetwork;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.CameraType;
import net.minecraft.client.KeyMapping;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.core.BlockPos;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.world.item.ItemStack;
import org.lwjgl.glfw.GLFW;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * 客户端：
 *  1. 玩家身体和持枪动画由 GeckoLib rig 渲染；
 *  2. 处理瞄准、开火、专注、装填和闪避输入；
 *  3. 左键"攻击" -> 给服务端发开火请求。
 */
public class TkGunClient implements ClientModInitializer {
	/** 专注由潜行键切换，测试端绑定为 Z。 */
	/** 持枪时沿用原版“交换副手”键主动装填；原版交换包由双端防护拦截。 */
	public static final KeyMapping BACKPACK_ACTION_KEY = KeyBindingHelper.registerKeyBinding(
			new KeyMapping("key.mechaniciancombat.backpack_action", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_X, "category.mechaniciancombat"));
	public static final KeyMapping HELMET_TOGGLE_KEY = KeyBindingHelper.registerKeyBinding(
			new KeyMapping("key.mechaniciancombat.helmet_toggle", InputConstants.Type.KEYSYM,
					GLFW.GLFW_KEY_G, "category.mechaniciancombat"));
	public static final KeyMapping AMMO_RING_KEY = KeyBindingHelper.registerKeyBinding(
			new KeyMapping("key.mechaniciancombat.ammo_ring", InputConstants.Type.MOUSE,
					GLFW.GLFW_MOUSE_BUTTON_MIDDLE, "category.mechaniciancombat"));
	private static boolean attackWasDown = false;
	private static boolean meleeAttackDown = false;
	private static boolean backpackActionDown = false;
	private static boolean missileBoxHeld = false;
	private static int heraldKeyHoldTicks = 0;
	private static boolean soulAnchorKeyDown = false;
	private static boolean soulAnchorSneakDown = false;
	private static boolean helmetToggleKeyDown = false;
	private static boolean armorStationUseDown = false;
	private static boolean armorStationSneakDown = false;
	private static boolean armorStationHelmetDown = false;
	private static boolean armorStationInventoryUiDown = false;
	/** 左键已经连着按了多少 tick（用来区分"轻点"和"按住连发"）。 */
	private static int attackHeldTicks = 0;
	/** Z（或改键后的那个键）上一 tick 是否按着 —— 自己做边沿检测，不依赖原版 KeyBinding。 */
	private static boolean focusKeyDown = false;
	private static boolean jumpKeyDown = false;
	private static int lastBasicCombatGroundedTick = -100;
	private static int lastSilentStormGroundedTick = -100;
	/** RTT grace window after sending Silent Storm GunJumpPayload so airborne Space triggers fall attack cleanly. */
	private static int silentStormJumpPendingUntil = -1;
	/** Tracks whether a held/pressed dodge pre-input was already forwarded during the current Silent Storm FALL_ATTACK. */
	private static boolean silentStormFallDodgeSent = false;
	private static boolean kineticSwordMoveInput = false;
	private static boolean kineticSwordBackwardInput = false;
	private static int kineticSwordSpecialPacketShotSeq = -1;
	private static boolean kineticSwordSpecialKeyDown = false;
	private static boolean thunderHammerSpecialKeyDown = false;
	/** One physical press is shared by the keybinding and Pick Block bridge. */
	private static boolean ammoRingHandledThisTick = false;
	/** 连发补包是否已经打过日志（一次按住只打一行，别刷屏）。 */
	private static boolean autoFireLogged = false;
	/** F 键上一 tick 是否按着（自己做边沿检测）。 */
	private static boolean reloadKeyDown = false;
	private static int reloadKeyHoldTicks = 0;
	private static boolean legacyOffhandKeyMigrationChecked = false;
	private static boolean backpackRollConflictLogged = false;
	/** 合并到疾跑键的闪避输入上一 tick 是否按着。 */
	private static boolean rollKeyDown = false;
	private static net.minecraft.server.packs.resources.ResourceManager lastResourceManager;
	private static net.minecraft.client.multiplayer.ClientLevel lastClientWorld;

	static boolean usesSprintDodge(Minecraft client) {
		return client != null && client.player != null
				&& (com.mechaniciancombat.item.MechanicianUndersuitItem
						.isWearingFullSet(client.player)
						|| TkGun.holdingGun(client.player));
	}

	static boolean readRollKeyDown(Minecraft client) {
		return client != null && client.screen == null
				&& usesSprintDodge(client)
				&& !isBackpackBoundToSprint(client)
				&& keyDown(client, client.options.keySprint);
	}

	private static boolean samePhysicalInput(InputConstants.Key first,
			InputConstants.Key second) {
		return first != null && second != null
				&& first.getValue() >= 0 && second.getValue() >= 0
				&& first.getType() == second.getType()
				&& first.getValue() == second.getValue();
	}

	private static boolean isBackpackBoundToSprint(Minecraft client) {
		return client != null && client.options != null
				&& client.options.keySprint != null
				&& samePhysicalInput(BACKPACK_ACTION_KEY.getKey(),
						client.options.keySprint.getKey());
	}

	private static boolean isRollLikeMappingName(String name) {
		if (name == null) {
			return false;
		}
		String lower = name.toLowerCase(java.util.Locale.ROOT);
		return lower.contains("combatroll")
				|| lower.contains("combat_roll")
				|| lower.endsWith(".roll")
				|| lower.endsWith("_roll")
				|| lower.contains(".roll.")
				|| lower.contains("_roll_");
	}

	/**
	 * A roll key that shares the backpack action key must not fire when the
	 * backpack key is used. This covers Combat Roll and any other mod (for
	 * example Monsters Expansion) that polls its own roll KeyMapping directly.
	 */
	public static boolean shouldSuppressRollKeyMapping(KeyMapping mapping) {
		if (mapping == null || mapping == BACKPACK_ACTION_KEY) {
			return false;
		}
		Minecraft client = Minecraft.getInstance();
		if (client == null || client.screen != null
				|| !isRollLikeMappingName(mapping.getName())) {
			return false;
		}
		if (samePhysicalInput(BACKPACK_ACTION_KEY.getKey(),
				mapping.getKey())) {
			if (!backpackRollConflictLogged) {
				backpackRollConflictLogged = true;
				TkGun.LOGGER.info(
						"[mechaniciancombat] backpack action key {} suppresses conflicting roll mapping {}",
						BACKPACK_ACTION_KEY.getKey().getDisplayName()
								.getString(),
						mapping.getName());
			}
			return true;
		}
		return false;
	}

	/** Combat Roll's own roll key collides with this mod's backpack action key. */
	public static boolean isBackpackCombatRollConflict() {
		return isBackpackCombatRollConflict(Minecraft.getInstance());
	}

	public static boolean isBackpackCombatRollConflict(Minecraft client) {
		if (client == null || client.options == null
				|| client.options.keyMappings == null) {
			return false;
		}
		InputConstants.Key backpack = BACKPACK_ACTION_KEY.getKey();
		if (backpack == null || backpack.getValue() < 0) {
			return false;
		}
		for (KeyMapping mapping : client.options.keyMappings) {
			if (mapping == null || mapping == BACKPACK_ACTION_KEY) {
				continue;
			}
			String name = mapping.getName();
			if (name == null) {
				continue;
			}
			String lower = name.toLowerCase(java.util.Locale.ROOT);
			if ((lower.contains("combatroll")
					|| lower.contains("combat_roll"))
					&& samePhysicalInput(backpack, mapping.getKey())) {
				return true;
			}
		}
		return false;
	}

	/**
	 * Key-press frame used to let dodge read the intended direction before
	 * focus locks input. Dodge is merged onto the vanilla sprint key and uses
	 * the mod-native roll path without any extra dodge keybind.
	 */
	public static boolean isRollTriggerTick(Minecraft client) {
		return client != null && client.player != null
				&& readRollKeyDown(client) && !rollKeyDown
				&& GunClientState.canTriggerDodge(client.player.getId());
	}

	private static boolean isInputDown(Minecraft client, InputConstants.Key key) {
		if (key == null || key.getValue() < 0 || client.getWindow() == null) {
			return false;
		}
		long handle = client.getWindow().getWindow();
		return key.getType() == InputConstants.Type.MOUSE
				? GLFW.glfwGetMouseButton(handle, key.getValue()) == GLFW.GLFW_PRESS
				: InputConstants.isKeyDown(handle, key.getValue());
	}

	/**
	 * 把 KeyBinding 的当前绑定解析成可直接轮询的键。
	 *
	 * <p>不能用 {@link KeyBinding#wasPressed()}：默认 F 同时是原版“副手交换”，
	 * 原版会先把这个按压计数消费掉，轮到本模组时就永远是 false。
	 */
	private static InputConstants.Key bindingKey(KeyMapping binding, int fallback) {
		try {
			String translationKey = binding.saveString();
			if (translationKey == null || translationKey.endsWith(".unknown")) {
				// 玩家主动清空绑定时保持“无按键”，不要偷偷退回 F/K。
				return InputConstants.UNKNOWN;
			}
			InputConstants.Key key = InputConstants.getKey(translationKey);
			if (key.getType() == InputConstants.Type.KEYSYM || key.getType() == InputConstants.Type.MOUSE) {
				return key;
			}
		} catch (Throwable ignored) {
			// 无法解析时退回默认键
		}
		return InputConstants.Type.KEYSYM.getOrCreate(fallback);
	}

	/** Whether both bindings resolve to the same physical key or mouse button. */
	private static boolean isBoundToSameInput(KeyMapping first, KeyMapping second) {
		if (first == null || second == null) {
			return false;
		}
		try {
			InputConstants.Key firstKey =
					InputConstants.getKey(first.saveString());
			InputConstants.Key secondKey =
					InputConstants.getKey(second.saveString());
			return firstKey.getValue() >= 0
					&& firstKey.getType() == secondKey.getType()
					&& firstKey.getValue() == secondKey.getValue();
		} catch (Throwable ignored) {
			return false;
		}
	}

	private static boolean canOpenAmmoRing(Minecraft client) {
		return client != null && client.player != null
				&& client.screen == null
				&& TkGun.holdingGun(client.player)
				&& !TkGun.isMeleeWeapon(client.player);
	}

	private static void openAmmoRing(Minecraft client, String source) {
		if (!canOpenAmmoRing(client)) {
			return;
		}
		InputConstants.Key key = bindingKey(
				AMMO_RING_KEY, GLFW.GLFW_MOUSE_BUTTON_MIDDLE);
		ClientNetwork.send(new com.mechaniciancombat.net.OpenAmmoStoragePayload());
		TkGun.LOGGER.info(
				"[mechaniciancombat] 弹药环键 {}（码 {}，来源 {}）-> 打开弹药环",
				key.getDisplayName().getString(), key.getValue(), source);
	}

	/**
	 * Receives the exact GLFW key/mouse press before vanilla input locks run.
	 * This keeps short presses from being lost while focus or another input
	 * handler owns {@code handleInputEvents()}.
	 */
	public static void handleAmmoRingRawInput(InputConstants.Key pressed) {
		if (pressed == null || pressed.getValue() < 0
				|| ammoRingHandledThisTick) {
			return;
		}
		InputConstants.Key bound = bindingKey(
				AMMO_RING_KEY, GLFW.GLFW_MOUSE_BUTTON_MIDDLE);
		if (bound.getType() != pressed.getType()
				|| bound.getValue() != pressed.getValue()) {
			return;
		}
		Minecraft client = Minecraft.getInstance();
		if (!canOpenAmmoRing(client)) {
			return;
		}
		openAmmoRing(client, "raw_input");
		ammoRingHandledThisTick = true;
	}

	/**
	 * Cancels vanilla Pick Block only while it shares the ammo-ring binding.
	 * The raw input hook normally handles the request first; this callback is
	 * the fallback for launchers/loaders where that hook is unavailable.
	 */
	public static boolean openAmmoRingFromPickBlock(Minecraft client) {
		if (!canOpenAmmoRing(client)
				|| !isBoundToSameInput(
						AMMO_RING_KEY, client.options.keyPickItem)) {
			return false;
		}
		if (!ammoRingHandledThisTick) {
			openAmmoRing(client, "pick_block_bridge");
			ammoRingHandledThisTick = true;
		}
		return true;
	}
	private static boolean selfTested = false;
	private static int ticks;
	/**
	 * 每个玩家的"在动"跟踪：上一 tick 的水平位置 + 这个 tick 之前都算"在动"的截止 tick。
	 *
	 * <p>⚠️ 2026-10-13 用户实测报的 bug：跑一段停下来**不回 idle**（一直卡在 run）。
	 * 根因是原来用 `Entity.horizontalSpeed` 判"在动"，而 MC 源码里这个字段
	 * **只在 `Entity.move()` 里 `+=`，没有任何衰减/归零**（`Entity.java` 里唯一的写入点），
	 * 跑起来之后就永久大于阈值 —— 判定永远是"在动"。
	 * 现在改成**自己算位置增量**：对本地玩家和别的玩家都成立（远处玩家的 velocity 不一定同步，
	 * 但位置一定同步），停下 {@link #MOVING_HOLD_TICKS} tick 后就落回 idle。
	 */
	private static final class Move {
		double x;
		double z;
		int until;
		/** 最近一次动起来的位移分量（世界坐标；取"还在动的这段时间里最后一次真实位移"）。 */
		double dx;
		double dz;
		/** 位移发生时玩家的朝向（度）：用来把位移投到"前/右"基上挑四方向走动动画。 */
		float yaw;
		/**
		 * 那一下**是不是疾跑**（用户 2026-10-16："非冲刺状态的玩家需要进行 walk_front/back/left/right 动画"）。
		 *
		 * <p>为什么要单独记：以前靠速度阈值 0.18 格/tick 判"跑"，而**普通走路就是 0.216 格/tick** ——
		 * 走路一直被当成跑（永远播 `run`），四方向走动动画根本用不上。现在以原版 {@code isSprinting()}
		 * 为准，速度阈值只当兜底。
		 */
		boolean sprinting;
		/**
		 * 是否允许用水平速度阈值兜底判定 run。着甲闪避与近战闪避由状态机切换控制，
		 * 取消加速后禁止被残余惯性或移速阈值重新拉回疾跑动画。
		 */
		boolean allowSpeedRunFallback = true;
		/**
		 * 采样那一下**是不是正拿着枪瞄着**（右键按住）—— 用户 2026-10-17："将原版疾跑状态下按瞄准按键
		 * 调整为取消疾跑"。瞄着的时候一律按 `walk_*` 走（就算位移量到了疾跑量级也不给 `run`）。
		 */
		boolean aiming;
		/** walk_* 动画的归一化相位（0..1，1 秒一轮），用于同步 chest 的 Y 起伏。 */
		float walkPhase;
		/** walk_* 胸部起伏权重；停步后淡出，避免 PlayerAnimator 采样时瞬间回零。 */
		float walkBobWeight;
		/** walk_* 动画倍速 = 实际水平速度 / 标准步行速度。 */
		float walkAnimationSpeed = 1.0F;
		/** 非解耦加速疾跑侧移时的渲染期机身偏转角（度，右正左负）与压弯侧倾角（度）。 */
		float prevCoupledStrafeYawDeg;
		float coupledStrafeYawDeg;
		float prevCoupledStrafeBankDeg;
		float coupledStrafeBankDeg;
	}

	private static final Map<Integer, Move> MOVES = new HashMap<>();
	private static final UUID GUN_STEP_MODIFIER =
			com.mechaniciancombat.util.AttributeIds.uuid(
					TkGun.id("gun_step_height"));
	private static boolean heldGunLastTick;
	private static ResourceLocation heldWeaponDefinitionId;
	/** 停下之后还当作"在动"几 tick，免得临界速度来回抖。 */
	private static final int MOVING_HOLD_TICKS = 4;
	/** 停步后用 4 tick 把手工胸部起伏淡出，而不是在同一帧硬切回 0。 */
	private static final float WALK_BOB_FADE_PER_TICK = 0.25F;
	/** 每 tick 水平位移超过 0.02 格（= 0.4 格/秒）才算走（潜行 0.065、疾跑 0.28 都远超它）。 */
	private static final double MOVING_EPS2 = 0.02 * 0.02;
	/** Gun walk cycles are authored at 1.0 s. Match the 0.75 s sword reference. */
	public static final float GUN_WALK_SPEED_MULTIPLIER = 0.75F;
	private static final float NORMAL_WALK_ANIMATION_SPEED = 0.216F;
	private static final float GUN_WALK_ANIMATION_SPEED =
			NORMAL_WALK_ANIMATION_SPEED * GUN_WALK_SPEED_MULTIPLIER;

	/** 某个玩家现在算不算"在走/在跑"（走路和疾跑共用 run 动画，见 BowgunRig.pick）。 */
	public static boolean isMoving(int entityId) {
		Move m = MOVES.get(entityId);
		return m != null && ticks < m.until;
	}

	/** walk_* 循环相位（0..1）；未移动时归零。 */
	public static float walkPhase(int entityId) {
		Move m = MOVES.get(entityId);
		return m == null ? 0.0F : m.walkPhase;
	}

	/** 手工 chest 起伏的权重（0 = 完全静止，1 = 完整 walk_* 起伏）。 */
	public static float walkBobWeight(int entityId) {
		Move m = MOVES.get(entityId);
		return m == null ? 0.0F : m.walkBobWeight;
	}

	/** walk_* 动画应按玩家实际行走速度播放的倍速。 */
	public static float walkAnimationSpeed(int entityId) {
		Move m = MOVES.get(entityId);
		return m == null ? 1.0F : m.walkAnimationSpeed;
	}

	/** Coupled boosted sprint render-only body yaw offset (radians, + = turn right). */
	public static float coupledSprintYawRad(int entityId, float partialTick) {
		Move m = MOVES.get(entityId);
		if (m == null) {
			return 0.0F;
		}
		float deg = net.minecraft.util.Mth.lerp(
				partialTick, m.prevCoupledStrafeYawDeg, m.coupledStrafeYawDeg);
		return Math.abs(deg) < 0.05F ? 0.0F : (float) Math.toRadians(deg);
	}

	/** Coupled boosted sprint render-only inward bank roll (radians, + = bank right). */
	public static float coupledSprintBankRad(int entityId, float partialTick) {
		Move m = MOVES.get(entityId);
		if (m == null) {
			return 0.0F;
		}
		float deg = net.minecraft.util.Mth.lerp(
				partialTick, m.prevCoupledStrafeBankDeg, m.coupledStrafeBankDeg);
		return Math.abs(deg) < 0.05F ? 0.0F : (float) Math.toRadians(deg);
	}

	/**
	 * 清掉某玩家“刚移动过”的保持窗。
	 *
	 * <p>翻滚本身会给位移，`MOVING_HOLD_TICKS=4` 会把这股位移记成“还在跑”。
	 * 翻滚结束播 `roll_to_idle` 时如果不清理，过渡末帧刚对齐 idle 就会立刻被
	 * `walkAnimation()` 判成 run，出现一跳；清掉后只有真实按键产生的位移会重新点亮。
	 */
	public static void clearMovingHold(int entityId) {
		Move m = MOVES.get(entityId);
		if (m != null) {
			m.until = 0;
			m.dx = 0.0D;
			m.dz = 0.0D;
			m.walkPhase = 0.0F;
			m.walkBobWeight = 0.0F;
			m.walkAnimationSpeed = 1.0F;
			m.prevCoupledStrafeYawDeg = 0.0F;
			m.coupledStrafeYawDeg = 0.0F;
			m.prevCoupledStrafeBankDeg = 0.0F;
			m.coupledStrafeBankDeg = 0.0F;
		}
	}

	/** 玩家这一 tick 是否有真实的移动输入（用于翻滚过渡期区分“惯性”和“玩家在走”）。 */
	public static boolean hasMovementInput(int entityId) {
		Minecraft client = Minecraft.getInstance();
		if (client.level == null) {
			return false;
		}
		net.minecraft.world.entity.Entity entity = client.level.getEntity(entityId);
		if (!(entity instanceof AbstractClientPlayer player)) {
			return false;
		}
		if (player == client.player) {
			return client.screen == null
					&& (client.options.keyUp.isDown()
					|| client.options.keyDown.isDown()
					|| client.options.keyLeft.isDown()
					|| client.options.keyRight.isDown());
		}
		return Math.abs(player.zza) > 0.01F || Math.abs(player.xxa) > 0.01F;
	}

	/**
	 * Ordinary grounded walking with a ranged gun is 25% slower so its authored
	 * 1.0 s walk cycle matches the pace of the 0.75 s melee-walk reference.
	 * Sprinting, dodging, skills, flight, swimming and first-person menus are
	 * deliberately excluded. Camera/FOV code is not touched.
	 */
	public static boolean shouldApplyGunWalkSlowdown(Minecraft client) {
		if (client.player == null || client.screen != null) {
			return false;
		}
		AbstractClientPlayer player = client.player;
		if (!player.onGround() || player.isSprinting() || player.isSwimming()
				|| player.isFallFlying() || TkGun.isMeleeWeapon(player)
				|| !TkGun.holdingGun(player)
				|| GunClientState.dashing(player.getId())) {
			return false;
		}
		GunClientState.Entry entry = GunClientState.get(player.getId());
		return entry == null || switch (entry.state) {
			case IDLE, RUN, FIRE, RELOAD, AIM_HOLD -> true;
			default -> false;
		};
	}

	/**
	 * Seeds the movement sampler from the current local input. This bridges the
	 * tick between a roll recovery packet and the next position-delta sample.
	 */
	static void primeMovementFromInput(int entityId) {
		Minecraft client = Minecraft.getInstance();
		if (client.level == null || client.player == null
				|| client.player.getId() != entityId || client.screen != null) {
			return;
		}
		boolean forward = client.options.keyUp.isDown();
		boolean back = client.options.keyDown.isDown();
		boolean left = client.options.keyLeft.isDown();
		boolean right = client.options.keyRight.isDown();
		double forwardInput = (forward ? 1.0D : 0.0D) - (back ? 1.0D : 0.0D);
		double sideInput = (right ? 1.0D : 0.0D) - (left ? 1.0D : 0.0D);
		if (forwardInput == 0.0D && sideInput == 0.0D) {
			return;
		}
		// Roll/sprint correction has already turned the body toward the physical
		// movement vector and will re-express these keys as forward input.
		boolean correctedDirection = GunClientState.rolling(entityId)
				|| GunClientState.dashing(entityId);
		if (correctedDirection) {
			forwardInput = 1.0D;
			sideInput = 0.0D;
		}
		Move move = MOVES.computeIfAbsent(entityId, ignored -> new Move());
		float yaw = client.player.getYRot();
		double radians = Math.toRadians(yaw);
		double fx = -Math.sin(radians);
		double fz = Math.cos(radians);
		double rx = -Math.cos(radians);
		double rz = -Math.sin(radians);
		boolean sprinting = client.player.isSprinting() || GunClientState.dashing(entityId);
		double speed = sprinting ? 0.28D : 0.216D;
		move.dx = (fx * forwardInput + rx * sideInput) * speed;
		move.dz = (fz * forwardInput + rz * sideInput) * speed;
		move.x = client.player.getX();
		move.z = client.player.getZ();
		move.yaw = yaw;
		move.until = ticks + MOVING_HOLD_TICKS;
		move.sprinting = sprinting;
		move.aiming = GunCamera.aiming(client);
		move.walkBobWeight = sprinting ? 0.0F : 1.0F;
	}

	/** 客户端 tick 计数（连射节拍/日志用）。 */
	public static int ticks() {
		return ticks;
	}

	/**
	 * **这位玩家的"走动方向"动画名**（作者这次给的四方向走动：`walk_front/back/left/right`）。
	 *
	 * <p>怎么算：把"最近一次真实位移"投到玩家自己的**前/右**基上（模型坐标系，
	 * 和枪口那套一致：模型 -z = 面朝方向、模型 +x = 角色的右手边），谁分量大用谁；
	 * 疾跑（速度快）直接用 `run` —— 用户 2026-10-14："包含了四个方向的走动动画"。
	 *
	 * <p>⚠️ 走动方向**不能**用"鼠标视角"：ShoulderSurfing 解耦模式下视角和身体是分开转的，
	 * 动画跟着**身体**（实体 yaw）和真实位移走才对得上画面。
	 */
	public static String walkAnimation(int entityId) {
		Move m = MOVES.get(entityId);
		if (m == null || ticks >= m.until) {
			return null;
		}
		double speed = Math.sqrt(m.dx * m.dx + m.dz * m.dz);
		// **疾跑 = run，其余一律四方向走动**（用户 2026-10-16："非冲刺状态的玩家需要进行
		// walk_front/back/left/right 动画"）。速度阈值只当兜底：有些情况 isSprinting 会被原版打断
		// （例如按蹲那一 tick），但位移明显是疾跑量级时仍然给 run。
		if (speed < 1.0E-6D) {
			return null;
		}
		double yaw = Math.toRadians(m.yaw);
		double fx = -Math.sin(yaw);
		double fz = Math.cos(yaw);
		double rx = -Math.cos(yaw);
		double rz = -Math.sin(yaw);
		double fwd = m.dx * fx + m.dz * fz;
		double right = m.dx * rx + m.dz * rz;
		boolean soulAnchorReady =
				SoulAnchorSkillClientState.ready(entityId);
		boolean anchorDashSprint = soulAnchorReady
				&& GunClientState.dashing(entityId);
		boolean boostedSprint = GunClientState.dashing(entityId);
		boolean speedRunFallback = m.allowSpeedRunFallback && speed > RUN_SPEED_MIN;
		// During boosted sprint, diagonal and lateral (A/D) movement also play
		// the sprint clip while BowgunRigRenderer smoothly turns the rendered
		// body toward the travel direction and keeps the head locked on crosshair.
		if ((!soulAnchorReady || anchorDashSprint) && !m.aiming
				&& ((m.sprinting || speedRunFallback)
						&& fwd > 0.0D && Math.abs(fwd) >= Math.abs(right)
						|| (boostedSprint && fwd >= -0.05D * speed))) {
			return "run";
		}
		if (Math.abs(fwd) >= Math.abs(right)) {
			return fwd >= 0.0D ? "walk_front" : "walk_back";
		}
		return right >= 0.0D ? "walk_right" : "walk_left";
	}

	/**
	 * 走 / 跑的**兜底**分界（格每 tick 的水平位移）。
	 * 疾跑约 0.28、普通走约 0.216 —— 阈值取 0.25 正好把两者分开（主要判定看 {@code isSprinting}）。
	 */
	private static final double RUN_SPEED_MIN = 0.25D;

	private static void tickClientStepHeight(Minecraft client, boolean holdingGun) {
		if (client.player == null) {
			return;
		}
		var attr = client.player.getAttribute(net.minecraftforge.common.ForgeMod.STEP_HEIGHT_ADDITION.get());
		if (attr == null) {
			return;
		}
		boolean has = attr.getModifier(GUN_STEP_MODIFIER) != null;
		if (holdingGun && !has) {
			attr.addTransientModifier(new AttributeModifier(GUN_STEP_MODIFIER,
					"gun_step_height", 0.5D,
					AttributeModifier.Operation.ADDITION));
		} else if (!holdingGun && has) {
			attr.removeModifier(GUN_STEP_MODIFIER);
		}
	}

	private static void trackMovement(Minecraft client) {
		// 走掉的玩家把记录删掉，别让这张表一直涨
		MOVES.keySet().removeIf(id -> client.level.getEntity(id) == null);
		for (AbstractClientPlayer player : client.level.players()) {
			Move m = MOVES.computeIfAbsent(player.getId(), k -> {
				Move fresh = new Move();
				fresh.x = player.getX();
				fresh.z = player.getZ();
				return fresh;
			});
			double dx = player.getX() - m.x;
			double dz = player.getZ() - m.z;
			// 翻滚、滑铲和快速蹲射产生的位移是技能惯性，不是玩家移动输入。
			// 特别是滑铲转 AIM_HOLD 时，残余速度会被 MOVING_HOLD_TICKS 续成 walk_front，
			// 让蹲射保持先切成走路、再切回 Focus_hold / 快速 Focus_ready，形成动画重播。
			// 只在没有真实方向键输入时屏蔽；玩家主动移动时仍按正常采样进入 walk_*。
			GunClientState.Entry ge = GunClientState.get(player.getId());
			boolean skillMotion = ge != null
					&& (ge.state == TkGun.State.ROLL
					|| ge.state == TkGun.State.ROLL_TO_IDLE
					|| ge.state == TkGun.State.SLIDE
					|| ge.state == TkGun.State.SLIDE_READY
					|| ge.state == TkGun.State.AIM_SLIDE
					|| (ge.state == TkGun.State.AIM_HOLD
						&& GunClientState.focusish(player.getId())));
			boolean soulAnchorDrag =
					SoulAnchorSkillClientState.playerDragging(player.getId());
			if (soulAnchorDrag
					|| (skillMotion && !hasMovementInput(player.getId()))) {
				m.until = 0;
				m.dx = 0.0D;
				m.dz = 0.0D;
				m.x = player.getX();
				m.z = player.getZ();
				continue;
			}
			// **瞄着就取消疾跑**（用户 2026-10-17："将原版疾跑状态下按瞄准按键调整为取消疾跑"）。
			// 原版的疾跑是**客户端说了算**：服务端 `tickAimSlow` 每 tick `setSprinting(false)`，
			// 可客户端下一 tick 又按"疾跑键还按着"自己开回来 —— 所以服务端那一下按不住。
			// 这里两端都做：① 真把客户端的疾跑标志清掉（原版疾跑 FOV / 粒子 / 消耗跟着停）；
			// ② 采样记下 `aiming`，`walkAnimation` 不再按 `run` 挑（瞄着走就得是 walk_*）。
			// 必须走 `GunCamera.aiming`：翻滚/滑铲后的右键锁期间，右键即使按着也不算瞄准，
			// 不能因此取消疾跑或把 run 采样成 walk。
			boolean aiming = player == client.player && GunCamera.aiming(client);
			boolean soulAnchorReady =
					SoulAnchorSkillClientState.ready(player.getId());
			boolean anchorDashSprint = soulAnchorReady
					&& GunClientState.dashing(player.getId());
			boolean toggleDodgeActor = TkGun.isBasicCombatWeapon(player)
					|| (!TkGun.holdingGun(player)
							&& com.mechaniciancombat.item.MechanicianUndersuitItem
									.canUseArmorDodge(player));
			boolean toggleDodgeInactive = toggleDodgeActor
					&& !GunClientState.dashing(player.getId());
			if ((aiming || soulAnchorReady && !anchorDashSprint
					|| (player == client.player && toggleDodgeInactive))
					&& player.isSprinting()) {
				player.setSprinting(false);
			}
			// The post-roll acceleration window now uses vanilla sprint rather
			// than a separate dash movement/rotation mode. Vanilla and
			// ShoulderSurfing remain responsible for sprint turning.
			if (player == client.player && !aiming
					&& (!soulAnchorReady || anchorDashSprint)
					&& GunClientState.dashing(player.getId())
					&& dx * dx + dz * dz > MOVING_EPS2
					&& !player.isShiftKeyDown() && !player.isUsingItem()) {
				player.setSprinting(true);
			}
			if (dx * dx + dz * dz > MOVING_EPS2) {
				m.until = ticks + MOVING_HOLD_TICKS;
				m.dx = dx;
				m.dz = dz;
				m.yaw = player.getYRot();
				m.allowSpeedRunFallback = !toggleDodgeActor;
				m.sprinting = player.isSprinting() && !aiming
						&& !toggleDodgeInactive
						&& (!soulAnchorReady || anchorDashSprint);
				m.aiming = aiming;
				float horizontalSpeed = (float) Math.sqrt(dx * dx + dz * dz);
				float animationSpeedBase = isGunWalkSample(player, m.sprinting)
						? GUN_WALK_ANIMATION_SPEED
						: NORMAL_WALK_ANIMATION_SPEED;
				m.walkAnimationSpeed = net.minecraft.util.Mth.clamp(
						horizontalSpeed / animationSpeedBase, 0.55F, 1.35F);
				m.walkPhase += 0.05F * m.walkAnimationSpeed;
				if (m.walkPhase >= 1.0F) {
					m.walkPhase -= 1.0F;
				}
				String sampledWalk = walkAnimation(player.getId());
				m.walkBobWeight = sampledWalk != null
						&& sampledWalk.startsWith("walk_") ? 1.0F : 0.0F;
			} else if (ticks >= m.until) {
				if (m.walkBobWeight > 0.0F) {
					// Keep the last sampled phase while fading the manual chest offset.
					// Resetting it in the same frame was visible as a one-pixel upper-body hop.
					m.walkBobWeight = Math.max(0.0F,
							m.walkBobWeight - WALK_BOB_FADE_PER_TICK);
				} else {
					m.walkPhase = 0.0F;
					m.walkAnimationSpeed = 1.0F;
				}
			}
			// Coupled boosted-sprint render-only body yaw + inward bank toward
			// lateral/diagonal movement so A/D strafing sprints smoothly without
			// crab-walk sliding while keeping entity yaw & crosshair untouched.
			m.prevCoupledStrafeYawDeg = m.coupledStrafeYawDeg;
			m.prevCoupledStrafeBankDeg = m.coupledStrafeBankDeg;
			float targetStrafeYaw = 0.0F;
			float targetStrafeBank = 0.0F;
			boolean coupledMode = player != client.player
					|| !ShoulderCouplingState.usesCameraRelativeSteering(client);
			boolean idleState = ge == null || ge.state == TkGun.State.IDLE;
			if (coupledMode && idleState && player.onGround()
					&& TkGun.holdingGun(player)
					&& GunClientState.dashing(player.getId())
					&& !aiming && !GunClientState.focusish(player.getId())
					&& !WarBannerSkillClientState.isActive(player.getId())
					&& !SoulAnchorSkillClientState.active(player.getId())
					&& dx * dx + dz * dz > MOVING_EPS2) {
				double yawRad = Math.toRadians(player.getYRot());
				double fwdProj = dx * (-Math.sin(yawRad)) + dz * Math.cos(yawRad);
				double rightProj = dx * (-Math.cos(yawRad)) + dz * (-Math.sin(yawRad));
				double moveSpeed = Math.hypot(dx, dz);
				if (fwdProj >= -0.05D * moveSpeed && Math.abs(rightProj) > 0.02D) {
					double moveAngleDeg = Math.toDegrees(
							Math.atan2(rightProj, Math.max(0.0D, fwdProj)));
					targetStrafeYaw = (float) net.minecraft.util.Mth.clamp(
							moveAngleDeg, -78.0D, 78.0D);
					targetStrafeBank = (float) (net.minecraft.util.Mth.clamp(
							moveAngleDeg / 78.0D, -1.0D, 1.0D) * 10.0D);
				}
			}
			if (!idleState) {
				// Snap rapidly back to crosshair heading the moment an action starts.
				m.coupledStrafeYawDeg *= 0.25F;
				m.coupledStrafeBankDeg *= 0.25F;
			} else {
				float blend = Math.abs(targetStrafeYaw) > Math.abs(m.coupledStrafeYawDeg)
						? 0.42F : 0.36F;
				m.coupledStrafeYawDeg = net.minecraft.util.Mth.lerp(
						blend, m.coupledStrafeYawDeg, targetStrafeYaw);
				m.coupledStrafeBankDeg = net.minecraft.util.Mth.lerp(
						blend, m.coupledStrafeBankDeg, targetStrafeBank);
			}
			if (targetStrafeYaw == 0.0F && Math.abs(m.coupledStrafeYawDeg) < 0.15F) {
				m.coupledStrafeYawDeg = 0.0F;
				m.coupledStrafeBankDeg = 0.0F;
			}
			m.x = player.getX();
			m.z = player.getZ();
		}
	}

	private static boolean isGunWalkSample(AbstractClientPlayer player,
			boolean sprinting) {
		return !sprinting && player.onGround()
				&& TkGun.holdingGun(player) && !TkGun.isMeleeWeapon(player)
				&& !GunClientState.dashing(player.getId());
	}
	/** 手持弩炮强制**越肩视角**：记住进枪之前是什么视角，枪一离手就还原。 */
	private static boolean thirdPersonForced = false;
	private static boolean restoringPerspective = false;
	/**
	 * 进枪之前玩家自己是什么视角（枪离手时还原 —— 别硬改成第一人称：
	 * 这个整合包装了 ShoulderSurfing，玩家的默认视角是它自己的 `SHOULDER_SURFING`，
	 * 强行还原成第一人称等于把人家设置改了）。
	 */
	private static CameraType perspectiveBeforeGun;
	/** ShoulderSurfing 在不在（不在就退回原版第三人称；装了就交给它）。 */
	private static boolean surfAvailable;
	/**
	 * 本地玩家枪口的世界坐标 + 枪管朝向 —— **渲染时从模型里量出来的**（枪口那根骨，
	 * 见 {@code BowgunRigRenderer.MUZZLE_BONE}）。开火时随 {@link GunFirePayload} 发给服务端，
	 * 子弹/特效就真的从看得见的枪口出去。
	 *
	 * <p>⚠️ 别改成"按玩家模型固定推算"（2026-10-14 试过、被用户否了：算出来的点在枪口**左边**）。
	 * 要改就改 `MUZZLE_BONE`（现在绑的是 `fire1`）。
	 */
	private static double muzzleX;
	private static double muzzleY;
	private static double muzzleZ;
	private static double aimX;
	private static double aimY;
	private static double aimZ;
	private static double muzzleDx;
	private static double muzzleDy = 0.0D;
	private static double muzzleDz = -1.0D;
	private static boolean muzzleValid;

	public static void captureMuzzle(int playerId,
									 net.minecraft.world.phys.Vec3 aimPos,
									 net.minecraft.world.phys.Vec3 muzzlePos,
									 net.minecraft.world.phys.Vec3 dir) {
		Minecraft client = Minecraft.getInstance();
		if (client.player == null || client.player.getId() != playerId) {
			return;
		}
		aimX = aimPos.x;
		aimY = aimPos.y;
		aimZ = aimPos.z;
		muzzleX = muzzlePos.x;
		muzzleY = muzzlePos.y;
		muzzleZ = muzzlePos.z;
		if (dir.lengthSqr() > 1.0E-6D) {
			net.minecraft.world.phys.Vec3 n = dir.normalize();
			muzzleDx = n.x;
			muzzleDy = n.y;
			muzzleDz = n.z;
			// 右键瞄准刚开始时，tick 头拿到的是上一帧；等这帧真实枪口渲染出来再给相机锁中心线。
			GunCamera.noteVisualMuzzle(n);
		}
		muzzleValid = true;
	}

	/** 枪口的世界坐标（还没量到 = null）。HUD 的弹着点射线拿它当起点。 */
	public static net.minecraft.world.phys.Vec3 muzzleWorldPos() {
		return muzzleValid ? new net.minecraft.world.phys.Vec3(muzzleX, muzzleY, muzzleZ) : null;
	}

	/** 近端 `aim` 定位点的世界坐标（与枪口同一渲染帧捕获）。 */
	public static net.minecraft.world.phys.Vec3 aimWorldPos() {
		return muzzleValid ? new net.minecraft.world.phys.Vec3(aimX, aimY, aimZ) : null;
	}

	/** 枪管当前朝向（世界空间；还没量到 = null）。 */
	public static net.minecraft.world.phys.Vec3 muzzleWorldDir() {
		return muzzleValid
				? new net.minecraft.world.phys.Vec3(muzzleDx, muzzleDy, muzzleDz) : null;
	}

	/**
	 * 服务端那套**固定推算**的枪口（`TkGun.MUZZLE_*` 常量 + 玩家 yaw）—— **只用来做检测对比**
	 * （蓝色粒子），子弹不走这条路。它就是之前偏到枪口左边 0.25 格的那个值。
	 */
	private static net.minecraft.world.phys.Vec3 approxMuzzle(Minecraft client) {
		double yaw = Math.toRadians(client.player.getYRot());
		double fx = -Math.sin(yaw);
		double fz = Math.cos(yaw);
		double xx = -Math.cos(yaw);
		double xz = -Math.sin(yaw);
		return new net.minecraft.world.phys.Vec3(
				client.player.getX() + fx * TkGun.MUZZLE_FORWARD + xx * TkGun.MUZZLE_SIDE,
				client.player.getY() + TkGun.MUZZLE_HEIGHT,
				client.player.getZ() + fz * TkGun.MUZZLE_FORWARD + xz * TkGun.MUZZLE_SIDE);
	}

	private static String fmt(net.minecraft.world.phys.Vec3 v) {
		return "(" + Math.round(v.x * 100) / 100.0 + ", " + Math.round(v.y * 100) / 100.0
				+ ", " + Math.round(v.z * 100) / 100.0 + ")";
	}
	/**
	 * 第一次进 tick 时自检：**GeckoLib rig 那份动画文件**在不在、有几段。
	 *
	 * <p>⚠️ 2026-10-13：以前这里还查 playeranimator 的注册表（`pal.animation.json`），
	 * 但那套已经被 GeckoLib rig 顶掉（见 {@link com.tk.gun.client.rig.BowgunRig}），
	 * 留着只会在日志里报"找不到动画 mechaniciancombat:idle"这种误导性警告 —— 一起退休了。
	 */
	private static void selfTest() {
		selfTested = true;
		rigAnimations();
	}

	/**
	 * 核对 **GeckoLib rig 那份动画文件**（`animations/entity/bowgun_rig.animation.json`）：
	 * 它才是驱动玩家模型/枪/枪口焰的那一份。把里面的动画名全打出来 ——
	 * 机械师新素材应该是 15 段（idle / Focus_ready / Focus_shooting[2..7] / Overheat / run /
	 * roll / sliding / sliding_ready / Focus_over_shooting）。
	 */
	private static void rigAnimations() {
		ResourceLocation id = new ResourceLocation(TkGun.MOD_ID, "animations/entity/bowgun_rig.animation.json");
		var res = Minecraft.getInstance().getResourceManager().getResource(id);
		if (res.isEmpty()) {
			TkGun.LOGGER.warn("[mechaniciancombat] rig 动画文件不在资源里: {}", id);
			return;
		}
		try (java.io.InputStreamReader reader = new java.io.InputStreamReader(
				res.get().open(), java.nio.charset.StandardCharsets.UTF_8)) {
			var doc = com.google.gson.JsonParser.parseReader(reader).getAsJsonObject();
			var anims = doc.getAsJsonObject("animations");
			StringBuilder sb = new StringBuilder();
			for (String key : anims.keySet()) {
				sb.append(key).append(' ');
			}
			TkGun.LOGGER.info("[mechaniciancombat] rig 动画 {} 段: {}", anims.size(), sb.toString().trim());
		} catch (Exception e) {
			TkGun.LOGGER.warn("[mechaniciancombat] rig 动画文件解析失败", e);
		}
	}

	/** 某个玩家此刻在播我们哪个动画（渲染 props 时要读）。 */
	public static String currentAnimation(UUID uuid) {
		return com.mechaniciancombat.client.rig.BowgunRigClient.currentAnimation(uuid);
	}

	/**
	 * **把一个动画音效关键帧的名字报给服务端**（{@link com.tk.gun.net.GunSoundPayload}）——
	 * 服务端查 {@code TkGun#KEYFRAME_SOUNDS} 后在玩家位置放，**附近所有人都听得见**
	 * （用户 2026-10-17："将音频文件加入 mod 中使旁观者也能听见"）。
	 *
	 * <p>为什么不自己 `playSound`：那样只有本地听得见。服务端放的那一声会连**自己**一起收到
	 * （原版 `ServerWorld#playSound` 广播给范围内所有玩家），所以这里**不要再补一声**，不然就是双份。
	 */
	/** 本地玩家现在是不是在翻滚（客户端镜像；翻滚期间 Z / F 都不发包，先把动画播完）。 */
	private static boolean isRolling(Minecraft client) {
		if (client.player == null) {
			return false;
		}
		GunClientState.Entry e = GunClientState.get(client.player.getId());
		return e != null && e.active() && e.state == TkGun.State.ROLL;
	}

	public static void markReloadKeyConsumedThisTick() {
		reloadKeyDown = true;
	}

	private static boolean canUseStandingMelee(Minecraft client) {
		if (client.player == null || client.screen != null
				|| client.player.isUsingItem()) {
			return false;
		}
		net.minecraft.world.item.ItemStack activeWeapon =
				TkGun.activeWeaponStack(client.player);
		if (!TkGun.isGun(activeWeapon)
				|| !TkGun.supportsManualMelee(activeWeapon)
				|| GunClientState.focusish(client.player.getId())) {
			return false;
		}
		GunClientState.Entry state = GunClientState.get(client.player.getId());
		SoulAnchorSkillClientState.Entry anchor =
				SoulAnchorSkillClientState.get(client.player.getId());
		if (anchor != null
				&& anchor.phase()
						!= com.mechaniciancombat.net.SoulAnchorSkillPayload.GUN_RECALL) {
			return false;
		}
		if (state != null && (state.state == TkGun.State.SKILL_JUMP
				|| state.state == TkGun.State.FALL_ATTACK
				|| state.state == TkGun.State.FALL_ATTACK_RECOVERY)) {
			return false;
		}
		// Server-authoritative state validation avoids falling back to a fire packet
		// merely because a state packet has not arrived in the same client tick.
		return true;
	}

	public static void sendSoundKeyframe(String key) {
		Minecraft client = Minecraft.getInstance();
		if (client.getConnection() == null) {
			return;                     // 还没连上（单机"正在打开世界"那一瞬）：丢掉这一声
		}
		ClientNetwork.send(new com.mechaniciancombat.net.GunSoundPayload(key));
	}

	/**
	 * **发一个开火包**（普通单发和强化的过载连射共用）。
	 *
	 * <p>枪口 = 渲染时量到的 `locator` 世界坐标；朝向 = 瞄准时的 `GunCamera.aimDir`
	 * （从 locator 指向慢慢转过去的落点），没瞄准就是实测的枪管方向。枪口位置永远不变。
	 */
	public static void sendFirePacket(Minecraft client, String why) {
		if (client.player == null) {
			return;
		}
		if (GunClientState.isMortar(client.player.getId())) {
			GunClientState.Entry mortarState =
					GunClientState.get(client.player.getId());
			if (mortarState == null
					|| mortarState.state != TkGun.State.MORTAR_HOLD) {
				return;
			}
			com.mechaniciancombat.MortarTrajectory.Result solved =
					MortarTrajectoryRenderer.computeForLocalPlayer(client, 1.0F);
			if (solved == null) {
				return;
			}
			net.minecraft.world.phys.Vec3 o = solved.launchOrigin();
			net.minecraft.world.phys.Vec3 v = solved.launchVelocity();
			ClientNetwork.send(new GunFirePayload(
					o.x, o.y, o.z,
					v.x, v.y, v.z,
					v.x, v.y, v.z));
			return;
		}
		if (!GunClientState.focusish(client.player.getId())
				&& !com.mechaniciancombat.client.rig.BowgunRigClient.hipAimFireReady(
						client.player.getId())) {
			if (why != null) {
				TkGun.LOGGER.info(
						"[mechaniciancombat] 左键被拒：腰射举枪/恢复动作未完成");
			}
			return;
		}
		double mx = muzzleX;
		double my = muzzleY;
		double mz = muzzleZ;
		double dx = muzzleDx;
		double dy = muzzleDy;
		double dz = muzzleDz;
		double barrelDx = muzzleDx;
		double barrelDy = muzzleDy;
		double barrelDz = muzzleDz;
		net.minecraft.world.phys.Vec3 aimDir = GunCamera.shotDirection(client);
		if (aimDir != null) {
			dx = aimDir.x;
			dy = aimDir.y;
			dz = aimDir.z;
		}
		if (!muzzleValid) {
			// 骨骼还没渲染过（极少见）：用眼睛位置 + 视角方向兜底，服务端还会再判一次
			net.minecraft.world.phys.Vec3 eye = client.player.getEyePosition();
			net.minecraft.world.phys.Vec3 look = client.player.getViewVector(1.0F);
			mx = eye.x;
			my = eye.y;
			mz = eye.z;
			dx = look.x;
			dy = look.y;
			dz = look.z;
			barrelDx = look.x;
			barrelDy = look.y;
			barrelDz = look.z;
		}
		// why == null = 连发补包（每 3 tick 一个，不想刷屏）；只给第一个补包打一行
		if (why != null) {
			TkGun.LOGGER.info("[mechaniciancombat] {} -> 发开火包（主手={}，枪口=({}, {}, {})，朝向=({}, {}, {})）",
					why, client.player.getMainHandItem().getItem(),
					Math.round(mx * 100) / 100.0, Math.round(my * 100) / 100.0, Math.round(mz * 100) / 100.0,
					Math.round(dx * 100) / 100.0, Math.round(dy * 100) / 100.0, Math.round(dz * 100) / 100.0);
		}
		ClientNetwork.send(new GunFirePayload(
				mx, my, mz, dx, dy, dz,
				barrelDx, barrelDy, barrelDz));
	}

	@Override
	public void onInitializeClient() {
		com.mechaniciancombat.item.TooltipDetails.setShiftChecker(
				net.minecraft.client.gui.screens.Screen::hasShiftDown);
		TkGun.setClientHeavyGunResolver(
				player -> GunClientState.heavyGunActive(player.getId()));
		com.mechaniciancombat.item.BowgunItem.setClientAimAllowed(user -> {
			Minecraft mc = Minecraft.getInstance();
			return user != mc.player || GunCamera.aimAllowed(mc);
		});
		com.mechaniciancombat.item.KineticSwordFpaItem.setClientBridge(
				KineticSwordFirstPersonState::animationTick,
				KineticSwordFirstPersonState::animationName,
				KineticSwordFirstPersonState::animationSpeed);
		com.mechaniciancombat.item.ThunderHammerFpaItem.setClientBridge(
				ThunderHammerFirstPersonState::animationTick,
				ThunderHammerFirstPersonState::animationName,
				ThunderHammerFirstPersonState::animationSpeed,
				(effect, locator) -> {
					Minecraft mc = Minecraft.getInstance();
					if (mc.player == null) {
						return;
					}
					String animation = ThunderHammerFirstPersonState.animationName();
					boolean stage34Impact = "thunder_big".equals(effect)
							&& TkGun.isThunderHammerSlamAnimation(animation);
					if (!stage34Impact
							&& ("thunder".equals(effect)
									|| "thunder_big".equals(effect))
							&& animation != null
							&& animation.startsWith("GH-EX_ATK")) {
						return;
					}
					ThunderHammerParticleEvents.play(mc.player, effect, locator);
				});
		com.mechaniciancombat.client.rig.BowgunPlayerAnimatorPose.register();
		com.mechaniciancombat.client.rig.PlayerLocomotionPoseBridge.register();
		PlayerLocomotionAnimation.register();
		JumpBackpackPlayerAnimation.register();
		WarBannerPlayerAnimation.register();
		HunterSpearPlayerAnimation.register();
		// 让作者写在动画里的"跟随视角" Molang 真的生效（GeckoLib 对 GeoReplacedEntity 会返回 0，
		// 这里用 public 的 setActorVariable 把 4 个 query 按"被替换的那个玩家"重新实现，见 TkGunMolang）。
		TkGunMolang.install();
		if (net.minecraftforge.fml.ModList.get().isLoaded("shouldersurfing")) {
			ShoulderSurfBridge.registerHipFireCoupling();
		}
		TkGun.LOGGER.info("[mechaniciancombat] 蹲射/专注与下蹲共用原版 sneak 键");
		net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback.EVENT.register(
				(context, tickCounter) -> ArmorIntegratedHud.render(context));
		net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback.EVENT.register(
				(context, tickCounter) -> CombatBackpackHud.render(context));
		net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback.EVENT.register(
				(context, tickCounter) -> ArmorAbilityIconHud.render(context));
		net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback.EVENT.register(
				(context, tickCounter) -> AmmoInfoHud.render(context));
		net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback.EVENT.register(
				(context, tickCounter) -> ThunderHammerInfoHud.render(context));
			net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback.EVENT.register(
					(context, tickCounter) -> JumpEnergyHud.render(context));
		net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback.EVENT.register(
				(context, tickCounter) -> OffhandStorageHud.render(context));
		// 越肩视角的准星：中间 `- . -` + 枪口那个圈圈
		net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback.EVENT.register(
				(context, tickCounter) -> GunReticle.render(
						context, tickCounter.getGameTimeDeltaPartialTick(false)));
		net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback.EVENT.register(
				(context, tickCounter) -> HeraldWheelHud.render(context));
		net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback.EVENT.register(
				(context, tickCounter) -> AmmoWheelHud.render(context));
		SoulChainWorldRenderer.register();
		AnchorLockParticleRenderer.register();
		BackpackLockOnParticleRenderer.register();
		SlashHitForegroundRenderer.register();
		ProjectileImpactFxRenderer.register();
		SkillSparkForegroundRenderer.register();
		MortarTrajectoryRenderer.register();
		KineticSwordSparkForegroundRenderer.register();
		RoundAttackRenderer.register();
		CycloneRenderer.register();
		SoulAnchorRopeRenderer.register();
		WarBannerDebugRenderer.register();
		MeleeHitboxDebugRenderer.register();
		ClientNetwork.registerGlobalReceiver(GunStatePayload.ID,
				(payload, context) -> context.client().execute(() -> GunClientState.apply(payload)));
		ClientNetwork.registerGlobalReceiver(
				com.mechaniciancombat.net.MeleeImpactPayload.ID,
				(payload, context) -> context.client().execute(() ->
						MeleeImpactClientState.apply(payload)));
		ClientNetwork.registerGlobalReceiver(
				com.mechaniciancombat.net.ProjectileImpactFxPayload.ID,
				(payload, context) -> context.client().execute(() ->
						ProjectileImpactFxClientState.apply(payload)));
		ClientNetwork.registerGlobalReceiver(
				com.mechaniciancombat.net.CameraShakePayload.ID,
				(payload, context) -> context.client().execute(() ->
						MeleeImpactClientState.apply(payload)));
		ClientNetwork.registerGlobalReceiver(com.mechaniciancombat.net.GunHitMarkerPayload.ID,
				(payload, context) -> context.client().execute(() -> {
					if (payload.showReticle()) {
						GunReticle.triggerHitMarker();
					}
					if (payload.soundId() != null
							&& context.client().getSoundManager() != null) {
						context.client().getSoundManager().play(
								net.minecraft.client.resources.sounds.SimpleSoundInstance.forUI(
										net.minecraft.sounds.SoundEvent.createVariableRangeEvent(payload.soundId()),
										payload.pitch(),
										payload.volume()));
					}
				}));
		ClientNetwork.registerGlobalReceiver(
				com.mechaniciancombat.net.ArmorAbilityPayload.ID,
					(payload, context) -> context.client().execute(
							() -> ArmorAbilityClientState.apply(payload)));
			ClientNetwork.registerGlobalReceiver(
					com.mechaniciancombat.net.HelmetStatePayload.ID,
					(payload, context) -> context.client().execute(
							() -> HelmetClientState.apply(payload)));
			ClientNetwork.registerGlobalReceiver(
					com.mechaniciancombat.net.WarBannerSkillPayload.ID,
					(payload, context) -> context.client().execute(
							() -> WarBannerSkillClientState.apply(payload)));
			ClientNetwork.registerGlobalReceiver(
					com.mechaniciancombat.net.HunterSpearSkillPayload.ID,
					(payload, context) -> context.client().execute(
							() -> HunterSpearSkillClientState.apply(payload)));
			ClientNetwork.registerGlobalReceiver(
					com.mechaniciancombat.net.SoulChainPayload.ID,
					(payload, context) -> context.client().execute(() -> {
						if (context.client().level != null) {
							SoulChainClientState.apply(
									payload,
									context.client().level.getGameTime());
							if (context.client().player != null
									&& !payload.nodes().isEmpty()) {
								var node = payload.nodes().get(0);
								context.client().level.playSound(
										context.client().player,
										node.x(), node.y(), node.z(),
										net.minecraft.sounds.SoundEvents.CHAIN_PLACE,
										net.minecraft.sounds.SoundSource.PLAYERS,
										1.0F, 1.0F);
							}
						}
					}));
		ClientNetwork.registerGlobalReceiver(
				com.mechaniciancombat.net.SoulAnchorSkillPayload.ID,
				(payload, context) -> context.client().execute(
						() -> SoulAnchorSkillClientState.apply(payload)));
		ClientNetwork.registerGlobalReceiver(
				com.mechaniciancombat.net.SoulAnchorStatusPayload.ID,
				(payload, context) -> context.client().execute(
						() -> SoulAnchorMarkClientState.apply(payload)));
		ClientNetwork.registerGlobalReceiver(com.mechaniciancombat.net.GunDemoPayload.ID,
				(payload, context) -> context.client().execute(
						() -> GunDebugHarness.setRemoteEnabled(payload.on())));
		ClientNetwork.registerGlobalReceiver(
				com.mechaniciancombat.net.CombatBackpackFireResultPayload.ID,
				(payload, context) -> context.client().execute(() -> {
					if (context.client().player != null) {
						CombatBackpackClientState.completeFire(
								context.client().player.getId());
					}
				}));
		ClientNetwork.registerGlobalReceiver(
				com.mechaniciancombat.net.HeraldStatusPayload.ID,
				(payload, context) -> context.client().execute(
						() -> HeraldWheelClientState.applyStatus(payload)));
		ClientNetwork.registerGlobalReceiver(
				com.mechaniciancombat.net.CombatBackpackStatusPayload.ID,
				(payload, context) -> context.client().execute(() -> {
					CombatBackpackClientState.applyStatus(
								payload.ownerEntityId(),
								payload.targetEntityId(),
								payload.phase(),
								payload.charges(),
								payload.remainingTicks(),
									payload.launcherType(),
									payload.missilePhase(),
									payload.jumpEnergyPixels(),
									payload.jumpEnergyLocked(),
									payload.missileTargetIds());
					JumpBackpackClientState.applyStatus(
							payload.ownerEntityId(), payload.phase(),
							payload.remainingTicks());
				}));
		ClientNetwork.registerGlobalReceiver(
				com.mechaniciancombat.net.CombatBackpackParticlePayload.ID,
				(payload, context) -> context.client().execute(() ->
						LocatorShriekBurst.start(
								payload.playerId(),
								LocatorShriekBurst.Source.SUMMON_ANTENNA,
								new net.minecraft.world.phys.Vec3(
										payload.x(), payload.y(), payload.z()))));
		ClientNetwork.registerGlobalReceiver(
				com.mechaniciancombat.net.BackpackPlatformStatePayload.ID,
				(payload, context) -> context.client().execute(() ->
						BackpackPlatformClientState.apply(payload)));
		ClientNetwork.registerGlobalReceiver(
				com.mechaniciancombat.net.ExLaunchConvergePayload.ID,
				(payload, context) -> context.client().execute(() ->
						ExLaunchConvergeParticle.spawnForEntity(
								payload.entityId())));
		ClientNetwork.registerGlobalReceiver(
				com.mechaniciancombat.net.GunLocatorVentPayload.ID,
				(payload, context) -> context.client().execute(() ->
						LocatorShriekBurst.start(
								payload.playerId(),
								LocatorShriekBurst.Source.GUN,
								new net.minecraft.world.phys.Vec3(
										payload.x(), payload.y(), payload.z()))));
		ClientNetwork.registerGlobalReceiver(
				com.mechaniciancombat.net.ArmorDressingStatePayload.ID,
				(payload, context) -> context.client().execute(
						() -> ArmorDressingClientState.apply(payload)));
		ClientNetwork.registerGlobalReceiver(
				com.mechaniciancombat.net.ArmorDressingMountPayload.ID,
				(payload, context) -> context.client().execute(
						() -> ArmorDressingClientState.applyMount(payload)));

		if (!isNeoForgeRuntime()) {
			com.mechaniciancombat.client.screen.AmmoStorageScreen.registerClientScreen();
			com.mechaniciancombat.client.screen.BackpackModificationTableScreen
					.registerClientScreen();
			com.mechaniciancombat.client.screen.ArmorModificationTableScreen.registerClientScreen();
			com.mechaniciancombat.client.screen.EquipmentModificationScreen
					.registerClientScreen();
			com.mechaniciancombat.client.screen.RecipeEditorScreen
					.registerClientScreen();
		}
		net.fabricmc.fabric.api.client.rendering.v1.ArmorRenderer.register(
				new com.mechaniciancombat.client.MechanicianArmorRenderer(),
				com.mechaniciancombat.TkGunServer.MECHANICIAN_UNDERSUIT,
				com.mechaniciancombat.TkGunServer.BINDER_UNDERSUIT,
				com.mechaniciancombat.TkGunServer.STRIDER_UNDERSUIT,
				com.mechaniciancombat.TkGunServer.GUNNER_UNDERSUIT,
				com.mechaniciancombat.TkGunServer.HERALD_UNDERSUIT,
				com.mechaniciancombat.TkGunServer.MECHANICIAN_CHESTPLATE,
				com.mechaniciancombat.TkGunServer.MECHANICIAN_LEGGINGS,
				com.mechaniciancombat.TkGunServer.MECHANICIAN_BOOTS);

		ClientTickEvents.END_CLIENT_TICK.register(TkGunClient::tick);
		ClientTickEvents.END_CLIENT_TICK.register(
				client -> MeleeImpactClientState.tick());
		TkGun.LOGGER.info("[mechaniciancombat] 客户端就绪: GeckoLib 玩家动画 rig");
	}

	public static void registerRendererRegistries() {
		// 弩矢弹丸的渲染器：什么都不画（飞行表现 = 服务端铺的曳光粒子）
		net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry.register(
				com.mechaniciancombat.TkGunServer.BOLT_ENTITY,
				com.mechaniciancombat.client.entity.BoltProjectileRenderer::new);
		// 看得见的子弹（素材 粒子/bullet.png，3 帧循环，面朝相机）
		net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry.register(
				com.mechaniciancombat.TkGunServer.BULLET_ENTITY,
				com.mechaniciancombat.client.entity.BulletRenderer::new);
		net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry.register(
				com.mechaniciancombat.TkGunServer.MOLTEN_TRIDENT_ENTITY,
				com.mechaniciancombat.client.entity.MoltenTridentEntityRenderer::new);
		net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry.register(
				com.mechaniciancombat.TkGunServer.MOLTEN_GOLEM,
				com.mechaniciancombat.client.entity.MoltenGolemEntityRenderer::new);
		net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry.register(
				com.mechaniciancombat.TkGunServer.FORTRESS_DROP_POD,
				com.mechaniciancombat.client.entity.FortressDropPodEntityRenderer::new);
		net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry.register(
				com.mechaniciancombat.TkGunServer.WAR_BANNER_ENTITY,
				com.mechaniciancombat.client.entity.WarBannerEntityRenderer::new);
		net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry.register(
				com.mechaniciancombat.TkGunServer.HUNTER_TURRET_ENTITY,
				com.mechaniciancombat.client.entity.HunterTurretEntityRenderer::new);
		net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry.register(
				com.mechaniciancombat.TkGunServer.HUNTER_SPEAR_RETURN_ENTITY,
				com.mechaniciancombat.client.entity.HunterSpearReturnEntityRenderer::new);
		net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry.register(
				com.mechaniciancombat.TkGunServer.STEEL_ARROW_IMPACT_ENTITY,
				com.mechaniciancombat.client.entity.SteelArrowImpactEntityRenderer::new);
		net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry.register(
				com.mechaniciancombat.TkGunServer.ARMOR_DRESSING_PERFORMER_ENTITY,
				com.mechaniciancombat.client.entity
						.ArmorDressingPerformerRenderer::new);
		net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry.register(
				com.mechaniciancombat.TkGunServer.SOUL_ANCHOR_ENTITY,
				com.mechaniciancombat.client.entity.SoulAnchorProjectileGeoRenderer::new);
		if (!isNeoForgeRuntime()) {
			net.fabricmc.fabric.api.client.rendering.v1.BlockEntityRendererRegistry.register(
					com.mechaniciancombat.TkGunServer.ARMOR_DRESSING_STATION_BLOCK_ENTITY,
					context -> new ArmorDressingStationRenderer());
		}
	}

	public static void registerParticleFactories() {
		net.fabricmc.fabric.api.client.particle.v1.ParticleFactoryRegistry.getInstance()
				.register(com.mechaniciancombat.TkGunParticles.HEAT_VENT, HeatVentParticle.Factory::new);
		net.fabricmc.fabric.api.client.particle.v1.ParticleFactoryRegistry.getInstance()
				.register(com.mechaniciancombat.TkGunParticles.ENERGY_CONVERGE, EnergyParticle.MuzzleFactory::new);
		net.fabricmc.fabric.api.client.particle.v1.ParticleFactoryRegistry.getInstance()
				.register(com.mechaniciancombat.TkGunParticles.EX_LAUNCH_CONVERGE,
						ExLaunchConvergeParticle.Factory::new);
		net.fabricmc.fabric.api.client.particle.v1.ParticleFactoryRegistry.getInstance()
				.register(com.mechaniciancombat.TkGunParticles.ENERGY_XPLO, EnergyParticle.HitFactory::new);
		net.fabricmc.fabric.api.client.particle.v1.ParticleFactoryRegistry.getInstance()
				.register(com.mechaniciancombat.TkGunParticles.EXPLOSIVE_BOLT_IMPACT,
						EnergyParticle.HitFactory::new);
		net.fabricmc.fabric.api.client.particle.v1.ParticleFactoryRegistry.getInstance()
				.register(com.mechaniciancombat.TkGunParticles.MUZZLE_GLOW, MuzzleGlowParticle.Factory::new);
		net.fabricmc.fabric.api.client.particle.v1.ParticleFactoryRegistry.getInstance()
				.register(com.mechaniciancombat.TkGunParticles.THRUSTER_GLOW, ThrusterGlowParticle.Factory::new);
		net.fabricmc.fabric.api.client.particle.v1.ParticleFactoryRegistry.getInstance()
				.register(com.mechaniciancombat.TkGunParticles.CUTTING_EXPLO, EnergyParticle.CuttingFactory::new);
		net.fabricmc.fabric.api.client.particle.v1.ParticleFactoryRegistry.getInstance()
				.register(com.mechaniciancombat.TkGunParticles.SONIC_BOOM, EnergyParticle.SonicBoomFactory::new);
		net.fabricmc.fabric.api.client.particle.v1.ParticleFactoryRegistry.getInstance()
				.register(com.mechaniciancombat.TkGunParticles.GRAPESHOT_IMPACT, EnergyParticle.GrapeshotImpactFactory::new);
		net.fabricmc.fabric.api.client.particle.v1.ParticleFactoryRegistry.getInstance()
				.register(com.mechaniciancombat.TkGunParticles.SLASH_HIT_1, EnergyParticle.SlashHitFactory::new);
		net.fabricmc.fabric.api.client.particle.v1.ParticleFactoryRegistry.getInstance()
				.register(com.mechaniciancombat.TkGunParticles.SLASH_HIT_2, EnergyParticle.SlashHitFactory::new);
		net.fabricmc.fabric.api.client.particle.v1.ParticleFactoryRegistry.getInstance()
				.register(com.mechaniciancombat.TkGunParticles.SLASH_HIT_3, EnergyParticle.SlashHitFactory::new);
		net.fabricmc.fabric.api.client.particle.v1.ParticleFactoryRegistry.getInstance()
				.register(com.mechaniciancombat.TkGunParticles.ROSE_QUARTZ_IMPACT, EnergyParticle.RoseQuartzImpactFactory::new);
		net.fabricmc.fabric.api.client.particle.v1.ParticleFactoryRegistry.getInstance()
				.register(com.mechaniciancombat.TkGunParticles.ROSE_QUARTZ_TRAIL, GlowingRoseTrailParticle.Factory::new);
		net.fabricmc.fabric.api.client.particle.v1.ParticleFactoryRegistry.getInstance()
				.register(com.mechaniciancombat.TkGunParticles.THUNDER, ThunderParticle.Factory::new);
		net.fabricmc.fabric.api.client.particle.v1.ParticleFactoryRegistry.getInstance()
				.register(com.mechaniciancombat.TkGunParticles.THUNDER_BIG,
						ThunderBigParticle.Factory::new);
		net.fabricmc.fabric.api.client.particle.v1.ParticleFactoryRegistry.getInstance()
				.register(com.mechaniciancombat.TkGunParticles.THUNDER_BIG_CHARGE,
						ThunderBigChargeParticle.Factory::new);
		net.fabricmc.fabric.api.client.particle.v1.ParticleFactoryRegistry.getInstance()
				.register(com.mechaniciancombat.TkGunParticles.FLASH, FlashParticle.Factory::new);
		net.fabricmc.fabric.api.client.particle.v1.ParticleFactoryRegistry.getInstance()
				.register(com.mechaniciancombat.TkGunParticles.GOLEM_ENERGY_CONVERGE,
						GolemEnergyParticle.Factory::new);
		net.fabricmc.fabric.api.client.particle.v1.ParticleFactoryRegistry.getInstance()
				.register(com.mechaniciancombat.TkGunParticles.GOLEM_ENERGY_CONVERGE_2,
						GolemEnergyParticle.Factory::new);
		net.fabricmc.fabric.api.client.particle.v1.ParticleFactoryRegistry.getInstance()
				.register(com.mechaniciancombat.TkGunParticles.WAR_BANNER_SPARK,
						WarBannerSparkParticle.Factory::new);
		net.fabricmc.fabric.api.client.particle.v1.ParticleFactoryRegistry.getInstance()
				.register(com.mechaniciancombat.TkGunParticles.SKILL_SPARK,
						SkillSparkParticle.Factory::new);
	}

	/**
	 * Entity ids are reused between worlds and server sessions. Every mirror
	 * keyed by entity id is cleared together so a new session cannot inherit
	 * another player's animation, effect, camera or cooldown state.
	 */
	private static void clearSessionState(Minecraft client) {
		thirdPersonForced = false;
		CameraPerspectiveTransition.reset();
		BackpackLockOnParticleRenderer.clear();
		heldGunLastTick = false;
		heldWeaponDefinitionId = null;
		jumpKeyDown = false;
		kineticSwordMoveInput = false;
		kineticSwordBackwardInput = false;
		kineticSwordSpecialPacketShotSeq = -1;
		kineticSwordSpecialKeyDown = false;
		thunderHammerSpecialKeyDown = false;
		MOVES.clear();
		backpackActionDown = false;
		missileBoxHeld = false;
		heraldKeyHoldTicks = 0;
		HeraldWheelClientState.reset();
		soulAnchorKeyDown = false;
		soulAnchorSneakDown = false;
		helmetToggleKeyDown = false;
		armorStationUseDown = false;
		armorStationSneakDown = false;
		armorStationHelmetDown = false;
		armorStationInventoryUiDown = false;
		attackHeldTicks = 0;
		attackWasDown = false;
		meleeAttackDown = false;
		focusKeyDown = false;
		reloadKeyDown = false;
		reloadKeyHoldTicks = 0;
		AmmoWheelClientState.reset();
		rollKeyDown = false;
		GunClientState.clearAll();
		CombatBackpackClientState.resetAll();
		com.mechaniciancombat.item.BackpackPlatform.clearRenderCache();
		JumpBackpackClientState.resetAll();
		ArmorAbilityClientState.reset();
		HelmetClientState.reset();
		HelmetScreenCoverAnimation.reset();
		WarBannerSkillClientState.reset();
		HunterSpearSkillClientState.reset();
		SoulChainClientState.clear();
		SoulAnchorSkillClientState.clearAll();
		SoulAnchorMarkClientState.clear();
		SkillSparkClientState.clear();
		KineticSwordSparkClientState.clear();
		RoundAttackClientState.clear();
		ProjectileImpactFxClientState.clear();
		CycloneClientState.clear();
		MeleeImpactClientState.clear();
		LocatorShriekBurst.clearSession();
		SoulAnchorRopeRenderer.clearSession();
		CombatBackpackGeoRenderer.clearSessionCaches();
		ThrusterGlowParticle.clearSession();
		ArmorDressingClientState.clearAll();
		PlayerLocomotionAnimation.clearAll();
		com.mechaniciancombat.client.rig.PlayerLocomotionRigClient.clear();
		com.mechaniciancombat.client.rig.PlayerLocomotionPoseBridge.clear();
		com.mechaniciancombat.client.rig.BowgunPlayerAnimatorPose.clear();
		com.mechaniciancombat.client.rig.BowgunRigClient.clear();
		WarBannerHeldRenderer.clearSession();
		HunterSpearHeldRenderer.clearSession();
		KineticSwordFirstPersonState.reset();
		ThunderHammerFirstPersonState.reset();
		ThunderHammerExAimController.reset();
		MortarTrajectoryRenderer.clear();
		FortressBackAnimatable.clearSession();
	}

	private static void tick(Minecraft client) {
		migrateLegacyOffhandKey(client);
		boolean ammoRingAlreadyHandled = ammoRingHandledThisTick;
		ammoRingHandledThisTick = false;
		boolean ammoRingPressed = AMMO_RING_KEY.consumeClick();
		if (client.level != lastClientWorld) {
			lastClientWorld = client.level;
			clearSessionState(client);
		}
		net.minecraft.server.packs.resources.ResourceManager resourceManager =
				client.getResourceManager();
		if (resourceManager != lastResourceManager) {
			lastResourceManager = resourceManager;
			CombatBackpackPoseAnimation.clearCache();
			WarBannerHeldPose.clearCache();
			HunterSpearHeldPose.clearCache();
			CombatPropHeldPose.clearCache();
			com.mechaniciancombat.client.rig.KineticSwordRotateEffect.clearCache();
			com.mechaniciancombat.client.rig.ThunderHammerEffect.clearCache();
			PlayerLocomotionAnimation.clearAll();
			com.mechaniciancombat.client.rig.PlayerLocomotionRigClient.clear();
			com.mechaniciancombat.client.rig.PlayerLocomotionPoseBridge.clear();
			CombatBackpackGeoRenderer.clearPoseDiagnostics();
			MechanicianArmorGeometry.clearCache();
			HeraldWheelHud.clearMetricsCache();
			PlayerAnimationCompat.clearCache();
		}
		SlashHitStencilBuffer.prewarmMainFramebuffer(client);
		GunClientState.tickAll();
		CombatBackpackClientState.tick(client);
		JumpBackpackClientState.tick(client);
		LocatorShriekBurst.tick(client);
		AmmoInfoHud.tick(client);
		ThunderHammerInfoHud.tick(client);
		if (client.level != null) {
			WarBannerSkillClientState.tick(client.level.getGameTime());
			HunterSpearSkillClientState.tick(client.level.getGameTime());
		}
			ArmorAbilityClientState.tick();
			if (client.level != null) {
				SoulChainClientState.tick(client.level.getGameTime());
			}
			SoulAnchorSkillClientState.tick();
			SoulAnchorMarkClientState.tick();
			SkillSparkClientState.tick(client);
			KineticSwordSparkClientState.tick(client);
			RoundAttackClientState.tick(client);
			ProjectileImpactFxClientState.tick(client);
			CycloneClientState.tick(client);
			HeraldWheelClientState.tick(client);
			AmmoWheelClientState.tick(client);
		ticks++;
		// 第一次自检可能正好撞在资源重载中间（会误报 0/8），所以隔几秒再打两次
		if ((ticks == 100 || ticks == 400 || ticks == 1200) && client.getResourceManager() != null) {
			selfTest();
		}
		GunDebugHarness.tick(client);
		if (client.level == null || client.player == null) {
			clearSessionState(client);
			return;
		}
		HudLayoutEditor.pollToggle(client);
		if (client.screen instanceof HudLayoutEditor) {
			return;
		}
		ArmorDressingClientState.tick(client);
		if (ArmorDressingClientState.locksInput(client.player.getId())) {
			// PlayerAnimator owns the authored dressing pose. Polling input in
			// this tick would otherwise still fire weapons, hotkeys and backpack
			// actions even though FocusInputLockMixin cancelled vanilla input.
			attackHeldTicks = 0;
			attackWasDown = false;
			meleeAttackDown = false;
			backpackActionDown = false;
			missileBoxHeld = false;
			heraldKeyHoldTicks = 0;
			HeraldWheelClientState.cancelClose(client);
			soulAnchorKeyDown = false;
			soulAnchorSneakDown = false;
			rollKeyDown = false;
			reloadKeyDown = false;
			reloadKeyHoldTicks = 0;
			AmmoWheelClientState.cancelClose(client);
			jumpKeyDown = false;
			silentStormJumpPendingUntil = -1;
			focusKeyDown = false;
			helmetToggleKeyDown = false;
			kineticSwordSpecialPacketShotSeq = -1;
			kineticSwordSpecialKeyDown = false;
			thunderHammerSpecialKeyDown = false;
			return;
		}
		if (handleMountedStationInput(client)) {
			return;
		}
		if (ArmorDressingClientState.holdsCameraSession(
				client.player.getId())) {
			return;
		}
		tickArmorStationExtendedUse(client);
		// Backpack X is intentionally handled before focus, roll, reload and other
		// state-specific input so those input locks cannot consume or suppress it.
		if (!ammoRingAlreadyHandled && ammoRingPressed) {
			openAmmoRing(client, "keybinding_fallback");
		}
		handleBackpackActionKey(client);
		tickSoulAnchorInput(client);
		InputConstants.Key helmetKey = bindingKey(
				HELMET_TOGGLE_KEY, GLFW.GLFW_KEY_G);
		boolean helmetKeyRaw = isInputDown(client, helmetKey);
		if (client.screen == null && helmetKeyRaw
				&& !helmetToggleKeyDown
				&& com.mechaniciancombat.item.MechanicianUndersuitItem
						.isWearingOuterSet(client.player)) {
			ClientNetwork.send(
					new com.mechaniciancombat.net.HelmetTogglePayload());
		}
		helmetToggleKeyDown = helmetKeyRaw;
		boolean holdingGunNow = TkGun.holdingGun(client.player);
		ResourceLocation heldWeaponId = holdingGunNow
				? TkGun.definition(client.player).id() : null;
		if ((heldGunLastTick || heldWeaponId != null)
				&& !java.util.Objects.equals(
						heldWeaponDefinitionId, heldWeaponId)) {
			GunClientState.onGunReleased(client.player.getId());
			com.mechaniciancombat.client.rig.BowgunPlayerAnimatorPose.clear(
					client.player.getId());
			com.mechaniciancombat.client.rig.PlayerLocomotionSmoother.clearWeapon(
					client.player.getUUID());
			KineticSwordFirstPersonState.reset();
			ThunderHammerFirstPersonState.reset();
			ThunderHammerExAimController.reset();
		}
		heldWeaponDefinitionId = heldWeaponId;
		boolean jumpDown = client.screen == null
				&& client.options.keyJump.isDown();
		boolean silentStorm = holdingGunNow
				&& TkGun.definition(client.player).id()
						.equals(TkGun.id("abyssal_ancient_cannon"));
		boolean fortress = holdingGunNow
				&& TkGun.definition(client.player).id().equals(TkGun.id("bowgun"));
		boolean kineticSword = holdingGunNow
				&& TkGun.definition(client.player).id()
						.equals(TkGun.id("kinetic_sword"));
		boolean basicCombatWeapon = holdingGunNow
				&& TkGun.isBasicCombatWeapon(client.player);
		GunClientState.Entry jumpCurState = GunClientState.get(client.player.getId());
		if (basicCombatWeapon && client.player.onGround()
				&& (jumpCurState == null
						|| jumpCurState.state != TkGun.State.SKILL_JUMP)) {
			lastBasicCombatGroundedTick = ticks;
		}
		if (silentStorm && client.player.onGround()
				&& (jumpCurState == null
						|| jumpCurState.state != TkGun.State.SKILL_JUMP)) {
			lastSilentStormGroundedTick = ticks;
		}
		if (jumpDown && !jumpKeyDown
				&& (silentStorm || fortress
						|| (basicCombatWeapon
								&& !JumpBackpackClientState.isInControlledFlight(
										client.player.getId())))) {
			boolean silentStormInJump = silentStorm
					&& ((jumpCurState != null
							&& jumpCurState.state == TkGun.State.SKILL_JUMP)
						|| ticks <= silentStormJumpPendingUntil);
			boolean silentStormInFallAttack = silentStorm
					&& jumpCurState != null
					&& jumpCurState.state == TkGun.State.FALL_ATTACK;
			if (silentStormInFallAttack) {
				// Ignore Space during Silent Storm dive/touchdown slide so it never triggers a vanilla hop.
			} else if (silentStormInJump) {
				ClientNetwork.send(new GunFallAttackPayload());
				silentStormJumpPendingUntil = -1;
				TkGun.LOGGER.info("[mechaniciancombat] Space -> queue Silent Storm fall_attack");
			} else {
				ClientNetwork.send(new GunJumpPayload(true));
				if (silentStorm) {
					boolean coyote = ticks - lastSilentStormGroundedTick
							<= TkGun.SKILL_JUMP_COYOTE_TICKS;
					boolean slidingNow = jumpCurState != null
							&& (jumpCurState.state == TkGun.State.SLIDE
									|| jumpCurState.state == TkGun.State.SLIDE_READY);
					boolean accelerated = GunClientState.dashing(client.player.getId()) || slidingNow;
					boolean stateOk = jumpCurState == null
							|| jumpCurState.state == TkGun.State.IDLE
							|| jumpCurState.state == TkGun.State.FIRE
							|| jumpCurState.state == TkGun.State.RUN
							|| jumpCurState.state == TkGun.State.ROLL_TO_IDLE
							|| jumpCurState.state == TkGun.State.ROLL_TO_RUN
							|| slidingNow;
					if ((client.player.onGround() || coyote) && accelerated && stateOk) {
						silentStormJumpPendingUntil = ticks + 4;
						boolean thrusterEquipped = com.mechaniciancombat.item.BackpackUpgradeData.canUseJumpThruster(
								com.mechaniciancombat.item.BackpackPlatform.stack(client.player));
						double horizSpeed = TkGun.SKILL_JUMP_HORIZONTAL_SPEED
								* (thrusterEquipped ? TkGun.SKILL_JUMP_THRUSTER_DISTANCE_MULTIPLIER : 1.0D);
						double yawRad = Math.toRadians(client.player.getYRot());
						client.player.setDeltaMovement(
								-Math.sin(yawRad) * horizSpeed,
								TkGun.SKILL_JUMP_VERTICAL_SPEED,
								Math.cos(yawRad) * horizSpeed);
						lastSilentStormGroundedTick = -100;
					}
				}
			}
			// Instant client-side launch prediction for melee leaps (grounded or
			// within 2-tick coyote time) removes the 1-2 tick RTT takeoff delay.
			if (basicCombatWeapon
					&& (client.player.onGround()
							|| ticks - lastBasicCombatGroundedTick
									<= TkGun.BASIC_COMBAT_JUMP_COYOTE_TICKS)
					&& (jumpCurState == null
							|| jumpCurState.state == TkGun.State.IDLE
							|| jumpCurState.state == TkGun.State.RUN
							|| jumpCurState.state == TkGun.State.ROLL_TO_IDLE
							|| jumpCurState.state == TkGun.State.ROLL_TO_RUN)) {
				boolean sprintJump = client.player.isSprinting()
						|| GunClientState.dashing(client.player.getId());
				double yawRad = Math.toRadians(client.player.getYRot());
				var curVel = client.player.getDeltaMovement();
				double launchX = sprintJump
						? -Math.sin(yawRad) * TkGun.KINETIC_SWORD_RUN_JUMP_HORIZONTAL_SPEED
						: curVel.x;
				double launchZ = sprintJump
						? Math.cos(yawRad) * TkGun.KINETIC_SWORD_RUN_JUMP_HORIZONTAL_SPEED
						: curVel.z;
				double launchY = sprintJump
						? TkGun.KINETIC_SWORD_RUN_JUMP_VERTICAL_SPEED
						: TkGun.KINETIC_SWORD_JUMP_VERTICAL_SPEED;
				client.player.setDeltaMovement(launchX, launchY, launchZ);
				lastBasicCombatGroundedTick = -100;
			}
			TkGun.LOGGER.info("[mechaniciancombat] jump key -> request held gun skill");
		} else if (!jumpDown && jumpKeyDown && basicCombatWeapon) {
			ClientNetwork.send(
					new GunJumpPayload(false));
			if (jumpCurState != null
					&& jumpCurState.state == TkGun.State.SKILL_JUMP
					&& !GunClientState.isMeleeJumpThrusterActive(
							client.player.getId())) {
				var curVel = client.player.getDeltaMovement();
				if (curVel.y > 0.0D) {
					client.player.setDeltaMovement(curVel.x,
							curVel.y * TkGun.BASIC_COMBAT_JUMP_RELEASE_VY_MULTIPLIER,
							curVel.z);
				}
			}
		}
		if (basicCombatWeapon
				&& jumpCurState != null
				&& jumpCurState.state == TkGun.State.SKILL_JUMP
				&& GunClientState.isMeleeJumpThrusterActive(
						client.player.getId())
				&& !jumpCurState.kineticSwordRunJump) {
			// Mirror server walk-speed horizontal cap during normal vertical thruster climb.
			client.player.setSprinting(false);
			var curVel = client.player.getDeltaMovement();
			double hLen = Math.hypot(curVel.x, curVel.z);
			if (hLen > TkGun.MELEE_THRUSTER_VERTICAL_WALK_SPEED) {
				double scale = TkGun.MELEE_THRUSTER_VERTICAL_WALK_SPEED / hLen;
				client.player.setDeltaMovement(curVel.x * scale, curVel.y,
						curVel.z * scale);
			}
		}
		boolean kineticMoveInput = basicCombatWeapon
				&& hasMovementInput(client.player.getId());
		// A decoupled sprint deliberately converts all camera-relative WASD
		// input into body-forward steering. Report raw S as a boost-cancelling
		// backward input only when the camera is coupled; otherwise S would stop
		// the melee dodge boost before the steering correction can turn and move.
		boolean decoupledKineticSprint = basicCombatWeapon
				&& GunClientState.dashing(client.player.getId())
				&& ShoulderCouplingState.requiresDecoupledView(client);
		boolean silentStormTailSlideBack = silentStorm
				&& jumpCurState != null
				&& jumpCurState.state == TkGun.State.FALL_ATTACK
				&& jumpCurState.fallAttackTailPose
				&& client.options.keyDown.isDown();
		boolean kineticBackwardInput = (basicCombatWeapon
				&& client.options.keyDown.isDown()
				&& !decoupledKineticSprint) || silentStormTailSlideBack;
		if (kineticMoveInput != kineticSwordMoveInput
				|| kineticBackwardInput != kineticSwordBackwardInput) {
			ClientNetwork.send(
					new com.mechaniciancombat.net.KineticSwordMovementPayload(
							kineticMoveInput, kineticBackwardInput));
			kineticSwordMoveInput = kineticMoveInput;
			kineticSwordBackwardInput = kineticBackwardInput;
		}
		jumpKeyDown = jumpDown;
		if (holdingGunNow && client.player.isShiftKeyDown()
				&& !SoulAnchorSkillClientState.dragging(
						client.player.getId())) {
			client.player.setShiftKeyDown(false);
		}
		if (!holdingGunNow && heldGunLastTick) {
			// Leaving the gun must discard every stale client-side gun state so
			// vanilla first-person camera/action logic takes over immediately.
			// 弹匣/热量保留；重新持枪时服务端会补发权威状态。
			GunClientState.onGunReleased(client.player.getId());
		}
		heldGunLastTick = holdingGunNow;
		tickClientStepHeight(client, holdingGunNow);
		trackMovement(client);
		PlayerLocomotionAnimation.tick(client);
		if (holdingGunNow
				&& (!TkGun.isMeleeWeapon(client.player)
						|| TkGun.isBasicCombatWeapon(client.player))
				&& client.player.isSprinting()
				&& !GunClientState.dashing(client.player.getId())) {
			// Fallback guard for vanilla paths that set the sprint flag after
			// our setSprinting mixin injection point.
			client.player.setSprinting(false);
		}
		forceOverShoulder(client);
		FallbackShoulderCamera.tick(client);
		// 越肩视角 + "身体/视角解耦"的状态机（鼠标增量、身体转向、FOV 放大系数都在里面推进）
		GunCamera.tickEnd(client);
		ThunderHammerExAimController.tick(client);
		// —— Z 键 = 切换专注（架枪）——
		// ⚠️ 2026-10-17：**不再用 `FOCUS_KEY.wasPressed()`**（用户报"按 Z 没反应"）。那条路要经过
		// Fabric 的按键注册 + 原版 `KeyBinding` 的按下处理，任何一环在这个整合包里出问题（别的 mod
		// 抢同一个键、注册时机不对）都会让这次按键**静默丢掉**，而且看不出来。
		// 现在直接读**当前绑定的键码**做边沿检测：绑在哪个键上就认哪个键（默认 Z），不经过原版那套。
		// KeyBinding 仍然注册（照旧出现在"选项 → 按键设置"里、能改键、能看冲突）。
		boolean sneakDown = keyDown(client, client.options.keyShift);
		boolean focusDown = sneakDown && client.screen == null;
		// **Z = 切换专注**（用户 2026-10-17："将 z 的长按专注回调为切换"）：**只在按下那一下发一包**，
		// 服务端按当前是否已专注决定进（`Focus_ready`）/ 出（`Focus_over`）。
		boolean fallAttackInputConsumed = false;
		if (focusDown && !focusKeyDown && TkGun.holdingGun(client.player)
				&& !TkGun.isMeleeWeapon(client.player)) {
			GunClientState.Entry jumpState =
					GunClientState.get(client.player.getId());
			if (jumpState != null && jumpState.state == TkGun.State.FALL_ATTACK) {
				ClientNetwork.send(new GunFocusPayload(false));
				focusKeyDown = true;
				fallAttackInputConsumed = true;
				TkGun.LOGGER.info("[mechaniciancombat] Z pre-input during fall_attack -> queue fast focus on landing");
			}
		}
		if (!fallAttackInputConsumed && focusDown != focusKeyDown) {
			focusKeyDown = focusDown;
			boolean soulAnchorLock =
					SoulAnchorSkillClientState.active(client.player.getId());
			if (focusDown && TkGun.holdingGun(client.player)
					&& !TkGun.isMeleeWeapon(client.player)
					&& !soulAnchorLock) {
				GunClientState.Entry focusState = GunClientState.get(client.player.getId());
				if (GunClientState.isMortar(client.player.getId())) {
					// Z 键统一收炮：迫击持枪中按 Z 通知服务端播放 Mortar_over 收炮站起。
					if (focusState != null && focusState.state == TkGun.State.MORTAR_HOLD) {
						ClientNetwork.send(new GunFocusPayload(false));
						TkGun.LOGGER.info("[mechaniciancombat] 下蹲/专注键 -> 迫击模式收炮（Mortar_over）");
					}
				} else {
				// **翻滚中按 Z = 快速蹲射**（用户 2026-10-17）：不再屏蔽 —— 服务端会打断翻滚动画、
				// 按快档（`fast_ready`）直接进架枪，见 `TkGunServer#startFocus` 里的 ROLL 分支。
				// 翻滚中按 Z 一定是"进入快速蹲射"意图：此时客户端镜像可能还残留着翻滚前的
				// `focus=true`（状态包尚未到达），若按普通 toggle 判断会算成"退出"，本地就不会
				// 清冲刺/校正朝向。服务端以 `deployed` 为准，这里只是把表现提前对齐。
				boolean entering = isRolling(client)
						|| !GunClientState.focusish(client.player.getId());
				// 只认正在翻滚或本次 Alt 新按下的组合输入。翻滚结束后普通 Z 不得继续命中旧缓冲，
				// 否则会被服务端误兑现成滑铲快速蹲射。
				// 服务端会先把它缓存为“翻滚后再快速蹲射”，避免 Z 包先到而先进入普通 Focus_ready。
				boolean sliding = focusState != null && (focusState.state == TkGun.State.SLIDE
						|| focusState.state == TkGun.State.SLIDE_READY);
				boolean dodgeCombo = !sliding && (isRolling(client)
						|| (readRollKeyDown(client) && !rollKeyDown));
				ClientNetwork.send(new GunFocusPayload(dodgeCombo));
				if (entering) {
					// **进专注 = 立刻清掉冲刺加成**（用户 2026-10-17；上一版只清服务端，玩家反馈"未能生效"）。
					// 服务端 `startFocus` 也会清 `dashUntil` + 摘修饰符；这里在**按下那一 tick** 先把本地
					// 玩家身上的那份摘掉，不用等属性包往返 —— 否则按了 Z 还会带着加速度滑一下。
					com.mechaniciancombat.GunStateMachine.clearDash(client.player);
					// **按下蹲射键 → 强制把朝向拧到指针（准星）所指方向**（用户 2026-10-17）。
					client.player.setYRot(GunCamera.lookYaw());
					client.player.setYHeadRot(GunCamera.lookYaw());
					boolean canPreLock = !sliding && !dodgeCombo
							&& client.player.onGround()
							&& !GunClientState.overheated(client.player.getId())
							&& (focusState == null
									|| !com.mechaniciancombat.GunStateMachine.blocksFocus(
											focusState.state));
					if (canPreLock) {
						// 0-tick local pre-lock eliminates the 1-2 tick RTT slide window.
						GunClientState.beginLocalFocus(client.player.getId());
						client.player.setSprinting(false);
						clearMovingHold(client.player.getId());
						var v = client.player.getDeltaMovement();
						if (v.x * v.x + v.z * v.z > 1.0E-6D) {
							client.player.setDeltaMovement(v.x * 0.2D, v.y, v.z * 0.2D);
						}
					}
				}
				TkGun.LOGGER.info("[mechaniciancombat] 下蹲/专注键 -> 切换专注（当前{}，闪避组合={}）",
						entering ? "未专注 → 进" : "已专注 → 出（Focus_over）", dodgeCombo);
				}
			} else if (focusDown && !soulAnchorLock) {
				TkGun.LOGGER.info("[mechaniciancombat] 下蹲/专注键：手上不是破垒重炮，忽略");
			}
		}
		// F 键：短按非蹲射主动装填；长按开启子弹轮盘（蹲射/非蹲射均可用）。
		InputConstants.Key reloadKey = bindingKey(
				client.options.keySwapOffhand, GLFW.GLFW_KEY_F);
		int reloadKeyCode = reloadKey.getValue();
		boolean reloadRaw = isInputDown(client, reloadKey);
		boolean reloadDown = client.screen == null && reloadRaw;
		boolean holdingFirearm = TkGun.holdingGun(client.player)
				&& !TkGun.isMeleeWeapon(client.player);
		boolean reloadBlockedByAction = isRolling(client)
				|| (GunClientState.get(client.player.getId()) != null
						&& GunClientState.get(client.player.getId()).state == TkGun.State.MELEE);
		if (!holdingFirearm || client.screen != null || reloadBlockedByAction) {
			if (reloadKeyHoldTicks > 0 || AmmoWheelClientState.isOpen()) {
				reloadKeyHoldTicks = 0;
				AmmoWheelClientState.cancelClose(client);
			}
		} else if (reloadDown) {
			reloadKeyHoldTicks++;
			if (reloadKeyHoldTicks >= AmmoWheelClientState.HOLD_OPEN_TICKS
					&& !AmmoWheelClientState.isOpen()
					&& !HeraldWheelClientState.isOpen()) {
				AmmoWheelClientState.open(client);
			}
		} else if (reloadKeyHoldTicks > 0 || AmmoWheelClientState.isOpen()) {
			if (AmmoWheelClientState.isOpen()) {
				AmmoWheelClientState.confirmAndClose(client);
			} else {
				// 短按 F：沿用原有非蹲射主动换弹逻辑。
				if (GunClientState.focusish(client.player.getId())) {
					TkGun.LOGGER.info("[mechaniciancombat] F：专注期间屏蔽短按装填（长按 F 可开轮盘切弹）");
				} else {
					ClientNetwork.send(new GunReloadPayload());
					TkGun.LOGGER.info("[mechaniciancombat] 装填键 {}（码 {}）-> 请求装填",
							reloadKey.getDisplayName().getString(), reloadKeyCode);
				}
			}
			reloadKeyHoldTicks = 0;
		}
		reloadKeyDown = reloadRaw;
		boolean kineticSpecialRaw = client.screen == null
				&& client.options.keyUse.isDown();
		boolean kineticSpecialPressed =
				kineticSpecialRaw && !kineticSwordSpecialKeyDown;
		if (kineticSpecialRaw && TkGun.isKineticSword(client.player)) {
			GunClientState.Entry swordState =
					GunClientState.get(client.player.getId());
			if (kineticSpecialPressed && !client.player.onGround()
					&& (swordState == null
							|| swordState.state != TkGun.State.MELEE)) {
				ClientNetwork.send(
						new com.mechaniciancombat.net.GunMeleePayload(true, false, true));
			} else if (swordState != null && swordState.state == TkGun.State.MELEE
					&& !swordState.meleeReturning
					&& (swordState.kineticSwordSpecial <= 0
							&& swordState.elapsed
									>= TkGun.kineticSwordSpecialCutTick(
											Math.max(1, Math.min(6,
													swordState.shotIndex))) / 2
							|| swordState.kineticSwordSpecial > 0
									&& swordState.kineticSwordSpecial
											<= TkGun.KINETIC_SWORD_SPECIAL_EX
									&& (kineticSpecialPressed
											|| kineticSwordSpecialPacketShotSeq
													!= swordState.shotSeq))) {
				net.minecraft.world.phys.Vec3 effect =
						com.mechaniciancombat.client.rig.BowgunRigRenderer
								.effectsPosition(client.player.getId());
				if (effect == null) {
					effect = com.mechaniciancombat.client.rig.BowgunRigRenderer
							.locatorPosition(client.player.getId());
				}
				if (effect == null) {
					effect = client.player.getEyePosition()
							.add(client.player.getViewVector(1.0F)
									.scale(1.25D))
							.add(0.0D, -0.45D, 0.0D);
				}
				ClientNetwork.send(
						new com.mechaniciancombat.net.GunMeleePayload(
								true, false, true,
								effect.x, effect.y, effect.z));
				if (kineticSwordSpecialPacketShotSeq
						!= swordState.shotSeq) {
					kineticSwordSpecialPacketShotSeq = swordState.shotSeq;
					TkGun.LOGGER.info(
							"[mechaniciancombat] kinetic sword right-click hold armed ATK_{} seq={} at effects locator ({}, {}, {})",
							swordState.shotIndex, swordState.shotSeq,
							effect.x, effect.y, effect.z);
				}
			}
		}
		if (!kineticSpecialRaw) {
			if (kineticSwordSpecialKeyDown && TkGun.isKineticSword(client.player)) {
				ClientNetwork.send(
						new com.mechaniciancombat.net.GunMeleePayload(false, false, true));
			}
			kineticSwordSpecialPacketShotSeq = -1;
		}
		kineticSwordSpecialKeyDown = kineticSpecialRaw;
		if (TkGun.isThunderHammer(client.player)) {
			if (kineticSpecialRaw && !thunderHammerSpecialKeyDown) {
				ClientNetwork.send(
						new com.mechaniciancombat.net.GunMeleePayload(
								true, false, true));
			} else if (!kineticSpecialRaw
					&& thunderHammerSpecialKeyDown) {
				ClientNetwork.send(
						new com.mechaniciancombat.net.GunMeleePayload(
								false, false, true));
			}
			thunderHammerSpecialKeyDown = kineticSpecialRaw;
		} else {
			thunderHammerSpecialKeyDown = false;
		}
		// （原来这里有一条"§e[mechaniciancombat] 专注没生效 …"的聊天栏诊断 —— 2026-10-17 用户要求清除，已整段删掉。
		//   现在"是不是旧 jar"的判断看进服日志里的 `构建=` 那一行就够了。）
		// —— 左键 ——
		// 单击：上面那条"按下边沿"已经发过一个开火包（= 一发）。
		// 按住：**专注里**每 5 tick 补一个开火包 —— 这就是连发（服务端会按 12→7→5 tick 的节奏出弹）。
		// ⚠️ 2026-10-17 用户报"按一下打出两发"：根因是**服务端那条靠扳机状态包的自动连发** ——
		//    那个位只要晚到/丢了"松开"包，服务端就以为扳机还按着，于是自己再补一发。
		//    现在**服务端那条整段删掉**，连发只有这一个来源，并且**按住超过 6 tick 才起连发**，
		//    所以轻点永远只有一发。
		boolean trig = client.screen == null && TkGun.holdingGun(client.player)
				&& !TkGun.isMeleeWeapon(client.player)
				&& client.options.keyAttack.isDown();
		if (trig) {
			attackHeldTicks++;
		} else {
			attackHeldTicks = 0;
			autoFireLogged = false;
		}
		if (trig && attackHeldTicks > 6 && attackHeldTicks % 5 == 0
				&& GunClientState.focusish(client.player.getId())
				&& !GunClientState.isMortar(client.player.getId())) {
			sendFirePacket(client, autoFireLogged ? null : "左键(专注·连发)");
			autoFireLogged = true;
		}
		// —— **翻滚键（combat_roll 的）**：按下就通知服务端 ——
		// 用户 2026-10-17："尝试将翻滚改为检测到输入翻滚按键时回到 idle 状态并瞬间触发翻滚"。
		// 为什么要在按键那一刻就报：combat_roll 的可用性判定要求 `GENERIC_MOVEMENT_SPEED > 0`，
		// 而"缓慢"会把移速属性压小，强到一定程度（−150%）变负数 → 它直接拒绝翻滚
		// （用户报的"翻滚未生效"就是这个根因）。服务端收到后：若是过热/退门 → 打断动画 +
		// 清掉缓慢 + 状态切成 ROLL；其余情况什么都不做，翻滚照旧由 combat_roll 自己走。
		boolean rollDown = readRollKeyDown(client);
		boolean armorDodge = !holdingGunNow
				&& com.mechaniciancombat.item.MechanicianUndersuitItem
						.canUseArmorDodge(client.player);
		boolean armorDodgeActive = armorDodge
				&& GunClientState.armorDodgeBoostActive(client.player.getId());
		boolean armorDodgeLocked = armorDodge
				&& (GunClientState.armorDodgeLocked(client.player.getId())
						|| JumpBackpackClientState.consumesAirborneRollKey(client));
		GunClientState.Entry silentStormRollCheck = GunClientState.get(client.player.getId());
		boolean inSilentStormFall = silentStorm && silentStormRollCheck != null
				&& silentStormRollCheck.state == TkGun.State.FALL_ATTACK;
		if (!inSilentStormFall) {
			silentStormFallDodgeSent = false;
		} else if (rollDown && !silentStormFallDodgeSent
				&& !armorDodgeLocked
				&& !JumpBackpackClientState.consumesAirborneRollKey(client)
				&& !SoulAnchorSkillClientState.chainSlideLocksDodge(client.player.getId())) {
			// Detect held or newly pressed dodge key during FALL_ATTACK so it queues
			// cleanly and cancels the touchdown slide right at 0.25 s (tick 5).
			GunRollPayload rollPayload = rollDirectionPayload(client);
			ClientNetwork.send(rollPayload);
			silentStormFallDodgeSent = true;
			if (silentStormRollCheck.fallAttackTailPose
					&& silentStormRollCheck.elapsed >= TkGun.SKILL_FALL_DODGE_CANCEL_TICK) {
				SprintDirectionCorrection.alignForRoll(
						client, rollPayload.directionX(), rollPayload.directionZ());
				GunClientState.beginLocalRoll(client.player.getId());
				TkGun.LOGGER.info("[mechaniciancombat] 静谧风暴触地0.25s后闪避键 -> 立即闪避打断");
			} else {
				TkGun.LOGGER.info("[mechaniciancombat] 静谧风暴下坠/触地前摇检测到闪避键长按预输入 -> 0.25s 处打断");
			}
		}
		if (rollDown && !rollKeyDown && armorDodgeActive) {
			ClientNetwork.send(new GunRollPayload(
					0.0F, 0.0F, false, true));
			GunClientState.clearLocalArmorDodge(client.player.getId());
			client.player.setSprinting(false);
			TkGun.LOGGER.info("[mechaniciancombat] 疾跑/闪避键按下 -> 关闭全套盔甲加速");
		} else if (rollDown && !rollKeyDown
				&& !inSilentStormFall
				&& (holdingGunNow || armorDodge)
				&& !armorDodgeLocked
				&& !JumpBackpackClientState.consumesAirborneRollKey(client)
				&& !SoulAnchorSkillClientState.chainSlideLocksDodge(
						client.player.getId())) {
			GunClientState.Entry rollState = GunClientState.get(client.player.getId());
			boolean prep = holdingGunNow && rollState != null
					&& (rollState.state == TkGun.State.AIM
					|| rollState.state == TkGun.State.AIM_FAST
					|| rollState.state == TkGun.State.AIM_ROLL
					|| rollState.state == TkGun.State.AIM_SLIDE
					|| rollState.state == TkGun.State.MORTAR_TO_FOCUS
					|| rollState.state == TkGun.State.MORTAR_READY
					|| rollState.state == TkGun.State.FOCUS_TO_MORTAR
					|| rollState.state == TkGun.State.MORTAR_OVER);
			if (prep) {
				// **蹲射准备期间（AIM/AIM_FAST/AIM_SLIDE 过门）屏蔽闪避键**（用户 2026-10-17）。
				TkGun.LOGGER.info("[mechaniciancombat] 翻滚键：蹲射准备中，忽略");
			} else {
				boolean silentStormAirJumpKey = silentStorm
						&& ((rollState != null
								&& rollState.state == TkGun.State.SKILL_JUMP)
							|| ticks <= silentStormJumpPendingUntil);
				GunRollPayload rollPayload = rollDirectionPayload(client);
				if (!silentStormAirJumpKey) {
					ClientNetwork.send(rollPayload);
				}
				if (silentStormAirJumpKey) {
					TkGun.LOGGER.info("[mechaniciancombat] 静谧风暴跳跃上升中忽略闪避键（悬停已移除）");
				} else if (GunClientState.meleeDodgeBoostActive(
						client.player.getId())) {
					GunClientState.clearLocalMeleeDodge(client.player.getId());
					client.player.setSprinting(false);
					TkGun.LOGGER.info(
							"[mechaniciancombat] 疾跑/闪避键按下 -> 切换关闭近战加速");
				} else {
					SprintDirectionCorrection.alignForRoll(
							client, rollPayload.directionX(),
							rollPayload.directionZ());
					if (holdingGunNow) {
						// 状态包要下一 tick 才到；先把本地 rig 锁到 ROLL，避免闪一帧 run。
						GunClientState.beginLocalRoll(client.player.getId());
						TkGun.LOGGER.info("[mechaniciancombat] 翻滚键按下 -> 通知服务端 方向=({}, {})（过热/退门时打断并清缓慢）",
								rollPayload.directionX(),
								rollPayload.directionZ());
					} else {
						// 全套盔甲加速不进入 ROLL 状态；本地预测 ROLL 会闪出翻滚动作。
						TkGun.LOGGER.info("[mechaniciancombat] 全套盔甲加速键按下 -> 仅通知加速，不进入翻滚动作 方向=({}, {})",
								rollPayload.directionX(),
								rollPayload.directionZ());
					}
				}
			}
		}
		rollKeyDown = rollDown;
		// ⚠️ 2026-10-17：**专注期间屏蔽移动 / 跳跃 / 潜行不在这里做了**。
		// 这里（tick 末尾）清键位"晚了一 tick"：按下 W 的那一 tick 位移已经产生（实测 0.098 格），
		// 服务端那条"专注里按移动键 → 退专注 + 缓慢"当场触发，看着就是"根本没屏蔽"。
		// 现在改在 `FocusMovementLockMixin` 里、**输入算出来的同一 tick** 把 `movementForward/Sideways/
		// jumping/sneaking` 清零；热键类由 `FocusInputLockMixin` 取消 `handleInputEvents` 整段。
		// —— locator 定位检测：**已撤**（用户 2026-10-15："现在可以隐藏掉枪口的粒子特效了，
		//    因为之前是为了测试你到底能不能定位到 locator"）。枪口点/枪管方向照旧每帧从
		//    `locator` 骨骼上量（TkGunClient.captureMuzzle），只是不再在那儿放白色亮点、也不再刷日志。
		boolean below = client.options.keyAttack.isDown();
		if (!below && attackWasDown && meleeAttackDown) {
			ClientNetwork.send(new com.mechaniciancombat.net.GunMeleePayload(false, false));
			meleeAttackDown = false;
		}
		boolean earlyKineticHoldReady = below && attackWasDown && !meleeAttackDown
				&& client.screen == null
				&& TkGun.isKineticSword(client.player)
				&& canUseStandingMelee(client);
		if ((below && !attackWasDown) || earlyKineticHoldReady) {
			boolean holding = TkGun.holdingGun(client.player);
			boolean noScreen = client.screen == null;
			if (holding && noScreen) {
				if (canUseStandingMelee(client)) {
					boolean movingForward = client.options.keyUp.isDown()
							&& (TkGunClient.isMoving(client.player.getId())
							|| Math.abs(client.player.zza) > 0.01F);
					ClientNetwork.send(new com.mechaniciancombat.net.GunMeleePayload(
							true, movingForward));
					meleeAttackDown = true;
					TkGun.LOGGER.info("[mechaniciancombat] 左键 -> held melee weapon");
					attackWasDown = below;
					return;
				}
				// ⚠️ 2026-10-15 用户："**正常按左键是不能开火的** —— 行走射击也得先瞄准，然后播
				//    行走射击的动画，然后才能开火"：扣扳机的**前提是右键举着枪**（瞄准）。
				//    所以这里先拦一道（不发包），服务端还会用 `isUsingItem()` 再权威判一次。
				// ⚠️ 2026-10-17：**客户端不再自己当门**。原来这里是"没按右键就不发包"，
				// 但专注（架枪）里本来就不需要右键，而且 focus 位万一没对上就会把这一发吞掉
				// （用户 2026-10-16/17 两次报"专注状态不能射击"）。现在只要手持弩炮 + 没开界面就发，
				// **行不行由服务端权威判定**（腰射没举枪时服务端会回一句"先按住右键举枪瞄准"）。
				sendFirePacket(client,
						GunClientState.focusish(client.player.getId()) ? "左键(专注)" : "左键");
			} else {
				// 诊断用：按了左键但没发包，说清楚是哪一个条件挡的（2026-10-13 用户报"按左键没反应"）
				TkGun.LOGGER.info("[mechaniciancombat] 左键按下但没发包：手持弩炮={} 界面为空={}（主手={}）",
						holding, noScreen, client.player.getMainHandItem().getItem());
			}
		}
		attackWasDown = below;
	}

	/** Captures raw WASD before focus input locks zero the KeyboardInput fields. */
	private static GunRollPayload rollDirectionPayload(Minecraft client) {
		float forward = (keyDown(client, client.options.keyUp) ? 1.0F : 0.0F)
				- (keyDown(client, client.options.keyDown) ? 1.0F : 0.0F);
		float sideways = (keyDown(client, client.options.keyLeft) ? 1.0F : 0.0F)
				- (keyDown(client, client.options.keyRight) ? 1.0F : 0.0F);
		if (Math.abs(forward) < 0.01F && Math.abs(sideways) < 0.01F) {
			return new GunRollPayload(0.0F, 0.0F, false, false);
		}
		double yaw = Math.toRadians(
				SprintDirectionCorrection.movementCameraYaw(client));
		Vec3 look = new Vec3(-Math.sin(yaw), 0.0D, Math.cos(yaw));
		// Minecraft yaw 0 faces +Z. Its left-hand direction is +X at yaw 0.
		Vec3 left = new Vec3(Math.cos(yaw), 0.0D, Math.sin(yaw));
		Vec3 direction = look.scale(forward).add(left.scale(sideways)).normalize();
		// A backward roll is displacement-only when the body and camera own the
		// same heading. In a decoupled view, backwards is a valid camera-relative
		// roll and must not inherit that cancellation rule.
		boolean backward = forward < -0.01F
				&& !ShoulderCouplingState.requiresDecoupledView(client);
		return new GunRollPayload((float) direction.x, (float) direction.z,
				backward, false);
	}

	public static GunRollPayload rollInput(Minecraft client) {
		return rollDirectionPayload(client);
	}

	static boolean keyDown(Minecraft client, KeyMapping binding) {
		try {
			InputConstants.Key key = InputConstants.getKey(binding.saveString());
			return isInputDown(client, key);
		} catch (Throwable ignored) {
			return false;
		}
	}

	/**
	 * 旧魔改版 0.6.x 用自定义的 {@code key.tkgun.reload}（默认 F）做装填，
	 * 因此当时的 options.txt 往往把原版 {@code key.swapOffhand} 解绑为 unknown。
	 * r1614 上游改用原版 {@code key.swapOffhand} 同时负责激活/装填重炮；首次进入
	 * 客户端时若发现这种旧配置，把旧键位迁移回 {@code keySwapOffhand}，否则三把
	 * 重炮会因为读不到 F 而完全无法激活和装填。
	 */
	private static void migrateLegacyOffhandKey(Minecraft client) {
		if (legacyOffhandKeyMigrationChecked) {
			return;
		}
		if (client == null || client.options == null || client.gameDirectory == null) {
			return;
		}
		legacyOffhandKeyMigrationChecked = true;
		if (!client.options.keySwapOffhand.getKey().equals(
				InputConstants.UNKNOWN)) {
			return;
		}
		try {
			java.nio.file.Path optionsPath = client.gameDirectory.toPath()
					.resolve("options.txt");
			String legacyReloadKey = null;
			if (java.nio.file.Files.isRegularFile(optionsPath)) {
				for (String raw : java.nio.file.Files.readAllLines(optionsPath)) {
					String line = raw.trim();
					if (line.startsWith("key_key.tkgun.reload:")
							&& legacyReloadKey == null) {
						String value = line.substring(
								"key_key.tkgun.reload:".length()).trim();
						int modifierSeparator = value.indexOf(':');
						if (modifierSeparator >= 0) {
							value = value.substring(0, modifierSeparator);
						}
						if (!value.isEmpty()
								&& !value.endsWith(".unknown")) {
							legacyReloadKey = value;
						}
					}
				}
			}
			InputConstants.Key migrated = null;
			String source = "default F fallback";
			if (legacyReloadKey != null) {
				try {
					InputConstants.Key parsed =
							InputConstants.getKey(legacyReloadKey);
					if (parsed != null
							&& !parsed.equals(InputConstants.UNKNOWN)
							&& parsed.getValue() >= 0
							&& (parsed.getType() == InputConstants.Type.KEYSYM
									|| parsed.getType()
											== InputConstants.Type.MOUSE)) {
						migrated = parsed;
						source = "legacy key.tkgun.reload";
					}
				} catch (Throwable ignored) {
					// Fall through to the default below.
				}
			}
			if (migrated == null) {
				migrated = InputConstants.Type.KEYSYM
						.getOrCreate(GLFW.GLFW_KEY_F);
			}
			client.options.keySwapOffhand.setKey(migrated);
			client.options.save();
			TkGun.LOGGER.info(
					"[mechaniciancombat] {} {} migrated to key.swapOffhand",
					source, migrated);
		} catch (Throwable error) {
			TkGun.LOGGER.warn(
					"[mechaniciancombat] legacy heavy-cannon key migration failed: {}",
					error.toString());
		}
	}

	/**
	 * 手持破垒重炮 → 强制**越肩视角**（用户 2026-10-14："手持枪械默认进入越肩视角"）。
	 *
	 * <p>整合包里装了 ShoulderSurfing（玩家默认视角就是它的 `SHOULDER_SURFING`），
	 * 所以优先切到那个值；它不在（没装/改了）就退回原版 `THIRD_PERSON_BACK`。
	 * ⚠️ 2026-10-14 之前这里写死 `THIRD_PERSON_BACK` —— 那正好把玩家的越肩视角顶成
	 * "远处正后方"的老第三人称，这就是用户看到的"没有越肩"。
	 *
	 * <p>每 tick 顶一次（按 F5 也会被拉回来）；枪离手时还原成**玩家原来那个视角**。
	 */
	/**
	 * Polls the backpack action with its own edge detector. This is public so the
	 * focus input mixin can forward X before it cancels vanilla hotkey handling.
	 */
	public static void handleBackpackActionKey(Minecraft client) {
		InputConstants.Key backpackActionKey = bindingKey(BACKPACK_ACTION_KEY, GLFW.GLFW_KEY_X);
		boolean backpackActionRaw = isInputDown(client, backpackActionKey);
		ItemStack activeBackpack = client.player == null
				? ItemStack.EMPTY
				: com.mechaniciancombat.item.BackpackPlatform.stack(client.player);
		boolean canUseLauncher = client.player != null
				&& com.mechaniciancombat.item.BackpackUpgradeData.canUseLauncher(activeBackpack);
		boolean summonAntenna = canUseLauncher
				&& com.mechaniciancombat.item.BackpackUpgradeData.launcherType(activeBackpack)
						== com.mechaniciancombat.item.BackpackUpgradeData.LauncherType.SUMMON_ANTENNA;
		if (!summonAntenna || client.screen != null) {
			if (heraldKeyHoldTicks > 0 || HeraldWheelClientState.isOpen()) {
				heraldKeyHoldTicks = 0;
				HeraldWheelClientState.cancelClose(client);
			}
		}
		if (client.screen == null && canUseLauncher) {
			if (summonAntenna) {
				if (backpackActionRaw) {
					heraldKeyHoldTicks++;
					if (heraldKeyHoldTicks >= HeraldWheelClientState.HOLD_OPEN_TICKS
							&& !HeraldWheelClientState.isOpen()) {
						HeraldWheelClientState.open(client);
					}
				} else {
					if (HeraldWheelClientState.isOpen()) {
						HeraldWheelClientState.confirmAndClose(client);
					} else if (heraldKeyHoldTicks > 0) {
						CombatBackpackClientState.trigger(client.player);
					}
					heraldKeyHoldTicks = 0;
				}
				backpackActionDown = backpackActionRaw;
				return;
			}
			boolean missileBox = com.mechaniciancombat.item.BackpackUpgradeData
					.canUseMissileBox(activeBackpack);
			boolean soulAnchorLock =
					SoulAnchorSkillClientState.active(client.player.getId());
			boolean battleBanner =
					com.mechaniciancombat.item.BackpackLauncherRules
							.isBattleBannerInstalled(client.player);
			if (missileBox && backpackActionRaw && !backpackActionDown) {
				missileBoxHeld = CombatBackpackClientState
						.triggerMissileBoxStart(client.player);
			} else if (missileBox && backpackActionRaw && missileBoxHeld) {
				CombatBackpackClientState.sendMissileBoxView(client.player);
			} else if (missileBox && !backpackActionRaw && missileBoxHeld) {
				CombatBackpackClientState.releaseMissileBox(client.player);
				missileBoxHeld = false;
			} else if (backpackActionRaw && !backpackActionDown && !missileBox
					&& !(battleBanner && soulAnchorLock)) {
				CombatBackpackClientState.trigger(client.player);
			}
		}
		backpackActionDown = backpackActionRaw;
	}

	private static boolean hasSoulAnchorModules(
			net.minecraft.world.entity.player.Player player) {
		return player != null
				&& com.mechaniciancombat.item.ArmorUpgradeData.hasSuitPart(
						player, com.mechaniciancombat.item.ArmorPartItem.Kind.C3)
				&& com.mechaniciancombat.item.ArmorUpgradeData.hasSuitPart(
						player, com.mechaniciancombat.item.ArmorPartItem.Kind.T1);
	}

	private static void tickSoulAnchorInput(Minecraft client) {
		// All profession active skills share BACKPACK_ACTION_KEY (default X).
		// Gate on installed C3+T1 so other professions using X never trigger
		// anchor camera coupling or network packets.
		InputConstants.Key activeSkillKey =
				bindingKey(BACKPACK_ACTION_KEY, GLFW.GLFW_KEY_X);
		boolean anchorInstalled = hasSoulAnchorModules(client.player);
		if (!anchorInstalled) {
			soulAnchorKeyDown = false;
			soulAnchorSneakDown = false;
			return;
		}
		boolean below = client.screen == null
				&& isInputDown(client, activeSkillKey);
		boolean sneakDown = client.screen == null
				&& keyDown(client, client.options.keyShift);
		boolean sprintingBeforeAnchor =
				below && client.player.isSprinting();
		if (sneakDown && !soulAnchorSneakDown
				&& SoulAnchorSkillClientState.cancelable(
						client.player.getId())) {
			ClientNetwork.send(
					new com.mechaniciancombat.net.SoulAnchorInputPayload(
							false, true, false));
		}
		soulAnchorSneakDown = sneakDown;
		if (sprintingBeforeAnchor) {
			client.player.setSprinting(false);
		}
		if (below != soulAnchorKeyDown) {
			boolean blockedByBanner = below
					&& WarBannerSkillClientState.isActive(
							client.player.getId());
			if (below && !blockedByBanner) {
				// Ready couples the view immediately so the server's target ray
				// uses the current crosshair rather than a stale decoupled yaw.
				float yaw = client.gameRenderer.getMainCamera().getYRot();
				float pitch = client.gameRenderer.getMainCamera().getXRot();
				client.player.setYRot(yaw);
				client.player.setYHeadRot(yaw);
				client.player.setYBodyRot(yaw);
				client.player.setXRot(pitch);
				client.player.yRotO = yaw;
				client.player.yHeadRotO = yaw;
				client.player.xRotO = pitch;
			}
			soulAnchorKeyDown = below;
			if (!blockedByBanner) {
				ClientNetwork.send(
						new com.mechaniciancombat.net.SoulAnchorInputPayload(
								below, false,
								below && sprintingBeforeAnchor));
			}
		}
	}

	/**
	 * Heavy cannons (Fortress / Silent Storm / Veritas) have no first-person rig
	 * or animation; keep them out of FIRST_PERSON while active. Melee weapons
	 * (Kinetic Sword / Thunder Hammer) have dedicated first-person renderers and
	 * remain free to toggle into first person.
	 */
	public static boolean isHeavyCannonPerspectiveLocked(Minecraft client) {
		return !restoringPerspective
				&& client != null
				&& client.player != null
				&& TkGun.holdingGun(client.player)
				&& !TkGun.isMeleeWeapon(client.player);
	}

	/** Skips FIRST_PERSON cleanly back to over-the-shoulder / third-person back. */
	public static void redirectHeavyCannonFromFirstPerson(Minecraft client) {
		if (client == null || client.options == null) {
			return;
		}
		boolean redirected = net.minecraftforge.fml.ModList.get()
				.isLoaded("shouldersurfing")
				&& ShoulderSurfBridge.skipFirstPersonToOverShoulder();
		if (!redirected) {
			client.options.setCameraType(CameraType.THIRD_PERSON_BACK);
		}
	}

	private static void forceOverShoulder(Minecraft client) {
		if (TkGun.holdingGun(client.player)) {
			if (!thirdPersonForced) {
				thirdPersonForced = true;
				perspectiveBeforeGun = client.options.getCameraType();
				CameraPerspectiveTransition.beginEquip(client);
				// 2026-10-17 用户："撤销所有关于视角修改的内容，我将重新使用 ShoulderSurfing" ——
				// 回到原来的分工：**视角交给 ShoulderSurfing**（它接管时用它的 `SHOULDER_SURFING`），
				// 没装/没接管才退回原版第三人称。本模组不再自带越肩相机。
				surfAvailable = applyShoulderSurf(true);
				if (!surfAvailable) {
					client.options.setCameraType(CameraType.THIRD_PERSON_BACK);
				}
				TkGun.LOGGER.info("[mechaniciancombat] 手持弩炮 -> 越肩视角（ShoulderSurfing {}）",
						surfAvailable ? "接管" : "没装，退回原版第三人称");
			} else if (isHeavyCannonPerspectiveLocked(client)
					&& client.options.getCameraType().isFirstPerson()) {
				// Safety net for dimension changes, respawns, or external camera resets.
				redirectHeavyCannonFromFirstPerson(client);
			}
		} else if (thirdPersonForced) {
			thirdPersonForced = false;
			CameraPerspectiveTransition.beginUnequip(client);
			FallbackShoulderCamera.leave(client);
			restoringPerspective = true;
			try {
				applyShoulderSurf(false);
				// Always restore the vanilla perspective that was active before the gun.
				// ShoulderSurfing can otherwise leave its decoupled state behind after
				// switching items and re-entering first person.
				if (perspectiveBeforeGun != null
						&& client.options.getCameraType() != perspectiveBeforeGun) {
					client.options.setCameraType(perspectiveBeforeGun);
				}
			} finally {
				restoringPerspective = false;
			}
			GunCamera.resetVanillaState();
			surfAvailable = false;
			perspectiveBeforeGun = null;
		}
	}

	/**
	 * 走 {@link ShoulderSurfBridge}（里面才会 import ShoulderSurfing 的 API）：
	 * 没装那个 mod 时这里会抛 NoClassDefFoundError，被吞掉 → 返回 false，退回原版第三人称。
	 */
	private static boolean applyShoulderSurf(boolean enter) {
		if (!net.minecraftforge.fml.ModList.get().isLoaded("shouldersurfing")) {
			return false;
		}
		try {
			if (enter) {
				return ShoulderSurfBridge.goOverShoulder();
			}
			ShoulderSurfBridge.leaveOverShoulder();
			return false;
		} catch (Throwable t) {
			return false;
		}
	}

	private static boolean isNeoForgeRuntime() {
		try {
			Class.forName("net.neoforged.fml.ModList", false,
					TkGunClient.class.getClassLoader());
			return true;
		} catch (ClassNotFoundException ignored) {
			return false;
		}
	}

	private static void tickArmorStationExtendedUse(Minecraft client) {
		boolean below = client.screen == null
				&& client.player != null
				&& client.options.keyUse.isDown();
		if (below && !armorStationUseDown
				&& client.hitResult
						instanceof BlockHitResult hit
				&& client.level != null
				&& client.level.getBlockState(hit.getBlockPos())
						.is(com.mechaniciancombat.TkGunServer
								.ARMOR_DRESSING_STATION)) {
			Vec3 center = Vec3.atCenterOf(hit.getBlockPos());
			Vec3 offset = hit.getLocation().subtract(center);
			boolean outsideVanillaBlockCheck =
					Math.abs(offset.x) >= 1.0000001D
					|| Math.abs(offset.y) >= 1.0000001D
					|| Math.abs(offset.z) >= 1.0000001D;
			if (outsideVanillaBlockCheck) {
				ClientNetwork.send(
						new com.mechaniciancombat.net.ArmorDressingInteractPayload(
								hit.getBlockPos(), 0));
			}
		}
		armorStationUseDown = below;
	}

	private static boolean handleMountedStationInput(Minecraft client) {
		BlockPos stationPos = ArmorDressingClientState.mountedStationPos(
				client.player == null ? -1 : client.player.getId());
		if (stationPos == null) {
			armorStationSneakDown = false;
			armorStationHelmetDown = false;
			armorStationInventoryUiDown = false;
			return false;
		}
		boolean sneak = client.options.keyShift.isDown();
		if (sneak && !armorStationSneakDown) {
			ClientNetwork.send(
					new com.mechaniciancombat.net.ArmorDressingDismountPayload());
		}
		armorStationSneakDown = sneak;

		InputConstants.Key keyInventory = bindingKey(
				client.options.keyInventory, GLFW.GLFW_KEY_E);
		boolean inventoryKeyDown = isInputDown(client, keyInventory);
		boolean gameplayScreen = client.screen == null;
		if (gameplayScreen
				&& inventoryKeyDown && !armorStationInventoryUiDown) {
			toggleMountedStationPage(client, stationPos, 0);
		}
		InputConstants.Key helmetKey = bindingKey(
				HELMET_TOGGLE_KEY, GLFW.GLFW_KEY_G);
		boolean helmetKeyDown = isInputDown(client, helmetKey);
		if (gameplayScreen && helmetKeyDown && !armorStationHelmetDown
				&& com.mechaniciancombat.item.MechanicianUndersuitItem
						.isWearingOuterSet(client.player)) {
			ClientNetwork.send(
					new com.mechaniciancombat.net.HelmetTogglePayload());
		}
		armorStationHelmetDown = helmetKeyDown;
		armorStationInventoryUiDown = inventoryKeyDown;
		return true;
	}

	public static void suppressMountedStationUiKey(int page) {
		armorStationInventoryUiDown = true;
	}

	/**
	 * Checks the raw physical inventory keybinding directly, bypassing NeoForge's
	 * IN_GAME key-conflict context that causes KeyBinding#matchesKey to return
	 * false while a handled screen is open.
	 */
	public static boolean matchesInventoryKey(Minecraft client,
			int keyCode, int scanCode) {
		if (client == null || client.options == null) {
			return keyCode == GLFW.GLFW_KEY_E;
		}
		InputConstants.Key bound = bindingKey(
				client.options.keyInventory, GLFW.GLFW_KEY_E);
		return bound.getType() == InputConstants.Type.KEYSYM
				&& bound.getValue() >= 0
				&& keyCode == bound.getValue();
	}

	private static void toggleMountedStationPage(Minecraft client,
			BlockPos stationPos, int page) {
		boolean equipmentPage = client.screen
				instanceof com.mechaniciancombat.client.screen
						.EquipmentModificationScreen;
		if (equipmentPage) {
			client.player.closeContainer();
			client.setScreen(null);
			return;
		}
		ClientNetwork.send(
				new com.mechaniciancombat.net.ArmorDressingInteractPayload(
						stationPos, 0));
	}

}

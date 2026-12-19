package com.mechaniciancombat;

import com.mojang.brigadier.CommandDispatcher;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.commands.Commands;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.network.chat.Component;

import java.util.Locale;

import com.mechaniciancombat.net.GunDemoPayload;
import com.mechaniciancombat.net.ModNetwork;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** /mechaniciancombat —— 调试/运维用：查状态、强制状态、补弹。 */
public final class TkGunCommand {
	public static void register() {
		CommandRegistrationCallback.EVENT.register((dispatcher, registry, env) -> build(dispatcher));
	}

	private static void build(CommandDispatcher<CommandSourceStack> d) {
		d.register(Commands.literal("tkgun").requires(s -> s.hasPermission(2))
				.then(Commands.literal("status")
						.then(Commands.argument("player", EntityArgument.player())
								.executes(ctx -> {
									ServerPlayer p = EntityArgument.getPlayer(ctx, "player");
									TkGunServer.PState st = TkGunServer.state(p);
									ctx.getSource().sendSuccess(() -> Component.literal(String.format(Locale.ROOT,
											"mechaniciancombat %s: state=%s 剩余=%d 弹夹=%d/%d 第%d发动画=%s 连射=%d 热=%.1f 过热=%b 队列=%d 滑铲=%d 专注=%b",
											p.getName().getString(), st.state,
											Math.max(0, st.stateUntil - p.level().getGameTime()),
											TkGunServer.activeMag(st), TkGun.magazineCapacity(p, st.deployed), st.shotIndex,
											TkGun.shotAnimation(st.shotIndex,
													TkGun.definition(p).maxShotIndex()), st.combo, st.heat,
											TkGunServer.isOverheated(p), st.shotQueue.size(), st.slideUntil,
											TkGunServer.focused(p))), false);
									return 1;
								})))
				// /mechaniciancombat focus <player> —— 进/出**专注（架枪）**状态；技能「破垒重炮·专注」就是调这个。
				// ⚠️ `over` 保留成同一个东西的别名：老 hud jar（技能还叫"强化"那版）喊的是 `mechaniciancombat over`，
				//    两边 jar 不同步时至少不会"按了没反应"。
				.then(Commands.literal("focus")
						.then(Commands.argument("player", EntityArgument.player())
								.executes(ctx -> {
									ServerPlayer p = EntityArgument.getPlayer(ctx, "player");
									boolean on = TkGunServer.startFocus(p);
									ctx.getSource().sendSuccess(() -> Component.literal(
											"mechaniciancombat: 专注 " + (on ? "开启" : "解除/被拒") + " -> "
													+ p.getName().getString()), false);
									return on ? 1 : 0;
								})
								.then(Commands.literal("off")
										.executes(ctx -> {
											ServerPlayer p = EntityArgument.getPlayer(ctx, "player");
											TkGunServer.stopFocus(p);
											ctx.getSource().sendSuccess(() -> Component.literal(
													"mechaniciancombat: 专注解除 -> " + p.getName().getString()), false);
											return 1;
										}))))
				.then(Commands.literal("over")
						.then(Commands.argument("player", EntityArgument.player())
								.executes(ctx -> {
									ServerPlayer p = EntityArgument.getPlayer(ctx, "player");
									boolean on = TkGunServer.startFocus(p);
									ctx.getSource().sendSuccess(() -> Component.literal(
											"mechaniciancombat: 专注 " + (on ? "开启" : "解除/被拒")
													+ "（over 是旧别名）-> " + p.getName().getString()), false);
									return on ? 1 : 0;
								})
								.then(Commands.literal("off")
										.executes(ctx -> {
											ServerPlayer p = EntityArgument.getPlayer(ctx, "player");
											TkGunServer.stopFocus(p);
											return 1;
										}))))
				.then(Commands.literal("state")
						.then(Commands.argument("player", EntityArgument.player())
								.then(Commands.argument("state", com.mojang.brigadier.arguments.StringArgumentType.word())
										.executes(ctx -> {
											ServerPlayer p = EntityArgument.getPlayer(ctx, "player");
											String name = com.mojang.brigadier.arguments.StringArgumentType.getString(ctx, "state");
											TkGun.State s = TkGun.State.valueOf(name.toUpperCase(Locale.ROOT));
											int ticks = switch (s) {
												case FIRE -> TkGun.definition(p).fireTicks();
												case OVERHEAT -> TkGun.OVERHEAT_ANIM_TICKS;
												case INSPECT -> TkGun.INSPECT_TICKS;
												case SLIDE -> TkGun.SLIDE_TICKS;
												case AIM_HOLD -> 600;   // 保持姿势：给足时间，等玩家动
												case ROLL -> com.mechaniciancombat.CombatRollHook.ROLL_DURATION;
												default -> 20;
											};
											TkGunServer.forceState(p, s, ticks);
											ctx.getSource().sendSuccess(() -> Component.literal(
													"mechaniciancombat: " + p.getName().getString() + " -> " + s), false);
											return 1;
										}))))
				.then(Commands.literal("fire")
						.then(Commands.argument("player", EntityArgument.player())
								.executes(ctx -> {
									ServerPlayer p = EntityArgument.getPlayer(ctx, "player");
									TkGunServer.tryFire(p, true);
									return 1;
								})))
				// /mechaniciancombat probe <player> —— 开一枪，并让服务端在**同一 tick**把弹丸位置反解成
				// "枪口相对玩家的偏移"打进日志（RCON 往返太慢，弹丸早飞走了/撞地了，测得准）。
				.then(Commands.literal("probe")
						.then(Commands.argument("player", EntityArgument.player())
								.executes(ctx -> {
									ServerPlayer p = EntityArgument.getPlayer(ctx, "player");
									TkGunServer.PROBE_NEXT_SHOT = true;
									TkGunServer.tryFire(p, true);
									return 1;
								})))
				// /mechaniciancombat slide <player> —— 直接起一次滑铲（跳过"疾跑+蹲"的输入判定），
				// 用来验收滑铲位移（服务端会打「滑铲结束：实测位移 …」到日志）
				.then(Commands.literal("slide")
						.then(Commands.argument("player", EntityArgument.player())
								.executes(ctx -> {
									ServerPlayer p = EntityArgument.getPlayer(ctx, "player");
									TkGunServer.forceSlide(p);
									ctx.getSource().sendSuccess(() -> Component.literal(
											"mechaniciancombat: 强制滑铲 -> " + p.getName().getString()), false);
									return 1;
								})))
				// /mechaniciancombat burst <player> <n> —— 一次入队 n 发，用来验收"连发排队不覆盖"
				.then(Commands.literal("burst")
						.then(Commands.argument("player", EntityArgument.player())
								.then(Commands.argument("n", com.mojang.brigadier.arguments.IntegerArgumentType.integer(1, 8))
										.executes(ctx -> {
											ServerPlayer p = EntityArgument.getPlayer(ctx, "player");
											int n = com.mojang.brigadier.arguments.IntegerArgumentType.getInteger(ctx, "n");
											int added = TkGunServer.queueShots(p, n);
											ctx.getSource().sendSuccess(() -> Component.literal(
													"mechaniciancombat: 入队 " + added + " 发 -> " + p.getName().getString()), false);
											return added;
										}))))
				// /mechaniciancombat kit <player> —— 把武器+箭塞进快捷栏 0/1（联机验证用）
				.then(Commands.literal("kit")
						.then(Commands.argument("player", EntityArgument.player())
								.executes(ctx -> {
									ServerPlayer p = EntityArgument.getPlayer(ctx, "player");
									p.getInventory().setItem(0, new ItemStack(TkGunServer.BOWGUN));
									p.getInventory().setItem(1, new ItemStack(TkGunServer.BOLT, 64));
									p.containerMenu.broadcastChanges();
									ctx.getSource().sendSuccess(() -> Component.literal(
											"mechaniciancombat: 已给 " + p.getName().getString() + " 发武器 + 64 箭"), false);
									return 1;
								})))
				.then(Commands.literal("jumpkit")
						.then(Commands.argument("player", EntityArgument.player())
								.executes(ctx -> {
									ServerPlayer p = EntityArgument.getPlayer(ctx, "player");
									ItemStack backpack =
											p.getItemBySlot(
													net.minecraft.world.entity.EquipmentSlot.HEAD);
									if (!(backpack.getItem()
											instanceof com.mechaniciancombat.item
													.MechanicianUndersuitItem)) {
										ctx.getSource().sendSuccess(() -> Component.literal(
												"mechaniciancombat: 目标未穿戴套装底衣"), false);
										return 0;
									}
									com.mechaniciancombat.item.BackpackUpgradeData.installCore(backpack);
									com.mechaniciancombat.item.BackpackUpgradeData.setLauncherType(
											backpack,
											com.mechaniciancombat.item.BackpackUpgradeData.LauncherType.JUMP_THRUSTER);
									com.mechaniciancombat.item.BackpackUpgradeData.setCoreSlot(backpack, 0);
									com.mechaniciancombat.item.BackpackUpgradeData.setLauncherSlot(backpack, 1);
									com.mechaniciancombat.item.BackpackPlatform
											.markSuitChanged(p);
									p.containerMenu.broadcastChanges();
									ctx.getSource().sendSuccess(() -> Component.literal(
											"mechaniciancombat: 已写入底衣跳跃背包 -> " + p.getName().getString()), false);
									return 1;
								})))
				.then(Commands.literal("jumpstart")
						.then(Commands.argument("player", EntityArgument.player())
								.executes(ctx -> {
									ServerPlayer p = EntityArgument.getPlayer(ctx, "player");
									p.setOnGround(true);
									p.fallDistance = 0.0F;
									TkGunServer.handleJumpBackpackInput(
											p, true, 0.0F, 0.0F, false);
									return 1;
								})))
				.then(Commands.literal("recipeeditor")
						.requires(source -> com.mechaniciancombat.LocalTestTools.enabled())
						.executes(ctx -> {
							ServerPlayer player =
									ctx.getSource().getPlayerOrException();
							com.mechaniciancombat.neoforge.NeoMenuOpening.openByte(
									player,
									com.mechaniciancombat.screen
											.RecipeEditorScreenHandler.createFactory(),
									(byte) 0);
							return 1;
						}))
				.then(Commands.literal("armoranim")
						.executes(ctx -> spawnArmorAnimation(
								ctx.getSource().getPlayerOrException(), -1.0F))
						.then(Commands.argument("time",
								com.mojang.brigadier.arguments
										.DoubleArgumentType.doubleArg(
												0.0D, 2.5D))
								.executes(ctx -> spawnArmorAnimation(
										ctx.getSource().getPlayerOrException(),
										(float) com.mojang.brigadier
												.arguments.DoubleArgumentType
												.getDouble(ctx, "time")))))
				.then(Commands.literal("armorstop")
						.executes(ctx -> stopArmorAnimations(
								ctx.getSource().getPlayerOrException())))
				// /mechaniciancombat demo <player> <on|off> —— 远程开关客户端的自动演示（自己按键跑全套动作并截图）
				.then(Commands.literal("demo")
						.then(Commands.argument("player", EntityArgument.player())
								.then(Commands.argument("on", com.mojang.brigadier.arguments.BoolArgumentType.bool())
										.executes(ctx -> {
											ServerPlayer p = EntityArgument.getPlayer(ctx, "player");
											boolean on = com.mojang.brigadier.arguments.BoolArgumentType.getBool(ctx, "on");
											ModNetwork.send(p, new GunDemoPayload(on));
											ctx.getSource().sendSuccess(() -> Component.literal(
													"mechaniciancombat: 演示 " + (on ? "开启" : "关闭") + " -> " + p.getName().getString()), false);
											return 1;
										})))));
	}

	private static int spawnArmorAnimation(
			ServerPlayer player, float displayTime) {
		var direction = player.getViewVector(1.0F);
		var horizontal = new net.minecraft.world.phys.Vec3(
				direction.x, 0.0D, direction.z);
		if (horizontal.lengthSqr() < 0.0001D) {
			horizontal = net.minecraft.world.phys.Vec3.directionFromRotation(
					0.0F, player.getYRot());
		}
		horizontal = horizontal.normalize().scale(2.0D);
		var position = player.position().add(horizontal);
		var performer =
				new com.mechaniciancombat.entity.ArmorDressingPerformerEntity(
						com.mechaniciancombat.TkGunServer
								.ARMOR_DRESSING_PERFORMER_ENTITY,
						player.serverLevel());
		performer.setPos(position.x, position.y, position.z);
		performer.setYRot(player.getYRot());
		performer.setYHeadRot(player.getYRot());
		performer.setYBodyRot(player.getYRot());
		performer.setDisplayTime(displayTime);
		performer.setAnimationName("盔甲着装");
		player.serverLevel().addFreshEntity(performer);
		return 1;
	}

	private static int stopArmorAnimations(ServerPlayer player) {
		var box = player.getBoundingBox().inflate(64.0D);
		int removed = 0;
		for (var performer : player.serverLevel()
				.getEntitiesOfClass(
						com.mechaniciancombat.entity.ArmorDressingPerformerEntity.class,
						box, entity -> true)) {
			performer.discard();
			removed++;
		}
		final int count = removed;
		player.displayClientMessage(Component.literal(
				"mechaniciancombat: removed armor performers=" + count),
				false);
		return removed;
	}

	private TkGunCommand() {
	}
}

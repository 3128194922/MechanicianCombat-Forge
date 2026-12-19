package com.mechaniciancombat;

import com.mechaniciancombat.block.ArmorDressingStationBlock;
import com.mechaniciancombat.item.BackpackLauncherRules;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.EntityAttributeCreationEvent;
import net.minecraftforge.event.entity.living.LivingAttackEvent;
import net.minecraftforge.event.entity.living.LivingDamageEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.player.AttackEntityEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraft.world.level.Level;
import net.minecraftforge.event.server.ServerStartedEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.event.server.ServerStoppingEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.common.MinecraftForge;

/** Dispatches Forge events into the upstream-compatible Fabric event holders. */
public final class ForgeEventBridge {
	private ForgeEventBridge() {
	}

	public static void install(IEventBus modBus) {
		modBus.addListener(ForgeEventBridge::registerAttributes);
		MinecraftForge.EVENT_BUS.addListener(ForgeEventBridge::serverTick);
		MinecraftForge.EVENT_BUS.addListener(ForgeEventBridge::serverStarted);
		MinecraftForge.EVENT_BUS.addListener(ForgeEventBridge::serverStopping);
		MinecraftForge.EVENT_BUS.addListener(ForgeEventBridge::serverStopped);
		MinecraftForge.EVENT_BUS.addListener(ForgeEventBridge::playerLoggedIn);
		MinecraftForge.EVENT_BUS.addListener(ForgeEventBridge::playerLoggedOut);
		MinecraftForge.EVENT_BUS.addListener(ForgeEventBridge::commands);
		MinecraftForge.EVENT_BUS.addListener(ForgeEventBridge::incomingDamage);
		MinecraftForge.EVENT_BUS.addListener(ForgeEventBridge::livingDeath);
		MinecraftForge.EVENT_BUS.addListener(ForgeEventBridge::damagePost);
		MinecraftForge.EVENT_BUS.addListener(ForgeEventBridge::attackEntity);
		MinecraftForge.EVENT_BUS.addListener(ForgeEventBridge::blockBreak);
	}

	private static void registerAttributes(EntityAttributeCreationEvent event) {
		FabricDefaultAttributeRegistry.defaults().forEach(
				(type, attributes) -> event.put(type, attributes.get()));
	}

	private static void serverTick(TickEvent.ServerTickEvent event) {
		if (event.phase != TickEvent.Phase.END) {
			return;
		}
		for (ServerTickEvents.EndTick listener :
				ServerTickEvents.END_SERVER_TICK.listeners()) {
			listener.onEndTick(event.getServer());
		}
	}

	private static void serverStarted(ServerStartedEvent event) {
		for (ServerLifecycleEvents.ServerLifecycle listener :
				ServerLifecycleEvents.SERVER_STARTED.listeners()) {
			listener.onServer(event.getServer());
		}
	}

	private static void serverStopping(ServerStoppingEvent event) {
		for (ServerLifecycleEvents.ServerLifecycle listener :
				ServerLifecycleEvents.SERVER_STOPPING.listeners()) {
			listener.onServer(event.getServer());
		}
	}

	private static void serverStopped(ServerStoppedEvent event) {
		for (ServerLifecycleEvents.ServerLifecycle listener :
				ServerLifecycleEvents.SERVER_STOPPED.listeners()) {
			listener.onServer(event.getServer());
		}
	}

	private static void playerLoggedIn(PlayerEvent.PlayerLoggedInEvent event) {
		if (!(event.getEntity() instanceof ServerPlayer player)
				|| player.getServer() == null) {
			return;
		}
		for (ServerPlayConnectionEvents.Join listener :
				ServerPlayConnectionEvents.JOIN.listeners()) {
			listener.onPlayReady(player.connection, null, player.getServer());
		}
	}

	private static void playerLoggedOut(PlayerEvent.PlayerLoggedOutEvent event) {
		if (!(event.getEntity() instanceof ServerPlayer player)
				|| player.getServer() == null) {
			return;
		}
		for (ServerPlayConnectionEvents.Disconnect listener :
				ServerPlayConnectionEvents.DISCONNECT.listeners()) {
			listener.onDisconnect(player.connection, player.getServer());
		}
	}

	private static void commands(RegisterCommandsEvent event) {
		for (CommandRegistrationCallback listener :
				CommandRegistrationCallback.EVENT.listeners()) {
			listener.register(event.getDispatcher(), event.getBuildContext(),
					event.getCommandSelection());
		}
	}

	private static void incomingDamage(LivingAttackEvent event) {
		for (ServerLivingEntityEvents.AllowDamage listener :
				ServerLivingEntityEvents.ALLOW_DAMAGE.listeners()) {
			if (!listener.allowDamage(event.getEntity(), event.getSource(),
					event.getAmount())) {
				event.setCanceled(true);
				return;
			}
		}
	}

	private static void livingDeath(LivingDeathEvent event) {
		for (ServerLivingEntityEvents.AllowDeath listener :
				ServerLivingEntityEvents.ALLOW_DEATH.listeners()) {
			if (!listener.allowDeath(event.getEntity(), event.getSource(),
					Float.MAX_VALUE)) {
				event.setCanceled(true);
				return;
			}
		}
		for (ServerLivingEntityEvents.AfterDeath listener :
				ServerLivingEntityEvents.AFTER_DEATH.listeners()) {
			listener.afterDeath(event.getEntity(), event.getSource());
		}
	}

	private static void damagePost(LivingDamageEvent event) {
		for (ServerLivingEntityEvents.AfterDamage listener :
				ServerLivingEntityEvents.AFTER_DAMAGE.listeners()) {
			listener.afterDamage(event.getEntity(), event.getSource(),
					event.getAmount(), event.getAmount(), false);
		}
	}

	private static void attackEntity(AttackEntityEvent event) {
		Player player = event.getEntity();
		if (player == null) {
			return;
		}
		for (AttackEntityCallback listener :
				AttackEntityCallback.EVENT.listeners()) {
			InteractionResult result = listener.interact(player,
					player.level(), InteractionHand.MAIN_HAND, event.getTarget(),
					null);
			if (result != InteractionResult.PASS) {
				event.setCanceled(true);
				return;
			}
		}
	}

	private static void blockBreak(BlockEvent.BreakEvent event) {
		if (!(event.getLevel() instanceof Level level)) {
			return;
		}
		for (PlayerBlockBreakEvents.Before listener :
				PlayerBlockBreakEvents.BEFORE.listeners()) {
			if (!listener.beforeBlockBreak(level,
					event.getPlayer(), event.getPos(), event.getState(),
					level.getBlockEntity(event.getPos()))) {
				event.setCanceled(true);
				return;
			}
		}
	}
}

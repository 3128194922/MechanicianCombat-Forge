package com.mechaniciancombat.client;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.particle.v1.ParticleFactoryRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.BlockEntityRendererRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
import net.minecraftforge.client.event.RegisterParticleProvidersEvent;
import net.minecraftforge.client.event.RenderGuiEvent;
import net.minecraftforge.client.event.RenderGuiOverlayEvent;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;

import java.util.Set;

/** Wires upstream client registration hooks to Forge 1.20.1 client events. */
public final class ForgeClientBootstrap {
	private static final Set<net.minecraft.resources.ResourceLocation> SUPPRESSED_OVERLAYS =
			Set.of(net.minecraftforge.client.gui.overlay.VanillaGuiOverlay.HOTBAR.id(),
					net.minecraftforge.client.gui.overlay.VanillaGuiOverlay.EXPERIENCE_BAR.id(),
					net.minecraftforge.client.gui.overlay.VanillaGuiOverlay.PLAYER_HEALTH.id(),
					net.minecraftforge.client.gui.overlay.VanillaGuiOverlay.ARMOR_LEVEL.id(),
					net.minecraftforge.client.gui.overlay.VanillaGuiOverlay.FOOD_LEVEL.id(),
					net.minecraftforge.client.gui.overlay.VanillaGuiOverlay.AIR_LEVEL.id(),
					net.minecraftforge.client.gui.overlay.VanillaGuiOverlay.MOUNT_HEALTH.id(),
					net.minecraftforge.client.gui.overlay.VanillaGuiOverlay.JUMP_BAR.id(),
					net.minecraftforge.client.gui.overlay.VanillaGuiOverlay.POTION_ICONS.id());

	private ForgeClientBootstrap() {
	}

	public static void install() {
		IEventBus modBus = FMLJavaModLoadingContext.get().getModEventBus();
		modBus.addListener(ForgeClientBootstrap::clientSetup);
		modBus.addListener(ForgeClientBootstrap::registerKeyMappings);
		modBus.addListener(ForgeClientBootstrap::registerParticleProviders);
		modBus.addListener(ForgeClientBootstrap::registerRenderers);
		modBus.addListener(ForgeClientBootstrap::addLayers);
		MinecraftForge.EVENT_BUS.addListener(ForgeClientBootstrap::clientTick);
		MinecraftForge.EVENT_BUS.addListener(ForgeClientBootstrap::renderHud);
		MinecraftForge.EVENT_BUS.addListener(ForgeClientBootstrap::suppressVanillaHud);
		MinecraftForge.EVENT_BUS.addListener(ForgeClientBootstrap::renderLevel);
	}

	private static void clientSetup(FMLClientSetupEvent event) {
		event.enqueueWork(() -> new TkGunClient().onInitializeClient());
	}

	private static void registerKeyMappings(RegisterKeyMappingsEvent event) {
		// Force TkGunClient's static initializer before registering key mappings.
		KeyMapping ignored = TkGunClient.BACKPACK_ACTION_KEY;
		ignored = TkGunClient.HELMET_TOGGLE_KEY;
		ignored = TkGunClient.AMMO_RING_KEY;
		KeyBindingHelper.KEY_BINDINGS.forEach(event::register);
	}

	@SuppressWarnings({"rawtypes", "unchecked"})
	private static void registerParticleProviders(RegisterParticleProvidersEvent event) {
		TkGunClient.registerParticleFactories();
		int registered = 0;
		for (var entry : ParticleFactoryRegistry.getInstance().factories().entrySet()) {
			ParticleFactoryRegistry.PendingParticleFactory factory = entry.getValue();
			event.registerSpriteSet(entry.getKey(), sprites -> factory.create(sprites));
			registered++;
		}
		event.registerSpriteSet(
				com.mechaniciancombat.TkGunParticles.KILL_SPARK,
				EnergyParticle.KillSparkFactory::new);
		registered++;
		event.registerSpriteSet(
				com.mechaniciancombat.TkGunParticles.MORTAR_AIRBURST,
				EnergyParticle.MortarAirburstFactory::new);
		registered++;
		event.registerSpriteSet(
				com.mechaniciancombat.TkGunParticles
						.KINETIC_SWORD_EX3_DUST_PILLAR,
				KineticSwordDustPillarParticle.Factory::new);
		registered++;
		com.mechaniciancombat.TkGun.LOGGER.info(
				"[mechaniciancombat] Forge particle factories registered: {}", registered);
	}

	@SuppressWarnings({"rawtypes", "unchecked"})
	private static void registerRenderers(EntityRenderersEvent.RegisterRenderers event) {
		TkGunClient.registerRendererRegistries();
		int entityRenderers = 0;
		int blockEntityRenderers = 0;
		for (var entry : EntityRendererRegistry.RENDERERS.entrySet()) {
			event.registerEntityRenderer((EntityType) entry.getKey(),
					(EntityRendererProvider) entry.getValue());
			entityRenderers++;
		}
		for (var entry : BlockEntityRendererRegistry.RENDERERS.entrySet()) {
			event.registerBlockEntityRenderer((BlockEntityType) entry.getKey(),
					(BlockEntityRendererProvider) entry.getValue());
			blockEntityRenderers++;
		}
		com.mechaniciancombat.TkGun.LOGGER.info(
				"[mechaniciancombat] Forge renderers registered: entities={} blockEntities={}",
				entityRenderers, blockEntityRenderers);
	}

	private static void addLayers(EntityRenderersEvent.AddLayers event) {
		for (String skin : event.getSkins()) {
			PlayerRenderer renderer = event.getSkin(skin);
			if (renderer == null) {
				continue;
			}
			renderer.addLayer(new MechanicianArmorRenderLayer(renderer));
			renderer.addLayer(new FortressBackFeatureRenderer(renderer));
			renderer.addLayer(new CombatBackpackFeatureRenderer(renderer));
		}
	}

	private static void clientTick(TickEvent.ClientTickEvent event) {
		if (event.phase != TickEvent.Phase.END) {
			return;
		}
		Minecraft client = Minecraft.getInstance();
		for (ClientTickEvents.EndTick listener :
				ClientTickEvents.END_CLIENT_TICK.listeners()) {
			listener.onEndTick(client);
		}
	}

	private static void renderHud(RenderGuiEvent.Post event) {
		HudRenderCallback.RenderTickCounter tick =
				new HudRenderCallback.RenderTickCounter(event.getPartialTick());
		for (HudRenderCallback.HudRender listener :
				HudRenderCallback.EVENT.listeners()) {
			listener.onHudRender(event.getGuiGraphics(), tick);
		}
		Minecraft client = Minecraft.getInstance();
		if (client.screen == null) {
			HelmetScreenCoverAnimation.render(event.getGuiGraphics(),
					event.getPartialTick());
		}
	}

	private static void suppressVanillaHud(RenderGuiOverlayEvent.Pre event) {
		if (ArmorIntegratedHud.shouldSuppressVanillaHud()
				&& SUPPRESSED_OVERLAYS.contains(event.getOverlay().id())) {
			event.setCanceled(true);
		}
	}

	private static void renderLevel(RenderLevelStageEvent event) {
		com.mechaniciancombat.client.WorldRenderEvents.onRenderLevelStage(event);
	}
}

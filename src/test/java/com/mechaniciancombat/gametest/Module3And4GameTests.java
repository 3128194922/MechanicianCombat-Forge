package com.mechaniciancombat.gametest;

import com.mojang.authlib.GameProfile;
import com.mechaniciancombat.TkGunServer;
import com.mechaniciancombat.item.ArmorPartItem;
import com.mechaniciancombat.item.ArmorUpgradeData;
import com.mechaniciancombat.net.SoulChainPayload;
import com.mechaniciancombat.registry.ModRegistries;
import com.mechaniciancombat.screen.ArmorModificationTableScreenHandler;
import com.mechaniciancombat.screen.RecipeEditorScreenHandler;
import io.netty.buffer.Unpooled;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.common.util.FakePlayerFactory;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.util.List;
import java.util.UUID;

/** 模块 3/4 的运行时契约：动能剑连段、护甲台写入、配方菜单、锁链包。 */
@GameTestHolder("tkgun")
@PrefixGameTestTemplate(false)
public final class Module3And4GameTests {
	private static FakePlayer player(GameTestHelper helper, String name) {
		return FakePlayerFactory.get(helper.getLevel(),
				new GameProfile(UUID.randomUUID(), name));
	}

	@GameTest(template = "empty", timeoutTicks = 40)
	public static void kineticSwordStartsAndChains(GameTestHelper helper) throws Exception {
		FakePlayer player = player(helper, "kinetic_sword_chain");
		player.setItemInHand(InteractionHand.MAIN_HAND,
				new ItemStack(ModRegistries.KINETIC_SWORD.get()));
		player.setOnGround(true);
		var melee = TkGunServer.class.getDeclaredMethod("handleMeleeInput",
				net.minecraft.server.level.ServerPlayer.class, boolean.class,
				boolean.class, boolean.class, double.class, double.class,
				double.class);
		melee.setAccessible(true);
		melee.invoke(null, player, true, false, false, 0.0D, 0.0D, 0.0D);
		var state = TkGunServer.state(player);
		helper.assertTrue(state.state == com.mechaniciancombat.TkGun.State.MELEE
						&& state.kineticSwordAttack && state.shotIndex == 1,
				"kinetic sword left click must start ATK_1");

		var tickMelee = TkGunServer.class.getDeclaredMethod("tickMelee",
				net.minecraft.server.level.ServerPlayer.class, TkGunServer.PState.class, long.class);
		tickMelee.setAccessible(true);
		long now = helper.getLevel().getGameTime();
		state.stateStarted = now - 20L;
		state.meleeInputHeld = true;
		tickMelee.invoke(null, player, state, now);
		helper.assertTrue(state.meleeCombo == 2 && state.kineticSwordAttack,
				"holding attack must chain ATK_1 -> ATK_2");
		helper.succeed();
	}

	@GameTest(template = "empty", timeoutTicks = 40)
	public static void armorTableWritesAndRemovesModules(GameTestHelper helper) throws Exception {
		FakePlayer player = player(helper, "armor_table_install");
		ItemStack chest = new ItemStack(ModRegistries.MECHANICIAN_CHESTPLATE.get());
		GameTestFixtures.equip(player, EquipmentSlot.CHEST, chest);
		ArmorModificationTableScreenHandler menu =
				new ArmorModificationTableScreenHandler(0, player.getInventory(), BlockPos.ZERO);
		var sync = ArmorModificationTableScreenHandler.class
				.getDeclaredMethod("syncTableState");
		sync.setAccessible(true);
		menu.getSlot(ArmorModificationTableScreenHandler.PART_SLOT_START)
				.set(new ItemStack(ModRegistries.UNDYING_TOTEM_PART.get()));
		sync.invoke(menu);
		ItemStack installed = player.getItemBySlot(EquipmentSlot.CHEST);
		helper.assertTrue(ArmorUpgradeData.hasPart(installed, ArmorPartItem.Kind.C1),
				"armor table must write the C1 module into the chestplate");

		menu.getSlot(ArmorModificationTableScreenHandler.PART_SLOT_START).set(ItemStack.EMPTY);
		sync.invoke(menu);
		ItemStack removed = player.getItemBySlot(EquipmentSlot.CHEST);
		helper.assertTrue(!ArmorUpgradeData.hasPart(removed, ArmorPartItem.Kind.C1),
				"removing the module slot must clear the chestplate module");
		helper.succeed();
	}

	@GameTest(template = "empty", timeoutTicks = 40)
	public static void backpackCuriosUnequipReturnsStoredAmmo(GameTestHelper helper) {
		var level = helper.getLevel();
		FakePlayer owner = player(helper, "curios_unequip");
		ItemStack backpack = new ItemStack(ModRegistries.COMBAT_BACKPACK.get());
		com.mechaniciancombat.item.BackpackUpgradeData.installCore(backpack);
		com.mechaniciancombat.item.BackpackUpgradeData.installLauncher(backpack);
		com.mechaniciancombat.item.BackpackUpgradeData.setLauncherType(backpack,
				com.mechaniciancombat.item.BackpackUpgradeData.LauncherType.JUMP_THRUSTER);
		com.mechaniciancombat.item.BackpackAmmoData.ensureBackpackId(backpack);
		com.mechaniciancombat.item.BackpackAmmoData.setStored(backpack,
				new ItemStack(net.minecraft.world.item.Items.FIREWORK_ROCKET, 8),
				level.registryAccess());
		helper.assertTrue(com.mechaniciancombat.item.BackpackAmmoData.stored(
						backpack, level.registryAccess()).getCount() == 8,
				"fixture backpack must store eight fireworks");

		// Curios 5.11.1: onUnequip(context, newStack, originalStack).
		owner.getInventory().setItem(0, backpack);
		((top.theillusivec4.curios.api.type.capability.ICurioItem)
				ModRegistries.COMBAT_BACKPACK.get()).onUnequip(
				new top.theillusivec4.curios.api.SlotContext(
						"back", owner, 0, false, true),
				ItemStack.EMPTY, backpack);

		int returned = 0;
		for (ItemStack stack : owner.getInventory().items) {
			if (stack.is(net.minecraft.world.item.Items.FIREWORK_ROCKET)) {
				returned += stack.getCount();
			}
		}
		boolean storedCleared = com.mechaniciancombat.item.BackpackAmmoData.stored(
				backpack, level.registryAccess()).isEmpty();
		var ledger = com.mechaniciancombat.item.BackpackAmmoReturnState.get(owner);
		int pending = ledger == null ? -1
				: ledger.entriesFor(owner.getUUID()).size();
		owner.getInventory().clearContent();
		if (ledger != null) {
			ledger.discardPlayer(owner.getUUID());
		}

		helper.assertTrue(returned == 8,
				"Curios unequip must return all stored rockets, got " + returned);
		helper.assertTrue(storedCleared,
				"returned ammo must be cleared from the unequipped backpack");
		helper.assertTrue(pending == 0,
				"return transaction must complete without pending retries");
		helper.succeed();
	}

	@GameTest(template = "empty", timeoutTicks = 40)
	public static void breakingOpenBackpackTableDoesNotDuplicateModules(
			GameTestHelper helper) {
		var level = helper.getLevel();
		FakePlayer owner = player(helper, "table_drop_no_dupe");
		var server = level.getServer();
		injectOnlinePlayer(server, owner);
		ItemStack backpack = new ItemStack(ModRegistries.COMBAT_BACKPACK.get());
		try {
			top.theillusivec4.curios.api.CuriosApi.getCuriosInventory(owner)
					.resolve().orElseThrow(() ->
							new AssertionError("FakePlayer has no Curios inventory"))
					.setEquippedCurio("back", 0, backpack);
			helper.assertTrue(!com.mechaniciancombat.block.BackpackWorkstationBinding
							.equipped(owner).isEmpty(),
					"fixture backpack must be equipped in Curios");

			net.minecraft.core.BlockPos pos = helper.absolutePos(
					new net.minecraft.core.BlockPos(4, 2, 4));
			level.setBlockAndUpdate(pos,
					ModRegistries.ARMOR_DRESSING_STATION_BLOCK.get()
							.defaultBlockState());
			var station = (com.mechaniciancombat.block.ArmorDressingStationBlockEntity)
					level.getBlockEntity(pos);
			helper.assertTrue(station != null,
					"dressing station block entity must exist");
			owner.moveTo(pos.getX() + 0.5D, pos.getY() + 1.0D,
					pos.getZ() + 0.5D, 0.0F, 0.0F);
			var menu = new com.mechaniciancombat.screen
					.BackpackModificationTableScreenHandler(
							91, owner.getInventory(), pos);

			station.backpackInventory().setItem(
					com.mechaniciancombat.block.BackpackWorkstationStorage
							.PART_SLOT_START,
					new ItemStack(ModRegistries.BACKPACK_CORE.get()));
			station.backpackInventory().setItem(
					com.mechaniciancombat.block.BackpackWorkstationStorage
							.PART_SLOT_START + 1,
					new ItemStack(ModRegistries.PORTABLE_LAUNCHER.get()));
			menu.slotsChanged(station.backpackInventory());

			ItemStack equipped =
					com.mechaniciancombat.block.BackpackWorkstationBinding
							.equipped(owner);
			helper.assertTrue(com.mechaniciancombat.item.BackpackUpgradeData
							.hasCore(equipped)
							&& com.mechaniciancombat.item.BackpackUpgradeData
									.hasLauncher(equipped),
					"sync must install the staged modules into the Curios backpack");
			helper.assertTrue(station.backpackForDrops(level)
							.getItem() == ModRegistries.COMBAT_BACKPACK.get()
							&& com.mechaniciancombat.item.BackpackUpgradeData
									.hasCore(station.backpackForDrops(level)),
					"drop guard must inspect the real equipped Curios backpack");

			level.setBlockAndUpdate(pos,
					net.minecraft.world.level.block.Blocks.AIR.defaultBlockState());

			helper.assertTrue(station.backpackInventory().isEmpty(),
					"breaking the station must clear its staging inventory");
			var drops = level.getEntitiesOfClass(
					net.minecraft.world.entity.item.ItemEntity.class,
					new net.minecraft.world.phys.AABB(pos).inflate(3.0D));
			long droppedCores = drops.stream()
					.map(net.minecraft.world.entity.item.ItemEntity::getItem)
					.filter(stack -> stack.is(ModRegistries.BACKPACK_CORE.get()))
					.mapToLong(ItemStack::getCount).sum();
			long droppedLaunchers = drops.stream()
					.map(net.minecraft.world.entity.item.ItemEntity::getItem)
					.filter(stack -> stack.is(ModRegistries.PORTABLE_LAUNCHER.get()))
					.mapToLong(ItemStack::getCount).sum();
			ItemStack remains =
					com.mechaniciancombat.block.BackpackWorkstationBinding
							.equipped(owner);
			helper.assertTrue(droppedCores == 0 && droppedLaunchers == 0,
					"installed modules must not drop from staging copies");
			helper.assertTrue(remains.is(ModRegistries.COMBAT_BACKPACK.get())
							&& remains.getCount() == 1
							&& com.mechaniciancombat.item.BackpackUpgradeData
									.hasCore(remains)
							&& com.mechaniciancombat.item.BackpackUpgradeData
									.hasLauncher(remains),
					"single Curios backpack must remain the only module owner");
		} finally {
			removeOnlinePlayer(server, owner);
		}
		helper.succeed();
	}

	@SuppressWarnings("unchecked")
	private static void injectOnlinePlayer(
			net.minecraft.server.MinecraftServer server, FakePlayer player) {
		try {
			var playerList = server.getPlayerList();
			var playersField = net.minecraft.server.players.PlayerList.class
					.getDeclaredField("players");
			playersField.setAccessible(true);
			((List<ServerPlayer>) playersField.get(playerList)).add(player);
			var byUuidField = net.minecraft.server.players.PlayerList.class
					.getDeclaredField("playersByUUID");
			byUuidField.setAccessible(true);
			((java.util.Map<UUID, ServerPlayer>) byUuidField.get(playerList))
					.put(player.getUUID(), player);
		} catch (ReflectiveOperationException error) {
			throw new AssertionError("cannot inject GameTest player", error);
		}
	}

	private static void removeOnlinePlayer(
			net.minecraft.server.MinecraftServer server, FakePlayer player) {
		var playerList = server.getPlayerList();
		try {
			var playersField = net.minecraft.server.players.PlayerList.class
					.getDeclaredField("players");
			playersField.setAccessible(true);
			((List<?>) playersField.get(playerList)).remove(player);
			var byUuidField = net.minecraft.server.players.PlayerList.class
					.getDeclaredField("playersByUUID");
			byUuidField.setAccessible(true);
			((java.util.Map<?, ?>) byUuidField.get(playerList))
					.remove(player.getUUID());
		} catch (ReflectiveOperationException error) {
			throw new AssertionError("cannot remove GameTest player", error);
		}
	}

	@GameTest(template = "empty", timeoutTicks = 20)
	public static void recipeEditorMenuBuilds(GameTestHelper helper) {
		FakePlayer player = player(helper, "recipe_editor_menu");
		RecipeEditorScreenHandler menu =
				new RecipeEditorScreenHandler(0, player.getInventory());
		helper.assertTrue(RecipeEditorScreenHandler.TYPE != null,
				"recipe editor menu type must be registered");
		helper.assertTrue(menu.slots.size() == 15 + 36,
				"recipe editor must expose 15 editor slots plus player inventory");
		helper.succeed();
	}

	@GameTest(template = "empty", timeoutTicks = 20)
	public static void soulChainPayloadRoundTrips(GameTestHelper helper) {
		SoulChainPayload payload = new SoulChainPayload(List.of(
				new SoulChainPayload.ChainNode(1, 0.5D, 64.0D, 0.5D),
				new SoulChainPayload.ChainNode(2, 1.5D, 64.0D, 1.5D)), 30);
		FriendlyByteBuf buffer = new FriendlyByteBuf(Unpooled.buffer());
		SoulChainPayload.CODEC.encoder().accept(payload, buffer);
		SoulChainPayload decoded = SoulChainPayload.CODEC.decoder().apply(buffer);
		helper.assertTrue(decoded.nodes().size() == 2
						&& decoded.nodes().get(0).entityId() == 1
						&& decoded.nodes().get(1).entityId() == 2
						&& decoded.durationTicks() == 30,
				"soul chain payload must round-trip nodes and duration");
		helper.succeed();
	}

	@GameTest(template = "empty", timeoutTicks = 20)
	public static void helmetToggleExpandsAndFolds(GameTestHelper helper) {
		FakePlayer player = player(helper, "helmet_toggle");
		GameTestFixtures.equipFullSuit(player,
				ModRegistries.MECHANICIAN_UNDERSUIT.get());
		helper.assertTrue(com.mechaniciancombat.item.MechanicianUndersuitItem
				.isWearingFullSet(player), "full suit must be detected");

		toggleHelmet(player);
		ItemStack chest = player.getItemBySlot(EquipmentSlot.CHEST);
		helper.assertTrue(!ArmorUpgradeData.helmetExpanded(chest),
				"first toggle from the authored closed pose must fold the visor");
		helper.assertTrue(ArmorUpgradeData.helmetTransitionDuration(chest)
						== ArmorUpgradeData.HELMET_EXPAND_TICKS,
				"expand transition must use the authored duration");

		// Immediate second press is discarded while the authored clip is active.
		toggleHelmet(player);
		helper.assertTrue(!ArmorUpgradeData.helmetExpanded(chest),
				"toggle during transition must be ignored");

		long expired = helper.getLevel().getGameTime()
				- ArmorUpgradeData.HELMET_EXPAND_TICKS - 1L;
		ArmorUpgradeData.beginHelmetTransition(chest, true, expired);
		toggleHelmet(player);
		helper.assertTrue(!ArmorUpgradeData.helmetExpanded(chest),
				"toggle after the transition must fold the helmet");
		helper.succeed();
	}

	@GameTest(template = "empty", timeoutTicks = 40)
	public static void armorTableInstallsT1OnLeggings(GameTestHelper helper) throws Exception {
		FakePlayer player = player(helper, "armor_table_t1");
		GameTestFixtures.equip(player, EquipmentSlot.LEGS,
				new ItemStack(ModRegistries.MECHANICIAN_LEGGINGS.get()));
		ArmorModificationTableScreenHandler menu =
				new ArmorModificationTableScreenHandler(0, player.getInventory(), BlockPos.ZERO);
		var sync = ArmorModificationTableScreenHandler.class.getDeclaredMethod("syncTableState");
		sync.setAccessible(true);
		int t1Slot = ArmorModificationTableScreenHandler.PART_SLOT_START
				+ ArmorPartItem.Kind.T1.ordinal();
		menu.getSlot(t1Slot).set(new ItemStack(ModRegistries.SOUL_ANCHOR_PART.get()));
		sync.invoke(menu);
		ItemStack installed = player.getItemBySlot(EquipmentSlot.LEGS);
		helper.assertTrue(ArmorUpgradeData.hasPart(installed, ArmorPartItem.Kind.T1),
				"armor table must write the T1 module into the leggings");
		helper.succeed();
	}

	@GameTest(template = "empty", timeoutTicks = 20)
	public static void backpackModuleSlotFollowsLauncher(GameTestHelper helper) {
		FakePlayer player = player(helper, "backpack_module_slot");
		com.mechaniciancombat.screen.BackpackModificationTableScreenHandler menu =
				new com.mechaniciancombat.screen.BackpackModificationTableScreenHandler(
						0, player.getInventory(), BlockPos.ZERO);
		int coreSlot = com.mechaniciancombat.screen.BackpackModificationTableScreenHandler
				.FIRST_PART_SLOT_INDEX
				+ com.mechaniciancombat.screen.BackpackModificationTableScreenHandler.CORE_PART_SLOT;
		int launcherSlot = com.mechaniciancombat.screen.BackpackModificationTableScreenHandler
				.FIRST_PART_SLOT_INDEX
				+ com.mechaniciancombat.screen.BackpackModificationTableScreenHandler.LAUNCHER_PART_SLOT;
		int moduleSlot = com.mechaniciancombat.screen.BackpackModificationTableScreenHandler
				.FIRST_PART_SLOT_INDEX
				+ com.mechaniciancombat.screen.BackpackModificationTableScreenHandler.GOLEM_CAPSULE_PART_SLOT;
		helper.assertTrue(menu.getSlot(coreSlot).mayPlace(
						new ItemStack(ModRegistries.BACKPACK_CORE.get())),
				"r1614 backpack table must accept the core component");
		helper.assertTrue(!menu.getSlot(launcherSlot).mayPlace(
						new ItemStack(ModRegistries.SUMMON_ANTENNA.get())),
				"launchers are unlocked via the suit skill tree, not table items");
		helper.assertTrue(!menu.getSlot(moduleSlot).mayPlace(
						new ItemStack(ModRegistries.GOLEM_DISPATCH_CAPSULE.get())),
				"retired capsule module items must not be installable");
		helper.assertTrue(!menu.getSlot(moduleSlot).mayPlace(
						new ItemStack(ModRegistries.MISSILE_BOX.get())),
				"retired missile module items must not be installable");
		helper.succeed();
	}

	@GameTest(template = "empty", timeoutTicks = 40)
	public static void backpackTableInstallsCoreLauncherAndModule(GameTestHelper helper) throws Exception {
		FakePlayer player = player(helper, "backpack_suit_data");
		ItemStack heraldSuit = new ItemStack(ModRegistries.HERALD_UNDERSUIT.get());
		com.mechaniciancombat.item.BackpackUpgradeData.installCore(heraldSuit);
		com.mechaniciancombat.item.BackpackUpgradeData.setLauncherType(heraldSuit,
				com.mechaniciancombat.item.BackpackUpgradeData.LauncherType.SUMMON_ANTENNA);
		com.mechaniciancombat.item.BackpackUpgradeData.setGolemCapsule(heraldSuit, true);
		GameTestFixtures.equipFullSuit(player, heraldSuit);
		ItemStack active = com.mechaniciancombat.item.BackpackPlatform.stack(player);
		helper.assertTrue(com.mechaniciancombat.item.BackpackUpgradeData.canUseLauncher(active)
						&& com.mechaniciancombat.item.BackpackUpgradeData.launcherType(active)
						== com.mechaniciancombat.item.BackpackUpgradeData.LauncherType.SUMMON_ANTENNA,
				"suit data must unlock the Herald summon antenna launcher");
		helper.assertTrue(com.mechaniciancombat.item.BackpackUpgradeData.canSummonGolems(active),
				"Herald antenna plus golem capsule must enable golem summoning");

		ItemStack striderSuit = new ItemStack(ModRegistries.STRIDER_UNDERSUIT.get());
		com.mechaniciancombat.item.BackpackUpgradeData.installCore(striderSuit);
		com.mechaniciancombat.item.BackpackUpgradeData.setLauncherType(striderSuit,
				com.mechaniciancombat.item.BackpackUpgradeData.LauncherType.JUMP_THRUSTER);
		com.mechaniciancombat.item.BackpackUpgradeData.setMissileBox(striderSuit, true);
		GameTestFixtures.equipFullSuit(player, striderSuit);
		ItemStack striderActive = com.mechaniciancombat.item.BackpackPlatform.stack(player);
		helper.assertTrue(com.mechaniciancombat.item.BackpackUpgradeData.canUseLauncher(striderActive)
						&& com.mechaniciancombat.item.BackpackUpgradeData.launcherType(striderActive)
						== com.mechaniciancombat.item.BackpackUpgradeData.LauncherType.JUMP_THRUSTER,
				"Strider suit data must unlock the jump thruster launcher");
		helper.assertTrue(com.mechaniciancombat.item.BackpackUpgradeData.hasMissileBox(striderActive),
				"missile box state must persist on the suit controller");
		helper.succeed();
	}

	@GameTest(template = "empty", timeoutTicks = 60)
	public static void soulChainLinkTransfersDamageWhileActive(GameTestHelper helper) {
		FakePlayer player = player(helper, "soul_chain_link");
		player.setOnGround(true);
		GameTestFixtures.equipFullSuit(player,
				ModRegistries.BINDER_UNDERSUIT.get());
		ArmorUpgradeData.setSuitStoredPart(player, ArmorPartItem.Kind.C3,
				new ItemStack(ModRegistries.SOUL_CHAIN.get()));

		net.minecraft.world.entity.monster.Zombie first =
				net.minecraft.world.entity.EntityType.ZOMBIE.create(helper.getLevel());
		net.minecraft.world.entity.monster.Zombie second =
				net.minecraft.world.entity.EntityType.ZOMBIE.create(helper.getLevel());
		helper.assertTrue(first != null && second != null, "zombies must be creatable");
		first.moveTo(player.getX() + 1.0D, player.getY(), player.getZ());
		second.moveTo(player.getX() + 2.0D, player.getY(), player.getZ());
		first.setNoAi(true);
		second.setNoAi(true);
		first.setHealth(20.0F);
		second.setHealth(20.0F);
		helper.getLevel().addFreshEntity(first);
		helper.getLevel().addFreshEntity(second);
		com.mechaniciancombat.SoulAnchorMarks.mark(first, player);

		first.invulnerableTime = 0;
		second.invulnerableTime = 0;
		first.hurt(player.damageSources().playerAttack(player), 10.0F);
		helper.assertTrue(second.getHealth() < 20.0F,
				"starting chain hit must transfer damage to the linked target");

		float firstHealth = first.getHealth();
		com.mechaniciancombat.SoulAnchorMarks.mark(second, player);
		first.invulnerableTime = 0;
		second.invulnerableTime = 0;
		second.hurt(player.damageSources().playerAttack(player), 4.0F);
		helper.assertTrue(first.getHealth() < firstHealth,
				"marked linked target damage must transfer back while C3 is installed");
		helper.assertTrue(reflectedInt(com.mechaniciancombat.SoulChainAbility.class,
						"SOUL_BIND_DURATION_TICKS") == 60,
				"r1614 soul bind must last 3 seconds");
		helper.succeed();
	}

	@GameTest(template = "empty", timeoutTicks = 20)
	public static void recipeEditorBuildsAuthoredJson(GameTestHelper helper) throws Exception {
		FakePlayer player = player(helper, "recipe_json");
		RecipeEditorScreenHandler menu = new RecipeEditorScreenHandler(0, player.getInventory());
		menu.getSlot(0).set(new ItemStack(net.minecraft.world.item.Items.OAK_PLANKS));
		menu.getSlot(RecipeEditorScreenHandler.CRAFTING_RESULT_SLOT)
				.set(new ItemStack(net.minecraft.world.item.Items.STICK));
		var build = RecipeEditorScreenHandler.class.getDeclaredMethod("buildRecipe",
				int.class, boolean.class, float.class, int.class);
		build.setAccessible(true);
		var shaped = (com.google.gson.JsonObject) build.invoke(menu, 0, true, 0.1F, 200);
		helper.assertTrue(shaped != null
						&& "minecraft:crafting_shaped".equals(shaped.get("type").getAsString())
						&& shaped.has("pattern") && shaped.has("key"),
				"shaped crafting page must build pattern/key JSON");

		menu.getSlot(RecipeEditorScreenHandler.FURNACE_INPUT_SLOT)
				.set(new ItemStack(net.minecraft.world.item.Items.RAW_IRON));
		menu.getSlot(RecipeEditorScreenHandler.FURNACE_RESULT_SLOT)
				.set(new ItemStack(net.minecraft.world.item.Items.IRON_INGOT));
		var furnace = (com.google.gson.JsonObject) build.invoke(menu, 1, false, 0.7F, 120);
		helper.assertTrue(furnace != null
						&& "minecraft:smelting".equals(furnace.get("type").getAsString())
						&& furnace.get("cookingtime").getAsInt() == 120,
				"furnace page must build smelting JSON with cooking time");
		helper.succeed();
	}

	@GameTest(template = "empty", timeoutTicks = 20)
	public static void soulAnchorRequiresC3AndT1(GameTestHelper helper) {
		FakePlayer player = player(helper, "soul_anchor_gate");
		player.setOnGround(true);
		GameTestFixtures.equipFullSuit(player,
				ModRegistries.BINDER_UNDERSUIT.get());
		helper.assertTrue(!com.mechaniciancombat.SoulAnchorSkillService.isAvailable(player),
				"soul anchor must be locked without C3/T1 modules");
		ArmorUpgradeData.setSuitStoredPart(player, ArmorPartItem.Kind.C3,
				new ItemStack(ModRegistries.SOUL_CHAIN.get()));
		ArmorUpgradeData.setSuitStoredPart(player, ArmorPartItem.Kind.T1,
				new ItemStack(ModRegistries.SOUL_ANCHOR_PART.get()));
		helper.assertTrue(com.mechaniciancombat.SoulAnchorSkillService.isAvailable(player),
				"soul anchor must unlock with C3 + T1 installed");
		helper.succeed();
	}

	/** 配方写盘 + 数据包热重载：文件落盘、pack.mcmeta 生成、数据包被启用。 */
	@GameTest(template = "empty", timeoutTicks = 200)
	public static void recipeEditorWritesAndReloadsDatapack(GameTestHelper helper) throws Exception {
		var server = helper.getLevel().getServer();
		FakePlayer player = player(helper, "recipe_editor_write");
		server.getPlayerList().getOps().add(
				new net.minecraft.server.players.ServerOpListEntry(
						player.getGameProfile(), 4, false));
		RecipeEditorScreenHandler menu =
				new RecipeEditorScreenHandler(0, player.getInventory());
		player.containerMenu = menu;
		helper.assertTrue(player.getServer() == server,
				"fake player must resolve the GameTest server");
		helper.assertTrue(player.hasPermissions(2),
				"recipe editor test player must be opped");
		helper.assertTrue(player.containerMenu == menu,
				"recipe editor menu must be active on the test player");
		menu.getSlot(0).set(new ItemStack(
				net.minecraft.world.item.Items.OAK_PLANKS));
		menu.getSlot(RecipeEditorScreenHandler.CRAFTING_RESULT_SLOT)
				.set(new ItemStack(net.minecraft.world.item.Items.STICK));
		String recipeId = "gametest_" + UUID.randomUUID().toString().substring(0, 8);
		menu.handleAction(player,
				new com.mechaniciancombat.net.RecipeEditorActionPayload(
						com.mechaniciancombat.net.RecipeEditorActionPayload.ACTION_SAVE,
						RecipeEditorScreenHandler.PAGE_CRAFTING, false,
						recipeId, 0.0F, 200));

		java.nio.file.Path root = server.getWorldPath(
				net.minecraft.world.level.storage.LevelResource.DATAPACK_DIR)
				.resolve("mechaniciancombat_live");
		java.nio.file.Path file = root.resolve("data").resolve("tkgun_custom")
				.resolve("recipes").resolve(recipeId + ".json");
		helper.assertTrue(java.nio.file.Files.isRegularFile(file),
				"recipe json must be written to the 1.20.1 recipes directory");
		String saved = java.nio.file.Files.readString(file,
				java.nio.charset.StandardCharsets.UTF_8);
		com.google.gson.JsonObject json =
				com.google.gson.JsonParser.parseString(saved).getAsJsonObject();
		helper.assertTrue("minecraft:crafting_shapeless".equals(
						json.get("type").getAsString()),
				"saved recipe must use the selected crafting page type");
		helper.assertTrue(java.nio.file.Files.isRegularFile(root.resolve("pack.mcmeta")),
				"datapack metadata must exist");
		helper.assertTrue(server.getPackRepository().getSelectedIds()
						.contains("file/mechaniciancombat_live"),
				"live datapack must be enabled");

		awaitLoadedRecipe(helper, server,
				new net.minecraft.resources.ResourceLocation(
						"tkgun_custom", recipeId),
				file, player, 30);
	}

	private static void awaitLoadedRecipe(GameTestHelper helper,
			net.minecraft.server.MinecraftServer server,
			net.minecraft.resources.ResourceLocation recipeId,
			java.nio.file.Path file, FakePlayer player, int attempts) {
		var recipe = server.getRecipeManager().byKey(recipeId);
		if (recipe.isPresent()) {
			boolean correctResult = recipe.get().getResultItem(
					server.registryAccess()).is(net.minecraft.world.item.Items.STICK);
			cleanupRecipeTest(server, file, player);
			if (!correctResult) {
				helper.fail("reloaded recipe result must match the edited output");
				return;
			}
			helper.succeed();
			return;
		}
		if (attempts <= 0) {
			cleanupRecipeTest(server, file, player);
			helper.fail("saved recipe must load into the server RecipeManager");
			return;
		}
		helper.runAfterDelay(5L, () -> awaitLoadedRecipe(
				helper, server, recipeId, file, player, attempts - 1));
	}

	private static void cleanupRecipeTest(
			net.minecraft.server.MinecraftServer server,
			java.nio.file.Path file, FakePlayer player) {
		try {
			java.nio.file.Files.deleteIfExists(file);
		} catch (java.io.IOException error) {
			throw new AssertionError("failed to clean recipe test file", error);
		}
		server.getPlayerList().deop(player.getGameProfile());
	}

	@GameTest(template = "empty", timeoutTicks = 40)
	public static void floatingTridentOrientationFollowsUpstream(
			GameTestHelper helper) {
		var level = helper.getLevel();
		FakePlayer owner = player(helper, "floating_trident_orientation");
		var trident = new net.minecraft.world.entity.projectile.ThrownTrident(
				level, owner,
				new ItemStack(net.minecraft.world.item.Items.TRIDENT));
		trident.moveTo(0.5D, 5.0D, 0.5D, 0.0F, 0.0F);
		trident.setNoGravity(true);
		trident.setNoPhysics(true);
		trident.setSilent(true);
		trident.setDeltaMovement(net.minecraft.world.phys.Vec3.ZERO);
		trident.tick();
		helper.assertTrue(Math.abs(trident.getXRot() - 90.0F) < 0.001F
						&& Math.abs(trident.xRotO - 90.0F) < 0.001F,
				"silent floating trident must stand upright with pitch 90");

		trident.setSilent(false);
		trident.setDeltaMovement(1.0D, 0.5D, 0.0D);
		trident.yRotO = -90.0F;
		trident.xRotO = -90.0F;
		trident.tick();
		var velocity = trident.getDeltaMovement();
		double horizontal = Math.sqrt(
				velocity.x * velocity.x + velocity.z * velocity.z);
		float expectedYaw = (float) (
				net.minecraft.util.Mth.atan2(velocity.x, velocity.z)
						* (180.0D / Math.PI));
		float expectedPitch = (float) (
				net.minecraft.util.Mth.atan2(velocity.y, horizontal)
						* (180.0D / Math.PI));
		helper.assertTrue(Math.abs(net.minecraft.util.Mth.wrapDegrees(
						trident.getYRot() - expectedYaw)) < 0.01F,
				"non-silent floating trident yaw must follow velocity");
		helper.assertTrue(Math.abs(trident.getXRot() - expectedPitch) < 0.01F,
				"non-silent floating trident pitch must follow velocity");
		assertOrientationLag(helper, trident);

		trident.setDeltaMovement(-1.0D, -0.5D, 0.0D);
		trident.tick();
		velocity = trident.getDeltaMovement();
		horizontal = Math.sqrt(
				velocity.x * velocity.x + velocity.z * velocity.z);
		expectedYaw = (float) (
				net.minecraft.util.Mth.atan2(velocity.x, velocity.z)
						* (180.0D / Math.PI));
		expectedPitch = (float) (
				net.minecraft.util.Mth.atan2(velocity.y, horizontal)
						* (180.0D / Math.PI));
		helper.assertTrue(Math.abs(net.minecraft.util.Mth.wrapDegrees(
						trident.getYRot() - expectedYaw)) < 0.01F,
				"reversed floating trident yaw must follow velocity");
		helper.assertTrue(Math.abs(trident.getXRot() - expectedPitch) < 0.01F,
				"reversed floating trident pitch must follow velocity");
		assertOrientationLag(helper, trident);

		var molten = new com.mechaniciancombat.entity.MoltenTridentEntity(
				ModRegistries.MOLTEN_TRIDENT_ENTITY.get(), level);
		molten.moveTo(0.5D, 5.0D, 0.5D, 0.0F, 15.0F);
		molten.xRotO = 15.0F;
		molten.setNoGravity(true);
		molten.setNoPhysics(true);
		molten.setSilent(true);
		molten.tick();
		helper.assertTrue(Math.abs(molten.getXRot() - 90.0F) > 0.01F,
				"MoltenTridentEntity must be excluded from floating orientation");
		helper.succeed();
	}

	private static void assertOrientationLag(
			GameTestHelper helper,
			net.minecraft.world.entity.projectile.ThrownTrident trident) {
		helper.assertTrue(Math.abs(net.minecraft.util.Mth.wrapDegrees(
						trident.yRotO - trident.getYRot())) <= 90.01F,
				"previous yaw must stay within the upstream 90-degree cap");
		helper.assertTrue(Math.abs(trident.xRotO - trident.getXRot()) <= 45.01F,
				"previous pitch must stay within the upstream 45-degree cap");
	}

	private static void toggleHelmet(ServerPlayer player) {
		try {
			var toggle = com.mechaniciancombat.ArmorHelmetController.class
					.getDeclaredMethod("toggle", ServerPlayer.class);
			toggle.setAccessible(true);
			toggle.invoke(null, player);
		} catch (ReflectiveOperationException error) {
			throw new AssertionError("cannot invoke ArmorHelmetController.toggle", error);
		}
	}

	private static int reflectedInt(Class<?> owner, String name) {
		try {
			var field = owner.getDeclaredField(name);
			field.setAccessible(true);
			return field.getInt(null);
		} catch (ReflectiveOperationException error) {
			throw new AssertionError("missing constant " + owner.getSimpleName() + "." + name,
					error);
		}
	}

	private Module3And4GameTests() {
	}
}

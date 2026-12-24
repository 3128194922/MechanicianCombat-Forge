package com.mechaniciancombat.gametest;

import com.google.common.collect.Multimap;
import com.mechaniciancombat.entity.MoltenGolemEntity;
import com.mechaniciancombat.entity.MoltenTridentEntity;
import com.mechaniciancombat.item.MechanicianArmorItem;
import com.mechaniciancombat.item.MechanicianUndersuitItem;
import com.mechaniciancombat.item.MoltenTridentItem;
import com.mechaniciancombat.registry.ModRegistries;
import com.mojang.authlib.GameProfile;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.players.PlayerList;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.GoalSelector;
import net.minecraft.world.entity.ai.goal.WrappedGoal;
import net.minecraft.world.entity.animal.Wolf;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.item.EnchantedBookItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.EnchantmentInstance;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.common.util.FakePlayerFactory;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.lang.reflect.Field;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** r1614 regressions for golem ownership/command and the unenchanted molten bolt. */
@GameTestHolder("tkgun")
@PrefixGameTestTemplate(false)
public final class R1614GolemAndBoltGameTests {
	@GameTest(template = "empty", timeoutTicks = 40)
	public static void golemAutoBindsNearestPlayerWithin16Blocks(GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		BlockPos center = helper.absolutePos(new BlockPos(6, 2, 6));
		FakePlayer near = player(level, "golem_auto_near");
		FakePlayer farther = player(level, "golem_auto_far");
		near.moveTo(center.getX() + 4.0D, center.getY(), center.getZ(), 0.0F, 0.0F);
		farther.moveTo(center.getX() + 12.0D, center.getY(), center.getZ(), 0.0F, 0.0F);
		addOnlinePlayer(level, near);
		addOnlinePlayer(level, farther);
		try {
			MoltenGolemEntity golem = createGolem(level, center, 0);
			golem.tick();
			helper.assertTrue(golem.isSummonedBy(near.getUUID()),
					"unowned golem must bind the nearest player within 16 blocks");
			helper.assertTrue(!golem.isSummonedBy(farther.getUUID()),
					"golem must choose the nearest player, not a farther one");
			helper.assertTrue(golem.isTamed(), "auto-bound golem must report tamed");

			BlockPos farAway = center.offset(40, 0, 0);
			MoltenGolemEntity isolated = createGolem(level, farAway, 0);
			isolated.tick();
			helper.assertTrue(isolated.getOwnerUuid() == null,
					"golem must stay unowned when no player is within 16 blocks");
		} finally {
			removeOnlinePlayer(level, near);
			removeOnlinePlayer(level, farther);
		}
		helper.succeed();
	}

	@GameTest(template = "empty", timeoutTicks = 40)
	public static void golemDefendsOwnerAgainstNonAlliedAttacker(GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		BlockPos center = helper.absolutePos(new BlockPos(6, 2, 6));
		FakePlayer owner = player(level, "golem_defend_owner");
		owner.moveTo(center.getX(), center.getY(), center.getZ(), 0.0F, 0.0F);
		addOnlinePlayer(level, owner);
		try {
			MoltenGolemEntity golem = createGolemsOwnedBy(level, center, owner);
			Zombie attacker = EntityType.ZOMBIE.create(level);
			helper.assertTrue(attacker != null, "test attacker must be creatable");
			attacker.moveTo(center.getX() + 2.0D, center.getY(), center.getZ(), 0.0F, 0.0F);
			owner.setLastHurtByMob(attacker);
			golem.tick();
			helper.assertTrue(golem.getTarget() == attacker,
					"golem must target the living entity that attacked its owner");

			Wolf pet = EntityType.WOLF.create(level);
			helper.assertTrue(pet != null, "test wolf must be creatable");
			pet.setOwnerUUID(owner.getUUID());
			owner.setLastHurtByMob(pet);
			golem.setTarget(null);
			golem.tick();
			helper.assertTrue(golem.isAlliedTo(pet), "owner's wolf must be allied");
			helper.assertTrue(golem.getTarget() == null,
					"golem must not target its owner's pet");
		} finally {
			removeOnlinePlayer(level, owner);
		}
		helper.succeed();
	}

	@GameTest(template = "empty", timeoutTicks = 40)
	public static void golemAssistsOwnerAgainstOwnerTarget(GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		BlockPos center = helper.absolutePos(new BlockPos(6, 2, 6));
		FakePlayer owner = player(level, "golem_assist_owner");
		owner.moveTo(center.getX(), center.getY(), center.getZ(), 0.0F, 0.0F);
		addOnlinePlayer(level, owner);
		try {
			MoltenGolemEntity golem = createGolemsOwnedBy(level, center, owner);
			Zombie victim = EntityType.ZOMBIE.create(level);
			helper.assertTrue(victim != null, "test victim must be creatable");
			victim.moveTo(center.getX() + 3.0D, center.getY(), center.getZ(), 0.0F, 0.0F);
			owner.setLastHurtMob(victim);
			golem.tick();
			helper.assertTrue(golem.getTarget() == victim,
					"golem must assist when its owner attacks a valid target");
			helper.assertTrue(golem.doHurtTarget(victim),
					"the assisted target must pass the golem attack gate");
		} finally {
			removeOnlinePlayer(level, owner);
		}
		helper.succeed();
	}

	@GameTest(template = "empty", timeoutTicks = 40)
	public static void golemFollowGoalUsesThirtyTwoBlockBoundary(GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		BlockPos center = helper.absolutePos(new BlockPos(6, 2, 6));
		FakePlayer owner = player(level, "golem_follow_owner");
		addOnlinePlayer(level, owner);
		try {
			MoltenGolemEntity golem = createGolemsOwnedBy(level, center, owner);
			Goal follow = followGoal(golem);
			owner.moveTo(center.getX() + 10.0D, center.getY(), center.getZ(), 0.0F, 0.0F);
			helper.assertTrue(follow.canUse(),
					"follow goal must start inside the 32 block boundary");
			owner.moveTo(center.getX() + 32.5D, center.getY(), center.getZ(), 0.0F, 0.0F);
			helper.assertTrue(!follow.canUse(),
					"follow goal must reject an owner at the 32 block boundary");
			owner.moveTo(center.getX() + 40.0D, center.getY(), center.getZ(), 0.0F, 0.0F);
			helper.assertTrue(!follow.canUse(),
					"follow goal must reject an owner beyond 32 blocks");
			owner.moveTo(center.getX() + 3.0D, center.getY(), center.getZ(), 0.0F, 0.0F);
			helper.assertTrue(!follow.canUse(),
					"follow goal must not start inside the stop distance");
		} finally {
			removeOnlinePlayer(level, owner);
		}
		helper.succeed();
	}

	@GameTest(template = "empty", timeoutTicks = 20)
	public static void moltenBoltHasR1614TridentMeleeAttributes(GameTestHelper helper) {
		MoltenTridentItem item = (MoltenTridentItem) ModRegistries.BOLT.get();
		Multimap<Attribute, AttributeModifier> mainHand =
				item.getDefaultAttributeModifiers(EquipmentSlot.MAINHAND);
		double damage = total(mainHand, Attributes.ATTACK_DAMAGE);
		double speed = total(mainHand, Attributes.ATTACK_SPEED);
		helper.assertTrue(Math.abs(damage - 9.6D) < 1.0E-4D,
				"molten bolt attack modifier must match r1614 9.6, got " + damage);
		helper.assertTrue(Math.abs(speed + 2.9D) < 1.0E-4D,
				"molten bolt attack speed modifier must be -2.9, got " + speed);
		helper.assertTrue(
				item.getDefaultAttributeModifiers(EquipmentSlot.OFFHAND).isEmpty(),
				"trident melee modifiers must apply only in the main hand");
		helper.succeed();
	}

	@GameTest(template = "empty", timeoutTicks = 20)
	public static void moltenBoltRejectsAndStripsEnchantments(GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		FakePlayer owner = player(level, "bolt_no_enchant_owner");
		MoltenTridentItem item = (MoltenTridentItem) ModRegistries.BOLT.get();
		ItemStack bolt = new ItemStack(item);
		helper.assertTrue(!item.isEnchantable(bolt),
				"r1614 molten bolt must not be enchantable");
		helper.assertTrue(item.getEnchantmentValue() == 0,
				"r1614 molten bolt enchantability must be zero");
		helper.assertTrue(!item.canApplyAtEnchantingTable(bolt, Enchantments.LOYALTY),
				"loyalty must not be offered for the molten bolt");
		helper.assertTrue(!item.canApplyAtEnchantingTable(bolt, Enchantments.SHARPNESS),
				"sharpness must not be offered for the molten bolt");
		ItemStack book = EnchantedBookItem.createForEnchantment(
				new EnchantmentInstance(Enchantments.LOYALTY, 3));
		helper.assertTrue(!item.isBookEnchantable(bolt, book),
				"loyalty books must not be accepted by an anvil");

		EnchantmentHelper.setEnchantments(
				Map.of(Enchantments.LOYALTY, 3, Enchantments.SHARPNESS, 2), bolt);
		helper.assertTrue(!EnchantmentHelper.getEnchantments(bolt).isEmpty(),
				"test fixture must start enchanted");
		item.inventoryTick(bolt, level, owner, 0, true);
		helper.assertTrue(EnchantmentHelper.getEnchantments(bolt).isEmpty(),
				"inventoryTick must continuously strip applied enchantments");

		EnchantmentHelper.setEnchantments(Map.of(Enchantments.LOYALTY, 3), bolt);
		MoltenTridentEntity projectile = new MoltenTridentEntity(
				ModRegistries.MOLTEN_TRIDENT_ENTITY.get(), level, owner, bolt);
		helper.assertTrue(EnchantmentHelper.getEnchantments(
				projectile.getWeaponItem()).isEmpty(),
				"thrown/gun-fired molten projectiles must strip enchantments");
		helper.succeed();
	}

	@GameTest(template = "empty", timeoutTicks = 20)
	public static void armorCleanupPreservesVanillaEnchantments(GameTestHelper helper) {
		ItemStack vanilla = new ItemStack(Items.DIAMOND_CHESTPLATE);
		EnchantmentHelper.setEnchantments(
				Map.of(Enchantments.ALL_DAMAGE_PROTECTION, 4, Enchantments.UNBREAKING, 3), vanilla);

		MechanicianArmorItem.stripEnchantments(vanilla);
		MechanicianUndersuitItem.stripEnchantments(vanilla);
		helper.assertTrue(
				EnchantmentHelper.getItemEnchantmentLevel(Enchantments.ALL_DAMAGE_PROTECTION, vanilla) == 4
						&& EnchantmentHelper.getItemEnchantmentLevel(Enchantments.UNBREAKING, vanilla) == 3,
				"armor cleanup helpers must not strip enchantments from vanilla armor");

		ItemStack mechanician = new ItemStack(ModRegistries.MECHANICIAN_CHESTPLATE.get());
		EnchantmentHelper.setEnchantments(Map.of(Enchantments.ALL_DAMAGE_PROTECTION, 4), mechanician);
		MechanicianArmorItem.stripEnchantments(mechanician);
		helper.assertTrue(EnchantmentHelper.getEnchantments(mechanician).isEmpty(),
				"mechanician armor must still strip its own illegal enchantments");

		ItemStack undersuit = new ItemStack(ModRegistries.MECHANICIAN_UNDERSUIT.get());
		EnchantmentHelper.setEnchantments(Map.of(Enchantments.ALL_DAMAGE_PROTECTION, 4), undersuit);
		MechanicianUndersuitItem.stripEnchantments(undersuit);
		helper.assertTrue(EnchantmentHelper.getEnchantments(undersuit).isEmpty(),
				"mechanician undersuit must still strip its own illegal enchantments");
		helper.succeed();
	}

	private static MoltenGolemEntity createGolem(ServerLevel level, BlockPos pos,
			int summonTicks) {
		MoltenGolemEntity golem = ModRegistries.MOLTEN_GOLEM.get().create(level);
		if (golem == null) {
			throw new AssertionError("molten golem type is unavailable");
		}
		golem.moveTo(pos.getX() + 0.5D, pos.getY(), pos.getZ() + 0.5D, 0.0F, 0.0F);
		CompoundTag saved = new CompoundTag();
		golem.saveWithoutId(saved);
		saved.putInt("SummonTicks", summonTicks);
		golem.load(saved);
		return golem;
	}

	private static MoltenGolemEntity createGolemsOwnedBy(ServerLevel level,
			BlockPos pos, FakePlayer owner) {
		MoltenGolemEntity golem = createGolem(level, pos, 0);
		golem.setSummoner(owner.getUUID());
		return golem;
	}

	private static Goal followGoal(MoltenGolemEntity golem) {
		try {
			Field field = Mob.class.getDeclaredField("goalSelector");
			field.setAccessible(true);
			GoalSelector selector = (GoalSelector) field.get(golem);
			for (WrappedGoal wrapped : selector.getAvailableGoals()) {
				Goal goal = wrapped.getGoal();
				if ("FollowSummonerGoal".equals(goal.getClass().getSimpleName())) {
					return goal;
				}
			}
		} catch (ReflectiveOperationException error) {
			throw new AssertionError("cannot inspect golem follow goal", error);
		}
		throw new AssertionError("golem is missing FollowSummonerGoal");
	}

	private static double total(Multimap<Attribute, AttributeModifier> modifiers,
			Attribute attribute) {
		double total = 0.0D;
		for (AttributeModifier modifier : modifiers.get(attribute)) {
			total += modifier.getAmount();
		}
		return total;
	}

	private static FakePlayer player(ServerLevel level, String name) {
		return FakePlayerFactory.get(level,
				new GameProfile(UUID.randomUUID(), name));
	}

	@SuppressWarnings("unchecked")
	private static void addOnlinePlayer(ServerLevel level, FakePlayer player) {
		MinecraftServer server = level.getServer();
		PlayerList playerList = server.getPlayerList();
		try {
			Field players = PlayerList.class.getDeclaredField("players");
			players.setAccessible(true);
			((List<ServerPlayer>) players.get(playerList)).add(player);
			Field byUuid = PlayerList.class.getDeclaredField("playersByUUID");
			byUuid.setAccessible(true);
			((Map<UUID, ServerPlayer>) byUuid.get(playerList))
					.put(player.getUUID(), player);
			Field levelPlayers = ServerLevel.class.getDeclaredField("players");
			levelPlayers.setAccessible(true);
			((List<ServerPlayer>) levelPlayers.get(level)).add(player);
		} catch (ReflectiveOperationException error) {
			throw new AssertionError("cannot inject GameTest player", error);
		}
	}

	private static void removeOnlinePlayer(ServerLevel level, FakePlayer player) {
		MinecraftServer server = level.getServer();
		PlayerList playerList = server.getPlayerList();
		try {
			Field players = PlayerList.class.getDeclaredField("players");
			players.setAccessible(true);
			((List<?>) players.get(playerList)).remove(player);
			Field byUuid = PlayerList.class.getDeclaredField("playersByUUID");
			byUuid.setAccessible(true);
			((Map<?, ?>) byUuid.get(playerList)).remove(player.getUUID());
			Field levelPlayers = ServerLevel.class.getDeclaredField("players");
			levelPlayers.setAccessible(true);
			((List<?>) levelPlayers.get(level)).remove(player);
		} catch (ReflectiveOperationException error) {
			throw new AssertionError("cannot remove GameTest player", error);
		}
	}

	private R1614GolemAndBoltGameTests() {
	}
}

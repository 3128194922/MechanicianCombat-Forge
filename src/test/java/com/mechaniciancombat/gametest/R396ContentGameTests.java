package com.mechaniciancombat.gametest;

import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import net.minecraftforge.registries.ForgeRegistries;
import com.mechaniciancombat.entity.MoltenGolemEntity;
import com.mechaniciancombat.registry.ModRegistries;
import com.mechaniciancombat.net.GunStatePayload;
import com.mechaniciancombat.net.CombatBackpackStatusPayload;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import io.netty.buffer.Unpooled;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import java.util.UUID;

@GameTestHolder("tkgun")
@PrefixGameTestTemplate(false)
public final class R396ContentGameTests {
    @GameTest(template = "empty", timeoutTicks = 20)
    public static void slidingFocusRetainsAndDecaysInertia(GameTestHelper helper) throws Exception {
        var player = GameTestFixtures.player(helper, "slide_focus_inertia");
        GameTestFixtures.holdHeavyGun(player,
                new net.minecraft.world.item.ItemStack(ModRegistries.BOWGUN.get()));
        player.setOnGround(true);
        var state = com.mechaniciancombat.TkGunServer.state(player);
        long now = helper.getLevel().getGameTime();
        state.state = com.mechaniciancombat.TkGun.State.SLIDE;
        state.slideUntil = now + 10;
        state.slideDirX = 1;
        state.slideDirZ = 0;
        player.setDeltaMovement(0.3D, 0.2D, 0);
        com.mechaniciancombat.TkGunServer.startSlideBrace(player);
        helper.assertTrue(Math.abs(player.getDeltaMovement().x - 0.3D) < 1.0E-6,
                "sliding focus must initially preserve forward inertia");
        var tick = com.mechaniciancombat.TkGunServer.class.getDeclaredMethod("tickSlideFastFocusInertia",
                net.minecraft.server.level.ServerPlayer.class, com.mechaniciancombat.TkGunServer.PState.class, long.class);
        tick.setAccessible(true);
        tick.invoke(null, player, state, now + 3);
        helper.assertTrue(Math.abs(player.getDeltaMovement().x - 0.3D * 0.7D) < 1.0E-6
                        && Math.abs(player.getDeltaMovement().y - 0.2) < 1.0E-6,
                "sliding focus inertia must decay while preserving vertical velocity");
        state.state = com.mechaniciancombat.TkGun.State.IDLE;
        player.setDeltaMovement(0.5, 0.2, 0);
        tick.invoke(null, player, state, now + 4);
        helper.assertTrue(player.getDeltaMovement().x == 0.5 && state.slideFastFocusUntil == 0,
                "inertia must stop immediately when the focus transition is interrupted");
        helper.succeed();
    }
    @GameTest(template = "empty", timeoutTicks = 20)
    public static void combatRollCooldownDoesNotTriggerFallback(GameTestHelper helper) throws Exception {
        var player = GameTestFixtures.player(helper, "roll_cooldown");
        GameTestFixtures.holdHeavyGun(player,
                new net.minecraft.world.item.ItemStack(ModRegistries.BOWGUN.get()));
        var state = com.mechaniciancombat.TkGunServer.state(player);
        var request = new com.mechaniciancombat.net.GunRollPayload(
                0.0F, 0.0F, false, false);
        long now = helper.getLevel().getGameTime();
        var before = player.getDeltaMovement();
        state.fallbackRollReadyAt = now + 80;
        helper.assertTrue(com.mechaniciancombat.net.ModNetwork.dispatchServerForTest(
                        com.mechaniciancombat.net.GunRollPayload.ID, request, player),
                "roll receiver must be registered");
        helper.assertTrue(state.state == com.mechaniciancombat.TkGun.State.IDLE
                        && state.dashUntil == 0 && player.getDeltaMovement().equals(before),
                "native roll cooldown must reject a new roll without granting dash");
        state.fallbackRollReadyAt = 0;
        state.state = com.mechaniciancombat.TkGun.State.OVERHEAT;
        com.mechaniciancombat.net.ModNetwork.dispatchServerForTest(
                com.mechaniciancombat.net.GunRollPayload.ID, request, player);
        helper.assertTrue(state.state == com.mechaniciancombat.TkGun.State.ROLL,
                "r1614 roll input must be able to interrupt overheat");
        state.state = com.mechaniciancombat.TkGun.State.IDLE;
        state.deployed = false;
        state.dashUntil = 0;
        state.speedBoostUntil = 0;
        state.lastDodgeAt = 0;
        state.lastDodgeKind = 0;
        state.dodgeLockUntil = 0;
        state.dodgeBlockUntil = 0;
        state.fallbackRollReadyAt = 0;
        state.rollInputAccepted = false;
        state.rollStartedFromFocus = false;
        state.stateUntil = 0;
        state.stateStarted = now;
        com.mechaniciancombat.TkGunServer.onRollStarted(player);
        helper.assertTrue(state.state == com.mechaniciancombat.TkGun.State.ROLL,
                "a real Combat Roll event must still start the gun roll state");
        state.state = com.mechaniciancombat.TkGun.State.IDLE;
        state.lastDodgeKind = 1;
        state.deployed = false;
        state.dashUntil = now + 40;
        state.fallbackRollReadyAt = now + 80;
        com.mechaniciancombat.net.ModNetwork.dispatchServerForTest(
                com.mechaniciancombat.net.GunRollPayload.ID, request, player);
        helper.assertTrue(state.state == com.mechaniciancombat.TkGun.State.SLIDE,
                "roll follow-up slide must bypass the native roll cooldown");
        var nativePlayer = GameTestFixtures.player(helper, "native_roll");
        GameTestFixtures.holdHeavyGun(nativePlayer,
                new net.minecraft.world.item.ItemStack(ModRegistries.BOWGUN.get()));
        com.mechaniciancombat.net.ModNetwork.dispatchServerForTest(
                com.mechaniciancombat.net.GunRollPayload.ID, request, nativePlayer);
        helper.assertTrue(com.mechaniciancombat.TkGunServer.state(nativePlayer).state == com.mechaniciancombat.TkGun.State.ROLL,
                "native roll remains available without Combat Roll");
        helper.succeed();
    }
    @GameTest(template = "empty", timeoutTicks = 20)
    public static void slideUsesDodgeInputDirection(GameTestHelper helper) throws Exception {
        var player = GameTestFixtures.player(helper, "slide_direction");
        GameTestFixtures.holdHeavyGun(player,
                new net.minecraft.world.item.ItemStack(ModRegistries.BOWGUN.get()));
        player.setYRot(0);
        var state = com.mechaniciancombat.TkGunServer.state(player);
        var start = com.mechaniciancombat.TkGunServer.class.getDeclaredMethod("startModSlide",
                net.minecraft.server.level.ServerPlayer.class, com.mechaniciancombat.TkGunServer.PState.class, long.class);
        start.setAccessible(true);
        for (int forward = -1; forward <= 1; forward++) {
            for (int left = -1; left <= 1; left++) {
                var direction = com.mechaniciancombat.RollDirection.fromInput(forward, left, 90);
                state.rollRequestX = direction.x();
                state.rollRequestZ = direction.z();
                state.state = com.mechaniciancombat.TkGun.State.IDLE;
                player.setDeltaMovement(0, 0.2, 0.4);
                start.invoke(null, player, state, helper.getLevel().getGameTime());
                double speed = com.mechaniciancombat.TkGun.SLIDE_DISTANCE
                        * (2.0D / com.mechaniciancombat.TkGun.SLIDE_TICKS
                        - 1.0D / (com.mechaniciancombat.TkGun.SLIDE_TICKS
                        * com.mechaniciancombat.TkGun.SLIDE_TICKS));
                var velocity = player.getDeltaMovement();
                helper.assertTrue(Math.abs(state.slideDirX - direction.x()) < 1.0E-6
                        && Math.abs(state.slideDirZ - direction.z()) < 1.0E-6
                        && Math.abs(velocity.x - direction.x() * speed) < 1.0E-6
                        && Math.abs(velocity.z - direction.z() * speed) < 1.0E-6
                        && Math.abs(velocity.y - 0.2) < 1.0E-6,
                        "slide direction must follow current WASD and yaw, including default forward");
            }
        }
        helper.succeed();
    }
    @GameTest(template = "empty", timeoutTicks = 20)
    public static void completedSlideExtendsSpeedOnly(GameTestHelper helper) throws Exception {
        var player = net.minecraftforge.common.util.FakePlayerFactory.get(helper.getLevel(),
                new com.mojang.authlib.GameProfile(UUID.randomUUID(), "slide_speed_tail"));
        var state = com.mechaniciancombat.TkGunServer.state(player);
        long now = helper.getLevel().getGameTime() + 100;
        state.dashUntil = now + 10;
        state.slideUntil = now;
        state.slideMeasuring = true;
        var slide = com.mechaniciancombat.TkGunServer.class.getDeclaredMethod("tickSlide",
                net.minecraft.server.level.ServerPlayer.class, com.mechaniciancombat.TkGunServer.PState.class, long.class);
        slide.setAccessible(true);
        slide.invoke(null, player, state, now);
        com.mechaniciancombat.GunStateMachine.tickDash(player, state, now + 10);
        double base = player.getAttributeBaseValue(Attributes.MOVEMENT_SPEED);
        helper.assertTrue(player.getAttributeValue(Attributes.MOVEMENT_SPEED) > base,
                "completed slide must keep speed after the dodge window expires");
        helper.assertTrue(!state.dashSyncActive, "speed tail must not extend the synced dodge window");
        slide.invoke(null, player, state, now + 11);
        com.mechaniciancombat.GunStateMachine.tickDash(player, state, now + 50);
        helper.assertTrue(Math.abs(player.getAttributeValue(Attributes.MOVEMENT_SPEED) - base) < 1.0E-6,
                "the speed tail must expire after exactly 40 ticks and must not stack twice");
        helper.succeed();
    }
    @GameTest(template = "empty", timeoutTicks = 20)
    public static void focusRequiresStandingOnBlock(GameTestHelper helper) throws Exception {
        var player = GameTestFixtures.player(helper, "focus_ground");
        GameTestFixtures.holdHeavyGun(player,
                new net.minecraft.world.item.ItemStack(ModRegistries.BOWGUN.get()));
        var pos = helper.absolutePos(new BlockPos(3, 3, 3));
        player.moveTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
        player.setOnGround(false);
        helper.assertTrue(!com.mechaniciancombat.TkGunServer.startFocus(player),
                "focus must not start in midair");
        helper.assertTrue(!com.mechaniciancombat.TkGunServer.state(player).deployed,
                "midair focus must not change deployment state");
        player.setOnGround(true);
        helper.assertTrue(com.mechaniciancombat.TkGunServer.startFocus(player),
                "focus must start while grounded and holding an active gun");
        var state = com.mechaniciancombat.TkGunServer.state(player);
        helper.assertTrue(state.deployed
                        && state.state == com.mechaniciancombat.TkGun.State.AIM,
                "grounded focus must enter AIM and deploy");
        com.mechaniciancombat.TkGunServer.stopFocus(player);
        helper.assertTrue(!state.deployed, "stopFocus must leave the deployed stance");
        state.state = com.mechaniciancombat.TkGun.State.ROLL;
        state.stateUntil = helper.getLevel().getGameTime() + 20;
        state.rollQuickFocusEligible = false;
        helper.assertTrue(!com.mechaniciancombat.TkGunServer.startFocus(player)
                        && state.state == com.mechaniciancombat.TkGun.State.ROLL,
                "quick focus must require roll eligibility");
        state.state = com.mechaniciancombat.TkGun.State.SLIDE;
        state.stateUntil = helper.getLevel().getGameTime() + 10;
        state.slideUntil = state.stateUntil;
        state.slideMeasuring = true;
        helper.assertTrue(com.mechaniciancombat.TkGunServer.startFocus(player)
                        && state.deployed && state.state == com.mechaniciancombat.TkGun.State.AIM_SLIDE
                        && state.slideUntil == 0 && !state.slideMeasuring,
                "r1614 Z during slide must enter quick AIM_SLIDE focus");
        com.mechaniciancombat.TkGunServer.stopFocus(player);
        player.setItemInHand(net.minecraft.world.InteractionHand.OFF_HAND,
                net.minecraft.world.item.ItemStack.EMPTY);
        state.state = com.mechaniciancombat.TkGun.State.IDLE;
        state.stateUntil = 0;
        helper.assertTrue(!com.mechaniciancombat.TkGunServer.startFocus(player),
                "focus must require an actively held gun");
        helper.succeed();
    }
    @GameTest(template = "empty", timeoutTicks = 40)
    public static void commandBlockTamesOnlyUnownedGolem(GameTestHelper helper) {
        var level = helper.getLevel();
        var owner = net.minecraftforge.common.util.FakePlayerFactory.get(level,
                new com.mojang.authlib.GameProfile(UUID.randomUUID(), "golem_owner"));
        var other = net.minecraftforge.common.util.FakePlayerFactory.get(level,
                new com.mojang.authlib.GameProfile(UUID.randomUUID(), "golem_other"));
        var golem = ModRegistries.MOLTEN_GOLEM.get().create(level);
        golem.moveTo(owner.getX(), owner.getY(), owner.getZ());
        golem.tick();
        helper.assertTrue(!golem.isSummonedBy(owner.getUUID()), "unowned golem claimed nearest player");
        owner.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND,
                new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.COMMAND_BLOCK));
        owner.interactOn(golem, net.minecraft.world.InteractionHand.MAIN_HAND);
        helper.assertTrue(golem.isSummonedBy(owner.getUUID()), "command block did not tame golem");
        helper.assertTrue(owner.getItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND).getCount() == 1,
                "command block must not be consumed");
        helper.assertTrue(golem.isAlliedTo(owner), "owner must be allied");
        var wolf = EntityType.WOLF.create(level);
        wolf.setOwnerUUID(owner.getUUID());
        helper.assertTrue(golem.isAlliedTo(wolf), "owner's pets must be allied");
        CompoundTag saved = new CompoundTag();
        golem.saveWithoutId(saved);
        var restored = ModRegistries.MOLTEN_GOLEM.get().create(level);
        restored.load(saved);
        helper.assertTrue(restored.isSummonedBy(owner.getUUID()), "tamed owner was not saved");
        other.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND,
                new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.COMMAND_BLOCK));
        other.interactOn(golem, net.minecraft.world.InteractionHand.MAIN_HAND);
        helper.assertTrue(golem.isSummonedBy(owner.getUUID()), "another player stole owned golem");
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 20)
    public static void golemRetaliatesAgainstNonAlliedAttacker(GameTestHelper helper) {
        var level = helper.getLevel();
        var owner = net.minecraftforge.common.util.FakePlayerFactory.get(level,
                new com.mojang.authlib.GameProfile(UUID.randomUUID(), "retaliation_owner"));
        var golem = ModRegistries.MOLTEN_GOLEM.get().create(level);
        golem.setSummoner(owner.getUUID());
        var saved = new CompoundTag();
        golem.saveWithoutId(saved);
        saved.putInt("SummonTicks", 0);
        golem.load(saved);
        var attacker = EntityType.ZOMBIE.create(level);
        golem.hurt(level.damageSources().mobAttack(attacker), 1.0F);
        helper.assertTrue(golem.getTarget() == attacker, "golem must immediately target its non-allied attacker");
        golem.setTarget(null);
        var pet = EntityType.WOLF.create(level);
        pet.setOwnerUUID(owner.getUUID());
        golem.invulnerableTime = 0;
        golem.hurt(level.damageSources().mobAttack(pet), 1.0F);
        helper.assertTrue(golem.getTarget() == null, "golem must not target its owner's pet");
        helper.succeed();
    }
    @GameTest(template = "empty", timeoutTicks = 20)
    public static void mechanicianArmorRequiresUndersuit(GameTestHelper helper) throws Exception {
        var level = helper.getLevel();
        var player = GameTestFixtures.player(helper, "mechanician_armor");
        var undersuit = ForgeRegistries.ITEMS.getValue(id("mechanician_undersuit"));
        var chest = ForgeRegistries.ITEMS.getValue(id("mechanician_chestplate"));
        var legs = ForgeRegistries.ITEMS.getValue(id("mechanician_leggings"));
        var boots = ForgeRegistries.ITEMS.getValue(id("mechanician_boots"));
        helper.assertTrue(undersuit != null && chest instanceof net.minecraft.world.item.ArmorItem
                && legs instanceof net.minecraft.world.item.ArmorItem && boots instanceof net.minecraft.world.item.ArmorItem,
                "mechanician armor and undersuit must be registered");
        player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new net.minecraft.world.item.ItemStack(chest));
        var denied = chest.use(level, player, net.minecraft.world.InteractionHand.MAIN_HAND);
        helper.assertTrue(denied.getResult() == net.minecraft.world.InteractionResult.FAIL,
                "r1614 armor must only be equipped through the armor station");
        player.setItemSlot(net.minecraft.world.entity.EquipmentSlot.CHEST,
                new net.minecraft.world.item.ItemStack(chest));
        helper.assertTrue(player.getItemBySlot(
                        net.minecraft.world.entity.EquipmentSlot.CHEST).isEmpty(),
                "direct equipment mutation must be blocked outside station transactions");
        GameTestFixtures.equip(player,
                net.minecraft.world.entity.EquipmentSlot.CHEST,
                new net.minecraft.world.item.ItemStack(chest));
        helper.assertTrue(player.getItemBySlot(
                        net.minecraft.world.entity.EquipmentSlot.CHEST).is(chest),
                "station-authorized transaction must equip the armor piece");
        helper.succeed();
    }
    @GameTest(template = "empty", timeoutTicks = 20)
    public static void fullArmorAllowsUnarmedDodge(GameTestHelper helper) throws Exception {
        var player = GameTestFixtures.player(helper, "armor_dodge");
        player.setOnGround(true);
        var request = new com.mechaniciancombat.net.GunRollPayload(
                0.0F, 0.0F, false, false);
        var state = com.mechaniciancombat.TkGunServer.state(player);
        com.mechaniciancombat.net.ModNetwork.dispatchServerForTest(
                com.mechaniciancombat.net.GunRollPayload.ID, request, player);
        helper.assertTrue(!state.armorDodgeBoostActive,
                "dodge must require the complete suit");
        GameTestFixtures.equipFullSuit(player,
                ModRegistries.MECHANICIAN_UNDERSUIT.get());
        com.mechaniciancombat.net.ModNetwork.dispatchServerForTest(
                com.mechaniciancombat.net.GunRollPayload.ID, request, player);
        helper.assertTrue(!state.armorDodgeBoostActive,
                "full armor without a suit backpack core must not dodge");
        var suit = new net.minecraft.world.item.ItemStack(
                ModRegistries.MECHANICIAN_UNDERSUIT.get());
        com.mechaniciancombat.item.BackpackUpgradeData.installCore(suit);
        GameTestFixtures.equip(player,
                net.minecraft.world.entity.EquipmentSlot.HEAD, suit);
        com.mechaniciancombat.net.ModNetwork.dispatchServerForTest(
                com.mechaniciancombat.net.GunRollPayload.ID, request, player);
        helper.assertTrue(state.state == com.mechaniciancombat.TkGun.State.IDLE
                        && state.armorDodgeBoostActive,
                "full armor with the suit backpack core must grant the unarmed armor dodge");
        helper.succeed();
    }
    @GameTest(template = "empty", timeoutTicks = 20)
    public static void r611WeaponsAreRegisteredAsGuns(GameTestHelper helper) {
        for (String name : new String[]{"bowgun", "abyssal_ancient_cannon", "veritas_et_justitia"}) {
            var item = ForgeRegistries.ITEMS.getValue(id(name));
            helper.assertTrue(item != null && com.mechaniciancombat.TkGun.isGun(new net.minecraft.world.item.ItemStack(item)),
                    name + " must be registered and recognized as a gun");
        }
        helper.succeed();
    }
    @GameTest(template = "empty", timeoutTicks = 20)
    public static void switchingGunsKeepsMagazineOnOriginalStack(GameTestHelper helper) throws Exception {
        var player = net.minecraftforge.common.util.FakePlayerFactory.get(helper.getLevel(),
                new com.mojang.authlib.GameProfile(UUID.randomUUID(), "gun_switch_mag"));
        var oldGun = new net.minecraft.world.item.ItemStack(ModRegistries.BOWGUN.get());
        var newGun = new net.minecraft.world.item.ItemStack(ModRegistries.ABYSSAL_ANCIENT_CANNON.get());
        com.mechaniciancombat.item.GunAmmoData.saveMagazine(newGun, 5, "tkgun:bolt");
        player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, newGun);
        var state = com.mechaniciancombat.TkGunServer.state(player);
        state.lastHeldGun = oldGun;
        state.magLoaded = true;
        state.mag = 3;
        state.magAmmo = "tkgun:bolt";
        state.lastSavedMag = -1;
        var persist = com.mechaniciancombat.TkGunServer.class.getDeclaredMethod("persistHipMagazine",
                net.minecraft.server.level.ServerPlayer.class, com.mechaniciancombat.TkGunServer.PState.class);
        persist.setAccessible(true);
        persist.invoke(null, player, state);
        helper.assertTrue(com.mechaniciancombat.item.GunAmmoData.savedMagazineCount(oldGun) == 3,
                "old magazine state must be stored on the original gun");
        helper.assertTrue(com.mechaniciancombat.item.GunAmmoData.savedMagazineCount(newGun) == 5,
                "switching must not overwrite the new gun's magazine");
        helper.succeed();
    }
    @GameTest(template = "empty", timeoutTicks = 20)
    public static void switchingGunsBeforeTickClearsOldShots(GameTestHelper helper) throws Exception {
        var player = GameTestFixtures.player(helper, "gun_switch_queued");
        var oldGun = new net.minecraft.world.item.ItemStack(ModRegistries.BOWGUN.get());
        var newGun = new net.minecraft.world.item.ItemStack(ModRegistries.ABYSSAL_ANCIENT_CANNON.get());
        com.mechaniciancombat.item.GunAmmoData.saveMagazine(oldGun, 3, "tkgun:bolt");
        com.mechaniciancombat.item.GunAmmoData.saveMagazine(newGun, 5, "tkgun:bolt");
        GameTestFixtures.holdHeavyGun(player, newGun);
        var state = com.mechaniciancombat.TkGunServer.state(player);
        state.lastHeldGun = oldGun;
        state.gunDefinitionId = com.mechaniciancombat.TkGun.definition(oldGun).id();
        state.magLoaded = true;
        state.mag = 3;
        state.magAmmo = "tkgun:bolt";
        state.lastSavedMag = 3;
        state.lastSavedAmmo = "tkgun:bolt";
        state.shotQueue.add(com.mechaniciancombat.TkGunServer.Pending.shot(3, "tkgun:bolt"));
        var reset = com.mechaniciancombat.TkGunServer.class.getDeclaredMethod(
                "resetCombatStateForWeaponSwitch",
                net.minecraft.server.MinecraftServer.class,
                net.minecraft.server.level.ServerPlayer.class,
                com.mechaniciancombat.TkGunServer.PState.class);
        reset.setAccessible(true);
        reset.invoke(null, player.getServer(), player, state);
        helper.assertTrue(state.shotQueue.isEmpty(), "a shot from the old gun must not fire from the new gun");
        helper.assertTrue(com.mechaniciancombat.item.GunAmmoData.savedMagazineCount(oldGun) == 2,
                "the canceled shot must be refunded to the original gun");
        helper.assertTrue(com.mechaniciancombat.item.GunAmmoData.savedMagazineCount(newGun) == 5,
                "the new gun must retain its own magazine state");
        helper.succeed();
    }
    @GameTest(template = "empty", timeoutTicks = 20)
    public static void undersuitOccupiesHelmetEquipmentSlot(GameTestHelper helper) {
        var player = GameTestFixtures.player(helper, "undersuit_visibility");
        var suit = new net.minecraft.world.item.ItemStack(ModRegistries.MECHANICIAN_UNDERSUIT.get());
        helper.assertTrue(!com.mechaniciancombat.item.MechanicianUndersuitItem.isEquipped(player),
                "undersuit must not be equipped while the helmet slot is empty");
        GameTestFixtures.equip(player,
                net.minecraft.world.entity.EquipmentSlot.HEAD, suit);
        helper.assertTrue(com.mechaniciancombat.item.MechanicianUndersuitItem.isEquipped(player),
                "r1614 undersuit must be authoritative from the helmet slot");
        helper.assertTrue(!com.mechaniciancombat.item.MechanicianUndersuitItem.isWearingFullSet(player),
                "head slot alone must not count as the full suit");
        GameTestFixtures.equip(player,
                net.minecraft.world.entity.EquipmentSlot.CHEST,
                new net.minecraft.world.item.ItemStack(ModRegistries.MECHANICIAN_CHESTPLATE.get()));
        GameTestFixtures.equip(player,
                net.minecraft.world.entity.EquipmentSlot.LEGS,
                new net.minecraft.world.item.ItemStack(ModRegistries.MECHANICIAN_LEGGINGS.get()));
        GameTestFixtures.equip(player,
                net.minecraft.world.entity.EquipmentSlot.FEET,
                new net.minecraft.world.item.ItemStack(ModRegistries.MECHANICIAN_BOOTS.get()));
        helper.assertTrue(com.mechaniciancombat.item.MechanicianUndersuitItem.isWearingFullSet(player),
                "helmet-slot undersuit plus outer armor must form the full set");
        helper.succeed();
    }
    @GameTest(template = "empty", timeoutTicks = 20)
    public static void undersuitOnlyProvidesHelmetArmor(GameTestHelper helper) {
        var player = net.minecraftforge.common.util.FakePlayerFactory.get(helper.getLevel(),
                new com.mojang.authlib.GameProfile(UUID.randomUUID(), "undersuit_attributes"));
        var suit = new net.minecraft.world.item.ItemStack(ModRegistries.MECHANICIAN_UNDERSUIT.get());
        var item = (com.mechaniciancombat.item.MechanicianUndersuitItem) suit.getItem();
        var headMods = item.getAttributeModifiers(net.minecraft.world.entity.EquipmentSlot.HEAD, suit);
        var chestMods = item.getAttributeModifiers(net.minecraft.world.entity.EquipmentSlot.CHEST, suit);
        double base = player.getAttributeValue(Attributes.ARMOR);
        player.getAttributes().addTransientAttributeModifiers(headMods);
        helper.assertTrue(player.getAttributeValue(Attributes.ARMOR) == base + 3,
                "helmet-slot undersuit must grant exactly the netherite helmet armor value");
        player.getAttributes().removeAttributeModifiers(headMods);
        helper.assertTrue(player.getAttributeValue(Attributes.ARMOR) == base,
                "removing the undersuit modifier must restore base armor");
        helper.assertTrue(!chestMods.containsKey(Attributes.ARMOR),
                "undersuit must not contribute armor from an inventory/back slot");
        helper.succeed();
    }
    @GameTest(template = "empty", timeoutTicks = 20)
    public static void sprintDirectionUsesCameraAndDashTurnLimit(GameTestHelper helper) {

        helper.assertTrue(com.mechaniciancombat.SprintDirectionMath.movementYaw(0,1,0)==0 && com.mechaniciancombat.SprintDirectionMath.movementYaw(0,0,1)==-90,
                "forward and left movement must align to the camera");
        helper.assertTrue(com.mechaniciancombat.SprintDirectionMath.movementYaw(90,1,1)==45, "diagonal movement must use the camera-relative direction");
        helper.assertTrue(com.mechaniciancombat.SprintDirectionMath.steerDashYaw(0,90)==4 && com.mechaniciancombat.SprintDirectionMath.steerDashYaw(179,-179)==-179,
                "dash steering must limit rotation and use the shortest turn");
        helper.succeed();
    }
    @GameTest(template = "empty", timeoutTicks = 20)
    public static void airborneLandingHalvesDamageAndRolls(GameTestHelper helper) throws Exception {
        var level=helper.getLevel();
        var player=GameTestFixtures.player(helper,"airborne_roll_test");
        var pos=helper.absolutePos(new BlockPos(8,4,8));
        player.moveTo(pos.getX(),pos.getY(),pos.getZ(),0,0); player.setOnGround(true);
        GameTestFixtures.holdHeavyGun(player,
                new net.minecraft.world.item.ItemStack(ModRegistries.BOWGUN.get()));
        var st=com.mechaniciancombat.TkGunServer.state(player);
        helper.assertTrue(com.mechaniciancombat.TkGunServer.applyAirborneLandingDamageReduction(player,7)==3 && st.landingRollArmed,
                "ordinary landing damage must be halved and arm a roll");
        var tick=com.mechaniciancombat.TkGunServer.class.getDeclaredMethod("tickLongAirborne",net.minecraft.server.level.ServerPlayer.class,
                com.mechaniciancombat.TkGunServer.PState.class,long.class);
        tick.setAccessible(true); tick.invoke(null,player,st,level.getGameTime());
        helper.assertTrue(st.state==com.mechaniciancombat.TkGun.State.ROLL && !st.landingRollArmed,
                "landing must consume the armed roll");
        st.state=com.mechaniciancombat.TkGun.State.SKILL_JUMP; st.airborneDisqualified=true;
        helper.assertTrue(com.mechaniciancombat.TkGunServer.applyAirborneLandingDamageReduction(player,7)==7 && !st.landingRollArmed,
                "skill jumps must not arm an ordinary landing roll");
        helper.succeed();
    }
    @GameTest(template = "empty", timeoutTicks = 30)
    public static void veritasMeleeHitsAtFrameAndQueuesCombo(GameTestHelper helper) throws Exception {
        var level = helper.getLevel();
        var player = GameTestFixtures.player(helper, "veritas_melee_test");
        var pos = helper.absolutePos(new BlockPos(8, 4, 8));
        player.moveTo(pos.getX(), pos.getY(), pos.getZ(), 0, 0); player.setOnGround(true);
        GameTestFixtures.holdHeavyGun(player,
                new net.minecraft.world.item.ItemStack(ModRegistries.VERITAS_ET_JUSTITIA.get()));
        var target = EntityType.ZOMBIE.create(level);
        target.moveTo(pos.getX(), pos.getY(), pos.getZ()+2, 0, 0); target.setNoAi(true); target.setNoGravity(true);
        target.getAttribute(Attributes.MAX_HEALTH).setBaseValue(100); target.getAttribute(Attributes.ARMOR).setBaseValue(0); target.setHealth(100); level.addFreshEntity(target);
        var st = com.mechaniciancombat.TkGunServer.state(player); long now = level.getGameTime();
        var server = com.mechaniciancombat.TkGunServer.class;
        var input = server.getDeclaredMethod("handleMeleeInput",
                net.minecraft.server.level.ServerPlayer.class, boolean.class,
                boolean.class, boolean.class, double.class, double.class,
                double.class);
        var tick = server.getDeclaredMethod("tickMelee", net.minecraft.server.level.ServerPlayer.class,
                com.mechaniciancombat.TkGunServer.PState.class, long.class);
        input.setAccessible(true); tick.setAccessible(true);
        input.invoke(null, player, true, false, false, 0.0D, 0.0D, 0.0D);
        helper.assertTrue(st.state == com.mechaniciancombat.TkGun.State.MELEE && st.meleeCombo == 1, "first press must start attack one");
        st.stateStarted = now - 3;
        tick.invoke(null, player, st, now);
        helper.assertTrue(target.getHealth() == 100, "attack one damage arrived too early");
        st.stateStarted = now - 4;
        tick.invoke(null, player, st, now);
        helper.assertTrue(target.getHealth() == 91, "attack one must deal nine damage at tick four; actual health=" + target.getHealth() + " armor=" + target.getArmorValue());
        target.invulnerableTime = 0;
        tick.invoke(null, player, st, now);
        helper.assertTrue(target.getHealth() == 91, "one attack must not damage a target twice");
        input.invoke(null, player, false, false, false, 0.0D, 0.0D, 0.0D);
        input.invoke(null, player, true, false, false, 0.0D, 0.0D, 0.0D);
        helper.assertTrue(st.meleeQueued, "second press after the hit frame must queue the next attack");
        target.discard(); helper.succeed();
    }
    @GameTest(template = "empty", timeoutTicks = 30)
    public static void silentStormLaunchesDuringSprintAndSlide(GameTestHelper helper) throws Exception {
        var level = helper.getLevel();
        var player = GameTestFixtures.player(helper, "silent_launch_states");
        var pos = helper.absolutePos(new BlockPos(8, 8, 8));
        player.moveTo(pos.getX(), pos.getY(), pos.getZ(), 0, 0);
        GameTestFixtures.holdHeavyGun(player,
                new net.minecraft.world.item.ItemStack(ModRegistries.ABYSSAL_ANCIENT_CANNON.get()));
        var st = com.mechaniciancombat.TkGunServer.state(player);
        var server = com.mechaniciancombat.TkGunServer.class;
        var start = server.getDeclaredMethod("startGunJumpAction", net.minecraft.server.level.ServerPlayer.class);
        var tickSlide = server.getDeclaredMethod("tickSlide", net.minecraft.server.level.ServerPlayer.class,
                com.mechaniciancombat.TkGunServer.PState.class, long.class);
        start.setAccessible(true); tickSlide.setAccessible(true);
        long now = level.getGameTime();
        st.state = com.mechaniciancombat.TkGun.State.IDLE;
        st.dashUntil = 0;
        st.speedBoostUntil = 0;
        player.setOnGround(true); player.setSprinting(true);
        start.invoke(null, player);
        helper.assertTrue(st.state == com.mechaniciancombat.TkGun.State.IDLE,
                "ordinary sprint without acceleration must not launch");
        st.dashUntil = now + 10;
        start.invoke(null, player);
        helper.assertTrue(st.state == com.mechaniciancombat.TkGun.State.SKILL_JUMP
                        && st.dashUntil == 0,
                "accelerated Silent Storm jump must launch and consume the boost");
        st.state = com.mechaniciancombat.TkGun.State.SLIDE;
        st.slideUntil = now + 10; st.slideMeasuring = true; st.slideDirX = 1; st.slideDirZ = 0;
        st.dashUntil = 0; st.speedBoostUntil = 0;
        player.setOnGround(true); player.setSprinting(false);
        start.invoke(null, player);
        helper.assertTrue(st.state == com.mechaniciancombat.TkGun.State.SKILL_JUMP && st.slideUntil == 0 && !st.slideMeasuring,
                "an active slide must launch immediately and cancel remaining slide movement");
        var launched = player.getDeltaMovement();
        tickSlide.invoke(null, player, st, now + 1);
        helper.assertTrue(player.getDeltaMovement().equals(launched), "slide tick must not overwrite launch velocity");
        st.state = com.mechaniciancombat.TkGun.State.SLIDE_READY;
        player.setOnGround(true);
        start.invoke(null, player);
        helper.assertTrue(st.state == com.mechaniciancombat.TkGun.State.SKILL_JUMP,
                "slide recovery must also allow immediate launch");
        st.state = com.mechaniciancombat.TkGun.State.ROLL_TO_IDLE;
        st.dashUntil = now + 10; player.setOnGround(true);
        start.invoke(null, player);
        helper.assertTrue(st.state == com.mechaniciancombat.TkGun.State.SKILL_JUMP,
                "post-roll recovery with active acceleration must launch immediately");
        st.state = com.mechaniciancombat.TkGun.State.IDLE;
        st.dashUntil = 0; st.speedBoostUntil = 0; player.setOnGround(true); player.setSprinting(false);
        start.invoke(null, player);
        helper.assertTrue(st.state == com.mechaniciancombat.TkGun.State.IDLE,
                "ordinary standing must not launch");
        player.setSprinting(true); player.setOnGround(false);
        start.invoke(null, player);
        helper.assertTrue(st.state == com.mechaniciancombat.TkGun.State.IDLE,
                "airborne sprint without a slide must not grant another launch");
        helper.succeed();
    }
    @GameTest(template = "empty", timeoutTicks = 30)
    public static void silentStormRequiresBoostAndQueuesFall(GameTestHelper helper) throws Exception {
        var level = helper.getLevel();
        var player = GameTestFixtures.player(helper, "silent_storm_test");
        var pos = helper.absolutePos(new BlockPos(8, 8, 8));
        player.moveTo(pos.getX(), pos.getY(), pos.getZ(), 0, 0);
        player.setOnGround(true);
        GameTestFixtures.holdHeavyGun(player,
                new net.minecraft.world.item.ItemStack(ModRegistries.ABYSSAL_ANCIENT_CANNON.get()));
        var st = com.mechaniciancombat.TkGunServer.state(player);
        long now = level.getGameTime();
        var server = com.mechaniciancombat.TkGunServer.class;
        var start = server.getDeclaredMethod("startSkillJump", net.minecraft.server.level.ServerPlayer.class);
        var queue = server.getDeclaredMethod("handleSilentStormFallInput",
                net.minecraft.server.level.ServerPlayer.class);
        var tick = server.getDeclaredMethod("tickSkillJump", net.minecraft.server.level.ServerPlayer.class,
                com.mechaniciancombat.TkGunServer.PState.class, long.class);
        start.setAccessible(true); queue.setAccessible(true); tick.setAccessible(true);
        start.invoke(null, player);
        helper.assertTrue(st.state == com.mechaniciancombat.TkGun.State.IDLE, "jump must require acceleration");
        st.dashUntil = now + 30;
        start.invoke(null, player);
        helper.assertTrue(st.state == com.mechaniciancombat.TkGun.State.SKILL_JUMP && st.dashUntil == 0,
                "jump must consume boost");
        helper.assertTrue(Math.abs(player.getDeltaMovement().y - 1.11D) < .00001D, "launch vertical speed changed");
        queue.invoke(null, player);
        helper.assertTrue(st.skillFallAttackQueued && st.state == com.mechaniciancombat.TkGun.State.SKILL_JUMP,
                "upward fall input must be queued");
        player.setDeltaMovement(0, -.1, 1);
        tick.invoke(null, player, st, now + 1);
        helper.assertTrue(st.state == com.mechaniciancombat.TkGun.State.FALL_ATTACK
                        && st.skillFallSlowUntil == now + 1,
                "queued attack must begin at descent and start its authored dive window");
        player.fallDistance = 12.0F;
        var finish = server.getDeclaredMethod("finishSkillFallAttack",
                net.minecraft.server.level.ServerPlayer.class,
                com.mechaniciancombat.TkGunServer.PState.class, long.class);
        finish.setAccessible(true);
        finish.invoke(null, player, st, now + 1);
        helper.assertTrue(st.skillFallImpactDone && player.fallDistance == 0.0F,
                "r1614 touchdown must clear fall distance before vanilla fall damage resolves");
        helper.succeed();
    }
    @GameTest(template = "empty", timeoutTicks = 20)
    public static void fortressMortarToggleFollowsGroundAndFocusRules(GameTestHelper helper) throws Exception {
        var level = helper.getLevel();
        var player = GameTestFixtures.player(helper, "fortress_test");
        var pos = helper.absolutePos(new BlockPos(8, 3, 8));
        player.moveTo(pos.getX(), pos.getY(), pos.getZ(), 0, 0);
        player.setOnGround(true);
        GameTestFixtures.holdHeavyGun(player,
                new net.minecraft.world.item.ItemStack(ModRegistries.BOWGUN.get()));
        long now = level.getGameTime();
        var st = com.mechaniciancombat.TkGunServer.state(player);
        var toggle = com.mechaniciancombat.TkGunServer.class.getDeclaredMethod(
                "handleFortressMortarToggle", net.minecraft.server.level.ServerPlayer.class);
        toggle.setAccessible(true);
        player.setOnGround(true);
        st.deployed = false;
        st.state = com.mechaniciancombat.TkGun.State.IDLE;
        toggle.invoke(null, player);
        helper.assertTrue(st.state == com.mechaniciancombat.TkGun.State.MORTAR_READY
                        && st.stateUntil - st.stateStarted == com.mechaniciancombat.TkGun.MORTAR_READY_TICKS,
                "grounded bowgun must enter Mortar_ready for the authored deploy window");
        st.state = com.mechaniciancombat.TkGun.State.MORTAR_HOLD;
        st.stateStarted = now;
        st.stateUntil = now + 10;
        toggle.invoke(null, player);
        helper.assertTrue(st.state == com.mechaniciancombat.TkGun.State.MORTAR_TO_FOCUS
                        && st.stateUntil - st.stateStarted == com.mechaniciancombat.TkGun.MORTAR_SWITCH_TICKS,
                "Mortar_hold toggle must morph back toward focus");
        st.state = com.mechaniciancombat.TkGun.State.AIM_HOLD;
        st.deployed = true;
        st.battleBannerCastUntil = 0;
        st.hunterSpearDeployUntil = 0;
        toggle.invoke(null, player);
        helper.assertTrue(st.state == com.mechaniciancombat.TkGun.State.FOCUS_TO_MORTAR,
                "deployed AIM_HOLD toggle must morph in place to mortar");
        st.state = com.mechaniciancombat.TkGun.State.IDLE;
        st.deployed = false;
        player.setOnGround(false);
        toggle.invoke(null, player);
        helper.assertTrue(st.state == com.mechaniciancombat.TkGun.State.IDLE,
                "airborne bowgun must not start mortar mode");
        helper.succeed();
    }
    @GameTest(template = "empty", timeoutTicks = 20)
    public static void mortarTimingConstantsMatchAuthoredClips(GameTestHelper helper) {
        helper.assertTrue(com.mechaniciancombat.TkGun.MORTAR_AMMO_COST == 8,
                "r1614 mortar salvo must consume eight rounds");
        helper.assertTrue(com.mechaniciancombat.TkGun.MORTAR_READY_TICKS == 13,
                "mortar deploy clip must last 0.625 seconds");
        helper.assertTrue(com.mechaniciancombat.TkGun.MORTAR_SWITCH_TICKS == 7,
                "focus/mortar morph must last 0.35 seconds");
        helper.assertTrue(com.mechaniciancombat.TkGun.MORTAR_FIRE_TICKS == 8,
                "mortar firing clip must last 0.375 seconds");
        helper.assertTrue(com.mechaniciancombat.TkGun.MORTAR_OVER_TICKS == 10,
                "mortar exit clip must last 0.5 seconds");
        helper.assertTrue(com.mechaniciancombat.TkGun.MORTAR_SCATTER_CONE_HALF_DEG == 22.5D,
                "mortar scatter cone changed");
        helper.succeed();
    }
    @GameTest(template = "empty", timeoutTicks = 40)
    public static void mortarTrajectoryUsesSharedDiscretePhysics(GameTestHelper helper) {
        var level = helper.getLevel();
        var shooter = net.minecraftforge.common.util.FakePlayerFactory.get(level,
                new com.mojang.authlib.GameProfile(UUID.randomUUID(), "mortar_flight"));
        var pos = helper.absolutePos(new BlockPos(8, 12, 8));
        shooter.moveTo(pos.getX(), pos.getY(), pos.getZ(), 0, 0);
        var stepped = com.mechaniciancombat.MortarTrajectory.stepVelocity(
                new net.minecraft.world.phys.Vec3(1.0D, 0.0D, 0.0D));
        helper.assertTrue(Math.abs(stepped.x - com.mechaniciancombat.MortarTrajectory.DRAG) < 1.0E-9D
                        && Math.abs(stepped.y + com.mechaniciancombat.MortarTrajectory.GRAVITY
                                * com.mechaniciancombat.MortarTrajectory.DRAG) < 1.0E-9D
                        && Math.abs(stepped.z) < 1.0E-9D,
                "mortar discrete flight must apply drag and gravity together");
        var result = com.mechaniciancombat.MortarTrajectory.simulate(
                level, shooter, new net.minecraft.world.phys.Vec3(pos.getX(), pos.getY(), pos.getZ()),
                new net.minecraft.world.phys.Vec3(0.0D, 0.5D, 0.0D));
        helper.assertTrue(!result.points().isEmpty()
                        && result.points().size()
                                <= com.mechaniciancombat.MortarTrajectory.MAX_FLIGHT_TICKS + 1,
                "mortar simulation must return a bounded sampled trajectory");
        helper.succeed();
    }
    @GameTest(template = "empty", timeoutTicks = 40)
    public static void golemLandingProtectsOwnersPet(GameTestHelper helper) {
        var level = helper.getLevel();
        var position = helper.absolutePos(new BlockPos(8, 3, 8));
        var owner = UUID.randomUUID();
        var golem = ModRegistries.MOLTEN_GOLEM.get().create(level);
        golem.moveTo(position.getX(), position.getY(), position.getZ());
        golem.setSummoner(owner);
        var wolf = EntityType.WOLF.create(level);
        wolf.setOwnerUUID(owner);
        wolf.moveTo(position.getX() + 1, position.getY(), position.getZ());
        wolf.setNoAi(true);
        level.addFreshEntity(wolf);
        var zombie = EntityType.ZOMBIE.create(level);
        zombie.moveTo(position.getX() + 1, position.getY(), position.getZ() + 1);
        zombie.setNoAi(true);
        level.addFreshEntity(zombie);
        float wolfHealth = wolf.getHealth();
        float zombieHealth = zombie.getHealth();
        for (int i = 0; i < 10; i++) golem.tick();
        helper.assertTrue(wolf.getHealth() == wolfHealth, "landing damaged owner's pet");
        helper.assertTrue(zombie.getHealth() < zombieHealth, "landing did not damage enemy");
        wolf.discard();
        zombie.discard();
        helper.succeed();
    }
    @GameTest(template = "empty", timeoutTicks = 20)
    public static void rollDirectionPacketAndFallback(GameTestHelper helper) throws Exception {
        var packet = new com.mechaniciancombat.net.GunRollPayload(
                -1.0F, 1.0F, true, false);
        var buffer = new net.minecraft.network.FriendlyByteBuf(io.netty.buffer.Unpooled.buffer());
        try {
            com.mechaniciancombat.net.GunRollPayload.CODEC.encoder().accept(packet, buffer);
            var decoded = com.mechaniciancombat.net.GunRollPayload.CODEC.decoder().apply(buffer);
            helper.assertTrue(packet.equals(decoded) && decoded.backward()
                            && decoded.directionX() == -1.0F && decoded.directionZ() == 1.0F
                            && !decoded.stopArmorDodge(),
                    "roll input must survive the network codec");
        } finally { buffer.release(); }
        var player = net.minecraftforge.common.util.FakePlayerFactory.get(helper.getLevel(),
                new com.mojang.authlib.GameProfile(UUID.fromString("5157a08b-bd1b-40c9-a1d1-f6a26aa2e46e"), "roll_direction"));
        player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND,
                new net.minecraft.world.item.ItemStack(ModRegistries.BOWGUN.get()));
        var state = com.mechaniciancombat.TkGunServer.state(player);
        var requested = com.mechaniciancombat.RollDirection.fromInput(-1, 0, 0);
        state.rollRequestX = requested.x();
        state.rollRequestZ = requested.z();
        player.setDeltaMovement(0, 0.2, 0.4); // Inertia points forward; S must still roll backwards.
        var start = com.mechaniciancombat.TkGunServer.class.getDeclaredMethod("startFallbackRoll",
                net.minecraft.server.level.ServerPlayer.class, com.mechaniciancombat.TkGunServer.PState.class, long.class);
        start.setAccessible(true);
        start.invoke(null, player, state, helper.getLevel().getGameTime());
        var velocity = player.getDeltaMovement();
        helper.assertTrue(Math.abs(velocity.x) < 1.0E-6 && velocity.z < -0.7 && Math.abs(velocity.y - 0.2) < 1.0E-6,
                "fallback roll must follow input rather than existing velocity and preserve vertical speed");
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 20)
    public static void partialHipReloadUsesAvailableRounds(GameTestHelper helper) {
        for (int available = 0; available <= 8; available++) {
            var player = GameTestFixtures.player(helper, "partial_reload_" + available);
            var gun = new net.minecraft.world.item.ItemStack(ModRegistries.BOWGUN.get());
            var ring = net.minecraft.core.NonNullList.withSize(com.mechaniciancombat.item.GunAmmoData.SIZE, net.minecraft.world.item.ItemStack.EMPTY);
            if (available > 0) ring.set(0, new net.minecraft.world.item.ItemStack(com.mechaniciancombat.TkGunServer.BOLT, Math.min(available, 2)));
            if (available > 2) ring.set(2, new net.minecraft.world.item.ItemStack(com.mechaniciancombat.TkGunServer.BOLT, available - 2));
            com.mechaniciancombat.item.GunAmmoData.save(gun, ring, 0, helper.getLevel().registryAccess());
            GameTestFixtures.holdHeavyGun(player, gun);
            com.mechaniciancombat.TkGunServer.reload(player);
            var state = com.mechaniciancombat.TkGunServer.state(player);
            boolean success = available >= 6;
            int reserve = com.mechaniciancombat.item.GunAmmoData.read(gun, helper.getLevel().registryAccess())
                    .stream().mapToInt(net.minecraft.world.item.ItemStack::getCount).sum();
            helper.assertTrue(state.mag == (success ? 0 : 6)
                            && reserve == (success ? available - 6 : available),
                    "r1614 hip reload is all-or-nothing for available=" + available);
            helper.assertTrue(com.mechaniciancombat.item.GunAmmoData.savedMagazineCount(gun)
                            == (success ? 0 : 6),
                    "magazine state persisted incorrectly for available=" + available);
            helper.assertTrue((state.reloadUntil > helper.getLevel().getGameTime()) == success,
                    "reload animation must start only for a complete magazine reserve");
        }
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 20)
    public static void partialReloadKeepsLoadedRoundsAndAmmoData(GameTestHelper helper) {
        var player = GameTestFixtures.player(helper, "partial_topup");
        var gun = new net.minecraft.world.item.ItemStack(ModRegistries.BOWGUN.get());
        var ring = net.minecraft.core.NonNullList.withSize(com.mechaniciancombat.item.GunAmmoData.SIZE, net.minecraft.world.item.ItemStack.EMPTY);
        ring.set(0, new net.minecraft.world.item.ItemStack(com.mechaniciancombat.TkGunServer.BOLT, 1));
        com.mechaniciancombat.item.GunAmmoData.save(gun, ring, 0, helper.getLevel().registryAccess());
        com.mechaniciancombat.item.GunAmmoData.saveMagazine(gun, 4, "tkgun:bolt"); // 2 already loaded
        GameTestFixtures.holdHeavyGun(player, gun);
        com.mechaniciancombat.TkGunServer.reload(player);
        var state = com.mechaniciancombat.TkGunServer.state(player);
        helper.assertTrue(state.mag == 4 && com.mechaniciancombat.item.GunAmmoData.savedMagazineCount(gun) == 4,
                "insufficient reserve must keep the existing loaded rounds");
        helper.assertTrue(com.mechaniciancombat.item.GunAmmoData.read(gun, helper.getLevel().registryAccess()).get(0).getCount() == 1,
                "failed reload must not consume the available reserve");
        helper.assertTrue(state.reloadUntil <= helper.getLevel().getGameTime(),
                "failed reload must not start the reload animation");
        ring.set(0, new net.minecraft.world.item.ItemStack(com.mechaniciancombat.TkGunServer.BOLT, 4));
        com.mechaniciancombat.item.GunAmmoData.save(gun, ring, 0, helper.getLevel().registryAccess());
        com.mechaniciancombat.TkGunServer.reload(player);
        helper.assertTrue(state.mag == 0
                        && com.mechaniciancombat.item.GunAmmoData.savedMagazineCount(gun) == 0
                        && state.reloadUntil > helper.getLevel().getGameTime(),
                "exactly the missing four rounds must complete the refill");
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 20)
    public static void focusReloadAcceptsPartialReserve(GameTestHelper helper) {
        var player = GameTestFixtures.player(helper, "partial_focus");
        var gun = new net.minecraft.world.item.ItemStack(ModRegistries.BOWGUN.get());
        var ring = net.minecraft.core.NonNullList.withSize(com.mechaniciancombat.item.GunAmmoData.SIZE, net.minecraft.world.item.ItemStack.EMPTY);
        ring.set(0, new net.minecraft.world.item.ItemStack(com.mechaniciancombat.TkGunServer.BOLT, 3));
        com.mechaniciancombat.item.GunAmmoData.save(gun, ring, 0, helper.getLevel().registryAccess());
        GameTestFixtures.holdHeavyGun(player, gun);
        var state = com.mechaniciancombat.TkGunServer.state(player);
        state.deployed = true;
        com.mechaniciancombat.TkGunServer.reload(player);
        helper.assertTrue(state.mag == 6 && state.reloadUntil <= helper.getLevel().getGameTime(),
                "focus reload must reject a partial hip magazine reserve");
        ring.set(0, new net.minecraft.world.item.ItemStack(com.mechaniciancombat.TkGunServer.BOLT, 6));
        com.mechaniciancombat.item.GunAmmoData.save(gun, ring, 0, helper.getLevel().registryAccess());
        com.mechaniciancombat.TkGunServer.reload(player);
        helper.assertTrue(state.mag == 0
                        && com.mechaniciancombat.item.GunAmmoData.savedMagazineCount(gun) == 0
                        && state.reloadUntil > helper.getLevel().getGameTime(),
                "focus reload must succeed with one complete hip magazine");
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 20)
    public static void partialReloadSwitchReturnsOldRounds(GameTestHelper helper) {
        var player = GameTestFixtures.player(helper, "partial_switch");
        var gun = new net.minecraft.world.item.ItemStack(ModRegistries.BOWGUN.get());
        var ring = net.minecraft.core.NonNullList.withSize(com.mechaniciancombat.item.GunAmmoData.SIZE, net.minecraft.world.item.ItemStack.EMPTY);
        ring.set(0, new net.minecraft.world.item.ItemStack(ModRegistries.BULLETS.get(0).get(), 6));
        com.mechaniciancombat.item.GunAmmoData.save(gun, ring, 0, helper.getLevel().registryAccess());
        com.mechaniciancombat.item.GunAmmoData.saveMagazine(gun, 4, "tkgun:bolt");
        GameTestFixtures.holdHeavyGun(player, gun);
        com.mechaniciancombat.TkGunServer.reload(player);
        var state = com.mechaniciancombat.TkGunServer.state(player);
        int refunded = com.mechaniciancombat.item.GunAmmoData.read(gun, helper.getLevel().registryAccess()).stream()
                .filter(s -> s.is(com.mechaniciancombat.TkGunServer.BOLT)).mapToInt(net.minecraft.world.item.ItemStack::getCount).sum();
        helper.assertTrue(state.mag == 0 && "tkgun:cutting_bolt".equals(state.magAmmo) && refunded == 2
                        && state.reloadUntil > helper.getLevel().getGameTime(),
                "switch must load a full new magazine and return both old rounds");
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 20)
    public static void ammoSwitchRollsBackWhenOldRoundsCannotFit(GameTestHelper helper) {
        var player = GameTestFixtures.player(helper, "partial_rollback");
        var gun = new net.minecraft.world.item.ItemStack(ModRegistries.BOWGUN.get());
        var cutting = ModRegistries.BULLETS.get(0).get();
        var ring = net.minecraft.core.NonNullList.withSize(com.mechaniciancombat.item.GunAmmoData.SIZE, net.minecraft.world.item.ItemStack.EMPTY);
        ring.set(0, new net.minecraft.world.item.ItemStack(cutting, 7));
        for (int slot = 1; slot < ring.size(); slot++) ring.set(slot, new net.minecraft.world.item.ItemStack(cutting, 64));
        com.mechaniciancombat.item.GunAmmoData.save(gun, ring, 0, helper.getLevel().registryAccess());
        com.mechaniciancombat.item.GunAmmoData.saveMagazine(gun, 4, "tkgun:bolt");
        GameTestFixtures.holdHeavyGun(player, gun);
        com.mechaniciancombat.TkGunServer.reload(player);
        var state = com.mechaniciancombat.TkGunServer.state(player);
        var after = com.mechaniciancombat.item.GunAmmoData.read(gun, helper.getLevel().registryAccess());
        helper.assertTrue(state.mag == 4 && "tkgun:bolt".equals(state.magAmmo)
                        && after.get(0).getCount() == 7 && after.get(1).getCount() == 64,
                "failed switch must restore the exact reserve and keep old rounds loaded");
        helper.assertTrue(state.reloadUntil <= helper.getLevel().getGameTime(), "failed switch must not start reload");
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 20)
    public static void rollRecoveryAllowsAim(GameTestHelper helper) {
        var level = helper.getLevel();
        var player = GameTestFixtures.player(helper, "roll_aim_test");
        var gun = new net.minecraft.world.item.ItemStack(ModRegistries.BOWGUN.get());
        GameTestFixtures.holdHeavyGun(player, gun);
        var state = com.mechaniciancombat.TkGunServer.state(player);
        long now = level.getGameTime();
        state.dashUntil = now + 60;
        state.state = com.mechaniciancombat.TkGun.State.ROLL;
        ModRegistries.BOWGUN.get().use(level, player, net.minecraft.world.InteractionHand.OFF_HAND);
        helper.assertTrue(!player.isUsingItem(), "aim must be blocked during the actual roll");
        state.state = com.mechaniciancombat.TkGun.State.ROLL_TO_IDLE;
        ModRegistries.BOWGUN.get().use(level, player, net.minecraft.world.InteractionHand.OFF_HAND);
        helper.assertTrue(!player.isUsingItem(),
                "roll recovery remains aim-locked while its dash window is active");
        state.state = com.mechaniciancombat.TkGun.State.IDLE;
        ModRegistries.BOWGUN.get().use(level, player, net.minecraft.world.InteractionHand.OFF_HAND);
        helper.assertTrue(!player.isUsingItem(), "active roll dash must still block aim");
        state.dashUntil = 0;
        ModRegistries.BOWGUN.get().use(level, player, net.minecraft.world.InteractionHand.OFF_HAND);
        helper.assertTrue(player.isUsingItem(), "aim must return after the roll dash expires");
        player.stopUsingItem();
        state.state = com.mechaniciancombat.TkGun.State.SLIDE;
        ModRegistries.BOWGUN.get().use(level, player, net.minecraft.world.InteractionHand.OFF_HAND);
        helper.assertTrue(!player.isUsingItem(), "slide must still block aiming");
        state.state = com.mechaniciancombat.TkGun.State.IDLE;
        state.aimLockUntil = now + 20;
        ModRegistries.BOWGUN.get().use(level, player, net.minecraft.world.InteractionHand.OFF_HAND);
        helper.assertTrue(!player.isUsingItem(), "explicit aim lock must block right-click aim");
        state.aimLockUntil = 0;
        ModRegistries.BOWGUN.get().use(level, player, net.minecraft.world.InteractionHand.OFF_HAND);
        helper.assertTrue(player.isUsingItem(), "aim must return once its lock expires");
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 20)
    public static void rollRecoveryAllowsFire(GameTestHelper helper) {
        var level = helper.getLevel();
        var player = GameTestFixtures.player(helper, "roll_fire_test");
        var gun = new net.minecraft.world.item.ItemStack(ModRegistries.BOWGUN.get());
        var ring = net.minecraft.core.NonNullList.withSize(com.mechaniciancombat.item.GunAmmoData.SIZE,
                net.minecraft.world.item.ItemStack.EMPTY);
        ring.set(0, new net.minecraft.world.item.ItemStack(com.mechaniciancombat.TkGunServer.BOLT, 4));
        com.mechaniciancombat.item.GunAmmoData.save(gun, ring, 0, level.registryAccess());
        com.mechaniciancombat.item.GunAmmoData.saveMagazine(gun, 4, "tkgun:bolt");
        GameTestFixtures.holdHeavyGun(player, gun);
        var state = com.mechaniciancombat.TkGunServer.state(player);
        long now = level.getGameTime();
        state.lastShotAt = now - 1;
        state.lastFireTick = now - 1;
        state.state = com.mechaniciancombat.TkGun.State.ROLL;
        state.aimLockUntil = now + 20;
        state.dashUntil = now + 60;
        GameTestFixtures.completeHipAimRaise(player);
        com.mechaniciancombat.TkGunServer.tryFire(player, false);
        helper.assertTrue(state.shotQueue.isEmpty() && state.mag == 4,
                "fire must be blocked during the roll itself");
        state.lastFireTick = now - 1;
        state.state = com.mechaniciancombat.TkGun.State.ROLL_TO_IDLE;
        com.mechaniciancombat.TkGunServer.tryFire(player, false);
        helper.assertTrue(state.shotQueue.isEmpty() && state.mag == 4,
                "r1614 roll recovery must not fire before returning to IDLE");
        state.lastFireTick = now - 1;
        state.state = com.mechaniciancombat.TkGun.State.IDLE;
        com.mechaniciancombat.TkGunServer.tryFire(player, false);
        helper.assertTrue(state.shotQueue.size() == 1 && state.mag == 5,
                "IDLE recovery must accept a shot while the aim transition is ready");
        com.mechaniciancombat.TkGunServer.tryFire(player, false);
        helper.assertTrue(state.shotQueue.size() == 1 && state.mag == 5,
                "a duplicate recovery trigger must not consume another round");
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 20)
    public static void hipFireDoesNotRequireAim(GameTestHelper helper) {
        var level = helper.getLevel();
        var player = GameTestFixtures.player(helper, "hip_fire_test");
        var gun = new net.minecraft.world.item.ItemStack(ModRegistries.BOWGUN.get());
        var ring = net.minecraft.core.NonNullList.withSize(com.mechaniciancombat.item.GunAmmoData.SIZE,
                net.minecraft.world.item.ItemStack.EMPTY);
        ring.set(0, new net.minecraft.world.item.ItemStack(com.mechaniciancombat.TkGunServer.BOLT, 4));
        com.mechaniciancombat.item.GunAmmoData.save(gun, ring, 0, level.registryAccess());
        com.mechaniciancombat.item.GunAmmoData.saveMagazine(gun, 4, "tkgun:bolt");
        GameTestFixtures.holdHeavyGun(player, gun);
        var state = com.mechaniciancombat.TkGunServer.state(player);
        long now = level.getGameTime();
        state.lastShotAt = now - 1;
        state.lastFireTick = now - 1;
        helper.assertTrue(!player.isUsingItem(), "test player must not be aiming");
        com.mechaniciancombat.TkGunServer.tryFire(player, false);
        helper.assertTrue(state.shotQueue.isEmpty() && state.mag == 4,
                "r1614 hip fire must require right-click aim before the trigger works");
        state.lastFireTick = now - 1;
        GameTestFixtures.completeHipAimRaise(player);
        com.mechaniciancombat.TkGunServer.tryFire(player, false);
        helper.assertTrue(state.shotQueue.size() == 1 && state.mag == 5,
                "raised hip fire must enqueue one shot and consume one round");
        helper.assertTrue(state.shotCycle == com.mechaniciancombat.TkGun.SHOT_CYCLE_TICKS,
                "hip fire must use the normal firing interval");
        com.mechaniciancombat.TkGunServer.tryFire(player, false);
        helper.assertTrue(state.shotQueue.size() == 1 && state.mag == 5,
                "duplicate trigger in the same tick must not consume another round");
        var lateAimPlayer = GameTestFixtures.player(helper, "hip_raise_gate");
        var lateGun = new net.minecraft.world.item.ItemStack(ModRegistries.BOWGUN.get());
        com.mechaniciancombat.item.GunAmmoData.save(lateGun, ring, 0, level.registryAccess());
        com.mechaniciancombat.item.GunAmmoData.saveMagazine(lateGun, 4, "tkgun:bolt");
        GameTestFixtures.holdHeavyGun(lateAimPlayer, lateGun);
        lateAimPlayer.startUsingItem(net.minecraft.world.InteractionHand.OFF_HAND);
        var lateState = com.mechaniciancombat.TkGunServer.state(lateAimPlayer);
        lateState.lastShotAt = now - 1;
        lateState.lastFireTick = now - 1;
        com.mechaniciancombat.TkGunServer.tryFire(lateAimPlayer, false);
        helper.assertTrue(lateState.shotQueue.isEmpty() && lateState.hipAimReadyAt > now,
                "hip trigger must wait for the authored raise transition");
        lateState.hipAimReadyAt = now - 1;
        lateState.lastFireTick = now - 1;
        lateState.lastShotAt = now - 1;
        com.mechaniciancombat.TkGunServer.tryFire(lateAimPlayer, false);
        helper.assertTrue(lateState.shotQueue.size() == 1,
                "hip trigger must work after the raise transition finishes");
        state.shotQueue.clear();
        state.shotAnimating = false;
        state.overheatUntil = now + 20;
        state.lastFireTick = now - 1;
        com.mechaniciancombat.TkGunServer.tryFire(player, false);
        helper.assertTrue(state.shotQueue.isEmpty(),
                "overheat must block hip fire");
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 20)
    public static void r396ContentIsRegistered(GameTestHelper helper) {
        helper.assertTrue(ForgeRegistries.ENTITY_TYPES.containsKey(id("molten_golem")),
                "r396 molten golem entity is missing");
        for (String item : new String[]{"summon_antenna",
                "backpack_cooldown_reset", "entity_removal_tool"}) {
            helper.assertTrue(ForgeRegistries.ITEMS.containsKey(id(item)), "Missing r396 item " + item);
        }
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 20)
    public static void r396StatePacketsRoundTrip(GameTestHelper helper) {
        var expected = new GunStatePayload(
                123, (byte) 7, 11, 75, 3, 6,
                true, true, 19, true, true,
                60, 20, 100, "tkgun:explosive_bolt", 39, 6, 10, 10,
                true, false, true, false, true, true,
                true, true, true, false, true, false,
                2, true, false, true, false, false, 1, true);
        FriendlyByteBuf buf = new FriendlyByteBuf(Unpooled.buffer());
        try {
            GunStatePayload.CODEC.encoder().accept(expected, buf);
            helper.assertTrue(expected.equals(GunStatePayload.CODEC.decoder().apply(buf)),
                    "r396 state fields were lost or reordered");
            helper.assertTrue(buf.readableBytes() == 0, "state packet left unread bytes");
            for (int phase = 5; phase <= 9; phase++) {
                var status = new CombatBackpackStatusPayload(123, 456, phase, 0, 60,
                        3, 0, 28, false, new int[]{1, 2});
                buf.clear();
                CombatBackpackStatusPayload.CODEC.encoder().accept(status, buf);
                var packed = CombatBackpackStatusPayload.CODEC.decoder().apply(buf);
                helper.assertTrue(status.ownerEntityId() == packed.ownerEntityId()
                                && status.targetEntityId() == packed.targetEntityId()
                                && status.phase() == packed.phase()
                                && status.charges() == packed.charges()
                                && status.remainingTicks() == packed.remainingTicks()
                                && status.launcherType() == packed.launcherType()
                                && status.missilePhase() == packed.missilePhase()
                                && status.jumpEnergyPixels() == packed.jumpEnergyPixels()
                                && status.jumpEnergyLocked() == packed.jumpEnergyLocked()
                                && java.util.Arrays.equals(status.missileTargetIds(),
                                        packed.missileTargetIds()),
                        "summon phase did not round trip: " + phase);
            }
        } finally { buf.release(); }
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 20)
    public static void golemKeepsOwnerAndAttackStateOnReload(GameTestHelper helper) {
        var level = helper.getLevel();
        MoltenGolemEntity golem = ModRegistries.MOLTEN_GOLEM.get().create(level);
        helper.assertTrue(golem != null && golem.getMaxHealth() == 400.0F, "golem attributes must be 400 HP");
        UUID owner = UUID.randomUUID();
        golem.setSummoner(owner);
        CompoundTag saved = new CompoundTag();
        golem.saveWithoutId(saved);
        helper.assertTrue(saved.getInt("SummonTicks") == 70, "landing duration changed");
        saved.putInt("SummonTicks", 0);
        saved.putString("AttackKind", "ATK3");
        saved.putInt("AttackElapsed", 38);
        saved.putBoolean("AttackDamageDone", true);
        saved.putInt("Atk2Cooldown", 100);
        saved.putInt("Atk3Cooldown", 400);
        MoltenGolemEntity restored = ModRegistries.MOLTEN_GOLEM.get().create(level);
        restored.load(saved);
        CompoundTag after = new CompoundTag();
        restored.saveWithoutId(after);
        helper.assertTrue(restored.isSummonedBy(owner), "summoner UUID was lost");
        helper.assertTrue(restored.isCombatAttacking(), "attack state was lost");
        for (String key : new String[]{"Owner", "SummonTicks", "AttackKind", "AttackElapsed",
                "AttackDamageDone", "Atk2Cooldown", "Atk3Cooldown", "VisualState"}) {
            helper.assertTrue(saved.get(key).equals(after.get(key)), "NBT changed on reload: " + key);
        }
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 20)
    public static void golemThirdAttackDamagesOnceAtFrame38(GameTestHelper helper) {
        var level = helper.getLevel();
        var position = helper.absolutePos(new BlockPos(8, 3, 8));
        MoltenGolemEntity golem = ModRegistries.MOLTEN_GOLEM.get().create(level);
        golem.moveTo(position.getX(), position.getY(), position.getZ(), 0, 0);
        CompoundTag ready = new CompoundTag();
        golem.saveWithoutId(ready);
        ready.putInt("SummonTicks", 0);
        golem.load(ready);
        var target = EntityType.ZOMBIE.create(level);
        target.moveTo(position.getX(), position.getY(), position.getZ() + 2, 0, 0);
        target.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000);
        target.getAttribute(Attributes.ARMOR).setBaseValue(0);
        target.setHealth(1000);
        target.setNoAi(true);
        level.addFreshEntity(target);
        golem.setTarget(target);
        helper.assertTrue(golem.doHurtTarget(target), "golem did not begin its first attack");
        for (int tick = 0; tick < 37; tick++) golem.tick();
        helper.assertTrue(target.getHealth() == 1000, "damage arrived before frame 38");
        golem.tick();
        helper.assertTrue(target.getHealth() == 985, "ATK3 must deal 15 damage at frame 38");
        CompoundTag saved = new CompoundTag();
        golem.saveWithoutId(saved);
        MoltenGolemEntity restored = ModRegistries.MOLTEN_GOLEM.get().create(level);
        restored.load(saved);
        restored.setTarget(target);
        for (int tick = 0; tick < 19; tick++) {
            target.invulnerableTime = 0;
            restored.tick();
        }
        helper.assertTrue(target.getHealth() == 985, "reloaded attack applied damage twice");
        target.discard();
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 20)
    public static void antennaSummonsAndReusesOwnedGolem(GameTestHelper helper) throws Exception {
        var level = helper.getLevel();
        var owner = GameTestFixtures.player(helper, "r396_summoner");
        var pos = helper.absolutePos(new BlockPos(8, 3, 8));
        owner.moveTo(pos.getX(), pos.getY(), pos.getZ(), 180, 0);
        owner.setOnGround(true);
        var suit = new net.minecraft.world.item.ItemStack(ModRegistries.HERALD_UNDERSUIT.get());
        com.mechaniciancombat.item.BackpackUpgradeData.installCore(suit);
        com.mechaniciancombat.item.BackpackUpgradeData.setLauncherType(suit,
                com.mechaniciancombat.item.BackpackUpgradeData.LauncherType.SUMMON_ANTENNA);
        com.mechaniciancombat.item.BackpackUpgradeData.setGolemCapsule(suit, true);
        GameTestFixtures.equipFullSuit(owner, suit);
        helper.assertTrue(com.mechaniciancombat.item.BackpackPlatform.stack(owner).is(ModRegistries.HERALD_UNDERSUIT.get()),
                "summon antenna must use the equipped Herald suit controller");
        var eye = owner.getEyePosition();
        var payload = new com.mechaniciancombat.net.CombatBackpackFirePayload(pos.getX(), pos.getY(), pos.getZ(),
                eye.x, eye.y, eye.z, 180, 0, 0.01, 0.01);
        var server = com.mechaniciancombat.TkGunServer.class;
        var stateMethod = server.getDeclaredMethod("backpackState", net.minecraft.server.level.ServerPlayer.class, long.class);
        stateMethod.setAccessible(true);
        var action = server.getDeclaredMethod("handleBackpackAction", net.minecraft.server.level.ServerPlayer.class,
                com.mechaniciancombat.net.CombatBackpackFirePayload.class);
        action.setAccessible(true);
        long now = level.getGameTime();
        Object state = stateMethod.invoke(null, owner, now);
        var chargeClass = state.getClass();
        var ready = chargeClass.getDeclaredField("summonReadyUntil"); ready.setAccessible(true);
        var cast = chargeClass.getDeclaredField("summonCastUntil"); cast.setAccessible(true);
        var cooldown = chargeClass.getDeclaredField("cooldownUntil"); cooldown.setAccessible(true);
        var golemCooldown = chargeClass.getDeclaredField("heraldGolemCooldownUntil");
        golemCooldown.setAccessible(true);
        var tick = server.getDeclaredMethod("tickSummonAntenna", net.minecraft.server.level.ServerPlayer.class, chargeClass, long.class);
        tick.setAccessible(true);
        com.mechaniciancombat.TkGunServer.clearBackpackCooldown(owner);
        action.invoke(null, owner, payload);
        helper.assertTrue(ready.getLong(state) == now + 20, "antenna preparation must last 20 ticks");
        // Advance the controller clock without changing the shared GameTest world clock.
        ready.setLong(state, Math.max(1, now - 1));
        action.invoke(null, owner, payload);
        helper.assertTrue(cast.getLong(state) == now + 60, "antenna cast must last 60 ticks");
        tick.invoke(null, owner, state, now + 60);
        java.util.List<MoltenGolemEntity> owned = new java.util.ArrayList<>();
        for (var entity : level.getAllEntities()) {
            if (entity instanceof MoltenGolemEntity golem && golem.isSummonedBy(owner.getUUID())) owned.add(golem);
        }
        helper.assertTrue(owned.size() == 1, "antenna must spawn exactly one owned golem");
        var first = owned.get(0);
        helper.assertTrue(golemCooldown.getLong(state) == now + 60 + 300,
                "successful summon must enter the 300-tick golem cooldown");
        helper.assertTrue(cooldown.getLong(state) == now + 60 + 30,
                "successful summon must enter the 30-tick antenna brief cooldown");
        first.setHealth(200);
        com.mechaniciancombat.TkGunServer.clearBackpackCooldown(owner);
        action.invoke(null, owner, payload);
        ready.setLong(state, Math.max(1, now - 1));
        action.invoke(null, owner, payload);
        tick.invoke(null, owner, state, now + 60);
        int count = 0;
        for (var entity : level.getAllEntities()) {
            if (entity instanceof MoltenGolemEntity golem && golem.isSummonedBy(owner.getUUID())) {
                count++;
                helper.assertTrue(golem.getUUID().equals(first.getUUID()), "resummon replaced the existing golem");
            }
        }
        helper.assertTrue(count == 1 && first.getHealth() == 280, "resummon must reuse and heal by 20% max HP");
        first.discard();
        helper.succeed();
    }
    private static ResourceLocation id(String name) { return new ResourceLocation("tkgun", name); }

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void autoTurretReacquiresAndCompletesCooldown(GameTestHelper helper) throws Exception {
        var level = helper.getLevel();
        var owner = GameTestFixtures.player(helper, "turret_cycle");
        var pos = helper.absolutePos(new BlockPos(8, 3, 8));
        owner.moveTo(pos.getX(), pos.getY(), pos.getZ(), 0, 0);
        owner.setOnGround(true);
        var suit = new net.minecraft.world.item.ItemStack(ModRegistries.GUNNER_UNDERSUIT.get());
        com.mechaniciancombat.item.BackpackUpgradeData.installCore(suit);
        com.mechaniciancombat.item.BackpackUpgradeData.setLauncherType(suit,
                com.mechaniciancombat.item.BackpackUpgradeData.LauncherType.AUTO);
        com.mechaniciancombat.item.BackpackAmmoData.setStored(suit,
                new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.FIREWORK_ROCKET, 16),
                level.registryAccess());
        GameTestFixtures.equipFullSuit(owner, suit);
        var first = EntityType.ZOMBIE.create(level);
        var second = EntityType.ZOMBIE.create(level);
        first.moveTo(pos.getX(), pos.getY(), pos.getZ() + 3, 0, 0);
        second.moveTo(pos.getX() + 2, pos.getY(), pos.getZ() + 6, 0, 0);
        first.setNoAi(true); second.setNoAi(true);
        level.addFreshEntity(first); level.addFreshEntity(second);
        var server = com.mechaniciancombat.TkGunServer.class;
        var action = server.getDeclaredMethod("handleBackpackAction", net.minecraft.server.level.ServerPlayer.class,
                com.mechaniciancombat.net.CombatBackpackFirePayload.class);
        action.setAccessible(true);
        var stateMethod = server.getDeclaredMethod("backpackState", net.minecraft.server.level.ServerPlayer.class, long.class);
        stateMethod.setAccessible(true);
        long now = level.getGameTime();
        Object state = stateMethod.invoke(null, owner, now);
        var cls = state.getClass();
        var tick = server.getDeclaredMethod("tickAutoBackpack", net.minecraft.server.level.ServerPlayer.class, cls, long.class);
        tick.setAccessible(true);
        var charges = cls.getDeclaredField("charges"); charges.setAccessible(true);
        var active = cls.getDeclaredField("autoActive"); active.setAccessible(true);
        var target = cls.getDeclaredField("targetEntityId"); target.setAccessible(true);
        var cooldown = cls.getDeclaredField("cooldownUntil"); cooldown.setAccessible(true);
        var updateView = server.getDeclaredMethod("updateBackpackAim", net.minecraft.server.level.ServerPlayer.class, cls,
                double.class, double.class, double.class, double.class, double.class, long.class);
        var visible = server.getDeclaredMethod("autoTargetVisible", net.minecraft.server.level.ServerPlayer.class,
                net.minecraft.world.entity.LivingEntity.class, cls, long.class);
        updateView.setAccessible(true); visible.setAccessible(true);
        var eye = owner.getEyePosition();
        var payload = new com.mechaniciancombat.net.CombatBackpackFirePayload(eye.x, eye.y, eye.z + 0.5,
                eye.x, eye.y, eye.z, 0, 0, 1, 1);
        try {
            action.invoke(null, owner, payload);
            helper.assertTrue(charges.getInt(state) == 9 && target.getInt(state) == first.getId(),
                    "first shot must select the nearest target and consume one charge");
            updateView.invoke(null, owner, state, eye.x, eye.y, eye.z, 180.0D, 0.0D, now);
            helper.assertTrue(!(Boolean) visible.invoke(null, owner, first, state, now), "target behind camera must not be visible");
            updateView.invoke(null, owner, state, eye.x, eye.y, eye.z, 0.0D, 0.0D, now);
            helper.assertTrue((Boolean) visible.invoke(null, owner, first, state, now), "target in front of camera must be visible");
            helper.assertTrue((Boolean) visible.invoke(null, owner, first, state, now + 21),
                    "stale camera data must fall back to the player's own view");
            first.discard();
            tick.invoke(null, owner, state, now + 1);
            helper.assertTrue(target.getInt(state) == second.getId() && charges.getInt(state) == 9,
                    "removed target must be replaced without an early shot");

            for (int shot = 1; shot < 10; shot++) {
                long shotTime = now + shot * 30L;
                updateView.invoke(null, owner, state, eye.x, eye.y, eye.z, 0.0D, 0.0D, shotTime);
                tick.invoke(null, owner, state, shotTime);
            }
            helper.assertTrue(charges.getInt(state) == 0
                            && com.mechaniciancombat.item.BackpackAmmoData.stored(owner).getCount() == 6,
                    "ten shots must consume ten stored rockets and enter cooldown");
            long end = cooldown.getLong(state);
            helper.assertTrue(end == now + 270L
                            + com.mechaniciancombat.item.ArmorUpgradeData.GUNNER_BASE_COOLDOWN_TICKS,
                    "depleted auto turret must enter the authored 120-tick cooldown");
            tick.invoke(null, owner, state, end - 1);
            helper.assertTrue(charges.getInt(state) == 0, "cooldown must not finish early");
            tick.invoke(null, owner, state, end);
            helper.assertTrue(cooldown.getLong(state) == 0 && charges.getInt(state) == 9,
                    "cooldown must restore all charges and immediately resume the active turret");
            helper.assertTrue(com.mechaniciancombat.item.BackpackAmmoData.stored(owner).getCount() == 5,
                    "resumed turret must consume one of the six remaining rockets");
        } finally {
            first.discard(); second.discard();
            var clear = server.getDeclaredMethod("clearBackpackState", net.minecraft.server.level.ServerPlayer.class);
            clear.setAccessible(true); clear.invoke(null, owner);
        }
        helper.succeed();
    }
}

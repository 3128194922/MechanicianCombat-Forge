package com.mechaniciancombat.entity;

import com.mechaniciancombat.CombatTargeting;
import com.mechaniciancombat.TkGun;
import com.mechaniciancombat.TkGunServer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.phys.AABB;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.level.Level;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.core.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.core.animation.AnimatableManager;
import software.bernie.geckolib.core.animation.AnimationController;
import software.bernie.geckolib.core.animation.AnimationState;
import software.bernie.geckolib.core.object.PlayState;
import software.bernie.geckolib.core.animation.RawAnimation;
import software.bernie.geckolib.util.GeckoLibUtil;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.UUID;

/**
 * Invulnerable drop pod summoned by the Summon Antenna with a Fortress Dispatch
 * Capsule installed.
 *
 * <p>Plays the authored {@code landing} animation (3.25 s = 65 ticks), fires
 * the Molten Golem landing blast at the authored 0.125 s damage/impact keyframe,
 * then allows an empty-handed player to right-click to retrieve the stored
 * Fortress Destroyer Gun. Upon retrieval the {@code gun} bone group hides
 * immediately, the pod plays the 2-second {@code recycle} takeoff animation
 * (40 ticks), and fades out over the final 1 second (20 ticks) before discarding.
 * All authored sounds are played as detached world-positioned sound events so
 * they always finish playing even after an animation completes or the pod discards.
 */
public final class FortressDropPodEntity extends Entity implements GeoEntity {
	public static final int LANDING_TICKS = 65;
	public static final int DAMAGE_TICK = 3;
	public static final int RECYCLE_TICKS = 40;
	public static final int RECYCLE_FADE_TICKS = 20;
	public static final int RECYCLE_FADE_START_TICK =
			RECYCLE_TICKS - RECYCLE_FADE_TICKS;
	public static final int FADE_TICKS = RECYCLE_TICKS;
	private static final double LANDING_DAMAGE_RADIUS = 6.0D;
	private static final float LANDING_BURN_DAMAGE = 4.0F;
	private static final float LANDING_IGNITE_SECONDS = 4.0F;
	private static final int LANDING_BURN_INTERVAL_TICKS = 10;
	private static final double RECYCLE_KNOCKBACK_RADIUS = 6.0D;
	private static final double PUSH_OUT_RADIUS = 5.0D;
	private static final double PUSH_TARGET_RADIUS = 5.5D;
	private static final int PUSH_TICKS = 6;
	private static final int SOUND_EXPLOSION_TICK = 2;
	private static final int SOUND_DRILLING_TICK = 3;
	private static final int SOUND_MECH4_TICK = 40;
	private static final int SOUND_STEAM_TICK = 52;
	private static final int SOUND_RECYCLE_ROCKET1_TICK = 1;
	private static final int SOUND_RECYCLE_ROCKET2_TICK = 13;

	private static final SoundEvent EXPLOSION_SOUND =
			SoundEvent.createVariableRangeEvent(TkGun.SND_EXPLOSION1);
	private static final SoundEvent DRILLING_SOUND =
			SoundEvent.createVariableRangeEvent(TkGun.id("drop_pod_drilling"));
	private static final SoundEvent MECH4_SOUND =
			SoundEvent.createVariableRangeEvent(TkGun.SND_HUNTER_MECH4);
	private static final SoundEvent STEAM_SOUND =
			SoundEvent.createVariableRangeEvent(TkGun.id("helmet_steam_hiss"));
	private static final SoundEvent RELOAD2_SOUND =
			SoundEvent.createVariableRangeEvent(TkGun.id("reload2"));
	private static final SoundEvent ROCKET1_SOUND =
			SoundEvent.createVariableRangeEvent(TkGun.id("drop_pod_rocket_1"));
	private static final SoundEvent ROCKET2_SOUND =
			SoundEvent.createVariableRangeEvent(TkGun.id("drop_pod_rocket_2"));

	private static final EntityDataAccessor<Float> VISUAL_YAW =
			SynchedEntityData.defineId(FortressDropPodEntity.class,
					EntityDataSerializers.FLOAT);
	private static final EntityDataAccessor<Boolean> LANDED =
			SynchedEntityData.defineId(FortressDropPodEntity.class,
					EntityDataSerializers.BOOLEAN);
	private static final EntityDataAccessor<Boolean> GUN_TAKEN =
			SynchedEntityData.defineId(FortressDropPodEntity.class,
					EntityDataSerializers.BOOLEAN);
	private static final EntityDataAccessor<Integer> FADE_PROGRESS =
			SynchedEntityData.defineId(FortressDropPodEntity.class,
					EntityDataSerializers.INT);
	private static final EntityDataAccessor<Integer> GUN_VARIANT =
			SynchedEntityData.defineId(FortressDropPodEntity.class,
					EntityDataSerializers.INT);

	private static final RawAnimation LANDING =
			RawAnimation.begin().thenPlayAndHold("landing");
	private static final RawAnimation RECYCLE =
			RawAnimation.begin().thenPlayAndHold("recycle");

	private final AnimatableInstanceCache animationCache =
			GeckoLibUtil.createInstanceCache(this);
	private UUID ownerUuid;
	private ItemStack storedGun = ItemStack.EMPTY;
	private int landingElapsed;
	private int soundMask;
	private boolean impactTriggered;
	private int fadeElapsed;
	private final List<LandingPush> landingPushes = new ArrayList<>();

	private static final class LandingPush {
		private final UUID targetUuid;
		private final Vec3 direction;
		private final double speedPerTick;
		private int remainingTicks;

		private LandingPush(UUID targetUuid, Vec3 direction,
							double speedPerTick, int remainingTicks) {
			this.targetUuid = targetUuid;
			this.direction = direction;
			this.speedPerTick = speedPerTick;
			this.remainingTicks = remainingTicks;
		}
	}

	public FortressDropPodEntity(EntityType<? extends FortressDropPodEntity> type,
								 Level world) {
		super(type, world);
		setNoGravity(true);
		setInvulnerable(true);
	}

	public void setOwnerUUID(UUID ownerUuid) {
		this.ownerUuid = ownerUuid;
	}

	public UUID getOwnerUuid() {
		return ownerUuid;
	}

	public boolean isOwnedBy(UUID uuid) {
		return uuid != null && uuid.equals(ownerUuid);
	}

	public void setVisualYaw(float yaw) {
		entityData.set(VISUAL_YAW, Mth.wrapDegrees(yaw));
	}

	public float visualYaw() {
		float yaw = entityData.get(VISUAL_YAW);
		return Float.isFinite(yaw) ? yaw : Mth.wrapDegrees(getYRot());
	}

	public void setStoredGun(ItemStack stack) {
		this.storedGun = stack == null || stack.isEmpty()
				? ItemStack.EMPTY : stack.copyWithCount(1);
		entityData.set(GUN_VARIANT,
				com.mechaniciancombat.item.FortressCapsuleBindingData.gunVariant(this.storedGun));
	}

	public int gunVariant() {
		return entityData.get(GUN_VARIANT);
	}

	public UUID storedGunUuid() {
		return com.mechaniciancombat.item.FortressCapsuleBindingData.gunUuid(storedGun);
	}

	public boolean isLanded() {
		return entityData.get(LANDED);
	}

	public boolean isGunTaken() {
		return entityData.get(GUN_TAKEN);
	}

	/**
	 * Transfers the stored gun out of this pod (for re-deployment by the owner)
	 * without leaving duplicates.
	 */
	public ItemStack extractStoredGunForRedeploy() {
		if (isGunTaken()) {
			return ItemStack.EMPTY;
		}
		ItemStack result = storedGun.isEmpty()
				? new ItemStack(com.mechaniciancombat.item.FortressCapsuleBindingData
						.itemForVariant(gunVariant()))
				: storedGun.copyWithCount(1);
		storedGun = ItemStack.EMPTY;
		entityData.set(GUN_TAKEN, true);
		return result;
	}

	public float fadeAlpha(float partialTick) {
		if (!isGunTaken()) {
			return 1.0F;
		}
		int progress = entityData.get(FADE_PROGRESS);
		float elapsed = Math.min(RECYCLE_TICKS,
				progress + Mth.clamp(partialTick, 0.0F, 1.0F));
		if (elapsed <= RECYCLE_FADE_START_TICK) {
			return 1.0F;
		}
		float fadeProgress = (elapsed - RECYCLE_FADE_START_TICK)
				/ (float) RECYCLE_FADE_TICKS;
		return Mth.clamp(1.0F - fadeProgress, 0.0F, 1.0F);
	}

	@Override
	protected void defineSynchedData() {
		entityData.define(VISUAL_YAW, 0.0F);
		entityData.define(LANDED, false);
		entityData.define(GUN_TAKEN, false);
		entityData.define(FADE_PROGRESS, 0);
		entityData.define(GUN_VARIANT,
				com.mechaniciancombat.item.FortressCapsuleBindingData.VARIANT_FORTRESS);
	}

	@Override
	public void tick() {
		super.tick();
		setDeltaMovement(Vec3.ZERO);
		if (level().isClientSide()) {
			return;
		}
		tickLandingPushes();
		if (isGunTaken()) {
			fadeElapsed++;
			playRecycleSounds();
			entityData.set(FADE_PROGRESS, Math.min(RECYCLE_TICKS, fadeElapsed));
			if (fadeElapsed >= RECYCLE_TICKS) {
				discard();
			}
			return;
		}
		if (!isLanded()) {
			landingElapsed++;
			playLandingSounds();
			if (!impactTriggered && landingElapsed >= DAMAGE_TICK) {
				impactTriggered = true;
				performLandingExplosion();
			} else if (impactTriggered && landingElapsed > DAMAGE_TICK
					&& (landingElapsed - DAMAGE_TICK) % LANDING_BURN_INTERVAL_TICKS == 0) {
				applyLandingBurnZone();
			}
			if (landingElapsed >= LANDING_TICKS) {
				entityData.set(LANDED, true);
			}
		}
	}

	private void playLandingSounds() {
		if (landingElapsed >= SOUND_EXPLOSION_TICK && markSound(0)) {
			playPodSound(EXPLOSION_SOUND, 1.1F, 1.0F);
		}
		if (landingElapsed >= SOUND_DRILLING_TICK && markSound(1)) {
			playPodSound(DRILLING_SOUND, 1.0F, 1.0F);
		}
		if (landingElapsed >= SOUND_MECH4_TICK && markSound(2)) {
			playPodSound(MECH4_SOUND, 1.0F, 1.0F);
		}
		if (landingElapsed >= SOUND_STEAM_TICK && markSound(3)) {
			playPodSound(STEAM_SOUND, 1.0F, 1.0F);
		}
	}

	private void playRecycleSounds() {
		if (fadeElapsed >= SOUND_RECYCLE_ROCKET1_TICK && markSound(5)) {
			playPodSound(ROCKET1_SOUND, 1.0F, 1.0F);
		}
		if (fadeElapsed >= SOUND_RECYCLE_ROCKET2_TICK && markSound(6)) {
			playPodSound(ROCKET2_SOUND, 1.0F, 1.0F);
		}
	}

	private boolean markSound(int index) {
		int bit = 1 << index;
		if ((soundMask & bit) != 0) {
			return false;
		}
		soundMask |= bit;
		return true;
	}

	private void playPodSound(SoundEvent sound, float volume, float pitch) {
		level().playSound(null, getX(), getY(), getZ(),
				sound, SoundSource.PLAYERS, volume, pitch);
	}

	/**
	 * Impact explosion matching MoltenGolemEntity landing, plus vanilla mace
	 * dust-pillar particles and radial push moving entities within 5 blocks
	 * outside the 5-block radius.
	 */
	private void performLandingExplosion() {
		Vec3 center = position().add(0.0D, 1.0D, 0.0D);
		if (level() instanceof ServerLevel serverWorld) {
			// Vanilla mace smash dust-pillar effect on the impact block.
			serverWorld.levelEvent(2013, getOnPos(), 750);
		}
		double radius = LANDING_DAMAGE_RADIUS;
		AABB area = com.mechaniciancombat.util.BoxCompat.of(center, radius * 2.0D, radius * 2.0D, radius * 2.0D);
		Player owner = ownerPlayer();
		for (LivingEntity target : level().getEntitiesOfClass(LivingEntity.class, area,
				entity -> entity.isAlive() && !entity.isSpectator()
						&& !CombatTargeting.isGolem(entity)
						&& !isOwnerAllied(entity, owner))) {
			Vec3 targetCenter = target.getBoundingBox().getCenter();
			double distance = targetCenter.distanceTo(center);
			if (distance > radius) {
				continue;
			}
			double falloff = 1.0D - distance / radius;
			float damage = (float) (20.0D * falloff);
			target.setSecondsOnFire((int) (LANDING_IGNITE_SECONDS * 20.0F));
			if (damage > 0.0F) {
				DamageSource source = owner != null
						? damageSources().explosion(this, owner)
						: damageSources().generic();
				target.hurt(source, damage);
			}
			double dx = targetCenter.x - getX();
			double dz = targetCenter.z - getZ();
			double horizDist = Math.hypot(dx, dz);
			Vec3 horizontal = horizDist < 1.0E-4D
					? new Vec3(1.0D, 0.0D, 0.0D)
					: new Vec3(dx / horizDist, 0.0D, dz / horizDist);
			if (horizDist <= PUSH_OUT_RADIUS) {
				double travel = Math.max(0.5D, PUSH_TARGET_RADIUS - horizDist);
				double speedPerTick = travel / PUSH_TICKS;
				target.setDeltaMovement(
						horizontal.x * speedPerTick,
						Math.max(target.getDeltaMovement().y, 0.25D),
						horizontal.z * speedPerTick);
				target.hurtMarked = true;
				landingPushes.add(new LandingPush(
						target.getUUID(), horizontal, speedPerTick,
						PUSH_TICKS - 1));
			} else {
				target.knockback(1.4D * falloff, -horizontal.x, -horizontal.z);
			}
		}
	}

	/** Periodically ignites and burns hostile entities inside the landing damage zone. */
	private void applyLandingBurnZone() {
		Vec3 center = position().add(0.0D, 1.0D, 0.0D);
		double radius = LANDING_DAMAGE_RADIUS;
		AABB area = com.mechaniciancombat.util.BoxCompat.of(center, radius * 2.0D, radius * 2.0D, radius * 2.0D);
		Player owner = ownerPlayer();
		DamageSource burnSource = damageSources().inFire();
		for (LivingEntity target : level().getEntitiesOfClass(LivingEntity.class, area,
				entity -> entity.isAlive() && !entity.isSpectator()
						&& !CombatTargeting.isGolem(entity)
						&& !isOwnerAllied(entity, owner))) {
			if (target.getBoundingBox().getCenter().distanceTo(center) > radius) {
				continue;
			}
			target.setSecondsOnFire((int) (LANDING_IGNITE_SECONDS * 20.0F));
			target.hurt(burnSource, LANDING_BURN_DAMAGE);
		}
	}

	/** Triggers a single dust-pillar burst and knocks back surrounding entities on recycle start. */
	private void performRecycleBlast() {
		if (level() instanceof ServerLevel serverWorld) {
			serverWorld.levelEvent(2013, getOnPos(), 750);
		}
		Vec3 center = position().add(0.0D, 1.0D, 0.0D);
		double radius = RECYCLE_KNOCKBACK_RADIUS;
		AABB area = com.mechaniciancombat.util.BoxCompat.of(center, radius * 2.0D, radius * 2.0D, radius * 2.0D);
		Player owner = ownerPlayer();
		for (LivingEntity target : level().getEntitiesOfClass(LivingEntity.class, area,
				entity -> entity.isAlive() && !entity.isSpectator()
						&& !CombatTargeting.isGolem(entity)
						&& !isOwnerAllied(entity, owner))) {
			Vec3 targetCenter = target.getBoundingBox().getCenter();
			double distance = targetCenter.distanceTo(center);
			if (distance > radius) {
				continue;
			}
			double dx = targetCenter.x - getX();
			double dz = targetCenter.z - getZ();
			double horizDist = Math.hypot(dx, dz);
			double nx = horizDist < 1.0E-4D ? 1.0D : dx / horizDist;
			double nz = horizDist < 1.0E-4D ? 0.0D : dz / horizDist;
			double falloff = 1.0D - distance / radius;
			double strength = 0.5D + 1.3D * falloff;
			target.knockback(strength, -nx, -nz);
			target.hurtMarked = true;
		}
	}

	private void tickLandingPushes() {
		if (landingPushes.isEmpty() || !(level() instanceof ServerLevel serverWorld)) {
			return;
		}
		Iterator<LandingPush> iterator = landingPushes.iterator();
		while (iterator.hasNext()) {
			LandingPush push = iterator.next();
			Entity entity = serverWorld.getEntity(push.targetUuid);
			if (!(entity instanceof LivingEntity living)
					|| !living.isAlive() || push.remainingTicks <= 0) {
				iterator.remove();
				continue;
			}
			double horizDist = Math.hypot(living.getX() - getX(), living.getZ() - getZ());
			if (horizDist >= PUSH_TARGET_RADIUS) {
				iterator.remove();
				continue;
			}
			Vec3 velocity = living.getDeltaMovement();
			living.setDeltaMovement(
					push.direction.x * push.speedPerTick,
					velocity.y,
					push.direction.z * push.speedPerTick);
			living.hurtMarked = true;
			push.remainingTicks--;
		}
	}

	private Player ownerPlayer() {
		if (ownerUuid == null || !(level() instanceof ServerLevel serverWorld)) {
			return null;
		}
		return serverWorld.getServer().getPlayerList().getPlayer(ownerUuid);
	}

	private boolean isOwnerAllied(LivingEntity entity, Player owner) {
		if (entity == null || !entity.isAlive() || entity.isSpectator()) {
			return false;
		}
		if (ownerUuid != null && ownerUuid.equals(entity.getUUID())) {
			return true;
		}
		if (owner != null && CombatTargeting.isFriendlyTo(entity, owner)) {
			return true;
		}
		return ownerUuid != null && entity instanceof TamableAnimal pet
				&& ownerUuid.equals(pet.getOwnerUUID());
	}

	@Override
	public InteractionResult interact(Player player, InteractionHand hand) {
		if (hand != InteractionHand.MAIN_HAND) {
			return InteractionResult.PASS;
		}
		if (!isLanded() || isGunTaken()) {
			return InteractionResult.PASS;
		}
		boolean offhandEmpty = player.getOffhandItem().isEmpty();
		boolean mainEmpty = player.getMainHandItem().isEmpty();
		if (!offhandEmpty && !mainEmpty) {
			return InteractionResult.PASS;
		}
		if (level().isClientSide()) {
			return InteractionResult.SUCCESS;
		}
		ItemStack reward = storedGun.isEmpty()
				? new ItemStack(com.mechaniciancombat.item.FortressCapsuleBindingData
						.itemForVariant(gunVariant()))
				: storedGun.copyWithCount(1);
		storedGun = ItemStack.EMPTY;
		// 优先直接装备至副手槽；若副手已有物品则放入空主手。
		player.setItemInHand(offhandEmpty ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND, reward);
		player.getInventory().setChanged();
		if (player instanceof ServerPlayer serverPlayer) {
			serverPlayer.containerMenu.broadcastChanges();
			if (offhandEmpty) {
				com.mechaniciancombat.TkGunServer.activateOffhandHeavyGun(serverPlayer);
			}
		}
		playPodSound(RELOAD2_SOUND, 0.9F, 1.05F);
		entityData.set(GUN_TAKEN, true);
		fadeElapsed = 0;
		entityData.set(FADE_PROGRESS, 0);
		performRecycleBlast();
		TkGun.LOGGER.info("[mechaniciancombat] 玩家 {} 从破垒重炮空降仓取出了破垒重炮 -> 隐藏枪体并播放 recycle 回收动画（尾段 1 秒淡出）",
				player.getName().getString());
		return InteractionResult.SUCCESS;
	}

	@Override
	public InteractionResult interactAt(Player player, Vec3 hitPos, InteractionHand hand) {
		return interact(player, hand);
	}

	@Override
	public boolean isPickable() {
		return !isRemoved() && !isGunTaken();
	}

	@Override
	public boolean isPushable() {
		return false;
	}

	@Override
	public boolean hurt(DamageSource source, float amount) {
		return false;
	}

	@Override
	public boolean isInvulnerableTo(DamageSource source) {
		return true;
	}

	@Override
	protected void readAdditionalSaveData(CompoundTag nbt) {
		if (nbt.contains("Owner")) {
			ownerUuid = NbtUtils.loadUUID(nbt.get("Owner"));
		} else {
			ownerUuid = null;
		}
		setVisualYaw(nbt.getFloat("VisualYaw"));
		landingElapsed = nbt.getInt("LandingElapsed");
		soundMask = nbt.getInt("SoundMask");
		impactTriggered = nbt.getBoolean("ImpactTriggered");
		boolean landed = nbt.getBoolean("Landed") || landingElapsed >= LANDING_TICKS;
		entityData.set(LANDED, landed);
		boolean taken = nbt.getBoolean("GunTaken");
		entityData.set(GUN_TAKEN, taken);
		fadeElapsed = nbt.getInt("FadeElapsed");
		entityData.set(FADE_PROGRESS, Math.min(FADE_TICKS, fadeElapsed));
		if (nbt.contains("StoredGun", Tag.TAG_COMPOUND)) {
			storedGun = ItemStack.of(nbt.getCompound("StoredGun"));
		} else {
			storedGun = ItemStack.EMPTY;
		}
		int variant = storedGun.isEmpty()
				? nbt.getInt("GunVariant")
				: com.mechaniciancombat.item.FortressCapsuleBindingData.gunVariant(storedGun);
		entityData.set(GUN_VARIANT, variant);
	}

	@Override
	protected void addAdditionalSaveData(CompoundTag nbt) {
		if (ownerUuid != null) {
			nbt.put("Owner", NbtUtils.createUUID(ownerUuid));
		}
		nbt.putFloat("VisualYaw", visualYaw());
		nbt.putInt("LandingElapsed", landingElapsed);
		nbt.putInt("SoundMask", soundMask);
		nbt.putBoolean("ImpactTriggered", impactTriggered);
		nbt.putBoolean("Landed", isLanded());
		nbt.putBoolean("GunTaken", isGunTaken());
		nbt.putInt("FadeElapsed", fadeElapsed);
		nbt.putInt("GunVariant", gunVariant());
		if (!storedGun.isEmpty()) {
			nbt.put("StoredGun", storedGun.save(new CompoundTag()));
		}
	}

	@Override
	public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
		controllers.add(new AnimationController<>(this, "drop_pod", 0,
				this::animationPredicate));
	}

	private PlayState animationPredicate(AnimationState<FortressDropPodEntity> state) {
		return state.setAndContinue(isGunTaken() ? RECYCLE : LANDING);
	}

	@Override
	public AnimatableInstanceCache getAnimatableInstanceCache() {
		return animationCache;
	}
}

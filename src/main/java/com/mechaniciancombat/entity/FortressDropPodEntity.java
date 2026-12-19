package com.mechaniciancombat.entity;

import com.mechaniciancombat.CombatTargeting;
import com.mechaniciancombat.TkGun;
import com.mechaniciancombat.item.FortressCapsuleBindingData;
import com.mechaniciancombat.registry.ModRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.core.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.core.animation.AnimationController;
import software.bernie.geckolib.core.animation.AnimationState;
import software.bernie.geckolib.core.animation.AnimatableManager;
import software.bernie.geckolib.core.animation.RawAnimation;
import software.bernie.geckolib.core.object.PlayState;
import software.bernie.geckolib.util.GeckoLibUtil;

import java.util.UUID;

/**
 * 破垒重炮空降仓（上游 r1391/r1421）。
 *
 * <p>landing 65 tick，落地第 3 tick 造成范围爆炸和击退；落地后空手右击取出
 * 已绑定的重炮，并播放 40 tick recycle 回收动画后消失。
 */
public final class FortressDropPodEntity extends Entity implements GeoEntity {
	public static final int LANDING_TICKS = 65;
	public static final int DAMAGE_TICK = 3;
	public static final int RECYCLE_TICKS = 40;
	public static final int RECYCLE_FADE_TICKS = 20;
	public static final int RECYCLE_FADE_START_TICK = RECYCLE_TICKS - RECYCLE_FADE_TICKS;
	private static final double LANDING_DAMAGE_RADIUS = 6.0D;
	private static final float LANDING_BURN_DAMAGE = 4.0F;
	private static final int LANDING_BURN_INTERVAL_TICKS = 10;
	private static final double RECYCLE_KNOCKBACK_RADIUS = 6.0D;
	private static final int SOUND_EXPLOSION_TICK = 2;
	private static final int SOUND_DRILLING_TICK = 3;
	private static final int SOUND_MECH4_TICK = 40;
	private static final int SOUND_STEAM_TICK = 52;
	private static final int SOUND_RECYCLE_ROCKET1_TICK = 1;
	private static final int SOUND_RECYCLE_ROCKET2_TICK = 13;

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
	private static final RawAnimation LANDING = RawAnimation.begin().thenPlayAndHold("landing");
	private static final RawAnimation RECYCLE = RawAnimation.begin().thenPlayAndHold("recycle");

	private final AnimatableInstanceCache animationCache = GeckoLibUtil.createInstanceCache(this);
	private UUID ownerUuid;
	private ItemStack storedGun = ItemStack.EMPTY;
	private int landingElapsed;
	private int soundMask;
	private boolean impactTriggered;
	private int fadeElapsed;

	public FortressDropPodEntity(EntityType<? extends FortressDropPodEntity> type, Level level) {
		super(type, level);
		setNoGravity(true);
		setInvulnerable(true);
	}

	public void setOwnerUuid(UUID ownerUuid) {
		this.ownerUuid = ownerUuid;
	}

	public UUID getOwnerUuid() {
		return ownerUuid;
	}

	public boolean isOwnedBy(UUID uuid) {
		return uuid != null && uuid.equals(ownerUuid);
	}

	public void setVisualYaw(float yaw) {
		entityData.set(VISUAL_YAW, net.minecraft.util.Mth.wrapDegrees(yaw));
	}

	public float visualYaw() {
		return entityData.get(VISUAL_YAW);
	}

	public void setStoredGun(ItemStack stack) {
		storedGun = stack == null || stack.isEmpty() ? ItemStack.EMPTY : stack.copyWithCount(1);
		entityData.set(GUN_VARIANT, FortressCapsuleBindingData.gunVariant(storedGun));
	}

	public int gunVariant() {
		return entityData.get(GUN_VARIANT);
	}

	public UUID storedGunUuid() {
		return FortressCapsuleBindingData.gunUuid(storedGun);
	}

	public boolean isLanded() {
		return entityData.get(LANDED);
	}

	public boolean isGunTaken() {
		return entityData.get(GUN_TAKEN);
	}

	public ItemStack extractStoredGunForRedeploy() {
		if (isGunTaken()) {
			return ItemStack.EMPTY;
		}
		ItemStack result = storedGun.isEmpty()
				? new ItemStack(FortressCapsuleBindingData.itemForVariant(gunVariant()))
				: storedGun.copyWithCount(1);
		storedGun = ItemStack.EMPTY;
		entityData.set(GUN_TAKEN, true);
		return result;
	}

	public float fadeAlpha(float partialTick) {
		if (!isGunTaken()) {
			return 1.0F;
		}
		float elapsed = Math.min(RECYCLE_TICKS,
				entityData.get(FADE_PROGRESS) + net.minecraft.util.Mth.clamp(partialTick, 0.0F, 1.0F));
		if (elapsed <= RECYCLE_FADE_START_TICK) {
			return 1.0F;
		}
		return net.minecraft.util.Mth.clamp(1.0F
				- (elapsed - RECYCLE_FADE_START_TICK) / (float) RECYCLE_FADE_TICKS, 0.0F, 1.0F);
	}

	@Override
	protected void defineSynchedData() {
		entityData.define(VISUAL_YAW, 0.0F);
		entityData.define(LANDED, false);
		entityData.define(GUN_TAKEN, false);
		entityData.define(FADE_PROGRESS, 0);
		entityData.define(GUN_VARIANT, FortressCapsuleBindingData.VARIANT_FORTRESS);
	}

	@Override
	public void tick() {
		super.tick();
		setDeltaMovement(Vec3.ZERO);
		if (level().isClientSide) {
			return;
		}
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
			playPodSound(TkGun.SND_EXPLOSION1, 1.1F);
		}
		if (landingElapsed >= SOUND_DRILLING_TICK && markSound(1)) {
			playPodSound(TkGun.SND_DROP_POD_DRILLING, 1.0F);
		}
		if (landingElapsed >= SOUND_MECH4_TICK && markSound(2)) {
			playPodSound(TkGun.SND_HUNTER_MECH4, 1.0F);
		}
		if (landingElapsed >= SOUND_STEAM_TICK && markSound(3)) {
			playPodSound(TkGun.SND_HELMET_STEAM_HISS, 1.0F);
		}
	}

	private void playRecycleSounds() {
		if (fadeElapsed >= SOUND_RECYCLE_ROCKET1_TICK && markSound(5)) {
			playPodSound(TkGun.SND_DROP_POD_ROCKET_1, 1.0F);
		}
		if (fadeElapsed >= SOUND_RECYCLE_ROCKET2_TICK && markSound(6)) {
			playPodSound(TkGun.SND_DROP_POD_ROCKET_2, 1.0F);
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

	private void playPodSound(net.minecraft.resources.ResourceLocation sound, float volume) {
		level().playSound(null, getX(), getY(), getZ(),
				SoundEvent.createVariableRangeEvent(sound), SoundSource.PLAYERS, volume, 1.0F);
	}

	private void performLandingExplosion() {
		Vec3 center = position().add(0.0D, 1.0D, 0.0D);
		if (level() instanceof ServerLevel server) {
			server.levelEvent(2013, blockPosition(), 750);
		}
		AABB area = new AABB(center, center).inflate(LANDING_DAMAGE_RADIUS);
		Player owner = ownerPlayer();
		for (LivingEntity target : level().getEntitiesOfClass(LivingEntity.class, area,
				entity -> entity.isAlive() && !entity.isSpectator()
						&& !CombatTargeting.isGolem(entity)
						&& !isOwnerAllied(entity, owner))) {
			double distance = target.getBoundingBox().getCenter().distanceTo(center);
			if (distance > LANDING_DAMAGE_RADIUS) {
				continue;
			}
			double falloff = 1.0D - distance / LANDING_DAMAGE_RADIUS;
			float damage = (float) (20.0D * falloff);
			target.setSecondsOnFire(4);
			if (damage > 0.0F) {
				target.hurt(owner != null ? damageSources().explosion(this, owner)
						: damageSources().generic(), damage);
			}
			Vec3 push = target.position().subtract(position());
			double horiz = Math.hypot(push.x, push.z);
			if (horiz < 1.0E-4D) {
				push = new Vec3(1.0D, 0.0D, 0.0D);
			} else {
				push = new Vec3(push.x / horiz, 0.0D, push.z / horiz);
			}
			target.push(push.x * (0.8D + 1.2D * falloff), 0.35D,
					push.z * (0.8D + 1.2D * falloff));
			target.hurtMarked = true;
		}
	}

	private void applyLandingBurnZone() {
		Vec3 center = position().add(0.0D, 1.0D, 0.0D);
		AABB area = new AABB(center, center).inflate(LANDING_DAMAGE_RADIUS);
		Player owner = ownerPlayer();
		for (LivingEntity target : level().getEntitiesOfClass(LivingEntity.class, area,
				entity -> entity.isAlive() && !entity.isSpectator()
						&& !CombatTargeting.isGolem(entity)
						&& !isOwnerAllied(entity, owner))) {
			if (target.getBoundingBox().getCenter().distanceTo(center)
					> LANDING_DAMAGE_RADIUS) {
				continue;
			}
			target.setSecondsOnFire(4);
			target.hurt(damageSources().onFire(), LANDING_BURN_DAMAGE);
		}
	}

	private void performRecycleBlast() {
		Vec3 center = position().add(0.0D, 1.0D, 0.0D);
		AABB area = new AABB(center, center).inflate(RECYCLE_KNOCKBACK_RADIUS);
		Player owner = ownerPlayer();
		for (LivingEntity target : level().getEntitiesOfClass(LivingEntity.class, area,
				entity -> entity.isAlive() && !entity.isSpectator()
						&& !CombatTargeting.isGolem(entity)
						&& !isOwnerAllied(entity, owner))) {
			Vec3 push = target.position().subtract(position());
			target.push(push.x * 0.8D, 0.4D, push.z * 0.8D);
			target.hurtMarked = true;
		}
	}

	private Player ownerPlayer() {
		if (!(level() instanceof ServerLevel server) || ownerUuid == null) {
			return null;
		}
		ServerPlayer player = server.getServer().getPlayerList().getPlayer(ownerUuid);
		return player != null && player.isAlive() ? player : null;
	}

	private boolean isOwnerAllied(LivingEntity entity, Player owner) {
		if (ownerUuid != null && ownerUuid.equals(entity.getUUID())) {
			return true;
		}
		return owner != null && CombatTargeting.isFriendlyTo(entity, owner);
	}

	@Override
	public InteractionResult interact(Player player, InteractionHand hand) {
		if (hand != InteractionHand.MAIN_HAND || !isLanded() || isGunTaken()
				|| !player.getMainHandItem().isEmpty()) {
			return InteractionResult.PASS;
		}
		if (level().isClientSide) {
			return InteractionResult.SUCCESS;
		}
		ItemStack reward = storedGun.isEmpty()
				? new ItemStack(FortressCapsuleBindingData.itemForVariant(gunVariant()))
				: storedGun.copyWithCount(1);
		storedGun = ItemStack.EMPTY;
		player.setItemInHand(InteractionHand.MAIN_HAND, reward);
		player.getInventory().setChanged();
		if (player instanceof ServerPlayer serverPlayer) {
			serverPlayer.containerMenu.broadcastChanges();
		}
		playPodSound(TkGun.SND_RELOAD2, 0.9F);
		entityData.set(GUN_TAKEN, true);
		fadeElapsed = 0;
		entityData.set(FADE_PROGRESS, 0);
		performRecycleBlast();
		return InteractionResult.SUCCESS;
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
	public boolean canBeCollidedWith() {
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
	protected void readAdditionalSaveData(CompoundTag tag) {
		ownerUuid = tag.hasUUID("Owner") ? tag.getUUID("Owner") : null;
		setVisualYaw(tag.getFloat("VisualYaw"));
		landingElapsed = tag.getInt("LandingElapsed");
		soundMask = tag.getInt("SoundMask");
		impactTriggered = tag.getBoolean("ImpactTriggered");
		entityData.set(LANDED, tag.getBoolean("Landed")
				|| landingElapsed >= LANDING_TICKS);
		entityData.set(GUN_TAKEN, tag.getBoolean("GunTaken"));
		fadeElapsed = tag.getInt("FadeElapsed");
		entityData.set(FADE_PROGRESS, Math.min(RECYCLE_TICKS, fadeElapsed));
		storedGun = tag.contains("StoredGun", 10)
				? ItemStack.of(tag.getCompound("StoredGun")) : ItemStack.EMPTY;
		entityData.set(GUN_VARIANT, storedGun.isEmpty()
				? tag.getInt("GunVariant")
				: FortressCapsuleBindingData.gunVariant(storedGun));
	}

	@Override
	protected void addAdditionalSaveData(CompoundTag tag) {
		if (ownerUuid != null) {
			tag.putUUID("Owner", ownerUuid);
		}
		tag.putFloat("VisualYaw", visualYaw());
		tag.putInt("LandingElapsed", landingElapsed);
		tag.putInt("SoundMask", soundMask);
		tag.putBoolean("ImpactTriggered", impactTriggered);
		tag.putBoolean("Landed", isLanded());
		tag.putBoolean("GunTaken", isGunTaken());
		tag.putInt("FadeElapsed", fadeElapsed);
		tag.putInt("GunVariant", gunVariant());
		if (!storedGun.isEmpty()) {
			tag.put("StoredGun", storedGun.save(new CompoundTag()));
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

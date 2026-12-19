package com.mechaniciancombat.entity;

import com.mechaniciancombat.CombatTargeting;
import com.mechaniciancombat.TkGunServer;
import com.mechaniciancombat.mixin.TridentEntityAccessor;
import com.mechaniciancombat.net.ModNetwork;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.world.entity.projectile.ThrownTrident;
import net.minecraft.world.item.ItemStack;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.core.registries.Registries;
import net.minecraft.core.Holder;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.AABB;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.level.Level;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

/**
 * 熔铁弩矢专用三叉戟实体：继承原版三叉戟的伤害、拾取、忠诚等逻辑，
 * 但使用独立的实体类型，以便客户端渲染资源模型。
 */
public class MoltenTridentEntity extends ThrownTrident {
	private static final int TURRET_PROJECTILE_LIFETIME_TICKS = 200;
	private static final EntityDataAccessor<Boolean> GUN_FIRED =
			SynchedEntityData.defineId(MoltenTridentEntity.class, EntityDataSerializers.BOOLEAN);
	private static final EntityDataAccessor<Boolean> STOPPED =
			SynchedEntityData.defineId(MoltenTridentEntity.class, EntityDataSerializers.BOOLEAN);
	private final Set<UUID> mechaniciancombat$hitEntities = new HashSet<>();
	private UUID turretOwnerUuid;
	private long turretExpireAt;
	private boolean mortarSubProjectile;

	public MoltenTridentEntity(EntityType<? extends MoltenTridentEntity> type, Level world) {
		super(type, world);
	}

	@Override
	protected void defineSynchedData() {
		super.defineSynchedData();
		entityData.define(GUN_FIRED, false);
		entityData.define(STOPPED, false);
	}

	public void setGunFired(boolean gunFired) {
		this.getEntityData().set(GUN_FIRED, gunFired);
	}

	public boolean isGunFired() {
		return this.getEntityData().get(GUN_FIRED);
	}

	public boolean isStopped() {
		return this.getEntityData().get(STOPPED);
	}

	public void setMortarSubProjectile(boolean mortarSubProjectile) {
		this.mortarSubProjectile = mortarSubProjectile;
	}

	public void setTurretProjectile(ServerPlayer owner) {
		turretOwnerUuid = owner.getUUID();
		turretExpireAt = owner.level().getGameTime()
				+ TURRET_PROJECTILE_LIFETIME_TICKS;
	}

	public boolean isTurretProjectile() {
		return turretOwnerUuid != null;
	}

	private void setStopped(boolean stopped) {
		this.getEntityData().set(STOPPED, stopped);
	}

	@Override
	protected EntityHitResult findHitEntity(Vec3 currentPosition,
			Vec3 nextPosition) {
		// 关闭原版单体碰撞，实体命中统一走下面的 3 格直径胶囊判定，才能穿透。
		return null;
	}

	@Override
	protected void onHitBlock(BlockHitResult blockHitResult) {
		boolean firstBlockHit = !isStopped();
		super.onHitBlock(blockHitResult);
		setStopped(true);
		if (firstBlockHit) {
			sendGunHitMarker(false);
		}
		if (isTurretProjectile()) {
			// Turret ammunition is transient and must never turn into a
			// persistent ground pickup.
			discard();
			return;
		}
		// 只在服务端判定一次；命中方块停止后 50% 消失，否则留在原地可拾取。
		if (!level().isClientSide && this.random.nextFloat() < 0.5F) {
			discard();
		}
	}

	@Override
	public void tick() {
		if (!level().isClientSide() && isTurretProjectile()
				&& shouldDiscardTurretProjectile()) {
			discard();
			return;
		}
		Vec3 before = this.position();
		super.tick();
		if (this.level().isClientSide || this.isRemoved()) {
			return;
		}
		Vec3 after = this.position();
		if (before.distanceToSqr(after) < 1.0E-8D) {
			return;
		}
		AABB search = new AABB(before, after).inflate(2.0D);
		for (Entity entity : this.level().getEntities(this, search,
				e -> e.isAlive() && !e.isSpectator() && e != this.getOwner()
						&& e.isPickable() && CombatTargeting.isTargetable(e)
						&& !(e instanceof HunterTurretEntity))) {
			if (this.mechaniciancombat$hitEntities.contains(entity.getUUID())) {
				continue;
			}
			if (mechaniciancombat$horizontalDistanceToSegment(
					entity.getBoundingBox().getCenter(), before, after) > 2.0D) {
				continue;
			}
			this.mechaniciancombat$hitEntities.add(entity.getUUID());
			Vec3 velocity = this.getDeltaMovement();
			this.onHitEntity(new EntityHitResult(entity, entity.getBoundingBox().getCenter()));
			sendGunHitMarker(true);
			if (isTurretProjectile()
					&& level() instanceof ServerLevel serverWorld) {
				Vec3 impact = entity.getBoundingBox().getCenter();
				SteelArrowImpactEntity effect =
						new SteelArrowImpactEntity(
								TkGunServer.STEEL_ARROW_IMPACT_ENTITY,
								serverWorld);
				effect.moveTo(
						impact.x, impact.y, impact.z, 0.0F, 0.0F);
				serverWorld.addFreshEntity(effect);
			}
			// onEntityHit 会设置 dealtDamage=true；穿透期间清掉，
			// 避免带忠诚附魔时第一只实体命中后立刻折返。
			((TridentEntityAccessor) (Object) this).mechaniciancombat$setDealtDamage(false);
			this.setDeltaMovement(velocity);
		}
	}

	private boolean shouldDiscardTurretProjectile() {
		if (!(level() instanceof ServerLevel world)
				|| turretOwnerUuid == null) {
			return true;
		}
		if (world.getGameTime() >= turretExpireAt) {
			return true;
		}
		ServerPlayer owner = world.getServer().getPlayerList()
				.getPlayer(turretOwnerUuid);
		if (owner == null || owner.serverLevel() != world) {
			return true;
		}
		int ownerChunkX = owner.blockPosition().getX() >> 4;
		int ownerChunkZ = owner.blockPosition().getZ() >> 4;
		int projectileChunkX = blockPosition().getX() >> 4;
		int projectileChunkZ = blockPosition().getZ() >> 4;
		int viewDistance = Math.max(1,
				world.getServer().getPlayerList().getViewDistance());
		return Math.max(Math.abs(projectileChunkX - ownerChunkX),
				Math.abs(projectileChunkZ - ownerChunkZ)) > viewDistance;
	}

	private void sendGunHitMarker(boolean entityHit) {
		if (level().isClientSide
				|| !(getOwner() instanceof ServerPlayer owner)) {
			return;
		}
		if (isGunFired()) {
			if (entityHit) {
				TkGunServer.sendHitConfirmation(owner, true,
						SoundEvents.TRIDENT_HIT.getLocation(), 1.0F, 2.0F);
			} else {
				TkGunServer.sendHitConfirmation(owner, true, null, 0.0F, 1.0F);
			}
		} else if (entityHit && !isTurretProjectile()
				&& this.distanceToSqr(owner) > 100.0D) {
			TkGunServer.sendHitConfirmation(owner, false,
					SoundEvents.TRIDENT_HIT.getLocation(), 1.0F, 1.0F);
		}
	}

	private static double mechaniciancombat$horizontalDistanceToSegment(Vec3 point, Vec3 start, Vec3 end) {
		Vec3 delta = end.subtract(start);
		double lengthSquared = delta.x * delta.x + delta.z * delta.z;
		if (lengthSquared < 1.0E-8D) {
			double dx = point.x - start.x;
			double dz = point.z - start.z;
			return Math.sqrt(dx * dx + dz * dz);
		}
		double t = Mth.clamp(
				((point.x - start.x) * delta.x + (point.z - start.z) * delta.z)
						/ lengthSquared,
				0.0D, 1.0D);
		double dx = point.x - (start.x + delta.x * t);
		double dz = point.z - (start.z + delta.z * t);
		return Math.sqrt(dx * dx + dz * dz);
	}

	@Override
	public void addAdditionalSaveData(CompoundTag nbt) {
		super.addAdditionalSaveData(nbt);
		nbt.putBoolean("TkGunFired", isGunFired());
		if (turretOwnerUuid != null) {
			nbt.put("TkGunTurretOwner",
					NbtUtils.createUUID(turretOwnerUuid));
		}
		nbt.putLong("TkGunTurretExpireAt", turretExpireAt);
	}

	@Override
	public void readAdditionalSaveData(CompoundTag nbt) {
		super.readAdditionalSaveData(nbt);
		setGunFired(nbt.getBoolean("TkGunFired"));
		turretOwnerUuid = nbt.contains("TkGunTurretOwner")
				? NbtUtils.loadUUID(nbt.get("TkGunTurretOwner")) : null;
		turretExpireAt = nbt.getLong("TkGunTurretExpireAt");
		setStopped(this.inGround);
	}

	public MoltenTridentEntity(EntityType<? extends MoltenTridentEntity> type, Level world,
							   LivingEntity owner, ItemStack stack) {
		super(type, world);
		this.setOwner(owner);
		ItemStack projectileStack = stack.copyWithCount(1);
		stripProjectileEnchantments(projectileStack);
		((TridentEntityAccessor) (Object) this)
				.mechaniciancombat$setTridentItem(projectileStack);
		this.moveTo(owner.getX(), owner.getEyeY() - 0.1D, owner.getZ(),
				owner.getYRot(), owner.getXRot());
		this.mechaniciancombat$syncStackData(projectileStack);
	}

	public ItemStack getWeaponItem() {
		ItemStack weapon = ((TridentEntityAccessor) (Object) this)
				.mechaniciancombat$getTridentItem();
		if (hasProjectileEnchantments(weapon)) {
			weapon = weapon.copy();
			stripProjectileEnchantments(weapon);
		}
		return weapon;
	}

	private static boolean hasProjectileEnchantments(ItemStack stack) {
		CompoundTag tag = stack.getTag();
		return tag != null && (tag.contains("Enchantments", 9)
				|| tag.contains("StoredEnchantments", 9));
	}

	private static void stripProjectileEnchantments(ItemStack stack) {
		CompoundTag tag = stack.getTag();
		if (tag == null) {
			return;
		}
		tag.remove("Enchantments");
		tag.remove("StoredEnchantments");
	}

	private void mechaniciancombat$syncStackData(ItemStack stack) {
		TridentEntityAccessor accessor = (TridentEntityAccessor) (Object) this;
		byte loyalty = (byte) Mth.clamp(
				EnchantmentHelper.getItemEnchantmentLevel(
						Enchantments.LOYALTY, stack),
				0, 127);
		this.getEntityData().set(TridentEntityAccessor.mechaniciancombat$getLoyaltyData(), loyalty);
		this.getEntityData().set(TridentEntityAccessor.mechaniciancombat$getEnchantedData(), stack.hasFoil());
	}

	@Override
	protected ItemStack getPickupItem() {
		return TkGunServer.BOLT == null ? ItemStack.EMPTY : new ItemStack(TkGunServer.BOLT);
	}

	@Override
	protected void onHitEntity(EntityHitResult result) {
		Entity hitEntity = result.getEntity();
		if (!CombatTargeting.isTargetable(hitEntity)) {
			return;
		}
		if (mortarSubProjectile && hitEntity instanceof LivingEntity living) {
			living.invulnerableTime = 0;
		}
		float totalHealthBefore = hitEntity instanceof LivingEntity living
				? living.getHealth() + living.getAbsorptionAmount() : Float.NaN;
		int hurtTimeBefore = hitEntity instanceof LivingEntity living
				? living.hurtTime : -1;
		super.onHitEntity(result);
		if (hitEntity instanceof LivingEntity living
				&& level() instanceof ServerLevel world
				&& (living.getHealth() + living.getAbsorptionAmount() < totalHealthBefore
				|| living.hurtTime > hurtTimeBefore || !living.isAlive())) {
			Vec3 impact = result.getLocation();
			TkGunServer.broadcastProjectileImpactFx(world,
					getOwner() instanceof ServerPlayer owner
							? owner : null,
					impact,
					com.mechaniciancombat.net.ProjectileImpactFxPayload.Kind
							.GRAPESHOT_IMPACT);
		}
		// 自定义实体类型不满足原版引雷的 direct_attacker=minecraft:trident 条件，这里补上。
		mechaniciancombat$applyChanneling(result.getEntity(), null, getWeaponItem());
	}

	protected void hitBlockEnchantmentEffects(ServerLevel world, BlockHitResult blockHitResult,
												ItemStack weaponStack) {
		// 不调用 vanilla 的 block-hit consumer；它可能触发 replace/discard，
		// 让自定义箭矢命中方块后随机消失。引雷效果由下面手动结算。
		mechaniciancombat$applyChanneling(null, blockHitResult, weaponStack);
	}

	private void mechaniciancombat$applyChanneling(Entity target, BlockHitResult blockHit, ItemStack weaponStack) {
		if (!(level() instanceof ServerLevel serverWorld) || !serverWorld.isThundering()) {
			return;
		}
		if (EnchantmentHelper.getItemEnchantmentLevel(
				Enchantments.CHANNELING, weaponStack) <= 0) {
			return;
		}
		BlockPos pos;
		if (target != null) {
			pos = target.blockPosition();
		} else if (blockHit != null
				&& serverWorld.getBlockState(blockHit.getBlockPos()).is(Blocks.LIGHTNING_ROD)) {
			pos = blockHit.getBlockPos();
		} else {
			return;
		}
		if (!serverWorld.canSeeSky(pos)) {
			return;
		}
		LightningBolt lightning = EntityType.LIGHTNING_BOLT.create(serverWorld);
		if (lightning != null) {
			lightning.moveTo(pos.getX() + 0.5D, pos.getY(), pos.getZ() + 0.5D,
					0.0F, 0.0F);
			serverWorld.addFreshEntity(lightning);
		}
		serverWorld.playSound(null, pos, SoundEvents.TRIDENT_THUNDER,
				SoundSource.PLAYERS, 5.0F, 1.0F);
	}
}

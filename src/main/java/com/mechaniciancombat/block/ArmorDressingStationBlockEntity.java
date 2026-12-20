package com.mechaniciancombat.block;

import net.minecraft.core.BlockPos;
import net.minecraft.core.NonNullList;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.vehicle.Minecart;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import software.bernie.geckolib.animatable.GeoBlockEntity;
import software.bernie.geckolib.core.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.core.animation.AnimationController;
import software.bernie.geckolib.core.animation.AnimatableManager;
import software.bernie.geckolib.core.animation.RawAnimation;
import software.bernie.geckolib.core.object.PlayState;
import software.bernie.geckolib.util.GeckoLibUtil;

import java.util.List;
import java.util.UUID;

/** Animated armor-dressing workstation and its backpack modification staging. */
public final class ArmorDressingStationBlockEntity extends BlockEntity
		implements GeoBlockEntity, BackpackWorkstationStorage {
	public static BlockEntityType<ArmorDressingStationBlockEntity> TYPE;
	private static final RawAnimation DRESSING =
			RawAnimation.begin().thenPlayAndHold("盔甲着装");
	private static final RawAnimation ACTIVE =
			RawAnimation.begin().thenPlayAndHold("激活");
	private final AnimatableInstanceCache animationCache =
			GeckoLibUtil.createInstanceCache(this);
	private final SimpleContainer backpackInventory =
			new SimpleContainer(SIZE) {
				@Override
				public void setChanged() {
					ArmorDressingStationBlockEntity.this.setChanged();
				}
			};
	private UUID dressingPlayer;
	private long dressingEndTick;
	private UUID seatEntityUuid;
	private long animationStartTick;
	private String dressingAnimation = "盔甲着装";
	private UUID backpackOwner;
	private UUID backpackBindingId;
	private BackpackBindingState backpackBindingState =
			BackpackBindingState.UNBOUND;

	public ArmorDressingStationBlockEntity(BlockPos pos, BlockState state) {
		super(TYPE, pos, state);
	}

	public Phase phase() {
		BlockState state = level == null ? getBlockState() : level.getBlockState(worldPosition);
		if (!state.hasProperty(ArmorDressingStationBlock.PHASE)) {
			return Phase.INACTIVE;
		}
		return Phase.from(state.getValue(ArmorDressingStationBlock.PHASE));
	}

	public UUID dressingPlayer() {
		return dressingPlayer;
	}

	public long dressingEndTick() {
		return dressingEndTick;
	}

	public void beginDressing(UUID player, long startTick, long endTick,
			UUID seatUuid, String animationName) {
		dressingPlayer = player;
		dressingEndTick = endTick;
		seatEntityUuid = seatUuid;
		dressingAnimation = animationName == null || animationName.isBlank()
				? "盔甲着装" : animationName;
		setPhase(Phase.DRESSING, startTick);
		setChanged();
	}

	public void finishDressing(UUID seatUuid) {
		dressingPlayer = null;
		dressingEndTick = 0L;
		seatEntityUuid = seatUuid;
		setPhase(Phase.ACTIVE, worldTime());
		setChanged();
	}

	public void cancelDressing() {
		dressingPlayer = null;
		dressingEndTick = 0L;
		discardSeatReference();
		setPhase(Phase.INACTIVE, worldTime());
		setChanged();
	}

	public UUID seatEntityUuid() {
		return seatEntityUuid;
	}

	public UUID backpackOwner() {
		return backpackOwner;
	}

	public UUID backpackBindingId() {
		return backpackBindingId;
	}

	public BackpackBindingState backpackBindingState() {
		return backpackBindingState;
	}

	public UUID bindBackpackOwner(UUID playerUuid) {
		if (playerUuid != null && playerUuid.equals(backpackOwner)) {
			return backpackBindingId;
		}
		backpackOwner = playerUuid;
		backpackBindingId = null;
		backpackBindingState = BackpackBindingState.UNBOUND;
		setChanged();
		return null;
	}

	public void markBackpackEquipped(UUID playerUuid, UUID bindingId) {
		backpackOwner = playerUuid;
		backpackBindingId = bindingId;
		backpackBindingState = BackpackBindingState.EQUIPPED;
		setChanged();
	}

	public void clearBackpackBinding() {
		backpackOwner = null;
		backpackBindingId = null;
		backpackBindingState = BackpackBindingState.UNBOUND;
		setChanged();
	}

	public long animationStartTick() {
		return animationStartTick;
	}

	public String dressingAnimation() {
		return dressingAnimation;
	}

	public double animationSeconds(float partialTick) {
		double elapsedTicks = Math.max(0L,
				worldTime() - animationStartTick()) + partialTick;
		return elapsedTicks / 20.0D;
	}

	public void clearSeat() {
		seatEntityUuid = null;
		setChanged();
	}

	public void discardSeatReference() {
		if (seatEntityUuid != null && level instanceof ServerLevel serverLevel) {
			Entity seat = serverLevel.getEntity(seatEntityUuid);
			if (seat instanceof Minecart minecart) {
				for (Entity passenger : List.copyOf(minecart.getPassengers())) {
					passenger.stopRiding();
				}
				minecart.discard();
			}
		}
		clearSeat();
	}

	public void serverTick() {
		if (!(level instanceof ServerLevel serverLevel)) {
			return;
		}
		if (phase() == Phase.DRESSING
				&& !ArmorDressingStationService.isRunning(serverLevel,
						worldPosition)) {
			cancelDressing();
			return;
		}
		if (seatEntityUuid == null) {
			return;
		}
		Entity entity = serverLevel.getEntity(seatEntityUuid);
		if (!(entity instanceof Minecart seat)) {
			clearSeat();
			return;
		}
		boolean tracked = ArmorDressingStationService.isTrackedSeat(
				serverLevel, seatEntityUuid);
		if (phase() == Phase.DRESSING && seat.isVehicle()) {
			return;
		}
		if (phase() != Phase.ACTIVE || !seat.isVehicle() || !tracked) {
			if (!tracked || phase() != Phase.ACTIVE) {
				for (Entity passenger : List.copyOf(seat.getPassengers())) {
					passenger.stopRiding();
				}
			}
			seat.discard();
			clearSeat();
		}
	}

	private void setPhase(Phase phase, long startTick) {
		if (level == null || level.isClientSide || phase() == phase) {
			return;
		}
		animationStartTick = Math.max(0L, startTick);
		level.setBlock(worldPosition,
				level.getBlockState(worldPosition).setValue(
						ArmorDressingStationBlock.PHASE, phase.ordinal()),
				Block.UPDATE_ALL);
		if (level instanceof ServerLevel serverLevel) {
			serverLevel.getChunkSource().blockChanged(worldPosition);
		}
	}

	private long worldTime() {
		return level == null ? animationStartTick() : level.getGameTime();
	}

	@Override
	public SimpleContainer backpackInventory() {
		return backpackInventory;
	}

	@Override
	public ItemStack backpackForDrops(Level level) {
		if (backpackOwner != null && level instanceof ServerLevel serverLevel) {
			var player = serverLevel.getServer().getPlayerList()
					.getPlayer(backpackOwner);
			if (player != null) {
				ItemStack equipped =
						BackpackWorkstationBinding.equipped(player);
				if (!equipped.isEmpty()) {
					return equipped;
				}
			}
		}
		return BackpackWorkstationStorage.super.backpackForDrops(level);
	}

	public void dropInventory(Level level, BlockPos pos) {
		dropBackpackInventory(level, pos);
		setChanged();
	}

	@Override
	public void load(CompoundTag nbt) {
		super.load(nbt);
		dressingPlayer = nbt.hasUUID("DressingPlayer")
				? nbt.getUUID("DressingPlayer") : null;
		dressingEndTick = nbt.getLong("DressingEndTick");
		seatEntityUuid = nbt.hasUUID("SeatEntity")
				? nbt.getUUID("SeatEntity") : null;
		animationStartTick = nbt.getLong("AnimationStartTick");
		dressingAnimation = nbt.contains("DressingAnimation")
				? nbt.getString("DressingAnimation") : "盔甲着装";
		backpackOwner = nbt.hasUUID("BackpackOwner")
				? nbt.getUUID("BackpackOwner") : null;
		backpackBindingId = nbt.hasUUID("BackpackBinding")
				? nbt.getUUID("BackpackBinding") : null;
		backpackBindingState = BackpackBindingState.from(
				nbt.getInt("BackpackBindingState"));
		NonNullList<ItemStack> loaded = NonNullList.withSize(
				backpackInventory.getContainerSize(), ItemStack.EMPTY);
		ContainerHelper.loadAllItems(nbt, loaded);
		for (int slot = 0; slot < loaded.size(); slot++) {
			backpackInventory.setItem(slot, loaded.get(slot));
		}
	}

	@Override
	protected void saveAdditional(CompoundTag nbt) {
		super.saveAdditional(nbt);
		if (dressingPlayer != null) {
			nbt.putUUID("DressingPlayer", dressingPlayer);
		}
		nbt.putLong("DressingEndTick", dressingEndTick);
		if (seatEntityUuid != null) {
			nbt.putUUID("SeatEntity", seatEntityUuid);
		}
		nbt.putLong("AnimationStartTick", animationStartTick);
		nbt.putString("DressingAnimation", dressingAnimation);
		if (backpackOwner != null) {
			nbt.putUUID("BackpackOwner", backpackOwner);
		}
		if (backpackBindingId != null) {
			nbt.putUUID("BackpackBinding", backpackBindingId);
		}
		nbt.putInt("BackpackBindingState", backpackBindingState.ordinal());
		NonNullList<ItemStack> saved = NonNullList.withSize(
				backpackInventory.getContainerSize(), ItemStack.EMPTY);
		for (int slot = 0; slot < saved.size(); slot++) {
			saved.set(slot, backpackInventory.getItem(slot));
		}
		ContainerHelper.saveAllItems(nbt, saved);
	}

	@Override
	public ClientboundBlockEntityDataPacket getUpdatePacket() {
		return ClientboundBlockEntityDataPacket.create(this);
	}

	@Override
	public CompoundTag getUpdateTag() {
		return saveWithoutMetadata();
	}

	@Override
	public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
		controllers.add(new AnimationController<>(this, "workstation", 0,
				state -> {
					state.getController().transitionLength(0);
					return switch (phase()) {
						case INACTIVE -> PlayState.STOP;
						case DRESSING -> state.setAndContinue(DRESSING);
						case ACTIVE -> state.setAndContinue(ACTIVE);
					};
				}));
	}

	@Override
	public AnimatableInstanceCache getAnimatableInstanceCache() {
		return animationCache;
	}

	public enum Phase {
		INACTIVE,
		DRESSING,
		ACTIVE;

		public static Phase from(int ordinal) {
			Phase[] values = values();
			return values[Math.max(0, Math.min(values.length - 1, ordinal))];
		}
	}

	public enum BackpackBindingState {
		UNBOUND,
		EQUIPPED,
		ROLLBACK;

		public static BackpackBindingState from(int ordinal) {
			BackpackBindingState[] values = values();
			return values[Math.max(0, Math.min(values.length - 1, ordinal))];
		}
	}
}

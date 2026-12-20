package com.mechaniciancombat.block;

import com.mechaniciancombat.item.MechanicianUndersuitItem;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.SmithingTableBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Authored block-form dressing station and combined workstation entry point. */
public final class ArmorDressingStationBlock extends SmithingTableBlock
		implements EntityBlock {
	public static final DirectionProperty FACING =
			BlockStateProperties.HORIZONTAL_FACING;
	public static final IntegerProperty PHASE = IntegerProperty.create(
			"phase", 0, ArmorDressingStationBlockEntity.Phase.values().length - 1);

	private static final VoxelShape BASE = Shapes.or(
			Block.box(0.0D, 0.0D, 0.0D, 16.0D, 2.0D, 16.0D));

	public ArmorDressingStationBlock(Properties properties) {
		super(properties);
		registerDefaultState(defaultBlockState()
				.setValue(FACING, Direction.NORTH)
				.setValue(PHASE,
						ArmorDressingStationBlockEntity.Phase.INACTIVE.ordinal()));
	}

	@Override
	protected void createBlockStateDefinition(
			StateDefinition.Builder<Block, BlockState> builder) {
		super.createBlockStateDefinition(builder);
		builder.add(FACING, PHASE);
	}

	@Override
	public BlockState getStateForPlacement(BlockPlaceContext context) {
		return defaultBlockState().setValue(FACING,
				context.getHorizontalDirection().getOpposite());
	}

	@Override
	public BlockState rotate(BlockState state, Rotation rotation) {
		return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
	}

	@Override
	public BlockState mirror(BlockState state, Mirror mirror) {
		return state.rotate(mirror.getRotation(state.getValue(FACING)));
	}

	@Override
	public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
		return new ArmorDressingStationBlockEntity(pos, state);
	}

	@Override
	public <T extends BlockEntity> BlockEntityTicker<T> getTicker(
			Level level, BlockState state, BlockEntityType<T> type) {
		if (level.isClientSide) {
			return null;
		}
		return (tickLevel, tickPos, tickState, blockEntity) -> {
			if (blockEntity instanceof ArmorDressingStationBlockEntity station) {
				station.serverTick();
			}
		};
	}

	@Override
	public InteractionResult use(BlockState state, Level level, BlockPos pos,
			Player player, InteractionHand hand, BlockHitResult hit) {
		if (!level.isClientSide && player instanceof ServerPlayer serverPlayer) {
			return interact(serverPlayer, level, pos, 0);
		}
		return InteractionResult.sidedSuccess(level.isClientSide);
	}

	private static InteractionResult interact(ServerPlayer player,
			Level level, BlockPos pos, int page) {
		if (!(level.getBlockEntity(pos)
				instanceof ArmorDressingStationBlockEntity station)) {
			return InteractionResult.PASS;
		}
		if (player.distanceToSqr(pos.getX() + 0.5D, pos.getY() + 0.5D,
				pos.getZ() + 0.5D) > 64.0D) {
			return InteractionResult.PASS;
		}
		if (station.phase() == ArmorDressingStationBlockEntity.Phase.DRESSING) {
			if (!ArmorDressingStationService.isRunning(
					(ServerLevel) level, pos)) {
				station.cancelDressing();
			}
			return InteractionResult.CONSUME;
		}
		if (station.phase() == ArmorDressingStationBlockEntity.Phase.INACTIVE) {
			if (MechanicianUndersuitItem.isWearingFullSet(player)) {
				ArmorDressingStationService.startArmoredEntry(player, station);
			} else {
				ArmorDressingStationService.start(player, station);
			}
			return InteractionResult.CONSUME;
		}
		if (!ArmorDressingStationService.isMounted(player)) {
			ArmorDressingStationService.mountExisting(player, station);
			return InteractionResult.CONSUME;
		}
		openPage(player, pos, page == 1 ? 1 : 0);
		return InteractionResult.CONSUME;
	}

	public static void interactExtended(ServerPlayer player, BlockPos pos,
			int page) {
		interact(player, player.serverLevel(), pos, page);
	}

	@Override
	public void onRemove(BlockState state, Level level, BlockPos pos,
			BlockState newState, boolean moved) {
		if (!state.is(newState.getBlock())) {
			if (level instanceof ServerLevel serverLevel) {
				ArmorDressingStationService.cancelAt(serverLevel, pos);
				if (level.getBlockEntity(pos)
						instanceof ArmorDressingStationBlockEntity station) {
					station.discardSeatReference();
					station.dropInventory(level, pos);
				}
			}
		}
		super.onRemove(state, level, pos, newState, moved);
	}

	public static void openPage(ServerPlayer player, BlockPos pos, int page) {
		if (!(player.level().getBlockState(pos).getBlock()
				instanceof ArmorDressingStationBlock)
				|| player.distanceToSqr(pos.getX() + 0.5D, pos.getY() + 0.5D,
						pos.getZ() + 0.5D) > 64.0D) {
			debugOpenPage(player, pos, "block-or-distance");
			return;
		}
		if (!(player.level().getBlockEntity(pos)
				instanceof ArmorDressingStationBlockEntity station)
				|| station.phase()
						!= ArmorDressingStationBlockEntity.Phase.ACTIVE) {
			debugOpenPage(player, pos, "phase");
			return;
		}
		if (!ArmorDressingStationService.isMounted(player)) {
			debugOpenPage(player, pos, "not-mounted");
			return;
		}
		player.closeContainer();
		BlockPos screenPos = pos.immutable();
		net.minecraftforge.network.NetworkHooks.openScreen(player,
				new SimpleMenuProvider(
						(containerId, inventory, menuPlayer) ->
								new com.mechaniciancombat.screen
										.EquipmentModificationScreenHandler(
										containerId, inventory, screenPos),
						Component.translatable(
								"screen.mechaniciancombat.equipment_tree")),
				buffer -> buffer.writeBlockPos(screenPos));
		debugOpenPage(player, pos, "sent:" + player.containerMenu.getClass().getSimpleName());
	}

	private static void debugOpenPage(ServerPlayer player, BlockPos pos,
			String detail) {
		if (System.getProperty("tkgun.demo") != null) {
			com.mechaniciancombat.TkGun.LOGGER.info(
					"[tkgun-tables-demo] openPage detail={} distanceSq={} phase={}",
					detail,
					player.distanceToSqr(pos.getX() + 0.5D, pos.getY() + 0.5D,
							pos.getZ() + 0.5D),
					player.level().getBlockEntity(pos)
							instanceof ArmorDressingStationBlockEntity station
									? station.phase() : "none");
		}
	}

	public static float displayYaw(BlockState state) {
		return state.getValue(FACING).toYRot();
	}

	public static boolean isStation(BlockState state) {
		return state.is(com.mechaniciancombat.TkGunServer.ARMOR_DRESSING_STATION);
	}

	@Override
	public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos,
			CollisionContext context) {
		return BASE;
	}

	@Override
	public VoxelShape getCollisionShape(BlockState state, BlockGetter level,
			BlockPos pos, CollisionContext context) {
		return BASE;
	}
}

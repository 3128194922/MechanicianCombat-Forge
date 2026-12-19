package com.mechaniciancombat.item;

import com.mechaniciancombat.TkGunServer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.SlotAccess;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.inventory.Slot;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.inventory.ClickAction;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import software.bernie.geckolib.animatable.GeoItem;
import software.bernie.geckolib.core.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.core.animation.AnimatableManager;
import software.bernie.geckolib.util.GeckoLibUtil;

import java.util.List;

/** Installable component for a combat backpack. */
public final class BackpackPartItem extends Item implements GeoItem {
	public enum Kind {
		CORE,
		LAUNCHER,
		AUTO_LAUNCHER,
		SUMMON_ANTENNA,
		JUMP_THRUSTER,
		MISSILE_BOX,
		BATTLE_BANNER,
		GOLEM_CAPSULE,
		FORTRESS_CAPSULE
	}

	private final Kind kind;
	private final AnimatableInstanceCache animationCache =
			GeckoLibUtil.createInstanceCache(this);

	public BackpackPartItem(Kind kind, Properties settings) {
		super(settings);
		this.kind = kind;
	}

	public Kind kind() {
		return kind;
	}

	public boolean isLauncherKind() {
		return kind == Kind.LAUNCHER || kind == Kind.AUTO_LAUNCHER
				|| kind == Kind.SUMMON_ANTENNA || kind == Kind.JUMP_THRUSTER
				|| kind == Kind.BATTLE_BANNER;
	}

	@Override
	public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
		// The War Banner's held skill prop is manually driven by its renderer.
	}

	@Override
	public AnimatableInstanceCache getAnimatableInstanceCache() {
		return animationCache;
	}

	@Override
	public boolean isFoil(ItemStack stack) {
		return super.isFoil(stack)
				|| (kind == Kind.FORTRESS_CAPSULE
						&& FortressCapsuleBindingData.hasCapsuleBinding(stack));
	}

	@Override
	public boolean overrideStackedOnOther(ItemStack stack, Slot slot,
								  ClickAction clickType, Player player) {
		if (kind == Kind.FORTRESS_CAPSULE && clickType == ClickAction.SECONDARY
				&& slot != null && slot.hasItem()
				&& FortressCapsuleBindingData.isFortressGun(slot.getItem())) {
			if (FortressCapsuleBindingData.bindInContainer(
					player, stack, slot.getItem())) {
				slot.setChanged();
				return true;
			}
		}
		return super.overrideStackedOnOther(stack, slot, clickType, player);
	}

	@Override
	public boolean overrideOtherStackedOnMe(ItemStack stack, ItemStack otherStack, Slot slot,
							 ClickAction clickType, Player player,
							 SlotAccess cursorStackReference) {
		if (kind == Kind.FORTRESS_CAPSULE && clickType == ClickAction.SECONDARY
				&& FortressCapsuleBindingData.isFortressGun(otherStack)) {
			if (FortressCapsuleBindingData.bindInContainer(
					player, stack, otherStack)) {
				if (slot != null) {
					slot.setChanged();
				}
				return true;
			}
		}
		return super.overrideOtherStackedOnMe(stack, otherStack, slot, clickType, player,
				cursorStackReference);
	}

	@Override
	public void appendHoverText(ItemStack stack, net.minecraft.world.level.Level context, List<Component> tooltip,
							  TooltipFlag type) {
		super.appendHoverText(stack, context, tooltip, type);
		boolean expanded = TooltipDetails.isExpanded();
		if (kind == Kind.LAUNCHER) {
			TooltipDetails.addSlot(tooltip,
					"tooltip.mechaniciancombat.portable_launcher.slot");
			TooltipDetails.addSummary(tooltip,
					"tooltip.mechaniciancombat.portable_launcher.summary");
			if (expanded) {
				TooltipDetails.addBullet(tooltip,
						"tooltip.mechaniciancombat.portable_launcher.storage");
				TooltipDetails.addBullet(tooltip,
						"tooltip.mechaniciancombat.portable_launcher.ammo");
				TooltipDetails.addBullet(tooltip,
						"tooltip.mechaniciancombat.portable_launcher.trajectory");
			} else {
				TooltipDetails.addShiftDetailsHint(tooltip);
			}
		} else if (kind == Kind.AUTO_LAUNCHER) {
			TooltipDetails.addSlot(tooltip,
					"tooltip.mechaniciancombat.auto_portable_launcher.slot");
			TooltipDetails.addSummary(tooltip,
					"tooltip.mechaniciancombat.auto_portable_launcher.summary");
			if (expanded) {
				TooltipDetails.addBullet(tooltip,
						"tooltip.mechaniciancombat.auto_portable_launcher.attack");
				TooltipDetails.addBullet(tooltip,
						"tooltip.mechaniciancombat.auto_portable_launcher.charge");
			} else {
				TooltipDetails.addShiftDetailsHint(tooltip);
			}
		} else if (kind == Kind.SUMMON_ANTENNA) {
			TooltipDetails.addSlot(tooltip,
					"tooltip.mechaniciancombat.summon_antenna.slot");
			TooltipDetails.addSummary(tooltip,
					"tooltip.mechaniciancombat.summon_antenna.summary");
			if (expanded) {
				TooltipDetails.addBullet(tooltip,
						"tooltip.mechaniciancombat.summon_antenna.deploy");
				TooltipDetails.addBullet(tooltip,
						"tooltip.mechaniciancombat.summon_antenna.cast");
				TooltipDetails.addBullet(tooltip,
						"tooltip.mechaniciancombat.summon_antenna.capsule");
			} else {
				TooltipDetails.addShiftDetailsHint(tooltip);
			}
		} else if (kind == Kind.JUMP_THRUSTER) {
			TooltipDetails.addSlot(tooltip,
					"tooltip.mechaniciancombat.jump_backpack_thruster.slot");
			TooltipDetails.addSummary(tooltip,
					"tooltip.mechaniciancombat.jump_backpack_thruster.summary");
			if (expanded) {
				TooltipDetails.addBullet(tooltip,
						"tooltip.mechaniciancombat.jump_backpack_thruster.activate");
				TooltipDetails.addBullet(tooltip,
						"tooltip.mechaniciancombat.jump_backpack_thruster.steer");
				TooltipDetails.addBullet(tooltip,
						"tooltip.mechaniciancombat.jump_backpack_thruster.restriction");
			} else {
				TooltipDetails.addShiftDetailsHint(tooltip);
			}
		} else if (kind == Kind.MISSILE_BOX) {
			TooltipDetails.addSlot(tooltip,
					"tooltip.mechaniciancombat.missile_box.slot");
			TooltipDetails.addSummary(tooltip,
					"tooltip.mechaniciancombat.missile_box.summary");
			if (expanded) {
				TooltipDetails.addBullet(tooltip,
						"tooltip.mechaniciancombat.missile_box.install");
				TooltipDetails.addBullet(tooltip,
						"tooltip.mechaniciancombat.missile_box.mark");
				TooltipDetails.addBullet(tooltip,
						"tooltip.mechaniciancombat.missile_box.fire");
			} else {
				TooltipDetails.addShiftDetailsHint(tooltip);
			}
		} else if (kind == Kind.BATTLE_BANNER) {
			TooltipDetails.addSlot(tooltip,
					"tooltip.mechaniciancombat.war_banner.slot");
			TooltipDetails.addSummary(tooltip,
					"tooltip.mechaniciancombat.war_banner.summary");
			if (expanded) {
				TooltipDetails.addBullet(tooltip,
						"tooltip.mechaniciancombat.war_banner.skill");
				TooltipDetails.addBullet(tooltip,
						"tooltip.mechaniciancombat.war_banner.aura");
				TooltipDetails.addBullet(tooltip,
						"tooltip.mechaniciancombat.war_banner.totem");
			} else {
				TooltipDetails.addShiftDetailsHint(tooltip);
			}
		} else if (kind == Kind.GOLEM_CAPSULE) {
			TooltipDetails.addSlot(tooltip,
					"tooltip.mechaniciancombat.golem_capsule.slot");
			TooltipDetails.addSummary(tooltip,
					"tooltip.mechaniciancombat.golem_capsule.summary");
			if (expanded) {
				TooltipDetails.addBullet(tooltip,
						"tooltip.mechaniciancombat.golem_capsule.summon");
				TooltipDetails.addBullet(tooltip,
						"tooltip.mechaniciancombat.golem_capsule.creative");
			} else {
				TooltipDetails.addShiftDetailsHint(tooltip);
			}
		} else if (kind == Kind.FORTRESS_CAPSULE) {
			if (FortressCapsuleBindingData.hasCapsuleBinding(stack)) {
				tooltip.add(Component.translatable(
						"tooltip.mechaniciancombat.fortress_capsule.bound",
						FortressCapsuleBindingData.capsuleCode(stack))
						.withStyle(ChatFormatting.AQUA));
			} else {
				tooltip.add(Component.translatable(
						"tooltip.mechaniciancombat.fortress_capsule.unbound")
						.withStyle(ChatFormatting.GRAY));
			}
			TooltipDetails.addSlot(tooltip,
					"tooltip.mechaniciancombat.fortress_capsule.slot");
			TooltipDetails.addSummary(tooltip,
					"tooltip.mechaniciancombat.fortress_capsule.summary");
			if (expanded) {
				TooltipDetails.addBullet(tooltip,
						"tooltip.mechaniciancombat.fortress_capsule.summon");
				TooltipDetails.addBullet(tooltip,
						"tooltip.mechaniciancombat.fortress_capsule.pickup");
				TooltipDetails.addBullet(tooltip,
						"tooltip.mechaniciancombat.fortress_capsule.unbind");
			} else {
				TooltipDetails.addShiftDetailsHint(tooltip);
			}
		}
	}

	@Override
	public InteractionResult useOn(UseOnContext context) {
		if (kind != Kind.GOLEM_CAPSULE) {
			return InteractionResult.PASS;
		}
		Player player = context.getPlayer();
		if (player == null || !player.isCreative()
				|| TkGunServer.MOLTEN_GOLEM == null) {
			return InteractionResult.PASS;
		}
		Level world = context.getLevel();
		if (world.isClientSide()) {
			return InteractionResult.SUCCESS;
		}
		com.mechaniciancombat.entity.MoltenGolemEntity golem =
				TkGunServer.MOLTEN_GOLEM.create(world);
		if (golem == null) {
			return InteractionResult.FAIL;
		}
		BlockPos pos = context.getClickedPos().relative(context.getClickedFace());
		golem.moveTo(
				pos.getX() + 0.5D, pos.getY(),
				pos.getZ() + 0.5D, player.getYRot(), 0.0F);
		golem.setSummoner(player.getUUID());
		if (!world.addFreshEntity(golem)) {
			return InteractionResult.FAIL;
		}
		return InteractionResult.SUCCESS;
	}
}

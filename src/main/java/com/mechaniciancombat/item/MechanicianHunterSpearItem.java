package com.mechaniciancombat.item;

import com.mechaniciancombat.TkGunServer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.ChatFormatting;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.level.Level;
import software.bernie.geckolib.animatable.GeoItem;
import software.bernie.geckolib.core.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.core.animation.AnimatableManager;
import software.bernie.geckolib.util.GeckoLibUtil;

import java.util.List;

/** Deployable spear that summons a fixed hunter turret on right click. */
public final class MechanicianHunterSpearItem extends Item implements GeoItem {
	private final AnimatableInstanceCache animationCache =
			GeckoLibUtil.createInstanceCache(this);

	public MechanicianHunterSpearItem(Item.Properties settings) {
		super(settings);
	}

	@Override
	public InteractionResultHolder<ItemStack> use(Level world, Player user, InteractionHand hand) {
		ItemStack stack = user.getItemInHand(hand);
		if (world.isClientSide()) {
			return InteractionResultHolder.success(stack);
		}
		if (!(user instanceof ServerPlayer player)
				|| !TkGunServer.deployHunterTurret(player, stack)) {
			return InteractionResultHolder.fail(stack);
		}
		stack.shrink(1);
		return InteractionResultHolder.success(stack);
	}

	@Override
	public void appendHoverText(ItemStack stack, net.minecraft.world.level.Level context,
			List<Component> tooltip, TooltipFlag type) {
		super.appendHoverText(stack, context, tooltip, type);
		TooltipDetails.addSummary(tooltip,
				"tooltip.mechaniciancombat.hunter_spear.summary");
		if (TooltipDetails.isExpanded()) {
			WeaponControlTooltips.addHunterSpearControls(tooltip);
		} else {
			TooltipDetails.addShiftControlsHint(tooltip);
		}
	}

	@Override
	public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
		// The deployment prop is driven directly by HunterSpearHeldRenderer.
	}

	@Override
	public AnimatableInstanceCache getAnimatableInstanceCache() {
		return animationCache;
	}
}

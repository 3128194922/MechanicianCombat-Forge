package com.mechaniciancombat.item;

import com.mechaniciancombat.TkGunServer;
import com.mechaniciancombat.entity.MoltenTridentEntity;
import com.google.common.collect.ImmutableMultimap;
import com.google.common.collect.Multimap;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TridentItem;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.sounds.SoundSource;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.level.Level;

import java.util.List;

/**
 * 熔铁弩矢：可堆叠 64 的三叉戟式弹药。
 *
 * <p>保留三叉戟的投掷、近战和回收行为，但不消耗耐久；
 * 同时刻意忽略激流，避免右键变成冲刺旋转攻击。
 */
public class MoltenTridentItem extends TridentItem {
	private static final double ATTACK_DAMAGE = 9.6D;
	private static final double ATTACK_SPEED = -2.9D;
	private final Multimap<Attribute, AttributeModifier> defaultModifiers;

	public MoltenTridentItem(Item.Properties settings) {
		super(settings);
		ImmutableMultimap.Builder<Attribute, AttributeModifier> builder =
				ImmutableMultimap.builder();
		builder.put(Attributes.ATTACK_DAMAGE,
				new AttributeModifier(Item.BASE_ATTACK_DAMAGE_UUID,
						"Tool modifier", ATTACK_DAMAGE,
						AttributeModifier.Operation.ADDITION));
		builder.put(Attributes.ATTACK_SPEED,
				new AttributeModifier(Item.BASE_ATTACK_SPEED_UUID,
						"Tool modifier", ATTACK_SPEED,
						AttributeModifier.Operation.ADDITION));
		this.defaultModifiers = builder.build();
	}

	@Override
	public Multimap<Attribute, AttributeModifier> getDefaultAttributeModifiers(
			EquipmentSlot slot) {
		return slot == EquipmentSlot.MAINHAND
				? defaultModifiers : super.getDefaultAttributeModifiers(slot);
	}

	@Override
	public InteractionResultHolder<ItemStack> use(Level world, Player user, InteractionHand hand) {
		ItemStack stack = user.getItemInHand(hand);
		user.startUsingItem(hand);
		return InteractionResultHolder.consume(stack);
	}

	@Override
	public void releaseUsing(ItemStack stack, Level world, LivingEntity user, int remainingUseTicks) {
		if (!(user instanceof Player player)) {
			return;
		}
		int useTicks = getUseDuration(stack) - remainingUseTicks;
		if (useTicks < 10 || world.isClientSide) {
			return;
		}
		MoltenTridentEntity trident = new MoltenTridentEntity(
				TkGunServer.MOLTEN_TRIDENT_ENTITY, world, player, stack.copyWithCount(1));
		trident.shootFromRotation(player, player.getXRot(), player.getYRot(), 0.0F, 2.5F, 1.0F);
		if (player.getAbilities().instabuild) {
			trident.pickup = AbstractArrow.Pickup.CREATIVE_ONLY;
		}
		if (!world.addFreshEntity(trident)) {
			com.mechaniciancombat.TkGun.LOGGER.warn(
					"[tkgun] Molten bolt throw was rejected by the level; preserving the item stack (world={}, owner={}, pos={})",
					world.dimension().location(), player.getGameProfile().getName(), trident.position());
			return;
		}
		com.mechaniciancombat.TkGun.LOGGER.info(
				"[tkgun] Molten bolt throw spawned (world={}, owner={}, entity={})",
				world.dimension().location(), player.getGameProfile().getName(),
				trident.getId());
		world.playSound(null, trident.blockPosition(), SoundEvents.TRIDENT_THROW,
				SoundSource.PLAYERS, 1.0F, 1.0F);
		if (!player.getAbilities().instabuild) {
			stack.shrink(1);
		}
	}

	@Override
	public boolean isEnchantable(ItemStack stack) {
		return false;
	}

	@Override
	public int getEnchantmentValue() {
		return 0;
	}

	@Override
	public boolean canApplyAtEnchantingTable(ItemStack stack, Enchantment enchantment) {
		return false;
	}

	@Override
	public boolean isBookEnchantable(ItemStack stack, ItemStack book) {
		return false;
	}

	@Override
	public void inventoryTick(ItemStack stack, Level world,
			net.minecraft.world.entity.Entity entity, int slot, boolean selected) {
		super.inventoryTick(stack, world, entity, slot, selected);
		if (stack.getTag() != null) {
			stack.getTag().remove("Enchantments");
			stack.getTag().remove("StoredEnchantments");
		}
	}

	@Override
	public void appendHoverText(ItemStack stack, net.minecraft.world.level.Level context, List<Component> tooltip, TooltipFlag type) {
		super.appendHoverText(stack, context, tooltip, type);
		BulletTooltips.addDamage(tooltip, "tooltip.tkgun.bolt.damage");
		BulletTooltips.addEffect(tooltip, "tooltip.tkgun.bolt.effect");
	}
}

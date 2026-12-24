package com.mechaniciancombat.item;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import software.bernie.geckolib.animatable.GeoItem;
import software.bernie.geckolib.core.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.core.animation.AnimatableManager;
import software.bernie.geckolib.core.animation.AnimationController;
import software.bernie.geckolib.core.animation.RawAnimation;
import software.bernie.geckolib.util.GeckoLibUtil;

import java.util.List;

/** Helmet-slot under-layer that replaces the player's body while worn. */
public final class MechanicianUndersuitItem extends ArmorItem implements GeoItem {
	private static final RawAnimation IDLE =
			RawAnimation.begin().thenLoop("idle");
	private final AnimatableInstanceCache cache =
			GeckoLibUtil.createInstanceCache(this);
	private final ResourceLocation defaultProfessionId;

	public MechanicianUndersuitItem(Properties settings) {
		this(settings, SuitProfessionRegistry.WARDEN_ID);
	}

	public MechanicianUndersuitItem(Properties settings,
			ResourceLocation defaultProfessionId) {
		super(MechanicianArmorItem.material(), Type.HELMET, settings.stacksTo(1));
		this.defaultProfessionId = defaultProfessionId == null
				? SuitProfessionRegistry.WARDEN_ID : defaultProfessionId;
	}

	public ResourceLocation defaultProfessionId() {
		return defaultProfessionId;
	}

	public static SuitProfession profession(ItemStack stack) {
		return SuitProfessionRegistry.resolve(stack);
	}

	public static Item.Properties createSettings() {
		return new Item.Properties().stacksTo(1);
	}

	public static boolean isEquipped(LivingEntity entity) {
		return entity != null && entity.getItemBySlot(EquipmentSlot.HEAD)
				.getItem() instanceof MechanicianUndersuitItem;
	}

	/** Full authored armor set, including the helmet-slot undersuit. */
	public static boolean isWearingFullSet(LivingEntity entity) {
		return isEquipped(entity) && isWearingOuterSet(entity);
	}

	/** Client-safe visual condition for the three outer armor pieces. */
	public static boolean isWearingOuterSet(LivingEntity entity) {
		return entity != null
				&& isPiece(entity.getItemBySlot(EquipmentSlot.CHEST),
						MechanicianArmorPiece.CHESTPLATE)
				&& isPiece(entity.getItemBySlot(EquipmentSlot.LEGS),
						MechanicianArmorPiece.LEGGINGS)
				&& isPiece(entity.getItemBySlot(EquipmentSlot.FEET),
						MechanicianArmorPiece.BOOTS);
	}

	public static boolean isLockedOuterSet(LivingEntity entity) {
		return isEquipped(entity)
				&& ArmorUpgradeData.isStationLocked(
						entity.getItemBySlot(EquipmentSlot.CHEST))
				&& ArmorUpgradeData.isStationLocked(
						entity.getItemBySlot(EquipmentSlot.LEGS))
				&& ArmorUpgradeData.isStationLocked(
						entity.getItemBySlot(EquipmentSlot.FEET));
	}

	public static boolean canUseArmorDodge(LivingEntity entity) {
		if (!isWearingFullSet(entity)) {
			return false;
		}
		ItemStack backpack = BackpackPlatform.stack(entity);
		return BackpackUpgradeData.hasCore(backpack);
	}

	private static boolean isPiece(ItemStack stack, MechanicianArmorPiece piece) {
		return stack.getItem() instanceof MechanicianArmorItem armor
				&& armor.piece() == piece;
	}

	@Override
	public EquipmentSlot getEquipmentSlot() {
		return EquipmentSlot.HEAD;
	}

	@Override
	public InteractionResultHolder<ItemStack> use(Level world, Player user,
			InteractionHand hand) {
		if (!world.isClientSide()) {
			user.displayClientMessage(Component.translatable(
					"message.mechaniciancombat.armor_station_only"), true);
		}
		return InteractionResultHolder.fail(user.getItemInHand(hand));
	}

	@Override
	public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
		controllers.add(new AnimationController<>(this, "undersuit", 0,
				state -> state.setAndContinue(IDLE)));
	}

	@Override
	public void appendHoverText(ItemStack stack, Level context,
			List<Component> tooltip, TooltipFlag type) {
		super.appendHoverText(stack, context, tooltip, type);
		SuitProfession profession = SuitProfessionRegistry.resolve(stack);
		tooltip.add(Component.translatable(
				"tooltip.mechaniciancombat.undersuit_profession",
				profession.displayName().copy().withStyle(ChatFormatting.GOLD))
				.withStyle(ChatFormatting.AQUA));
		TooltipDetails.addSummary(tooltip,
				"tooltip.mechaniciancombat.mechanician_undersuit");
		tooltip.add(Component.translatable(
				"tooltip.mechaniciancombat.undersuit_u_slot")
				.withStyle(ChatFormatting.DARK_GRAY));
	}

	@Override
	public AnimatableInstanceCache getAnimatableInstanceCache() {
		return cache;
	}

	@Override
	public boolean canBeDepleted() {
		return false;
	}

	@Override
	public boolean isEnchantable(ItemStack stack) {
		return false;
	}

	@Override
	public void inventoryTick(ItemStack stack, Level world, Entity entity,
			int slot, boolean selected) {
		if (!world.isClientSide()) {
			stripEnchantments(stack);
		}
	}

	public static void stripEnchantments(ItemStack stack) {
		if (stack == null || !(stack.getItem() instanceof MechanicianUndersuitItem)
				|| stack.isEmpty()) {
			return;
		}
		StackNbt.update(stack, tag -> {
			tag.remove("Enchantments");
			tag.remove("StoredEnchantments");
			tag.remove("EnchantmentGlintOverride");
		});
	}

	@Override
	public String getArmorTexture(ItemStack stack, Entity entity,
			EquipmentSlot slot, String type) {
		return "tkgun:textures/models/armor/mechanician_empty_layer_1.png";
	}
}

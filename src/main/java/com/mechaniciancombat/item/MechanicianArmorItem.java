package com.mechaniciancombat.item;

import com.mechaniciancombat.TkGun;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ArmorMaterial;
import net.minecraft.world.item.ArmorMaterials;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.level.Level;
import software.bernie.geckolib.animatable.GeoItem;
import software.bernie.geckolib.core.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.core.animation.AnimatableManager;
import software.bernie.geckolib.core.animation.AnimationController;
import software.bernie.geckolib.core.animation.RawAnimation;
import software.bernie.geckolib.util.GeckoLibUtil;

import java.util.List;

/** Netherite-defense armor with a dedicated transparent vanilla armor layer. */
public final class MechanicianArmorItem extends ArmorItem implements GeoItem {
	private static final ArmorMaterial MECHANICIAN_MATERIAL = createMaterial();
	private static final RawAnimation IDLE =
			RawAnimation.begin().thenLoop("idle");
	private final AnimatableInstanceCache cache =
			GeckoLibUtil.createInstanceCache(this);
	private final MechanicianArmorPiece piece;

	public MechanicianArmorItem(MechanicianArmorPiece piece, Type type,
			Properties settings) {
		super(MECHANICIAN_MATERIAL, type, settings.stacksTo(1));
		this.piece = piece;
	}

	static ArmorMaterial material() {
		return MECHANICIAN_MATERIAL;
	}

	public MechanicianArmorPiece piece() {
		return piece;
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
	public void appendHoverText(ItemStack stack, Level context,
			List<Component> tooltip, TooltipFlag type) {
		super.appendHoverText(stack, context, tooltip, type);
		TooltipDetails.addSummary(tooltip,
				"tooltip.mechaniciancombat.mechanician_" + piece.modelName());
	}

	@Override
	public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
		controllers.add(new AnimationController<>(this, "armor", 0,
				state -> state.setAndContinue(IDLE)));
	}

	@Override
	public AnimatableInstanceCache getAnimatableInstanceCache() {
		return cache;
	}

	public static int baseProtection(Type type) {
		return ArmorMaterials.NETHERITE.getDefenseForType(type);
	}

	private static ArmorMaterial createMaterial() {
		return new ArmorMaterial() {
			@Override
			public int getDurabilityForType(Type type) {
				return 0;
			}

			@Override
			public int getDefenseForType(Type type) {
				return ArmorMaterials.NETHERITE.getDefenseForType(type);
			}

			@Override
			public int getEnchantmentValue() {
				return ArmorMaterials.NETHERITE.getEnchantmentValue();
			}

			@Override
			public net.minecraft.sounds.SoundEvent getEquipSound() {
				return ArmorMaterials.NETHERITE.getEquipSound();
			}

			@Override
			public Ingredient getRepairIngredient() {
				return Ingredient.of(Items.NETHERITE_INGOT);
			}

			@Override
			public String getName() {
				return "mechanician_empty";
			}

			@Override
			public float getToughness() {
				return ArmorMaterials.NETHERITE.getToughness();
			}

			@Override
			public float getKnockbackResistance() {
				return ArmorMaterials.NETHERITE.getKnockbackResistance();
			}
		};
	}

	@Override
	public String getArmorTexture(ItemStack stack,
			net.minecraft.world.entity.Entity entity, EquipmentSlot slot,
			String type) {
		return TkGun.MOD_ID + ":textures/models/armor/mechanician_empty_layer_"
				+ (slot == EquipmentSlot.LEGS ? 2 : 1) + ".png";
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
	public void inventoryTick(ItemStack stack, Level world,
			net.minecraft.world.entity.Entity entity, int slot, boolean selected) {
		if (!world.isClientSide()) {
			stripEnchantments(stack);
		}
	}

	public static void stripEnchantments(ItemStack stack) {
		if (stack == null || !(stack.getItem() instanceof MechanicianArmorItem)
				|| stack.isEmpty()) {
			return;
		}
		StackNbt.update(stack, tag -> {
			tag.remove("Enchantments");
			tag.remove("StoredEnchantments");
			tag.remove("EnchantmentGlintOverride");
		});
	}
}

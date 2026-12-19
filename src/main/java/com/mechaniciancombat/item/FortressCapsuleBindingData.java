package com.mechaniciancombat.item;

import com.mechaniciancombat.TkGun;
import com.mechaniciancombat.registry.ModRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import java.util.UUID;

/** 通用重炮遣迫胶囊与三把重炮之间的持久 UUID/编号绑定。 */
public final class FortressCapsuleBindingData {
	public static final int VARIANT_FORTRESS = 0;
	public static final int VARIANT_SILENT_STORM = 1;
	public static final int VARIANT_VERITAS = 2;
	private static final String GUN_UUID = "tkgun_fortress_gun_uuid";
	private static final String GUN_CODE = "tkgun_fortress_gun_code";
	private static final String CAPSULE_GUN_UUID = "tkgun_fortress_capsule_gun_uuid";
	private static final String CAPSULE_GUN_CODE = "tkgun_fortress_capsule_gun_code";
	private static final String CAPSULE_GUN_VARIANT = "tkgun_fortress_capsule_gun_variant";

	private FortressCapsuleBindingData() {
	}

	public static boolean isFortressGun(ItemStack stack) {
		return stack != null && !stack.isEmpty()
				&& (stack.is(ModRegistries.BOWGUN.get())
				|| stack.is(ModRegistries.ABYSSAL_ANCIENT_CANNON.get())
				|| stack.is(ModRegistries.VERITAS_ET_JUSTITIA.get()));
	}

	public static int gunVariant(ItemStack gun) {
		if (gun != null && !gun.isEmpty()) {
			if (gun.is(ModRegistries.ABYSSAL_ANCIENT_CANNON.get())) {
				return VARIANT_SILENT_STORM;
			}
			if (gun.is(ModRegistries.VERITAS_ET_JUSTITIA.get())) {
				return VARIANT_VERITAS;
			}
		}
		return VARIANT_FORTRESS;
	}

	public static Item itemForVariant(int variant) {
		if (variant == VARIANT_SILENT_STORM) {
			return ModRegistries.ABYSSAL_ANCIENT_CANNON.get();
		}
		if (variant == VARIANT_VERITAS) {
			return ModRegistries.VERITAS_ET_JUSTITIA.get();
		}
		return ModRegistries.BOWGUN.get();
	}

	public static boolean isFortressCapsule(ItemStack stack) {
		return stack != null && !stack.isEmpty()
				&& stack.getItem() instanceof BackpackPartItem part
				&& part.kind() == BackpackPartItem.Kind.FORTRESS_CAPSULE;
	}

	public static String formatCode(int index) {
		int safe = Math.max(0, index);
		char letter = (char) ('A' + ((safe / 10) % 26));
		int number = (safe % 10) + 1;
		return letter + Integer.toString(number);
	}

	public static UUID gunUuid(ItemStack gun) {
		return isFortressGun(gun) && StackNbt.copy(gun).hasUUID(GUN_UUID)
				? StackNbt.copy(gun).getUUID(GUN_UUID) : null;
	}

	public static String gunCode(ItemStack gun) {
		return isFortressGun(gun) ? StackNbt.copy(gun).getString(GUN_CODE) : "";
	}

	public static boolean hasGunBinding(ItemStack gun) {
		return gunUuid(gun) != null && !gunCode(gun).isEmpty();
	}

	public static void setGunBinding(ItemStack gun, UUID uuid, String code) {
		if (!isFortressGun(gun)) {
			return;
		}
		StackNbt.update(gun, tag -> {
			if (uuid == null || code == null || code.isEmpty()) {
				tag.remove(GUN_UUID);
				tag.remove(GUN_CODE);
			} else {
				tag.putUUID(GUN_UUID, uuid);
				tag.putString(GUN_CODE, code);
			}
		});
	}

	public static UUID capsuleGunUuid(ItemStack capsule) {
		return isFortressCapsule(capsule) && StackNbt.copy(capsule).hasUUID(CAPSULE_GUN_UUID)
				? StackNbt.copy(capsule).getUUID(CAPSULE_GUN_UUID) : null;
	}

	public static String capsuleCode(ItemStack capsule) {
		return isFortressCapsule(capsule)
				? StackNbt.copy(capsule).getString(CAPSULE_GUN_CODE) : "";
	}

	public static int capsuleVariant(ItemStack capsule) {
		if (!isFortressCapsule(capsule)) {
			return VARIANT_FORTRESS;
		}
		int variant = StackNbt.copy(capsule).getInt(CAPSULE_GUN_VARIANT);
		return variant == VARIANT_SILENT_STORM || variant == VARIANT_VERITAS
				? variant : VARIANT_FORTRESS;
	}

	public static boolean hasCapsuleBinding(ItemStack capsule) {
		return capsuleGunUuid(capsule) != null && !capsuleCode(capsule).isEmpty();
	}

	public static void setCapsuleBinding(ItemStack capsule, UUID uuid, String code) {
		setCapsuleBinding(capsule, uuid, code, VARIANT_FORTRESS);
	}

	public static void setCapsuleBinding(ItemStack capsule, UUID uuid, String code, int variant) {
		if (!isFortressCapsule(capsule)) {
			return;
		}
		int clamped = variant == VARIANT_SILENT_STORM || variant == VARIANT_VERITAS
				? variant : VARIANT_FORTRESS;
		StackNbt.update(capsule, tag -> {
			if (uuid == null || code == null || code.isEmpty()) {
				tag.remove(CAPSULE_GUN_UUID);
				tag.remove(CAPSULE_GUN_CODE);
				tag.remove(CAPSULE_GUN_VARIANT);
			} else {
				tag.putUUID(CAPSULE_GUN_UUID, uuid);
				tag.putString(CAPSULE_GUN_CODE, code);
				tag.putInt(CAPSULE_GUN_VARIANT, clamped);
			}
		});
	}

	public static boolean bindInContainer(ServerPlayer player, ItemStack capsule, ItemStack gun) {
		if (!isFortressCapsule(capsule) || !isFortressGun(gun)) {
			return false;
		}
		UUID uuid = gunUuid(gun);
		String code = gunCode(gun);
		if (uuid == null || code.isEmpty()) {
			if (uuid == null) {
				uuid = UUID.randomUUID();
			}
			code = FortressCapsuleBindingState.allocateCode(player);
			setGunBinding(gun, uuid, code);
		} else if (!code.contains("：") && !code.contains(":")) {
			code = player.getGameProfile().getName() + "：" + code;
			setGunBinding(gun, uuid, code);
		}
		int variant = gunVariant(gun);
		setCapsuleBinding(capsule, uuid, code, variant);
		player.serverLevel().playSound(null, player.getX(), player.getY(), player.getZ(),
				SoundEvents.ENCHANTMENT_TABLE_USE, SoundSource.PLAYERS, 1.0F, 1.0F);
		player.displayClientMessage(Component.translatable(
				"message.tkgun.fortress_capsule.bound", code), true);
		TkGun.LOGGER.info("[tkgun] 通用重炮遣迫胶囊绑定 code={} variant={} player={}",
				code, variant, player.getName().getString());
		return true;
	}

	public static boolean unbindInContainer(ServerPlayer player, ItemStack stack) {
		if (stack == null || stack.isEmpty()) {
			return false;
		}
		boolean capsule = isFortressCapsule(stack) && hasCapsuleBinding(stack);
		boolean gun = !capsule && isFortressGun(stack) && hasGunBinding(stack);
		if (!capsule && !gun) {
			return false;
		}
		String previous = capsule ? capsuleCode(stack) : gunCode(stack);
		if (capsule) {
			setCapsuleBinding(stack, null, null, VARIANT_FORTRESS);
		} else {
			setGunBinding(stack, null, null);
		}
		player.serverLevel().playSound(null, player.getX(), player.getY(), player.getZ(),
				SoundEvents.GRINDSTONE_USE, SoundSource.PLAYERS, 0.9F, 1.1F);
		player.displayClientMessage(Component.translatable(
				"message.tkgun.fortress_capsule.unbound", previous), true);
		return true;
	}

	public static boolean isModuleKind(ItemStack stack) {
		return isFortressCapsule(stack);
	}
}

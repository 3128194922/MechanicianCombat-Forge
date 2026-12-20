package com.mechaniciancombat.item;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Curios 5.11.1 passes the unequipped original stack as the third argument. */
public final class CuriosUnequipContract {
	public static void main(String[] args) throws Exception {
		Path accessoryPath = Path.of(
				"src/main/java/io/wispforest/accessories/api/AccessoryItem.java");
		if (!Files.isRegularFile(accessoryPath)) {
			throw new AssertionError("missing AccessoryItem source");
		}
		String accessory = compact(Files.readString(
				accessoryPath, StandardCharsets.UTF_8));
		Matcher signature = Pattern.compile(
				"voidonUnequip\\(SlotContext(\\w+),ItemStack(\\w+),"
						+ "ItemStack(\\w+)\\)\\{([^}]*)\\}")
				.matcher(accessory);
		if (!signature.find()) {
			throw new AssertionError(
					"AccessoryItem must implement the Curios onUnequip signature");
		}
		String context = signature.group(1);
		String newStack = signature.group(2);
		String originalStack = signature.group(3);
		Matcher delegate = Pattern.compile(
				"onUnequip\\((\\w+),reference\\((\\w+)\\)\\);")
				.matcher(signature.group(4));
		if (!delegate.find()) {
			throw new AssertionError(
					"AccessoryItem must bridge Curios onUnequip to SlotReference");
		}
		if (delegate.group(1).equals(newStack)
				|| !delegate.group(1).equals(originalStack)) {
			throw new AssertionError(
					"AccessoryItem must forward the third parameter (original stack)");
		}
		if (!delegate.group(2).equals(context)) {
			throw new AssertionError(
					"AccessoryItem must build SlotReference from the SlotContext");
		}

		Path backpackPath = Path.of(
				"src/main/java/com/mechaniciancombat/item/CombatBackpackItem.java");
		if (!Files.isRegularFile(backpackPath)) {
			throw new AssertionError("missing CombatBackpackItem source");
		}
		String backpack = compact(Files.readString(
				backpackPath, StandardCharsets.UTF_8));
		if (!backpack.contains(
				"BackpackAmmoData.returnStoredOnUnequip(stack,reference.entity());")) {
			throw new AssertionError(
					"CombatBackpackItem must return stored ammo when unequipped");
		}
		System.out.println("CuriosUnequipContract: original stack is forwarded");
	}

	private static String compact(String source) {
		return source
				.replaceAll("(?s)/\\*.*?\\*/", "")
				.replaceAll("(?m)//.*$", "")
				.replaceAll("\\s+", "");
	}

	private CuriosUnequipContract() {
	}
}

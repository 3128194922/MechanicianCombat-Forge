package com.mechaniciancombat.item;

/**
 * r1614 ammo-ring invariants.
 *
 * <p>Upstream removed the old standalone {@code AmmoRingRules} helper and
 * normalizes every ring index directly in {@code GunAmmoData}. This contract
 * keeps the safety properties pinned without reintroducing that old class.
 */
public final class AmmoRingRulesContract {
	public static void main(String[] args) {
		String source = readSource();
		check(source.contains("public static final int SIZE = 8;"),
				"r1614 ammo ring must have eight slots");
		check(source.contains("Math.floorMod(root.getByte(SELECTED), SIZE)"),
				"negative signed-byte selections must wrap during read");
		check(source.contains("(byte) Math.floorMod(selected, SIZE)"),
				"selection writes must stay within the ring");
		check(source.contains("Math.floorMod(selected(gun) + direction, SIZE)"),
				"cycling must wrap in both directions");
		check(count(source, "Math.floorMod(slot, SIZE)") >= 2,
				"explicit slot and inventory selection must both wrap safely");
		check(source.contains("amount <= 0 || expectedId == null || expectedId.isEmpty()"),
				"expected-ammo consumption must reject non-positive amounts");
		check(count(source, "if (amount <= 0) {\n\t\t\treturn true;") == 2,
				"refund of non-positive amounts must be a no-op and never increase ammo");
		System.out.println("AmmoRingRulesContract: r1614 ring wrapping and consume/refund guards verified");
	}

	private static void check(boolean condition, String message) {
		if (!condition) {
			throw new AssertionError(message);
		}
	}

	private static String readSource() {
		try {
			String text = java.nio.file.Files.readString(
					java.nio.file.Path.of("src/main/java/com/mechaniciancombat/item/GunAmmoData.java"),
					java.nio.charset.StandardCharsets.UTF_8);
			return text.replace("\r\n", "\n")
					.replaceAll("(?s)/\\*.*?\\*/", "")
					.replaceAll("(?m)//.*$", "");
		} catch (java.io.IOException error) {
			throw new AssertionError("cannot read GunAmmoData.java", error);
		}
	}

	private static int count(String text, String needle) {
		int count = 0;
		int index = 0;
		while ((index = text.indexOf(needle, index)) >= 0) {
			count++;
			index += needle.length();
		}
		return count;
	}

	private AmmoRingRulesContract() {
	}
}

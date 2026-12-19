package com.mechaniciancombat.item;

import net.minecraft.network.chat.Component;
import net.minecraft.ChatFormatting;

import java.util.List;
import java.util.function.BooleanSupplier;

/** Shared formatting and Shift-expansion helpers for item tooltips. */
public final class TooltipDetails {
	private static volatile BooleanSupplier shiftChecker = () -> false;

	private TooltipDetails() {
	}

	public static void setShiftChecker(BooleanSupplier checker) {
		shiftChecker = checker == null ? () -> false : checker;
	}

	public static boolean isExpanded() {
		return shiftChecker.getAsBoolean();
	}

	public static void addShiftControlsHint(List<Component> tooltip) {
		addShiftHint(tooltip, "tooltip.mechaniciancombat.shift_controls");
	}

	public static void addShiftDetailsHint(List<Component> tooltip) {
		addShiftHint(tooltip, "tooltip.mechaniciancombat.shift_details");
	}

	private static void addShiftHint(List<Component> tooltip, String key) {
		tooltip.add(Component.translatable(
				key, Component.literal("Shift").withStyle(ChatFormatting.GOLD))
				.withStyle(ChatFormatting.DARK_GRAY));
	}

	public static void addSlot(List<Component> tooltip, String key) {
		tooltip.add(Component.translatable(key).withStyle(ChatFormatting.DARK_AQUA));
	}

	public static void addSummary(List<Component> tooltip, String key) {
		tooltip.add(Component.translatable(key).withStyle(ChatFormatting.GRAY));
	}

	public static void addBullet(List<Component> tooltip, String key) {
		tooltip.add(Component.literal("• ")
				.withStyle(ChatFormatting.DARK_GRAY)
				.append(Component.translatable(key).withStyle(ChatFormatting.GRAY)));
	}
}

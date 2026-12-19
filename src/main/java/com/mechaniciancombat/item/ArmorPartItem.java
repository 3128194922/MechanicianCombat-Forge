package com.mechaniciancombat.item;

import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.EquipmentSlot;

import java.util.List;

/** Installable module for the Mechanician chestplate. */
public final class ArmorPartItem extends Item {
	public enum Kind {
		C1(Group.CHEST),
		C2(Group.CHEST),
		C3(Group.CHEST),
		T1(Group.LEGS),
		T2(Group.LEGS),
		T3(Group.LEGS),
		F1(Group.FEET),
		F2(Group.FEET),
		F3(Group.FEET);

		public enum Group {
			CHEST(EquipmentSlot.CHEST),
			LEGS(EquipmentSlot.LEGS),
			FEET(EquipmentSlot.FEET);

			private final EquipmentSlot equipmentSlot;

			Group(EquipmentSlot equipmentSlot) {
				this.equipmentSlot = equipmentSlot;
			}

			public EquipmentSlot equipmentSlot() {
				return equipmentSlot;
			}
		}

		private final Group group;

		Kind(Group group) {
			this.group = group;
		}

		public Group group() {
			return group;
		}

		public EquipmentSlot equipmentSlot() {
			return group.equipmentSlot();
		}
	}

	private final Kind kind;

	public ArmorPartItem(Kind kind, Properties settings) {
		super(settings.stacksTo(1));
		this.kind = kind;
	}

	public Kind kind() {
		return kind;
	}

	public int slotIndex() {
		return kind.ordinal();
	}

	@Override
	public void appendHoverText(ItemStack stack, net.minecraft.world.level.Level context,
							  List<Component> tooltip, TooltipFlag type) {
		super.appendHoverText(stack, context, tooltip, type);
		String key = "tooltip.mechaniciancombat.armor_part."
				+ kind.name().toLowerCase();
		TooltipDetails.addSlot(tooltip, key);
		if (kind == Kind.C1 || kind == Kind.C2
				|| kind == Kind.C3 || kind == Kind.T1
				|| kind == Kind.F1) {
			TooltipDetails.addSummary(tooltip, key + ".effect");
		}
	}
}

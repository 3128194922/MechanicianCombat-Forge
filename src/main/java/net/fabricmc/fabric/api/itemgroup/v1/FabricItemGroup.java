package net.fabricmc.fabric.api.itemgroup.v1;

import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;

import java.util.function.BiConsumer;
import java.util.function.Supplier;

public final class FabricItemGroup {
	private FabricItemGroup() {
	}

	public static Builder builder() {
		return new Builder();
	}

	public static final class Builder {
		private Component displayName = Component.empty();
		private Supplier<ItemStack> icon = () -> ItemStack.EMPTY;
		private BiConsumer<CreativeModeTab.ItemDisplayParameters,
				FabricItemGroupEntries> entries =
				(context, collector) -> {
				};

		public Builder displayName(Component name) {
			displayName = name;
			return this;
		}

		public Builder icon(Supplier<ItemStack> itemIcon) {
			icon = itemIcon;
			return this;
		}

		public Builder entries(BiConsumer<CreativeModeTab.ItemDisplayParameters,
				FabricItemGroupEntries> collector) {
			entries = collector;
			return this;
		}

		public CreativeModeTab build() {
			return CreativeModeTab.builder()
					.title(displayName)
					.icon(icon)
					.displayItems((parameters, output) -> entries.accept(parameters,
							new FabricItemGroupEntries(output)))
					.build();
		}
	}
}

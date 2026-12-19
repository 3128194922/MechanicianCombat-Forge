package com.mechaniciancombat.mixin;

import com.mechaniciancombat.item.BackpackAmmoData;
import com.mechaniciancombat.item.BackpackAmmoSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.network.protocol.game.ServerboundSetCreativeModeSlotPacket;
import net.minecraft.world.inventory.Slot;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Vanilla creative inventory actions only accept slots 1 through 45. The
 * backpack's persistent ammunition slot is the appended slot 46, so mirror
 * vanilla's validated creative-write path for that slot only.
 */
@Mixin(ServerGamePacketListenerImpl.class)
public abstract class CreativeBackpackAmmoServerMixin {
	@Inject(method = "handleSetCreativeModeSlot", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/server/level/ServerPlayerGameMode;isCreative()Z",
			shift = At.Shift.AFTER), cancellable = true)
	private void mechaniciancombat$acceptCreativeAmmoSlot(
			ServerboundSetCreativeModeSlotPacket packet, CallbackInfo ci) {
		ServerPlayer player =
				((ServerGamePacketListenerImpl) (Object) this).getPlayer();
		int slotId = packet.getSlotNum();
		if (!player.isCreative() || slotId < 0
				|| slotId >= player.inventoryMenu.slots.size()) {
			return;
		}
		Slot slot = player.inventoryMenu.getSlot(slotId);
		if (!(slot instanceof BackpackAmmoSlot)) {
			return;
		}
		ItemStack stack = packet.getItem();
		boolean valid = stack.isEmpty()
				|| (stack.isItemEnabled(player.level().enabledFeatures())
				&& stack.getCount()
						<= BackpackAmmoData.maxStoredCount(player, stack)
				&& BackpackAmmoData.storageAccepts(player, stack));
		if (valid) {
			slot.set(stack.copy());
			player.inventoryMenu.broadcastChanges();
		} else {
			// Rejecting only the packet can leave an over-stacked client
			// prediction visible until another inventory update happens.
			player.inventoryMenu.broadcastChanges();
		}
		ci.cancel();
	}
}

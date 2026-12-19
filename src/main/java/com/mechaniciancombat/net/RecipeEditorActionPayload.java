package com.mechaniciancombat.net;

import com.mechaniciancombat.TkGun;
import net.minecraft.network.FriendlyByteBuf;

/** Page, save, or delete request from the visual recipe editor. */
public record RecipeEditorActionPayload(int action, int page, boolean shaped,
										String recipeId, float experience,
										int cookingTime) implements ModPacket {
	public static final int ACTION_SET_PAGE = 0;
	public static final int ACTION_SAVE = 1;
	public static final int ACTION_DELETE = 2;
	private static final int MAX_RECIPE_ID_LENGTH = 128;
	public static final PacketType<RecipeEditorActionPayload> ID =
			new PacketType<>(RecipeEditorActionPayload.class, TkGun.id("recipe_editor_action"));
	public static final PacketCodec<RecipeEditorActionPayload> CODEC =
			PacketCodec.of(RecipeEditorActionPayload::write,
					RecipeEditorActionPayload::read);

	private static void write(RecipeEditorActionPayload payload,
			FriendlyByteBuf buffer) {
		buffer.writeVarInt(payload.action());
		buffer.writeVarInt(payload.page());
		buffer.writeBoolean(payload.shaped());
		buffer.writeUtf(payload.recipeId(), MAX_RECIPE_ID_LENGTH);
		buffer.writeFloat(payload.experience());
		buffer.writeVarInt(payload.cookingTime());
	}

	private static RecipeEditorActionPayload read(FriendlyByteBuf buffer) {
		return new RecipeEditorActionPayload(buffer.readVarInt(),
				buffer.readVarInt(),
				buffer.readBoolean(),
				buffer.readUtf(MAX_RECIPE_ID_LENGTH),
				buffer.readFloat(),
				buffer.readVarInt());
	}

	@Override
	public PacketType<? extends ModPacket> getId() {
		return ID;
	}
}

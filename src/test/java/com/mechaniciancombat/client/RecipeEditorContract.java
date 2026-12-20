package com.mechaniciancombat.client;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

/** 配方编辑器：本地化键与核心类必须存在。 */
public final class RecipeEditorContract {
	public static void main(String[] args) throws Exception {
		for (String lang : new String[]{"zh_cn.json", "en_us.json"}) {
			JsonObject json = read("/assets/tkgun/lang/" + lang);
			for (String key : new String[]{
					"screen.tkgun.recipe_editor.title",
					"screen.tkgun.recipe_editor.id",
					"screen.tkgun.recipe_editor.save",
					"screen.tkgun.recipe_editor.delete",
					"screen.tkgun.recipe_editor.page.crafting",
					"screen.tkgun.recipe_editor.page.furnace",
					"screen.tkgun.recipe_editor.page.brewing",
					"message.tkgun.recipe_editor.saved",
					"message.tkgun.recipe_editor.deleted",
					"message.tkgun.recipe_editor.failed"}) {
				if (!json.has(key)) {
					throw new AssertionError("missing lang key " + key + " in " + lang);
				}
			}
		}
		for (String type : new String[]{
				"com.mechaniciancombat.screen.RecipeEditorScreenHandler",
				"com.mechaniciancombat.client.screen.RecipeEditorScreen",
				"com.mechaniciancombat.net.RecipeEditorActionPayload",
				"com.mechaniciancombat.item.MechanicianBrewingRecipes",
				"com.mechaniciancombat.mixin.MechanicianBrewingStandMixin"}) {
			Class.forName(type, false, RecipeEditorContract.class.getClassLoader());
		}
		requireRecipeDataPath();
		System.out.println("RecipeEditorContract: editor screen, payload and brewing recipes aligned");
	}

	private static void requireRecipeDataPath() throws Exception {
		Path path = Path.of(
				"src/main/java/com/mechaniciancombat/screen/RecipeEditorScreenHandler.java");
		if (!Files.isRegularFile(path)) {
			throw new AssertionError("missing RecipeEditorScreenHandler source");
		}
		String source = Files.readString(path, StandardCharsets.UTF_8)
				.replaceAll("(?s)/\\*.*?\\*/", "")
				.replaceAll("(?m)//.*$", "")
				.replaceAll("\\s+", "");
		if (!source.contains("page==PAGE_BREWING?\"brewing\":\"recipes\"")) {
			throw new AssertionError(
					"recipe editor must write 1.20.1 data/<namespace>/recipes");
		}
		if (source.contains("page==PAGE_BREWING?\"brewing\":\"recipe\"")) {
			throw new AssertionError(
					"recipe editor must not use the 1.21 singular recipe directory");
		}
	}

	private static JsonObject read(String path) throws Exception {
		try (var stream = RecipeEditorContract.class.getResourceAsStream(path)) {
			if (stream == null) {
				throw new AssertionError("missing resource: " + path);
			}
			return JsonParser.parseReader(new InputStreamReader(stream, StandardCharsets.UTF_8))
					.getAsJsonObject();
		}
	}

	private RecipeEditorContract() {
	}
}

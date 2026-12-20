package com.mechaniciancombat.client;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

/** Keeps the r1614 localization aliases aligned with the upstream values. */
public final class LocalizationAliasContract {
	private static final int EXPECTED_KEYS = 715;
	private static final int EXPECTED_UPSTREAM_KEYS = 351;
	private static final int EXPECTED_UNIQUE_KEYS = 16;

	public static void main(String[] args) throws Exception {
		JsonObject en = readResource("/assets/tkgun/lang/en_us.json");
		JsonObject zh = readResource("/assets/tkgun/lang/zh_cn.json");
		checkKeys("en_us", en);
		checkKeys("zh_cn", zh);
		if (!en.keySet().equals(zh.keySet())) {
			throw new AssertionError("en_us and zh_cn key sets diverged");
		}

		Map<String, String> enAliases = new LinkedHashMap<>();
		enAliases.put("key.tkgun.backpack_action", "Active Skill");
		enAliases.put("item.tkgun.armor_piercing_bolt", "Plasma Shell");
		enAliases.put("item.tkgun.kinetic_sword", "Kinetic Sword");
		enAliases.put("tooltip.tkgun.kinetic_sword.description",
				"Kinetic blade with 6-hit combo & aerial EX follow-up.");
		enAliases.put("tooltip.tkgun.portable_launcher.storage",
				"Accepts fireworks, wind charges, tridents, bolts, fire charges, and TNT");
		enAliases.put("message.tkgun.shield_depleted",
				"Left Pauldron depleted; 30 second cooldown. "
						+ "Three kills within 10 seconds restore it immediately.");
		enAliases.put("category.tkgun", "Mechanician Weapons");
		enAliases.put("screen.tkgun.recipe_editor.shapeless", "Mode: Shapeless");
		requireRepresentatives(en, "en_us", enAliases);

		Map<String, String> zhAliases = new LinkedHashMap<>();
		zhAliases.put("key.tkgun.backpack_action", "主动技能");
		zhAliases.put("item.tkgun.armor_piercing_bolt", "电浆弹");
		zhAliases.put("item.tkgun.kinetic_sword", "逐岚之罡");
		zhAliases.put("tooltip.tkgun.kinetic_sword.description",
				"动能近战刃，六段连击与空中 EX 派生。");
		zhAliases.put("tooltip.tkgun.portable_launcher.storage",
				"支持烟花、风弹、三叉戟、熔铁弩矢、火焰弹与 TNT");
		zhAliases.put("message.tkgun.shield_depleted",
				"左肩盾已耗尽，进入 30 秒冷却；耗尽后 10 秒内击杀 3 个实体可立即恢复");
		zhAliases.put("category.tkgun", "机械师武器");
		zhAliases.put("screen.tkgun.recipe_editor.shapeless", "模式：无序合成");
		requireRepresentatives(zh, "zh_cn", zhAliases);

		Path upstreamRoot = Path.of(System.getProperty("user.dir"))
				.toAbsolutePath().getParent()
				.resolve("_upstream-MechanicianCombat")
				.resolve("neoforge-port")
				.resolve("src/main/resources/assets/mechaniciancombat/lang");
		if (!Files.isDirectory(upstreamRoot)) {
			System.out.println("LocalizationAliasContract: 715 keys each language, "
					+ "representative aliases aligned (upstream parity scan skipped)");
			return;
		}
		verifyUpstream("en_us", en, upstreamRoot);
		verifyUpstream("zh_cn", zh, upstreamRoot);
		System.out.println("LocalizationAliasContract: 715 keys each language, "
				+ "351 upstream originals/aliases aligned, 16 unique keys preserved");
	}

	private static void verifyUpstream(String lang, JsonObject current,
			Path upstreamRoot) throws Exception {
		JsonObject upstream = parse(Files.readString(
				upstreamRoot.resolve(lang + ".json"), StandardCharsets.UTF_8));
		if (upstream.keySet().size() != EXPECTED_UPSTREAM_KEYS) {
			throw new AssertionError(lang + " upstream key count changed: "
					+ upstream.keySet().size());
		}
		int unique = 0;
		for (Map.Entry<String, JsonElement> entry : upstream.entrySet()) {
			String originalKey = entry.getKey();
			String expected = entry.getValue().getAsString();
			requireValue(current, originalKey, expected, lang + " original");
			String aliasKey = originalKey.replace("mechaniciancombat", "tkgun");
			requireValue(current, aliasKey, expected, lang + " alias");
		}
		Set<String> upstreamKeys = upstream.keySet();
		for (String key : current.keySet()) {
			String aliasKey = upstreamKeys.stream()
					.filter(original -> original.replace(
							"mechaniciancombat", "tkgun").equals(key))
					.findAny().orElse(null);
			if (!upstreamKeys.contains(key) && aliasKey == null) {
				unique++;
			}
		}
		if (unique != EXPECTED_UNIQUE_KEYS) {
			throw new AssertionError(lang + " unique key count changed: " + unique);
		}
	}

	private static void checkKeys(String lang, JsonObject json) {
		if (json.keySet().size() != EXPECTED_KEYS) {
			throw new AssertionError(lang + " key count changed: "
					+ json.keySet().size() + " (expected " + EXPECTED_KEYS + ")");
		}
	}

	private static void requireRepresentatives(JsonObject json, String lang,
			Map<String, String> expected) {
		for (Map.Entry<String, String> entry : expected.entrySet()) {
			requireValue(json, entry.getKey(), entry.getValue(),
					lang + " representative");
		}
	}

	private static void requireValue(JsonObject json, String key,
			String expected, String scope) {
		JsonElement element = json.get(key);
		if (element == null || !element.isJsonPrimitive()
				|| !element.getAsJsonPrimitive().isString()) {
			throw new AssertionError(scope + " missing string key " + key);
		}
		if (!expected.equals(element.getAsString())) {
			throw new AssertionError(scope + " mismatch for " + key + ": "
					+ element.getAsString() + " != " + expected);
		}
	}

	private static JsonObject readResource(String path) throws Exception {
		try (var stream = LocalizationAliasContract.class.getResourceAsStream(path)) {
			if (stream == null) {
				throw new AssertionError("missing resource: " + path);
			}
			return JsonParser.parseReader(
					new InputStreamReader(stream, StandardCharsets.UTF_8))
					.getAsJsonObject();
		}
	}

	private static JsonObject parse(String text) {
		return JsonParser.parseString(text).getAsJsonObject();
	}

	private LocalizationAliasContract() {
	}
}

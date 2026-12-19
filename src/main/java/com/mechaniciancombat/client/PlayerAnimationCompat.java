package com.mechaniciancombat.client;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mechaniciancombat.TkGun;
import dev.kosmx.playerAnim.core.data.KeyframeAnimation;
import dev.kosmx.playerAnim.core.data.gson.AnimationSerializing;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.Resource;

import java.io.ByteArrayInputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Loads authored clips from {@code assets/tkgun/player_animations}.
 *
 * <p>PlayerAnimator 1.0.2 scans the singular {@code player_animation}
 * directory for its registry, while the upstream project ships plural
 * {@code player_animations}. This adapter uses PlayerAnimator's own
 * serializer so the runtime still receives native {@link KeyframeAnimation}
 * instances without duplicating the resource tree.</p>
 */
public final class PlayerAnimationCompat {
	private static Map<String, KeyframeAnimation> clips;

	public static KeyframeAnimation get(ResourceLocation id) {
		if (id == null) {
			return null;
		}
		Map<String, KeyframeAnimation> loaded = clips();
		KeyframeAnimation animation = loaded.get(id.getPath());
		if (animation == null) {
			animation = loaded.get(id.toString());
		}
		return animation;
	}

	private static Map<String, KeyframeAnimation> clips() {
		Map<String, KeyframeAnimation> cached = clips;
		if (cached != null) {
			return cached;
		}
		Map<String, KeyframeAnimation> loaded = new LinkedHashMap<>();
		try {
			Minecraft client = Minecraft.getInstance();
			if (client == null) {
				return Map.of();
			}
			Map<ResourceLocation, Resource> resources =
					client.getResourceManager().listResources(
							"player_animations",
							path -> path.getPath().endsWith(".json"));
			for (Map.Entry<ResourceLocation, Resource> entry
					: resources.entrySet()) {
				try (var stream = entry.getValue().open()) {
					byte[] bytes = stream.readAllBytes();
					JsonObject root;
					try (var reader = new InputStreamReader(
							new ByteArrayInputStream(bytes),
							StandardCharsets.UTF_8)) {
						root = JsonParser.parseReader(reader)
								.getAsJsonObject();
					}
					JsonObject animations =
							root.getAsJsonObject("animations");
					if (animations == null) {
						continue;
					}
					List<KeyframeAnimation> decoded =
							AnimationSerializing.deserializeAnimation(
									new ByteArrayInputStream(bytes));
					int index = 0;
					for (String name : animations.keySet()) {
						if (index >= decoded.size()) {
							break;
						}
						loaded.putIfAbsent(name, decoded.get(index++));
					}
				} catch (Exception exception) {
					TkGun.LOGGER.warn(
							"[mechaniciancombat] Failed to load PlayerAnimator resource {}",
							entry.getKey(), exception);
				}
			}
		} catch (Exception exception) {
			TkGun.LOGGER.warn(
					"[mechaniciancombat] Failed to scan PlayerAnimator resources",
					exception);
		}
		clips = Map.copyOf(loaded);
		return clips;
	}

	public static void clearCache() {
		clips = null;
	}

	private PlayerAnimationCompat() {
	}
}

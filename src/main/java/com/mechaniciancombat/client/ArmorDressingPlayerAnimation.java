package com.mechaniciancombat.client;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mechaniciancombat.TkGun;
import dev.kosmx.playerAnim.api.TransformType;
import dev.kosmx.playerAnim.api.layered.IAnimation;
import dev.kosmx.playerAnim.core.util.Vec3f;
import dev.kosmx.playerAnim.minecraftApi.PlayerAnimationAccess;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.resources.ResourceLocation;

import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;
import java.util.TreeMap;

/** Full-player authored pose used while the armor station is installing a set. */
public final class ArmorDressingPlayerAnimation implements IAnimation {
	private static final int LAYER_PRIORITY = 2200;
	private static final ResourceLocation CLIP =
			TkGun.id("player_animations/armor_dressing_station.json");
	private static final Map<Integer, ArmorDressingPlayerAnimation> LAYERS =
			new HashMap<>();
	private static final Map<ResourceLocation, Map<String, BoneChannels>> CACHE =
			new HashMap<>();

	private final AbstractClientPlayer player;

	private ArmorDressingPlayerAnimation(AbstractClientPlayer player) {
		this.player = player;
	}

	public static void register() {
		PlayerAnimationAccess.REGISTER_ANIMATION_EVENT.register((player, stack) -> {
			ArmorDressingPlayerAnimation animation =
					new ArmorDressingPlayerAnimation(player);
			stack.addAnimLayer(LAYER_PRIORITY, animation);
			LAYERS.put(player.getId(), animation);
		});
	}

	public static void clearAll() {
		LAYERS.clear();
		CACHE.clear();
	}

	@Override
	public boolean isActive() {
		return player != null && player.isAlive()
				&& ArmorDressingClientState.active(player.getId());
	}

	@Override
	public Vec3f get3DTransform(String part, TransformType type,
			float tickDelta, Vec3f fallback) {
		if (!isActive()) {
			return fallback;
		}
		String bone = switch (part) {
			case "torso" -> "body";
			case "rightArm" -> "rightArm";
			case "leftArm" -> "leftArm";
			default -> null;
		};
		if (bone == null) {
			return fallback;
		}
		BoneChannels channels = channels(CLIP).get(bone);
		if (channels == null) {
			return fallback;
		}
		long now = player.level().getGameTime();
		double seconds = Math.max(0.0D,
				now - ArmorDressingClientState.startedAt(player.getId())
						+ tickDelta) / 20.0D;
		if (type == TransformType.ROTATION) {
			Vec3 rotation = sample(channels.rotation(), seconds);
			return rotation == null ? fallback
					: new Vec3f((float) Math.toRadians(rotation.x()),
							(float) Math.toRadians(rotation.y()),
							(float) Math.toRadians(rotation.z()));
		}
		if (type == TransformType.POSITION) {
			Vec3 position = sample(channels.position(), seconds);
			return position == null ? fallback
					: new Vec3f(position.x(), position.y(), position.z());
		}
		return fallback;
	}

	@Override
	public void setupAnim(float tickDelta) {
	}

	private static Map<String, BoneChannels> channels(ResourceLocation clip) {
		Map<String, BoneChannels> cached = CACHE.get(clip);
		if (cached != null) {
			return cached;
		}
		Map<String, BoneChannels> loaded = new HashMap<>();
		try (var resource = Minecraft.getInstance().getResourceManager()
				.getResource(clip).orElseThrow().open();
			 var reader = new InputStreamReader(resource, StandardCharsets.UTF_8)) {
			JsonObject animations = JsonParser.parseReader(reader).getAsJsonObject()
					.getAsJsonObject("animations");
			for (String name : animations.keySet()) {
				JsonObject bones = animations.getAsJsonObject(name)
						.getAsJsonObject("bones");
				if (bones == null) {
					continue;
				}
				for (String boneName : bones.keySet()) {
					JsonObject bone = bones.getAsJsonObject(boneName);
					loaded.put(boneName, new BoneChannels(
							channel(bone.get("rotation")),
							channel(bone.get("position"))));
				}
			}
		} catch (Exception exception) {
			TkGun.LOGGER.error("[tkgun] 着装台动作读取失败：{}", clip, exception);
		}
		CACHE.put(clip, Map.copyOf(loaded));
		return CACHE.get(clip);
	}

	private static TreeMap<Double, Vec3> channel(JsonElement source) {
		if (source == null || !source.isJsonObject()) {
			return null;
		}
		TreeMap<Double, Vec3> frames = new TreeMap<>();
		for (var frame : source.getAsJsonObject().entrySet()) {
			JsonElement value = frame.getValue();
			if (value.isJsonObject()) {
				JsonObject object = value.getAsJsonObject();
				if (object.has("post")) {
					value = object.get("post");
				} else if (object.has("vector")) {
					value = object.get("vector");
				}
			}
			Vec3 vector = vector(value);
			if (vector != null) {
				frames.put(Double.parseDouble(frame.getKey()), vector);
			}
		}
		return frames.isEmpty() ? null : frames;
	}

	private static Vec3 vector(JsonElement value) {
		if (value == null || !value.isJsonArray()
				|| value.getAsJsonArray().size() != 3) {
			return null;
		}
		return new Vec3(value.getAsJsonArray().get(0).getAsFloat(),
				value.getAsJsonArray().get(1).getAsFloat(),
				value.getAsJsonArray().get(2).getAsFloat());
	}

	private static Vec3 sample(TreeMap<Double, Vec3> frames, double seconds) {
		if (frames == null || frames.isEmpty()) {
			return null;
		}
		var first = frames.firstEntry();
		var last = frames.lastEntry();
		if (seconds <= first.getKey()) {
			return first.getValue();
		}
		if (seconds >= last.getKey()) {
			return last.getValue();
		}
		var before = frames.floorEntry(seconds);
		var after = frames.ceilingEntry(seconds);
		double span = after.getKey() - before.getKey();
		float t = span <= 1.0E-8D ? 1.0F
				: (float) ((seconds - before.getKey()) / span);
		Vec3 a = before.getValue();
		Vec3 b = after.getValue();
		return new Vec3(a.x() + (b.x() - a.x()) * t,
				a.y() + (b.y() - a.y()) * t,
				a.z() + (b.z() - a.z()) * t);
	}

	private record BoneChannels(TreeMap<Double, Vec3> rotation,
								TreeMap<Double, Vec3> position) {
	}

	private record Vec3(float x, float y, float z) {
	}
}

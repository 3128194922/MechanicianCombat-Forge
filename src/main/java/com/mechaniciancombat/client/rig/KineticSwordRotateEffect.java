package com.mechaniciancombat.client.rig;

import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import com.mechaniciancombat.TkGun;
import com.mechaniciancombat.client.GunClientState;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import software.bernie.geckolib.cache.object.GeoBone;

import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;
import java.util.TreeMap;

/** 动能剑挥砍特效面的独立时钟采样。 */
public final class KineticSwordRotateEffect {
	private static final ResourceLocation ANIMATION =
			TkGun.id("animations/entity/kinetic_sword_rig.animation.json");
	private static final Map<String, Map<String, BoneChannels>> CACHE = new HashMap<>();
	private static final Vec3 ZERO = new Vec3(0.0F, 0.0F, 0.0F);
	private static final Vec3 ONE = new Vec3(1.0F, 1.0F, 1.0F);

	public static boolean isEffectBone(String name) {
		return name != null && ("EFFECT".equals(name)
				|| name.matches("ATK_[1-8](-2)?"));
	}

	public static boolean isVisible(Entity entity, String animation, float partialTick) {
		GunClientState.Entry entry = entity == null ? null
				: GunClientState.get(entity.getId());
		if (entry == null || entry.state != TkGun.State.MELEE
				|| entry.meleeReturning || animation == null) {
			return false;
		}
		double speed = com.mechaniciancombat.client.KineticSwordFirstPersonState
				.attackAnimationSpeed(entry);
		double seconds = (GunClientState.effectElapsed(entity.getId())
				+ partialTick) * speed / 20.0D;
		EffectSample sample = effectSample(animation, seconds);
		Map<String, BoneChannels> bones = load().get(sample.animation());
		if (bones == null) {
			return false;
		}
		for (String bone : bones.keySet()) {
			if (!bone.startsWith("ATK_")) {
				continue;
			}
			BoneChannels channels = channels(sample.animation(), bone);
			Vec3 scale = sampleScaleForInterval(
					channels == null ? null : channels.scale(), sample.seconds(),
					effectStepSeconds(entry));
			if (scale != null && Math.abs(scale.x()) > 1.0E-4F
					&& Math.abs(scale.y()) > 1.0E-4F
					&& Math.abs(scale.z()) > 1.0E-4F) {
				return true;
			}
		}
		return false;
	}

	public static void apply(GeoBone bone, Entity entity, String animation, float partialTick) {
		if (!isEffectBone(bone.getName())) {
			return;
		}
		GunClientState.Entry entry = entity == null ? null
				: GunClientState.get(entity.getId());
		if (entry == null || entry.state != TkGun.State.MELEE
				|| entry.meleeReturning || animation == null) {
			hide(bone);
			return;
		}
		double speed = com.mechaniciancombat.client.KineticSwordFirstPersonState
				.attackAnimationSpeed(entry);
		double seconds = (GunClientState.effectElapsed(entity.getId())
				+ partialTick) * speed / 20.0D;
		EffectSample sample = effectSample(animation, seconds);
		BoneChannels channels = channels(sample.animation(), bone.getName());
		Vec3 rotation = sample(channels == null ? null : channels.rotation(), sample.seconds());
		if (rotation != null) {
			bone.setRotX((float) Math.toRadians(rotation.x()));
			bone.setRotY((float) Math.toRadians(rotation.y()));
			bone.setRotZ((float) Math.toRadians(rotation.z()));
		}
		Vec3 position = sample(channels == null ? null : channels.position(), sample.seconds());
		if (position != null) {
			bone.setPosX(position.x());
			bone.setPosY(position.y());
			bone.setPosZ(position.z());
		}
		Vec3 scale = sampleScaleForInterval(
				channels == null ? null : channels.scale(), sample.seconds(),
				effectStepSeconds(entry));
		setScale(bone, scale == null
				? ("EFFECT".equals(bone.getName()) ? ONE : ZERO) : scale);
	}

	public static void clearCache() {
		CACHE.clear();
	}

	private static void setScale(GeoBone bone, Vec3 scale) {
		bone.setScaleX(scale.x());
		bone.setScaleY(scale.y());
		bone.setScaleZ(scale.z());
	}

	private static void hide(GeoBone bone) {
		setScale(bone, ZERO);
	}

	private static BoneChannels channels(String animation, String bone) {
		Map<String, BoneChannels> bones = load().get(animation);
		return bones == null ? null : bones.get(bone);
	}

	private static Map<String, Map<String, BoneChannels>> load() {
		if (!CACHE.isEmpty()) {
			return CACHE;
		}
		try (var stream = Minecraft.getInstance().getResourceManager()
				.getResource(ANIMATION).orElseThrow().open();
			 var reader = new InputStreamReader(stream, StandardCharsets.UTF_8)) {
			var animations = JsonParser.parseReader(reader).getAsJsonObject()
					.getAsJsonObject("animations");
			for (String animationName : animations.keySet()) {
				var animation = animations.getAsJsonObject(animationName);
				if (animation == null || !animation.has("bones")) {
					continue;
				}
				var bones = animation.getAsJsonObject("bones");
				Map<String, BoneChannels> parsed = new HashMap<>();
				for (String boneName : bones.keySet()) {
					if (!isEffectBone(boneName)) {
						continue;
					}
					var bone = bones.getAsJsonObject(boneName);
					parsed.put(boneName, new BoneChannels(
							channel(bone.get("rotation")),
							channel(bone.get("position")),
							channel(bone.get("scale"))));
				}
				CACHE.put(animationName, Map.copyOf(parsed));
			}
		} catch (Exception exception) {
			TkGun.LOGGER.error("[tkgun] 动能剑挥砍特效读取失败", exception);
		}
		return CACHE;
	}

	private static TreeMap<Double, Vec3> channel(JsonElement source) {
		if (source == null) {
			return null;
		}
		TreeMap<Double, Vec3> frames = new TreeMap<>();
		if (source.isJsonArray()) {
			Vec3 constant = vector(source);
			if (constant != null) {
				frames.put(0.0D, constant);
				return frames;
			}
			return null;
		}
		if (!source.isJsonObject()) {
			return null;
		}
		var framesObject = source.getAsJsonObject();
		if (framesObject.has("vector")) {
			Vec3 constant = vector(framesObject.get("vector"));
			if (constant != null) {
				frames.put(0.0D, constant);
				return frames;
			}
			return null;
		}
		for (var frame : framesObject.entrySet()) {
			Vec3 vector = vectorValue(frame.getValue());
			if (vector != null) {
				frames.put(Double.parseDouble(frame.getKey()), vector);
			}
		}
		return frames.isEmpty() ? null : frames;
	}

	private static Vec3 vectorValue(JsonElement value) {
		if (value == null || !value.isJsonObject()) {
			return vector(value);
		}
		var object = value.getAsJsonObject();
		if (object.has("vector")) {
			return vector(object.get("vector"));
		}
		return object.has("post") ? vectorValue(object.get("post")) : null;
	}

	private static Vec3 vector(JsonElement value) {
		if (value == null || !value.isJsonArray() || value.getAsJsonArray().size() != 3) {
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
		var frame = frames.floorEntry(seconds);
		return frame == null ? frames.firstEntry().getValue() : frame.getValue();
	}

	/**
	 * 服务端会把第 2/3 轮连段压到 3 甚至 1 tick，特效窗口可能整段落在两次
	 * 客户端采样之间。这里回看一个 tick 对应的动画时间，只要区间内出现过
	 * 非零 scale 就维持这一帧的特效，避免最后几段刀光被“跳帧”吞掉。
	 */
	private static Vec3 sampleScaleForInterval(TreeMap<Double, Vec3> frames,
											   double seconds, double stepSeconds) {
		Vec3 current = sample(frames, seconds);
		if (current != null && !isZero(current)) {
			return current;
		}
		if (frames == null || frames.isEmpty() || stepSeconds <= 0.0D) {
			return current;
		}
		double from = Math.max(0.0D, seconds - stepSeconds);
		if (from >= seconds) {
			return current;
		}
		Vec3 visible = null;
		for (Vec3 value : frames.subMap(from, true, seconds, true).values()) {
			if (!isZero(value)) {
				visible = value;
			}
		}
		return visible != null ? visible : current;
	}

	/**
	 * 本地 draft 连段（2-3 / 4-5）是两段普通攻击的合并片段，作者没有给它们
	 * 拷贝 ATK_* 刀光通道。这里把 0.3333s 的两个命中点映射回对应的普通片段：
	 * 2-3 -> GS_ATK_2 / GS_ATK_3，4-5 -> GS_ATK_4 / GS_ATK_5。
	 */
	private static EffectSample effectSample(String animation, double seconds) {
		if ("GS_ATK_2-3_draft".equals(animation)) {
			return seconds < 0.3333D
					? new EffectSample("GS_ATK_2", seconds)
					: new EffectSample("GS_ATK_3", seconds - 0.3333D);
		}
		if ("GS_ATK_4-5_draft".equals(animation)) {
			return seconds < 0.3333D
					? new EffectSample("GS_ATK_4", seconds)
					: new EffectSample("GS_ATK_5", seconds - 0.3333D);
		}
		return new EffectSample(animation, seconds);
	}

	private static double effectStepSeconds(GunClientState.Entry entry) {
		return com.mechaniciancombat.client.KineticSwordFirstPersonState
				.attackAnimationSpeed(entry) / 20.0D;
	}

	private static boolean isZero(Vec3 value) {
		return value == null
				|| (Math.abs(value.x()) <= 1.0E-4F
				&& Math.abs(value.y()) <= 1.0E-4F
				&& Math.abs(value.z()) <= 1.0E-4F);
	}

	private record BoneChannels(TreeMap<Double, Vec3> rotation,
								TreeMap<Double, Vec3> position,
								TreeMap<Double, Vec3> scale) {
	}

	private record EffectSample(String animation, double seconds) {
	}

	private record Vec3(float x, float y, float z) {
	}

	private KineticSwordRotateEffect() {
	}
}

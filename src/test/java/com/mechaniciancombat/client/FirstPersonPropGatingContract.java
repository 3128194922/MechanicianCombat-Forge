package com.mechaniciancombat.client;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * 第一人称道具必须**有门控**：不能在只是"背包里装着某个模块"时就常驻显示。
 *
 * <p>历史缺陷：炮台第一人称道具最初没有展开判定，玩家只要装了便携/自动炮台模块，
 * 第一人称就会一直举着一门炮 —— 直到核对上游 `turretActivated` 才发现。
 *
 * <p>本契约对源码做结构性断言（剥掉注释后匹配），只在开发树存在源文件时执行。
 */
public final class FirstPersonPropGatingContract {
	public static void main(String[] args) throws Exception {
		String propsPath = "src/main/java/com/mechaniciancombat/client/CombatPropFirstPersonRenderer.java";
		String props = source(propsPath);
		requireContains(compact(methodBody(props, "renderTurret", propsPath)),
				"turretActivated",
				"turret first-person prop must be gated by turretActivated()");
		requireContains(compact(methodBody(props, "renderHunterAnchor", propsPath)),
				"HunterSpearSkillClientState.isActive",
				"hunter anchor first-person prop must be gated by skill activity");

		String propMixinPath =
				"src/main/java/com/mechaniciancombat/mixin/CombatPropFirstPersonMixin.java";
		String propMixin = source(propMixinPath);
		requireHeadCancellable(propMixin, "renderHandsWithItems",
				"mechaniciancombat$renderSkillFpa", propMixinPath);
		String skillHead = compact(methodBody(propMixin,
				"mechaniciancombat$renderSkillFpa", propMixinPath));
		requireContains(skillHead, "TkGun.isBasicCombatWeapon(player)",
				"skill-first-person path must preserve the held-weapon opt-out");
		requireContains(skillHead,
				"SoulAnchorSkillClientState.firstPersonActive(id)",
				"soul anchor first-person must be gated by skill phase");
		requireContains(skillHead, "WarBannerSkillClientState.isActive(id)",
				"war banner first-person must be gated by skill activity");
		requireContains(skillHead, "SoulAnchorFirstPersonRenderer.render(",
				"HEAD skill path must render the soul anchor prop");
		requireContains(skillHead, "WarBannerFirstPersonRenderer.render(",
				"HEAD skill path must render the war banner prop");
		requireContains(skillHead, "ci.cancel()",
				"skill HEAD path must suppress the vanilla hand");

		String propReturn = compact(methodBody(propMixin,
				"mechaniciancombat$renderCombatPropFpa", propMixinPath));
		requireContains(propReturn, "CombatPropFirstPersonRenderer.renderHunterAnchor(",
				"RETURN path must keep the hunter anchor composite");
		requireContains(propReturn, "CombatPropFirstPersonRenderer.renderTurret(",
				"RETURN path must keep the turret composite");
		requireMissing(propReturn, "SoulAnchorFirstPersonRenderer",
				"RETURN path must not duplicate the soul anchor prop");
		requireMissing(propReturn, "WarBannerFirstPersonRenderer",
				"RETURN path must not duplicate the war banner prop");

		String kineticPath =
				"src/main/java/com/mechaniciancombat/mixin/KineticSwordFirstPersonMixin.java";
		String kinetic = source(kineticPath);
		requireHeadCancellable(kinetic, "renderHandsWithItems",
				"mechaniciancombat$renderKineticSwordFpa", kineticPath);
		String kineticHead = compact(methodBody(kinetic,
				"mechaniciancombat$renderKineticSwordFpa", kineticPath));
		requireContains(kineticHead, "TkGun.isBasicCombatWeapon(player)",
				"combat weapon first-person must be gated by the held item");
		requireContains(kineticHead, "CombatBackpackClientState.turretActivated",
				"combined weapon first-person path must keep the turret gate");
		requireContains(kineticHead, "ci.cancel()",
				"held combat weapon path must suppress the vanilla hand");
		System.out.println("FirstPersonPropGatingContract: every first-person prop is gated");
	}

	private static String source(String relativePath) throws Exception {
		Path path = Path.of(relativePath);
		if (!Files.isRegularFile(path)) {
			throw new AssertionError("required source file is missing: " + relativePath);
		}
		return stripComments(Files.readString(path, StandardCharsets.UTF_8));
	}

	private static void requireHeadCancellable(String source, String targetMethod,
			String injectedMethod, String relativePath) {
		int methodIndex = source.indexOf("void " + injectedMethod + "(");
		if (methodIndex < 0) {
			throw new AssertionError("method " + injectedMethod + " not found in " + relativePath);
		}
		int annotationIndex = source.lastIndexOf("@Inject", methodIndex);
		if (annotationIndex < 0) {
			throw new AssertionError(injectedMethod + " is missing @Inject in " + relativePath);
		}
		String annotation = compact(source.substring(annotationIndex, methodIndex));
		requireContains(annotation, "method=\"" + targetMethod + "\"",
				injectedMethod + " must target " + targetMethod);
		requireContains(annotation, "at=@At(\"HEAD\")",
				injectedMethod + " must inject at HEAD");
		requireContains(annotation, "cancellable=true",
				injectedMethod + " must be cancellable");
	}

	private static String methodBody(String source, String methodName,
			String relativePath) {
		int nameIndex = source.indexOf(methodName);
		if (nameIndex < 0) {
			throw new AssertionError("method " + methodName + " not found in " + relativePath);
		}
		int open = source.indexOf('{', nameIndex);
		if (open < 0) {
			throw new AssertionError("method " + methodName + " has no body in " + relativePath);
		}
		int depth = 0;
		for (int index = open; index < source.length(); index++) {
			char current = source.charAt(index);
			if (current == '{') {
				depth++;
			} else if (current == '}' && --depth == 0) {
				return source.substring(open + 1, index);
			}
		}
		throw new AssertionError("unterminated method " + methodName + " in " + relativePath);
	}

	private static void requireContains(String text, String expected, String message) {
		if (!text.contains(expected)) {
			throw new AssertionError(message + " (missing " + expected + ")");
		}
	}

	private static void requireMissing(String text, String forbidden, String message) {
		if (text.contains(forbidden)) {
			throw new AssertionError(message + " (found " + forbidden + ")");
		}
	}

	private static String compact(String source) {
		return source.replaceAll("\\s+", "");
	}

	private static String stripComments(String source) {
		return source.replaceAll("(?s)/\\*.*?\\*/", "").replaceAll("(?m)//.*$", "");
	}

	private FirstPersonPropGatingContract() {
	}
}

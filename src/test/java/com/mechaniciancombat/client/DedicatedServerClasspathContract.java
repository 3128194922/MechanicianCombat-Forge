package com.mechaniciancombat.client;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

/**
 * 公共侧（非 `client`、非 `mixin`）编译产物禁止出现 `net/minecraft/client` 引用。
 *
 * <p>历史缺陷：`ThunderHammerFpaItem` 的关键帧回调直接读 `Minecraft.player`，
 * 该字段类型是 `LocalPlayer`；专用服务端在 `RegisterEvent` 阶段加载物品类做校验时
 * 就会 `Attempted to load class net/minecraft/client/player/LocalPlayer for invalid
 * dist DEDICATED_SERVER`，整个模组注册失败。
 *
 * <p>本契约扫描 `build/classes/java/main` 的 class 常量池，源码树不存在时跳过。
 */
public final class DedicatedServerClasspathContract {
	private static final String FORBIDDEN = "net/minecraft/client";

	public static void main(String[] args) throws Exception {
		Path classes = Path.of("build/classes/java/main/com/mechaniciancombat");
		if (!Files.isDirectory(classes)) {
			System.out.println("DedicatedServerClasspathContract: no compiled classes, skipped");
			return;
		}
		List<String> offenders = new ArrayList<>();
		try (Stream<Path> files = Files.walk(classes)) {
			files.filter(path -> path.toString().endsWith(".class"))
					.filter(DedicatedServerClasspathContract::isCommonSide)
					.filter(DedicatedServerClasspathContract::referencesClient)
					.forEach(path -> offenders.add(
							classes.relativize(path).toString().replace('\\', '/')));
		}
		if (!offenders.isEmpty()) {
			throw new AssertionError("公共侧类引用了客户端类，专用服务端会在注册阶段崩溃："
					+ String.join(", ", offenders));
		}
		System.out.println("DedicatedServerClasspathContract: common side is client-free");
	}

	private static boolean isCommonSide(Path path) {
		String name = path.toString().replace('\\', '/');
		return !name.contains("/client/") && !name.contains("/mixin/");
	}

	private static boolean referencesClient(Path path) {
		try {
			return new String(Files.readAllBytes(path), StandardCharsets.ISO_8859_1)
					.contains(FORBIDDEN);
		} catch (IOException exception) {
			throw new IllegalStateException("cannot read " + path, exception);
		}
	}

	private DedicatedServerClasspathContract() {
	}
}

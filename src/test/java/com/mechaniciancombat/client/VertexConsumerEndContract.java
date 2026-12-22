package com.mechaniciancombat.client;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

/**
 * 1.20.1 的 {@code VertexConsumer} 需要显式 {@code endVertex()} 才会提交顶点。
 * 上游 1.21.1 的链式调用没有这一步，移植时必须保证每条 vertex 链都以
 * {@code endVertex()} 结束，否则模型/特效会静默不可见（盔甲身体消失即为此坑）。
 * 使用 {@code NEW_ENTITY} 的公告板还必须写齐 overlay、亮度和 normal，
 * 否则提交时会抛出 {@code Not filled all elements of the vertex}。
 */
public final class VertexConsumerEndContract {
	private VertexConsumerEndContract() {
	}

	public static void main(String[] args) throws Exception {
		Path sourceRoot = Path.of("src/main/java");
		if (!Files.isDirectory(sourceRoot)) {
			System.out.println("VertexConsumerEndContract: source tree missing, skipped");
			return;
		}
		List<String> offenders = new ArrayList<>();
		try (Stream<Path> files = Files.walk(sourceRoot)) {
			files.filter(path -> path.toString().endsWith(".java"))
					.sorted()
					.forEach(path -> checkFile(path, offenders));
		}
		if (!offenders.isEmpty()) {
			throw new AssertionError(
					"VertexConsumer chain contract violation in Forge 1.20.1: "
							+ String.join(", ", offenders));
		}
		System.out.println(
				"VertexConsumerEndContract: all vertex chains are complete");
	}

	private static void checkFile(Path file, List<String> offenders) {
		String source;
		try {
			source = Files.readString(file, StandardCharsets.UTF_8);
		} catch (IOException exception) {
			throw new IllegalStateException("cannot read " + file, exception);
		}
		boolean usesNewEntityLayer =
				source.contains("AnchorLockRenderLayers.create(")
						|| source.contains(
								"AnchorLockRenderLayers.createDepthTested(");
		int searchFrom = 0;
		while (true) {
			int call = source.indexOf(".vertex(", searchFrom);
			if (call < 0) {
				return;
			}
			int open = source.indexOf('(', call);
			int close = matchingParen(source, open);
			if (close < 0) {
				offenders.add(relative(file) + ":" + lineOf(source, call));
				return;
			}
			int semicolon = source.indexOf(';', close + 1);
			if (semicolon < 0) {
				offenders.add(relative(file) + ":" + lineOf(source, call));
				return;
			}
			String chain = source.substring(close + 1, semicolon);
			List<String> missing = new ArrayList<>();
			if (!chain.contains(".endVertex(")) {
				missing.add("endVertex");
			}
			if (usesNewEntityLayer && chain.contains(".uv2(")) {
				if (!chain.contains(".overlayCoords(")) {
					missing.add("overlayCoords");
				}
				if (!chain.contains(".normal(")) {
					missing.add("normal");
				}
			}
			if (!missing.isEmpty()) {
				offenders.add(relative(file) + ":" + lineOf(source, call)
						+ " missing " + String.join("/", missing));
			}
			searchFrom = semicolon + 1;
		}
	}

	private static int matchingParen(String source, int open) {
		int depth = 0;
		for (int index = open; index < source.length(); index++) {
			char current = source.charAt(index);
			if (current == '(') {
				depth++;
			} else if (current == ')') {
				depth--;
				if (depth == 0) {
					return index;
				}
			}
		}
		return -1;
	}

	private static int lineOf(String source, int offset) {
		int line = 1;
		for (int index = 0; index < offset; index++) {
			if (source.charAt(index) == '\n') {
				line++;
			}
		}
		return line;
	}

	private static String relative(Path file) {
		return file.toString().replace('\\', '/');
	}
}

package com.mechaniciancombat.util;

import net.minecraft.resources.ResourceLocation;

import java.nio.charset.StandardCharsets;
import java.util.UUID;

/** Deterministic 1.20.1 UUID adapter for 1.21 resource-location modifier ids. */
public final class AttributeIds {
	public static UUID uuid(ResourceLocation id) {
		return UUID.nameUUIDFromBytes(id.toString().getBytes(StandardCharsets.UTF_8));
	}

	private AttributeIds() {
	}
}

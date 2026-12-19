package com.mechaniciancombat.util;

import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

public final class BoxCompat {
	private BoxCompat() {
	}

	/** 1.21 com.mechaniciancombat.util.BoxCompat.of(center, sizeX, sizeY, sizeZ) equivalent. */
	public static AABB of(Vec3 center, double sizeX, double sizeY, double sizeZ) {
		double halfX = sizeX * 0.5D;
		double halfY = sizeY * 0.5D;
		double halfZ = sizeZ * 0.5D;
		return new AABB(center.x - halfX, center.y - halfY, center.z - halfZ,
				center.x + halfX, center.y + halfY, center.z + halfZ);
	}
}

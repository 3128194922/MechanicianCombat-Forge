package com.mechaniciancombat.mixin;

import net.minecraft.world.entity.projectile.FireworkRocketEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Lets backpack missiles survive the unpowered cold-launch phase. */
@Mixin(FireworkRocketEntity.class)
public interface FireworkRocketEntityAccessor {
	@Accessor("lifetime")
	void mechaniciancombat$setLifeTime(int lifeTime);

	@Accessor("lifetime")
	int mechaniciancombat$getLifeTime();
}

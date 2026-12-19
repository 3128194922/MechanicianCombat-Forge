package com.mechaniciancombat.mixin;

import com.mechaniciancombat.CombatRollCooldownAccess;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Accessor for the optional Combat Roll client cooldown manager. */
@Mixin(targets = "net.combatroll.internals.RollManager", remap = false)
public interface CombatRollCooldownMixin extends CombatRollCooldownAccess {
	@Accessor(value = "maxRolls", remap = false)
	int mechaniciancombat$maxRolls();

	@Accessor(value = "availableRolls", remap = false)
	int mechaniciancombat$availableRolls();

	@Accessor(value = "timeSinceLastRoll", remap = false)
	void mechaniciancombat$setTimeSinceLastRoll(int ticks);

	@Accessor(value = "currentCooldownProgress", remap = false)
	void mechaniciancombat$setCooldownProgress(int progress);

	@Accessor(value = "availableRolls", remap = false)
	void mechaniciancombat$setAvailableRolls(int rolls);
}

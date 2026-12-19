package com.mechaniciancombat;

/** Duck interface for Combat Roll's client-only cooldown state fields. */
public interface CombatRollCooldownAccess {
	int mechaniciancombat$maxRolls();

	int mechaniciancombat$availableRolls();

	void mechaniciancombat$setTimeSinceLastRoll(int ticks);

	void mechaniciancombat$setCooldownProgress(int progress);

	void mechaniciancombat$setAvailableRolls(int rolls);
}

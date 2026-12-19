package com.mechaniciancombat;

import net.combatroll.internals.RollingEntity;
import net.minecraft.world.entity.player.Player;

/** Clears Combat Roll's client-authoritative cooldown when the reset item is used. */
public final class CombatRollClientCooldown {
	public static void clear(Player player) {
		if (!CombatRollHook.isInstalled()
				|| !(player instanceof RollingEntity rolling)) {
			return;
		}
		if (rolling.getRollManager() instanceof CombatRollCooldownAccess access) {
			access.mechaniciancombat$setTimeSinceLastRoll(0);
			access.mechaniciancombat$setCooldownProgress(0);
			access.mechaniciancombat$setAvailableRolls(access.mechaniciancombat$maxRolls());
		}
	}

	private CombatRollClientCooldown() {
	}
}

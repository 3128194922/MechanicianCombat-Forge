package com.mechaniciancombat.item;

/** Plain-JDK regression checks for backpack attachment transitions. */
public final class BackpackTableTransitionContract {
	public static void main(String[] args) {
		check(BackpackTableTransition.shouldDetachPreviousBackpack(true, true, false),
				"swapping to a different backpack must detach the previous modules");
		check(!BackpackTableTransition.shouldDetachPreviousBackpack(true, true, true),
				"an unchanged backpack must keep its installed modules attached");
		check(BackpackTableTransition.shouldDetachPreviousBackpack(true, false, false),
				"removing a backpack must detach its installed modules");
		check(!BackpackTableTransition.shouldDetachPreviousBackpack(false, true, false),
				"inserting the first backpack must not detach unrelated modules");
		com.mechaniciancombat.client.rig.ArmorPartPolicyContract.main(args);
		com.mechaniciancombat.client.rig.ArmorModelAlignmentContract.main(args);
		AmmoRingRulesContract.main(args);
		com.mechaniciancombat.client.ShoulderCameraAnglesContract.main(args);
		com.mechaniciancombat.client.ReticleLayoutContract.main(args);
		com.mechaniciancombat.client.HipFireOriginContract.main(args);
		com.mechaniciancombat.client.AimTransitionContract.main(args);
		com.mechaniciancombat.client.ClientAimStateContract.main(args);
		com.mechaniciancombat.client.SoulAnchorSprintControlContract.main(args);
		com.mechaniciancombat.client.HeatVentVertexContract.main(args);
		com.mechaniciancombat.client.VentEmissionTrackerContract.main(args);
		com.mechaniciancombat.client.GunPerspectiveGuardContract.main(args);
		com.mechaniciancombat.RollDirectionContract.main(args);
		try { CuriosUnequipContract.main(args); }
		catch (Exception e) { throw new AssertionError("Curios unequip contract", e); }
		try { com.mechaniciancombat.TridentMotionContract.main(args); }
		catch (Exception e) { throw new AssertionError("Trident motion contract", e); }
		try { com.mechaniciancombat.client.LocalizationAliasContract.main(args); }
		catch (Exception e) { throw new AssertionError("Localization alias contract", e); }
		try { com.mechaniciancombat.client.DodgeSprintControlContract.main(args); }
		catch (Exception e) { throw new AssertionError("Dodge sprint control contract", e); }
	}

	private static void check(boolean condition, String message) {
		if (!condition) {
			throw new AssertionError(message);
		}
	}

	private BackpackTableTransitionContract() {
	}
}

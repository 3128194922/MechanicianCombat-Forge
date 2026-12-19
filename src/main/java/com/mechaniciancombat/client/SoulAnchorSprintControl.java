package com.mechaniciancombat.client;

/** Sprint-key ownership rules for the soul-anchor hold input. */
public final class SoulAnchorSprintControl {
    public static boolean ownsSprint(boolean sprintKeyDown, boolean sprinting, boolean skillReady) {
        return sprintKeyDown && sprinting && skillReady;
    }

    private SoulAnchorSprintControl() {
    }
}

package com.mechaniciancombat.client;

/** The soul-anchor input must not consume sprint before the server confirms READY. */
public final class SoulAnchorSprintControlContract {
    public static void main(String[] args) {
        check(!SoulAnchorSprintControl.ownsSprint(true, true, false),
                "ordinary sprint must survive a soul-anchor key press");
        check(!SoulAnchorSprintControl.ownsSprint(false, true, true),
                "a released sprint key must not suppress sprint");
        check(!SoulAnchorSprintControl.ownsSprint(true, false, true),
                "an idle player must not force a sprint reset");
        check(SoulAnchorSprintControl.ownsSprint(true, true, true),
                "a server-confirmed READY skill may suppress sprint while charging");
    }

    private static void check(boolean condition, String message) {
        if (!condition) {
            throw new AssertionError(message);
        }
    }

    private SoulAnchorSprintControlContract() {
    }
}

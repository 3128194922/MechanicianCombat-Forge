package com.mechaniciancombat.client;

/** Plain-JDK regression checks for the independent r396 shoulder-camera angles. */
public final class ShoulderCameraAnglesContract {
    public static void main(String[] args) {
        ShoulderCameraAngles camera = new ShoulderCameraAngles(179.0F, 0.0F);
        camera.turn(20.0D, 1000.0D);
        close(camera.yaw(), -178.0F, "mouse yaw must wrap without taking the body yaw");
        close(camera.pitch(), 90.0F, "pitch must clamp at +90");
        camera.turn(0, -2000);
        close(camera.pitch(), -90.0F, "pitch must clamp at -90");
        close(ShoulderCameraAngles.steerYaw(0, 0, 1), -4, "A turns left by at most four degrees");
        close(ShoulderCameraAngles.steerYaw(0, 0, -1), 4, "D turns right by at most four degrees");
        float yaw = 0;
        for (int i = 0; i < 30; i++) yaw = ShoulderCameraAngles.steerYaw(yaw, 0, 1);
        close(yaw, -45, "held steering converges to the 45-degree target");
        close(ShoulderCameraAngles.steerYaw(179, -179, 0), -179, "steering takes shortest wraparound path");
        camera.reset(40, 15);
        close(camera.yaw(), 40, "new session resets yaw");
        close(camera.pitch(), 15, "new session resets pitch");
        try {
            var begin = ShoulderCameraAngles.class.getMethod("beginTick");
            var steer = ShoulderCameraAngles.class.getMethod("steerTo", float.class);
            var render = ShoulderCameraAngles.class.getMethod("renderYaw", float.class);
            camera.reset(179, 0);
            begin.invoke(camera);
            steer.invoke(camera, -177f);
            close((float) render.invoke(camera, 0f), 179, "tick starts at previous yaw");
            close((float) render.invoke(camera, .5f), -179, "camera takes shortest path across yaw wrap");
            close((float) render.invoke(camera, 1f), -177, "tick ends at current yaw");
            camera.turn(20, 0);
            close((float) render.invoke(camera, .5f), -176, "mouse movement remains immediate during steering");
            begin.invoke(camera);
            close((float) render.invoke(camera, .5f), -174, "released steering must not replay the last turn");
            camera.reset(40, 15);
            close((float) render.invoke(camera, .5f), 40, "camera reset must not interpolate from an old session");
        } catch (ReflectiveOperationException e) {
            throw new AssertionError("camera interpolation contract", e);
        }
        checkR1614CouplingContract();
        System.out.println("ShoulderCameraAnglesContract: r1614 camera and focus decoupling checks passed");
    }

    private static void checkR1614CouplingContract() {
        for (var state : new com.mechaniciancombat.TkGun.State[] {
                com.mechaniciancombat.TkGun.State.AIM,
                com.mechaniciancombat.TkGun.State.AIM_FAST,
                com.mechaniciancombat.TkGun.State.AIM_SLIDE,
                com.mechaniciancombat.TkGun.State.AIM_HOLD,
                com.mechaniciancombat.TkGun.State.MORTAR_TO_FOCUS}) {
            if (!state.isAiming())
                throw new AssertionError("r1614 aiming state must report isAiming: " + state);
        }
        for (var state : new com.mechaniciancombat.TkGun.State[] {
                com.mechaniciancombat.TkGun.State.ROLL,
                com.mechaniciancombat.TkGun.State.ROLL_TO_IDLE,
                com.mechaniciancombat.TkGun.State.SLIDE,
                com.mechaniciancombat.TkGun.State.SLIDE_READY}) {
            if (!state.isDodgeMotion() || !state.blocksAimInput())
                throw new AssertionError("dodge state must own the camera and block aim: " + state);
        }
        if (com.mechaniciancombat.TkGun.State.IDLE.blocksAimInput())
            throw new AssertionError("idle must remain decoupled and aimable");
        String source;
        try {
            source = java.nio.file.Files.readString(
                    java.nio.file.Path.of("src/main/java/com/mechaniciancombat/client/ShoulderCouplingState.java"),
                    java.nio.charset.StandardCharsets.UTF_8);
        } catch (java.io.IOException error) {
            throw new AssertionError("cannot read ShoulderCouplingState", error);
        }
        String code = source.replaceAll("\\s+", " ");
        if (!code.contains("GunClientState.focusish(id) || GunClientState.aimLocked(id)")) {
            throw new AssertionError("focus and aim locks must keep the shoulder camera decoupled");
        }
        if (!code.contains("case ROLL, ROLL_TO_IDLE, SLIDE, SLIDE_READY, OVERHEAT, OVER, INSPECT, SKILL_JUMP, FALL_ATTACK, FALL_ATTACK_RECOVERY -> false;")) {
            throw new AssertionError("dodge and non-aim action states must disable coupling");
        }
    }

    private static void close(float actual, float expected, String message) {
        if (Math.abs(actual - expected) > 0.0001F) throw new AssertionError(message + ": " + actual);
    }
}

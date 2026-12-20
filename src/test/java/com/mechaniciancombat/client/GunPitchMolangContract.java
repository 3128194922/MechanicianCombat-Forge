package com.mechaniciancombat.client;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import software.bernie.geckolib.core.molang.MolangParser;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;

/** Evaluates the shipped chest expressions with GeckoLib's parser at three pitch angles. */
public final class GunPitchMolangContract {
    private static double pitch;
    private static double yaw;
    public static void main(String[] args) throws Exception {
        MolangParser.INSTANCE.setValue("query.head_x_rotation", () -> pitch);
        MolangParser.INSTANCE.setValue("query.head_y_rotation", () -> yaw);
        MolangParser.INSTANCE.setValue("query.body_x_rotation", () -> pitch);
        String[] shared = {
                "stand_shooting", "Focus_hold", "Focus_shooting_extra",
                "Focus_shooting1", "Focus_shooting4", "Focus_shooting6",
                "Focus_shooting7"
        };
        for (String variant : new String[]{"bowgun", "abyssal_ancient_cannon",
                "veritas_et_justitia"}) {
            String path = "/assets/tkgun/animations/entity/" + variant
                    + "_rig.animation.json";
            JsonObject animations;
            try (var stream = GunPitchMolangContract.class.getResourceAsStream(path)) {
                if (stream == null) throw new AssertionError("missing animations: " + path);
                animations = JsonParser.parseReader(
                                new InputStreamReader(stream, StandardCharsets.UTF_8))
                        .getAsJsonObject().getAsJsonObject("animations");
            }
            validateAllMolang(animations, path);
            for (String name : shared) {
                check(animations, name, null);
            }
            for (String name : new String[]{
                    "Focus_shooting_extra", "Focus_shooting1", "Focus_shooting4",
                    "Focus_shooting6", "Focus_shooting7"}) {
                checkFocusBodyYaw(animations, path, name);
            }
            check(animations, "Focus_ready", "0.0");
            check(animations, "Focus_over_shooting", "0.0");
            check(animations, "Focus_over_shooting", "2.5");
        }
        System.out.println("GunPitchMolangContract: pitch expressions follow input");
    }

    private static void validateAllMolang(JsonElement element, String path) {
        if (element.isJsonPrimitive()) {
            String value = element.getAsString();
            if (value.contains("query.") || value.contains("math.")) {
                try {
                    MolangParser.parseExpression(value);
                } catch (Throwable error) {
                    throw new AssertionError("Molang parse failed in " + path + ": " + value, error);
                }
            }
            return;
        }
        if (element.isJsonArray()) {
            for (JsonElement child : element.getAsJsonArray()) {
                validateAllMolang(child, path);
            }
            return;
        }
        if (element.isJsonObject()) {
            for (var entry : element.getAsJsonObject().entrySet()) {
                validateAllMolang(entry.getValue(), path);
            }
        }
    }

    private static void checkFocusBodyYaw(JsonObject animations, String path, String name)
            throws Exception {
        JsonObject clip = animations.getAsJsonObject(name);
        if (clip == null) {
            throw new AssertionError("missing animation " + name + " in " + path);
        }
        JsonObject body = clip.getAsJsonObject("bones").getAsJsonObject("body");
        JsonObject rotation = body == null ? null : body.getAsJsonObject("rotation");
        if (rotation == null) {
            throw new AssertionError(name + " has no body rotation in " + path);
        }
        for (var entry : rotation.entrySet()) {
            JsonElement keyframe = entry.getValue();
            if (!keyframe.isJsonArray() || keyframe.getAsJsonArray().size() < 2) {
                continue;
            }
            JsonElement value = keyframe.getAsJsonArray().get(1);
            if (!value.isJsonPrimitive() || !value.getAsString().contains("query.head_y_rotation")) {
                continue;
            }
            var expression = MolangParser.parseExpression(value.getAsString());
            for (double sample : new double[]{-180, 0, 60, 90, 120, 180}) {
                yaw = sample;
                double expected = Math.min(0.0D, (90.0D - sample) / 6.0D);
                double actual = expression.get();
                if (Math.abs(actual - expected) > 1e-9D) {
                    throw new AssertionError(name + " head-yaw body rotation mismatch at "
                            + sample + " in " + path + ": " + actual + " != " + expected);
                }
            }
        }
    }

    private static void check(JsonObject animations, String name, String key)
            throws Exception {
        JsonObject clip = animations.getAsJsonObject(name);
        if (clip == null) {
            throw new AssertionError("missing animation " + name);
        }
        JsonObject bones = clip.getAsJsonObject("bones");
        JsonObject chest = bones == null ? null : bones.getAsJsonObject("chest");
        if (chest == null || !chest.has("rotation")) {
            throw new AssertionError(name + " has no chest rotation");
        }
        var rotation = chest.get("rotation");
        JsonArray values;
        if (key == null) {
            if (rotation.isJsonArray()) {
                values = rotation.getAsJsonArray();
            } else {
                var selected = rotation.getAsJsonObject().entrySet().iterator()
                        .next().getValue();
                values = selected.isJsonObject() && selected.getAsJsonObject().has("vector")
                        ? selected.getAsJsonObject().getAsJsonArray("vector")
                        : selected.getAsJsonArray();
            }
        } else {
            var keyed = rotation.getAsJsonObject();
            var selected = keyed.has(key) ? keyed.get(key)
                    : keyed.entrySet().iterator().next().getValue();
            values = selected.isJsonObject() && selected.getAsJsonObject().has("vector")
                    ? selected.getAsJsonObject().getAsJsonArray("vector")
                    : selected.getAsJsonArray();
        }
        var first = values.get(0);
        if (!first.isJsonPrimitive() || !first.getAsString().contains("query.")) {
            return;
        }
        var expression = MolangParser.parseExpression(first.getAsString());
        double[] inputs = {-60, 0, 60};
        double previous = Double.NaN;
        for (double input : inputs) {
            pitch = input;
            double actual = expression.get();
            if (!Double.isFinite(actual)) {
                throw new AssertionError(name + " produced non-finite pitch");
            }
            if (!Double.isNaN(previous) && actual >= previous) {
                throw new AssertionError(name + " pitch is not monotonically decreasing");
            }
            previous = actual;
        }
    }
}

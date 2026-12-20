package com.mechaniciancombat;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

/** Static contract for trident gravity branches and floating-trident orientation. */
public final class TridentMotionContract {
	public static void main(String[] args) throws Exception {
		Path path = Path.of(
				"src/main/java/com/mechaniciancombat/mixin/TridentGravityMixin.java");
		if (!Files.isRegularFile(path)) {
			throw new AssertionError("missing TridentGravityMixin source");
		}
		String source = Files.readString(path, StandardCharsets.UTF_8)
				.replaceAll("(?s)/\\*.*?\\*/", "")
				.replaceAll("(?m)//.*$", "")
				.replaceAll("\\s+", "");

		require(source, "@ModifyArg", "missing ModifyArg gravity hook");
		require(source, "setDeltaMovement(DDD)V",
				"gravity hook must target AbstractArrow.setDeltaMovement");
		require(source, "index=1", "gravity hook must modify the Y component");
		require(source, "nextY+0.05D-0.017D",
				"BOLT trident gravity must be 0.017");
		require(source, "nextY+0.05D-(0.05D/3.0D)",
				"backpack projectile gravity must be one third");
		require(source, "molten.isGunFired()", "missing MoltenTrident branch");
		require(source, "returnnextY+0.05D",
				"gun-fired molten trident must receive zero gravity");

		require(source, "@Inject(method=\"tick\",at=@At(\"TAIL\"))",
				"missing floating trident tick TAIL orientation hook");
		require(source, "instanceofThrownTridenttrident",
				"orientation hook must target ThrownTrident");
		require(source, "instanceofMoltenTridentEntity",
				"orientation hook must exclude MoltenTridentEntity");
		require(source, "!trident.isNoGravity()", "must require no-gravity state");
		require(source, "!trident.isNoPhysics()", "must require no-physics state");
		require(source, "if(trident.isSilent())", "missing silent idle branch");
		require(source, "trident.setXRot(90.0F);trident.xRotO=90.0F;",
				"silent orbiting trident must stand upright");
		require(source, "Mth.atan2(velocity.x,velocity.z)",
				"non-silent trident must derive yaw from velocity");
		require(source, "Mth.atan2(velocity.y,horizontal)",
				"non-silent trident must derive pitch from velocity");
		require(source, "trident.setYRot(forwardYaw);trident.setXRot(forwardPitch);",
				"non-silent trident must face its velocity");
		require(source, "Mth.wrapDegrees(forwardYaw-trident.yRotO)",
				"yaw lag must use wrapped angle delta");
		require(source, ">90.0F", "large yaw reversals must snap previous yaw");
		require(source, ">45.0F", "large pitch changes must snap previous pitch");
		require(source, "trident.yRotO=forwardYaw", "previous yaw must snap");
		require(source, "trident.xRotO=forwardPitch", "previous pitch must snap");
		System.out.println(
				"TridentMotionContract: gravity branches and orientation aligned");
	}

	private static void require(String source, String expected, String message) {
		if (!source.contains(expected)) {
			throw new AssertionError(message + " (missing " + expected + ")");
		}
	}

	private TridentMotionContract() {
	}
}

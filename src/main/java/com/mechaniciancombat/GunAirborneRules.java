package com.mechaniciancombat;

import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.player.Player;

/** Shared definition of ordinary free flight for gun gameplay. */
public final class GunAirborneRules {
    public static final float IDLE_AFTER_DISTANCE = 1.0F;

    public static boolean isOrdinaryAirborne(Player player) {
        return player.isAlive()
                && !player.onGround()
                && !player.getAbilities().flying
                && !player.isFallFlying()
                && !player.isSpectator()
                && !player.isPassenger()
                && !player.noPhysics
                && !player.isInWater()
                && !player.isInLava()
                && !player.onClimbable()
                && !player.isAutoSpinAttack()
                && !player.isSleeping()
                && !player.hasEffect(MobEffects.LEVITATION);
    }

    private GunAirborneRules() {
    }
}

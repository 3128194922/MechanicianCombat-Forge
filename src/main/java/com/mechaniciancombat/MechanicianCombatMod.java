package com.mechaniciancombat;

import com.mechaniciancombat.combat.WindChargeFallProtection;
import com.mechaniciancombat.event.BackpackFireworkSelfDamageHandler;
import com.mechaniciancombat.neoforge.RegistryBridge;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;

/** Forge entry point for the tkgun content and lifecycle. */
@Mod(TkGun.MOD_ID)
public final class MechanicianCombatMod {
    public MechanicianCombatMod() {
        IEventBus modBus = FMLJavaModLoadingContext.get().getModEventBus();
        RegistryBridge.install(modBus, () -> new TkGunServer().onInitialize());
        ForgeEventBridge.install(modBus);
        MinecraftForge.EVENT_BUS.addListener(BackpackFireworkSelfDamageHandler::onLivingHurt);
        MinecraftForge.EVENT_BUS.addListener(WindChargeFallProtection::onLivingTick);
        MinecraftForge.EVENT_BUS.addListener(WindChargeFallProtection::onLivingFall);
        DistExecutor.unsafeRunWhenOn(Dist.CLIENT,
                () -> com.mechaniciancombat.client.ForgeClientBootstrap::install);
    }
}

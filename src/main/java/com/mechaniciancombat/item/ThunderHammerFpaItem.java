package com.mechaniciancombat.item;

import com.mechaniciancombat.client.ThunderHammerFirstPersonState;
import net.minecraft.world.item.Item;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import software.bernie.geckolib.animatable.GeoItem;
import software.bernie.geckolib.core.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.core.animation.AnimationController;
import software.bernie.geckolib.core.animation.AnimatableManager;
import software.bernie.geckolib.core.animation.RawAnimation;
import software.bernie.geckolib.core.object.PlayState;
import software.bernie.geckolib.util.GeckoLibUtil;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/** 只用于雷锤第一人称渲染的隐藏控制器物品。 */
public final class ThunderHammerFpaItem extends Item implements GeoItem {
	private static final Map<String, RawAnimation> RAW = new ConcurrentHashMap<>();
	private final AnimatableInstanceCache animationCache = GeckoLibUtil.createInstanceCache(this);

	public ThunderHammerFpaItem(Properties properties) {
		super(properties);
	}

	@Override
	public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
		controllers.add(new AnimationController<>(this, "hammer_fpa", 0, state -> {
			ThunderHammerFirstPersonState.animationTick(state.getAnimationTick());
			String name = ThunderHammerFirstPersonState.animationName();
			if (name == null || name.isBlank()) {
				return PlayState.STOP;
			}
			return state.setAndContinue(rawFor(name));
		}).setAnimationSpeedHandler(item -> ThunderHammerFirstPersonState.animationSpeed())
				.setParticleKeyframeHandler(event -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT,
						() -> () -> com.mechaniciancombat.client.ThunderHammerParticleEvents
								.playForLocalPlayer(event.getKeyframeData().getEffect(),
										event.getKeyframeData().getLocator()))));
	}

	private static RawAnimation rawFor(String name) {
		return RAW.computeIfAbsent(name, key -> isLooping(key)
				? RawAnimation.begin().thenLoop(key)
				: RawAnimation.begin().thenPlayAndHold(key));
	}

	private static boolean isLooping(String name) {
		return "idle".equals(name) || "GS_run".equals(name)
				|| "idle-gallop".equals(name) || name.startsWith("GS_walk_");
	}

	@Override
	public AnimatableInstanceCache getAnimatableInstanceCache() {
		return animationCache;
	}
}

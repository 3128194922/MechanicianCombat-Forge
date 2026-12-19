package net.fabricmc.fabric.api.client.particle.v1;

import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.SimpleParticleType;

import java.util.LinkedHashMap;
import java.util.Map;

public final class ParticleFactoryRegistry {
	@FunctionalInterface
	public interface PendingParticleFactory<T extends ParticleOptions> {
		ParticleProvider<T> create(SpriteSet spriteProvider);
	}

	private static final ParticleFactoryRegistry INSTANCE = new ParticleFactoryRegistry();
	private final Map<SimpleParticleType, PendingParticleFactory<?>> factories =
			new LinkedHashMap<>();

	private ParticleFactoryRegistry() {
	}

	public static ParticleFactoryRegistry getInstance() {
		return INSTANCE;
	}

	public <T extends ParticleOptions> void register(SimpleParticleType type,
			PendingParticleFactory<T> factory) {
		factories.put(type, factory);
	}

	public Map<SimpleParticleType, PendingParticleFactory<?>> factories() {
		return factories;
	}
}

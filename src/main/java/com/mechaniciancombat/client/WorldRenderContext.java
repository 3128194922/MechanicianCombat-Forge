package com.mechaniciancombat.client;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Camera;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;

/** Forge-facing render context used by the ported foreground renderers. */
public record WorldRenderContext(ClientLevel level, PoseStack poseStack,
		MultiBufferSource consumers, Camera cameraDelegate, float partialTick) {
	public ClientLevel getWorld() {
		return level;
	}

	public WorldView world() {
		return level == null ? null : new WorldView(level);
	}

	public PoseStack getPoseStack() {
		return poseStack;
	}

	public PoseStack matrixStack() {
		return poseStack;
	}

	public MultiBufferSource getConsumers() {
		return consumers;
	}

	public MultiBufferSource consumers() {
		return consumers;
	}

	public Camera getCamera() {
		return cameraDelegate;
	}

	public CameraView camera() {
		return cameraDelegate == null ? null
				: new CameraView(cameraDelegate);
	}

	public float getPartialTick() {
		return partialTick;
	}

	public TickCounter tickCounter() {
		return new TickCounter(partialTick);
	}

	public record WorldView(ClientLevel delegate) {
		public long getGameTime() {
			return delegate.getGameTime();
		}

		public Entity getEntity(int id) {
			return delegate.getEntity(id);
		}

		public List<Entity> getEntities() {
			List<Entity> result = new ArrayList<>();
			for (Entity entity : delegate.entitiesForRendering()) {
				result.add(entity);
			}
			return result;
		}

		public <T extends Entity> List<T> getEntitiesOfClass(Class<T> type,
				AABB area, Predicate<? super T> predicate) {
			return delegate.getEntitiesOfClass(type, area, predicate);
		}
	}

	public record CameraView(Camera delegate) {
		public Vec3 position() {
			return delegate.getPosition();
		}

		public Quaternionf getRotation() {
			return delegate.rotation();
		}
	}

	public record TickCounter(float partialTick) {
		public float getGameTimeDeltaPartialTick(boolean ignored) {
			return partialTick;
		}
	}
}

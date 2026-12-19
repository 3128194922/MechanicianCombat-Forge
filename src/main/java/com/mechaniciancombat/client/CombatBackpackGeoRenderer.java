package com.mechaniciancombat.client;

import com.mechaniciancombat.TkGun;
import com.mechaniciancombat.item.BackpackUpgradeData;
import com.mechaniciancombat.item.CombatBackpackAnimation;
import com.mechaniciancombat.item.CombatBackpackItem;
import com.mechaniciancombat.item.ProfessionBackpackVisual;
import com.mechaniciancombat.item.SuitProfessionRegistry;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.RenderType;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.MultiBufferSource;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3d;
import org.joml.Vector3f;
import org.joml.Vector4f;
import software.bernie.geckolib.cache.object.BakedGeoModel;
import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.cache.object.GeoCube;
import software.bernie.geckolib.cache.object.GeoQuad;
import software.bernie.geckolib.cache.object.GeoVertex;
import software.bernie.geckolib.cache.texture.AnimatableTexture;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.renderer.GeoObjectRenderer;
import software.bernie.geckolib.util.RenderUtils;

import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Unified {@link GeoObjectRenderer} for the combat backpack and war-banner
 * replacement model across all three render contexts:
 * <ul>
 *   <li>Vanilla player renderer ({@link CombatBackpackAccessoryRenderer})</li>
 *   <li>Custom player rig ({@link com.tk.gun.client.rig.CombatBackpackRigLayer})</li>
 *   <li>Modification table 3D preview ({@link com.tk.gun.client.screen.BackpackModificationTableScreen})</li>
 * </ul>
 *
 * <p>Uses a single waist-relative ({@code y = 12}) coordinate frame with zero
 * item-centering offsets, conditional flame rendering (only when a jump thruster
 * is equipped), cached scaled flame cubes, and zero-regex O(1) locator sampling.</p>
 */
public final class CombatBackpackGeoRenderer
		extends GeoObjectRenderer<CombatBackpackItem> {
	private static final ResourceLocation FLAME_TEXTURE =
			TkGun.id("textures/entity/combat_backpack_flame.png");
	/**
	 * Base geometry uses a 48x48 atlas while combat_backpack_flame.png is a
	 * 16x48 3-frame blaze flipbook synced at 8 FPS (125 ms/frame) with the
	 * F1 boot thruster's effect cubes.
	 */
	private static final float FLAME_U_SCALE = 3.0F;
	private static final int FLAME_FRAME_COUNT = 3;
	private static final long FLAME_FRAME_MS = 125L;
	private static final Set<String> MISSILE_PORT_BONES = Set.of(
			"port1_left", "port2_left", "port3_left",
			"port1_right", "port2_right", "port3_right");
	/**
	 * Offset that maps the unified waist-relative backpack model into the exact
	 * GUI preview frame previously produced by the legacy shifted geo +
	 * GeoItemRenderer (+0.5, +0.51, +0.5) centering.
	 */
	private static final float PREVIEW_OFFSET_X = 0.75F;
	private static final float PREVIEW_OFFSET_Y = -0.24F;
	private static final float PREVIEW_OFFSET_Z = 0.375F;

	private static final Map<ResourceLocation, CombatBackpackGeoRenderer> INSTANCES =
			new HashMap<>();

	private static final Map<Integer, Vec3> FRONT_POSITIONS = new HashMap<>();
	private static final Map<Integer, Vec3> FRONT_WORLD_OFFSETS = new HashMap<>();
	private static final Map<Integer, Vec3> FRONT_LOCAL_OFFSETS = new HashMap<>();
	private static final Map<Integer, Long> FRONT_SAMPLE_TICKS = new HashMap<>();
	private static final Map<Integer, Vec3> REAR_POSITIONS = new HashMap<>();
	private static final Map<Integer, Vec3> REAR_LOCAL_OFFSETS = new HashMap<>();
	private static final Map<Integer, Long> REAR_SAMPLE_TICKS = new HashMap<>();
	private static final Map<Integer, Vec3> SUMMON_LOCATORS = new HashMap<>();
	private static final Map<Integer, Vec3> SUMMON_LOCATOR_LOCAL_OFFSETS = new HashMap<>();
	private static final Map<Integer, Long> SUMMON_LOCATOR_TICKS = new HashMap<>();
	private static final Map<Integer, Map<String, Vec3>> MISSILE_PORT_POSITIONS =
			new HashMap<>();
	private static final Map<Integer, Long> MISSILE_PORT_TICKS = new HashMap<>();
	private static final Map<Integer, Vec3> CANONICAL_FRONT_OFFSETS = new HashMap<>();
	private static final Map<Integer, AimFilter> AIM_FILTERS = new HashMap<>();
	private static final Set<String> POSE_ISOLATION_DIAGNOSTICS = new HashSet<>();
	private static final Map<GeoCube, GeoCube[]> SCALED_FLAME_CUBES =
			new IdentityHashMap<>();

	private static final double AIM_EXP_RATE = 18.0D;
	private static final double AIM_MAX_SLEW_RAD_PER_SEC = Math.toRadians(540.0D);
	private static final float AIM_BLEND_IN_SECONDS = 0.14F;
	private static final float AIM_BLEND_OUT_SECONDS = 0.22F;
	private static final double AIM_MIN_PITCH_SIN = Math.sin(Math.toRadians(-65.0D));
	private static final double AIM_MAX_PITCH_SIN = Math.sin(Math.toRadians(75.0D));
	private static final double VISUAL_LEAD_SPEED_REF = 2.2D;
	private static final double VISUAL_LEAD_MAX_TICKS = 4.0D;
	private static final float RECOIL_KICK_PIXELS = 1.6F;
	private static final float RECOIL_PITCH_RAD = (float) Math.toRadians(4.5D);

	private final ProfessionBackpackVisual.AssetSpec assetSpec;
	private LivingEntity currentEntity;
	private float currentTickDelta;
	private boolean previewMode;
	private boolean flamePass;
	private boolean laserPass;
	private boolean attachedCoreInstalled;
	private boolean attachedMissileBox;
	private BackpackUpgradeData.LauncherType attachedLauncherType =
			BackpackUpgradeData.LauncherType.NONE;
	private boolean attachedAutoLauncherVisible;
	private boolean attachedJumpThruster;

	private static final class AimFilter {
		int targetId = -1;
		long lastTimeNs = -1L;
		Vec3 direction = Vec3.ZERO;
		float aimBlend = 0.0F;
		float lastYaw = 0.0F;
		boolean hasAppliedPose;
		float appliedYaw;
		float appliedSmoothBlend;
		float appliedPitch;
		float appliedRecoilPosY;
		float appliedRecoilPosZ;
	}

	private CombatBackpackGeoRenderer(
			ProfessionBackpackVisual.AssetSpec assetSpec) {
		super(new CombatBackpackGeoModel(assetSpec));
		this.assetSpec = assetSpec;
	}

	public static CombatBackpackGeoRenderer get(
			ProfessionBackpackVisual.AssetSpec spec) {
		if (spec == null) {
			return null;
		}
		return INSTANCES.computeIfAbsent(
				spec.variantKey(),
				ignored -> new CombatBackpackGeoRenderer(spec));
	}

	/**
	 * Resolves the isolated per-profession backpack renderer for a suit or
	 * backpack stack, or {@code null} when the profession has no independent
	 * backpack model/animation yet.
	 */
	public static CombatBackpackGeoRenderer getForStack(ItemStack stack) {
		return get(SuitProfessionRegistry.resolveBackpackVisual(stack));
	}

	public static CombatBackpackGeoRenderer get(boolean banner) {
		return get(banner
				? SuitProfessionRegistry.WARDEN_BANNER_BACKPACK_ASSET
				: SuitProfessionRegistry.GUNNER_BACKPACK_ASSET);
	}

	public static CombatBackpackGeoRenderer getAccessory(boolean banner) {
		return get(banner);
	}

	public static CombatBackpackGeoRenderer getRig(boolean banner) {
		return get(banner);
	}

	public static CombatBackpackGeoRenderer getPreview(boolean banner) {
		return get(banner);
	}

	public static boolean usesBannerBackpack(ItemStack stack) {
		return BackpackUpgradeData.canUseLauncher(stack)
				&& BackpackUpgradeData.launcherType(stack)
						== BackpackUpgradeData.LauncherType.BATTLE_BANNER;
	}

	public static void clearPoseDiagnostics() {
		POSE_ISOLATION_DIAGNOSTICS.clear();
	}

	/** Removes all cached locators and aim filters for a departed/reset player. */
	public static void evictPlayer(int playerId) {
		FRONT_POSITIONS.remove(playerId);
		FRONT_WORLD_OFFSETS.remove(playerId);
		FRONT_LOCAL_OFFSETS.remove(playerId);
		FRONT_SAMPLE_TICKS.remove(playerId);
		REAR_POSITIONS.remove(playerId);
		REAR_LOCAL_OFFSETS.remove(playerId);
		REAR_SAMPLE_TICKS.remove(playerId);
		SUMMON_LOCATORS.remove(playerId);
		SUMMON_LOCATOR_LOCAL_OFFSETS.remove(playerId);
		SUMMON_LOCATOR_TICKS.remove(playerId);
		MISSILE_PORT_POSITIONS.remove(playerId);
		MISSILE_PORT_TICKS.remove(playerId);
		CANONICAL_FRONT_OFFSETS.remove(playerId);
		AIM_FILTERS.remove(playerId);
	}

	/** Evicts cached entries for entities that are no longer loaded in the client world. */
	public static void pruneMissingEntities(Minecraft client) {
		if (client == null || client.level == null) {
			return;
		}
		Set<Integer> stale = null;
		for (Integer id : FRONT_POSITIONS.keySet()) {
			if (client.level.getEntity(id) == null) {
				if (stale == null) {
					stale = new HashSet<>();
				}
				stale.add(id);
			}
		}
		for (Integer id : AIM_FILTERS.keySet()) {
			if (client.level.getEntity(id) == null) {
				if (stale == null) {
					stale = new HashSet<>();
				}
				stale.add(id);
			}
		}
		for (Integer id : MISSILE_PORT_POSITIONS.keySet()) {
			if (client.level.getEntity(id) == null) {
				if (stale == null) {
					stale = new HashSet<>();
				}
				stale.add(id);
			}
		}
		for (Integer id : SUMMON_LOCATORS.keySet()) {
			if (client.level.getEntity(id) == null) {
				if (stale == null) {
					stale = new HashSet<>();
				}
				stale.add(id);
			}
		}
		if (stale != null) {
			for (Integer id : stale) {
				evictPlayer(id);
			}
		}
	}

	/**
	 * Entity ids are only unique inside one client world. Clear cached locator
	 * samples when the world/session changes so a reused remote id cannot
	 * inherit another player's launcher position or animation phase.
	 */
	public static void clearSessionCaches() {
		FRONT_POSITIONS.clear();
		FRONT_WORLD_OFFSETS.clear();
		FRONT_LOCAL_OFFSETS.clear();
		FRONT_SAMPLE_TICKS.clear();
		REAR_POSITIONS.clear();
		REAR_LOCAL_OFFSETS.clear();
		REAR_SAMPLE_TICKS.clear();
		SUMMON_LOCATORS.clear();
		SUMMON_LOCATOR_LOCAL_OFFSETS.clear();
		SUMMON_LOCATOR_TICKS.clear();
		MISSILE_PORT_POSITIONS.clear();
		MISSILE_PORT_TICKS.clear();
		CANONICAL_FRONT_OFFSETS.clear();
		AIM_FILTERS.clear();
		POSE_ISOLATION_DIAGNOSTICS.clear();
		SCALED_FLAME_CUBES.clear();
	}

	/**
	 * Draws the selected backpack in the modification table GUI while forcing
	 * the Maintenance pose via the deterministic bone sampler.
	 */
	public void renderMaintenancePreview(
			ItemStack stack,
			PoseStack matrices,
			MultiBufferSource consumers,
			int light,
			int overlay) {
		if (!(stack.getItem() instanceof CombatBackpackItem item)) {
			return;
		}
		this.currentEntity = null;
		this.previewMode = true;
		this.attachedLauncherType = BackpackUpgradeData.canUseLauncher(stack)
				? BackpackUpgradeData.launcherType(stack)
				: BackpackUpgradeData.LauncherType.NONE;
		this.attachedAutoLauncherVisible = this.attachedLauncherType
				== BackpackUpgradeData.LauncherType.AUTO
				&& com.mechaniciancombat.item.ArmorUpgradeData.hasGunnerLauncher(stack);
		this.attachedJumpThruster = this.attachedLauncherType
				== BackpackUpgradeData.LauncherType.JUMP_THRUSTER;
		this.attachedCoreInstalled = BackpackUpgradeData.hasCore(stack);
		this.attachedMissileBox = BackpackUpgradeData.canUseMissileBox(stack);
		this.flamePass = false;
		this.laserPass = false;
		matrices.pushPose();
		try {
			matrices.translate(PREVIEW_OFFSET_X, PREVIEW_OFFSET_Y, PREVIEW_OFFSET_Z);
			ResourceLocation texture = getTextureLocation(item);
			RenderType layer = getRenderType(item, texture, consumers, 0.0F);
			VertexConsumer buffer = consumers.getBuffer(layer);
			render(matrices, item, consumers, layer, buffer, light);
			if (consumers instanceof MultiBufferSource.BufferSource immediate) {
				immediate.endBatch();
			}
			com.mojang.blaze3d.systems.RenderSystem.enableDepthTest();
		} finally {
			matrices.popPose();
			this.previewMode = false;
			this.attachedLauncherType = BackpackUpgradeData.LauncherType.NONE;
			this.attachedAutoLauncherVisible = false;
			this.attachedJumpThruster = false;
			this.attachedCoreInstalled = false;
			this.attachedMissileBox = false;
			this.flamePass = false;
			this.laserPass = false;
		}
	}

	public void renderAttached(ItemStack stack, LivingEntity entity, PoseStack matrices,
							   MultiBufferSource consumers, int light, float tickDelta) {
		if (!(stack.getItem() instanceof CombatBackpackItem item)) {
			return;
		}
		this.currentEntity = entity;
		this.currentTickDelta = tickDelta;
		this.previewMode = false;
		this.flamePass = false;
		this.laserPass = false;
		CombatBackpackAnimation.setRenderingPlayer(entity.getId());
		BackpackUpgradeData.LauncherType installedType =
				BackpackUpgradeData.canUseLauncher(stack)
						? BackpackUpgradeData.launcherType(stack)
						: BackpackUpgradeData.LauncherType.NONE;
		// Always trust the currently worn suit stack instead of falling back to
		// a stale syncedType from a previous profession during U-slot swaps.
		this.attachedLauncherType = installedType;
		this.attachedAutoLauncherVisible = this.attachedLauncherType
				== BackpackUpgradeData.LauncherType.AUTO
				&& com.mechaniciancombat.item.ArmorUpgradeData.hasGunnerLauncher(stack);
		this.attachedJumpThruster = this.attachedLauncherType
				== BackpackUpgradeData.LauncherType.JUMP_THRUSTER;
		this.attachedCoreInstalled = BackpackUpgradeData.hasCore(stack);
		this.attachedMissileBox = BackpackUpgradeData.canUseMissileBox(stack);
		CombatBackpackAnimation.setManualJumpRendering(true);
		try {
			ResourceLocation texture = getTextureLocation(item);
			RenderType layer = getRenderType(item, texture, consumers, tickDelta);
			VertexConsumer buffer = consumers.getBuffer(layer);
			render(matrices, item, consumers, layer, buffer, light);
			// Only run the second animated-flame pass when a jump thruster is
			// installed AND flames are active (synced with boot thruster effect:
			// active flight, swimming pose, or boot slow-fall cushioning).
			if (this.attachedJumpThruster && !assetSpec.staticModel()
					&& assetSpec.flameTextureLocation() != null
					&& isBackpackFlameActive(entity)) {
				this.flamePass = true;
				try {
					RenderType flameLayer = RenderType.entityCutoutNoCull(
							assetSpec.flameTextureLocation());
					VertexConsumer flameBuffer = consumers.getBuffer(flameLayer);
					render(matrices, item, consumers, flameLayer, flameBuffer, light);
				} finally {
					this.flamePass = false;
				}
			}
			// Run a translucent emissive pass for the auto-turret laser sight
			// only while actively locked onto a target.
			if (this.attachedAutoLauncherVisible && !assetSpec.staticModel()
					&& isAutoLaserSightActive(entity)) {
				this.laserPass = true;
				try {
					RenderType laserLayer =
							RenderType.entityTranslucentEmissive(texture, false);
					VertexConsumer laserBuffer = consumers.getBuffer(laserLayer);
					render(matrices, item, consumers, laserLayer, laserBuffer, light);
				} finally {
					this.laserPass = false;
				}
			}
		} finally {
			CombatBackpackAnimation.clearRenderingPlayer();
			this.currentEntity = null;
			this.currentTickDelta = 0.0F;
			this.attachedLauncherType = BackpackUpgradeData.LauncherType.NONE;
			this.attachedAutoLauncherVisible = false;
			this.attachedJumpThruster = false;
			this.attachedCoreInstalled = false;
			this.attachedMissileBox = false;
			this.flamePass = false;
			this.laserPass = false;
		}
	}

	@Override
	public void preRender(PoseStack poseStack,
						  CombatBackpackItem animatable,
						  BakedGeoModel model,
						  MultiBufferSource bufferSource,
						  VertexConsumer buffer,
						  boolean isReRender,
						  float partialTick,
						  int packedLight,
						  int packedOverlay,
						  float red, float green, float blue, float alpha) {
		// Omit GeoObjectRenderer's default (+0.5, +0.51, +0.5) centering offset so
		// the model renders strictly at the caller's waist-relative origin.
		this.objectRenderTranslations =
				new Matrix4f(poseStack.last().pose());
		scaleModelForRender(this.scaleWidth, this.scaleHeight,
				poseStack, animatable, model, isReRender,
				partialTick, packedLight, packedOverlay);
	}

	@Override
	public void actuallyRender(PoseStack matrices, CombatBackpackItem animatable,
							   BakedGeoModel model, RenderType renderType,
							   MultiBufferSource consumers, VertexConsumer buffer,
							   boolean isReRender, float tickDelta, int packedLight,
							   int packedOverlay, float red, float green, float blue, float alpha) {
		// Always pass isReRender=true so GeckoLib's shared item AnimationController
		// never overwrites bones driven by CombatBackpackPoseAnimation.
		super.actuallyRender(matrices, animatable, model, renderType, consumers,
				buffer, true, tickDelta, packedLight, packedOverlay, red, green, blue, alpha);
		if (attachedJumpThruster && currentEntity != null) {
			CombatBackpackAnimation.Phase phase =
					CombatBackpackAnimation.phase(currentEntity.getId());
			String key = currentEntity.getId() + ":" + phase + ":"
					+ (flamePass ? "flame" : "body");
			if (POSE_ISOLATION_DIAGNOSTICS.add(key)) {
				TkGun.LOGGER.info(
						"[mechaniciancombat] backpack pose isolated player={} phase={} clip={} "
								+ "pass={} geckoController=skipped manualSampler=on ageTicks={}",
						currentEntity.getId(), phase,
						CombatBackpackPoseAnimation.clipName(
								phase, attachedJumpThruster),
						flamePass ? "flame" : "body",
						CombatBackpackClientState.animationAgeTicks(
								currentEntity.getId(), tickDelta));
			}
		}
	}

	private static boolean isBackpackFlameActive(LivingEntity entity) {
		if (entity == null) {
			return false;
		}
		int entityId = entity.getId();
		JumpBackpackClientState.Phase jumpPhase =
				JumpBackpackClientState.phase(entityId);
		if (jumpPhase == JumpBackpackClientState.Phase.READY_TO_FLY
				|| jumpPhase == JumpBackpackClientState.Phase.FLYING
				|| jumpPhase == JumpBackpackClientState.Phase.HOVERING) {
			return true;
		}
		CombatBackpackAnimation.Phase backpackPhase =
				CombatBackpackAnimation.phase(entityId);
		if (jumpPhase != JumpBackpackClientState.Phase.FALLING
				&& (backpackPhase == CombatBackpackAnimation.Phase.READY_TO_FLY
						|| backpackPhase == CombatBackpackAnimation.Phase.FLYING)) {
			return true;
		}
		if (entity.isSwimming()
				|| entity.getPose() == net.minecraft.world.entity.Pose.SWIMMING) {
			return true;
		}
		Minecraft client = Minecraft.getInstance();
		if (client != null && entity == client.player) {
			return ArmorAbilityClientState.bootSlowFallActive();
		}
		return !entity.onGround()
				&& entity.hasEffect(net.minecraft.world.effect.MobEffects.SLOW_FALLING);
	}

	private static boolean isAutoLaserSightActive(LivingEntity entity) {
		if (entity == null) {
			return false;
		}
		int entityId = entity.getId();
		return CombatBackpackAnimation.phase(entityId)
				== CombatBackpackAnimation.Phase.AIM
				&& CombatBackpackClientState.targetEntityId(entityId) >= 0;
	}

	private static boolean isLaserSightBone(String name) {
		return "auto_lazer_sight".equals(name) || "lazer_sight".equals(name);
	}

	@Override
	public void updateAnimatedTextureFrame(CombatBackpackItem animatable) {
		if (flamePass || laserPass) {
			// Flame pass drives flipbook UV manually; laser pass reuses current frame.
			return;
		}
		super.updateAnimatedTextureFrame(animatable);
	}

	@Override
	public void renderCube(PoseStack matrices, GeoCube cube, VertexConsumer buffer,
						   int packedLight, int packedOverlay, float red, float green, float blue, float alpha) {
		if (flamePass) {
			int frame = (int) ((net.minecraft.Util.getMillis()
					/ FLAME_FRAME_MS) % FLAME_FRAME_COUNT);
			super.renderCube(matrices, scaledFlameCube(cube, frame), buffer,
					LightTexture.FULL_BRIGHT,
					packedOverlay, red, green, blue, alpha);
			return;
		}
		if (laserPass) {
			super.renderCube(matrices, cube, buffer,
					LightTexture.FULL_BRIGHT,
					packedOverlay, red, green, blue, alpha);
			return;
		}
		super.renderCube(matrices, cube, buffer, packedLight, packedOverlay, red, green, blue, alpha);
	}

	private static GeoCube scaledFlameCube(GeoCube source, int frame) {
		GeoCube[] frames = SCALED_FLAME_CUBES.get(source);
		if (frames == null) {
			frames = new GeoCube[FLAME_FRAME_COUNT];
			for (int i = 0; i < FLAME_FRAME_COUNT; i++) {
				frames[i] = scaleFlameUvs(source, i);
			}
			SCALED_FLAME_CUBES.put(source, frames);
		}
		return frames[frame];
	}

	private static GeoCube scaleFlameUvs(GeoCube cube, int frame) {
		float vOffset = frame / (float) FLAME_FRAME_COUNT;
		GeoQuad[] source = cube.quads();
		GeoQuad[] scaled = new GeoQuad[source.length];
		for (int i = 0; i < source.length; i++) {
			GeoQuad quad = source[i];
			if (quad == null) {
				continue;
			}
			GeoVertex[] vertices = quad.vertices();
			GeoVertex[] updated = new GeoVertex[vertices.length];
			for (int j = 0; j < vertices.length; j++) {
				GeoVertex vertex = vertices[j];
				updated[j] = new GeoVertex(vertex.position(),
						vertex.texU() * FLAME_U_SCALE,
						vertex.texV() + vOffset);
			}
			scaled[i] = new GeoQuad(updated, quad.normal(), quad.direction());
		}
		return new GeoCube(scaled, cube.pivot(), cube.rotation(), cube.size(),
				cube.inflate(), cube.mirror());
	}

	@Override
	public void renderRecursively(PoseStack matrices, CombatBackpackItem animatable, GeoBone bone,
								  RenderType renderType, MultiBufferSource consumers,
								  VertexConsumer buffer, boolean isReRender, float tickDelta,
								  int packedLight, int packedOverlay, float red, float green, float blue, float alpha) {
		boolean coreInstalled = attachedCoreInstalled;
		boolean launcherInstalled = attachedLauncherType
				!= BackpackUpgradeData.LauncherType.NONE;
		boolean autoLauncher = attachedAutoLauncherVisible;
		boolean summonLauncher = attachedLauncherType
				== BackpackUpgradeData.LauncherType.SUMMON_ANTENNA;
		boolean battleBanner = attachedLauncherType
				== BackpackUpgradeData.LauncherType.BATTLE_BANNER;
		boolean jumpThruster = attachedJumpThruster;
		if (previewMode) {
			CombatBackpackPoseAnimation.apply(bone, assetSpec,
					assetSpec.staticModel()
							? CombatBackpackAnimation.Phase.BANNER_CD
							: CombatBackpackAnimation.Phase.MAINTENANCE,
					0.0D, false);
			bone.setHidden(false);
		} else if (currentEntity != null) {
			if (assetSpec.staticModel()) {
				CombatBackpackPoseAnimation.apply(bone, assetSpec,
						CombatBackpackAnimation.Phase.BANNER_CD, 0.0D, false);
				bone.setHidden(false);
			} else {
				double seconds = CombatBackpackClientState.animationAgeTicks(
						currentEntity.getId(), tickDelta) / 20.0D;
				CombatBackpackAnimation.Phase posePhase =
						CombatBackpackAnimation.phase(currentEntity.getId());
				if (isBannerPhase(posePhase)) {
					posePhase = CombatBackpackAnimation.Phase.READY;
				}
				CombatBackpackPoseAnimation.apply(bone, assetSpec,
						posePhase, seconds,
						jumpThruster);
				if (!jumpThruster && "B".equals(bone.getName())) {
					bone.setScaleX(1.0F);
					bone.setScaleY(1.0F);
					bone.setScaleZ(1.0F);
					bone.setHidden(false);
				}
				if (attachedMissileBox) {
					CombatBackpackPoseAnimation.applyMissileOverlay(bone,
							assetSpec,
							CombatBackpackAnimation.missilePhase(
									currentEntity.getId()),
							CombatBackpackClientState.missileAnimationAgeTicks(
									currentEntity.getId(), tickDelta) / 20.0D);
				}
			}
		}
		if (currentEntity != null && !previewMode && !flamePass
				&& launcherInstalled && !summonLauncher
				&& !jumpThruster && !battleBanner && autoLauncher) {
			boolean isAimPhase = CombatBackpackAnimation.phase(currentEntity.getId())
					== CombatBackpackAnimation.Phase.AIM;
			if ("auto_C3".equals(bone.getName())) {
				applyAutoTurretYaw(matrices, currentEntity, bone, tickDelta,
						isAimPhase, !laserPass);
			} else if ("auto_ejector".equals(bone.getName())) {
				applyAutoTurretPitch(matrices, currentEntity, bone, !laserPass);
			}
		}
		switch (bone.getName()) {
			case "A", "B" -> bone.setHidden(jumpThruster);
			case "core" -> bone.setHidden(!coreInstalled);
			case "C1", "C2", "C3" ->
					// Legacy portable launcher model is retired; keep hidden.
					bone.setHidden(true);
			case "auto_C1", "auto_C2", "auto_C3", "auto_ejector",
					"auto_box", "auto_sight", "auto_barrel" ->
					bone.setHidden(!autoLauncher);
			case "auto_lazer_sight", "lazer_sight" ->
					bone.setHidden(!autoLauncher || !laserPass);
			case "summon_C1", "summon_C2", "summon_C3", "summon_locator" ->
					bone.setHidden(!summonLauncher);
			case "jet_bar", "jet_F", "jet_F2", "jet_right", "jet_left" ->
					bone.setHidden(!jumpThruster);
			case "jet_F2_flame", "jet_right_flame", "jet_left_flame" ->
					bone.setHidden(!jumpThruster);
			default -> {
			}
		}
		super.renderRecursively(matrices, animatable, bone, renderType, consumers, buffer,
				isReRender, tickDelta, packedLight, packedOverlay, red, green, blue, alpha);
		if (currentEntity != null && !flamePass && !laserPass && !previewMode) {
			recordLocator(matrices, bone, currentEntity, autoLauncher, tickDelta);
		}
	}

	private static boolean isBannerPhase(
			CombatBackpackAnimation.Phase phase) {
		return phase == CombatBackpackAnimation.Phase.BANNER_READY
				|| phase == CombatBackpackAnimation.Phase.BANNER_AIM
				|| phase == CombatBackpackAnimation.Phase.BANNER_CD;
	}

	@Override
	public void renderCubesOfBone(PoseStack matrices, GeoBone bone, VertexConsumer buffer,
								  int packedLight, int packedOverlay, float red, float green, float blue, float alpha) {
		boolean flameBone = bone.getName().endsWith("_flame");
		if (flamePass != flameBone) {
			return;
		}
		boolean laserBone = isLaserSightBone(bone.getName());
		if (laserPass != laserBone) {
			return;
		}
		boolean jumpThruster = attachedJumpThruster;
		if (!attachedMissileBox && (bone.getName().startsWith("missile_")
				|| MISSILE_PORT_BONES.contains(bone.getName()))) {
			return;
		}
		if (jumpThruster && ("A".equals(bone.getName())
				|| "B".equals(bone.getName()))) {
			return;
		}
		if (!jumpThruster && "jet_bar".equals(bone.getName())) {
			return;
		}
		if ("C1".equals(bone.getName())
				|| "C2".equals(bone.getName())
				|| "C3".equals(bone.getName())) {
			return;
		}
		super.renderCubesOfBone(matrices, bone, buffer, packedLight, packedOverlay, red, green, blue, alpha);
	}

	private static void recordThrusterNozzle(PoseStack matrices, GeoBone bone,
											 LivingEntity entity, float tickDelta) {
		ThrusterGlowParticle.NozzleSlot slot = switch (bone.getName()) {
			case "jet_F2_flame" -> ThrusterGlowParticle.NozzleSlot.JET_MAIN;
			case "jet_left_flame" -> ThrusterGlowParticle.NozzleSlot.JET_LEFT;
			case "jet_right_flame" -> ThrusterGlowParticle.NozzleSlot.JET_RIGHT;
			default -> null;
		};
		if (slot == null) {
			return;
		}
		float sumX = 0.0F;
		float sumY = 0.0F;
		float sumZ = 0.0F;
		float sumNx = 0.0F;
		float sumNy = 0.0F;
		float sumNz = 0.0F;
		int vertexCount = 0;
		int quadCount = 0;
		for (GeoCube cube : bone.getCubes()) {
			for (GeoQuad quad : cube.quads()) {
				if (quad == null) {
					continue;
				}
				Vector3f normal = quad.normal();
				if (normal != null) {
					sumNx += normal.x;
					sumNy += normal.y;
					sumNz += normal.z;
					quadCount++;
				}
				for (GeoVertex vertex : quad.vertices()) {
					Vector3f pos = vertex.position();
					sumX += pos.x;
					sumY += pos.y;
					sumZ += pos.z;
					vertexCount++;
				}
			}
		}
		if (vertexCount == 0) {
			return;
		}
		float cx = sumX / vertexCount;
		float cy = sumY / vertexCount;
		float cz = sumZ / vertexCount;
		PoseStack.Pose entry = matrices.last();
		Vector4f transformed = entry.pose()
				.transform(new Vector4f(cx, cy, cz, 1.0F));
		float rx = transformed.x;
		float ry = transformed.y;
		float rz = transformed.z;
		if (quadCount > 0) {
			Vector3f worldNormal = entry.normal()
					.transform(new Vector3f(sumNx, sumNy, sumNz));
			if (worldNormal.lengthSquared() > 1.0E-6F) {
				worldNormal.normalize();
				rx += worldNormal.x * 0.045F;
				ry += worldNormal.y * 0.045F;
				rz += worldNormal.z * 0.045F;
			}
		}
		Minecraft client = Minecraft.getInstance();
		if (client == null || client.gameRenderer == null) {
			return;
		}
		Vec3 camera = client.gameRenderer.getMainCamera().getPosition();
		Vec3 worldPos = chooseLocatorWorldPosition(entity,
				new Vec3(rx, ry, rz), camera, tickDelta);
		if (worldPos != null) {
			ThrusterGlowParticle.recordNozzlePosition(entity, slot, worldPos, tickDelta);
		}
	}

	/**
	 * Drives horizontal yaw on {@code auto_C3} around its upright local Y axis
	 * (after the bone's animated Z roll cancels {@code auto_C1}'s +45 deg arm
	 * tilt), reusing the cached frame pose during the translucent laser pass.
	 */
	private static void applyAutoTurretYaw(PoseStack matrices, LivingEntity entity,
										   GeoBone c3, float tickDelta,
										   boolean aimPhase, boolean advanceFilter) {
		int entityId = entity.getId();
		if (!advanceFilter) {
			AimFilter cached = AIM_FILTERS.get(entityId);
			if (cached != null && cached.hasAppliedPose) {
				c3.setRotY(cached.appliedYaw);
			}
			return;
		}
		Matrix3f parentNormal = new Matrix3f(matrices.last().normal());
		if (Math.abs(parentNormal.determinant()) < 1.0E-6F) {
			return;
		}

		Minecraft client = Minecraft.getInstance();
		int targetId = aimPhase ? CombatBackpackClientState.targetEntityId(entityId) : -1;
		net.minecraft.world.entity.Entity targetEntity = targetId >= 0 && client.level != null
				? client.level.getEntity(targetId) : null;
		if (targetEntity != null && !targetEntity.isAlive()) {
			targetEntity = null;
		}

		AimFilter filter = AIM_FILTERS.get(entityId);
		if (targetEntity == null
				&& (filter == null || filter.aimBlend <= 0.001F
						|| filter.direction.lengthSqr() < 1.0E-8D)) {
			AIM_FILTERS.remove(entityId);
			return;
		}
		if (filter == null) {
			filter = new AimFilter();
			AIM_FILTERS.put(entityId, filter);
		}
		filter.hasAppliedPose = false;

		long nowNs = System.nanoTime();
		double dt = filter.lastTimeNs < 0L
				? 0.016D
				: Mth.clamp((nowNs - filter.lastTimeNs) / 1.0E9D, 0.0D, 0.1D);
		filter.lastTimeNs = nowNs;

		float restRotX = c3.getRotX();
		float restRotY = c3.getRotY();
		float restRotZ = c3.getRotZ();
		Matrix3f postZNormal = new Matrix3f(parentNormal)
				.rotate(new Quaternionf().rotationZ(restRotZ));
		if (Math.abs(postZNormal.determinant()) < 1.0E-6F) {
			return;
		}
		Matrix3f invPostZNormal = new Matrix3f(postZNormal).invert();

		if (targetEntity != null) {
			Vec3 aimOrigin = resolvePivotWorldPosition(matrices, entity, c3, tickDelta);
			Vec3 targetCenter = targetEntity.getPosition(tickDelta)
					.add(0.0D, targetEntity.getBbHeight() * 0.5D, 0.0D);
			Vec3 targetTickVel = new Vec3(
					targetEntity.getX() - targetEntity.xo,
					targetEntity.getY() - targetEntity.yo,
					targetEntity.getZ() - targetEntity.zo);
			double dist = targetCenter.distanceTo(aimOrigin);
			if (targetTickVel.lengthSqr() <= 2.25D) {
				double leadTicks = Math.min(VISUAL_LEAD_MAX_TICKS,
						dist / VISUAL_LEAD_SPEED_REF);
				targetCenter = targetCenter.add(targetTickVel.scale(leadTicks));
			}
			Vec3 rawAxis = targetCenter.subtract(aimOrigin);
			if (rawAxis.lengthSqr() > 1.0E-8D) {
				Vec3 desiredDir = clampPitchDirection(rawAxis.normalize(), entity);
				if (filter.direction.lengthSqr() < 1.0E-8D) {
					Quaternionf restRot = new Quaternionf()
							.rotationZYX(restRotZ, restRotY, restRotX);
					Vector3f restFwdWorld = parentNormal.transform(
							restRot.transform(new Vector3f(0.0F, 0.0F, -1.0F)));
					if (restFwdWorld.lengthSquared() > 1.0E-6F) {
						restFwdWorld.normalize();
						filter.direction = new Vec3(
								restFwdWorld.x, restFwdWorld.y, restFwdWorld.z);
					} else {
						filter.direction = desiredDir;
					}
				} else if (dt > 0.0D) {
					filter.direction = slewDirection(filter.direction, desiredDir, dt);
				}
			}
			filter.targetId = targetId;
			filter.aimBlend = Math.min(1.0F,
					filter.aimBlend + (float) (dt / AIM_BLEND_IN_SECONDS));
		} else {
			filter.targetId = -1;
			filter.aimBlend = Math.max(0.0F,
					filter.aimBlend - (float) (dt / AIM_BLEND_OUT_SECONDS));
			if (filter.aimBlend <= 0.001F) {
				AIM_FILTERS.remove(entityId);
				return;
			}
		}

		if (filter.direction.lengthSqr() < 1.0E-8D) {
			return;
		}
		Vector3f dirInPostZ = invPostZNormal.transform(new Vector3f(
				(float) filter.direction.x,
				(float) filter.direction.y,
				(float) filter.direction.z));
		float targetYaw = filter.lastYaw;
		double horizSq = dirInPostZ.x * dirInPostZ.x + dirInPostZ.z * dirInPostZ.z;
		if (horizSq > 1.0E-6D) {
			targetYaw = (float) Math.atan2(-dirInPostZ.x, -dirInPostZ.z);
			filter.lastYaw = targetYaw;
		}
		float smooth = filter.aimBlend * filter.aimBlend
				* (3.0F - 2.0F * filter.aimBlend);
		float appliedYaw = restRotY + wrapAngleRad(targetYaw - restRotY) * smooth;
		c3.setRotY(appliedYaw);
		filter.appliedYaw = appliedYaw;
		filter.appliedSmoothBlend = smooth;
		filter.hasAppliedPose = true;
	}

	/**
	 * Drives vertical pitch and axial recoil on {@code auto_ejector} inside the
	 * yawed {@code auto_C3} turntable frame.
	 */
	private static void applyAutoTurretPitch(PoseStack matrices, LivingEntity entity,
											 GeoBone ejector, boolean updateCache) {
		AimFilter filter = AIM_FILTERS.get(entity.getId());
		if (filter == null || !filter.hasAppliedPose
				|| filter.appliedSmoothBlend <= 0.001F
				|| filter.direction.lengthSqr() < 1.0E-8D) {
			return;
		}
		if (!updateCache) {
			ejector.setRotX(filter.appliedPitch);
			ejector.setPosY(filter.appliedRecoilPosY);
			ejector.setPosZ(filter.appliedRecoilPosZ);
			return;
		}
		Matrix3f parentNormal = new Matrix3f(matrices.last().normal());
		if (Math.abs(parentNormal.determinant()) < 1.0E-6F) {
			return;
		}
		Vector3f dirInParent = new Matrix3f(parentNormal).invert().transform(
				new Vector3f(
						(float) filter.direction.x,
						(float) filter.direction.y,
						(float) filter.direction.z));
		if (dirInParent.lengthSquared() < 1.0E-8F) {
			return;
		}
		dirInParent.normalize();
		float restRotX = ejector.getRotX();
		float targetPitch = (float) Math.asin(Mth.clamp(
				dirInParent.y, AIM_MIN_PITCH_SIN, AIM_MAX_PITCH_SIN));
		float appliedPitch = restRotX
				+ wrapAngleRad(targetPitch - restRotX) * filter.appliedSmoothBlend;
		float recoil = CombatBackpackClientState
				.autoTurretRecoilFactor(entity.getId());
		float posY = ejector.getPosY();
		float posZ = ejector.getPosZ();
		if (recoil > 0.001F) {
			appliedPitch += RECOIL_PITCH_RAD * recoil;
			float kickPx = RECOIL_KICK_PIXELS * recoil;
			posY -= (float) Math.sin(appliedPitch) * kickPx;
			posZ += (float) Math.cos(appliedPitch) * kickPx;
		}
		ejector.setRotX(appliedPitch);
		ejector.setPosY(posY);
		ejector.setPosZ(posZ);
		filter.appliedPitch = appliedPitch;
		filter.appliedRecoilPosY = posY;
		filter.appliedRecoilPosZ = posZ;
	}

	private static float wrapAngleRad(float radians) {
		float twoPi = (float) (Math.PI * 2.0D);
		float wrapped = radians % twoPi;
		if (wrapped > (float) Math.PI) {
			wrapped -= twoPi;
		} else if (wrapped < (float) -Math.PI) {
			wrapped += twoPi;
		}
		return wrapped;
	}

	private static Vec3 resolvePivotWorldPosition(PoseStack matrices,
												   LivingEntity entity,
												   GeoBone c3,
												   float tickDelta) {
		Minecraft client = Minecraft.getInstance();
		matrices.pushPose();
		Vector3f renderedPivot;
		try {
			RenderUtils.translateMatrixToBone(matrices, c3);
			RenderUtils.translateToPivotPoint(matrices, c3);
			Vector4f p = matrices.last().pose()
					.transform(new Vector4f(0.0F, 0.0F, 0.0F, 1.0F));
			renderedPivot = new Vector3f(p.x, p.y, p.z);
		} finally {
			matrices.popPose();
		}
		if (client != null && client.gameRenderer != null
				&& Float.isFinite(renderedPivot.x)
				&& Float.isFinite(renderedPivot.y)
				&& Float.isFinite(renderedPivot.z)) {
			Vec3 camera = client.gameRenderer.getMainCamera().getPosition();
			Vec3 resolved = chooseLocatorWorldPosition(entity,
					new Vec3(renderedPivot.x, renderedPivot.y, renderedPivot.z),
					camera, tickDelta);
			if (resolved != null) {
				return resolved;
			}
		}
		return entity.getPosition(tickDelta)
				.add(0.0D, entity.getBbHeight() * 0.75D, 0.0D);
	}

	private static Vec3 clampPitchDirection(Vec3 unitDir, LivingEntity entity) {
		double clampedY = Mth.clamp(unitDir.y,
				AIM_MIN_PITCH_SIN, AIM_MAX_PITCH_SIN);
		double horizSq = unitDir.x * unitDir.x + unitDir.z * unitDir.z;
		double targetHoriz = Math.sqrt(Math.max(0.0D, 1.0D - clampedY * clampedY));
		if (horizSq < 1.0E-8D) {
			double yawRad = Math.toRadians(modelYaw(entity));
			return new Vec3(
					-Math.sin(yawRad) * targetHoriz,
					clampedY,
					Math.cos(yawRad) * targetHoriz).normalize();
		}
		double scale = targetHoriz / Math.sqrt(horizSq);
		return new Vec3(unitDir.x * scale, clampedY, unitDir.z * scale).normalize();
	}

	private static Vec3 slewDirection(Vec3 current, Vec3 desired, double dt) {
		double dot = Mth.clamp(current.dot(desired), -1.0D, 1.0D);
		double angle = Math.acos(dot);
		if (angle < 1.0E-5D) {
			return desired;
		}
		double expStep = angle * (1.0D - Math.exp(-AIM_EXP_RATE * dt));
		double maxStep = AIM_MAX_SLEW_RAD_PER_SEC * dt;
		double step = Math.min(angle, Math.min(expStep, maxStep));
		double sinAngle = Math.sin(angle);
		if (sinAngle < 1.0E-5D) {
			// Nearly opposite (180 deg): swing horizontally around world Up.
			Vec3 swingAxis = new Vec3(-current.z, 0.0D, current.x);
		if (swingAxis.lengthSqr() < 1.0E-6D) {
				swingAxis = new Vec3(1.0D, 0.0D, 0.0D);
			}
			swingAxis = swingAxis.normalize();
			return current.scale(Math.cos(step))
					.add(swingAxis.scale(Math.sin(step))).normalize();
		}
		double t = step / angle;
		double a = Math.sin((1.0D - t) * angle) / sinAngle;
		double b = Math.sin(t * angle) / sinAngle;
		return current.scale(a).add(desired.scale(b)).normalize();
	}

	private void recordLocator(PoseStack matrices, GeoBone bone, LivingEntity entity,
			boolean autoLauncher, float tickDelta) {
		String boneName = bone.getName();
		String activeFront = autoLauncher ? "auto_front" : "front";
		String activeRear = autoLauncher ? "auto_rear" : "rear";
		boolean isFront = activeFront.equals(boneName);
		boolean isRear = !isFront && activeRear.equals(boneName);
		boolean isMissilePort = !isFront && !isRear
				&& attachedMissileBox && MISSILE_PORT_BONES.contains(boneName);
		boolean isSummonLocator = !isFront && !isRear && !isMissilePort
				&& attachedLauncherType == BackpackUpgradeData.LauncherType.SUMMON_ANTENNA
				&& "summon_locator".equals(boneName);
		if (!isFront && !isRear && !isMissilePort && !isSummonLocator) {
			return;
		}
		matrices.pushPose();
		Vector3f renderedPosition;
		try {
			// Stop at the bone's pivot point instead of prepMatrixForBone(),
			// which ends with translateAwayFromPivotPoint and would sample the
			// model origin (0,0,0) instead of the actual muzzle locator pivot.
			RenderUtils.translateMatrixToBone(matrices, bone);
			RenderUtils.translateToPivotPoint(matrices, bone);
			Vector4f point = matrices.last().pose()
					.transform(new Vector4f(0.0F, 0.0F, 0.0F, 1.0F));
			renderedPosition = new Vector3f(point.x, point.y, point.z);
		} finally {
			matrices.popPose();
		}
		Vec3 camera = Minecraft.getInstance().gameRenderer.getMainCamera().getPosition();
		Vec3 renderSpace = new Vec3(
				renderedPosition.x, renderedPosition.y, renderedPosition.z);
		Vec3 worldPos = chooseLocatorWorldPosition(entity, renderSpace, camera, tickDelta);
		if (worldPos == null) {
			// Skip GUI entity renders (e.g. inventory screen) where matrices are in screen space.
			return;
		}
		Vec3 lerpedEntityPos = entity.getPosition(tickDelta);
		Vec3 delta = worldPos.subtract(lerpedEntityPos);
		Vec3 local = yRot(delta, -entity.yBodyRot);
		if (isFront) {
			FRONT_POSITIONS.put(entity.getId(), worldPos);
			FRONT_WORLD_OFFSETS.put(entity.getId(), delta);
			FRONT_LOCAL_OFFSETS.put(entity.getId(), local);
			FRONT_SAMPLE_TICKS.put(entity.getId(), entity.level().getGameTime());
			if (autoLauncher || CombatBackpackAnimation.phase(entity.getId())
					== CombatBackpackAnimation.Phase.READY) {
				CANONICAL_FRONT_OFFSETS.put(entity.getId(), local);
			}
		} else if (isRear) {
			REAR_POSITIONS.put(entity.getId(), worldPos);
			REAR_LOCAL_OFFSETS.put(entity.getId(), local);
			REAR_SAMPLE_TICKS.put(entity.getId(), entity.level().getGameTime());
		} else if (isSummonLocator) {
			SUMMON_LOCATORS.put(entity.getId(), worldPos);
			SUMMON_LOCATOR_LOCAL_OFFSETS.put(entity.getId(), local);
			SUMMON_LOCATOR_TICKS.put(entity.getId(), entity.level().getGameTime());
		} else {
			MISSILE_PORT_POSITIONS.computeIfAbsent(
					entity.getId(), ignored -> new HashMap<>())
					.put(boneName, worldPos);
			MISSILE_PORT_TICKS.put(entity.getId(), entity.level().getGameTime());
		}
	}

	private static Vec3 chooseLocatorWorldPosition(LivingEntity entity,
			Vec3 renderSpace, Vec3 camera, float tickDelta) {
		Vec3 entityAnchor = entity.getPosition(tickDelta).add(0.0D, 1.0D, 0.0D);
		Vec3 cameraRelative = renderSpace.add(camera);
		Vec3 worldAbsolute = renderSpace;
		Vec3 best = null;
		double bestDistance = Double.MAX_VALUE;
		for (Vec3 candidate : List.of(cameraRelative, worldAbsolute)) {
			if (!Double.isFinite(candidate.x) || !Double.isFinite(candidate.y)
					|| !Double.isFinite(candidate.z)) {
				continue;
			}
			double distance = candidate.distanceToSqr(entityAnchor);
			if (distance <= 16.0D && distance < bestDistance) {
				best = candidate;
				bestDistance = distance;
			}
		}
		return best;
	}

	public static Vec3 frontPosition(int playerId) {
		Minecraft client = Minecraft.getInstance();
		net.minecraft.world.entity.Entity entity = client.level == null ? null
				: client.level.getEntity(playerId);
		Vec3 canonical = CANONICAL_FRONT_OFFSETS.get(playerId);
		if (canonical != null && entity != null) {
			return entity.position().add(yRot(canonical, modelYaw(entity)));
		}
		Vec3 exact = FRONT_POSITIONS.get(playerId);
		Long sampleTick = FRONT_SAMPLE_TICKS.get(playerId);
		if (entity != null && exact != null && sampleTick != null
				&& Math.abs(client.level.getGameTime() - sampleTick) <= 2L) {
			return exact;
		}
		Vec3 local = FRONT_LOCAL_OFFSETS.get(playerId);
		if (local != null && entity != null) {
			return entity.position().add(yRot(local, modelYaw(entity)));
		}
		return exact;
	}

	/**
	 * Returns the live world-axis {@code auto_front} offset relative to the
	 * player's feet when the backpack was rendered within the last 3 ticks
	 * (third-person / shoulder-surfing); returns {@code null} in first-person
	 * so the server uses its live aimed left-shoulder projection.
	 */
	public static Vec3 liveAutoMuzzleOffset(int playerId) {
		Minecraft client = Minecraft.getInstance();
		if (client == null || client.level == null) {
			return null;
		}
		net.minecraft.world.entity.Entity entity = client.level.getEntity(playerId);
		Vec3 offset = FRONT_WORLD_OFFSETS.get(playerId);
		Long sampleTick = FRONT_SAMPLE_TICKS.get(playerId);
		if (entity != null && offset != null && sampleTick != null
				&& Math.abs(client.level.getGameTime() - sampleTick) <= 3L) {
			return offset;
		}
		return null;
	}

	public static Vec3 liveAutoMuzzlePosition(int playerId) {
		Minecraft client = Minecraft.getInstance();
		if (client == null || client.level == null) {
			return null;
		}
		net.minecraft.world.entity.Entity entity = client.level.getEntity(playerId);
		Vec3 offset = liveAutoMuzzleOffset(playerId);
		if (entity != null && offset != null) {
			return entity.position().add(offset);
		}
		return null;
	}

	/** Frozen launcher non-aim origin shared by launcher states. */
	public static Vec3 canonicalLaunchPosition(int playerId) {
		Minecraft client = Minecraft.getInstance();
		net.minecraft.world.entity.Entity entity = client.level == null ? null
				: client.level.getEntity(playerId);
		Vec3 canonical = CANONICAL_FRONT_OFFSETS.get(playerId);
		if (canonical != null && entity != null) {
			return entity.position().add(yRot(canonical, modelYaw(entity)));
		}
		return frontPosition(playerId);
	}

	public static Vec3 rearPosition(int playerId) {
		Minecraft client = Minecraft.getInstance();
		net.minecraft.world.entity.Entity entity = client.level == null ? null
				: client.level.getEntity(playerId);
		Vec3 exact = REAR_POSITIONS.get(playerId);
		Long sampleTick = REAR_SAMPLE_TICKS.get(playerId);
		if (entity != null && exact != null && sampleTick != null
				&& Math.abs(client.level.getGameTime() - sampleTick) <= 2L) {
			return exact;
		}
		Vec3 local = REAR_LOCAL_OFFSETS.get(playerId);
		if (local != null && entity != null) {
			return entity.position().add(yRot(local, modelYaw(entity)));
		}
		return exact;
	}

	public static Vec3 summonLocatorPosition(int playerId) {
		Minecraft client = Minecraft.getInstance();
		if (client.level == null) {
			return null;
		}
		net.minecraft.world.entity.Entity entity = client.level.getEntity(playerId);
		Vec3 exact = SUMMON_LOCATORS.get(playerId);
		Long tick = SUMMON_LOCATOR_TICKS.get(playerId);
		if (entity != null && exact != null && tick != null
				&& Math.abs(client.level.getGameTime() - tick) <= 2L) {
			return exact;
		}
		Vec3 local = SUMMON_LOCATOR_LOCAL_OFFSETS.get(playerId);
		if (local != null && entity != null) {
			return entity.position().add(yRot(local, modelYaw(entity)));
		}
		return null;
	}

	public static Map<String, Vec3> missilePortPositions(int playerId) {
		Minecraft client = Minecraft.getInstance();
		if (client.level == null) {
			return Map.of();
		}
		Long tick = MISSILE_PORT_TICKS.get(playerId);
		if (tick == null || Math.abs(client.level.getGameTime() - tick) > 3L) {
			return Map.of();
		}
		return Map.copyOf(MISSILE_PORT_POSITIONS.getOrDefault(
				playerId, Map.of()));
	}

	private static float modelYaw(net.minecraft.world.entity.Entity entity) {
		return entity instanceof LivingEntity living
				? living.yBodyRot : entity.getYRot();
	}

	private static Vec3 yRot(Vec3 offset, float yawDegrees) {
		double radians = Math.toRadians(yawDegrees);
		double cos = Math.cos(radians);
		double sin = Math.sin(radians);
		return new Vec3(
				offset.x * cos - offset.z * sin,
				offset.y,
				offset.x * sin + offset.z * cos);
	}
}

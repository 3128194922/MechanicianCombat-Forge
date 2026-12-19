package com.mechaniciancombat.net;

import com.mechaniciancombat.TkGun;
import net.minecraft.network.FriendlyByteBuf;

/**
 * 服务端向客户端同步的武器状态、弹药、热量、瞄准输入锁以及近战/技能子状态。
 *
 * <p>尾部字段只做追加，编码仍逐字段写入；客户端与服务端必须使用同一构建。
 */
public record GunStatePayload(int playerId, byte state, int ticks, int heat, int shotIndex, int mag,
							  boolean reloading, boolean focus, int shotSeq, boolean dashing,
							  int dashTicks, int aimLockTicks, int heatLockTicks, String magAmmo,
							  int rollCooldownTicks, boolean meleeDash, boolean meleeReturning,
							  boolean meleeDashReturn, boolean meleeReturnRun, boolean meleeHoldOver,
							  boolean fortressSlide, boolean airborneIdle,
							  boolean kineticDraft, boolean kineticAccelerationAttack,
							  boolean kineticRunJump, boolean kineticReturn,
							  boolean kineticStance, int kineticHeat,
							  boolean kineticRollCombo, int kineticSwordSpecial,
							  boolean kineticSwordExLanded, boolean kineticSwordExHit,
							  boolean thunderHammerExHolding, boolean thunderHammerExAttack,
							  boolean thunderHammerExReturning, int thunderHammerExStage,
							  boolean mortarMode) implements ModPacket {

	public GunStatePayload(int playerId, byte state, int ticks, int heat, int shotIndex, int mag,
						   boolean reloading, boolean focus, int shotSeq, boolean dashing,
						   int dashTicks, int aimLockTicks, int heatLockTicks, String magAmmo,
						   int rollCooldownTicks) {
		this(playerId, state, ticks, heat, shotIndex, mag, reloading, focus, shotSeq, dashing,
				dashTicks, aimLockTicks, heatLockTicks, magAmmo, rollCooldownTicks,
				false, false, false, false, false, false, false, false, false, false, false,
				false, 0, false, 0, false, false, false, false, false, 0, false);
	}

	public GunStatePayload(int playerId, byte state, int ticks, int heat, int shotIndex, int mag,
						   boolean reloading, boolean focus, int shotSeq, boolean dashing,
						   int dashTicks, int aimLockTicks, int heatLockTicks, String magAmmo,
						   int rollCooldownTicks, boolean meleeDash, boolean meleeReturning,
						   boolean meleeDashReturn, boolean meleeReturnRun, boolean meleeHoldOver,
						   boolean fortressSlide, boolean airborneIdle) {
		this(playerId, state, ticks, heat, shotIndex, mag, reloading, focus, shotSeq, dashing,
				dashTicks, aimLockTicks, heatLockTicks, magAmmo, rollCooldownTicks, meleeDash,
				meleeReturning, meleeDashReturn, meleeReturnRun, meleeHoldOver, fortressSlide,
				airborneIdle, false, false, false, false, false, 0, false, 0,
				false, false, false, false, false, 0, false);
	}

	public GunStatePayload(int playerId, byte state, int ticks, int heat, int shotIndex, int mag,
						   boolean reloading, boolean focus, int shotSeq, boolean dashing,
						   int dashTicks, int aimLockTicks, int heatLockTicks, String magAmmo,
						   int rollCooldownTicks, boolean meleeDash, boolean meleeReturning,
						   boolean meleeDashReturn, boolean meleeReturnRun, boolean meleeHoldOver,
						   boolean fortressSlide, boolean airborneIdle,
						   boolean kineticDraft, boolean kineticAccelerationAttack,
						   boolean kineticRunJump, boolean kineticReturn,
						   boolean kineticStance, int kineticHeat,
						   boolean kineticRollCombo) {
		this(playerId, state, ticks, heat, shotIndex, mag, reloading, focus, shotSeq, dashing,
				dashTicks, aimLockTicks, heatLockTicks, magAmmo, rollCooldownTicks, meleeDash,
				meleeReturning, meleeDashReturn, meleeReturnRun, meleeHoldOver, fortressSlide,
				airborneIdle, kineticDraft, kineticAccelerationAttack, kineticRunJump, kineticReturn,
				kineticStance, kineticHeat, kineticRollCombo, 0,
				false, false, false, false, false, 0, false);
	}

	public GunStatePayload(int playerId, byte state, int ticks, int heat, int shotIndex, int mag,
						   boolean reloading, boolean focus, int shotSeq, boolean dashing,
						   int dashTicks, int aimLockTicks, int heatLockTicks, String magAmmo,
						   int rollCooldownTicks, boolean meleeDash, boolean meleeReturning,
						   boolean meleeDashReturn, boolean meleeReturnRun, boolean meleeHoldOver,
						   boolean fortressSlide, boolean airborneIdle,
						   boolean kineticDraft, boolean kineticAccelerationAttack,
						   boolean kineticRunJump, boolean kineticReturn,
						   boolean kineticStance, int kineticHeat,
						   boolean kineticRollCombo, int kineticSwordSpecial) {
		this(playerId, state, ticks, heat, shotIndex, mag, reloading, focus, shotSeq, dashing,
				dashTicks, aimLockTicks, heatLockTicks, magAmmo, rollCooldownTicks, meleeDash,
				meleeReturning, meleeDashReturn, meleeReturnRun, meleeHoldOver, fortressSlide,
				airborneIdle, kineticDraft, kineticAccelerationAttack, kineticRunJump, kineticReturn,
				kineticStance, kineticHeat, kineticRollCombo, kineticSwordSpecial,
				false, false, false, false, false, 0, false);
	}

	public static final PacketType<GunStatePayload> ID =
			new PacketType<>(GunStatePayload.class, TkGun.id("state"));

	public static final PacketCodec<GunStatePayload> CODEC = PacketCodec.of(
			(value, buf) -> {
				buf.writeVarInt(value.playerId());
				buf.writeByte(value.state());
				buf.writeVarInt(value.ticks());
				buf.writeVarInt(value.heat());
				buf.writeVarInt(value.shotIndex());
				buf.writeVarInt(value.mag());
				buf.writeBoolean(value.reloading());
				buf.writeBoolean(value.focus());
				buf.writeVarInt(value.shotSeq());
				buf.writeBoolean(value.dashing());
				buf.writeVarInt(value.dashTicks());
				buf.writeVarInt(value.aimLockTicks());
				buf.writeVarInt(value.heatLockTicks());
				buf.writeUtf(value.magAmmo());
				buf.writeVarInt(value.rollCooldownTicks());
				writeFlags(value, buf);
				buf.writeVarInt(value.kineticHeat());
				buf.writeVarInt(value.kineticSwordSpecial());
				buf.writeVarInt(value.thunderHammerExStage());
			},
			buf -> {
				int playerId = buf.readVarInt();
				byte state = buf.readByte();
				int ticks = buf.readVarInt();
				int heat = buf.readVarInt();
				int shotIndex = buf.readVarInt();
				int mag = buf.readVarInt();
				boolean reloading = buf.readBoolean();
				boolean focus = buf.readBoolean();
				int shotSeq = buf.readVarInt();
				boolean dashing = buf.readBoolean();
				int dashTicks = buf.readVarInt();
				int aimLockTicks = buf.readVarInt();
				int heatLockTicks = buf.readVarInt();
				String magAmmo = buf.readUtf(32767);
				int rollCooldownTicks = buf.readVarInt();
				int flags = buf.readVarInt();
				int kineticHeat = buf.readVarInt();
				int kineticSwordSpecial = buf.readVarInt();
				int thunderHammerExStage = buf.readVarInt();
				return new GunStatePayload(
						playerId, state, ticks, heat, shotIndex, mag, reloading, focus,
						shotSeq, dashing, dashTicks, aimLockTicks, heatLockTicks, magAmmo,
						rollCooldownTicks,
						flag(flags, 0), flag(flags, 1), flag(flags, 2), flag(flags, 3),
						flag(flags, 4), flag(flags, 5), flag(flags, 6), flag(flags, 7),
						flag(flags, 8), flag(flags, 9), flag(flags, 10), flag(flags, 11),
						kineticHeat, flag(flags, 12), kineticSwordSpecial,
						flag(flags, 13), flag(flags, 14), flag(flags, 15), flag(flags, 16),
						flag(flags, 17), thunderHammerExStage, flag(flags, 18));
			});

	private static void writeFlags(GunStatePayload value, FriendlyByteBuf buf) {
		int flags = 0;
		flags = set(flags, 0, value.meleeDash());
		flags = set(flags, 1, value.meleeReturning());
		flags = set(flags, 2, value.meleeDashReturn());
		flags = set(flags, 3, value.meleeReturnRun());
		flags = set(flags, 4, value.meleeHoldOver());
		flags = set(flags, 5, value.fortressSlide());
		flags = set(flags, 6, value.airborneIdle());
		flags = set(flags, 7, value.kineticDraft());
		flags = set(flags, 8, value.kineticAccelerationAttack());
		flags = set(flags, 9, value.kineticRunJump());
		flags = set(flags, 10, value.kineticReturn());
		flags = set(flags, 11, value.kineticStance());
		flags = set(flags, 12, value.kineticRollCombo());
		flags = set(flags, 13, value.kineticSwordExLanded());
		flags = set(flags, 14, value.kineticSwordExHit());
		flags = set(flags, 15, value.thunderHammerExHolding());
		flags = set(flags, 16, value.thunderHammerExAttack());
		flags = set(flags, 17, value.thunderHammerExReturning());
		flags = set(flags, 18, value.mortarMode());
		buf.writeVarInt(flags);
	}

	private static int set(int flags, int bit, boolean value) {
		return value ? flags | (1 << bit) : flags;
	}

	private static boolean flag(int flags, int bit) {
		return (flags & (1 << bit)) != 0;
	}

	@Override
	public PacketType<? extends ModPacket> getId() {
		return ID;
	}
}

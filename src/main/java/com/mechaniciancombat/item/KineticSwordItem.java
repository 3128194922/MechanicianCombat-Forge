package com.mechaniciancombat.item;

import com.mechaniciancombat.TkGun;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.level.Level;

/**
 * 动能剑：近战型“枪械”。
 *
 * <p>注册为 {@link BowgunItem} 子类以复用枪械状态机、玩家 rig 与第一人称渲染；
 * 空格切换“立场”，右键在连段中后段接上游特殊分支，左键走近战输入。
 *
 * <p>注意：本类不走 {@link BowgunItem#use}，否则原版会把右键当成“使用物品”，
 * 产生挥手动作并让 {@code isUsingItem()} 干扰翻滚/移动判定。
 */
public final class KineticSwordItem extends BowgunItem {
	public KineticSwordItem(Properties properties) {
		super(TkGun.id("kinetic_sword"), properties);
	}

	@Override
	public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
		ItemStack stack = player.getItemInHand(hand);
		// CONSUME 会消费右键（不会落到副手），但 shouldSwing() 为 false，不会播原版挥手。
		// 空格切换立场；右键只作为特殊分支输入，二者都不进入原版使用物品状态。
		return InteractionResultHolder.consume(stack);
	}

	@Override
	public InteractionResult useOn(UseOnContext context) {
		// 对着方块右键也不进入原版“使用物品”状态；立场输入由客户端独立上报。
		return InteractionResult.PASS;
	}

	@Override
	public int getUseDuration(ItemStack stack) {
		return 0;
	}

	@Override
	public UseAnim getUseAnimation(ItemStack stack) {
		return UseAnim.NONE;
	}
}

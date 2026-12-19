package com.mechaniciancombat.item;

import com.mechaniciancombat.TkGun;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;

/**
 * 驱雷怒钢：近战型枪械。
 *
 * <p>左键走四段锤击，长按右键蓄力 GH-EX；复用枪械状态机和第三人称 rig。
 * 与动能剑一样不进入原版 use 状态，右键意图由独立网络包上报。
 */
public final class ThunderHammerItem extends BowgunItem {
	public ThunderHammerItem(Properties properties) {
		super(TkGun.id("thunder_hammer"), properties);
	}

	@Override
	public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
		return InteractionResultHolder.consume(player.getItemInHand(hand));
	}

	@Override
	public InteractionResult useOn(UseOnContext context) {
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

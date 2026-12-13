package com.miles.athland.item;

import com.miles.athland.block.AthlandBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.FarmBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.gameevent.GameEvent;

/**
 * 番茄种子包：原版工作台用 9 个番茄种子合成，右键耕地一次铺满 3×3。
 *
 * <p>一次性消耗：播完即消失，没用上的种子退回玩家背包（背包放不下则掉在脚下）。
 */
public class TomatoSeedPacketItem extends Item {
    /** 包内种子数，同时也是一次最多能播下的株数。 */
    public static final int SEED_COUNT = 9;

    /** 播种区域半径（格）：半径 1 即 3×3 共 9 格，与 {@link #SEED_COUNT} 对应。 */
    public static final int RADIUS = 1;

    public TomatoSeedPacketItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Level level = context.getLevel();

        // 作物落点：以点击位置为准（点耕地顶面即落在耕地上方一格）。
        BlockPos center = new BlockPlaceContext(context).getClickedPos();
        if (!isFarmland(level, center.below())) {
            return InteractionResult.PASS;
        }

        if (level.isClientSide()) {
            // 实际播种由服务端执行，客户端只挥手。
            return InteractionResult.SUCCESS;
        }

        Player player = context.getPlayer();
        int planted = 0;
        BlockPos firstPlanted = null;

        for (int dx = -RADIUS; dx <= RADIUS && planted < SEED_COUNT; dx++) {
            for (int dz = -RADIUS; dz <= RADIUS && planted < SEED_COUNT; dz++) {
                BlockPos target = center.offset(dx, 0, dz);
                if (!isFarmland(level, target.below())) {
                    continue;
                }
                if (!level.getBlockState(target).canBeReplaced()) {
                    continue;
                }

                BlockState crop = AthlandBlocks.TOMATO_CROP.get().defaultBlockState();
                if (!crop.canSurvive(level, target)) {
                    continue;
                }

                level.setBlock(target, crop, 3);
                level.gameEvent(GameEvent.BLOCK_PLACE, target, GameEvent.Context.of(player, crop));
                if (firstPlanted == null) {
                    firstPlanted = target;
                }
                planted++;
            }
        }

        if (planted == 0) {
            // 一格都种不成：不消耗种子包。
            return InteractionResult.PASS;
        }

        // 整片只播一次音效：逐格播会连成 9 声，噪音过大。
        level.playSound(player, firstPlanted, SoundType.CROP.getPlaceSound(), SoundSource.BLOCKS, 1.0F, 1.0F);

        // 没用上的种子退回背包；背包放不下就掉在脚下。
        int leftover = SEED_COUNT - planted;
        if (leftover > 0) {
            ItemStack rest = new ItemStack(AthlandItems.TOMATO_SEEDS.get(), leftover);
            if (!player.getInventory().add(rest)) {
                player.drop(rest, false);
            }
        }

        context.getItemInHand().consume(1, player);
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    private static boolean isFarmland(Level level, BlockPos pos) {
        return level.getBlockState(pos).getBlock() instanceof FarmBlock;
    }
}

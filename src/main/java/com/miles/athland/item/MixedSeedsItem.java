package com.miles.athland.item;

import com.miles.athland.tag.AthlandTags;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderSet;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.FarmBlock;

/**
 * 混合种子：破坏杂草概率获得，右键在耕地上种下一株随机作物。
 *
 * <p>候选作物来自 {@link AthlandTags#MIXED_SEED_POOL} 标签，标签为空则不消耗本物品。
 *
 * <p>种植走「委托原版种子 {@code useOn}」的路径，而不是自己摆方块：这样耕地/光照判定、
 * 消耗、放置音效与 {@code PLACED_BLOCK} 进度全部复用原版规则，将来本模组自己的作物
 * 只要是 {@link net.minecraft.world.item.BlockItem} 就能零改动接入。
 */
public class MixedSeedsItem extends Item {
    public MixedSeedsItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Level level = context.getLevel();

        // 粗判：作物实际落点的下方必须是耕地。等价于原版种子的主判定（mayPlaceOn），
        // 但比原版宽松（没查光照、上方是否可替换），所以最终以委托结果为准。
        BlockPos target = new BlockPlaceContext(context).getClickedPos();
        if (!(level.getBlockState(target.below()).getBlock() instanceof FarmBlock)) {
            return InteractionResult.PASS;
        }

        if (level.isClientSide()) {
            // 随机只在服务端做：两端各自随机会种出不同的作物。
            return InteractionResult.SUCCESS;
        }

        Item seed = pickSeed(level);
        if (seed == null) {
            return InteractionResult.PASS;
        }

        // 手里拿的仍是混合种子，原版 BlockItem#place 消耗掉的正是这 1 个混合种子。
        return seed.useOn(context);
    }

    /**
     * 从候选池里等概率挑一个种子物品；池子缺失或为空时返回 {@code null}。
     */
    private static Item pickSeed(Level level) {
        HolderSet<Item> pool = level.registryAccess()
            .lookupOrThrow(Registries.ITEM)
            .get(AthlandTags.MIXED_SEED_POOL)
            .orElse(null);
        if (pool == null) {
            return null;
        }

        List<Item> candidates = pool.stream().map(Holder::value).toList();
        if (candidates.isEmpty()) {
            return null;
        }

        return candidates.get(level.getRandom().nextInt(candidates.size()));
    }
}

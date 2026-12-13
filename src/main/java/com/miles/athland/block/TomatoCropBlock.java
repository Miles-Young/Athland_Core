package com.miles.athland.block;

import com.miles.athland.item.AthlandItems;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.CropBlock;

/**
 * 番茄植株。
 *
 * <p>直接复用 {@link CropBlock}：{@code AGE_7}（age 0~7）正好是 8 个生长阶段，
 * 与美术的 8 张阶段图一一对应；随机刻生长、骨粉催熟、耕地判定、光照判定全部走原版规则。
 */
public class TomatoCropBlock extends CropBlock {
    public TomatoCropBlock(Properties properties) {
        super(properties);
    }

    /**
     * {@inheritDoc}
     *
     * <p>原版实现返回 {@code minecraft:wheat_seeds}，这里必须覆写，
     * 否则中键拾取番茄植株会给出小麦种子。
     */
    @Override
    protected ItemLike getBaseSeedId() {
        return AthlandItems.TOMATO_SEEDS.get();
    }

    /**
     * {@inheritDoc}
     *
     * <p>原版作物每次骨粉推进 2~4 个阶段（随机），8 阶段的番茄一两次骨粉就成熟，太快。
     * 这里固定每次只推进 1 个阶段，从 age 0 到成熟需要 8 次骨粉。
     */
    @Override
    protected int getBonemealAgeIncrease(Level level) {
        return 1;
    }
}

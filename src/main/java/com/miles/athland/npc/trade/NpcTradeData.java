package com.miles.athland.npc.trade;

import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import java.util.List;

/**
 * 已解析的交易池。物品引用与 components 在重载时按注册表解析好，
 * 之后滚商品只需要本地对象，不再碰 JSON。
 */
public record NpcTradeData(int restockIntervalTicks, List<Pool> pools) {
    public record Pool(int rolls, List<Entry> entries) {}

    public record Entry(int weight, Trade trade) {}

    /** min == max 即固定数量；否则每次补货在闭区间内随机。 */
    public record CostSpec(Item item, int min, int max) {}

    public record Trade(CostSpec costA, CostSpec costB, ItemStack result, List<WeightedResult> results,
                        int maxUses, int xp, float priceMultiplier) {}

    public record WeightedResult(int weight, ItemStack stack) {}
}

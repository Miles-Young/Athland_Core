package com.miles.athland.npc.trade;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.trading.ItemCost;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.item.trading.MerchantOffers;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/** 交易池表 + revision：revision 变化时 NPC 立刻重抽，不必等补货周期。 */
public final class NpcTradeRegistry {
    private static volatile Map<ResourceLocation, NpcTradeData> trades = Map.of();
    private static volatile int revision;

    private NpcTradeRegistry() {}

    public static void replace(Map<ResourceLocation, NpcTradeData> loaded) {
        trades = Map.copyOf(loaded);
        revision++;
    }

    public static NpcTradeData get(ResourceLocation id) {
        return trades.get(id);
    }

    public static int revision() {
        return revision;
    }

    /** 不放回抽池；结果随机权重与成本数量在此时结算。 */
    public static MerchantOffers roll(NpcTradeData data, RandomSource random) {
        MerchantOffers offers = new MerchantOffers();
        for (NpcTradeData.Pool pool : data.pools()) {
            List<NpcTradeData.Entry> remaining = new ArrayList<>(pool.entries());
            int rolls = Math.min(Math.max(pool.rolls(), 0), remaining.size());
            for (int i = 0; i < rolls; i++) {
                int total = remaining.stream().mapToInt(entry -> Math.max(entry.weight(), 0)).sum();
                if (total <= 0) {
                    break;
                }
                int pick = random.nextInt(total);
                NpcTradeData.Entry selected = remaining.get(remaining.size() - 1);
                for (NpcTradeData.Entry entry : remaining) {
                    pick -= Math.max(entry.weight(), 0);
                    if (pick < 0) {
                        selected = entry;
                        break;
                    }
                }
                remaining.remove(selected);
                MerchantOffer offer = build(selected.trade(), random);
                if (offer != null) {
                    offers.add(offer);
                }
            }
        }
        return offers;
    }

    private static MerchantOffer build(NpcTradeData.Trade trade, RandomSource random) {
        ItemStack result;
        if (!trade.results().isEmpty()) {
            int total = trade.results().stream().mapToInt(value -> Math.max(value.weight(), 0)).sum();
            result = total > 0
                ? pickResult(trade.results(), random.nextInt(total))
                : ItemStack.EMPTY;
        } else {
            result = trade.result();
        }
        if (result.isEmpty()) {
            return null;
        }
        ItemCost costA = cost(trade.costA(), random);
        Optional<ItemCost> costB = trade.costB() == null
            ? Optional.empty()
            : Optional.of(cost(trade.costB(), random));
        return new MerchantOffer(costA, costB, result.copy(), 0, trade.maxUses(),
            trade.xp(), trade.priceMultiplier());
    }

    private static ItemStack pickResult(List<NpcTradeData.WeightedResult> results, int pick) {
        int remaining = pick;
        for (NpcTradeData.WeightedResult value : results) {
            remaining -= Math.max(value.weight(), 0);
            if (remaining < 0) {
                return value.stack();
            }
        }
        return results.get(results.size() - 1).stack();
    }

    private static ItemCost cost(NpcTradeData.CostSpec spec, RandomSource random) {
        int min = Math.max(spec.min(), 1);
        int max = Math.max(spec.max(), min);
        return new ItemCost(spec.item(), min == max ? min : min + random.nextInt(max - min + 1));
    }
}

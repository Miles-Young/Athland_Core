package com.miles.athland.npc.trade;

import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.mojang.logging.LogUtils;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.JsonOps;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import org.slf4j.Logger;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * 交易池重载。坏文件整份跳过，其余货架不受影响。
 *
 * <p>这里用 Gson 逐字段读而不是 RecordCodec：设计里的 results 每项既带 weight
 * 又带 stack 字段（扁平写法），Codec 表达起来要拆两层，手写解析更短也更贴数据格式。
 */
public final class NpcTradeReloadListener extends SimpleJsonResourceReloadListener {
    private static final Logger LOGGER = LogUtils.getLogger();

    public NpcTradeReloadListener() {
        super(new Gson(), "npc_trades");
    }

    @Override
    protected void apply(Map<ResourceLocation, JsonElement> files, ResourceManager resourceManager, ProfilerFiller profiler) {
        Map<ResourceLocation, NpcTradeData> loaded = new HashMap<>();
        for (Map.Entry<ResourceLocation, JsonElement> entry : files.entrySet()) {
            try {
                loaded.put(entry.getKey(), parse(entry.getValue().getAsJsonObject(), this.getRegistryLookup()));
            } catch (RuntimeException error) {
                LOGGER.error("解析交易池 {} 失败，已跳过: {}", entry.getKey(), error.toString());
            }
        }
        NpcTradeRegistry.replace(loaded);
        LOGGER.info("已加载 {} 个交易池（revision {}）", loaded.size(), NpcTradeRegistry.revision());
    }

    private static NpcTradeData parse(JsonObject root, net.minecraft.core.HolderLookup.Provider registries) {
        int restock = intOr(root, "restock_interval_ticks", 2400);
        List<NpcTradeData.Pool> pools = new ArrayList<>();
        JsonArray poolArray = root.getAsJsonArray("pools");
        if (poolArray != null) {
            for (JsonElement element : poolArray) {
                JsonObject poolJson = element.getAsJsonObject();
                List<NpcTradeData.Entry> entries = new ArrayList<>();
                JsonArray entryArray = poolJson.getAsJsonArray("entries");
                if (entryArray != null) {
                    for (JsonElement entryElement : entryArray) {
                        JsonObject entryJson = entryElement.getAsJsonObject();
                        NpcTradeData.Trade trade = parseTrade(entryJson.getAsJsonObject("trade"), registries);
                        entries.add(new NpcTradeData.Entry(intOr(entryJson, "weight", 1), trade));
                    }
                }
                pools.add(new NpcTradeData.Pool(intOr(poolJson, "rolls", entries.size()), entries));
            }
        }
        return new NpcTradeData(restock, pools);
    }

    private static NpcTradeData.Trade parseTrade(JsonObject json, net.minecraft.core.HolderLookup.Provider registries) {
        NpcTradeData.CostSpec costA = parseCost(json.getAsJsonObject("cost_a"));
        NpcTradeData.CostSpec costB = json.has("cost_b") && json.get("cost_b").isJsonObject()
            ? parseCost(json.getAsJsonObject("cost_b"))
            : null;

        ItemStack single = ItemStack.EMPTY;
        List<NpcTradeData.WeightedResult> results = new ArrayList<>();
        if (json.has("result") && json.get("result").isJsonObject()) {
            single = parseStack(json.getAsJsonObject("result"), registries);
        }
        JsonArray resultArray = json.getAsJsonArray("results");
        if (resultArray != null) {
            for (JsonElement element : resultArray) {
                JsonObject resultJson = element.getAsJsonObject();
                ItemStack stack = parseStack(resultJson, registries);
                if (!stack.isEmpty()) {
                    results.add(new NpcTradeData.WeightedResult(intOr(resultJson, "weight", 1), stack));
                }
            }
        }
        return new NpcTradeData.Trade(costA, costB, single, results,
            Math.max(intOr(json, "max_uses", 1), 1),
            intOr(json, "xp", 0),
            floatOr(json, "price_multiplier", 0.0F));
    }

    private static NpcTradeData.CostSpec parseCost(JsonObject json) {
        if (json == null) {
            throw new IllegalArgumentException("缺少 cost_a");
        }
        ResourceLocation id = ResourceLocation.tryParse(stringOr(json, "item", ""));
        Optional<Item> item = id == null ? Optional.empty() : BuiltInRegistries.ITEM.getOptional(id);
        if (item.isEmpty()) {
            throw new IllegalArgumentException("未知物品: " + stringOr(json, "item", ""));
        }
        int min;
        int max;
        JsonElement count = json.get("count");
        if (count != null && count.isJsonObject()) {
            JsonObject range = count.getAsJsonObject();
            min = intOr(range, "min", 1);
            max = intOr(range, "max", min);
        } else {
            min = max = count == null ? 1 : count.getAsInt();
        }
        return new NpcTradeData.CostSpec(item.get(), min, max);
    }

    /** 数据包里写 item/id 都能读；weight 是结果权重，不属于 ItemStack 组件。 */
    private static ItemStack parseStack(JsonObject json, net.minecraft.core.HolderLookup.Provider registries) {
        JsonObject copy = json.deepCopy();
        if (copy.has("item") && !copy.has("id")) {
            copy.add("id", copy.get("item"));
        }
        copy.remove("item");
        copy.remove("weight");
        DataResult<ItemStack> parsed = ItemStack.CODEC.parse(
            registries.createSerializationContext(JsonOps.INSTANCE), copy);
        parsed.error().ifPresent(error -> LOGGER.error("交易结果物品解析失败: {}", error));
        return parsed.result().orElse(ItemStack.EMPTY);
    }

    private static int intOr(JsonObject json, String key, int fallback) {
        JsonElement value = json.get(key);
        return value != null && value.isJsonPrimitive() && value.getAsJsonPrimitive().isNumber()
            ? value.getAsInt()
            : fallback;
    }

    private static float floatOr(JsonObject json, String key, float fallback) {
        JsonElement value = json.get(key);
        return value != null && value.isJsonPrimitive() && value.getAsJsonPrimitive().isNumber()
            ? value.getAsFloat()
            : fallback;
    }

    private static String stringOr(JsonObject json, String key, String fallback) {
        JsonElement value = json.get(key);
        return value != null && value.isJsonPrimitive() && value.getAsJsonPrimitive().isString()
            ? value.getAsString()
            : fallback;
    }
}

package com.miles.athland.npc.dialogue;

import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.mojang.logging.LogUtils;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.JsonOps;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;
import org.slf4j.Logger;

import java.util.HashMap;
import java.util.Map;

/**
 * 逐个文件解析 + 校验；单个坏文件只跳过自己，其余对话照常可用。
 */
public final class NpcDialogueReloadListener extends SimpleJsonResourceReloadListener {
    private static final Logger LOGGER = LogUtils.getLogger();

    public NpcDialogueReloadListener() {
        super(new Gson(), "dialogues");
    }

    @Override
    protected void apply(Map<ResourceLocation, JsonElement> files, ResourceManager resourceManager, ProfilerFiller profiler) {
        var ops = this.getRegistryLookup().createSerializationContext(JsonOps.INSTANCE);
        Map<ResourceLocation, DialogueDefinition> loaded = new HashMap<>();
        for (Map.Entry<ResourceLocation, JsonElement> entry : files.entrySet()) {
            ResourceLocation id = entry.getKey();
            DataResult<DialogueDefinition> parsed = DialogueDefinition.CODEC.parse(ops, entry.getValue());
            parsed.error().ifPresent(error -> LOGGER.error("解析对话 {} 失败: {}", id, error));
            DialogueDefinition definition = parsed.result().orElse(null);
            if (definition == null) {
                continue;
            }
            String problem = DialogueValidator.validate(definition, id);
            if (problem != null) {
                LOGGER.error("对话校验失败，已跳过: {}", problem);
                continue;
            }
            loaded.put(id, definition);
        }
        DialogueRegistry.replace(loaded);
        LOGGER.info("已加载 {} 个对话", loaded.size());
    }
}

package com.miles.athland.npc.dialogue;

import net.minecraft.resources.ResourceLocation;

import java.util.Map;

/** 对话表：重载时整体原子替换，读侧无锁。 */
public final class DialogueRegistry {
    private static volatile Map<ResourceLocation, DialogueDefinition> definitions = Map.of();

    private DialogueRegistry() {}

    public static void replace(Map<ResourceLocation, DialogueDefinition> loaded) {
        definitions = Map.copyOf(loaded);
    }

    public static DialogueDefinition get(ResourceLocation id) {
        return definitions.get(id);
    }
}

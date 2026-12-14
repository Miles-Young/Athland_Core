package com.miles.athland.npc.memory;

import com.miles.athland.Athland;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;

import java.util.LinkedHashSet;
import java.util.Optional;
import java.util.Set;

/**
 * 玩家侧「对每个 NPC 的记忆」。
 *
 * <p>存在 {@code getPersistentData()}（落盘于玩家 NBT 的 NeoForgeData），
 * 因此 NPC 卸载 / 被杀 / 跨维度都不失忆。键是 NPC 注册名。
 */
public final class NpcMemory {
    public static final ResourceLocation MOLA = ResourceLocation.fromNamespaceAndPath(Athland.MODID, "mola");

    private static final String ROOT = "athland:npc_memory";
    private static final String FLAGS = "Flags";
    private static final String NAME = "Name";
    private static final String IMPRESSION = "Impression";
    private static final String RESUME = "Resume";
    private static final String RESUME_DIALOGUE = "Dialogue";
    private static final String RESUME_NODE = "Node";

    private NpcMemory() {}

    /** 断点：对话 ID + 节点 ID。 */
    public record ResumePoint(ResourceLocation dialogueId, String nodeId) {}

    /** 只读：不存在就返回空 compound，不写玩家存档。 */
    public static CompoundTag get(Player player, ResourceLocation npcId) {
        return player.getPersistentData().getCompound(ROOT).getCompound(npcId.toString());
    }

    /** 写入用：不存在就建一个。 */
    public static CompoundTag getOrCreate(Player player, ResourceLocation npcId) {
        CompoundTag root = player.getPersistentData().getCompound(ROOT);
        String key = npcId.toString();
        if (!root.contains(key, Tag.TAG_COMPOUND)) {
            root.put(key, new CompoundTag());
        }
        player.getPersistentData().put(ROOT, root);
        return root.getCompound(key);
    }

    public static boolean hasMemory(Player player, ResourceLocation npcId) {
        return player.getPersistentData().getCompound(ROOT).contains(npcId.toString(), Tag.TAG_COMPOUND);
    }

    public static Set<String> getFlags(Player player, ResourceLocation npcId) {
        Set<String> flags = new LinkedHashSet<>();
        for (Tag tag : get(player, npcId).getList(FLAGS, Tag.TAG_STRING)) {
            flags.add(tagAsString(tag));
        }
        return flags;
    }

    public static boolean hasFlag(Player player, ResourceLocation npcId, String flag) {
        return getFlags(player, npcId).contains(flag);
    }

    public static void setFlag(Player player, ResourceLocation npcId, String flag) {
        Set<String> flags = getFlags(player, npcId);
        if (!flags.add(flag)) {
            return;
        }
        writeFlags(player, npcId, flags);
    }

    public static String getName(Player player, ResourceLocation npcId) {
        return get(player, npcId).getString(NAME);
    }

    public static void setName(Player player, ResourceLocation npcId, String name) {
        getOrCreate(player, npcId).putString(NAME, name);
    }

    public static String getImpression(Player player, ResourceLocation npcId) {
        return get(player, npcId).getString(IMPRESSION);
    }

    public static void setImpression(Player player, ResourceLocation npcId, String impression) {
        getOrCreate(player, npcId).putString(IMPRESSION, impression);
    }

    public static Optional<ResumePoint> getResume(Player player, ResourceLocation npcId) {
        CompoundTag tag = get(player, npcId).getCompound(RESUME);
        if (!tag.contains(RESUME_DIALOGUE) || !tag.contains(RESUME_NODE)) {
            return Optional.empty();
        }
        ResourceLocation dialogue = ResourceLocation.tryParse(tag.getString(RESUME_DIALOGUE));
        return dialogue == null
            ? Optional.empty()
            : Optional.of(new ResumePoint(dialogue, tag.getString(RESUME_NODE)));
    }

    public static void setResume(Player player, ResourceLocation npcId, ResourceLocation dialogueId, String nodeId) {
        CompoundTag tag = new CompoundTag();
        tag.putString(RESUME_DIALOGUE, dialogueId.toString());
        tag.putString(RESUME_NODE, nodeId);
        getOrCreate(player, npcId).put(RESUME, tag);
    }

    public static void clearResume(Player player, ResourceLocation npcId) {
        get(player, npcId).remove(RESUME);
    }

    private static void writeFlags(Player player, ResourceLocation npcId, Set<String> flags) {
        ListTag list = new ListTag();
        flags.forEach(flag -> list.add(StringTag.valueOf(flag)));
        getOrCreate(player, npcId).put(FLAGS, list);
    }

    private static String tagAsString(Tag tag) {
        return tag instanceof StringTag stringTag ? stringTag.getAsString() : tag.getAsString();
    }
}

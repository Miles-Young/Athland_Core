package com.miles.athland.npc.session;

import com.miles.athland.entity.Mola;
import com.miles.athland.network.DialogueChoicePayload;
import com.miles.athland.network.DialogueClosePayload;
import com.miles.athland.network.DialogueOpenPayload;
import com.miles.athland.npc.dialogue.DialogueDefinition;
import com.miles.athland.npc.dialogue.DialogueRegistry;
import com.miles.athland.npc.memory.NpcMemory;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * 会话表：每玩家同一时刻只有一个会话。
 *
 * <p>客户端点选项只回传下标；这里用当前旗标重算可见选项，再按下标取——
 * 伪造下标最多选到「此刻确实可见」的项，隐藏分支永远到不了。
 */
public final class DialogueSessionRegistry {
    private static final Map<UUID, DialogueSession> SESSIONS = new HashMap<>();
    private static final double MAX_DISTANCE = 8.0D;

    private DialogueSessionRegistry() {}

    public static void start(ServerPlayer player, Mola npc, ResourceLocation dialogueId) {
        DialogueDefinition definition = DialogueRegistry.get(dialogueId);
        if (definition == null) {
            player.displayClientMessage(Component.translatable("message.athland.dialogue.missing"), false);
            return;
        }
        end(player, true);
        endSessionsOf(npc, player.getUUID());

        Set<String> flags = collectFlags(player);
        String nodeId = definition.startAt();
        List<Component> prefix = List.of();
        Optional<NpcMemory.ResumePoint> resume = NpcMemory.getResume(player, NpcMemory.MOLA);
        if (resume.isPresent() && resume.get().dialogueId().equals(dialogueId)
            && definition.resume() != null
            && flags.containsAll(definition.resume().requiresAllFlags())
            && isSafeResumeNode(definition, resume.get().nodeId())) {
            nodeId = resume.get().nodeId();
            prefix = definition.resume().texts();
        }
        open(player, npc, dialogueId, definition, nodeId, flags, prefix);
    }

    /** 交易界面关闭后回到挂起的对话节点。 */
    public static void resume(ServerPlayer player, Mola npc, ResourceLocation dialogueId, String nodeId) {
        DialogueDefinition definition = DialogueRegistry.get(dialogueId);
        if (definition == null || !definition.states().containsKey(nodeId)) {
            return;
        }
        NpcMemory.setResume(player, NpcMemory.MOLA, dialogueId, nodeId);
        open(player, npc, dialogueId, definition, nodeId, collectFlags(player), List.of());
    }

    public static void choose(ServerPlayer player, DialogueChoicePayload payload) {
        DialogueSession session;
        synchronized (SESSIONS) {
            session = SESSIONS.get(player.getUUID());
        }
        if (session == null || session.entityId() != payload.entityId()) {
            return;
        }
        Entity entity = player.level().getEntity(session.entityId());
        if (!(entity instanceof Mola npc) || !npc.isAlive() || tooFar(player, npc)
            || !session.npcId().equals(npc.getUUID())) {
            end(player, false);
            return;
        }
        DialogueDefinition definition = DialogueRegistry.get(session.dialogueId());
        DialogueDefinition.Node node = definition == null ? null : definition.states().get(session.nodeId());
        if (node == null) {
            end(player, false);
            return;
        }

        Set<String> flags = collectFlags(player);
        flags.addAll(session.flags());
        if (payload.choiceIndex() < 0) {
            end(player, true);
            return;
        }
        List<DialogueDefinition.Choice> visible = visibleChoices(node, flags);
        if (payload.choiceIndex() >= visible.size()) {
            return;
        }
        DialogueDefinition.Choice choice = visible.get(payload.choiceIndex());

        for (String flag : choice.flagsToSet()) {
            NpcMemory.setFlag(player, NpcMemory.MOLA, flag);
        }
        if (choice.impression() != null) {
            NpcMemory.setImpression(player, NpcMemory.MOLA, choice.impression());
        }

        ResourceLocation nextDialogue = session.dialogueId();
        String nextNodeId = choice.next();
        int hash = nextNodeId.indexOf('#');
        if (hash >= 0) {
            ResourceLocation parsed = ResourceLocation.tryParse(nextNodeId.substring(0, hash));
            if (parsed == null) {
                end(player, false);
                return;
            }
            nextDialogue = parsed;
            nextNodeId = nextNodeId.substring(hash + 1);
        }
        DialogueDefinition nextDefinition = DialogueRegistry.get(nextDialogue);
        DialogueDefinition.Node nextNode = nextDefinition == null ? null : nextDefinition.states().get(nextNodeId);
        if (nextNode == null) {
            end(player, false);
            return;
        }

        switch (nextNode.type()) {
            case OPEN_TRADE -> {
                end(player, false);
                npc.openDialogueTrade(player, session.dialogueId(), session.nodeId());
            }
            case RECRUIT_MOLA -> {
                npc.recruitAsCompanion(player);
                if (nextNode.choices().isEmpty()) {
                    NpcMemory.clearResume(player, NpcMemory.MOLA);
                    end(player, false);
                } else {
                    NpcMemory.setResume(player, NpcMemory.MOLA, nextDialogue, nextNodeId);
                    open(player, npc, nextDialogue, nextDefinition, nextNodeId, flags, List.of());
                }
            }
            case END_DIALOGUE -> {
                NpcMemory.clearResume(player, NpcMemory.MOLA);
                end(player, false);
            }
            case DEFAULT -> {
                NpcMemory.setResume(player, NpcMemory.MOLA, nextDialogue, nextNodeId);
                open(player, npc, nextDialogue, nextDefinition, nextNodeId, flags, List.of());
            }
        }
    }

    private static void open(ServerPlayer player, Mola npc, ResourceLocation dialogueId,
                             DialogueDefinition definition, String nodeId,
                             Set<String> flags, List<Component> prefix) {
        DialogueDefinition.Node node = definition.states().get(nodeId);
        if (node == null) {
            end(player, false);
            return;
        }
        MutableComponent text = Component.literal("");
        for (Component line : prefix) {
            if (!text.getString().isEmpty()) {
                text.append(Component.literal("\n"));
            }
            text.append(line);
        }
        if (!text.getString().isEmpty()) {
            text.append(Component.literal("\n"));
        }
        text.append(node.pickText(player.getRandom()));

        List<Component> choices = new ArrayList<>();
        for (DialogueDefinition.Choice choice : visibleChoices(node, flags)) {
            choices.add(choice.text());
        }
        int entityId = npc.getId();
        synchronized (SESSIONS) {
            SESSIONS.put(player.getUUID(),
                new DialogueSession(entityId, npc.getUUID(), dialogueId, nodeId, Set.copyOf(flags)));
        }
        PacketDistributor.sendToPlayer(player,
            new DialogueOpenPayload(entityId, dialogueId, nodeId, node.speaker(), text, choices));
    }

    /** 关会话；saveResume=true 时把当前节点写成断点。 */
    public static void end(ServerPlayer player, boolean saveResume) {
        DialogueSession session;
        synchronized (SESSIONS) {
            session = SESSIONS.remove(player.getUUID());
        }
        PacketDistributor.sendToPlayer(player, new DialogueClosePayload());
        if (session == null || !saveResume) {
            return;
        }
        DialogueDefinition definition = DialogueRegistry.get(session.dialogueId());
        if (isSafeResumeNode(definition, session.nodeId())) {
            NpcMemory.setResume(player, NpcMemory.MOLA, session.dialogueId(), session.nodeId());
        }
    }

    /** 这个 NPC 现在有没有人在跟它说话（用来让 NPC 在对话期间站住别乱走）。 */
    public static boolean isTalkingWith(Mola npc) {
        UUID uuid = npc.getUUID();
        synchronized (SESSIONS) {
            for (DialogueSession session : SESSIONS.values()) {
                if (session.npcId().equals(uuid)) {
                    return true;
                }
            }
        }
        return false;
    }

    /** NPC 走远 / 死亡 / 卸载时服务端主动补发关闭包。 */
    public static void endInvalidSessions(Mola npc) {
        List<ServerPlayer> targets = new ArrayList<>();
        synchronized (SESSIONS) {
            for (Map.Entry<UUID, DialogueSession> entry : SESSIONS.entrySet()) {
                DialogueSession session = entry.getValue();
                if (session.entityId() != npc.getId()) {
                    continue;
                }
                ServerPlayer player = npc.level().getServer().getPlayerList().getPlayer(entry.getKey());
                if (player == null || !npc.isAlive() || tooFar(player, npc)) {
                    targets.add(player);
                }
            }
            targets.forEach(player -> {
                if (player != null) {
                    SESSIONS.remove(player.getUUID());
                }
            });
        }
        targets.forEach(player -> {
            if (player != null) {
                PacketDistributor.sendToPlayer(player, new DialogueClosePayload());
            }
        });
    }

    public static void onPlayerDisconnect(ServerPlayer player) {
        DialogueSession session;
        synchronized (SESSIONS) {
            session = SESSIONS.remove(player.getUUID());
        }
        if (session != null) {
            DialogueDefinition definition = DialogueRegistry.get(session.dialogueId());
            if (isSafeResumeNode(definition, session.nodeId())) {
                NpcMemory.setResume(player, NpcMemory.MOLA, session.dialogueId(), session.nodeId());
            }
        }
    }

    private static void endSessionsOf(Mola npc, UUID except) {
        List<ServerPlayer> others = new ArrayList<>();
        synchronized (SESSIONS) {
            for (Map.Entry<UUID, DialogueSession> entry : SESSIONS.entrySet()) {
                if (!entry.getKey().equals(except) && entry.getValue().entityId() == npc.getId()) {
                    ServerPlayer player = npc.level().getServer().getPlayerList().getPlayer(entry.getKey());
                    if (player != null) {
                        others.add(player);
                    }
                }
            }
            others.forEach(player -> SESSIONS.remove(player.getUUID()));
        }
        others.forEach(player -> PacketDistributor.sendToPlayer(player, new DialogueClosePayload()));
    }

    /** 三个旗标来源合并：环境（维度 / 背包）+ 玩家记忆 + 会话内。 */
    public static Set<String> collectFlags(ServerPlayer player) {
        Set<String> flags = new LinkedHashSet<>();
        flags.add("dimension:" + player.level().dimension().location());
        for (ItemStack stack : player.getInventory().items) {
            if (!stack.isEmpty()) {
                flags.add("has_" + BuiltInRegistries.ITEM.getKey(stack.getItem()));
            }
        }
        flags.addAll(NpcMemory.getFlags(player, NpcMemory.MOLA));
        if (NpcMemory.hasMemory(player, NpcMemory.MOLA)) {
            flags.add("met_mola");
        }
        return flags;
    }

    public static List<DialogueDefinition.Choice> visibleChoices(DialogueDefinition.Node node, Set<String> flags) {
        List<DialogueDefinition.Choice> choices = new ArrayList<>();
        for (DialogueDefinition.Choice choice : node.choices()) {
            if (choice.visible(flags)) {
                choices.add(choice);
            }
        }
        return choices;
    }

    private static boolean isSafeResumeNode(DialogueDefinition definition, String nodeId) {
        if (definition == null) {
            return false;
        }
        DialogueDefinition.Node node = definition.states().get(nodeId);
        return node != null && (node.type() == DialogueDefinition.Type.DEFAULT
            || node.type() == DialogueDefinition.Type.END_DIALOGUE);
    }

    private static boolean tooFar(ServerPlayer player, Mola npc) {
        return player.level() != npc.level() || player.distanceTo(npc) > MAX_DISTANCE;
    }
}

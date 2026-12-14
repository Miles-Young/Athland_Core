package com.miles.athland.npc.dialogue;

import net.minecraft.resources.ResourceLocation;

import java.util.ArrayDeque;
import java.util.HashSet;
import java.util.Map;
import java.util.Optional;
import java.util.Queue;
import java.util.Set;

/**
 * 对话图校验：坏文件不入表（fail-closed），错误尽量指到具体节点。
 *
 * <p>只校验「结构能不能跑」，不校验文本是否合适——内容问题归内容作者。
 */
public final class DialogueValidator {
    private DialogueValidator() {}

    /** 返回人类可读的错误，null 表示通过。 */
    public static String validate(DialogueDefinition definition, ResourceLocation id) {
        Map<String, DialogueDefinition.Node> nodes = definition.states();
        if (nodes.isEmpty()) {
            return "对话 " + id + " 没有任何节点";
        }
        if (!nodes.containsKey(definition.startAt())) {
            return "对话 " + id + " 的 start_at 指向了不存在的节点 '" + definition.startAt() + "'";
        }

        for (Map.Entry<String, DialogueDefinition.Node> entry : nodes.entrySet()) {
            String nodeId = entry.getKey();
            DialogueDefinition.Node node = entry.getValue();
            if (node.type() == DialogueDefinition.Type.DEFAULT && node.choices().isEmpty()) {
                return "对话 " + id + "/" + nodeId + "：default 节点没有任何选项";
            }
            for (DialogueDefinition.Choice choice : node.choices()) {
                String error = validateNext(definition, id, nodeId, choice.next());
                if (error != null) {
                    return error;
                }
            }
        }

        Set<String> reachable = reachableFrom(definition.startAt(), nodes);
        for (String nodeId : nodes.keySet()) {
            if (!reachable.contains(nodeId)) {
                return "对话 " + id + "/" + nodeId + "：从 start_at 不可达（拼错节点名？）";
            }
        }
        for (String nodeId : reachable) {
            if (!canReachEnd(nodeId, nodes, new HashSet<>())) {
                return "对话 " + id + "/" + nodeId + "：走不到任何 end_dialogue 节点";
            }
        }
        return null;
    }

    private static String validateNext(DialogueDefinition definition, ResourceLocation id, String nodeId, String next) {
        int hash = next.indexOf('#');
        if (hash < 0) {
            return definition.states().containsKey(next)
                ? null
                : "对话 " + id + "/" + nodeId + " 的 next 指向了不存在的节点 '" + next + "'";
        }
        String dialogue = next.substring(0, hash);
        String target = next.substring(hash + 1);
        if (ResourceLocation.tryParse(dialogue) == null || target.isEmpty()) {
            return "对话 " + id + "/" + nodeId + " 的 next 格式错误: '" + next + "'";
        }
        // 跨文件目标只校验格式；目标文件存在性在会话推进时检查（跨数据包组合是合法的）。
        return null;
    }

    private static Set<String> reachableFrom(String start, Map<String, DialogueDefinition.Node> nodes) {
        Set<String> visited = new HashSet<>();
        Queue<String> queue = new ArrayDeque<>();
        visited.add(start);
        queue.add(start);
        while (!queue.isEmpty()) {
            for (DialogueDefinition.Choice choice : nodes.get(queue.poll()).choices()) {
                String next = choice.next();
                int hash = next.indexOf('#');
                if (hash < 0 && nodes.containsKey(next) && visited.add(next)) {
                    queue.add(next);
                }
            }
        }
        return visited;
    }

    private static boolean canReachEnd(String nodeId, Map<String, DialogueDefinition.Node> nodes, Set<String> visiting) {
        DialogueDefinition.Node node = nodes.get(nodeId);
        if (node == null || !visiting.add(nodeId)) {
            return false;
        }
        // open_trade / recruit_mola 会把会话交给别的系统，算合法终点。
        if (node.type() == DialogueDefinition.Type.END_DIALOGUE
            || node.type() == DialogueDefinition.Type.OPEN_TRADE
            || node.type() == DialogueDefinition.Type.RECRUIT_MOLA) {
            return true;
        }
        for (DialogueDefinition.Choice choice : node.choices()) {
            if (choice.next().indexOf('#') >= 0) {
                return true;
            }
            if (canReachEnd(choice.next(), nodes, new HashSet<>(visiting))) {
                return true;
            }
        }
        return false;
    }
}

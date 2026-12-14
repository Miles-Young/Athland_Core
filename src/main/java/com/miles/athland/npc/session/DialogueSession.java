package com.miles.athland.npc.session;

import net.minecraft.resources.ResourceLocation;

import java.util.Set;
import java.util.UUID;

/**
 * 一次会话。服务端权威；客户端只持有「当前打开的那一帧」。
 *
 * @param entityId   正在对话的实体 id，用于校验玩家点选项时 NPC 是否还在
 * @param npcId      NPC 的 UUID；实体 id 会回收，光靠 id 认不出是不是同一个 NPC
 * @param dialogueId 当前对话定义
 * @param nodeId     当前节点
 * @param flags      会话内旗标（set_flag 同时写进玩家记忆）
 */
public record DialogueSession(int entityId, UUID npcId, ResourceLocation dialogueId, String nodeId, Set<String> flags) {
}

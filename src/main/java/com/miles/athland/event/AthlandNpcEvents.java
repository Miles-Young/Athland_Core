package com.miles.athland.event;

import com.miles.athland.Athland;
import com.miles.athland.npc.dialogue.NpcDialogueReloadListener;
import com.miles.athland.npc.session.DialogueSessionRegistry;
import com.miles.athland.npc.trade.NpcTradeReloadListener;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.AddReloadListenerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;

/** 对话 / 交易重载监听，以及断线时的会话清理。 */
@EventBusSubscriber(modid = Athland.MODID)
public final class AthlandNpcEvents {
    private AthlandNpcEvents() {}

    @SubscribeEvent
    public static void onAddReloadListener(AddReloadListenerEvent event) {
        event.addListener(new NpcDialogueReloadListener());
        event.addListener(new NpcTradeReloadListener());
    }

    @SubscribeEvent
    public static void onPlayerLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer serverPlayer) {
            DialogueSessionRegistry.onPlayerDisconnect(serverPlayer);
        }
    }
}

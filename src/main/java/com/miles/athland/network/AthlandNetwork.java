package com.miles.athland.network;

import com.miles.athland.Athland;
import com.miles.athland.client.network.AthlandClientPayloads;
import com.miles.athland.npc.session.DialogueSessionRegistry;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

/**
 * payload 注册，挂 mod bus。
 *
 * <p>客户端侧的界面操作全部转发到 {@link AthlandClientPayloads}：
 * 专用服务端没有 {@code net.minecraft.client.*}，公共类不能直接引用它们。
 */
@EventBusSubscriber(modid = Athland.MODID, bus = EventBusSubscriber.Bus.MOD)
public final class AthlandNetwork {
    private AthlandNetwork() {}

    @SubscribeEvent
    public static void register(RegisterPayloadHandlersEvent event) {
        PayloadRegistrar registrar = event.registrar("1.0.0");
        registrar.playToClient(DialogueOpenPayload.TYPE, DialogueOpenPayload.STREAM_CODEC,
            (payload, context) -> context.enqueueWork(() -> AthlandClientPayloads.open(payload)));
        registrar.playToClient(DialogueClosePayload.TYPE, DialogueClosePayload.STREAM_CODEC,
            (payload, context) -> context.enqueueWork(AthlandClientPayloads::close));
        registrar.playToServer(DialogueChoicePayload.TYPE, DialogueChoicePayload.STREAM_CODEC,
            (payload, context) -> context.enqueueWork(() -> {
                if (context.player() instanceof ServerPlayer serverPlayer) {
                    DialogueSessionRegistry.choose(serverPlayer, payload);
                }
            }));
    }
}

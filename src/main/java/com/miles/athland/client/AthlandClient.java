package com.miles.athland.client;

import com.miles.athland.Athland;
import com.miles.athland.client.renderer.MolaRenderer;
import com.miles.athland.entity.AthlandEntities;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

/**
 * Athland 的客户端初始化。
 */
@EventBusSubscriber(modid = Athland.MODID, value = Dist.CLIENT)
public final class AthlandClient {
    private AthlandClient() {}

    @SubscribeEvent
    public static void registerRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(AthlandEntities.MOLA.get(), MolaRenderer::new);
    }
}

package com.miles.athland.event;

import com.miles.athland.Athland;
import com.miles.athland.entity.AthlandEntities;
import com.miles.athland.entity.Mola;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;

/**
 * 实体注册相关的事件处理。
 */
@EventBusSubscriber(modid = Athland.MODID)
public final class AthlandEntityEvents {
    private AthlandEntityEvents() {}

    /**
     * 注册实体的属性表。
     *
     * <p>1.21.1 NeoForge 不再从实体类上反射读取属性，必须在
     * {@link EntityAttributeCreationEvent}（mod bus，注册后、common setup 前）里登记，
     * 否则日志会报 {@code Entity xxx has no attributes}。
     */
    @SubscribeEvent
    public static void onAttributeCreation(EntityAttributeCreationEvent event) {
        event.put(AthlandEntities.MOLA.get(), Mola.createAttributes().build());
    }
}

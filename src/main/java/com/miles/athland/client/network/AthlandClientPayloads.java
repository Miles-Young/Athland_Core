package com.miles.athland.client.network;

import com.miles.athland.client.screen.NpcDialogueScreen;
import com.miles.athland.network.DialogueOpenPayload;
import net.minecraft.client.Minecraft;

/**
 * 客户端侧的 payload 处理。
 *
 * <p>单独成类的原因：{@code net.minecraft.client.*} 在专用服务端不存在，
 * 公共代码只要「静态引用」了客户端类，JVM 校验时就可能 NoClassDefFoundError。
 * 这里让公共的 {@code AthlandNetwork} 只调用本类的方法（参数全是公共类型），
 * 本类本身只在客户端加载。
 *
 * <p>注意：不要加 {@code @EventBusSubscriber}——本类没有任何 {@code @SubscribeEvent} 方法，
 * NeoForge 注册时会直接抛 {@code IllegalArgumentException}。
 */
public final class AthlandClientPayloads {
    private AthlandClientPayloads() {}

    public static void open(DialogueOpenPayload payload) {
        Minecraft.getInstance().setScreen(new NpcDialogueScreen(payload));
    }

    public static void close() {
        NpcDialogueScreen.closeIfOpen();
    }
}

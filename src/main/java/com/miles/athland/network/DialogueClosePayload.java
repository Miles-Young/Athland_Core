package com.miles.athland.network;

import com.miles.athland.Athland;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/** S→C：关对话框（会话失效、交易跳转、对话结束都用它）。 */
public record DialogueClosePayload() implements CustomPacketPayload {
    public static final Type<DialogueClosePayload> TYPE =
        new Type<>(ResourceLocation.fromNamespaceAndPath(Athland.MODID, "dialogue_close"));

    public static final StreamCodec<RegistryFriendlyByteBuf, DialogueClosePayload> STREAM_CODEC =
        StreamCodec.of((buffer, payload) -> {}, buffer -> new DialogueClosePayload());

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}

package com.miles.athland.network;

import com.miles.athland.Athland;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

import java.util.List;

/** S→C：开对话框。选项已由服务端过滤，客户端只拿到要显示的文本。 */
public record DialogueOpenPayload(
    int entityId,
    ResourceLocation dialogueId,
    String nodeId,
    Component speaker,
    Component text,
    List<Component> choices
) implements CustomPacketPayload {
    public static final Type<DialogueOpenPayload> TYPE =
        new Type<>(ResourceLocation.fromNamespaceAndPath(Athland.MODID, "dialogue_open"));

    public static final StreamCodec<RegistryFriendlyByteBuf, DialogueOpenPayload> STREAM_CODEC =
        StreamCodec.composite(
            ByteBufCodecs.VAR_INT, DialogueOpenPayload::entityId,
            ResourceLocation.STREAM_CODEC, DialogueOpenPayload::dialogueId,
            ByteBufCodecs.STRING_UTF8, DialogueOpenPayload::nodeId,
            ComponentSerialization.STREAM_CODEC, DialogueOpenPayload::speaker,
            ComponentSerialization.STREAM_CODEC, DialogueOpenPayload::text,
            ComponentSerialization.STREAM_CODEC.apply(ByteBufCodecs.<RegistryFriendlyByteBuf, Component>list()),
            DialogueOpenPayload::choices,
            DialogueOpenPayload::new
        );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}

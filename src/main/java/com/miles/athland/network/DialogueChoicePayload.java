package com.miles.athland.network;

import com.miles.athland.Athland;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/** C→S：只回传「选了第几个可见选项」，服务端重算可见列表后按下标取。 */
public record DialogueChoicePayload(int entityId, int choiceIndex) implements CustomPacketPayload {
    public static final Type<DialogueChoicePayload> TYPE =
        new Type<>(ResourceLocation.fromNamespaceAndPath(Athland.MODID, "dialogue_choice"));

    public static final StreamCodec<RegistryFriendlyByteBuf, DialogueChoicePayload> STREAM_CODEC =
        StreamCodec.composite(
            ByteBufCodecs.VAR_INT, DialogueChoicePayload::entityId,
            ByteBufCodecs.VAR_INT, DialogueChoicePayload::choiceIndex,
            DialogueChoicePayload::new
        );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}

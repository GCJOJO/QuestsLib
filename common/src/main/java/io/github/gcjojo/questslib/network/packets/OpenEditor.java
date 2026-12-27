package io.github.gcjojo.questslib.network.packets;

import io.github.gcjojo.questslib.QuestsLib;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Opens the quest editor on the computer of the player. */
public record OpenEditor() implements CustomPacketPayload {
    public static final Type<OpenEditor> TYPE = new Type<>(QuestsLib.id("open_editor"));

    public static final StreamCodec<RegistryFriendlyByteBuf, OpenEditor> STREAM_CODEC = StreamCodec.unit(new OpenEditor());

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}

package io.github.gcjojo.questslib.network.packets;

import io.github.gcjojo.questslib.QuestsLib;
import io.github.gcjojo.questslib.editor.EditorMessage;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** One part of the answer to an {@link EditorRequest}, with an HTTP status. */
public record EditorResponse(int id, int status, boolean last, byte[] data) implements CustomPacketPayload {
    public static final Type<EditorResponse> TYPE = new Type<>(QuestsLib.id("editor_response"));

    public static final StreamCodec<RegistryFriendlyByteBuf, EditorResponse> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, EditorResponse::id,
            ByteBufCodecs.VAR_INT, EditorResponse::status,
            ByteBufCodecs.BOOL, EditorResponse::last,
            ByteBufCodecs.byteArray(EditorMessage.MAX_PART_SIZE), EditorResponse::data,
            EditorResponse::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}

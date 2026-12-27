package io.github.gcjojo.questslib.network.packets;

import io.github.gcjojo.questslib.QuestsLib;
import io.github.gcjojo.questslib.editor.EditorMessage;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** One part of a request of the quest editor. */
public record EditorRequest(int id, boolean save, boolean last, byte[] data) implements CustomPacketPayload {
    public static final Type<EditorRequest> TYPE = new Type<>(QuestsLib.id("editor_request"));

    public static final StreamCodec<RegistryFriendlyByteBuf, EditorRequest> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, EditorRequest::id,
            ByteBufCodecs.BOOL, EditorRequest::save,
            ByteBufCodecs.BOOL, EditorRequest::last,
            ByteBufCodecs.byteArray(EditorMessage.MAX_PART_SIZE), EditorRequest::data,
            EditorRequest::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}

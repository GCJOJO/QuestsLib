package io.github.gcjojo.questslib.network.packets;

import io.github.gcjojo.questslib.QuestsLib;
import io.github.gcjojo.questslib.quests.Quest;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

import java.util.List;

public record SyncQuests(List<Quest> quests) implements CustomPacketPayload {
    public static final Type<SyncQuests> TYPE = new Type<>(QuestsLib.id("send_quests"));

    public static final StreamCodec<RegistryFriendlyByteBuf, SyncQuests> STREAM_CODEC = StreamCodec.composite(
            Quest.STREAM_CODEC.apply(ByteBufCodecs.list()), SyncQuests::quests,
            SyncQuests::new
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}

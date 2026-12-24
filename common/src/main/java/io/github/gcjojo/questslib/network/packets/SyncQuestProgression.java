package io.github.gcjojo.questslib.network.packets;

import io.github.gcjojo.questslib.QuestsLib;
import io.github.gcjojo.questslib.quests.PlayerQuestData;
import io.github.gcjojo.questslib.quests.QuestsManager;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

public record SyncQuestProgression(QuestsManager.PlayerQuestDataMap questDataMap) implements CustomPacketPayload {
    public static final Type<SyncQuestProgression> TYPE = new Type<>(ResourceLocation.tryBuild(QuestsLib.MOD_ID, "send_quests_data"));

    public static final StreamCodec<RegistryFriendlyByteBuf, SyncQuestProgression> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.map(size -> new QuestsManager.PlayerQuestDataMap(), ResourceLocation.STREAM_CODEC.cast(), PlayerQuestData.STREAM_CODEC),
            SyncQuestProgression::questDataMap,
            SyncQuestProgression::new
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}

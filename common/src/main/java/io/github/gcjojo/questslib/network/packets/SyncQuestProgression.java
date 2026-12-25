package io.github.gcjojo.questslib.network.packets;

import io.github.gcjojo.questslib.QuestsLib;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

import java.util.HashMap;
import java.util.Map;

public record SyncQuestProgression(Map<ResourceLocation, CompoundTag> progression,
                                   boolean replaceAll) implements CustomPacketPayload {
    public static final Type<SyncQuestProgression> TYPE = new Type<>(QuestsLib.id("sync_quests_progression"));

    public static final StreamCodec<RegistryFriendlyByteBuf, Map<ResourceLocation, CompoundTag>> PROGRESSION_CODEC =
            ByteBufCodecs.map(HashMap::new, ResourceLocation.STREAM_CODEC, ByteBufCodecs.COMPOUND_TAG);

    public static final StreamCodec<RegistryFriendlyByteBuf, SyncQuestProgression> STREAM_CODEC = StreamCodec.composite(
            PROGRESSION_CODEC, SyncQuestProgression::progression,
            ByteBufCodecs.BOOL, SyncQuestProgression::replaceAll,
            SyncQuestProgression::new
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}

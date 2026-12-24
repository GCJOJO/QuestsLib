package io.github.gcjojo.questslib.quests.tasks;

import io.github.gcjojo.questslib.quests.rewards.QuestReward;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;

import java.util.List;

public record TaskInfo(ResourceLocation id, Component name, Component description, List<QuestReward> rewards) {
    public static final StreamCodec<RegistryFriendlyByteBuf, TaskInfo> STREAM_CODEC = StreamCodec.composite(
            ResourceLocation.STREAM_CODEC, TaskInfo::id,
            ComponentSerialization.STREAM_CODEC, TaskInfo::name,
            ComponentSerialization.STREAM_CODEC, TaskInfo::description,
            QuestReward.STREAM_CODEC.apply(ByteBufCodecs.list()), TaskInfo::rewards,
            TaskInfo::new
    );
}

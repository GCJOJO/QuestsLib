package io.github.gcjojo.questslib.quests.tasks;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.gcjojo.questslib.quests.rewards.QuestReward;
import io.github.gcjojo.questslib.quests.serialization.QuestCodecs;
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

    public static final MapCodec<TaskInfo> MAP_CODEC = RecordCodecBuilder.mapCodec(instance ->
            instance.group(
                    ResourceLocation.CODEC.fieldOf("id").forGetter(TaskInfo::id),
                    QuestCodecs.TRANSLATABLE.optionalFieldOf("name", Component.empty()).forGetter(TaskInfo::name),
                    QuestCodecs.TRANSLATABLE.optionalFieldOf("description", Component.empty()).forGetter(TaskInfo::description),
                    QuestReward.LIST_CODEC.optionalFieldOf("rewards", List.of()).forGetter(TaskInfo::rewards)
            ).apply(instance, TaskInfo::new));
}

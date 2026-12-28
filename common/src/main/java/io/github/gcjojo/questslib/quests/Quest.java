package io.github.gcjojo.questslib.quests;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.gcjojo.questslib.quests.conditions.QuestCondition;
import io.github.gcjojo.questslib.quests.rewards.QuestReward;
import io.github.gcjojo.questslib.quests.serialization.QuestCodecs;
import lombok.Getter;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;

import java.util.List;
import java.util.Optional;

@Getter
public class Quest {
    protected ResourceLocation questId;
    protected Component questName;
    protected Component questDescription;

    protected List<QuestTask> tasks;
    protected List<QuestReward> rewards;
    protected List<QuestCondition> requires;
    protected boolean autoStart;

    public static final MapCodec<Quest> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
            ResourceLocation.CODEC.fieldOf("id").forGetter(Quest::getQuestId),
            QuestCodecs.TRANSLATABLE.optionalFieldOf("name", Component.empty()).forGetter(Quest::getQuestName),
            QuestCodecs.TRANSLATABLE.optionalFieldOf("description", Component.empty()).forGetter(Quest::getQuestDescription),
            QuestTask.CODEC.listOf().optionalFieldOf("tasks", List.of()).forGetter(Quest::getTasks),
            QuestReward.LIST_CODEC.optionalFieldOf("rewards", List.of()).forGetter(Quest::getRewards),
            QuestCondition.CODEC.listOf().optionalFieldOf("requires", List.of()).forGetter(Quest::getRequires),
            Codec.BOOL.optionalFieldOf("auto_start", false).forGetter(Quest::isAutoStart)
    ).apply(instance, Quest::new));

    public static final StreamCodec<RegistryFriendlyByteBuf, Quest> STREAM_CODEC = StreamCodec.composite(
            ResourceLocation.STREAM_CODEC, Quest::getQuestId,
            ComponentSerialization.STREAM_CODEC, Quest::getQuestName,
            ComponentSerialization.STREAM_CODEC, Quest::getQuestDescription,
            QuestTask.STREAM_CODEC.apply(ByteBufCodecs.list()), Quest::getTasks,
            QuestReward.STREAM_CODEC.apply(ByteBufCodecs.list()), Quest::getRewards,
            Quest::new
    );

    public Quest(ResourceLocation questId, Component questName, Component questDescription, List<QuestTask> tasks, List<QuestReward> rewards) {
        this(questId, questName, questDescription, tasks, rewards, List.of(), false);
    }

    public Quest(ResourceLocation questId, Component questName, Component questDescription, List<QuestTask> tasks, List<QuestReward> rewards, List<QuestCondition> requires, boolean autoStart) {
        this.questId = questId;
        this.questName = questName;
        this.questDescription = questDescription;

        this.tasks = tasks;
        this.rewards = rewards;
        this.requires = requires;
        this.autoStart = autoStart;
    }

    public Optional<QuestTask> getTask(int index) {
        if (index >= tasks.size())
            return Optional.empty();
        return Optional.ofNullable(tasks.get(index));
    }

    public Optional<QuestTask> getTask(ResourceLocation id) {
        return tasks.stream().filter(task -> task.getTaskId().equals(id)).findFirst();
    }

    public int getTaskIndex(ResourceLocation id) {
        for (int taskIndex = 0; taskIndex <= getTaskAmount() - 1; taskIndex++) {
            Optional<QuestTask> taskOpt = getTask(taskIndex);
            if (taskOpt.isPresent() && taskOpt.get().getTaskId().equals(id))
                return taskIndex;
        }
        return -1;
    }

    public int getTaskAmount() {
        return tasks.size();
    }

    public void rewardPlayer(Player player) {
        rewards.forEach(reward -> reward.rewardPlayer(player));
    }
}

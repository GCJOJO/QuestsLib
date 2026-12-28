package io.github.gcjojo.questslib.quests;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.KeyDispatchCodec;
import io.github.gcjojo.questslib.quests.enums.TaskType;
import io.github.gcjojo.questslib.quests.factory.QuestTaskDataRegistry;
import io.github.gcjojo.questslib.quests.rewards.QuestReward;
import io.github.gcjojo.questslib.quests.serialization.QuestLoader;
import io.github.gcjojo.questslib.quests.tasks.TaskInfo;
import lombok.Getter;
import lombok.NonNull;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.List;

@Getter
public abstract class QuestTask {
    protected ResourceLocation taskId;
    protected Component taskName;
    protected Component taskDescription;
    protected List<QuestReward> rewards = new ArrayList<>();
    protected Class<? extends QuestTaskData<? extends QuestTask>> taskDataClass = EmptyQuestTaskData.class;

    public static final MapCodec<QuestTask> MAP_CODEC = new KeyDispatchCodec<>("task", ResourceLocation.CODEC,
            task -> DataResult.success(task.getTypeId()), QuestLoader::getTaskCodec);

    public static final Codec<QuestTask> CODEC = MAP_CODEC.codec();

    public static final StreamCodec<RegistryFriendlyByteBuf, QuestTask> STREAM_CODEC =
            ResourceLocation.STREAM_CODEC.<RegistryFriendlyByteBuf>cast()
                    .dispatch(QuestTask::getTypeId, QuestLoader::getTaskStreamCodec);

    protected QuestTask(TaskInfo info) {
        this(info.id(), info.name(), info.description());
        this.rewards = new ArrayList<>(info.rewards());
    }

    public QuestTask(ResourceLocation taskId, Component taskName, Component taskDescription) {
        this.taskId = taskId;
        this.taskName = taskName;
        this.taskDescription = taskDescription;
    }

    public TaskInfo getInfo() {
        return new TaskInfo(taskId, taskName, taskDescription, rewards);
    }

    public abstract ResourceLocation getTypeId();

    public abstract TaskType getTaskType();

    public QuestTaskData<? extends QuestTask> getNewTaskData() {
        return QuestTaskDataRegistry.create(this);
    }

    public void rewardPlayer(Player player) {
        rewards.forEach(reward -> reward.rewardPlayer(player));
    }

    public static abstract class QuestTaskData<T extends QuestTask> {
        @NonNull
        protected T task;

        public QuestTaskData(@NotNull T parentTask) {
            this.task = parentTask;
        }

        public boolean checkProgression() {
            return getProgression() >= 1.0f;
        }

        public abstract float getProgression();

        public abstract CompoundTag serialize();

        public abstract void deserialize(CompoundTag nbt);
    }

    private static class EmptyQuestTaskData extends QuestTaskData<QuestTask> {
        public EmptyQuestTaskData(@NotNull QuestTask parentTask) {
            super(parentTask);
        }

        @Override
        public float getProgression() {
            return 0;
        }

        @Override
        public CompoundTag serialize() {
            return new CompoundTag();
        }

        @Override
        public void deserialize(CompoundTag nbt) {

        }
    }
}

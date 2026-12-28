package io.github.gcjojo.questslib.quests.tasks;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.gcjojo.liblib.utils.MathUtils;
import io.github.gcjojo.questslib.QuestsLib;
import io.github.gcjojo.questslib.quests.QuestTask;
import io.github.gcjojo.questslib.quests.enums.TaskType;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.NotNull;

import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;

public class AnyTask extends CompositeTask {
    public static final ResourceLocation TYPE_ID = QuestsLib.id("any");

    public static final MapCodec<AnyTask> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
            TaskInfo.MAP_CODEC.forGetter(AnyTask::getInfo),
            SUBTASKS_CODEC.fieldOf("subtasks").forGetter(AnyTask::getSubtasks)
    ).apply(instance, AnyTask::new));

    public static final StreamCodec<RegistryFriendlyByteBuf, AnyTask> STREAM_CODEC = StreamCodec.composite(
            TaskInfo.STREAM_CODEC, AnyTask::getInfo,
            SUBTASKS_STREAM_CODEC, AnyTask::getSubtasks,
            AnyTask::new
    );

    public AnyTask(TaskInfo info, Map<QuestTask, Boolean> subtasks) {
        super(info, subtasks);
        this.taskDataClass = AnyTask.AnyTaskData.class;
    }

    public AnyTask(ResourceLocation taskId, Component taskName, Component taskDescription, Map<QuestTask, Boolean> subtasks) {
        super(taskId, taskName, taskDescription, subtasks);

        this.taskDataClass = AnyTaskData.class;
    }

    @Override
    public ResourceLocation getTypeId() {
        return TYPE_ID;
    }

    @Override
    public TaskType getTaskType() {
        return TaskType.Any;
    }

    public static class AnyTaskData extends CompositeTaskData<AnyTask> {
        public AnyTaskData(@NotNull AnyTask parentTask) {
            super(parentTask);
        }

        @Override
        public float getProgression() {
            AtomicInteger completedSubtasks = new AtomicInteger(0);
            task.getSubtasks().forEach((subtask, required) -> {
                if (!required) return;
                if (subtasksData.containsKey(subtask.getTaskId())) {
                    QuestTaskData<? extends QuestTask> subtaskData = subtasksData.get(subtask.getTaskId());
                    if (subtaskData.checkProgression()) completedSubtasks.set(completedSubtasks.get() + 1);
                }
            });

            return MathUtils.clamp(completedSubtasks.get(), 0.0f, 1.0f);
        }
    }
}

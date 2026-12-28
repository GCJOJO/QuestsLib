package io.github.gcjojo.questslib.quests.tasks;

import com.google.common.util.concurrent.AtomicDouble;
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

public class AllTask extends CompositeTask {
    public static final ResourceLocation TYPE_ID = QuestsLib.id("all");

    public static final MapCodec<AllTask> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
            TaskInfo.MAP_CODEC.forGetter(AllTask::getInfo),
            SUBTASKS_CODEC.fieldOf("subtasks").forGetter(AllTask::getSubtasks)
    ).apply(instance, AllTask::new));

    public static final StreamCodec<RegistryFriendlyByteBuf, AllTask> STREAM_CODEC = StreamCodec.composite(
            TaskInfo.STREAM_CODEC, AllTask::getInfo,
            SUBTASKS_STREAM_CODEC, AllTask::getSubtasks,
            AllTask::new
    );

    public AllTask(TaskInfo info, Map<QuestTask, Boolean> subtasks) {
        super(info, subtasks);
        this.taskDataClass = AllTaskData.class;
    }

    public AllTask(ResourceLocation taskId, Component taskName, Component taskDescription, Map<QuestTask, Boolean> subtasks) {
        super(taskId, taskName, taskDescription, subtasks);

        this.taskDataClass = AllTaskData.class;
    }

    @Override
    public ResourceLocation getTypeId() {
        return TYPE_ID;
    }

    @Override
    public TaskType getTaskType() {
        return TaskType.All;
    }

    public static class AllTaskData extends CompositeTaskData<AllTask> {

        public AllTaskData(@NotNull AllTask parentTask) {
            super(parentTask);
        }

        @Override
        public float getProgression() {
            AtomicInteger requiredSubtasks = new AtomicInteger(0);
            AtomicDouble completedSubtasks = new AtomicDouble(0.0d);
            task.getSubtasks().forEach((subtask, required) -> {
                if (!required) return;
                requiredSubtasks.set(requiredSubtasks.get() + 1);
                if (subtasksData.containsKey(subtask.getTaskId())) {
                    QuestTaskData<? extends QuestTask> subtaskData = subtasksData.get(subtask.getTaskId());
                    completedSubtasks.set(completedSubtasks.get() + subtaskData.getProgression());
                }
            });

            return MathUtils.clamp((float) completedSubtasks.get() / (float) requiredSubtasks.get(), 0.0f, 1.0f);
        }
    }
}

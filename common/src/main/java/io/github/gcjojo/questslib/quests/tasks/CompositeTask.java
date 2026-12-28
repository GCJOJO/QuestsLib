package io.github.gcjojo.questslib.quests.tasks;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.gcjojo.questslib.quests.QuestTask;
import io.github.gcjojo.questslib.quests.enums.TaskType;
import lombok.Getter;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.NotNull;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicReference;

@Getter
public abstract class CompositeTask extends QuestTask {

    protected record Subtask(QuestTask task, boolean required) {
        static final Codec<Subtask> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                QuestTask.MAP_CODEC.forGetter(Subtask::task),
                Codec.BOOL.optionalFieldOf("required", true).forGetter(Subtask::required)
        ).apply(instance, Subtask::new));
    }

    // False means subtask is optional
    private Map<QuestTask, Boolean> subtasks = new LinkedHashMap<>();

    protected static final Codec<Map<QuestTask, Boolean>> SUBTASKS_CODEC = Subtask.CODEC.listOf().xmap(
            list -> {
                Map<QuestTask, Boolean> subtasks = new LinkedHashMap<>();
                list.forEach(subtask -> subtasks.putIfAbsent(subtask.task(), subtask.required()));
                return subtasks;
            },
            subtasks -> subtasks.entrySet().stream()
                    .map(entry -> new Subtask(entry.getKey(), entry.getValue()))
                    .toList());

    protected static final StreamCodec<RegistryFriendlyByteBuf, Map<QuestTask, Boolean>> SUBTASKS_STREAM_CODEC =
            ByteBufCodecs.map(LinkedHashMap::new, QuestTask.STREAM_CODEC, ByteBufCodecs.BOOL);

    public CompositeTask(ResourceLocation taskId, Component taskName, Component taskDescription, Map<QuestTask, Boolean> subtasks) {
        super(taskId, taskName, taskDescription);
        this.subtasks = subtasks;

        //this.taskDataClass = CompositeTaskData.class;
    }

    protected CompositeTask(TaskInfo info, Map<QuestTask, Boolean> subtasks) {
        super(info);
        this.subtasks = subtasks;
    }

    public Map.Entry<Optional<QuestTask>, Boolean> getSubtask(ResourceLocation subtaskId) {
        AtomicReference<Optional<QuestTask>> task = new AtomicReference<>(Optional.empty());
        AtomicReference<Boolean> subtaskRequired = new AtomicReference<>(true);
        subtasks.forEach((subtask, required) ->
        {
            if (subtaskId.equals(subtask.getTaskId())) {
                task.set(Optional.ofNullable(subtask));
                subtaskRequired.set(required);
            }
        });

        return Map.entry(task.get(), subtaskRequired.get());
    }

    public abstract TaskType getTaskType();

    public static abstract class CompositeTaskData<T extends CompositeTask> extends QuestTaskData<T> {
        protected Map<ResourceLocation, QuestTaskData<? extends QuestTask>> subtasksData = new HashMap<>();

        public CompositeTaskData(@NotNull T parentTask) {
            super(parentTask);
            parentTask.getSubtasks().forEach((subtask, required) -> subtasksData.putIfAbsent(subtask.getTaskId(), subtask.getNewTaskData()));
        }

        public Optional<QuestTaskData<? extends QuestTask>> getSubtaskData(ResourceLocation taskId) {
            if (subtasksData.containsKey(taskId)) return Optional.ofNullable(subtasksData.getOrDefault(taskId, null));
            return Optional.empty();
        }

        public void setSubtasksData(ResourceLocation taskId, QuestTaskData<? extends QuestTask> data) {
            subtasksData.put(taskId, data);
        }

        @Override
        public CompoundTag serialize() {
            CompoundTag nbt = new CompoundTag();
            subtasksData.forEach((subtaskId, subtaskData) -> nbt.put(subtaskId.toString(), subtaskData.serialize()));
            return nbt;
        }

        @Override
        public void deserialize(CompoundTag nbt) {
            nbt.getAllKeys().forEach(subtaskIdString -> {
                ResourceLocation subtaskId = ResourceLocation.tryParse(subtaskIdString);
                if (subtaskId == null) return; // data of another type of task
                CompoundTag subtaskNbt = nbt.getCompound(subtaskIdString);
                task.getSubtask(subtaskId).getKey().ifPresent(subtask -> {
                    QuestTaskData<? extends QuestTask> subtaskData = subtask.getNewTaskData();
                    subtaskData.deserialize(subtaskNbt);
                    subtasksData.put(subtaskId, subtaskData);
                });
            });
        }
    }
}

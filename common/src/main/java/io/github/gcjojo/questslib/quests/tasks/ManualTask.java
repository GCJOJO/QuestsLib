package io.github.gcjojo.questslib.quests.tasks;

import com.mojang.serialization.MapCodec;
import io.github.gcjojo.questslib.QuestsLib;
import io.github.gcjojo.questslib.quests.QuestTask;
import io.github.gcjojo.questslib.quests.enums.TaskType;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.NotNull;

// Does nothing by itself, needs a command to change it's state
public class ManualTask extends QuestTask {
    public static final ResourceLocation TYPE_ID = QuestsLib.id("manual");

    public static final MapCodec<ManualTask> CODEC = TaskInfo.MAP_CODEC.xmap(ManualTask::new, ManualTask::getInfo);

    public static final StreamCodec<RegistryFriendlyByteBuf, ManualTask> STREAM_CODEC = StreamCodec.composite(
            TaskInfo.STREAM_CODEC, ManualTask::getInfo,
            ManualTask::new
    );

    public ManualTask(TaskInfo info) {
        super(info);
    }

    @Override
    public ResourceLocation getTypeId() {
        return TYPE_ID;
    }

    @Override
    public TaskType getTaskType() {
        return TaskType.Manual;
    }

    public static class ManualTaskData extends QuestTask.QuestTaskData<ManualTask> {
        public ManualTaskData(@NotNull ManualTask parentTask) {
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

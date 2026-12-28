package io.github.gcjojo.questslib.quests.tasks;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.gcjojo.questslib.QuestsLib;
import io.github.gcjojo.questslib.quests.QuestTask;
import io.github.gcjojo.questslib.quests.enums.TaskType;
import lombok.Getter;
import lombok.Setter;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.NotNull;

@Getter
@Setter
public class DialogueTask extends QuestTask {
    public static final ResourceLocation TYPE_ID = QuestsLib.id("dialogue");

    protected ResourceLocation dialogueId;

    public static final MapCodec<DialogueTask> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
            TaskInfo.MAP_CODEC.forGetter(DialogueTask::getInfo),
            ResourceLocation.CODEC.fieldOf("dialogue").forGetter(DialogueTask::getDialogueId)
    ).apply(instance, DialogueTask::new));

    public static final StreamCodec<RegistryFriendlyByteBuf, DialogueTask> STREAM_CODEC = StreamCodec.composite(
            TaskInfo.STREAM_CODEC, DialogueTask::getInfo,
            ResourceLocation.STREAM_CODEC, DialogueTask::getDialogueId,
            DialogueTask::new
    );

    public DialogueTask(TaskInfo info, ResourceLocation dialogueId) {
        super(info);
        this.dialogueId = dialogueId;
    }

    @Override
    public ResourceLocation getTypeId() {
        return TYPE_ID;
    }

    @Override
    public TaskType getTaskType() {
        return TaskType.CompleteDialogue;
    }

    @Getter
    @Setter
    public static class DialogueTaskData extends QuestTaskData<DialogueTask> {
        protected boolean hasReadDialogue = false;

        public DialogueTaskData(@NotNull DialogueTask parentTask) {
            super(parentTask);
        }

        @Override
        public float getProgression() {
            return hasReadDialogue ? 1.0f : 0.0f;
        }

        @Override
        public CompoundTag serialize() {
            CompoundTag nbt = new CompoundTag();
            nbt.putBoolean("HasReadDialogue", hasReadDialogue);
            return nbt;
        }

        @Override
        public void deserialize(CompoundTag nbt) {
            if (nbt.contains("HasReadDialogue"))
                this.hasReadDialogue = nbt.getBoolean("HasReadDialogue");
        }
    }
}

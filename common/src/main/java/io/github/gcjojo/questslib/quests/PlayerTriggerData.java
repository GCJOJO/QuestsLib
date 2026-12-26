package io.github.gcjojo.questslib.quests;

import lombok.Getter;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;

@Getter
public class PlayerTriggerData {
    private final ResourceLocation triggerId;
    private final @Nullable ResourceLocation taskId;
    private final @Nullable QuestTask.QuestTaskData<?> triggerData;
    private final @Nullable CompoundTag unresolvedNbt;

    public PlayerTriggerData(QuestTrigger trigger) {
        triggerId = trigger.getTriggerId();
        taskId = trigger.getTriggerTask().getTaskId();
        triggerData = trigger.getTriggerTask().getNewTaskData();
        unresolvedNbt = null;
    }

    public PlayerTriggerData(ResourceLocation id, CompoundTag unresolved) {
        triggerId = id;
        taskId = null;
        triggerData = null;
        unresolvedNbt = unresolved;
    }

    public static PlayerTriggerData deserialize(ResourceLocation triggerId, CompoundTag nbt) {
        QuestTrigger trigger = QuestsManager.getTriggers().get(triggerId);
        if (trigger == null) return new PlayerTriggerData(triggerId, nbt);

        PlayerTriggerData data = new PlayerTriggerData(trigger);
        if (data.taskId.toString().equals(nbt.getString("TaskId")))
            data.triggerData.deserialize(nbt.getCompound("TaskData"));
        return data;
    }

    public CompoundTag serialize() {
        if (unresolvedNbt != null) return unresolvedNbt.copy();
        CompoundTag nbt = new CompoundTag();
        nbt.putString("TaskId", taskId.toString());
        nbt.put("TaskData", triggerData.serialize());
        return nbt;
    }

    public boolean isResolved() {
        return unresolvedNbt == null;
    }
}

package io.github.gcjojo.questslib.quests;

import io.github.gcjojo.questslib.quests.enums.QuestCompletionState;
import lombok.Getter;
import lombok.Setter;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;

import java.util.Optional;
import java.util.concurrent.atomic.AtomicInteger;

@Getter
public class PlayerQuestData {
    private CompoundTag unresolvedNbt;

    public static final StreamCodec<RegistryFriendlyByteBuf, PlayerQuestData> STREAM_CODEC = StreamCodec.of(
            PlayerQuestData::write,
            PlayerQuestData::read
    );

    private final ResourceLocation questId;
    private @Setter QuestCompletionState completionState;
    private @Setter int currentTaskIndex;
    private QuestTask.QuestTaskData<? extends QuestTask> currentTaskData;

    public PlayerQuestData(ResourceLocation questId) {
        this.questId = questId;
        this.completionState = QuestCompletionState.None;
        this.currentTaskIndex = 0;
        QuestsManager.getQuest(this.questId).flatMap(quest -> quest.getTask(currentTaskIndex)).ifPresent(task -> currentTaskData = task.getNewTaskData());
    }

    public static PlayerQuestData read(RegistryFriendlyByteBuf buf) {
        ResourceLocation questId = buf.readResourceLocation();
        PlayerQuestData questData = new PlayerQuestData(questId);
        questData.completionState = QuestCompletionState.fromId(buf.readUtf());
        questData.currentTaskIndex = buf.readInt();

        questData.getCurrentTask().ifPresent(task -> {
            questData.currentTaskData = task.getNewTaskData();
            CompoundTag nbt = buf.readNbt();
            if (nbt != null) {
                questData.currentTaskData.deserialize(nbt);
            }
        });

        return questData;
    }

    public static void write(RegistryFriendlyByteBuf buf, PlayerQuestData questData) {
        buf.writeResourceLocation(questData.getQuestId());
        buf.writeUtf(questData.getCompletionState().getStateString());
        buf.writeInt(questData.getCurrentTaskIndex());

        if (questData.currentTaskData != null) {
            buf.writeNbt(questData.currentTaskData.serialize());
        } else {
            buf.writeNbt(new CompoundTag());
        }
    }

    public static PlayerQuestData deserialize(ResourceLocation questId, CompoundTag nbt) {
        PlayerQuestData newData = new PlayerQuestData(questId);
        if (nbt.contains("State"))
            newData.completionState = QuestCompletionState.fromId(nbt.getString("State"));

        Quest quest = QuestsManager.getQuest(questId).orElse(null);
        if(quest == null) {
            newData.unresolvedNbt = nbt.copy();
            return newData;
        }

        int index = nbt.getInt("CurrentTask");
        boolean sameTask = true;
        if(nbt.contains("CurrentTaskId"))
        {
            ResourceLocation taskId = ResourceLocation.tryParse(nbt.getString("CurrentTaskId"));
            int found = taskId == null ? -1 : quest.getTaskIndex(taskId);
            sameTask = found >= 0;
            if(sameTask) index = found;
        } else if(index >= quest.getTaskAmount()) {
            sameTask = false; // old save, the data belongs to a task which no longer exists
        }

        newData.currentTaskIndex = Math.clamp(index, 0, Math.max(0, quest.getTaskAmount() - 1));
        QuestTask task = quest.getTask(newData.currentTaskIndex).orElse(null);
        if(task != null) {
            newData.currentTaskData = task.getNewTaskData();
            if(sameTask && nbt.contains("TaskData"))
                newData.currentTaskData.deserialize(nbt.getCompound("TaskData"));
        }

        return newData;
    }

    public CompoundTag serialize() {
        if(unresolvedNbt != null) return unresolvedNbt.copy();

        CompoundTag nbt = new CompoundTag();
        nbt.putString("State", completionState.getStateString());
        nbt.putInt("CurrentTask", currentTaskIndex);
        if(currentTaskData != null)
        {
            nbt.putString("CurrentTaskId", currentTaskData.task.getTaskId().toString());
            nbt.put("TaskData", currentTaskData.serialize());
        }
        return nbt;
    }

    public boolean checkTaskProgression() {
        if (currentTaskData != null)
            return currentTaskData.checkProgression();
        return false;
    }

    public void nextTask() {
        Quest quest = QuestsManager.getQuest(questId).orElse(null);
        if (quest == null) return;

        if (currentTaskIndex + 1 >= quest.getTaskAmount()) {
            completionState = QuestCompletionState.Completed;
            return;
        }

        currentTaskIndex++;
        quest.getTask(currentTaskIndex).ifPresent(newTask -> currentTaskData = newTask.getNewTaskData());
    }

    public Optional<QuestTask> getCurrentTask() {
        Quest quest = QuestsManager.getQuest(questId).orElse(null);

        if (quest == null || currentTaskIndex >= quest.getTaskAmount()) return Optional.empty();
        return quest.getTask(currentTaskIndex);
    }

    public void setCurrentTask(ResourceLocation taskId) {
        AtomicInteger newTaskIndex = new AtomicInteger(-1);
        QuestsManager.getQuest(questId).ifPresent(quest -> {
            newTaskIndex.set(quest.getTaskIndex(taskId));
            if (newTaskIndex.get() >= 0) {
                currentTaskIndex = newTaskIndex.get();
                quest.getTask(currentTaskIndex).ifPresent(newTask -> currentTaskData = newTask.getNewTaskData());
            }
        });
    }
}

package io.github.gcjojo.questslib.api;

import io.github.gcjojo.liblib.api.QuestsLibAPI;
import io.github.gcjojo.questslib.events.GameEventsListener;
import io.github.gcjojo.questslib.events.QuestsEvents;
import io.github.gcjojo.questslib.network.QuestSync;
import io.github.gcjojo.questslib.quests.PlayerQuestData;
import io.github.gcjojo.questslib.quests.QuestTask;
import io.github.gcjojo.questslib.quests.QuestsManager;
import io.github.gcjojo.questslib.quests.enums.QuestCompletionState;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;

import java.util.Optional;
import java.util.concurrent.atomic.AtomicBoolean;

public class QuestsLibAPIImpl extends QuestsLibAPI {
    @Override
    public boolean startQuest(Player player, ResourceLocation questId) {
        QuestsManager.startQuest(player, questId);
        Optional<PlayerQuestData> playerQuestData = QuestsManager.getPlayerQuestData(player, questId);
        return playerQuestData.isPresent() && playerQuestData.get().getCompletionState() == QuestCompletionState.Started;
    }

    @Override
    public boolean setQuestCompletionState(Player player, ResourceLocation questId, String newState) {
        QuestCompletionState state = QuestCompletionState.fromId(newState);

        AtomicBoolean hasSetState = new AtomicBoolean(false);
        QuestsManager.getOrCreatePlayerQuestData(player, questId).ifPresent(questData -> {
            questData.setCompletionState(state);
            QuestSync.sendQuest(player, questData);
            hasSetState.set(true);
            if (state == QuestCompletionState.Completed)
                QuestsEvents.QUEST_COMPLETED.invoker().questCompleted(player, questId);
        });

        return hasSetState.get();
    }

    @Override
    public boolean setTaskCompletionState(Player player, ResourceLocation questId, ResourceLocation taskId, String newState) {
        QuestCompletionState state = QuestCompletionState.fromId(newState);


        AtomicBoolean hasSetState = new AtomicBoolean(false);
        QuestsManager.getOrCreatePlayerQuestData(player, questId).ifPresent(questData -> {
            questData.setCurrentTask(taskId);
            questData.setCompletionState(state);
            hasSetState.set(true);
            GameEventsListener.onTaskUpdate(player, questId, taskId, questData);
        });

        return hasSetState.get();
    }

    @Override
    public boolean isQuestCompleted(Player player, ResourceLocation questId) {
        return QuestsManager.getPlayerQuestData(player, questId)
                .map(data -> data.getCompletionState() == QuestCompletionState.Completed)
                .orElse(false);
    }

    @Override
    public boolean isTaskCompleted(Player player, ResourceLocation questId, ResourceLocation taskId) {
        int taskIndex = QuestsManager.getQuest(questId)
                .map(quest -> quest.getTaskIndex(taskId))
                .orElse(-1);
        if(taskIndex < 0) return false;

        return QuestsManager.getPlayerQuestData(player, questId)
                .map(data -> data.getCompletionState() == QuestCompletionState.Completed
                    || taskIndex < data.getCurrentTaskIndex())
                .orElse(false);
    }

    @Override
    public String getQuestCompletionState(Player player, ResourceLocation questId) {
        return QuestsManager.getPlayerQuestData(player, questId)
                .map(PlayerQuestData::getCompletionState)
                .orElse(QuestCompletionState.None)
                .getStateString();
    }

    @Override
    public String getTaskCompletionState(Player player, ResourceLocation questId, ResourceLocation taskId) {
        int taskIndex = QuestsManager.getQuest(questId)
                .map(quest -> quest.getTaskIndex(taskId))
                .orElse(-1);
        if(taskIndex < 0) return "";

        return QuestsManager.getPlayerQuestData(player, questId).map(data -> {
            int current = data.getCurrentTaskIndex();
            if(data.getCompletionState() == QuestCompletionState.Completed || current > taskIndex)
                return QuestCompletionState.Completed;
            return current == taskIndex ? QuestCompletionState.Started : QuestCompletionState.None;
        }).orElse(QuestCompletionState.None).getStateString();
    }

    @Override
    public Optional<ResourceLocation> getCurrentTask(Player player, ResourceLocation questId) {
        return QuestsManager.getPlayerQuestData(player, questId)
                .flatMap(PlayerQuestData::getCurrentTask)
                .map(QuestTask::getTaskId);
    }

    @Override
    public float getQuestCompletion(Player player, ResourceLocation questId) {
        return QuestsManager.getPlayerProgression(player, questId);
    }
}

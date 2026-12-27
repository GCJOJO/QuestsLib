package io.github.gcjojo.questslib.client;

import io.github.gcjojo.questslib.client.gui.hud.QuestCompletedToast;
import io.github.gcjojo.questslib.client.gui.hud.QuestHud;
import io.github.gcjojo.questslib.quests.PlayerQuestData;
import io.github.gcjojo.questslib.quests.QuestsManager;
import io.github.gcjojo.questslib.quests.enums.QuestCompletionState;
import net.minecraft.client.Minecraft;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;

import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;

public final class ClientQuestData {
    private static final Map<ResourceLocation, PlayerQuestData> QUESTS = new TreeMap<>();

    private static @Nullable ResourceLocation trackedQuest = null;

    public static void receive(Map<ResourceLocation, CompoundTag> progression, boolean replaceAll) {
        if (replaceAll) QUESTS.clear();
        progression.forEach((questId, progressionNbt) -> {
            PlayerQuestData current = PlayerQuestData.deserialize(questId, progressionNbt);
            PlayerQuestData previous = QUESTS.put(questId, PlayerQuestData.deserialize(questId, progressionNbt));
            if (!replaceAll) notifyIfCompleted(previous, current);
        });

        refreshTrackedQuest();
        QuestHud.rebuild();
    }

    public static Map<ResourceLocation, PlayerQuestData> getQuestsByState(QuestCompletionState state) {
        Map<ResourceLocation, PlayerQuestData> result = new TreeMap<>();
        QUESTS.forEach((questId, questData) -> {
            if (questData.getCompletionState() == state)
                result.put(questId, questData);
        });
        return result;
    }

    public static void clear() {
        QUESTS.clear();
        trackedQuest = null;
        QuestHud.clear();
    }

    public static Optional<PlayerQuestData> getTrackedQuest() {
        return Optional.ofNullable(trackedQuest).map(QUESTS::get);
    }

    private static void refreshTrackedQuest() {
        Map<ResourceLocation, PlayerQuestData> started = getQuestsByState(QuestCompletionState.Started);
        if (trackedQuest != null && started.containsKey(trackedQuest)) return;

        trackedQuest = started.keySet().stream()
                .filter(questId -> QuestsManager.getQuest(questId).isPresent())
                .findFirst().orElse(null);
    }

    public static boolean isTracked(ResourceLocation questId) {
        return questId.equals(trackedQuest);
    }

    public static void track(ResourceLocation questId) {
        trackedQuest = questId;
        QuestHud.rebuild();
    }

    private static void notifyIfCompleted(PlayerQuestData previous, PlayerQuestData current) {
        if (current.getCompletionState() != QuestCompletionState.Completed) return;
        if (previous != null && previous.getCompletionState() == QuestCompletionState.Completed) return;

        QuestsManager.getQuest(current.getQuestId()).ifPresent(quest ->
                Minecraft.getInstance().getToasts().addToast(new QuestCompletedToast(quest.getQuestName())));
    }

    public static boolean isTaskDone(ResourceLocation questId, int taskIndex) {
        PlayerQuestData data = QUESTS.get(questId);
        return data != null && (data.getCompletionState() == QuestCompletionState.Completed
                || data.getCurrentTaskIndex() > taskIndex);
    }
}

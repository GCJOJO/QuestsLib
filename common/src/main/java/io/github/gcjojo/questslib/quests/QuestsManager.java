package io.github.gcjojo.questslib.quests;

import io.github.gcjojo.liblib.LibLib;
import io.github.gcjojo.questslib.QuestPlayerSaveData;
import io.github.gcjojo.questslib.QuestsLib;
import io.github.gcjojo.questslib.events.GameEventsListener;
import io.github.gcjojo.questslib.network.QuestSync;
import io.github.gcjojo.questslib.quests.enums.QuestCompletionState;
import lombok.Getter;
import lombok.Setter;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

public class QuestsManager {
    @Getter
    @Setter
    public static Map<ResourceLocation, Quest> quests = new HashMap<>();
    public static Map<Player, PlayerQuestDataMap> playersData = new HashMap<>();
    public static Map<Player, PlayerQuestTriggerDataMap> playerTriggersData = new HashMap<>();

    static ResourceLocation QUEST_PLAYER_SAVE_DATA = ResourceLocation.tryBuild(QuestsLib.MOD_ID, "quest_player_save_data");

    public static PlayerQuestDataMap loadPlayerData(Player player) {
        return LibLib.getPlayerDataManager().deserializePlayerData(player, QUEST_PLAYER_SAVE_DATA, QuestPlayerSaveData.class).getQuestData();
    }

    public static void savePlayerData(Player player) {
        if (!playersData.containsKey(player)) return; // loading failed, keep the previous save
        QuestPlayerSaveData questPlayerSaveData = new QuestPlayerSaveData();
        questPlayerSaveData.setQuestData(playersData.get(player));
        LibLib.getPlayerDataManager().serializePlayerData(player, questPlayerSaveData, QUEST_PLAYER_SAVE_DATA);
    }

    public static PlayerQuestDataMap getPlayerQuests(Player player) {
        if (!playersData.containsKey(player)) return new PlayerQuestDataMap();

        return playersData.get(player);
    }

    public static PlayerQuestDataMap getPlayerQuestsByState(Player player, QuestCompletionState state) {
        PlayerQuestDataMap quests = new PlayerQuestDataMap();
        getPlayerQuests(player).entrySet().stream()
                .filter(quest -> quest.getValue().getCompletionState() == state)
                .forEach(entry -> quests.put(entry.getKey(), entry.getValue()));
        return quests;
    }

    public static Optional<PlayerQuestData> getPlayerQuestData(Player player, ResourceLocation questId) {
        if (!playersData.containsKey(player))
            playersData.putIfAbsent(player, new PlayerQuestDataMap());

        PlayerQuestDataMap playerData = playersData.get(player);
        if (!playerData.containsKey(questId))
            playerData.putIfAbsent(questId, new PlayerQuestData(questId));

        return Optional.ofNullable(playerData.get(questId));
    }

    public static void startQuest(Player player, ResourceLocation questId) {
        getPlayerQuestData(player, questId).ifPresent(playerQuestData -> {
            playerQuestData.setCompletionState(QuestCompletionState.Started);
            QuestSync.sendQuest(player, playerQuestData);
        });
    }

    public static Optional<Quest> getQuest(ResourceLocation questId) {
        return Optional.ofNullable(quests.getOrDefault(questId, null));
    }

    public static Optional<QuestTask> getTask(ResourceLocation questId, ResourceLocation taskId) {
        Optional<Quest> quest = getQuest(questId);
        if (quest.isEmpty()) return Optional.empty();
        return quest.get().getTask(taskId);
    }

    public static float getPlayerProgression(Player player, ResourceLocation questId) {
        if (!playersData.containsKey(player)) return 0.0f;

        PlayerQuestDataMap dataMap = playersData.get(player);
        if (!dataMap.containsKey(questId)) return 0.0f;

        PlayerQuestData questData = dataMap.get(questId);
        var currentTaskData = questData.getCurrentTaskData();
        if(currentTaskData == null) return 0.0f;
        return currentTaskData.getProgression();
    }

    public static void reloadQuests(Map<ResourceLocation, Quest> newQuests) {
        Map<Player, CompoundTag> saved = new HashMap<>();
        playersData.forEach((player, data) -> {
            QuestPlayerSaveData save = new QuestPlayerSaveData();
            save.setQuestData(data);
            saved.put(player, save.serialize());
        });

        quests = newQuests;

        saved.forEach((player, nbt) -> {
            QuestPlayerSaveData save = new QuestPlayerSaveData();
            save.deserialize(nbt);
            playersData.put(player, save.getQuestData());
        });

        playersData.keySet().forEach(player -> {
            if (player instanceof ServerPlayer serverPlayer) {
                GameEventsListener.sendQuestsToPlayer(serverPlayer);
                QuestSync.sendAll(serverPlayer);
            }
        });
    }

    public static class PlayerQuestDataMap extends HashMap<ResourceLocation, PlayerQuestData> {
    }

    public static class PlayerQuestTriggerDataMap extends HashMap<ResourceLocation, QuestTask.QuestTaskData<? extends QuestTask>> {
    }
}

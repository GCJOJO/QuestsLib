package io.github.gcjojo.questslib.events;

import dev.architectury.event.EventResult;
import dev.architectury.event.events.common.BlockEvent;
import dev.architectury.event.events.common.EntityEvent;
import dev.architectury.event.events.common.PlayerEvent;
import dev.architectury.event.events.common.TickEvent;
import dev.architectury.networking.NetworkManager;
import dev.architectury.utils.value.IntValue;
import io.github.gcjojo.liblib.api.BlablaLibAPI;
import io.github.gcjojo.liblib.events.LibLibEvents;
import io.github.gcjojo.questslib.network.QuestSync;
import io.github.gcjojo.questslib.network.packets.SyncQuests;
import io.github.gcjojo.questslib.quests.*;
import io.github.gcjojo.questslib.quests.enums.LocationTaskType;
import io.github.gcjojo.questslib.quests.enums.QuestCompletionState;
import io.github.gcjojo.questslib.quests.enums.StatTaskType;
import io.github.gcjojo.questslib.quests.enums.TaskType;
import io.github.gcjojo.questslib.quests.tasks.CompositeTask;
import io.github.gcjojo.questslib.quests.tasks.DialogueTask;
import io.github.gcjojo.questslib.quests.tasks.LocationTask;
import io.github.gcjojo.questslib.quests.tasks.StatTask;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

import java.util.List;
import java.util.Map;

public class GameEventsListener {

    public static void onPlayerJoin(ServerPlayer player) {
        sendQuestsToPlayer(player);
        QuestsManager.playersData.put(player, QuestsManager.loadPlayerQuestData(player));
        QuestsManager.playerTriggersData.put(player, QuestsManager.loadPlayerTriggerData(player));
        QuestSync.sendAll(player);
    }

    public static void onPlayerLeave(ServerPlayer player) {
        QuestsManager.savePlayerData(player);
        QuestsManager.playersData.remove(player);
        QuestsManager.playerTriggersData.remove(player);
    }

    public static void onPlayerTick(Player player) {
        if(!(player instanceof ServerPlayer) || player.tickCount % 20 != 0) return;
        if(!QuestsManager.playersData.containsKey(player)) return;

        List.copyOf(QuestsManager.getQuests().values()).stream()
                .filter(Quest::isAutoStart)
                .filter(quest -> QuestsManager.getPlayerQuestData(player, quest.getQuestId())
                        .map(data -> data.getCompletionState() == QuestCompletionState.None).orElse(true))
                .filter(quest -> QuestsManager.isAvailable(player, quest.getQuestId()))
                .forEach(quest -> QuestsManager.startQuest(player, quest.getQuestId()));
    }

    public static void initEvent() {
        PlayerEvent.PLAYER_JOIN.register(GameEventsListener::onPlayerJoin);
        PlayerEvent.PLAYER_QUIT.register(GameEventsListener::onPlayerLeave);

        TickEvent.PLAYER_POST.register(GameEventsListener::onPlayerTick);

        LibLibEvents.PLAYER_INVENTORY_CHANGED.register(GameEventsListener::onPlayerInventoryChanged);
        PlayerEvent.CRAFT_ITEM.register(GameEventsListener::onPlayerCraftItem);
        BlockEvent.BREAK.register(GameEventsListener::onPlayerBreakBlock);
        BlockEvent.PLACE.register(GameEventsListener::onEntityPlaceBlock);

        EntityEvent.LIVING_DEATH.register(GameEventsListener::onEntityDie);

        LibLibEvents.PLAYER_ENTERED_BIOME.register(GameEventsListener::onPlayerEnteredBiome);
        LibLibEvents.PLAYER_ENTERED_STRUCTURE.register(GameEventsListener::onPlayerEnteredStructure);

        BlablaLibAPI.DIALOGUE_COMPLETED.register(GameEventsListener::onPlayerCompletedDialogue);
    }

    public static void sendQuestsToPlayer(ServerPlayer player) {
        NetworkManager.sendToPlayer(player, new SyncQuests(QuestsManager.getQuests().values().stream().toList()));
    }

    private static void dispatch(Player player, TaskUpdateCheck check, TaskUpdate update) {
        if (!(player instanceof ServerPlayer)) return;
        var quests = QuestsManager.playersData.get(player);
        if (quests == null) return;

        List.copyOf(quests.values()).forEach(data -> updateTask(player, data, check, update));
        updateTriggers(player, check, update);
    }

    private static void updateTriggers(Player player, TaskUpdateCheck check, TaskUpdate update) {
        var progress = QuestsManager.playerTriggersData.get(player);
        if (progress == null) return;

        List.copyOf(QuestsManager.getTriggers().values()).forEach(trigger -> {
            ResourceLocation questId = trigger.getQuestId();
            if (QuestsManager.getQuest(questId).isEmpty()) return;

            PlayerQuestData quest = QuestsManager.getPlayerQuests(player).get(questId);
            if (quest != null && quest.getCompletionState() != QuestCompletionState.None) return;

            if(!QuestsManager.isAvailable(player, questId)) return;

            PlayerTriggerData data = progress.computeIfAbsent(trigger.getTriggerId(), id -> new PlayerTriggerData(trigger));
            if (!data.isResolved()) return;

            updateTaskData(player, trigger.getTriggerTask(), data.getTriggerData(), check, update);
            if (!data.getTriggerData().checkProgression()) return;

            progress.remove(trigger.getTriggerId());
            QuestsManager.startQuest(player, questId);
        });
    }

    public static void onStat(Player player, ResourceLocation targetId, int amount, StatTaskType type) {
        dispatch(player,
                task -> checkStatTask(task, targetId, type),
                data -> ((StatTask.StatTaskData) data).addAmount(amount));
    }

    public static void onLocation(ServerPlayer player, ResourceLocation locationId, LocationTaskType type) {
        dispatch(player,
                task -> checkLocationTask(task, locationId, type, player.serverLevel()),
                data -> ((LocationTask.LocationTaskData) data).setHasVisitedLocation(true));
    }

    public static void updateTask(Player player, PlayerQuestData questData, TaskUpdateCheck updateCheck, TaskUpdate update) {
        if (questData.getCompletionState() == QuestCompletionState.None || questData.getCompletionState() == QuestCompletionState.Completed)
            return;

        ResourceLocation questId = questData.getQuestId();
        Quest quest = QuestsManager.getQuest(questId).orElse(null);
        if (quest == null) return;

        QuestTask task = questData.getCurrentTask().orElse(null);
        if (task == null) return;

        QuestTask.QuestTaskData<? extends QuestTask> taskData = questData.getCurrentTaskData();
        CompoundTag before = taskData.serialize();
        updateTaskData(player, task, taskData, updateCheck, update);
        if (before.equals(taskData.serialize()) && !questData.checkTaskProgression()) return;

        onTaskUpdate(player, questId, task.getTaskId(), questData);
    }

    public static void updateTaskData(Player player, QuestTask task,QuestTask.QuestTaskData<? extends QuestTask> data,
                                      TaskUpdateCheck check, TaskUpdate update) {
        if(check.canUpdateTask(task)) {
            update.updateTask(data);
            return;
        }
        if(!(task instanceof CompositeTask composite)) return;

        var compositeData = (CompositeTask.CompositeTaskData<? extends CompositeTask>) data;
        composite.getSubtasks().keySet().forEach(subtask ->
                compositeData.getSubtaskData(subtask.getTaskId()).ifPresent(subData -> {
                    if(subData.checkProgression()) return;
                    updateTaskData(player, subtask, subData, check, update);
                    if(subData.checkProgression()) subtask.rewardPlayer(player);
                })
        );
    }

    public static void onTaskUpdate(Player player, ResourceLocation questId, ResourceLocation taskId, PlayerQuestData questData) {
        QuestsEvents.TASK_PROGRESSION.invoker().taskProgression(player, questId, taskId);

        if (questData.checkTaskProgression()) {
            QuestSync.sendQuest(player, questData);
            QuestsEvents.TASK_COMPLETED.invoker().taskCompleted(player, questId, taskId);
            QuestsManager.getTask(questId, taskId).ifPresent(task -> task.rewardPlayer(player));

            questData.nextTask();
            if (questData.getCompletionState() == QuestCompletionState.Completed) {
                QuestsEvents.QUEST_COMPLETED.invoker().questCompleted(player, questId);
                QuestsManager.getQuest(questId).ifPresent(quest -> quest.rewardPlayer(player));
            }
        }

        QuestSync.sendQuest(player, questData);
    }

    public static void onDialogue(ServerPlayer player, ResourceLocation dialogueId) {
        dispatch(player,
                task -> checkDialogueTask(task, dialogueId),
                data -> ((DialogueTask.DialogueTaskData) data).setHasReadDialogue(true));
    }

    public static void onPlayerInventoryChanged(Player player, Map<ResourceLocation, Integer> inventoryDifference) {
        inventoryDifference.forEach((item, amount) -> onStat(player, item, amount, StatTaskType.Item));
    }

    public static void onPlayerCraftItem(Player player, ItemStack stack, Container inventory) {
        ResourceLocation itemId = BuiltInRegistries.ITEM.getKey(stack.getItem());
        int stackAmount = stack.getCount();
        onStat(player, itemId, stackAmount, StatTaskType.Craft);
    }

    public static EventResult onPlayerBreakBlock(Level level, BlockPos pos, BlockState state, ServerPlayer player, IntValue xp) {
        ResourceLocation blockId = BuiltInRegistries.BLOCK.getKey(state.getBlock());
        onStat(player, blockId, 1, StatTaskType.BrokenBlocks);

        return EventResult.pass();
    }

    public static EventResult onEntityPlaceBlock(Level level, BlockPos pos, BlockState state, Entity placer) {
        if (!(placer instanceof Player player)) return EventResult.pass();

        ResourceLocation blockId = BuiltInRegistries.BLOCK.getKey(state.getBlock());
        onStat(player, blockId, 1, StatTaskType.PlacedBlocks);

        return EventResult.pass();
    }

    public static EventResult onEntityDie(LivingEntity entity, DamageSource source) {
        Entity sourceEntity = source.getEntity();
        if (!(sourceEntity instanceof Player player)) return EventResult.pass();

        if (!QuestsManager.playersData.containsKey(player)) return EventResult.pass();

        ResourceLocation entityId = BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType());
        onStat(player, entityId, 1, StatTaskType.KilledMobs);

        return EventResult.pass();
    }

    public static void onPlayerEnteredBiome(ServerPlayer player, ResourceLocation biomeId) {
        onLocation(player, biomeId, LocationTaskType.Biome);
    }

    public static void onPlayerEnteredStructure(ServerPlayer player, ResourceLocation structureId) {
        onLocation(player, structureId, LocationTaskType.Structure);
    }

    public static void onPlayerCompletedDialogue(ServerPlayer player, ResourceLocation dialogueId) {
        onDialogue(player, dialogueId);
    }

    public interface TaskUpdateCheck {
        boolean canUpdateTask(QuestTask task);
    }

    public interface TaskUpdate {
        void updateTask(QuestTask.QuestTaskData<? extends QuestTask> questData);
    }

    public static boolean checkStatTask(QuestTask task, ResourceLocation targetId, StatTaskType type) {
        if (task.getTaskType() != TaskType.Stat) return false;
        StatTask statTask = (StatTask) task;
        return statTask.getStatType() == type && statTask.targetMatches(targetId);
    }

    public static boolean checkLocationTask(QuestTask task, ResourceLocation locationId, LocationTaskType type, ServerLevel level) {
        if (task.getTaskType() != TaskType.Location) return false;
        LocationTask locationTask = (LocationTask) task;
        return locationTask.getLocationTaskType() == type && locationTask.locationMatch(level, locationId);
    }

    public static boolean checkDialogueTask(QuestTask task, ResourceLocation dialogueId) {
        if (task.getTaskType() != TaskType.CompleteDialogue) return false;
        DialogueTask dialogueTask = (DialogueTask) task;
        return dialogueTask.getDialogueId().equals(dialogueId);
    }
}

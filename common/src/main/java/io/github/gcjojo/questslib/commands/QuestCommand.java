package io.github.gcjojo.questslib.commands;


import com.mojang.brigadier.exceptions.CommandSyntaxException;
import dev.architectury.networking.NetworkManager;
import io.github.gcjojo.liblib.commands.Commands.GameMasterOnly;
import io.github.gcjojo.questslib.network.QuestSync;
import io.github.gcjojo.questslib.network.packets.OpenQuestsScreen;
import io.github.gcjojo.questslib.quests.PlayerQuestData;
import io.github.gcjojo.questslib.quests.QuestsManager;
import io.github.gcjojo.questslib.quests.enums.QuestCompletionState;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import org.incendo.cloud.annotations.Argument;
import org.incendo.cloud.annotations.Command;
import org.incendo.cloud.annotations.suggestion.Suggestions;
import org.incendo.cloud.context.CommandContext;
import org.incendo.cloud.context.CommandInput;
import org.incendo.cloud.minecraft.modded.data.SinglePlayerSelector;

import java.util.List;

public class QuestCommand {
    @Command("quests")
    public void openQuestsScreen(CommandSourceStack source) throws CommandSyntaxException {
        ServerPlayer player = source.getPlayerOrException();

        NetworkManager.sendToPlayer(player, new OpenQuestsScreen());
    }

    @Command("quests progression all [player]")
    public void seePlayerProgression(CommandSourceStack source,
                                     @Argument("player") SinglePlayerSelector targetPlayer) throws CommandSyntaxException {
        ServerPlayer player = targetPlayer == null ? source.getPlayerOrException() : targetPlayer.single();

        if (!source.hasPermission(2) && source.getPlayer() != player) {
            source.sendFailure(Component.translatable("commands.questslib.self_only").withStyle(ChatFormatting.RED));
            return;
        }

        QuestsManager.PlayerQuestDataMap quests = QuestsManager.getPlayerQuestsByState(player, QuestCompletionState.Started);
        quests.putAll(QuestsManager.getPlayerQuestsByState(player, QuestCompletionState.Completed));

        quests.forEach((questId, playerQuestData) -> {
            sendQuestInformation(source, questId, playerQuestData);
        });
    }

    @Command("quests progression <quest> [player]")
    public void SeeQuestProgression(CommandSourceStack source,
                                    @Argument(value = "quest", suggestions = "quests") ResourceLocation questId,
                                    @Argument("player") SinglePlayerSelector targetPlayer) throws CommandSyntaxException {
        ServerPlayer player = targetPlayer == null ? source.getPlayerOrException() : targetPlayer.single();

        if (!source.hasPermission(2) && source.getPlayer() != player) {
            source.sendFailure(Component.translatable("commands.questslib.no_premission").withStyle(ChatFormatting.RED));
            return;
        }

        if (QuestsManager.getQuest(questId).isEmpty()) {
            source.sendFailure(Component.translatable("commands.questslib.quest_not_found", questId.toString()));
            return;
        }

        QuestsManager.getPlayerQuestData(player, questId).ifPresentOrElse(questData -> {
            sendQuestInformation(source, questId, questData);
        }, () -> source.sendFailure(Component.translatable("commands.questslib.quest_not_started", questId.toString()).withStyle(ChatFormatting.RED)));
    }

    @Command("quests set <quest> state <state> [player]")
    @GameMasterOnly
    public void SetQuestState(CommandSourceStack source,
                              @Argument(value = "quest", suggestions = "quests") ResourceLocation questId,
                              @Argument("state") QuestCompletionState state,
                              @Argument("player") SinglePlayerSelector targetPlayer) throws CommandSyntaxException {
        ServerPlayer player = targetPlayer == null ? source.getPlayerOrException() : targetPlayer.single();

        if (QuestsManager.getQuest(questId).isEmpty()) {
            source.sendFailure(Component.translatable("commands.questslib.quest_not_found", questId.toString()));
            return;
        }

        QuestsManager.getOrCreatePlayerQuestData(player, questId).ifPresentOrElse(questData -> {
            questData.setCompletionState(state);
            QuestSync.sendAll(player);
            source.sendSuccess(() -> Component.translatable("commands.questslib.quest_state_set", questId.toString(), state.getStateString()).withStyle(ChatFormatting.GREEN), true);
        }, () ->
            source.sendFailure(Component.translatable("commands.questslib.quest_not_found", questId.toString()).withStyle(ChatFormatting.RED))
        );
    }

    @Command("quests set <quest> <task> [player]")
    @GameMasterOnly
    public void SetCurrentTask(CommandSourceStack source,
                              @Argument(value = "quest", suggestions = "quests") ResourceLocation questId,
                              @Argument(value = "task", suggestions = "tasks") ResourceLocation taskId,
                              @Argument("player") SinglePlayerSelector targetPlayer) throws CommandSyntaxException {
        ServerPlayer player = targetPlayer == null ? source.getPlayerOrException() : targetPlayer.single();

        if (QuestsManager.getQuest(questId).isEmpty()) {
            source.sendFailure(Component.translatable("commands.questslib.quest_not_found", questId.toString()));
            return;
        }

        QuestsManager.getOrCreatePlayerQuestData(player, questId).ifPresentOrElse(questData -> {
                if (QuestsManager.getQuest(questId).get().getTaskIndex(taskId) < 0) {
                    source.sendFailure(Component.translatable("commands.questslib.task_not_found", taskId.toString(), questId.toString()));
                    return;
                }

                questData.setCompletionState(QuestCompletionState.Started);
                questData.setCurrentTask(taskId);
                QuestSync.sendAll(player);
                source.sendSuccess(() -> Component.translatable("commands.questslib.task_set", questId.toString(), taskId.toString()).withStyle(ChatFormatting.GREEN), true);
            }, () ->
                source.sendFailure(Component.translatable("commands.questslib.quest_not_found", questId.toString()).withStyle(ChatFormatting.RED))
        );
    }

    @Command("quests reset [player]")
    @GameMasterOnly
    public void resetQuestData(CommandSourceStack source,
                               @Argument("player") SinglePlayerSelector targetPlayer) throws CommandSyntaxException {
        ServerPlayer player = targetPlayer == null ? source.getPlayerOrException() : targetPlayer.single();

        QuestsManager.getPlayerQuests(player).clear();
        QuestSync.sendAll(player);
        source.sendSuccess(() -> Component.translatable("commands.questslib.reset_successful"), true);
    }

    @Suggestions("quests")
    public List<String> suggestQuests(CommandContext<CommandSourceStack> context, CommandInput input) {
        return QuestsManager.getQuests().keySet().stream().map(ResourceLocation::toString).toList();
    }

    @Suggestions("tasks")
    public List<String> suggestTasks(CommandContext<CommandSourceStack> context, CommandInput input) {
        ResourceLocation questId = context.get("quest");
        return QuestsManager.getQuest(questId)
                .map(quest -> quest.getTasks().stream().map(task -> task.getTaskId().toString()).toList())
                .orElse(List.of());
    }

    public static void sendQuestInformation(CommandSourceStack source, ResourceLocation questId, PlayerQuestData playerQuestData) {
        QuestsManager.getQuest(questId).ifPresent(quest -> {
            ChatFormatting questColor = ChatFormatting.GOLD;
            if (playerQuestData.getCompletionState() == QuestCompletionState.Completed)
                questColor = ChatFormatting.GREEN;

            source.sendSystemMessage(Component.literal(quest.getQuestName().getString()).withStyle(questColor));
            int currentTaskNumber = playerQuestData.getCurrentTaskIndex();
            for (int taskNumber = 0; taskNumber <= quest.getTaskAmount(); taskNumber++) {
                final int finalTaskNumber = taskNumber;
                quest.getTask(taskNumber).ifPresent(task -> {
                    ChatFormatting messageColor = ChatFormatting.GREEN;
                    char frontCharacter = '✓';
                    if (playerQuestData.getCompletionState() != QuestCompletionState.Completed) {
                        if (finalTaskNumber == currentTaskNumber) {
                            messageColor = ChatFormatting.GOLD;
                            frontCharacter = '>';
                        } else if (finalTaskNumber > currentTaskNumber) {
                            messageColor = ChatFormatting.DARK_GRAY;
                            frontCharacter = '✕';
                        }
                    }
                    source.sendSystemMessage(Component.literal(String.format("%s   %s", frontCharacter, task.getTaskName().getString())).withStyle(messageColor));
                });
            }
        });
    }
}

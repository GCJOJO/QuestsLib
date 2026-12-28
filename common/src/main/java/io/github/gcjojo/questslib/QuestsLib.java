package io.github.gcjojo.questslib;

import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.logging.LogUtils;
import dev.architectury.registry.ReloadListenerRegistry;
import io.github.gcjojo.liblib.LibLib;
import io.github.gcjojo.liblib.api.QuestsLibAPI;
import io.github.gcjojo.liblib.commands.Commands;
import io.github.gcjojo.liblib.factory.PlayerDataRegistry;
import io.github.gcjojo.questslib.api.QuestsLibAPIImpl;
import io.github.gcjojo.questslib.commands.EditorCommand;
import io.github.gcjojo.questslib.commands.QuestCommand;
import io.github.gcjojo.questslib.events.GameEventsListener;
import io.github.gcjojo.questslib.events.QuestsEvents;
import io.github.gcjojo.questslib.network.QuestsNetwork;
import io.github.gcjojo.questslib.quests.conditions.QuestConditions;
import io.github.gcjojo.questslib.quests.serialization.QuestLoader;
import io.github.gcjojo.questslib.quests.serialization.QuestPlayerSaveData;
import io.github.gcjojo.questslib.quests.serialization.QuestTriggerLoader;
import io.leangen.geantyref.TypeToken;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.arguments.ResourceLocationArgument;
import net.minecraft.network.chat.ComponentUtils;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.PackType;
import org.incendo.cloud.CommandManager;
import org.incendo.cloud.annotations.AnnotationParser;
import org.incendo.cloud.brigadier.BrigadierManagerHolder;
import org.incendo.cloud.brigadier.parser.WrappedBrigadierParser;
import org.incendo.cloud.exception.CommandExecutionException;
import org.incendo.cloud.exception.handling.ExceptionHandler;
import org.incendo.cloud.permission.PredicatePermission;
import org.slf4j.Logger;

import java.util.Arrays;

public final class QuestsLib {
    public static final String MOD_ID = "questslib";
    private static final Logger LOGGER = LogUtils.getLogger();

    public static void printException(String message, Throwable e) {
        QuestsLib.getLogger().error(message, e);
        Arrays.stream(e.getStackTrace()).forEach(stackTraceElement -> QuestsLib.getLogger().error(stackTraceElement.toString()));
    }

    // Stolen from NeoForge
    public static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(MOD_ID, path);
    }

    public static void init() {
        GameEventsListener.initEvent();
        PlayerDataRegistry.register(QuestPlayerSaveData.class, QuestPlayerSaveData::new);

        QuestLoader.registerDefaultTaskClasses();
        QuestLoader.registerDefaultRewards();
        QuestConditions.registerDefaults();

        LibLib.setQuestsLibAPI(new QuestsLibAPIImpl());

        QuestsEvents.QUEST_COMPLETED.register((player, questId) ->
                QuestsLibAPI.QUEST_COMPLETED.invoker().onQuestCompleted(player, questId));

        QuestsEvents.TASK_COMPLETED.register((player, questId, taskId) ->
                QuestsLibAPI.TASK_COMPLETED.invoker().onTaskCompleted(player, questId, taskId));

        QuestsEvents.TASK_PROGRESSION.register((player, questId, taskId) -> {
            //float progression = QuestsManager.getPlayerProgression(player, questId);
            //player.sendSystemMessage(Component.literal(String.format("Progression on task %s is %.2f", taskId, progression)));
        });

        QuestsNetwork.registerPayloadTypes();

        ReloadListenerRegistry.register(PackType.SERVER_DATA, new QuestLoader(), QuestsLib.id("quests"));
        ReloadListenerRegistry.register(PackType.SERVER_DATA, new QuestTriggerLoader(), QuestsLib.id("quest_triggers"));
    }

    @SuppressWarnings("unchecked")
    public static void registerCommands(CommandManager<CommandSourceStack> commandManager) {
        AnnotationParser<CommandSourceStack> annotationParser = new AnnotationParser<>(commandManager, CommandSourceStack.class);
        annotationParser.registerBuilderModifier(Commands.GameMasterOnly.class, (annotation, builder) ->
                builder.permission(PredicatePermission.of(source -> source.hasPermission(2))));

        // Claude Slop
        commandManager.exceptionController()
                .registerHandler(CommandExecutionException.class,
                        ExceptionHandler.unwrappingHandler(CommandSyntaxException.class))
                .registerHandler(CommandSyntaxException.class, context ->
                        context.context().sender().sendFailure(
                                ComponentUtils.fromMessage(context.exception().getRawMessage())));
        ((BrigadierManagerHolder<CommandSourceStack, ?>) commandManager).brigadierManager().registerMapping(
                new TypeToken<WrappedBrigadierParser<CommandSourceStack, ?>>() {},
                builder -> builder.to(WrappedBrigadierParser::nativeArgumentType)
                        .suggestedBy((parser, cloudSuggestions) ->
                                parser.nativeArgumentType() instanceof ResourceLocationArgument ? cloudSuggestions : null));
        // End Claude Slop
        annotationParser.parse(new QuestCommand());
        annotationParser.parse(new EditorCommand());
    }

    public static Logger getLogger() {
        return LOGGER;
    }
}

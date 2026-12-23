package io.github.gcjojo.questslib.quests;

import com.google.gson.*;
import io.github.gcjojo.questslib.QuestsLib;
import io.github.gcjojo.questslib.quests.factory.QuestRewardFactory;
import io.github.gcjojo.questslib.quests.factory.QuestTaskDataRegistry;
import io.github.gcjojo.questslib.quests.rewards.*;
import io.github.gcjojo.questslib.quests.tasks.*;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;

import java.lang.reflect.InvocationTargetException;
import java.util.*;

public class QuestLoader extends SimpleJsonResourceReloadListener {

    private static final Map<ResourceLocation, Class<? extends QuestTask>> questTaskClasses = new HashMap<>();
    private static final Map<ResourceLocation, QuestRewardFactory<? extends QuestReward>> questRewardFactories = new HashMap<>();

    private static final Gson GSON = new GsonBuilder().create();

    public QuestLoader() {
        super(GSON, "quests");
    }

    public static void registerDefaultTaskClasses() {
        registerTaskClass(QuestsLib.id("stat"), StatTask.class);
        registerTaskClass(QuestsLib.id("location"), LocationTask.class);
        registerTaskClass(QuestsLib.id("any"), AnyTask.class);
        registerTaskClass(QuestsLib.id("all"), AllTask.class);
        registerTaskClass(QuestsLib.id("manual"), ManualTask.class);
        registerTaskClass(QuestsLib.id("dialogue"), DialogueTask.class);

        QuestTaskDataRegistry.register(StatTask.class, StatTask.StatTaskData::new);
        QuestTaskDataRegistry.register(LocationTask.class, LocationTask.LocationTaskData::new);
        QuestTaskDataRegistry.register(AnyTask.class, AnyTask.AnyTaskData::new);
        QuestTaskDataRegistry.register(AllTask.class, AllTask.AllTaskData::new);
        QuestTaskDataRegistry.register(ManualTask.class, ManualTask.ManualTaskData::new);
        QuestTaskDataRegistry.register(DialogueTask.class, DialogueTask.DialogueTaskData::new);
    }

    public static void registerDefaultRewards() {
        registerReward(QuestsLib.id("item"), ItemReward::new);
        registerReward(QuestsLib.id("experience"), ExperienceReward::new);
        registerReward(QuestsLib.id("loot_table"), LootTableReward::new);
        registerReward(QuestsLib.id("start_quest"), StartQuestReward::new);
    }

    public static <T extends QuestTask> void registerTaskClass(ResourceLocation taskName, Class<? extends QuestTask> taskClass) {
        questTaskClasses.putIfAbsent(taskName, taskClass);
    }

    public static <T extends QuestReward> void registerReward(ResourceLocation rewardId, QuestRewardFactory<? extends QuestReward> factory) {
        questRewardFactories.putIfAbsent(rewardId, factory);
    }

    public static Set<ResourceLocation> getTaskTypes() {
        return Set.copyOf(questTaskClasses.keySet());
    }

    public static Set<ResourceLocation> getRewardTypes() {
        return Set.copyOf(questRewardFactories.keySet());
    }

    public static Optional<Quest> loadQuest(JsonObject json) {
        ResourceLocation questId;
        if (!json.has("id") || (questId = ResourceLocation.tryParse(json.get("id").getAsString())) == null) {
            QuestsLib.getLogger().error("No id provided for quest !");
            return Optional.empty();
        }
        Component questName;
        if (json.has("name"))
            questName = Component.translatable(json.get("name").getAsString());
        else
            questName = Component.empty();

        Component questDescription;
        if (json.has("description"))
            questDescription = Component.translatable(json.get("description").getAsString());
        else
            questDescription = Component.empty();

        Optional<? extends QuestTask> trigger = Optional.empty();
        if (json.has("trigger")) {
            JsonObject triggerJson = json.getAsJsonObject("trigger");
            trigger = constructTask(triggerJson);
        }

        List<QuestTask> tasks = new ArrayList<>();

        if (json.has("tasks")) {
            json.get("tasks").getAsJsonArray().forEach(element -> {
                JsonObject obj = element.getAsJsonObject();
                constructTask(obj).ifPresent(tasks::add);
            });
        }

        List<QuestReward> rewards = new ArrayList<>();

        if (json.has("rewards")) {
            json.get("rewards").getAsJsonArray().forEach(rewardJson -> {
                JsonObject rewardData = rewardJson.getAsJsonObject();
                if (!rewardData.has("reward")) return;

                String rewardIdString = rewardData.get("reward").getAsString();
                ResourceLocation rewardId = ResourceLocation.tryParse(rewardIdString);
                constructReward(rewardId, rewardData).ifPresent(rewards::add);
            });
        }
        Quest quest = new Quest(questId, questName, questDescription, trigger, tasks, rewards);
        quest.source = json.deepCopy();
        return Optional.of(quest);
    }

    public static Optional<QuestTask> constructTask(JsonObject json) {
        String taskType;
        if (!json.has("task") || (taskType = json.get("task").getAsString()) == null) {
            QuestsLib.getLogger().error("No Task Type provided.");
            return Optional.empty();
        }

        ResourceLocation taskTypeId = ResourceLocation.tryParse(taskType);
        if (!questTaskClasses.containsKey(taskTypeId)) {
            QuestsLib.getLogger().error("Invalid Task Type {}.", taskType);
            return Optional.empty();
        }

        Class<? extends QuestTask> taskClass = questTaskClasses.get(taskTypeId);
        try {
            QuestTask task = taskClass.getConstructor(JsonObject.class).newInstance(json);
            if(task.getTaskId() == null)
            {
                QuestsLib.getLogger().error("Task {} has no valid id.", taskType);
                return Optional.empty();
            }
            return Optional.of(task);
        } catch (InstantiationException | IllegalAccessException | NoSuchMethodException |
                 InvocationTargetException e) {
            QuestsLib.printException(String.format("Unable to create task %s.", taskType), e);
            return Optional.empty();
        }
    }

    public static Optional<QuestReward> constructReward(ResourceLocation rewardId, JsonObject json) {
        if (!questRewardFactories.containsKey(rewardId)) return Optional.empty();
        return Optional.ofNullable(questRewardFactories.get(rewardId).create(json));
    }

    @Override
    protected void apply(Map<ResourceLocation, JsonElement> files, ResourceManager resourceManager, ProfilerFiller profiler) {
        Map<ResourceLocation, Quest> merged = new LinkedHashMap<>();

        files.entrySet().stream()
                .sorted(Map.Entry.comparingByKey())
                .forEach(entry -> {
                    try {
                        JsonArray json = (JsonArray) entry.getValue();
                        json.forEach(questJson -> loadQuest(questJson.getAsJsonObject()).ifPresent(quest -> {
                            Quest previous = merged.put(quest.questId, quest);
                            if (previous != null)
                                QuestsLib.getLogger().warn("WARNING IN FILE {} : Quest {} has already been defined.", entry.getKey(), quest.getQuestId());
                        }));
                    } catch (Exception e) {
                        QuestsLib.getLogger().error("Cannot load quest file {}\n{}", entry.getKey().toString(), e.toString());
                    }
                });

        QuestsManager.reloadQuests(merged);
    }
}

package io.github.gcjojo.questslib.quests.serialization;

import com.google.gson.*;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.JsonOps;
import com.mojang.serialization.MapCodec;
import io.github.gcjojo.questslib.QuestsLib;
import io.github.gcjojo.questslib.quests.Quest;
import io.github.gcjojo.questslib.quests.QuestTask;
import io.github.gcjojo.questslib.quests.QuestsManager;
import io.github.gcjojo.questslib.quests.factory.QuestTaskDataRegistry;
import io.github.gcjojo.questslib.quests.rewards.*;
import io.github.gcjojo.questslib.quests.tasks.*;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;

import java.util.*;

public class QuestLoader extends SimpleJsonResourceReloadListener {

    private static final Map<ResourceLocation, StreamCodec<RegistryFriendlyByteBuf, ? extends QuestTask>> taskStreamCodecs = new HashMap<>();
    private static final Map<ResourceLocation, MapCodec<? extends QuestTask>> taskCodecs = new HashMap<>();
    private static final Map<ResourceLocation, StreamCodec<RegistryFriendlyByteBuf, ? extends QuestReward>> rewardStreamCodecs = new HashMap<>();
    private static final Map<ResourceLocation, MapCodec<? extends QuestReward>> rewardCodecs = new HashMap<>();

    private static final Gson GSON = new GsonBuilder().create();

    public QuestLoader() {
        super(GSON, "quests");
    }

    public static void registerDefaultTaskClasses() {
        registerTask(StatTask.TYPE_ID, StatTask.CODEC, StatTask.STREAM_CODEC);
        registerTask(LocationTask.TYPE_ID, LocationTask.CODEC, LocationTask.STREAM_CODEC);
        registerTask(AnyTask.TYPE_ID, AnyTask.CODEC, AnyTask.STREAM_CODEC);
        registerTask(AllTask.TYPE_ID, AllTask.CODEC, AllTask.STREAM_CODEC);
        registerTask(ManualTask.TYPE_ID, ManualTask.CODEC, ManualTask.STREAM_CODEC);
        registerTask(DialogueTask.TYPE_ID, DialogueTask.CODEC, DialogueTask.STREAM_CODEC);

        QuestTaskDataRegistry.register(StatTask.class, StatTask.StatTaskData::new);
        QuestTaskDataRegistry.register(LocationTask.class, LocationTask.LocationTaskData::new);
        QuestTaskDataRegistry.register(AnyTask.class, AnyTask.AnyTaskData::new);
        QuestTaskDataRegistry.register(AllTask.class, AllTask.AllTaskData::new);
        QuestTaskDataRegistry.register(ManualTask.class, ManualTask.ManualTaskData::new);
        QuestTaskDataRegistry.register(DialogueTask.class, DialogueTask.DialogueTaskData::new);
    }

    public static void registerDefaultRewards() {
        registerReward(ItemReward.TYPE_ID, ItemReward.CODEC, ItemReward.STREAM_CODEC);
        registerReward(ExperienceReward.TYPE_ID, ExperienceReward.CODEC, ExperienceReward.STREAM_CODEC);
        registerReward(LootTableReward.TYPE_ID, LootTableReward.CODEC, LootTableReward.STREAM_CODEC);
        registerReward(StartQuestReward.TYPE_ID, StartQuestReward.CODEC, StartQuestReward.STREAM_CODEC);
    }

    public static <T extends QuestTask> void registerTask(ResourceLocation taskId,
                                                          MapCodec<T> codec,
                                                          StreamCodec<RegistryFriendlyByteBuf, T> streamCodec) {
        taskCodecs.putIfAbsent(taskId, codec);
        taskStreamCodecs.putIfAbsent(taskId, streamCodec);
    }

    public static <T extends QuestReward> void registerReward(ResourceLocation rewardId,
                                                              MapCodec<T> codec,
                                                              StreamCodec<RegistryFriendlyByteBuf, T> streamCodec) {
        rewardCodecs.putIfAbsent(rewardId, codec);
        rewardStreamCodecs.putIfAbsent(rewardId, streamCodec);
    }

    public static Set<ResourceLocation> getTaskTypes() {
        return Set.copyOf(taskCodecs.keySet());
    }

    public static Set<ResourceLocation> getRewardTypes() {
        return Set.copyOf(rewardCodecs.keySet());
    }

    public static DataResult<MapCodec<? extends QuestTask>> getTaskCodec(ResourceLocation taskId) {
        MapCodec<? extends QuestTask> codec = taskCodecs.get(taskId);
        return codec != null
                ? DataResult.success(codec)
                : DataResult.error(() -> "Unknown task type " + taskId);
    }

    public static DataResult<MapCodec<? extends QuestReward>> getRewardCodec(ResourceLocation rewardId) {
        MapCodec<? extends QuestReward> codec = rewardCodecs.get(rewardId);
        return codec != null
                ? DataResult.success(codec)
                : DataResult.error(() -> "Unknown reward type " + rewardId);
    }

    public static Optional<Quest> loadQuest(ResourceLocation file, JsonElement json) {
        DataResult<Quest> result = Quest.CODEC.codec().parse(JsonOps.INSTANCE, json);
        result.ifError(error -> {
            String questId = json instanceof JsonObject object && object.has("id") ? object.get("id").toString() : "without id";
            QuestsLib.getLogger().error("Cannot load quest {} in {} : {}", questId, file, error.message());
        });
        return result.result();
    }

    @Override
    protected void apply(Map<ResourceLocation, JsonElement> files, ResourceManager resourceManager, ProfilerFiller profiler) {
        Map<ResourceLocation, Quest> merged = new LinkedHashMap<>();

        files.entrySet().stream()
                .sorted(Map.Entry.comparingByKey())
                .forEach(entry -> {
                    try {
                        JsonArray json = (JsonArray) entry.getValue();
                        json.forEach(questJson -> loadQuest(entry.getKey(), questJson).ifPresent(quest -> {
                            Quest previous = merged.put(quest.getQuestId(), quest);
                            if (previous != null)
                                QuestsLib.getLogger().warn("WARNING IN FILE {} : Quest {} has already been defined.", entry.getKey(), quest.getQuestId());
                        }));
                    } catch (Exception e) {
                        QuestsLib.getLogger().error("Cannot load quest file {}\n{}", entry.getKey().toString(), e.toString());
                    }
                });
        warnUnreachableQuests(merged);
        QuestsManager.reloadQuests(merged);
    }

    public static void warnUnreachableQuests(Map<ResourceLocation, Quest> quests) {
        Set<ResourceLocation> reachable = new HashSet<>();
        boolean changed = true;
        while(changed) {
            changed = false;
            for(Quest quest : quests.values()){
                if(reachable.contains(quest.getQuestId())) continue;
                if(quest.getRequires().stream().allMatch(condition -> condition.canBeMet(reachable))) {
                    reachable.add(quest.getQuestId());
                    changed = true;
                }
            }
        }

        quests.keySet().stream()
                .filter(questId -> !reachable.contains(questId))
                .forEach(questId -> QuestsLib.getLogger().warn("Quest {} can never be unlocked, check its \"requires\"", questId));
    }

    public static StreamCodec<RegistryFriendlyByteBuf, ? extends QuestTask> getTaskStreamCodec(ResourceLocation taskId) {
        var streamCodec = taskStreamCodecs.get(taskId);
        if (streamCodec == null)
            throw new IllegalArgumentException("No stream codec registered for task : " + taskId);
        return streamCodec;
    }

    public static StreamCodec<RegistryFriendlyByteBuf, ? extends QuestReward> getRewardStreamCodec(ResourceLocation rewardId) {
        var streamCodec = rewardStreamCodecs.get(rewardId);
        if (streamCodec == null)
            throw new IllegalArgumentException("No stream codec registered for reward : " + rewardId);
        return streamCodec;
    }
}

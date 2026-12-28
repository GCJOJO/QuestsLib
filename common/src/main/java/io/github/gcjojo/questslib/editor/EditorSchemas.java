package io.github.gcjojo.questslib.editor;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import io.github.gcjojo.questslib.QuestsLib;
import io.github.gcjojo.questslib.quests.serialization.QuestLoader;
import net.minecraft.resources.ResourceLocation;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/**
 * What the quest editor knows about each task and reward type.
 * <p>
 * The names can be translation keys, translated in the lang files of the mod which registers them, or plain text.
 * <p>
 * Registering a schema is optional: a type registered in {@link QuestLoader} without one can still be edited as raw JSON.
 */
public final class EditorSchemas {
    private static final Map<ResourceLocation, Schema> TASKS = new ConcurrentHashMap<>();
    private static final Map<ResourceLocation, Schema> REWARDS = new ConcurrentHashMap<>();

    static {
        registerDefaults();
    }

    private EditorSchemas() {
    }

    /** The id, name, description and rewards fields shared by every task are added automatically. */
    public static void registerTask(ResourceLocation taskType, String label, EditorField... fields) {
        TASKS.put(taskType, new Schema(label, List.of(fields)));
    }

    public static void registerReward(ResourceLocation rewardType, String label, EditorField... fields) {
        REWARDS.put(rewardType, new Schema(label, List.of(fields)));
    }

    private static void registerDefaults() {
        Map<String, String> statTypes = new LinkedHashMap<>();
        statTypes.put("item", "questslib.editor.stat_type.item");
        statTypes.put("craft", "questslib.editor.stat_type.craft");
        statTypes.put("placed_blocks", "questslib.editor.stat_type.placed_blocks");
        statTypes.put("broken_blocks", "questslib.editor.stat_type.broken_blocks");
        statTypes.put("killed_mobs", "questslib.editor.stat_type.killed_mobs");

        registerTask(id("stat"), "questslib.editor.task.stat",
                EditorField.select("stat_type", "questslib.editor.field.stat_type", statTypes).required().defaultValue("item"),
                EditorField.registryBy("target", "questslib.editor.field.target", "stat_type",
                        Map.of("placed_blocks", GameDataset.BLOCKS, "broken_blocks", GameDataset.BLOCKS, "killed_mobs", GameDataset.ENTITIES),
                        GameDataset.ITEMS).required().allowTags().defaultValue("minecraft:dirt"),
                EditorField.number("amount", "questslib.editor.field.amount").range(1, null).defaultValue(1));

        Map<String, String> locationTypes = new LinkedHashMap<>();
        locationTypes.put("biome", "questslib.editor.location_type.biome");
        locationTypes.put("structure", "questslib.editor.location_type.structure");

        registerTask(id("location"), "questslib.editor.task.location",
                EditorField.select("location_type", "questslib.editor.field.location_type", locationTypes).required().defaultValue("biome"),
                EditorField.registryBy("location", "questslib.editor.field.location", "location_type",
                        Map.of("structure", GameDataset.STRUCTURES), GameDataset.BIOMES).required().allowTags().defaultValue("minecraft:jungle"));

        registerTask(id("any"), "questslib.editor.task.any", EditorField.taskList("subtasks", "questslib.editor.field.subtasks").required());
        registerTask(id("all"), "questslib.editor.task.all", EditorField.taskList("subtasks", "questslib.editor.field.subtasks").required());
        registerTask(id("manual"), "questslib.editor.task.manual");
        registerTask(id("dialogue"), "questslib.editor.task.dialogue", EditorField.text("dialogue", "questslib.editor.field.dialogue").required());

        registerReward(id("item"), "questslib.editor.reward.item",
                EditorField.registry("item", "questslib.editor.field.item", GameDataset.ITEMS).required().defaultValue("minecraft:diamond"),
                EditorField.number("amount", "questslib.editor.field.amount").required().range(1, 64).defaultValue(1));
        registerReward(id("experience"), "questslib.editor.reward.experience",
                EditorField.number("points", "questslib.editor.field.points").range(0, null),
                EditorField.number("levels", "questslib.editor.field.levels").range(0, null));
        registerReward(id("loot_table"), "questslib.editor.reward.loot_table",
                EditorField.registry("loot_table", "questslib.editor.field.loot_table", GameDataset.LOOT_TABLES).required().defaultValue("minecraft:chests/simple_dungeon"),
                EditorField.number("max_given_stacks", "questslib.editor.field.max_given_stacks").range(1, null));
        registerReward(id("start_quest"), "questslib.editor.reward.start_quest",
                EditorField.registry("quest", "questslib.editor.field.quest", GameDataset.QUESTS).required());
    }

    private static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(QuestsLib.MOD_ID, path);
    }

    /** Only the types which are really registered in the running game are listed. */
    static JsonObject toJson() {
        JsonObject json = new JsonObject();
        json.add("tasks", describe(QuestLoader.getTaskTypes(), TASKS, true));
        json.add("rewards", describe(QuestLoader.getRewardTypes(), REWARDS, false));
        return json;
    }

    private static JsonArray describe(Collection<ResourceLocation> types, Map<ResourceLocation, Schema> schemas, boolean isTask) {
        JsonArray result = new JsonArray();
        for (ResourceLocation type : new TreeSet<>(types)) {
            Schema schema = schemas.get(type);
            JsonObject json = new JsonObject();
            json.addProperty("typeId", type.toString());
            json.addProperty("label", schema == null ? type.toString() : schema.label());
            if (schema == null) json.addProperty("raw", true);

            JsonArray fields = new JsonArray();
            if (isTask) {
                fields.add(EditorField.text("id", "questslib.editor.field.id").required().toJson());
                fields.add(EditorField.translatable("name", "questslib.editor.field.name").toJson());
                fields.add(EditorField.translatable("description", "questslib.editor.field.description").multiline().toJson());
                fields.add(EditorField.bool("required", "questslib.editor.field.required").subtaskOnly().defaultValue(true).toJson());
            }
            if (schema != null) schema.fields().forEach(field -> fields.add(field.toJson()));
            if (isTask) fields.add(EditorField.rewardList("rewards", "questslib.editor.field.rewards").toJson());
            json.add("fields", fields);
            result.add(json);
        }
        return result;
    }

    /** @return every name used in the result of {@link #toJson} */
    static Set<String> labels(JsonElement json) {
        Set<String> labels = new TreeSet<>();
        if (json.isJsonArray()) json.getAsJsonArray().forEach(element -> labels.addAll(labels(element)));
        else if (json.isJsonObject()) json.getAsJsonObject().entrySet().forEach(entry -> {
            if (entry.getKey().equals("label")) labels.add(entry.getValue().getAsString());
            else labels.addAll(labels(entry.getValue()));
        });
        return labels;
    }

    private record Schema(String label, List<EditorField> fields) {
    }
}

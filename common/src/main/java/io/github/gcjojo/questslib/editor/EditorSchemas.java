package io.github.gcjojo.questslib.editor;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import io.github.gcjojo.questslib.QuestsLib;
import io.github.gcjojo.questslib.quests.QuestLoader;
import net.minecraft.resources.ResourceLocation;

import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeSet;
import java.util.concurrent.ConcurrentHashMap;

/**
 * What the quest editor knows about each task and reward type.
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
        statTypes.put("item", "Item");
        statTypes.put("craft", "Craft");
        statTypes.put("placed_blocks", "Placed Blocks");
        statTypes.put("broken_blocks", "Broken Blocks");
        statTypes.put("killed_mobs", "Killed Mobs");

        registerTask(id("stat"), "Stat Task",
                EditorField.select("stat_type", "Type", statTypes).required().defaultValue("item"),
                EditorField.registryBy("target", "Target", "stat_type",
                        Map.of("placed_blocks", GameDataset.BLOCKS, "broken_blocks", GameDataset.BLOCKS, "killed_mobs", GameDataset.ENTITIES),
                        GameDataset.ITEMS).required().defaultValue("minecraft:dirt"),
                EditorField.number("amount", "Amount").range(1, null).defaultValue(1));

        Map<String, String> locationTypes = new LinkedHashMap<>();
        locationTypes.put("biome", "Biome");
        locationTypes.put("structure", "Structure");

        registerTask(id("location"), "Location Task",
                EditorField.select("location_type", "Type", locationTypes).required().defaultValue("biome"),
                EditorField.registryBy("location", "Location", "location_type",
                        Map.of("structure", GameDataset.STRUCTURES), GameDataset.BIOMES).required().defaultValue("minecraft:jungle"));

        registerTask(id("any"), "Any of...", EditorField.taskList("subtasks", "Subtasks").required());
        registerTask(id("all"), "All of...", EditorField.taskList("subtasks", "Subtasks").required());
        registerTask(id("manual"), "Manual Task");
        registerTask(id("dialogue"), "Dialogue Task", EditorField.text("dialogue", "Dialogue").required());

        registerReward(id("item"), "Item",
                EditorField.registry("item", "Item", GameDataset.ITEMS).required().defaultValue("minecraft:diamond"),
                EditorField.number("amount", "Amount").required().range(1, 64).defaultValue(1));
        registerReward(id("experience"), "Experience",
                EditorField.number("points", "Points").range(0, null),
                EditorField.number("levels", "Levels").range(0, null));
        registerReward(id("loot_table"), "Loot Table",
                EditorField.registry("loot_table", "Loot Table", GameDataset.LOOT_TABLES).required().defaultValue("minecraft:chests/simple_dungeon"),
                EditorField.number("max_given_stacks", "Max Given Stacks").range(1, null));
        registerReward(id("start_quest"), "Start Quest",
                EditorField.registry("quest", "Quest", GameDataset.QUESTS).required());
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
                fields.add(EditorField.text("id", "Task ID").required().toJson());
                fields.add(EditorField.translatable("name", "Name").toJson());
                fields.add(EditorField.translatable("description", "Description").multiline().toJson());
                fields.add(EditorField.bool("required", "Required").subtaskOnly().defaultValue(true).toJson());
            }
            if (schema != null) schema.fields().forEach(field -> fields.add(field.toJson()));
            if (isTask) fields.add(EditorField.rewardList("rewards", "Task Rewards").toJson());
            json.add("fields", fields);
            result.add(json);
        }
        return result;
    }

    private record Schema(String label, List<EditorField> fields) {
    }
}

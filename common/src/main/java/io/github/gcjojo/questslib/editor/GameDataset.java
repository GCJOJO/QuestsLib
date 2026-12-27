package io.github.gcjojo.questslib.editor;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import io.github.gcjojo.questslib.quests.QuestsManager;
import net.minecraft.core.HolderSet;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.locale.Language;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;

import java.util.Collection;
import java.util.Map;
import java.util.TreeMap;
import java.util.function.Function;

/**
 * Lists everything the running game knows (vanilla, mods and datapacks), in the dataset format of the editor.
 * Must be used from the server thread.
 */
public final class GameDataset {
    public static final String ITEMS = "items";
    public static final String BLOCKS = "blocks";
    public static final String ENTITIES = "entities";
    public static final String BIOMES = "biomes";
    public static final String STRUCTURES = "structures";
    public static final String LOOT_TABLES = "loot_tables";
    public static final String QUESTS = "quests";

    private GameDataset() {
    }

    static JsonObject export(MinecraftServer server) {
        var access = server.registryAccess();
        ResourceLocation airItem = BuiltInRegistries.ITEM.getKey(Items.AIR);
        ResourceLocation airBlock = BuiltInRegistries.BLOCK.getKey(Blocks.AIR);

        JsonObject registries = new JsonObject();
        registries.add(ITEMS, list(BuiltInRegistries.ITEM.keySet().stream().filter(id -> !id.equals(airItem)).toList(),
                id -> BuiltInRegistries.ITEM.get(id).getDescriptionId()));
        registries.add(BLOCKS, list(BuiltInRegistries.BLOCK.keySet().stream().filter(id -> !id.equals(airBlock)).toList(),
                id -> BuiltInRegistries.BLOCK.get(id).getDescriptionId()));
        registries.add(ENTITIES, list(BuiltInRegistries.ENTITY_TYPE.keySet(),
                id -> BuiltInRegistries.ENTITY_TYPE.get(id).getDescriptionId()));
        registries.add(BIOMES, list(access.registryOrThrow(Registries.BIOME).keySet(), id -> id.toLanguageKey("biome")));
        registries.add(STRUCTURES, list(access.registryOrThrow(Registries.STRUCTURE).keySet(), id -> id.toLanguageKey("structure")));
        registries.add(LOOT_TABLES, list(server.reloadableRegistries().getKeys(Registries.LOOT_TABLE), id -> ""));
        registries.add(QUESTS, list(QuestsManager.getQuests().keySet(), id -> ""));

        JsonObject tags = new JsonObject();
        tags.add(ITEMS, tags(BuiltInRegistries.ITEM));
        tags.add(BLOCKS, tags(BuiltInRegistries.BLOCK));
        tags.add(ENTITIES, tags(BuiltInRegistries.ENTITY_TYPE));
        tags.add(BIOMES, tags(access.registryOrThrow(Registries.BIOME)));
        tags.add(STRUCTURES, tags(access.registryOrThrow(Registries.STRUCTURE)));

        JsonObject dataset = new JsonObject();
        dataset.addProperty("id", "game");
        dataset.addProperty("name", "Minecraft " + server.getServerVersion());
        dataset.addProperty("version", server.getServerVersion());
        dataset.add("registries", registries);
        dataset.add("tags", tags);
        return dataset;
    }

    /** Replaces the names by those known by this game, in the language of the player. */
    public static void localize(JsonObject dataset) {
        Map<String, Function<ResourceLocation, String>> keys = Map.of(
                ITEMS, id -> BuiltInRegistries.ITEM.getOptional(id).map(Item::getDescriptionId).orElse(""),
                BLOCKS, id -> BuiltInRegistries.BLOCK.getOptional(id).map(Block::getDescriptionId).orElse(""),
                ENTITIES, id -> BuiltInRegistries.ENTITY_TYPE.getOptional(id).map(EntityType::getDescriptionId).orElse(""),
                BIOMES, id -> id.toLanguageKey("biome"),
                STRUCTURES, id -> id.toLanguageKey("structure"));
        Language language = Language.getInstance();
        JsonObject registries = dataset.getAsJsonObject("registries");
        keys.forEach((registry, translationKey) -> registries.getAsJsonArray(registry).forEach(element -> {
            JsonObject entry = element.getAsJsonObject();
            String key = translationKey.apply(ResourceLocation.parse(entry.get("id").getAsString()));
            if (language.has(key)) entry.addProperty("name", language.getOrDefault(key));
        }));
    }

    /** Tag id (without #) -> ids of everything in it, nested tags included. */
    private static <T> JsonObject tags(Registry<T> registry) {
        Map<ResourceLocation, HolderSet.Named<T>> sorted = new TreeMap<>();
        registry.getTags().forEach(tag -> sorted.put(tag.getFirst().location(), tag.getSecond()));

        JsonObject result = new JsonObject();
        sorted.forEach((id, holders) -> {
            JsonArray values = new JsonArray();
            holders.forEach(holder -> holder.unwrapKey().ifPresent(key -> values.add(key.location().toString())));
            result.add(id.toString(), values);
        });
        return result;
    }

    private static JsonArray list(Collection<ResourceLocation> ids, Function<ResourceLocation, String> translationKey) {
        Language language = Language.getInstance();
        JsonArray array = new JsonArray();
        ids.stream().sorted().forEach(id -> {
            String key = translationKey.apply(id);
            JsonObject entry = new JsonObject();
            entry.addProperty("id", id.toString());
            entry.addProperty("name", language.has(key) ? language.getOrDefault(key) : id.getPath().replace('_', ' '));
            entry.addProperty("namespace", id.getNamespace());
            array.add(entry);
        });
        return array;
    }
}

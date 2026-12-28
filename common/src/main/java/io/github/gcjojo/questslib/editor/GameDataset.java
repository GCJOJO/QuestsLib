package io.github.gcjojo.questslib.editor;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import io.github.gcjojo.questslib.quests.QuestsManager;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.advancements.DisplayInfo;
import net.minecraft.core.HolderSet;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;

import java.util.Collection;
import java.util.Comparator;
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
    public static final String ADVANCEMENTS = "advancements";
    /** Loot conditions kept in their own file, in data/namespace/predicate */
    public static final String PREDICATES = "predicates";
    public static final String DIMENSIONS = "dimensions";
    public static final String RECIPES = "recipes";

    /** Only used by the predicates. Their name in the editor -> the registry and the start of their translation keys, if they have some */
    private static final Map<String, Source> PREDICATE_SOURCES = Map.ofEntries(
            Map.entry("effects", new Source(Registries.MOB_EFFECT, "effect")),
            Map.entry("enchantments", new Source(Registries.ENCHANTMENT, "enchantment")),
            Map.entry("fluids", new Source(Registries.FLUID, "block")),
            Map.entry("damage_types", new Source(Registries.DAMAGE_TYPE, "")),
            Map.entry("potions", new Source(Registries.POTION, "")),
            Map.entry("attributes", new Source(Registries.ATTRIBUTE, "")),
            Map.entry("trim_materials", new Source(Registries.TRIM_MATERIAL, "trim_material")),
            Map.entry("trim_patterns", new Source(Registries.TRIM_PATTERN, "trim_pattern")),
            Map.entry("jukebox_songs", new Source(Registries.JUKEBOX_SONG, "jukebox_song")),
            Map.entry("custom_stats", new Source(Registries.CUSTOM_STAT, "stat")),
            Map.entry("cat_variants", new Source(Registries.CAT_VARIANT, "")),
            Map.entry("frog_variants", new Source(Registries.FROG_VARIANT, "")),
            Map.entry("wolf_variants", new Source(Registries.WOLF_VARIANT, "")),
            Map.entry("painting_variants", new Source(Registries.PAINTING_VARIANT, "")));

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
        registries.add(LOOT_TABLES, list(server.reloadableRegistries().getKeys(Registries.LOOT_TABLE)));
        registries.add(QUESTS, list(QuestsManager.getQuests().keySet()));
        registries.add(ADVANCEMENTS, advancements(server));
        registries.add(PREDICATES, list(server.reloadableRegistries().getKeys(Registries.PREDICATE)));
        registries.add(DIMENSIONS, list(server.levelKeys().stream().map(ResourceKey::location).toList()));
        registries.add(RECIPES, list(server.getRecipeManager().getRecipeIds().toList()));

        JsonObject tags = new JsonObject();
        tags.add(ITEMS, tags(BuiltInRegistries.ITEM));
        tags.add(BLOCKS, tags(BuiltInRegistries.BLOCK));
        tags.add(ENTITIES, tags(BuiltInRegistries.ENTITY_TYPE));
        tags.add(BIOMES, tags(access.registryOrThrow(Registries.BIOME)));
        tags.add(STRUCTURES, tags(access.registryOrThrow(Registries.STRUCTURE)));

        PREDICATE_SOURCES.forEach((name, source) -> {
            Registry<?> registry = access.registryOrThrow(source.registry());
            registries.add(name, list(registry.keySet(), id -> source.translationKey(registry, id)));
            JsonObject registryTags = tags(registry);
            if (!registryTags.isEmpty()) tags.add(name, registryTags);
        });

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
        Language language = Language.getInstance();
        dataset.getAsJsonObject("registries").entrySet().forEach(registry -> registry.getValue().getAsJsonArray().forEach(element -> {
            JsonObject entry = element.getAsJsonObject();
            JsonElement key = entry.remove("nameKey");
            if (key != null && language.has(key.getAsString())) entry.addProperty("name", language.getOrDefault(key.getAsString()));
        }));
    }

    /** Without those which only unlock recipes: there are thousands of them. */
    private static JsonArray advancements(MinecraftServer server) {
        JsonArray array = new JsonArray();
        server.getAdvancements().getAllAdvancements().stream()
                .filter(advancement -> !advancement.id().getPath().startsWith("recipes/"))
                .sorted(Comparator.comparing(AdvancementHolder::id))
                .forEach(advancement -> {
                    DisplayInfo display = advancement.value().display().orElse(null);
                    String key = display != null && display.getTitle().getContents() instanceof TranslatableContents title ? title.getKey() : "";
                    JsonObject entry = entry(advancement.id(), key);
                    if (display != null) {
                        entry.addProperty("name", display.getTitle().getString());
                        entry.addProperty("icon", BuiltInRegistries.ITEM.getKey(display.getIcon().getItem()).toString());
                    }
                    array.add(entry);
                });
        return array;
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

    private static JsonArray list(Collection<ResourceLocation> ids) {
        return list(ids, id -> "");
    }

    private static JsonArray list(Collection<ResourceLocation> ids, Function<ResourceLocation, String> translationKey) {
        JsonArray array = new JsonArray();
        ids.stream().sorted().forEach(id -> array.add(entry(id, translationKey.apply(id))));
        return array;
    }

    /** The key is kept for {@link #localize}, because a server doesn't know the language of the player. */
    private static JsonObject entry(ResourceLocation id, String translationKey) {
        Language language = Language.getInstance();
        JsonObject entry = new JsonObject();
        entry.addProperty("id", id.toString());
        entry.addProperty("name", language.has(translationKey) ? language.getOrDefault(translationKey) : id.getPath().replace('_', ' '));
        if (!translationKey.isEmpty()) entry.addProperty("nameKey", translationKey);
        entry.addProperty("namespace", id.getNamespace());
        return entry;
    }

    private record Source(ResourceKey<? extends Registry<?>> registry, String keyPrefix) {
        String translationKey(Registry<?> entries, ResourceLocation id) {
            if (entries.get(id) instanceof Attribute attribute) return attribute.getDescriptionId();
            return keyPrefix.isEmpty() ? "" : id.toLanguageKey(keyPrefix);
        }
    }
}

package io.github.gcjojo.questslib.editor;

import com.google.gson.*;
import com.mojang.serialization.JsonOps;
import io.github.gcjojo.questslib.QuestsLib;
import net.minecraft.SharedConstants;
import net.minecraft.resources.FileToIdConverter;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition;

import java.io.IOException;
import java.io.Reader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.stream.Stream;

/**
 * Reads the quest, trigger and predicate files of every datapack, and writes the edited ones in a datapack of the current world.
 * The files of the mods are never modified: the datapack of the editor simply has priority over them.
 * Mod developers can write in their project instead, see {@link EditorOutput}.
 */
final class QuestFiles {
    private static final String PACK_NAME = "questslib_editor";
    /** The pack edited by the editor */
    private static final String PACK_ID = EditorOutput.folder() == null ? "file/" + PACK_NAME : EditorOutput.PACK_ID;
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();

    static JsonArray read(MinecraftServer server, Folder folder) {
        FileToIdConverter converter = FileToIdConverter.json(folder.path);
        JsonArray files = new JsonArray();
        new TreeMap<>(converter.listMatchingResources(server.getResourceManager())).forEach((location, resource) -> {
            JsonObject file = new JsonObject();
            file.addProperty("id", converter.fileToId(location).toString());
            file.addProperty("source", resource.sourcePackId());
            file.addProperty("edited", resource.sourcePackId().equals(PACK_ID));
            try {
                file.add(folder.key, readFile(resource, folder));
            } catch (Exception e) {
                file.addProperty("error", String.valueOf(e.getMessage()));
            }
            files.add(file);
        });
        return files;
    }

    private QuestFiles() {
    }

    private static JsonElement readFile(Resource resource, Folder folder) throws IOException {
        try (Reader reader = resource.openAsReader()) {
            JsonElement content = JsonParser.parseReader(reader);
            if (folder.isList && !content.isJsonArray()) throw new IllegalArgumentException("Not a list");
            return content;
        }
    }

    /** Uses the codec of the game, so its message says exactly what is wrong. */
    static void validatePredicates(MinecraftServer server, Map<ResourceLocation, JsonElement> files) {
        var ops = server.reloadableRegistries().get().createSerializationContext(JsonOps.INSTANCE);
        files.forEach((id, predicate) -> (predicate.isJsonArray() ? LootItemCondition.DIRECT_CODEC : LootItemCondition.TYPED_CODEC).parse(ops, predicate).error().ifPresent(error -> {
            throw new IllegalArgumentException("Predicate " + id + ": " + error.message());
        }));
    }

    /**
     * Same as {@link #validate} for the triggers. The quest itself may come from a file or a mod the editor doesn't know.
     */
    static void validateTriggers(Map<ResourceLocation, JsonArray> files) {
        Set<ResourceLocation> triggerIds = new HashSet<>();
        files.forEach((fileId, triggers) -> {
            for (JsonElement element : triggers) {
                if (!element.isJsonObject())
                    throw new IllegalArgumentException(fileId + ": a trigger is not an object");
                JsonObject trigger = element.getAsJsonObject();
                ResourceLocation triggerId = readId(trigger, fileId.toString());
                if (!triggerIds.add(triggerId))
                    throw new IllegalArgumentException(fileId + ": duplicate trigger id " + triggerId);
                readId(trigger, "quest", triggerId.toString());

                JsonArray task = new JsonArray();
                task.add(trigger.get("task"));
                validateTasks(task, triggerId.toString(), new HashSet<>());
            }
        });
    }

    /** Throws an {@link IllegalArgumentException} describing the first problem which would break the loading of the quests. */
    static void validate(Map<ResourceLocation, JsonArray> files) {
        Set<ResourceLocation> questIds = new HashSet<>();
        files.forEach((fileId, quests) -> {
            for (JsonElement element : quests) {
                if (!element.isJsonObject()) throw new IllegalArgumentException(fileId + ": a quest is not an object");
                JsonObject quest = element.getAsJsonObject();
                ResourceLocation questId = readId(quest, fileId.toString());
                if (!questIds.add(questId)) throw new IllegalArgumentException(fileId + ": duplicate quest id " + questId);
                if (quest.has("tasks")) validateTasks(quest.get("tasks"), questId.toString(), new HashSet<>());
            }
        });
    }

    private static ResourceLocation readId(JsonObject json, String owner) {
        return readId(json, "id", owner);
    }

    private static void validateTasks(JsonElement tasks, String questId, Set<ResourceLocation> taskIds) {
        if (!tasks.isJsonArray()) throw new IllegalArgumentException(questId + ": tasks must be a list");
        for (JsonElement element : tasks.getAsJsonArray()) {
            if (!element.isJsonObject()) throw new IllegalArgumentException(questId + ": a task is not an object");
            JsonObject task = element.getAsJsonObject();
            ResourceLocation taskId = readId(task, questId);
            if (!taskIds.add(taskId)) throw new IllegalArgumentException(questId + ": duplicate task id " + taskId);
            if (task.has("subtasks")) validateTasks(task.get("subtasks"), questId, taskIds);
        }
    }

    private static ResourceLocation readId(JsonObject json, String key, String owner) {
        JsonElement raw = json.get(key);
        ResourceLocation id = raw != null && raw.isJsonPrimitive() && !raw.getAsString().isBlank() ? ResourceLocation.tryParse(raw.getAsString()) : null;
        if (id == null) throw new IllegalArgumentException(owner + ": invalid " + key + " " + raw);
        return id;
    }

    static void write(MinecraftServer server, Map<Folder, Map<ResourceLocation, ? extends JsonElement>> files, Map<Folder, List<ResourceLocation>> removed) throws IOException {
        Path output = EditorOutput.folder();
        Path pack = output != null ? output : server.getWorldPath(LevelResource.DATAPACK_DIR).resolve(PACK_NAME).toAbsolutePath().normalize();
        // Every path is checked before the first write
        Map<Path, JsonElement> writes = new TreeMap<>();
        files.forEach((folder, contents) -> contents.forEach((id, content) -> writes.put(resolve(pack, folder, id), content)));
        List<Path> deletions = new ArrayList<>();
        removed.forEach((folder, ids) -> ids.forEach(id -> deletions.add(resolve(pack, folder, id))));

        if (output == null)
            writeMeta(pack, SharedConstants.getCurrentVersion().getPackVersion(PackType.SERVER_DATA), "Quests made with the QuestsLib editor");
        for (Map.Entry<Path, JsonElement> entry : writes.entrySet()) writeJson(entry.getKey(), entry.getValue());
        for (Path path : deletions) Files.deleteIfExists(path);
    }

    private static Path resolve(Path pack, Folder folder, ResourceLocation id) {
        Path data = pack.resolve("data");
        Path path = data.resolve(id.getNamespace()).resolve(folder.path).resolve(id.getPath() + ".json").normalize();
        // ".." is allowed in a ResourceLocation
        if (!path.startsWith(data.resolve(id.getNamespace()).resolve(folder.path).normalize()) || !path.startsWith(data) || id.getNamespace().startsWith("."))
            throw new IllegalArgumentException("Invalid file id " + id);
        return path;
    }

    /**
     * A folder of the datapacks, and the key holding the content of its files in the requests of the editor.
     */
    enum Folder {
        QUESTS("quests", "quests", true),
        TRIGGERS("quest_triggers", "triggers", true),
        /** Those of the game: one predicate per file */
        PREDICATES("predicate", "predicate", false);

        final String key;
        private final String path;
        private final boolean isList;

        Folder(String path, String key, boolean isList) {
            this.path = path;
            this.key = key;
            this.isList = isList;
        }

        /** @return true if this path, in the data of a namespace, is one of these folders or is inside one */
        static boolean contains(String path) {
            for (Folder folder : values())
                if (path.equals(folder.path) || path.startsWith(folder.path + "/")) return true;
            return false;
        }
    }

    static CompletableFuture<Void> reload(MinecraftServer server) {
        var repository = server.getPackRepository();
        repository.reload();
        List<String> selected = new ArrayList<>(repository.getSelectedIds());
        selected.remove(PACK_ID);
        if (repository.isAvailable(PACK_ID)) selected.add(PACK_ID); // last = highest priority
        return server.reloadResources(selected);
    }

    // --- Translations: a datapack can't hold them, so they go in a resource pack ---

    private static Path resourcePack(MinecraftServer server) {
        return server.getServerDirectory().resolve("resourcepacks").resolve(PACK_NAME).toAbsolutePath().normalize();
    }

    private static Path langFolder(Path pack) {
        return pack.resolve("assets").resolve(PACK_NAME).resolve("lang");
    }

    static JsonObject readTranslations(MinecraftServer server) {
        Path output = EditorOutput.folder();
        // The project has no translations before the first save: keep the ones of the resource pack
        if (output != null && Files.isDirectory(langFolder(output))) return readTranslations(langFolder(output));
        return readTranslations(langFolder(resourcePack(server)));
    }

    private static JsonObject readTranslations(Path folder) {
        JsonObject translations = new JsonObject();
        if (!Files.isDirectory(folder)) return translations;
        try (Stream<Path> paths = Files.list(folder)) {
            for (Path path : paths.filter(p -> p.toString().endsWith(".json")).sorted().toList()) {
                String name = path.getFileName().toString();
                try (Reader reader = Files.newBufferedReader(path)) {
                    translations.add(name.substring(0, name.length() - ".json".length()), JsonParser.parseReader(reader).getAsJsonObject());
                }
            }
        } catch (IOException | RuntimeException e) {
            // Saving would overwrite the unreadable file, so the editor must not open
            throw new IllegalStateException("Can't read the translations in " + folder + ": " + e.getMessage(), e);
        }
        return translations;
    }

    static void validateTranslations(JsonObject translations) {
        translations.entrySet().forEach(entry -> {
            if (!entry.getKey().matches("[a-z0-9_]{1,32}") || !entry.getValue().isJsonObject())
                throw new IllegalArgumentException("Invalid language " + entry.getKey());
        });
    }

    static void writeTranslations(MinecraftServer server, JsonObject translations) throws IOException {
        Path pack = resourcePack(server);
        if (!translations.isEmpty() || Files.isDirectory(langFolder(pack)))
            writeMeta(pack, SharedConstants.getCurrentVersion().getPackVersion(PackType.CLIENT_RESOURCES), "Translations made with the QuestsLib editor");
        writeTranslations(langFolder(pack), translations);

        // The game only sees the translations of the project after a build, so they are also kept in the resource pack
        Path output = EditorOutput.folder();
        if (output != null) writeTranslations(langFolder(output), translations);
    }

    private static void writeTranslations(Path folder, JsonObject translations) throws IOException {
        for (String locale : readTranslations(folder).keySet())
            if (!translations.has(locale)) Files.deleteIfExists(folder.resolve(locale + ".json"));
        for (Map.Entry<String, JsonElement> entry : translations.entrySet())
            writeJson(folder.resolve(entry.getKey() + ".json"), entry.getValue());
    }

    private static void writeMeta(Path pack, int format, String description) throws IOException {
        JsonObject inner = new JsonObject();
        inner.addProperty("pack_format", format);
        inner.addProperty("description", description);
        JsonObject meta = new JsonObject();
        meta.add("pack", inner);
        writeJson(pack.resolve("pack.mcmeta"), meta);
    }

    private static void writeJson(Path path, JsonElement json) throws IOException {
        Files.createDirectories(path.getParent());
        Path temp = path.resolveSibling(path.getFileName() + ".tmp");
        Files.writeString(temp, GSON.toJson(json) + "\n");
        Files.move(temp, path, StandardCopyOption.REPLACE_EXISTING);
        QuestsLib.getLogger().debug("Quest editor wrote {}", path);
    }
}

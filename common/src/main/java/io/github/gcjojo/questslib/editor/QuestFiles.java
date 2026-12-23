package io.github.gcjojo.questslib.editor;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import io.github.gcjojo.questslib.QuestsLib;
import net.minecraft.SharedConstants;
import net.minecraft.resources.FileToIdConverter;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.world.level.storage.LevelResource;

import java.io.IOException;
import java.io.Reader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.concurrent.CompletableFuture;
import java.util.stream.Stream;

/**
 * Reads the quest files of every datapack, and writes the edited ones in a datapack of the current world.
 * The files of the mods are never modified: the datapack of the editor simply has priority over them.
 */
final class QuestFiles {
    private static final String PACK_NAME = "questslib_editor";
    private static final String PACK_ID = "file/" + PACK_NAME;
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();
    private static final FileToIdConverter CONVERTER = FileToIdConverter.json("quests");

    private QuestFiles() {
    }

    static JsonArray read(MinecraftServer server) {
        JsonArray files = new JsonArray();
        new TreeMap<>(CONVERTER.listMatchingResources(server.getResourceManager())).forEach((location, resource) -> {
            JsonObject file = new JsonObject();
            file.addProperty("id", CONVERTER.fileToId(location).toString());
            file.addProperty("source", resource.sourcePackId());
            file.addProperty("edited", resource.sourcePackId().equals(PACK_ID));
            try {
                file.add("quests", readQuests(resource));
            } catch (Exception e) {
                file.addProperty("error", String.valueOf(e.getMessage()));
            }
            files.add(file);
        });
        return files;
    }

    private static JsonArray readQuests(Resource resource) throws IOException {
        try (Reader reader = resource.openAsReader()) {
            return JsonParser.parseReader(reader).getAsJsonArray();
        }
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

    private static ResourceLocation readId(JsonObject json, String owner) {
        JsonElement raw = json.get("id");
        ResourceLocation id = raw != null && raw.isJsonPrimitive() && !raw.getAsString().isBlank() ? ResourceLocation.tryParse(raw.getAsString()) : null;
        if (id == null) throw new IllegalArgumentException(owner + ": invalid id " + raw);
        return id;
    }

    static void write(MinecraftServer server, Map<ResourceLocation, JsonArray> files, List<ResourceLocation> removed) throws IOException {
        Path pack = server.getWorldPath(LevelResource.DATAPACK_DIR).resolve(PACK_NAME).toAbsolutePath().normalize();
        // Every path is checked before the first write
        Map<Path, JsonArray> writes = new TreeMap<>();
        files.forEach((id, quests) -> writes.put(resolve(pack, id), quests));
        List<Path> deletions = removed.stream().map(id -> resolve(pack, id)).toList();

        writeMeta(pack, SharedConstants.getCurrentVersion().getPackVersion(PackType.SERVER_DATA), "Quests made with the QuestsLib editor");
        for (Map.Entry<Path, JsonArray> entry : writes.entrySet()) writeJson(entry.getKey(), entry.getValue());
        for (Path path : deletions) Files.deleteIfExists(path);
    }

    private static Path resolve(Path pack, ResourceLocation id) {
        Path data = pack.resolve("data");
        Path path = data.resolve(id.getNamespace()).resolve("quests").resolve(id.getPath() + ".json").normalize();
        // ".." is allowed in a ResourceLocation
        if (!path.startsWith(data.resolve(id.getNamespace()).resolve("quests").normalize()) || !path.startsWith(data) || id.getNamespace().startsWith("."))
            throw new IllegalArgumentException("Invalid file id " + id);
        return path;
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

    private static Path langFolder(MinecraftServer server) {
        return resourcePack(server).resolve("assets").resolve(PACK_NAME).resolve("lang");
    }

    static JsonObject readTranslations(MinecraftServer server) {
        JsonObject translations = new JsonObject();
        Path folder = langFolder(server);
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
        if (translations.isEmpty() && !Files.isDirectory(langFolder(server))) return;

        writeMeta(resourcePack(server), SharedConstants.getCurrentVersion().getPackVersion(PackType.CLIENT_RESOURCES), "Translations made with the QuestsLib editor");
        for (String locale : readTranslations(server).keySet())
            if (!translations.has(locale)) Files.deleteIfExists(langFolder(server).resolve(locale + ".json"));
        for (Map.Entry<String, JsonElement> entry : translations.entrySet())
            writeJson(langFolder(server).resolve(entry.getKey() + ".json"), entry.getValue());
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

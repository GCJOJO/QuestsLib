package io.github.gcjojo.questslib.editor;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import io.github.gcjojo.questslib.QuestsLib;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.function.Supplier;

/** Reads and saves the quests of a server running in this game. Never call it from the server thread. */
record LocalEditor(MinecraftServer server, String author) implements EditorBackend {
    /** Several admins can use the editor at the same time */
    private static final Object SAVE_LOCK = new Object();

    @Override
    public JsonObject state() {
        return onServer(() -> {
            JsonObject json = content();
            json.addProperty("revision", revision(json));
            json.addProperty("world", server.getWorldData().getLevelName());
            json.add("dataset", GameDataset.export(server));
            json.add("schemas", EditorSchemas.toJson());
            return json;
        });
    }

    @Override
    public JsonObject save(JsonObject body) throws Exception {
        Map<ResourceLocation, JsonArray> quests = readLists(body, "files", QuestFiles.Folder.QUESTS);
        Map<ResourceLocation, JsonArray> triggers = readLists(body, "triggerFiles", QuestFiles.Folder.TRIGGERS);
        Map<ResourceLocation, JsonElement> predicates = readFiles(body, "predicateFiles", QuestFiles.Folder.PREDICATES);
        JsonObject translations = body.getAsJsonObject("translations");

        QuestFiles.validate(quests);
        QuestFiles.validateTriggers(triggers);
        if (translations != null) QuestFiles.validateTranslations(translations);
        onServer(() -> {
            QuestFiles.validatePredicates(server, predicates);
            return null;
        });

        synchronized (SAVE_LOCK) {
            String known = body.has("revision") ? body.get("revision").getAsString() : null;
            if (!onServer(() -> revision(content())).equals(known))
                throw new EditorException(409, "The quests have changed in the game since you opened the editor. "
                        + "Export your quests to keep them, then reload this page.");

            QuestFiles.write(server,
                    Map.of(QuestFiles.Folder.QUESTS, quests, QuestFiles.Folder.TRIGGERS, triggers, QuestFiles.Folder.PREDICATES, predicates),
                    Map.of(QuestFiles.Folder.QUESTS, readIds(body, "removed"), QuestFiles.Folder.TRIGGERS, readIds(body, "removedTriggers"),
                            QuestFiles.Folder.PREDICATES, readIds(body, "removedPredicates")));
            if (translations != null) QuestFiles.writeTranslations(server, translations);

            CompletableFuture<Void> reload = onServer(() -> QuestFiles.reload(server));
            reload.get(60, TimeUnit.SECONDS);
            QuestsLib.getLogger().info("Quest editor: {} saved {} file(s).", author, quests.size() + triggers.size() + predicates.size());
            return state();
        }
    }

    /** Everything the editor can change. */
    private JsonObject content() {
        JsonObject json = new JsonObject();
        json.add("files", QuestFiles.read(server, QuestFiles.Folder.QUESTS));
        json.add("triggerFiles", QuestFiles.read(server, QuestFiles.Folder.TRIGGERS));
        json.add("predicateFiles", QuestFiles.read(server, QuestFiles.Folder.PREDICATES));
        json.add("translations", QuestFiles.readTranslations(server));
        return json;
    }

    private static String revision(JsonObject content) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(content.toString().getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    private static Map<ResourceLocation, JsonArray> readLists(JsonObject body, String key, QuestFiles.Folder folder) {
        Map<ResourceLocation, JsonArray> files = new LinkedHashMap<>();
        readFiles(body, key, folder).forEach((id, content) -> files.put(id, content.getAsJsonArray()));
        return files;
    }

    private static Map<ResourceLocation, JsonElement> readFiles(JsonObject body, String key, QuestFiles.Folder folder) {
        Map<ResourceLocation, JsonElement> files = new LinkedHashMap<>();
        if (body.has(key)) for (JsonElement element : body.getAsJsonArray(key)) {
            JsonObject file = element.getAsJsonObject();
            String id = file.get("id").getAsString();
            if (!file.has(folder.key)) throw new IllegalArgumentException(id + ": no content");
            files.put(ResourceLocation.parse(id), file.get(folder.key));
        }
        return files;
    }

    private static List<ResourceLocation> readIds(JsonObject body, String key) {
        List<ResourceLocation> ids = new ArrayList<>();
        if (body.has(key)) body.getAsJsonArray(key).forEach(id -> ids.add(ResourceLocation.parse(id.getAsString())));
        return ids;
    }

    private <T> T onServer(Supplier<T> task) {
        return server.submit(task).orTimeout(30, TimeUnit.SECONDS).join();
    }
}

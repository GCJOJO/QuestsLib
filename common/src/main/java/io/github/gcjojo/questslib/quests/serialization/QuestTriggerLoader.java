package io.github.gcjojo.questslib.quests.serialization;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.JsonOps;
import io.github.gcjojo.questslib.QuestsLib;
import io.github.gcjojo.questslib.quests.QuestTrigger;
import io.github.gcjojo.questslib.quests.QuestsManager;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

public class QuestTriggerLoader extends SimpleJsonResourceReloadListener {
    private static final Gson GSON = new GsonBuilder().create();


    public QuestTriggerLoader() {
        super(GSON, "quest_triggers");
    }

    public static Optional<QuestTrigger> loadTrigger(ResourceLocation file, JsonElement json) {
        DataResult<QuestTrigger> result = QuestTrigger.CODEC.parse(JsonOps.INSTANCE, json);
        result.ifError(error -> {
            String triggerId = json instanceof JsonObject object && object.has("id") ? object.get("id").toString() : "without id";
            QuestsLib.getLogger().error("Cannot load trigger {} in {} : {}", triggerId, file, error.message());
        });
        return result.result();
    }

    @Override
    protected void apply(Map<ResourceLocation, JsonElement> files, ResourceManager resourceManager, ProfilerFiller profilerFiller) {
        Map<ResourceLocation, QuestTrigger> loaded = new HashMap<>();
        files.forEach((file, json) -> {
            if (!json.isJsonArray()) {
                QuestsLib.getLogger().error("Invalid format for file : {}", file);
                return;
            }
            json.getAsJsonArray().forEach(element -> {
                try {
                    loadTrigger(file, element).ifPresent(trigger -> loaded.put(trigger.triggerId(), trigger));
                } catch (Exception e) {
                    QuestsLib.getLogger().error("Cannot load trigger \"{}\" : {}", file, e.toString());
                }
            });
        });

        QuestsManager.reloadTriggers(loaded);
    }
}

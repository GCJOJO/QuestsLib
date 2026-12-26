package io.github.gcjojo.questslib.quests.serialization;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import io.github.gcjojo.questslib.QuestsLib;
import io.github.gcjojo.questslib.quests.QuestTrigger;
import io.github.gcjojo.questslib.quests.QuestsManager;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;

import java.util.HashMap;
import java.util.Map;

public class QuestTriggerLoader extends SimpleJsonResourceReloadListener {
    private static final Gson GSON = new GsonBuilder().create();


    public QuestTriggerLoader() {
        super(GSON, "quest_triggers");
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
                    QuestTrigger trigger = new QuestTrigger(element.getAsJsonObject());
                    loaded.put(trigger.getTriggerId(), trigger);
                } catch (Exception e) {
                    QuestsLib.getLogger().error("Cannot load trigger \"{}\" : {}", file, e.toString());
                }
            });
        });

        QuestsManager.reloadTriggers(loaded);
    }
}

package io.github.gcjojo.questslib.quests;

import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import io.github.gcjojo.questslib.quests.serialization.QuestLoader;
import lombok.Getter;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.GsonHelper;

@Getter
public class QuestTrigger {
    private final ResourceLocation triggerId;
    private final ResourceLocation questId;
    private final QuestTask triggerTask;

    public QuestTrigger(JsonObject json) {
        triggerId = ResourceLocation.parse(GsonHelper.getAsString(json, "id"));
        questId = ResourceLocation.parse(GsonHelper.getAsString(json, "quest"));
        triggerTask = QuestLoader.constructTask(GsonHelper.getAsJsonObject(json, "task"))
                .orElseThrow(() -> new JsonParseException("Invalid task in trigger " + triggerId));
    }

    public QuestTrigger(ResourceLocation triggerId, ResourceLocation questId, QuestTask triggerTask) {
        this.triggerId = triggerId;
        this.questId = questId;
        this.triggerTask = triggerTask;
    }
}

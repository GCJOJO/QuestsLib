package io.github.gcjojo.questslib.quests.rewards;

import com.google.gson.JsonObject;
import io.github.gcjojo.questslib.quests.QuestsManager;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import org.jetbrains.annotations.Nullable;

public class StartQuestReward extends QuestReward {
    public @Nullable ResourceLocation questId = null;

    public StartQuestReward(JsonObject json) {
        super(json);
        if (json.has("quest"))
            questId = ResourceLocation.tryParse(json.get("quest").getAsString());
    }

    @Override
    public void rewardPlayer(Player player) {
        if (questId != null)
            QuestsManager.startQuest(player, questId);
    }
}

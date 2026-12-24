package io.github.gcjojo.questslib.quests.rewards;

import com.google.gson.JsonObject;
import io.github.gcjojo.questslib.quests.QuestsManager;
import io.github.gcjojo.questslib.quests.enums.QuestCompletionState;
import lombok.Getter;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import org.jetbrains.annotations.Nullable;

@Getter
public class StartQuestReward extends QuestReward {
    public @Nullable ResourceLocation questId = null;

    public StartQuestReward(JsonObject json) {
        super(json);
        if (json.has("quest"))
            questId = ResourceLocation.tryParse(json.get("quest").getAsString());
    }

    @Override
    public void rewardPlayer(Player player) {
        if (questId == null) return;

        // Starting a completed quest again would give its rewards twice
        boolean completed = QuestsManager.getPlayerQuestData(player, questId)
                .map(data -> data.getCompletionState() == QuestCompletionState.Completed)
                .orElse(false);
        if (!completed)
            QuestsManager.startQuest(player, questId);
    }
}

package io.github.gcjojo.questslib.quests.rewards;

import com.mojang.serialization.MapCodec;
import io.github.gcjojo.questslib.QuestsLib;
import io.github.gcjojo.questslib.quests.QuestsManager;
import io.github.gcjojo.questslib.quests.enums.QuestCompletionState;
import lombok.Getter;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import org.jetbrains.annotations.Nullable;

@Getter
public class StartQuestReward extends QuestReward {
    public static final ResourceLocation TYPE_ID = QuestsLib.id("start_quest");

    public @Nullable ResourceLocation questId = null;

    public static final StreamCodec<RegistryFriendlyByteBuf, StartQuestReward> STREAM_CODEC = StreamCodec.composite(
            ResourceLocation.STREAM_CODEC, StartQuestReward::getQuestId,
            StartQuestReward::new
    );

    public static final MapCodec<StartQuestReward> CODEC = ResourceLocation.CODEC.fieldOf("quest").xmap(StartQuestReward::new, StartQuestReward::getQuestId);

    protected StartQuestReward(@Nullable ResourceLocation questId) {
        this.questId = questId;
    }

    @Override
    public ResourceLocation getTypeId() {
        return TYPE_ID;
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

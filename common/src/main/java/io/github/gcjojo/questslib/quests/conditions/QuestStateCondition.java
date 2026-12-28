package io.github.gcjojo.questslib.quests.conditions;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.gcjojo.questslib.QuestsLib;
import io.github.gcjojo.questslib.quests.PlayerQuestData;
import io.github.gcjojo.questslib.quests.QuestsManager;
import io.github.gcjojo.questslib.quests.enums.QuestCompletionState;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;

import java.util.Set;

public record QuestStateCondition(ResourceLocation questId, QuestCompletionState state) implements QuestCondition {
    public static final ResourceLocation TYPE_ID = QuestsLib.id("quest");

    public static final MapCodec<QuestStateCondition> CODEC = RecordCodecBuilder.mapCodec(instance ->
            instance.group(
                    ResourceLocation.CODEC.fieldOf("quest").forGetter(QuestStateCondition::questId),
                    QuestCompletionState.CODEC.optionalFieldOf("state", QuestCompletionState.Completed).forGetter(QuestStateCondition::state)
            ).apply(instance, QuestStateCondition::new));

    @Override
    public ResourceLocation getTypeId() {
        return TYPE_ID;
    }

    @Override
    public boolean isMet(Player player) {
        QuestCompletionState current = QuestsManager.getPlayerQuestData(player, questId)
                .map(PlayerQuestData::getCompletionState)
                .orElse(QuestCompletionState.None);
        return switch(state) {
            case None -> current == QuestCompletionState.None;
            case Started -> current != QuestCompletionState.None;
            case Completed -> current == QuestCompletionState.Completed;
        };
    }

    @Override
    public boolean canBeMet(Set<ResourceLocation> reachableQuests) {
        return state == QuestCompletionState.None || reachableQuests.contains(questId);
    }
}

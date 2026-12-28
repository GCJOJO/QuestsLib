package io.github.gcjojo.questslib.quests.conditions;

import com.mojang.serialization.MapCodec;
import io.github.gcjojo.questslib.QuestsLib;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;

import java.util.List;
import java.util.Set;

public record AnyCondition(List<QuestCondition> conditions) implements QuestCondition {
    public static final ResourceLocation TYPE_ID = QuestsLib.id("any");

    public static final MapCodec<AnyCondition> CODEC = QuestCondition.CODEC.listOf().fieldOf("conditions")
            .xmap(AnyCondition::new, AnyCondition::conditions);

    @Override
    public ResourceLocation getTypeId() {
        return TYPE_ID;
    }

    @Override
    public boolean isMet(Player player) {
        return conditions.stream().anyMatch(condition -> condition.isMet(player));
    }

    @Override
    public boolean canBeMet(Set<ResourceLocation> reachableQuests) {
        return conditions.stream().anyMatch(condition -> condition.canBeMet(reachableQuests));
    }
}

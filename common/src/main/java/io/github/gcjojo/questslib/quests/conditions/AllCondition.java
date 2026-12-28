package io.github.gcjojo.questslib.quests.conditions;

import com.mojang.serialization.MapCodec;
import io.github.gcjojo.questslib.QuestsLib;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;

import java.util.List;
import java.util.Set;

public record AllCondition(List<QuestCondition> conditions) implements QuestCondition {
    public static final ResourceLocation TYPE_ID = QuestsLib.id("all");

    public static final MapCodec<AllCondition> CODEC = QuestCondition.CODEC.listOf().fieldOf("conditions")
            .xmap(AllCondition::new, AllCondition::conditions);

    @Override
    public ResourceLocation getTypeId() {
        return TYPE_ID;
    }

    @Override
    public boolean isMet(Player player) {
        return conditions.stream().allMatch(condition -> condition.isMet(player));
    }

    @Override
    public boolean canBeMet(Set<ResourceLocation> reachableQuests) {
        return conditions.stream().allMatch(condition -> condition.canBeMet(reachableQuests));
    }
}

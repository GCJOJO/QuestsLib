package io.github.gcjojo.questslib.quests.conditions;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;

import java.util.Set;

public interface QuestCondition {
    Codec<QuestCondition> CODEC = ResourceLocation.CODEC.partialDispatch("condition",
            condition -> DataResult.success(condition.getTypeId()), QuestConditions::getCodec);

    ResourceLocation getTypeId();

    boolean isMet(Player player);

    default boolean canBeMet(Set<ResourceLocation> reachableQuests) { return true; }
}

package io.github.gcjojo.questslib.quests.conditions;

import com.mojang.serialization.MapCodec;
import io.github.gcjojo.questslib.QuestsLib;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition;

import java.util.Optional;

public record PredicateCondition(ResourceLocation predicateId) implements QuestCondition {
    public static final ResourceLocation TYPE_ID = QuestsLib.id("predicate");

    public static final MapCodec<PredicateCondition> CODEC = ResourceLocation.CODEC.fieldOf("predicate")
            .xmap(PredicateCondition::new, PredicateCondition::predicateId);

    @Override
    public ResourceLocation getTypeId() {
        return TYPE_ID;
    }

    @Override
    public boolean isMet(Player player) {
        if(!(player instanceof ServerPlayer serverPlayer)) return false;

        LootItemCondition predicate = serverPlayer.server.reloadableRegistries().get()
                .registryOrThrow(Registries.PREDICATE).get(predicateId);
        if(predicate == null) return false;

        LootParams params = new LootParams.Builder(serverPlayer.serverLevel())
                .withParameter(LootContextParams.THIS_ENTITY, serverPlayer)
                .withParameter(LootContextParams.ORIGIN, serverPlayer.position())
                .create(LootContextParamSets.COMMAND);
        try {
            return predicate.test(new LootContext.Builder(params).create(Optional.empty()));
        }
        catch (Exception e) {
            QuestsLib.getLogger().error("Cannot test PredicateCondition ", e);
            return false;
        }
    }
}

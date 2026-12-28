package io.github.gcjojo.questslib.quests.conditions;

import com.mojang.serialization.MapCodec;
import io.github.gcjojo.questslib.QuestsLib;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;

public record AdvancementCondition(ResourceLocation advancementId) implements QuestCondition {
    public static final ResourceLocation TYPE_ID = QuestsLib.id("advancement");

    public static final MapCodec<AdvancementCondition> CODEC = ResourceLocation.CODEC.fieldOf("advancement")
            .xmap(AdvancementCondition::new, AdvancementCondition::advancementId);

    @Override
    public ResourceLocation getTypeId() {
        return TYPE_ID;
    }

    @Override
    public boolean isMet(Player player) {
        if(!(player instanceof ServerPlayer serverPlayer)) return false;
        AdvancementHolder advancement = serverPlayer.server.getAdvancements().get(advancementId);
        return advancement != null && serverPlayer.getAdvancements().getOrStartProgress(advancement).isDone();
    }
}

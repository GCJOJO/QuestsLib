package io.github.gcjojo.questslib.quests.conditions;

import com.mojang.serialization.MapCodec;
import io.github.gcjojo.questslib.QuestsLib;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;

public record NotCondition(QuestCondition innerCondition) implements QuestCondition {
    public static final ResourceLocation TYPE_ID = QuestsLib.id("not");

    public static final MapCodec<NotCondition> CODEC = QuestCondition.CODEC.fieldOf("term")
            .xmap(NotCondition::new, NotCondition::innerCondition);

    @Override
    public ResourceLocation getTypeId() {
        return TYPE_ID;
    }

    @Override
    public boolean isMet(Player player) {
        return !innerCondition.isMet(player);
    }
}

package io.github.gcjojo.questslib.quests.conditions;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import io.github.gcjojo.questslib.QuestsLib;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;

public record LevelCondition(int level) implements QuestCondition {
    public static final ResourceLocation TYPE_ID = QuestsLib.id("level");

    public static final MapCodec<LevelCondition> CODEC = Codec.INT.fieldOf("level")
            .xmap(LevelCondition::new, LevelCondition::level);

    @Override
    public ResourceLocation getTypeId() {
        return TYPE_ID;
    }

    @Override
    public boolean isMet(Player player) {
        return player.experienceLevel >= level;
    }
}

package io.github.gcjojo.questslib.quests.rewards;

import com.google.gson.JsonObject;
import io.github.gcjojo.questslib.QuestsLib;
import lombok.Getter;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;

@Getter
public class ExperienceReward extends QuestReward {
    public static final ResourceLocation TYPE_ID = QuestsLib.id("experience");

    protected int amount = 0;
    protected RewardType type;

    public ExperienceReward(JsonObject json) {
        super(json);

        type = RewardType.NONE;

        if (json.has(RewardType.POINTS.typeString)) {
            amount = json.get(RewardType.POINTS.typeString).getAsInt();
            type = RewardType.POINTS;
        } else if (json.has(RewardType.LEVELS.typeString)) {
            amount = json.get(RewardType.LEVELS.typeString).getAsInt();
            type = RewardType.LEVELS;
        }
    }
    public static final StreamCodec<RegistryFriendlyByteBuf, ExperienceReward> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, ExperienceReward::getAmount,
            RewardType.STREAM_CODEC, ExperienceReward::getType,
            ExperienceReward::new
    );

    public ExperienceReward(int amount, RewardType type) {
        super(new JsonObject());
        this.amount = amount;
        this.type = type;
    }

    @Override
    public ResourceLocation getTypeId() {
        return TYPE_ID;
    }

    @Override
    public void rewardPlayer(Player player) {
        switch (type) {
            case LEVELS -> player.giveExperienceLevels(amount);
            case POINTS -> player.giveExperiencePoints(amount);
        }
    }

    public enum RewardType {
        NONE("none"),
        POINTS("points"),
        LEVELS("levels");

        public static final StreamCodec<RegistryFriendlyByteBuf, RewardType> STREAM_CODEC = StreamCodec.composite(
                ByteBufCodecs.STRING_UTF8, RewardType::name,
                RewardType::valueOf
        );

        @Getter
        final String typeString;

        RewardType(String str) {
            typeString = str;
        }
    }
}

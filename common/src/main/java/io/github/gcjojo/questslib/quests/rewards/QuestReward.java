package io.github.gcjojo.questslib.quests.rewards;

import com.google.gson.JsonObject;
import io.github.gcjojo.questslib.quests.serialization.QuestLoader;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;

public abstract class QuestReward {

    public static final StreamCodec<RegistryFriendlyByteBuf, QuestReward> STREAM_CODEC =
            ResourceLocation.STREAM_CODEC.<RegistryFriendlyByteBuf>cast()
                    .dispatch(QuestReward::getTypeId, QuestLoader::getRewardStreamCodec);

    public QuestReward(JsonObject json) {
    }

    public abstract ResourceLocation getTypeId();
    public abstract void rewardPlayer(Player player);
}

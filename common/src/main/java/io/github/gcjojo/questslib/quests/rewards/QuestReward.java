package io.github.gcjojo.questslib.quests.rewards;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import io.github.gcjojo.questslib.QuestsLib;
import io.github.gcjojo.questslib.quests.serialization.QuestLoader;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;

import java.util.List;

public abstract class QuestReward {

    public static final Codec<QuestReward> CODEC = ResourceLocation.CODEC.partialDispatch("reward",
            reward -> DataResult.success(reward.getTypeId()), QuestLoader::getRewardCodec);

    public static final Codec<List<QuestReward>> LIST_CODEC = CODEC.listOf().promotePartial(error -> QuestsLib.getLogger().warn("Problem in rewards : {}", error));

    public static final StreamCodec<RegistryFriendlyByteBuf, QuestReward> STREAM_CODEC =
            ResourceLocation.STREAM_CODEC.<RegistryFriendlyByteBuf>cast()
                    .dispatch(QuestReward::getTypeId, QuestLoader::getRewardStreamCodec);


    public abstract ResourceLocation getTypeId();
    public abstract void rewardPlayer(Player player);
}

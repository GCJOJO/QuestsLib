package io.github.gcjojo.questslib.network;

import dev.architectury.networking.NetworkManager;
import io.github.gcjojo.questslib.network.packets.SyncQuestProgression;
import io.github.gcjojo.questslib.quests.PlayerQuestData;
import io.github.gcjojo.questslib.quests.QuestsManager;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;

import java.util.HashMap;
import java.util.Map;

public final class QuestSync {
    public static void sendAll(Player player) {
        if (!(player instanceof ServerPlayer serverPlayer)) return;

        Map<ResourceLocation, CompoundTag> progression = new HashMap<>();
        QuestsManager.getPlayerQuests(player).forEach((resourceLocation, playerQuestData) ->
                progression.put(resourceLocation, playerQuestData.serialize()));
        NetworkManager.sendToPlayer(serverPlayer, new SyncQuestProgression(progression, true));
    }

    public static void sendQuest(Player player, PlayerQuestData data) {
        if (!(player instanceof ServerPlayer serverPlayer)) return;
        NetworkManager.sendToPlayer(serverPlayer, new SyncQuestProgression(Map.of(data.getQuestId(), data.serialize()), false));
    }
}

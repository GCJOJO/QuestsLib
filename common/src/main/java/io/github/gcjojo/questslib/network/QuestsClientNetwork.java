package io.github.gcjojo.questslib.network;

import dev.architectury.networking.NetworkManager;
import io.github.gcjojo.liblib.LibLib;
import io.github.gcjojo.questslib.QuestsLib;
import io.github.gcjojo.questslib.client.gui.QuestScreen;
import io.github.gcjojo.questslib.network.packets.OpenQuestsScreen;
import io.github.gcjojo.questslib.network.packets.SyncQuestProgression;
import io.github.gcjojo.questslib.network.packets.SyncQuests;
import io.github.gcjojo.questslib.quests.PlayerQuestData;
import io.github.gcjojo.questslib.quests.Quest;
import io.github.gcjojo.questslib.quests.QuestsManager;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

import java.util.HashMap;
import java.util.Map;

public class QuestsClientNetwork {
    public static void registerClientPackets() {
        NetworkManager.registerReceiver(NetworkManager.Side.S2C, OpenQuestsScreen.TYPE, OpenQuestsScreen.STREAM_CODEC, ((payload, context) -> {
            QuestsLib.getLogger().info("Received open_quests_screen payload.");
            context.queue(() -> Minecraft.getInstance().tell(() -> Minecraft.getInstance().setScreen(new QuestScreen(Component.literal("Quests")))));
        }));

        NetworkManager.registerReceiver(NetworkManager.Side.S2C, SyncQuestProgression.TYPE, SyncQuestProgression.STREAM_CODEC, (payload, context) -> {
            context.queue(() -> {
                try {
                    Map<ResourceLocation, PlayerQuestData> map = payload.questDataMap();
                    QuestsManager.PlayerQuestDataMap playerQuestDataMap = new QuestsManager.PlayerQuestDataMap();
                    playerQuestDataMap.putAll(map);
                    QuestsManager.setPlayerQuests(context.getPlayer(), playerQuestDataMap);
                } catch (Exception e) {
                    LibLib.printException("Couldn't receive quest data from server !", e);
                }
            });
        });

        NetworkManager.registerReceiver(NetworkManager.Side.S2C, SyncQuests.TYPE, SyncQuests.STREAM_CODEC, (payload, context) -> {
            context.queue(() -> {
                if (Minecraft.getInstance().hasSingleplayerServer()) return;
                Map<ResourceLocation, Quest> quests = new HashMap<>();
                payload.quests().forEach(quest -> quests.put(quest.getQuestId(), quest));
                QuestsManager.setQuests(quests);
            });
        });
    }
}

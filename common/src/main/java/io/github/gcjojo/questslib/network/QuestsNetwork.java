package io.github.gcjojo.questslib.network;

import dev.architectury.networking.NetworkManager;
import dev.architectury.platform.Platform;
import io.github.gcjojo.questslib.network.packets.OpenQuestsScreen;
import io.github.gcjojo.questslib.network.packets.SyncQuestProgression;
import io.github.gcjojo.questslib.network.packets.SyncQuests;
import net.fabricmc.api.EnvType;

public class QuestsNetwork {

    public static void registerPayloadTypes() {
        if (Platform.getEnv() == EnvType.CLIENT) return;

        NetworkManager.registerS2CPayloadType(SyncQuests.TYPE, SyncQuests.STREAM_CODEC);
        NetworkManager.registerS2CPayloadType(SyncQuestProgression.TYPE, SyncQuestProgression.STREAM_CODEC);
        NetworkManager.registerS2CPayloadType(OpenQuestsScreen.TYPE, OpenQuestsScreen.STREAM_CODEC);
    }
}

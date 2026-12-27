package io.github.gcjojo.questslib.network;

import dev.architectury.networking.NetworkManager;
import dev.architectury.platform.Platform;
import io.github.gcjojo.questslib.editor.EditorRequests;
import io.github.gcjojo.questslib.network.packets.*;
import net.fabricmc.api.EnvType;

public class QuestsNetwork {

    public static void registerPayloadTypes() {
        EditorRequests.register();

        if (Platform.getEnv() == EnvType.CLIENT) return;

        NetworkManager.registerS2CPayloadType(SyncQuests.TYPE, SyncQuests.STREAM_CODEC);
        NetworkManager.registerS2CPayloadType(SyncQuestProgression.TYPE, SyncQuestProgression.STREAM_CODEC);
        NetworkManager.registerS2CPayloadType(OpenQuestsScreen.TYPE, OpenQuestsScreen.STREAM_CODEC);
        NetworkManager.registerS2CPayloadType(OpenEditor.TYPE, OpenEditor.STREAM_CODEC);
        NetworkManager.registerS2CPayloadType(EditorResponse.TYPE, EditorResponse.STREAM_CODEC);
    }
}

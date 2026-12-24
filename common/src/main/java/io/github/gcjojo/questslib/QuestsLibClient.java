package io.github.gcjojo.questslib;

import io.github.gcjojo.questslib.client.editor.ItemIconRenderer;
import io.github.gcjojo.questslib.client.gui.rewards.DefaultRewardDisplays;
import io.github.gcjojo.questslib.editor.EditorServer;
import io.github.gcjojo.questslib.network.QuestsClientNetwork;

public class QuestsLibClient {
    public static void initClient() {
        QuestsClientNetwork.registerClientPackets();
        EditorServer.setIconRenderer(ItemIconRenderer::render);
        DefaultRewardDisplays.register();
    }
}

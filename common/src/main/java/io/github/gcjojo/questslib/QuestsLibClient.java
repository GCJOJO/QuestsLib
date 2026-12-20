package io.github.gcjojo.questslib;

import io.github.gcjojo.questslib.network.QuestsClientNetwork;

public class QuestsLibClient {
    public static void initClient() {
        QuestsClientNetwork.registerClientPackets();
    }
}

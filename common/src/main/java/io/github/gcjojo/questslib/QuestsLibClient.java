package io.github.gcjojo.questslib;

import dev.architectury.event.events.client.ClientPlayerEvent;
import dev.architectury.event.events.client.ClientTickEvent;
import dev.architectury.registry.client.keymappings.KeyMappingRegistry;
import io.github.gcjojo.questslib.client.ClientQuestData;
import io.github.gcjojo.questslib.client.editor.ClientEditorLabels;
import io.github.gcjojo.questslib.client.editor.ItemIconRenderer;
import io.github.gcjojo.questslib.client.editor.RemoteEditor;
import io.github.gcjojo.questslib.client.gui.QuestScreen;
import io.github.gcjojo.questslib.client.gui.hud.QuestHud;
import io.github.gcjojo.questslib.client.gui.rewards.DefaultRewardDisplays;
import io.github.gcjojo.questslib.editor.EditorServer;
import io.github.gcjojo.questslib.network.QuestsClientNetwork;
import net.minecraft.client.KeyMapping;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;

public class QuestsLibClient {
    public static final KeyMapping OPEN_QUESTS_KEY = new KeyMapping("key.questslib.open_quests", GLFW.GLFW_KEY_J, "key.categories.questslib");
    public static final KeyMapping TOGGLE_OVERLAY_KEY = new KeyMapping("key.questslib.toggle_overlay", GLFW.GLFW_KEY_H, "key.categories.questslib");

    public static void initClient() {
        QuestsClientNetwork.registerClientPackets();
        EditorServer.setIconRenderer(ItemIconRenderer::render);
        EditorServer.setLabelTranslator(ClientEditorLabels::translate);
        DefaultRewardDisplays.register();

        ClientPlayerEvent.CLIENT_PLAYER_QUIT.register(player -> {
            ClientQuestData.clear();
            RemoteEditor.close();
        });

        QuestHud.register();

        KeyMappingRegistry.register(OPEN_QUESTS_KEY);
        KeyMappingRegistry.register(TOGGLE_OVERLAY_KEY);

        ClientTickEvent.CLIENT_POST.register(minecraft -> {
            while (OPEN_QUESTS_KEY.consumeClick())
                minecraft.setScreen(new QuestScreen(Component.literal("Quests")));
            while (TOGGLE_OVERLAY_KEY.consumeClick())
                QuestHud.toggle();
        });
    }
}

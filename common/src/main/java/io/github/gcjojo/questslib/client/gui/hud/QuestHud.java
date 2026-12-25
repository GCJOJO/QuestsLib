package io.github.gcjojo.questslib.client.gui.hud;

import dev.architectury.event.events.client.ClientGuiEvent;
import dev.architectury.event.events.client.ClientTickEvent;
import io.github.gcjojo.liblib.LibLib;
import io.github.gcjojo.questslib.client.ClientQuestData;
import io.github.gcjojo.questslib.client.gui.QuestScreen;
import io.github.gcjojo.questslib.quests.QuestsManager;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.world.phys.Vec2;
import org.jetbrains.annotations.Nullable;

public class QuestHud {
    private static final int MOUSE_OUTSIDE = -10000;
    private static @Nullable QuestOverlay overlay;
    private static boolean enabled = true;

    public static void register() {
        ClientGuiEvent.RENDER_HUD.register(QuestHud::render);
        ClientTickEvent.CLIENT_POST.register(minecraft -> {
            if (overlay != null) overlay.tick();
        });
    }

    public static void toggle() {
        enabled = !enabled;
    }

    public static void rebuild() {
        overlay = ClientQuestData.getTrackedQuest()
                .flatMap(data -> QuestsManager.getQuest(data.getQuestId()).map(quest -> new QuestOverlay(quest, data)))
                .orElse(null);
    }

    private static void render(GuiGraphics graphics, DeltaTracker deltaTracker) {
        if (overlay == null || !shouldRender(Minecraft.getInstance())) return;

        overlay.updatePosition(graphics.guiWidth(), graphics.guiHeight());
        overlay.draw(graphics, MOUSE_OUTSIDE, MOUSE_OUTSIDE, deltaTracker.getGameTimeDeltaTicks(), Vec2.ZERO);
        graphics.setColor(1f, 1f, 1f, 1f);
    }

    private static boolean shouldRender(Minecraft minecraft) {
        return enabled
                && !minecraft.options.hideGui
                && !minecraft.getDebugOverlay().showDebugScreen()
                && !LibLib.isHideHud()
                && !(minecraft.screen instanceof QuestScreen);
    }
}

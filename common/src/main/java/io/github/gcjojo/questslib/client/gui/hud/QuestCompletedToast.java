package io.github.gcjojo.questslib.client.gui.hud;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.toasts.Toast;
import net.minecraft.client.gui.components.toasts.ToastComponent;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;

public class QuestCompletedToast implements Toast {
    private static final ResourceLocation BACKGROUND = ResourceLocation.withDefaultNamespace("toast/advancement");
    private static final double DISPLAY_TIME = 5000.0;
    private static final int TEXT_X = 8;

    private final Component questName;
    private boolean soundPlayed = false;

    public QuestCompletedToast(Component questName) {
        this.questName = questName;
    }

    @Override
    public Visibility render(GuiGraphics graphics, ToastComponent toasts, long timeSinceLastVisible) {
        if (!soundPlayed) {
            soundPlayed = true;
            toasts.getMinecraft().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, 1.0f, 1.0f));
        }

        Font font = toasts.getMinecraft().font;
        String name = font.plainSubstrByWidth(questName.getString(), width() - 2 * TEXT_X);
        graphics.blitSprite(BACKGROUND, 0, 0, width(), height());
        graphics.drawString(font, Component.translatable("gui.questsoverlay.completed"), TEXT_X, 7, 0xFF7EE07E, false);
        graphics.drawString(font, name, TEXT_X, 18, 0xFFFFFFFF, false);

        double displayTime = DISPLAY_TIME * toasts.getNotificationDisplayTimeMultiplier();
        return timeSinceLastVisible >= displayTime ? Visibility.HIDE : Visibility.SHOW;
    }
}

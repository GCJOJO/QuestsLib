package io.github.gcjojo.questslib.client.gui.hud;

import io.github.gcjojo.liblib.client.gui.elements.GuiBoxContainer;
import io.github.gcjojo.liblib.client.gui.elements.GuiRichText;
import io.github.gcjojo.questslib.client.gui.elements.TaskEntry;
import io.github.gcjojo.questslib.quests.PlayerQuestData;
import io.github.gcjojo.questslib.quests.Quest;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.phys.Vec2;

public class QuestOverlay extends GuiBoxContainer {
    private static final int OVERLAY_WIDTH = 130;
    private static final int PADDING = 6;
    private static final int ACCENT_WIDTH = 3;
    private static final int LINE_SPACING = 3;
    private static final float TOP_RATIO = 0.22f;
    private static final int BACKGROUND_COLOR = 0xDD16191F;
    private static final int ACCENT_COLOR = 0xFFFFD75E;
    private static final String QUEST_NAME_COLOR = "#FFD75E";
    private static final String QUEST_STEP_COLOR = "#B9BFCA";

    public QuestOverlay(Quest quest, PlayerQuestData data) {
        super(null, OVERLAY_WIDTH, 0, BoxDirection.Vertical);
        setChildrenMargin(LINE_SPACING);

        addText(QUEST_NAME_COLOR, quest.getQuestName());
        addText(QUEST_STEP_COLOR, Component.translatable("gui.questsoverlay.step",
                data.getCurrentTaskIndex() + 1, quest.getTaskAmount()));
        data.getCurrentTask().ifPresent(task ->
                addChild(new TaskEntry(null, OVERLAY_WIDTH, task, TaskEntry.State.CURRENT, data.getCurrentTaskData())));
        setHeight(getContentsHeight() - LINE_SPACING);

        tick();
    }

    private void addText(String color, Component text) {
        GuiRichText line = new GuiRichText(null, Component.literal(String.format("[color value=%s]%s[/color]", color, text.getString())));
        line.setTextWidth(OVERLAY_WIDTH);
        addChild(line);
    }

    public void updatePosition(int screenWidth, int screenHeight) {
        setPosition(new Vec2(screenWidth - OVERLAY_WIDTH - PADDING, Math.round(screenHeight * TOP_RATIO) + PADDING));
    }

    @Override
    protected void drawContents(GuiGraphics graphics, double mouseX, double mouseY, float partialTick) {
        int right = (int) getWidth() + PADDING;
        int bottom = (int) getHeight() + PADDING;
        graphics.fill(-PADDING, -PADDING, right, bottom, BACKGROUND_COLOR);
        graphics.fill(-PADDING - ACCENT_WIDTH, -PADDING, -PADDING, bottom, ACCENT_COLOR);
    }
}

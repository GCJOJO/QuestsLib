package io.github.gcjojo.questslib.client.gui.hud;

import io.github.gcjojo.liblib.client.gui.elements.GuiBoxContainer;
import io.github.gcjojo.liblib.client.gui.elements.GuiElement;
import io.github.gcjojo.liblib.client.gui.elements.GuiRichText;
import io.github.gcjojo.liblib.tween.Easing;
import io.github.gcjojo.liblib.tween.Interpolator;
import io.github.gcjojo.liblib.tween.TweenManager;
import io.github.gcjojo.liblib.tween.TweenSequence;
import io.github.gcjojo.questslib.client.gui.elements.TaskEntry;
import io.github.gcjojo.questslib.quests.PlayerQuestData;
import io.github.gcjojo.questslib.quests.Quest;
import lombok.Getter;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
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
    private static final float SLIDE_DISTANCE = OVERLAY_WIDTH + 2 * PADDING + ACCENT_WIDTH;
    private static final float SLIDE_DURATION = 0.3f;

    @Getter private final ResourceLocation questId;
    @Getter private final int taskIndex;
    @Getter private boolean exitFinished = false;
    private TaskEntry taskEntry;

    public QuestOverlay(Quest quest, PlayerQuestData data) {
        super(null, OVERLAY_WIDTH, 0, BoxDirection.Vertical);
        setChildrenMargin(LINE_SPACING);

        questId = quest.getQuestId();
        taskIndex = data.getCurrentTaskIndex();

        addText(QUEST_NAME_COLOR, quest.getQuestName());
        addText(QUEST_STEP_COLOR, Component.translatable("gui.questsoverlay.step",
                data.getCurrentTaskIndex() + 1, quest.getTaskAmount()));
        data.getCurrentTask().ifPresent(task -> {
            taskEntry = new TaskEntry(null, OVERLAY_WIDTH, task, TaskEntry.State.CURRENT, data.getCurrentTaskData());
            addChild(taskEntry);
        });
        setHeight(getContentsHeight() - LINE_SPACING);

        tick();
    }

    public boolean showsSameTask(QuestOverlay other) {
        return other.questId.equals(questId) && other.taskIndex == taskIndex;
    }

    public void animateProgressFrom(QuestOverlay previous) {
        if(taskEntry != null && previous.taskEntry != null)
            taskEntry.animateProgressFrom(previous.taskEntry);
    }

    public void playEnter() {
        slide(this, SLIDE_DISTANCE, 0, 0.0f, Easing.Cubic.EASE_OUT);
        for(int i = 0; i < children.size(); i++)
            slide(children.get(i), SLIDE_DISTANCE, 0, 0.15f + i * 0.08f, Easing.Cubic.EASE_OUT);
    }

    public void playExit(boolean taskDone) {
        if (taskDone && taskEntry != null) taskEntry.fillProgress();
        slide(this, 0, SLIDE_DISTANCE, taskDone ? 0.8f : 0.0f, Easing.Cubic.EASE_IN)
                .tweenCallback(() -> exitFinished = true);
    }

    public TweenSequence slide(GuiElement element, float from, float to, float delay, Easing easing) {
        element.setDrawOffset(new Vec2(from, 0));
        TweenSequence sequence = TweenManager.createTweenSequence(TweenManager.TweenSide.CLIENT);
        if(delay > 0) sequence.tweenWait(delay);
        sequence.tweenProperty(element::getDrawOffset, element::setDrawOffset, Interpolator.VEC2)
                .values(new Vec2(from, 0), new Vec2(to, 0))
                .duration(SLIDE_DURATION)
                .easing(easing);
        return sequence.play();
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

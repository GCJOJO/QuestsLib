package io.github.gcjojo.questslib.client.gui.elements;

import io.github.gcjojo.liblib.client.gui.GuiScreen;
import io.github.gcjojo.liblib.client.gui.elements.GuiBoxContainer;
import io.github.gcjojo.liblib.client.gui.elements.GuiElement;
import io.github.gcjojo.liblib.client.gui.elements.GuiProgressBar;
import io.github.gcjojo.liblib.client.gui.elements.GuiRichText;
import io.github.gcjojo.liblib.tween.Easing;
import io.github.gcjojo.liblib.tween.Interpolator;
import io.github.gcjojo.liblib.tween.TweenManager;
import io.github.gcjojo.liblib.tween.TweenSequence;
import io.github.gcjojo.questslib.quests.QuestTask;
import io.github.gcjojo.questslib.quests.tasks.CompositeTask;
import io.github.gcjojo.questslib.quests.tasks.StatTask;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec2;
import org.jetbrains.annotations.Nullable;

public class TaskEntry extends GuiBoxContainer {
    private static final int INDENT = 10;
    private static final int BAR_THICKNESS = 6;
    private static final String DONE_COLOR = "#7EE07E";
    private static final String CURRENT_COLOR = "#FFD75E";
    private static final String LOCKED_COLOR = "#A9AFBB";
    private static final float BAR_ANIMATION_DURATION = 0.4f;

    private final ResourceLocation taskId;
    private @Nullable GuiProgressBar progressBar;

    public TaskEntry(GuiScreen screen, int entryWidth, QuestTask task, State state,
                     @Nullable QuestTask.QuestTaskData<? extends QuestTask> data) {
        super(screen, entryWidth, 0, BoxDirection.Vertical);
        setChildrenMargin(2);
        taskId = task.getTaskId();

        String color = switch (state) {
            case DONE -> DONE_COLOR;
            case CURRENT -> CURRENT_COLOR;
            case LOCKED -> LOCKED_COLOR;
        };

        String prefix = state == State.DONE ? "✔ " : "- ";
        String counter = "";
        if (state == State.CURRENT && task instanceof StatTask statTask && data instanceof StatTask.StatTaskData statData) {
            counter = String.format(" %d/%d", Math.clamp(statData.getAmount(), 0, statTask.getAmount()), statTask.getAmount());
        }
        GuiRichText name = new GuiRichText(screen, Component.literal(
                String.format("[color value=%s]%s%s%s[/color]", color, prefix, task.getTaskName().getString(), counter)));

        name.setTextWidth(entryWidth);
        addChild(name);

        if (state == State.CURRENT && data != null) {
            GuiProgressBar bar = new GuiProgressBar(screen, 0.0f, 1.0f, data.getProgression(), BAR_THICKNESS, entryWidth,
                    GuiProgressBar.ProgressBarDirection.Horizontal, GuiProgressBar.BarColor.Yellow, GuiProgressBar.BarColor.Gray);
            bar.setSize(new Vec2(entryWidth, BAR_THICKNESS));
            addChild(bar);
            progressBar = bar;

            if (task instanceof CompositeTask composite && data instanceof CompositeTask.CompositeTaskData<?> compositeData) {
                composite.getSubtasks().forEach((subtask, required) -> {
                    var subtaskData = compositeData.getSubtaskData(subtask.getTaskId()).orElse(null);
                    boolean done = subtaskData != null && subtaskData.checkProgression();
                    TaskEntry entry = new TaskEntry(screen, entryWidth - INDENT, subtask, done ? State.DONE : State.CURRENT, subtaskData);
                    entry.setDrawOffset(new Vec2(INDENT, 0));
                    addChild(entry);
                });
            }
        }

        setHeight(getContentsHeight());
    }

    public void animateProgressFrom(TaskEntry previous) {
        if(progressBar != null && previous.progressBar != null)
            animateBar(progressBar, previous.progressBar.getCurrentValue(), progressBar.getCurrentValue(), Easing.Cubic.EASE_OUT);

        for(GuiElement child : children) {
            if(!(child instanceof TaskEntry entry)) continue;
            for(GuiElement previousChild : previous.getChildren()){
                if(previousChild instanceof TaskEntry previousEntry && previousEntry.taskId.equals(entry.taskId))
                    entry.animateProgressFrom(previousEntry);
            }
        }
    }

    public void fillProgress() {
        if(progressBar != null) animateBar(progressBar, progressBar.getCurrentValue(), 1.0f, Easing.Cubic.EASE_OUT);
    }

    public static void animateBar(GuiProgressBar bar, float from, float to, Easing easing) {
        bar.setCurrentValue(from);
        TweenSequence sequence = TweenManager.createTweenSequence(TweenManager.TweenSide.CLIENT);
        sequence.tweenProperty(bar::getCurrentValue, bar::setCurrentValue, Interpolator.FLOAT)
                .values(from, to)
                .duration(BAR_ANIMATION_DURATION)
                .easing(easing);
        sequence.play();
    }

    public enum State {LOCKED, CURRENT, DONE}
}

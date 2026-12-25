package io.github.gcjojo.questslib.client.gui;

import io.github.gcjojo.liblib.client.gui.GuiScreen;
import io.github.gcjojo.liblib.client.gui.elements.*;
import io.github.gcjojo.liblib.math.Color;
import io.github.gcjojo.questslib.client.ClientQuestData;
import io.github.gcjojo.questslib.client.gui.elements.TaskEntry;
import io.github.gcjojo.questslib.client.gui.rewards.RewardDisplayRegistry;
import io.github.gcjojo.questslib.quests.PlayerQuestData;
import io.github.gcjojo.questslib.quests.Quest;
import io.github.gcjojo.questslib.quests.QuestsManager;
import io.github.gcjojo.questslib.quests.enums.QuestCompletionState;
import net.minecraft.network.chat.Component;
import net.minecraft.world.phys.Vec2;
import org.jetbrains.annotations.Nullable;

public class QuestScreen extends GuiScreen {
    static final int SCREEN_MARGIN = 10;
    //static final int MAX_PANEL_WIDTH = 440;
    //static final int MAX_PANEL_HEIGHT = 240;
    static final float LIST_WIDTH_RATIO = 0.38f;
    static final int BUTTON_HEIGHT = 20;
    static final int HEADER_PADDING = 2;

    static final int PADDING = 8;
    static final int SCROLLBAR_GUTTER = 10;
    static final int HEADER_HEIGHT = BUTTON_HEIGHT + 2 * HEADER_PADDING;

    static final int TAB_WIDTH = 84;
    static final int TAB_SPACING = 4;

    static final float QUEST_TITLE_SCALE = 1.25f;
    static final int PROGRESS_BAR_THICKNESS = 6;

    static final Color headerBackgroundColor = new Color(40, 44, 52, 240);
    static final Color listBackgroundColor = new Color(40, 44, 52, 200);
    static final Color detailBackgroundColor = new Color(22, 25, 31, 230);

    static final Color COMPLETED_TEXT_COLOR = new Color(128, 128, 128, 255);

    QuestCompletionState selectedTab = QuestCompletionState.Started;

    GuiColorRect headerBackgroundRect;
    GuiRichText headerText = new GuiRichText(this, Component.translatable("gui.questsscreen.header"));
    GuiColorRect listBackgroundRect;
    GuiColorRect detailBackgroundRect;

    GuiBoxContainer tabsContainer;

    GuiScrollbarContainer questsContainer;
    GuiScrollbarContainer viewingQuestContainer;

    @Nullable Quest selectedQuest = null;
    @Nullable PlayerQuestData selectedQuestData = null;

    public QuestScreen(Component component) {
        super(component);
    }

    @Override
    public boolean isRenderBackground() {
        return false;
    }

    private static float getQuestProgression(Quest quest, PlayerQuestData questData) {
        if (questData.getCompletionState() == QuestCompletionState.Completed) return 100.0f;
        if (quest.getTaskAmount() == 0) return 0.0f;
        return (float) questData.getCurrentTaskIndex() / quest.getTaskAmount() * 100.0f;
    }

    private static int roundDownToEven(int value) {
        return value - value % 2;
    }

    @Override
    protected void init() {
        super.init();
        clearElements();

        //int panelWidth = Math.min(width - 2 * SCREEN_MARGIN, MAX_PANEL_WIDTH);
        //int panelHeight = Math.min(height - 2 * SCREEN_MARGIN, MAX_PANEL_HEIGHT);
        int panelWidth = width - 2 * SCREEN_MARGIN;
        int panelHeight = height - 2 * SCREEN_MARGIN;
        int panelX = (width - panelWidth) / 2;
        int panelY = (height - panelHeight) / 2;

        int listColumnWidth = Math.round(panelWidth * LIST_WIDTH_RATIO);
        int detailColumnWidth = panelWidth - listColumnWidth;

        int contentY = panelY + HEADER_HEIGHT + PADDING;
        int contentHeight = roundDownToEven(panelHeight - HEADER_HEIGHT - 2 * PADDING);
        int listWidth = roundDownToEven(listColumnWidth - PADDING - SCROLLBAR_GUTTER);
        int detailWidth = roundDownToEven(detailColumnWidth - PADDING - SCROLLBAR_GUTTER);

        int columnsY = panelY + HEADER_HEIGHT;
        int panelRight = panelX + panelWidth;
        int panelBottom = panelY + panelHeight;
        int detailColumnX = panelX + listColumnWidth;

        int tabsWidth = 2 * TAB_WIDTH + TAB_SPACING;

        headerBackgroundRect = new GuiColorRect(this, panelX, panelY, panelRight, columnsY, headerBackgroundColor);
        listBackgroundRect = new GuiColorRect(this, panelX, columnsY, detailColumnX, panelBottom, listBackgroundColor);
        detailBackgroundRect = new GuiColorRect(this, detailColumnX, columnsY, panelRight, panelBottom, detailBackgroundColor);
        headerText.setPosition(new Vec2(panelX + PADDING, panelY + (HEADER_HEIGHT - headerText.getHeight()) * 0.5f));

        tabsContainer = new GuiBoxContainer(this, tabsWidth, BUTTON_HEIGHT, GuiBoxContainer.BoxDirection.Horizontal);
        tabsContainer.setPosition(new Vec2(panelX + panelWidth - (tabsWidth + PADDING), panelY + HEADER_PADDING));

        questsContainer = new GuiScrollbarContainer(this, listWidth, contentHeight, GuiBoxContainer.BoxDirection.Vertical);
        questsContainer.setPosition(new Vec2(panelX + PADDING, contentY));

        viewingQuestContainer = new GuiScrollbarContainer(this, detailWidth, contentHeight, GuiBoxContainer.BoxDirection.Vertical);
        viewingQuestContainer.setPosition(new Vec2(detailColumnX + PADDING, contentY));

        addElement(headerBackgroundRect);
        addElement(listBackgroundRect);
        addElement(detailBackgroundRect);
        addElement(headerText);
        addElement(tabsContainer);
        addElement(questsContainer);
        addElement(viewingQuestContainer);

        tabsContainer.setChildrenMargin(TAB_SPACING);
        addTab("gui.questsscreen.in_progress_title", QuestCompletionState.Started);
        addTab("gui.questsscreen.completed_title", QuestCompletionState.Completed);

        refreshQuestList();

        if (selectedQuest != null && selectedQuestData != null)
            onQuestButton(selectedQuest, selectedQuestData);
    }

    private void onQuestButton(Quest quest, PlayerQuestData questData) {
        viewingQuestContainer.clearChildren();
        viewingQuestContainer.setSliderValue(0f);
        viewingQuestContainer.setChildrenOffset(0.0f);
        GuiRichText questName = new GuiRichText(this, quest.getQuestName());
        questName.setTextWidth(viewingQuestContainer.getWidth() / QUEST_TITLE_SCALE);
        questName.setScale(new Vec2(QUEST_TITLE_SCALE, QUEST_TITLE_SCALE));

        GuiRichText questDescription = new GuiRichText(this, quest.getQuestDescription());
        questDescription.setTextWidth(viewingQuestContainer.getWidth());

        float progression = getQuestProgression(quest, questData);
        GuiProgressBar.BarColor progressBarColor = questData.getCompletionState() == QuestCompletionState.Completed ? GuiProgressBar.BarColor.Green : GuiProgressBar.BarColor.Red;

        GuiProgressBar questProgression = new GuiProgressBar(this, 0.0f, 100.0f, progression, PROGRESS_BAR_THICKNESS, (int) viewingQuestContainer.getWidth(),
                GuiProgressBar.ProgressBarDirection.Horizontal, progressBarColor, GuiProgressBar.BarColor.Gray);
        questProgression.setSize(new Vec2(viewingQuestContainer.getWidth(), PROGRESS_BAR_THICKNESS));

        viewingQuestContainer.addChild(questName);
        viewingQuestContainer.addChild(questDescription);
        viewingQuestContainer.addChild(questProgression);

        int entryWidth = (int) viewingQuestContainer.getWidth();

        if (questData.getCompletionState() == QuestCompletionState.Started) {
            boolean tracked = ClientQuestData.isTracked(quest.getQuestId());
            GuiButton trackButton = new GuiButton(this, Component.translatable(tracked ? "gui.questsscreen.tracked" : "gui.questsscreen.track"), () -> {
                ClientQuestData.track(quest.getQuestId());
                onQuestButton(quest, questData);
            });
            trackButton.setWidth(TAB_WIDTH);
            trackButton.setHeight(BUTTON_HEIGHT);
            trackButton.setDrawOffset(new Vec2(trackButton.getWidth() * 0.5f, trackButton.getHeight() * 0.5f));
            viewingQuestContainer.addChild(trackButton);
        }

        boolean completed = questData.getCompletionState() == QuestCompletionState.Completed;

        for (int i = 0; i < quest.getTaskAmount(); i++) {
            boolean current = !completed && i == questData.getCurrentTaskIndex();
            TaskEntry.State state = current ? TaskEntry.State.CURRENT
                    : completed || i < questData.getCurrentTaskIndex() ? TaskEntry.State.DONE
                    : TaskEntry.State.LOCKED;
            viewingQuestContainer.addChild(new TaskEntry(this, entryWidth, quest.getTasks().get(i), state, current ? questData.getCurrentTaskData() : null));
        }

        quest.getRewards().forEach(reward ->
                RewardDisplayRegistry.create(this, reward, entryWidth).ifPresent(viewingQuestContainer::addChild));

        selectedQuest = quest;
        selectedQuestData = questData;
    }

    private void addQuestToContainer(Quest quest, PlayerQuestData questData) {
        GuiButton questButton = new GuiButton(this, quest.getQuestName(), () -> onQuestButton(quest, questData));
        questButton.setWidth((int) questsContainer.getWidth());
        questButton.setDrawOffset(new Vec2(questButton.getWidth() * 0.5f, questButton.getHeight() * 0.5f));

        if (questData.getCompletionState() == QuestCompletionState.Completed)
            questButton.getText().setColor(COMPLETED_TEXT_COLOR);

        questsContainer.addChild(questButton);
    }

    private void addTab(String translationKey, QuestCompletionState state) {
        GuiButton tab = new GuiButton(this, Component.translatable(translationKey), () -> {
            selectedTab = state;
            selectedQuest = null;
            refreshQuestList();
        });

        tab.setWidth(TAB_WIDTH);
        tab.setHeight(BUTTON_HEIGHT);
        tab.setDrawOffset(new Vec2(tab.getWidth() * 0.5f, tab.getHeight() * 0.5f));
        tabsContainer.addChild(tab);
    }

    private void refreshQuestList() {
        questsContainer.clearChildren();
        questsContainer.setSliderValue(0.0f);
        questsContainer.setChildrenOffset(0.0f);

        ClientQuestData.getQuestsByState(selectedTab)
                .forEach((questId, questData) -> QuestsManager.getQuest(questId)
                        .ifPresent(quest -> addQuestToContainer(quest, questData)));

        if (questsContainer.getChildren().isEmpty()) {
            GuiRichText emptyText = new GuiRichText(this, Component.translatable("gui.questsscreen.empty"));
            emptyText.setTextWidth(questsContainer.getWidth());
            emptyText.setHorizontalAlignment(GuiText.TextHorizontalAlignment.Center);
            emptyText.setDrawOffset(new Vec2(questsContainer.getWidth() * 0.5f, questsContainer.getHeight() * 0.5f));
            questsContainer.addChild(emptyText);
        }

    }
}

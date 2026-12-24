package io.github.gcjojo.questslib.client.gui.rewards;

import io.github.gcjojo.liblib.client.gui.GuiScreen;
import io.github.gcjojo.liblib.client.gui.elements.GuiElement;
import io.github.gcjojo.questslib.quests.rewards.QuestReward;

@FunctionalInterface
public interface RewardDisplay<T extends QuestReward> {
    GuiElement create(GuiScreen screen, T reward, int maxWidth);
}

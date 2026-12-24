package io.github.gcjojo.questslib.client.gui.rewards;

import io.github.gcjojo.liblib.client.gui.GuiScreen;
import io.github.gcjojo.liblib.client.gui.elements.GuiElement;
import io.github.gcjojo.questslib.quests.rewards.QuestReward;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

public class RewardDisplayRegistry {
    private static final Map<Class<? extends QuestReward>, RewardDisplay<?>> DISPLAYS = new HashMap<>();

    public static <T extends QuestReward> void register(Class<T> rewardClass, RewardDisplay<T> display) {
        DISPLAYS.put(rewardClass, display);
    }

    @SuppressWarnings("unchecked")
    public static <T extends QuestReward> Optional<GuiElement> create(GuiScreen screen, T reward, int maxWidth) {
        RewardDisplay<T> display = (RewardDisplay<T>) DISPLAYS.get(reward.getClass());
        return display == null ? Optional.empty() : Optional.of(display.create(screen, reward, maxWidth));
    }
}

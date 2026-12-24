package io.github.gcjojo.questslib.client.gui.rewards;

import io.github.gcjojo.liblib.client.gui.GuiScreen;
import io.github.gcjojo.liblib.client.gui.elements.GuiImage;
import io.github.gcjojo.liblib.client.gui.elements.GuiItemIcon;
import io.github.gcjojo.liblib.client.gui.elements.GuiRichText;
import io.github.gcjojo.questslib.QuestsLib;
import io.github.gcjojo.questslib.client.gui.elements.RewardEntry;
import io.github.gcjojo.questslib.quests.Quest;
import io.github.gcjojo.questslib.quests.QuestsManager;
import io.github.gcjojo.questslib.quests.rewards.ExperienceReward;
import io.github.gcjojo.questslib.quests.rewards.ItemReward;
import io.github.gcjojo.questslib.quests.rewards.LootTableReward;
import io.github.gcjojo.questslib.quests.rewards.StartQuestReward;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

// Claude Slop
public class DefaultRewardDisplays {
    public static void register() {

        RewardDisplayRegistry.register(ItemReward.class, (screen, reward, maxWidth) -> {
            ItemStack stack = new ItemStack(BuiltInRegistries.ITEM.get(reward.getItemId()), reward.getAmount());
            return new RewardEntry(screen, new GuiItemIcon(screen, stack), new GuiRichText(screen, stack.getHoverName()));
        });


        RewardDisplayRegistry.register(ExperienceReward.class, (screen, reward, maxWidth) ->
                coloredText(screen, "#7EE07E", Component.translatable(
                        "questslib.reward." + reward.getType().getTypeString(), reward.getAmount()), maxWidth));


        RewardDisplayRegistry.register(LootTableReward.class, (screen, reward, maxWidth) -> new RewardEntry(screen,
                new GuiImage(screen, QuestsLib.id("textures/gui/rewards/loot.png"), 16, 16,
                        GuiImage.ImageHorizontalAlignment.LEFT, GuiImage.ImageVerticalAlignment.TOP),
                new GuiRichText(screen, Component.translatable("questslib.reward.loot_table"))));


        RewardDisplayRegistry.register(StartQuestReward.class, (screen, reward, maxWidth) -> {
            Component questName = QuestsManager.getQuest(reward.getQuestId())
                    .map(Quest::getQuestName)
                    .orElse(Component.literal("?"));
            return coloredText(screen, "#FFD75E",
                    Component.translatable("questslib.reward.start_quest", questName), maxWidth);
        });
    }

    private static GuiRichText coloredText(GuiScreen screen, String color, Component text, int maxWidth) {
        GuiRichText richText = new GuiRichText(screen,
                Component.literal("[color value=" + color + "]" + text.getString() + "[/color]"));
        richText.setTextWidth(maxWidth);
        return richText;
    }
}

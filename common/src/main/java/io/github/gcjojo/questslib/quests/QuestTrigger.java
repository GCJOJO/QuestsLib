package io.github.gcjojo.questslib.quests;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.resources.ResourceLocation;

public record QuestTrigger(ResourceLocation triggerId, ResourceLocation questId, QuestTask triggerTask) {
    public static final Codec<QuestTrigger> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            ResourceLocation.CODEC.fieldOf("id").forGetter(QuestTrigger::triggerId),
            ResourceLocation.CODEC.fieldOf("quest").forGetter(QuestTrigger::questId),
            QuestTask.CODEC.fieldOf("task").forGetter(QuestTrigger::triggerTask)
    ).apply(instance, QuestTrigger::new));

}

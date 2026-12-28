package io.github.gcjojo.questslib.quests.tasks;

import com.mojang.datafixers.util.Either;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.gcjojo.liblib.utils.MathUtils;
import io.github.gcjojo.questslib.QuestsLib;
import io.github.gcjojo.questslib.quests.QuestTask;
import io.github.gcjojo.questslib.quests.enums.StatTaskType;
import io.github.gcjojo.questslib.quests.enums.TaskType;
import io.github.gcjojo.questslib.quests.serialization.QuestCodecs;
import lombok.Getter;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;

import java.util.concurrent.atomic.AtomicBoolean;

@Getter
public class StatTask extends QuestTask {
    public static final ResourceLocation TYPE_ID = QuestsLib.id("stat");

    protected Either<ResourceLocation, TagTarget> target;
    protected int amount;
    protected StatTaskType statType;

    public static final MapCodec<StatTask> CODEC = RecordCodecBuilder.<StatTask>mapCodec(instance -> instance.group(
                    TaskInfo.MAP_CODEC.forGetter(StatTask::getInfo),
                    QuestCodecs.ID_OR_TAG.fieldOf("target").forGetter(StatTask::getTargetString),
                    Codec.INT.optionalFieldOf("amount", 1).forGetter(StatTask::getAmount),
                    StatTaskType.CODEC.fieldOf("stat_type").forGetter(StatTask::getStatType))
            .apply(instance, StatTask::new)).validate(task -> task.getTarget() != null
                ? DataResult.success(task)
                : DataResult.error(() -> "Stat Task " + task.getTaskId() + " has no valid target."));

    public static final StreamCodec<RegistryFriendlyByteBuf, StatTask> STREAM_CODEC = StreamCodec.composite(
            TaskInfo.STREAM_CODEC, StatTask::getInfo,
            ByteBufCodecs.STRING_UTF8, StatTask::getTargetString,
            ByteBufCodecs.VAR_INT, StatTask::getAmount,
            StatTaskType.STREAM_CODEC, StatTask::getStatType,
            StatTask::new
    );

    public StatTask(TaskInfo info, String targetString, int amount, StatTaskType type) {
        super(info);
        this.target = parseTarget(targetString, type);
        this.amount = amount;
        this.statType = type;
    }

    public StatTask(TaskInfo info, Either<ResourceLocation, TagTarget> target, int amount, StatTaskType type) {
        super(info);
        this.target = target;
        this.amount = amount;
        this.statType = type;
        this.taskDataClass = StatTaskData.class;
    }

    public StatTask(ResourceLocation taskId, Component name, Component description,
                    Either<ResourceLocation, TagTarget> target, int amount, StatTaskType type) {
        super(taskId, name, description);
        this.target = target;
        this.amount = amount;
        this.statType = type;

        this.taskDataClass = StatTaskData.class;
    }

    public static Either<ResourceLocation, TagTarget> parseTarget(String targetString, StatTaskType type) {
        boolean isTag = targetString.startsWith("#");
        if(isTag) {
            targetString = targetString.substring(1);
            ResourceLocation tagId = ResourceLocation.parse(targetString);
            return switch(type) {
                case None -> null;
                case Item, Craft -> Either.right(new TagTarget.ItemTarget(TagKey.create(Registries.ITEM, tagId)));
                case BrokenBlocks, PlacedBlocks -> Either.right(new TagTarget.BlockTarget(TagKey.create(Registries.BLOCK, tagId)));
                case KilledMobs -> Either.right(new TagTarget.EntityTarget(TagKey.create(Registries.ENTITY_TYPE, tagId)));
            };
        }

        return Either.left(ResourceLocation.parse(targetString));
    }

    public String getTargetString() {
        return target.map(
                ResourceLocation::toString,
                tag -> "#" + switch (tag) {
                    case TagTarget.ItemTarget item -> item.item().location();
                    case TagTarget.BlockTarget block -> block.block().location();
                    case TagTarget.EntityTarget entity -> entity.entity().location();
                }
        );
    }

    @Override
    public ResourceLocation getTypeId() {
        return TYPE_ID;
    }

    @Override
    public TaskType getTaskType() {
        return TaskType.Stat;
    }

    public boolean targetMatches(ResourceLocation objectId) {
        AtomicBoolean matches = new AtomicBoolean(false);

        target.ifLeft(id -> matches.set(id.equals(objectId)));
        target.ifRight(tagTarget -> {

            switch (tagTarget) {
                case TagTarget.ItemTarget(TagKey<Item> item) -> {
                    matches.set(BuiltInRegistries.ITEM.getHolder(objectId)
                            .map(holder -> holder.is(item))
                            .orElse(false));
                }
                case TagTarget.BlockTarget(TagKey<Block> block) -> {
                    matches.set(BuiltInRegistries.BLOCK.getHolder(objectId)
                            .map(holder -> holder.is(block))
                            .orElse(false));
                }
                case TagTarget.EntityTarget(TagKey<EntityType<?>> entity) -> {
                    matches.set(BuiltInRegistries.ENTITY_TYPE.getHolder(objectId)
                            .map(holder -> holder.is(entity))
                            .orElse(false));
                }
            }
        });

        return matches.get();
    }

    @Getter
    public static class StatTaskData extends QuestTaskData<StatTask> {
        private int amount = 0;

        public StatTaskData(StatTask parentTask) {
            super(parentTask);
        }

        public void addAmount(int amount) {
            // Can go negative: dropping items owned before the task must not count when picked up again
            this.amount += amount;
        }

        @Override
        public float getProgression() {
            return MathUtils.clamp((float) amount / (float) this.task.getAmount(), 0.0f, 1.0f);
        }

        @Override
        public CompoundTag serialize() {
            CompoundTag nbt = new CompoundTag();
            nbt.putInt("Amount", amount);
            return nbt;
        }

        @Override
        public void deserialize(CompoundTag nbt) {
            if (nbt.contains("Amount"))
                this.amount = nbt.getInt("Amount");
        }
    }

    public sealed interface TagTarget {
        record ItemTarget(TagKey<Item> item) implements TagTarget {}
        record EntityTarget(TagKey<EntityType<?>> entity) implements TagTarget  {}
        record BlockTarget(TagKey<Block> block) implements TagTarget {}
    }
}

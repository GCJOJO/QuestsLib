package io.github.gcjojo.questslib.quests.tasks;

import com.google.gson.JsonObject;
import com.mojang.datafixers.util.Either;
import io.github.gcjojo.liblib.utils.MathUtils;
import io.github.gcjojo.questslib.QuestsLib;
import io.github.gcjojo.questslib.quests.QuestTask;
import io.github.gcjojo.questslib.quests.enums.StatTaskType;
import io.github.gcjojo.questslib.quests.enums.TaskType;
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

    public StatTask(JsonObject object) {
        super(object);

        if(!object.has("stat_type"))
            throw new IllegalArgumentException("Cannot parse task " + taskId + " : no field \"stat_type\" found.");

        if(!object.has("target"))
            throw new IllegalArgumentException("Cannot parse task " + taskId + " : no field \"target\" found.");

        this.statType = StatTaskType.fromId(object.get("stat_type").getAsString());
        this.target = parseTarget(object.get("target").getAsString(), statType);
        this.amount = 1;

        if (object.has("amount"))
            this.amount = object.get("amount").getAsInt();

        if (target == null)
            throw new IllegalArgumentException("Stat Task " + taskId + " has no valid target");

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

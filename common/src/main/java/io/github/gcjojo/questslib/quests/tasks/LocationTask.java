package io.github.gcjojo.questslib.quests.tasks;

import com.mojang.datafixers.util.Either;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.gcjojo.questslib.QuestsLib;
import io.github.gcjojo.questslib.quests.QuestTask;
import io.github.gcjojo.questslib.quests.enums.LocationTaskType;
import io.github.gcjojo.questslib.quests.enums.TaskType;
import io.github.gcjojo.questslib.quests.serialization.QuestCodecs;
import lombok.Getter;
import lombok.Setter;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.levelgen.structure.Structure;
import org.jetbrains.annotations.NotNull;

import java.util.Optional;
import java.util.concurrent.atomic.AtomicBoolean;

@Getter
public class LocationTask extends QuestTask {
    public static final ResourceLocation TYPE_ID = QuestsLib.id("location");

    Either<ResourceLocation, LocationTagTarget> locationTarget;
    LocationTaskType locationTaskType;

    public static final MapCodec<LocationTask> CODEC = RecordCodecBuilder.<LocationTask>mapCodec(instance -> instance.group(
                    TaskInfo.MAP_CODEC.forGetter(LocationTask::getInfo),
                    LocationTaskType.CODEC.optionalFieldOf("location_type", LocationTaskType.None).forGetter(LocationTask::getLocationTaskType),
                    QuestCodecs.ID_OR_TAG.fieldOf("location").forGetter(LocationTask::getLocationString))
            .apply(instance, LocationTask::new)).validate(task -> task.getLocationTarget() != null
            ? DataResult.success(task)
            : DataResult.error(() -> "Location Task " + task.getTaskId() + " has no valid target."));

    public static final StreamCodec<RegistryFriendlyByteBuf, LocationTask> STREAM_CODEC = StreamCodec.composite(
            TaskInfo.STREAM_CODEC, LocationTask::getInfo,
            LocationTaskType.STREAM_CODEC, LocationTask::getLocationTaskType,
            ByteBufCodecs.STRING_UTF8, LocationTask::getLocationString,
            LocationTask::new
    );

    public LocationTask(TaskInfo info, LocationTaskType type, String location) {
        super(info);
        locationTaskType = type;
        this.locationTarget = parseTarget(locationTaskType, location);
    }

    private static Either<ResourceLocation, LocationTagTarget> parseTarget(LocationTaskType type, String location) {
        if (!location.startsWith("#"))
            return Either.left(ResourceLocation.parse(location));

        ResourceLocation tagId = ResourceLocation.parse(location.substring(1));
        return switch (type) {
            case Biome -> Either.right(new LocationTagTarget.BiomeTarget(TagKey.create(Registries.BIOME, tagId)));
            case Structure ->
                    Either.right(new LocationTagTarget.StructureTarget(TagKey.create(Registries.STRUCTURE, tagId)));
            case None -> null;
        };
    }

    @Override
    public ResourceLocation getTypeId() {
        return TYPE_ID;
    }

    public String getLocationString() {
        return locationTarget.map(
                ResourceLocation::toString,
                tag -> "#" + switch (tag) {
                    case LocationTagTarget.BiomeTarget biome -> biome.value().location();
                    case LocationTagTarget.StructureTarget structure -> structure.value().location();
                }
        );
    }

    public boolean locationMatch(ServerLevel level, ResourceLocation location) {
        AtomicBoolean matches = new AtomicBoolean(false);
        locationTarget.ifLeft(target -> {
            matches.set(location.equals(target));
        });

        locationTarget.ifRight(target -> {
            Optional<ResourceKey<? extends Registry<?>>> registryKeyOpt = Optional.empty();
            if (locationTaskType == LocationTaskType.Biome)
                registryKeyOpt = Optional.of(Registries.BIOME);
            else if (locationTaskType == LocationTaskType.Structure)
                registryKeyOpt = Optional.of(Registries.STRUCTURE);

            registryKeyOpt.ifPresent(registryKey -> {
                if (target instanceof LocationTagTarget.BiomeTarget(TagKey<Biome> value)) {
                    var currentKey = ResourceKey.create(Registries.BIOME, location);
                    var registry = level.registryAccess().registryOrThrow(Registries.BIOME);
                    matches.set(registry.getHolder(currentKey)
                            .map(holder -> holder.is(value))
                            .orElse(false));
                } else if (target instanceof LocationTagTarget.StructureTarget(TagKey<Structure> value)) {
                    var currentKey = ResourceKey.create(Registries.STRUCTURE, location);
                    var registry = level.registryAccess().registryOrThrow(Registries.STRUCTURE);
                    matches.set(registry.getHolder(currentKey)
                            .map(holder -> holder.is(value))
                            .orElse(false));
                }
            });

        });

        return matches.get();
    }

    @Override
    public TaskType getTaskType() {
        return TaskType.Location;
    }

    public sealed interface LocationTagTarget {
        record BiomeTarget(TagKey<Biome> value) implements LocationTagTarget {
        }

        record StructureTarget(TagKey<Structure> value) implements LocationTagTarget {
        }
    }

    @Getter
    @Setter
    public static class LocationTaskData extends QuestTaskData<LocationTask> {
        boolean hasVisitedLocation = false;

        public LocationTaskData(@NotNull LocationTask parentTask) {
            super(parentTask);
        }

        @Override
        public float getProgression() {
            return hasVisitedLocation ? 1.0f : 0.0f;
        }

        @Override
        public CompoundTag serialize() {
            CompoundTag nbt = new CompoundTag();
            nbt.putBoolean("HasVisitedLocation", hasVisitedLocation);
            return nbt;
        }

        @Override
        public void deserialize(CompoundTag nbt) {
            if (nbt.contains("HasVisitedLocation"))
                hasVisitedLocation = nbt.getBoolean("HasVisitedLocation");
        }
    }
}

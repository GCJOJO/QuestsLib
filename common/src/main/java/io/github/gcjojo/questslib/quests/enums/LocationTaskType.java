package io.github.gcjojo.questslib.quests.enums;

import com.mojang.serialization.Codec;
import io.github.gcjojo.questslib.QuestsLib;
import lombok.Getter;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.util.StringRepresentable;
import org.jetbrains.annotations.NotNull;

public enum LocationTaskType implements StringRepresentable {
    None("none"),
    Biome("biome"),
    Structure("structure");

    private final @Getter String typeString;

    public static final Codec<LocationTaskType> CODEC = StringRepresentable.fromEnum(LocationTaskType::values);

    public static final StreamCodec<RegistryFriendlyByteBuf, LocationTaskType> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.STRING_UTF8, LocationTaskType::getTypeString,
            LocationTaskType::fromId
    );

    LocationTaskType(String typeString) {
        this.typeString = typeString;
    }

    public static LocationTaskType fromId(String id) {
        for (LocationTaskType type : values()) {
            if (type.typeString.equals(id)) return type;
        }
        QuestsLib.getLogger().error("Location Task Type Unknow {}", id);
        return None;
    }

    @Override
    public @NotNull String getSerializedName() {
        return typeString;
    }
}

package io.github.gcjojo.questslib.quests.enums;

import io.github.gcjojo.questslib.QuestsLib;
import lombok.Getter;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

public enum LocationTaskType {
    None("none"),
    Biome("biome"),
    Structure("structure");

    private final @Getter String typeString;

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

}

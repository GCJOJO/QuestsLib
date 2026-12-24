package io.github.gcjojo.questslib.quests.enums;

import io.github.gcjojo.questslib.QuestsLib;
import lombok.Getter;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

public enum StatTaskType {
    None("none"),
    Item("item"),
    Craft("craft"),
    PlacedBlocks("placed_blocks"),
    BrokenBlocks("broken_blocks"),
    KilledMobs("killed_mobs");

    public static final StreamCodec<RegistryFriendlyByteBuf, StatTaskType> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.STRING_UTF8, StatTaskType::getTypeString,
            StatTaskType::fromId
    );

    private final @Getter String typeString;

    StatTaskType(String typeString) {
        this.typeString = typeString;
    }

    public static StatTaskType fromId(String id) {
        for (StatTaskType type : values()) {
            if (type.typeString.equals(id)) return type;
        }
        QuestsLib.getLogger().error("StatTask Type Unknow {}", id);
        return None;
    }
}

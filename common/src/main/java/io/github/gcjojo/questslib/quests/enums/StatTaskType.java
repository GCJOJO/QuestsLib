package io.github.gcjojo.questslib.quests.enums;

import com.mojang.serialization.Codec;
import io.github.gcjojo.questslib.QuestsLib;
import lombok.Getter;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.util.StringRepresentable;
import org.jetbrains.annotations.NotNull;

public enum StatTaskType implements StringRepresentable {
    None("none"),
    Item("item"),
    Craft("craft"),
    PlacedBlocks("placed_blocks"),
    BrokenBlocks("broken_blocks"),
    KilledMobs("killed_mobs");

    public static final Codec<StatTaskType> CODEC = StringRepresentable.fromEnum(StatTaskType::values);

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

    @Override
    public @NotNull String getSerializedName() {
        return typeString;
    }
}

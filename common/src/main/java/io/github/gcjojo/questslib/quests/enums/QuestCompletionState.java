package io.github.gcjojo.questslib.quests.enums;

import com.mojang.serialization.Codec;
import io.github.gcjojo.questslib.QuestsLib;
import lombok.Getter;
import net.minecraft.util.StringRepresentable;
import org.jetbrains.annotations.NotNull;

public enum QuestCompletionState implements StringRepresentable {
    None("none"),
    Started("started"),
    Completed("completed");

    private final @Getter String stateString;

    public static final Codec<QuestCompletionState> CODEC = StringRepresentable.fromEnum(QuestCompletionState::values);

    QuestCompletionState(String stateString) {
        this.stateString = stateString;
    }

    public static QuestCompletionState fromId(String id) {
        for (QuestCompletionState state : values()) {
            if (state.stateString.equals(id)) return state;
        }
        QuestsLib.getLogger().error("StatTask Type Unknow {}", id);
        return None;
    }

    @Override
    public @NotNull String getSerializedName() {
        return stateString;
    }
}

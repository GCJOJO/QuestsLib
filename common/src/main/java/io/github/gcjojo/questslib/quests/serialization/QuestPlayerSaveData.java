package io.github.gcjojo.questslib.quests.serialization;

import io.github.gcjojo.liblib.utils.PlayerSaveData;
import io.github.gcjojo.questslib.quests.PlayerQuestData;
import io.github.gcjojo.questslib.quests.PlayerTriggerData;
import io.github.gcjojo.questslib.quests.QuestsManager;
import lombok.Getter;
import lombok.Setter;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;

@Getter
@Setter
public class QuestPlayerSaveData extends PlayerSaveData {
    private static final int FORMAT_VERSION = 2;

    QuestsManager.PlayerQuestDataMap questData = new QuestsManager.PlayerQuestDataMap();
    QuestsManager.PlayerTriggerDataMap triggerData = new QuestsManager.PlayerTriggerDataMap();

    @Override
    public CompoundTag serialize() {
        CompoundTag nbt = new CompoundTag();
        nbt.putInt("FormatVersion", FORMAT_VERSION);

        CompoundTag questDataNbt = new CompoundTag();
        questData.forEach((questId, data) -> questDataNbt.put(questId.toString(), data.serialize()));

        CompoundTag triggerDataNbt = new CompoundTag();
        triggerData.forEach((questId, data) -> triggerDataNbt.put(questId.toString(), data.serialize()));

        nbt.put("Quests", questDataNbt);
        nbt.put("Triggers", triggerDataNbt);

        return nbt;
    }

    @Override
    public void deserialize(CompoundTag nbt) {
        if (!nbt.contains("FormatVersion") || nbt.getInt("FormatVersion") == 1) {
            deserializeV1(nbt);
            return;
        }

        switch (nbt.getInt("FormatVersion")) {
            case 2 -> deserializeV2(nbt);
        }
    }

    private void deserializeV1(CompoundTag nbt) {
        nbt.getAllKeys().forEach(questIdString -> {
            ResourceLocation questId = ResourceLocation.tryParse(questIdString);
            PlayerQuestData data = PlayerQuestData.deserialize(questId, nbt.getCompound(questIdString));
            questData.putIfAbsent(questId, data);
        });
    }

    private void deserializeV2(CompoundTag nbt) {
        nbt.getCompound("Quests").getAllKeys().forEach(questIdString -> {
            ResourceLocation questId = ResourceLocation.tryParse(questIdString);
            PlayerQuestData data = PlayerQuestData.deserialize(questId, nbt.getCompound("Quests").getCompound(questIdString));
            questData.putIfAbsent(questId, data);
        });
        CompoundTag triggersNbt = nbt.getCompound("Triggers");
        triggersNbt.getAllKeys().forEach(key -> {
            ResourceLocation id = ResourceLocation.tryParse(key);
            if (id == null) return;
            triggerData.put(id, PlayerTriggerData.deserialize(id, triggersNbt.getCompound(key)));
        });
    }
}

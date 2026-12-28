package io.github.gcjojo.questslib.quests.conditions;

import com.mojang.serialization.DataResult;
import com.mojang.serialization.MapCodec;
import net.minecraft.resources.ResourceLocation;

import java.util.HashMap;
import java.util.Map;

public class QuestConditions {
    private static final Map<ResourceLocation, MapCodec<? extends QuestCondition>> CODECS = new HashMap<>();

    public static void register(ResourceLocation typeId, MapCodec<? extends QuestCondition> codec) {
        CODECS.putIfAbsent(typeId, codec);
    }

    public static DataResult<MapCodec<? extends QuestCondition>> getCodec(ResourceLocation typeId) {
        MapCodec<? extends QuestCondition> codec = CODECS.get(typeId);
        return codec != null
                ? DataResult.success(codec)
                : DataResult.error(() -> "Unknown condition type " + typeId);
    }

    public static void registerDefaults() {
        register(QuestStateCondition.TYPE_ID, QuestStateCondition.CODEC);
        register(LevelCondition.TYPE_ID, LevelCondition.CODEC);
        register(AnyCondition.TYPE_ID, AnyCondition.CODEC);
        register(AllCondition.TYPE_ID, AllCondition.CODEC);
        register(NotCondition.TYPE_ID, NotCondition.CODEC);
        register(AdvancementCondition.TYPE_ID, AdvancementCondition.CODEC);
        register(PredicateCondition.TYPE_ID, PredicateCondition.CODEC);
    }
}

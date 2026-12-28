package io.github.gcjojo.questslib.quests.serialization;

import com.mojang.serialization.Codec;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.ResourceLocation;

public class QuestCodecs {
    public static final Codec<Component> TRANSLATABLE = Codec.STRING.xmap(
            Component::translatable,
            component -> component.getContents() instanceof TranslatableContents contents
                    ? contents.getKey()
                    : component.getString());

    public static final Codec<String> ID_OR_TAG = Codec.STRING.validate(target ->
            ResourceLocation.read(target.startsWith("#") ? target.substring(1) : target).map(id -> target));
}

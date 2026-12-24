package io.github.gcjojo.questslib.network.packets;

import io.github.gcjojo.questslib.QuestsLib;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

public record OpenQuestsScreen() implements CustomPacketPayload {
    public static final Type<OpenQuestsScreen> TYPE = new Type<>(ResourceLocation.tryBuild(QuestsLib.MOD_ID, "open_quests_screen"));

    public static final StreamCodec<RegistryFriendlyByteBuf, OpenQuestsScreen> STREAM_CODEC = StreamCodec.unit(new OpenQuestsScreen());

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}

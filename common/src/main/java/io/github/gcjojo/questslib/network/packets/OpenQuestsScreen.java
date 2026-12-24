package io.github.gcjojo.questslib.network.packets;

import io.github.gcjojo.questslib.QuestsLib;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

public record OpenQuestsScreen() implements CustomPacketPayload {
    public static final Type<OpenQuestsScreen> TYPE = new Type<>(QuestsLib.id("open_quests_screen"));

    public static final StreamCodec<RegistryFriendlyByteBuf, OpenQuestsScreen> STREAM_CODEC = StreamCodec.unit(new OpenQuestsScreen());

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}

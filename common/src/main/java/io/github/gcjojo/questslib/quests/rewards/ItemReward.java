package io.github.gcjojo.questslib.quests.rewards;

import com.google.gson.JsonObject;
import io.github.gcjojo.liblib.utils.MathUtils;
import io.github.gcjojo.questslib.QuestsLib;
import lombok.Getter;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

@Getter
public class ItemReward extends QuestReward {
    public static final ResourceLocation TYPE_ID = QuestsLib.id("item");

    ResourceLocation itemId;
    int amount = 0;

    public static final StreamCodec<RegistryFriendlyByteBuf, ItemReward> STREAM_CODEC = StreamCodec.composite(
            ResourceLocation.STREAM_CODEC, ItemReward::getItemId,
            ByteBufCodecs.VAR_INT, ItemReward::getAmount,
            ItemReward::new
    );

    public ItemReward(JsonObject json) {
        super(json);
        if (json.has("item"))
            itemId = ResourceLocation.tryParse(json.get("item").getAsString());
        if (json.has("amount"))
            amount = MathUtils.clamp(json.get("amount").getAsInt(), 0, 64);

        if (itemId == null)
            throw new IllegalArgumentException("Item reward has no valid item");
    }

    protected ItemReward(ResourceLocation itemId, int amount) {
        super(new JsonObject());
        this.itemId = itemId;
        this.amount = amount;
    }

    @Override
    public ResourceLocation getTypeId() {
        return TYPE_ID;
    }

    @Override
    public void rewardPlayer(Player player) {
        if (player.level().isClientSide()) return;
        if (!(player instanceof ServerPlayer serverPlayer)) return;

        Inventory playerInv = player.getInventory();
        ServerLevel level = (ServerLevel) serverPlayer.level();
        level.registryAccess().registry(Registries.ITEM).ifPresent(registry -> {
            Item item = registry.get(itemId);
            if (item == null) return;

            ItemStack stack = new ItemStack(item, amount);
            if (playerInv.getFreeSlot() == -1)
                player.drop(stack, false);
            else
                playerInv.add(stack);
        });
    }
}

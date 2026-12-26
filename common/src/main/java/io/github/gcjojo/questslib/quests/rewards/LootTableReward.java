package io.github.gcjojo.questslib.quests.rewards;

import com.google.gson.JsonObject;
import io.github.gcjojo.questslib.QuestsLib;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import lombok.Getter;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;

@Getter
public class LootTableReward extends QuestReward {
    public static final ResourceLocation TYPE_ID = QuestsLib.id("loot_table");

    public ResourceLocation lootTableId;
    public int maxGivenStacks = -1;

    public static final StreamCodec<RegistryFriendlyByteBuf, LootTableReward> STREAM_CODEC = StreamCodec.composite(
            ResourceLocation.STREAM_CODEC, LootTableReward::getLootTableId,
            ByteBufCodecs.VAR_INT, LootTableReward::getMaxGivenStacks,
            LootTableReward::new
    );

    public LootTableReward(JsonObject json) {
        super(json);

        if (json.has("loot_table"))
            lootTableId = ResourceLocation.tryParse(json.get("loot_table").getAsString());
        if (json.has("max_given_stacks"))
            maxGivenStacks = json.get("max_given_stacks").getAsInt();

        if (lootTableId == null)
            throw new IllegalArgumentException("Loot Table reward has no valid item");
    }

    protected LootTableReward(ResourceLocation lootTableId, int maxGivenStacks) {
        super(new JsonObject());
        this.lootTableId = lootTableId;
        this.maxGivenStacks = maxGivenStacks;
    }

    @Override
    public ResourceLocation getTypeId() {
        return TYPE_ID;
    }

    @Override
    public void rewardPlayer(Player player) {
        if (!(player instanceof ServerPlayer serverPlayer))
            return;

        ServerLevel level = serverPlayer.serverLevel();
        Inventory playerInv = player.getInventory();
        LootTable lootTable = level.getServer().reloadableRegistries().getLootTable(ResourceKey.create(Registries.LOOT_TABLE, lootTableId));

        if (lootTable == LootTable.EMPTY) {
            QuestsLib.getLogger().warn("{} is an invalid loot table ", lootTableId);
            return;
        }

        var builder = new LootParams.Builder(level).withParameter(LootContextParams.ORIGIN, player.position());
        var givenItems = lootTable.getRandomItems(builder.create(LootContextParamSets.COMMAND));

        if (maxGivenStacks >= 1)
            givenItems = new ObjectArrayList<>(givenItems.stream().limit(maxGivenStacks).toList());

        givenItems.forEach(stack -> {
            if (playerInv.getFreeSlot() == -1)
                player.drop(stack, false);
            else
                playerInv.add(stack);
        });
    }
}

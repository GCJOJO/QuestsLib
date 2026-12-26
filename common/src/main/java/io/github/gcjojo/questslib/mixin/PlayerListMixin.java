package io.github.gcjojo.questslib.mixin;

import io.github.gcjojo.questslib.quests.QuestsManager;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.players.PlayerList;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.List;

@Mixin(PlayerList.class)
public class PlayerListMixin {
    @Shadow
    @Final
    private List<ServerPlayer> players;

    @Inject(method = "saveAll", at = @At("HEAD"))
    private void questslib$saveQuests(CallbackInfo ci) {
        players.forEach(QuestsManager::savePlayerData);
    }
}

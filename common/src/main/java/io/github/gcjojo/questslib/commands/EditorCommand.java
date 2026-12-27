package io.github.gcjojo.questslib.commands;

import dev.architectury.networking.NetworkManager;
import io.github.gcjojo.liblib.commands.Commands.GameMasterOnly;
import io.github.gcjojo.questslib.QuestsLib;
import io.github.gcjojo.questslib.editor.EditorServer;
import io.github.gcjojo.questslib.network.packets.OpenEditor;
import net.minecraft.Util;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import org.incendo.cloud.annotations.Command;

public class EditorCommand {
    @Command("quests editor")
    @GameMasterOnly
    public void openEditor(CommandSourceStack source) {
        MinecraftServer server = source.getServer();
        ServerPlayer player = source.getPlayer();

        // The world runs in the game of its owner, everyone else goes through their connection to the server
        if (player != null && !server.isSingleplayerOwner(player.getGameProfile())) {
            openRemotely(source, player);
            return;
        }

        try {
            String url = EditorServer.open(server);
            if (player == null) {
                source.sendSystemMessage(Component.literal("Quest editor, only from the computer of the server: " + url));
            } else {
                Util.getPlatform().openUri(url);
                source.sendSystemMessage(EditorServer.openedMessage(url));
            }
        } catch (Exception e) {
            QuestsLib.printException("Couldn't start the quest editor", e);
            source.sendFailure(Component.literal("Couldn't start the quest editor: " + e.getMessage()));
        }
    }

    private static void openRemotely(CommandSourceStack source, ServerPlayer player) {
        // The source can have more rights than the player, with /execute as
        if (!player.hasPermissions(Commands.LEVEL_GAMEMASTERS))
            source.sendFailure(Component.literal(player.getScoreboardName() + " is not allowed to edit the quests."));
        else if (!NetworkManager.canPlayerReceive(player, OpenEditor.TYPE))
            source.sendFailure(Component.literal("The quest editor needs the same version of QuestsLib in the game of " + player.getScoreboardName() + "."));
        else NetworkManager.sendToPlayer(player, new OpenEditor());
    }
}

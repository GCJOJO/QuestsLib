package io.github.gcjojo.questslib.commands;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.context.CommandContext;
import io.github.gcjojo.questslib.QuestsLib;
import io.github.gcjojo.questslib.editor.EditorServer;
import net.minecraft.ChatFormatting;
import net.minecraft.Util;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

public class EditorCommand {
    /** Brigadier merges this with the other /quests commands. */
    public static void registerCommand(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("quests")
                .then(Commands.literal("editor")
                        .requires(source -> source.hasPermission(Commands.LEVEL_GAMEMASTERS))
                        .executes(EditorCommand::openEditor)));
    }

    private static int openEditor(CommandContext<CommandSourceStack> context) {
        CommandSourceStack source = context.getSource();
        MinecraftServer server = source.getServer();
        ServerPlayer player = source.getPlayer();

        // The link only works on the computer running the server
        if (player != null && !server.isSingleplayerOwner(player.getGameProfile())) {
            source.sendFailure(Component.literal("The quest editor can only be opened by the owner of the world, or from the server console."));
            return 0;
        }

        try {
            String url = EditorServer.open(server);
            if (player == null) {
                source.sendSystemMessage(Component.literal("Quest editor: " + url));
            } else {
                Util.getPlatform().openUri(url);
                source.sendSystemMessage(Component.literal("Quest editor opened in your browser. Click here to open it again.")
                        .withStyle(style -> style.withColor(ChatFormatting.GREEN).withClickEvent(new ClickEvent(ClickEvent.Action.OPEN_URL, url))));
            }
            return Command.SINGLE_SUCCESS;
        } catch (Exception e) {
            QuestsLib.printException("Couldn't start the quest editor", e);
            source.sendFailure(Component.literal("Couldn't start the quest editor: " + e.getMessage()));
            return 0;
        }
    }
}

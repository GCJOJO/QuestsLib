package io.github.gcjojo.questslib.fabric;

import io.github.gcjojo.questslib.QuestsLib;
import net.fabricmc.api.ModInitializer;
import net.minecraft.commands.CommandSourceStack;
import org.incendo.cloud.execution.ExecutionCoordinator;
import org.incendo.cloud.fabric.FabricServerCommandManager;

public final class QuestslibFabric implements ModInitializer {
    @Override
    public void onInitialize() {
        // This code runs as soon as Minecraft is in a mod-load-ready state.
        // However, some things (like resources) may still be uninitialized.
        // Proceed with mild caution.

        // Run our common setup.
        QuestsLib.init();
        FabricServerCommandManager<CommandSourceStack> commandManager =
                FabricServerCommandManager.createNative(ExecutionCoordinator.simpleCoordinator());

        QuestsLib.registerCommands(commandManager);
    }
}

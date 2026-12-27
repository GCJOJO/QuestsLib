package io.github.gcjojo.questslib.neoforge;

import dev.architectury.utils.Env;
import dev.architectury.utils.EnvExecutor;
import io.github.gcjojo.questslib.QuestsLib;
import io.github.gcjojo.questslib.QuestsLibClient;
import net.minecraft.commands.CommandSourceStack;
import net.neoforged.fml.common.Mod;
import org.incendo.cloud.SenderMapper;
import org.incendo.cloud.execution.ExecutionCoordinator;
import org.incendo.cloud.neoforge.NeoForgeServerCommandManager;


@Mod(QuestsLib.MOD_ID)
public final class QuestslibNeoForge {

    public QuestslibNeoForge() {
        // Run our common setup.
        QuestsLib.init();
        EnvExecutor.runInEnv(Env.CLIENT, () -> QuestsLibClient::initClient);

        NeoForgeServerCommandManager<CommandSourceStack> commandManager =
                new NeoForgeServerCommandManager<>(ExecutionCoordinator.simpleCoordinator(), SenderMapper.identity());

        QuestsLib.registerCommands(commandManager);
    }
}

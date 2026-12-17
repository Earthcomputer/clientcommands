package net.earthcomputer.clientcommands.command;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.tree.LiteralCommandNode;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;

import static net.earthcomputer.clientcommands.command.ClientCommandHelper.*;

// Might be implemented later
public class PlayerInfoCommand {
    public static void register(CommandDispatcher<FabricClientCommandSource> dispatcher) {
        LiteralCommandNode<FabricClientCommandSource> cplayerinfo = dispatcher.register(command("playerinfo"));
    }
}

package net.earthcomputer.clientcommands.command;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.CommandDispatcher;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;

import static net.earthcomputer.clientcommands.command.ClientCommandHelper.*;

public class ShrugCommand {

    public static void register(CommandDispatcher<FabricClientCommandSource> dispatcher) {
        dispatcher.register(command("shrug")
            .executes(ctx -> shrug(ctx.getSource())));
    }

    private static int shrug(FabricClientCommandSource source) {
        ClientPacketListener packetListener = Minecraft.getInstance().getConnection();
        if (packetListener != null) {
            packetListener.sendChat("¯\\_(ツ)_/¯");
        }
        return Command.SINGLE_SUCCESS;
    }

}

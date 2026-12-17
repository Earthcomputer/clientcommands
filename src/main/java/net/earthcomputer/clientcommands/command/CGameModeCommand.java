package net.earthcomputer.clientcommands.command;

import com.mojang.authlib.GameProfile;
import com.mojang.brigadier.Command;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.exceptions.SimpleCommandExceptionType;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.GameType;

import java.util.Set;
import java.util.stream.Collectors;

import static dev.xpple.clientarguments.arguments.CStringRepresentableArgument.*;
import static dev.xpple.clientarguments.arguments.CGameProfileArgument.*;
import static net.earthcomputer.clientcommands.command.ClientCommandHelper.*;
import static net.fabricmc.fabric.api.client.command.v2.ClientCommands.*;

public class CGameModeCommand {

    private static final SimpleCommandExceptionType PLAYER_NOT_FOUND_EXCEPTION = new SimpleCommandExceptionType(Component.translatable("commands.cgamemode.playerNotFound"));

    public static void register(CommandDispatcher<FabricClientCommandSource> dispatcher) {
        dispatcher.register(command("gamemode")
            .then(literal("query")
                .then(argument("player", gameProfile(true))
                    .executes(ctx -> getPlayerGameMode(ctx.getSource(), getSingleProfileArgument(ctx, "player")))))
            .then(literal("list")
                .then(argument("gameMode", enumArg(GameType.class))
                    .executes(ctx -> listWithGameMode(ctx.getSource(), getStringRepresentable(ctx, "gameMode"))))));
    }

    private static int getPlayerGameMode(FabricClientCommandSource source, GameProfile player) throws CommandSyntaxException {
        PlayerInfo playerInfo = source.getClient().getConnection().getPlayerInfo(player.id());
        if (playerInfo == null) {
            throw PLAYER_NOT_FOUND_EXCEPTION.create();
        }

        source.sendFeedback(Component.translatable("commands.cgamemode.playerGameMode", playerInfo.getProfile().name(), playerInfo.getGameMode().getShortDisplayName()));
        return Command.SINGLE_SUCCESS;
    }

    private static int listWithGameMode(FabricClientCommandSource source, GameType gameMode) {
        Set<PlayerInfo> playersWithGameMode = source.getClient().getConnection().getOnlinePlayers().stream()
            .filter(p -> p.getGameMode() == gameMode)
            .collect(Collectors.toSet());

        if (playersWithGameMode.isEmpty()) {
            source.sendFeedback(Component.translatable("commands.cgamemode.noneWithGameMode", gameMode.getShortDisplayName()));
        } else {
            source.sendFeedback(Component.translatable("commands.cgamemode.listWithGameMode", gameMode.getShortDisplayName()));
            playersWithGameMode.forEach(p -> source.sendFeedback(Component.literal(p.getProfile().name())));
        }

        return playersWithGameMode.size();
    }
}

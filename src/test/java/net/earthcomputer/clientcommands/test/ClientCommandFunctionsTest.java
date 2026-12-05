package net.earthcomputer.clientcommands.test;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.earthcomputer.clientcommands.ClientCommands;
import net.earthcomputer.clientcommands.features.ClientCommandFunctions;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.minecraft.SharedConstants;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.Bootstrap;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static net.fabricmc.fabric.api.client.command.v2.ClientCommands.*;

public final class ClientCommandFunctionsTest {
    @Test
    public void testParseErrorLocation() throws IOException, CommandSyntaxException {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        var dispatcher = new CommandDispatcher<FabricClientCommandSource>();
        Path directory = Files.createDirectories(ClientCommands.CONFIG_DIR.resolve("functions"));
        Path file = Files.createTempFile(directory, "parse-error-", ".mcfunction");
        String function = file.getFileName().toString().replace(".mcfunction", "");
        try {
            for (String command : new String[]{"/unknown", "unknown"}) {
                Files.writeString(file, "# comment\n\n" + command);
                var exception = Assertions.assertThrows(CommandSyntaxException.class,
                    () -> ClientCommandFunctions.executeFunction(dispatcher, null, function, count -> {}));
                var reason = Commands.getParseException(dispatcher.parse(command, (FabricClientCommandSource) null));
                Assertions.assertNotNull(reason);
                Assertions.assertEquals(Component.translatable("commands.cfunction.parseError", function, 3, reason.getMessage()), exception.getRawMessage());
            }
            dispatcher.register(literal("valid").executes(context -> 1));
            Files.writeString(file, "valid");
            Assertions.assertEquals(1, ClientCommandFunctions.executeFunction(dispatcher, null, function, count -> {}));
        } finally {
            Files.delete(file);
        }
        var missing = Assertions.assertThrows(CommandSyntaxException.class,
            () -> ClientCommandFunctions.executeFunction(dispatcher, null, function, count -> {}));
        Assertions.assertEquals(Component.translatable("arguments.function.unknown", function), missing.getRawMessage());
    }
}

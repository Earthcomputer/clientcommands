// CHECKSTYLE:OFF: AvoidStarImport allow commands to be wildcard imported
package net.earthcomputer.clientcommands;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.StringReader;
import com.mojang.brigadier.tree.LiteralCommandNode;
import com.mojang.logging.LogUtils;
import dev.xpple.betterconfig.api.BetterConfigAPI;
import dev.xpple.betterconfig.api.ModConfigBuilder;
import dev.xpple.betterconfig.api.ModConfigSide;
import dev.xpple.simplewaypoints.api.SimpleWaypointsAPI;
import net.earthcomputer.clientcommands.command.*;
import net.earthcomputer.clientcommands.event.ClientConnectionEvents;
import net.earthcomputer.clientcommands.features.ChorusManipulation;
import net.earthcomputer.clientcommands.features.CommandExecutionCustomPayload;
import net.earthcomputer.clientcommands.features.EnchantmentCracker;
import net.earthcomputer.clientcommands.features.FishingCracker;
import net.earthcomputer.clientcommands.features.PlayerRandCracker;
import net.earthcomputer.clientcommands.features.Relogger;
import net.earthcomputer.clientcommands.features.ServerBrandManager;
import net.earthcomputer.clientcommands.features.ServerPermissions;
import net.earthcomputer.clientcommands.features.Waypoints;
import net.earthcomputer.clientcommands.render.RenderQueue;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.commands.CommandBuildContext;
import org.slf4j.Logger;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Calendar;
import java.util.HashSet;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

public class ClientCommands implements ClientModInitializer {
    private static final Logger LOGGER = LogUtils.getLogger();
    public static final Path CONFIG_DIR = FabricLoader.getInstance().getConfigDir().resolve("clientcommands");
    private static final Set<String> clientcommandsCommands = new HashSet<>();
    private static final Set<String> COMMANDS_TO_NOT_SEND_TO_SERVER = Set.of("we", "note"); // could contain private information

    public static boolean scrambleWindowTitle = false;

    private static final Set<String> CHAT_COMMAND_USERS = Set.of(
        "b793c3b9-425f-4dd8-a056-9dec4d835e24", // wsb
        "0071ccd7-467f-4e71-8237-cb15f229a1ff", // 8YX
        "c3bca648-b8ce-491d-bf6a-36bb42c5a70b" // Y99
    );

    @Override
    public void onInitializeClient() {
        RenderQueue.register();

        setupScrambleWindowTitle();

        // Config
        try {
            Files.createDirectories(CONFIG_DIR);
        } catch (IOException e) {
            LOGGER.error("Failed to create config dir", e);
        }

        new ModConfigBuilder<>("clientcommands", Configs.class).setSide(ModConfigSide.CLIENT).build();
        ClientConnectionEvents.DISCONNECT.register(() -> {
            if (!Relogger.isRelogging) {
                BetterConfigAPI.getInstance().getModConfig("clientcommands").resetTemporaryConfigs();
            }
        });

        Waypoints.migrateWaypoints();
        SimpleWaypointsAPI.getInstance().registerCommandAlias("cwaypoint");

        // Registration
        PayloadTypeRegistry.serverboundPlay().register(CommandExecutionCustomPayload.TYPE, CommandExecutionCustomPayload.CODEC);
        CreativeTabCommand.registerCreativeTabs();

        // Events
        ClientCommandRegistrationCallback.EVENT.register(ClientCommands::registerCommands);
        ChorusManipulation.registerEvents();
        Donate.registerEvents();
        FindItemCommand.registerEvents();
        EnchantmentCracker.registerEvents();
        FishingCracker.registerEvents();
        PlayerRandCracker.registerEvents();
        ServerBrandManager.registerEvents();
        ServerPermissions.registerEvents();
    }

    private static void setupScrambleWindowTitle() {
        // can't set this up during class initializer, because Minecraft.getInstance() is null during automated tests
        String playerUUID = String.valueOf(Minecraft.getInstance().getUser().getProfileId());

        Set<String> victims = Set.of(
            "fa68270b-1071-46c6-ac5c-6c4a0b777a96", // Earthcomputer
            "d4557649-e553-413e-a019-56d14548df96", // Azteched
            "8dc3d945-cf90-47c1-a122-a576319d05a7", // samnrad
            "c5d72740-cabc-42d1-b789-27859041d553", // allocator
            "e4093360-a200-4f99-aa13-be420b8d9a79", // Rybot666
            "083fb87e-c9e4-4489-8fb7-a45b06bfca90", // Kerbaras
            "973e8f6e-2f51-4307-97dc-56fdc71d194f" // KatieTheQt
        );

        scrambleWindowTitle = victims.contains(playerUUID) || Boolean.getBoolean("clientcommands.scrambleWindowTitle");
    }

    private static Set<String> getCommands(CommandDispatcher<?> dispatcher) {
        return dispatcher.getRoot().getChildren().stream().flatMap(node -> node instanceof LiteralCommandNode<?> literal ? Stream.of(literal.getLiteral()) : Stream.empty()).collect(Collectors.toSet());
    }

    public static void sendCommandExecutionToServer(String command) {
        StringReader reader = new StringReader(command);
        reader.skipWhitespace();
        String theCommand = reader.readUnquotedString();
        if (clientcommandsCommands.contains(theCommand) && !isCommandNotToSendToServer(theCommand)) {
            if (ClientPlayNetworking.canSend(CommandExecutionCustomPayload.TYPE)) {
                ClientPlayNetworking.send(new CommandExecutionCustomPayload(command));
            }
        }
    }

    private static boolean isCommandNotToSendToServer(String commandName) {
        String prefix = Configs.getCommandPrefix();
        return commandName.startsWith(prefix) && COMMANDS_TO_NOT_SEND_TO_SERVER.contains(commandName.substring(prefix.length()));
    }

    public static boolean isClientcommandsCommand(String commandName) {
        return clientcommandsCommands.contains(commandName);
    }

    public static void registerCommands(CommandDispatcher<FabricClientCommandSource> dispatcher, CommandBuildContext context) {
        Set<String> existingCommands = getCommands(dispatcher);

        // alias the config command if the prefix has changed
        if (!"c".equals(Configs.getCommandPrefix())) {
            // workaround https://github.com/Mojang/brigadier/issues/46 by registering subcommand now
            var cconfig = dispatcher.register(net.fabricmc.fabric.api.client.command.v2.ClientCommands.literal("cconfig")
                .then(net.fabricmc.fabric.api.client.command.v2.ClientCommands.literal("clientcommands")));
            dispatcher.register(ClientCommandHelper.command("config").redirect(cconfig));
        }

        AliasCommand.register(dispatcher);
        AreaStatsCommand.register(dispatcher);
        AuditMixinsCommand.register(dispatcher);
        BookCommand.register(dispatcher);
        BuildInfoCommand.register(dispatcher);
        CalcCommand.register(dispatcher);
        CalcStackCommand.register(dispatcher);
        CallbackCommand.register(dispatcher);
        ChessCommand.register(dispatcher);
        CDebugCommand.register(dispatcher);
        CEnchantCommand.register(dispatcher);
        CFunctionCommand.register(dispatcher);
        CGameModeCommand.register(dispatcher);
        CGiveCommand.register(dispatcher);
        ChorusCommand.register(dispatcher);
        ConnectFourCommand.register(dispatcher);
        CParticleCommand.register(dispatcher);
        CPlaySoundCommand.register(dispatcher);
        CrackRNGCommand.register(dispatcher);
        CreativeTabCommand.register(dispatcher);
        CStopSoundCommand.register(dispatcher);
        CTeleportCommand.register(dispatcher);
        CTellRawCommand.register(dispatcher);
        CTimeCommand.register(dispatcher);
        CTitleCommand.register(dispatcher);
        FindBiomeCommand.register(dispatcher);
        FindBlockCommand.register(dispatcher);
        FindCommand.register(dispatcher);
        FindItemCommand.register(dispatcher);
        FishCommand.register(dispatcher);
        FovCommand.register(dispatcher);
        FramerateCommand.register(dispatcher);
        GammaCommand.register(dispatcher);
        GetDataCommand.register(dispatcher);
        GhostBlockCommand.register(dispatcher);
        GlowCommand.register(dispatcher);
        HotbarCommand.register(dispatcher);
        KitCommand.register(dispatcher);
        ListenCommand.register(dispatcher);
        LocatorBarColorCommand.register(dispatcher);
        LookCommand.register(dispatcher);
        MapCommand.register(dispatcher);
        MinesweeperCommand.register(dispatcher);
        MoteCommand.register(dispatcher);
        NoteCommand.register(dispatcher);
        PermissionLevelCommand.register(dispatcher);
        PingCommand.register(dispatcher);
        // PlayerInfoCommand.register(dispatcher);
        PluginsCommand.register(dispatcher);
        PosCommand.register(dispatcher);
        PostEffectCommand.register(dispatcher);
        PredictLootCommand.register(dispatcher);
        RelogCommand.register(dispatcher);
        RenderCommand.register(dispatcher);
        ReplyCommand.register(dispatcher);
        ShrugCommand.register(dispatcher);
        SignSearchCommand.register(dispatcher);
        SnakeCommand.register(dispatcher);
        SnapCommand.register(dispatcher);
        StartupCommand.register(dispatcher);
        TaskCommand.register(dispatcher);
        TicTacToeCommand.register(dispatcher);
        TooltipCommand.register(dispatcher);
        TranslateCommand.register(dispatcher);
        UsageTreeCommand.register(dispatcher);
        UuidCommand.register(dispatcher);
        VarCommand.register(dispatcher);
        WeatherCommand.register(dispatcher);
        WhisperEncryptedCommand.register(dispatcher);
        WikiCommand.register(dispatcher);
        WindowSizeCommand.register(dispatcher);

        Calendar calendar = Calendar.getInstance();
        boolean registerChatCommand = calendar.get(Calendar.MONTH) == Calendar.APRIL && calendar.get(Calendar.DAY_OF_MONTH) == 1;
        registerChatCommand |= CHAT_COMMAND_USERS.contains(String.valueOf(Minecraft.getInstance().getUser().getProfileId()));
        registerChatCommand |= Boolean.getBoolean("clientcommands.debugChatCommand");
        registerChatCommand &= "c".equals(Configs.getCommandPrefix());
        if (registerChatCommand) {
            ChatCommand.register(dispatcher);
        }

        clientcommandsCommands.clear();
        for (String command : getCommands(dispatcher)) {
            if (!existingCommands.contains(command)) {
                clientcommandsCommands.add(command);
            }
        }
    }
}

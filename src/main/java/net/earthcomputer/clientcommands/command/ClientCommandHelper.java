package net.earthcomputer.clientcommands.command;

import com.demonwav.mcdev.annotations.Translatable;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.exceptions.SimpleCommandExceptionType;
import net.earthcomputer.clientcommands.Configs;
import net.earthcomputer.clientcommands.interfaces.IClientSuggestionsProvider;
import net.earthcomputer.clientcommands.server.ClientCommandsServer;
import net.earthcomputer.clientcommands.util.BuildInfo;
import net.fabricmc.fabric.api.client.command.v2.ClientCommands;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.multiplayer.ClientSuggestionContext;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.server.permissions.Permissions;
import net.minecraft.sounds.SoundEvent;

import java.net.URI;
import java.util.Objects;

public class ClientCommandHelper {
    private static final URI WHY_URI = URI.create("https://github.com/Earthcomputer/clientcommands/blob/" + BuildInfo.COMMIT_HASH + "/docs/server_installation.md");
    private static final SimpleCommandExceptionType MUST_BE_INSTALLED_EXCEPTION = new SimpleCommandExceptionType(
        Component.translatable(
            "commands.client.mustBeInstalledOnServer",
            Component.translatable("commands.client.mustBeInstalledOnServer.why")
                .withStyle(style -> style.withUnderlined(true).withClickEvent(new ClickEvent.OpenUrl(WHY_URI)))
        )
    );

    public static void requirePrivileges() throws CommandSyntaxException {
        // Greetings, dear forker! I know there's nothing I can do to stop you nuking this method, and that's okay -
        // the license allows you to. However, I would prefer if you at least used a Mixin to target this method via a
        // different mod rather than forking my mod, that way I still get Modrinth revenue from downloads.

        if (ClientPlayNetworking.canSend(ClientCommandsServer.OptInPayload.TYPE)) {
            return;
        }

        LocalPlayer player = Minecraft.getInstance().player;
        if (player != null && player.permissions().hasPermission(Permissions.COMMANDS_GAMEMASTER)) {
            return;
        }

        throw MUST_BE_INSTALLED_EXCEPTION.create();
    }

    public static LiteralArgumentBuilder<FabricClientCommandSource> command(String name) {
        return ClientCommands.literal(commandName(name));
    }

    public static String commandName(String name) {
        return Configs.getCommandPrefix() + name;
    }

    public static <T> T getFlag(CommandContext<FabricClientCommandSource> ctx, Flag<T> flag) {
        return getFlag(Flag.getActualSource(ctx), flag);
    }

    public static <T> T getFlag(FabricClientCommandSource source, Flag<T> flag) {
        return ((IClientSuggestionsProvider) getSuggestionsProvider(source)).clientcommands_getFlag(flag);
    }

    public static <T> FabricClientCommandSource withFlag(FabricClientCommandSource source, Flag<T> flag, T value) {
        return (FabricClientCommandSource) ((IClientSuggestionsProvider) getSuggestionsProvider(source)).clientcommands_withFlag(flag, value);
    }

    /**
     * Our command source mixins target {@link ClientSuggestionContext}, which is what Fabric API executes client
     * commands with. Other implementations of the API (e.g. Forgified Fabric API on NeoForge, via Sinytra Connector)
     * may execute them with a different source, in which case we fall back to the connection's suggestions provider.
     */
    public static ClientSuggestionContext getSuggestionsProvider(FabricClientCommandSource source) {
        if (source instanceof ClientSuggestionContext suggestionsProvider) {
            return suggestionsProvider;
        }
        return (ClientSuggestionContext) Objects.requireNonNull(source.getClient().getConnection()).getSuggestionsProvider();
    }

    public static void sendError(Component error) {
        sendFeedback(Component.literal("").append(error).withStyle(ChatFormatting.RED));
    }

    public static void sendHelp(Component help) {
        sendFeedback(Component.literal("").append(help).withStyle(ChatFormatting.AQUA));
    }

    public static void sendFeedback(@Translatable String message, Object... args) {
        sendFeedback(Component.translatable(message, args));
    }

    public static void sendFeedback(Component message) {
        Minecraft.getInstance().gui.hud.getChat().addClientSystemMessage(message);
    }

    public static void sendSound(SoundInstance sound) {
        Minecraft.getInstance().getSoundManager().play(sound);
    }

    public static void sendSound(SoundEvent soundEvent) {
        sendSound(SimpleSoundInstance.forUI(Holder.direct(soundEvent), 1.0F, 1.0F));
    }

    public static void sendRequiresRelog() {
        sendFeedback(Component.translatable("commands.client.requiresRelog").withStyle(ChatFormatting.YELLOW));
    }

    public static void sendRequiresRestart() {
        sendFeedback(Component.translatable("commands.client.requiresRestart").withStyle(ChatFormatting.YELLOW));
    }

    public static void addOverlayMessage(Component message, int time) {
        Gui gui = Minecraft.getInstance().gui;
        gui.hud.setOverlayMessage(message, false);
        gui.hud.overlayMessageTime = time;
    }
}

package net.earthcomputer.clientcommands.command;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.earthcomputer.clientcommands.command.arguments.ClientBlockPredicateArgument;
import net.earthcomputer.clientcommands.util.CUtil;
import net.earthcomputer.clientcommands.util.ThrowingPredicate;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.SignBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.SignBlockEntity;
import net.minecraft.world.level.block.entity.SignTextSlot;
import net.minecraft.world.level.block.state.BlockState;

import java.util.regex.Pattern;
import java.util.stream.Collectors;

import static com.mojang.brigadier.arguments.StringArgumentType.*;
import static net.earthcomputer.clientcommands.command.ClientCommandHelper.*;
import static net.earthcomputer.clientcommands.command.arguments.RegexArgument.*;
import static net.fabricmc.fabric.api.client.command.v2.ClientCommands.*;

public class SignSearchCommand {
    public static void register(CommandDispatcher<FabricClientCommandSource> dispatcher) {
        var csignsearch = dispatcher.register(command("signsearch")
            .then(literal("text")
                .then(argument("query", greedyString())
                    .executes(ctx -> FindBlockCommand.findBlock(ctx, Component.translatable("commands.csignsearch.starting"), predicate(getString(ctx, "query"))))))
            .then(literal("regex")
                .then(argument("query", greedyRegex(true))
                    .executes(ctx -> FindBlockCommand.findBlock(ctx, Component.translatable("commands.csignsearch.starting"), predicate(getRegex(ctx, "query")))))));
        FindBlockCommand.FLAG_KEEP_SEARCHING.addToCommand(dispatcher, csignsearch, ctx -> true);
    }

    private static ClientBlockPredicateArgument.ClientBlockPredicate predicate(String query) {
        return signPredicateFromLinePredicate(line -> line.contains(query));
    }

    private static ClientBlockPredicateArgument.ClientBlockPredicate predicate(Pattern query) {
        return signPredicateFromLinePredicate(line -> CUtil.regexFindSafe(query, line));
    }

    private static ClientBlockPredicateArgument.ClientBlockPredicate signPredicateFromLinePredicate(ThrowingPredicate<String> linePredicate) {
        return new ClientBlockPredicateArgument.ClientBlockPredicate() {
            @Override
            public boolean test(HolderLookup.Provider holderLookupProvider, BlockGetter blockGetter, BlockPos pos) throws CommandSyntaxException {
                if (!(blockGetter.getBlockState(pos).getBlock() instanceof SignBlock)) {
                    return false;
                }
                BlockEntity be = blockGetter.getBlockEntity(pos);
                if (!(be instanceof SignBlockEntity sign)) {
                    return false;
                }

                boolean textFilteringEnabled = Minecraft.getInstance().isTextFilteringEnabled();
                for (SignTextSlot textSlot : SignTextSlot.values()) {
                    String string = sign.getText(textSlot)
                        .getMessages(textFilteringEnabled)
                        .stream()
                        .map(Component::getString)
                        .collect(Collectors.joining("\n"));
                    if (linePredicate.test(string)) {
                        return true;
                    }
                }

                return false;
            }

            @Override
            public boolean canEverMatch(BlockState state) {
                return state.getBlock() instanceof SignBlock;
            }
        };
    }
}

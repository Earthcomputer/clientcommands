package net.earthcomputer.clientcommands.mixin.commands.generic;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.mojang.brigadier.suggestion.Suggestion;
import com.mojang.brigadier.suggestion.Suggestions;
import net.earthcomputer.clientcommands.command.Flag;
import net.earthcomputer.clientcommands.interfaces.IClientSuggestionsProvider;
import net.minecraft.client.gui.components.CommandSuggestions;
import net.minecraft.commands.SuggestionBox;
import net.minecraft.commands.suggestions.SuggestionContext;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

import java.util.List;
import java.util.concurrent.CompletableFuture;

@Mixin(CommandSuggestions.class)
public class CommandSuggestionsMixin {
    @Shadow
    private SuggestionBox.@Nullable Result currentParse;

    @ModifyExpressionValue(
        method = "updateCommandInfo",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/commands/SuggestionBox$Result;computeSuggestions(I)Ljava/util/concurrent/CompletableFuture;")
    )
    private CompletableFuture<Suggestions> filterSuggestions(CompletableFuture<Suggestions> original) {
        assert currentParse != null;
        return original.thenApply(suggestions -> {
            SuggestionContext source = Flag.getActualSource(this.currentParse.parseResults());
            if (source instanceof IClientSuggestionsProvider mySource) {
                List<Suggestion> newSuggestions = mySource.clientcommands_filterSuggestions(suggestions.getList());
                return newSuggestions == null ? suggestions : new Suggestions(suggestions.getRange(), newSuggestions);
            } else {
                return suggestions;
            }
        });
    }
}

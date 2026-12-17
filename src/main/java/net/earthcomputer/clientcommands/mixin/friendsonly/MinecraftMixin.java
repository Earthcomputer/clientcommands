package net.earthcomputer.clientcommands.mixin.friendsonly;

import net.earthcomputer.clientcommands.Configs;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Minecraft.class)
public class MinecraftMixin {
    @Inject(method = "allowChatOnlyWithFriend", at = @At("HEAD"), cancellable = true)
    private void disableFriendsOnlyChatRestriction(CallbackInfoReturnable<Boolean> cir) {
        if (Configs.disableFriendsOnlyChatRestriction) {
            cir.setReturnValue(false);
        }
    }
}

package com.oculifelis.atramentum.mixin;

import net.minecraft.client.MouseHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Dev test runs only (-Pclienttest): the client never grabs the cursor. */
@Mixin(MouseHandler.class)
public final class TestMouseGuard {
    @Inject(method = "grabMouse", at = @At("HEAD"), cancellable = true)
    private void atramentum$testCursor(CallbackInfo ci) {
        if (Boolean.getBoolean("atramentum.clienttest")) ci.cancel();
    }
}

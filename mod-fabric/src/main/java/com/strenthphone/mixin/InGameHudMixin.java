package com.strenthphone.mixin;

import com.strenthphone.StrenthphoneClient;
import com.strenthphone.ui.PhoneScreen;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.hud.InGameHud;
import net.minecraft.client.render.RenderTickCounter;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(InGameHud.class)
public abstract class InGameHudMixin {
    @Shadow
    @Final
    private MinecraftClient client;

    @Inject(method = "render", at = @At("TAIL"))
    private void strenthphone$renderTopNotifications(DrawContext context, RenderTickCounter tickCounter, CallbackInfo ci) {
        if (client.currentScreen instanceof PhoneScreen) {
            return;
        }
        if (StrenthphoneClient.notificationOverlay() != null) {
            StrenthphoneClient.notificationOverlay().render(context, -1000.0, -1000.0, false);
        }
        if (StrenthphoneClient.tripodOverlay() != null) {
            StrenthphoneClient.tripodOverlay().render(context);
        }
    }
}

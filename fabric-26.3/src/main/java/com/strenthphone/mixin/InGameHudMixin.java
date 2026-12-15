package com.strenthphone.mixin;

import com.strenthphone.StrenthphoneClient;
import com.strenthphone.ui.PhoneScreen;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.Hud;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Hud.class)
public abstract class InGameHudMixin {
    @Shadow
    @Final
    private Minecraft minecraft;

    @Inject(method = "extractRenderState", at = @At("TAIL"))
    private void strenthphone$renderTopNotifications(GuiGraphicsExtractor context, DeltaTracker tickCounter, CallbackInfo ci) {
        if (minecraft.gui.screen() instanceof PhoneScreen) {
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

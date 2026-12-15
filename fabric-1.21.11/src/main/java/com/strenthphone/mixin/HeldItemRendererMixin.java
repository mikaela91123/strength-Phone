package com.strenthphone.mixin;

import com.strenthphone.StrenthphoneClient;
import com.strenthphone.render.FirstPersonPhoneRenderer;
import com.strenthphone.ui.PhoneDevState;
import com.strenthphone.ui.PhoneScreen;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.render.item.HeldItemRenderer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.item.ItemStack;
import net.minecraft.util.Arm;
import net.minecraft.util.Hand;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(HeldItemRenderer.class)
public abstract class HeldItemRendererMixin {
    @Shadow
    private void renderArmHoldingItem(
            MatrixStack matrices,
            OrderedRenderCommandQueue orderedRenderCommandQueue,
            int light,
            float equipProgress,
            float swingProgress,
            Arm arm
    ) {
    }

    @Inject(method = "renderFirstPersonItem", at = @At("HEAD"), cancellable = true)
    private void strenthphone$renderOffhandPhone(
            AbstractClientPlayerEntity player,
            float tickProgress,
            float pitch,
            Hand hand,
            float swingProgress,
            ItemStack item,
            float equipProgress,
            MatrixStack matrices,
            OrderedRenderCommandQueue orderedRenderCommandQueue,
            int light,
            CallbackInfo ci
    ) {
        MinecraftClient client = MinecraftClient.getInstance();
        PhoneScreen phoneScreen = StrenthphoneClient.activePhoneScreen(client);
        if (phoneScreen == null) {
            return;
        }
        float landscape = phoneScreen.landscapePose();
        if (hand != Hand.OFF_HAND) {
            if (landscape > 0.001f) {
                if (landscape < 0.45f) {
                    Arm mainArm = player.getMainArm();
                    float side = mainArm == Arm.RIGHT ? 1.0f : -1.0f;
                    float hide = Math.min(1.0f, landscape / 0.45f);
                    matrices.push();
                    matrices.translate(-side * 0.12f * landscape, -0.35f * hide, -0.08f * landscape);
                    this.renderArmHoldingItem(matrices, orderedRenderCommandQueue, light, hide, 0.0f, mainArm);
                    matrices.pop();
                }
                ci.cancel();
            }
            return;
        }
        if (client.currentScreen == null) {
            phoneScreen.renderPinnedTick(client);
        }

        Arm offhandArm = player.getMainArm().getOpposite();
        boolean phoneRight = offhandArm == Arm.RIGHT;
        float sideSign = phoneRight ? 1.0f : -1.0f;

        if (landscape <= 0.45f && (phoneScreen.isOffhandArmActive() || landscape > 0.001f)) {
            float hide = Math.min(1.0f, landscape / 0.45f);
            float progress = phoneScreen.getOffhandArmProgress();
            float equip = Math.max(1.0f - progress, hide);
            matrices.push();
            matrices.translate(sideSign * (PhoneDevState.armX * (1.0f - landscape) - 0.12f * landscape),
                    PhoneDevState.armY * (1.0f - landscape) - 0.35f * hide,
                    PhoneDevState.armZ * (1.0f - landscape) - 0.08f * landscape);
            this.renderArmHoldingItem(matrices, orderedRenderCommandQueue, light, equip, 0.0f, offhandArm);
            matrices.pop();
        }

        FirstPersonPhoneRenderer.render(phoneScreen, phoneRight, matrices, orderedRenderCommandQueue, light);
        ci.cancel();
    }
}

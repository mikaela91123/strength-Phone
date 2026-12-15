package com.strenthphone.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import com.strenthphone.StrenthphoneClient;
import com.strenthphone.render.FirstPersonPhoneRenderer;
import com.strenthphone.ui.PhoneDevState;
import com.strenthphone.ui.PhoneScreen;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.ItemInHandRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ItemInHandRenderer.class)
public abstract class HeldItemRendererMixin {
    @Shadow
    private void renderPlayerArm(
            PoseStack matrices,
            SubmitNodeCollector orderedRenderCommandQueue,
            int light,
            float equipProgress,
            float swingProgress,
            HumanoidArm arm
    ) {
    }

    @Inject(method = "submitArmWithItem", at = @At("HEAD"), cancellable = true)
    private void strenthphone$renderOffhandPhone(
            AbstractClientPlayer player,
            float tickProgress,
            float pitch,
            InteractionHand hand,
            float swingProgress,
            ItemStack item,
            float equipProgress,
            PoseStack matrices,
            SubmitNodeCollector orderedRenderCommandQueue,
            int light,
            CallbackInfo ci
    ) {
        Minecraft client = Minecraft.getInstance();
        PhoneScreen phoneScreen = StrenthphoneClient.activePhoneScreen(client);
        if (phoneScreen == null) {
            return;
        }
        float landscape = phoneScreen.landscapePose();
        if (hand != InteractionHand.OFF_HAND) {
            if (landscape > 0.001f) {
                if (landscape < 0.45f) {
                    HumanoidArm mainArm = player.getMainArm();
                    float side = mainArm == HumanoidArm.RIGHT ? 1.0f : -1.0f;
                    float hide = Math.min(1.0f, landscape / 0.45f);
                    matrices.pushPose();
                    matrices.translate(-side * 0.12f * landscape, -0.35f * hide, -0.08f * landscape);
                    this.renderPlayerArm(matrices, orderedRenderCommandQueue, light, hide, 0.0f, mainArm);
                    matrices.popPose();
                }
                ci.cancel();
            }
            return;
        }
        if (client.gui.screen() == null) {
            phoneScreen.renderPinnedTick(client);
        }

        HumanoidArm offhandArm = player.getMainArm().getOpposite();
        boolean phoneRight = offhandArm == HumanoidArm.RIGHT;
        float sideSign = phoneRight ? 1.0f : -1.0f;

        if (landscape <= 0.45f && (phoneScreen.isOffhandArmActive() || landscape > 0.001f)) {
            float hide = Math.min(1.0f, landscape / 0.45f);
            float progress = phoneScreen.getOffhandArmProgress();
            float equip = Math.max(1.0f - progress, hide);
            matrices.pushPose();
            matrices.translate(sideSign * (PhoneDevState.armX * (1.0f - landscape) - 0.12f * landscape),
                    PhoneDevState.armY * (1.0f - landscape) - 0.35f * hide,
                    PhoneDevState.armZ * (1.0f - landscape) - 0.08f * landscape);
            this.renderPlayerArm(matrices, orderedRenderCommandQueue, light, equip, 0.0f, offhandArm);
            matrices.popPose();
        }

        FirstPersonPhoneRenderer.render(phoneScreen, phoneRight, matrices, orderedRenderCommandQueue, light);
        ci.cancel();
    }
}

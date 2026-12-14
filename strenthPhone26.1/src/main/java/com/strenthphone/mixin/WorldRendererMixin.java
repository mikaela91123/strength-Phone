package com.strenthphone.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import com.strenthphone.render.ThirdPersonPhoneRenderer;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.state.level.LevelRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LevelRenderer.class)
public abstract class WorldRendererMixin {
    @Inject(method = "submitEntities", at = @At("TAIL"))
    private void strenthphone$renderPlacedPhones(
            PoseStack poseStack,
            LevelRenderState renderState,
            SubmitNodeCollector collector,
            CallbackInfo ci
    ) {
        if (renderState == null || renderState.cameraRenderState == null || renderState.cameraRenderState.pos == null) {
            return;
        }
        ThirdPersonPhoneRenderer.renderPlacedPhones(poseStack, collector, renderState.cameraRenderState.pos);
    }
}

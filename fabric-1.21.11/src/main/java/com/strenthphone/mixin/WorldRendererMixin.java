package com.strenthphone.mixin;

import com.strenthphone.render.ThirdPersonPhoneRenderer;
import net.minecraft.client.render.WorldRenderer;
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.render.state.WorldRenderState;
import net.minecraft.client.util.math.MatrixStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(WorldRenderer.class)
public abstract class WorldRendererMixin {
    @Inject(method = "pushEntityRenders", at = @At("TAIL"))
    private void strenthphone$renderPlacedPhones(
            MatrixStack matrices,
            WorldRenderState renderStates,
            OrderedRenderCommandQueue queue,
            CallbackInfo ci
    ) {
        if (renderStates == null || renderStates.cameraRenderState == null || renderStates.cameraRenderState.pos == null) {
            return;
        }
        ThirdPersonPhoneRenderer.renderPlacedPhones(matrices, queue, renderStates.cameraRenderState.pos);
    }
}

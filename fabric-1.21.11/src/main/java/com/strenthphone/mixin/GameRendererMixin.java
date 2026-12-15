package com.strenthphone.mixin;

import com.strenthphone.StrenthphoneClient;
import com.strenthphone.phone.CameraAppState;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.Perspective;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.GameRenderer;
import net.minecraft.client.render.RenderTickCounter;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(GameRenderer.class)
public abstract class GameRendererMixin {
    @Shadow
    @Final
    private MinecraftClient client;

    @Shadow
    public abstract void updateCamera(RenderTickCounter tickCounter);

    @Shadow
    public abstract void renderWorld(RenderTickCounter tickCounter);

    @Unique
    private boolean strenthphone$inSelfiePass = false;

    @Inject(method = "getFov", at = @At("HEAD"), cancellable = true)
    private void strenthphone$selfieFov(Camera camera, float tickProgress, boolean changingFov, CallbackInfoReturnable<Float> cir) {
        if (CameraAppState.tripodPassActive) {
            cir.setReturnValue(76.0f);
            return;
        }
        if (CameraAppState.selfiePassActive) {
            cir.setReturnValue(79.0f);
        }
    }

    @Inject(method = "renderWorld", at = @At("HEAD"))
    private void strenthphone$runSelfiePrePass(RenderTickCounter tickCounter, CallbackInfo ci) {
        if (strenthphone$inSelfiePass) {
            return;
        }
        CameraAppState cam = StrenthphoneClient.cameraState();
        if (cam == null || client.options == null || client.world == null || client.player == null) {
            return;
        }
        boolean runTripod = cam.needsTripodPassNow();
        boolean runSelfie = !runTripod && cam.needsSelfiePassNow();
        if (!runTripod && !runSelfie) {
            return;
        }

        Perspective prevPerspective = client.options.getPerspective();
        float prevBodyYaw = client.player.bodyYaw;
        float prevLastBodyYaw = client.player.lastBodyYaw;
        strenthphone$inSelfiePass = true;
        if (runTripod) {
            CameraAppState.tripodPassActive = true;
        } else {
            CameraAppState.selfiePassActive = true;
        }
        try {
            if (runTripod) {
                client.options.setPerspective(Perspective.THIRD_PERSON_BACK);
            } else {
                client.player.bodyYaw = client.player.headYaw;
                client.player.lastBodyYaw = client.player.lastHeadYaw;
                client.options.setPerspective(Perspective.THIRD_PERSON_FRONT);
            }
            this.updateCamera(tickCounter);
            this.renderWorld(tickCounter);
        } finally {
            if (!runTripod) {
                client.player.bodyYaw = prevBodyYaw;
                client.player.lastBodyYaw = prevLastBodyYaw;
            }
            client.options.setPerspective(prevPerspective);
            CameraAppState.tripodPassActive = false;
            CameraAppState.selfiePassActive = false;
            strenthphone$inSelfiePass = false;
            this.updateCamera(tickCounter);
        }
    }

    @Inject(
            method = "renderWorld",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/client/render/WorldRenderer;render(Lnet/minecraft/client/util/memory/ObjectAllocator;Lnet/minecraft/client/render/RenderTickCounter;ZLnet/minecraft/client/render/Camera;Lorg/joml/Matrix4f;Lorg/joml/Matrix4f;Lorg/joml/Matrix4f;Lcom/mojang/blaze3d/buffers/GpuBufferSlice;Lorg/joml/Vector4f;Z)V",
                    shift = At.Shift.AFTER
            ),
            cancellable = true
    )
    private void strenthphone$captureCleanWorld(RenderTickCounter tickCounter, CallbackInfo ci) {
        CameraAppState cam = StrenthphoneClient.cameraState();
        if (cam == null) {
            return;
        }
        if (strenthphone$inSelfiePass) {
            boolean mirror = CameraAppState.tripodPassActive ? cam.isTripodFrontFacing() : true;
            cam.onCleanWorldRendered(client, mirror);
            ci.cancel();
        } else if (cam.needsWorldCaptureNow()) {
            cam.onCleanWorldRendered(client, false);
        }
    }
}

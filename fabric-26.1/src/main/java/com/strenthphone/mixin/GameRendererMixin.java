package com.strenthphone.mixin;

import com.strenthphone.StrenthphoneClient;
import com.strenthphone.phone.CameraAppState;
import net.minecraft.client.Camera;
import net.minecraft.client.CameraType;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.state.GameRenderState;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(GameRenderer.class)
public abstract class GameRendererMixin {
    @Shadow
    @Final
    private Minecraft minecraft;

    @Shadow
    @Final
    private Camera mainCamera;

    @Shadow
    @Final
    private GameRenderState gameRenderState;

    @Shadow
    public abstract void renderLevel(DeltaTracker tickCounter);

    @Shadow
    protected abstract void extractCamera(DeltaTracker tickCounter, float tickProgress, float cameraTickProgress);

    @Inject(method = "renderLevel", at = @At("HEAD"))
    private void strenthphone$runSelfiePrePass(DeltaTracker tickCounter, CallbackInfo ci) {
        if (CameraAppState.selfiePassActive || CameraAppState.tripodPassActive) {
            return;
        }
        CameraAppState cam = StrenthphoneClient.cameraState();
        if (cam == null || minecraft.options == null || minecraft.level == null || minecraft.player == null) {
            return;
        }
        boolean runTripod = cam.needsTripodPassNow();
        boolean runSelfie = !runTripod && cam.needsSelfiePassNow();
        if (!runTripod && !runSelfie) {
            return;
        }

        CameraType prevPerspective = minecraft.options.getCameraType();
        float prevBodyYaw = minecraft.player.yBodyRot;
        float prevLastBodyYaw = minecraft.player.yBodyRotO;
        if (runTripod) {
            CameraAppState.tripodPassActive = true;
        } else {
            CameraAppState.selfiePassActive = true;
        }
        try {
            if (runTripod) {
                strenthphone$extractView(tickCounter, CameraType.THIRD_PERSON_BACK);
            } else {
                minecraft.player.yBodyRot = minecraft.player.yHeadRot;
                minecraft.player.yBodyRotO = minecraft.player.yHeadRotO;
                strenthphone$extractView(tickCounter, CameraType.THIRD_PERSON_FRONT);
            }
            this.renderLevel(tickCounter);
        } finally {
            if (!runTripod) {
                minecraft.player.yBodyRot = prevBodyYaw;
                minecraft.player.yBodyRotO = prevLastBodyYaw;
            }
            CameraAppState.tripodPassActive = false;
            CameraAppState.selfiePassActive = false;
            strenthphone$extractView(tickCounter, prevPerspective);
        }
    }

    @Unique
    private void strenthphone$extractView(DeltaTracker tickCounter, CameraType perspective) {
        minecraft.options.setCameraType(perspective);
        gameRenderState.optionsRenderState.cameraType = perspective;
        gameRenderState.levelRenderState.reset();
        mainCamera.update(tickCounter);
        minecraft.levelRenderer.update(mainCamera);
        float tickProgress = tickCounter.getGameTimeDeltaPartialTick(false);
        extractCamera(tickCounter, tickProgress, mainCamera.getCameraEntityPartialTicks(tickCounter));
        minecraft.levelRenderer.extractLevel(tickCounter, mainCamera, tickProgress);
    }

    @Inject(
            method = "renderLevel",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/client/renderer/LevelRenderer;renderLevel(Lcom/mojang/blaze3d/resource/GraphicsResourceAllocator;Lnet/minecraft/client/DeltaTracker;ZLnet/minecraft/client/renderer/state/level/CameraRenderState;Lorg/joml/Matrix4fc;Lcom/mojang/blaze3d/buffers/GpuBufferSlice;Lorg/joml/Vector4f;ZLnet/minecraft/client/renderer/chunk/ChunkSectionsToRender;)V",
                    shift = At.Shift.AFTER
            )
    )
    private void strenthphone$captureCleanWorld(DeltaTracker tickCounter, CallbackInfo ci) {
        CameraAppState cam = StrenthphoneClient.cameraState();
        if (cam == null) {
            return;
        }
        if (CameraAppState.tripodPassActive) {
            cam.onCleanWorldRendered(minecraft, cam.isTripodFrontFacing());
        } else if (CameraAppState.selfiePassActive) {
            cam.onCleanWorldRendered(minecraft, true);
        } else if (cam.needsWorldCaptureNow()) {
            cam.onCleanWorldRendered(minecraft, false);
        }
    }
}

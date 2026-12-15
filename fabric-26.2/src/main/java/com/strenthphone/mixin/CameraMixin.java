package com.strenthphone.mixin;

import com.strenthphone.StrenthphoneClient;
import com.strenthphone.phone.CameraAppState;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.HumanoidArm;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Camera.class)
public abstract class CameraMixin {
    @Shadow
    protected abstract void move(float f, float g, float h);

    @Shadow
    protected abstract void setPosition(double x, double y, double z);

    @Shadow
    protected abstract void setRotation(float yRot, float xRot);

    @ModifyArg(
            method = "alignWithEntity",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/Camera;getMaxZoom(F)F"),
            index = 0
    )
    private float strenthphone$selfieDistance(float desiredDistance) {
        if (CameraAppState.selfiePassActive) {
            return StrenthphoneClient.config() != null ? StrenthphoneClient.config().getSelfieDistance() : 1.00f;
        }
        return desiredDistance;
    }

    @Inject(method = "alignWithEntity", at = @At("TAIL"))
    private void strenthphone$selfieAngleOffset(float tickProgress, CallbackInfo ci) {
        if (CameraAppState.tripodPassActive) {
            CameraAppState cam = StrenthphoneClient.cameraState();
            if (cam != null && cam.isTripodPlaced()) {
                this.setRotation(cam.tripodYaw(), cam.tripodPitch());
                this.setPosition(cam.tripodX(), cam.tripodY() + 0.36, cam.tripodZ());
            }
            return;
        }
        if (CameraAppState.selfiePassActive) {
            Minecraft mc = Minecraft.getInstance();
            boolean phoneOnRight = mc.options != null && mc.options.mainHand().get() == HumanoidArm.LEFT;
            float side = phoneOnRight ? -0.06f : 0.06f;
            this.move(0.0f, -0.04f, side);
        }
    }

    @Inject(method = "calculateFov", at = @At("HEAD"), cancellable = true)
    private void strenthphone$selfieFov(float tickProgress, CallbackInfoReturnable<Float> cir) {
        if (CameraAppState.tripodPassActive) {
            cir.setReturnValue(76.0f);
            return;
        }
        if (CameraAppState.selfiePassActive) {
            cir.setReturnValue(79.0f);
        }
    }
}

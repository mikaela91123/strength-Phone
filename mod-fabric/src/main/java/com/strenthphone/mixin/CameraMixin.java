package com.strenthphone.mixin;

import com.strenthphone.StrenthphoneClient;
import com.strenthphone.phone.CameraAppState;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.Camera;
import net.minecraft.entity.Entity;
import net.minecraft.util.Arm;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Camera.class)
public abstract class CameraMixin {
    @Shadow
    protected abstract void moveBy(float f, float g, float h);

    @Shadow
    protected abstract void setPos(double x, double y, double z);

    @Shadow
    protected abstract void setRotation(float yaw, float pitch);

    @ModifyArg(
            method = "update",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/render/Camera;clipToSpace(F)F"),
            index = 0
    )
    private float strenthphone$selfieDistance(float desiredDistance) {
        if (CameraAppState.selfiePassActive) {
            return StrenthphoneClient.config() != null ? StrenthphoneClient.config().getSelfieDistance() : 1.00f;
        }
        return desiredDistance;
    }

    @Inject(method = "update", at = @At("TAIL"))
    private void strenthphone$selfieAngleOffset(
            World area,
            Entity focusedEntity,
            boolean thirdPerson,
            boolean inverseView,
            float tickProgress,
            CallbackInfo ci
    ) {
        if (CameraAppState.tripodPassActive) {
            CameraAppState cam = StrenthphoneClient.cameraState();
            if (cam != null && cam.isTripodPlaced()) {
                this.setRotation(cam.tripodYaw(), cam.tripodPitch());
                this.setPos(cam.tripodX(), cam.tripodY() + 0.36, cam.tripodZ());
            }
            return;
        }
        if (CameraAppState.selfiePassActive) {
            MinecraftClient mc = MinecraftClient.getInstance();
            boolean phoneOnRight = mc.options != null && mc.options.getMainArm().getValue() == Arm.LEFT;
            float side = phoneOnRight ? -0.06f : 0.06f;
            this.moveBy(0.0f, -0.04f, side);
        }
    }
}

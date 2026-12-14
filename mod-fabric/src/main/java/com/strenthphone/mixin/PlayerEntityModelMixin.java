package com.strenthphone.mixin;

import com.strenthphone.StrenthphoneClient;
import com.strenthphone.phone.CameraAppState;
import com.strenthphone.render.ThirdPersonPhoneRenderer;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.model.ModelPart;
import net.minecraft.client.render.entity.model.BipedEntityModel;
import net.minecraft.client.render.entity.model.PlayerEntityModel;
import net.minecraft.client.render.entity.state.PlayerEntityRenderState;
import net.minecraft.util.Arm;
import net.minecraft.util.math.MathHelper;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(PlayerEntityModel.class)
public abstract class PlayerEntityModelMixin extends BipedEntityModel<PlayerEntityRenderState> {
    protected PlayerEntityModelMixin(ModelPart root) {
        super(root);
    }

    @Inject(
            method = "setAngles(Lnet/minecraft/client/render/entity/state/PlayerEntityRenderState;)V",
            at = @At("TAIL")
    )
    private void strenthphone$posePhoneArm(PlayerEntityRenderState state, CallbackInfo ci) {
        this.leftArm.yScale = 1.0f;
        this.rightArm.yScale = 1.0f;
        MinecraftClient mc = MinecraftClient.getInstance();
        if (CameraAppState.selfiePassActive && mc.player != null && state.id == mc.player.getId()) {
            boolean phoneOnRight = mc.options != null && mc.options.getMainArm().getValue() == Arm.LEFT;
            ModelPart arm = phoneOnRight ? this.rightArm : this.leftArm;

            float pitchRad = this.head.pitch;
            float cosP = MathHelper.cos(pitchRad);
            float sinP = MathHelper.sin(pitchRad);

            float reach = StrenthphoneClient.config() != null ? StrenthphoneClient.config().getSelfieDistance() : 1.0f;
            float camDist = reach + 0.14f;
            float downOffset = 0.08f + (reach - 1.0f) * 0.14f;
            float sideReach = 0.44f + (reach - 1.0f) * 0.38f;
            float targetX = phoneOnRight ? -sideReach : sideReach;
            float targetY = camDist * sinP + downOffset * cosP;
            float targetZ = -camDist * cosP + downOffset * sinP;

            float shoulderX = phoneOnRight ? -0.3125f : 0.3125f;
            float shoulderY = 0.22f;

            float dx = targetX - shoulderX;
            float dy = targetY - shoulderY;
            float dz = targetZ;

            float len = (float) Math.sqrt(dx * dx + dy * dy + dz * dz);
            if (len > 0.05f) {
                float cosAngle = MathHelper.clamp(dy / len, -1.0f, 1.0f);
                arm.pitch = -(float) Math.acos(cosAngle);
                arm.yaw = (float) Math.atan2(-dx, -dz);
                arm.roll = phoneOnRight ? -0.06f : 0.06f;
                arm.yScale = MathHelper.clamp(len / 0.66f, 1.05f, 3.15f);
            }
            return;
        }

        ThirdPersonPhoneRenderer.HeldPhoneInfo held = ThirdPersonPhoneRenderer.resolveHeldPhone(state.id, state.mainArm);
        if (held == null) {
            return;
        }
        ModelPart arm = held.phoneOnRight() ? this.rightArm : this.leftArm;
        float targetPitch = MathHelper.clamp(-1.42f + this.head.pitch * 0.65f, -2.35f, -0.55f);
        float baseYaw = held.phoneOnRight() ? -0.22f : 0.22f;
        float targetYaw = baseYaw + MathHelper.clamp(this.head.yaw * 0.55f, -0.45f, 0.45f);
        float targetRoll = held.phoneOnRight() ? -0.06f : 0.06f;
        float blend = held.openProgress();
        arm.pitch = MathHelper.lerp(blend, arm.pitch, targetPitch);
        arm.yaw = MathHelper.lerp(blend, arm.yaw, targetYaw);
        arm.roll = MathHelper.lerp(blend, arm.roll, targetRoll);
        float landscape = held.landscape();
        if (landscape > 0.0f) {
            ModelPart other = held.phoneOnRight() ? this.leftArm : this.rightArm;
            other.pitch = MathHelper.lerp(landscape, other.pitch, targetPitch);
            other.yaw = MathHelper.lerp(landscape, other.yaw, targetYaw - 2.0f * baseYaw);
            other.roll = MathHelper.lerp(landscape, other.roll, -targetRoll);
        }
    }
}

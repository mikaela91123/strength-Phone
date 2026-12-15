package com.strenthphone.mixin;

import com.strenthphone.StrenthphoneClient;
import com.strenthphone.phone.CameraAppState;
import com.strenthphone.render.ThirdPersonPhoneRenderer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(PlayerModel.class)
public abstract class PlayerEntityModelMixin extends HumanoidModel<AvatarRenderState> {
    protected PlayerEntityModelMixin(ModelPart root) {
        super(root);
    }

    @Inject(
            method = "setupAnim(Lnet/minecraft/client/renderer/entity/state/AvatarRenderState;)V",
            at = @At("TAIL")
    )
    private void strenthphone$posePhoneArm(AvatarRenderState state, CallbackInfo ci) {
        this.leftArm.yScale = 1.0f;
        this.rightArm.yScale = 1.0f;
        Minecraft mc = Minecraft.getInstance();
        if (CameraAppState.selfiePassActive && mc.player != null && state.id == mc.player.getId()) {
            boolean phoneOnRight = mc.options != null && mc.options.mainHand().get() == HumanoidArm.LEFT;
            ModelPart arm = phoneOnRight ? this.rightArm : this.leftArm;

            float pitchRad = this.head.xRot;
            float cosP = Mth.cos(pitchRad);
            float sinP = Mth.sin(pitchRad);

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
                float cosAngle = Mth.clamp(dy / len, -1.0f, 1.0f);
                arm.xRot = -(float) Math.acos(cosAngle);
                arm.yRot = (float) Math.atan2(-dx, -dz);
                arm.zRot = phoneOnRight ? -0.06f : 0.06f;
                arm.yScale = Mth.clamp(len / 0.66f, 1.05f, 3.15f);
            }
            return;
        }

        ThirdPersonPhoneRenderer.HeldPhoneInfo held = ThirdPersonPhoneRenderer.resolveHeldPhone(state.id, state.mainArm);
        if (held == null) {
            return;
        }
        ModelPart arm = held.phoneOnRight() ? this.rightArm : this.leftArm;
        float targetPitch = Mth.clamp(-1.42f + this.head.xRot * 0.65f, -2.35f, -0.55f);
        float baseYaw = held.phoneOnRight() ? -0.22f : 0.22f;
        float targetYaw = baseYaw + Mth.clamp(this.head.yRot * 0.55f, -0.45f, 0.45f);
        float targetRoll = held.phoneOnRight() ? -0.06f : 0.06f;
        float blend = held.openProgress();
        arm.xRot = Mth.lerp(blend, arm.xRot, targetPitch);
        arm.yRot = Mth.lerp(blend, arm.yRot, targetYaw);
        arm.zRot = Mth.lerp(blend, arm.zRot, targetRoll);
        float landscape = held.landscape();
        if (landscape > 0.0f) {
            ModelPart other = held.phoneOnRight() ? this.leftArm : this.rightArm;
            other.xRot = Mth.lerp(landscape, other.xRot, targetPitch);
            other.yRot = Mth.lerp(landscape, other.yRot, targetYaw - 2.0f * baseYaw);
            other.zRot = Mth.lerp(landscape, other.zRot, -targetRoll);
        }
    }
}

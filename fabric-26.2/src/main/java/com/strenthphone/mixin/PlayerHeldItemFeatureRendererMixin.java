package com.strenthphone.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import com.strenthphone.StrenthphoneClient;
import com.strenthphone.phone.CameraAppState;
import com.strenthphone.render.ThirdPersonPhoneRenderer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.ArmedModel;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.HeadedModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.ItemInHandLayer;
import net.minecraft.client.renderer.entity.layers.PlayerItemInHandLayer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(PlayerItemInHandLayer.class)
public abstract class PlayerHeldItemFeatureRendererMixin<S extends AvatarRenderState, M extends EntityModel<S> & ArmedModel<S> & HeadedModel>
        extends ItemInHandLayer<S, M> {
    protected PlayerHeldItemFeatureRendererMixin(RenderLayerParent<S, M> renderer) {
        super(renderer);
    }

    @SuppressWarnings("unchecked")
    @Inject(
            method = "submitArmWithItem(Lnet/minecraft/client/renderer/entity/state/AvatarRenderState;Lnet/minecraft/client/renderer/item/ItemStackRenderState;Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/entity/HumanoidArm;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;I)V",
            at = @At("HEAD"),
            cancellable = true
    )
    private void strenthphone$renderThirdPersonPhoneOrHideSelfieItem(
            AvatarRenderState state,
            ItemStackRenderState itemState,
            ItemStack stack,
            HumanoidArm arm,
            PoseStack poseStack,
            SubmitNodeCollector collector,
            int light,
            CallbackInfo ci
    ) {
        ThirdPersonPhoneRenderer.HeldPhoneInfo held = ThirdPersonPhoneRenderer.resolveHeldPhone(state.id, state.mainArm);
        if (held != null && held.landscape() > 0.001f && arm != held.phoneArm()) {
            ci.cancel();
            return;
        }
        if (held != null && arm == held.phoneArm()) {
            poseStack.pushPose();
            ((ArmedModel<AvatarRenderState>) this.getParentModel()).translateToHand(state, arm, poseStack);
            ThirdPersonPhoneRenderer.renderInHand(held, poseStack, collector, light);
            poseStack.popPose();
            ci.cancel();
            return;
        }

        if (!CameraAppState.selfiePassActive) {
            return;
        }
        if (StrenthphoneClient.config() != null && StrenthphoneClient.config().isShowUsingItemInSelfie()) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || state.id != mc.player.getId() || !mc.player.isUsingItem()) {
            return;
        }
        HumanoidArm usedArm = mc.player.getUsedItemHand() == InteractionHand.MAIN_HAND
                ? mc.player.getMainArm()
                : mc.player.getMainArm().getOpposite();
        if (arm == usedArm) {
            ci.cancel();
        }
    }
}

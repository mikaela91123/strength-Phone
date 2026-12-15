package com.strenthphone.mixin;

import com.strenthphone.StrenthphoneClient;
import com.strenthphone.phone.CameraAppState;
import com.strenthphone.render.ThirdPersonPhoneRenderer;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.render.entity.feature.FeatureRendererContext;
import net.minecraft.client.render.entity.feature.HeldItemFeatureRenderer;
import net.minecraft.client.render.entity.feature.PlayerHeldItemFeatureRenderer;
import net.minecraft.client.render.entity.model.EntityModel;
import net.minecraft.client.render.entity.model.ModelWithArms;
import net.minecraft.client.render.entity.model.ModelWithHead;
import net.minecraft.client.render.entity.state.PlayerEntityRenderState;
import net.minecraft.client.render.item.ItemRenderState;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.item.ItemStack;
import net.minecraft.util.Arm;
import net.minecraft.util.Hand;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(PlayerHeldItemFeatureRenderer.class)
public abstract class PlayerHeldItemFeatureRendererMixin<S extends PlayerEntityRenderState, M extends EntityModel<S> & ModelWithArms<S> & ModelWithHead>
        extends HeldItemFeatureRenderer<S, M> {
    protected PlayerHeldItemFeatureRendererMixin(FeatureRendererContext<S, M> context) {
        super(context);
    }

    @SuppressWarnings("unchecked")
    @Inject(
            method = "renderItem(Lnet/minecraft/client/render/entity/state/PlayerEntityRenderState;Lnet/minecraft/client/render/item/ItemRenderState;Lnet/minecraft/item/ItemStack;Lnet/minecraft/util/Arm;Lnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/command/OrderedRenderCommandQueue;I)V",
            at = @At("HEAD"),
            cancellable = true
    )
    private void strenthphone$renderThirdPersonPhoneOrHideSelfieItem(
            PlayerEntityRenderState state,
            ItemRenderState itemState,
            ItemStack stack,
            Arm arm,
            MatrixStack matrices,
            OrderedRenderCommandQueue orderedRenderCommandQueue,
            int light,
            CallbackInfo ci
    ) {
        ThirdPersonPhoneRenderer.HeldPhoneInfo held = ThirdPersonPhoneRenderer.resolveHeldPhone(state.id, state.mainArm);
        if (held != null && held.landscape() > 0.001f && arm != held.phoneArm()) {
            ci.cancel();
            return;
        }
        if (held != null && arm == held.phoneArm()) {
            matrices.push();
            ((ModelWithArms<PlayerEntityRenderState>) this.getContextModel()).setArmAngle(state, arm, matrices);
            ThirdPersonPhoneRenderer.renderInHand(held, matrices, orderedRenderCommandQueue, light);
            matrices.pop();
            ci.cancel();
            return;
        }

        if (!CameraAppState.selfiePassActive) {
            return;
        }
        if (StrenthphoneClient.config() != null && StrenthphoneClient.config().isShowUsingItemInSelfie()) {
            return;
        }
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.player == null || state.id != mc.player.getId() || !mc.player.isUsingItem()) {
            return;
        }
        Arm usedArm = mc.player.getActiveHand() == Hand.MAIN_HAND
                ? mc.player.getMainArm()
                : mc.player.getMainArm().getOpposite();
        if (arm == usedArm) {
            ci.cancel();
        }
    }
}

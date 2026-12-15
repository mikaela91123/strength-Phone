package com.strenthphone.render;

import com.strenthphone.StrenthphoneClient;
import com.strenthphone.net.RelayClient;
import com.strenthphone.phone.CameraAppState;
import com.strenthphone.ui.PhoneScreen;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.LightmapTextureManager;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.RenderLayers;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.WorldRenderer;
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.Arm;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.RotationAxis;
import net.minecraft.util.math.Vec3d;

import java.util.List;

public final class ThirdPersonPhoneRenderer {
    public record HeldPhoneInfo(
            boolean localPlayer,
            boolean phoneOnRight,
            int caseColor,
            float openProgress,
            float landscape,
            PhoneScreen localScreen
    ) {
        public Arm phoneArm() {
            return phoneOnRight ? Arm.RIGHT : Arm.LEFT;
        }
    }

    private static final Identifier REMOTE_SCREEN_TEXTURE =
            Identifier.of(StrenthphoneClient.MOD_ID, "textures/wallpapers/wallpaper_main.png");

    public static HeldPhoneInfo resolveHeldPhone(int entityId, Arm mainArm) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc == null || mc.player == null || mc.world == null) {
            return null;
        }
        boolean phoneOnRight = mainArm == Arm.LEFT;
        if (entityId == mc.player.getId()) {
            CameraAppState cam = StrenthphoneClient.cameraState();
            if (CameraAppState.selfiePassActive || CameraAppState.tripodPassActive || (cam != null && cam.isTripodPlaced())) {
                return null;
            }
            PhoneScreen screen = StrenthphoneClient.activePhoneScreen(mc);
            if (screen == null) {
                return null;
            }
            float open = MathHelper.clamp(screen.getEasedOpenProgress(), 0.0f, 1.0f);
            if (open <= 0.02f) {
                return null;
            }
            int caseColor = StrenthphoneClient.config() != null ? StrenthphoneClient.config().getCaseColor() : 0x1C1C1E;
            return new HeldPhoneInfo(true, phoneOnRight, caseColor, open, screen.landscapePose(), screen);
        }
        Entity entity = mc.world.getEntityById(entityId);
        if (!(entity instanceof PlayerEntity player)) {
            return null;
        }
        RelayClient relay = StrenthphoneClient.relay();
        if (relay == null) {
            return null;
        }
        RelayClient.RemotePhoneState remote = relay.getRemotePhoneState(player.getUuid());
        if (remote == null || !remote.phoneOut() || remote.placed()) {
            return null;
        }
        return new HeldPhoneInfo(false, phoneOnRight, remote.caseColor(), 1.0f, remote.landscape() ? 1.0f : 0.0f, null);
    }

    public static void renderInHand(
            HeldPhoneInfo held,
            MatrixStack matrices,
            OrderedRenderCommandQueue queue,
            int light
    ) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc == null) {
            return;
        }
        if (held.localPlayer()) {
            StrenthphoneClient.canvas().ensureRegistered(mc);
            if (mc.currentScreen == null && held.localScreen() != null) {
                held.localScreen().renderPinnedTick(mc);
            }
        }

        float landscape = held.landscape();
        float sideSign = held.phoneOnRight() ? 1.0f : -1.0f;
        float sc = 1.05f * MathHelper.lerp(held.openProgress(), 0.72f, 1.0f);
        matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(-90.0f));
        matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(180.0f));
        matrices.translate(sideSign * 0.0625f, 0.055f, -0.645f);
        matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees((held.phoneOnRight() ? -10.0f : 10.0f) * (1.0f - landscape)));
        matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(-12.0f));
        matrices.translate(-sideSign * 0.172f * landscape, 0.0f, 0.0f);
        matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(90.0f * landscape));
        matrices.scale(sc, sc, sc);
        matrices.translate(0.0f, -PhoneModelMesh.BODY_CENTER_Y * landscape, 0.0f);

        Identifier screenTex = held.localPlayer() ? PhoneScreenCanvas.TEXTURE_ID : REMOTE_SCREEN_TEXTURE;
        renderPhoneMesh(matrices, queue, held.caseColor(), screenTex, light);
    }

    public static void renderPlacedPhones(MatrixStack matrices, OrderedRenderCommandQueue queue, Vec3d camPos) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc == null || mc.world == null || StrenthphoneClient.mesh() == null) {
            return;
        }
        CameraAppState cam = StrenthphoneClient.cameraState();
        if (cam != null && cam.isTripodPlaced() && !CameraAppState.tripodPassActive) {
            int caseColor = StrenthphoneClient.config() != null ? StrenthphoneClient.config().getCaseColor() : 0x1C1C1E;
            Identifier screenTex = StrenthphoneClient.tripodOverlay() != null && StrenthphoneClient.tripodOverlay().hasLiveFeed()
                    ? TripodPreviewOverlay.LIVE_FEED_TEXTURE_ID
                    : REMOTE_SCREEN_TEXTURE;
            int light = WorldRenderer.getLightmapCoordinates(mc.world, BlockPos.ofFloored(cam.tripodX(), cam.tripodY() + 0.35, cam.tripodZ()));
            renderSinglePlacedPhone(
                    matrices,
                    queue,
                    cam.tripodX() - camPos.x,
                    cam.tripodY() - camPos.y,
                    cam.tripodZ() - camPos.z,
                    cam.tripodModelYaw(),
                    caseColor,
                    screenTex,
                    light
            );
        }

        RelayClient relay = StrenthphoneClient.relay();
        if (relay == null) {
            return;
        }
        List<RelayClient.RemotePhoneState> remotes = relay.allRemotePlacedPhones();
        for (RelayClient.RemotePhoneState st : remotes) {
            double dx = st.placedX() - camPos.x;
            double dy = st.placedY() - camPos.y;
            double dz = st.placedZ() - camPos.z;
            if (dx * dx + dy * dy + dz * dz > 96.0 * 96.0) {
                continue;
            }
            int light = WorldRenderer.getLightmapCoordinates(mc.world, BlockPos.ofFloored(st.placedX(), st.placedY() + 0.35, st.placedZ()));
            renderSinglePlacedPhone(
                    matrices,
                    queue,
                    dx,
                    dy,
                    dz,
                    st.placedYaw(),
                    st.caseColor(),
                    REMOTE_SCREEN_TEXTURE,
                    light
            );
        }
    }

    private static void renderSinglePlacedPhone(
            MatrixStack matrices,
            OrderedRenderCommandQueue queue,
            double rx,
            double ry,
            double rz,
            float modelYaw,
            int caseColor,
            Identifier screenTex,
            int light
    ) {
        matrices.push();
        matrices.translate(rx, ry, rz);
        matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(-modelYaw));

        RenderLayer standLayer = RenderLayers.entityCutoutNoCull(StrenthphoneClient.WHITE_TEXTURE);
        queue.submitCustom(matrices, standLayer, (entry, consumer) -> {
            int darkMetal = 0xFF1E2128;
            emitBox(consumer, entry, -0.022f, 0.04f, -0.022f, 0.022f, 0.13f, 0.022f, darkMetal, light);
            emitBox(consumer, entry, -0.105f, 0.002f, -0.105f, 0.105f, 0.036f, 0.105f, 0xFF15181E, light);
            emitBox(consumer, entry, -0.095f, 0.105f, -0.032f, 0.095f, 0.132f, 0.032f, darkMetal, light);
        });

        matrices.translate(0.0f, 0.115f, 0.0f);
        matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(-8.0f));
        matrices.scale(1.12f, 1.12f, 1.12f);
        renderPhoneMesh(matrices, queue, caseColor, screenTex, light);
        matrices.pop();
    }

    private static void renderPhoneMesh(
            MatrixStack matrices,
            OrderedRenderCommandQueue queue,
            int caseColor,
            Identifier screenTex,
            int light
    ) {
        PhoneModelMesh mesh = StrenthphoneClient.mesh();
        if (mesh == null) {
            return;
        }
        RenderLayer bodyLayer = RenderLayers.entityCutoutNoCull(StrenthphoneClient.WHITE_TEXTURE);
        queue.submitCustom(matrices, bodyLayer, (entry, consumer) -> {
            for (PhoneModelMesh.Triangle tri : mesh.triangles()) {
                if ("phone_screen".equals(tri.part()) || "Mat_Screen".equals(tri.material())) {
                    continue;
                }
                int argb = FirstPersonPhoneRenderer.resolvePartColor(tri.part(), tri.material(), caseColor);
                int triLight = "Mat_Flash".equals(tri.material())
                        ? LightmapTextureManager.MAX_LIGHT_COORDINATE
                        : light;
                emitVertex(consumer, entry, tri.a(), argb, triLight, 0.5f, 0.5f);
                emitVertex(consumer, entry, tri.b(), argb, triLight, 0.5f, 0.5f);
                emitVertex(consumer, entry, tri.c(), argb, triLight, 0.5f, 0.5f);
                emitVertex(consumer, entry, tri.c(), argb, triLight, 0.5f, 0.5f);
            }
        });

        RenderLayer screenLayer = RenderLayers.beaconBeam(screenTex, false);
        queue.submitCustom(matrices, screenLayer, (entry, consumer) -> {
            int fullBright = LightmapTextureManager.MAX_LIGHT_COORDINATE;
            float x0 = PhoneModelMesh.SCREEN_MIN_X;
            float x1 = PhoneModelMesh.SCREEN_MAX_X;
            float y0 = PhoneModelMesh.SCREEN_MIN_Y;
            float y1 = PhoneModelMesh.SCREEN_MAX_Y;
            float z = PhoneModelMesh.SCREEN_Z + 0.0005f;
            consumer.vertex(entry, x0, y1, z).color(0xFFFFFFFF).texture(0.0f, 0.0f).light(fullBright).normal(entry, 0.0f, 0.0f, 1.0f);
            consumer.vertex(entry, x0, y0, z).color(0xFFFFFFFF).texture(0.0f, 1.0f).light(fullBright).normal(entry, 0.0f, 0.0f, 1.0f);
            consumer.vertex(entry, x1, y0, z).color(0xFFFFFFFF).texture(1.0f, 1.0f).light(fullBright).normal(entry, 0.0f, 0.0f, 1.0f);
            consumer.vertex(entry, x1, y1, z).color(0xFFFFFFFF).texture(1.0f, 0.0f).light(fullBright).normal(entry, 0.0f, 0.0f, 1.0f);
        });
    }

    private static void emitBox(
            VertexConsumer c,
            MatrixStack.Entry e,
            float x0, float y0, float z0,
            float x1, float y1, float z1,
            int argb,
            int light
    ) {
        emitQuad(c, e, x0, y1, z1, x0, y0, z1, x1, y0, z1, x1, y1, z1, 0, 0, 1, argb, light);
        emitQuad(c, e, x1, y1, z0, x1, y0, z0, x0, y0, z0, x0, y1, z0, 0, 0, -1, argb, light);
        emitQuad(c, e, x0, y1, z0, x0, y0, z0, x0, y0, z1, x0, y1, z1, -1, 0, 0, argb, light);
        emitQuad(c, e, x1, y1, z1, x1, y0, z1, x1, y0, z0, x1, y1, z0, 1, 0, 0, argb, light);
        emitQuad(c, e, x0, y1, z0, x0, y1, z1, x1, y1, z1, x1, y1, z0, 0, 1, 0, argb, light);
        emitQuad(c, e, x0, y0, z1, x0, y0, z0, x1, y0, z0, x1, y0, z1, 0, -1, 0, argb, light);
    }

    private static void emitQuad(
            VertexConsumer c,
            MatrixStack.Entry e,
            float x0, float y0, float z0,
            float x1, float y1, float z1,
            float x2, float y2, float z2,
            float x3, float y3, float z3,
            float nx, float ny, float nz,
            int argb,
            int light
    ) {
        c.vertex(e, x0, y0, z0).color(argb).texture(0.5f, 0.5f).overlay(OverlayTexture.DEFAULT_UV).light(light).normal(e, nx, ny, nz);
        c.vertex(e, x1, y1, z1).color(argb).texture(0.5f, 0.5f).overlay(OverlayTexture.DEFAULT_UV).light(light).normal(e, nx, ny, nz);
        c.vertex(e, x2, y2, z2).color(argb).texture(0.5f, 0.5f).overlay(OverlayTexture.DEFAULT_UV).light(light).normal(e, nx, ny, nz);
        c.vertex(e, x3, y3, z3).color(argb).texture(0.5f, 0.5f).overlay(OverlayTexture.DEFAULT_UV).light(light).normal(e, nx, ny, nz);
    }

    private static void emitVertex(
            VertexConsumer consumer,
            MatrixStack.Entry entry,
            PhoneModelMesh.Vertex v,
            int argb,
            int light,
            float u,
            float visV
    ) {
        consumer.vertex(entry, v.x(), v.y(), v.z())
                .color(argb)
                .texture(u, visV)
                .overlay(OverlayTexture.DEFAULT_UV)
                .light(light)
                .normal(entry, v.nx(), v.ny(), v.nz());
    }
}

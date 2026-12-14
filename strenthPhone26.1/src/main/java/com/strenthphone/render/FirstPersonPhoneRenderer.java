package com.strenthphone.render;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.strenthphone.StrenthphoneClient;
import com.strenthphone.mixin.GameRendererAccessor;
import com.strenthphone.ui.PhoneDevState;
import com.strenthphone.ui.PhoneScreen;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.PlayerModelType;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector2f;
import org.joml.Vector3f;
import org.joml.Vector4f;

public final class FirstPersonPhoneRenderer {
    private static final Matrix4f LAST_INV_MVP = new Matrix4f();
    private static boolean hasValidMvp = false;

    public static void render(
            PhoneScreen screen,
            boolean phoneRight,
            PoseStack matrices,
            SubmitNodeCollector queue,
            int light
    ) {
        Minecraft mc = Minecraft.getInstance();
        StrenthphoneClient.canvas().ensureRegistered(mc);

        float open = screen.getEasedOpenProgress();
        float sideSign = phoneRight ? 1.0f : -1.0f;

        float tx = PhoneDevState.customActive ? PhoneDevState.posX : (0.44f * sideSign);
        float baseTy = PhoneDevState.customActive ? PhoneDevState.posY : -0.145f;
        float ty = Mth.lerp(open, baseTy - 0.85f, baseTy);
        float tz = PhoneDevState.customActive ? PhoneDevState.posZ : -0.82f;
        float sc = PhoneDevState.customActive ? PhoneDevState.scale : 1.48f;

        float landscape = screen.landscapePose();
        tx *= 1.0f - landscape;
        ty = Mth.lerp(landscape, ty, -0.025f);
        tz = Mth.lerp(landscape, tz, -0.50f);
        sc = Mth.lerp(landscape, sc, 1.72f);
        float yaw = screen.getActiveYaw() * (1.0f - landscape);
        float pitch = screen.getActivePitch() * (1.0f - landscape);
        float roll = screen.getActiveRoll() * (1.0f - landscape) + 90.0f * landscape;
        int caseColor = StrenthphoneClient.config().getCaseColor();

        matrices.pushPose();
        matrices.translate(tx, ty, tz);
        matrices.mulPose(Axis.ZP.rotationDegrees(roll));
        matrices.mulPose(Axis.YP.rotationDegrees(yaw));
        matrices.mulPose(Axis.XP.rotationDegrees(pitch));
        matrices.scale(sc, sc, sc);
        matrices.translate(0.0f, -PhoneModelMesh.BODY_CENTER_Y, 0.0f);

        Matrix4f modelView = new Matrix4f(RenderSystem.getModelViewStack()).mul(matrices.last().pose());
        Matrix4f mvp = ((GameRendererAccessor) mc.gameRenderer).strenthphone$getHudProjection()
                .getMatrix(new Matrix4f()).mul(modelView);
        if (Math.abs(mvp.determinant()) > 1e-8f) {
            LAST_INV_MVP.set(mvp).invert();
            hasValidMvp = true;
        }

        PhoneModelMesh mesh = StrenthphoneClient.mesh();
        RenderType bodyLayer = RenderTypes.entityCutout(StrenthphoneClient.WHITE_TEXTURE);
        queue.submitCustomGeometry(matrices, bodyLayer, (entry, consumer) -> {
            for (PhoneModelMesh.Triangle tri : mesh.triangles()) {
                if ("phone_screen".equals(tri.part()) || "Mat_Screen".equals(tri.material())) {
                    continue;
                }
                int argb = resolvePartColor(tri.part(), tri.material(), caseColor);
                int triLight = "Mat_Flash".equals(tri.material())
                        ? LightCoordsUtil.FULL_BRIGHT
                        : LightCoordsUtil.pack(15, 15);
                emitVertex(consumer, entry, tri.a(), argb, triLight, 0.5f, 0.5f);
                emitVertex(consumer, entry, tri.b(), argb, triLight, 0.5f, 0.5f);
                emitVertex(consumer, entry, tri.c(), argb, triLight, 0.5f, 0.5f);
                emitVertex(consumer, entry, tri.c(), argb, triLight, 0.5f, 0.5f);
            }
        });

        RenderType screenLayer = RenderTypes.beaconBeam(PhoneScreenCanvas.TEXTURE_ID, false);
        queue.submitCustomGeometry(matrices, screenLayer, (entry, consumer) -> {
            int fullBright = LightCoordsUtil.FULL_BRIGHT;
            float x0 = PhoneModelMesh.SCREEN_MIN_X;
            float x1 = PhoneModelMesh.SCREEN_MAX_X;
            float y0 = PhoneModelMesh.SCREEN_MIN_Y;
            float y1 = PhoneModelMesh.SCREEN_MAX_Y;
            float z = PhoneModelMesh.SCREEN_Z + 0.0004f;
            consumer.addVertex(entry, x0, y1, z).setColor(0xFFFFFFFF).setUv(0.0f, 0.0f).setLight(fullBright).setNormal(entry, 0.0f, 0.0f, 1.0f);
            consumer.addVertex(entry, x0, y0, z).setColor(0xFFFFFFFF).setUv(0.0f, 1.0f).setLight(fullBright).setNormal(entry, 0.0f, 0.0f, 1.0f);
            consumer.addVertex(entry, x1, y0, z).setColor(0xFFFFFFFF).setUv(1.0f, 1.0f).setLight(fullBright).setNormal(entry, 0.0f, 0.0f, 1.0f);
            consumer.addVertex(entry, x1, y1, z).setColor(0xFFFFFFFF).setUv(1.0f, 0.0f).setLight(fullBright).setNormal(entry, 0.0f, 0.0f, 1.0f);
        });

        if (landscape > 0.02f) {
            renderLandscapeGripHands(mc, matrices, queue, light, landscape);
        }

        matrices.popPose();
    }

    public static Vector2f raycastMouseToCanvas(double mouseX, double mouseY, int screenWidth, int screenHeight) {
        if (!hasValidMvp || screenWidth <= 0 || screenHeight <= 0) {
            return new Vector2f(-1000.0f, -1000.0f);
        }
        float ndcX = (float) ((mouseX / screenWidth) * 2.0 - 1.0);
        float ndcY = (float) (1.0 - (mouseY / screenHeight) * 2.0);

        Vector4f nearPt = new Vector4f(ndcX, ndcY, -1.0f, 1.0f).mul(LAST_INV_MVP);
        Vector4f farPt = new Vector4f(ndcX, ndcY, 1.0f, 1.0f).mul(LAST_INV_MVP);
        if (Math.abs(nearPt.w) < 1e-6f || Math.abs(farPt.w) < 1e-6f) {
            return new Vector2f(-1000.0f, -1000.0f);
        }
        nearPt.div(nearPt.w);
        farPt.div(farPt.w);

        float dz = farPt.z - nearPt.z;
        if (Math.abs(dz) < 1e-6f) {
            return new Vector2f(-1000.0f, -1000.0f);
        }
        float planeZ = PhoneModelMesh.SCREEN_Z + 0.0004f;
        float t = (planeZ - nearPt.z) / dz;
        float hitX = nearPt.x + t * (farPt.x - nearPt.x);
        float hitY = nearPt.y + t * (farPt.y - nearPt.y);

        float u = (hitX - PhoneModelMesh.SCREEN_MIN_X) / (PhoneModelMesh.SCREEN_MAX_X - PhoneModelMesh.SCREEN_MIN_X);
        float v = (PhoneModelMesh.SCREEN_MAX_Y - hitY) / (PhoneModelMesh.SCREEN_MAX_Y - PhoneModelMesh.SCREEN_MIN_Y);
        return new Vector2f(u * PhoneScreenCanvas.WIDTH, v * PhoneScreenCanvas.HEIGHT);
    }

    private static void emitVertex(
            VertexConsumer consumer,
            PoseStack.Pose entry,
            PhoneModelMesh.Vertex v,
            int argb,
            int light,
            float u,
            float visV
    ) {
        consumer.addVertex(entry, v.x(), v.y(), v.z())
                .setColor(argb)
                .setUv(u, visV)
                .setOverlay(OverlayTexture.NO_OVERLAY)
                .setLight(light)
                .setNormal(entry, v.nx(), v.ny(), v.nz());
    }

    static int resolvePartColor(String part, String material, int caseColor) {
        if ("phone_case".equals(part) || "Mat_Case".equals(material)) {
            return 0xFF000000 | (caseColor & 0xFFFFFF);
        }
        if ("Mat_Plateau".equals(material)) {
            return scaleRgb(caseColor, 0.84f, 0);
        }
        if ("Mat_BackPanel".equals(material)) {
            int r = (caseColor >> 16) & 0xFF;
            int g = (caseColor >> 8) & 0xFF;
            int b = caseColor & 0xFF;
            int luma = (r * 3 + g * 6 + b) / 10;
            return luma > 205 ? scaleRgb(caseColor, 0.93f, 0) : scaleRgb(caseColor, 1.18f, 8);
        }
        if ("Mat_CaseRing".equals(material)) {
            return scaleRgb(caseColor, 0.54f, 0);
        }
        if ("Mat_Button".equals(material)) {
            return scaleRgb(caseColor, 0.72f, 0);
        }
        if ("Mat_CameraGlass".equals(material)) {
            return 0xFF0E1117;
        }
        if ("Mat_CameraLens".equals(material)) {
            return 0xFF1D2C4D;
        }
        if ("Mat_SensorDark".equals(material)) {
            return 0xFF13161C;
        }
        if ("Mat_Flash".equals(material)) {
            return 0xFFFFF6E2;
        }
        return 0xFF23262E;
    }

    private static int scaleRgb(int rgb, float factor, int lift) {
        int r = Mth.clamp(Math.round(((rgb >> 16) & 0xFF) * factor) + lift, 0, 255);
        int g = Mth.clamp(Math.round(((rgb >> 8) & 0xFF) * factor) + lift, 0, 255);
        int b = Mth.clamp(Math.round((rgb & 0xFF) * factor) + lift, 0, 255);
        return 0xFF000000 | (r << 16) | (g << 8) | b;
    }

    private static void renderLandscapeGripHands(
            Minecraft mc,
            PoseStack matrices,
            SubmitNodeCollector queue,
            int light,
            float landscape
    ) {
        LocalPlayer player = mc.player;
        if (player == null) {
            return;
        }
        Identifier skinTex = player.getSkin().body().texturePath();
        boolean slim = player.getSkin().model() == PlayerModelType.SLIM;
        float rawGrip = Mth.clamp((landscape - 0.08f) / 0.92f, 0.0f, 1.0f);
        float grip = rawGrip * rawGrip * (3.0f - 2.0f * rawGrip);
        if (grip <= 0.005f) {
            return;
        }
        float slide = 1.0f - grip;

        RenderType handLayer = RenderTypes.entityTranslucent(skinTex);
        queue.submitCustomGeometry(matrices, handLayer, (entry, consumer) -> {
            float armW = slim ? 0.056f : 0.066f;
            float armD = 0.062f;

            for (int sideIdx = 0; sideIdx < 2; sideIdx++) {
                boolean leftSide = (sideIdx == 0);
                float edgeY = leftSide ? PhoneModelMesh.BODY_HEIGHT : 0.0f;
                float dirY = leftSide ? 1.0f : -1.0f;

                int uBase = leftSide ? 32 : 40;
                int vBase = leftSide ? 48 : 16;
                int uSleeve = leftSide ? 48 : 40;
                int vSleeve = leftSide ? 48 : 32;
                int texArmW = slim ? 3 : 4;

                float shiftX = -0.22f * slide;
                float shiftY = dirY * 0.24f * slide;
                float shiftZ = 0.14f * slide;

                Vector3f wrist = new Vector3f(-0.012f + shiftX, edgeY + dirY * 0.018f + shiftY, -0.004f + shiftZ);
                Vector3f shoulderDir = new Vector3f(-0.22f, dirY * 0.16f, 0.28f).normalize();
                Quaternionf armRot = new Quaternionf().rotateTo(new Vector3f(0.0f, 1.0f, 0.0f), shoulderDir);
                armRot.rotateY((float) Math.toRadians(leftSide ? 18.0f : -18.0f));
                Matrix4f forearmMat = new Matrix4f().translate(wrist).rotate(armRot);
                emitSkinCuboid(consumer, entry, forearmMat, light,
                        -armW * 0.5f, armW * 0.5f, -0.015f, 0.27f, -armD * 0.5f, armD * 0.5f,
                        uBase, vBase, texArmW, 12, 4);
                emitSkinCuboid(consumer, entry, forearmMat, light,
                        -armW * 0.5f - 0.003f, armW * 0.5f + 0.003f, -0.017f, 0.273f, -armD * 0.5f - 0.003f, armD * 0.5f + 0.003f,
                        uSleeve, vSleeve, texArmW, 12, 4);
            }
        });
    }

    private static void emitSkinCuboid(
            VertexConsumer consumer,
            PoseStack.Pose entry,
            Matrix4f pose,
            int light,
            float x0, float x1,
            float y0, float y1,
            float z0, float z1,
            int texU, int texV,
            int uW, int uH, int uD
    ) {
        emitSkinQuad(consumer, entry, pose, light,
                x0, y1, z1, x0, y0, z1, x1, y0, z1, x1, y1, z1,
                0.0f, 0.0f, 1.0f,
                texU + uD, texV + uD, uW, uH);
        emitSkinQuad(consumer, entry, pose, light,
                x1, y1, z0, x1, y0, z0, x0, y0, z0, x0, y1, z0,
                0.0f, 0.0f, -1.0f,
                texU + uD + uW + uD, texV + uD, uW, uH);
        emitSkinQuad(consumer, entry, pose, light,
                x0, y1, z0, x0, y0, z0, x0, y0, z1, x0, y1, z1,
                -1.0f, 0.0f, 0.0f,
                texU, texV + uD, uD, uH);
        emitSkinQuad(consumer, entry, pose, light,
                x1, y1, z1, x1, y0, z1, x1, y0, z0, x1, y1, z0,
                1.0f, 0.0f, 0.0f,
                texU + uD + uW, texV + uD, uD, uH);
        emitSkinQuad(consumer, entry, pose, light,
                x0, y1, z0, x0, y1, z1, x1, y1, z1, x1, y1, z0,
                0.0f, 1.0f, 0.0f,
                texU + uD, texV, uW, uD);
        emitSkinQuad(consumer, entry, pose, light,
                x0, y0, z1, x0, y0, z0, x1, y0, z0, x1, y0, z1,
                0.0f, -1.0f, 0.0f,
                texU + uD + uW, texV, uW, uD);
    }

    private static void emitSkinQuad(
            VertexConsumer consumer,
            PoseStack.Pose entry,
            Matrix4f pose,
            int light,
            float ax, float ay, float az,
            float bx, float by, float bz,
            float cx, float cy, float cz,
            float dx, float dy, float dz,
            float nx, float ny, float nz,
            int uPx, int vPx, int wPx, int hPx
    ) {
        float u0 = uPx / 64.0f;
        float u1 = (uPx + wPx) / 64.0f;
        float v0 = vPx / 64.0f;
        float v1 = (vPx + hPx) / 64.0f;
        Vector3f p = new Vector3f();
        Vector3f n = new Vector3f(nx, ny, nz);
        pose.transformDirection(n).normalize();

        pose.transformPosition(p.set(ax, ay, az));
        consumer.addVertex(entry, p.x, p.y, p.z).setColor(0xFFFFFFFF).setUv(u0, v0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(entry, n.x, n.y, n.z);
        pose.transformPosition(p.set(bx, by, bz));
        consumer.addVertex(entry, p.x, p.y, p.z).setColor(0xFFFFFFFF).setUv(u0, v1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(entry, n.x, n.y, n.z);
        pose.transformPosition(p.set(cx, cy, cz));
        consumer.addVertex(entry, p.x, p.y, p.z).setColor(0xFFFFFFFF).setUv(u1, v1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(entry, n.x, n.y, n.z);
        pose.transformPosition(p.set(dx, dy, dz));
        consumer.addVertex(entry, p.x, p.y, p.z).setColor(0xFFFFFFFF).setUv(u1, v0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(entry, n.x, n.y, n.z);
    }
}

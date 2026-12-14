package com.strenthphone.render;

import com.strenthphone.phone.SubwaySurfersState;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.awt.image.DataBufferInt;
import java.io.InputStream;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;
import java.util.WeakHashMap;

public final class SubwayWorld3D {
    public static final int W = 256;
    public static final int H = 438;
    private static final float NEAR_Z = 0.55f;
    private static final float FOG_START = 32.0f;
    private static final float FOG_RANGE = 52.0f;
    private static final int FOG_R = 138;
    private static final int FOG_G = 205;
    private static final int FOG_B = 236;
    private static final float PIX = 0.058f;

    public static final class Tex {
        public final int w;
        public final int h;
        public final int[] px;
        public final boolean slim;
        public final boolean hasHat;

        public Tex(int w, int h, int[] px) {
            this(w, h, px, false, false);
        }

        public Tex(int w, int h, int[] px, boolean slim, boolean hasHat) {
            this.w = w;
            this.h = h;
            this.px = px;
            this.slim = slim;
            this.hasHat = hasHat;
        }
    }

    private static final class Vert {
        float x;
        float y;
        float z;
        float u;
        float v;

        Vert set(float x, float y, float z, float u, float v) {
            this.x = x;
            this.y = y;
            this.z = z;
            this.u = u;
            this.v = v;
            return this;
        }
    }

    private final BufferedImage frame;
    private final int[] colorBuf;
    private final float[] invZBuf;
    private final WeakHashMap<BufferedImage, Tex> skinCache = new WeakHashMap<>();
    private final Map<Integer, Tex> powerSolidCache = new HashMap<>();
    private final Vert projScratch = new Vert();

    public final Tex texSky;
    public final Tex texTrack;
    public final Tex texWallStone;
    public final Tex texTunnelCenter;
    public final Tex texTunnelDouble;
    public final Tex[] texBuildings = new Tex[4];
    public final Tex[] texTrainFront = new Tex[3];
    public final Tex[] texTrainSide = new Tex[3];
    public final Tex[] texTrainRoof = new Tex[3];
    public final Tex texGraffitiSide;
    public final Tex texRamp;
    public final Tex texBarrierLow;
    public final Tex texBarrierHigh;
    public final Tex texSignalPost;
    public final Tex texTree;
    public final Tex texCoin;
    public final Tex texHoverboard;
    public final Tex texJetpack;
    public final Tex texSteel;
    public final Tex texRoofDark;
    public final Tex texGrass;
    public final Tex texSprayBag;
    public final Tex texSprayCan;
    public final Tex texShadow;
    public final Tex texFlameYellow;
    public final Tex texFlameOrange;
    public final Tex texSneakerGlow;

    private float camX;
    private float camY;
    private float camZ;
    private float sinPitch;
    private float cosPitch;
    private float sinYaw;
    private float cosYaw;
    private float focal;
    private float curveX;
    private float curveY;

    private final Vert[] polyA = new Vert[8];
    private final Vert[] polyB = new Vert[8];
    private final Vert q0 = new Vert();
    private final Vert q1 = new Vert();
    private final Vert q2 = new Vert();
    private final Vert q3 = new Vert();

    public SubwayWorld3D() {
        this.frame = new BufferedImage(W, H, BufferedImage.TYPE_INT_ARGB);
        this.colorBuf = ((DataBufferInt) frame.getRaster().getDataBuffer()).getData();
        this.invZBuf = new float[W * H];
        for (int i = 0; i < 8; i++) {
            polyA[i] = new Vert();
            polyB[i] = new Vert();
        }
        this.texSky = loadTex("sky.png", 0xFF4AA8E8);
        this.texTrack = loadTex("track.png", 0xFF8B5A2B);
        this.texWallStone = loadTex("wall_stone.png", 0xFF8C7E74);
        this.texTunnelCenter = loadTex("tunnel_portal_center.png", 0xFF8C7E74);
        this.texTunnelDouble = loadTex("tunnel_portal_double.png", 0xFF8C7E74);
        this.texBuildings[0] = loadTex("bldg_green.png", 0xFF568216);
        this.texBuildings[1] = loadTex("bldg_ochre.png", 0xFFA86C1E);
        this.texBuildings[2] = loadTex("bldg_red.png", 0xFFA2525C);
        this.texBuildings[3] = loadTex("bldg_tan.png", 0xFFB6885C);
        this.texTrainFront[0] = loadTex("train1_front.png", 0xFFC82D26);
        this.texTrainSide[0] = loadTex("train1_side.png", 0xFFC82D26);
        this.texTrainRoof[0] = loadTex("train1_roof.png", 0xFF425B76);
        this.texTrainFront[1] = loadTex("train2_front.png", 0xFF335BB0);
        this.texTrainSide[1] = loadTex("train2_side.png", 0xFF335BB0);
        this.texTrainRoof[1] = loadTex("train2_roof.png", 0xFFE8861A);
        this.texTrainFront[2] = loadTex("train3_front.png", 0xFF263374);
        this.texTrainSide[2] = loadTex("train3_side.png", 0xFF263374);
        this.texTrainRoof[2] = loadTex("train3_roof.png", 0xFF425B76);
        this.texGraffitiSide = loadTex("train_graffiti_side.png", 0xFF335BB0);
        this.texRamp = loadTex("ramp.png", 0xFF9C601A);
        this.texBarrierLow = loadTex("barrier_low.png", 0xFFE63939);
        this.texBarrierHigh = loadTex("barrier_high.png", 0xFFD9C69E);
        this.texSignalPost = loadTex("signal_post.png", 0xFFB82020);
        this.texTree = loadTex("tree.png", 0xFF4D941A);
        this.texCoin = loadTex("coin.png", 0xFFFFD60A);
        this.texHoverboard = loadTex("hoverboard.png", 0xFFD92B2B);
        this.texJetpack = loadTex("jetpack.png", 0xFFE89012);
        this.texSteel = solidTex(0xFF485566);
        this.texRoofDark = solidTex(0xFF3A414E);
        this.texGrass = solidTex(0xFF6B8424);
        this.texSprayBag = solidTex(0xFF2D5E8B);
        this.texSprayCan = solidTex(0xFF2FE6FF);
        this.texShadow = buildShadowTex();
        this.texFlameYellow = solidTex(0xFFFFE04F);
        this.texFlameOrange = solidTex(0xFFFF6E30);
        this.texSneakerGlow = buildSneakerTex();
    }

    public BufferedImage frame() {
        return frame;
    }

    public void setCamera(float x, float y, float z, float pitch, float yaw, float fovDeg, float curveX, float curveY) {
        this.camX = x;
        this.camY = y;
        this.camZ = z;
        this.sinPitch = (float) Math.sin(pitch);
        this.cosPitch = (float) Math.cos(pitch);
        this.sinYaw = (float) Math.sin(yaw);
        this.cosYaw = (float) Math.cos(yaw);
        this.focal = (W * 0.5f) / (float) Math.tan(Math.toRadians(fovDeg * 0.5f));
        this.curveX = curveX;
        this.curveY = curveY;
    }

    public void clearSky(float distance, int horizonY) {
        Arrays.fill(invZBuf, 0f);
        int hy = Math.max(60, Math.min(H - 20, horizonY + 14));
        int sw = texSky.w;
        int sh = texSky.h;
        int[] spx = texSky.px;
        int xShift = ((int) (distance * 0.22f)) % sw;
        if (xShift < 0) {
            xShift += sw;
        }
        for (int y = 0; y < H; y++) {
            int rowOff = y * W;
            if (y < hy) {
                int sy = Math.min(sh - 1, (y * sh) / hy);
                int sRow = sy * sw;
                for (int x = 0; x < W; x++) {
                    int sx = ((x * sw) / W + xShift) % sw;
                    colorBuf[rowOff + x] = spx[sRow + sx];
                }
            } else {
                Arrays.fill(colorBuf, rowOff, rowOff + W, 0xFF000000 | (FOG_R << 16) | (FOG_G << 8) | FOG_B);
            }
        }
    }

    public float[] projectToScreen512(float wx, float wy, float wz) {
        toCamSpace(wx, wy, wz, 0f, 0f, projScratch);
        if (projScratch.z <= NEAR_Z) {
            return null;
        }
        float sx = (W * 0.5f + projScratch.x * focal / projScratch.z) * (512.0f / W);
        float sy = (H * 0.5f - projScratch.y * focal / projScratch.z) * (876.0f / H);
        return new float[]{sx, sy, projScratch.z};
    }

    private void toCamSpace(float wx, float wy, float wz, float u, float v, Vert out) {
        float cwz = Math.max(0f, wz);
        float c2 = cwz * cwz;
        float cwx = wx + curveX * c2;
        float cwy = wy + curveY * c2;
        float dx = cwx - camX;
        float dy = cwy - camY;
        float dz = wz - camZ;
        float rx = dx * cosYaw - dz * sinYaw;
        float rz1 = dx * sinYaw + dz * cosYaw;
        float ry = dy * cosPitch + rz1 * sinPitch;
        float rz = -dy * sinPitch + rz1 * cosPitch;
        out.set(rx, ry, rz, u, v);
    }

    public void drawQuad(
        Tex tex,
        float x0, float y0, float z0, float u0, float v0,
        float x1, float y1, float z1, float u1, float v1,
        float x2, float y2, float z2, float u2, float v2,
        float x3, float y3, float z3, float u3, float v3,
        float shade, boolean cutout, boolean repeatUv, boolean alphaBlend
    ) {
        toCamSpace(x0, y0, z0, u0, v0, q0);
        toCamSpace(x1, y1, z1, u1, v1, q1);
        toCamSpace(x2, y2, z2, u2, v2, q2);
        toCamSpace(x3, y3, z3, u3, v3, q3);
        drawCamTri(tex, q0, q1, q2, shade, cutout, repeatUv, alphaBlend);
        drawCamTri(tex, q0, q2, q3, shade, cutout, repeatUv, alphaBlend);
    }

    private void drawCamTri(Tex tex, Vert a, Vert b, Vert c, float shade, boolean cutout, boolean repeatUv, boolean alphaBlend) {
        if (a.z <= NEAR_Z && b.z <= NEAR_Z && c.z <= NEAR_Z) {
            return;
        }
        if (a.z >= NEAR_Z && b.z >= NEAR_Z && c.z >= NEAR_Z) {
            rasterizeCamTri(tex, a, b, c, shade, cutout, repeatUv, alphaBlend);
            return;
        }
        polyA[0].set(a.x, a.y, a.z, a.u, a.v);
        polyA[1].set(b.x, b.y, b.z, b.u, b.v);
        polyA[2].set(c.x, c.y, c.z, c.u, c.v);
        int count = 3;
        int outCount = 0;
        for (int i = 0; i < count; i++) {
            Vert cur = polyA[i];
            Vert nxt = polyA[(i + 1) % count];
            boolean curIn = cur.z >= NEAR_Z;
            boolean nxtIn = nxt.z >= NEAR_Z;
            if (curIn) {
                polyB[outCount++].set(cur.x, cur.y, cur.z, cur.u, cur.v);
            }
            if (curIn != nxtIn) {
                float t = (NEAR_Z - cur.z) / (nxt.z - cur.z);
                polyB[outCount++].set(
                    cur.x + (nxt.x - cur.x) * t,
                    cur.y + (nxt.y - cur.y) * t,
                    NEAR_Z,
                    cur.u + (nxt.u - cur.u) * t,
                    cur.v + (nxt.v - cur.v) * t
                );
            }
        }
        for (int i = 1; i + 1 < outCount; i++) {
            rasterizeCamTri(tex, polyB[0], polyB[i], polyB[i + 1], shade, cutout, repeatUv, alphaBlend);
        }
    }

    private void rasterizeCamTri(Tex tex, Vert a, Vert b, Vert c, float shade, boolean cutout, boolean repeatUv, boolean alphaBlend) {
        float iz0 = 1.0f / a.z;
        float iz1 = 1.0f / b.z;
        float iz2 = 1.0f / c.z;

        float sx0 = W * 0.5f + a.x * focal * iz0;
        float sy0 = H * 0.5f - a.y * focal * iz0;
        float sx1 = W * 0.5f + b.x * focal * iz1;
        float sy1 = H * 0.5f - b.y * focal * iz1;
        float sx2 = W * 0.5f + c.x * focal * iz2;
        float sy2 = H * 0.5f - c.y * focal * iz2;

        float area = (sx1 - sx0) * (sy2 - sy0) - (sy1 - sy0) * (sx2 - sx0);
        if (Math.abs(area) < 0.25f) {
            return;
        }
        if (area < 0f) {
            float tx = sx1;
            sx1 = sx2;
            sx2 = tx;
            float ty = sy1;
            sy1 = sy2;
            sy2 = ty;
            float tiz = iz1;
            iz1 = iz2;
            iz2 = tiz;
            Vert tv = b;
            b = c;
            c = tv;
            area = -area;
        }

        float invArea = 1.0f / area;
        int minX = Math.max(0, (int) Math.floor(Math.min(sx0, Math.min(sx1, sx2))));
        int maxX = Math.min(W - 1, (int) Math.ceil(Math.max(sx0, Math.max(sx1, sx2))));
        int minY = Math.max(0, (int) Math.floor(Math.min(sy0, Math.min(sy1, sy2))));
        int maxY = Math.min(H - 1, (int) Math.ceil(Math.max(sy0, Math.max(sy1, sy2))));
        if (minX > maxX || minY > maxY) {
            return;
        }

        float dx12 = sy1 - sy2;
        float dx20 = sy2 - sy0;
        float dx01 = sy0 - sy1;

        float db0 = dx12 * invArea;
        float db1 = dx20 * invArea;
        float db2 = dx01 * invArea;
        float dIzDx = db0 * iz0 + db1 * iz1 + db2 * iz2;

        int shadeFP = Math.min(320, Math.max(0, Math.round(shade * 256.0f)));
        int tw = tex.w;
        int th = tex.h;
        int[] tpx = tex.px;

        if (tw == 1 && th == 1 && !alphaBlend) {
            int baseRgb = tpx[0];
            if (cutout && ((baseRgb >>> 24) & 0xFF) <= 45) {
                return;
            }
            int baseR = Math.min(255, (((baseRgb >> 16) & 0xFF) * shadeFP) >> 8);
            int baseG = Math.min(255, (((baseRgb >> 8) & 0xFF) * shadeFP) >> 8);
            int baseB = Math.min(255, ((baseRgb & 0xFF) * shadeFP) >> 8);
            int solidOpaque = 0xFF000000 | (baseR << 16) | (baseG << 8) | baseB;

            for (int py = minY; py <= maxY; py++) {
                float fy = py + 0.5f;
                float fxStart = minX + 0.5f;
                float w0 = (sx1 - fxStart) * (sy2 - fy) - (sy1 - fy) * (sx2 - fxStart);
                float w1 = (sx2 - fxStart) * (sy0 - fy) - (sy2 - fy) * (sx0 - fxStart);
                float w2 = (sx0 - fxStart) * (sy1 - fy) - (sy0 - fy) * (sx1 - fxStart);
                float iz = (w0 * iz0 + w1 * iz1 + w2 * iz2) * invArea;
                int rowOff = py * W;
                for (int px = minX; px <= maxX; px++) {
                    if (w0 >= -0.001f && w1 >= -0.001f && w2 >= -0.001f && iz > invZBuf[rowOff + px]) {
                        int idx = rowOff + px;
                        invZBuf[idx] = iz;
                        float z = 1.0f / iz;
                        if (z > FOG_START) {
                            float ft = (z - FOG_START) * (1.0f / FOG_RANGE);
                            if (ft > 0.86f) {
                                ft = 0.86f;
                            }
                            int fogFP = (int) (ft * 256.0f);
                            int omtFP = 256 - fogFP;
                            int r = (baseR * omtFP + FOG_R * fogFP) >> 8;
                            int g = (baseG * omtFP + FOG_G * fogFP) >> 8;
                            int bl = (baseB * omtFP + FOG_B * fogFP) >> 8;
                            colorBuf[idx] = 0xFF000000 | (r << 16) | (g << 8) | bl;
                        } else {
                            colorBuf[idx] = solidOpaque;
                        }
                    }
                    w0 += dx12;
                    w1 += dx20;
                    w2 += dx01;
                    iz += dIzDx;
                }
            }
            return;
        }

        float twF = tw - 0.001f;
        float thF = th - 0.001f;
        float suoz0 = a.u * (repeatUv ? tw : twF) * iz0;
        float svoz0 = a.v * (repeatUv ? th : thF) * iz0;
        float suoz1 = b.u * (repeatUv ? tw : twF) * iz1;
        float svoz1 = b.v * (repeatUv ? th : thF) * iz1;
        float suoz2 = c.u * (repeatUv ? tw : twF) * iz2;
        float svoz2 = c.v * (repeatUv ? th : thF) * iz2;

        float dUozDx = db0 * suoz0 + db1 * suoz1 + db2 * suoz2;
        float dVozDx = db0 * svoz0 + db1 * svoz1 + db2 * svoz2;

        for (int py = minY; py <= maxY; py++) {
            float fy = py + 0.5f;
            float fxStart = minX + 0.5f;
            float w0 = (sx1 - fxStart) * (sy2 - fy) - (sy1 - fy) * (sx2 - fxStart);
            float w1 = (sx2 - fxStart) * (sy0 - fy) - (sy2 - fy) * (sx0 - fxStart);
            float w2 = (sx0 - fxStart) * (sy1 - fy) - (sy0 - fy) * (sx1 - fxStart);
            float b0 = w0 * invArea;
            float b1 = w1 * invArea;
            float b2 = w2 * invArea;
            float iz = b0 * iz0 + b1 * iz1 + b2 * iz2;
            float uoz = b0 * suoz0 + b1 * suoz1 + b2 * suoz2;
            float voz = b0 * svoz0 + b1 * svoz1 + b2 * svoz2;
            int rowOff = py * W;
            for (int px = minX; px <= maxX; px++) {
                if (w0 >= -0.001f && w1 >= -0.001f && w2 >= -0.001f) {
                    int idx = rowOff + px;
                    if (iz > invZBuf[idx]) {
                        float z = 1.0f / iz;
                        float pu = uoz * z;
                        float pv = voz * z;
                        int tx;
                        int ty;
                        if (repeatUv) {
                            tx = (int) pu;
                            if (pu < 0f && tx != pu) {
                                tx--;
                            }
                            tx %= tw;
                            if (tx < 0) {
                                tx += tw;
                            }
                            ty = (int) pv;
                            if (pv < 0f && ty != pv) {
                                ty--;
                            }
                            ty %= th;
                            if (ty < 0) {
                                ty += th;
                            }
                        } else {
                            tx = pu <= 0f ? 0 : (pu >= twF ? tw - 1 : (int) pu);
                            ty = pv <= 0f ? 0 : (pv >= thF ? th - 1 : (int) pv);
                        }
                        int rgb = tpx[ty * tw + tx];
                        int alpha = (rgb >>> 24) & 0xFF;
                        if (alphaBlend) {
                            if (alpha > 8) {
                                int aFP = alpha;
                                int invAFP = 255 - aFP;
                                int dst = colorBuf[idx];
                                int dr = (dst >> 16) & 0xFF;
                                int dg = (dst >> 8) & 0xFF;
                                int db = dst & 0xFF;
                                int sr = Math.min(255, (((rgb >> 16) & 0xFF) * shadeFP) >> 8);
                                int sg = Math.min(255, (((rgb >> 8) & 0xFF) * shadeFP) >> 8);
                                int sb = Math.min(255, ((rgb & 0xFF) * shadeFP) >> 8);
                                int r = (dr * invAFP + sr * aFP) / 255;
                                int g = (dg * invAFP + sg * aFP) / 255;
                                int bl = (db * invAFP + sb * aFP) / 255;
                                colorBuf[idx] = 0xFF000000 | (r << 16) | (g << 8) | bl;
                            }
                        } else if (!cutout || alpha > 45) {
                            invZBuf[idx] = iz;
                            int r = Math.min(255, (((rgb >> 16) & 0xFF) * shadeFP) >> 8);
                            int g = Math.min(255, (((rgb >> 8) & 0xFF) * shadeFP) >> 8);
                            int bl = Math.min(255, ((rgb & 0xFF) * shadeFP) >> 8);
                            if (z > FOG_START) {
                                float ft = (z - FOG_START) * (1.0f / FOG_RANGE);
                                if (ft > 0.86f) {
                                    ft = 0.86f;
                                }
                                int fogFP = (int) (ft * 256.0f);
                                int omtFP = 256 - fogFP;
                                r = (r * omtFP + FOG_R * fogFP) >> 8;
                                g = (g * omtFP + FOG_G * fogFP) >> 8;
                                bl = (bl * omtFP + FOG_B * fogFP) >> 8;
                            }
                            colorBuf[idx] = 0xFF000000 | (r << 16) | (g << 8) | bl;
                        }
                    }
                }
                w0 += dx12;
                w1 += dx20;
                w2 += dx01;
                iz += dIzDx;
                uoz += dUozDx;
                voz += dVozDx;
            }
        }
    }

    public void drawGroundShadow(float cx, float cz, float rx, float rz) {
        drawGroundShadowAt(cx, 0.03f, cz, rx, rz);
    }

    public void drawGroundShadowAt(float cx, float cy, float cz, float rx, float rz) {
        drawQuad(texShadow, cx - rx, cy, cz + rz, 0f, 0f, cx + rx, cy, cz + rz, 1f, 0f, cx + rx, cy, cz - rz, 1f, 1f, cx - rx, cy, cz - rz, 0f, 1f, 1.0f, false, false, true);
    }

    public void drawBox(
        float cx, float cy, float cz, float hx, float hy, float hz,
        Tex front, Tex back, Tex left, Tex right, Tex top, Tex bottom,
        float uRepX, float vRepY, float vRepZ
    ) {
        float x0 = cx - hx;
        float x1 = cx + hx;
        float y0 = cy - hy;
        float y1 = cy + hy;
        float z0 = cz - hz;
        float z1 = cz + hz;
        if (front != null) {
            drawQuad(front, x0, y1, z0, 0f, 0f, x1, y1, z0, uRepX, 0f, x1, y0, z0, uRepX, vRepY, x0, y0, z0, 0f, vRepY, 1.02f, false, true, false);
        }
        if (back != null) {
            drawQuad(back, x1, y1, z1, 0f, 0f, x0, y1, z1, uRepX, 0f, x0, y0, z1, uRepX, vRepY, x1, y0, z1, 0f, vRepY, 0.78f, false, true, false);
        }
        if (left != null) {
            drawQuad(left, x0, y1, z1, 0f, 0f, x0, y1, z0, vRepZ, 0f, x0, y0, z0, vRepZ, vRepY, x0, y0, z1, 0f, vRepY, 0.88f, false, true, false);
        }
        if (right != null) {
            drawQuad(right, x1, y1, z0, 0f, 0f, x1, y1, z1, vRepZ, 0f, x1, y0, z1, vRepZ, vRepY, x1, y0, z0, 0f, vRepY, 0.84f, false, true, false);
        }
        if (top != null) {
            drawQuad(top, x0, y1, z1, 0f, 0f, x1, y1, z1, uRepX, 0f, x1, y1, z0, uRepX, vRepZ, x0, y1, z0, 0f, vRepZ, 1.05f, false, true, false);
        }
        if (bottom != null) {
            drawQuad(bottom, x0, y0, z0, 0f, 0f, x1, y0, z0, uRepX, 0f, x1, y0, z1, uRepX, vRepZ, x0, y0, z1, 0f, vRepZ, 0.65f, false, true, false);
        }
    }

    public void drawTrain(float cx, float z0, float z1, int variant, boolean graffiti) {
        int v = Math.abs(variant) % 3;
        Tex front = texTrainFront[v];
        Tex side = graffiti ? texGraffitiSide : texTrainSide[v];
        Tex roof = texTrainRoof[v];
        float hx = 1.08f;
        float hy = SubwaySurfersState.TRAIN_HEIGHT * 0.5f;
        float hz = (z1 - z0) * 0.5f;
        float cz = (z0 + z1) * 0.5f;
        float repZ = Math.max(1.0f, (z1 - z0) / 5.2f);
        drawGroundShadow(cx, cz, hx * 1.18f, hz * 1.03f);
        drawBox(cx, hy + 0.14f, cz, hx, hy - 0.07f, hz, front, front, side, side, roof, null, 1f, 1f, repZ);
        drawBox(cx, 0.11f, cz, hx * 0.94f, 0.11f, hz * 0.98f, texSteel, texSteel, texSteel, texSteel, null, null, 1f, 1f, repZ);
    }

    public void drawRamp(float cx, float z0, float z1) {
        float hx = 1.05f;
        float h = SubwaySurfersState.TRAIN_HEIGHT + 0.04f;
        float x0 = cx - hx;
        float x1 = cx + hx;
        drawQuad(texRamp, x0, h, z1, 0f, 0f, x1, h, z1, 1f, 0f, x1, 0.04f, z0, 1f, 1f, x0, 0.04f, z0, 0f, 1f, 1.0f, false, false, false);
        drawQuad(texSteel, x0, h, z1, 0f, 0f, x0, 0.04f, z0, 1f, 1f, x0, 0f, z1, 1f, 0f, x0, 0f, z1, 0f, 0f, 0.78f, false, false, false);
        drawQuad(texSteel, x1, h, z1, 0f, 0f, x1, 0f, z1, 0f, 1f, x1, 0.04f, z0, 1f, 1f, x1, 0.04f, z0, 1f, 1f, 0.74f, false, false, false);
    }

    public void drawBarrierLow(float cx, float cz) {
        drawGroundShadow(cx, cz, 1.1f, 0.35f);
        drawBox(cx, 0.56f, cz, 1.08f, 0.32f, 0.12f, texBarrierLow, texBarrierLow, texSteel, texSteel, texBarrierLow, null, 1f, 1f, 1f);
        drawBox(cx - 0.85f, 0.28f, cz, 0.08f, 0.28f, 0.09f, texSteel, texSteel, texSteel, texSteel, null, null, 1f, 1f, 1f);
        drawBox(cx + 0.85f, 0.28f, cz, 0.08f, 0.28f, 0.09f, texSteel, texSteel, texSteel, texSteel, null, null, 1f, 1f, 1f);
    }

    public void drawBarrierHigh(float cx, float cz) {
        drawGroundShadow(cx, cz, 1.15f, 0.35f);
        drawBox(cx, 1.72f, cz, 1.14f, 0.38f, 0.12f, texBarrierHigh, texBarrierHigh, texSteel, texSteel, texBarrierHigh, null, 1f, 1f, 1f);
        drawBox(cx - 0.98f, 0.92f, cz, 0.09f, 0.92f, 0.09f, texSteel, texSteel, texSteel, texSteel, null, null, 1f, 1f, 1f);
        drawBox(cx + 0.98f, 0.92f, cz, 0.09f, 0.92f, 0.09f, texSteel, texSteel, texSteel, texSteel, null, null, 1f, 1f, 1f);
    }

    public void drawSprayBag(float cx, float cz) {
        drawGroundShadow(cx, cz, 0.48f, 0.32f);
        drawBox(cx, 0.24f, cz, 0.36f, 0.22f, 0.24f, texSprayBag, texSprayBag, texSprayBag, texSprayBag, texSprayBag, null, 1f, 1f, 1f);
        drawBox(cx + 0.28f, 0.14f, cz - 0.16f, 0.07f, 0.14f, 0.07f, texSprayCan, texSprayCan, texSprayCan, texSprayCan, texSteel, null, 1f, 1f, 1f);
    }

    public void drawCoin3D(float cx, float cy, float cz, float spinAngle) {
        float c = (float) Math.cos(spinAngle);
        float s = (float) Math.sin(spinAngle);
        float r = 0.32f;
        float t = 0.045f;
        float x0 = cx - r * c;
        float x1 = cx + r * c;
        float z0 = cz - r * s;
        float z1 = cz + r * s;
        float nX = -s * t;
        float nZ = c * t;
        drawQuad(texCoin, x0 + nX, cy + r, z0 + nZ, 0f, 0f, x1 + nX, cy + r, z1 + nZ, 1f, 0f, x1 + nX, cy - r, z1 + nZ, 1f, 1f, x0 + nX, cy - r, z0 + nZ, 0f, 1f, 1.06f, true, false, false);
        drawQuad(texCoin, x1 - nX, cy + r, z1 - nZ, 0f, 0f, x0 - nX, cy + r, z0 - nZ, 1f, 0f, x0 - nX, cy - r, z0 - nZ, 1f, 1f, x1 - nX, cy - r, z1 - nZ, 0f, 1f, 0.96f, true, false, false);
    }

    public void drawPowerUpPedestal(float cx, float cy, float cz, int colorRgb, float spinAngle) {
        Tex glow = powerSolidCache.computeIfAbsent(colorRgb, SubwayWorld3D::solidTex);
        float c = (float) Math.cos(spinAngle);
        float s = (float) Math.sin(spinAngle);
        float r = 0.36f;
        drawQuad(glow, cx - r * c, cy + r, cz - r * s, 0f, 0f, cx + r * c, cy + r, cz + r * s, 1f, 0f, cx + r * c, cy - r, cz + r * s, 1f, 1f, cx - r * c, cy - r, cz - r * s, 0f, 1f, 1.05f, false, false, false);
    }

    public void drawWorldTrackStrip(float z0, float z1, float distScroll) {
        float v0 = (z0 + distScroll) * 0.14f;
        float v1 = (z1 + distScroll) * 0.14f;
        drawQuad(texTrack, -4.10f, 0f, z1, 0f, v1, 4.10f, 0f, z1, 1f, v1, 4.10f, 0f, z0, 1f, v0, -4.10f, 0f, z0, 0f, v0, 1.02f, false, true, false);
        drawQuad(texGrass, -12.0f, -0.02f, z1, 0f, v1, -4.10f, -0.02f, z1, 1f, v1, -4.10f, -0.02f, z0, 1f, v0, -12.0f, -0.02f, z0, 0f, v0, 0.96f, false, true, false);
        drawQuad(texGrass, 4.10f, -0.02f, z1, 0f, v1, 12.0f, -0.02f, z1, 1f, v1, 12.0f, -0.02f, z0, 1f, v0, 4.10f, -0.02f, z0, 0f, v0, 0.96f, false, true, false);

        float wallH = 2.65f;
        float wv0 = (z0 + distScroll) * 0.16f;
        float wv1 = (z1 + distScroll) * 0.16f;
        drawQuad(texWallStone, -4.20f, wallH, z1, wv1, 0f, -4.20f, wallH, z0, wv0, 0f, -4.20f, 0f, z0, wv0, 1f, -4.20f, 0f, z1, wv1, 1f, 0.94f, false, true, false);
        drawQuad(texWallStone, 4.20f, wallH, z0, wv0, 0f, 4.20f, wallH, z1, wv1, 0f, 4.20f, 0f, z1, wv1, 1f, 4.20f, 0f, z0, wv0, 1f, 0.88f, false, true, false);
        drawQuad(texWallStone, -5.60f, wallH, z1, 0f, wv1, -4.20f, wallH, z1, 1f, wv1, -4.20f, wallH, z0, 1f, wv0, -5.60f, wallH, z0, 0f, wv0, 1.02f, false, true, false);
        drawQuad(texWallStone, 4.20f, wallH, z1, 0f, wv1, 5.60f, wallH, z1, 1f, wv1, 5.60f, wallH, z0, 1f, wv0, 4.20f, wallH, z0, 0f, wv0, 1.02f, false, true, false);
    }

    public void drawSideCityBlock(float z, int index) {
        Tex leftTex = texBuildings[Math.abs(index) % 4];
        Tex rightTex = texBuildings[Math.abs(index + 2) % 4];
        float lh = 6.2f + (Math.abs(index * 7) % 4) * 1.1f;
        float rh = 6.4f + (Math.abs(index * 5 + 1) % 4) * 1.1f;
        drawBox(-6.65f, 2.65f + lh * 0.5f, z + 5.0f, 2.25f, lh * 0.5f, 4.6f, leftTex, leftTex, leftTex, leftTex, texRoofDark, null, 1f, 1f, 1f);
        drawBox(6.65f, 2.65f + rh * 0.5f, z + 7.0f, 2.25f, rh * 0.5f, 4.6f, rightTex, rightTex, rightTex, rightTex, texRoofDark, null, 1f, 1f, 1f);

        drawQuad(texTree, -5.45f, 5.35f, z + 11.2f, 0f, 0f, -3.55f, 5.35f, z + 11.2f, 1f, 0f, -3.55f, 2.45f, z + 11.2f, 1f, 1f, -5.45f, 2.45f, z + 11.2f, 0f, 1f, 1.0f, true, false, false);
        drawQuad(texTree, 3.55f, 5.35f, z + 1.8f, 0f, 0f, 5.45f, 5.35f, z + 1.8f, 1f, 0f, 5.45f, 2.45f, z + 1.8f, 1f, 1f, 3.55f, 2.45f, z + 1.8f, 0f, 1f, 1.0f, true, false, false);

        if ((index & 1) == 0) {
            drawQuad(texSignalPost, 3.62f, 3.4f, z + 0.5f, 0f, 0f, 4.32f, 3.4f, z + 0.5f, 1f, 0f, 4.32f, 0.2f, z + 0.5f, 1f, 1f, 3.62f, 0.2f, z + 0.5f, 0f, 1f, 1.0f, true, false, false);
        }
    }

    public void drawOverpassBridge(float z) {
        drawGroundShadow(0f, z + 2.2f, 4.15f, 2.5f);
        drawQuad(texTunnelDouble, -4.55f, 6.60f, z, 0f, 0f, 4.55f, 6.60f, z, 1f, 0f, 4.55f, 4.75f, z, 1f, 0.36f, -4.55f, 4.75f, z, 0f, 0.36f, 1.02f, false, false, false);
        drawBox(0f, 5.68f, z + 2.3f, 4.60f, 0.92f, 2.25f, null, texWallStone, texWallStone, texWallStone, texWallStone, texRoofDark, 2f, 1f, 1f);
        drawBox(-4.62f, 3.30f, z + 2.2f, 0.45f, 3.30f, 2.35f, texWallStone, texWallStone, texWallStone, texWallStone, texWallStone, null, 1f, 2f, 1f);
        drawBox(4.62f, 3.30f, z + 2.2f, 0.45f, 3.30f, 2.35f, texWallStone, texWallStone, texWallStone, texWallStone, texWallStone, null, 1f, 2f, 1f);
    }

    public void drawMinecraftPlayer3D(
        BufferedImage skinImg,
        float wx, float wy, float wz,
        float charRotY, float leanZ,
        float runCycle, boolean spraying, boolean rolling, boolean airJump,
        boolean hasHoverboard, boolean hasJetpack, boolean hasSneakers, float jetpackFlicker, boolean stumble,
        float scaleFactor
    ) {
        drawMinecraftPlayer3D(
            skinImg, wx, wy, wz, 0.0f, charRotY, leanZ, runCycle,
            spraying, rolling, airJump, hasHoverboard, hasJetpack, hasSneakers, jetpackFlicker, stumble, scaleFactor
        );
    }

    public void drawMinecraftPlayer3D(
        BufferedImage skinImg,
        float wx, float wy, float wz, float shadowY,
        float charRotY, float leanZ,
        float runCycle, boolean spraying, boolean rolling, boolean airJump,
        boolean hasHoverboard, boolean hasJetpack, boolean hasSneakers, float jetpackFlicker, boolean stumble,
        float scaleFactor
    ) {
        drawMinecraftPlayer3D(
            skinImg, wx, wy, wz, shadowY, charRotY, leanZ, runCycle,
            false, false, spraying, rolling, airJump,
            hasHoverboard, hasJetpack, hasSneakers, jetpackFlicker, stumble, scaleFactor
        );
    }

    public void drawMinecraftPlayer3D(
        BufferedImage skinImg,
        float wx, float wy, float wz, float shadowY,
        float charRotY, float leanZ,
        float runCycle, boolean idle, boolean pointing,
        boolean spraying, boolean rolling, boolean airJump,
        boolean hasHoverboard, boolean hasJetpack, boolean hasSneakers, float jetpackFlicker, boolean stumble,
        float scaleFactor
    ) {
        Tex tex = getSkinTex(skinImg);
        boolean legacy = tex.h * 2 == tex.w;
        boolean slim = tex.slim;
        boolean drawHat = tex.hasHat;
        int armW = slim ? 3 : 4;
        float s = PIX * scaleFactor;
        float cosR = (float) Math.cos(charRotY);
        float sinR = (float) Math.sin(charRotY);
        float cosL = (float) Math.cos(leanZ);
        float sinL = (float) Math.sin(leanZ);

        float heightAboveFloor = Math.max(0.0f, wy - shadowY);
        float shadowScale = Math.max(0.35f, 1.0f - heightAboveFloor * 0.14f) * scaleFactor;
        if (heightAboveFloor < 4.5f) {
            drawGroundShadowAt(wx, shadowY + 0.03f, wz, 0.56f * shadowScale, 0.52f * shadowScale);
        }

        float legSwing = idle ? 0.0f : (rolling ? 0.65f : (airJump ? 0.72f : (float) Math.sin(runCycle) * 0.82f));
        float armSwing = idle ? (float) Math.sin(runCycle * 0.55f) * 0.05f : (rolling ? -0.55f : (airJump ? -1.05f : -(float) Math.sin(runCycle) * 0.76f));
        float bob = idle ? (float) Math.sin(runCycle * 0.65f) * 0.016f : (rolling ? -0.34f : (hasHoverboard ? (float) Math.sin(runCycle * 0.6f) * 0.05f + 0.18f : Math.abs((float) Math.sin(runCycle)) * 0.08f));
        float pitchBody = idle ? (spraying ? -0.09f : 0.03f) : (rolling ? 1.12f : (spraying ? -0.14f : (hasHoverboard ? 0.08f : 0.18f)));
        if (stumble) {
            pitchBody += 0.25f;
        }

        if (hasHoverboard) {
            float by = wy + 0.14f * scaleFactor;
            drawRotatedLocalBox(texHoverboard, 0f, 0f, 0f, 0.36f * scaleFactor, 0.045f * scaleFactor, 0.92f * scaleFactor, 0f, 0f, 1f, 1f, 0f, 0f, wx, by, wz, cosR, sinR, cosL, sinL, true);
        }

        float rootY = wy + (12f * s) + bob * scaleFactor;
        float bodyPitchSin = (float) Math.sin(pitchBody);
        float bodyPitchCos = (float) Math.cos(pitchBody);

        float legOffY = -6f * s;
        float rightLegRot = hasHoverboard ? -0.22f : legSwing;
        float leftLegRot = hasHoverboard ? 0.28f : -legSwing;
        drawLimbBox(tex, 2f * s, 0f, 0f, 0f, legOffY, 0f, 4, 12, 4, 0, 16, 0f, s, rightLegRot, 0f, wx, rootY, wz, cosR, sinR, cosL, sinL, false);
        if (!legacy) {
            drawLimbBox(tex, 2f * s, 0f, 0f, 0f, legOffY, 0f, 4, 12, 4, 0, 32, 0.26f * s, s, rightLegRot, 0f, wx, rootY, wz, cosR, sinR, cosL, sinL, true);
        }
        drawLimbBox(tex, -2f * s, 0f, 0f, 0f, legOffY, 0f, 4, 12, 4, legacy ? 0 : 16, legacy ? 16 : 48, 0f, s, leftLegRot, 0f, wx, rootY, wz, cosR, sinR, cosL, sinL, false);
        if (hasSneakers) {
            drawPivotedLocalBox(texSneakerGlow, 2f * s, 0f, 0f, 0f, -10.3f * s, 0.65f * s, 2.35f * s, 2.0f * s, 3.0f * s, rightLegRot, 0f, wx, rootY, wz, cosR, sinR, cosL, sinL);
            drawPivotedLocalBox(texSneakerGlow, -2f * s, 0f, 0f, 0f, -10.3f * s, 0.65f * s, 2.35f * s, 2.0f * s, 3.0f * s, leftLegRot, 0f, wx, rootY, wz, cosR, sinR, cosL, sinL);
        }
        if (!legacy) {
            drawLimbBox(tex, -2f * s, 0f, 0f, 0f, legOffY, 0f, 4, 12, 4, 0, 48, 0.26f * s, s, leftLegRot, 0f, wx, rootY, wz, cosR, sinR, cosL, sinL, true);
        }

        float torsoPivotY = 6f * s;
        drawLimbBox(tex, 0f, torsoPivotY, 0f, 0f, 0f, 0f, 8, 12, 4, 16, 16, 0f, s, pitchBody, 0f, wx, rootY, wz, cosR, sinR, cosL, sinL, false);
        if (!legacy) {
            drawLimbBox(tex, 0f, torsoPivotY, 0f, 0f, 0f, 0f, 8, 12, 4, 16, 32, 0.28f * s, s, pitchBody, 0f, wx, rootY, wz, cosR, sinR, cosL, sinL, true);
        }

        if (hasJetpack) {
            float jpBackZ = -4.0f * s;
            float jpY = torsoPivotY + 1f * s;
            float rpX = 2.4f * s;
            float lpX = -2.4f * s;
            drawRotatedLocalBox(texJetpack, rpX, jpY, jpBackZ, 1.9f * s, 4.8f * s, 1.9f * s, 0f, 0f, 1f, 1f, pitchBody, 0f, wx, rootY, wz, cosR, sinR, cosL, sinL, false);
            drawRotatedLocalBox(texJetpack, lpX, jpY, jpBackZ, 1.9f * s, 4.8f * s, 1.9f * s, 0f, 0f, 1f, 1f, pitchBody, 0f, wx, rootY, wz, cosR, sinR, cosL, sinL, false);
            float fh = (2.8f + jetpackFlicker * 2.2f) * s;
            Tex flameTex = jetpackFlicker > 0.5f ? texFlameYellow : texFlameOrange;
            drawRotatedLocalBox(flameTex, rpX, jpY - 5.2f * s, jpBackZ, 1.1f * s, fh, 1.1f * s, 0f, 0f, 1f, 1f, pitchBody, 0f, wx, rootY, wz, cosR, sinR, cosL, sinL, false);
            drawRotatedLocalBox(flameTex, lpX, jpY - 5.2f * s, jpBackZ, 1.1f * s, fh, 1.1f * s, 0f, 0f, 1f, 1f, pitchBody, 0f, wx, rootY, wz, cosR, sinR, cosL, sinL, false);
        }

        float shoulderY = 10.5f * s * bodyPitchCos;
        float shoulderZ = 10.5f * s * bodyPitchSin;
        float armXOff = (4f + armW * 0.5f) * s;
        float rightArmRot = spraying ? (-1.42f + (float) Math.sin(runCycle) * 0.22f) : (pointing ? -1.48f : (hasJetpack ? 0.45f : armSwing));
        float rightArmZ = spraying ? (0.10f + (float) Math.cos(runCycle * 0.7f) * 0.16f) : 0.10f;
        float leftArmRot = spraying ? 0.14f : (pointing ? 0.20f : (hasJetpack ? 0.45f : -armSwing));

        drawLimbBox(tex, armXOff, shoulderY, shoulderZ, 0f, -5f * s, 0f, armW, 12, 4, 40, 16, 0f, s, rightArmRot, rightArmZ, wx, rootY, wz, cosR, sinR, cosL, sinL, false);
        if (!legacy) {
            drawLimbBox(tex, armXOff, shoulderY, shoulderZ, 0f, -5f * s, 0f, armW, 12, 4, 40, 32, 0.25f * s, s, rightArmRot, rightArmZ, wx, rootY, wz, cosR, sinR, cosL, sinL, true);
        }
        drawLimbBox(tex, -armXOff, shoulderY, shoulderZ, 0f, -5f * s, 0f, armW, 12, 4, legacy ? 40 : 32, legacy ? 16 : 48, 0f, s, leftArmRot, -0.10f, wx, rootY, wz, cosR, sinR, cosL, sinL, false);
        if (!legacy) {
            drawLimbBox(tex, -armXOff, shoulderY, shoulderZ, 0f, -5f * s, 0f, armW, 12, 4, 48, 48, 0.25f * s, s, leftArmRot, -0.10f, wx, rootY, wz, cosR, sinR, cosL, sinL, true);
        }

        if (spraying) {
            float handY = shoulderY - 9.5f * s * (float) Math.cos(rightArmRot);
            float handZ = shoulderZ - 9.5f * s * (float) Math.sin(rightArmRot);
            drawRotatedLocalBox(texSprayCan, armXOff, handY, handZ + 1.2f * s, 1.3f * s, 2.2f * s, 1.3f * s, 0f, 0f, 1f, 1f, 0f, 0f, wx, rootY, wz, cosR, sinR, cosL, sinL, false);
        }

        float neckY = 12f * s * bodyPitchCos;
        float neckZ = 12f * s * bodyPitchSin;
        float headYaw = stumble ? 0.35f : (spraying ? -0.15f : 0f);
        drawLimbBox(tex, 0f, neckY, neckZ, 0f, 4f * s, 0f, 8, 8, 8, 0, 0, 0f, s, pitchBody * 0.4f, headYaw, wx, rootY, wz, cosR, sinR, cosL, sinL, false);
        if (drawHat) {
            drawLimbBox(tex, 0f, neckY, neckZ, 0f, 4f * s, 0f, 8, 8, 8, 32, 0, 0.45f * s, s, pitchBody * 0.4f, headYaw, wx, rootY, wz, cosR, sinR, cosL, sinL, true);
        }
    }

    private void drawLimbBox(
        Tex tex,
        float pivX, float pivY, float pivZ,
        float offX, float offY, float offZ,
        int pw, int ph, int pd,
        int u, int v, float inflate, float s,
        float rotX, float rotZ,
        float wx, float wy, float wz,
        float cosR, float sinR, float cosL, float sinL,
        boolean cutout
    ) {
        float hx = pw * s * 0.5f + inflate;
        float hy = ph * s * 0.5f + inflate;
        float hz = pd * s * 0.5f + inflate;

        float sinX = (float) Math.sin(rotX);
        float cosX = (float) Math.cos(rotX);
        float sinZ = (float) Math.sin(rotZ);
        float cosZ = (float) Math.cos(rotZ);

        float[][] localCorners = new float[8][3];
        int idx = 0;
        for (int sx = -1; sx <= 1; sx += 2) {
            for (int sy = -1; sy <= 1; sy += 2) {
                for (int sz = -1; sz <= 1; sz += 2) {
                    float lx = offX + sx * hx;
                    float ly = offY + sy * hy;
                    float lz = offZ + sz * hz;
                    float yx = ly * cosX - lz * sinX;
                    float zx = ly * sinX + lz * cosX;
                    float xz = lx * cosZ - yx * sinZ;
                    float yz = lx * sinZ + yx * cosZ;
                    float px = pivX + xz;
                    float py = pivY + yz;
                    float pz = pivZ + zx;

                    float lpx = px * cosL - py * sinL;
                    float lpy = px * sinL + py * cosL;

                    localCorners[idx][0] = wx + lpx * cosR + pz * sinR;
                    localCorners[idx][1] = wy + lpy;
                    localCorners[idx][2] = wz - lpx * sinR + pz * cosR;
                    idx++;
                }
            }
        }
        float u0 = 1f / tex.w;
        float v0 = 1f / tex.h;

        float tuTop0 = (u + pd) * u0;
        float tvTop0 = v * v0;
        float tuTop1 = (u + pd + pw) * u0;
        float tvTop1 = (v + pd) * v0;

        float tuBot0 = (u + pd + pw) * u0;
        float tvBot0 = v * v0;
        float tuBot1 = (u + pd + pw + pw) * u0;
        float tvBot1 = (v + pd) * v0;

        float tuPosX0 = u * u0;
        float tvSide0 = (v + pd) * v0;
        float tuPosX1 = (u + pd) * u0;
        float tvSide1 = (v + pd + ph) * v0;

        float tuFront0 = (u + pd) * u0;
        float tuFront1 = (u + pd + pw) * u0;

        float tuNegX0 = (u + pd + pw) * u0;
        float tuNegX1 = (u + pd + pw + pd) * u0;

        float tuBack0 = (u + pd + pw + pd) * u0;
        float tuBack1 = (u + pd + pw + pd + pw) * u0;

        float[] p000 = localCorners[0];
        float[] p001 = localCorners[1];
        float[] p010 = localCorners[2];
        float[] p011 = localCorners[3];
        float[] p100 = localCorners[4];
        float[] p101 = localCorners[5];
        float[] p110 = localCorners[6];
        float[] p111 = localCorners[7];

        drawQuad(tex, p111[0], p111[1], p111[2], tuFront0, tvSide0, p011[0], p011[1], p011[2], tuFront1, tvSide0, p001[0], p001[1], p001[2], tuFront1, tvSide1, p101[0], p101[1], p101[2], tuFront0, tvSide1, 1.03f, cutout, false, false);
        drawQuad(tex, p010[0], p010[1], p010[2], tuBack0, tvSide0, p110[0], p110[1], p110[2], tuBack1, tvSide0, p100[0], p100[1], p100[2], tuBack1, tvSide1, p000[0], p000[1], p000[2], tuBack0, tvSide1, 0.99f, cutout, false, false);
        drawQuad(tex, p110[0], p110[1], p110[2], tuPosX0, tvSide0, p111[0], p111[1], p111[2], tuPosX1, tvSide0, p101[0], p101[1], p101[2], tuPosX1, tvSide1, p100[0], p100[1], p100[2], tuPosX0, tvSide1, 0.87f, cutout, false, false);
        drawQuad(tex, p011[0], p011[1], p011[2], tuNegX0, tvSide0, p010[0], p010[1], p010[2], tuNegX1, tvSide0, p000[0], p000[1], p000[2], tuNegX1, tvSide1, p001[0], p001[1], p001[2], tuNegX0, tvSide1, 0.87f, cutout, false, false);
        drawQuad(tex, p110[0], p110[1], p110[2], tuTop0, tvTop0, p010[0], p010[1], p010[2], tuTop1, tvTop0, p011[0], p011[1], p011[2], tuTop1, tvTop1, p111[0], p111[1], p111[2], tuTop0, tvTop1, 1.05f, cutout, false, false);
        drawQuad(tex, p101[0], p101[1], p101[2], tuBot0, tvBot0, p001[0], p001[1], p001[2], tuBot1, tvBot0, p000[0], p000[1], p000[2], tuBot1, tvBot1, p100[0], p100[1], p100[2], tuBot0, tvBot1, 0.70f, cutout, false, false);
    }

    private void drawRotatedLocalBox(
        Tex tex,
        float cx, float cy, float cz, float hx, float hy, float hz,
        float u0, float v0, float u1, float v1,
        float rotX, float rotZ,
        float wx, float wy, float wz,
        float cosR, float sinR, float cosL, float sinL,
        boolean cutout
    ) {
        float sinX = (float) Math.sin(rotX);
        float cosX = (float) Math.cos(rotX);
        float sinZ = (float) Math.sin(rotZ);
        float cosZ = (float) Math.cos(rotZ);
        float[][] c = new float[8][3];
        int i = 0;
        for (int sx = -1; sx <= 1; sx += 2) {
            for (int sy = -1; sy <= 1; sy += 2) {
                for (int sz = -1; sz <= 1; sz += 2) {
                    float lx = cx + sx * hx;
                    float ly = cy + sy * hy;
                    float lz = cz + sz * hz;
                    float yx = ly * cosX - lz * sinX;
                    float zx = ly * sinX + lz * cosX;
                    float xz = lx * cosZ - yx * sinZ;
                    float yz = lx * sinZ + yx * cosZ;
                    float lpx = xz * cosL - yz * sinL;
                    float lpy = xz * sinL + yz * cosL;
                    c[i][0] = wx + lpx * cosR + zx * sinR;
                    c[i][1] = wy + lpy;
                    c[i][2] = wz - lpx * sinR + zx * cosR;
                    i++;
                }
            }
        }
        drawQuad(tex, c[7][0], c[7][1], c[7][2], u0, v0, c[3][0], c[3][1], c[3][2], u1, v0, c[1][0], c[1][1], c[1][2], u1, v1, c[5][0], c[5][1], c[5][2], u0, v1, 0.96f, cutout, false, false);
        drawQuad(tex, c[2][0], c[2][1], c[2][2], u0, v0, c[6][0], c[6][1], c[6][2], u1, v0, c[4][0], c[4][1], c[4][2], u1, v1, c[0][0], c[0][1], c[0][2], u0, v1, 0.90f, cutout, false, false);
        drawQuad(tex, c[6][0], c[6][1], c[6][2], u0, v0, c[7][0], c[7][1], c[7][2], u1, v0, c[5][0], c[5][1], c[5][2], u1, v1, c[4][0], c[4][1], c[4][2], u0, v1, 0.86f, cutout, false, false);
        drawQuad(tex, c[3][0], c[3][1], c[3][2], u0, v0, c[2][0], c[2][1], c[2][2], u1, v0, c[0][0], c[0][1], c[0][2], u1, v1, c[1][0], c[1][1], c[1][2], u0, v1, 0.86f, cutout, false, false);
        drawQuad(tex, c[6][0], c[6][1], c[6][2], u0, v0, c[2][0], c[2][1], c[2][2], u1, v0, c[3][0], c[3][1], c[3][2], u1, v1, c[7][0], c[7][1], c[7][2], u0, v1, 1.05f, cutout, false, false);
        drawQuad(tex, c[5][0], c[5][1], c[5][2], u0, v0, c[1][0], c[1][1], c[1][2], u1, v0, c[0][0], c[0][1], c[0][2], u1, v1, c[4][0], c[4][1], c[4][2], u0, v1, 0.72f, cutout, false, false);
    }

    private void drawPivotedLocalBox(
        Tex tex,
        float pivX, float pivY, float pivZ,
        float offX, float offY, float offZ,
        float hx, float hy, float hz,
        float rotX, float rotZ,
        float wx, float wy, float wz,
        float cosR, float sinR, float cosL, float sinL
    ) {
        float sinX = (float) Math.sin(rotX);
        float cosX = (float) Math.cos(rotX);
        float sinZ = (float) Math.sin(rotZ);
        float cosZ = (float) Math.cos(rotZ);
        float[][] c = new float[8][3];
        int i = 0;
        for (int sx = -1; sx <= 1; sx += 2) {
            for (int sy = -1; sy <= 1; sy += 2) {
                for (int sz = -1; sz <= 1; sz += 2) {
                    float lx = offX + sx * hx;
                    float ly = offY + sy * hy;
                    float lz = offZ + sz * hz;
                    float yx = ly * cosX - lz * sinX;
                    float zx = ly * sinX + lz * cosX;
                    float xz = lx * cosZ - yx * sinZ;
                    float yz = lx * sinZ + yx * cosZ;
                    float px = pivX + xz;
                    float py = pivY + yz;
                    float pz = pivZ + zx;
                    float lpx = px * cosL - py * sinL;
                    float lpy = px * sinL + py * cosL;
                    c[i][0] = wx + lpx * cosR + pz * sinR;
                    c[i][1] = wy + lpy;
                    c[i][2] = wz - lpx * sinR + pz * cosR;
                    i++;
                }
            }
        }
        drawQuad(tex, c[7][0], c[7][1], c[7][2], 0f, 0f, c[3][0], c[3][1], c[3][2], 1f, 0f, c[1][0], c[1][1], c[1][2], 1f, 1f, c[5][0], c[5][1], c[5][2], 0f, 1f, 1.0f, false, false, false);
        drawQuad(tex, c[2][0], c[2][1], c[2][2], 0f, 0f, c[6][0], c[6][1], c[6][2], 1f, 0f, c[4][0], c[4][1], c[4][2], 1f, 1f, c[0][0], c[0][1], c[0][2], 0f, 1f, 0.92f, false, false, false);
        drawQuad(tex, c[6][0], c[6][1], c[6][2], 0f, 0f, c[7][0], c[7][1], c[7][2], 1f, 0f, c[5][0], c[5][1], c[5][2], 1f, 1f, c[4][0], c[4][1], c[4][2], 0f, 1f, 0.88f, false, false, false);
        drawQuad(tex, c[3][0], c[3][1], c[3][2], 0f, 0f, c[2][0], c[2][1], c[2][2], 1f, 0f, c[0][0], c[0][1], c[0][2], 1f, 1f, c[1][0], c[1][1], c[1][2], 0f, 1f, 0.88f, false, false, false);
        drawQuad(tex, c[6][0], c[6][1], c[6][2], 0f, 0f, c[2][0], c[2][1], c[2][2], 1f, 0f, c[3][0], c[3][1], c[3][2], 1f, 1f, c[7][0], c[7][1], c[7][2], 0f, 1f, 1.04f, false, false, false);
        drawQuad(tex, c[5][0], c[5][1], c[5][2], 0f, 0f, c[1][0], c[1][1], c[1][2], 1f, 0f, c[0][0], c[0][1], c[0][2], 1f, 1f, c[4][0], c[4][1], c[4][2], 0f, 1f, 0.72f, false, false, false);
    }

    private Tex getSkinTex(BufferedImage img) {
        if (img != null) {
            Tex cached = skinCache.get(img);
            if (cached != null) {
                return cached;
            }
            int w = img.getWidth();
            int h = img.getHeight();
            int[] px = new int[w * h];
            img.getRGB(0, 0, w, h, px, 0, w);
            boolean legacy = h * 2 == w;
            boolean slim = !legacy && isSlimSkinPx(px, w, h);
            boolean hasHat = checkUsableHatLayer(px, w, h);
            Tex t = new Tex(w, h, px, slim, hasHat);
            skinCache.put(img, t);
            return t;
        }
        return buildFallbackSkinTex();
    }

    private static boolean checkUsableHatLayer(int[] px, int w, int h) {
        if (w < 64 || h < 32) {
            return false;
        }
        int x0 = (32 * w) / 64;
        int x1 = (64 * w) / 64;
        int y1 = (16 * w) / 64;
        if (y1 > h) {
            return false;
        }
        boolean anyTransparent = false;
        boolean anyNonBlack = false;
        for (int y = 0; y < y1; y++) {
            int row = y * w;
            for (int x = x0; x < x1; x++) {
                int p = px[row + x];
                int a = (p >>> 24) & 0xFF;
                if (a < 200) {
                    anyTransparent = true;
                } else if ((p & 0x00FFFFFF) != 0) {
                    anyNonBlack = true;
                }
            }
        }
        return anyTransparent || anyNonBlack;
    }

    private static boolean isSlimSkinPx(int[] px, int w, int h) {
        if (w < 64 || h < 64) {
            return false;
        }
        int sx = (int) (55 * (w / 64.0f));
        int syStart = (int) (20 * (h / 64.0f));
        int syEnd = (int) (31 * (h / 64.0f));
        for (int y = syStart; y <= syEnd; y++) {
            int argb = px[y * w + sx];
            if (((argb >>> 24) & 0xFF) > 16) {
                return false;
            }
        }
        return true;
    }

    private static Tex buildFallbackSkinTex() {
        int[] px = new int[64 * 64];
        Arrays.fill(px, 0xFF3E7CB1);
        for (int y = 8; y < 16; y++) {
            for (int x = 8; x < 16; x++) {
                px[y * 64 + x] = 0xFFF2C6A0;
            }
        }
        return new Tex(64, 64, px);
    }

    private static Tex buildSneakerTex() {
        int s = 16;
        int[] px = new int[s * s];
        for (int y = 0; y < s; y++) {
            int col;
            if (y < 2) {
                col = 0xFF1F242D;
            } else if (y < 10) {
                col = 0xFF2EC754;
            } else if (y < 13) {
                col = 0xFFF4F6FA;
            } else {
                col = 0xFF28303B;
            }
            for (int x = 0; x < s; x++) {
                int c = col;
                if (y >= 4 && y <= 8 && (x == 5 || x == 10)) {
                    c = 0xFFFFFFFF;
                }
                px[y * s + x] = c;
            }
        }
        return new Tex(s, s, px);
    }

    private static Tex buildShadowTex() {
        int s = 32;
        int[] px = new int[s * s];
        for (int y = 0; y < s; y++) {
            for (int x = 0; x < s; x++) {
                float dx = (x - 15.5f) / 15.5f;
                float dy = (y - 15.5f) / 15.5f;
                float d = (float) Math.sqrt(dx * dx + dy * dy);
                int a = d >= 1.0f ? 0 : (int) ((1.0f - d * d) * 145.0f);
                px[y * s + x] = (a << 24);
            }
        }
        return new Tex(s, s, px);
    }

    private static Tex loadTex(String name, int fallbackRgb) {
        try (InputStream in = SubwayWorld3D.class.getResourceAsStream("/assets/strenthphone/textures/subway/" + name)) {
            if (in != null) {
                BufferedImage img = ImageIO.read(in);
                if (img != null) {
                    int w = img.getWidth();
                    int h = img.getHeight();
                    int[] px = new int[w * h];
                    img.getRGB(0, 0, w, h, px, 0, w);
                    return new Tex(w, h, px);
                }
            }
        } catch (Exception ignored) {
        }
        return solidTex(fallbackRgb);
    }

    private static Tex solidTex(int rgb) {
        return new Tex(1, 1, new int[]{rgb});
    }
}

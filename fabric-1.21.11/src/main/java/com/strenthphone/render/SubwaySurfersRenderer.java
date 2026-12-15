package com.strenthphone.render;

import com.strenthphone.StrenthphoneClient;
import com.strenthphone.phone.PlayerAvatarCache;
import com.strenthphone.phone.SubwaySurfersState;

import javax.imageio.ImageIO;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.GradientPaint;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.AffineTransform;
import java.awt.geom.Arc2D;
import java.awt.geom.Ellipse2D;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.io.InputStream;
import java.util.List;

public final class SubwaySurfersRenderer {
    public static final int PAUSE_CX = 40;
    public static final int PAUSE_CY = 82;
    public static final int MISSIONS_BTN_X = 18;
    public static final int MISSIONS_BTN_Y = 58;
    public static final int MISSIONS_BTN_W = 122;
    public static final int MISSIONS_BTN_H = 40;
    public static final int MISSIONS_CLOSE_CX = 428;
    public static final int MISSIONS_CLOSE_CY = 198;
    public static final int SAVE_BTN_X = 76;
    public static final int SAVE_BTN_Y = 434;
    public static final int SAVE_BTN_W = 360;
    public static final int SAVE_BTN_H = 88;
    public static final int SKIP_BTN_X = 148;
    public static final int SKIP_BTN_Y = 544;
    public static final int SKIP_BTN_W = 216;
    public static final int SKIP_BTN_H = 48;
    public static final int HOVER_BTN_X = 18;
    public static final int HOVER_BTN_Y = 746;
    public static final int HOVER_BTN_SIZE = 66;
    public static final int PLAY_BTN_X = 106;
    public static final int PLAY_BTN_Y = 668;
    public static final int PLAY_BTN_W = 300;
    public static final int PLAY_BTN_H = 62;

    private static final float FOV_DEG = 58.0f;
    private static final float CHASE_CAM_Y = 5.15f;
    private static final float CHASE_CAM_Z = -7.25f;
    private static final float CHASE_PITCH = (float) Math.toRadians(19.2);

    private static final Color GOLD = new Color(0xFF, 0xD6, 0x0A);
    private static final Color CYAN = new Color(0x32, 0xD7, 0xFF);
    private static final Color GREEN = new Color(0x30, 0xD1, 0x58);
    private static final Color RED = new Color(0xFF, 0x3B, 0x30);
    private static final Color PINK = new Color(0xFF, 0x37, 0x5F);
    private static final Color IOS_BLUE = new Color(0x0A, 0x7A, 0xEB);

    private final Font fontBold13;
    private final Font fontReg14;
    private final Font fontBold16;
    private final Font fontBold20;
    private final Font fontBold26;
    private final Font fontBold34;

    private final BufferedImage iconPause;
    private final BufferedImage iconPlay;
    private final BufferedImage iconReplay;
    private final BufferedImage iconTrophyGold;
    private final BufferedImage iconCoinGold;
    private final BufferedImage iconCoinGoldLarge;
    private final BufferedImage iconCoinMuted;
    private final BufferedImage iconMagnetCyan;
    private final BufferedImage iconSneakerGreen;
    private final BufferedImage iconBoardOrange;
    private final BufferedImage iconBoardMuted;
    private final BufferedImage iconRocketOrange;
    private final BufferedImage iconStarGold;
    private final BufferedImage iconCheckGreen;
    private final BufferedImage iconCloseRed;
    private final BufferedImage iconCloseSkip;

    private final SubwayWorld3D world = new SubwayWorld3D();
    private float smoothCamX = 0.0f;
    private float smoothCamY = CHASE_CAM_Y;

    public SubwaySurfersRenderer(Font regularBase, Font boldBase) {
        this.fontBold13 = boldBase.deriveFont(13.5f);
        this.fontReg14 = regularBase.deriveFont(14.0f);
        this.fontBold16 = boldBase.deriveFont(16.0f);
        this.fontBold20 = boldBase.deriveFont(20.0f);
        this.fontBold26 = boldBase.deriveFont(26.0f);
        this.fontBold34 = boldBase.deriveFont(34.0f);

        this.iconPause = tinted(loadIcon("pause_fill"), 22, 22, Color.WHITE);
        this.iconPlay = tinted(loadIcon("play_fill"), 24, 24, Color.WHITE);
        this.iconReplay = tinted(loadIcon("arrow_clockwise"), 24, 24, Color.WHITE);
        this.iconTrophyGold = tinted(loadIcon("trophy_fill"), 20, 20, GOLD);
        this.iconCoinGold = tinted(loadIcon("coin_fill"), 20, 20, GOLD);
        this.iconCoinGoldLarge = tinted(loadIcon("coin_fill"), 24, 24, GOLD);
        this.iconCoinMuted = tinted(loadIcon("coin_fill"), 20, 20, new Color(0xFF, 0xB8, 0xB0));
        this.iconMagnetCyan = tinted(loadIcon("magnet_fill"), 24, 24, CYAN);
        this.iconSneakerGreen = tinted(loadIcon("sneaker_fill"), 24, 24, GREEN);
        this.iconBoardOrange = tinted(loadIcon("skateboard_fill"), 28, 28, new Color(0xFF, 0x9F, 0x0A));
        this.iconBoardMuted = tinted(loadIcon("skateboard_fill"), 28, 28, new Color(255, 255, 255, 110));
        this.iconRocketOrange = tinted(loadIcon("rocket_fill"), 24, 24, new Color(0xFF, 0x6B, 0x1A));
        this.iconStarGold = tinted(loadIcon("star_badge_fill"), 22, 22, GOLD);
        this.iconCheckGreen = tinted(loadIcon("checkmark_circle"), 22, 22, GREEN);
        this.iconCloseRed = tinted(loadIcon("xmark_circle_fill"), 28, 28, RED);
        this.iconCloseSkip = tinted(loadIcon("xmark_circle_fill"), 22, 22, new Color(0xFF, 0x6B, 0x61));
    }

    public void render(
        Graphics2D g,
        float mx,
        float my,
        SubwaySurfersState state,
        float animTime,
        boolean draggingHomeBar,
        PhoneAppRenderer.StatusBarDrawer statusBarDrawer
    ) {
        int w = PhoneScreenCanvas.WIDTH;
        int h = PhoneScreenCanvas.HEIGHT;

        configureCameraAndSky(state, animTime);
        render3DEnvironment(state);

        if (state.phase == SubwaySurfersState.Phase.TITLE || state.phase == SubwaySurfersState.Phase.INTRO) {
            render3DIntroScene(state);
        } else {
            render3DPlayScene(state, animTime);
        }

        Object oldHint = g.getRenderingHint(RenderingHints.KEY_INTERPOLATION);
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR);
        g.drawImage(world.frame(), 0, 0, w, h, null);
        if (oldHint != null) {
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, oldHint);
        }

        renderWorldOverlays(g, state, animTime);
        statusBarDrawer.draw(g, true, false);

        if (state.phase == SubwaySurfersState.Phase.PLAYING) {
            renderPlayingHud(g, w, state);
        } else if (state.phase == SubwaySurfersState.Phase.PAUSED) {
            renderPlayingHud(g, w, state);
            renderPausedOverlay(g, w, h);
        } else if (state.phase == SubwaySurfersState.Phase.SAVE_ME) {
            renderPlayingHud(g, w, state);
            renderSaveMeOverlay(g, w, h, state);
        } else if (state.phase == SubwaySurfersState.Phase.TITLE) {
            renderTitleOverlay(g, w, h, state);
            if (state.missionsOpen) {
                renderMissionsModal(g, w, h, state);
            }
        } else if (state.phase == SubwaySurfersState.Phase.GAME_OVER) {
            renderGameOverOverlay(g, w, h, state);
        }

        drawHomeBar(g, draggingHomeBar);
    }

    private void configureCameraAndSky(SubwaySurfersState state, float animTime) {
        if (state.phase == SubwaySurfersState.Phase.TITLE) {
            smoothCamX = 0.0f;
            smoothCamY = CHASE_CAM_Y;
        }
        float desiredX = state.laneX * 0.52f;
        float jetZoomOut = state.jetpackTimer > 0.0f ? 1.95f : 0.0f;
        float baseSupportY = state.currentSupportY();
        float jumpOffset = Math.max(0.0f, state.playerY - baseSupportY);
        float desiredY = state.jetpackTimer > 0.0f
            ? CHASE_CAM_Y + state.playerY * 0.85f
            : CHASE_CAM_Y + baseSupportY * 0.92f + jumpOffset * 0.48f;
        smoothCamX += (desiredX - smoothCamX) * 0.18f;
        smoothCamY += (desiredY - smoothCamY) * 0.16f;

        float targetZ = CHASE_CAM_Z - jetZoomOut;
        float targetYaw = -state.laneTilt * 0.035f;
        float targetPitch = CHASE_PITCH + (state.jetpackTimer > 0.0f ? 0.055f : 0.0f);

        float camX;
        float camY;
        float camZ;
        float camYaw;
        float camPitch;
        float cx;
        float cy;

        if (state.phase == SubwaySurfersState.Phase.TITLE) {
            camX = 2.75f;
            camY = 2.75f;
            camZ = -5.3f;
            camYaw = -0.35f;
            camPitch = (float) Math.toRadians(10.0);
            cx = 0.0f;
            cy = 0.0f;
        } else if (state.phase == SubwaySurfersState.Phase.INTRO) {
            float swoop = Math.max(0.0f, Math.min(1.0f, (state.introTime - 1.18f) / (SubwaySurfersState.INTRO_DURATION - 1.18f)));
            float e = easeInOutCubic(swoop);
            camX = lerp(2.75f, smoothCamX, e);
            camY = lerp(2.75f, smoothCamY, e);
            camZ = lerp(-5.3f, targetZ, e);
            camYaw = lerp(-0.35f, targetYaw, e);
            camPitch = lerp((float) Math.toRadians(10.0), targetPitch, e);
            cx = state.curveX * e;
            cy = state.curveY * e;
        } else {
            camX = smoothCamX;
            camY = smoothCamY;
            camZ = targetZ;
            camYaw = targetYaw;
            camPitch = targetPitch;
            cx = state.curveX;
            cy = state.curveY;
        }

        if (state.shakeTimer > 0.0f) {
            float amp = state.shakeTimer * 0.28f;
            camX += (float) Math.sin(animTime * 72.0f) * amp;
            camY += (float) Math.cos(animTime * 86.0f) * amp * 0.65f;
        }

        world.setCamera(camX, camY, camZ, camPitch, camYaw, FOV_DEG, cx, cy);
        float focal = (SubwayWorld3D.W * 0.5f) / (float) Math.tan(Math.toRadians(FOV_DEG * 0.5f));
        int horizonY = Math.round(SubwayWorld3D.H * 0.5f - (float) Math.tan(camPitch) * focal);
        world.clearSky(state.distance, horizonY);
    }

    private void render3DEnvironment(SubwaySurfersState state) {
        float step = 8.0f;
        float offset = state.distance % step;
        for (float z = -8.0f - offset; z < 84.0f; z += step) {
            float z0 = Math.max(-6.0f, z);
            float z1 = Math.min(86.0f, z + step);
            if (z1 > z0) {
                world.drawWorldTrackStrip(z0, z1, state.distance);
            }
        }

        float blockStep = 16.0f;
        int firstIdx = (int) Math.floor(state.distance / blockStep);
        float bOff = state.distance % blockStep;
        for (int k = 0; k < 6; k++) {
            float bz = k * blockStep - bOff;
            if (bz > -12.0f && bz < 84.0f) {
                world.drawSideCityBlock(bz, firstIdx + k);
            }
        }

        if (state.phase != SubwaySurfersState.Phase.TITLE && state.phase != SubwaySurfersState.Phase.INTRO) {
            float bridgeStep = 64.0f;
            float bBridgeOff = (state.distance + 32.0f) % bridgeStep;
            for (int k = 0; k < 2; k++) {
                float tz = k * bridgeStep - bBridgeOff + 28.0f;
                if (tz > -4.0f && tz < 84.0f) {
                    world.drawOverpassBridge(tz);
                }
            }
        }
    }

    private void render3DIntroScene(SubwaySurfersState state) {
        float introShift = state.phase == SubwaySurfersState.Phase.INTRO ? state.distance : 0.0f;
        float trainZ0 = 1.0f - introShift;
        float trainZ1 = 16.5f - introShift;
        if (trainZ1 > -4.0f) {
            world.drawTrain(-SubwaySurfersState.LANE_SPACING, trainZ0, trainZ1, 1, true);
            world.drawTrain(SubwaySurfersState.LANE_SPACING, 19.0f - introShift, 33.5f - introShift, 0, false);
            world.drawSprayBag(-0.25f, 1.85f - introShift);
        }

        PlayerAvatarCache avatars = StrenthphoneClient.avatars();
        BufferedImage runnerSkin = avatars != null ? avatars.getFullSkin(state.runnerUsername) : null;
        BufferedImage chaserSkin = avatars != null ? avatars.getFullSkin(state.chaserUsername) : null;

        if (state.phase == SubwaySurfersState.Phase.TITLE) {
            float sprayWave = state.titleTime * 4.6f;
            world.drawMinecraftPlayer3D(
                runnerSkin,
                -0.88f, 0.0f, 2.3f, 0.0f,
                -1.45f, 0.0f,
                sprayWave, true, false, true, false, false, false, false, false, 0.0f, false, 1.05f
            );
            world.drawMinecraftPlayer3D(
                chaserSkin,
                1.65f, 0.0f, 9.2f, 0.0f,
                -2.45f, 0.0f,
                state.titleTime * 2.0f, true, false, false, false, false, false, false, false, 0.0f, false, 1.12f
            );
        } else {
            float t = state.introTime;
            if (t < 0.65f) {
                float approach = easeInOutCubic(t / 0.65f);
                world.drawMinecraftPlayer3D(
                    runnerSkin,
                    -0.88f, 0.0f, 2.3f, 0.0f,
                    -1.45f, 0.0f,
                    (state.titleTime + t) * 4.6f, true, false, true, false, false, false, false, false, 0.0f, false, 1.05f
                );
                world.drawMinecraftPlayer3D(
                    chaserSkin,
                    lerp(1.65f, 1.20f, approach), 0.0f, lerp(9.2f, 3.6f, approach), 0.0f,
                    -2.35f, 0.0f,
                    t * 15.0f, false, false, false, false, false, false, false, false, 0.0f, false, 1.12f
                );
            } else if (t < 1.28f) {
                float reactT = Math.min(1.0f, (t - 0.65f) / 0.32f);
                float lookBackRot = lerp(-1.45f, 1.15f, easeInOutCubic(reactT));
                float hopY = (float) Math.sin(Math.min(1.0f, (t - 0.65f) / 0.36f) * Math.PI) * 0.34f;
                world.drawMinecraftPlayer3D(
                    runnerSkin,
                    -0.88f, hopY, 2.3f, 0.0f,
                    lookBackRot, 0.0f,
                    t * 2.5f, true, false, false, false, hopY > 0.08f, false, false, false, 0.0f, false, 1.05f
                );
                world.drawMinecraftPlayer3D(
                    chaserSkin,
                    1.20f, 0.0f, 3.6f, 0.0f,
                    -2.10f, 0.0f,
                    t * 2.0f, true, true, false, false, false, false, false, false, 0.0f, false, 1.12f
                );
            } else {
                float runT = Math.min(1.0f, (t - 1.28f) / (SubwaySurfersState.INTRO_DURATION - 1.28f));
                float easeRun = easeInOutCubic(runT);
                float spinT = Math.min(1.0f, (t - 1.28f) / 0.35f);
                float runnerRot = lerp(1.15f, 0.0f, easeInOutCubic(spinT));
                float chaserRot = lerp(-2.10f, 0.0f, easeInOutCubic(Math.min(1.0f, (t - 1.28f) / 0.45f)));
                world.drawMinecraftPlayer3D(
                    runnerSkin,
                    lerp(-0.88f, state.laneX, easeRun), 0.0f, lerp(2.3f, 0.0f, easeRun), 0.0f,
                    runnerRot, 0.0f,
                    state.runCycle, false, false, false, false, false, false, false, false, 0.0f, false, 1.05f
                );
                world.drawMinecraftPlayer3D(
                    chaserSkin,
                    lerp(1.20f, state.chaserLaneX, easeRun), 0.0f, lerp(3.6f, -state.chaserDist, easeRun), 0.0f,
                    chaserRot, 0.0f,
                    state.runCycle - 0.8f, false, false, false, false, false, false, false, false, 0.0f, false, 1.12f
                );
            }
        }
    }

    private void render3DPlayScene(SubwaySurfersState state, float animTime) {
        float renderFarZ = Math.min(SubwaySurfersState.HORIZON_Z, 86.0f);
        List<SubwaySurfersState.Obstacle> obs = state.obstacles;
        for (int i = 0; i < obs.size(); i++) {
            SubwaySurfersState.Obstacle o = obs.get(i);
            float z0 = o.zStart;
            float z1 = o.zEnd();
            if (z1 < -6.0f || z0 > renderFarZ) {
                continue;
            }
            float cz0 = Math.max(-5.5f, z0);
            float cx = o.lane * SubwaySurfersState.LANE_SPACING;
            switch (o.kind) {
                case TRAIN_STATIC:
                case TRAIN_MOVING:
                    world.drawTrain(cx, cz0, z1, o.colorVariant, false);
                    break;
                case TRAIN_RAMP:
                    world.drawRamp(cx, cz0, z1);
                    break;
                case BARRIER_LOW:
                    world.drawBarrierLow(cx, (cz0 + z1) * 0.5f);
                    break;
                case BARRIER_HIGH:
                    world.drawBarrierHigh(cx, (cz0 + z1) * 0.5f);
                    break;
            }
        }

        List<SubwaySurfersState.Coin> coins = state.coins;
        for (int i = 0; i < coins.size(); i++) {
            SubwaySurfersState.Coin c = coins.get(i);
            if (!c.collected && c.z >= -1.5f && c.z <= renderFarZ) {
                float bob = (float) Math.sin(animTime * 4.5f + c.z * 0.35f) * 0.08f;
                world.drawCoin3D(c.x, c.y + 0.42f + bob, c.z, animTime * 3.8f + c.z * 0.2f);
            }
        }

        List<SubwaySurfersState.PowerUp> pups = state.powerUps;
        for (int i = 0; i < pups.size(); i++) {
            SubwaySurfersState.PowerUp p = pups.get(i);
            if (!p.collected && p.z >= -1.5f && p.z <= renderFarZ) {
                float bob = (float) Math.sin(animTime * 5.0f + p.z) * 0.12f;
                world.drawPowerUpPedestal(p.lane * SubwaySurfersState.LANE_SPACING, p.y + 0.45f + bob, p.z, powerColorRgb(p.kind), animTime * 2.8f);
            }
        }

        PlayerAvatarCache avatars = StrenthphoneClient.avatars();
        BufferedImage runnerSkin = avatars != null ? avatars.getFullSkin(state.runnerUsername) : null;
        BufferedImage chaserSkin = avatars != null ? avatars.getFullSkin(state.chaserUsername) : null;

        boolean hasBoard = state.hoverboardTimer > 0.0f;
        boolean hasJetpack = state.jetpackTimer > 0.0f;
        float jetFlicker = (float) (0.5 + 0.5 * Math.sin(animTime * 34.0f));

        if (!hasJetpack && state.chaserDist < 4.9f && !state.isChaserObscuredByTrain()) {
            world.drawMinecraftPlayer3D(
                chaserSkin,
                state.chaserLaneX, state.chaserY, -state.chaserDist, state.chaserY,
                0.0f, 0.0f,
                state.runCycle - 0.7f, false, false, false, false, false, false, 0.0f, false, 1.12f
            );
        }

        world.drawMinecraftPlayer3D(
            runnerSkin,
            state.laneX, state.playerY, 0.0f, state.currentSupportY(),
            0.0f, -state.laneTilt * 0.26f,
            state.runCycle, false, state.rollTimer > 0.0f, state.playerY > state.currentSupportY() + 0.25f && !hasJetpack,
            hasBoard, hasJetpack, state.sneakersTimer > 0.0f, jetFlicker, state.stumbleTimer > 0.0f, 1.05f
        );
    }

    private void renderWorldOverlays(Graphics2D g, SubwaySurfersState state, float animTime) {
        if (state.phase == SubwaySurfersState.Phase.TITLE) {
            float[] handSpot = world.projectToScreen512(-1.42f, 1.25f, 2.45f);
            if (handSpot != null) {
                float p1 = (state.titleTime * 2.1f) % 1.0f;
                g.setColor(new Color(0x2F, 0xE6, 0xFF, Math.round((1.0f - p1) * 185)));
                g.fillOval(Math.round(handSpot[0] - 18 - p1 * 18), Math.round(handSpot[1] - p1 * 14), 12, 12);
                float p2 = ((state.titleTime + 0.45f) * 2.1f) % 1.0f;
                g.setColor(new Color(0xFF, 0x3E, 0xB5, Math.round((1.0f - p2) * 185)));
                g.fillOval(Math.round(handSpot[0] - 12 - p2 * 22), Math.round(handSpot[1] - 6 + p2 * 10), 10, 10);
            }
            return;
        }

        if (state.phase == SubwaySurfersState.Phase.INTRO) {
            float t = state.introTime;
            if (t < 0.65f) {
                float[] handSpot = world.projectToScreen512(-1.42f, 1.25f, 2.45f);
                if (handSpot != null) {
                    float p1 = ((state.titleTime + t) * 2.1f) % 1.0f;
                    g.setColor(new Color(0x2F, 0xE6, 0xFF, Math.round((1.0f - p1) * 185)));
                    g.fillOval(Math.round(handSpot[0] - 18 - p1 * 18), Math.round(handSpot[1] - p1 * 14), 12, 12);
                }
            } else if (t < 1.95f) {
                float cx;
                float cz;
                if (t < 1.28f) {
                    cx = 1.20f;
                    cz = 3.6f;
                    float hopY = (float) Math.sin(Math.min(1.0f, (t - 0.65f) / 0.36f) * Math.PI) * 0.34f;
                    float[] runnerHead = world.projectToScreen512(-0.88f, 2.35f + hopY, 2.3f);
                    if (runnerHead != null) {
                        drawSpeechBubble(g, "!", runnerHead[0], runnerHead[1] - 18, new Color(255, 255, 255, 240), RED);
                    }
                } else {
                    float easeRun = easeInOutCubic(Math.min(1.0f, (t - 1.28f) / (SubwaySurfersState.INTRO_DURATION - 1.28f)));
                    cx = lerp(1.20f, state.chaserLaneX, easeRun);
                    cz = lerp(3.6f, -state.chaserDist, easeRun);
                }
                float[] chaserHead = world.projectToScreen512(cx, 2.48f, cz);
                if (chaserHead != null) {
                    drawSpeechBubble(g, "DID YOU JUST SAY SHARPLOW?!", chaserHead[0], chaserHead[1] - 20, new Color(255, 255, 255, 240), RED);
                }
            }
            return;
        }

        List<SubwaySurfersState.PowerUp> pups = state.powerUps;
        for (int i = 0; i < pups.size(); i++) {
            SubwaySurfersState.PowerUp p = pups.get(i);
            if (p.collected || p.z < 0.8f || p.z > 65.0f) {
                continue;
            }
            float bob = (float) Math.sin(animTime * 5.0f + p.z) * 0.12f;
            float[] proj = world.projectToScreen512(p.lane * SubwaySurfersState.LANE_SPACING, p.y + 0.45f + bob, p.z);
            if (proj != null) {
                BufferedImage icon = powerIcon(p.kind);
                if (icon != null) {
                    int sz = Math.max(14, Math.min(40, Math.round(280.0f / proj[2])));
                    g.drawImage(icon, Math.round(proj[0] - sz * 0.5f), Math.round(proj[1] - sz * 0.5f), sz, sz, null);
                }
            }
        }

        if (state.jetpackTimer <= 0.0f && state.chaserDist < 4.9f && !state.isChaserObscuredByTrain() && state.phase != SubwaySurfersState.Phase.GAME_OVER) {
            float[] chHead = world.projectToScreen512(state.chaserLaneX, state.chaserY + 2.30f, -state.chaserDist);
            if (chHead != null && chHead[1] > 110.0f && chHead[1] < 810.0f) {
                drawNamePill(g, "@judelow", chHead[0], chHead[1], PINK);
            }
        }
    }

    private int powerColorRgb(SubwaySurfersState.PowerUpKind kind) {
        switch (kind) {
            case MAGNET:
                return 0xFF1E90FF;
            case SNEAKERS:
                return 0xFF30D158;
            case JETPACK:
                return 0xFFFF6B1A;
            case MULTIPLIER:
                return 0xFFFFD60A;
            default:
                return 0xFFFFFFFF;
        }
    }

    private BufferedImage powerIcon(SubwaySurfersState.PowerUpKind kind) {
        switch (kind) {
            case MAGNET:
                return iconMagnetCyan;
            case SNEAKERS:
                return iconSneakerGreen;
            case JETPACK:
                return iconRocketOrange;
            case MULTIPLIER:
                return iconStarGold;
            default:
                return iconBoardOrange;
        }
    }

    private void renderPlayingHud(Graphics2D g, int w, SubwaySurfersState state) {
        g.setPaint(new GradientPaint(PAUSE_CX - 22, PAUSE_CY - 22, new Color(0x2F, 0x9E, 0xFF), PAUSE_CX - 22, PAUSE_CY + 22, IOS_BLUE));
        g.fill(new RoundRectangle2D.Float(PAUSE_CX - 22, PAUSE_CY - 22, 44, 44, 12, 12));
        g.setColor(new Color(255, 255, 255, 110));
        g.setStroke(new BasicStroke(1.8f));
        g.draw(new RoundRectangle2D.Float(PAUSE_CX - 22, PAUSE_CY - 22, 44, 44, 12, 12));
        BufferedImage pIcon = state.phase == SubwaySurfersState.Phase.PAUSED ? iconPlay : iconPause;
        if (pIcon != null) {
            g.drawImage(pIcon, PAUSE_CX - pIcon.getWidth() / 2, PAUSE_CY - pIcon.getHeight() / 2, null);
        }

        int pillW = 196;
        int pillX = w - pillW - 18;
        g.setColor(new Color(14, 18, 28, 190));
        g.fill(new RoundRectangle2D.Float(pillX, 58, pillW, 44, 14, 14));
        g.setColor(GOLD);
        g.fill(new RoundRectangle2D.Float(pillX + 6, 64, 48, 32, 10, 10));
        drawCenteredText(g, "x" + state.effectiveMultiplier(), fontBold16, pillX + 30, 86, new Color(0x1C, 0x1E, 0x26));
        drawCenteredText(g, String.format("%06d", state.score), fontBold20, pillX + 124, 87, Color.WHITE);

        g.setColor(new Color(14, 18, 28, 180));
        g.fill(new RoundRectangle2D.Float(pillX + 64, 108, pillW - 64, 34, 12, 12));
        if (iconCoinGold != null) {
            g.drawImage(iconCoinGold, pillX + 74, 115, null);
        }
        g.setFont(fontBold16);
        g.setColor(GOLD);
        g.drawString(String.valueOf(state.runCoins), pillX + 102, 131);

        int py = 132;
        if (state.hoverboardTimer > 0.0f) {
            drawPowerTimer(g, 18, py, iconBoardOrange, state.hoverboardTimer / 12.0f, new Color(0xFF, 0x9F, 0x0A));
            py += 44;
        }
        if (state.jetpackTimer > 0.0f) {
            drawPowerTimer(g, 18, py, iconRocketOrange, state.jetpackTimer / 8.5f, new Color(0xFF, 0x6B, 0x1A));
            py += 44;
        }
        if (state.magnetTimer > 0.0f) {
            drawPowerTimer(g, 18, py, iconMagnetCyan, state.magnetTimer / 10.0f, CYAN);
            py += 44;
        }
        if (state.sneakersTimer > 0.0f) {
            drawPowerTimer(g, 18, py, iconSneakerGreen, state.sneakersTimer / 10.0f, GREEN);
            py += 44;
        }
        if (state.doubleMultTimer > 0.0f) {
            drawPowerTimer(g, 18, py, iconStarGold, state.doubleMultTimer / 12.0f, GOLD);
        }

        if (state.bannerTimer > 0.0f && !state.bannerText.isEmpty()) {
            drawNamePill(g, state.bannerText, w * 0.5f, 168, new Color(14, 18, 28, 215));
        }

        boolean ready = state.hoverboardTimer <= 0.0f && state.hoverboardCooldown <= 0.0f && state.jetpackTimer <= 0.0f;
        g.setColor(ready ? new Color(14, 18, 28, 200) : new Color(14, 18, 28, 120));
        g.fill(new Ellipse2D.Float(HOVER_BTN_X, HOVER_BTN_Y, HOVER_BTN_SIZE, HOVER_BTN_SIZE));
        g.setColor(ready ? new Color(0xFF, 0x9F, 0x0A) : new Color(255, 255, 255, 55));
        g.setStroke(new BasicStroke(2.5f));
        g.draw(new Ellipse2D.Float(HOVER_BTN_X, HOVER_BTN_Y, HOVER_BTN_SIZE, HOVER_BTN_SIZE));
        BufferedImage bIcon = ready ? iconBoardOrange : iconBoardMuted;
        if (bIcon != null) {
            g.drawImage(bIcon, HOVER_BTN_X + 19, HOVER_BTN_Y + 19, null);
        }
        if (!ready && state.hoverboardCooldown > 0.0f && state.hoverboardTimer <= 0.0f) {
            drawCenteredText(g, String.valueOf((int) Math.ceil(state.hoverboardCooldown)), fontBold13, HOVER_BTN_X + HOVER_BTN_SIZE * 0.5f, HOVER_BTN_Y + HOVER_BTN_SIZE - 8, Color.WHITE);
        }
    }

    private void drawPowerTimer(Graphics2D g, int x, int y, BufferedImage icon, float frac, Color barColor) {
        g.setColor(new Color(14, 18, 28, 185));
        g.fill(new RoundRectangle2D.Float(x, y, 126, 38, 19, 19));
        if (icon != null) {
            g.drawImage(icon, x + 8, y + 7, 24, 24, null);
        }
        g.setColor(new Color(255, 255, 255, 40));
        g.fill(new RoundRectangle2D.Float(x + 38, y + 15, 76, 8, 8, 8));
        g.setColor(barColor);
        g.fill(new RoundRectangle2D.Float(x + 38, y + 15, Math.max(4.0f, 76.0f * Math.max(0.0f, Math.min(1.0f, frac))), 8, 8, 8));
    }

    private void renderTitleOverlay(Graphics2D g, int w, int h, SubwaySurfersState state) {
        g.setPaint(new GradientPaint(0, 590, new Color(8, 12, 22, 0), 0, h, new Color(8, 12, 22, 185)));
        g.fillRect(0, 590, w, h - 590);

        g.setPaint(new GradientPaint(MISSIONS_BTN_X, MISSIONS_BTN_Y, new Color(0x2F, 0x9E, 0xFF), MISSIONS_BTN_X, MISSIONS_BTN_Y + MISSIONS_BTN_H, IOS_BLUE));
        g.fill(new RoundRectangle2D.Float(MISSIONS_BTN_X, MISSIONS_BTN_Y, MISSIONS_BTN_W, MISSIONS_BTN_H, 12, 12));
        g.setColor(new Color(255, 255, 255, 160));
        g.setStroke(new BasicStroke(1.8f));
        g.draw(new RoundRectangle2D.Float(MISSIONS_BTN_X, MISSIONS_BTN_Y, MISSIONS_BTN_W, MISSIONS_BTN_H, 12, 12));
        if (iconStarGold != null) {
            g.drawImage(iconStarGold, MISSIONS_BTN_X + 10, MISSIONS_BTN_Y + 9, 20, 20, null);
        }
        drawCenteredText(g, "Missions", fontBold16, MISSIONS_BTN_X + 74, MISSIONS_BTN_Y + 26, Color.WHITE);

        g.setFont(fontBold13);
        FontMetrics topFm = g.getFontMetrics();
        String hsText = String.valueOf(state.highScore);
        String tcText = String.valueOf(state.totalCoins);
        int statsW = Math.max(178, Math.min(276, 74 + topFm.stringWidth(hsText) + topFm.stringWidth(tcText)));
        int statsX = w - statsW - 18;
        g.setColor(new Color(16, 20, 32, 200));
        g.fill(new RoundRectangle2D.Float(statsX, MISSIONS_BTN_Y, statsW, 36, 18, 18));
        if (iconTrophyGold != null) {
            g.drawImage(iconTrophyGold, statsX + 12, MISSIONS_BTN_Y + 9, 18, 18, null);
        }
        g.setColor(GOLD);
        g.drawString(hsText, statsX + 35, MISSIONS_BTN_Y + 23);
        int coinGroupX = statsX + 47 + topFm.stringWidth(hsText);
        if (iconCoinGold != null) {
            g.drawImage(iconCoinGold, coinGroupX, MISSIONS_BTN_Y + 9, 18, 18, null);
        }
        g.drawString(tcText, coinGroupX + 23, MISSIONS_BTN_Y + 23);

        AffineTransform saved = g.getTransform();
        g.translate(w * 0.5f, PLAY_BTN_Y + 28);
        g.rotate(-0.045);
        drawCenteredShadowText(g, "Tap to play", fontBold34, 0, 0, Color.WHITE);
        g.setTransform(saved);

        drawCenteredText(g, "WASD / Arrows / Swipe · Shift = Hoverboard", fontReg14, w * 0.5f, PLAY_BTN_Y + 78, new Color(255, 255, 255, 225));
    }

    private void renderMissionsModal(Graphics2D g, int w, int h, SubwaySurfersState state) {
        g.setColor(new Color(8, 12, 22, 170));
        g.fillRect(0, 0, w, h);

        int mx = 52;
        int my = 186;
        int mw = w - 104;
        int mh = 432;
        g.setColor(new Color(0xEA, 0xEC, 0xF0));
        g.fill(new RoundRectangle2D.Float(mx, my, mw, mh, 24, 24));
        g.setColor(new Color(0x9A, 0xA2, 0xB0));
        g.setStroke(new BasicStroke(2.5f));
        g.draw(new RoundRectangle2D.Float(mx, my, mw, mh, 24, 24));

        if (iconCloseRed != null) {
            g.drawImage(iconCloseRed, MISSIONS_CLOSE_CX - 14, MISSIONS_CLOSE_CY - 14, null);
        }

        drawCenteredText(g, "Missions", fontBold26, w * 0.5f, my + 48, new Color(0x13, 0x4A, 0x7A));
        drawNamePill(g, "Set " + state.missionSet + " · Multiplier x" + state.baseMultiplier, w * 0.5f, my + 80, IOS_BLUE);

        drawMissionRow(g, mx + 24, my + 124, mw - 48, "Collect " + state.goalCoins() + " coins", Math.min(state.mCoins, state.goalCoins()), state.goalCoins());
        drawMissionRow(g, mx + 24, my + 220, mw - 48, "Jump " + state.goalJumps() + " times", Math.min(state.mJumps, state.goalJumps()), state.goalJumps());
        drawMissionRow(g, mx + 24, my + 316, mw - 48, "Pick up " + state.goalPowerups() + " power-ups", Math.min(state.mPowerups, state.goalPowerups()), state.goalPowerups());
    }

    private void drawMissionRow(Graphics2D g, int x, int y, int w, String label, int prog, int goal) {
        boolean done = prog >= goal;
        g.setColor(Color.WHITE);
        g.fill(new RoundRectangle2D.Float(x, y, w, 78, 16, 16));
        if (done && iconCheckGreen != null) {
            g.drawImage(iconCheckGreen, x + 16, y + 26, 26, 26, null);
        } else {
            g.setColor(IOS_BLUE);
            g.fill(new RoundRectangle2D.Float(x + 14, y + 23, 30, 30, 10, 10));
            drawCenteredText(g, String.valueOf(Math.max(0, goal - prog)), fontBold13, x + 29, y + 43, Color.WHITE);
        }
        g.setFont(fontBold16);
        g.setColor(new Color(0x13, 0x35, 0x54));
        g.drawString(label, x + 58, y + 36);
        g.setFont(fontReg14);
        g.setColor(done ? GREEN : new Color(0x6E, 0x76, 0x85));
        g.drawString(done ? "Completed!" : (prog + " / " + goal), x + 58, y + 60);
    }

    private void renderSaveMeOverlay(Graphics2D g, int w, int h, SubwaySurfersState state) {
        g.setColor(new Color(6, 12, 24, 174));
        g.fillRect(0, 0, w, h);

        int cardX = 46;
        int cardY = 232;
        int cardW = w - 92;
        int cardH = 384;

        g.setColor(new Color(0, 0, 0, 125));
        g.fill(new RoundRectangle2D.Float(cardX + 2, cardY + 10, cardW, cardH, 28, 28));

        g.setPaint(new GradientPaint(cardX, cardY, new Color(0xF8, 0xFA, 0xFD), cardX, cardY + cardH, new Color(0xDF, 0xE6, 0xF0)));
        g.fill(new RoundRectangle2D.Float(cardX, cardY, cardW, cardH, 26, 26));
        g.setColor(new Color(0xAE, 0xBB, 0xCE));
        g.setStroke(new BasicStroke(3.2f));
        g.draw(new RoundRectangle2D.Float(cardX, cardY, cardW, cardH, 26, 26));
        g.setColor(new Color(255, 255, 255, 215));
        g.setStroke(new BasicStroke(2.0f));
        g.draw(new RoundRectangle2D.Float(cardX + 3, cardY + 3, cardW - 6, cardH - 6, 23, 23));

        AffineTransform savedTx = g.getTransform();
        g.translate(w * 0.5f, cardY + 2);
        g.rotate(-0.048);
        int bw = 252;
        int bh = 56;
        g.setColor(new Color(0x0B, 0x35, 0x6E));
        g.fill(new RoundRectangle2D.Float(-bw * 0.5f, -bh * 0.5f + 5, bw, bh, 20, 20));
        g.setPaint(new GradientPaint(0, -bh * 0.5f, new Color(0x2F, 0xAE, 0xFF), 0, bh * 0.5f, new Color(0x0A, 0x68, 0xD1)));
        g.fill(new RoundRectangle2D.Float(-bw * 0.5f, -bh * 0.5f, bw, bh, 20, 20));
        g.setColor(new Color(255, 255, 255, 65));
        g.fill(new RoundRectangle2D.Float(-bw * 0.5f + 8, -bh * 0.5f + 5, bw - 16, 16, 12, 12));
        g.setColor(Color.WHITE);
        g.setStroke(new BasicStroke(3.0f));
        g.draw(new RoundRectangle2D.Float(-bw * 0.5f, -bh * 0.5f, bw, bh, 20, 20));
        drawCenteredOutlinedText(g, "Save me!", fontBold34, 0, 11, Color.WHITE, new Color(0x09, 0x2A, 0x58), 3);
        g.setTransform(savedTx);

        float frac = Math.max(0.0f, Math.min(1.0f, state.saveMeTimer / SubwaySurfersState.SAVE_ME_DURATION));
        int sec = Math.max(1, (int) Math.ceil(state.saveMeTimer));
        Color ringColor = frac <= 0.25f ? RED : (frac <= 0.45f ? new Color(0xFF, 0x9F, 0x0A) : new Color(0x1E, 0x90, 0xFF));

        int dialX = 76;
        int dialY = 272;
        int dialSize = 64;
        g.setColor(new Color(14, 30, 56, 42));
        g.fill(new Ellipse2D.Float(dialX, dialY + 4, dialSize, dialSize));
        g.setColor(new Color(0xCE, 0xDA, 0xEA));
        g.fill(new Ellipse2D.Float(dialX, dialY, dialSize, dialSize));
        g.setColor(ringColor);
        g.fill(new Arc2D.Float(dialX, dialY, dialSize, dialSize, 90.0f, 360.0f * frac, Arc2D.PIE));
        g.setColor(Color.WHITE);
        g.fill(new Ellipse2D.Float(dialX + 7, dialY + 7, dialSize - 14, dialSize - 14));
        drawCenteredText(g, String.valueOf(sec), fontBold34, dialX + dialSize * 0.5f, dialY + 44, frac <= 0.25f ? RED : new Color(0x0E, 0x3A, 0x6E));

        int balCoins = state.availableCoins();
        String balText = String.valueOf(balCoins);
        g.setFont(fontBold20);
        FontMetrics balFm = g.getFontMetrics();
        int balTextW = balFm.stringWidth(balText);
        int balW = Math.max(122, Math.min(220, balTextW + 64));
        int balH = 42;
        int balX = cardX + cardW - 26 - balW;
        int balY = 283;
        g.setColor(new Color(0x1E, 0x26, 0x36));
        g.fill(new RoundRectangle2D.Float(balX, balY, balW, balH, 21, 21));
        g.setColor(new Color(0xFF, 0xD6, 0x0A, 155));
        g.setStroke(new BasicStroke(2.0f));
        g.draw(new RoundRectangle2D.Float(balX, balY, balW, balH, 21, 21));
        int balContentW = 24 + 8 + balTextW;
        int balStartX = balX + (balW - balContentW) / 2;
        if (iconCoinGoldLarge != null) {
            g.drawImage(iconCoinGoldLarge, balStartX, balY + 9, 24, 24, null);
        }
        g.setColor(GOLD);
        g.drawString(balText, balStartX + 32, balY + 28);

        int barX = 76;
        int barY = 352;
        int barW = 360;
        int barH = 24;
        g.setColor(new Color(0x1B, 0x24, 0x36));
        g.fill(new RoundRectangle2D.Float(barX, barY, barW, barH, 12, 12));
        g.setColor(new Color(0x8C, 0x9B, 0xB2));
        g.setStroke(new BasicStroke(1.8f));
        g.draw(new RoundRectangle2D.Float(barX, barY, barW, barH, 12, 12));

        int fillW = Math.round((barW - 6) * frac);
        if (fillW > 2) {
            Color barTop = frac <= 0.25f ? new Color(0xFF, 0x6B, 0x61) : (frac <= 0.45f ? new Color(0xFF, 0xD1, 0x3B) : new Color(0x42, 0xD6, 0xFF));
            Color barBot = frac <= 0.25f ? new Color(0xD9, 0x22, 0x1E) : (frac <= 0.45f ? new Color(0xFF, 0x85, 0x00) : new Color(0x0A, 0x7A, 0xEB));
            g.setPaint(new GradientPaint(barX, barY + 3, barTop, barX, barY + barH - 3, barBot));
            g.fill(new RoundRectangle2D.Float(barX + 3, barY + 3, Math.max(10, fillW), barH - 6, 9, 9));
            g.setColor(new Color(255, 255, 255, 95));
            g.fill(new RoundRectangle2D.Float(barX + 6, barY + 5, Math.max(4, fillW - 6), 6, 6, 6));
        }

        boolean canAfford = state.canAffordSaveMe();
        boolean locked = state.isDeathInputLocked();
        if (canAfford) {
            drawCenteredText(g, "Continue running from here?", fontBold16, w * 0.5f, 410, new Color(0x2A, 0x3D, 0x57));
        } else {
            String denyMsg = state.saveDenyTimer > 0.0f
                ? "Not enough coins! Need " + state.saveMeCost + " coins"
                : "Not enough coins (" + balCoins + " / " + state.saveMeCost + ")";
            drawCenteredText(g, denyMsg, fontBold16, w * 0.5f, 410, new Color(0xD9, 0x2B, 0x2B));
        }

        int shakeX = state.saveDenyTimer > 0.0f
            ? Math.round((float) Math.sin(state.saveDenyTimer * 48.0f) * 8.0f * (state.saveDenyTimer / 0.65f))
            : 0;
        int sbX = SAVE_BTN_X + shakeX;
        int sbY = SAVE_BTN_Y;
        int sbW = SAVE_BTN_W;
        int sbH = SAVE_BTN_H;

        if (canAfford) {
            g.setColor(new Color(0x1B, 0x6B, 0x16));
            g.fill(new RoundRectangle2D.Float(sbX, sbY + 6, sbW, sbH, 22, 22));
            g.setPaint(new GradientPaint(sbX, sbY, new Color(0x73, 0xE6, 0x3B), sbX, sbY + sbH, new Color(0x2D, 0x9F, 0x1A)));
            g.fill(new RoundRectangle2D.Float(sbX, sbY, sbW, sbH, 22, 22));
            g.setColor(new Color(255, 255, 255, 78));
            g.fill(new RoundRectangle2D.Float(sbX + 10, sbY + 6, sbW - 20, 22, 14, 14));
            g.setColor(Color.WHITE);
            g.setStroke(new BasicStroke(2.6f));
            g.draw(new RoundRectangle2D.Float(sbX, sbY, sbW, sbH, 22, 22));

            drawCenteredOutlinedText(g, "Save me!", fontBold26, sbX + sbW * 0.5f, sbY + 37, Color.WHITE, new Color(0x16, 0x57, 0x12), 2);

            String costStr = String.valueOf(state.saveMeCost);
            g.setFont(fontBold20);
            FontMetrics cf = g.getFontMetrics();
            int costW = cf.stringWidth(costStr);
            int pillW = Math.max(106, costW + 52);
            int pillX = sbX + (sbW - pillW) / 2;
            int pillY = sbY + 49;
            g.setColor(new Color(0x12, 0x4E, 0x12, 185));
            g.fill(new RoundRectangle2D.Float(pillX, pillY, pillW, 30, 15, 15));
            int contentW = 22 + 8 + costW;
            int contentX = pillX + (pillW - contentW) / 2;
            if (iconCoinGold != null) {
                g.drawImage(iconCoinGold, contentX, pillY + 4, 22, 22, null);
            }
            g.setColor(GOLD);
            g.drawString(costStr, contentX + 30, pillY + 22);
        } else {
            g.setColor(new Color(0x47, 0x4F, 0x5E));
            g.fill(new RoundRectangle2D.Float(sbX, sbY + 6, sbW, sbH, 22, 22));
            g.setPaint(new GradientPaint(sbX, sbY, new Color(0x90, 0x9A, 0xAA), sbX, sbY + sbH, new Color(0x64, 0x6E, 0x7E)));
            g.fill(new RoundRectangle2D.Float(sbX, sbY, sbW, sbH, 22, 22));
            g.setColor(new Color(255, 255, 255, 42));
            g.fill(new RoundRectangle2D.Float(sbX + 10, sbY + 6, sbW - 20, 20, 14, 14));
            g.setColor(new Color(0xC5, 0xCD, 0xD9));
            g.setStroke(new BasicStroke(2.2f));
            g.draw(new RoundRectangle2D.Float(sbX, sbY, sbW, sbH, 22, 22));

            drawCenteredShadowText(g, "Save me!", fontBold26, sbX + sbW * 0.5f, sbY + 37, new Color(0xE4, 0xE8, 0xEF));

            String needStr = "Need " + state.saveMeCost + " Coins";
            g.setFont(fontBold16);
            FontMetrics nf = g.getFontMetrics();
            int needW = nf.stringWidth(needStr);
            int pillW = Math.max(176, needW + 48);
            int pillX = sbX + (sbW - pillW) / 2;
            int pillY = sbY + 50;
            g.setColor(new Color(0x5A, 0x1E, 0x20, 220));
            g.fill(new RoundRectangle2D.Float(pillX, pillY, pillW, 28, 14, 14));
            int contentW = 20 + 7 + needW;
            int contentX = pillX + (pillW - contentW) / 2;
            if (iconCoinMuted != null) {
                g.drawImage(iconCoinMuted, contentX, pillY + 4, 20, 20, null);
            }
            g.setColor(new Color(0xFF, 0xD6, 0xD2));
            g.drawString(needStr, contentX + 27, pillY + 20);
        }

        if (locked) {
            g.setColor(new Color(14, 22, 36, 70));
            g.fill(new RoundRectangle2D.Float(sbX, sbY, sbW, sbH, 22, 22));
        }

        g.setColor(new Color(0x23, 0x29, 0x36));
        g.fill(new RoundRectangle2D.Float(SKIP_BTN_X, SKIP_BTN_Y + 4, SKIP_BTN_W, SKIP_BTN_H, 24, 24));
        g.setPaint(new GradientPaint(SKIP_BTN_X, SKIP_BTN_Y, new Color(0x52, 0x5D, 0x72), SKIP_BTN_X, SKIP_BTN_Y + SKIP_BTN_H, new Color(0x37, 0x40, 0x52)));
        g.fill(new RoundRectangle2D.Float(SKIP_BTN_X, SKIP_BTN_Y, SKIP_BTN_W, SKIP_BTN_H, 24, 24));
        g.setColor(new Color(255, 255, 255, 90));
        g.setStroke(new BasicStroke(1.8f));
        g.draw(new RoundRectangle2D.Float(SKIP_BTN_X, SKIP_BTN_Y, SKIP_BTN_W, SKIP_BTN_H, 24, 24));

        g.setFont(fontBold20);
        FontMetrics skipFm = g.getFontMetrics();
        String skipLabel = "Skip";
        int skipContentW = 22 + 9 + skipFm.stringWidth(skipLabel);
        int skipStartX = SKIP_BTN_X + (SKIP_BTN_W - skipContentW) / 2;
        if (iconCloseSkip != null) {
            g.drawImage(iconCloseSkip, skipStartX, SKIP_BTN_Y + 13, 22, 22, null);
        }
        g.setColor(Color.WHITE);
        g.drawString(skipLabel, skipStartX + 31, SKIP_BTN_Y + 31);

        if (locked) {
            g.setColor(new Color(14, 22, 36, 70));
            g.fill(new RoundRectangle2D.Float(SKIP_BTN_X, SKIP_BTN_Y, SKIP_BTN_W, SKIP_BTN_H, 24, 24));
        }

        String footerHint = locked
            ? "Get ready..."
            : (canAfford ? "Space / Enter: Save   ·   Esc: Skip" : "Collect coins on track to revive   ·   Esc: Skip");
        drawCenteredText(g, footerHint, fontReg14, w * 0.5f, cardY + cardH + 34, new Color(255, 255, 255, 215));
    }

    private void renderPausedOverlay(Graphics2D g, int w, int h) {
        g.setColor(new Color(8, 12, 22, 165));
        g.fillRect(0, 0, w, h);
        drawCenteredShadowText(g, "PAUSED", fontBold34, w * 0.5f, 354, Color.WHITE);
        g.setColor(GREEN);
        g.fill(new RoundRectangle2D.Float(PLAY_BTN_X, PLAY_BTN_Y, PLAY_BTN_W, PLAY_BTN_H, 31, 31));
        drawCenteredText(g, "RESUME", fontBold20, w * 0.5f, PLAY_BTN_Y + 38, Color.WHITE);
    }

    private void renderGameOverOverlay(Graphics2D g, int w, int h, SubwaySurfersState state) {
        g.setColor(new Color(8, 12, 22, 185));
        g.fillRect(0, 0, w, h);

        int cardX = 44;
        int cardY = 172;
        int cardW = w - 88;
        int cardH = 440;
        g.setColor(new Color(20, 24, 36, 244));
        g.fill(new RoundRectangle2D.Float(cardX, cardY, cardW, cardH, 26, 26));
        g.setColor(new Color(255, 255, 255, 36));
        g.setStroke(new BasicStroke(2.0f));
        g.draw(new RoundRectangle2D.Float(cardX, cardY, cardW, cardH, 26, 26));

        PlayerAvatarCache avatars = StrenthphoneClient.avatars();
        BufferedImage chaserHead = avatars != null ? avatars.getLargeAvatar(SubwaySurfersState.CHASER_USERNAME) : null;
        if (chaserHead != null) {
            g.drawImage(chaserHead, (w - 86) / 2, cardY + 24, 86, 86, null);
        }
        drawCenteredText(g, "CAUGHT BY @judelow!", fontBold20, w * 0.5f, cardY + 140, new Color(0xFF, 0x69, 0x61));

        drawCenteredText(g, String.valueOf(state.score), fontBold34, w * 0.5f, cardY + 206, Color.WHITE);
        if (state.newBest) {
            drawNamePill(g, "NEW HIGH SCORE!", w * 0.5f, cardY + 238, new Color(0xFF, 0x9F, 0x0A));
        } else {
            g.setFont(fontBold16);
            FontMetrics bf = g.getFontMetrics();
            String bestStr = "Best: " + state.highScore;
            int bestW = 20 + 7 + bf.stringWidth(bestStr);
            int bx = Math.round(w * 0.5f - bestW * 0.5f);
            if (iconTrophyGold != null) {
                g.drawImage(iconTrophyGold, bx, cardY + 225, 20, 20, null);
            }
            g.setColor(GOLD);
            g.drawString(bestStr, bx + 27, cardY + 241);
        }

        g.setColor(new Color(255, 255, 255, 26));
        g.fillRect(76, cardY + 266, w - 152, 1);

        g.setFont(fontBold20);
        FontMetrics rcFm = g.getFontMetrics();
        String runCoinStr = "+" + state.runCoins + " Coins";
        int rcW = 24 + 8 + rcFm.stringWidth(runCoinStr);
        int rcX = Math.round(w * 0.5f - rcW * 0.5f);
        if (iconCoinGoldLarge != null) {
            g.drawImage(iconCoinGoldLarge, rcX, cardY + 289, 24, 24, null);
        }
        g.setColor(GOLD);
        g.drawString(runCoinStr, rcX + 32, cardY + 308);

        String walletLabel = state.runnerUsername + " Wallet: " + state.totalCoins;
        g.setFont(fontBold16);
        FontMetrics wlFm = g.getFontMetrics();
        int wpW = Math.min(cardW - 44, wlFm.stringWidth(walletLabel) + 52);
        int wpX = Math.round(w * 0.5f - wpW * 0.5f);
        int wpY = cardY + 340;
        g.setColor(new Color(32, 39, 56, 235));
        g.fill(new RoundRectangle2D.Float(wpX, wpY, wpW, 40, 20, 20));
        g.setColor(new Color(0xFF, 0xD6, 0x0A, 110));
        g.setStroke(new BasicStroke(1.6f));
        g.draw(new RoundRectangle2D.Float(wpX, wpY, wpW, 40, 20, 20));
        int wlContentW = 20 + 8 + wlFm.stringWidth(walletLabel);
        int wlStartX = wpX + Math.max(12, (wpW - wlContentW) / 2);
        if (iconCoinGold != null) {
            g.drawImage(iconCoinGold, wlStartX, wpY + 10, 20, 20, null);
        }
        g.setColor(new Color(0xF3, 0xF6, 0xFC));
        g.drawString(walletLabel, wlStartX + 28, wpY + 26);

        boolean locked = state.isDeathInputLocked();
        g.setColor(new Color(0x13, 0x6B, 0x2B));
        g.fill(new RoundRectangle2D.Float(PLAY_BTN_X, PLAY_BTN_Y + 5, PLAY_BTN_W, PLAY_BTN_H, 31, 31));
        g.setPaint(new GradientPaint(PLAY_BTN_X, PLAY_BTN_Y, new Color(0x45, 0xDF, 0x65), PLAY_BTN_X, PLAY_BTN_Y + PLAY_BTN_H, new Color(0x18, 0x9C, 0x3D)));
        g.fill(new RoundRectangle2D.Float(PLAY_BTN_X, PLAY_BTN_Y, PLAY_BTN_W, PLAY_BTN_H, 31, 31));
        g.setColor(new Color(255, 255, 255, 110));
        g.setStroke(new BasicStroke(2.0f));
        g.draw(new RoundRectangle2D.Float(PLAY_BTN_X, PLAY_BTN_Y, PLAY_BTN_W, PLAY_BTN_H, 31, 31));
        if (iconReplay != null) {
            g.drawImage(iconReplay, PLAY_BTN_X + 62, PLAY_BTN_Y + 19, null);
        }
        drawCenteredText(g, "PLAY AGAIN", fontBold20, w * 0.5f + 16, PLAY_BTN_Y + 38, Color.WHITE);
        if (locked) {
            g.setColor(new Color(10, 16, 28, 95));
            g.fill(new RoundRectangle2D.Float(PLAY_BTN_X, PLAY_BTN_Y, PLAY_BTN_W, PLAY_BTN_H, 31, 31));
        }
        drawCenteredText(g, locked ? "Wait..." : "Click Play Again or press Space", fontReg14, w * 0.5f, PLAY_BTN_Y + PLAY_BTN_H + 34, new Color(255, 255, 255, 190));
    }

    private void drawSpeechBubble(Graphics2D g, String text, float cx, float cy, Color bg, Color fg) {
        g.setFont(fontBold16);
        FontMetrics fm = g.getFontMetrics();
        int pw = Math.max(40, fm.stringWidth(text) + 24);
        int ph = 32;
        float clampedX = Math.max(pw * 0.5f + 12.0f, Math.min(PhoneScreenCanvas.WIDTH - pw * 0.5f - 12.0f, cx));
        g.setColor(bg);
        g.fill(new RoundRectangle2D.Float(clampedX - pw * 0.5f, cy - ph * 0.5f, pw, ph, 16, 16));
        g.setColor(fg);
        g.drawString(text, Math.round(clampedX - fm.stringWidth(text) * 0.5f), Math.round(cy + 6));
    }

    private void drawNamePill(Graphics2D g, String text, float cx, float cy, Color bg) {
        g.setFont(fontBold13);
        FontMetrics fm = g.getFontMetrics();
        int pw = Math.min(420, fm.stringWidth(text) + 26);
        int ph = 28;
        g.setColor(bg);
        g.fill(new RoundRectangle2D.Float(cx - pw * 0.5f, cy - ph * 0.5f, pw, ph, 14, 14));
        g.setColor(Color.WHITE);
        g.drawString(text, Math.round(cx - fm.stringWidth(text) * 0.5f), Math.round(cy + 5));
    }

    private static float lerp(float a, float b, float t) {
        return a + (b - a) * t;
    }

    private static float easeInOutCubic(float t) {
        return t < 0.5f ? 4.0f * t * t * t : 1.0f - (float) Math.pow(-2.0 * t + 2.0, 3.0) / 2.0f;
    }

    private static void drawHomeBar(Graphics2D g, boolean dragging) {
        int w = PhoneScreenCanvas.WIDTH;
        int h = PhoneScreenCanvas.HEIGHT;
        float barW = dragging ? 202.0f : 178.0f;
        g.setColor(new Color(255, 255, 255, dragging ? 255 : 225));
        g.fill(new RoundRectangle2D.Float((w - barW) * 0.5f, h - 22, barW, 7, 7, 7));
    }

    private void drawCenteredText(Graphics2D g, String text, Font font, float cx, float baselineY, Color color) {
        g.setFont(font);
        FontMetrics fm = g.getFontMetrics();
        g.setColor(color);
        g.drawString(text, Math.round(cx - fm.stringWidth(text) * 0.5f), Math.round(baselineY));
    }

    private void drawCenteredShadowText(Graphics2D g, String text, Font font, float cx, float baselineY, Color color) {
        g.setFont(font);
        FontMetrics fm = g.getFontMetrics();
        int x = Math.round(cx - fm.stringWidth(text) * 0.5f);
        int y = Math.round(baselineY);
        g.setColor(new Color(0, 0, 0, 175));
        g.drawString(text, x, y + 3);
        g.setColor(color);
        g.drawString(text, x, y);
    }

    private void drawCenteredOutlinedText(Graphics2D g, String text, Font font, float cx, float baselineY, Color fill, Color outline, int radius) {
        g.setFont(font);
        FontMetrics fm = g.getFontMetrics();
        int x = Math.round(cx - fm.stringWidth(text) * 0.5f);
        int y = Math.round(baselineY);
        g.setColor(new Color(0, 0, 0, 115));
        g.drawString(text, x, y + radius + 2);
        g.setColor(outline);
        for (int ox = -radius; ox <= radius; ox++) {
            for (int oy = -radius; oy <= radius; oy++) {
                if (ox * ox + oy * oy <= radius * radius + 1) {
                    g.drawString(text, x + ox, y + oy);
                }
            }
        }
        g.setColor(fill);
        g.drawString(text, x, y);
    }

    private static BufferedImage loadIcon(String name) {
        try (InputStream in = SubwaySurfersRenderer.class.getResourceAsStream("/assets/strenthphone/textures/ui/phone/" + name + ".png")) {
            return in != null ? ImageIO.read(in) : null;
        } catch (Exception e) {
            return null;
        }
    }

    private static BufferedImage tinted(BufferedImage src, int w, int h, Color tint) {
        if (src == null) {
            return null;
        }
        BufferedImage scaled = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = scaled.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
        g.drawImage(src, 0, 0, w, h, null);
        g.dispose();
        int rgb = tint.getRGB() & 0x00FFFFFF;
        float aMul = tint.getAlpha() / 255.0f;
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                int p = scaled.getRGB(x, y);
                int a = Math.round(((p >>> 24) & 0xFF) * aMul);
                scaled.setRGB(x, y, (a << 24) | rgb);
            }
        }
        return scaled;
    }
}

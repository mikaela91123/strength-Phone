package com.strenthphone.render;

import com.strenthphone.phone.FlappyBirdState;

import javax.imageio.ImageIO;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.GradientPaint;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.Shape;
import java.awt.geom.AffineTransform;
import java.awt.geom.Ellipse2D;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.io.InputStream;
import java.util.List;

public final class FlappyBirdRenderer {
    public static final int PLAY_BTN_X = 112;
    public static final int PLAY_BTN_Y = 594;
    public static final int PLAY_BTN_W = 288;
    public static final int PLAY_BTN_H = 62;

    private static final Color GOLD = new Color(0xFF, 0xD6, 0x0A);
    private static final Color CARD_CREAM = new Color(0xEC, 0xDF, 0xA8);
    private static final Color CARD_CREAM_BOT = new Color(0xD8, 0xC6, 0x84);
    private static final Color CARD_BORDER = new Color(0x5A, 0x43, 0x26);
    private static final Color CARD_LABEL = new Color(0xC9, 0x67, 0x35);
    private static final Color CARD_VALUE = new Color(0x3B, 0x2B, 0x1A);
    private static final Color BADGE_NEW = new Color(0xE8, 0x45, 0x3C);

    private static final Color[][] SKY_THEMES = {
        {new Color(0x4E, 0xC0, 0xCA), new Color(0x9C, 0xE6, 0xEE)},
        {new Color(0x3D, 0x35, 0x7A), new Color(0xF6, 0x8B, 0x5B)},
        {new Color(0x0E, 0x18, 0x38), new Color(0x28, 0x42, 0x78)}
    };

    private static final Color[] CLOUD_THEMES = {
        new Color(0xEE, 0xFA, 0xFC, 232),
        new Color(0xFF, 0xC9, 0xA6, 200),
        new Color(0x42, 0x5B, 0x8C, 165)
    };

    private static final Color[] CITY_FAR_THEMES = {
        new Color(0x7B, 0xCF, 0xCE),
        new Color(0x88, 0x50, 0x6F),
        new Color(0x18, 0x29, 0x4E)
    };

    private static final Color[] CITY_NEAR_THEMES = {
        new Color(0x5E, 0xBA, 0x9C),
        new Color(0x5D, 0x3B, 0x5C),
        new Color(0x13, 0x22, 0x3E)
    };

    private static final Color[] BUSH_THEMES = {
        new Color(0x54, 0xB8, 0x48),
        new Color(0x47, 0x7D, 0x40),
        new Color(0x1D, 0x4F, 0x3A)
    };

    private static final int[] STAR_X = {36, 94, 152, 214, 278, 336, 404, 468, 62, 184, 308, 438, 126, 366};
    private static final int[] STAR_Y = {82, 134, 96, 158, 88, 146, 102, 152, 210, 224, 196, 216, 268, 252};
    private static final int[] BUILDING_H = {120, 172, 96, 152, 198, 114, 164, 138, 186, 106, 148, 128};

    private final Font fontReg14;
    private final Font fontBold13;
    private final Font fontBold15;
    private final Font fontBold18;
    private final Font fontBold22;
    private final Font fontBold28;
    private final Font fontBold36;
    private final Font fontBold46;
    private final Font fontBold56;

    private final BufferedImage[] birdFrames;
    private final BufferedImage pipeBody;
    private final BufferedImage pipeCap;
    private final BufferedImage groundTile;
    private final BufferedImage medalBronze;
    private final BufferedImage medalSilver;
    private final BufferedImage medalGold;
    private final BufferedImage medalPlatinum;

    private final BufferedImage iconTrophyGold;
    private final BufferedImage iconReplayWhite;
    private final BufferedImage iconPlayWhite;

    public FlappyBirdRenderer(Font regularBase, Font boldBase) {
        this.fontReg14 = regularBase.deriveFont(14.5f);
        this.fontBold13 = boldBase.deriveFont(13.0f);
        this.fontBold15 = boldBase.deriveFont(15.5f);
        this.fontBold18 = boldBase.deriveFont(18.5f);
        this.fontBold22 = boldBase.deriveFont(22.0f);
        this.fontBold28 = boldBase.deriveFont(28.0f);
        this.fontBold36 = boldBase.deriveFont(36.0f);
        this.fontBold46 = boldBase.deriveFont(46.0f);
        this.fontBold56 = boldBase.deriveFont(56.0f);

        this.birdFrames = new BufferedImage[] {
            loadSprite("bird_up"),
            loadSprite("bird_mid"),
            loadSprite("bird_down")
        };
        this.pipeBody = loadSprite("pipe_body");
        this.pipeCap = loadSprite("pipe_cap");
        this.groundTile = loadSprite("ground");
        this.medalBronze = loadSprite("medal_bronze");
        this.medalSilver = loadSprite("medal_silver");
        this.medalGold = loadSprite("medal_gold");
        this.medalPlatinum = loadSprite("medal_platinum");

        this.iconTrophyGold = tinted(loadUiIcon("trophy_fill"), 20, 20, GOLD);
        this.iconReplayWhite = tinted(loadUiIcon("arrow_clockwise"), 24, 24, Color.WHITE);
        this.iconPlayWhite = tinted(loadUiIcon("play_fill"), 20, 20, Color.WHITE);
    }

    public void render(
            Graphics2D g,
            float mx,
            float my,
            FlappyBirdState state,
            float animTime,
            boolean draggingHomeBar,
            PhoneAppRenderer.StatusBarDrawer statusBarDrawer
    ) {
        int w = PhoneScreenCanvas.WIDTH;
        int h = PhoneScreenCanvas.HEIGHT;

        AffineTransform baseTx = g.getTransform();
        if (state.shakeTimer > 0.0f) {
            float mag = (state.shakeTimer / 0.26f) * 9.0f;
            float sx = (float) Math.sin(state.shakeTimer * 95.0f) * mag;
            float sy = (float) Math.cos(state.shakeTimer * 78.0f) * mag * 0.7f;
            g.translate(sx, sy);
        }

        renderSkyAndBackdrop(g, w, state, animTime);
        renderPipes(g, state);
        renderGround(g, w, state);
        renderBird(g, state);

        g.setTransform(baseTx);

        if (state.flashTimer > 0.0f) {
            int alpha = Math.min(220, Math.round((state.flashTimer / 0.28f) * 210.0f));
            g.setColor(new Color(255, 255, 255, alpha));
            g.fillRect(0, 0, w, h);
        }

        if (state.phase == FlappyBirdState.Phase.READY) {
            renderReadyOverlay(g, w, state, animTime);
        } else if (state.phase == FlappyBirdState.Phase.PLAYING || state.phase == FlappyBirdState.Phase.DYING) {
            renderPlayingScore(g, w, state);
        } else if (state.phase == FlappyBirdState.Phase.GAME_OVER) {
            renderGameOverOverlay(g, w, h, mx, my, state);
        }

        statusBarDrawer.draw(g, false, false);
        drawHomeBar(g, draggingHomeBar);
    }

    private void renderSkyAndBackdrop(Graphics2D g, int w, FlappyBirdState state, float animTime) {
        int groundY = Math.round(FlappyBirdState.GROUND_Y);
        Color skyTop = blendThemeColor(SKY_THEMES[state.prevThemeIndex][0], SKY_THEMES[state.themeIndex][0], state.themeBlend);
        Color skyBot = blendThemeColor(SKY_THEMES[state.prevThemeIndex][1], SKY_THEMES[state.themeIndex][1], state.themeBlend);

        g.setPaint(new GradientPaint(0, 0, skyTop, 0, groundY, skyBot));
        g.fillRect(0, 0, w, groundY);

        float nightFactor = themeWeight(state, 2);
        if (nightFactor > 0.02f) {
            for (int i = 0; i < STAR_X.length; i++) {
                float twinkle = 0.55f + 0.45f * (float) Math.sin(animTime * 3.2f + i * 1.7f);
                int alpha = Math.round(nightFactor * twinkle * 230.0f);
                g.setColor(new Color(255, 252, 224, Math.max(0, Math.min(255, alpha))));
                int sz = (i % 3 == 0) ? 4 : 3;
                g.fillRect(STAR_X[i], STAR_Y[i], sz, sz);
            }
            int moonAlpha = Math.round(nightFactor * 235.0f);
            g.setColor(new Color(255, 248, 206, Math.max(0, Math.min(255, moonAlpha))));
            g.fill(new Ellipse2D.Float(388, 92, 54, 54));
            Color moonCutCol = blendThemeColor(skyTop, skyBot, 114.0f / groundY);
            g.setColor(moonCutCol);
            g.fill(new Ellipse2D.Float(404, 86, 48, 48));
        }

        float sunsetFactor = themeWeight(state, 1);
        if (sunsetFactor > 0.02f) {
            int sunAlpha = Math.round(sunsetFactor * 200.0f);
            g.setColor(new Color(255, 214, 120, Math.max(0, Math.min(255, sunAlpha))));
            g.fill(new Ellipse2D.Float(332, 396, 118, 118));
        }

        Color cloudCol = blendThemeColor(CLOUD_THEMES[state.prevThemeIndex], CLOUD_THEMES[state.themeIndex], state.themeBlend);
        g.setColor(cloudCol);
        int cloudOff = Math.round(state.skyScroll);
        for (int repeat = -1; repeat <= 1; repeat++) {
            int baseX = repeat * w - cloudOff;
            drawCloudCluster(g, baseX + 20, groundY - 216, 1.0f);
            drawCloudCluster(g, baseX + 210, groundY - 244, 1.15f);
            drawCloudCluster(g, baseX + 382, groundY - 208, 0.95f);
        }

        Color cityFar = blendThemeColor(CITY_FAR_THEMES[state.prevThemeIndex], CITY_FAR_THEMES[state.themeIndex], state.themeBlend);
        Color cityNear = blendThemeColor(CITY_NEAR_THEMES[state.prevThemeIndex], CITY_NEAR_THEMES[state.themeIndex], state.themeBlend);
        int cityOff = Math.round(state.cityScroll);
        int bWidth = 46;
        for (int repeat = 0; repeat <= 1; repeat++) {
            int startX = repeat * w - cityOff;
            for (int i = 0; i < BUILDING_H.length; i++) {
                int bx = startX + i * bWidth;
                int bh = BUILDING_H[i];
                int by = groundY - bh - 26;
                g.setColor(i % 2 == 0 ? cityFar : cityNear);
                g.fillRect(bx, by, bWidth - 4, bh + 26);
                if (nightFactor > 0.25f) {
                    int wa = Math.round(nightFactor * 165.0f);
                    g.setColor(new Color(255, 232, 138, Math.max(0, Math.min(255, wa))));
                    for (int wy = by + 12; wy < groundY - 46; wy += 22) {
                        for (int wx = bx + 8; wx < bx + bWidth - 16; wx += 14) {
                            if ((wx + wy + i) % 3 != 0) {
                                g.fillRect(wx, wy, 7, 10);
                            }
                        }
                    }
                } else {
                    g.setColor(new Color(255, 255, 255, 36));
                    for (int wy = by + 12; wy < groundY - 46; wy += 22) {
                        g.fillRect(bx + 8, wy, 8, 10);
                        g.fillRect(bx + 22, wy, 8, 10);
                    }
                }
            }
        }

        Color bushCol = blendThemeColor(BUSH_THEMES[state.prevThemeIndex], BUSH_THEMES[state.themeIndex], state.themeBlend);
        Color bushDark = bushCol.darker();
        int bushOff = Math.round((state.cityScroll * 1.4f) % 128.0f);
        for (int bx = -128 - bushOff; bx < w + 128; bx += 64) {
            g.setColor(bushDark);
            g.fill(new Ellipse2D.Float(bx, groundY - 42, 76, 60));
            g.setColor(bushCol);
            g.fill(new Ellipse2D.Float(bx + 12, groundY - 34, 64, 52));
        }
    }

    private static void drawCloudCluster(Graphics2D g, int x, int y, float scale) {
        int r1 = Math.round(52 * scale);
        int r2 = Math.round(68 * scale);
        int r3 = Math.round(48 * scale);
        g.fill(new Ellipse2D.Float(x, y + 14, r1, r1 * 0.72f));
        g.fill(new Ellipse2D.Float(x + Math.round(24 * scale), y, r2, r2 * 0.74f));
        g.fill(new Ellipse2D.Float(x + Math.round(64 * scale), y + 16, r3, r3 * 0.72f));
    }

    private void renderPipes(Graphics2D g, FlappyBirdState state) {
        int groundY = Math.round(FlappyBirdState.GROUND_Y);
        int capH = 38;
        int capW = 92;
        int pipeW = Math.round(FlappyBirdState.PIPE_WIDTH);
        int capOverhang = (capW - pipeW) / 2;

        Shape oldClip = g.getClip();
        g.setClip(0, 0, PhoneScreenCanvas.WIDTH, groundY);
        Object oldInterp = g.getRenderingHint(RenderingHints.KEY_INTERPOLATION);
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR);

        List<FlappyBirdState.PipePair> pipes = state.pipes;
        for (int i = 0; i < pipes.size(); i++) {
            FlappyBirdState.PipePair p = pipes.get(i);
            int px = Math.round(p.x);
            int topEnd = Math.round(p.gapTop);
            int botStart = Math.round(p.gapTop + p.gapHeight);

            if (topEnd > 0) {
                int bodyBottom = topEnd - capH;
                if (bodyBottom > 0) {
                    drawPipeColumn(g, px, 0, pipeW, bodyBottom);
                }
                if (pipeCap != null) {
                    g.drawImage(pipeCap, px - capOverhang, topEnd - capH, capW, capH, null);
                }
            }

            if (botStart < groundY) {
                int bodyTop = botStart + capH;
                if (bodyTop < groundY) {
                    drawPipeColumn(g, px, bodyTop, pipeW, groundY - bodyTop);
                }
                if (pipeCap != null) {
                    g.drawImage(pipeCap, px - capOverhang, botStart, capW, capH, null);
                }
            }
        }

        if (oldInterp != null) {
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, oldInterp);
        }
        g.setClip(oldClip);
    }

    private void drawPipeColumn(Graphics2D g, int x, int y, int w, int h) {
        if (h <= 0) {
            return;
        }
        if (pipeBody != null) {
            g.drawImage(pipeBody, x, y, w, h, null);
        } else {
            g.setColor(new Color(0x66, 0xC2, 0x2C));
            g.fillRect(x, y, w, h);
        }
    }

    private void renderGround(Graphics2D g, int w, FlappyBirdState state) {
        int groundY = Math.round(FlappyBirdState.GROUND_Y);
        int tileW = groundTile != null ? groundTile.getWidth() : 96;
        int tileH = PhoneScreenCanvas.HEIGHT - groundY;
        int offset = Math.round(state.groundScroll) % tileW;
        Object oldInterp = g.getRenderingHint(RenderingHints.KEY_INTERPOLATION);
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR);
        for (int gx = -offset; gx < w + tileW; gx += tileW) {
            if (groundTile != null) {
                g.drawImage(groundTile, gx, groundY, tileW, Math.max(tileH, groundTile.getHeight()), null);
            } else {
                g.setColor(new Color(0xDE, 0xD6, 0x94));
                g.fillRect(gx, groundY, tileW, tileH);
            }
        }
        if (oldInterp != null) {
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, oldInterp);
        }
    }

    private void renderBird(Graphics2D g, FlappyBirdState state) {
        int frameIdx = state.wingFrameIndex();
        BufferedImage sprite = birdFrames[frameIdx];
        if (sprite == null) {
            sprite = birdFrames[1];
        }
        int drawW = Math.round(FlappyBirdState.BIRD_DRAW_W);
        int drawH = Math.round(FlappyBirdState.BIRD_DRAW_H);

        AffineTransform saved = g.getTransform();
        Object oldInterp = g.getRenderingHint(RenderingHints.KEY_INTERPOLATION);
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR);
        g.translate(FlappyBirdState.BIRD_X, state.birdY);
        g.rotate(Math.toRadians(state.birdAngle));
        if (sprite != null) {
            g.drawImage(sprite, -drawW / 2, -drawH / 2, drawW, drawH, null);
        }
        if (oldInterp != null) {
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, oldInterp);
        }
        g.setTransform(saved);
    }

    private void renderReadyOverlay(Graphics2D g, int w, FlappyBirdState state, float animTime) {
        float floatOff = (float) Math.sin(animTime * 3.4f) * 5.0f;

        drawCenteredOutlinedText(g, "FLAPPY CRAFT", fontBold46, w * 0.5f, 178.0f + floatOff, new Color(0xFF, 0xEE, 0x7A), new Color(0x2A, 0x24, 0x18), 4);
        drawCenteredOutlinedText(g, "GET READY!", fontBold28, w * 0.5f, 232.0f + floatOff * 0.5f, Color.WHITE, new Color(0x28, 0x4E, 0x22), 3);

        if (state.bestScore > 0) {
            String bestStr = "Best: " + state.bestScore;
            g.setFont(fontBold15);
            FontMetrics fm = g.getFontMetrics();
            int pw = fm.stringWidth(bestStr) + 52;
            int px = (w - pw) / 2;
            int py = 264;
            g.setColor(new Color(16, 28, 42, 165));
            g.fill(new RoundRectangle2D.Float(px, py, pw, 36, 18, 18));
            g.setColor(new Color(255, 255, 255, 70));
            g.setStroke(new BasicStroke(1.5f));
            g.draw(new RoundRectangle2D.Float(px, py, pw, 36, 18, 18));
            if (iconTrophyGold != null) {
                g.drawImage(iconTrophyGold, px + 14, py + 8, 20, 20, null);
            }
            g.setColor(GOLD);
            g.drawString(bestStr, px + 40, py + 24);
        }

        int pillW = 296;
        int pillH = 52;
        int pillX = (w - pillW) / 2;
        int pillY = 532;
        g.setColor(new Color(14, 24, 38, 180));
        g.fill(new RoundRectangle2D.Float(pillX, pillY, pillW, pillH, 26, 26));
        g.setColor(new Color(255, 255, 255, 110));
        g.setStroke(new BasicStroke(2.0f));
        g.draw(new RoundRectangle2D.Float(pillX, pillY, pillW, pillH, 26, 26));

        String prompt = "Tap or Space to Flap";
        g.setFont(fontBold18);
        FontMetrics pfm = g.getFontMetrics();
        int contentW = 22 + 10 + pfm.stringWidth(prompt);
        int startX = pillX + (pillW - contentW) / 2;
        if (iconPlayWhite != null) {
            g.drawImage(iconPlayWhite, startX, pillY + 16, 20, 20, null);
        }
        g.setColor(Color.WHITE);
        g.drawString(prompt, startX + 30, pillY + 32);

        drawCenteredShadowText(g, "W / Up Arrow / Click", fontReg14, w * 0.5f, pillY + 78, Color.WHITE);
    }

    private void renderPlayingScore(Graphics2D g, int w, FlappyBirdState state) {
        float pop = state.scorePopTimer > 0.0f ? 1.0f + (state.scorePopTimer / 0.28f) * 0.22f : 1.0f;
        AffineTransform saved = g.getTransform();
        g.translate(w * 0.5f, 138.0f);
        g.scale(pop, pop);
        drawCenteredOutlinedText(g, String.valueOf(state.score), fontBold56, 0.0f, 18.0f, Color.WHITE, new Color(0x1E, 0x22, 0x2A), 4);
        g.setTransform(saved);
    }

    private void renderGameOverOverlay(Graphics2D g, int w, int h, float mx, float my, FlappyBirdState state) {
        float enter = Math.min(1.0f, state.gameOverTimer / 0.28f);
        float ease = 1.0f - (1.0f - enter) * (1.0f - enter) * (1.0f - enter);
        int dimAlpha = Math.round(145.0f * ease);
        g.setColor(new Color(10, 16, 28, dimAlpha));
        g.fillRect(0, 0, w, h);

        float slideY = (1.0f - ease) * 34.0f;

        drawCenteredOutlinedText(g, "GAME OVER", fontBold46, w * 0.5f, 208.0f + slideY * 0.5f, new Color(0xFF, 0xA8, 0x3A), new Color(0x2A, 0x1E, 0x14), 4);

        int cardX = 48;
        int cardY = Math.round(252.0f + slideY);
        int cardW = w - 96;
        int cardH = 290;

        g.setColor(new Color(0, 0, 0, 110));
        g.fill(new RoundRectangle2D.Float(cardX + 4, cardY + 10, cardW, cardH, 24, 24));

        g.setPaint(new GradientPaint(cardX, cardY, CARD_CREAM, cardX, cardY + cardH, CARD_CREAM_BOT));
        g.fill(new RoundRectangle2D.Float(cardX, cardY, cardW, cardH, 24, 24));

        g.setColor(new Color(255, 252, 232, 165));
        g.setStroke(new BasicStroke(3.0f));
        g.draw(new RoundRectangle2D.Float(cardX + 5, cardY + 5, cardW - 10, cardH - 10, 20, 20));

        g.setColor(CARD_BORDER);
        g.setStroke(new BasicStroke(4.0f));
        g.draw(new RoundRectangle2D.Float(cardX, cardY, cardW, cardH, 24, 24));

        int medalColCx = cardX + 108;
        drawCenteredText(g, "MEDAL", fontBold15, medalColCx, cardY + 46, CARD_LABEL);

        int socketSize = 104;
        int socketX = medalColCx - socketSize / 2;
        int socketY = cardY + 68;
        g.setColor(new Color(0xBE, 0xAD, 0x72));
        g.fill(new Ellipse2D.Float(socketX, socketY, socketSize, socketSize));
        g.setColor(new Color(0x9E, 0x8C, 0x54));
        g.setStroke(new BasicStroke(2.5f));
        g.draw(new Ellipse2D.Float(socketX, socketY, socketSize, socketSize));

        int tier = state.medalTier();
        BufferedImage medalImg = switch (tier) {
            case 4 -> medalPlatinum;
            case 3 -> medalGold;
            case 2 -> medalSilver;
            case 1 -> medalBronze;
            default -> null;
        };
        if (medalImg != null) {
            g.drawImage(medalImg, socketX + 8, socketY + 8, socketSize - 16, socketSize - 16, null);
        }
        String medalLabel = switch (tier) {
            case 4 -> "PLATINUM";
            case 3 -> "GOLD";
            case 2 -> "SILVER";
            case 1 -> "BRONZE";
            default -> "10+ FOR MEDAL";
        };
        drawCenteredText(g, medalLabel, fontBold13, medalColCx, cardY + 202, tier > 0 ? CARD_VALUE : new Color(0x88, 0x76, 0x48));

        g.setColor(new Color(0xB8, 0xA4, 0x6B));
        g.fillRect(cardX + 206, cardY + 34, 2, 184);

        int scoreRightX = cardX + cardW - 30;
        drawRightText(g, "SCORE", fontBold15, scoreRightX, cardY + 52, CARD_LABEL);
        drawRightText(g, String.valueOf(state.score), fontBold36, scoreRightX, cardY + 98, CARD_VALUE);

        drawRightText(g, "BEST", fontBold15, scoreRightX, cardY + 158, CARD_LABEL);
        if (state.newBest) {
            int badgeW = 54;
            int badgeH = 22;
            int badgeX = scoreRightX - 96;
            int badgeY = cardY + 140;
            g.setColor(BADGE_NEW);
            g.fill(new RoundRectangle2D.Float(badgeX, badgeY, badgeW, badgeH, 10, 10));
            drawCenteredText(g, "NEW", fontBold13, badgeX + badgeW * 0.5f, badgeY + 15.5f, Color.WHITE);
        }
        drawRightText(g, String.valueOf(state.bestScore), fontBold36, scoreRightX, cardY + 204, CARD_VALUE);

        g.setFont(fontBold13);
        FontMetrics pfm = g.getFontMetrics();
        String accLine = state.playerUsername + "  |  " + state.gamesPlayed + (state.gamesPlayed == 1 ? " Flight" : " Flights");
        int pillW = Math.min(cardW - 44, pfm.stringWidth(accLine) + 46);
        int pillX = cardX + (cardW - pillW) / 2;
        int pillY = cardY + 234;
        g.setColor(new Color(0x5A, 0x43, 0x26, 40));
        g.fill(new RoundRectangle2D.Float(pillX, pillY, pillW, 34, 17, 17));
        int contentW = 18 + 7 + pfm.stringWidth(accLine);
        int startX = pillX + Math.max(10, (pillW - contentW) / 2);
        if (iconTrophyGold != null) {
            g.drawImage(iconTrophyGold, startX, pillY + 8, 18, 18, null);
        }
        g.setColor(CARD_VALUE);
        g.drawString(accLine, startX + 25, pillY + 22);

        boolean locked = state.isDeathInputLocked();
        boolean btnHover = !locked
                && mx >= PLAY_BTN_X && mx <= PLAY_BTN_X + PLAY_BTN_W
                && my >= PLAY_BTN_Y && my <= PLAY_BTN_Y + PLAY_BTN_H;

        g.setColor(new Color(0x16, 0x62, 0x22));
        g.fill(new RoundRectangle2D.Float(PLAY_BTN_X, PLAY_BTN_Y + 5, PLAY_BTN_W, PLAY_BTN_H, 31, 31));
        Color topG = btnHover ? new Color(0x5E, 0xEC, 0x73) : new Color(0x47, 0xDC, 0x5E);
        Color botG = btnHover ? new Color(0x23, 0xAE, 0x3D) : new Color(0x1B, 0x99, 0x34);
        g.setPaint(new GradientPaint(PLAY_BTN_X, PLAY_BTN_Y, topG, PLAY_BTN_X, PLAY_BTN_Y + PLAY_BTN_H, botG));
        g.fill(new RoundRectangle2D.Float(PLAY_BTN_X, PLAY_BTN_Y, PLAY_BTN_W, PLAY_BTN_H, 31, 31));
        g.setColor(new Color(255, 255, 255, 92));
        g.fill(new RoundRectangle2D.Float(PLAY_BTN_X + 12, PLAY_BTN_Y + 5, PLAY_BTN_W - 24, 18, 12, 12));
        g.setColor(Color.WHITE);
        g.setStroke(new BasicStroke(2.4f));
        g.draw(new RoundRectangle2D.Float(PLAY_BTN_X, PLAY_BTN_Y, PLAY_BTN_W, PLAY_BTN_H, 31, 31));

        if (iconReplayWhite != null) {
            g.drawImage(iconReplayWhite, PLAY_BTN_X + 58, PLAY_BTN_Y + 19, 24, 24, null);
        }
        drawCenteredText(g, "PLAY AGAIN", fontBold22, w * 0.5f + 16, PLAY_BTN_Y + 39, Color.WHITE);

        if (locked) {
            g.setColor(new Color(14, 22, 34, 95));
            g.fill(new RoundRectangle2D.Float(PLAY_BTN_X, PLAY_BTN_Y, PLAY_BTN_W, PLAY_BTN_H, 31, 31));
        }

        drawCenteredText(
                g,
                locked ? "Hold on..." : "Tap Play Again or press Space",
                fontReg14,
                w * 0.5f,
                PLAY_BTN_Y + PLAY_BTN_H + 34,
                new Color(255, 255, 255, 210)
        );
    }

    private static float themeWeight(FlappyBirdState state, int targetIdx) {
        float w = 0.0f;
        if (state.themeIndex == targetIdx) {
            w += state.themeBlend;
        }
        if (state.prevThemeIndex == targetIdx) {
            w += (1.0f - state.themeBlend);
        }
        return Math.max(0.0f, Math.min(1.0f, w));
    }

    private static Color blendThemeColor(Color a, Color b, float t) {
        float k = Math.max(0.0f, Math.min(1.0f, t));
        int r = Math.round(a.getRed() + (b.getRed() - a.getRed()) * k);
        int gr = Math.round(a.getGreen() + (b.getGreen() - a.getGreen()) * k);
        int bl = Math.round(a.getBlue() + (b.getBlue() - a.getBlue()) * k);
        int al = Math.round(a.getAlpha() + (b.getAlpha() - a.getAlpha()) * k);
        return new Color(r, gr, bl, al);
    }

    private static void drawHomeBar(Graphics2D g, boolean dragging) {
        int w = PhoneScreenCanvas.WIDTH;
        int h = PhoneScreenCanvas.HEIGHT;
        float barW = dragging ? 202.0f : 178.0f;
        g.setColor(new Color(255, 255, 255, dragging ? 255 : 225));
        g.fill(new RoundRectangle2D.Float((w - barW) * 0.5f, h - 22, barW, 7, 7, 7));
    }

    private static void drawCenteredText(Graphics2D g, String text, Font font, float cx, float baselineY, Color color) {
        g.setFont(font);
        FontMetrics fm = g.getFontMetrics();
        g.setColor(color);
        g.drawString(text, Math.round(cx - fm.stringWidth(text) * 0.5f), Math.round(baselineY));
    }

    private static void drawCenteredShadowText(Graphics2D g, String text, Font font, float cx, float baselineY, Color color) {
        g.setFont(font);
        FontMetrics fm = g.getFontMetrics();
        int x = Math.round(cx - fm.stringWidth(text) * 0.5f);
        int y = Math.round(baselineY);
        g.setColor(new Color(14, 24, 38, 165));
        g.drawString(text, x, y + 2);
        g.setColor(color);
        g.drawString(text, x, y);
    }

    private static void drawRightText(Graphics2D g, String text, Font font, float rightX, float baselineY, Color color) {
        g.setFont(font);
        FontMetrics fm = g.getFontMetrics();
        g.setColor(color);
        g.drawString(text, Math.round(rightX - fm.stringWidth(text)), Math.round(baselineY));
    }

    private static void drawCenteredOutlinedText(Graphics2D g, String text, Font font, float cx, float baselineY, Color fill, Color outline, int radius) {
        g.setFont(font);
        FontMetrics fm = g.getFontMetrics();
        int x = Math.round(cx - fm.stringWidth(text) * 0.5f);
        int y = Math.round(baselineY);
        g.setColor(new Color(0, 0, 0, 110));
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

    private static BufferedImage loadSprite(String name) {
        try (InputStream in = FlappyBirdRenderer.class.getResourceAsStream("/assets/strenthphone/textures/flappy/" + name + ".png")) {
            return in != null ? ImageIO.read(in) : null;
        } catch (Exception e) {
            return null;
        }
    }

    private static BufferedImage loadUiIcon(String name) {
        try (InputStream in = FlappyBirdRenderer.class.getResourceAsStream("/assets/strenthphone/textures/ui/phone/" + name + ".png")) {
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

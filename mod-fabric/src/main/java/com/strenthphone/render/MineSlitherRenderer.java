package com.strenthphone.render;

import com.strenthphone.phone.MineSlitherState;

import javax.imageio.ImageIO;
import java.awt.AlphaComposite;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Composite;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.GradientPaint;
import java.awt.Graphics2D;
import java.awt.LinearGradientPaint;
import java.awt.RenderingHints;
import java.awt.geom.AffineTransform;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Path2D;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.io.InputStream;
import java.util.List;

public final class MineSlitherRenderer {
    private static final Color BG_DARK = new Color(0x10, 0x15, 0x22);
    private static final Color HEX_FILL = new Color(0x14, 0x1B, 0x2C);
    private static final Color HEX_STROKE = new Color(0x1F, 0x2A, 0x42);
    private static final Color GOLD = new Color(0xFF, 0xD6, 0x3A);
    private static final Color NEON_GREEN = new Color(0x38, 0xF2, 0x8A);
    private static final Color NEON_CYAN = new Color(0x28, 0xE8, 0xF5);
    private static final Color DANGER_RED = new Color(0xFF, 0x3B, 0x52);

    private static final Color[][] SKIN_PALETTES = {
            { new Color(0x18, 0xE6, 0xF0), new Color(0x10, 0xB8, 0xD8), new Color(0x70, 0xFF, 0xF6) },
            { new Color(0x2E, 0xE8, 0x7A), new Color(0x15, 0xAD, 0x52), new Color(0x9A, 0xFF, 0xBE) },
            { new Color(0xFF, 0x62, 0x2E), new Color(0xE0, 0x26, 0x36), new Color(0xFF, 0xC8, 0x4A) },
            { new Color(0xFF, 0x4A, 0x9E), new Color(0x4A, 0xD8, 0xFF), new Color(0xFF, 0xE8, 0x54) },
            { new Color(0xA6, 0x56, 0xFF), new Color(0x6C, 0x2E, 0xDC), new Color(0xDE, 0xA8, 0xFF) },
            { new Color(0xFF, 0xD2, 0x32), new Color(0xE8, 0x92, 0x16), new Color(0xFF, 0xF3, 0xA4) }
    };

    private static final Color[] ORB_COLORS = {
            new Color(0xFF, 0xD8, 0x4D),
            new Color(0xFF, 0x54, 0x9F),
            new Color(0x36, 0xE9, 0xFF),
            new Color(0x42, 0xFF, 0x9C),
            new Color(0xB8, 0x70, 0xFF),
            new Color(0xFF, 0x8A, 0x3D),
            new Color(0x64, 0xA8, 0xFF),
            new Color(0xB8, 0xFF, 0x45)
    };

    private static final float HEX_RADIUS = 44.0f;

    private final Font fontReg12;
    private final Font fontReg13;
    private final Font fontBold11;
    private final Font fontBold12;
    private final Font fontBold14;
    private final Font fontBold16;
    private final Font fontBold20;
    private final Font fontBold28;
    private final Font fontBold36;

    private final BufferedImage iconTrophyGold;
    private final BufferedImage iconTrophySmall;
    private final BufferedImage iconPlayWhite;
    private final BufferedImage iconReplayWhite;
    private final BufferedImage iconGlobeOnline;
    private final BufferedImage iconGlobeOffline;
    private final BufferedImage iconBoltGold;

    public MineSlitherRenderer(Font regularBase, Font boldBase) {
        this.fontReg12 = regularBase.deriveFont(12.0f);
        this.fontReg13 = regularBase.deriveFont(13.0f);
        this.fontBold11 = boldBase.deriveFont(11.5f);
        this.fontBold12 = boldBase.deriveFont(12.5f);
        this.fontBold14 = boldBase.deriveFont(14.0f);
        this.fontBold16 = boldBase.deriveFont(16.0f);
        this.fontBold20 = boldBase.deriveFont(20.0f);
        this.fontBold28 = boldBase.deriveFont(28.0f);
        this.fontBold36 = boldBase.deriveFont(36.0f);

        this.iconTrophyGold = tinted(loadUiIcon("trophy_fill"), 18, 18, GOLD);
        this.iconTrophySmall = tinted(loadUiIcon("trophy_fill"), 14, 14, GOLD);
        this.iconPlayWhite = tinted(loadUiIcon("play_fill"), 20, 20, Color.WHITE);
        this.iconReplayWhite = tinted(loadUiIcon("arrow_clockwise"), 20, 20, Color.WHITE);
        this.iconGlobeOnline = tinted(loadUiIcon("globe"), 15, 15, NEON_GREEN);
        this.iconGlobeOffline = tinted(loadUiIcon("globe"), 15, 15, new Color(0x90, 0xC4, 0xFF));
        this.iconBoltGold = tinted(loadUiIcon("bolt_fill"), 15, 15, GOLD);
    }

    public void renderLandscape(
            Graphics2D g,
            float lx,
            float ly,
            MineSlitherState state,
            float animTime,
            boolean draggingHomeBar
    ) {
        int w = MineSlitherState.LANDSCAPE_W;
        int h = MineSlitherState.LANDSCAPE_H;

        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);

        g.setColor(BG_DARK);
        g.fillRect(0, 0, w, h);

        AffineTransform baseTx = g.getTransform();
        if (state.shakeTimer > 0.0f) {
            float mag = (state.shakeTimer / 0.26f) * 8.0f;
            float sx = (float) Math.sin(state.shakeTimer * 96.0f) * mag;
            float sy = (float) Math.cos(state.shakeTimer * 78.0f) * mag * 0.7f;
            g.translate(sx, sy);
        }

        renderWorld(g, w, h, state, animTime);
        g.setTransform(baseTx);

        if (state.flashTimer > 0.0f) {
            int alpha = Math.min(200, Math.round((state.flashTimer / 0.28f) * 185.0f));
            g.setColor(new Color(255, 84, 96, alpha));
            g.fillRect(0, 0, w, h);
        }

        if (state.phase == MineSlitherState.Phase.TITLE) {
            renderTitleOverlay(g, w, h, lx, ly, state, animTime);
        } else if (state.phase == MineSlitherState.Phase.PLAYING) {
            renderPlayingHud(g, w, h, state, animTime);
        } else if (state.phase == MineSlitherState.Phase.GAME_OVER) {
            renderPlayingHud(g, w, h, state, animTime);
            renderGameOverOverlay(g, w, h, lx, ly, state);
        }

        drawLandscapeHomeBar(g, w, h, draggingHomeBar);
    }

    private void renderWorld(Graphics2D g, int w, int h, MineSlitherState state, float animTime) {
        float zoom = Math.max(0.55f, Math.min(1.15f, state.cameraZoom));
        float camX = state.cameraX;
        float camY = state.cameraY;

        AffineTransform saved = g.getTransform();
        g.translate(w * 0.5, h * 0.5);
        g.scale(zoom, zoom);
        g.translate(-camX, -camY);

        float halfW = (w * 0.5f) / zoom + 96.0f;
        float halfH = (h * 0.5f) / zoom + 96.0f;
        renderHexGrid(g, camX - halfW, camY - halfH, camX + halfW, camY + halfH);
        renderArenaBoundary(g, animTime);
        renderFoods(g, state.renderFoods, animTime);
        renderSnakes(g, state.renderSnakes, animTime);

        g.setTransform(saved);
    }

    private void renderHexGrid(Graphics2D g, float minX, float minY, float maxX, float maxY) {
        float dxStep = HEX_RADIUS * 1.5f;
        float dyStep = HEX_RADIUS * 1.7320508f;
        int colStart = (int) Math.floor(minX / dxStep) - 1;
        int colEnd = (int) Math.ceil(maxX / dxStep) + 1;
        int rowStart = (int) Math.floor(minY / dyStep) - 1;
        int rowEnd = (int) Math.ceil(maxY / dyStep) + 1;
        float innerR = HEX_RADIUS - 3.2f;
        float rBound = MineSlitherState.ARENA_RADIUS + 180.0f;
        float rBoundSq = rBound * rBound;

        Path2D.Float hex = new Path2D.Float();
        g.setStroke(new BasicStroke(2.0f));

        for (int col = colStart; col <= colEnd; col++) {
            float cx = col * dxStep;
            float yOff = (Math.floorMod(col, 2) == 1) ? dyStep * 0.5f : 0.0f;
            for (int row = rowStart; row <= rowEnd; row++) {
                float cy = row * dyStep + yOff;
                if (cx * cx + cy * cy > rBoundSq) {
                    continue;
                }
                hex.reset();
                for (int k = 0; k < 6; k++) {
                    double a = Math.PI / 3.0 * k;
                    float vx = cx + (float) Math.cos(a) * innerR;
                    float vy = cy + (float) Math.sin(a) * innerR;
                    if (k == 0) {
                        hex.moveTo(vx, vy);
                    } else {
                        hex.lineTo(vx, vy);
                    }
                }
                hex.closePath();
                g.setColor(HEX_FILL);
                g.fill(hex);
                g.setColor(HEX_STROKE);
                g.draw(hex);
            }
        }
    }

    private void renderArenaBoundary(Graphics2D g, float animTime) {
        float r = MineSlitherState.ARENA_RADIUS;
        float pulse = 0.72f + 0.28f * (float) Math.sin(animTime * 4.0f);

        float outerPad = 140.0f;
        g.setColor(new Color(0x3A, 0x0C, 0x18, 175));
        g.setStroke(new BasicStroke(outerPad * 2.0f));
        g.draw(new Ellipse2D.Float(-r - outerPad, -r - outerPad, (r + outerPad) * 2.0f, (r + outerPad) * 2.0f));

        g.setColor(new Color(255, 52, 74, Math.round(70 * pulse)));
        g.setStroke(new BasicStroke(30.0f));
        g.draw(new Ellipse2D.Float(-r, -r, r * 2.0f, r * 2.0f));

        g.setColor(new Color(255, 62, 86, Math.round(165 * pulse)));
        g.setStroke(new BasicStroke(12.0f));
        g.draw(new Ellipse2D.Float(-r, -r, r * 2.0f, r * 2.0f));

        g.setColor(new Color(255, 168, 178, 240));
        g.setStroke(new BasicStroke(3.5f));
        g.draw(new Ellipse2D.Float(-r, -r, r * 2.0f, r * 2.0f));
    }

    private void renderFoods(Graphics2D g, List<MineSlitherState.RenderFood> foods, float animTime) {
        for (int i = 0; i < foods.size(); i++) {
            MineSlitherState.RenderFood orb = foods.get(i);
            Color base = ORB_COLORS[Math.floorMod(orb.colorIndex, ORB_COLORS.length)];
            boolean loot = orb.value >= 4;
            float pulse = 1.0f + 0.14f * (float) Math.sin(animTime * (loot ? 6.2f : 4.2f) + orb.id * 1.17f);
            float r = (loot ? (6.8f + Math.min(5.0f, orb.value * 0.65f)) : (4.4f + orb.value * 1.25f)) * pulse;

            float glowR = r * (loot ? 2.55f : 2.15f);
            g.setColor(new Color(base.getRed(), base.getGreen(), base.getBlue(), loot ? 62 : 44));
            g.fill(new Ellipse2D.Float(orb.x - glowR, orb.y - glowR, glowR * 2.0f, glowR * 2.0f));

            float midGlow = r * 1.48f;
            g.setColor(new Color(base.getRed(), base.getGreen(), base.getBlue(), loot ? 115 : 85));
            g.fill(new Ellipse2D.Float(orb.x - midGlow, orb.y - midGlow, midGlow * 2.0f, midGlow * 2.0f));

            g.setColor(base);
            g.fill(new Ellipse2D.Float(orb.x - r, orb.y - r, r * 2.0f, r * 2.0f));

            float spec = r * 0.44f;
            g.setColor(new Color(255, 255, 255, loot ? 220 : 185));
            g.fill(new Ellipse2D.Float(orb.x - r * 0.42f, orb.y - r * 0.46f, spec, spec));
        }
    }

    private void renderSnakes(Graphics2D g, List<MineSlitherState.RenderSnake> snakes, float animTime) {
        for (int i = 0; i < snakes.size(); i++) {
            MineSlitherState.RenderSnake s = snakes.get(i);
            if (!s.isLocal) {
                renderSingleSnake(g, s, animTime);
            }
        }
        for (int i = 0; i < snakes.size(); i++) {
            MineSlitherState.RenderSnake s = snakes.get(i);
            if (s.isLocal) {
                renderSingleSnake(g, s, animTime);
            }
        }
    }

    private void renderSingleSnake(Graphics2D g, MineSlitherState.RenderSnake snake, float animTime) {
        int count = snake.pointCount;
        if (count <= 0 || snake.points.length < 2) {
            return;
        }
        Composite oldComp = g.getComposite();
        if (snake.invulnerable) {
            float alpha = 0.56f + 0.28f * (float) Math.sin(animTime * 16.0f);
            g.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, Math.max(0.25f, Math.min(1.0f, alpha))));
        }

        float baseR = Math.max(10.0f, snake.radius);
        int skin = Math.floorMod(snake.skin, SKIN_PALETTES.length);

        if (snake.boosting) {
            float glowPulse = 1.48f + 0.16f * (float) Math.sin(animTime * 14.0f);
            int step = count > 24 ? 2 : 1;
            for (int i = count - 1; i >= 0; i -= step) {
                float sx = snake.points[i * 2];
                float sy = snake.points[i * 2 + 1];
                float segR = segmentRadius(baseR, i, count) * glowPulse;
                Color gc = segmentColor(skin, i, animTime, true);
                g.setColor(new Color(gc.getRed(), gc.getGreen(), gc.getBlue(), 52));
                g.fill(new Ellipse2D.Float(sx - segR, sy - segR, segR * 2.0f, segR * 2.0f));
            }
        }

        for (int i = count - 1; i >= 0; i--) {
            float sx = snake.points[i * 2];
            float sy = snake.points[i * 2 + 1];
            float segR = segmentRadius(baseR, i, count);
            Color fill = segmentColor(skin, i, animTime, false);
            Color rim = darken(fill, 0.56f);

            g.setColor(new Color(4, 8, 16, 85));
            g.fill(new Ellipse2D.Float(sx - segR, sy - segR + 3.0f, segR * 2.0f, segR * 2.0f));

            g.setColor(rim);
            g.fill(new Ellipse2D.Float(sx - segR, sy - segR, segR * 2.0f, segR * 2.0f));

            float innerR = segR * 0.87f;
            g.setColor(fill);
            g.fill(new Ellipse2D.Float(sx - innerR, sy - innerR - segR * 0.04f, innerR * 2.0f, innerR * 2.0f));

            float specR = segR * 0.42f;
            g.setColor(new Color(255, 255, 255, snake.boosting ? 95 : 58));
            g.fill(new Ellipse2D.Float(sx - segR * 0.45f, sy - segR * 0.52f, specR * 1.15f, specR * 0.78f));
        }

        float hx = snake.points[0];
        float hy = snake.points[1];
        drawSnakeEyes(g, hx, hy, baseR, snake.angle);

        g.setComposite(oldComp);

        if (snake.name != null && !snake.name.isBlank()) {
            drawCenteredShadowText(
                    g,
                    snake.name,
                    snake.isLocal ? fontBold14 : fontBold12,
                    hx,
                    hy - baseR - 10.0f,
                    snake.isLocal ? Color.WHITE : new Color(216, 228, 245, 220)
            );
        }
    }

    private void drawSnakeEyes(Graphics2D g, float hx, float hy, float r, float angle) {
        float cos = (float) Math.cos(angle);
        float sin = (float) Math.sin(angle);
        float perpX = -sin;
        float perpY = cos;
        float eyeFwd = r * 0.34f;
        float eyeSep = r * 0.44f;
        float eyeR = Math.max(4.0f, r * 0.34f);
        float pupilR = eyeR * 0.54f;

        for (int side = -1; side <= 1; side += 2) {
            float ex = hx + cos * eyeFwd + perpX * side * eyeSep;
            float ey = hy + sin * eyeFwd + perpY * side * eyeSep;
            g.setColor(new Color(10, 18, 28, 170));
            g.fill(new Ellipse2D.Float(ex - eyeR - 1.0f, ey - eyeR - 1.0f, (eyeR + 1.0f) * 2.0f, (eyeR + 1.0f) * 2.0f));
            g.setColor(Color.WHITE);
            g.fill(new Ellipse2D.Float(ex - eyeR, ey - eyeR, eyeR * 2.0f, eyeR * 2.0f));

            float px = ex + cos * (eyeR * 0.28f);
            float py = ey + sin * (eyeR * 0.28f);
            g.setColor(new Color(14, 18, 28));
            g.fill(new Ellipse2D.Float(px - pupilR, py - pupilR, pupilR * 2.0f, pupilR * 2.0f));

            float glint = Math.max(1.5f, pupilR * 0.38f);
            g.setColor(new Color(255, 255, 255, 230));
            g.fill(new Ellipse2D.Float(px - pupilR * 0.45f, py - pupilR * 0.52f, glint, glint));
        }
    }

    private void renderTitleOverlay(
            Graphics2D g,
            int w,
            int h,
            float lx,
            float ly,
            MineSlitherState state,
            float animTime
    ) {
        g.setColor(new Color(8, 12, 22, 125));
        g.fillRect(0, 0, w, h);

        int cx = MineSlitherState.TITLE_CARD_X;
        int cy = MineSlitherState.TITLE_CARD_Y;
        int cw = MineSlitherState.TITLE_CARD_W;
        int ch = MineSlitherState.TITLE_CARD_H;

        g.setColor(new Color(0, 0, 0, 120));
        g.fill(new RoundRectangle2D.Float(cx + 4, cy + 10, cw, ch, 28, 28));
        g.setPaint(new GradientPaint(cx, cy, new Color(18, 26, 44, 232), cx, cy + ch, new Color(12, 18, 32, 240)));
        g.fill(new RoundRectangle2D.Float(cx, cy, cw, ch, 28, 28));
        g.setColor(new Color(62, 226, 212, 90));
        g.setStroke(new BasicStroke(2.0f));
        g.draw(new RoundRectangle2D.Float(cx, cy, cw, ch, 28, 28));

        float floatY = (float) Math.sin(animTime * 2.8f) * 3.0f;
        drawCenteredOutlinedText(g, "MINESLITHER", fontBold36, w * 0.5f, cy + 56.0f + floatY, NEON_CYAN, new Color(10, 26, 44), 3);

        if (state.bestLength > 0) {
            String bestText = state.playerUsername + "  \u00B7  Best Length: " + state.bestLength;
            g.setFont(fontBold12);
            FontMetrics fm = g.getFontMetrics();
            int pw = Math.min(cw - 36, fm.stringWidth(bestText) + 42);
            int px = (w - pw) / 2;
            int py = cy + 72;
            g.setColor(new Color(255, 255, 255, 18));
            g.fill(new RoundRectangle2D.Float(px, py, pw, 28, 14, 14));
            if (iconTrophySmall != null) {
                g.drawImage(iconTrophySmall, px + 11, py + 7, 14, 14, null);
            }
            g.setColor(GOLD);
            g.drawString(bestText, px + 31, py + 18);
        } else {
            drawCenteredText(g, "Grow huge, cut off rivals, dominate the arena", fontReg13, w * 0.5f, cy + 88, new Color(180, 198, 224));
        }

        drawMiniSnakePreview(g, w * 0.5f, cy + 148.0f, state.selectedSkin, animTime);

        String skinTitle = "SKIN: " + MineSlitherState.SKIN_NAMES[Math.floorMod(state.selectedSkin, MineSlitherState.SKIN_COUNT)].toUpperCase();
        drawCenteredText(g, skinTitle, fontBold11, w * 0.5f, cy + 190.0f, new Color(165, 190, 220));

        for (int i = 0; i < MineSlitherState.SKIN_COUNT; i++) {
            float sx = MineSlitherState.SWATCH_FIRST_CX + i * MineSlitherState.SWATCH_SPACING;
            float sy = MineSlitherState.SWATCH_CENTER_Y;
            float r = MineSlitherState.SWATCH_RADIUS;
            boolean selected = i == state.selectedSkin;
            boolean hover = (lx - sx) * (lx - sx) + (ly - sy) * (ly - sy) <= (r + 4) * (r + 4);
            float drawR = selected ? r + 2.0f : (hover ? r + 1.0f : r);

            if (selected) {
                g.setColor(new Color(255, 255, 255, 65));
                g.fill(new Ellipse2D.Float(sx - drawR - 4, sy - drawR - 4, (drawR + 4) * 2, (drawR + 4) * 2));
            }
            if (i == 3) {
                g.setPaint(new LinearGradientPaint(
                        sx - drawR, sy - drawR,
                        sx + drawR, sy + drawR,
                        new float[] { 0.0f, 0.28f, 0.54f, 0.78f, 1.0f },
                        new Color[] {
                                new Color(0xFF, 0x3D, 0x77),
                                new Color(0xFF, 0xD2, 0x32),
                                new Color(0x32, 0xF0, 0x8C),
                                new Color(0x28, 0xD8, 0xFF),
                                new Color(0xA8, 0x55, 0xFF)
                        }
                ));
            } else {
                g.setPaint(new GradientPaint(sx - drawR, sy - drawR, SKIN_PALETTES[i][0], sx + drawR, sy + drawR, SKIN_PALETTES[i][1]));
            }
            g.fill(new Ellipse2D.Float(sx - drawR, sy - drawR, drawR * 2, drawR * 2));

            g.setColor(new Color(255, 255, 255, 95));
            g.fill(new Ellipse2D.Float(sx - drawR * 0.48f, sy - drawR * 0.56f, drawR * 0.72f, drawR * 0.48f));

            g.setColor(selected ? Color.WHITE : new Color(255, 255, 255, hover ? 170 : 75));
            g.setStroke(new BasicStroke(selected ? 3.0f : 1.5f));
            g.draw(new Ellipse2D.Float(sx - drawR, sy - drawR, drawR * 2, drawR * 2));
        }

        int bx = MineSlitherState.TITLE_PLAY_X;
        int by = MineSlitherState.TITLE_PLAY_Y;
        int bw = MineSlitherState.TITLE_PLAY_W;
        int bh = MineSlitherState.TITLE_PLAY_H;
        boolean playHover = lx >= bx && lx <= bx + bw && ly >= by && ly <= by + bh;
        drawGlossyGreenButton(g, bx, by, bw, bh, "PLAY", iconPlayWhite, playHover, false);

        drawCenteredText(g, "Mouse to Steer  \u00B7  Hold Click or Space to Boost", fontReg12, w * 0.5f, cy + ch - 12, new Color(172, 192, 218, 215));
    }

    private void drawMiniSnakePreview(Graphics2D g, float centerX, float centerY, int skin, float animTime) {
        int segs = 18;
        float span = 186.0f;
        float startX = centerX - span * 0.5f;
        for (int i = segs - 1; i >= 0; i--) {
            float t = i / (float) (segs - 1);
            float sx = startX + (1.0f - t) * span;
            float sy = centerY + (float) Math.sin(animTime * 4.4f - i * 0.45f) * 11.0f;
            float segR = i == 0 ? 15.0f : (10.0f + 4.5f * (1.0f - t));
            Color col = segmentColor(skin, i, animTime, false);
            g.setColor(darken(col, 0.55f));
            g.fill(new Ellipse2D.Float(sx - segR, sy - segR, segR * 2.0f, segR * 2.0f));
            float ir = segR * 0.86f;
            g.setColor(col);
            g.fill(new Ellipse2D.Float(sx - ir, sy - ir, ir * 2.0f, ir * 2.0f));
            g.setColor(new Color(255, 255, 255, 72));
            g.fill(new Ellipse2D.Float(sx - segR * 0.44f, sy - segR * 0.50f, segR * 0.52f, segR * 0.34f));
        }
        float headX = startX + span;
        float headY = centerY + (float) Math.sin(animTime * 4.4f) * 11.0f;
        drawSnakeEyes(g, headX, headY, 15.0f, 0.0f);
    }

    private void renderPlayingHud(Graphics2D g, int w, int h, MineSlitherState state, float animTime) {
        int lbW = 190;
        int lbH = 144;
        int lbX = w - lbW - 16;
        int lbY = 14;
        g.setColor(new Color(10, 16, 28, 178));
        g.fill(new RoundRectangle2D.Float(lbX, lbY, lbW, lbH, 16, 16));
        g.setColor(new Color(255, 255, 255, 40));
        g.setStroke(new BasicStroke(1.2f));
        g.draw(new RoundRectangle2D.Float(lbX, lbY, lbW, lbH, 16, 16));
        if (iconTrophySmall != null) {
            g.drawImage(iconTrophySmall, lbX + 12, lbY + 10, 14, 14, null);
        }
        g.setFont(fontBold11);
        g.setColor(GOLD);
        g.drawString("LEADERBOARD", lbX + 32, lbY + 21);

        List<MineSlitherState.LeaderboardEntry> lb = state.leaderboard;
        for (int i = 0; i < Math.min(5, lb.size()); i++) {
            MineSlitherState.LeaderboardEntry entry = lb.get(i);
            int rowY = lbY + 42 + i * 21;
            if (entry.isLocal) {
                g.setColor(new Color(40, 232, 245, 38));
                g.fill(new RoundRectangle2D.Float(lbX + 6, rowY - 13, lbW - 12, 18, 8, 8));
            }
            g.setFont(entry.isLocal ? fontBold12 : fontReg12);
            g.setColor(entry.isLocal ? NEON_CYAN : new Color(224, 234, 248));
            String trimmed = entry.name.length() > 12 ? entry.name.substring(0, 12) : entry.name;
            g.drawString((i + 1) + ". " + trimmed, lbX + 12, rowY);
            drawRightText(g, String.valueOf(entry.length), entry.isLocal ? fontBold12 : fontReg12, lbX + lbW - 12, rowY, entry.isLocal ? GOLD : new Color(172, 192, 218));
        }

        int statX = 16;
        int statY = h - 78;
        int statW = 192;
        int statH = 56;
        g.setColor(new Color(10, 16, 28, 178));
        g.fill(new RoundRectangle2D.Float(statX, statY, statW, statH, 16, 16));
        g.setColor(new Color(255, 255, 255, 42));
        g.draw(new RoundRectangle2D.Float(statX, statY, statW, statH, 16, 16));
        g.setFont(fontBold16);
        g.setColor(Color.WHITE);
        g.drawString("Length: " + state.currentLength, statX + 14, statY + 25);
        g.setFont(fontReg12);
        g.setColor(new Color(176, 198, 224));
        g.drawString("Rank #" + Math.max(1, state.playerRank) + " of " + Math.max(1, state.totalSnakes), statX + 14, statY + 44);

        renderMinimap(g, w - 68, h - 72, 50, state, animTime);
    }

    private void renderMinimap(Graphics2D g, int cx, int cy, int r, MineSlitherState state, float animTime) {
        g.setColor(new Color(10, 16, 28, 192));
        g.fill(new Ellipse2D.Float(cx - r, cy - r, r * 2, r * 2));

        g.setColor(new Color(255, 255, 255, 22));
        g.setStroke(new BasicStroke(1.0f));
        g.draw(new Ellipse2D.Float(cx - r * 0.5f, cy - r * 0.5f, r, r));
        g.drawLine(cx - r + 6, cy, cx + r - 6, cy);
        g.drawLine(cx, cy - r + 6, cx, cy + r - 6);

        g.setColor(new Color(255, 72, 92, 170));
        g.setStroke(new BasicStroke(2.0f));
        g.draw(new Ellipse2D.Float(cx - r, cy - r, r * 2, r * 2));

        List<MineSlitherState.MinimapDot> dots = state.minimapDots;
        MineSlitherState.MinimapDot localDot = null;
        for (int i = 0; i < dots.size(); i++) {
            MineSlitherState.MinimapDot d = dots.get(i);
            if (d.isLocal) {
                localDot = d;
                continue;
            }
            float dx = Math.max(-0.96f, Math.min(0.96f, d.nx)) * (r - 5);
            float dy = Math.max(-0.96f, Math.min(0.96f, d.ny)) * (r - 5);
            g.setColor(new Color(160, 200, 238, 165));
            g.fill(new Ellipse2D.Float(cx + dx - 2.0f, cy + dy - 2.0f, 4.0f, 4.0f));
        }

        if (localDot != null) {
            float dx = Math.max(-0.96f, Math.min(0.96f, localDot.nx)) * (r - 5);
            float dy = Math.max(-0.96f, Math.min(0.96f, localDot.ny)) * (r - 5);
            float pulse = 5.0f + 1.6f * (float) Math.sin(animTime * 7.5f);
            g.setColor(new Color(56, 242, 138, 95));
            g.fill(new Ellipse2D.Float(cx + dx - pulse, cy + dy - pulse, pulse * 2.0f, pulse * 2.0f));
            g.setColor(Color.WHITE);
            g.fill(new Ellipse2D.Float(cx + dx - 3.2f, cy + dy - 3.2f, 6.4f, 6.4f));
        }
    }

    private void renderGameOverOverlay(
            Graphics2D g,
            int w,
            int h,
            float lx,
            float ly,
            MineSlitherState state
    ) {
        float enter = Math.min(1.0f, state.gameOverTimer / 0.25f);
        float ease = 1.0f - (1.0f - enter) * (1.0f - enter) * (1.0f - enter);

        g.setColor(new Color(6, 10, 18, Math.round(158 * ease)));
        g.fillRect(0, 0, w, h);

        int cx = MineSlitherState.GO_CARD_X;
        int cy = Math.round(MineSlitherState.GO_CARD_Y + (1.0f - ease) * 26.0f);
        int cw = MineSlitherState.GO_CARD_W;
        int ch = MineSlitherState.GO_CARD_H;

        g.setColor(new Color(0, 0, 0, 135));
        g.fill(new RoundRectangle2D.Float(cx + 4, cy + 10, cw, ch, 26, 26));
        g.setPaint(new GradientPaint(cx, cy, new Color(22, 26, 44, 242), cx, cy + ch, new Color(14, 18, 32, 248)));
        g.fill(new RoundRectangle2D.Float(cx, cy, cw, ch, 26, 26));
        g.setColor(new Color(255, 92, 112, 115));
        g.setStroke(new BasicStroke(2.0f));
        g.draw(new RoundRectangle2D.Float(cx, cy, cw, ch, 26, 26));

        drawCenteredOutlinedText(g, "GAME OVER", fontBold36, w * 0.5f, cy + 56.0f, DANGER_RED, new Color(36, 10, 18), 3);

        String killerLabel = "Killed by " + (state.killedBy == null || state.killedBy.isBlank() ? "Arena Wall" : state.killedBy);
        drawCenteredText(g, killerLabel, fontBold14, w * 0.5f, cy + 86.0f, new Color(214, 224, 240));

        int boxY = cy + 108;
        int boxW = 152;
        int boxH = 104;
        int leftBoxX = cx + 28;
        int rightBoxX = cx + cw - 28 - boxW;

        drawStatBox(g, leftBoxX, boxY, boxW, boxH, "FINAL LENGTH", String.valueOf(state.currentLength), NEON_CYAN, false);
        drawStatBox(g, rightBoxX, boxY, boxW, boxH, "BEST LENGTH", String.valueOf(state.bestLength), GOLD, state.newBest);

        if (state.newBest) {
            int badgeW = 92;
            int badgeH = 22;
            int badgeX = rightBoxX + (boxW - badgeW) / 2;
            int badgeY = boxY - 11;
            g.setColor(GOLD);
            g.fill(new RoundRectangle2D.Float(badgeX, badgeY, badgeW, badgeH, 11, 11));
            drawCenteredText(g, "NEW BEST!", fontBold11, badgeX + badgeW * 0.5f, badgeY + 15.0f, new Color(26, 20, 8));
        }

        boolean locked = state.isDeathInputLocked();
        int bx = MineSlitherState.GO_PLAY_X;
        int by = MineSlitherState.GO_PLAY_Y;
        int bw = MineSlitherState.GO_PLAY_W;
        int bh = MineSlitherState.GO_PLAY_H;
        boolean hover = !locked && lx >= bx && lx <= bx + bw && ly >= by && ly <= by + bh;

        drawGlossyGreenButton(g, bx, by, bw, bh, "PLAY AGAIN", iconReplayWhite, hover, locked);

        drawCenteredText(
                g,
                locked ? "Hold on..." : "Click Play Again or press Space",
                fontReg12,
                w * 0.5f,
                by + bh + 22,
                new Color(172, 192, 218, 215)
        );
    }

    private void drawStatBox(Graphics2D g, int x, int y, int w, int h, String label, String value, Color accent, boolean highlight) {
        g.setColor(new Color(255, 255, 255, highlight ? 22 : 14));
        g.fill(new RoundRectangle2D.Float(x, y, w, h, 18, 18));
        g.setColor(highlight ? new Color(255, 214, 58, 140) : new Color(255, 255, 255, 36));
        g.setStroke(new BasicStroke(1.5f));
        g.draw(new RoundRectangle2D.Float(x, y, w, h, 18, 18));

        if (highlight && iconTrophyGold != null) {
            g.drawImage(iconTrophyGold, x + 12, y + 14, 16, 16, null);
        }
        drawCenteredText(g, label, fontBold11, x + w * 0.5f + (highlight ? 6 : 0), y + 27, new Color(174, 192, 218));
        drawCenteredText(g, value, fontBold28, x + w * 0.5f, y + 74, accent);
    }

    private void drawGlossyGreenButton(
            Graphics2D g,
            int x,
            int y,
            int w,
            int h,
            String label,
            BufferedImage icon,
            boolean hover,
            boolean locked
    ) {
        g.setColor(new Color(14, 86, 44));
        g.fill(new RoundRectangle2D.Float(x, y + 4, w, h, h * 0.5f, h * 0.5f));

        Color topG = hover ? new Color(0x52, 0xF5, 0x8F) : new Color(0x36, 0xE2, 0x76);
        Color botG = hover ? new Color(0x1C, 0xBA, 0x5A) : new Color(0x14, 0x9C, 0x49);
        g.setPaint(new GradientPaint(x, y, topG, x, y + h, botG));
        g.fill(new RoundRectangle2D.Float(x, y, w, h, h * 0.5f, h * 0.5f));

        g.setColor(new Color(255, 255, 255, 86));
        g.fill(new RoundRectangle2D.Float(x + 14, y + 5, w - 28, h * 0.34f, 12, 12));

        g.setColor(new Color(255, 255, 255, 215));
        g.setStroke(new BasicStroke(2.0f));
        g.draw(new RoundRectangle2D.Float(x, y, w, h, h * 0.5f, h * 0.5f));

        g.setFont(fontBold20);
        FontMetrics fm = g.getFontMetrics();
        int iconW = icon != null ? 22 : 0;
        int totalW = iconW + (icon != null ? 10 : 0) + fm.stringWidth(label);
        int startX = x + (w - totalW) / 2;
        if (icon != null) {
            g.drawImage(icon, startX, y + (h - 20) / 2, 20, 20, null);
        }
        g.setColor(Color.WHITE);
        g.drawString(label, startX + iconW + (icon != null ? 10 : 0), y + (h + fm.getAscent() - fm.getDescent()) / 2);

        if (locked) {
            g.setColor(new Color(10, 16, 28, 115));
            g.fill(new RoundRectangle2D.Float(x, y, w, h, h * 0.5f, h * 0.5f));
        }
    }

    private static void drawLandscapeHomeBar(Graphics2D g, int w, int h, boolean dragging) {
        float barW = dragging ? 242.0f : 220.0f;
        float barH = 6.0f;
        g.setColor(new Color(255, 255, 255, dragging ? 255 : 220));
        g.fill(new RoundRectangle2D.Float((w - barW) * 0.5f, h - 16.0f, barW, barH, barH, barH));
    }

    private static float segmentRadius(float baseR, int idx, int total) {
        if (total <= 3) {
            return baseR;
        }
        if (idx == 0) {
            return baseR * 1.04f;
        }
        int tailStart = Math.max(2, total - 6);
        if (idx > tailStart) {
            float k = (idx - tailStart) / (float) Math.max(1, total - 1 - tailStart);
            return baseR * (1.0f - 0.34f * k);
        }
        return baseR;
    }

    private static Color segmentColor(int skin, int segIndex, float animTime, boolean forGlow) {
        if (skin == 3) {
            float hue = ((segIndex * 0.048f) - animTime * 0.22f) % 1.0f;
            if (hue < 0.0f) {
                hue += 1.0f;
            }
            return Color.getHSBColor(hue, forGlow ? 0.78f : 0.88f, 0.98f);
        }
        Color[] pal = SKIN_PALETTES[Math.floorMod(skin, SKIN_PALETTES.length)];
        if (forGlow) {
            return pal[2];
        }
        float wave = 0.5f + 0.5f * (float) Math.sin(segIndex * 0.75f);
        return lerpColor(pal[1], pal[0], wave);
    }

    private static Color lerpColor(Color a, Color b, float t) {
        float k = Math.max(0.0f, Math.min(1.0f, t));
        return new Color(
                Math.round(a.getRed() + (b.getRed() - a.getRed()) * k),
                Math.round(a.getGreen() + (b.getGreen() - a.getGreen()) * k),
                Math.round(a.getBlue() + (b.getBlue() - a.getBlue()) * k)
        );
    }

    private static Color darken(Color c, float factor) {
        return new Color(
                Math.max(0, Math.round(c.getRed() * factor)),
                Math.max(0, Math.round(c.getGreen() * factor)),
                Math.max(0, Math.round(c.getBlue() * factor))
        );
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
        g.setColor(new Color(4, 8, 16, 185));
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
        g.setColor(new Color(0, 0, 0, 125));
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

    private static BufferedImage loadUiIcon(String name) {
        try (InputStream in = MineSlitherRenderer.class.getResourceAsStream("/assets/strenthphone/textures/ui/phone/" + name + ".png")) {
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

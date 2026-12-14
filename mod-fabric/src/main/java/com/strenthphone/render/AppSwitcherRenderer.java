package com.strenthphone.render;

import com.strenthphone.phone.AppSwitcherState;
import com.strenthphone.ui.PhoneApp;
import net.minecraft.util.math.MathHelper;

import java.awt.AlphaComposite;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Composite;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.Shape;
import java.awt.geom.Ellipse2D;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.util.List;
import java.util.Map;

public final class AppSwitcherRenderer {
    public static final float CARD_W = 304.0f;
    public static final float CARD_H = 520.0f;

    public record CardBounds(int index, PhoneApp app, float x, float y, float w, float h, float alpha) {}

    private Font fontBold18;
    private Font fontBold20;
    private Font fontReg15;

    public AppSwitcherRenderer(Font regularBase, Font boldBase) {
        this.fontBold18 = boldBase.deriveFont(18.0f);
        this.fontBold20 = boldBase.deriveFont(20.0f);
        this.fontReg15 = regularBase.deriveFont(15.0f);
    }

    public static CardBounds computeCardBounds(int index, AppSwitcherState state) {
        List<PhoneApp> apps = state.recentApps;
        if (index < 0 || index >= apps.size()) {
            return null;
        }
        PhoneApp app = apps.get(index);
        float p = MathHelper.clamp(state.progress, 0.0f, 1.0f);
        float centerSlot = state.scrollOffset / AppSwitcherState.CARD_STEP;
        float rel = index - centerSlot;
        float dist = Math.abs(rel);
        float scale = MathHelper.clamp(1.0f - dist * 0.075f, 0.78f, 1.0f);
        float w = CARD_W * scale;
        float h = CARD_H * scale;
        float centerX = (PhoneScreenCanvas.WIDTH - w) * 0.5f;
        float x = centerX - rel * AppSwitcherState.CARD_STEP * (0.96f - Math.min(0.18f, dist * 0.05f));
        float baseY = (PhoneScreenCanvas.HEIGHT - h) * 0.5f + 22.0f + (1.0f - p) * 140.0f;
        float liftY = (index == state.draggingCardIndex) ? state.cardOffsetY : 0.0f;
        float y = baseY + liftY;
        float dragFade = (index == state.draggingCardIndex && liftY < 0.0f)
                ? MathHelper.clamp(1.0f + liftY / 340.0f, 0.0f, 1.0f)
                : 1.0f;
        float alpha = p * dragFade;
        return new CardBounds(index, app, x, y, w, h, alpha);
    }

    public static int hitTestCard(float mx, float my, AppSwitcherState state) {
        int n = state.recentApps.size();
        if (n == 0) {
            return -1;
        }
        float centerSlot = state.scrollOffset / AppSwitcherState.CARD_STEP;
        Integer[] order = new Integer[n];
        for (int i = 0; i < n; i++) {
            order[i] = i;
        }
        java.util.Arrays.sort(order, (a, b) -> Float.compare(Math.abs(a - centerSlot), Math.abs(b - centerSlot)));
        for (int idx : order) {
            CardBounds cb = computeCardBounds(idx, state);
            if (cb != null && mx >= cb.x() && mx <= cb.x() + cb.w() && my >= cb.y() - 44.0f && my <= cb.y() + cb.h()) {
                return idx;
            }
        }
        return -1;
    }

    public static boolean isCloseButtonHit(float mx, float my, CardBounds cb) {
        if (cb == null) {
            return false;
        }
        float cx = cb.x() + cb.w() - 20.0f;
        float cy = cb.y() + 20.0f;
        float dx = mx - cx;
        float dy = my - cy;
        return dx * dx + dy * dy <= 16.0f * 16.0f;
    }

    public void render(
            Graphics2D g,
            float mx,
            float my,
            AppSwitcherState state,
            Map<PhoneApp, BufferedImage> appIcons,
            Map<PhoneApp, Color> appBgColors,
            boolean draggingHomeBar
    ) {
        int w = PhoneScreenCanvas.WIDTH;
        int h = PhoneScreenCanvas.HEIGHT;
        float p = MathHelper.clamp(state.progress, 0.0f, 1.0f);
        if (p <= 0.01f) {
            return;
        }

        int scrimA = MathHelper.clamp(Math.round(p * 158.0f), 0, 210);
        g.setColor(new Color(8, 12, 22, scrimA));
        g.fillRect(0, 0, w, h);

        List<PhoneApp> apps = state.recentApps;
        if (apps.isEmpty()) {
            Composite oldComp = g.getComposite();
            g.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, p));
            g.setColor(new Color(28, 34, 48, 210));
            g.fill(new RoundRectangle2D.Float((w - 290) * 0.5f, (h - 90) * 0.5f, 290, 90, 26, 26));
            drawCenteredText(g, "No Open Apps", fontBold20, w * 0.5f, h * 0.5f - 2.0f, Color.WHITE);
            drawCenteredText(g, "Open an app to see it here", fontReg15, w * 0.5f, h * 0.5f + 26.0f, new Color(190, 198, 214));
            g.setComposite(oldComp);
        } else {
            float centerSlot = state.scrollOffset / AppSwitcherState.CARD_STEP;
            Integer[] order = new Integer[apps.size()];
            for (int i = 0; i < apps.size(); i++) {
                order[i] = i;
            }
            java.util.Arrays.sort(order, (a, b) -> Float.compare(Math.abs(b - centerSlot), Math.abs(a - centerSlot)));

            for (int idx : order) {
                CardBounds cb = computeCardBounds(idx, state);
                if (cb == null || cb.alpha() <= 0.01f || cb.x() + cb.w() < -30 || cb.x() > w + 30) {
                    continue;
                }
                drawCard(g, mx, my, cb, state, appIcons, appBgColors);
            }
        }

        boolean homeBarHover = draggingHomeBar || (mx >= 110 && mx <= w - 110 && my >= h - 52 && my <= h);
        float barW = homeBarHover ? 204.0f : 178.0f;
        float barH = draggingHomeBar ? 10.0f : 9.0f;
        int barA = MathHelper.clamp(Math.round((homeBarHover ? 255 : 210) * p), 0, 255);
        g.setColor(new Color(255, 255, 255, barA));
        g.fill(new RoundRectangle2D.Float((w - barW) * 0.5f, h - 28, barW, barH, barH, barH));
    }

    private void drawCard(
            Graphics2D g,
            float mx,
            float my,
            CardBounds cb,
            AppSwitcherState state,
            Map<PhoneApp, BufferedImage> appIcons,
            Map<PhoneApp, Color> appBgColors
    ) {
        Composite savedComp = g.getComposite();
        if (cb.alpha() < 0.995f) {
            g.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, cb.alpha()));
        }

        float x = cb.x();
        float y = cb.y();
        float cw = cb.w();
        float ch = cb.h();

        BufferedImage iconImg = appIcons.get(cb.app());
        if (iconImg != null) {
            g.drawImage(iconImg, Math.round(x + 4), Math.round(y - 42), 32, 32, null);
        }
        drawLeftText(g, cb.app().label(), fontBold18, x + 44.0f, y - 20.0f, Color.WHITE);

        g.setColor(new Color(0, 0, 0, 88));
        g.fill(new RoundRectangle2D.Float(x - 6, y + 6, cw + 12, ch + 12, 32, 32));

        Shape oldClip = g.getClip();
        RoundRectangle2D.Float cardClip = new RoundRectangle2D.Float(x, y, cw, ch, 28, 28);
        g.setClip(cardClip);

        BufferedImage snap = state.snapshots.get(cb.app());
        if (snap != null) {
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
            g.drawImage(snap, Math.round(x), Math.round(y), Math.round(cw), Math.round(ch), null);
        } else {
            Color bg = appBgColors.getOrDefault(cb.app(), new Color(0x16, 0x1C, 0x28));
            g.setColor(bg);
            g.fill(cardClip);
            if (iconImg != null) {
                int isz = Math.round(cw * 0.30f);
                g.drawImage(iconImg, Math.round(x + (cw - isz) * 0.5f), Math.round(y + (ch - isz) * 0.5f), isz, isz, null);
            }
        }
        g.setClip(oldClip);

        g.setColor(new Color(255, 255, 255, 70));
        g.setStroke(new BasicStroke(1.4f));
        g.draw(cardClip);

        boolean cardHover = mx >= x && mx <= x + cw && my >= y && my <= y + ch;
        if (cardHover && state.draggingCardIndex < 0) {
            float bx = x + cw - 20.0f;
            float by = y + 20.0f;
            boolean xHover = isCloseButtonHit(mx, my, cb);
            g.setColor(new Color(20, 24, 34, xHover ? 235 : 175));
            g.fill(new Ellipse2D.Float(bx - 13, by - 13, 26, 26));
            g.setColor(Color.WHITE);
            g.setStroke(new BasicStroke(2.2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            g.drawLine(Math.round(bx - 5), Math.round(by - 5), Math.round(bx + 5), Math.round(by + 5));
            g.drawLine(Math.round(bx + 5), Math.round(by - 5), Math.round(bx - 5), Math.round(by + 5));
        }

        g.setComposite(savedComp);
    }

    private static void drawCenteredText(Graphics2D g, String text, Font font, float cx, float baselineY, Color color) {
        g.setFont(font);
        FontMetrics fm = g.getFontMetrics();
        g.setColor(color);
        g.drawString(text, cx - fm.stringWidth(text) * 0.5f, baselineY);
    }

    private static void drawLeftText(Graphics2D g, String text, Font font, float x, float baselineY, Color color) {
        g.setFont(font);
        g.setColor(color);
        g.drawString(text, x, baselineY);
    }
}

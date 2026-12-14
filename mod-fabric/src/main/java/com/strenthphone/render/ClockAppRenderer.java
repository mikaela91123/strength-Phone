package com.strenthphone.render;

import com.strenthphone.phone.ClockAppState;
import net.minecraft.client.MinecraftClient;

import javax.imageio.ImageIO;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.Arc2D;
import java.awt.geom.Ellipse2D;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.io.InputStream;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;

public final class ClockAppRenderer {
    public static final int TAB_Y = 746;
    public static final int TAB_H = 74;
    public static final int TAB_X = 20;
    public static final int TAB_W = PhoneScreenCanvas.WIDTH - 40;

    public static final int SW_LEFT_CX = 94;
    public static final int SW_RIGHT_CX = PhoneScreenCanvas.WIDTH - 94;
    public static final int SW_BTN_CY = 414;
    public static final int TIMER_BTN_CY = 610;

    private static final Color IOS_ORANGE = new Color(0xFF, 0x9F, 0x0A);
    private static final Color IOS_GREEN = new Color(0x30, 0xD1, 0x58);
    private static final Color IOS_RED = new Color(0xFF, 0x45, 0x3A);
    private static final Color TEXT_MUTED = new Color(0x8E, 0x8E, 0x93);
    private static final Color DIVIDER = new Color(0x24, 0x24, 0x28);
    private static final Color CARD_DARK = new Color(0x16, 0x16, 0x1A);

    private static final DateTimeFormatter CITY_TIME = DateTimeFormatter.ofPattern("h:mm", Locale.ENGLISH);
    private static final DateTimeFormatter CITY_AMPM = DateTimeFormatter.ofPattern("a", Locale.ENGLISH);

    private final Font fontBold13;
    private final Font fontReg16;
    private final Font fontBold16;
    private final Font fontReg19;
    private final Font fontBold20;
    private final Font fontBold24;
    private final Font fontBold32;
    private final Font fontReg44;
    private final Font fontReg68;
    private final Font fontReg76;

    private final BufferedImage iconGlobeOrange;
    private final BufferedImage iconGlobeGrey;
    private final BufferedImage iconAlarmOrange;
    private final BufferedImage iconAlarmGrey;
    private final BufferedImage iconStopwatchOrange;
    private final BufferedImage iconStopwatchGrey;
    private final BufferedImage iconTimerOrange;
    private final BufferedImage iconTimerGrey;
    private final BufferedImage iconPlusOrange;
    private final BufferedImage iconMinusRed;

    public ClockAppRenderer(Font regularBase, Font boldBase) {
        this.fontBold13 = boldBase.deriveFont(13.0f);
        this.fontReg16 = regularBase.deriveFont(16.0f);
        this.fontBold16 = boldBase.deriveFont(16.0f);
        this.fontReg19 = regularBase.deriveFont(19.0f);
        this.fontBold20 = boldBase.deriveFont(20.0f);
        this.fontBold24 = boldBase.deriveFont(24.0f);
        this.fontBold32 = boldBase.deriveFont(32.0f);
        this.fontReg44 = regularBase.deriveFont(44.0f);
        this.fontReg68 = regularBase.deriveFont(68.0f);
        this.fontReg76 = regularBase.deriveFont(76.0f);

        BufferedImage rawGlobe = loadIcon("globe");
        BufferedImage rawAlarm = loadIcon("alarm_fill");
        BufferedImage rawSw = loadIcon("stopwatch_fill");
        BufferedImage rawTimer = loadIcon("timer");

        this.iconGlobeOrange = tinted(rawGlobe, 26, 26, IOS_ORANGE);
        this.iconGlobeGrey = tinted(rawGlobe, 26, 26, TEXT_MUTED);
        this.iconAlarmOrange = tinted(rawAlarm, 26, 26, IOS_ORANGE);
        this.iconAlarmGrey = tinted(rawAlarm, 26, 26, TEXT_MUTED);
        this.iconStopwatchOrange = tinted(rawSw, 26, 26, IOS_ORANGE);
        this.iconStopwatchGrey = tinted(rawSw, 26, 26, TEXT_MUTED);
        this.iconTimerOrange = tinted(rawTimer, 26, 26, IOS_ORANGE);
        this.iconTimerGrey = tinted(rawTimer, 26, 26, TEXT_MUTED);
        this.iconPlusOrange = tinted(loadIcon("plus"), 22, 22, IOS_ORANGE);
        this.iconMinusRed = tinted(loadIcon("minus_circle_fill"), 28, 28, IOS_RED);
    }

    public void render(
            Graphics2D g,
            float mx,
            float my,
            ClockAppState state,
            boolean draggingHomeBar,
            PhoneAppRenderer.StatusBarDrawer statusBarDrawer
    ) {
        int w = PhoneScreenCanvas.WIDTH;
        int h = PhoneScreenCanvas.HEIGHT;

        g.setColor(Color.BLACK);
        g.fillRect(0, 0, w, h);
        statusBarDrawer.draw(g, true, false);

        switch (state.activeTab) {
            case WORLD_CLOCK -> renderWorldClock(g, w);
            case ALARMS -> renderAlarms(g, mx, my, state, w);
            case STOPWATCH -> renderStopwatch(g, mx, my, state, w);
            case TIMER -> renderTimer(g, mx, my, state, w);
        }

        renderBottomTabBar(g, state);

        boolean homeBarHover = draggingHomeBar || (mx >= 110 && mx <= w - 110 && my >= h - 52 && my <= h);
        float barW = homeBarHover ? 204.0f : 178.0f;
        float barH = draggingHomeBar ? 10.0f : 9.0f;
        g.setColor(new Color(255, 255, 255, homeBarHover ? 255 : 196));
        g.fill(new RoundRectangle2D.Float((w - barW) * 0.5f, h - 26, barW, barH, barH, barH));
    }

    private void renderWorldClock(Graphics2D g, int w) {
        drawLeftText(g, "World Clock", fontBold32, 24, 114.0f, Color.WHITE);

        int y = 140;
        int rowH = 98;

        String mcTime = "12:00";
        String mcPeriod = "PM";
        String mcSub = "Singleplayer / Offline";
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.world != null) {
            long rawTicks = mc.world.getTimeOfDay();
            long dayNum = (rawTicks / 24000L) + 1L;
            long dayTicks = Math.floorMod(rawTicks, 24000L);
            int totalMin = (int) (((dayTicks + 6000L) % 24000L) * 1440L / 24000L);
            int hr24 = totalMin / 60;
            int min = totalMin % 60;
            mcPeriod = hr24 >= 12 ? "PM" : "AM";
            int hr12 = hr24 % 12;
            if (hr12 == 0) {
                hr12 = 12;
            }
            mcTime = String.format(Locale.ENGLISH, "%d:%02d", hr12, min);
            String phase = dayTicks < 12000L ? "Daytime" : (dayTicks < 13500L ? "Sunset" : (dayTicks < 22500L ? "Night" : "Sunrise"));
            mcSub = "Day " + dayNum + " · " + phase;
        }
        drawWorldClockRow(g, w, y, "Minecraft World", mcSub, mcTime, mcPeriod, true);
        y += rowH;

        ZoneId localZone = ZoneId.systemDefault();
        ZonedDateTime localNow = ZonedDateTime.now(localZone);
        drawWorldClockRow(g, w, y, "Local Time", "Today, +0HRS", localNow.format(CITY_TIME), localNow.format(CITY_AMPM), false);
        y += rowH;

        String[][] cities = new String[][] {
                {"Cairo", "Africa/Cairo"},
                {"London", "Europe/London"},
                {"New York", "America/New_York"},
                {"Tokyo", "Asia/Tokyo"}
        };
        for (String[] city : cities) {
            if (y + rowH > TAB_Y) {
                break;
            }
            ZonedDateTime zdt = ZonedDateTime.now(ZoneId.of(city[1]));
            int diffHrs = (zdt.getOffset().getTotalSeconds() - localNow.getOffset().getTotalSeconds()) / 3600;
            String sign = diffHrs >= 0 ? "+" : "";
            String dayRel = zdt.toLocalDate().equals(localNow.toLocalDate())
                    ? "Today"
                    : (zdt.toLocalDate().isAfter(localNow.toLocalDate()) ? "Tomorrow" : "Yesterday");
            String sub = dayRel + ", " + sign + diffHrs + "HRS";
            drawWorldClockRow(g, w, y, city[0], sub, zdt.format(CITY_TIME), zdt.format(CITY_AMPM), false);
            y += rowH;
        }
    }

    private void drawWorldClockRow(Graphics2D g, int w, int y, String city, String sub, String time, String period, boolean highlight) {
        if (highlight) {
            g.setColor(new Color(0x14, 0x16, 0x1D));
            g.fill(new RoundRectangle2D.Float(16, y + 6, w - 32, 86, 18, 18));
        }
        drawLeftText(g, sub, fontReg16, 28, y + 36.0f, highlight ? IOS_ORANGE : TEXT_MUTED);
        drawLeftText(g, city, fontBold24, 28, y + 68.0f, Color.WHITE);

        g.setFont(fontBold20);
        int perW = g.getFontMetrics().stringWidth(period);
        drawRightText(g, period, fontBold20, w - 26, y + 66.0f, TEXT_MUTED);
        drawRightText(g, time, fontReg44, w - 32 - perW, y + 66.0f, Color.WHITE);

        if (!highlight) {
            g.setColor(DIVIDER);
            g.fillRect(28, y + 97, w - 54, 1);
        }
    }

    private void renderAlarms(Graphics2D g, float mx, float my, ClockAppState state, int w) {
        String editLabel = state.alarmsEditMode ? "Done" : "Edit";
        drawLeftText(g, editLabel, fontBold20, 24, 86.0f, IOS_ORANGE);

        if (iconPlusOrange != null) {
            g.drawImage(iconPlusOrange, w - 48, 66, null);
        }

        drawLeftText(g, "Alarms", fontBold32, 24, 134.0f, Color.WHITE);

        int startY = 160;
        int rowH = 104;
        for (int i = 0; i < state.alarms.size(); i++) {
            int ry = startY + i * rowH;
            if (ry + rowH > TAB_Y) {
                break;
            }
            ClockAppState.AlarmItem item = state.alarms.get(i);
            int shift = state.alarmsEditMode ? 40 : 0;

            if (state.alarmsEditMode && iconMinusRed != null) {
                g.drawImage(iconMinusRed, 22, ry + 38, null);
            }

            Color mainCol = item.enabled ? Color.WHITE : TEXT_MUTED;
            drawLeftText(g, item.timeLabel, fontReg44, 24 + shift, ry + 56.0f, mainCol);
            g.setFont(fontReg44);
            int tw = g.getFontMetrics().stringWidth(item.timeLabel);
            drawLeftText(g, item.period, fontBold20, 30 + shift + tw, ry + 56.0f, mainCol);
            drawLeftText(g, item.title, fontReg16, 24 + shift, ry + 84.0f, item.enabled ? new Color(0xC8, 0xC8, 0xCE) : TEXT_MUTED);

            if (!state.alarmsEditMode) {
                int swX = w - 88;
                int swY = ry + 34;
                int swW = 62;
                int swH = 36;
                g.setColor(item.enabled ? IOS_GREEN : new Color(0x39, 0x39, 0x3D));
                g.fill(new RoundRectangle2D.Float(swX, swY, swW, swH, swH, swH));
                int thumbX = item.enabled ? (swX + swW - 32) : (swX + 4);
                g.setColor(Color.WHITE);
                g.fill(new Ellipse2D.Float(thumbX, swY + 4, 28, 28));
            }

            g.setColor(DIVIDER);
            g.fillRect(24, ry + rowH - 1, w - 48, 1);
        }
    }

    private void renderStopwatch(Graphics2D g, float mx, float my, ClockAppState state, int w) {
        long elapsed = state.stopwatchElapsedMillis();
        String timeStr = ClockAppState.formatStopwatch(elapsed);
        drawCenteredText(g, timeStr, fontReg76, w * 0.5f, 256.0f, Color.WHITE);

        boolean running = state.isStopwatchRunning();
        boolean canReset = !running && elapsed > 0L;

        String leftLabel = running ? "Lap" : "Reset";
        boolean leftEnabled = running || canReset;
        boolean leftHover = leftEnabled && distSq(mx, my, SW_LEFT_CX, SW_BTN_CY) <= 46 * 46;
        drawDoubleRingButton(
                g,
                SW_LEFT_CX,
                SW_BTN_CY,
                leftLabel,
                leftEnabled ? (leftHover ? new Color(0x46, 0x46, 0x4A) : new Color(0x33, 0x33, 0x37)) : new Color(0x1C, 0x1C, 0x1F),
                leftEnabled ? Color.WHITE : new Color(0x63, 0x63, 0x66)
        );

        String rightLabel = running ? "Stop" : "Start";
        boolean rightHover = distSq(mx, my, SW_RIGHT_CX, SW_BTN_CY) <= 46 * 46;
        Color rightFill = running
                ? (rightHover ? new Color(0x4B, 0x15, 0x15) : new Color(0x35, 0x0E, 0x0E))
                : (rightHover ? new Color(0x15, 0x48, 0x24) : new Color(0x0D, 0x33, 0x18));
        drawDoubleRingButton(g, SW_RIGHT_CX, SW_BTN_CY, rightLabel, rightFill, running ? IOS_RED : IOS_GREEN);

        g.setColor(DIVIDER);
        g.fillRect(24, 482, w - 48, 1);

        List<ClockAppState.LapEntry> laps = state.laps;
        long minLap = Long.MAX_VALUE;
        long maxLap = Long.MIN_VALUE;
        if (laps.size() >= 2) {
            for (ClockAppState.LapEntry lap : laps) {
                minLap = Math.min(minLap, lap.lapMillis());
                maxLap = Math.max(maxLap, lap.lapMillis());
            }
        }

        int ly = 496;
        int maxRows = Math.min(laps.size(), 4);
        for (int i = 0; i < maxRows; i++) {
            ClockAppState.LapEntry lap = laps.get(i);
            Color c = Color.WHITE;
            if (laps.size() >= 2) {
                if (lap.lapMillis() == minLap) {
                    c = IOS_GREEN;
                } else if (lap.lapMillis() == maxLap) {
                    c = IOS_RED;
                }
            }
            drawLeftText(g, "Lap " + lap.index(), fontReg19, 28, ly + 32.0f, c);
            drawRightText(g, ClockAppState.formatStopwatch(lap.lapMillis()), fontReg19, w - 28, ly + 32.0f, c);
            g.setColor(DIVIDER);
            g.fillRect(28, ly + 52, w - 56, 1);
            ly += 54;
        }
    }

    private void renderTimer(Graphics2D g, float mx, float my, ClockAppState state, int w) {
        drawLeftText(g, "Timers", fontBold32, 24, 114.0f, Color.WHITE);

        if (!state.isTimerActive()) {
            int colY = 258;
            int[] xs = new int[] {104, 256, 408};
            int[] vals = new int[] {state.timerHours, state.timerMinutes, state.timerSeconds};
            String[] units = new String[] {"hours", "min", "sec"};

            g.setColor(CARD_DARK);
            g.fill(new RoundRectangle2D.Float(24, 160, w - 48, 224, 24, 24));

            for (int i = 0; i < 3; i++) {
                int cx = xs[i];
                boolean upHover = mx >= cx - 44 && mx <= cx + 44 && my >= 176 && my <= 218;
                boolean dnHover = mx >= cx - 44 && mx <= cx + 44 && my >= 324 && my <= 366;

                g.setColor(upHover ? new Color(0x34, 0x34, 0x3B) : new Color(0x25, 0x25, 0x2B));
                g.fill(new RoundRectangle2D.Float(cx - 38, 178, 76, 36, 12, 12));
                drawCenteredText(g, "+", fontBold24, cx, 204.0f, IOS_ORANGE);

                String vStr = String.format(Locale.ENGLISH, "%02d", vals[i]);
                drawCenteredText(g, vStr, fontReg44, cx, colY + 26.0f, Color.WHITE);
                drawCenteredText(g, units[i], fontReg16, cx, colY + 52.0f, TEXT_MUTED);

                g.setColor(dnHover ? new Color(0x34, 0x34, 0x3B) : new Color(0x25, 0x25, 0x2B));
                g.fill(new RoundRectangle2D.Float(cx - 38, 328, 76, 36, 12, 12));
                drawCenteredText(g, "-", fontBold24, cx, 354.0f, IOS_ORANGE);
            }

            int[] presets = new int[] {1, 3, 5, 10, 15};
            int pillW = 82;
            int pillGap = 12;
            int startX = (w - (presets.length * pillW + (presets.length - 1) * pillGap)) / 2;
            int py = 420;
            for (int i = 0; i < presets.length; i++) {
                int px = startX + i * (pillW + pillGap);
                boolean selected = state.timerHours == 0 && state.timerMinutes == presets[i] && state.timerSeconds == 0;
                boolean hover = mx >= px && mx <= px + pillW && my >= py && my <= py + 44;
                g.setColor(selected ? new Color(0x45, 0x2C, 0x08) : (hover ? new Color(0x28, 0x28, 0x2F) : CARD_DARK));
                g.fill(new RoundRectangle2D.Float(px, py, pillW, 44, 22, 22));
                drawCenteredText(g, presets[i] + "m", fontBold16, px + pillW * 0.5f, py + 28.0f, selected ? IOS_ORANGE : Color.WHITE);
            }

            if (state.isTimerFinished()) {
                drawCenteredText(g, "Timer Complete!", fontBold20, w * 0.5f, 504.0f, IOS_ORANGE);
            }

            drawDoubleRingButton(g, SW_LEFT_CX, TIMER_BTN_CY, "Cancel", new Color(0x1C, 0x1C, 0x1F), new Color(0x63, 0x63, 0x66));
            boolean hasTime = (state.timerHours + state.timerMinutes + state.timerSeconds) > 0;
            boolean startHover = hasTime && distSq(mx, my, SW_RIGHT_CX, TIMER_BTN_CY) <= 46 * 46;
            drawDoubleRingButton(
                    g,
                    SW_RIGHT_CX,
                    TIMER_BTN_CY,
                    "Start",
                    hasTime ? (startHover ? new Color(0x15, 0x48, 0x24) : new Color(0x0D, 0x33, 0x18)) : new Color(0x1C, 0x1C, 0x1F),
                    hasTime ? IOS_GREEN : new Color(0x63, 0x63, 0x66)
            );
            return;
        }

        long rem = state.timerRemainingMillis();
        long total = Math.max(1L, state.timerTotalMillis());
        float frac = Math.max(0.0f, Math.min(1.0f, (float) rem / (float) total));

        int ringSize = 310;
        int ringX = (w - ringSize) / 2;
        int ringY = 178;
        g.setStroke(new BasicStroke(11.0f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.setColor(new Color(0x26, 0x26, 0x2A));
        g.draw(new Ellipse2D.Float(ringX, ringY, ringSize, ringSize));
        g.setColor(IOS_ORANGE);
        g.draw(new Arc2D.Float(ringX, ringY, ringSize, ringSize, 90.0f, -360.0f * frac, Arc2D.OPEN));

        drawCenteredText(g, ClockAppState.formatTimer(rem), fontReg68, w * 0.5f, ringY + ringSize * 0.5f + 22.0f, Color.WHITE);
        drawCenteredText(g, state.isTimerPaused() ? "Paused" : "Running", fontReg19, w * 0.5f, ringY + ringSize * 0.5f + 64.0f, TEXT_MUTED);

        boolean cancelHover = distSq(mx, my, SW_LEFT_CX, TIMER_BTN_CY) <= 46 * 46;
        drawDoubleRingButton(g, SW_LEFT_CX, TIMER_BTN_CY, "Cancel", cancelHover ? new Color(0x42, 0x42, 0x48) : new Color(0x2C, 0x2C, 0x30), Color.WHITE);

        boolean paused = state.isTimerPaused();
        boolean rightHover = distSq(mx, my, SW_RIGHT_CX, TIMER_BTN_CY) <= 46 * 46;
        Color rightFill = paused
                ? (rightHover ? new Color(0x15, 0x48, 0x24) : new Color(0x0D, 0x33, 0x18))
                : (rightHover ? new Color(0x4E, 0x32, 0x0A) : new Color(0x38, 0x24, 0x07));
        drawDoubleRingButton(g, SW_RIGHT_CX, TIMER_BTN_CY, paused ? "Resume" : "Pause", rightFill, paused ? IOS_GREEN : IOS_ORANGE);
    }

    private void drawDoubleRingButton(Graphics2D g, int cx, int cy, String label, Color fill, Color textColor) {
        int outerR = 45;
        int innerR = 40;
        g.setStroke(new BasicStroke(2.0f));
        g.setColor(fill);
        g.draw(new Ellipse2D.Float(cx - outerR, cy - outerR, outerR * 2, outerR * 2));
        g.fill(new Ellipse2D.Float(cx - innerR, cy - innerR, innerR * 2, innerR * 2));
        drawCenteredText(g, label, fontBold20, cx, cy + 7.0f, textColor);
    }

    private void renderBottomTabBar(Graphics2D g, ClockAppState state) {
        g.setColor(new Color(28, 28, 32, 236));
        g.fill(new RoundRectangle2D.Float(TAB_X, TAB_Y, TAB_W, TAB_H, TAB_H, TAB_H));
        g.setColor(new Color(255, 255, 255, 28));
        g.setStroke(new BasicStroke(1.2f));
        g.draw(new RoundRectangle2D.Float(TAB_X, TAB_Y, TAB_W, TAB_H, TAB_H, TAB_H));

        String[] names = new String[] {"World Clock", "Alarms", "Stopwatch", "Timers"};
        BufferedImage[] activeIcons = new BufferedImage[] {iconGlobeOrange, iconAlarmOrange, iconStopwatchOrange, iconTimerOrange};
        BufferedImage[] idleIcons = new BufferedImage[] {iconGlobeGrey, iconAlarmGrey, iconStopwatchGrey, iconTimerGrey};
        ClockAppState.Tab[] tabs = ClockAppState.Tab.values();

        float slotW = (TAB_W - 16.0f) / 4.0f;
        for (int i = 0; i < 4; i++) {
            boolean active = state.activeTab == tabs[i];
            float sx = TAB_X + 8.0f + i * slotW;
            float cx = sx + slotW * 0.5f;
            if (active) {
                g.setColor(new Color(255, 255, 255, 20));
                g.fill(new RoundRectangle2D.Float(sx + 2.0f, TAB_Y + 6.0f, slotW - 4.0f, TAB_H - 12.0f, TAB_H - 12.0f, TAB_H - 12.0f));
            }
            BufferedImage ic = active ? activeIcons[i] : idleIcons[i];
            if (ic != null) {
                g.drawImage(ic, Math.round(cx - 13), TAB_Y + 13, null);
            }
            drawCenteredText(g, names[i], fontBold13, cx, TAB_Y + 59.0f, active ? IOS_ORANGE : TEXT_MUTED);
        }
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

    private static void drawRightText(Graphics2D g, String text, Font font, float rightX, float baselineY, Color color) {
        g.setFont(font);
        FontMetrics fm = g.getFontMetrics();
        g.setColor(color);
        g.drawString(text, rightX - fm.stringWidth(text), baselineY);
    }

    private static float distSq(float x1, float y1, float x2, float y2) {
        float dx = x1 - x2;
        float dy = y1 - y2;
        return dx * dx + dy * dy;
    }

    private static BufferedImage loadIcon(String name) {
        try (InputStream is = ClockAppRenderer.class.getResourceAsStream("/assets/strenthphone/textures/ui/phone/" + name + ".png")) {
            if (is != null) {
                return ImageIO.read(is);
            }
        } catch (Exception ignored) {
        }
        return null;
    }

    private static BufferedImage tinted(BufferedImage src, int w, int h, Color tint) {
        if (src == null) {
            return null;
        }
        BufferedImage dst = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = dst.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
        g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.drawImage(src, 0, 0, w, h, null);
        g.setComposite(java.awt.AlphaComposite.SrcIn);
        g.setColor(tint);
        g.fillRect(0, 0, w, h);
        g.dispose();
        return dst;
    }
}

package com.strenthphone.phone;

import com.strenthphone.ui.PhoneApp;

import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

public final class AppSwitcherState {
    public static final float CARD_STEP = 252.0f;

    public boolean open = false;
    public float progress = 0.0f;
    public float target = 0.0f;
    public float velocity = 0.0f;

    public boolean draggingFromHome = false;
    public float dragTargetProgress = 0.0f;

    public float scrollOffset = 0.0f;
    public float targetScroll = 0.0f;

    public boolean draggingDeck = false;
    public boolean dragDecided = false;
    public boolean draggingCardUp = false;
    public int draggingCardIndex = -1;
    public float dragStartX = 0.0f;
    public float dragStartY = 0.0f;
    public float lastDragY = 0.0f;
    public float dragStartScroll = 0.0f;
    public boolean dragMoved = false;

    public float cardOffsetY = 0.0f;
    public float cardVelocityY = 0.0f;

    public final List<PhoneApp> recentApps = new ArrayList<>();
    public final Map<PhoneApp, BufferedImage> snapshots = new EnumMap<>(PhoneApp.class);
    public long lastSnapshotNanos = 0L;

    public void touchApp(PhoneApp app) {
        if (app == null) {
            return;
        }
        recentApps.remove(app);
        recentApps.add(0, app);
        if (recentApps.size() > 12) {
            PhoneApp removed = recentApps.remove(recentApps.size() - 1);
            snapshots.remove(removed);
        }
    }

    public void openNow() {
        if (recentApps.isEmpty()) {
            close();
            return;
        }
        this.open = true;
        this.target = 1.0f;
        this.draggingFromHome = false;
        this.draggingDeck = false;
        this.draggingCardUp = false;
        this.draggingCardIndex = -1;
        this.cardOffsetY = 0.0f;
        this.scrollOffset = 0.0f;
        this.targetScroll = 0.0f;
        this.velocity = Math.max(this.velocity, 1.4f);
    }

    public void close() {
        this.target = 0.0f;
        this.draggingFromHome = false;
        this.draggingDeck = false;
        this.draggingCardUp = false;
        this.draggingCardIndex = -1;
        this.cardOffsetY = 0.0f;
    }

    public void killAppAt(int index) {
        if (index < 0 || index >= recentApps.size()) {
            return;
        }
        PhoneApp removed = recentApps.remove(index);
        snapshots.remove(removed);
        float maxScroll = maxScroll();
        if (targetScroll > maxScroll) {
            targetScroll = maxScroll;
        }
        if (scrollOffset > maxScroll) {
            scrollOffset = maxScroll;
        }
        draggingCardIndex = -1;
        draggingCardUp = false;
        cardOffsetY = 0.0f;
        if (recentApps.isEmpty()) {
            close();
        }
    }

    public float maxScroll() {
        return Math.max(0.0f, (recentApps.size() - 1) * CARD_STEP);
    }

    public boolean update(float dt) {
        if (!open && target < 0.01f && !draggingFromHome) {
            return false;
        }
        boolean changed = false;

        if (draggingFromHome) {
            float diff = dragTargetProgress - progress;
            if (Math.abs(diff) > 0.001f) {
                progress += diff * Math.min(1.0f, dt * 18.0f);
                changed = true;
            }
            velocity = 0.0f;
        } else {
            boolean opening = target > 0.5f;
            float response = opening ? 0.36f : 0.30f;
            float dampingFraction = opening ? 0.88f : 0.92f;
            float omega = (float) (2.0 * Math.PI / response);
            float stiffness = omega * omega;
            float damping = 2.0f * dampingFraction * omega;

            int steps = dt > 0.018f ? 2 : 1;
            float subDt = dt / steps;
            for (int s = 0; s < steps; s++) {
                float accel = stiffness * (target - progress) - damping * velocity;
                velocity += accel * subDt;
                progress += velocity * subDt;
            }
            if (progress < 0.0f) {
                progress = 0.0f;
            } else if (progress > 1.0f) {
                progress = 1.0f;
            }
            if (Math.abs(target - progress) < 0.003f && Math.abs(velocity) < 0.008f) {
                progress = target;
                velocity = 0.0f;
                if (target < 0.5f) {
                    open = false;
                }
            } else {
                changed = true;
            }
        }

        if (!draggingDeck) {
            float sDiff = targetScroll - scrollOffset;
            if (Math.abs(sDiff) > 0.25f) {
                scrollOffset += sDiff * Math.min(1.0f, dt * 14.0f);
                changed = true;
            } else {
                scrollOffset = targetScroll;
            }
        }

        if (!draggingCardUp && Math.abs(cardOffsetY) > 0.4f) {
            cardOffsetY += (0.0f - cardOffsetY) * Math.min(1.0f, dt * 16.0f);
            changed = true;
        } else if (!draggingCardUp) {
            cardOffsetY = 0.0f;
        }

        return changed;
    }

    public int stateHash() {
        int h = 17;
        h = 31 * h + (open ? 1 : 0);
        h = 31 * h + Math.round(progress * 500.0f);
        h = 31 * h + Math.round(scrollOffset * 4.0f);
        h = 31 * h + draggingCardIndex;
        h = 31 * h + Math.round(cardOffsetY * 4.0f);
        h = 31 * h + recentApps.size();
        for (PhoneApp app : recentApps) {
            h = 31 * h + app.ordinal();
        }
        return h;
    }
}

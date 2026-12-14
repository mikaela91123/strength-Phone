package com.strenthphone.phone;

import net.minecraft.client.MinecraftClient;
import net.minecraft.sound.SoundEvents;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public final class ClockAppState {
    public enum Tab {
        WORLD_CLOCK,
        ALARMS,
        STOPWATCH,
        TIMER
    }

    public static final class AlarmItem {
        public final String timeLabel;
        public final String period;
        public final String title;
        public boolean enabled;

        public AlarmItem(String timeLabel, String period, String title, boolean enabled) {
            this.timeLabel = timeLabel;
            this.period = period;
            this.title = title;
            this.enabled = enabled;
        }
    }

    public record LapEntry(int index, long lapMillis) {}

    public Tab activeTab = Tab.STOPWATCH;
    public boolean alarmsEditMode = false;
    public final List<AlarmItem> alarms = new ArrayList<>();

    private boolean stopwatchRunning = false;
    private long stopwatchAccumNanos = 0L;
    private long stopwatchStartNanos = 0L;
    private long lastLapTotalMillis = 0L;
    public final List<LapEntry> laps = new ArrayList<>();

    public int timerHours = 0;
    public int timerMinutes = 5;
    public int timerSeconds = 0;
    private boolean timerActive = false;
    private boolean timerPaused = false;
    private long timerTotalMillis = 0L;
    private long timerRemainingMillis = 0L;
    private long timerEndEpochMillis = 0L;
    private boolean timerJustFinished = false;
    private int addedAlarmCounter = 1;

    public ClockAppState() {
        alarms.add(new AlarmItem("11:00", "PM", "Break Reminder", false));
    }

    public void tick(MinecraftClient client) {
        if (timerActive && !timerPaused) {
            long rem = timerEndEpochMillis - System.currentTimeMillis();
            if (rem <= 0L) {
                timerRemainingMillis = 0L;
                timerActive = false;
                timerPaused = false;
                timerJustFinished = true;
                if (client.player != null) {
                    client.player.playSound(SoundEvents.BLOCK_NOTE_BLOCK_BELL.value(), 1.0f, 1.25f);
                }
            } else {
                timerRemainingMillis = rem;
            }
        }
    }

    public boolean isStopwatchRunning() {
        return stopwatchRunning;
    }

    public long stopwatchElapsedMillis() {
        long nanos = stopwatchAccumNanos;
        if (stopwatchRunning) {
            nanos += System.nanoTime() - stopwatchStartNanos;
        }
        return Math.max(0L, nanos / 1_000_000L);
    }

    public void toggleStopwatch() {
        if (stopwatchRunning) {
            stopwatchAccumNanos += System.nanoTime() - stopwatchStartNanos;
            stopwatchRunning = false;
        } else {
            stopwatchStartNanos = System.nanoTime();
            stopwatchRunning = true;
        }
    }

    public void lapOrResetStopwatch() {
        if (stopwatchRunning) {
            long total = stopwatchElapsedMillis();
            long delta = Math.max(0L, total - lastLapTotalMillis);
            lastLapTotalMillis = total;
            laps.add(0, new LapEntry(laps.size() + 1, delta));
            if (laps.size() > 20) {
                laps.remove(laps.size() - 1);
            }
        } else {
            stopwatchAccumNanos = 0L;
            lastLapTotalMillis = 0L;
            laps.clear();
        }
    }

    public boolean isTimerActive() {
        return timerActive;
    }

    public boolean isTimerPaused() {
        return timerPaused;
    }

    public boolean isTimerFinished() {
        return timerJustFinished;
    }

    public long timerTotalMillis() {
        return timerTotalMillis;
    }

    public long timerRemainingMillis() {
        if (!timerActive) {
            return (timerHours * 3600L + timerMinutes * 60L + timerSeconds) * 1000L;
        }
        if (timerPaused) {
            return timerRemainingMillis;
        }
        return Math.max(0L, timerEndEpochMillis - System.currentTimeMillis());
    }

    public void startOrToggleTimer() {
        timerJustFinished = false;
        if (!timerActive) {
            long ms = (timerHours * 3600L + timerMinutes * 60L + timerSeconds) * 1000L;
            if (ms <= 0L) {
                return;
            }
            timerTotalMillis = ms;
            timerRemainingMillis = ms;
            timerEndEpochMillis = System.currentTimeMillis() + ms;
            timerActive = true;
            timerPaused = false;
        } else if (timerPaused) {
            timerEndEpochMillis = System.currentTimeMillis() + timerRemainingMillis;
            timerPaused = false;
        } else {
            timerRemainingMillis = Math.max(0L, timerEndEpochMillis - System.currentTimeMillis());
            timerPaused = true;
        }
    }

    public void cancelTimer() {
        timerActive = false;
        timerPaused = false;
        timerRemainingMillis = 0L;
        timerJustFinished = false;
    }

    public void setTimerPresetMinutes(int minutes) {
        if (!timerActive) {
            timerHours = minutes / 60;
            timerMinutes = minutes % 60;
            timerSeconds = 0;
            timerJustFinished = false;
        }
    }

    public void adjustTimer(int dHours, int dMins, int dSecs) {
        if (timerActive) {
            return;
        }
        timerHours = Math.floorMod(timerHours + dHours, 24);
        timerMinutes = Math.floorMod(timerMinutes + dMins, 60);
        timerSeconds = Math.floorMod(timerSeconds + dSecs, 60);
        timerJustFinished = false;
    }

    public void addQuickAlarm() {
        int hour = 7 + (addedAlarmCounter % 11);
        String period = addedAlarmCounter % 2 == 0 ? "PM" : "AM";
        String label = String.format(Locale.ENGLISH, "%02d:00", hour);
        alarms.add(new AlarmItem(label, period, "Alarm " + (alarms.size() + 1), true));
        addedAlarmCounter++;
    }

    public static String formatStopwatch(long ms) {
        long mins = (ms / 60000L) % 100L;
        long secs = (ms / 1000L) % 60L;
        long centis = (ms / 10L) % 100L;
        return String.format(Locale.ENGLISH, "%02d:%02d.%02d", mins, secs, centis);
    }

    public static String formatTimer(long ms) {
        long totalSec = (ms + 999L) / 1000L;
        long hrs = totalSec / 3600L;
        long mins = (totalSec % 3600L) / 60L;
        long secs = totalSec % 60L;
        if (hrs > 0L) {
            return String.format(Locale.ENGLISH, "%d:%02d:%02d", hrs, mins, secs);
        }
        return String.format(Locale.ENGLISH, "%02d:%02d", mins, secs);
    }

    public boolean needsFastTick() {
        if (activeTab == Tab.STOPWATCH && stopwatchRunning) {
            return true;
        }
        return activeTab == Tab.TIMER && timerActive && !timerPaused;
    }

    public int stateHash() {
        int h = 17;
        h = 31 * h + activeTab.ordinal();
        h = 31 * h + (alarmsEditMode ? 1 : 0);
        h = 31 * h + alarms.size();
        for (AlarmItem a : alarms) {
            h = 31 * h + (a.enabled ? 1 : 0);
        }
        h = 31 * h + (stopwatchRunning ? 1 : 0);
        h = 31 * h + laps.size();
        h = 31 * h + (int) (stopwatchElapsedMillis() / 33L);
        h = 31 * h + timerHours * 3600 + timerMinutes * 60 + timerSeconds;
        h = 31 * h + (timerActive ? 1 : 0);
        h = 31 * h + (timerPaused ? 1 : 0);
        h = 31 * h + (timerJustFinished ? 1 : 0);
        h = 31 * h + (int) (timerRemainingMillis() / 100L);
        if (activeTab == Tab.WORLD_CLOCK) {
            h = 31 * h + (int) (System.currentTimeMillis() / 5000L);
            MinecraftClient mc = MinecraftClient.getInstance();
            if (mc.world != null) {
                h = 31 * h + (int) (mc.world.getTimeOfDay() / 40L);
            }
        }
        return h;
    }
}

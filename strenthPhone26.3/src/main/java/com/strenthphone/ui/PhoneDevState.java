package com.strenthphone.ui;

import java.util.Locale;

public final class PhoneDevState {
    public static boolean panelOpen = false;
    public static boolean customActive = false;

    public static float yaw = 18.0f;
    public static float pitch = -11.0f;
    public static float roll = -2.2f;
    public static float posX = -0.44f;
    public static float posY = -0.145f;
    public static float posZ = -0.82f;
    public static float scale = 1.48f;
    public static float armX = 0.09f;
    public static float armY = -0.18f;
    public static float armZ = 0.03f;

    public static void syncDefaults(boolean phoneRight) {
        if (!customActive) {
            float s = phoneRight ? 1.0f : -1.0f;
            yaw = -18.0f * s;
            pitch = -11.0f;
            roll = 2.2f * s;
            posX = 0.44f * s;
            posY = -0.145f;
            posZ = -0.82f;
            scale = 1.48f;
            armX = 0.09f;
            armY = -0.18f;
            armZ = 0.03f;
        }
    }

    public static void reset(boolean phoneRight) {
        customActive = false;
        syncDefaults(phoneRight);
    }

    public static String formatReport() {
        return String.format(
                Locale.US,
                "yaw=%.2ff, pitch=%.2ff, roll=%.2ff, posX=%.3ff, posY=%.3ff, posZ=%.3ff, scale=%.3ff, armX=%.3ff, armY=%.3ff, armZ=%.3ff",
                yaw, pitch, roll, posX, posY, posZ, scale, armX, armY, armZ
        );
    }
}

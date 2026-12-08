package id.dnshaven.app;

import android.graphics.Color;

/** Theme palette. "pagi" = light morning theme, "malam" = dark night theme.
 *  Values are swapped by apply(); every view reads colors from here at
 *  build time and the activity recreates itself on theme change. */
public final class Ui {
    public static int BG, CARD, NAVY, NAVY2, BLUE, SKY, INK, MUTED, LINE, FIELD;
    public static int GREEN = Color.rgb(34, 197, 94);
    public static int RED = Color.rgb(239, 68, 68);
    public static boolean dark;

    public static void apply(String theme) {
        dark = "malam".equals(theme);
        if (dark) {
            BG = Color.rgb(8, 15, 30);
            CARD = Color.rgb(17, 28, 48);
            NAVY = Color.rgb(13, 32, 64);
            NAVY2 = Color.rgb(21, 52, 102);
            BLUE = Color.rgb(59, 130, 246);
            SKY = Color.rgb(56, 165, 255);
            INK = Color.rgb(226, 236, 248);
            MUTED = Color.rgb(148, 168, 196);
            LINE = Color.rgb(38, 56, 86);
            FIELD = Color.rgb(13, 24, 44);
        } else {
            BG = Color.rgb(238, 242, 247);
            CARD = Color.WHITE;
            NAVY = Color.rgb(10, 25, 49);
            NAVY2 = Color.rgb(16, 42, 82);
            BLUE = Color.rgb(37, 99, 235);
            SKY = Color.rgb(56, 150, 255);
            INK = Color.rgb(17, 24, 39);
            MUTED = Color.rgb(100, 116, 139);
            LINE = Color.rgb(226, 232, 240);
            FIELD = Color.rgb(241, 245, 249);
        }
    }
    private Ui() {}
}

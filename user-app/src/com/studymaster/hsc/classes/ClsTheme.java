package com.studymaster.hsc.classes;

import android.content.Context;

import com.studymaster.hsc.data.StorageManager;

/** Palette mapped from Study Master ThemeManager tokens (indigo hero, amber accent). */
public class ClsTheme {
    public static final int BLUE = 0xFF4F46E5;
    public static final int BLUE2 = 0xFF5E4FDD;
    public static final int BLUE_DARK = 0xFF3D39AC;
    public static final int RED = 0xFFE11D48;
    public static final int GREEN = 0xFF159947;
    public static final int AMBER = 0xFFF59E0B;

    public final boolean dark;
    public final int bg, card, cardAlt, text, sub, border, track, chipBg, header;

    private ClsTheme(boolean dark) {
        this.dark = dark;
        if (dark) {
            bg = 0xFF191C42; card = 0xFF21264C; cardAlt = 0xFF262C55;
            text = 0xFFF4F5FF; sub = 0xFFA9B0D3; border = 0xFF2F3560;
            track = 0xFF2A3060; chipBg = 0xFF21264C; header = 0xFF141736;
        } else {
            bg = 0xFFF5F6FB; card = 0xFFFFFFFF; cardAlt = 0xFFEDEFF6;
            text = 0xFF14213D; sub = 0xFF5D6B8C; border = 0xFFE4E7F1;
            track = 0xFFE7E9F2; chipBg = 0xFFFFFFFF; header = 0xFFFFFFFF;
        }
    }

    public static ClsTheme get(Context c) {
        String mode = "dark";
        try { mode = new StorageManager(c).getTheme(); } catch (Exception ignored) {}
        return new ClsTheme(!"light".equals(mode));
    }

    public static final int[] SUBJECT_COLORS = {
            0xFF4F46E5, 0xFF7C3AED, 0xFF159947, 0xFFF59E0B, 0xFFE11D48, 0xFF2563EB, 0xFF0891B2
    };
    public static final String[] SUBJECT_COLOR_NAMES = {
            "Indigo", "Violet", "Green", "Amber", "Rose", "Blue", "Cyan"
    };
}

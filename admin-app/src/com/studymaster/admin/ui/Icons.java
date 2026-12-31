package com.studymaster.admin.ui;

import android.content.Context;
import android.graphics.Typeface;
import android.util.TypedValue;
import android.view.Gravity;
import android.widget.TextView;
import java.util.HashMap;
import java.util.Map;

public final class Icons {
    private static Typeface solidTf, regularTf, brandsTf;
    private static final Map<String, String> SOLID = new HashMap<>();
    private static final Map<String, String> REGULAR = new HashMap<>();
    private static final Map<String, String> BRANDS = new HashMap<>();

    static {
        SOLID.put("arrow-left", "\uf060");
        SOLID.put("arrow-right", "\u2192");
        SOLID.put("arrow-right-from-bracket", "\uf08b");
        SOLID.put("arrows-rotate", "\uf021");
        SOLID.put("atom", "\u269b");
        SOLID.put("ban", "\uf05e");
        SOLID.put("bell", "\uf0a2");
        SOLID.put("bolt", "\u26a1");
        SOLID.put("book", "\uf02d");
        SOLID.put("book-bookmark", "\ue0bb");
        SOLID.put("book-open", "\uf518");
        SOLID.put("brain", "\uf5dc");
        SOLID.put("bullseye", "\uf140");
        SOLID.put("calendar-check", "\uf274");
        SOLID.put("calendar-day", "\uf783");
        SOLID.put("camera", "\uf030");
        SOLID.put("chart-column", "\ue0e3");
        SOLID.put("chart-line", "\uf201");
        SOLID.put("chart-pie", "\uf200");
        SOLID.put("check", "\u2713");
        SOLID.put("check-double", "\uf560");
        SOLID.put("chevron-down", "\uf078");
        SOLID.put("chevron-right", "\u232a");
        SOLID.put("circle-check", "\uf058");
        SOLID.put("circle-exclamation", "\uf06a");
        SOLID.put("circle-info", "\uf05a");
        SOLID.put("clock", "\uf017");
        SOLID.put("clock-rotate-left", "\uf1da");
        SOLID.put("cloud-arrow-up", "\uf0ee");
        SOLID.put("code", "\uf121");
        SOLID.put("coins", "\uf51e");
        SOLID.put("copy", "\uf0c5");
        SOLID.put("crosshairs", "\uf05b");
        SOLID.put("crown", "\uf521");
        SOLID.put("database", "\uf1c0");
        SOLID.put("dna", "\uf471");
        SOLID.put("door-open", "\uf52b");
        SOLID.put("download", "\uf019");
        SOLID.put("feather", "\uf52d");
        SOLID.put("file-code", "\uf1c9");
        SOLID.put("fire", "\uf06d");
        SOLID.put("fire-flame-curved", "\uf7e4");
        SOLID.put("flag-checkered", "\uf11e");
        SOLID.put("flask", "\uf0c3");
        SOLID.put("gauge-high", "\uf3fd");
        SOLID.put("globe", "\uf0ac");
        SOLID.put("telegram", "\uf2c7");
        SOLID.put("phone", "\uf095");
        SOLID.put("graduation-cap", "\uf19d");
        SOLID.put("hourglass-half", "\uf252");
        SOLID.put("image", "\uf03e");
        SOLID.put("infinity", "\u221e");
        SOLID.put("key", "\uf084");
        SOLID.put("layer-group", "\uf5fd");
        SOLID.put("leaf", "\uf06c");
        SOLID.put("magnifying-glass", "\uf002");
        SOLID.put("medal", "\uf5a2");
        SOLID.put("microchip", "\uf2db");
        SOLID.put("moon", "\uf186");
        SOLID.put("mug-hot", "\u2615");
        SOLID.put("mug-saucer", "\uf0f4");
        SOLID.put("pause", "\u23f8");
        SOLID.put("pen-nib", "\u2711");
        SOLID.put("pen-to-square", "\uf044");
        SOLID.put("pencil", "\uf303");
        SOLID.put("play", "\u25b6");
        SOLID.put("plus", "+");
        SOLID.put("right-to-bracket", "\uf2f6");
        SOLID.put("rotate", "\uf2f1");
        SOLID.put("rotate-left", "\uf2ea");
        SOLID.put("seedling", "\uf4d8");
        SOLID.put("shield-halved", "\uf3ed");
        SOLID.put("grid", "\uf00a");
        SOLID.put("users", "\uf0c0");
        SOLID.put("megaphone", "\uf0a1");
        SOLID.put("wrench", "\uf0ad");
        SOLID.put("tag", "\uf02b");
        SOLID.put("eye", "\uf06e");
        SOLID.put("headset", "\uf590");
        SOLID.put("tower-broadcast", "\uf519");
        SOLID.put("wifi", "\uf1eb");
        SOLID.put("eraser", "\uf12d");
        SOLID.put("envelope", "\uf0e0");
        SOLID.put("user-xmark", "\uf235");
        SOLID.put("paper-plane", "\uf1d8");
        SOLID.put("comment", "\uf075");
        SOLID.put("link", "\uf0c1");
        SOLID.put("shoe-prints", "\uf54b");
        SOLID.put("sliders", "\uf1de");
        SOLID.put("spinner", "\uf110");
        SOLID.put("square-root-variable", "\uf698");
        SOLID.put("stopwatch", "\uf2f2");
        SOLID.put("sun", "\uf185");
        SOLID.put("trash", "\uf1f8");
        SOLID.put("trash-can", "\uf014");
        SOLID.put("triangle-exclamation", "\u26a0");
        SOLID.put("trophy", "\uf091");
        SOLID.put("upload", "\uf093");
        SOLID.put("user", "\uf007");
        SOLID.put("user-astronaut", "\uf4fb");
        SOLID.put("user-check", "\uf4fc");
        SOLID.put("user-pen", "\uf4ff");
        SOLID.put("user-shield", "\uf505");
        SOLID.put("user-tie", "\uf508");
        SOLID.put("vial", "\uf492");
        SOLID.put("xmark", "\u00d7");
        SOLID.put("gear", "\uf013");
        SOLID.put("rotate-right", "\uf2f9");
        SOLID.put("briefcase", "\uf0b1");
        SOLID.put("child", "\uf1ae");
        SOLID.put("compass", "\uf14e");
        SOLID.put("compass-drafting", "\uf568");
        SOLID.put("cross", "\uf654");
        SOLID.put("dharmachakra", "\uf655");
        SOLID.put("heart-pulse", "\uf21e");
        SOLID.put("house", "\uf015");
        SOLID.put("house-chimney", "\ue3af");
        SOLID.put("mosque", "\uf678");
        SOLID.put("music", "\uf001");
        SOLID.put("om", "\uf679");
        SOLID.put("palette", "\uf53f");
        SOLID.put("people-group", "\ue533");
        SOLID.put("scroll", "\uf70e");
        SOLID.put("utensils", "\uf2e7");
        SOLID.put("wheat-awn", "\ue2cd");
        SOLID.put("floppy-disk", "\uf0c7");
        SOLID.put("check-circle", SOLID.get("circle-check"));
        SOLID.put("user-circle", SOLID.get("user"));
        REGULAR.put("calendar-check", "\uf274");
        REGULAR.put("circle-check", "\uf058");
        REGULAR.put("clipboard", "\uf328");
        REGULAR.put("clock", "\uf017");
        REGULAR.put("user", "\uf007");
        BRANDS.put("facebook-f", "\uf39e");
        BRANDS.put("telegram", "\uf3fe");
        BRANDS.put("whatsapp", "\uf232");
        BRANDS.put("google-drive", "\uf3aa");
        BRANDS.put("instagram", "\uf16d");
        BRANDS.put("tiktok", "\ue07b");
        BRANDS.put("youtube", "\uf167");
    }

    public static synchronized void init(Context ctx) {
        if (solidTf == null) {
            solidTf = Typeface.createFromAsset(ctx.getAssets(), "fonts/fa-solid-900.ttf");
            regularTf = Typeface.createFromAsset(ctx.getAssets(), "fonts/fa-regular-400.ttf");
            brandsTf = Typeface.createFromAsset(ctx.getAssets(), "fonts/fa-brands-400.ttf");
        }
    }

    public static Typeface solid(Context ctx) { init(ctx); return solidTf; }
    public static Typeface regular(Context ctx) { init(ctx); return regularTf; }
    public static Typeface brands(Context ctx) { init(ctx); return brandsTf; }

    public static String s(String name) { String v = SOLID.get(name); return v != null ? v : "\uf518"; }
    public static String r(String name) { String v = REGULAR.get(name); return v != null ? v : s(name); }
    public static String b(String name) { String v = BRANDS.get(name); return v != null ? v : s(name); }

    public static TextView view(Context ctx, String name, float sp, int color) {
        return make(ctx, solid(ctx), s(name), sp, color);
    }
    public static TextView reg(Context ctx, String name, float sp, int color) {
        return make(ctx, regular(ctx), r(name), sp, color);
    }
    public static TextView brand(Context ctx, String name, float sp, int color) {
        return make(ctx, brands(ctx), b(name), sp, color);
    }
    public static TextView make(Context ctx, Typeface tf, String glyph, float sp, int color) {
        TextView tv = new TextView(ctx);
        tv.setTypeface(tf);
        tv.setText(glyph);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
        tv.setTextColor(color);
        tv.setIncludeFontPadding(false);
        tv.setGravity(Gravity.CENTER);
        return tv;
    }
}

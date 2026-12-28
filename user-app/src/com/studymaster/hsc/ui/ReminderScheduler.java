package com.studymaster.hsc.ui;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;

import com.studymaster.hsc.ReminderReceiver;
import com.studymaster.hsc.data.StorageManager;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;

/**
 * Multiple daily reminders per type (study / streak), stored as a JSON list
 * in prefs. If the user has not started studying, ReminderReceiver chains
 * repeat alarms every 15 minutes (up to MAX_REPEATS) with rotating messages.
 */
public final class ReminderScheduler {
    public static final String TYPE_STUDY = "study";
    public static final String TYPE_STREAK = "streak";
    public static final int MAX_REPEATS = 4;
    public static final long REPEAT_MS = 15 * 60 * 1000L;
    private static final int MAX_SLOTS = 16;

    public static class Item {
        public int h, m;
        public boolean on;
        public Item(int h, int m, boolean on) { this.h = h; this.m = m; this.on = on; }
    }

    private ReminderScheduler() {}

    private static String keyItems(String type) { return "rem_items_" + type; }

    public static List<Item> loadItems(StorageManager sm, String type) {
        List<Item> out = new ArrayList<>();
        String raw = sm.getPrefString(keyItems(type), null);
        if (raw != null) {
            try {
                JSONArray arr = new JSONArray(raw);
                for (int i = 0; i < arr.length(); i++) {
                    JSONObject o = arr.optJSONObject(i);
                    if (o == null) continue;
                    out.add(new Item(o.optInt("h", 19), o.optInt("m", 0), o.optBoolean("on", true)));
                }
                return out;
            } catch (Exception ignored) {}
        }
        // Migrate legacy single-reminder prefs, else seed the mockup defaults once
        boolean legacyOn = sm.getPrefBoolean("rem_" + type + "_on", true);
        int defH = TYPE_STREAK.equals(type) ? 21 : 19;
        int lh;
        int lm = sm.getPrefInt("rem_" + type + "_m", 0);
        if (sm.getPrefString("rem_" + type + "_h", null) != null) {
            lh = sm.getPrefInt("rem_" + type + "_h", defH);
        } else {
            lh = defH;
        }
        out.add(new Item(lh, lm, legacyOn));
        saveItems(sm, type, out);
        return out;
    }

    public static void saveItems(StorageManager sm, String type, List<Item> items) {
        try {
            JSONArray arr = new JSONArray();
            for (Item it : items) {
                JSONObject o = new JSONObject();
                o.put("h", it.h); o.put("m", it.m); o.put("on", it.on);
                arr.put(o);
            }
            sm.putPrefString(keyItems(type), arr.toString());
        } catch (Exception ignored) {}
    }

    public static boolean isAnyOn(StorageManager sm, String type) {
        for (Item it : loadItems(sm, type)) if (it.on) return true;
        return false;
    }

    public static void setItemOn(Context ctx, StorageManager sm, String type, int idx, boolean on) {
        List<Item> items = loadItems(sm, type);
        if (idx < 0 || idx >= items.size()) return;
        items.get(idx).on = on;
        saveItems(sm, type, items);
        syncType(ctx, sm, type);
    }

    public static void addItem(Context ctx, StorageManager sm, String type, int h, int m) {
        List<Item> items = loadItems(sm, type);
        items.add(new Item(h, m, true));
        saveItems(sm, type, items);
        syncType(ctx, sm, type);
    }

    public static void removeItem(Context ctx, StorageManager sm, String type, int idx) {
        List<Item> items = loadItems(sm, type);
        if (idx < 0 || idx >= items.size()) return;
        items.remove(idx);
        saveItems(sm, type, items);
        syncType(ctx, sm, type);
        cancelRepeats(ctx);
    }

    public static void setItemTime(Context ctx, StorageManager sm, String type, int idx, int h, int m) {
        List<Item> items = loadItems(sm, type);
        if (idx < 0 || idx >= items.size()) return;
        items.get(idx).h = h;
        items.get(idx).m = m;
        saveItems(sm, type, items);
        syncType(ctx, sm, type);
    }

    /** Re-sync all alarms from prefs (app start / boot). */
    public static void sync(Context ctx) {
        StorageManager sm = new StorageManager(ctx);
        syncType(ctx, sm, TYPE_STUDY);
        syncType(ctx, sm, TYPE_STREAK);
    }

    public static void syncType(Context ctx, StorageManager sm, String type) {
        cancelType(ctx, type);
        List<Item> items = loadItems(sm, type);
        for (int i = 0; i < items.size(); i++) {
            Item it = items.get(i);
            if (!it.on) continue;
            scheduleDaily(ctx, type, i, it.h, it.m);
        }
    }

    public static void cancelRepeats(Context ctx) {
        cancelRepeat(ctx, TYPE_STUDY);
        cancelRepeat(ctx, TYPE_STREAK);
    }

    private static void cancelRepeat(Context ctx, String type) {
        for (int c = 1; c <= MAX_REPEATS; c++) {
            PendingIntent pi = pendingIntent(ctx, type, -1, c);
            AlarmManager am = (AlarmManager) ctx.getSystemService(Context.ALARM_SERVICE);
            if (am != null) am.cancel(pi);
            pi.cancel();
        }
    }

    private static void cancelType(Context ctx, String type) {
        AlarmManager am = (AlarmManager) ctx.getSystemService(Context.ALARM_SERVICE);
        if (am == null) return;
        for (int i = 0; i < MAX_SLOTS; i++) {
            PendingIntent pi = pendingIntent(ctx, type, i, 0);
            am.cancel(pi);
            pi.cancel();
        }
        cancelRepeat(ctx, type);
    }

    private static int requestCode(String type, int idx, int repeat) {
        int base = TYPE_STREAK.equals(type) ? 4300 : 4200;
        if (repeat > 0) base = TYPE_STREAK.equals(type) ? 4500 : 4400;
        return base + (repeat > 0 ? repeat : idx);
    }

    private static PendingIntent pendingIntent(Context ctx, String type, int idx, int repeat) {
        Intent i = new Intent(ctx, ReminderReceiver.class);
        i.setAction("com.studymaster.hsc.REMINDER_" + type + "_" + idx + "_" + repeat);
        i.putExtra("type", type);
        i.putExtra("idx", idx);
        i.putExtra("repeat", repeat);
        return PendingIntent.getBroadcast(ctx, requestCode(type, idx, repeat), i,
            PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    private static void scheduleDaily(Context ctx, String type, int idx, int h, int m) {
        try {
            AlarmManager am = (AlarmManager) ctx.getSystemService(Context.ALARM_SERVICE);
            if (am == null) return;
            Calendar cal = Calendar.getInstance();
            cal.set(Calendar.HOUR_OF_DAY, h);
            cal.set(Calendar.MINUTE, m);
            cal.set(Calendar.SECOND, 0);
            cal.set(Calendar.MILLISECOND, 0);
            if (cal.getTimeInMillis() <= System.currentTimeMillis()) cal.add(Calendar.DAY_OF_YEAR, 1);
            am.setRepeating(AlarmManager.RTC_WAKEUP, cal.getTimeInMillis(),
                AlarmManager.INTERVAL_DAY, pendingIntent(ctx, type, idx, 0));
        } catch (Exception ignored) {}
    }

    /** One-shot repeat alarm in 15 minutes (chained by ReminderReceiver). */
    public static void scheduleRepeat(Context ctx, String type, int repeatCount) {
        try {
            AlarmManager am = (AlarmManager) ctx.getSystemService(Context.ALARM_SERVICE);
            if (am == null) return;
            long at = System.currentTimeMillis() + REPEAT_MS;
            am.set(AlarmManager.RTC_WAKEUP, at, pendingIntent(ctx, type, -1, repeatCount));
        } catch (Exception ignored) {}
    }
}

package com.studymaster.hsc;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.media.AudioAttributes;
import android.media.RingtoneManager;
import android.net.Uri;
import android.os.Build;

import com.studymaster.hsc.data.RemoteConfigManager;

/**
 * Fires HIGH-importance system heads-up notifications (with default device sound & vibration)
 * for Admin Announcements, App Updates, and Live Curriculum Updates — works whether the app is
 * open, backgrounded, or completely closed.
 */
public final class RemoteNotifier {
    public static final String CHANNEL_ID = "sm_admin_alerts_channel";
    private static final String PREFS = "sm_notifier_prefs";
    private static final String KEY_LAST_ANN_ID = "last_ann_id";
    private static final String KEY_LAST_UPD_CODE = "last_upd_code";
    private static final String KEY_LAST_CURR_VER = "last_curr_ver";

    public static void ensureChannel(Context ctx) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationManager nm = (NotificationManager) ctx.getSystemService(Context.NOTIFICATION_SERVICE);
            if (nm == null) return;
            NotificationChannel ch = new NotificationChannel(
                CHANNEL_ID,
                "গুরুত্বপূর্ণ নোটিশ ও আপডেট",
                NotificationManager.IMPORTANCE_HIGH
            );
            ch.setDescription("অ্যাডমিনের পাঠানো ঘোষণা, অ্যাপ আপডেট ও নতুন সিলেবাসের নোটিফিকেশন");
            ch.enableVibration(true);
            ch.enableLights(true);
            Uri sound = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION);
            AudioAttributes aa = new AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_NOTIFICATION)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build();
            ch.setSound(sound, aa);
            nm.createNotificationChannel(ch);
        }
    }

    public static void processConfig(Context ctx, RemoteConfigManager.Config cfg, int currentAppVersionCode, boolean currJustUpdated) {
        if (cfg == null) return;
        ensureChannel(ctx);
        SharedPreferences prefs = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE);

        // 1. Announcement notification (replaces in-app banner!)
        if (cfg.announcement != null && cfg.announcement.active
            && cfg.announcement.message != null && !cfg.announcement.message.trim().isEmpty()) {
            String id = (cfg.announcement.id != null && !cfg.announcement.id.isEmpty())
                ? cfg.announcement.id : cfg.announcement.message;
            String lastId = prefs.getString(KEY_LAST_ANN_ID, "");
            if (!id.equals(lastId)) {
                prefs.edit().putString(KEY_LAST_ANN_ID, id).apply();
                Intent tap = null;
                if (cfg.announcement.actionUrl != null && cfg.announcement.actionUrl.startsWith("http")) {
                    tap = new Intent(Intent.ACTION_VIEW, Uri.parse(cfg.announcement.actionUrl));
                }
                show(ctx, 8101,
                    cfg.announcement.title != null && !cfg.announcement.title.isEmpty() ? cfg.announcement.title : "Study Master নোটিশ",
                    cfg.announcement.message, tap);
            }
        }

        // 2. App Update notification
        if (cfg.appUpdate != null && cfg.appUpdate.latestVersionCode > currentAppVersionCode) {
            int lastUpd = prefs.getInt(KEY_LAST_UPD_CODE, 0);
            if (cfg.appUpdate.latestVersionCode > lastUpd) {
                prefs.edit().putInt(KEY_LAST_UPD_CODE, cfg.appUpdate.latestVersionCode).apply();
                Intent tap = null;
                if (cfg.appUpdate.downloadUrl != null && cfg.appUpdate.downloadUrl.startsWith("http")) {
                    tap = new Intent(Intent.ACTION_VIEW, Uri.parse(cfg.appUpdate.downloadUrl));
                }
                String title = "নতুন আপডেট পাওয়া গেছে (v" + cfg.appUpdate.latestVersionName + ")";
                String msg = (cfg.appUpdate.message != null && !cfg.appUpdate.message.isEmpty())
                    ? cfg.appUpdate.message : "নতুন ফিচার ও উন্নতির জন্য অ্যাপটি আপডেট করুন।";
                show(ctx, 8102, title, msg, tap);
            }
        }

        // 3. Curriculum Update notification
        int lastCurr = prefs.getInt(KEY_LAST_CURR_VER, 1);
        if (currJustUpdated || cfg.curriculumVersion > lastCurr) {
            if (cfg.curriculumVersion > 1) {
                prefs.edit().putInt(KEY_LAST_CURR_VER, cfg.curriculumVersion).apply();
                show(ctx, 8103,
                    "📚 নতুন সিলেবাস আপডেট হয়েছে (v" + cfg.curriculumVersion + ")",
                    "অ্যাপে আপনার নতুন বিষয় ও অধ্যায় স্বয়ংক্রিয়ভাবে যুক্ত হয়েছে। দেখতে ট্যাপ করুন।",
                    null);
            }
        }
    }

    public static void show(Context ctx, int notifId, String title, String message, Intent customIntent) {
        try {
            NotificationManager nm = (NotificationManager) ctx.getSystemService(Context.NOTIFICATION_SERVICE);
            if (nm == null) return;
            Intent open = customIntent != null ? customIntent : new Intent(ctx, MainActivity.class);
            if (customIntent == null) open.setFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP | Intent.FLAG_ACTIVITY_CLEAR_TOP);
            int flags = Build.VERSION.SDK_INT >= Build.VERSION_CODES.M
                ? PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE
                : PendingIntent.FLAG_UPDATE_CURRENT;
            PendingIntent pi = PendingIntent.getActivity(ctx, notifId, open, flags);

            Uri sound = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION);
            Notification.Builder nb = Build.VERSION.SDK_INT >= Build.VERSION_CODES.O
                ? new Notification.Builder(ctx, CHANNEL_ID)
                : new Notification.Builder(ctx);

            nb.setContentTitle(title)
              .setContentText(message)
              .setStyle(new Notification.BigTextStyle().bigText(message))
              .setSmallIcon(android.R.drawable.ic_dialog_info)
              .setContentIntent(pi)
              .setAutoCancel(true)
              .setDefaults(Notification.DEFAULT_ALL)
              .setSound(sound)
              .setPriority(Notification.PRIORITY_HIGH);

            nm.notify(notifId, nb.build());
        } catch (Exception ignored) {}
    }
}

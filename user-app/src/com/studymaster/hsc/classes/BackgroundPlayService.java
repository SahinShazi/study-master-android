package com.studymaster.hsc.classes;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ServiceInfo;
import android.os.Build;
import android.os.IBinder;
import android.os.PowerManager;

import com.studymaster.hsc.R;

/**
 * Foreground service that keeps the class playing in the background when the
 * user leaves the app with Home (without PiP). The WebView activity stays
 * alive (paused) and keeps driving the YouTube player; this service keeps
 * the process important, holds a partial wake lock, and shows a tappable
 * notification that brings the class back.
 */
public class BackgroundPlayService extends Service {
    private static final int NOTIF_ID = 4702;
    private static final String CHANNEL_ID = "class_bg_playback";
    private PowerManager.WakeLock wakeLock;

    @Override public IBinder onBind(Intent intent) { return null; }

    @Override public int onStartCommand(Intent intent, int flags, int startId) {
        String title = intent != null ? intent.getStringExtra("class_title") : null;
        if (title == null || title.isEmpty()) title = "ক্লাস চলছে";

        if (Build.VERSION.SDK_INT >= 26) {
            NotificationManager nm = (NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE);
            if (nm != null && nm.getNotificationChannel(CHANNEL_ID) == null) {
                NotificationChannel ch = new NotificationChannel(
                        CHANNEL_ID, "ব্যাকগ্রাউন্ড ক্লাস", NotificationManager.IMPORTANCE_LOW);
                ch.setDescription("অ্যাপ থেকে বের হলেও ক্লাস ব্যাকগ্রাউন্ডে চলবে");
                nm.createNotificationChannel(ch);
            }
        }

        Notification.Builder nb = Build.VERSION.SDK_INT >= 26
                ? new Notification.Builder(this, CHANNEL_ID)
                : new Notification.Builder(this);
        nb.setContentTitle("Study Master — ক্লাস ব্যাকগ্রাউন্ডে চলছে")
                .setContentText(title)
                .setSmallIcon(R.drawable.nav_play)
                .setOngoing(true)
                .setVisibility(Notification.VISIBILITY_PUBLIC);

        try {
            Intent open = new Intent(this, ClassesPlayerActivity.class);
            open.putExtra("class_id", intent != null ? intent.getStringExtra("class_id") : "");
            open.putExtra("start_at", intent != null ? intent.getLongExtra("start_at", 0L) : 0L);
            open.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK
                    | Intent.FLAG_ACTIVITY_SINGLE_TOP
                    | Intent.FLAG_ACTIVITY_REORDER_TO_FRONT);
            PendingIntent pi = PendingIntent.getActivity(this, 0, open,
                    PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
            nb.setContentIntent(pi);
        } catch (Exception ignored) {}

        Notification n = nb.build();
        if (Build.VERSION.SDK_INT >= 34) {
            startForeground(NOTIF_ID, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK);
        } else {
            startForeground(NOTIF_ID, n);
        }

        try {
            if (wakeLock == null || !wakeLock.isHeld()) {
                PowerManager pm = (PowerManager) getSystemService(Context.POWER_SERVICE);
                if (pm != null) {
                    wakeLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "StudyMaster:ClassBgPlay");
                    wakeLock.setReferenceCounted(false);
                    wakeLock.acquire(6L * 3600L * 1000L);
                }
            }
        } catch (Exception ignored) {}

        return START_NOT_STICKY;
    }

    @Override public void onDestroy() {
        try {
            if (wakeLock != null && wakeLock.isHeld()) wakeLock.release();
        } catch (Exception ignored) {}
        wakeLock = null;
        super.onDestroy();
    }
}

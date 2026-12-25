package com.studymaster.hsc;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;

import java.util.Locale;

/**
 * Foreground Service that keeps the Pomodoro Study Timer running reliably in the background
 * with an ongoing notification displaying mode, remaining time, progress, Pause/Resume & Stop.
 */
public class TimerService extends Service {
    public static final String CHANNEL_ID = "study_timer_channel";
    public static final int NOTIF_ID = 7001;

    public static final String ACTION_START  = "com.studymaster.hsc.timer.START";
    public static final String ACTION_PAUSE  = "com.studymaster.hsc.timer.PAUSE";
    public static final String ACTION_RESUME = "com.studymaster.hsc.timer.RESUME";
    public static final String ACTION_STOP   = "com.studymaster.hsc.timer.STOP";
    public static final String ACTION_ADJUST = "com.studymaster.hsc.timer.ADJUST";
    public static final String BROADCAST_UPDATE = "com.studymaster.hsc.timer.UPDATE";

    public static final String EXTRA_MODE      = "mode";
    public static final String EXTRA_TOTAL_SEC = "total_sec";
    public static final String EXTRA_LEFT_SEC  = "left_sec";
    public static final String EXTRA_RUNNING   = "running";
    public static final String EXTRA_FINISHED  = "finished";
    public static final String EXTRA_DELTA_SEC = "delta_sec";
    public static final String EXTRA_ELAPSED_STUDY = "elapsed_study";

    public static boolean sRunning = false;
    public static String sMode = "study";
    public static int sTotalSec = 25 * 60;
    public static int sLeftSec = 25 * 60;
    public static long sEndTimeMs = 0L;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private long lastTickMs = 0L;
    private int pendingStudySec = 0;

    private final Runnable ticker = new Runnable() {
        @Override
        public void run() {
            if (!sRunning) return;
            long now = System.currentTimeMillis();
            int rem = (int) Math.max(0L, Math.round((sEndTimeMs - now) / 1000.0));
            int delta = Math.max(0, sLeftSec - rem);
            sLeftSec = rem;

            if (("study".equals(sMode) || "deep".equals(sMode)) && delta > 0) {
                pendingStudySec += delta;
            }
            updateNotification();
            sendUpdate(false, pendingStudySec);
            pendingStudySec = 0;

            if (rem <= 0) {
                sRunning = false;
                sLeftSec = sTotalSec;
                sendUpdate(true, 0);
                showCompletedNotification();
                stopForeground(false);
                stopSelf();
                return;
            }
            lastTickMs = now;
            handler.postDelayed(this, 1000);
        }
    };

    @Override
    public void onCreate() {
        super.onCreate();
        ensureChannel();
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        if (intent == null || intent.getAction() == null) return START_NOT_STICKY;
        String action = intent.getAction();

        if (ACTION_START.equals(action)) {
            sMode = intent.getStringExtra(EXTRA_MODE);
            if (sMode == null) sMode = "study";
            sTotalSec = Math.max(60, intent.getIntExtra(EXTRA_TOTAL_SEC, 25 * 60));
            sLeftSec = Math.max(1, intent.getIntExtra(EXTRA_LEFT_SEC, sTotalSec));
            sEndTimeMs = System.currentTimeMillis() + sLeftSec * 1000L;
            sRunning = true;
            pendingStudySec = 0;
            startForeground(NOTIF_ID, buildNotification());
            handler.removeCallbacks(ticker);
            handler.postDelayed(ticker, 1000);
            sendUpdate(false, 0);
        } else if (ACTION_PAUSE.equals(action)) {
            if (sRunning) {
                int rem = (int) Math.max(0L, Math.round((sEndTimeMs - System.currentTimeMillis()) / 1000.0));
                int delta = Math.max(0, sLeftSec - rem);
                sLeftSec = rem;
                sRunning = false;
                handler.removeCallbacks(ticker);
                int report = ("study".equals(sMode) || "deep".equals(sMode)) ? delta : 0;
                updateNotification();
                sendUpdate(false, report);
            }
        } else if (ACTION_RESUME.equals(action)) {
            if (!sRunning && sLeftSec > 0) {
                sEndTimeMs = System.currentTimeMillis() + sLeftSec * 1000L;
                sRunning = true;
                startForeground(NOTIF_ID, buildNotification());
                handler.removeCallbacks(ticker);
                handler.postDelayed(ticker, 1000);
                sendUpdate(false, 0);
            }
        } else if (ACTION_ADJUST.equals(action)) {
            int deltaSec = intent.getIntExtra(EXTRA_DELTA_SEC, 0);
            sLeftSec = Math.max(60, sLeftSec + deltaSec);
            sTotalSec = Math.max(sTotalSec, sLeftSec);
            if (sRunning) sEndTimeMs = System.currentTimeMillis() + sLeftSec * 1000L;
            updateNotification();
            sendUpdate(false, 0);
        } else if (ACTION_STOP.equals(action)) {
            sRunning = false;
            handler.removeCallbacks(ticker);
            sendUpdate(false, 0);
            stopForeground(true);
            stopSelf();
        }
        return START_STICKY;
    }

    private void sendUpdate(boolean finished, int elapsedStudy) {
        Intent b = new Intent(BROADCAST_UPDATE);
        b.setPackage(getPackageName());
        b.putExtra(EXTRA_MODE, sMode);
        b.putExtra(EXTRA_TOTAL_SEC, sTotalSec);
        b.putExtra(EXTRA_LEFT_SEC, sLeftSec);
        b.putExtra(EXTRA_RUNNING, sRunning);
        b.putExtra(EXTRA_FINISHED, finished);
        b.putExtra(EXTRA_ELAPSED_STUDY, elapsedStudy);
        sendBroadcast(b);
    }

    private void ensureChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationManager nm = (NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE);
            if (nm == null) return;
            NotificationChannel ch = new NotificationChannel(
                CHANNEL_ID,
                "স্টাডি টাইমার",
                NotificationManager.IMPORTANCE_LOW
            );
            ch.setDescription("ব্যাকগ্রাউন্ডে ফোকাস টাইমার চলার সময় লাইভ কাউন্টডাউন দেখায়");
            ch.setShowBadge(false);
            ch.setSound(null, null);
            ch.enableVibration(false);
            nm.createNotificationChannel(ch);
        }
    }

    private String modeTitle() {
        if ("deep".equals(sMode)) return "ডিপ ফোকাস মোড";
        if ("short".equals(sMode)) return "ছোট বিরতি";
        if ("long".equals(sMode)) return "দীর্ঘ বিরতি";
        return "ফোকাস স্টাডি মোড";
    }

    private String fmt(int sec) {
        int s = Math.max(0, sec);
        return String.format(Locale.US, "%02d:%02d", s / 60, s % 60);
    }

    private Notification buildNotification() {
        Intent openIntent = new Intent(this, MainActivity.class);
        openIntent.setFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        int piFlags = Build.VERSION.SDK_INT >= Build.VERSION_CODES.M
            ? PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE
            : PendingIntent.FLAG_UPDATE_CURRENT;
        PendingIntent contentPi = PendingIntent.getActivity(this, 10, openIntent, piFlags);

        Intent toggleIntent = new Intent(this, TimerService.class);
        toggleIntent.setAction(sRunning ? ACTION_PAUSE : ACTION_RESUME);
        PendingIntent togglePi = PendingIntent.getService(this, 11, toggleIntent, piFlags);

        Intent stopIntent = new Intent(this, TimerService.class);
        stopIntent.setAction(ACTION_STOP);
        PendingIntent stopPi = PendingIntent.getService(this, 12, stopIntent, piFlags);

        int elapsed = Math.max(0, sTotalSec - sLeftSec);
        Notification.Builder nb = Build.VERSION.SDK_INT >= Build.VERSION_CODES.O
            ? new Notification.Builder(this, CHANNEL_ID)
            : new Notification.Builder(this);

        nb.setContentTitle(modeTitle() + (sRunning ? " • চলছে" : " • থামানো"))
          .setContentText("বাকি সময়: " + fmt(sLeftSec))
          .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
          .setContentIntent(contentPi)
          .setOngoing(sRunning)
          .setOnlyAlertOnce(true)
          .setProgress(sTotalSec, elapsed, false)
          .addAction(0, sRunning ? "থামুন" : "চালু করুন", togglePi)
          .addAction(0, "বন্ধ", stopPi);

        return nb.build();
    }

    private void showCompletedNotification() {
        NotificationManager nm = (NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE);
        if (nm == null) return;
        Intent openIntent = new Intent(this, MainActivity.class);
        openIntent.setFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        int piFlags = Build.VERSION.SDK_INT >= Build.VERSION_CODES.M
            ? PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE
            : PendingIntent.FLAG_UPDATE_CURRENT;
        PendingIntent contentPi = PendingIntent.getActivity(this, 13, openIntent, piFlags);

        Notification.Builder nb = Build.VERSION.SDK_INT >= Build.VERSION_CODES.O
            ? new Notification.Builder(this, CHANNEL_ID)
            : new Notification.Builder(this);

        boolean study = "study".equals(sMode) || "deep".equals(sMode);
        nb.setContentTitle(study ? "🎉 স্টাডি সেশন সম্পন্ন!" : "☕ বিরতি শেষ!")
          .setContentText(study ? "অসাধারণ! অ্যাপ খুলে পরবর্তী লক্ষ্য শুরু করুন।" : "আবার ফোকাস সেশন শুরু করার সময় হয়েছে।")
          .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
          .setContentIntent(contentPi)
          .setAutoCancel(true);
        nm.notify(NOTIF_ID + 1, nb.build());
    }

    private void updateNotification() {
        NotificationManager nm = (NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE);
        if (nm != null) nm.notify(NOTIF_ID, buildNotification());
    }

    @Override
    public void onDestroy() {
        handler.removeCallbacks(ticker);
        super.onDestroy();
    }

    @Override
    public IBinder onBind(Intent intent) { return null; }
}

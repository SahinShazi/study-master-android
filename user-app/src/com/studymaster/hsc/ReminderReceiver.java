package com.studymaster.hsc;

import android.app.AlarmManager;
import android.app.Notification;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

import com.studymaster.hsc.data.AppState;
import com.studymaster.hsc.data.StorageManager;
import com.studymaster.hsc.data.SyllabusData;
import com.studymaster.hsc.ui.ReminderScheduler;

import java.util.Random;

/**
 * Fires study / streak reminders. If the user still has not studied,
 * it chains repeat alarms every 15 minutes (max 4) with rotating messages
 * until studying starts (TimerTab cancels repeats on start).
 */
public class ReminderReceiver extends BroadcastReceiver {

    private static final String[] STUDY_MESSAGES = {
        "পড়ার সময় হয়েছে! আজকের লক্ষ্যের দিকে এক ধাপ এগিয়ে যান।",
        "বন্ধু, বইটা খুলুন — মাত্র ২৫ মিনিটের একটি ফোকাস সেশন আপনার জন্য।",
        "আজকের ছোট প্রচেষ্টাই আগামীকালের বড় ফল। এখনই শুরু করুন!",
        "ফোনটা পাশে রাখুন, শুধু একটি কাজ করুন — পড়া শুরু করুন।",
        "ধারাবাহিকতাই সাফল্য। আজকের মিনিটগুলোই আপনার স্বপ্ন গড়বে।",
        "একটি অধ্যায়, একটি টাইমার, একটি জয় — শুরু করুন এখনই!",
        "মনে রাখবেন, পরীক্ষা কিন্তু অপেক্ষা করবে না। পড়তে বসুন!",
        "আজকের লক্ষ্য এখনো বাকি আছে। ২৫ মিনিটের সেশন দিয়ে শুরু করুন।"
    };

    private static final String[] STREAK_MESSAGES = {
        "আপনার পড়ার ধারা ভাঙার পথে! আজ ১০ মিনিট পড়লেই ধারা বাঁচবে।",
        "ধারাটি ধরে রাখুন — আজ এখনো পড়া হয়নি, একটু পড়ে নিন।",
        "রাত শেষ হওয়ার আগেই একটি ছোট সেশন করুন, ধারা চলতে থাকুক!",
        "আপনার ধারাই আপনার প্রমাণ — আজ পড়লেই ধারা টিকে থাকবে।",
        "একটু পড়লেই ধারা বাঁচবে। এখনই টাইমার শুরু করুন!"
    };

    @Override
    public void onReceive(Context context, Intent intent) {
        if (context == null || intent == null) return;
        String type = intent.getStringExtra("type");
        if (type == null) type = ReminderScheduler.TYPE_STUDY;
        int repeat = intent.getIntExtra("repeat", 0);
        boolean isStreak = ReminderScheduler.TYPE_STREAK.equals(type);

        StorageManager sm = new StorageManager(context);
        if (!ReminderScheduler.isAnyOn(sm, type)) return;

        AppState st = sm.loadState(sm.getLastUid());
        if (st == null) st = sm.loadState(null);
        if (st == null) st = AppState.blank();
        long todaySec = st.todayStudySeconds();

        String title;
        String body;
        int goal = st.dailyGoalMinutes > 0 ? st.dailyGoalMinutes : 120;
        if (isStreak) {
            if (todaySec > 0) { ReminderScheduler.cancelRepeats(context); return; }
            title = "ধারা ভাঙার আগেই পড়ুন";
            body = pick(STREAK_MESSAGES, repeat);
            body = body + " (চলমান ধারা: " + SyllabusData.bn(Math.max(0, st.streak)) + " দিন)";
        } else {
            if (todaySec >= goal * 60L) { ReminderScheduler.cancelRepeats(context); return; }
            title = "পড়ার সময় হয়েছে";
            body = pick(STUDY_MESSAGES, repeat);
        }

        try {
            RemoteNotifier.ensureChannel(context);
            Intent open = new Intent(context, MainActivity.class);
            open.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
            int notifId = isStreak ? 6202 : 6201;
            PendingIntent pi = PendingIntent.getActivity(context, notifId, open,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
            Notification n = new Notification.Builder(context, RemoteNotifier.CHANNEL_ID)
                .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
                .setContentTitle(title)
                .setContentText(body)
                .setStyle(new Notification.BigTextStyle().bigText(body))
                .setCategory(Notification.CATEGORY_ALARM)
                .setPriority(Notification.PRIORITY_HIGH)
                .setVibrate(new long[]{0, 300, 200, 300})
                .setAutoCancel(true)
                .setContentIntent(pi)
                .build();
            NotificationManager nm = (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);
            if (nm != null) nm.notify(notifId + repeat, n);
        } catch (Exception ignored) {}

        // Keep reminding every 15 minutes until studying starts (max 4 repeats)
        if (repeat < ReminderScheduler.MAX_REPEATS) {
            ReminderScheduler.scheduleRepeat(context, type, repeat + 1);
        }
    }

    private String pick(String[] messages, int repeat) {
        if (messages.length == 0) return "";
        int idx = (new Random().nextInt(messages.length) + repeat) % messages.length;
        return messages[idx];
    }
}

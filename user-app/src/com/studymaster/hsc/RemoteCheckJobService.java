package com.studymaster.hsc;

import android.app.job.JobInfo;
import android.app.job.JobParameters;
import android.app.job.JobScheduler;
import android.app.job.JobService;
import android.content.ComponentName;
import android.content.Context;

import com.studymaster.hsc.data.CurriculumRepository;
import com.studymaster.hsc.data.RemoteConfigManager;

/**
 * Periodic background JobService (runs every 15 min, persists across reboots)
 * that checks Firebase `/app_config.json` and fires heads-up system notifications
 * with default phone sound even when the app is completely closed.
 */
public class RemoteCheckJobService extends JobService {
    private static final int JOB_ID = 9201;

    public static void schedule(Context ctx) {
        try {
            JobScheduler js = (JobScheduler) ctx.getSystemService(Context.JOB_SCHEDULER_SERVICE);
            if (js == null) return;
            ComponentName cn = new ComponentName(ctx, RemoteCheckJobService.class);
            JobInfo info = new JobInfo.Builder(JOB_ID, cn)
                .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY)
                .setPeriodic(15 * 60 * 1000L) // minimum Android JobScheduler periodic interval
                .setPersisted(true)
                .build();
            js.schedule(info);
        } catch (Exception ignored) {}
    }

    @Override
    public boolean onStartJob(JobParameters params) {
        final RemoteConfigManager rcm = new RemoteConfigManager(this);
        rcm.fetchAsync((cfg, currUpdated) -> {
            if (currUpdated) {
                CurriculumRepository.reloadWithRemoteIfPresent(RemoteCheckJobService.this);
            }
            RemoteNotifier.processConfig(RemoteCheckJobService.this, cfg, MainActivity.APP_VERSION_CODE, currUpdated);
            jobFinished(params, false);
        });
        return true;
    }

    @Override
    public boolean onStopJob(JobParameters params) {
        return true;
    }
}

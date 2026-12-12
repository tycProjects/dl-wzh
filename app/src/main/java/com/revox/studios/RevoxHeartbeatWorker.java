package com.revox.studios;

import android.content.Context;
import android.content.SharedPreferences;
import androidx.annotation.NonNull;
import androidx.work.Worker;
import androidx.work.WorkerParameters;

/** Minimal periodic background heartbeat. It performs no network or file scanning. */
public final class RevoxHeartbeatWorker extends Worker {
    public RevoxHeartbeatWorker(@NonNull Context context, @NonNull WorkerParameters params) {
        super(context, params);
    }

    @NonNull
    @Override
    public Result doWork() {
        try {
            SharedPreferences prefs = getApplicationContext()
                .getSharedPreferences("revox_native_status", Context.MODE_PRIVATE);
            prefs.edit()
                .putLong("last_background_check", System.currentTimeMillis())
                .putInt("background_runs", prefs.getInt("background_runs", 0) + 1)
                .apply();
            return Result.success();
        } catch (Exception e) {
            return Result.retry();
        }
    }
}

package com.siren.offline;

import android.content.Context;
import androidx.work.Constraints;
import androidx.work.ExistingPeriodicWorkPolicy;
import androidx.work.NetworkType;
import androidx.work.PeriodicWorkRequest;
import androidx.work.WorkManager;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.UUID;
import java.util.concurrent.TimeUnit;

final class Telemetry {
    static final String ENABLED = "anonymous_error_counts";
    static final String PLAYBACK_ERROR = "playbackErrors";
    static final String DOWNLOAD_ERROR = "downloadErrors";
    private static final String WORK = "siren-error-telemetry";
    private static final String PENDING = "pendingReport";
    private static final String VERSION = "counterVersion";
    private static final int MAX_COUNT = 10000;

    private Telemetry() {}

    static synchronized void setEnabled(Context context, boolean enabled) {
        Preferences.of(context).edit().putBoolean(ENABLED, enabled).apply();
        if (enabled) {
            ensureScheduled(context);
        } else {
            context.getSharedPreferences(WORK, Context.MODE_PRIVATE).edit().clear().apply();
            WorkManager.getInstance(context).cancelUniqueWork(WORK);
        }
    }

    static synchronized void ensureScheduled(Context context) {
        if (!enabled(context)) return;
        var request = new PeriodicWorkRequest.Builder(TelemetryWorker.class, 24, TimeUnit.HOURS)
                .setInitialDelay(24, TimeUnit.HOURS)
                .setConstraints(new Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
                .build();
        WorkManager.getInstance(context).enqueueUniquePeriodicWork(WORK, ExistingPeriodicWorkPolicy.KEEP, request);
    }

    static boolean enabled(Context context) {
        return Preferences.of(context).getBoolean(ENABLED, false);
    }

    static synchronized void record(Context context, String field) {
        if (!enabled(context)) return;
        var prefs = context.getSharedPreferences(WORK, Context.MODE_PRIVATE);
        long version = UpdateClient.versionCode(UpdateClient.installed(context, 0));
        var edit = prefs.edit();
        int previous = 0;
        if (prefs.getLong(VERSION, -1) == version) previous = prefs.getInt(field, 0);
        else edit.remove(PLAYBACK_ERROR).remove(DOWNLOAD_ERROR).putLong(VERSION, version);
        edit.putInt(field, Math.min(MAX_COUNT, previous + 1)).apply();
    }

    static synchronized String report(Context context) throws JSONException {
        if (!enabled(context)) return null;
        var prefs = context.getSharedPreferences(WORK, Context.MODE_PRIVATE);
        String pending = prefs.getString(PENDING, null);
        if (pending != null) return pending;
        int playback = prefs.getInt(PLAYBACK_ERROR, 0);
        int downloads = prefs.getInt(DOWNLOAD_ERROR, 0);
        if (playback == 0 && downloads == 0) return null;
        JSONObject report = new JSONObject();
        report.put("schema", 1);
        report.put("reportId", UUID.randomUUID().toString());
        report.put("versionCode", prefs.getLong(VERSION, 0));
        report.put(PLAYBACK_ERROR, playback);
        report.put(DOWNLOAD_ERROR, downloads);
        pending = report.toString();
        // Save the retry token and consume these counts together before network I/O.
        if (!prefs.edit().putString(PENDING, pending).remove(PLAYBACK_ERROR).remove(DOWNLOAD_ERROR).commit())
            return null;
        return pending;
    }

    static synchronized void acknowledge(Context context, String sent) {
        var prefs = context.getSharedPreferences(WORK, Context.MODE_PRIVATE);
        if (sent.equals(prefs.getString(PENDING, null))) prefs.edit().remove(PENDING).apply();
    }
}


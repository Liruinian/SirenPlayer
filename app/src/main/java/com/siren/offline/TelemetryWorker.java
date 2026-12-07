package com.siren.offline;

import android.content.Context;
import androidx.annotation.NonNull;
import androidx.work.Worker;
import androidx.work.WorkerParameters;

import java.net.URL;
import java.nio.charset.StandardCharsets;
import javax.net.ssl.HttpsURLConnection;

public final class TelemetryWorker extends Worker {
    public TelemetryWorker(@NonNull Context context, @NonNull WorkerParameters parameters) {
        super(context, parameters);
    }

    @NonNull @Override public Result doWork() {
        Context context = getApplicationContext();
        HttpsURLConnection request = null;
        try {
            String report = Telemetry.report(context);
            if (report == null || isStopped() || !Telemetry.enabled(context)) return Result.success();
            byte[] bytes = report.getBytes(StandardCharsets.UTF_8);
            URL endpoint = new URL(UpdateClient.ORIGIN + "/telemetry/v1");
            try {
                request = connect(endpoint);
                if (request.getResponseCode() != 204 || !"1".equals(request.getHeaderField("X-Siren-Telemetry")))
                    return Result.success();
            } finally {
                if (request != null) request.disconnect();
            }
            request = connect(endpoint);
            request.setRequestMethod("POST");
            request.setRequestProperty("Content-Type", "application/json");
            request.setFixedLengthStreamingMode(bytes.length);
            request.setDoOutput(true);
            if (isStopped() || !Telemetry.enabled(context)) return Result.success();
            try (var output = request.getOutputStream()) { output.write(bytes); }
            if (request.getResponseCode() == 204) {
                Telemetry.acknowledge(context, report);
                return Result.success();
            }
        } catch (Exception e) {
            android.util.Log.d("SirenTelemetry", "Error report endpoint unavailable");
        } finally {
            if (request != null) request.disconnect();
        }
        return getRunAttemptCount() < 1 ? Result.retry() : Result.success();
    }

    private HttpsURLConnection connect(URL endpoint) throws java.io.IOException {
        HttpsURLConnection request = (HttpsURLConnection) endpoint.openConnection();
        request.setConnectTimeout(10_000);
        request.setReadTimeout(10_000);
        request.setInstanceFollowRedirects(false);
        request.setRequestProperty("User-Agent", "SirenPlayer");
        return request;
    }
}


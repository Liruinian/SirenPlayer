package com.siren.offline;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.net.ConnectivityManager;
import android.net.Uri;
import android.os.Bundle;
import android.provider.Settings;
import android.widget.Toast;
import androidx.core.content.FileProvider;

import java.io.File;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

final class UpdateUi {
    private static final ExecutorService WORK = Executors.newSingleThreadExecutor();
    private static final int INSTALL_PERMISSION = 302;
    private static final long DAY = 24L * 60 * 60 * 1000;
    private final Activity activity;
    private boolean checking;
    private File pendingInstall;

    UpdateUi(Activity activity, Bundle state) {
        this.activity = activity;
        if (state != null) {
            String path = state.getString("pendingUpdate");
            if (path != null) pendingInstall = new File(path);
        }
    }

    void save(Bundle state) {
        if (pendingInstall != null) state.putString("pendingUpdate", pendingInstall.getPath());
    }

    void check(boolean manual) {
        var prefs = Preferences.of(activity);
        if (checking) return;
        long now = System.currentTimeMillis();
        long previous = prefs.getLong(Preferences.LAST_UPDATE_CHECK, 0);
        if (!manual && (!prefs.getBoolean(Preferences.CHECK_UPDATES, true)
                || (now >= previous && now - previous < DAY))) return;
        checking = true;
        if (manual) toast(activity.getString(R.string.checking_for_updates));
        WORK.execute(() -> {
            try {
                UpdateClient.Release release = UpdateClient.check(activity);
                prefs.edit().putLong(Preferences.LAST_UPDATE_CHECK, now).apply();
                activity.runOnUiThread(() -> {
                    checking = false;
                    if (!alive()) return;
                    if (release == null) {
                        if (manual) toast(activity.getString(R.string.you_already_have_the_latest_version));
                    } else {
                        var network = activity.getSystemService(ConnectivityManager.class);
                        if (!manual && prefs.getBoolean(Preferences.DOWNLOAD_UPDATES, false)
                                && !network.isActiveNetworkMetered()) download(release, true);
                        else offer(release);
                    }
                });
            } catch (Exception e) {
                finishError(manual, activity.getString(R.string.update_check_failed), e);
            }
        });
    }

    private void offer(UpdateClient.Release release) {
        String notes = release.notes().trim().isEmpty() ? "" : release.notes() + "\n\n";
        new AlertDialog.Builder(activity).setTitle(activity.getString(R.string.update_available) + release.version())
                .setMessage(notes + String.format(java.util.Locale.ROOT, activity.getString(R.string.download_size_1f_mb),
                        release.bytes() / 1048576.0))
                .setNegativeButton(activity.getString(R.string.later), null)
                .setPositiveButton(activity.getString(R.string.download_and_install), (dialog, which) -> download(release, false)).show();
    }

    private void download(UpdateClient.Release release, boolean automatic) {
        if (checking) return;
        checking = true;
        toast(activity.getString(R.string.downloading_update));
        WORK.execute(() -> {
            try {
                File apk = UpdateClient.download(activity, release);
                activity.runOnUiThread(() -> {
                    checking = false;
                    if (!alive()) return;
                    if (automatic) new AlertDialog.Builder(activity)
                            .setTitle(activity.getString(R.string.downloaded) + release.version())
                            .setMessage(activity.getString(R.string.the_package_signature_and_integrity_checks_passed))
                            .setNegativeButton(activity.getString(R.string.later), null)
                            .setPositiveButton(activity.getString(R.string.install), (dialog, which) -> install(apk)).show();
                    else install(apk);
                });
            } catch (Exception e) {
                finishError(true, activity.getString(R.string.update_download_failed), e);
            }
        });
    }

    void onActivityResult(int requestCode) {
        if (requestCode != INSTALL_PERMISSION || pendingInstall == null) return;
        File file = pendingInstall;
        pendingInstall = null;
        if (activity.getPackageManager().canRequestPackageInstalls()) install(file);
    }

    private void install(File apk) {
        if (!apk.isFile()) {
            toast(activity.getString(R.string.the_package_was_cleared_download_it_again));
            return;
        }
        try {
            if (!activity.getPackageManager().canRequestPackageInstalls()) {
                new AlertDialog.Builder(activity).setTitle(activity.getString(R.string.allow_installing_updates))
                        .setMessage(activity.getString(R.string.the_first_time_you_update_android_asks))
                        .setNegativeButton(activity.getString(R.string.cancel), null)
                        .setPositiveButton(activity.getString(R.string.open_system_settings), (dialog, which) -> {
                            pendingInstall = apk;
                            try {
                                activity.startActivityForResult(new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                                        Uri.parse("package:" + activity.getPackageName())), INSTALL_PERMISSION);
                            } catch (android.content.ActivityNotFoundException e) {
                                pendingInstall = null;
                                toast(activity.getString(R.string.allow_installs_from_this_app_in_android));
                            }
                        }).show();
                return;
            }
            Uri uri = FileProvider.getUriForFile(activity, activity.getPackageName() + ".updates", apk);
            Intent intent = new Intent(Intent.ACTION_VIEW).setDataAndType(uri, "application/vnd.android.package-archive")
                    .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            activity.startActivity(intent);
        } catch (Exception e) {
            finishError(true, activity.getString(R.string.could_not_open_the_android_installer), e);
        }
    }

    private boolean alive() { return !activity.isFinishing() && !activity.isDestroyed(); }

    private void finishError(boolean visible, String title, Exception error) {
        android.util.Log.w("SirenUpdate", title, error);
        activity.runOnUiThread(() -> {
            checking = false;
            if (visible && alive()) new AlertDialog.Builder(activity).setTitle(title)
                    .setMessage(error.getMessage() == null ? activity.getString(R.string.try_again_later) : error.getMessage())
                    .setPositiveButton(activity.getString(R.string.close), null).show();
        });
    }

    private void toast(String message) {
        Toast.makeText(activity, message, Toast.LENGTH_SHORT).show();
    }
}



package com.siren.offline;

import android.content.Context;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.content.pm.Signature;
import android.os.Build;
import org.json.JSONObject;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.URL;
import java.security.MessageDigest;
import java.util.Arrays;
import java.util.Locale;
import javax.net.ssl.HttpsURLConnection;

final class UpdateClient {
    static final String ORIGIN = BuildConfig.UPDATE_ORIGIN;
    private static final long MAX_APK_BYTES = 150L * 1024 * 1024;

    record Release(long code, String version, String notes, String address, long bytes, String sha256) {}

    private UpdateClient() {}

    static PackageInfo installed(Context context, int flags) {
        try {
            return context.getPackageManager().getPackageInfo(context.getPackageName(), flags);
        } catch (PackageManager.NameNotFoundException e) {
            throw new IllegalStateException(e);
        }
    }

    @SuppressWarnings("deprecation")
    static long versionCode(PackageInfo info) {
        return Build.VERSION.SDK_INT >= 28 ? info.getLongVersionCode() : info.versionCode;
    }

    static Release check(Context context) throws Exception {
        return check(context, ORIGIN);
    }

    private static Release check(Context context, String origin) throws Exception {
        HttpsURLConnection request = connect(origin + "/update.json");
        try {
            if (request.getResponseCode() != 200) throw new IOException(context.getString(R.string.update_server_http) + request.getResponseCode());
            String type = request.getContentType();
            if (type == null || !type.toLowerCase(Locale.ROOT).startsWith("application/json"))
                throw new IOException(context.getString(R.string.the_update_server_has_no_release_manifest));
            try (InputStream input = request.getInputStream()) {
                java.io.ByteArrayOutputStream body = new java.io.ByteArrayOutputStream();
                byte[] buffer = new byte[4096];
                int count;
                while ((count = input.read(buffer)) != -1) {
                    if (body.size() + count > 32768) throw new IOException(context.getString(R.string.the_release_manifest_is_too_large));
                    body.write(buffer, 0, count);
                }
                JSONObject root = new JSONObject(body.toString("UTF-8"));
                if (root.getInt("schema") != 1 || !context.getPackageName().equals(root.getString("packageName")))
                    throw new IOException(context.getString(R.string.the_release_manifest_is_for_a_different));
                long code = root.getLong("versionCode");
                String version = root.getString("versionName");
                long bytes = root.getLong("size");
                String sha256 = root.getString("sha256").toLowerCase(Locale.ROOT);
                String address = root.getString("apkUrl");
                String expected = origin + "/releases/siren-" + code + ".apk";
                if (!expected.equals(address) || !sha256.matches("[a-f0-9]{64}")
                        || bytes <= 0 || bytes > MAX_APK_BYTES || code <= 0 || version.trim().isEmpty()) {
                    throw new IOException(context.getString(R.string.the_release_manifest_is_invalid));
                }
                if (code <= versionCode(installed(context, 0))) return null;
                if (root.getInt("minSdk") > Build.VERSION.SDK_INT) throw new IOException(context.getString(R.string.this_update_requires_a_newer_android_version));
                String notes = root.optString("notes");
                if (AppLanguage.isEnglish(context)) notes = root.optString("notesEn", notes);
                return new Release(code, version, notes, address, bytes, sha256);
            }
        } finally {
            request.disconnect();
        }
    }

    static File download(Context context, Release release) throws Exception {
        File directory = new File(context.getCacheDir(), "updates");
        if (!directory.isDirectory() && !directory.mkdirs()) throw new IOException(context.getString(R.string.could_not_create_the_update_folder));
        File apk = new File(directory, "siren-" + release.code() + ".apk");
        if (apk.isFile() && apk.length() == release.bytes()) {
            try {
                verifyDigest(context, apk, release.sha256());
                verifyPackage(context, release, apk);
                return apk;
            } catch (IOException e) {
                if (!apk.delete()) throw e;
            }
        }

        File temporary = File.createTempFile("update-", ".apk", directory);
        HttpsURLConnection request = null;
        try {
            request = connect(release.address());
            int status = request.getResponseCode();
            long length = request.getContentLengthLong();
            if (status != 200 || (length >= 0 && length != release.bytes()))
                throw new IOException(context.getString(R.string.the_package_response_does_not_match_the));
            try (InputStream in = request.getInputStream(); FileOutputStream out = new FileOutputStream(temporary)) {
                byte[] buffer = new byte[64 * 1024];
                long total = 0;
                int count;
                while ((count = in.read(buffer)) != -1) {
                    total += count;
                    if (total > release.bytes()) throw new IOException(context.getString(R.string.the_package_is_larger_than_stated));
                    out.write(buffer, 0, count);
                }
                if (total != release.bytes()) throw new IOException(context.getString(R.string.the_package_download_is_incomplete));
                out.getFD().sync();
            }
            verifyDigest(context, temporary, release.sha256());
            verifyPackage(context, release, temporary);
            if (!temporary.renameTo(apk)) throw new IOException(context.getString(R.string.could_not_save_the_verified_package));
            File[] old = directory.listFiles((dir, name) -> name.matches("siren-[0-9]+\\.apk"));
            if (old != null) {
                for (File file : old) if (!file.equals(apk)) file.delete();
            }
            return apk;
        } finally {
            if (request != null) request.disconnect();
            temporary.delete();
        }
    }

    private static HttpsURLConnection connect(String address) throws IOException {
        HttpsURLConnection request = (HttpsURLConnection) new URL(address).openConnection();
        request.setInstanceFollowRedirects(false);
        request.setConnectTimeout(10_000);
        request.setReadTimeout(20_000);
        request.setRequestProperty("Accept-Encoding", "identity");
        return request;
    }

    private static void verifyDigest(Context context, File apk, String expected) throws Exception {
        MessageDigest digest = MessageDigest.getInstance("SHA-256");
        try (InputStream input = new java.io.FileInputStream(apk)) {
            byte[] buffer = new byte[65536];
            int count;
            while ((count = input.read(buffer)) != -1) digest.update(buffer, 0, count);
        }
        StringBuilder result = new StringBuilder();
        for (byte value : digest.digest()) {
            result.append(Character.forDigit((value & 0xff) >>> 4, 16));
            result.append(Character.forDigit(value & 0xf, 16));
        }
        if (!expected.contentEquals(result)) throw new IOException(context.getString(R.string.package_sha_256_verification_failed));
    }

    @SuppressWarnings("deprecation")
    private static void verifyPackage(Context context, Release release, File apk) throws IOException {
        int flags = Build.VERSION.SDK_INT >= 28
                ? PackageManager.GET_SIGNING_CERTIFICATES : PackageManager.GET_SIGNATURES;
        PackageInfo archive = context.getPackageManager().getPackageArchiveInfo(apk.getPath(), flags);
        PackageInfo current = installed(context, flags);
        if (archive == null || !current.packageName.equals(archive.packageName)
                || release.code() != versionCode(archive) || versionCode(archive) <= versionCode(current)
                || !release.version().equals(archive.versionName)) {
            throw new IOException(context.getString(R.string.package_version_or_identity_verification_failed));
        }
        Signature[] expected = signatures(current);
        Signature[] actual = signatures(archive);
        if (expected == null || expected.length == 0 || !Arrays.equals(expected, actual))
            throw new IOException(context.getString(R.string.the_update_signature_does_not_match_the));
    }

    @SuppressWarnings("deprecation")
    private static Signature[] signatures(PackageInfo info) {
        return Build.VERSION.SDK_INT >= 28
                ? info.signingInfo == null ? null : info.signingInfo.getApkContentsSigners()
                : info.signatures;
    }
}



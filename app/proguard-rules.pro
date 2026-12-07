# Keep source file names and line numbers for readable crash diagnostics.
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile

# Entry points declared in AndroidManifest.xml and WorkManager reflection.
-keep public class com.siren.offline.MainActivity
-keep public class com.siren.offline.SettingsActivity
-keep public class com.siren.offline.PlaybackService
-keep public class com.siren.offline.DownloadWorker {
    public <init>(android.content.Context, androidx.work.WorkerParameters);
}
-keep public class com.siren.offline.TelemetryWorker {
    public <init>(android.content.Context, androidx.work.WorkerParameters);
}

# Keep Java record components used for reflection/equals if needed.
-keepclassmembers class com.siren.offline.** {
    private static final long serialVersionUID;
}

# Media3 / ExoPlayer & WorkManager ship their own consumer rules,
# keep reflective audio extractors and session callbacks safe.
-dontwarn com.google.errorprone.annotations.**
-dontwarn javax.annotation.**
-dontwarn org.checkerframework.**

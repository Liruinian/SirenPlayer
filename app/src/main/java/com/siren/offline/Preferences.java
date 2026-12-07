package com.siren.offline;

import android.content.Context;
import android.content.SharedPreferences;

final class Preferences {
    static final String HISTORY = "last_playback";
    static final String HISTORY_ENABLED = "remember_playback";
    static final String UNMETERED_DOWNLOADS = "unmetered_downloads";
    static final String CHECK_UPDATES = "check_updates";
    static final String DOWNLOAD_UPDATES = "download_updates";
    static final String LAST_UPDATE_CHECK = "last_update_check";

    private Preferences() {}

    static SharedPreferences of(Context context) {
        return context.getSharedPreferences("siren_preferences", Context.MODE_PRIVATE);
    }
}


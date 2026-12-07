package com.siren.offline;

import android.app.Activity;
import android.app.LocaleManager;
import android.content.Context;
import android.content.res.Configuration;
import android.os.Build;
import android.os.LocaleList;

final class AppLanguage {
    private static final String KEY = "ui_language";
    static final String CHINESE = "zh-CN";
    static final String ENGLISH = "en";

    private AppLanguage() {}

    static Context localized(Context base) {
        if (Build.VERSION.SDK_INT >= 33) return base;
        String tag = Preferences.of(base).getString(KEY, "");
        if (tag.isEmpty()) return base;
        Configuration config = new Configuration(base.getResources().getConfiguration());
        config.setLocales(LocaleList.forLanguageTags(tag));
        return base.createConfigurationContext(config);
    }

    static boolean isEnglish(Context context) {
        return context.getResources().getConfiguration().getLocales().get(0).getLanguage().equals("en");
    }

    static boolean needsRefresh(Context context) {
        if (Build.VERSION.SDK_INT >= 33) return false;
        String tag = Preferences.of(context).getString(KEY, "");
        return !tag.isEmpty() && isEnglish(context) != ENGLISH.equals(tag);
    }

    static void select(Activity activity, String tag) {
        if (Build.VERSION.SDK_INT >= 33) {
            activity.getSystemService(LocaleManager.class).setApplicationLocales(LocaleList.forLanguageTags(tag));
        } else {
            Preferences.of(activity).edit().putString(KEY, tag).apply();
            activity.recreate();
        }
    }
}


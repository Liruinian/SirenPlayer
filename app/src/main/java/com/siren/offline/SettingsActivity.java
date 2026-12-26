package com.siren.offline;

import android.animation.ValueAnimator;
import android.app.Activity;
import android.app.AlertDialog;
import android.text.format.Formatter;
import android.view.View;
import android.view.animation.PathInterpolator;
import android.widget.FrameLayout;
import android.widget.Toast;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import android.content.Intent;
import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.view.Gravity;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Switch;
import android.widget.TextView;

public final class SettingsActivity extends Activity {
    private static final int BACKGROUND = 0xff11131a;
    private static final int PANEL = 0xff21252f;
    private static final int TEXT = 0xfff4eee8;
    private static final int MUTED = 0xffb2adb5;
    private static final int ACCENT = 0xfff0bc84;
    private static final PathInterpolator EASE_OUT = new PathInterpolator(0.22f, 1f, 0.36f, 1f);
    private int page;
    private UpdateUi updater;
    private ScrollView scroller;
    private LinearLayout content;
    private View tabIndicator;
    private TextView[] tabLabels;
    private int tabSlotWidth;
    private final ExecutorService storage = Executors.newSingleThreadExecutor();

    @Override protected void attachBaseContext(Context base) {
        super.attachBaseContext(AppLanguage.localized(base));
    }

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        if (android.os.Build.VERSION.SDK_INT >= 28) {
            android.view.WindowManager.LayoutParams wlp = getWindow().getAttributes();
            wlp.layoutInDisplayCutoutMode = android.view.WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES;
            getWindow().setAttributes(wlp);
        }
        updater = new UpdateUi(this, state);
        if (state != null) page = state.getInt("page");
        draw();
    }

    @Override protected void onDestroy() {
        storage.shutdown();
        super.onDestroy();
    }

    @Override protected void onSaveInstanceState(Bundle state) {
        state.putInt("page", page);
        updater.save(state);
        super.onSaveInstanceState(state);
    }

    @Override protected void onActivityResult(int request, int result, Intent data) {
        super.onActivityResult(request, result, data);
        updater.onActivityResult(request);
    }

    @Override public void finish() {
        super.finish();
        overridePendingTransition(android.R.anim.fade_in, android.R.anim.fade_out);
    }

    private boolean isWide() {
        var m = getResources().getDisplayMetrics();
        return m.widthPixels > m.heightPixels && m.widthPixels >= dp(560);
    }

    private void draw() {
        boolean wide = isWide();
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(BACKGROUND);
        root.setPadding(dp(wide ? 22 : 20), dp(wide ? 8 : 12), dp(wide ? 22 : 20), 0);
        setContentView(root);
        LinearLayout header = new LinearLayout(this);
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.setMinimumHeight(dp(wide ? 44 : 52));
        IconButton back = new IconButton(this);
        GradientDrawable backShape = new GradientDrawable();
        backShape.setShape(GradientDrawable.OVAL);
        backShape.setColor(PANEL);
        back.setBackground(new android.graphics.drawable.RippleDrawable(ColorStateList.valueOf(0x33ffffff), backShape, null));
        back.show(IconButton.Icon.BACK, getString(R.string.back), TEXT);
        back.setOnClickListener(v -> finish());
        int backSz = dp(wide ? 38 : 44);
        header.addView(back, new LinearLayout.LayoutParams(backSz, backSz));
        TextView heading = label(getString(R.string.settings), wide ? 20 : 22, TEXT, true);
        heading.setPadding(dp(12), 0, 0, 0);
        header.addView(heading, new LinearLayout.LayoutParams(0, -2, 1));

        int tabH = dp(wide ? 34 : 40);
        FrameLayout tabsWrap = new FrameLayout(this);
        tabsWrap.setBackground(round(PANEL, 16));
        tabsWrap.setPadding(dp(4), dp(4), dp(4), dp(4));
        tabIndicator = new View(this);
        tabIndicator.setBackground(round(ACCENT, 12));
        tabsWrap.addView(tabIndicator, new FrameLayout.LayoutParams(0, tabH));
        LinearLayout tabs = new LinearLayout(this);
        String[] names = {getString(R.string.preferences), getString(R.string.updates), getString(R.string.about), getString(R.string.storage)};
        tabLabels = new TextView[names.length];
        tabSlotWidth = 0;
        for (int i = 0; i < names.length; i++) {
            int target = i;
            boolean active = page == i;
            TextView button = label(names[i], wide ? 13 : 14, active ? 0xff20180f : MUTED, true);
            button.setSingleLine(true);
            button.setEllipsize(android.text.TextUtils.TruncateAt.END);
            button.setGravity(Gravity.CENTER);
            button.setBackground(new android.graphics.drawable.RippleDrawable(ColorStateList.valueOf(0x33ffffff),
                    null, round(0xffffffff, 12)));
            button.setOnClickListener(v -> switchPage(target));
            tabLabels[i] = button;
            tabs.addView(button, new LinearLayout.LayoutParams(0, tabH, 1));
        }
        tabsWrap.addView(tabs, new FrameLayout.LayoutParams(-1, tabH));
        tabsWrap.addOnLayoutChangeListener((v, l, t, r, b, ol, ot, or, ob) -> {
            int inner = (r - l) - v.getPaddingLeft() - v.getPaddingRight();
            int slot = inner / names.length;
            if (slot > 0 && slot != tabSlotWidth) {
                tabSlotWidth = slot;
                FrameLayout.LayoutParams lp = (FrameLayout.LayoutParams) tabIndicator.getLayoutParams();
                lp.width = slot;
                tabIndicator.setLayoutParams(lp);
                tabIndicator.setTranslationX(page * slot);
            }
        });
        if (wide) {
            header.addView(tabsWrap, new LinearLayout.LayoutParams(dp(376), -2));
            root.addView(header);
        } else {
            root.addView(header);
            LinearLayout.LayoutParams tabParams = new LinearLayout.LayoutParams(-1, -2);
            tabParams.topMargin = dp(14);
            root.addView(tabsWrap, tabParams);
        }
        scroller = new ScrollView(this);
        scroller.setVerticalScrollBarEnabled(false);
        root.addView(scroller, new LinearLayout.LayoutParams(-1, 0, 1));
        content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(0, dp(wide ? 4 : 8), 0, dp(24));
        if (wide) {
            int maxW = Math.min(getResources().getDisplayMetrics().widthPixels - dp(44), dp(620));
            FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(maxW, -2);
            lp.gravity = Gravity.CENTER_HORIZONTAL;
            scroller.addView(content, lp);
        } else {
            scroller.addView(content);
        }
        renderPage(0);
    }

    private void switchPage(int target) {
        if (target == page) return;
        int dir = target > page ? 1 : -1;
        page = target;
        if (tabLabels != null) {
            for (int i = 0; i < tabLabels.length; i++) {
                tabLabels[i].setTextColor(i == page ? 0xff20180f : MUTED);
            }
        }
        if (tabIndicator != null && tabSlotWidth > 0) {
            if (ValueAnimator.areAnimatorsEnabled()) {
                tabIndicator.animate().translationX(page * tabSlotWidth).setDuration(240).setInterpolator(EASE_OUT).start();
            } else {
                tabIndicator.setTranslationX(page * tabSlotWidth);
            }
        }
        renderPage(dir);
    }

    private void renderPage(int slideDir) {
        content.removeAllViews();
        scroller.scrollTo(0, 0);
        switch (page) {
            case 1 -> versions();
            case 2 -> about();
            case 3 -> data();
            default -> preferences();
        }
        if (slideDir != 0 && ValueAnimator.areAnimatorsEnabled()) {
            content.animate().cancel();
            content.setAlpha(0f);
            content.setTranslationX(slideDir * dp(24));
            content.animate().alpha(1f).translationX(0f).setDuration(220).setInterpolator(EASE_OUT).start();
        }
    }

    private String repeatCount(long count) {
        return getResources().getQuantityString(R.plurals.repeat_count, (int) Math.min(count, Integer.MAX_VALUE), count);
    }

    private void preferences() {
        row(navCard(getString(R.string.language), AppLanguage.isEnglish(this) ? "English" : "简体中文", () ->
                new AlertDialog.Builder(this).setTitle(R.string.language)
                        .setSingleChoiceItems(new String[]{"简体中文", "English"},
                                AppLanguage.isEnglish(this) ? 1 : 0, (dialog, which) -> {
                                    dialog.dismiss();
                                    AppLanguage.select(this, which == 0 ? AppLanguage.CHINESE : AppLanguage.ENGLISH);
                                }).setNegativeButton(R.string.cancel, null).show()), 14);
        group(getString(R.string.play));
        preference(getString(R.string.remember_playback_position), Preferences.HISTORY_ENABLED, true,
                getString(R.string.show_your_last_song_and_ask_before));
        group(getString(R.string.download_2));
        preference(getString(R.string.download_on_unmetered_networks_only), Preferences.UNMETERED_DOWNLOADS, false,
                getString(R.string.applies_to_new_downloads_and_manual_retries));
        group(getString(R.string.privacy));
        preference(getString(R.string.send_anonymous_error_counts), Telemetry.ENABLED, false,
                getString(R.string.send_daily_totals_for_playback_and_download));
    }

    private void data() {
        group(getString(R.string.cache_usage));
        LinearLayout cacheCard = card();
        TextView totalView = label(getString(R.string.calculating_cache_usage), 20, ACCENT, true);
        cacheCard.addView(totalView);
        TextView detailView = label("", 13, MUTED, false);
        detailView.setLineSpacing(dp(4), 1f);
        LinearLayout.LayoutParams detailParams = new LinearLayout.LayoutParams(-1, -2);
        detailParams.topMargin = dp(8);
        cacheCard.addView(detailView, detailParams);
        TextView note = label(getString(R.string.cache_rebuilds_as_needed_offline_downloads_their), 12, 0x99b2adb5, false);
        note.setLineSpacing(dp(3), 1f);
        LinearLayout.LayoutParams noteParams = new LinearLayout.LayoutParams(-1, -2);
        noteParams.topMargin = dp(10);
        cacheCard.addView(note, noteParams);
        TextView clearBtn = action(getString(R.string.clear_selected_caches), () -> chooseCache(totalView, detailView), false);
        clearBtn.setBackground(new android.graphics.drawable.RippleDrawable(ColorStateList.valueOf(0x33ffffff),
                round(0x1affffff, 12), null));
        LinearLayout.LayoutParams clearParams = new LinearLayout.LayoutParams(-1, -2);
        clearParams.topMargin = dp(14);
        cacheCard.addView(clearBtn, clearParams);
        row(cacheCard, 10);
        measureCache(totalView, detailView, new boolean[3], false);

        group(getString(R.string.playback_statistics));
        LinearLayout statsCard = card();
        statsCard.setBackground(new android.graphics.drawable.RippleDrawable(ColorStateList.valueOf(0x33ffffff),
                round(PANEL, 16), null));
        LinearLayout statsTop = new LinearLayout(this);
        statsTop.setGravity(Gravity.CENTER_VERTICAL);
        statsTop.addView(label(getString(R.string.song_repeat_counts), 16, TEXT, true), new LinearLayout.LayoutParams(0, -2, 1));
        statsTop.addView(label("›", 20, ACCENT, true));
        statsCard.addView(statsTop);
        TextView statsNote = label(getString(R.string.each_automatic_repeat_of_a_single_song), 13, MUTED, false);
        statsNote.setLineSpacing(dp(2), 1f);
        LinearLayout.LayoutParams statsNoteParams = new LinearLayout.LayoutParams(-1, -2);
        statsNoteParams.topMargin = dp(6);
        statsCard.addView(statsNote, statsNoteParams);
        statsCard.setOnClickListener(v -> loops());
        row(statsCard, 10);
    }

    private void chooseCache(TextView totalView, TextView detailView) {
        boolean[] checked = new boolean[3];
        new AlertDialog.Builder(this).setTitle(getString(R.string.choose_caches_to_clear))
                .setMultiChoiceItems(new String[]{getString(R.string.streaming_audio), getString(R.string.album_artwork), getString(R.string.generated_share_images)}, checked,
                        (dialog, which, selected) -> checked[which] = selected)
                .setNegativeButton(getString(R.string.cancel), null)
                .setPositiveButton(getString(R.string.clear), (dialog, which) -> {
                    if (checked[0] || checked[1] || checked[2]) measureCache(totalView, detailView, checked, true);
                }).show();
    }

    private void measureCache(TextView totalView, TextView detailView, boolean[] clear, boolean report) {
        storage.execute(() -> {
            try {
                PlaybackCache audio = PlaybackCache.get(this);
                PlaybackCache.Usage streams = clear[0] ? audio.clear() : audio.usage();
                Artwork covers = Artwork.get(this);
                long coverBytes = clear[1] ? covers.clearTemporary() : covers.temporaryBytes();
                long imageBytes = ShareImages.usage(this, clear[2]);
                String headline = getString(R.string.total) + formatBytes(streams.bytes() + coverBytes + imageBytes);
                String breakdown = (getString(R.string.streaming_audio_2) + formatBytes(streams.bytes())
                        + getString(R.string.album_artwork_2) + formatBytes(coverBytes)
                        + getString(R.string.share_images) + formatBytes(imageBytes)
                        + (streams.inUse() > 0 ? getString(R.string.in_use_by_playback) + formatBytes(streams.inUse()) : "")).trim();
                runOnUiThread(() -> {
                    if (isDestroyed() || !totalView.isAttachedToWindow()) return;
                    totalView.setText(headline);
                    detailView.setText(breakdown);
                    if (report) Toast.makeText(this, streams.inUse() > 0 && clear[0]
                            ? getString(R.string.audio_in_use_was_kept_you_can) : getString(R.string.cache_usage_updated),
                            Toast.LENGTH_SHORT).show();
                });
            } catch (Exception e) {
                runOnUiThread(() -> {
                    totalView.setText(getString(R.string.cache_usage_is_unavailable_try_again));
                    detailView.setText("");
                });
            }
        });
    }

    private String formatBytes(long bytes) { return Formatter.formatShortFileSize(this, bytes); }

    private void loops() {
        var stats = Library.get(this).loopStats();
        long total = 0;
        String[] rows = new String[stats.size()];
        for (int i = 0; i < stats.size(); i++) {
            var stat = stats.get(i);
            total += stat.count();
            rows[i] = stat.label() + "  ·  " + repeatCount(stat.count());
        }
        AlertDialog.Builder dialog = new AlertDialog.Builder(this)
                .setTitle(getString(R.string.single_track_repeats) + repeatCount(total)).setPositiveButton(getString(R.string.close), null);
        if (stats.isEmpty()) dialog.setMessage(getString(R.string.no_repeats_recorded));
        else dialog.setItems(rows, null).setNeutralButton(getString(R.string.clear_statistics), (d, which) ->
                new AlertDialog.Builder(this).setTitle(getString(R.string.clear_repeat_counts)).setNegativeButton(getString(R.string.cancel), null)
                        .setPositiveButton(getString(R.string.clear_all), (confirm, action) -> Library.get(this).clearLoopStats()).show());
        dialog.show();
    }

    private void versions() {
        var current = UpdateClient.installed(this, 0);
        LinearLayout hero = card();
        hero.addView(label(getString(R.string.current_version) + current.versionName, 20, TEXT, true));
        TextView meta = label(getString(R.string.build) + UpdateClient.versionCode(current) + getString(R.string.stable_channel), 13, MUTED, false);
        LinearLayout.LayoutParams metaParams = new LinearLayout.LayoutParams(-1, -2);
        metaParams.topMargin = dp(5);
        hero.addView(meta, metaParams);
        TextView checkBtn = action(getString(R.string.check_for_updates), () -> updater.check(true), true);
        LinearLayout.LayoutParams btnParams = new LinearLayout.LayoutParams(-1, -2);
        btnParams.topMargin = dp(16);
        hero.addView(checkBtn, btnParams);
        row(hero, 14);
        preference(getString(R.string.check_for_updates_at_startup), Preferences.CHECK_UPDATES, true,
                getString(R.string.checks_once_a_day_and_alerts_you));
        preference(getString(R.string.download_available_updates_automatically), Preferences.DOWNLOAD_UPDATES, false,
                getString(R.string.downloads_on_unmetered_networks_android_confirms_installation));
    }

    private void about() {
        infoCard(getString(R.string.siren_offline_player),
                getString(R.string.an_independent_third_party_music_client_hypergryph), 14);
        infoCard(getString(R.string.copyright),
                getString(R.string.rights_in_songs_recordings_compositions_lyrics_album)
                        + getString(R.string.audio_and_artwork_are_sourced_from_the), 10);
        infoCard(getString(R.string.terms_of_use_and_disclaimer),
                getString(R.string.follow_applicable_law_the_source_site_s)
                        + getString(R.string.obtain_permission_before_copying_distributing_publicly_playing) + "\n\n"
                        + getString(R.string.catalog_access_streaming_and_downloads_depend_on)
                        + getString(R.string.playback_history_favorites_repeat_counts_and_offline)
                        + getString(R.string.version_checks_contact_the_update_server_anonymous), 10);
        row(navCard(getString(R.string.visit_monster_siren_records), "", () -> open(Catalog.ORIGIN)), 14);
        row(navCard(getString(R.string.read_the_copyright_law_of_china), "",
                () -> open("https://www.ncac.gov.cn/xxfb/flfg/flfg_532/202103/t20210309_50530.html")), 10);
    }

    private void open(String address) {
        try {
            startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(address)));
        } catch (android.content.ActivityNotFoundException e) {
            android.widget.Toast.makeText(this, getString(R.string.no_app_can_open_this_link), android.widget.Toast.LENGTH_SHORT).show();
        }
    }

    private void preference(String name, String key, boolean fallback, String description) {
        var prefs = Preferences.of(this);
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackground(new android.graphics.drawable.RippleDrawable(ColorStateList.valueOf(0x33ffffff),
                round(PANEL, 16), null));
        card.setPadding(dp(16), dp(8), dp(14), dp(14));
        Switch control = new Switch(this);
        control.setText(name);
        control.setTextColor(TEXT);
        control.setTextSize(16);
        control.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        control.setMinHeight(dp(48));
        int[][] states = {new int[]{android.R.attr.state_checked}, new int[]{}};
        control.setThumbTintList(new ColorStateList(states, new int[]{ACCENT, MUTED}));
        control.setTrackTintList(new ColorStateList(states, new int[]{0x80f0bc84, 0x40ffffff}));
        control.setChecked(prefs.getBoolean(key, fallback));
        control.setOnCheckedChangeListener((button, checked) -> {
            if (Telemetry.ENABLED.equals(key)) Telemetry.setEnabled(this, checked);
            else prefs.edit().putBoolean(key, checked).apply();
            if (Preferences.HISTORY_ENABLED.equals(key) && !checked) PlaybackMemory.clear(this);
        });
        card.addView(control);
        TextView detail = label(description, 13, MUTED, false);
        detail.setLineSpacing(dp(2), 1f);
        detail.setPadding(0, 0, dp(52), 0);
        card.addView(detail);
        card.setOnClickListener(v -> control.toggle());
        row(card, 10);
    }

    private LinearLayout card() {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setBackground(round(PANEL, 16));
        box.setPadding(dp(16), dp(16), dp(16), dp(16));
        return box;
    }

    private void infoCard(String title, String body, int topMargin) {
        LinearLayout box = card();
        box.addView(label(title, 14, ACCENT, true));
        TextView detail = label(body, 14, MUTED, false);
        detail.setLineSpacing(dp(4), 1f);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, -2);
        params.topMargin = dp(8);
        box.addView(detail, params);
        row(box, topMargin);
    }

    private LinearLayout navCard(String title, String value, Runnable onClick) {
        LinearLayout box = new LinearLayout(this);
        box.setGravity(Gravity.CENTER_VERTICAL);
        box.setMinimumHeight(dp(54));
        box.setPadding(dp(16), dp(12), dp(16), dp(12));
        box.setBackground(new android.graphics.drawable.RippleDrawable(ColorStateList.valueOf(0x33ffffff),
                round(PANEL, 16), null));
        box.addView(label(title, 15, TEXT, true), new LinearLayout.LayoutParams(0, -2, 1));
        if (!value.isEmpty()) {
            TextView val = label(value, 14, ACCENT, true);
            val.setPadding(dp(8), 0, dp(8), 0);
            box.addView(val);
        }
        box.addView(label("›", 20, MUTED, true));
        box.setOnClickListener(v -> onClick.run());
        return box;
    }

    private GradientDrawable round(int color, int radius) {
        GradientDrawable drawable = new GradientDrawable();
        drawable.setColor(color);
        drawable.setCornerRadius(dp(radius));
        return drawable;
    }

    private void group(String text) { row(label(text, 13, ACCENT, true), 24); }
    private void paragraph(String text) {
        TextView view = label(text, 14, MUTED, false);
        view.setLineSpacing(dp(3), 1f);
        row(view, 8);
    }

    private TextView label(String text, int size, int color, boolean bold) {
        TextView view = new TextView(this);
        view.setText(text);
        view.setTextColor(color);
        view.setTextSize(size);
        if (bold) view.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        return view;
    }

    private TextView action(String title, Runnable onClick, boolean selected) {
        TextView button = label(title, 15, selected ? 0xff20180f : TEXT, true);
        button.setGravity(Gravity.CENTER);
        button.setMinHeight(dp(48));
        button.setBackground(new android.graphics.drawable.RippleDrawable(ColorStateList.valueOf(0x33ffffff),
                round(selected ? ACCENT : PANEL, 14), null));
        button.setOnClickListener(v -> onClick.run());
        return button;
    }

    private void row(android.view.View view, int margin) {
        LinearLayout.LayoutParams size = new LinearLayout.LayoutParams(-1, -2);
        size.topMargin = dp(margin);
        content.addView(view, size);
    }

    private int dp(int value) { return (int) (value * getResources().getDisplayMetrics().density + 0.5f); }
}

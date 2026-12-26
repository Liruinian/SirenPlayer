package com.siren.offline;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ClipData;
import android.content.Intent;
import android.graphics.BitmapFactory;
import android.net.Uri;
import android.widget.ImageView;
import android.widget.Toast;
import androidx.core.content.FileProvider;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Executor;

final class TrackShare {
    private static final int MAX_LYRIC_LINES = 6;
    private final Activity activity;
    private final Executor executor;
    private final Catalog.Track track;
    private final String coverUrl;
    private final String link;
    private final Library library;
    private final boolean localOnly;

    TrackShare(Activity activity, Executor executor, Catalog.Track track, String coverUrl, boolean localOnly) {
        this.activity = activity;
        this.executor = executor;
        this.track = track;
        this.coverUrl = coverUrl;
        this.localOnly = localOnly;
        library = Library.get(activity);
        link = Catalog.ORIGIN + "/music/" + Uri.encode(track.id());
    }

    void choose(Runnable download) {
        String[] types = {activity.getString(R.string.track_link), activity.getString(R.string.track_card), activity.getString(R.string.lyric_image), activity.getString(R.string.original_audio)};
        new AlertDialog.Builder(activity).setTitle(activity.getString(R.string.share_2) + track.name()).setItems(types, (dialog, index) -> {
            switch (index) {
                case 0 -> share(new Intent(Intent.ACTION_SEND).setType("text/plain")
                        .putExtra(Intent.EXTRA_TEXT, track.name() + "\n" + link));
                case 1 -> cardOptions();
                case 2 -> chooseLyrics();
                case 3 -> audio(download);
            }
        }).setNegativeButton(activity.getString(R.string.cancel), null).show();
    }

    private void cardOptions() {
        boolean[] options = {true, true, true};
        AlertDialog dialog = new AlertDialog.Builder(activity).setTitle(activity.getString(R.string.choose_what_to_include))
                .setMultiChoiceItems(new String[]{activity.getString(R.string.album_cover), activity.getString(R.string.track_and_artist), activity.getString(R.string.official_link_qr_code)}, options,
                        (d, index, checked) -> options[index] = checked)
                .setNegativeButton(activity.getString(R.string.cancel), null).setPositiveButton(activity.getString(R.string.preview), null).show();
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            if (!options[0] && !options[1] && !options[2]) {
                toast(activity.getString(R.string.choose_at_least_one_item));
                return;
            }
            dialog.dismiss();
            render(options[0], options[1], options[2], null);
        });
    }

    private void audio(Runnable download) {
        File file = library.local(track.id());
        if (file == null) {
            new AlertDialog.Builder(activity).setTitle(activity.getString(R.string.download_the_original_audio_first))
                    .setMessage(activity.getString(R.string.when_the_download_finishes_use_the_android))
                    .setNegativeButton(activity.getString(R.string.cancel), null).setPositiveButton(activity.getString(R.string.download_2), (dialog, which) -> download.run())
                    .show();
            return;
        }
        new AlertDialog.Builder(activity).setTitle(track.name())
                .setMessage(R.string.confirm_audio_share)
                .setNegativeButton(R.string.cancel, null)
                .setPositiveButton(R.string.share_3, (dialog, which) -> sendAudio(file))
                .show();
    }

    private void sendAudio(File file) {
        String extension = file.getName().substring(file.getName().lastIndexOf('.') + 1);
        String mime = switch (extension) {
            case "wav" -> "audio/wav";
            case "mp3" -> "audio/mpeg";
            case "flac" -> "audio/flac";
            case "m4a" -> "audio/mp4";
            case "ogg" -> "audio/ogg";
            default -> "audio/*";
        };
        String title = track.name().replace('/', '_').replace('\\', '_');
        sendFile(file, title + "." + extension, mime);
    }

    private void chooseLyrics() {
        load(() -> {
            String lyrics;
            try {
                lyrics = Artwork.get(activity).lyric(track.id(), localOnly);
            } catch (LyricCache.OfflineMiss e) {
                throw new IOException(activity.getString(R.string.lyrics_not_cached), e);
            } catch (IOException e) {
                throw new IOException(activity.getString(R.string.could_not_load_lyrics), e);
            }
            List<String> lines = Lyrics.lines(lyrics);
            activity.runOnUiThread(() -> {
                if (!alive()) return;
                if (lines.isEmpty()) toast(activity.getString(R.string.this_song_has_no_available_lyrics));
                else showLines(lines);
            });
        }, activity.getString(R.string.loading_lyrics));
    }

    private void showLines(List<String> lines) {
        boolean[] selected = new boolean[lines.size()];
        AlertDialog dialog = new AlertDialog.Builder(activity).setTitle(activity.getString(R.string.choose_up_to_6_lines))
                .setMultiChoiceItems(lines.toArray(new String[0]), selected, (box, which, checked) -> selected[which] = checked)
                .setNegativeButton(activity.getString(R.string.cancel), null).setPositiveButton(activity.getString(R.string.preview), null).show();
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            List<String> excerpt = new ArrayList<>();
            for (int i = 0; i < selected.length; i++) if (selected[i]) excerpt.add(lines.get(i));
            if (excerpt.isEmpty() || excerpt.size() > MAX_LYRIC_LINES) {
                toast(activity.getString(R.string.choose_1_6_lines_of_lyrics));
                return;
            }
            dialog.dismiss();
            render(false, true, true, String.join("\n", excerpt));
        });
    }

    private void render(boolean showCover, boolean showTitle, boolean qr, String excerpt) {
        load(() -> {
            var cover = showCover ? Artwork.get(activity).forShare(coverUrl, localOnly) : null;
            if (showCover && cover == null) throw new java.io.IOException(activity.getString(R.string.could_not_load_the_cover_try_again));
            File file = ShareImages.render(activity, track, cover, showTitle, qr ? link : null, excerpt);
            BitmapFactory.Options options = new BitmapFactory.Options();
            options.inSampleSize = 2;
            var preview = BitmapFactory.decodeFile(file.getPath(), options);
            activity.runOnUiThread(() -> {
                if (!alive()) return;
                ImageView view = new ImageView(activity);
                view.setAdjustViewBounds(true);
                view.setImageBitmap(preview);
                var dm = activity.getResources().getDisplayMetrics();
                boolean wide = dm.widthPixels > dm.heightPixels;
                android.widget.ScrollView scroll = new android.widget.ScrollView(activity);
                if (wide) {
                    int pad = (int) (12 * dm.density + 0.5f);
                    scroll.setPadding(pad, pad, pad, pad);
                    int maxW = Math.min((int) (dm.widthPixels * 0.42f), (int) (260 * dm.density + 0.5f));
                    android.widget.FrameLayout.LayoutParams lp = new android.widget.FrameLayout.LayoutParams(
                            maxW, android.view.ViewGroup.LayoutParams.WRAP_CONTENT, android.view.Gravity.CENTER_HORIZONTAL);
                    scroll.addView(view, lp);
                } else {
                    scroll.addView(view, new android.widget.ScrollView.LayoutParams(
                            android.view.ViewGroup.LayoutParams.MATCH_PARENT, android.view.ViewGroup.LayoutParams.WRAP_CONTENT));
                }
                new AlertDialog.Builder(activity).setTitle(activity.getString(R.string.share_image_preview)).setView(scroll)
                        .setNegativeButton(activity.getString(R.string.back), null).setPositiveButton(activity.getString(R.string.share_3), (dialog, which) ->
                                sendFile(file, excerpt == null ? activity.getString(R.string.track_card_png) : activity.getString(R.string.lyric_image_png), "image/png")).show();
            });
        }, activity.getString(R.string.generating_share_image));
    }

    private void sendFile(File file, String name, String mime) {
        try {
            if (!file.isFile()) throw new java.io.IOException(activity.getString(R.string.the_file_was_cleared_generate_or_download));
            Uri uri = FileProvider.getUriForFile(activity, activity.getPackageName() + ".updates", file, name);
            Intent send = new Intent(Intent.ACTION_SEND).setType(mime).putExtra(Intent.EXTRA_STREAM, uri)
                    .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            send.setClipData(ClipData.newRawUri(name, uri));
            share(send);
        } catch (Exception e) {
            toast(e.getMessage() == null ? activity.getString(R.string.could_not_share_the_file) : e.getMessage());
        }
    }

    private void share(Intent send) {
        try {
            activity.startActivity(Intent.createChooser(send, activity.getString(R.string.share_track)));
        } catch (android.content.ActivityNotFoundException e) {
            toast(activity.getString(R.string.no_app_can_handle_this_share));
        }
    }

    private boolean alive() { return !activity.isFinishing() && !activity.isDestroyed(); }

    private void toast(String text) { Toast.makeText(activity, text, Toast.LENGTH_SHORT).show(); }

    private void load(ShareTask task, String message) {
        toast(message);
        executor.execute(() -> {
            try {
                task.run();
            } catch (Exception e) {
                activity.runOnUiThread(() -> {
                    if (alive()) toast(e.getMessage() == null ? activity.getString(R.string.could_not_generate_the_share) : e.getMessage());
                });
            }
        });
    }

    private interface ShareTask { void run() throws Exception; }
}

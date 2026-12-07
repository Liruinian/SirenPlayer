package com.siren.offline;

import android.app.PendingIntent;
import android.content.Intent;
import android.net.Uri;
import android.os.SystemClock;
import android.os.Handler;
import android.os.Looper;

import androidx.annotation.Nullable;
import androidx.media3.common.AudioAttributes;
import androidx.media3.common.C;
import androidx.media3.common.MediaItem;
import androidx.media3.common.PlaybackException;
import androidx.media3.common.Player;
import androidx.media3.common.util.UnstableApi;
import androidx.media3.datasource.DataSource;
import androidx.media3.datasource.DefaultDataSource;
import androidx.media3.datasource.DefaultHttpDataSource;
import androidx.media3.datasource.ResolvingDataSource;
import androidx.media3.exoplayer.ExoPlayer;
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory;
import androidx.media3.session.MediaSession;
import androidx.media3.session.MediaSessionService;

import java.io.File;
import java.util.concurrent.ConcurrentHashMap;

@UnstableApi
public final class PlaybackService extends MediaSessionService {
    private record Resolved(Uri uri, long time) {}

    private final ConcurrentHashMap<String, Resolved> urls = new ConcurrentHashMap<>();
    private MediaSession session;
    private ExoPlayer player;
    private String retriedId;
    private PlaybackMemory memory;
    private final Handler historyHandler = new Handler(Looper.getMainLooper());
    private final Runnable historyTick = new Runnable() {
        @Override public void run() {
            if (player.isPlaying()) saveHistory();
            historyHandler.postDelayed(this, 3_000);
        }
    };

    private void saveHistory() {
        if (player != null) memory.write(player.getCurrentMediaItem(), player.getCurrentPosition(),
                player.getPlaybackState() == Player.STATE_ENDED);
    }

    @Override public void onCreate() {
        super.onCreate();
        Library library = Library.get(this);
        memory = new PlaybackMemory(this);
        DefaultHttpDataSource.Factory http = new DefaultHttpDataSource.Factory()
                .setConnectTimeoutMs(12000).setReadTimeoutMs(18000);
        DataSource.Factory online = new ResolvingDataSource.Factory(http, spec -> {
            String id = spec.key == null ? spec.uri.getLastPathSegment() : spec.key;
            Resolved cached = urls.get(id);
            if (cached == null || SystemClock.elapsedRealtime() - cached.time() >= 5 * 60_000) {
                cached = new Resolved(Catalog.source(id).audio(), SystemClock.elapsedRealtime());
                urls.put(id, cached);
            }
            return spec.withUri(cached.uri());
        });

        DataSource.Factory cached = PlaybackCache.get(this).factory(online);
        DataSource.Factory source = new ResolvingDataSource.Factory(new DefaultDataSource.Factory(this, cached), spec -> {
            boolean localOnly = "siren-local".equals(spec.uri.getScheme());
            if (!localOnly && !"siren".equals(spec.uri.getScheme())) return spec;
            String id = spec.uri.getLastPathSegment();
            File local = library.local(id);
            if (local != null) return spec.withUri(Uri.fromFile(local));
            if (localOnly) throw new java.io.FileNotFoundException(this.getString(R.string.the_offline_audio_file_is_missing));
            return spec.buildUpon().setKey(id).build();
        });

        player = new ExoPlayer.Builder(this)
                .setMediaSourceFactory(new DefaultMediaSourceFactory(source))
                .setAudioAttributes(new AudioAttributes.Builder().setUsage(C.USAGE_MEDIA)
                        .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC).build(), true)
                .setHandleAudioBecomingNoisy(true)
                .build();
        player.addListener(new Player.Listener() {
            @Override public void onEvents(Player player, Player.Events events) {
                if (events.containsAny(Player.EVENT_MEDIA_ITEM_TRANSITION, Player.EVENT_POSITION_DISCONTINUITY,
                        Player.EVENT_IS_PLAYING_CHANGED, Player.EVENT_PLAYBACK_STATE_CHANGED)) saveHistory();
            }

            @Override public void onMediaItemTransition(@Nullable MediaItem item, int reason) {
                if (item == null) return;
                if (!item.mediaId.equals(retriedId)) retriedId = null;
                if (reason == Player.MEDIA_ITEM_TRANSITION_REASON_REPEAT
                        && player.getRepeatMode() == Player.REPEAT_MODE_ONE) {
                    library.recordLoop(item.mediaId);
                }
            }

            @Override public void onPlayerError(PlaybackException error) {
                MediaItem item = player.getCurrentMediaItem();
                if (item == null) return;
                urls.remove(item.mediaId);
                if (error.errorCode == PlaybackException.ERROR_CODE_IO_BAD_HTTP_STATUS
                        && !item.mediaId.equals(retriedId)) {
                    retriedId = item.mediaId;
                    player.prepare();
                } else {
                    Telemetry.record(PlaybackService.this, Telemetry.PLAYBACK_ERROR);
                }
            }
        });
        PendingIntent open = PendingIntent.getActivity(this, 0, new Intent(this, MainActivity.class)
                .putExtra("player", true), PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
        session = new MediaSession.Builder(this, player).setSessionActivity(open).build();
        historyHandler.postDelayed(historyTick, 3_000);
    }

    @Nullable @Override public MediaSession onGetSession(MediaSession.ControllerInfo controllerInfo) {
        return session;
    }

    @Override public void onDestroy() {
        historyHandler.removeCallbacksAndMessages(null);
        saveHistory();
        if (session != null) session.release();
        if (player != null) player.release();
        urls.clear();
        super.onDestroy();
    }
}



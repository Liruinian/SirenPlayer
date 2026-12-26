package com.siren.offline;

import android.Manifest;
import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.ObjectAnimator;
import android.animation.ValueAnimator;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.ComponentName;
import android.content.Context;
import com.siren.offline.IconButton.Icon;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.res.ColorStateList;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.Editable;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.util.LruCache;
import android.view.GestureDetector;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.AccelerateDecelerateInterpolator;
import android.view.animation.PathInterpolator;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.*;

import androidx.media3.common.C;
import androidx.media3.common.Format;
import androidx.media3.common.MimeTypes;
import androidx.media3.common.Tracks;
import androidx.media3.common.MediaItem;
import androidx.media3.common.MediaMetadata;
import androidx.media3.common.Player;
import androidx.media3.common.util.UnstableApi;
import androidx.media3.session.MediaController;
import androidx.media3.session.SessionToken;

import com.google.common.util.concurrent.ListenableFuture;
import com.google.common.util.concurrent.MoreExecutors;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

@androidx.annotation.OptIn(markerClass = UnstableApi.class)
public final class MainActivity extends Activity {
    private static final int ALBUMS = 0;
    private static final int OFFLINE = 2;
    private static final int FAVORITES = 3;
    private static final int BACKGROUND = 0xff11131a;
    private static final int PANEL = 0xff21252f;
    private static final int TEXT = 0xfff4eee8;
    private static final int MUTED = 0xffb2adb5;
    private static final int ACCENT = 0xfff0bc84;
    private static final int DARK_ACCENT = 0xff20180f;
    private static final int RIPPLE = 0x33ffffff;
    private static final int HIGHLIGHT = 0xff1a1d26;
    private static final PathInterpolator EASE_OUT = new PathInterpolator(0.22f, 1f, 0.36f, 1f);
    private static final AccelerateDecelerateInterpolator EASE_IN_OUT = new AccelerateDecelerateInterpolator();

    private final Handler main = new Handler(Looper.getMainLooper());
    private final ExecutorService network = Executors.newFixedThreadPool(2);
    private DownloadObserver downloadObserver;
    private final Set<String> loadedDetails = new HashSet<>();
    private final Set<String> pendingDetails = new HashSet<>();
    private final List<Object> rows = new ArrayList<>();
    private Library library;
    private Artwork artwork;
    private ListenableFuture<MediaController> future;
    private MediaController controller;
    private PlaybackMemory memory;
    private UpdateUi updater;
    private boolean resumePrompted;
    private Map<String, Catalog.Album> albums;
    private Map<String, Library.Download> downloads = Collections.emptyMap();
    private List<Catalog.Track> offlineTracks;
    private boolean rescheduled;
    private Set<String> favorites;
    private final Set<String> selected = new LinkedHashSet<>();
    private boolean selecting, albumOffline;
    private LinearLayout selectionBar;
    private TextView selectAll, batchDownload, batchFavorite, batchRemove;

    private record ListPosition(String id, int index, int offset) {}
    private final LruCache<String, ListPosition> positions = new LruCache<>(32);
    private String boundPage;

    private FrameLayout stageRoot;
    private LinearLayout root;
    private LinearLayout playerLayer;
    private FrameLayout listHost;
    private AbsListView list;
    private Rows adapter;
    private TextView headerTitle;
    private View tabIndicator;
    private TextView[] tabLabels;
    private int tabSlotWidth;
    private EditText searchInput;
    private boolean suppressSearch;
    private LinearLayout statusRow, quickActions, emptyState;
    private ImageView emptyIcon;
    private TextView emptyText;
    private TextView status;
    private IconButton refresh;
    private LinearLayout mini;
    private ProgressBar miniProgress;
    private IconButton clearSearch;
    private String playingId = "", playingAlbum = "";
    private boolean playingNow;
    private TextView miniTitle, miniArtist;
    private IconButton miniToggle, miniNext;
    private PlaybackMotion miniMotion;
    private ImageView miniCover;
    private TextView playerAlbum, playerTitle, playerArtist, playerTime, playerTotal;
    private IconButton playerToggle, shuffle, repeat, playerDownload, playerLyrics, playerFavorite;
    private TextView playerDownloadLabel, playerLyricsLabel;
    private PlaybackMotion playerMotion;
    private ImageView playerCover;
    private int playerCoverSize;
    private FrameLayout lyricsPanel;
    private ScrollView lyricsScroll;
    private LinearLayout lyricsContainer;
    private TextView lyricsEmpty;
    private final List<Lyrics.Line> lyricLines = new ArrayList<>();
    private final List<TextView> lyricViews = new ArrayList<>();
    private String lyricTrackId = "";
    private boolean lyricsOpen, lyricsLoading, lyricLocalOnly;
    private int lyricMessage, lyricRequest;
    private int activeLyric = -1;
    private long lyricManualScrollUntil;
    private ObjectAnimator lyricScrollAnim;
    private long seekTargetPos = -1;
    private long seekTargetUntil;
    private TextView playerQuality;
    private SeekBar seek;
    private String boundMiniCover, boundPlayerCover;
    private int currentStatusColor = BACKGROUND;
    private int libraryTopColor = BACKGROUND;
    private int playerTopColor = BACKGROUND;
    private ValueAnimator colorAnim;
    private boolean seeking, syncing, expanded, coverScaledDown;
    private int tab;
    private String albumId;
    private String query = "";
    private String syncError = "";

    private final Runnable tick = new Runnable() {
        @Override public void run() {
            updatePlayer();
            main.postDelayed(this, expanded && lyricsOpen && playingNow ? 260 : 750);
        }
    };

    @Override protected void attachBaseContext(Context base) {
        super.attachBaseContext(AppLanguage.localized(base));
    }

    @Override protected void onResume() {
        super.onResume();
        if (AppLanguage.needsRefresh(this)) recreate();
    }

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        if (Build.VERSION.SDK_INT >= 28) {
            android.view.WindowManager.LayoutParams wlp = getWindow().getAttributes();
            wlp.layoutInDisplayCutoutMode = android.view.WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES;
            getWindow().setAttributes(wlp);
        }
        library = Library.get(this);
        memory = new PlaybackMemory(this);
        updater = new UpdateUi(this, state);
        Telemetry.ensureScheduled(this);
        artwork = Artwork.get(this);
        downloadObserver = new DownloadObserver(library, this::downloadsChanged);
        albums = library.albums();
        favorites = library.favoriteIds();
        if (state != null) {
            tab = state.getInt("tab");
            albumId = state.getString("album");
            albumOffline = state.getBoolean("albumOffline", tab == OFFLINE);
            query = state.getString("query", "");
            expanded = state.getBoolean("expanded");
            lyricsOpen = state.getBoolean("lyricsOpen");
            selecting = state.getBoolean("selecting");
            ArrayList<String> saved = state.getStringArrayList("selected");
            if (saved != null) selected.addAll(saved);
            Bundle scroll = state.getBundle("positions");
            if (scroll != null) {
                for (String key : scroll.keySet()) {
                    Bundle position = scroll.getBundle(key);
                    if (position != null) positions.put(key, new ListPosition(position.getString("id"),
                            position.getInt("index"), position.getInt("offset")));
                }
            }
        }
        applyIntent(getIntent());
        draw();
        future = new MediaController.Builder(this,
                new SessionToken(this, new ComponentName(this, PlaybackService.class))).buildAsync();
        future.addListener(() -> main.post(() -> {
            if (isDestroyed()) return;
            try {
                controller = future.get();
                controller.addListener(new Player.Listener() {
                    @Override public void onEvents(Player player, Player.Events events) {
                        if (events.contains(Player.EVENT_MEDIA_ITEM_TRANSITION)) {
                            seekTargetPos = -1;
                            lyricManualScrollUntil = 0;
                        }
                        if (events.contains(Player.EVENT_POSITION_DISCONTINUITY)) {
                            lyricManualScrollUntil = 0;
                        }
                        updatePlayer();
                        if (expanded && lyricsOpen && events.containsAny(
                                Player.EVENT_POSITION_DISCONTINUITY, Player.EVENT_MEDIA_ITEM_TRANSITION)) {
                            syncLyricsForPosition(effectivePosition(), true, true);
                        }
                    }
                });
                updatePlayer();
            } catch (Exception e) {
                toast(getString(R.string.could_not_start_the_player));
            }
        }), MoreExecutors.directExecutor());
        if (albums.isEmpty() && tab != OFFLINE) sync();
    }

    @Override protected void onStart() {
        super.onStart();
        downloadObserver.start();
        main.post(tick);
        updater.check(false);
    }

    @Override protected void onActivityResult(int request, int result, Intent data) {
        super.onActivityResult(request, result, data);
        updater.onActivityResult(request);
    }

    @Override protected void onStop() {
        downloadObserver.stop();
        main.removeCallbacks(tick);
        super.onStop();
    }

    @Override protected void onDestroy() {
        if (future != null) MediaController.releaseFuture(future);
        downloadObserver.close();
        network.shutdownNow();
        super.onDestroy();
    }

    @Override protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        boolean wantsPlayer = intent.getBooleanExtra("player", false) && !intent.getBooleanExtra("offline", false);
        if (wantsPlayer && stageRoot != null && !expanded) {
            intent.removeExtra("player");
            openPlayerAnimated();
            return;
        }
        applyIntent(intent);
        draw();
    }

    private void applyIntent(Intent intent) {
        if (intent.getBooleanExtra("offline", false)) {
            tab = OFFLINE;
            selecting = false;
            selected.clear();
            albumId = null;
            query = "";
            expanded = false;
        } else if (intent.getBooleanExtra("player", false)) {
            expanded = true;
        }
        intent.removeExtra("offline");
        intent.removeExtra("player");
    }

    @Override protected void onSaveInstanceState(Bundle state) {
        state.putInt("tab", tab);
        state.putString("album", albumId);
        state.putBoolean("albumOffline", albumOffline);
        state.putString("query", query);
        state.putBoolean("expanded", expanded);
        state.putBoolean("lyricsOpen", lyricsOpen);
        updater.save(state);
        state.putBoolean("selecting", selecting);
        state.putStringArrayList("selected", new ArrayList<>(selected));
        rememberScroll();
        Bundle scroll = new Bundle();
        positions.snapshot().forEach((key, position) -> {
            Bundle saved = new Bundle();
            saved.putString("id", position.id());
            saved.putInt("index", position.index());
            saved.putInt("offset", position.offset());
            scroll.putBundle(key, saved);
        });
        state.putBundle("positions", scroll);
        super.onSaveInstanceState(state);
    }

    @Override public void onBackPressed() {
        if (expanded) {
            if (lyricsOpen) {
                lyricsOpen = false;
                syncLyricsVisibility(true);
                return;
            }
            closePlayerAnimated();
        } else if (selecting) {
            setSelecting(false);
        } else if (albumId != null) {
            albumId = null;
            draw(-1);
        } else {
            super.onBackPressed();
        }
    }

    private void sync() {
        if (syncing) return;
        syncing = true;
        syncError = "";
        updateStatus();
        network.execute(() -> {
            try {
                List<Catalog.Album> names = Catalog.albums();
                List<Catalog.Track> tracks = Catalog.songs();
                if (names.isEmpty() || tracks.isEmpty()) throw new IllegalStateException(getString(R.string.the_catalog_returned_no_entries));
                library.saveCatalog(names, tracks);
                main.post(() -> {
                    if (isDestroyed()) return;
                    syncing = false;
                    loadedDetails.clear();
                    albums = library.albums();
                    downloadObserver.refresh();
                    rebuildRows(false);
                    toast(getString(R.string.synced) + quantity(R.plurals.album_count, names.size()) + " · " + quantity(R.plurals.song_count, tracks.size()));
                });
            } catch (Exception e) {
                android.util.Log.w("SirenCatalog", "Catalog refresh failed", e);
                main.post(() -> {
                    if (isDestroyed()) return;
                    syncing = false;
                    syncError = getString(R.string.sync_failed_tap_refresh_to_retry);
                    updateStatus();
                    toast(getString(R.string.could_not_sync_the_catalog));
                });
            }
        });
    }

    private boolean offlinePage() {
        return albumId == null ? tab == OFFLINE : albumOffline;
    }

    private void openAlbum(Catalog.Album album, boolean localOnly) {
        selecting = false;
        selected.clear();
        albumId = album.id();
        albumOffline = localOnly;
        draw(1);
        if (!localOnly) loadDetail(album.id(), false);
    }

    private void loadDetail(String id, boolean force) {
        if (pendingDetails.contains(id) || (!force && loadedDetails.contains(id))) return;
        pendingDetails.add(id);
        updateStatus();
        network.execute(() -> {
            boolean success;
            try {
                long revision = library.catalogRevision();
                success = library.saveDetail(Catalog.albumDetail(id), revision);
            } catch (Exception e) {
                android.util.Log.w("SirenCatalog", "Album refresh failed", e);
                success = false;
            }
            boolean saved = success;
            main.post(() -> {
                if (isDestroyed()) return;
                pendingDetails.remove(id);
                if (saved) {
                    loadedDetails.add(id);
                    albums = library.albums();
                    downloadObserver.refresh();
                }
                if (id.equals(albumId)) {
                    if (saved) draw();
                    else {
                        updateStatus();
                        toast(getString(R.string.could_not_load_the_album_tap_refresh));
                    }
                }
            });
        });
    }

    private boolean isWide() {
        var m = getResources().getDisplayMetrics();
        return m.widthPixels > m.heightPixels && m.widthPixels >= dp(560);
    }

    private int albumColumns() {
        if (!isWide()) return 2;
        int avail = getResources().getDisplayMetrics().widthPixels - dp(36);
        return Math.max(3, Math.min(6, avail / dp(156)));
    }

    private void applySafePadding() {
        boolean wide = isWide();
        if (root != null) {
            root.setPadding(dp(wide ? 18 : 20), dp(wide ? 6 : 10), dp(wide ? 18 : 20), dp(wide ? 6 : 12));
        }
        if (playerLayer != null) {
            playerLayer.setPadding(dp(wide ? 22 : 20), dp(wide ? 6 : 10), dp(wide ? 22 : 20), dp(wide ? 8 : 12));
        }
    }

    private static final class SquareFrame extends FrameLayout {
        SquareFrame(Context context) { super(context); }
        @Override protected void onMeasure(int widthSpec, int heightSpec) { super.onMeasure(widthSpec, widthSpec); }
    }

    private void draw() { draw(0); }

    private void draw(int slideDir) {
        rememberScroll();
        if (colorAnim != null) {
            colorAnim.cancel();
            colorAnim = null;
        }
        if (stageRoot == null) {
            stageRoot = new FrameLayout(this);
            stageRoot.setBackgroundColor(BACKGROUND);
            setContentView(stageRoot);
        } else {
            stageRoot.removeAllViews();
        }
        boolean wide = isWide();
        root = column();
        root.setBackgroundColor(BACKGROUND);
        applySafePadding();
        stageRoot.addView(root, new FrameLayout.LayoutParams(-1, -1));
        libraryTopColor = BACKGROUND;
        playerTopColor = BACKGROUND;
        playerLayer = null;
        listHost = null;
        tabIndicator = null;
        tabLabels = null;
        tabSlotWidth = 0;
        searchInput = null;
        mini = null;
        miniProgress = null;
        miniNext = null;
        clearSearch = null;
        list = null;
        adapter = null;
        headerTitle = null;
        statusRow = null;
        quickActions = null;
        emptyState = null;
        emptyIcon = null;
        emptyText = null;
        status = null;
        refresh = null;
        selectionBar = null;
        clearPlayerRefs();
        boundMiniCover = null;
        boundPlayerCover = null;

        int btnSize = wide ? 38 : 44;
        if (albumId == null && wide) {
            LinearLayout topBar = row();
            topBar.setMinimumHeight(dp(44));
            FrameLayout tabsWrap = buildTabsView(34, 13);
            topBar.addView(tabsWrap, new LinearLayout.LayoutParams(dp(304), -2));
            LinearLayout searchBox = buildSearchBox();
            LinearLayout.LayoutParams searchLp = new LinearLayout.LayoutParams(0, dp(40), 1);
            searchLp.leftMargin = dp(10);
            searchLp.rightMargin = dp(8);
            topBar.addView(searchBox, searchLp);
            if (!selecting) {
                refresh = circle(icon(Icon.REFRESH, getString(R.string.refresh), () -> sync(), false), false);
                refresh.setVisibility(tab == OFFLINE || tab == FAVORITES ? View.GONE : View.VISIBLE);
                topBar.addView(refresh, square(btnSize, 0));
            }
            IconButton selectButton = circle(icon(selecting ? Icon.DONE : Icon.SELECTED,
                    selecting ? getString(R.string.done) : getString(R.string.select),
                    () -> setSelecting(!selecting), selecting), selecting);
            topBar.addView(selectButton, square(btnSize, 8));
            if (!selecting) {
                IconButton settings = circle(icon(Icon.SETTINGS, getString(R.string.settings), () -> {
                    startActivity(new Intent(this, SettingsActivity.class));
                    overridePendingTransition(android.R.anim.fade_in, android.R.anim.fade_out);
                }, false), false);
                topBar.addView(settings, square(btnSize, 8));
            }
            root.addView(topBar);
            root.setFocusableInTouchMode(true);
            root.requestFocus();
        } else {
            LinearLayout header = row();
            header.setMinimumHeight(dp(wide ? 42 : 52));
            if (albumId != null) header.addView(circle(icon(Icon.BACK, getString(R.string.back), this::onBackPressed, false), false), square(btnSize, 0));
            Catalog.Album currentAlbum = albumId == null ? null : albums.get(albumId);
            String titleStr = albumId == null ? getString(R.string.siren_offline)
                    : (wide && currentAlbum != null ? currentAlbum.name() : getString(R.string.albums_3));
            headerTitle = label(titleStr, albumId == null ? 26 : (wide ? 18 : 19), TEXT, true);
            headerTitle.setSingleLine(true);
            headerTitle.setEllipsize(TextUtils.TruncateAt.END);
            if (albumId != null) headerTitle.setPadding(dp(12), 0, dp(8), 0);
            header.addView(headerTitle, weight());
            if (!selecting) {
                refresh = circle(icon(Icon.REFRESH, getString(R.string.refresh), () -> {
                    if (albumId == null) sync();
                    else loadDetail(albumId, true);
                }, false), false);
                refresh.setVisibility(offlinePage() || (albumId == null && tab == FAVORITES) ? View.GONE : View.VISIBLE);
                header.addView(refresh, square(btnSize, 0));
            }
            IconButton selectButton = circle(icon(selecting ? Icon.DONE : Icon.SELECTED,
                    selecting ? getString(R.string.done) : getString(R.string.select),
                    () -> setSelecting(!selecting), selecting), selecting);
            header.addView(selectButton, square(btnSize, wide ? 8 : 10));
            if (albumId == null && !selecting) {
                IconButton settings = circle(icon(Icon.SETTINGS, getString(R.string.settings), () -> {
                    startActivity(new Intent(this, SettingsActivity.class));
                    overridePendingTransition(android.R.anim.fade_in, android.R.anim.fade_out);
                }, false), false);
                header.addView(settings, square(btnSize, 10));
            }
            root.addView(header);
            if (albumId == null) drawTabsAndSearch();
        }

        if (selecting) {
            drawSelectionBar();
            if (ValueAnimator.areAnimatorsEnabled() && selectionBar != null) {
                selectionBar.setAlpha(0f);
                selectionBar.setTranslationY(-dp(10));
                selectionBar.animate().alpha(1f).translationY(0f).setDuration(200).setInterpolator(EASE_OUT).start();
            }
        }

        if (albumId == null) {
            statusRow = row();
            statusRow.setPadding(dp(2), dp(wide ? 6 : 12), dp(2), dp(wide ? 4 : 6));
            status = label("", wide ? 12 : 13, MUTED, false);
            statusRow.addView(status, weight());
            quickActions = row();
            quickActions.setVisibility(View.GONE);
            quickActions.addView(actionChip(Icon.PLAY, getString(R.string.play_all), () -> playAllVisible(false), true));
            View shuffleChip = actionChip(Icon.SHUFFLE, null, () -> playAllVisible(true), false);
            LinearLayout.LayoutParams shuffleParams = new LinearLayout.LayoutParams(dp(34), dp(30));
            shuffleParams.leftMargin = dp(8);
            quickActions.addView(shuffleChip, shuffleParams);
            statusRow.addView(quickActions);
            root.addView(statusRow);
        }

        adapter = new Rows();
        list = createListView();

        listHost = new FrameLayout(this);
        listHost.addView(list, new FrameLayout.LayoutParams(-1, -1));
        if (albumId == null) {
            emptyState = column();
            emptyState.setGravity(Gravity.CENTER);
            emptyState.setPadding(dp(32), dp(16), dp(32), dp(24));
            emptyState.setVisibility(View.GONE);
            FrameLayout iconCircle = new FrameLayout(this);
            GradientDrawable badge = new GradientDrawable();
            badge.setShape(GradientDrawable.OVAL);
            badge.setColor(PANEL);
            iconCircle.setBackground(badge);
            emptyIcon = new ImageView(this);
            emptyIcon.setImageTintList(ColorStateList.valueOf(MUTED));
            int circleSz = wide ? 52 : 64;
            iconCircle.addView(emptyIcon, new FrameLayout.LayoutParams(dp(wide ? 24 : 28), dp(wide ? 24 : 28), Gravity.CENTER));
            emptyState.addView(iconCircle, new LinearLayout.LayoutParams(dp(circleSz), dp(circleSz)));
            emptyText = label("", 14, MUTED, false);
            emptyText.setGravity(Gravity.CENTER);
            emptyText.setLineSpacing(dp(3), 1f);
            LinearLayout.LayoutParams emptyTextParams = new LinearLayout.LayoutParams(-2, -2);
            emptyTextParams.topMargin = dp(12);
            emptyState.addView(emptyText, emptyTextParams);
            listHost.addView(emptyState, new FrameLayout.LayoutParams(-1, -1));
        }

        if (albumId != null && wide) {
            LinearLayout split = new LinearLayout(this);
            split.setOrientation(LinearLayout.HORIZONTAL);
            ScrollView leftScroll = new ScrollView(this);
            leftScroll.setVerticalScrollBarEnabled(false);
            View albumPane = buildAlbumHeader(true);
            if (albumPane != null) leftScroll.addView(albumPane);
            split.addView(leftScroll, new LinearLayout.LayoutParams(0, -1, 0.42f));

            LinearLayout rightPane = column();
            rightPane.setPadding(dp(16), 0, 0, 0);
            status = label("", 12, MUTED, false);
            status.setPadding(dp(2), dp(2), 0, dp(4));
            rightPane.addView(status);
            LinearLayout.LayoutParams rightListLp = new LinearLayout.LayoutParams(-1, 0, 1);
            rightListLp.leftMargin = -dp(6);
            rightListLp.rightMargin = -dp(6);
            rightPane.addView(listHost, rightListLp);
            split.addView(rightPane, new LinearLayout.LayoutParams(0, -1, 0.58f));

            LinearLayout.LayoutParams splitLp = new LinearLayout.LayoutParams(-1, 0, 1);
            splitLp.topMargin = dp(6);
            root.addView(split, splitLp);
        } else {
            LinearLayout.LayoutParams listParams = new LinearLayout.LayoutParams(-1, 0, 1);
            listParams.leftMargin = -dp(8);
            listParams.rightMargin = -dp(8);
            root.addView(listHost, listParams);
        }
        drawMini();
        boundPage = pageKey();
        populateRows();
        list.setAdapter(adapter);
        restoreScroll();

        if (slideDir != 0 && ValueAnimator.areAnimatorsEnabled()) {
            root.setAlpha(0.25f);
            root.setTranslationX(slideDir * dp(32));
            root.animate().alpha(1f).translationX(0f).setDuration(240).setInterpolator(EASE_OUT).start();
        }

        if (expanded) {
            attachPlayerLayer(false);
        } else {
            setStatusBarImmediate(BACKGROUND);
        }
        updatePlayer();
    }

    private AbsListView createListView() {
        AbsListView view;
        boolean wide = isWide();
        if (isAlbumList()) {
            GridView grid = new GridView(this);
            grid.setNumColumns(albumColumns());
            grid.setStretchMode(GridView.STRETCH_COLUMN_WIDTH);
            view = grid;
        } else if (wide && albumId == null) {
            GridView grid = new GridView(this);
            grid.setNumColumns(2);
            grid.setHorizontalSpacing(dp(8));
            grid.setStretchMode(GridView.STRETCH_COLUMN_WIDTH);
            view = grid;
        } else {
            ListView rowsView = new ListView(this);
            rowsView.setDivider(null);
            if (albumId != null && !wide) {
                View albumHeader = buildAlbumHeader(false);
                if (albumHeader != null) rowsView.addHeaderView(albumHeader, null, false);
            }
            view = rowsView;
        }
        view.setVerticalScrollBarEnabled(false);
        view.setSelector(new android.graphics.drawable.ColorDrawable(0));
        view.setClipToPadding(false);
        view.setPadding(0, 0, 0, dp(8));
        view.setOnScrollListener(new AbsListView.OnScrollListener() {
            @Override public void onScrollStateChanged(AbsListView v, int state) {
                if (state == SCROLL_STATE_TOUCH_SCROLL) hideKeyboard();
            }
            @Override public void onScroll(AbsListView v, int first, int visible, int total) {
                if (albumId != null && !isWide() && headerTitle != null) {
                    Catalog.Album album = albums.get(albumId);
                    if (album != null) {
                        boolean scrolledPast = first > 0 || (v.getChildCount() > 0 && v.getChildAt(0).getTop() < -dp(110));
                        setText(headerTitle, scrolledPast ? album.name() : getString(R.string.albums_3));
                    }
                }
            }
        });
        return view;
    }

    private void switchTab(int target) {
        if (target == tab) return;
        int dir = target > tab ? 1 : -1;
        if (selecting || listHost == null || tabIndicator == null) {
            tab = target;
            selecting = false;
            selected.clear();
            query = "";
            draw(dir);
            if (tab != OFFLINE && albums.isEmpty()) sync();
            return;
        }
        rememberScroll();
        boolean wasAlbums = isAlbumList();
        tab = target;
        boolean nowAlbums = isAlbumList();
        if (!query.isEmpty()) {
            suppressSearch = true;
            query = "";
            if (searchInput != null) searchInput.setText("");
            suppressSearch = false;
            if (clearSearch != null) clearSearch.setVisibility(View.GONE);
        }
        if (searchInput != null) {
            searchInput.setHint(tab == ALBUMS ? getString(R.string.search_albums_or_artists) : getString(R.string.search_songs_albums_or_artists));
        }
        if (refresh != null) {
            refresh.setVisibility(tab == OFFLINE || tab == FAVORITES ? View.GONE : View.VISIBLE);
        }
        if (tabLabels != null) {
            for (int i = 0; i < tabLabels.length; i++) {
                tabLabels[i].setTextColor(i == tab ? DARK_ACCENT : MUTED);
            }
        }
        if (tabSlotWidth > 0) {
            if (ValueAnimator.areAnimatorsEnabled()) {
                tabIndicator.animate().translationX(tab * tabSlotWidth).setDuration(240).setInterpolator(EASE_OUT).start();
            } else {
                tabIndicator.setTranslationX(tab * tabSlotWidth);
            }
        }
        if (wasAlbums != nowAlbums) {
            listHost.removeView(list);
            list = createListView();
            listHost.addView(list, 0, new FrameLayout.LayoutParams(-1, -1));
        }
        boundPage = pageKey();
        populateRows();
        list.setAdapter(adapter);
        restoreScroll();
        if (ValueAnimator.areAnimatorsEnabled()) {
            list.animate().cancel();
            list.setAlpha(0f);
            list.setTranslationX(dir * dp(24));
            list.animate().alpha(1f).translationX(0f).setDuration(220).setInterpolator(EASE_OUT).start();
        }
        if (tab != OFFLINE && albums.isEmpty()) sync();
    }

    private boolean isAlbumList() {
        return tab == ALBUMS && albumId == null;
    }

    private String pageKey() {
        return albumId == null ? tab + "/" + query : "album/" + albumId;
    }

    private String rowId(Object item) {
        return item instanceof Catalog.Album album ? album.id() : ((Catalog.Track) item).id();
    }

    private void rememberScroll() {
        if (list == null || boundPage == null || rows.isEmpty() || list.getChildCount() == 0) return;
        int headers = list instanceof ListView lv ? lv.getHeaderViewsCount() : 0;
        int first = list.getFirstVisiblePosition();
        int top = list.getChildAt(0).getTop() - list.getPaddingTop();
        if (first < headers) {
            positions.put(boundPage, new ListPosition("", first, top));
            return;
        }
        int rowIndex = first - headers;
        if (rowIndex >= rows.size()) return;
        positions.put(boundPage, new ListPosition(rowId(rows.get(rowIndex)), rowIndex, top));
    }

    private boolean restoreScroll() {
        ListPosition position = positions.get(boundPage);
        if (position == null || rows.isEmpty() || list == null) return false;
        int headers = list instanceof ListView lv ? lv.getHeaderViewsCount() : 0;
        int targetIndex;
        if (position.id().isEmpty()) {
            targetIndex = Math.min(position.index(), headers);
        } else {
            int index = Math.min(position.index(), rows.size() - 1);
            for (int i = 0; i < rows.size(); i++) {
                if (rowId(rows.get(i)).equals(position.id())) {
                    index = i;
                    break;
                }
            }
            targetIndex = index + headers;
        }
        int targetOffset = position.offset();
        if (list instanceof GridView gv) {
            // GridView's LAYOUT_SPECIFIC ignores mResurrectToPosition in touch mode;
            // setSelection() uses LAYOUT_SET_SELECTION -> reconcileSelectedPosition(),
            // then scrollListBy() restores the exact pixel offset before the first draw.
            gv.setSelection(targetIndex);
            GridView targetGrid = gv;
            String targetPage = boundPage;
            targetGrid.getViewTreeObserver().addOnPreDrawListener(new android.view.ViewTreeObserver.OnPreDrawListener() {
                @Override public boolean onPreDraw() {
                    targetGrid.getViewTreeObserver().removeOnPreDrawListener(this);
                    if (list == targetGrid && targetPage.equals(boundPage) && targetGrid.getChildCount() > 0) {
                        int cols = Math.max(1, targetGrid.getNumColumns());
                        int expectedRow = (targetIndex / cols) * cols;
                        if (targetGrid.getFirstVisiblePosition() != expectedRow) {
                            targetGrid.setSelection(targetIndex);
                            targetGrid.post(() -> {
                                if (list == targetGrid && targetPage.equals(boundPage) && targetGrid.getChildCount() > 0) {
                                    int curTop = targetGrid.getChildAt(0).getTop() - targetGrid.getPaddingTop();
                                    int delta = curTop - targetOffset;
                                    if (delta != 0) targetGrid.scrollListBy(delta);
                                }
                            });
                            return false;
                        }
                        int curTop = targetGrid.getChildAt(0).getTop() - targetGrid.getPaddingTop();
                        int delta = curTop - targetOffset;
                        if (delta != 0) targetGrid.scrollListBy(delta);
                    }
                    return true;
                }
            });
        } else {
            list.setSelectionFromTop(targetIndex, targetOffset);
        }
        return true;
    }

    private void setSelecting(boolean enabled) {
        selecting = enabled;
        if (!enabled) selected.clear();
        draw();
    }

    private void toggleSelected(Object item) {
        String id = rowId(item);
        if (!selecting) {
            selected.add(id);
            setSelecting(true);
        } else {
            if (!selected.remove(id)) selected.add(id);
            adapter.notifyDataSetChanged();
            updateStatus();
        }
    }

    private void drawSelectionBar() {
        selectionBar = row();
        selectAll = button(getString(R.string.select_all), () -> {
            if (selected.size() == rows.size()) selected.clear();
            else for (Object item : rows) selected.add(rowId(item));
            adapter.notifyDataSetChanged();
            updateStatus();
        }, false);
        selectionBar.addView(selectAll, weight());
        batchDownload = button(offlinePage() ? getString(R.string.retry_failed) : getString(R.string.download), this::downloadSelected, true);
        selectionBar.addView(batchDownload, spacedWeight());
        batchFavorite = null;
        batchRemove = null;
        if (offlinePage()) {
            batchRemove = button(getString(R.string.remove), this::removeSelected, false);
            selectionBar.addView(batchRemove, spacedWeight());
        } else if (!isAlbumList()) {
            batchFavorite = button(getString(R.string.favorite), this::favoriteSelected, false);
            selectionBar.addView(batchFavorite, spacedWeight());
        }
        if (isWide()) {
            selectAll.setMinimumHeight(dp(36));
            batchDownload.setMinimumHeight(dp(36));
            if (batchRemove != null) batchRemove.setMinimumHeight(dp(36));
            if (batchFavorite != null) batchFavorite.setMinimumHeight(dp(36));
        }
        add(root, selectionBar, isWide() ? 6 : 10);
    }

    private void updateSelectionBar() {
        if (selectionBar == null) return;
        selectAll.setText(!rows.isEmpty() && selected.size() == rows.size() ? getString(R.string.deselect_all) : getString(R.string.select_all));
        enable(selectAll, !rows.isEmpty());
        boolean canDownload = !selected.isEmpty();
        if (canDownload && offlinePage()) {
            canDownload = selected.stream().map(downloads::get)
                    .anyMatch(item -> item != null && "failed".equals(item.state()));
        }
        enable(batchDownload, canDownload);
        if (batchRemove != null) enable(batchRemove, selected.stream().anyMatch(downloads::containsKey));
        if (batchFavorite != null) {
            boolean allLiked = !selected.isEmpty() && favorites.containsAll(selected);
            batchFavorite.setText(allLiked ? getString(R.string.unfavorite) : getString(R.string.favorite));
            enable(batchFavorite, !selected.isEmpty());
        }
    }

    private void enable(View button, boolean enabled) {
        button.setEnabled(enabled);
        button.setAlpha(enabled ? 1f : 0.45f);
    }

    private void favoriteSelected() {
        boolean add = !favorites.containsAll(selected);
        setFavorites(new ArrayList<>(selected), add);
        setSelecting(false);
    }

    private void setFavorites(List<String> ids, boolean add) {
        library.setFavorite(ids, add);
        favorites = library.favoriteIds();
        rebuildRows(false);
        updatePlayer();
    }

    private void downloadAlbums(List<String> ids) {
        AlbumBatchWorker.schedule(this, ids);
        requestDownloadNotifications();
        toast(getString(R.string.preparing_album_tracks));
    }

    private void downloadSelected() {
        if (isAlbumList()) {
            List<String> albumsToDownload = new ArrayList<>(selected);
            setSelecting(false);
            downloadAlbums(albumsToDownload);
            return;
        }

        List<Catalog.Track> tracks = new ArrayList<>();
        for (Object row : rows) {
            if (row instanceof Catalog.Track track && selected.contains(track.id())) {
                Library.Download item = downloads.get(track.id());
                if (!offlinePage() || (item != null && "failed".equals(item.state()))) tracks.add(track);
            }
        }
        setSelecting(false);
        enqueue(tracks);
    }

    private void removeSelected() {
        List<String> ids = new ArrayList<>(selected);
        ids.retainAll(downloads.keySet());
        if (ids.isEmpty()) return;
        new AlertDialog.Builder(this).setTitle(quantity(R.plurals.remove_tracks, ids.size()))
                .setMessage(getString(R.string.this_deletes_downloaded_files_and_cancels_unfinished))
                .setNegativeButton(getString(R.string.back), null)
                .setPositiveButton(getString(R.string.remove_3), (dialog, which) -> {
                    int failed = 0;
                    for (String id : ids) {
                        try {
                            library.remove(id);
                            DownloadWorker.cancel(this, id);
                        } catch (java.io.IOException e) {
                            failed++;
                        }
                    }
                    setSelecting(false);
                    toast(failed == 0 ? quantity(R.plurals.removed_tracks, ids.size())
                            : getString(R.string.partial_remove, ids.size() - failed, failed));
                }).show();
    }

    private FrameLayout buildTabsView(int itemHeightDp, int textSize) {
        FrameLayout tabsWrap = new FrameLayout(this);
        tabsWrap.setBackground(round(PANEL, 16));
        tabsWrap.setPadding(dp(4), dp(4), dp(4), dp(4));
        tabIndicator = new View(this);
        tabIndicator.setBackground(round(ACCENT, 12));
        tabsWrap.addView(tabIndicator, new FrameLayout.LayoutParams(0, dp(itemHeightDp)));
        LinearLayout tabs = row();
        String[] names = {getString(R.string.albums_3), getString(R.string.songs_2), getString(R.string.offline), getString(R.string.favorites)};
        tabLabels = new TextView[names.length];
        for (int i = 0; i < names.length; i++) {
            int target = i;
            boolean active = i == tab;
            TextView item = label(names[i], textSize, active ? DARK_ACCENT : MUTED, true);
            item.setSingleLine(true);
            item.setEllipsize(TextUtils.TruncateAt.END);
            item.setGravity(Gravity.CENTER);
            item.setBackground(new RippleDrawable(ColorStateList.valueOf(RIPPLE), null, round(0xffffffff, 12)));
            item.setOnClickListener(v -> switchTab(target));
            tabLabels[i] = item;
            tabs.addView(item, new LinearLayout.LayoutParams(0, dp(itemHeightDp), 1));
        }
        tabsWrap.addView(tabs, new FrameLayout.LayoutParams(-1, dp(itemHeightDp)));
        tabsWrap.addOnLayoutChangeListener((v, l, t, r, b, ol, ot, or, ob) -> {
            int inner = (r - l) - v.getPaddingLeft() - v.getPaddingRight();
            int slot = inner / names.length;
            if (slot > 0 && slot != tabSlotWidth) {
                tabSlotWidth = slot;
                FrameLayout.LayoutParams lp = (FrameLayout.LayoutParams) tabIndicator.getLayoutParams();
                lp.width = slot;
                tabIndicator.setLayoutParams(lp);
                tabIndicator.setTranslationX(tab * slot);
            }
        });
        return tabsWrap;
    }

    private LinearLayout buildSearchBox() {
        LinearLayout searchBox = row();
        searchBox.setBackground(round(PANEL, 16));
        searchBox.setPadding(dp(12), 0, dp(4), 0);
        ImageView searchIcon = new ImageView(this);
        searchIcon.setImageResource(R.drawable.ic_search);
        searchIcon.setImageTintList(ColorStateList.valueOf(MUTED));
        searchBox.addView(searchIcon, new LinearLayout.LayoutParams(dp(18), dp(18)));
        searchInput = new EditText(this);
        searchInput.setTextSize(isWide() ? 14 : 15);
        searchInput.setSingleLine(true);
        searchInput.setImeOptions(EditorInfo.IME_ACTION_SEARCH | EditorInfo.IME_FLAG_NO_EXTRACT_UI);
        searchInput.setTextColor(TEXT);
        searchInput.setHintTextColor(MUTED);
        searchInput.setBackground(null);
        searchInput.setPadding(dp(8), 0, dp(4), 0);
        searchInput.setHint(tab == ALBUMS ? getString(R.string.search_albums_or_artists) : getString(R.string.search_songs_albums_or_artists));
        searchInput.setText(query);
        searchInput.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {
                if (suppressSearch) return;
                rememberScroll();
                query = s.toString();
                if (clearSearch != null) clearSearch.setVisibility(query.isEmpty() ? View.GONE : View.VISIBLE);
                boundPage = pageKey();
                populateRows();
                list.setAdapter(adapter);
                if (!restoreScroll()) list.setSelection(0);
            }
            @Override public void afterTextChanged(Editable s) {}
        });
        searchInput.setOnEditorActionListener((v, action, event) -> {
            if (action != EditorInfo.IME_ACTION_SEARCH) return false;
            hideKeyboard();
            return true;
        });
        searchBox.addView(searchInput, new LinearLayout.LayoutParams(0, -1, 1));
        clearSearch = ghost(icon(Icon.CLOSE, getString(R.string.clear_search), () -> {
            searchInput.setText("");
            hideKeyboard();
        }, false), MUTED, 18);
        clearSearch.setVisibility(query.isEmpty() ? View.GONE : View.VISIBLE);
        searchBox.addView(clearSearch, square(36, 0));
        searchBox.setOnClickListener(v -> {
            searchInput.requestFocus();
            getSystemService(InputMethodManager.class).showSoftInput(searchInput, 0);
        });
        return searchBox;
    }

    private void drawTabsAndSearch() {
        add(root, buildTabsView(40, 14), 14);
        LinearLayout searchBox = buildSearchBox();
        LinearLayout.LayoutParams size = new LinearLayout.LayoutParams(-1, dp(48));
        size.topMargin = dp(12);
        root.addView(searchBox, size);
        root.setFocusableInTouchMode(true);
        root.requestFocus();
    }

    private void hideKeyboard() {
        View focus = getCurrentFocus();
        if (!(focus instanceof EditText)) return;
        getSystemService(InputMethodManager.class).hideSoftInputFromWindow(focus.getWindowToken(), 0);
        focus.clearFocus();
        if (root != null) root.requestFocus();
    }

    private View buildAlbumHeader(boolean sidePane) {
        Catalog.Album album = albums.get(albumId);
        if (album == null) return null;
        LinearLayout header = column();
        header.setPadding(dp(sidePane ? 0 : 8), dp(sidePane ? 4 : 10), dp(sidePane ? 4 : 8), dp(8));
        LinearLayout hero = row();
        ImageView cover = cover(sidePane ? 14 : 18);
        cover.setElevation(dp(8));
        int artSz = dp(sidePane ? 88 : 116);
        hero.addView(cover, new LinearLayout.LayoutParams(artSz, artSz));
        artwork.bind(cover, album.cover(), offlinePage(), image -> {
            if (album.id().equals(albumId)) {
                int color = extractColor(image, 0.24f);
                libraryTopColor = color;
                applyGradient(root, color);
                if (!expanded) animateStatusBar(color);
            }
        });
        LinearLayout info = column();
        info.setPadding(dp(sidePane ? 12 : 16), 0, 0, 0);
        TextView title = label(album.name(), sidePane ? 17 : 21, TEXT, true);
        title.setMaxLines(3);
        title.setEllipsize(TextUtils.TruncateAt.END);
        title.setLineSpacing(dp(2), 1f);
        info.addView(title);
        if (!album.artist().isEmpty()) add(info, label(album.artist(), sidePane ? 12 : 13, MUTED, false), 5);
        hero.addView(info, weight());
        header.addView(hero);
        if (!album.intro().isEmpty()) {
            TextView intro = label(album.intro(), sidePane ? 12 : 13, MUTED, false);
            intro.setMaxLines(sidePane ? 3 : 3);
            intro.setEllipsize(TextUtils.TruncateAt.END);
            intro.setLineSpacing(dp(2), 1f);
            intro.setPadding(dp(10), dp(8), dp(10), dp(8));
            intro.setBackground(new RippleDrawable(ColorStateList.valueOf(RIPPLE), round(0x0dffffff, 12), null));
            intro.setOnClickListener(v -> new AlertDialog.Builder(this).setTitle(album.name())
                    .setMessage(album.intro()).setPositiveButton(getString(R.string.close), null).show());
            add(header, intro, sidePane ? 10 : 14);
        }
        LinearLayout actions = row();
        LinearLayout playBtn = iconTextButton(Icon.PLAY, getString(R.string.play_album), () -> {
            if (!albumOffline && pendingDetails.contains(albumId)) toast(getString(R.string.loading_album_track_order));
            else playAllVisible(false);
        }, true);
        LinearLayout dlBtn = iconTextButton(Icon.DOWNLOAD, getString(R.string.download_album), () -> {
            downloadAlbums(Collections.singletonList(albumId));
        }, false);
        if (sidePane) {
            playBtn.setMinimumHeight(dp(40));
            dlBtn.setMinimumHeight(dp(40));
            playBtn.setPadding(dp(10), dp(4), dp(10), dp(4));
            dlBtn.setPadding(dp(10), dp(4), dp(10), dp(4));
            ((TextView) playBtn.getChildAt(1)).setTextSize(13);
            ((TextView) dlBtn.getChildAt(1)).setTextSize(13);
            ((TextView) playBtn.getChildAt(1)).setPadding(dp(6), 0, 0, 0);
            ((TextView) dlBtn.getChildAt(1)).setPadding(dp(6), 0, 0, 0);
        }
        actions.addView(playBtn, weight());
        actions.addView(dlBtn, spacedWeight());
        add(header, actions, sidePane ? 10 : 14);
        if (!sidePane) {
            status = label("", 13, MUTED, false);
            status.setPadding(dp(2), dp(14), 0, dp(2));
            header.addView(status);
        }
        return header;
    }

    private void populateRows() {
        rows.clear();
        String term = albumId == null ? query.trim().toLowerCase(Locale.ROOT) : "";
        if (offlinePage() && offlineTracks == null) {
            // Preserve selection and scroll state until the first local snapshot arrives.
            updateStatus();
            return;
        }
        if (isAlbumList()) {
            for (Catalog.Album album : library.currentAlbums(albums)) {
                if (matches(term, album.name(), album.artist())) rows.add(album);
            }
        } else {
            List<Catalog.Track> tracks = albumId == null && tab == OFFLINE
                    ? offlineTracks : TrackSelection.page(library, albumId, tab == FAVORITES);
            if (term.isEmpty()) rows.addAll(tracks);
            else for (Catalog.Track track : tracks) {
                Catalog.Album album = albums.get(track.albumId());
                if (matches(term, track.name(), track.artist(), album == null ? "" : album.name())) rows.add(track);
            }
        }
        if (selecting) {
            Set<String> visible = new HashSet<>();
            for (Object item : rows) visible.add(rowId(item));
            selected.retainAll(visible);
        }
        updateStatus();
    }

    private void rebuildRows(boolean reset) {
        if (adapter == null) return;
        populateRows();
        adapter.notifyDataSetChanged();
        if (reset && list != null) list.setSelection(0);
    }

    private String quantity(int resource, int count) {
        return getResources().getQuantityString(resource, count, count);
    }

    private void updateStatus() {
        boolean detailPending = !offlinePage() && pendingDetails.contains(albumId);
        if (refresh != null) {
            boolean busy = syncing || detailPending;
            refresh.show(Icon.REFRESH, getString(busy ? R.string.loading : R.string.refresh), TEXT);
            enable(refresh, !busy);
        }
        if (status == null) return;
        boolean searching = albumId == null && !query.trim().isEmpty();
        boolean catalog = albumId == null && tab != OFFLINE && tab != FAVORITES;
        String text;
        boolean waiting = offlinePage() && offlineTracks == null;
        if (waiting) {
            text = getString(R.string.loading_offline_library);
        } else if (selecting) {
            text = quantity(isAlbumList() ? R.plurals.selected_albums : R.plurals.selected_tracks, selected.size());
            updateSelectionBar();
        } else if (searching && rows.isEmpty()) {
            text = getString(isAlbumList() ? R.string.no_matching_albums : R.string.no_matching_songs);
        } else if (albumId != null && albumOffline) {
            int ready = 0;
            for (Object row : rows) {
                Library.Download d = downloads.get(rowId(row));
                if (d != null && d.ready()) ready++;
            }
            text = getString(R.string.album_offline_scope, ready, rows.size());
        } else if (albumId == null && tab == OFFLINE && !searching) {
            int ready = 0, active = 0;
            for (Library.Download d : downloads.values()) {
                if (d.ready()) ready++;
                else if (d.active()) active++;
            }
            text = downloads.isEmpty() ? getString(R.string.downloaded_songs_appear_here)
                    : quantity(R.plurals.downloaded_tracks, ready)
                    + (active > 0 ? " · " + getString(R.string.queue_count, active) : "");
        } else if (detailPending) {
            text = getString(R.string.loading_the_official_track_order);
        } else if (catalog && syncing) {
            text = getString(R.string.syncing_the_official_catalog);
        } else if (catalog && !syncError.isEmpty()) {
            text = syncError;
        } else {
            text = rows.isEmpty() ? getString(tab == FAVORITES && albumId == null
                    ? R.string.tap_the_heart_next_to_a_song : R.string.no_results)
                    : quantity(isAlbumList() ? R.plurals.album_count : R.plurals.song_count, rows.size());
        }
        status.setText(text);
        if (quickActions != null) {
            boolean showQuick = !selecting && !isAlbumList() && albumId == null && !rows.isEmpty();
            quickActions.setVisibility(showQuick ? View.VISIBLE : View.GONE);
        }
        if (emptyState != null) {
            boolean showEmpty = !waiting && rows.isEmpty() && !selecting && albumId == null
                    && (searching || !catalog || (!syncing && syncError.isEmpty()));
            emptyState.setVisibility(showEmpty ? View.VISIBLE : View.GONE);
            if (showEmpty) {
                Icon iconRes = !query.isEmpty() ? Icon.SEARCH
                        : tab == OFFLINE ? Icon.DOWNLOAD
                        : tab == FAVORITES ? Icon.HEART : Icon.SEARCH;
                emptyIcon.setImageResource(iconRes.drawable);
                emptyText.setText(text);
                status.setText("");
            }
        }
    }

    private boolean matches(String term, String... candidates) {
        if (term.isEmpty()) return true;
        for (String value : candidates) if (value.toLowerCase(Locale.ROOT).contains(term)) return true;
        return false;
    }

    private final class Rows extends BaseAdapter {
        @Override public int getCount() { return rows.size(); }
        @Override public Object getItem(int position) { return rows.get(position); }
        @Override public long getItemId(int position) { return position; }
        @Override public int getViewTypeCount() { return 2; }
        @Override public int getItemViewType(int position) { return rows.get(position) instanceof Catalog.Album ? 0 : 1; }
        @Override public View getView(int position, View reused, ViewGroup parent) {
            Object model = getItem(position);
            if (model instanceof Catalog.Album album) {
                AlbumCell cell = reused == null ? new AlbumCell() : (AlbumCell) reused.getTag();
                cell.bind(album);
                return cell.container;
            }
            TrackRow holder = reused == null ? new TrackRow() : (TrackRow) reused.getTag();
            boolean checked = selecting && selected.contains(rowId(model));
            holder.container.setOnLongClickListener(v -> {
                toggleSelected(model);
                return true;
            });
            holder.favorite.setVisibility(View.GONE);
            {
                Catalog.Track track = (Catalog.Track) model;
                boolean current = track.id().equals(playingId);
                boolean inAlbum = albumId != null;
                holder.container.setBackground(new RippleDrawable(ColorStateList.valueOf(RIPPLE),
                        checked ? round(PANEL, 14) : current ? round(HIGHLIGHT, 14) : null, round(0xffffffff, 14)));
                holder.name.setTextColor(current ? ACCENT : TEXT);
                holder.name.setMarqueeEnabled(current);
                holder.description.setMarqueeEnabled(current);
                if (inAlbum) {
                    holder.art.setVisibility(View.GONE);
                    holder.indexSlot.setVisibility(View.VISIBLE);
                    holder.indexText.setVisibility(current ? View.GONE : View.VISIBLE);
                    holder.indexMotion.setVisibility(current ? View.VISIBLE : View.GONE);
                    if (current) holder.indexMotion.setPlaying(playingNow);
                    else holder.indexText.setText(String.format(Locale.ROOT, "%02d", position + 1));
                } else {
                    holder.indexSlot.setVisibility(View.GONE);
                    holder.art.setVisibility(View.VISIBLE);
                    holder.motion.setVisibility(current ? View.VISIBLE : View.GONE);
                    holder.shade.setVisibility(current ? View.VISIBLE : View.GONE);
                    if (current) holder.motion.setPlaying(playingNow);
                }
                Catalog.Album album = albums.get(track.albumId());
                holder.name.setText(track.name());
                holder.boundTrack = track;
                holder.refreshDownload();
                holder.container.setOnClickListener(v -> {
                    if (selecting) toggleSelected(track);
                    else playVisible(track.id());
                });
                if (!selecting) {
                    holder.favorite.setVisibility(View.VISIBLE);
                    boolean liked = favorites.contains(track.id());
                    updateHeart(holder.favorite, liked, track.name(), MUTED);
                    holder.favorite.setOnClickListener(v ->
                            setFavorites(Collections.singletonList(track.id()), !liked));
                }
                if (!inAlbum) artwork.bind(holder.cover, album == null ? "" : album.cover(), tab == OFFLINE);
            }
            if (selecting) {
                holder.action.setVisibility(View.VISIBLE);
                holder.action.show(checked ? Icon.SELECTED : Icon.SELECT,
                        (checked ? getString(R.string.deselect) : getString(R.string.select_2))
                                + ((Catalog.Track) model).name(),
                        checked ? ACCENT : MUTED);
                holder.action.setOnClickListener(v -> toggleSelected(model));
            }
            return holder.container;
        }
    }

    private final class AlbumCell {
        final LinearLayout container = column();
        final SquareFrame frame = new SquareFrame(MainActivity.this);
        final ImageView cover = cover(14);
        final IconButton check = icon(Icon.SELECT, "", null, false);
        final PlaybackMotion motion = new PlaybackMotion(MainActivity.this, ACCENT);
        final FrameLayout playingBadge = new FrameLayout(MainActivity.this);
        final TextView name = singleLineLabel(isWide() ? 13 : 15, TEXT, true);
        final TextView description = singleLineLabel(isWide() ? 11 : 12, MUTED, false);

        AlbumCell() {
            boolean wide = isWide();
            container.setTag(this);
            container.setPadding(dp(wide ? 6 : 8), dp(wide ? 6 : 8), dp(wide ? 6 : 8), dp(wide ? 8 : 10));
            frame.addView(cover, new FrameLayout.LayoutParams(-1, -1));
            cover.setElevation(dp(3));
            FrameLayout.LayoutParams checkParams = new FrameLayout.LayoutParams(dp(wide ? 32 : 36), dp(wide ? 32 : 36), Gravity.TOP | Gravity.END);
            checkParams.setMargins(dp(6), dp(6), dp(6), dp(6));
            GradientDrawable badge = new GradientDrawable();
            badge.setShape(GradientDrawable.OVAL);
            badge.setColor(0xb311131a);
            check.setBackground(badge);
            check.setMinimumWidth(0);
            check.setMinimumHeight(0);
            check.setPadding(0, 0, 0, 0);
            check.setElevation(dp(4));
            frame.addView(check, checkParams);
            FrameLayout.LayoutParams badgeParams = new FrameLayout.LayoutParams(dp(32), dp(24), Gravity.BOTTOM | Gravity.START);
            badgeParams.setMargins(dp(8), dp(8), dp(8), dp(8));
            playingBadge.setBackground(round(0xcc11131a, 8));
            playingBadge.setElevation(dp(4));
            playingBadge.addView(motion, new FrameLayout.LayoutParams(dp(20), dp(14), Gravity.CENTER));
            frame.addView(playingBadge, badgeParams);
            container.addView(frame, new LinearLayout.LayoutParams(-1, -2));
            add(container, name, wide ? 7 : 10);
            add(container, description, 2);
        }

        void bind(Catalog.Album album) {
            boolean checked = selecting && selected.contains(album.id());
            boolean current = album.id().equals(playingAlbum);
            container.setBackground(new RippleDrawable(ColorStateList.valueOf(RIPPLE),
                    checked ? round(PANEL, 18) : null, round(0xffffffff, 18)));
            name.setText(album.name());
            name.setTextColor(current ? ACCENT : TEXT);
            description.setText(album.artist());
            playingBadge.setVisibility(current && !selecting ? View.VISIBLE : View.GONE);
            if (current) motion.setPlaying(playingNow);
            check.setVisibility(selecting ? View.VISIBLE : View.GONE);
            check.show(checked ? Icon.SELECTED : Icon.SELECT,
                    (checked ? getString(R.string.deselect) : getString(R.string.select_2)) + album.name(),
                    checked ? ACCENT : TEXT);
            check.setOnClickListener(v -> toggleSelected(album));
            cover.setAlpha(selecting && !checked ? 0.6f : 1f);
            container.setOnClickListener(v -> {
                if (selecting) toggleSelected(album);
                else openAlbum(album, false);
            });
            container.setOnLongClickListener(v -> {
                toggleSelected(album);
                return true;
            });
            artwork.bind(cover, album.cover(), false);
        }
    }

    private final class TrackRow {
        final LinearLayout container = row();
        final FrameLayout art = new FrameLayout(MainActivity.this);
        final ImageView cover = cover(10);
        final View shade = new View(MainActivity.this);
        final PlaybackMotion motion = new PlaybackMotion(MainActivity.this, ACCENT);
        final FrameLayout indexSlot = new FrameLayout(MainActivity.this);
        final TextView indexText = label("", 14, MUTED, true);
        final PlaybackMotion indexMotion = new PlaybackMotion(MainActivity.this, ACCENT);
        final MarqueeLabel name = movingLabel(16, TEXT, true);
        final MarqueeLabel description = movingLabel(12, MUTED, false);
        final IconButton action = ghost(icon(Icon.DOWNLOAD, "", null, false), MUTED, 22);
        final IconButton favorite = ghost(icon(Icon.HEART, "", null, false), MUTED, 22);

        Catalog.Track boundTrack;

        void refreshDownload() {
            Catalog.Track track = boundTrack;
            Catalog.Album album = albums.get(track.albumId());
            boolean inAlbum = albumId != null;
            Library.Download download = downloads.get(track.id());
            String subtitle = !inAlbum && album != null ? album.name() : track.artist();
            if (download == null && inAlbum && albumOffline) {
                subtitle = getString(R.string.not_downloaded);
            } else if (download != null) {
                String state = downloadLabel(download);
                subtitle = subtitle.isEmpty() ? state : subtitle + "  ·  " + state;
            }
            description.setText(subtitle);
            boolean failed = download != null && "failed".equals(download.state());
            boolean ready = download != null && download.ready();
            boolean active = download != null && download.active();
            description.setTextColor(failed ? 0xffe8837a : ready ? 0xffcfae8a : MUTED);
            if (selecting) return;
            action.setVisibility(View.VISIBLE);
            action.show(download == null ? Icon.DOWNLOAD : ready ? Icon.DONE : Icon.MORE,
                    (download == null ? getString(R.string.download_3) : getString(R.string.manage_2))
                            + track.name(), failed ? 0xffe8837a : (ready || active) ? ACCENT : MUTED);
            action.setOnClickListener(v -> downloadAction(track));
        }

        TrackRow() {
            boolean wide = isWide();
            container.setTag(this);
            container.setPadding(dp(wide ? 6 : 8), dp(wide ? 5 : 7), dp(4), dp(wide ? 5 : 7));
            art.addView(cover, new FrameLayout.LayoutParams(-1, -1));
            shade.setBackground(round(0x8c11131a, 10));
            art.addView(shade, new FrameLayout.LayoutParams(-1, -1));
            art.addView(motion, new FrameLayout.LayoutParams(dp(22), dp(16), Gravity.CENTER));
            int artSz = dp(wide ? 44 : 52);
            container.addView(art, new LinearLayout.LayoutParams(artSz, artSz));
            indexText.setGravity(Gravity.CENTER);
            indexSlot.addView(indexText, new FrameLayout.LayoutParams(-1, -1));
            indexSlot.addView(indexMotion, new FrameLayout.LayoutParams(dp(22), dp(16), Gravity.CENTER));
            indexSlot.setVisibility(View.GONE);
            container.addView(indexSlot, new LinearLayout.LayoutParams(dp(wide ? 34 : 38), dp(wide ? 38 : 44)));
            LinearLayout titles = column();
            titles.setPadding(dp(wide ? 10 : 12), 0, dp(4), 0);
            if (wide) name.setTextSize(15);
            titles.addView(name);
            add(titles, description, wide ? 2 : 4);
            container.addView(titles, weight());
            int iconSz = wide ? 38 : 44;
            container.addView(favorite, square(iconSz, 0));
            container.addView(action, square(iconSz, 0));
        }
    }

    private void updateHeart(IconButton view, boolean liked, String title) { updateHeart(view, liked, title, TEXT); }

    private void updateHeart(IconButton view, boolean liked, String title, int idle) {
        String description = (liked ? getString(R.string.unfavorite_2) : getString(R.string.favorite_2)) + title;
        view.show(liked ? Icon.HEART_ON : Icon.HEART, description, liked ? ACCENT : idle);
    }

    private void setText(TextView view, String text) {
        if (!TextUtils.equals(view.getText(), text)) view.setText(text);
    }

    private void downloadsChanged(Map<String, Library.Download> changes, List<Catalog.Track> tracks) {
        boolean snapshot = tracks != null;
        boolean initial = offlineTracks == null;
        boolean statusChanged = snapshot;
        if (snapshot) {
            if (!rescheduled) {
                rescheduled = true;
                restorePendingDownloads(changes, tracks);
            }
            if (tracks.equals(offlineTracks) && changes.equals(downloads)) return;
            downloads = changes;
            offlineTracks = tracks;
        } else {
            for (var entry : changes.entrySet()) {
                Library.Download before = downloads.put(entry.getKey(), entry.getValue());
                if (before == null || !before.state().equals(entry.getValue().state())) statusChanged = true;
            }
        }
        if (snapshot && offlinePage()) {
            rebuildRows(false);
            if (initial) restoreScroll();
        } else {
            if (statusChanged) updateStatus();
            if (snapshot) {
                adapter.notifyDataSetChanged();
            } else if (list != null) {
                // Byte progress does not affect list order, counts or unrelated covers.
                for (int i = 0; i < list.getChildCount(); i++) {
                    if (list.getChildAt(i).getTag() instanceof TrackRow row
                            && changes.containsKey(row.boundTrack.id())) row.refreshDownload();
                }
            }
        }
        if (snapshot || changes.containsKey(playingId)) updatePlayer();
    }

    private void restorePendingDownloads(Map<String, Library.Download> snapshot, List<Catalog.Track> tracks) {
        // WorkManager normally persists these. Repair interruptions between the DB
        // transaction and durable scheduling without submitting work on the UI thread.
        if (snapshot.values().stream().noneMatch(Library.Download::active)) return;
        android.content.Context context = getApplicationContext();
        Map<String, Catalog.Album> covers = albums;
        Map<String, Library.Download> pending = new java.util.HashMap<>(snapshot);
        network.execute(() -> {
            for (Catalog.Track track : tracks) {
                if (Thread.currentThread().isInterrupted()) return;
                Library.Download item = pending.get(track.id());
                if (item == null || !item.active()) continue;
                Catalog.Album album = covers.get(track.albumId());
                synchronized (library) {
                    Library.Download current = library.download(item.id());
                    if (current != null && current.active() && item.token().equals(current.token())) {
                        DownloadWorker.schedule(context, current, track.name(), album == null ? "" : album.cover(), false);
                    }
                }
            }
        });
    }

    private String downloadLabel(Library.Download item) {
        return switch (item.state()) {
            case "ready" -> (AudioFormat.lossless(item.format()) ? getString(R.string.lossless) : "") + item.format()
                    + " · " + size(item.bytes());
            case "running" -> item.total() > 0
                    ? getString(R.string.downloading) + Math.min(100, item.bytes() * 100 / item.total()) + "%"
                    : getString(R.string.downloading) + size(item.bytes());
            case "failed" -> getString(R.string.download_failed);
            default -> item.error().isEmpty() ? getString(R.string.queued_2) : getString(R.string.waiting_to_retry);
        };
    }

    private void downloadAction(Catalog.Track track) {
        Library.Download item = downloads.get(track.id());
        if (item == null) {
            enqueue(Collections.singletonList(track));
            return;
        }
        AlertDialog.Builder dialog = new AlertDialog.Builder(this).setTitle(track.name())
                .setNegativeButton(getString(R.string.close), null);
        if (item.ready()) {
            dialog.setMessage(downloadLabel(item))
                    .setPositiveButton(getString(R.string.delete_download), (d, which) -> remove(track.id()));
        } else if (item.active()) {
            dialog.setMessage(downloadLabel(item))
                    .setPositiveButton(getString(R.string.cancel_download), (d, which) -> remove(track.id()));
        } else {
            dialog.setMessage(item.error())
                    .setPositiveButton(getString(R.string.retry), (d, which) -> enqueue(Collections.singletonList(track)))
                    .setNeutralButton(getString(R.string.remove_entry), (d, which) -> remove(track.id()));
        }
        dialog.show();
    }

    private void remove(String id) {
        try {
            library.remove(id);
            DownloadWorker.cancel(this, id);
        } catch (Exception e) {
            toast(e.getMessage());
        }
    }

    private void enqueue(List<Catalog.Track> tracks) {
        if (tracks.isEmpty()) {
            toast(getString(R.string.no_songs_available_to_download));
            return;
        }
        int count = 0;
        for (Catalog.Track track : tracks) {
            Library.Download download = library.enqueue(track.id());
            if (download != null) {
                schedule(download, track, true);
                count++;
            }
        }
        toast(count > 0 ? quantity(R.plurals.added_tracks, count) : getString(R.string.these_songs_are_already_downloaded_or_queued));
        if (count > 0) requestDownloadNotifications();
    }

    private void requestDownloadNotifications() {
        if (Build.VERSION.SDK_INT >= 33
                && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
                && !getPreferences(MODE_PRIVATE).getBoolean("notificationsAsked", false)) {
            getPreferences(MODE_PRIVATE).edit().putBoolean("notificationsAsked", true).apply();
            requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, 101);
        }
    }

    private void schedule(Library.Download item, Catalog.Track track, boolean replace) {
        Catalog.Album album = albums.get(track.albumId());
        DownloadWorker.schedule(this, item, track.name(), album == null ? "" : album.cover(), replace);
    }

    private List<Catalog.Track> playableVisibleTracks() {
        return TrackSelection.playable(rows, offlinePage(), id -> library.hasLocal(downloads.get(id)));
    }

    private void playAllVisible(boolean shuffled) {
        List<Catalog.Track> tracks = playableVisibleTracks();
        if (tracks.isEmpty()) {
            toast(getString(offlinePage() ? R.string.no_offline_tracks : R.string.no_results));
            return;
        }
        if (controller != null) controller.setShuffleModeEnabled(shuffled);
        int startIndex = shuffled ? new java.util.Random().nextInt(tracks.size()) : 0;
        play(tracks, tracks.get(startIndex).id());
    }

    private void playVisible(String id) {
        List<Catalog.Track> tracks = playableVisibleTracks();
        if (offlinePage() && tracks.stream().noneMatch(track -> id.equals(track.id()))) {
            toast(getString(R.string.available_offline_when_the_download_finishes));
            return;
        }
        PlaybackMemory.Entry saved = memory.read();
        if (saved != null && saved.id().equals(id) && saved.position() > 0 && shouldOfferResume()) {
            askResume(saved, tracks, offlinePage(), false);
        } else {
            play(tracks, id);
        }
    }

    private boolean shouldOfferResume() {
        return controller != null && (controller.getCurrentMediaItem() == null
                || (!resumePrompted && !controller.getPlayWhenReady()));
    }

    private void play(List<Catalog.Track> tracks, String id) {
        startPlayback(tracks, id, C.TIME_UNSET, offlinePage());
    }

    private void startPlayback(List<Catalog.Track> tracks, String id, long position, boolean offline) {
        if (controller == null) {
            toast(getString(R.string.connecting_to_the_player));
            return;
        }
        List<MediaItem> queue = new ArrayList<>();
        int start = 0;
        for (Catalog.Track track : tracks) {
            if (id.equals(track.id())) start = queue.size();
            Catalog.Album album = albums.get(track.albumId());
            String coverUrl = album == null ? "" : album.cover();
            Bundle extra = new Bundle();
            extra.putString("album", track.albumId());
            extra.putBoolean("localOnly", offline);
            extra.putString("cover", coverUrl);
            Uri cached = artwork.cachedCoverUri(coverUrl);
            MediaMetadata.Builder meta = new MediaMetadata.Builder()
                    .setTitle(track.name()).setArtist(track.artist()).setExtras(extra);
            if (album != null) meta.setAlbumTitle(album.name());
            if (cached != null) meta.setArtworkUri(cached);
            else if (!coverUrl.isEmpty() && !offline) meta.setArtworkUri(Uri.parse(coverUrl));
            queue.add(new MediaItem.Builder().setMediaId(track.id())
                    .setUri(new Uri.Builder().scheme(offline ? "siren-local" : "siren")
                            .authority("song").appendPath(track.id()).build())
                    .setMediaMetadata(meta.build()).build());
        }
        if (queue.isEmpty()) return;
        resumePrompted = true;
        seekTargetPos = -1;
        lyricManualScrollUntil = 0;
        controller.setMediaItems(queue, start, position);
        controller.prepare();
        controller.play();
        updatePlayer();
    }

    private void openMiniPlayer() {
        if (currentTrack() == null) {
            promptLastPlayback(true);
        } else {
            openPlayerAnimated();
        }
    }

    private void promptLastPlayback(boolean openPlayer) {
        if (controller == null) {
            toast(getString(R.string.connecting_to_the_player));
            return;
        }
        PlaybackMemory.Entry saved = memory.read();
        if (saved == null) return;
        boolean offline = saved.offline() || offlinePage();
        if (offline && library.local(saved.id()) == null) {
            toast(getString(R.string.the_offline_audio_file_is_missing));
            return;
        }
        if (saved.position() > 0) {
            askResume(saved, Collections.singletonList(saved.track()), offline, openPlayer);
        } else {
            resume(saved, Collections.singletonList(saved.track()), 0, offline, openPlayer);
        }
    }

    private void askResume(PlaybackMemory.Entry saved, List<Catalog.Track> tracks,
                           boolean offline, boolean openPlayer) {
        new AlertDialog.Builder(this).setTitle(getString(R.string.resume_playback))
                .setMessage(saved.title() + getString(R.string.last_position) + time(saved.position()))
                .setNegativeButton(getString(R.string.cancel), null)
                .setNeutralButton(getString(R.string.start_over), (dialog, which) -> resume(saved, tracks, 0, offline, openPlayer))
                .setPositiveButton(getString(R.string.resume), (dialog, which) ->
                        resume(saved, tracks, saved.position(), offline, openPlayer)).show();
    }

    private void resume(PlaybackMemory.Entry saved, List<Catalog.Track> tracks, long position,
                        boolean offline, boolean openPlayer) {
        startPlayback(tracks, saved.id(), position, offline);
        if (openPlayer && !expanded) openPlayerAnimated();
    }

    private boolean canPause() {
        int state = controller.getPlaybackState();
        return controller.getPlayWhenReady() && controller.getPlayerError() == null
                && (state == Player.STATE_READY || state == Player.STATE_BUFFERING);
    }

    private void togglePlayback() {
        if (miniToggle != null && !expanded) pulse(miniToggle);
        if (playerToggle != null && expanded) pulse(playerToggle);
        if (controller == null || controller.getCurrentMediaItem() == null) {
            promptLastPlayback(false);
            return;
        }
        if (canPause()) {
            controller.pause();
        } else {
            if (controller.getPlaybackState() == Player.STATE_IDLE) controller.prepare();
            if (controller.getPlaybackState() == Player.STATE_ENDED) controller.seekToDefaultPosition();
            controller.play();
        }
    }

    private void clearPlayerRefs() {
        playerAlbum = null;
        playerTitle = null;
        playerArtist = null;
        playerTime = null;
        playerTotal = null;
        playerToggle = null;
        shuffle = null;
        repeat = null;
        playerDownload = null;
        playerLyrics = null;
        playerFavorite = null;
        playerDownloadLabel = null;
        playerLyricsLabel = null;
        playerMotion = null;
        playerCover = null;
        playerQuality = null;
        seek = null;
        lyricsPanel = null;
        lyricsScroll = null;
        lyricsContainer = null;
        lyricsEmpty = null;
        lyricViews.clear();
        if (lyricScrollAnim != null) {
            lyricScrollAnim.cancel();
            lyricScrollAnim = null;
        }
        coverScaledDown = false;
    }

    private void openPlayerAnimated() {
        if (expanded && playerLayer != null) return;
        hideKeyboard();
        expanded = true;
        boundPlayerCover = null;
        attachPlayerLayer(true);
        updatePlayer();
    }

    private void closePlayerAnimated() {
        if (!expanded) return;
        expanded = false;
        lyricsOpen = false;
        LinearLayout closing = playerLayer;
        playerLayer = null;
        clearPlayerRefs();
        boundPlayerCover = null;
        animateStatusBar(libraryTopColor);
        if (root != null) {
            root.animate().cancel();
            if (ValueAnimator.areAnimatorsEnabled()) {
                root.animate().scaleX(1f).scaleY(1f).alpha(1f).setDuration(260).setInterpolator(EASE_OUT).start();
            } else {
                root.setScaleX(1f);
                root.setScaleY(1f);
                root.setAlpha(1f);
            }
        }
        if (closing != null) {
            closing.animate().cancel();
            if (ValueAnimator.areAnimatorsEnabled() && stageRoot != null) {
                int h = stageRoot.getHeight() > 0 ? stageRoot.getHeight() : getResources().getDisplayMetrics().heightPixels;
                closing.animate().translationY(h).alpha(0.6f).setDuration(250).setInterpolator(EASE_IN_OUT)
                        .setListener(new AnimatorListenerAdapter() {
                            @Override public void onAnimationEnd(Animator animation) {
                                if (stageRoot != null) stageRoot.removeView(closing);
                            }
                        }).start();
            } else if (stageRoot != null) {
                stageRoot.removeView(closing);
            }
        }
        updatePlayer();
    }

    private void attachPlayerLayer(boolean animate) {
        if (stageRoot == null) return;
        if (playerLayer != null) stageRoot.removeView(playerLayer);
        clearPlayerRefs();
        playerTopColor = BACKGROUND;
        playerLayer = column();
        playerLayer.setBackgroundColor(BACKGROUND);
        applySafePadding();
        playerLayer.setClickable(true);
        playerLayer.setFocusable(true);
        drawPlayer(playerLayer);
        stageRoot.addView(playerLayer, new FrameLayout.LayoutParams(-1, -1));
        if (animate && ValueAnimator.areAnimatorsEnabled()) {
            int h = stageRoot.getHeight() > 0 ? stageRoot.getHeight() : getResources().getDisplayMetrics().heightPixels;
            playerLayer.setTranslationY(h);
            playerLayer.setAlpha(0.75f);
            playerLayer.animate().translationY(0f).alpha(1f).setDuration(320).setInterpolator(EASE_OUT).start();
            if (root != null) {
                root.animate().cancel();
                root.animate().scaleX(0.95f).scaleY(0.95f).alpha(0.55f).setDuration(280).setInterpolator(EASE_OUT).start();
            }
        } else if (root != null) {
            root.setScaleX(0.95f);
            root.setScaleY(0.95f);
            root.setAlpha(0.55f);
        }
    }

    private void drawMini() {
        boolean wide = isWide();
        mini = column();
        mini.setPadding(dp(8), dp(wide ? 5 : 8), dp(8), dp(wide ? 4 : 6));
        mini.setBackground(new RippleDrawable(ColorStateList.valueOf(RIPPLE), round(PANEL, wide ? 16 : 20), null));
        mini.setElevation(dp(8));
        mini.setContentDescription(getString(R.string.open_player));
        mini.setOnClickListener(v -> openMiniPlayer());
        attachSwipe(mini, () -> { if (controller != null) controller.seekToNext(); },
                () -> { if (controller != null) controller.seekToPrevious(); },
                this::openMiniPlayer, null);
        LinearLayout content = row();
        miniCover = cover(wide ? 9 : 12);
        int artSz = dp(wide ? 36 : 46);
        content.addView(miniCover, new LinearLayout.LayoutParams(artSz, artSz));
        LinearLayout texts = column();
        texts.setPadding(dp(wide ? 10 : 12), 0, dp(6), 0);
        miniTitle = movingLabel(wide ? 14 : 15, TEXT, true);
        miniArtist = movingLabel(wide ? 11 : 12, MUTED, false);
        texts.addView(miniTitle);
        add(texts, miniArtist, wide ? 1 : 3);
        content.addView(texts, weight());
        miniMotion = new PlaybackMotion(this, ACCENT);
        LinearLayout.LayoutParams motionSize = new LinearLayout.LayoutParams(dp(18), dp(wide ? 14 : 16));
        motionSize.rightMargin = dp(8);
        miniMotion.setVisibility(View.GONE);
        content.addView(miniMotion, motionSize);
        miniToggle = circle(icon(Icon.PLAY, getString(R.string.play), this::togglePlayback, true), true);
        content.addView(miniToggle, square(wide ? 36 : 42, 0));
        miniNext = ghost(icon(Icon.NEXT, getString(R.string.next_track), () -> {
            if (controller != null) controller.seekToNext();
        }, false), TEXT, 20);
        content.addView(miniNext, square(wide ? 36 : 40, 2));
        mini.addView(content);
        miniProgress = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        miniProgress.setMax(1000);
        miniProgress.setProgressTintList(ColorStateList.valueOf(ACCENT));
        miniProgress.setProgressBackgroundTintList(ColorStateList.valueOf(0x33ffffff));
        LinearLayout.LayoutParams progressSize = new LinearLayout.LayoutParams(-1, dp(2));
        progressSize.setMargins(dp(10), dp(wide ? 5 : 8), dp(10), dp(1));
        mini.addView(miniProgress, progressSize);
        add(root, mini, wide ? 5 : 8);
        mini.setVisibility(View.GONE);
    }

    private void drawPlayer(LinearLayout host) {
        boolean wide = isWide();
        var metrics = getResources().getDisplayMetrics();

        LinearLayout top = row();
        int topBtn = wide ? 40 : 48;
        top.addView(ghost(icon(Icon.BACK, getString(R.string.back), this::onBackPressed, false), TEXT, 22), square(topBtn, 0));
        LinearLayout headerCenter = wide ? row() : column();
        headerCenter.setGravity(Gravity.CENTER);
        headerCenter.setPadding(dp(8), dp(4), dp(8), dp(4));
        headerCenter.setBackground(new RippleDrawable(ColorStateList.valueOf(RIPPLE), null, round(0xffffffff, 12)));
        TextView nowLabel = label(wide ? getString(R.string.now_playing) + "  ·  " : getString(R.string.now_playing), wide ? 12 : 11, 0x99f4eee8, true);
        nowLabel.setGravity(Gravity.CENTER);
        playerAlbum = singleLineLabel(13, TEXT, true);
        playerAlbum.setGravity(Gravity.CENTER);
        headerCenter.addView(nowLabel);
        if (wide) headerCenter.addView(playerAlbum);
        else add(headerCenter, playerAlbum, 2);
        headerCenter.setOnClickListener(v -> {
            Catalog.Track track = currentTrack();
            if (track != null && albums.containsKey(track.albumId())) {
                lyricsOpen = false;
                expanded = false;
                openAlbum(albums.get(track.albumId()), offlinePage() || offlinePlayback());
            }
        });
        attachSwipe(headerCenter, null, null, null, this::onBackPressed);
        top.addView(headerCenter, weight());
        top.addView(ghost(icon(Icon.QUEUE, getString(R.string.queue), this::queueDialog, false), TEXT, 22), square(topBtn, 0));

        if (wide) {
            int maxByH = metrics.heightPixels - dp(108);
            int maxByW = (int) ((metrics.widthPixels - dp(96)) * 0.40f);
            playerCoverSize = Math.max(dp(164), Math.min(Math.min(maxByH, maxByW), dp(264)));
        } else {
            playerCoverSize = Math.min(metrics.widthPixels - dp(56), dp(364));
        }

        FrameLayout stage = new FrameLayout(this);
        stage.setClipChildren(false);
        playerCover = cover(wide ? 20 : 24);
        playerCover.setElevation(dp(14));
        playerCover.setOnClickListener(v -> toggleLyrics());
        attachSwipe(playerCover, () -> { if (controller != null) controller.seekToNext(); },
                () -> { if (controller != null) controller.seekToPrevious(); },
                null, this::onBackPressed);
        stage.addView(playerCover, new FrameLayout.LayoutParams(-1, -1));

        lyricsPanel = new FrameLayout(this);
        GradientDrawable glass = round(0xa80c0e14, wide ? 20 : 24);
        glass.setStroke(dp(1), 0x22ffffff);
        lyricsPanel.setBackground(glass);
        lyricsPanel.setClipToOutline(true);
        lyricsPanel.setElevation(dp(16));

        lyricsScroll = new ScrollView(this) {
            @Override public boolean dispatchTouchEvent(MotionEvent event) {
                int action = event.getActionMasked();
                if (action == MotionEvent.ACTION_DOWN || action == MotionEvent.ACTION_MOVE) {
                    getParent().requestDisallowInterceptTouchEvent(true);
                    if (lyricScrollAnim != null) lyricScrollAnim.cancel();
                    lyricManualScrollUntil = System.currentTimeMillis() + 3000;
                }
                return super.dispatchTouchEvent(event);
            }
        };
        lyricsScroll.setVerticalScrollBarEnabled(false);
        lyricsScroll.setVerticalFadingEdgeEnabled(true);
        lyricsScroll.setFadingEdgeLength(dp(wide ? 32 : 44));
        lyricsScroll.setOverScrollMode(View.OVER_SCROLL_ALWAYS);
        lyricsContainer = column();
        lyricsContainer.setPadding(dp(wide ? 14 : 20), 0, dp(wide ? 14 : 20), 0);
        lyricsScroll.addView(lyricsContainer, new FrameLayout.LayoutParams(-1, -2));
        lyricsPanel.addView(lyricsScroll, new FrameLayout.LayoutParams(-1, -1));

        lyricsEmpty = label(getString(R.string.loading_lyrics), wide ? 14 : 15, MUTED, false);
        lyricsEmpty.setGravity(Gravity.CENTER);
        lyricsEmpty.setPadding(dp(20), dp(20), dp(20), dp(20));
        lyricsEmpty.setOnClickListener(v -> {
            if (!lyricsLoading && lyricMessage == R.string.retry_lyrics) {
                lyricTrackId = "";
                loadLyricsForCurrent();
            } else toggleLyrics();
        });
        lyricsPanel.addView(lyricsEmpty, new FrameLayout.LayoutParams(-1, -1));
        stage.addView(lyricsPanel, new FrameLayout.LayoutParams(-1, -1));

        LinearLayout controls = column();
        if (wide) controls.setGravity(Gravity.CENTER_VERTICAL);

        playerTitle = movingLabel(wide ? 21 : 24, TEXT, true);
        playerArtist = movingLabel(wide ? 13 : 14, MUTED, false);
        LinearLayout headline = row();
        LinearLayout trackText = column();
        trackText.addView(playerTitle);
        add(trackText, playerArtist, wide ? 4 : 6);
        headline.addView(trackText, weight());
        playerMotion = new PlaybackMotion(this, ACCENT);
        LinearLayout.LayoutParams motionSize = new LinearLayout.LayoutParams(dp(26), dp(18));
        motionSize.leftMargin = dp(10);
        motionSize.rightMargin = dp(4);
        headline.addView(playerMotion, motionSize);
        playerFavorite = ghost(icon(Icon.HEART, getString(R.string.favorite), () -> {
            Catalog.Track track = currentTrack();
            if (track != null) {
                pulse(playerFavorite);
                setFavorites(Collections.singletonList(track.id()), !favorites.contains(track.id()));
            }
        }, false), TEXT, 22);
        headline.addView(playerFavorite, square(wide ? 42 : 48, 0));
        add(controls, headline, wide ? 0 : 8);

        playerQuality = label("", wide ? 11 : 12, ACCENT, true);
        playerQuality.setGravity(Gravity.CENTER_VERTICAL);
        playerQuality.setPadding(dp(10), dp(wide ? 4 : 5), dp(10), dp(wide ? 4 : 5));
        GradientDrawable pillBg = round(0x22f0bc84, 10);
        pillBg.setStroke(dp(1), 0x33f0bc84);
        playerQuality.setBackground(new RippleDrawable(ColorStateList.valueOf(RIPPLE), pillBg, null));
        playerQuality.setOnClickListener(v -> audioDetails());
        playerQuality.setContentDescription(getString(R.string.audio_details));
        LinearLayout.LayoutParams qualityParams = new LinearLayout.LayoutParams(-2, -2);
        qualityParams.topMargin = dp(wide ? 8 : 12);
        controls.addView(playerQuality, qualityParams);

        seek = new SeekBar(this);
        seek.setMax(1000);
        seek.setSplitTrack(false);
        seek.setProgressTintList(ColorStateList.valueOf(ACCENT));
        seek.setProgressBackgroundTintList(ColorStateList.valueOf(0x4dffffff));
        seek.setThumbTintList(ColorStateList.valueOf(ACCENT));
        seek.setPadding(dp(8), dp(wide ? 8 : 10), dp(8), dp(wide ? 8 : 10));
        seek.setContentDescription(getString(R.string.playback_position));
        seek.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar bar, int progress, boolean user) {
                if (user && duration() > 0) {
                    long preview = duration() * progress / 1000;
                    playerTime.setText(time(preview));
                    if (lyricsOpen) {
                        lyricManualScrollUntil = 0;
                        syncLyricsForPosition(preview, true, true);
                    }
                }
            }
            @Override public void onStartTrackingTouch(SeekBar bar) {
                seeking = true;
                lyricManualScrollUntil = 0;
            }
            @Override public void onStopTrackingTouch(SeekBar bar) {
                if (controller != null && duration() > 0) {
                    long target = duration() * bar.getProgress() / 1000;
                    seekTargetPos = target;
                    seekTargetUntil = System.currentTimeMillis() + 1200;
                    lyricManualScrollUntil = 0;
                    controller.seekTo(target);
                    playerTime.setText(time(target));
                    if (lyricsOpen) syncLyricsForPosition(target, true, true);
                }
                seeking = false;
            }
        });
        LinearLayout.LayoutParams seekParams = new LinearLayout.LayoutParams(-1, -2);
        seekParams.topMargin = dp(wide ? 8 : 14);
        controls.addView(seek, seekParams);

        LinearLayout times = row();
        playerTime = label("0:00", 12, MUTED, false);
        playerTotal = label("0:00", 12, MUTED, false);
        playerTotal.setGravity(Gravity.END);
        times.addView(playerTime, weight());
        times.addView(playerTotal, weight());
        add(controls, times, 2);

        int transportH = dp(wide ? 46 : 56);
        int toggleSz = wide ? 56 : 72;
        LinearLayout transport = row();
        shuffle = ghost(icon(Icon.ORDER, getString(R.string.play_in_order), () -> {
            if (controller != null) controller.setShuffleModeEnabled(!controller.getShuffleModeEnabled());
        }, false), TEXT, 22);
        transport.addView(shuffle, new LinearLayout.LayoutParams(0, transportH, 1));
        IconButton previous = ghost(icon(Icon.PREVIOUS, getString(R.string.previous_track), () -> {
            if (controller != null) controller.seekToPrevious();
        }, false), TEXT, 28);
        previous.setScaleType(ImageView.ScaleType.FIT_CENTER);
        previous.setPadding(dp(wide ? 10 : 13), dp(wide ? 10 : 13), dp(wide ? 10 : 13), dp(wide ? 10 : 13));
        transport.addView(previous, new LinearLayout.LayoutParams(0, transportH, 1));
        playerToggle = circle(icon(Icon.PLAY, getString(R.string.play), this::togglePlayback, true), true);
        playerToggle.setScaleType(ImageView.ScaleType.FIT_CENTER);
        playerToggle.setPadding(dp(wide ? 16 : 22), dp(wide ? 16 : 22), dp(wide ? 16 : 22), dp(wide ? 16 : 22));
        playerToggle.setElevation(dp(8));
        transport.addView(playerToggle, square(toggleSz, 0));
        IconButton next = ghost(icon(Icon.NEXT, getString(R.string.next_track), () -> {
            if (controller != null) controller.seekToNext();
        }, false), TEXT, 28);
        next.setScaleType(ImageView.ScaleType.FIT_CENTER);
        next.setPadding(dp(wide ? 10 : 13), dp(wide ? 10 : 13), dp(wide ? 10 : 13), dp(wide ? 10 : 13));
        transport.addView(next, new LinearLayout.LayoutParams(0, transportH, 1));
        repeat = ghost(icon(Icon.REPEAT, getString(R.string.repeat_off), () -> {
            if (controller != null) controller.setRepeatMode((controller.getRepeatMode() + 1) % 3);
        }, false), TEXT, 22);
        transport.addView(repeat, new LinearLayout.LayoutParams(0, transportH, 1));
        add(controls, transport, wide ? 6 : 12);

        LinearLayout extras = row();
        GradientDrawable extrasBg = round(0x16ffffff, wide ? 16 : 20);
        extrasBg.setStroke(dp(1), 0x14ffffff);
        extras.setBackground(extrasBg);
        extras.setPadding(dp(6), dp(wide ? 2 : 4), dp(6), dp(wide ? 2 : 4));

        int extraH = dp(wide ? 40 : 56);
        playerDownload = new IconButton(this);
        playerDownloadLabel = label(getString(R.string.download_2), wide ? 12 : 11, MUTED, false);
        extras.addView(playerExtraCell(playerDownload, Icon.DOWNLOAD, playerDownloadLabel, () -> {
            Catalog.Track track = currentTrack();
            if (track != null) downloadAction(track);
        }, wide), new LinearLayout.LayoutParams(0, extraH, 1));

        playerLyrics = new IconButton(this);
        playerLyricsLabel = label(getString(R.string.lyrics), wide ? 12 : 11, MUTED, false);
        extras.addView(playerExtraCell(playerLyrics, Icon.LYRICS, playerLyricsLabel, this::toggleLyrics, wide),
                new LinearLayout.LayoutParams(0, extraH, 1));

        IconButton shareIcon = new IconButton(this);
        TextView shareLabel = label(getString(R.string.share_3), wide ? 12 : 11, MUTED, false);
        extras.addView(playerExtraCell(shareIcon, Icon.SHARE, shareLabel, () -> {
            Catalog.Track track = currentTrack();
            if (track != null) shareTrack(track);
        }, wide), new LinearLayout.LayoutParams(0, extraH, 1));
        add(controls, extras, wide ? 10 : 16);

        if (wide) {
            host.addView(top);
            LinearLayout split = row();
            split.setGravity(Gravity.CENTER_VERTICAL);
            split.setPadding(dp(8), 0, dp(8), dp(4));
            split.addView(stage, new LinearLayout.LayoutParams(playerCoverSize, playerCoverSize));
            LinearLayout.LayoutParams ctrlLp = new LinearLayout.LayoutParams(0, -2, 1);
            ctrlLp.leftMargin = dp(28);
            split.addView(controls, ctrlLp);
            host.addView(split, new LinearLayout.LayoutParams(-1, 0, 1));
        } else {
            ScrollView scroll = new ScrollView(this);
            scroll.setFillViewport(true);
            scroll.setVerticalScrollBarEnabled(false);
            host.addView(scroll, new LinearLayout.LayoutParams(-1, -1));
            LinearLayout content = column();
            scroll.addView(content);
            content.addView(top);
            content.addView(new View(this), new LinearLayout.LayoutParams(-1, 0, 1));
            LinearLayout.LayoutParams stageParams = new LinearLayout.LayoutParams(playerCoverSize, playerCoverSize);
            stageParams.topMargin = dp(12);
            stageParams.bottomMargin = dp(12);
            stageParams.gravity = Gravity.CENTER_HORIZONTAL;
            content.addView(stage, stageParams);
            content.addView(new View(this), new LinearLayout.LayoutParams(-1, 0, 1));
            content.addView(controls, new LinearLayout.LayoutParams(-1, -2));
            content.addView(new View(this), new LinearLayout.LayoutParams(-1, dp(8)));
        }
        syncLyricsVisibility(false);
        if (lyricsOpen) loadLyricsForCurrent();
    }

    private LinearLayout playerExtraCell(IconButton iconView, Icon symbol, TextView caption, Runnable click, boolean horizontal) {
        LinearLayout cell = horizontal ? row() : column();
        cell.setGravity(Gravity.CENTER);
        cell.setBackground(new RippleDrawable(ColorStateList.valueOf(RIPPLE), null, round(0xffffffff, 14)));
        iconView.setBackground(null);
        iconView.setPadding(0, 0, 0, 0);
        iconView.setMinimumWidth(0);
        iconView.setMinimumHeight(0);
        iconView.setPassive();
        iconView.setScaleType(ImageView.ScaleType.FIT_CENTER);
        iconView.show(symbol, caption.getText(), TEXT);
        cell.setContentDescription(caption.getText());
        cell.setTooltipText(caption.getText());
        int iconSz = dp(horizontal ? 18 : 22);
        cell.addView(iconView, new LinearLayout.LayoutParams(iconSz, iconSz));
        caption.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, -2);
        if (horizontal) lp.leftMargin = dp(6);
        else lp.topMargin = dp(4);
        cell.addView(caption, lp);
        cell.setOnClickListener(v -> click.run());
        return cell;
    }

    private void toggleLyrics() {
        if (currentTrack() == null) return;
        lyricsOpen = !lyricsOpen;
        syncLyricsVisibility(true);
        if (lyricsOpen) {
            lyricManualScrollUntil = 0;
            loadLyricsForCurrent();
        }
    }

    private void syncLyricsVisibility(boolean animate) {
        if (lyricsPanel == null || playerCover == null) return;
        if (playerLyrics != null) playerLyrics.show(Icon.LYRICS, getString(R.string.lyrics), lyricsOpen ? ACCENT : TEXT);
        if (playerLyricsLabel != null) playerLyricsLabel.setTextColor(lyricsOpen ? ACCENT : MUTED);
        float coverScale = lyricsOpen ? 0.97f : (playingNow ? 1f : 0.94f);
        float coverAlpha = lyricsOpen ? 0.30f : 1f;
        lyricsPanel.animate().cancel();
        playerCover.animate().cancel();
        if (animate && ValueAnimator.areAnimatorsEnabled()) {
            playerCover.animate().alpha(coverAlpha).scaleX(coverScale).scaleY(coverScale)
                    .setDuration(240).setInterpolator(EASE_OUT).start();
            if (lyricsOpen) {
                lyricsPanel.setVisibility(View.VISIBLE);
                lyricsPanel.setAlpha(0f);
                lyricsPanel.setScaleX(0.96f);
                lyricsPanel.setScaleY(0.96f);
                lyricsPanel.animate().alpha(1f).scaleX(1f).scaleY(1f)
                        .setDuration(240).setInterpolator(EASE_OUT).setListener(null).start();
            } else {
                lyricsPanel.animate().alpha(0f).scaleX(0.96f).scaleY(0.96f)
                        .setDuration(200).setInterpolator(EASE_IN_OUT)
                        .setListener(new AnimatorListenerAdapter() {
                            @Override public void onAnimationEnd(Animator animation) {
                                if (!lyricsOpen && lyricsPanel != null) lyricsPanel.setVisibility(View.GONE);
                            }
                        }).start();
            }
        } else {
            lyricsPanel.setVisibility(lyricsOpen ? View.VISIBLE : View.GONE);
            lyricsPanel.setAlpha(1f);
            lyricsPanel.setScaleX(1f);
            lyricsPanel.setScaleY(1f);
            playerCover.setAlpha(coverAlpha);
            playerCover.setScaleX(coverScale);
            playerCover.setScaleY(coverScale);
        }
    }

    private void loadLyricsForCurrent() {
        Catalog.Track track = currentTrack();
        if (track == null || !expanded) return;
        boolean local = offlinePlayback();
        if (track.id().equals(lyricTrackId) && local == lyricLocalOnly
                && (lyricsLoading || !lyricLines.isEmpty() || lyricMessage == R.string.no_lyrics_available)) {
            renderLyricsState();
            syncLyricsForPosition(effectivePosition(), false, true);
            return;
        }
        int request = ++lyricRequest;
        String id = track.id();
        lyricTrackId = id;
        lyricLocalOnly = local;
        lyricsLoading = true;
        lyricLines.clear();
        activeLyric = -1;
        renderLyricsState();
        network.execute(() -> {
            List<Lyrics.Line> parsed;
            int message = R.string.no_lyrics_available;
            try {
                parsed = Lyrics.parse(artwork.lyric(id, local));
            } catch (LyricCache.OfflineMiss e) {
                message = R.string.lyrics_not_cached;
                parsed = Collections.emptyList();
            } catch (Exception e) {
                message = R.string.retry_lyrics;
                parsed = Collections.emptyList();
            }
            List<Lyrics.Line> result = parsed;
            int emptyMessage = message;
            main.post(() -> {
                if (isDestroyed() || request != lyricRequest) return;
                lyricsLoading = false;
                lyricMessage = emptyMessage;
                lyricLines.clear();
                lyricLines.addAll(result);
                activeLyric = -1;
                renderLyricsState();
                syncLyricsForPosition(effectivePosition(), false, true);
            });
        });
    }

    private void renderLyricsState() {
        if (lyricsScroll == null || lyricsContainer == null || lyricsEmpty == null) return;
        if (lyricsLoading) {
            lyricsScroll.setVisibility(View.GONE);
            lyricsEmpty.setVisibility(View.VISIBLE);
            lyricsEmpty.setText(getString(R.string.loading_lyrics));
        } else if (lyricLines.isEmpty()) {
            lyricsScroll.setVisibility(View.GONE);
            lyricsEmpty.setVisibility(View.VISIBLE);
            lyricsEmpty.setText(lyricMessage == 0 ? R.string.no_lyrics_available : lyricMessage);
        } else {
            lyricsEmpty.setVisibility(View.GONE);
            lyricsScroll.setVisibility(View.VISIBLE);
            rebuildLyricViews();
        }
    }

    private void rebuildLyricViews() {
        if (lyricsContainer == null) return;
        lyricsContainer.removeAllViews();
        lyricViews.clear();
        activeLyric = -1;
        int spacer = Math.max(dp(80), playerCoverSize / 2);
        boolean wide = isWide();
        int padV = dp(wide ? 8 : 11);
        int idleSp = wide ? 13 : 15;
        lyricsContainer.addView(new View(this), new LinearLayout.LayoutParams(-1, spacer));
        for (int i = 0; i < lyricLines.size(); i++) {
            Lyrics.Line item = lyricLines.get(i);
            boolean timed = item.timeMs() >= 0;
            TextView lineView = new TextView(this);
            lineView.setGravity(Gravity.CENTER);
            lineView.setPadding(dp(8), padV, dp(8), padV);
            lineView.setLineSpacing(dp(wide ? 3 : 4), 1f);
            lineView.setText(item.text());
            lineView.setTextSize(idleSp);
            lineView.setTextColor(timed ? 0x8cf4eee8 : 0xddece6e0);
            lineView.setTypeface(Typeface.DEFAULT, Typeface.NORMAL);
            lineView.setBackground(new RippleDrawable(ColorStateList.valueOf(0x1fffffff), null, round(0xffffffff, 10)));
            int index = i;
            lineView.setOnClickListener(v -> {
                if (timed && controller != null) {
                    seekTargetPos = item.timeMs();
                    seekTargetUntil = System.currentTimeMillis() + 1200;
                    lyricManualScrollUntil = 0;
                    controller.seekTo(item.timeMs());
                    if (!controller.isPlaying()) controller.play();
                    syncLyricsForPosition(item.timeMs(), true, true);
                } else {
                    toggleLyrics();
                }
            });
            lyricViews.add(lineView);
            lyricsContainer.addView(lineView, new LinearLayout.LayoutParams(-1, -2));
        }
        lyricsContainer.addView(new View(this), new LinearLayout.LayoutParams(-1, spacer));
    }

    private void applyLyricHighlight(int prev, int next) {
        boolean wide = isWide();
        if (prev >= 0 && prev < lyricViews.size()) {
            TextView oldView = lyricViews.get(prev);
            oldView.setTextSize(wide ? 13 : 15);
            oldView.setTextColor(0x8cf4eee8);
            oldView.setTypeface(Typeface.DEFAULT, Typeface.NORMAL);
        }
        if (next >= 0 && next < lyricViews.size()) {
            TextView newView = lyricViews.get(next);
            newView.setTextSize(wide ? 16 : 18);
            newView.setTextColor(ACCENT);
            newView.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        }
    }

    private void syncLyricsForPosition(long positionMs, boolean animate, boolean force) {
        if (!expanded || !lyricsOpen || lyricLines.isEmpty() || lyricViews.isEmpty() || lyricsScroll == null) return;
        int next = Lyrics.activeIndex(lyricLines, positionMs);
        int prev = activeLyric;
        boolean changed = next != prev;
        if (changed) {
            activeLyric = next;
            applyLyricHighlight(prev, next);
        }
        if (next >= 0 && (force || (changed && System.currentTimeMillis() > lyricManualScrollUntil))) {
            scrollLyricToCenter(next, animate);
        } else if (next < 0 && force) {
            lyricsScroll.post(() -> {
                if (lyricsScroll != null) lyricsScroll.scrollTo(0, 0);
            });
        }
    }

    private void scrollLyricToCenter(int index, boolean animate) {
        if (lyricsScroll == null || lyricsContainer == null || index < 0 || index >= lyricViews.size()) return;
        TextView target = lyricViews.get(index);
        lyricsContainer.post(() -> {
            if (lyricsScroll == null || lyricsContainer == null || target.getParent() != lyricsContainer) return;
            int viewH = lyricsScroll.getHeight();
            if (viewH <= 0) viewH = playerCoverSize;
            int centerY = target.getTop() + target.getHeight() / 2 - viewH / 2;
            int maxScroll = Math.max(0, lyricsContainer.getHeight() - viewH);
            int clamped = Math.max(0, Math.min(centerY, maxScroll));
            if (lyricScrollAnim != null) lyricScrollAnim.cancel();
            if (animate && ValueAnimator.areAnimatorsEnabled()) {
                lyricScrollAnim = ObjectAnimator.ofInt(lyricsScroll, "scrollY", lyricsScroll.getScrollY(), clamped);
                lyricScrollAnim.setDuration(300);
                lyricScrollAnim.setInterpolator(EASE_OUT);
                lyricScrollAnim.start();
            } else {
                lyricsScroll.scrollTo(0, clamped);
            }
        });
    }

    private void tintPlayer(Bitmap image) {
        if (!expanded || playerLayer == null) return;
        int nextColor = extractColor(image, 0.36f);
        animatePlayerColor(nextColor);
    }

    private void applyGradient(View target, int color) {
        if (target == null) return;
        GradientDrawable gradient = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{color, blend(color, BACKGROUND, 0.48f), blend(color, BACKGROUND, 0.86f), BACKGROUND});
        target.setBackground(gradient);
    }

    private void setStatusBarImmediate(int color) {
        currentStatusColor = color;
        getWindow().setStatusBarColor(color);
    }

    private void animateStatusBar(int toColor) {
        if (colorAnim != null) colorAnim.cancel();
        if (!ValueAnimator.areAnimatorsEnabled() || currentStatusColor == toColor) {
            setStatusBarImmediate(toColor);
            return;
        }
        colorAnim = ValueAnimator.ofArgb(currentStatusColor, toColor);
        colorAnim.setDuration(280);
        colorAnim.setInterpolator(EASE_OUT);
        colorAnim.addUpdateListener(anim -> setStatusBarImmediate((int) anim.getAnimatedValue()));
        colorAnim.start();
    }

    private void animatePlayerColor(int toColor) {
        if (playerLayer == null) return;
        if (colorAnim != null) colorAnim.cancel();
        int fromColor = playerTopColor;
        playerTopColor = toColor;
        if (!ValueAnimator.areAnimatorsEnabled() || fromColor == toColor) {
            applyGradient(playerLayer, toColor);
            setStatusBarImmediate(toColor);
            return;
        }
        colorAnim = ValueAnimator.ofArgb(fromColor, toColor);
        colorAnim.setDuration(360);
        colorAnim.setInterpolator(EASE_OUT);
        colorAnim.addUpdateListener(anim -> {
            int value = (int) anim.getAnimatedValue();
            if (expanded && playerLayer != null) {
                applyGradient(playerLayer, value);
                setStatusBarImmediate(value);
            }
        });
        colorAnim.start();
    }

    private void animateCoverIn(ImageView view) {
        if (view == null || !ValueAnimator.areAnimatorsEnabled()) return;
        view.animate().cancel();
        view.setAlpha(0.55f);
        view.animate().alpha(view == playerCover && lyricsOpen ? 0.30f : 1f)
                .setDuration(200).setInterpolator(EASE_OUT).start();
    }

    private void pulse(View view) {
        if (view == null || !ValueAnimator.areAnimatorsEnabled()) return;
        view.animate().cancel();
        view.setScaleX(0.88f);
        view.setScaleY(0.88f);
        view.animate().scaleX(1f).scaleY(1f).setDuration(190).setInterpolator(EASE_OUT).start();
    }

    private int extractColor(Bitmap image, float maxValue) {
        int fallback = 0xff222532;
        if (image == null) return fallback;
        try {
            Bitmap sample = Bitmap.createScaledBitmap(image, 16, 16, true);
            float bestScore = -1f;
            float[] bestHsv = new float[3];
            float[] hsv = new float[3];
            int count = 0;
            float sumR = 0, sumG = 0, sumB = 0;
            for (int y = 0; y < 16; y++) {
                for (int x = 0; x < 16; x++) {
                    int px = sample.getPixel(x, y);
                    sumR += Color.red(px);
                    sumG += Color.green(px);
                    sumB += Color.blue(px);
                    count++;
                    Color.colorToHSV(px, hsv);
                    if (hsv[2] < 0.14f || (hsv[2] > 0.94f && hsv[1] < 0.12f)) continue;
                    float score = hsv[1] * hsv[1] * 0.72f + (1f - Math.abs(hsv[2] - 0.55f)) * 0.28f;
                    if (score > bestScore) {
                        bestScore = score;
                        System.arraycopy(hsv, 0, bestHsv, 0, 3);
                    }
                }
            }
            if (bestScore < 0f && count > 0) {
                Color.RGBToHSV(Math.round(sumR / count), Math.round(sumG / count), Math.round(sumB / count), bestHsv);
            }
            if (bestHsv[1] >= 0.12f) bestHsv[1] = Math.max(0.24f, Math.min(bestHsv[1] * 0.85f, 0.62f));
            else bestHsv[1] = Math.min(bestHsv[1], 0.15f);
            bestHsv[2] = Math.max(0.18f, Math.min(Math.max(bestHsv[2] * 0.62f, 0.22f), maxValue));
            return Color.HSVToColor(bestHsv);
        } catch (RuntimeException ignored) {
            return fallback;
        }
    }

    private int blend(int from, int to, float amount) {
        float keep = 1f - amount;
        return Color.rgb((int) (Color.red(from) * keep + Color.red(to) * amount),
                (int) (Color.green(from) * keep + Color.green(to) * amount),
                (int) (Color.blue(from) * keep + Color.blue(to) * amount));
    }

    private void shareTrack(Catalog.Track track) {
        Catalog.Album album = albums.get(track.albumId());
        new TrackShare(this, network, track, album == null ? "" : album.cover(), offlinePlayback())
                .choose(() -> enqueue(Collections.singletonList(track)));
    }

    private boolean offlinePlayback() {
        MediaItem item = controller == null ? null : controller.getCurrentMediaItem();
        if (item == null) return false;
        Bundle extras = item.mediaMetadata.extras;
        return (extras != null && extras.getBoolean("localOnly"))
                || (item.localConfiguration != null && "siren-local".equals(item.localConfiguration.uri.getScheme()));
    }

    private Catalog.Track currentTrack() {
        if (controller == null || controller.getCurrentMediaItem() == null) return null;
        MediaItem item = controller.getCurrentMediaItem();
        MediaMetadata itemMeta = item.mediaMetadata;
        MediaMetadata merged = controller.getMediaMetadata();
        Bundle extras = itemMeta.extras != null ? itemMeta.extras : merged.extras;
        String album = extras == null ? "" : extras.getString("album", "");
        String title = string(itemMeta.title);
        if (title.isEmpty()) title = string(merged.title);
        String artist = string(itemMeta.artist);
        if (artist.isEmpty()) artist = string(merged.artist);
        return new Catalog.Track(item.mediaId, album, title, artist);
    }

    private String resolveCoverUrl(Catalog.Track track, MediaItem item) {
        if (item != null && item.mediaMetadata.extras != null) {
            String url = item.mediaMetadata.extras.getString("cover", "");
            if (!url.isEmpty()) return url;
        }
        if (track != null && !track.albumId().isEmpty()) {
            Catalog.Album album = albums.get(track.albumId());
            if (album != null && !album.cover().isEmpty()) return album.cover();
        }
        if (item != null && item.mediaMetadata.artworkUri != null) {
            String scheme = item.mediaMetadata.artworkUri.getScheme();
            if ("http".equals(scheme) || "https".equals(scheme)) return item.mediaMetadata.artworkUri.toString();
        }
        return "";
    }

    private long effectivePosition() {
        if (controller == null) return 0;
        long actual = Math.max(0, controller.getCurrentPosition());
        if (seekTargetPos >= 0) {
            if (Math.abs(actual - seekTargetPos) < 1500 || System.currentTimeMillis() > seekTargetUntil) {
                seekTargetPos = -1;
                return actual;
            }
            return seekTargetPos;
        }
        return actual;
    }

    private void revealMini() {
        if (mini == null || mini.getVisibility() == View.VISIBLE) return;
        mini.setVisibility(View.VISIBLE);
        if (ValueAnimator.areAnimatorsEnabled()) {
            mini.setAlpha(0f);
            mini.setTranslationY(dp(28));
            mini.animate().alpha(1f).translationY(0f).setDuration(240).setInterpolator(EASE_OUT).start();
        }
    }

    private void updatePlayer() {
        if (root == null) return;
        Catalog.Track track = currentTrack();
        if (track == null) {
            showLastPlayback();
            return;
        }
        boolean buffering = controller.getPlaybackState() == Player.STATE_BUFFERING;
        boolean error = controller.getPlayerError() != null;
        boolean playing = controller.isPlaying();
        boolean pausable = canPause();
        String toggle = getString(pausable ? R.string.pause : R.string.play);
        Icon transport = pausable ? Icon.PAUSE : Icon.PLAY;
        String artist = error ? getString(R.string.playback_failed_tap_play_to_retry) : buffering ? getString(R.string.buffering) : track.artist();
        long position = effectivePosition();
        long duration = duration();
        markPlaying(track.id(), track.albumId(), playing);
        if (mini != null) {
            revealMini();
            if (!TextUtils.equals(mini.getContentDescription(), getString(R.string.open_player)))
                mini.setContentDescription(getString(R.string.open_player));
            setText(miniTitle, track.name());
            setText(miniArtist, artist);
            miniToggle.show(transport, toggle, DARK_ACCENT);
            miniMotion.setVisibility(playing ? View.VISIBLE : View.GONE);
            miniMotion.setPlaying(playing);
            if (miniNext != null) {
                miniNext.setVisibility(View.VISIBLE);
                enable(miniNext, controller.getMediaItemCount() > 1);
            }
            int progress = duration > 0 ? (int) Math.min(1000, 1000 * position / duration) : 0;
            if (miniProgress.getProgress() != progress) miniProgress.setProgress(progress);
            miniProgress.setVisibility(View.VISIBLE);
        }
        if (expanded && playerLayer != null) {
            Catalog.Album album = albums.get(track.albumId());
            if (playerAlbum != null) setText(playerAlbum, album != null ? album.name() : "");
            setText(playerTitle, track.name());
            setText(playerArtist, artist);
            setText(playerQuality, playbackQuality());
            playerQuality.setVisibility(View.VISIBLE);
            updateHeart(playerFavorite, favorites.contains(track.id()), track.name());
            enable(playerFavorite, true);
            playerToggle.show(transport, toggle, DARK_ACCENT);
            playerMotion.setPlaying(playing);
            if (playerCover != null && !lyricsOpen) {
                boolean shouldShrink = !playing;
                if (shouldShrink != coverScaledDown) {
                    coverScaledDown = shouldShrink;
                    float s = shouldShrink ? 0.94f : 1f;
                    if (ValueAnimator.areAnimatorsEnabled()) {
                        playerCover.animate().scaleX(s).scaleY(s).setDuration(260).setInterpolator(EASE_OUT).start();
                    } else {
                        playerCover.setScaleX(s);
                        playerCover.setScaleY(s);
                    }
                }
            }
            boolean shuffled = controller.getShuffleModeEnabled();
            shuffle.show(shuffled ? Icon.SHUFFLE : Icon.ORDER,
                    getString(shuffled ? R.string.shuffle : R.string.play_in_order), shuffled ? ACCENT : TEXT);
            int repeatMode = controller.getRepeatMode();
            String repeatLabel = switch (repeatMode) {
                case Player.REPEAT_MODE_ONE -> getString(R.string.repeat_one);
                case Player.REPEAT_MODE_ALL -> getString(R.string.repeat_all);
                case Player.REPEAT_MODE_OFF -> getString(R.string.repeat_off);
                default -> getString(R.string.repeat_off);
            };
            repeat.show(repeatMode == Player.REPEAT_MODE_ONE ? Icon.REPEAT_ONE : Icon.REPEAT,
                    repeatLabel, repeatMode == Player.REPEAT_MODE_OFF ? TEXT : ACCENT);
            Library.Download download = downloads.get(track.id());
            boolean downloaded = download != null && download.ready();
            boolean dlActive = download != null && download.active();
            boolean dlFailed = download != null && "failed".equals(download.state());
            playerDownload.show(downloaded ? Icon.DONE : Icon.DOWNLOAD,
                    download == null ? getString(R.string.download_original) : downloadLabel(download),
                    dlFailed ? 0xffe8837a : (downloaded || dlActive) ? ACCENT : TEXT);
            if (playerDownloadLabel != null) {
                setText(playerDownloadLabel, downloaded ? getString(R.string.downloaded_short)
                        : dlFailed ? getString(R.string.retry)
                        : dlActive ? getString(R.string.downloading).trim()
                        : getString(R.string.download_2));
                playerDownloadLabel.setTextColor(dlFailed ? 0xffe8837a : (downloaded || dlActive) ? ACCENT : MUTED);
            }
            enable((View) playerDownload.getParent(), true);
            seek.setEnabled(duration > 0 && controller.isCurrentMediaItemSeekable());
            if (!seeking) {
                int progress = duration > 0 ? (int) Math.min(1000, 1000 * position / duration) : 0;
                if (seek.getProgress() != progress) seek.setProgress(progress);
                setText(playerTime, time(position));
            }
            setText(playerTotal, duration > 0 ? time(duration) : "--:--");
            if (lyricsOpen) {
                if (!track.id().equals(lyricTrackId) || lyricLocalOnly != offlinePlayback()) loadLyricsForCurrent();
                else if (!seeking) syncLyricsForPosition(position, true, false);
            }
        }
        MediaItem item = controller.getCurrentMediaItem();
        String coverUrl = resolveCoverUrl(track, item);
        boolean offlineOnly = offlinePlayback();
        if (mini != null && !coverUrl.equals(boundMiniCover)) {
            boolean hadCover = boundMiniCover != null;
            boundMiniCover = coverUrl;
            artwork.bind(miniCover, coverUrl, offlineOnly, img -> {
                if (hadCover) animateCoverIn(miniCover);
            });
        }
        if (expanded && playerCover != null && !coverUrl.equals(boundPlayerCover)) {
            boolean hadCover = boundPlayerCover != null;
            boundPlayerCover = coverUrl;
            artwork.bind(playerCover, coverUrl, offlineOnly, img -> {
                tintPlayer(img);
                if (hadCover) animateCoverIn(playerCover);
            });
        }
    }

    private void markPlaying(String id, String album, boolean playing) {
        if (id.equals(playingId) && album.equals(playingAlbum) && playing == playingNow) return;
        playingId = id;
        playingAlbum = album;
        playingNow = playing;
        if (adapter != null) adapter.notifyDataSetChanged();
    }

    private void showLastPlayback() {
        PlaybackMemory.Entry saved = memory.read();
        markPlaying("", "", false);
        if (mini != null) {
            if (saved == null) mini.setVisibility(View.GONE);
            else revealMini();
            miniProgress.setProgress(0);
            miniProgress.setVisibility(View.INVISIBLE);
            if (saved != null) {
                setText(miniTitle, saved.title());
                setText(miniArtist, getString(R.string.last_played) + time(saved.position()));
                miniToggle.show(Icon.PLAY, getString(R.string.resume_2), DARK_ACCENT);
                miniMotion.setVisibility(View.GONE);
                miniMotion.setPlaying(false);
                if (miniNext != null) miniNext.setVisibility(View.GONE);
                String description = getString(R.string.last_played_2) + saved.title();
                if (!TextUtils.equals(mini.getContentDescription(), description))
                    mini.setContentDescription(description);
            }
        }
        if (expanded && playerLayer != null) {
            Catalog.Album album = saved == null ? null : albums.get(saved.albumId());
            if (playerAlbum != null) setText(playerAlbum, album == null ? "" : album.name());
            setText(playerTitle, saved == null ? getString(R.string.nothing_playing) : saved.title());
            setText(playerArtist, saved == null ? getString(R.string.choose_a_song_from_the_list) : getString(R.string.last_played) + time(saved.position()));
            playerToggle.show(Icon.PLAY, getString(saved == null ? R.string.play : R.string.resume_2), DARK_ACCENT);
            playerMotion.setPlaying(false);
            enable((View) playerDownload.getParent(), false);
            seek.setEnabled(false);
            setText(playerQuality, "");
            playerQuality.setVisibility(View.INVISIBLE);
            enable(playerFavorite, false);
            setText(playerTotal, "--:--");
        }
        if (saved != null) {
            Catalog.Album album = albums.get(saved.albumId());
            String cover = album == null ? "" : album.cover();
            if (mini != null && !cover.equals(boundMiniCover)) {
                boundMiniCover = cover;
                artwork.bind(miniCover, cover, saved.offline() || offlinePage());
            }
            if (expanded && playerCover != null && !cover.equals(boundPlayerCover)) {
                boundPlayerCover = cover;
                artwork.bind(playerCover, cover, saved.offline() || offlinePage(), this::tintPlayer);
            }
        }
    }

    private Format selectedAudio() {
        if (controller == null) return null;
        for (Tracks.Group group : controller.getCurrentTracks().getGroups()) {
            if (group.getType() != C.TRACK_TYPE_AUDIO) continue;
            for (int i = 0; i < group.length; i++) {
                if (group.isTrackSelected(i)) return group.getTrackFormat(i);
            }
        }
        return null;
    }

    private String playbackQuality() {
        Format format = selectedAudio();
        return format == null ? getString(R.string.reading_audio_format) : describeAudio(format) + "  ›";
    }

    private void audioDetails() {
        Catalog.Track track = currentTrack();
        if (track == null) return;
        Format format = selectedAudio();
        List<String> fields = new ArrayList<>();
        Catalog.Album album = albums.get(track.albumId());
        if (album != null) fields.add(getString(R.string.album) + album.name());
        if (!track.artist().isEmpty()) fields.add(getString(R.string.artist) + track.artist());
        fields.add(getString(R.string.track_id) + track.id());
        if (format == null) fields.add(getString(R.string.reading_audio_track_information));
        else {
            fields.add(getString(R.string.quality) + describeAudio(format));
            if (format.sampleMimeType != null) fields.add(getString(R.string.audio_type) + format.sampleMimeType);
            if (format.codecs != null) fields.add(getString(R.string.codec_identifier) + format.codecs);
            if (format.sampleRate > 0) fields.add(getString(R.string.sample_rate) + format.sampleRate + " Hz");
            if (format.channelCount > 0) fields.add(getString(R.string.channels) + format.channelCount);
            if (format.averageBitrate > 0) fields.add(getString(R.string.average_bitrate) + format.averageBitrate + " bps");
            if (format.peakBitrate > 0 && format.peakBitrate != format.averageBitrate)
                fields.add(getString(R.string.peak_bitrate) + format.peakBitrate + " bps");
        }
        if (duration() > 0) fields.add(getString(R.string.duration) + time(duration()));
        Library.Download download = downloads.get(track.id());
        if (download != null && download.ready() && library.local(track.id()) != null) {
            fields.add(getString(R.string.offline_file) + download.format());
            fields.add(getString(R.string.file_size) + size(download.bytes()) + "（" + download.bytes() + getString(R.string.bytes));
        }
        new AlertDialog.Builder(this).setTitle(getString(R.string.audio_details_2) + track.name())
                .setMessage(String.join("\n", fields)).setPositiveButton(getString(R.string.close), null).show();
    }

    private String describeAudio(Format format) {
        List<String> details = new ArrayList<>();
        String mime = format.sampleMimeType == null ? "" : format.sampleMimeType;
        details.add(switch (mime) {
            case MimeTypes.AUDIO_RAW -> getString(R.string.lossless_pcm);
            case MimeTypes.AUDIO_FLAC -> getString(R.string.lossless_flac);
            case MimeTypes.AUDIO_ALAC -> getString(R.string.lossless_alac);
            case MimeTypes.AUDIO_MPEG -> "MP3";
            case MimeTypes.AUDIO_MPEG_L2 -> "MPEG Layer II";
            case MimeTypes.AUDIO_MPEG_L1 -> "MPEG Layer I";
            case MimeTypes.AUDIO_AAC -> "AAC";
            case MimeTypes.AUDIO_OPUS -> "Opus";
            case MimeTypes.AUDIO_VORBIS -> "Vorbis";
            default -> mime.isEmpty() ? getString(R.string.audio) : mime;
        });
        int bits = switch (format.pcmEncoding) {
            case C.ENCODING_PCM_8BIT -> 8;
            case C.ENCODING_PCM_16BIT, C.ENCODING_PCM_16BIT_BIG_ENDIAN -> 16;
            case C.ENCODING_PCM_24BIT, C.ENCODING_PCM_24BIT_BIG_ENDIAN -> 24;
            case C.ENCODING_PCM_32BIT, C.ENCODING_PCM_32BIT_BIG_ENDIAN, C.ENCODING_PCM_FLOAT -> 32;
            case C.ENCODING_INVALID, Format.NO_VALUE -> 0;
            default -> 0;
        };
        if (bits > 0) details.add(bits + " bit");
        if (format.sampleRate > 0) {
            String pattern = format.sampleRate % 1000 == 0 ? "%.0f kHz" : "%.1f kHz";
            details.add(String.format(Locale.ROOT, pattern, format.sampleRate / 1000.0));
        }
        if (bits == 0 && format.bitrate > 0) details.add(Math.round(format.bitrate / 1000f) + " kbps");
        return String.join(" · ", details);
    }

    private void queueDialog() {
        if (controller == null || controller.getMediaItemCount() == 0) return;
        int count = controller.getMediaItemCount();
        int current = controller.getCurrentMediaItemIndex();
        ListView queueList = new ListView(this);
        queueList.setDivider(null);
        queueList.setVerticalScrollBarEnabled(false);
        queueList.setPadding(dp(12), dp(8), dp(12), dp(8));
        queueList.setClipToPadding(false);
        AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle(getString(R.string.playback_queue) + " · " + quantity(R.plurals.track_count, count))
                .setView(queueList)
                .setNegativeButton(getString(R.string.close), null)
                .create();
        queueList.setAdapter(new BaseAdapter() {
            @Override public int getCount() { return controller.getMediaItemCount(); }
            @Override public Object getItem(int position) { return controller.getMediaItemAt(position); }
            @Override public long getItemId(int position) { return position; }
            @Override public View getView(int position, View reused, ViewGroup parent) {
                LinearLayout rowView = reused instanceof LinearLayout ll ? ll : row();
                TextView idxView, titleView, artistView;
                if (reused == null) {
                    rowView.setPadding(dp(12), dp(10), dp(12), dp(10));
                    idxView = label("", 13, MUTED, true);
                    idxView.setGravity(Gravity.CENTER);
                    rowView.addView(idxView, new LinearLayout.LayoutParams(dp(30), -2));
                    LinearLayout texts = column();
                    texts.setPadding(dp(10), 0, 0, 0);
                    titleView = singleLineLabel(15, TEXT, true);
                    artistView = singleLineLabel(12, MUTED, false);
                    texts.addView(titleView);
                    add(texts, artistView, 2);
                    rowView.addView(texts, weight());
                    rowView.setTag(new TextView[]{idxView, titleView, artistView});
                } else {
                    TextView[] views = (TextView[]) rowView.getTag();
                    idxView = views[0];
                    titleView = views[1];
                    artistView = views[2];
                }
                MediaMetadata meta = controller.getMediaItemAt(position).mediaMetadata;
                boolean active = position == controller.getCurrentMediaItemIndex();
                rowView.setBackground(new RippleDrawable(ColorStateList.valueOf(RIPPLE),
                        active ? round(PANEL, 12) : null, round(0xffffffff, 12)));
                idxView.setText(active ? "▶" : String.format(Locale.ROOT, "%02d", position + 1));
                idxView.setTextColor(active ? ACCENT : MUTED);
                titleView.setText(string(meta.title));
                titleView.setTextColor(active ? ACCENT : TEXT);
                artistView.setText(string(meta.artist));
                rowView.setOnClickListener(v -> {
                    controller.seekToDefaultPosition(position);
                    if (controller.getPlaybackState() == Player.STATE_IDLE) controller.prepare();
                    controller.play();
                    dialog.dismiss();
                });
                return rowView;
            }
        });
        Player.Listener listener = new Player.Listener() {
            @Override public void onEvents(Player player, Player.Events events) {
                if (events.containsAny(Player.EVENT_MEDIA_ITEM_TRANSITION, Player.EVENT_TIMELINE_CHANGED)) {
                    ((BaseAdapter) queueList.getAdapter()).notifyDataSetChanged();
                    dialog.setTitle(getString(R.string.playback_queue) + " · " + quantity(R.plurals.track_count, player.getMediaItemCount()));
                }
            }
        };
        controller.addListener(listener);
        dialog.setOnDismissListener(d -> controller.removeListener(listener));
        dialog.show();
        if (current > 2) queueList.setSelectionFromTop(current, dp(120));
    }

    private long duration() { return controller == null ? 0 : Math.max(0, controller.getDuration()); }

    private String time(long milliseconds) {
        long seconds = milliseconds / 1000;
        return String.format(Locale.ROOT, "%d:%02d", seconds / 60, seconds % 60);
    }

    private String size(long bytes) {
        return String.format(Locale.ROOT, "%.1f MB", bytes / 1_048_576.0);
    }

    private String string(CharSequence value) { return value == null ? "" : value.toString(); }

    private void toast(String text) {
        Toast.makeText(this, text == null ? getString(R.string.something_went_wrong) : text, Toast.LENGTH_SHORT).show();
    }

    private int dp(float value) { return (int) (value * getResources().getDisplayMetrics().density + 0.5f); }

    private LinearLayout column() {
        LinearLayout view = new LinearLayout(this);
        view.setOrientation(LinearLayout.VERTICAL);
        return view;
    }

    private LinearLayout row() {
        LinearLayout view = new LinearLayout(this);
        view.setGravity(Gravity.CENTER_VERTICAL);
        return view;
    }

    private LinearLayout.LayoutParams weight() { return new LinearLayout.LayoutParams(0, -2, 1); }

    private LinearLayout.LayoutParams spacedWeight() {
        LinearLayout.LayoutParams params = weight();
        params.leftMargin = dp(8);
        return params;
    }

    private void add(LinearLayout parent, View child, int top) {
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, -2);
        params.topMargin = dp(top);
        parent.addView(child, params);
    }

    private TextView label(String text, int size, int color, boolean bold) {
        TextView view = new TextView(this);
        view.setText(text);
        view.setTextSize(size);
        view.setTextColor(color);
        if (bold) view.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        return view;
    }

    private TextView button(String text, Runnable click, boolean highlighted) {
        TextView view = label(text, 14, highlighted ? DARK_ACCENT : TEXT, true);
        view.setGravity(Gravity.CENTER);
        view.setMinimumHeight(dp(44));
        view.setPadding(dp(10), dp(4), dp(10), dp(4));
        view.setBackground(new RippleDrawable(ColorStateList.valueOf(0x33ffffff),
                round(highlighted ? ACCENT : PANEL, 14), null));
        if (click != null) view.setOnClickListener(v -> click.run());
        return view;
    }

    private MarqueeLabel movingLabel(int size, int color, boolean bold) {
        MarqueeLabel view = new MarqueeLabel(this);
        view.setTextSize(size);
        view.setTextColor(color);
        if (bold) view.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        return view;
    }

    private TextView singleLineLabel(int size, int color, boolean bold) {
        TextView view = label("", size, color, bold);
        view.setSingleLine(true);
        view.setEllipsize(TextUtils.TruncateAt.END);
        return view;
    }

    private LinearLayout iconTextButton(Icon symbol, String text, Runnable click, boolean highlighted) {
        LinearLayout container = row();
        container.setGravity(Gravity.CENTER);
        container.setMinimumHeight(dp(46));
        container.setPadding(dp(14), dp(4), dp(14), dp(4));
        container.setBackground(new RippleDrawable(ColorStateList.valueOf(RIPPLE),
                round(highlighted ? ACCENT : PANEL, 14), null));
        int tint = highlighted ? DARK_ACCENT : TEXT;
        ImageView iconView = new ImageView(this);
        iconView.setImageResource(symbol.drawable);
        iconView.setImageTintList(ColorStateList.valueOf(tint));
        container.addView(iconView, new LinearLayout.LayoutParams(dp(18), dp(18)));
        TextView caption = label(text, 14, tint, true);
        caption.setSingleLine(true);
        caption.setEllipsize(TextUtils.TruncateAt.END);
        caption.setPadding(dp(8), 0, 0, 0);
        container.addView(caption);
        container.setOnClickListener(v -> click.run());
        return container;
    }

    private LinearLayout actionChip(Icon symbol, String text, Runnable click, boolean accentTint) {
        LinearLayout chip = row();
        chip.setGravity(Gravity.CENTER);
        chip.setMinimumHeight(dp(32));
        chip.setPadding(dp(text == null ? 8 : 11), dp(4), dp(text == null ? 8 : 12), dp(4));
        chip.setBackground(new RippleDrawable(ColorStateList.valueOf(RIPPLE),
                round(accentTint ? 0x24f0bc84 : PANEL, 16), null));
        int tint = accentTint ? ACCENT : TEXT;
        ImageView iconView = new ImageView(this);
        iconView.setImageResource(symbol.drawable);
        iconView.setImageTintList(ColorStateList.valueOf(tint));
        chip.addView(iconView, new LinearLayout.LayoutParams(dp(15), dp(15)));
        if (text != null) {
            TextView caption = label(text, 12, tint, true);
            caption.setPadding(dp(5), 0, 0, 0);
            chip.addView(caption);
        } else {
            chip.setContentDescription(getString(R.string.shuffle_all));
        }
        chip.setOnClickListener(v -> click.run());
        return chip;
    }

    private void attachSwipe(View target, Runnable onLeft, Runnable onRight, Runnable onUp, Runnable onDown) {
        int threshold = dp(42);
        class SwipeListener extends GestureDetector.SimpleOnGestureListener {
            boolean tap;
            @Override public boolean onDown(MotionEvent event) { tap = false; return true; }
            @Override public boolean onSingleTapUp(MotionEvent event) { tap = true; return true; }
            @Override public boolean onFling(MotionEvent e1, MotionEvent e2, float vx, float vy) {
                if (e1 == null || e2 == null) return false;
                float dx = e2.getX() - e1.getX();
                float dy = e2.getY() - e1.getY();
                if (Math.abs(dx) > Math.abs(dy) && Math.abs(dx) > threshold) {
                    if (dx < 0 && onLeft != null) { onLeft.run(); return true; }
                    if (dx > 0 && onRight != null) { onRight.run(); return true; }
                } else if (Math.abs(dy) > Math.abs(dx) && Math.abs(dy) > threshold) {
                    if (dy < 0 && onUp != null) { onUp.run(); return true; }
                    if (dy > 0 && onDown != null) { onDown.run(); return true; }
                }
                return false;
            }
        }
        SwipeListener gestures = new SwipeListener();
        GestureDetector detector = new GestureDetector(this, gestures);
        target.setClickable(true);
        target.setOnTouchListener((v, event) -> {
            if (event.getActionMasked() == MotionEvent.ACTION_DOWN) v.setPressed(true);
            if (event.getActionMasked() == MotionEvent.ACTION_UP || event.getActionMasked() == MotionEvent.ACTION_CANCEL)
                v.setPressed(false);
            detector.onTouchEvent(event);
            if (event.getActionMasked() == MotionEvent.ACTION_UP && gestures.tap) v.performClick();
            return true;
        });
    }

    private IconButton icon(Icon symbol, String description, Runnable click, boolean highlighted) {
        IconButton button = new IconButton(this);
        button.setMinimumWidth(dp(44));
        button.setMinimumHeight(dp(46));
        button.setPadding(dp(8), dp(8), dp(8), dp(8));
        button.setBackground(new RippleDrawable(ColorStateList.valueOf(0x33ffffff),
                round(highlighted ? ACCENT : PANEL, 14), null));
        button.show(symbol, description, highlighted ? DARK_ACCENT : TEXT);
        if (click != null) button.setOnClickListener(v -> click.run());
        return button;
    }

    private ImageView cover(int radius) {
        ImageView view = new ImageView(this);
        view.setScaleType(ImageView.ScaleType.CENTER_CROP);
        view.setBackground(round(PANEL, radius));
        view.setClipToOutline(true);
        return view;
    }

    private LinearLayout.LayoutParams square(int size, int leftMargin) {
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(dp(size), dp(size));
        params.leftMargin = dp(leftMargin);
        return params;
    }

    private IconButton circle(IconButton button, boolean highlighted) {
        GradientDrawable shape = new GradientDrawable();
        shape.setShape(GradientDrawable.OVAL);
        shape.setColor(highlighted ? ACCENT : PANEL);
        button.setBackground(new RippleDrawable(ColorStateList.valueOf(RIPPLE), shape, null));
        button.setMinimumWidth(0);
        button.setMinimumHeight(0);
        return button;
    }

    private IconButton ghost(IconButton button, int tint, int radius) {
        RippleDrawable ripple = new RippleDrawable(ColorStateList.valueOf(RIPPLE), null, null);
        ripple.setRadius(dp(radius));
        button.setBackground(ripple);
        button.setMinimumWidth(0);
        button.setMinimumHeight(0);
        button.tint(tint);
        return button;
    }

    private GradientDrawable round(int color, int radius) {
        GradientDrawable drawable = new GradientDrawable();
        drawable.setColor(color);
        drawable.setCornerRadius(dp(radius));
        return drawable;
    }
}

package com.gathin.tvhome;

import android.app.PendingIntent;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.BitmapShader;
import android.graphics.Canvas;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Shader;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.Drawable;
import android.media.MediaMetadata;
import android.media.session.MediaController;
import android.media.session.MediaSessionManager;
import android.media.session.PlaybackState;
import android.os.SystemClock;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.TextUtils;
import android.text.style.RelativeSizeSpan;
import android.view.View;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.function.Consumer;

/**
 * This version: a small pill with the cover, title and artist of what an app is playing; OK opens the enlarged
 * player (PlayerCard), holding OK the app itself.
 * Android tells it about changes only while Home is in front, and it reads media sessions, never notifications.
 * Needs {@code cmd notification allow_listener com.gathin.tvhome/.GuardRevival}; without it there is no pill.
 */
final class NowPlaying {
    /** Something paused stays this long: apps keep a paused session for days. */
    private static final long PAUSED_MS = 30 * 60_000;

    private final Context context;
    private final TextView pill;
    private final Consumer<Intent> open;
    private final Runnable focusLost;
    private final float density;
    private final MediaSessionManager manager;
    private final List<MediaController> watched = new ArrayList<>();
    private final MediaSessionManager.OnActiveSessionsChangedListener sessions = this::watch;
    private final Runnable show = this::show;
    private final MediaController.Callback changes = new MediaController.Callback() {
        @Override
        public void onPlaybackStateChanged(PlaybackState state) {
            soon();
        }

        @Override
        public void onMetadataChanged(MediaMetadata metadata) {
            soon();
        }
    };
    /** The screensaver's pill, this much larger. */
    static final float SAVER = 1.75f;
    private final TextView saver;
    private final WaveBars bars, saverBars;
    private PlayerCard card;
    private Runnable closeCard;
    private MediaController shown;
    /** The cover's colour; 0 for one that is nearly grey, or no cover. */
    private int tint;
    private boolean started;

    NowPlaying(Context context, TextView pill, TextView saver, Consumer<Intent> open, Runnable openCard, Runnable focusLost) {
        this.context = context;
        this.saver = saver;
        this.pill = pill;
        this.open = open;
        this.focusLost = focusLost;
        density = context.getResources().getDisplayMetrics().density;
        bars = new WaveBars(pill, density);
        saverBars = new WaveBars(saver, density * SAVER);
        manager = context.getSystemService(MediaSessionManager.class);
        pill.setOnClickListener(v -> {
            if (shown != null) openCard.run();
        });
        pill.setOnLongClickListener(v -> {
            openApp();
            return true;
        });
    }

    void start() {
        if (started || manager == null) return;
        ComponentName listener = new ComponentName(context, GuardRevival.class);
        try {
            manager.addOnActiveSessionsChangedListener(sessions, listener);
            started = true;
            watch(manager.getActiveSessions(listener));
        } catch (SecurityException e) {
            hide();   // access not given
        }
    }

    void stop() {
        if (!started) return;
        started = false;
        manager.removeOnActiveSessionsChangedListener(sessions);
        watch(null);
        pill.removeCallbacks(show);
        bars.play(false);
        saverBars.play(false);
        if (card != null) closeCard.run();
    }

    private void watch(List<MediaController> now) {
        for (MediaController c : watched) c.unregisterCallback(changes);
        watched.clear();
        if (!started) return;
        watched.addAll(now == null ? Collections.emptyList() : now);
        for (MediaController c : watched) c.registerCallback(changes);
        show();
    }

    /** A new track sends several changes at once: draw them once. */
    private void soon() {
        pill.removeCallbacks(show);
        pill.postDelayed(show, 250);
    }

    private void show() {
        pill.removeCallbacks(show);
        MediaController best = null;
        long left = 0;
        for (MediaController c : watched) {
            PlaybackState s = c.getPlaybackState();
            if (s == null || title(c.getMetadata()).isEmpty()) continue;
            if (moving(s)) {
                best = c;
                left = 0;
                break;
            }
            long rest = s.getLastPositionUpdateTime() + PAUSED_MS - SystemClock.elapsedRealtime();
            if (best == null && s.getState() == PlaybackState.STATE_PAUSED && rest > 0) {
                best = c;
                left = rest;
            }
        }
        shown = best;
        if (best == null) {
            hide();
            return;
        }
        boolean playing = left == 0;
        tint = coverColor();
        bars.tint(tint);
        saverBars.tint(tint);
        if (saver.getBackground() instanceof android.graphics.drawable.GradientDrawable) {
            ((android.graphics.drawable.GradientDrawable) saver.getBackground()).setColor(
                    tint == 0 ? 0x24FFFFFF : mix(tint, 0xFF000000, 0.25f) & 0xFFFFFF | 0x59000000);
        }
        fill(pill, bars, 1f);
        pill.setAlpha(playing ? 1f : 0.7f);
        pill.setVisibility(View.VISIBLE);
        fill(saver, saverBars, SAVER);
        saver.setVisibility(playing ? View.VISIBLE : View.GONE);
        if (card != null) card.show();
        if (!playing) pill.postDelayed(show, left + 1000);
    }

    /** Playing, or on its way to: loading, or going to another track. */
    private static boolean moving(PlaybackState s) {
        int state = s.getState();
        return state >= PlaybackState.STATE_PLAYING && state != PlaybackState.STATE_ERROR;
    }

    /** Cover, two lines and the moving bars, at {@code size} times the pill's. */
    private void fill(TextView view, WaveBars wave, float size) {
        SpannableStringBuilder text = new SpannableStringBuilder(fit(view, title(), size));
        if (!artist().isEmpty()) {
            int at = text.append('\n').length();
            text.append(fit(view, artist(), size / 0.82f));
            text.setSpan(new RelativeSizeSpan(0.82f), at, text.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        }
        view.setText(text);
        view.setContentDescription(title() + " " + artist());
        wave.setBounds(0, 0, wave.getIntrinsicWidth(), wave.getIntrinsicHeight());
        view.setCompoundDrawablesRelative(cover(28 * size, 14 * size), null, wave, null);
        wave.play(playing());
    }

    private void hide() {
        boolean focused = pill.isFocused();
        bars.play(false);
        saverBars.play(false);
        pill.setVisibility(View.GONE);
        saver.setVisibility(View.GONE);
        if (card != null) closeCard.run();
        if (focused) focusLost.run();
    }

    private int coverColor() {
        Drawable cover = cover(28, 0);
        if (cover == null) return 0;
        int color = AppAdapter.vividColor(cover);
        float[] hsv = new float[3];
        android.graphics.Color.colorToHSV(color, hsv);
        return hsv[1] < 0.3f ? 0 : color;
    }

    /** {@code share} of the way from one opaque colour to another. */
    static int mix(int from, int to, float share) {
        int out = 0xFF;
        for (int shift = 16; shift >= 0; shift -= 8) {
            int a = from >> shift & 0xFF, b = to >> shift & 0xFF;
            out = out << 8 | Math.round(a + (b - a) * share);
        }
        return out;
    }

    int tint() {
        return tint;
    }

    /** Home is switching to a console or another input: whatever plays, pauses. */
    void pause() {
        if (manager == null) return;
        try {
            for (MediaController c : manager.getActiveSessions(new ComponentName(context, GuardRevival.class))) {
                PlaybackState s = c.getPlaybackState();
                if (s != null && moving(s)) c.getTransportControls().pause();
            }
        } catch (SecurityException ignored) {
            // Access not given: nothing to pause.
        }
    }

    // ---- for the enlarged player ----

    void open(PlayerCard opened, Runnable close) {
        card = opened;
        closeCard = close;
        card.show();
    }

    void closed() {
        if (card != null) card.close();
        card = null;
    }

    boolean playable() {
        return shown != null && shown.getPlaybackState() != null;
    }

    boolean playing() {
        return playable() && moving(shown.getPlaybackState());
    }

    boolean can(long action) {
        return playable() && (shown.getPlaybackState().getActions() & action) != 0;
    }

    MediaController.TransportControls controls() {
        return shown.getTransportControls();
    }

    String title() {
        return shown == null ? "" : title(shown.getMetadata());
    }

    String artist() {
        return shown == null ? "" : first(shown.getMetadata(), MediaMetadata.METADATA_KEY_ARTIST,
                MediaMetadata.METADATA_KEY_ALBUM_ARTIST, MediaMetadata.METADATA_KEY_DISPLAY_SUBTITLE);
    }

    long duration() {
        MediaMetadata data = shown == null ? null : shown.getMetadata();
        return data == null ? 0 : data.getLong(MediaMetadata.METADATA_KEY_DURATION);
    }

    long position() {
        if (!playable()) return 0;
        PlaybackState s = shown.getPlaybackState();
        long since = s.getState() == PlaybackState.STATE_PLAYING
                ? (long) ((SystemClock.elapsedRealtime() - s.getLastPositionUpdateTime()) * s.getPlaybackSpeed()) : 0;
        return s.getPosition() + since;
    }

    private void openApp() {
        if (shown == null) return;
        PendingIntent player = shown.getSessionActivity();
        if (player != null) {
            try {
                player.send();
                return;
            } catch (PendingIntent.CanceledException ignored) {
                // The app dropped it: open the app itself.
            }
        }
        PackageManager pm = context.getPackageManager();
        Intent launch = pm.getLeanbackLaunchIntentForPackage(shown.getPackageName());
        if (launch == null) launch = pm.getLaunchIntentForPackage(shown.getPackageName());
        if (launch != null) open.accept(launch);
    }

    private CharSequence fit(TextView view, String line, float size) {
        return TextUtils.ellipsize(line, view.getPaint(), 170 * density * size, TextUtils.TruncateAt.END);
    }

    private static String title(MediaMetadata data) {
        return first(data, MediaMetadata.METADATA_KEY_TITLE, MediaMetadata.METADATA_KEY_DISPLAY_TITLE);
    }

    private static String first(MediaMetadata data, String... keys) {
        for (String key : keys) {
            CharSequence value = data == null ? null : data.getText(key);
            if (!TextUtils.isEmpty(value)) return value.toString().trim();
        }
        return "";
    }

    /** The cover with round corners, or the app's icon when the app gives none. */
    Drawable cover(float size, float corner) {
        if (shown == null) return null;
        MediaMetadata data = shown.getMetadata();
        int side = Math.round(size * density);
        Drawable result = null;
        for (String key : new String[]{MediaMetadata.METADATA_KEY_ALBUM_ART, MediaMetadata.METADATA_KEY_ART,
                MediaMetadata.METADATA_KEY_DISPLAY_ICON}) {
            Bitmap art = data.getBitmap(key);
            if (art == null) continue;
            if (art.getConfig() == Bitmap.Config.HARDWARE) art = art.copy(Bitmap.Config.ARGB_8888, false);
            Bitmap small = Bitmap.createBitmap(side, side, Bitmap.Config.ARGB_8888);
            float scale = side / (float) Math.min(art.getWidth(), art.getHeight());
            Matrix fit = new Matrix();
            fit.setScale(scale, scale);
            fit.postTranslate((side - art.getWidth() * scale) / 2, (side - art.getHeight() * scale) / 2);
            BitmapShader shader = new BitmapShader(art, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP);
            shader.setLocalMatrix(fit);
            Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
            paint.setShader(shader);
            new Canvas(small).drawRoundRect(0, 0, side, side, corner * density, corner * density, paint);
            result = new BitmapDrawable(context.getResources(), small);
            break;
        }
        if (result == null) {
            try {
                result = context.getPackageManager().getApplicationIcon(shown.getPackageName());
            } catch (PackageManager.NameNotFoundException e) {
                return null;
            }
        }
        result.setBounds(0, 0, side, side);
        return result;
    }
}

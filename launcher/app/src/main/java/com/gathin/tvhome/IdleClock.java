package com.gathin.tvhome;

import android.graphics.Color;
import android.text.Layout;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.Interpolator;
import android.view.animation.PathInterpolator;
import android.widget.FrameLayout;
import android.widget.TextView;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Random;

/**
 * This version: the idle clock as a state of Home instead of a screen of its own. Home's greeting, clock and
 * date grow into the middle, everything else fades and the wallpaper dims; any key plays it backwards.
 */
final class IdleClock {
    private static final long ENTER_MS = 1100, EXIT_MS = 700, FADE_MS = 380, DRIFT_MS = 60_000;
    /** Quick to leave, long to settle: no bounce. */
    private static final Interpolator SETTLE = new PathInterpolator(0.32f, 0.72f, 0f, 1f);
    private static final float MAX_SCALE = 2.3f;

    private final FrameLayout root;
    private final View header;
    private final TextView[] lines;
    private final View[] fading;
    /** Comes in below the clock, and drifts with it: what is playing. */
    private final View companion;
    private final View shade;
    private final boolean animated;
    private final float shadeAlpha;
    private final Random random = new Random();
    private final Map<View, Float> before = new LinkedHashMap<>();
    private final Runnable drift = this::drift;
    private boolean active;
    private int swallow = KeyEvent.KEYCODE_UNKNOWN;
    private float centreX, centreY;

    /** @param lines the header's texts, for how wide its content is; @param fading what leaves the screen. */
    IdleClock(FrameLayout root, View header, TextView[] lines, View[] fading, View companion, int dimPercent, boolean animated) {
        this.root = root;
        this.header = header;
        this.lines = lines;
        this.fading = fading;
        this.companion = companion;
        this.animated = animated;
        shadeAlpha = dimPercent / 100f;
        shade = new View(root.getContext());
        shade.setBackgroundColor(Color.BLACK);
        shade.setAlpha(0f);
        shade.setVisibility(View.GONE);
        shade.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        // Right under the column that holds the header, so it covers the wallpaper and not the clock.
        View column = header;
        while (column.getParent() != root) column = (View) column.getParent();
        root.addView(shade, root.indexOfChild(column), new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
    }

    boolean active() {
        return active;
    }

    void enter() {
        if (active || header.getWidth() == 0) return;
        cancel();
        settle();   // a return still playing: start from Home at rest
        active = true;
        int[] at = new int[2], origin = new int[2];
        header.getLocationInWindow(at);
        root.getLocationInWindow(origin);
        float width = 0;
        for (TextView line : lines) {
            Layout text = line.getLayout();
            if (line.getVisibility() != View.VISIBLE || text == null || text.getLineCount() == 0) continue;
            int[] p = new int[2];
            line.getLocationInWindow(p);
            width = Math.max(width, p[0] - at[0] + text.getLineRight(0));
        }
        if (width <= 0) width = header.getWidth();
        float scale = Math.min(MAX_SCALE, root.getWidth() * 0.72f / width);
        header.setPivotX(width / 2f);
        header.setPivotY(header.getHeight() / 2f);
        centreX = root.getWidth() / 2f - (at[0] - origin[0]) - width / 2f;
        centreY = root.getHeight() / 2f - (at[1] - origin[1]) - header.getHeight() / 2f;
        for (View v : fading) {
            if (v == null || v.getVisibility() != View.VISIBLE) continue;
            before.put(v, v.getAlpha());
            v.animate().alpha(0f).setStartDelay(0).setDuration(ms(FADE_MS)).start();
        }
        shade.setVisibility(View.VISIBLE);
        shade.animate().alpha(shadeAlpha).setDuration(ms(ENTER_MS)).withEndAction(null).start();
        header.animate().translationX(centreX).translationY(centreY).scaleX(scale).scaleY(scale)
                .setDuration(ms(ENTER_MS)).setInterpolator(SETTLE).start();
        companion.animate().alpha(1f).setStartDelay(ms(500)).setDuration(ms(700)).start();
        header.postDelayed(drift, DRIFT_MS);
    }

    void exit() {
        if (!active) return;
        active = false;
        cancel();
        companion.animate().alpha(0f).setStartDelay(0).setDuration(ms(250)).start();
        header.animate().translationX(0f).translationY(0f).scaleX(1f).scaleY(1f)
                .setDuration(ms(EXIT_MS)).setInterpolator(SETTLE).start();
        shade.animate().alpha(0f).setDuration(ms(EXIT_MS)).withEndAction(() -> shade.setVisibility(View.GONE)).start();
        for (Map.Entry<View, Float> e : before.entrySet()) {
            e.getKey().animate().alpha(e.getValue()).setStartDelay(ms(180)).setDuration(ms(FADE_MS)).start();
        }
    }

    /** Home at rest at once, with no animation: another app is taking the screen. */
    void reset() {
        active = false;
        swallow = KeyEvent.KEYCODE_UNKNOWN;
        cancel();
        settle();
    }

    /** The key that wakes Home does nothing else, its release included. */
    boolean takes(KeyEvent event) {
        if (active && passes(event.getKeyCode())) return false;
        boolean down = event.getAction() == KeyEvent.ACTION_DOWN;
        if (active && down) {
            swallow = event.getKeyCode();
            exit();
            return true;
        }
        if (swallow == KeyEvent.KEYCODE_UNKNOWN || event.getKeyCode() != swallow) return active;
        if (down && event.getRepeatCount() == 0) {   // its release never came: this is a new press
            swallow = KeyEvent.KEYCODE_UNKNOWN;
            return false;
        }
        if (!down) swallow = KeyEvent.KEYCODE_UNKNOWN;
        return true;
    }

    /** Volume and the media keys do their work with the clock still up. */
    private static boolean passes(int code) {
        return code == KeyEvent.KEYCODE_VOLUME_UP || code == KeyEvent.KEYCODE_VOLUME_DOWN
                || code == KeyEvent.KEYCODE_VOLUME_MUTE || code == KeyEvent.KEYCODE_MEDIA_PLAY
                || code == KeyEvent.KEYCODE_MEDIA_PAUSE
                || code >= KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE && code <= KeyEvent.KEYCODE_MEDIA_FAST_FORWARD;
    }

    /** A few dp each minute, too slow to notice, so the same pixels are not lit for hours. */
    private void drift() {
        if (!active) return;
        float reach = 14 * root.getResources().getDisplayMetrics().density;
        float x = (random.nextFloat() * 2 - 1) * reach, y = (random.nextFloat() * 2 - 1) * reach;
        header.animate().translationX(centreX + x).translationY(centreY + y).setDuration(ms(6000)).start();
        companion.animate().translationX(x).translationY(y).setStartDelay(0).setDuration(ms(6000)).start();
        header.postDelayed(drift, DRIFT_MS);
    }

    private long ms(long duration) {
        return animated ? duration : 0;
    }

    private void cancel() {
        header.removeCallbacks(drift);
        header.animate().cancel();
        companion.animate().cancel();
        shade.animate().withEndAction(null).cancel();
        for (View v : before.keySet()) v.animate().cancel();
    }

    private void settle() {
        companion.setAlpha(0f);
        companion.setTranslationX(0f);
        companion.setTranslationY(0f);
        header.setTranslationX(0f);
        header.setTranslationY(0f);
        header.setScaleX(1f);
        header.setScaleY(1f);
        shade.setAlpha(0f);
        shade.setVisibility(View.GONE);
        for (Map.Entry<View, Float> e : before.entrySet()) {
            e.getKey().animate().setStartDelay(0);
            e.getKey().setAlpha(e.getValue());
        }
        before.clear();
    }
}

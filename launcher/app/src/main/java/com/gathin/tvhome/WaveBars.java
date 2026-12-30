package com.gathin.tvhome;

import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.drawable.Drawable;
import android.os.SystemClock;
import android.view.View;

/** This version: bars that move while something plays and settle into dots when it pauses. Not measured sound. */
final class WaveBars extends Drawable implements Runnable {
    private static final float[] SPEED = {5.1f, 7.3f, 6.1f, 8.3f, 5.7f}, TALL = {0.55f, 0.85f, 1f, 0.8f, 0.5f};

    private final View pill;
    private final float dp;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private boolean playing, scheduled, focused;
    private int color = 0xF2FFFFFF;

    WaveBars(View pill, float density) {
        this.pill = pill;
        dp = density;
    }

    /** A light shade of the cover's colour, or white for 0. */
    void tint(int tint) {
        color = tint == 0 ? 0xF2FFFFFF : NowPlaying.mix(tint, 0xFFFFFFFF, 0.5f);
    }

    void play(boolean on) {
        playing = on;
        unscheduleSelf(this);
        scheduled = false;
        invalidateSelf();
    }

    @Override
    public void run() {
        scheduled = false;
        // The clock screensaver fades the whole bar out: look again now and then, but draw nothing.
        View around = (View) pill.getParent();
        if (around == null) return;
        if (around.getAlpha() > 0f) invalidateSelf();
        else next(500);
    }

    private void next(long ms) {
        if (!playing || scheduled) return;
        scheduled = true;
        scheduleSelf(this, SystemClock.uptimeMillis() + ms);
    }

    @Override
    public void draw(Canvas canvas) {
        float t = SystemClock.uptimeMillis() % 1_000_000 / 1000f, wide = 2.5f * dp, most = getBounds().height();
        paint.setColor(focused ? 0xE6111111 : color);
        for (int i = 0; i < SPEED.length; i++) {
            double beat = 0.5 + 0.3 * Math.sin(t * SPEED[i] + i * 1.7) + 0.2 * Math.sin(t * SPEED[i] * 1.9 + i);
            float tall = playing ? Math.max(wide, (float) (most * TALL[i] * (0.25 + 0.75 * beat))) : wide;
            float x = getBounds().left + i * 2 * wide, y = getBounds().exactCenterY();
            canvas.drawRoundRect(x, y - tall / 2, x + wide, y + tall / 2, wide / 2, wide / 2, paint);
        }
        next(33);
    }

    @Override
    public int getIntrinsicWidth() {
        return Math.round(22.5f * dp);
    }

    @Override
    public int getIntrinsicHeight() {
        return Math.round(18 * dp);
    }

    @Override
    public boolean isStateful() {
        return true;
    }

    @Override
    protected boolean onStateChange(int[] state) {
        boolean now = false;
        for (int s : state) now |= s == android.R.attr.state_focused;
        if (now == focused) return false;
        focused = now;
        return true;
    }

    @Override
    public void setAlpha(int alpha) {
    }

    @Override
    public void setColorFilter(ColorFilter filter) {
    }

    @Override
    @SuppressWarnings("deprecation")
    public int getOpacity() {
        return PixelFormat.TRANSLUCENT;
    }
}

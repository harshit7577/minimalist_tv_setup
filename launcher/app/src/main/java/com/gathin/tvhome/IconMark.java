package com.gathin.tvhome;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.drawable.Drawable;

/**
 * This version: the mark inside an app icon, lifted off the plate it sits on and drawn as large as a tile
 * allows. Icons keep a wide margin around their mark, so the whole icon scaled to a tile leaves the logo tiny.
 */
final class IconMark {
    static final int TILE_W = 360, TILE_H = 202;
    private static final int N = 192;
    /** The mark's largest share of the tile's height and width. */
    private static final float MAX_H = 0.54f, MAX_W = 0.66f;

    final Bitmap mark;
    /** A small picture of the icon's own plate, for one that is a gradient in two directions; else null. */
    final Bitmap plate;

    private IconMark(Bitmap mark, Bitmap plate) {
        this.mark = mark;
        this.plate = plate;
    }

    static IconMark of(Drawable live) {
        if (live == null) return null;
        Drawable d = live.getConstantState() != null ? live.getConstantState().newDrawable().mutate() : live;
        Rect saved = new Rect(d.getBounds());
        Bitmap icon = Bitmap.createBitmap(N, N, Bitmap.Config.ARGB_8888);
        // An icon that is not square keeps its shape.
        int iw = d.getIntrinsicWidth(), ih = d.getIntrinsicHeight();
        int w0 = iw > 0 && ih > iw ? N * iw / ih : N, h0 = ih > 0 && iw > ih ? N * ih / iw : N;
        d.setBounds((N - w0) / 2, (N - h0) / 2, (N + w0) / 2, (N + h0) / 2);
        d.draw(new Canvas(icon));
        d.setBounds(saved);
        int[] px = new int[N * N];
        icon.getPixels(px, 0, N, 0, 0, N, N);

        Rect all = bounds(px, 128);
        if (all == null) return null;
        // A square plate shows near its corners; a round one (Spotify) only further in, and in one flat colour.
        boolean round = !solid(corners(px, all, 0.13f)) && solid(corners(px, all, 0.19f))
                && spread(corners(px, all, 0.19f)) < 30;
        float share = round ? 0.19f : 0.13f;
        int in = Math.round(all.width() * share);
        int l = all.left + in, t = all.top + in, r = all.right - 1 - in, b = all.bottom - 1 - in;
        int[] corner = corners(px, all, share);
        boolean opaque = r > l && b > t && solid(corner);
        Bitmap plate = null;
        if (opaque) {
            int edge = Math.round(all.width() * 0.07f);
            for (int y = 0; y < N; y++) {
                for (int x = 0; x < N; x++) {
                    int i = y * N + x;
                    if (x < all.left + edge || x >= all.right - edge || y < all.top + edge || y >= all.bottom - edge
                            || round && Math.hypot(x - all.exactCenterX(), y - all.exactCenterY()) > all.width() * 0.44f) {
                        px[i] = 0;
                        continue;
                    }
                    int under = blend(corner, (x - l) / (float) (r - l), (y - t) / (float) (b - t));
                    int p = px[i];
                    int diff = Math.max(Math.abs(Color.red(p) - Color.red(under)),
                            Math.max(Math.abs(Color.green(p) - Color.green(under)), Math.abs(Color.blue(p) - Color.blue(under))));
                    int a = Math.max(0, Math.min(255, (diff - 26) * 255 / 50));
                    px[i] = (a * Color.alpha(p) / 255) << 24 | p & 0xFFFFFF;
                }
            }
            if (spread(corner) > 150) {
                plate = Bitmap.createBitmap(32, 18, Bitmap.Config.ARGB_8888);
                for (int y = 0; y < 18; y++) for (int x = 0; x < 32; x++) plate.setPixel(x, y, blend(corner, x / 31f, y / 17f));
            }
        }
        Rect box = bounds(px, 128);
        Bitmap out = Bitmap.createBitmap(TILE_W, TILE_H, Bitmap.Config.ARGB_8888);
        Paint paint = new Paint(Paint.FILTER_BITMAP_FLAG | Paint.ANTI_ALIAS_FLAG);
        if (box == null || box.width() < N / 10 || box.height() < N / 20) {
            // No mark to lift: the icon whole, a little smaller than the tile.
            float side = TILE_H * 0.72f;
            RectF whole = new RectF((TILE_W - side) / 2, (TILE_H - side) / 2, (TILE_W + side) / 2, (TILE_H + side) / 2);
            new Canvas(out).drawBitmap(icon, null, whole, paint);
            icon.recycle();
            return new IconMark(out, null);
        }
        box.inset(-1, -1);
        box.intersect(0, 0, N, N);
        icon.setPixels(px, 0, N, 0, 0, N, N);
        float scale = Math.min(TILE_H * MAX_H / box.height(), TILE_W * MAX_W / box.width());
        float w = box.width() * scale, h = box.height() * scale;
        new Canvas(out).drawBitmap(icon, box,
                new RectF((TILE_W - w) / 2, (TILE_H - h) / 2, (TILE_W + w) / 2, (TILE_H + h) / 2), paint);
        icon.recycle();
        return new IconMark(out, plate);
    }

    /** The colours a share of the way in from the icon's four corners. */
    private static int[] corners(int[] px, Rect all, float share) {
        int in = Math.round(all.width() * share);
        int l = all.left + in, t = Math.min(N - 1, all.top + in), r = Math.max(0, all.right - 1 - in), b = Math.max(0, all.bottom - 1 - in);
        l = Math.min(N - 1, l);
        return new int[]{px[t * N + l], px[t * N + r], px[b * N + l], px[b * N + r]};
    }

    private static boolean solid(int[] corner) {
        for (int c : corner) if (Color.alpha(c) <= 240) return false;
        return true;
    }

    /** How far the corners' colours are from the first one's. */
    private static int spread(int[] corner) {
        int spread = 0;
        for (int c : corner) {
            spread = Math.max(spread, Math.abs(Color.red(c) - Color.red(corner[0]))
                    + Math.abs(Color.green(c) - Color.green(corner[0])) + Math.abs(Color.blue(c) - Color.blue(corner[0])));
        }
        return spread;
    }

    /** The box around every pixel at least this opaque; null when there is none. */
    private static Rect bounds(int[] px, int alpha) {
        int l = N, t = N, r = -1, b = -1;
        for (int y = 0; y < N; y++) {
            for (int x = 0; x < N; x++) {
                if (px[y * N + x] >>> 24 < alpha) continue;
                l = Math.min(l, x);
                r = Math.max(r, x);
                t = Math.min(t, y);
                b = Math.max(b, y);
            }
        }
        return r < 0 ? null : new Rect(l, t, r + 1, b + 1);
    }

    /** The colour at (x, y) between four corners, carried on past them. */
    private static int blend(int[] c, float x, float y) {
        int out = 0xFF;
        for (int shift = 16; shift >= 0; shift -= 8) {
            float top = (c[0] >> shift & 0xFF) * (1 - x) + (c[1] >> shift & 0xFF) * x;
            float low = (c[2] >> shift & 0xFF) * (1 - x) + (c[3] >> shift & 0xFF) * x;
            out = out << 8 | Math.max(0, Math.min(255, Math.round(top * (1 - y) + low * y)));
        }
        return out;
    }
}

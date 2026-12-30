package com.gathin.tvhome;

import android.graphics.Bitmap;
import android.graphics.BitmapShader;
import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.LinearGradient;
import android.graphics.Matrix;
import android.graphics.Outline;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.Shader;
import android.graphics.drawable.Drawable;
import android.view.View;

/**
 * This version: a menu panel that looks like frosted glass over the wallpaper. The blur is one tiny still
 * picture, worked out once for each wallpaper and stretched when drawn, so an open menu costs a plain bitmap.
 */
final class FrostedGlass extends Drawable {
    private static final int W = 64, H = 36, RADIUS = 3;

    /** A wallpaper blurred and toned for white text. */
    static final class Frost {
        private final Bitmap source;
        private final Bitmap blurred;

        private Frost(Bitmap source, Bitmap blurred) {
            this.source = source;
            this.blurred = blurred;
        }
    }

    private final View panel, home;
    private final Bitmap blurred;
    private final float corner, line;
    private final Paint glass = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private final Paint sheen = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint colour = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint rim = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final BitmapShader shader;
    private final Matrix matrix = new Matrix();
    private final int[] at = new int[2], origin = new int[2];

    FrostedGlass(View panel, View home, Frost frost, float density) {
        this.panel = panel;
        this.home = home;
        blurred = frost.blurred;
        corner = 20 * density;
        line = density;
        shader = new BitmapShader(blurred, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP);
        glass.setShader(shader);
        colour.setColor(0);
        rim.setStyle(Paint.Style.STROKE);
        rim.setStrokeWidth(line);
    }

    /** Colours the glass, held dark enough for white text; 0 for plain glass. */
    void tint(int tint) {
        colour.setColor(tint == 0 ? 0 : NowPlaying.mix(tint, 0xFF000000, 0.45f) & 0xFFFFFF | 0x8C000000);
        invalidateSelf();
    }

    /** {@code last} when it is still this picture's; null without a picture, where the plain panel stays. */
    static Frost frost(Bitmap picture, Frost last) {
        if (picture == null || picture.isRecycled()) return null;
        if (last != null && last.source == picture) return last;
        // A hardware bitmap's pixels cannot be read: work from a copy, let go of at once.
        Bitmap readable = picture.getConfig() == Bitmap.Config.HARDWARE
                ? picture.copy(Bitmap.Config.ARGB_8888, false) : picture;
        if (readable == null) return null;
        // Halved step by step, so every pixel counts and nothing sparkles.
        Bitmap small = readable;
        while (small.getWidth() / 2 >= W && small.getHeight() / 2 >= H) small = shrink(small, small.getWidth() / 2, small.getHeight() / 2, readable);
        small = shrink(small, W, H, readable);
        if (readable != picture && readable != small) readable.recycle();
        int[] px = new int[W * H];
        small.getPixels(px, 0, W, 0, 0, W, H);
        for (int pass = 0; pass < 2; pass++) {
            px = blur(px, W, H, 1, W);
            px = blur(px, H, W, W, 1);
        }
        for (int i = 0; i < px.length; i++) px[i] = tone(px[i]);
        return new Frost(picture, Bitmap.createBitmap(px, W, H, Bitmap.Config.ARGB_8888));
    }

    private static Bitmap shrink(Bitmap from, int w, int h, Bitmap keep) {
        Bitmap to = Bitmap.createScaledBitmap(from, w, h, true);
        if (from != keep && from != to) from.recycle();
        return to;
    }

    /** A box blur along lines of {@code n} pixels, {@code step} apart; the lines are {@code next} apart. */
    private static int[] blur(int[] px, int n, int lines, int step, int next) {
        int[] out = new int[px.length];
        for (int l = 0; l < lines; l++) {
            for (int i = 0; i < n; i++) {
                int r = 0, g = 0, b = 0;
                for (int k = -RADIUS; k <= RADIUS; k++) {
                    int p = px[l * next + Math.max(0, Math.min(n - 1, i + k)) * step];
                    r += p >> 16 & 0xFF;
                    g += p >> 8 & 0xFF;
                    b += p & 0xFF;
                }
                int c = 2 * RADIUS + 1;
                out[l * next + i * step] = 0xFF000000 | r / c << 16 | g / c << 8 | b / c;
            }
        }
        return out;
    }

    /** Lifts a dark picture and holds a bright one back, with richer colour, so white text reads on both. */
    private static int tone(int p) {
        float r = p >> 16 & 0xFF, g = p >> 8 & 0xFF, b = p & 0xFF;
        float grey = 0.3f * r + 0.59f * g + 0.11f * b;
        float base = 52 + grey * 0.22f;
        return 0xFF000000 | channel(base + (r - grey) * 0.75f) << 16 | channel(base + (g - grey) * 0.75f) << 8
                | channel(base + (b - grey) * 0.75f);
    }

    private static int channel(float v) {
        return Math.max(0, Math.min(255, Math.round(v)));
    }

    @Override
    protected void onBoundsChange(Rect b) {
        sheen.setShader(new LinearGradient(0, b.top, 0, b.bottom, 0x26FFFFFF, 0x08FFFFFF, Shader.TileMode.CLAMP));
        rim.setShader(new LinearGradient(b.left, b.top, b.right, b.bottom,
                new int[]{0x99FFFFFF, 0x2EFFFFFF, 0x59FFFFFF}, null, Shader.TileMode.CLAMP));
    }

    @Override
    public void draw(Canvas canvas) {
        // The panel fills its own window: where that window is over Home is the part of the picture behind it.
        panel.getRootView().getLocationOnScreen(at);
        home.getLocationOnScreen(origin);
        matrix.setScale(home.getWidth() / (float) W, home.getHeight() / (float) H);
        matrix.postTranslate(origin[0] - at[0], origin[1] - at[1]);
        shader.setLocalMatrix(matrix);
        Rect b = getBounds();
        canvas.drawRoundRect(b.left, b.top, b.right, b.bottom, corner, corner, glass);
        canvas.drawRoundRect(b.left, b.top, b.right, b.bottom, corner, corner, colour);
        canvas.drawRoundRect(b.left, b.top, b.right, b.bottom, corner, corner, sheen);
        float in = line / 2;
        canvas.drawRoundRect(b.left + in, b.top + in, b.right - in, b.bottom - in, corner - in, corner - in, rim);
    }

    @Override
    public void getOutline(Outline outline) {
        outline.setRoundRect(getBounds(), corner);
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

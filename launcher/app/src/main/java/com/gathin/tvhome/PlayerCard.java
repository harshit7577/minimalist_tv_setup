package com.gathin.tvhome;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.drawable.ClipDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.LayerDrawable;
import android.media.session.PlaybackState;
import android.view.Gravity;
import android.view.View;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.Locale;

/** This version: the enlarged player: cover, title, progress, and previous, play or pause, and next. */
final class PlayerCard implements Runnable {
    private final View card, progress;
    private final ImageView cover, previous, toggle, next;
    private final TextView title, artist, played, left;
    private final WaveBars bars;
    private final NowPlaying player;

    PlayerCard(View card, NowPlaying player) {
        this.card = card;
        this.player = player;
        float density = card.getResources().getDisplayMetrics().density;
        cover = card.findViewById(R.id.icon);
        title = card.findViewById(R.id.title);
        artist = card.findViewById(R.id.label);
        played = card.findViewById(R.id.clock);
        left = card.findViewById(R.id.date);
        progress = card.findViewById(R.id.status);
        progress.setBackground(new LayerDrawable(new Drawable[]{line(0x33FFFFFF),
                new ClipDrawable(line(0xF2FFFFFF), Gravity.START, ClipDrawable.HORIZONTAL)}));
        ImageView wave = card.findViewById(R.id.dot);
        bars = new WaveBars(wave, density);
        wave.setImageDrawable(bars);
        LinearLayout row = card.findViewById(R.id.rows);
        // The TV reads no text for these three: the names are the keys' own.
        previous = button(row, R.drawable.ic_player_next, 46 * density, "Previous", () -> player.controls().skipToPrevious());
        previous.setScaleX(-1);
        toggle = button(row, R.drawable.ic_player_pause, 56 * density, "Play or pause", () -> {
            if (player.playing()) player.controls().pause();
            else player.controls().play();
        });
        next = button(row, R.drawable.ic_player_next, 46 * density, "Next", () -> player.controls().skipToNext());
    }

    View first() {
        return toggle;
    }

    private static GradientDrawable line(int color) {
        GradientDrawable line = new GradientDrawable();
        line.setColor(color);
        line.setCornerRadius(99);
        return line;
    }

    private ImageView button(LinearLayout row, int icon, float size, String name, Runnable action) {
        Context context = row.getContext();
        ImageView button = new ImageView(context);
        GradientDrawable focused = line(0xF5FFFFFF);
        android.graphics.drawable.StateListDrawable back = new android.graphics.drawable.StateListDrawable();
        back.addState(new int[]{android.R.attr.state_focused}, focused);
        button.setBackground(back);
        button.setImageResource(icon);
        ColorStateList tint = new ColorStateList(new int[][]{{android.R.attr.state_focused}, {}}, new int[]{0xFF111111, 0xFFFFFFFF});
        button.setImageTintList(tint);
        int pad = Math.round(size * 0.22f);
        button.setPadding(pad, pad, pad, pad);
        button.setFocusable(true);
        button.setContentDescription(name);
        button.setOnClickListener(v -> {
            if (player.playable()) action.run();
        });
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(Math.round(size), Math.round(size));
        lp.leftMargin = lp.rightMargin = Math.round(size * 0.3f);
        row.addView(button, lp);
        return button;
    }

    /** A new track, or the same one paused or going on. */
    void show() {
        title.setText(player.title());
        artist.setText(player.artist());
        cover.setImageDrawable(player.cover(68, 12));
        toggle.setImageResource(player.playing() ? R.drawable.ic_player_pause : R.drawable.ic_player_play);
        allow(previous, player.can(PlaybackState.ACTION_SKIP_TO_PREVIOUS));
        allow(next, player.can(PlaybackState.ACTION_SKIP_TO_NEXT));
        bars.tint(player.tint());
        bars.play(player.playing());
        Drawable glass = ((View) card.getParent()).getBackground();
        if (glass instanceof FrostedGlass) ((FrostedGlass) glass).tint(player.tint());
        run();
    }

    private void allow(View button, boolean can) {
        if (!can && button.isFocused()) toggle.requestFocus();
        button.setFocusable(can);
        button.setAlpha(can ? 1f : 0.3f);
    }

    /** The time, each second while the card is open. */
    @Override
    public void run() {
        card.removeCallbacks(this);
        long all = player.duration(), at = Math.max(0, Math.min(all, player.position()));
        ((View) progress.getParent()).setVisibility(all > 0 ? View.VISIBLE : View.GONE);
        if (all > 0) {
            progress.getBackground().setLevel((int) (at * 10_000 / all));
            played.setText(time(at / 1000));
            left.setText("\u2212" + time((all - at) / 1000));
        }
        if (player.playing()) card.postDelayed(this, 1000);
    }

    void close() {
        card.removeCallbacks(this);
        bars.play(false);
    }

    private static String time(long seconds) {
        return seconds >= 3600
                ? String.format(Locale.ROOT, "%d:%02d:%02d", seconds / 3600, seconds / 60 % 60, seconds % 60)
                : String.format(Locale.ROOT, "%d:%02d", seconds / 60, seconds % 60);
    }
}

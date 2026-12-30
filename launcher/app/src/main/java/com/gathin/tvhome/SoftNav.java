package com.gathin.tvhome;

import android.content.Context;
import android.graphics.Rect;
import android.media.AudioAttributes;
import android.media.AudioFormat;
import android.media.AudioTrack;
import android.provider.Settings;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * This version: moves focus with a soft tick of Home's own. Android plays its click itself whenever it moves
 * the focus, at one fixed loudness for every app, so Home moves the focus first. The TV's own switch for
 * these sounds still turns the tick off.
 */
final class SoftNav {
    /** Peak level, of 1. The TV's click peaks near 0.09 (Effect_Tick.ogg at Android's usual -6 dB). */
    private static final float LEVEL = 0.026f;
    private static final int RATE = 48000;
    private static final ExecutorService PLAYER = Executors.newSingleThreadExecutor();
    private static final AtomicBoolean busy = new AtomicBoolean();
    private static AudioTrack tick;

    private SoftNav() {
    }

    /** For a key nothing else took. True when it moved the focus inside {@code root}. */
    static boolean move(ViewGroup root, KeyEvent event) {
        if (event.getAction() != KeyEvent.ACTION_DOWN || !event.hasNoModifiers()) return false;
        int direction;
        switch (event.getKeyCode()) {
            case KeyEvent.KEYCODE_DPAD_LEFT: direction = View.FOCUS_LEFT; break;
            case KeyEvent.KEYCODE_DPAD_RIGHT: direction = View.FOCUS_RIGHT; break;
            case KeyEvent.KEYCODE_DPAD_UP: direction = View.FOCUS_UP; break;
            case KeyEvent.KEYCODE_DPAD_DOWN: direction = View.FOCUS_DOWN; break;
            default: return false;
        }
        View from = root.findFocus();
        View to = from == null ? null : from.focusSearch(direction);
        if (to == null || to == from) return false;
        Rect rect = new Rect();
        from.getFocusedRect(rect);
        root.offsetDescendantRectToMyCoords(from, rect);
        root.offsetRectIntoDescendantCoords(to, rect);
        if (!to.requestFocus(direction, rect)) return false;
        tick(root.getContext());
        return true;
    }

    /** The first press of OK. */
    static boolean isOk(KeyEvent event) {
        return event.getAction() == KeyEvent.ACTION_DOWN && event.getRepeatCount() == 0
                && (event.getKeyCode() == KeyEvent.KEYCODE_DPAD_CENTER || event.getKeyCode() == KeyEvent.KEYCODE_ENTER);
    }

    static void tick(Context context) {
        if (Settings.System.getInt(context.getContentResolver(), Settings.System.SOUND_EFFECTS_ENABLED, 1) == 0) return;
        if (!busy.compareAndSet(false, true)) return;   // a held key: no queue of ticks behind it
        PLAYER.execute(() -> {   // starting the speaker can take a few frames
            try {
                if (tick == null) tick = make();
                tick.stop();
                tick.reloadStaticData();
                tick.play();
                Thread.sleep(50);
                tick.stop();   // left started, Android would count Home as playing
            } catch (InterruptedException | RuntimeException e) {
                tick = null;   // the audio service restarted: a new one next time
            } finally {
                busy.set(false);
            }
        });
    }

    /** A low, round tap: a falling tone that starts gently and is gone in 45 ms. */
    private static AudioTrack make() {
        short[] wave = new short[RATE * 45 / 1000];
        double phase = 0;
        for (int i = 0; i < wave.length; i++) {
            double ms = i * 1000.0 / RATE;
            phase += 2 * Math.PI * (520 + 300 * Math.exp(-ms / 8)) / RATE;
            double shape = Math.min(1, ms / 2) * Math.exp(-ms / 9) * Math.min(1, (45 - ms) / 5);
            wave[i] = (short) (Math.sin(phase) * shape * LEVEL * 1.35 * Short.MAX_VALUE);
        }
        AudioTrack track = new AudioTrack.Builder()
                .setAudioAttributes(new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build())
                .setAudioFormat(new AudioFormat.Builder().setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setSampleRate(RATE).setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build())
                .setTransferMode(AudioTrack.MODE_STATIC).setBufferSizeInBytes(wave.length * 2).build();
        track.write(wave, 0, wave.length);
        return track;
    }
}

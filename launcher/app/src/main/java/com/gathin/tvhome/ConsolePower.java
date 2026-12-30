package com.gathin.tvhome;

import android.content.Context;
import android.content.pm.PackageManager;
import android.os.Debug;
import android.os.Handler;
import android.os.ParcelFileDescriptor;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * This version: whether the console on an HDMI port is on. Apps are told "connected" for one that sleeps, so
 * this reads the power state the TV asks for over HDMI-CEC each minute, from the TV input service's report.
 * Needs {@code pm grant com.gathin.tvhome android.permission.DUMP}; without it nothing is read or shown.
 */
final class ConsolePower implements Runnable {
    private static final long EVERY_MS = 15_000;

    private final Context context;
    private final Handler handler;
    private final String hardware;
    private final Consumer<Boolean> changed;
    private boolean running;
    /** Null until known. */
    Boolean on;

    /** @param inputId the port's input, ending in /HW and its hardware number. */
    ConsolePower(Context context, Handler handler, String inputId, Consumer<Boolean> changed) {
        this.context = context;
        this.handler = handler;
        this.changed = changed;
        hardware = inputId.substring(inputId.lastIndexOf("/HW") + 3);
    }

    void start() {
        stop();
        if (context.checkSelfPermission(android.Manifest.permission.DUMP) != PackageManager.PERMISSION_GRANTED) return;
        running = true;
        run();
    }

    void stop() {
        running = false;
        handler.removeCallbacks(this);
    }

    @Override
    public void run() {
        new Thread(() -> {
            Boolean now = read();
            handler.post(() -> {
                if (!running) return;
                if (now != null && !now.equals(on)) {
                    on = now;
                    changed.accept(now);
                }
                handler.removeCallbacks(this);
                handler.postDelayed(this, EVERY_MS);
            });
        }).start();
    }

    private Boolean read() {
        try {
            ParcelFileDescriptor[] pipe = ParcelFileDescriptor.createPipe();
            new Thread(() -> {
                try (ParcelFileDescriptor out = pipe[1]) {
                    Debug.dumpService("tv_input", out.getFileDescriptor(), new String[0]);
                } catch (IOException | RuntimeException ignored) {
                    // The reader sees an empty report.
                }
            }).start();
            List<String> lines = new ArrayList<>();
            try (BufferedReader in = new BufferedReader(new InputStreamReader(
                    new ParcelFileDescriptor.AutoCloseInputStream(pipe[0])))) {
                for (String line; (line = in.readLine()) != null; ) {
                    if (line.contains("hdmi_port=") || line.contains("power_status:")) lines.add(line);
                }
            }
            return parse(lines, hardware);
        } catch (IOException e) {
            return null;
        }
    }

    /** On, asleep or gone; null when the report does not know the port. */
    static Boolean parse(List<String> lines, String hardware) {
        String port = null;
        Pattern jack = Pattern.compile("\\{id=" + hardware + ", .*?hdmi_port=(\\d+)");
        for (String line : lines) {
            Matcher m = jack.matcher(line);
            if (m.find()) port = m.group(1);
        }
        if (port == null) return null;
        for (String line : lines) {
            // 0 is on, 2 is waking up; 1 and 3 are asleep and falling asleep.
            if (line.matches(".*power_status: [02] .*port_id: " + port + "\\s*")) return true;
        }
        return false;
    }
}

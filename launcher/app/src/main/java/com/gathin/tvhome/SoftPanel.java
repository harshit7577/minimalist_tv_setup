package com.gathin.tvhome;

import android.content.Context;
import android.util.AttributeSet;
import android.view.KeyEvent;
import android.widget.LinearLayout;

/** This version: a menu panel that moves with Home's soft tick; a menu is a window of its own. */
public final class SoftPanel extends LinearLayout {
    /** Told of every key: a menu's keys do not reach Home, whose idle clock counts from the last one. */
    Runnable onKey;

    public SoftPanel(Context context, AttributeSet attrs) {
        super(context, attrs);
    }

    @Override
    public boolean dispatchKeyEvent(KeyEvent event) {
        if (onKey != null) onKey.run();
        if (SoftNav.isOk(event)) SoftNav.tick(getContext());
        return super.dispatchKeyEvent(event) || SoftNav.move(this, event);
    }
}

package io.github.jpvanacor.autoclicker;

import android.content.Context;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;

/**
 * Touch handling for the floating pieces: a short touch is a click, a touch that moves drags the window.
 * A press handler can take the touch at once, on the way down: the stop button works that way, because while the
 * autoclicker taps fast, each of its taps cancels a finger that is still on the screen.
 */
final class Drag implements View.OnTouchListener {
    /** Moves a window by the distance from where the finger went down. */
    interface Mover {
        void start();

        void move(int dx, int dy);

        void end();
    }

    /** Returns true when it handled the touch on the way down; the rest of that touch is then ignored. */
    interface Press {
        boolean onDown();
    }

    private final int slop;
    private final Runnable click;
    private final Mover mover;
    private final Press press;
    private float downX;
    private float downY;
    private boolean dragging;
    private boolean taken;

    Drag(Context c, Runnable click, Mover mover, Press press) {
        this.slop = ViewConfiguration.get(c).getScaledTouchSlop();
        this.click = click;
        this.mover = mover;
        this.press = press;
    }

    @Override
    public boolean onTouch(View v, MotionEvent e) {
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                taken = press != null && press.onDown();
                if (taken) {
                    return true;
                }
                downX = e.getRawX();
                downY = e.getRawY();
                dragging = false;
                v.setPressed(true);
                if (mover != null) {
                    mover.start();
                }
                return true;
            case MotionEvent.ACTION_MOVE:
                if (taken) {
                    return true;
                }
                float dx = e.getRawX() - downX;
                float dy = e.getRawY() - downY;
                if (!dragging && mover != null && Math.hypot(dx, dy) > slop) {
                    dragging = true;
                    v.setPressed(false);
                }
                if (dragging) {
                    mover.move(Math.round(dx), Math.round(dy));
                }
                return true;
            case MotionEvent.ACTION_UP:
                if (taken) {
                    return true;
                }
                v.setPressed(false);
                if (dragging) {
                    mover.end();
                } else if (click != null) {
                    v.performClick();
                    click.run();
                }
                return true;
            case MotionEvent.ACTION_CANCEL:
                if (taken) {
                    return true;
                }
                v.setPressed(false);
                if (dragging) {
                    mover.end();
                }
                return true;
            default:
                return false;
        }
    }
}

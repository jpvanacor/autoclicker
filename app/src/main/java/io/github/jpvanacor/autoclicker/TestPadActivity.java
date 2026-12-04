package io.github.jpvanacor.autoclicker;

import android.app.Activity;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.os.Bundle;
import android.util.Log;
import android.view.MotionEvent;
import android.view.View;

import java.util.ArrayDeque;
import java.util.Locale;

/** A screen to try the targets on: it counts the taps, marks where they land and shows how long each one held. */
public final class TestPadActivity extends Activity {
    static final String TAG = "TestPad";

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        View pad = new PadView(this);
        pad.setFitsSystemWindows(false);
        setContentView(pad);
    }

    static final class PadView extends View {
        private static final int MARKS = 40;
        private final float density;
        private final Paint grid = new Paint();
        private final Paint big = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint text = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint mark = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final ArrayDeque<float[]> marks = new ArrayDeque<>();
        private int count;
        private long downAt;
        private float downRawX;
        private float downRawY;
        private long lastHeld = -1;
        private long shortest = Long.MAX_VALUE;
        private long longest;

        PadView(Context c) {
            super(c);
            density = c.getResources().getDisplayMetrics().density;
            grid.setColor(0x22FFFFFF);
            grid.setStrokeWidth(1);
            big.setColor(0xFFFFFFFF);
            big.setTextAlign(Paint.Align.CENTER);
            big.setTypeface(Typeface.DEFAULT_BOLD);
            big.setTextSize(56 * density);
            text.setColor(0xCCFFFFFF);
            text.setTextAlign(Paint.Align.CENTER);
            text.setTextSize(15 * density);
            mark.setColor(0xFF4CD27A);
        }

        @Override
        public boolean onTouchEvent(MotionEvent e) {
            switch (e.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    downAt = e.getEventTime();
                    downRawX = e.getRawX();
                    downRawY = e.getRawY();
                    marks.addLast(new float[] {e.getX(), e.getY()});
                    while (marks.size() > MARKS) {
                        marks.removeFirst();
                    }
                    invalidate();
                    return true;
                case MotionEvent.ACTION_UP:
                    count++;
                    lastHeld = e.getEventTime() - downAt;
                    shortest = Math.min(shortest, lastHeld);
                    longest = Math.max(longest, lastHeld);
                    Log.i(TAG, String.format(Locale.US, "touch n=%d x=%.1f y=%.1f held=%d t=%d", count, downRawX,
                            downRawY, lastHeld, downAt));
                    invalidate();
                    return true;
                case MotionEvent.ACTION_CANCEL:
                    Log.i(TAG, "cancel");
                    return true;
                default:
                    return true;
            }
        }

        @Override
        protected void onDraw(Canvas c) {
            float step = 48 * density;
            for (float x = step; x < getWidth(); x += step) {
                c.drawLine(x, 0, x, getHeight(), grid);
            }
            for (float y = step; y < getHeight(); y += step) {
                c.drawLine(0, y, getWidth(), y, grid);
            }
            float cx = getWidth() / 2f;
            float top = getHeight() * 0.16f;
            c.drawText(String.valueOf(count), cx, top, big);
            c.drawText(count == 1 ? "tap" : "taps", cx, top + 24 * density, text);
            if (lastHeld >= 0) {
                c.drawText("Last one held " + Durations.ms(lastHeld), cx, top + 50 * density, text);
                c.drawText("Shortest " + Durations.ms(shortest) + ", longest " + Durations.ms(longest), cx,
                        top + 72 * density, text);
            } else {
                c.drawText("Put a target here and press start on the bar.", cx, top + 50 * density, text);
                c.drawText("Leave this screen to start the count again.", cx, top + 72 * density, text);
            }
            int i = 0;
            for (float[] m : marks) {
                mark.setAlpha(60 + 195 * (i + 1) / marks.size());
                c.drawCircle(m[0], m[1], 5 * density, mark);
                i++;
            }
        }
    }
}

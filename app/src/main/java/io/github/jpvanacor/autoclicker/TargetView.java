package io.github.jpvanacor.autoclicker;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.view.View;

/** A numbered circle on the screen. The tap lands on the small dot in its centre. Holds are orange. */
final class TargetView extends View {
    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint ring = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint dot = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint number = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint label = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final float density;
    private int index;
    private boolean hold;
    private String caption = "";
    private boolean pressing;
    private boolean running;

    TargetView(Context c) {
        super(c);
        density = c.getResources().getDisplayMetrics().density;
        ring.setStyle(Paint.Style.STROKE);
        ring.setStrokeWidth(2.5f * density);
        ring.setColor(0xFFFFFFFF);
        dot.setColor(0xFFFFFFFF);
        number.setColor(0xFFFFFFFF);
        number.setTextAlign(Paint.Align.CENTER);
        number.setTypeface(Typeface.DEFAULT_BOLD);
        number.setTextSize(17 * density);
        number.setShadowLayer(3 * density, 0, 0, 0xCC000000);
        label.setColor(0xFFFFFFFF);
        label.setTextAlign(Paint.Align.CENTER);
        label.setTextSize(10 * density);
        label.setShadowLayer(3 * density, 0, 0, 0xCC000000);
    }

    void set(int index, boolean hold, String caption) {
        this.index = index;
        this.hold = hold;
        this.caption = caption == null ? "" : caption;
        setContentDescription("Target " + (index + 1) + (hold ? ", hold " + caption : ""));
        invalidate();
    }

    void setPressing(boolean pressing) {
        if (this.pressing != pressing) {
            this.pressing = pressing;
            invalidate();
        }
    }

    void setRunning(boolean running) {
        this.running = running;
        if (!running) {
            pressing = false;
        }
        invalidate();
    }

    @Override
    protected void onDraw(Canvas c) {
        float cx = getWidth() / 2f;
        float cy = getHeight() / 2f;
        float r = Math.min(cx, cy) - ring.getStrokeWidth();
        int base = hold ? 0x00E08A1E : 0x001E5AA8;
        int alpha;
        if (pressing) {
            alpha = 0xEE;
        } else {
            alpha = running ? 0x55 : 0x99;
        }
        fill.setColor(base | (alpha << 24));
        ring.setAlpha(running && !pressing ? 0x99 : 0xFF);
        c.drawCircle(cx, cy, r, fill);
        c.drawCircle(cx, cy, r, ring);
        c.drawCircle(cx, cy, 2.5f * density, dot);
        c.drawText(String.valueOf(index + 1), cx, cy - 6 * density, number);
        if (!caption.isEmpty()) {
            c.drawText(caption, cx, cy + 15 * density, label);
        }
    }
}

package io.github.jpvanacor.autoclicker;

import android.content.Context;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

/** Small helpers to build the screens and the floating bar in code, so there are no layout files to keep in sync. */
final class Ui {
    static final int ACCENT = 0xFF1E5AA8;
    static final int GREEN = 0xFF2E9D4F;
    static final int RED = 0xFFD93B3B;
    static final int ORANGE = 0xFFE08A1E;
    static final int GREY = 0xFF6B7280;
    static final int INK = 0xFF1F2328;
    static final int WHITE = 0xFFFFFFFF;
    static final int SOFT_WHITE = 0xCCFFFFFF;
    /** Cards on the app's light screens. */
    static final int CARD = 0x1F8A8A8A;
    static final int CARD_ON = 0x332E9D4F;
    /** The floating bar and the cards that open over other apps. */
    static final int BAR = 0xE6181C22;
    static final int PANEL = 0xF5202124;
    static final int BUTTON = 0x33FFFFFF;
    static final int CHIP_OFF = 0x26FFFFFF;

    private Ui() {
    }

    static int dp(Context c, float value) {
        return Math.round(value * c.getResources().getDisplayMetrics().density);
    }

    static LinearLayout column(Context c, int paddingDp) {
        LinearLayout l = new LinearLayout(c);
        l.setOrientation(LinearLayout.VERTICAL);
        int p = dp(c, paddingDp);
        l.setPadding(p, p, p, p);
        return l;
    }

    static LinearLayout row(Context c) {
        LinearLayout l = new LinearLayout(c);
        l.setOrientation(LinearLayout.HORIZONTAL);
        l.setGravity(Gravity.CENTER_VERTICAL);
        return l;
    }

    static LinearLayout.LayoutParams weight() {
        return new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
    }

    static LinearLayout.LayoutParams fullWidth(Context c, int topDp, int bottomDp) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(c, topDp);
        lp.bottomMargin = dp(c, bottomDp);
        return lp;
    }

    static TextView text(Context c, CharSequence s, float sp, int color, boolean bold) {
        TextView t = new TextView(c);
        t.setText(s);
        t.setTextSize(sp);
        t.setTextColor(color);
        if (bold) {
            t.setTypeface(Typeface.DEFAULT_BOLD);
        }
        return t;
    }

    static TextView title(Context c, CharSequence s) {
        TextView t = text(c, s, 28, INK, true);
        t.setPadding(0, 0, 0, dp(c, 8));
        return t;
    }

    static TextView section(Context c, CharSequence s) {
        TextView t = text(c, s, 18, INK, true);
        t.setPadding(0, dp(c, 22), 0, dp(c, 6));
        return t;
    }

    static TextView body(Context c, CharSequence s) {
        return text(c, s, 16, INK, false);
    }

    static TextView small(Context c, CharSequence s) {
        TextView t = text(c, s, 14, GREY, false);
        t.setPadding(0, dp(c, 2), 0, dp(c, 2));
        return t;
    }

    /** A rounded button with white text. */
    static TextView pill(Context c, CharSequence s, int color) {
        TextView t = text(c, s, 16, WHITE, true);
        t.setGravity(Gravity.CENTER);
        int h = dp(c, 18);
        int v = dp(c, 12);
        t.setPadding(h, v, h, v);
        t.setBackground(rounded(c, color, 24));
        t.setClickable(true);
        t.setFocusable(true);
        return t;
    }

    static GradientDrawable rounded(Context c, int color, float radiusDp) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color);
        g.setCornerRadius(dp(c, radiusDp));
        return g;
    }

    static GradientDrawable circle(int color) {
        GradientDrawable g = new GradientDrawable();
        g.setShape(GradientDrawable.OVAL);
        g.setColor(color);
        return g;
    }

    static void toast(Context c, CharSequence s) {
        Toast.makeText(c, s, Toast.LENGTH_LONG).show();
    }
}

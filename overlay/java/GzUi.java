package net.kdt.pojavlaunch.fragments;

import android.content.Context;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;

/** Shared widgets for the Gazyava screens. */
final class GzUi {
    static int dp(Context c, int v) { return Math.round(v * c.getResources().getDisplayMetrics().density); }

    static GradientDrawable round(Context c, int color, int radius) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(color);
        d.setCornerRadius(dp(c, radius));
        d.setStroke(dp(c, 1), 0x26FFFFFF);
        return d;
    }

    static LinearLayout card(Context c) {
        LinearLayout l = column(c);
        l.setBackground(round(c, 0x14FFFFFF, 18));
        int pad = dp(c, 14);
        l.setPadding(pad, pad, pad, pad);
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, -2);
        p.topMargin = dp(c, 10);
        l.setLayoutParams(p);
        return l;
    }

    /** White for the main action, dark otherwise. */
    static void style(Button b, boolean primary) {
        b.setTextColor(primary ? 0xFF0A0A0A : 0xFFFFFFFF);
        b.setBackground(round(b.getContext(), primary ? 0xFFF2F2F2 : 0xFF2A2A2E, 14));
    }

    static LinearLayout column(Context c) {
        LinearLayout l = new LinearLayout(c);
        l.setOrientation(LinearLayout.VERTICAL);
        return l;
    }

    static TextView text(Context c, String s, int size, int color) {
        TextView t = new TextView(c);
        t.setText(s);
        t.setTextSize(size);
        t.setTextColor(color);
        t.setPadding(0, dp(c, 4), 0, dp(c, 4));
        return t;
    }

    static Button button(Context c, String s) {
        Button b = new Button(c);
        b.setText(s);
        b.setAllCaps(false);
        b.setGravity(Gravity.CENTER);
        b.setStateListAnimator(null);
        style(b, false);
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, -2);
        p.topMargin = dp(c, 6);
        b.setLayoutParams(p);
        return b;
    }
}

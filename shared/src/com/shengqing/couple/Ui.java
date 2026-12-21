package com.shengqing.couple;

import android.content.Context;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.text.InputType;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

public final class Ui {
    public static final int BG = 0xFF0D0B10;
    public static final int CARD = 0xFF17131C;
    public static final int CARD2 = 0xFF232029;
    public static final int LINE = 0xFF2E2735;
    public static final int TX = 0xFFF4EEF6;
    public static final int SUB = 0xFF9E92AA;
    public static final int ACC = 0xFFF2839B;
    public static final int ACC2 = 0xFFC09BF0;
    public static final int OK = 0xFF6FD3A8;

    private Ui() {}

    public static int dp(Context c, float v) {
        return Math.round(v * c.getResources().getDisplayMetrics().density);
    }

    public static GradientDrawable box(Context c, int color, float radius) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color);
        g.setCornerRadius(dp(c, radius));
        return g;
    }

    public static GradientDrawable grad(Context c, int c1, int c2, float radius) {
        GradientDrawable g = new GradientDrawable(GradientDrawable.Orientation.TL_BR, new int[]{c1, c2});
        g.setCornerRadius(dp(c, radius));
        return g;
    }

    public static GradientDrawable stroke(Context c, int color, float radius) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(0x00000000);
        g.setCornerRadius(dp(c, radius));
        g.setStroke(Math.max(1, dp(c, 1)), color);
        return g;
    }

    public static LinearLayout col(Context c) {
        LinearLayout l = new LinearLayout(c);
        l.setOrientation(LinearLayout.VERTICAL);
        return l;
    }

    public static LinearLayout row(Context c) {
        LinearLayout l = new LinearLayout(c);
        l.setOrientation(LinearLayout.HORIZONTAL);
        l.setGravity(Gravity.CENTER_VERTICAL);
        return l;
    }

    public static LinearLayout.LayoutParams lp(Context c, int w, int h, int ml, int mt, int mr, int mb) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(
                w < 0 ? LinearLayout.LayoutParams.MATCH_PARENT : w,
                h < 0 ? LinearLayout.LayoutParams.WRAP_CONTENT : h);
        p.setMargins(dp(c, ml), dp(c, mt), dp(c, mr), dp(c, mb));
        return p;
    }

    public static LinearLayout card(Context c) {
        LinearLayout l = col(c);
        l.setBackground(box(c, CARD, 20));
        int p = dp(c, 16);
        l.setPadding(p, p, p, p);
        l.setLayoutParams(lp(c, -1, -2, 0, 0, 0, 12));
        return l;
    }

    public static TextView tv(Context c, CharSequence s, float sp, int color, boolean bold) {
        TextView t = new TextView(c);
        t.setText(s);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
        t.setTextColor(color);
        if (bold) t.setTypeface(Typeface.DEFAULT_BOLD);
        t.setLineSpacing(dp(c, 2), 1f);
        return t;
    }

    public static TextView label(Context c, String s) {
        TextView t = tv(c, s.toUpperCase(), 11, SUB, true);
        t.setLetterSpacing(0.08f);
        return t;
    }

    public static TextView chip(Context c, String s, int bg, int fg) {
        TextView t = tv(c, s, 13, fg, true);
        t.setPadding(dp(c, 14), dp(c, 8), dp(c, 14), dp(c, 8));
        t.setBackground(box(c, bg, 999));
        t.setGravity(Gravity.CENTER);
        return t;
    }

    public static TextView ghost(Context c, String s) {
        TextView t = chip(c, s, CARD2, TX);
        t.setBackground(stroke(c, LINE, 999));
        return t;
    }

    public static EditText edit(Context c, String hint, boolean multi) {
        EditText e = new EditText(c);
        e.setHint(hint);
        e.setTextColor(TX);
        e.setHintTextColor(SUB);
        e.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        e.setBackground(box(c, CARD2, 14));
        int p = dp(c, 12);
        e.setPadding(p, dp(c, 10), p, dp(c, 10));
        if (multi) {
            e.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
            e.setMinLines(2);
            e.setGravity(Gravity.TOP | Gravity.START);
        } else {
            e.setInputType(InputType.TYPE_CLASS_TEXT);
            e.setSingleLine(true);
        }
        return e;
    }

    public static void pad(View v, Context c, int l, int t, int r, int b) {
        v.setPadding(dp(c, l), dp(c, t), dp(c, r), dp(c, b));
    }

    public static View line(Context c) {
        View v = new View(c);
        v.setBackgroundColor(LINE);
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, Math.max(1, dp(c, 0.7f)));
        p.setMargins(0, dp(c, 10), 0, dp(c, 10));
        v.setLayoutParams(p);
        return v;
    }

    public static TextView btnPrimary(Context c, String s) {
        TextView t = tv(c, s, 14, 0xFF2A0F17, true);
        t.setGravity(Gravity.CENTER);
        t.setPadding(dp(c, 16), dp(c, 12), dp(c, 16), dp(c, 12));
        t.setBackground(box(c, ACC, 14));
        return t;
    }
}

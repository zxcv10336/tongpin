package com.shengqing.couple;

import android.app.AlertDialog;
import android.content.Context;
import android.graphics.Typeface;
import android.view.Gravity;
import android.view.View;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import org.json.JSONObject;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;

public class HomePane {

    final MainActivity a;
    final boolean ro;

    public HomePane(MainActivity a, boolean ro) {
        this.a = a;
        this.ro = ro;
    }

    public View build() {
        Context c = a;
        ScrollView sv = new ScrollView(c);
        sv.setBackgroundColor(Ui.BG);
        sv.setFillViewport(true);
        LinearLayout root = Ui.col(c);
        root.setPadding(0, Ui.dp(c, 16), 0, Ui.dp(c, 24));
        sv.addView(root, new ScrollView.LayoutParams(-1, -2));

        // 顶栏
        LinearLayout head = Ui.row(c);
        head.setPadding(Ui.dp(c, 20), 0, Ui.dp(c, 20), Ui.dp(c, 6));
        TextView logo = Ui.tv(c, "同频", 23, Ui.TX, true);
        logo.setLayoutParams(new LinearLayout.LayoutParams(0, -2, 1f));
        head.addView(logo);
        TextView status = Ui.tv(c, a.syncMsg, 10, Ui.SUB, false);
        status.setGravity(Gravity.END);
        status.setMaxWidth(Ui.dp(c, 190));
        head.addView(status);
        root.addView(head);

        // 主卡：在一起
        LinearLayout hero = Ui.col(c);
        hero.setBackground(Ui.grad(c, 0xFFF2839B, 0xFF9C7BE0, 26));
        hero.setPadding(Ui.dp(c, 20), Ui.dp(c, 18), Ui.dp(c, 20), Ui.dp(c, 18));
        hero.setLayoutParams(Ui.lp(c, -1, -2, 18, 4, 18, 14));

        TextView cap = Ui.tv(c, "在 一 起", 11, 0xFFFFE7EE, true);
        cap.setLetterSpacing(0.18f);
        hero.addView(cap);

        LocalDate start = State.parse(a.st.start);
        if (start == null) {
            TextView t = Ui.tv(c, "还没写下起点", 26, 0xFFFFFFFF, true);
            t.setPadding(0, Ui.dp(c, 8), 0, Ui.dp(c, 2));
            hero.addView(t);
            TextView s = Ui.tv(c, "点这里，把在一起的那天告诉我", 12, 0xFFFFE7EE, false);
            hero.addView(s);
            hero.setOnClickListener(v -> a.goTab(2));
        } else {
            long days = ChronoUnit.DAYS.between(start, LocalDate.now()) + 1;
            TextView big = Ui.tv(c, days + " 天", 46, 0xFFFFFFFF, true);
            big.setPadding(0, Ui.dp(c, 2), 0, 0);
            hero.addView(big);
            TextView s = Ui.tv(c, start.getYear() + "年" + start.getMonthValue() + "月" + start.getDayOfMonth() + "日 · 第 " + days + " 天", 12, 0xFFFFE7EE, false);
            hero.addView(s);
        }
        root.addView(hero);

        // 此刻 · 两张心情卡
        root.addView(section(c, "此刻"));
        LinearLayout moodRow = Ui.row(c);
        moodRow.setPadding(Ui.dp(c, 18), 0, Ui.dp(c, 18), 0);
        moodRow.setLayoutParams(Ui.lp(c, -1, -2, 0, 0, 0, 0));

        String me = a.myDev();
        if (ro) {
            moodRow.addView(moodCard(c, a.st.person("m"), false), weight(c, 1, 0, 6));
            moodRow.addView(moodCard(c, a.st.person("f"), false), weight(c, 1, 6, 0));
        } else {
            String other = "m".equals(me) ? "f" : "m";
            State.Person mine = a.st.people.get(me);
            if (mine == null) mine = a.st.person(me);
            moodRow.addView(moodCard(c, mine, true), weight(c, 1, 0, 6));
            State.Person op = a.st.people.get(other);
            boolean hasOther = op != null && (op.mood >= 0 || op.name.length() > 0);
            if (hasOther) moodRow.addView(moodCard(c, op, false), weight(c, 1, 6, 0));
            else moodRow.addView(emptyCard(c), weight(c, 1, 6, 0));
        }
        root.addView(moodRow);

        // 下一个纪念日
        JSONObject na = a.st.nextAnniv();
        root.addView(section(c, "下一个日子"));
        LinearLayout ac = Ui.card(c);
        ac.setLayoutParams(Ui.lp(c, -1, -2, 18, 0, 18, 0));
        if (na == null) {
            TextView t = Ui.tv(c, "还没有纪念日，去「清单」加一个", 13, Ui.SUB, false);
            ac.addView(t);
            ac.setOnClickListener(v -> a.goTab(2));
        } else {
            LocalDate d = State.nextOccurrence(na);
            long left = ChronoUnit.DAYS.between(LocalDate.now(), d);
            LinearLayout r = Ui.row(c);
            TextView title = Ui.tv(c, na.optString("title", "纪念日"), 16, Ui.TX, true);
            title.setLayoutParams(new LinearLayout.LayoutParams(0, -2, 1f));
            r.addView(title);
            TextView num = Ui.tv(c, left == 0 ? "就是今天" : ("还有 " + left + " 天"), 13, Ui.ACC, true);
            r.addView(num);
            ac.addView(r);
            TextView sub = Ui.tv(c, Fmt.md(d.toString()) + (na.optBoolean("y", true) ? " · 每年" : ""), 11, Ui.SUB, false);
            sub.setPadding(0, Ui.dp(c, 4), 0, 0);
            ac.addView(sub);
        }
        root.addView(ac);

        // 最近的时光
        root.addView(section(c, "最近"));
        if (a.st.notes.isEmpty()) {
            LinearLayout e = Ui.card(c);
            e.setLayoutParams(Ui.lp(c, -1, -2, 18, 0, 18, 0));
            e.addView(Ui.tv(c, "还没有记录。点「时光」写第一句。", 13, Ui.SUB, false));
            root.addView(e);
        } else {
            int n = Math.min(3, a.st.notes.size());
            for (int i = 0; i < n; i++) {
                Store.Ev ev = a.st.notes.get(i);
                root.addView(noteRow(c, ev));
            }
        }

        TextView foot = Ui.tv(c, "v" + MainActivity.VERSION + " · " + a.backendDesc(), 10, 0xFF5B5266, false);
        foot.setGravity(Gravity.CENTER);
        foot.setPadding(0, Ui.dp(c, 18), 0, 0);
        root.addView(foot);

        return sv;
    }

    private LinearLayout.LayoutParams weight(Context c, float w, int ml, int mr) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, -2, w);
        p.setMargins(Ui.dp(c, ml), 0, Ui.dp(c, mr), 0);
        return p;
    }

    private TextView section(Context c, String s) {
        TextView t = Ui.tv(c, s, 12, Ui.SUB, true);
        t.setLetterSpacing(0.12f);
        t.setPadding(Ui.dp(c, 20), Ui.dp(c, 16), Ui.dp(c, 20), Ui.dp(c, 8));
        return t;
    }

    private LinearLayout emptyCard(Context c) {
        LinearLayout card = Ui.col(c);
        card.setBackground(Ui.box(c, Ui.CARD, 18));
        card.setPadding(Ui.dp(c, 14), Ui.dp(c, 14), Ui.dp(c, 14), Ui.dp(c, 14));
        card.addView(Ui.tv(c, "TA", 11, Ui.SUB, false));
        TextView e = Ui.tv(c, "等 TA", 22, 0xFF4C4356, true);
        e.setPadding(0, Ui.dp(c, 6), 0, 0);
        card.addView(e);
        card.addView(Ui.tv(c, "同一个暗号就能连上", 11, 0xFF5B5266, false));
        card.setOnClickListener(v -> a.goTab(3));
        return card;
    }

    private LinearLayout moodCard(Context c, State.Person p, boolean me) {
        LinearLayout card = Ui.col(c);
        card.setBackground(Ui.box(c, Ui.CARD, 18));
        card.setPadding(Ui.dp(c, 14), Ui.dp(c, 14), Ui.dp(c, 14), Ui.dp(c, 14));

        LinearLayout top = Ui.row(c);
        TextView nm = Ui.tv(c, me ? (a.myName()) : a.st.nameOf(p.dev), 11, Ui.SUB, false);
        nm.setLayoutParams(new LinearLayout.LayoutParams(0, -2, 1f));
        top.addView(nm);
        top.addView(Ui.tv(c, p.moodAt > 0 ? Fmt.ago(p.moodAt) : "", 9, 0xFF5B5266, false));
        card.addView(top);

        if (p.mood < 0 || p.mood >= State.MOOD_E.length) {
            TextView e = Ui.tv(c, "·", 26, 0xFF4C4356, true);
            e.setPadding(0, Ui.dp(c, 4), 0, 0);
            card.addView(e);
            card.addView(Ui.tv(c, me ? "点一下，说说今天" : "还没更新", 12, 0xFF5B5266, false));
        } else {
            LinearLayout er = Ui.row(c);
            TextView emo = Ui.tv(c, State.MOOD_E[p.mood], 24, Ui.TX, false);
            er.addView(emo);
            TextView lab = Ui.tv(c, State.MOOD_L[p.mood], 13, Ui.TX, true);
            lab.setPadding(Ui.dp(c, 6), Ui.dp(c, 8), 0, 0);
            er.addView(lab);
            card.addView(er);
            if (p.moodTxt != null && p.moodTxt.length() > 0) {
                TextView tx = Ui.tv(c, p.moodTxt, 12, Ui.SUB, false);
                tx.setPadding(0, Ui.dp(c, 4), 0, 0);
                tx.setMaxLines(3);
                card.addView(tx);
            }
        }
        if (me && !ro) card.setOnClickListener(v -> moodDialog(c, p));
        return card;
    }

    private void moodDialog(Context c, State.Person p) {
        LinearLayout box = Ui.col(c);
        int pad = Ui.dp(c, 20);
        box.setPadding(pad, pad, pad, pad);
        box.setBackground(Ui.box(c, Ui.CARD, 20));

        box.addView(Ui.tv(c, "今天我", 17, Ui.TX, true));
        TextView hint = Ui.tv(c, "选一个，再写一句", 11, Ui.SUB, false);
        hint.setPadding(0, Ui.dp(c, 4), 0, Ui.dp(c, 12));
        box.addView(hint);

        final int[] sel = {p.mood};
        ArrayList<TextView> chips = new ArrayList<>();
        for (int row = 0; row < 3; row++) {
            LinearLayout r = Ui.row(c);
            for (int col = 0; col < 3; col++) {
                final int idx = row * 3 + col;
                TextView chip = Ui.tv(c, State.MOOD_E[idx] + " " + State.MOOD_L[idx], 12,
                        idx == sel[0] ? 0xFF2A0F17 : Ui.TX, idx == sel[0]);
                chip.setGravity(Gravity.CENTER);
                chip.setPadding(Ui.dp(c, 4), Ui.dp(c, 9), Ui.dp(c, 4), Ui.dp(c, 9));
                chip.setBackground(idx == sel[0] ? Ui.box(c, Ui.ACC, 12) : Ui.stroke(c, Ui.LINE, 12));
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, -2, 1f);
                lp.setMargins(Ui.dp(c, 3), Ui.dp(c, 3), Ui.dp(c, 3), Ui.dp(c, 3));
                chip.setLayoutParams(lp);
                chips.add(chip);
                chip.setOnClickListener(v -> {
                    sel[0] = idx;
                    for (int i = 0; i < chips.size(); i++) {
                        TextView t = chips.get(i);
                        boolean on = i == idx;
                        t.setTextColor(on ? 0xFF2A0F17 : Ui.TX);
                        t.setTypeface(on ? Typeface.DEFAULT_BOLD : Typeface.DEFAULT);
                        t.setBackground(on ? Ui.box(c, Ui.ACC, 12) : Ui.stroke(c, Ui.LINE, 12));
                    }
                });
                r.addView(chip);
            }
            box.addView(r);
        }

        EditText et = Ui.edit(c, "一句话（可不填）", false);
        et.setText(p.moodTxt == null ? "" : p.moodTxt);
        et.setLayoutParams(Ui.lp(c, -1, -2, 0, 12, 0, 0));
        box.addView(et);

        LinearLayout actions = Ui.row(c);
        actions.setPadding(0, Ui.dp(c, 14), 0, 0);
        TextView cancel = Ui.ghost(c, "取消");
        TextView save = Ui.btnPrimary(c, "记下");
        LinearLayout.LayoutParams sp = new LinearLayout.LayoutParams(0, -2, 1f);
        sp.setMargins(Ui.dp(c, 4), 0, Ui.dp(c, 4), 0);
        save.setLayoutParams(sp);
        cancel.setLayoutParams(sp);
        actions.addView(cancel);
        actions.addView(save);
        box.addView(actions);

        AlertDialog d = new AlertDialog.Builder(c).setView(box).create();
        cancel.setOnClickListener(v -> d.dismiss());
        save.setOnClickListener(v -> {
            int m = sel[0] < 0 ? 1 : sel[0];
            a.emitMood(m, et.getText().toString().trim());
            d.dismiss();
        });
        d.show();
    }

    private View noteRow(Context c, Store.Ev ev) {
        LinearLayout card = Ui.card(c);
        card.setLayoutParams(Ui.lp(c, -1, -2, 18, 0, 18, 10));
        LinearLayout top = Ui.row(c);
        String name;
        String txt = "";
        try {
            JSONObject o = new JSONObject(ev.d);
            name = a.st.nameOf(o.optString("dev"));
            txt = o.optString("x", "");
        } catch (Exception e) {
            name = "TA";
        }
        TextView nm = Ui.tv(c, name, 11, Ui.ACC, true);
        nm.setLayoutParams(new LinearLayout.LayoutParams(0, -2, 1f));
        top.addView(nm);
        top.addView(Ui.tv(c, Fmt.ago(ev.t), 9, 0xFF5B5266, false));
        card.addView(top);

        TextView body = Ui.tv(c, txt.length() > 0 ? txt : "［照片］", 13, Ui.TX, false);
        body.setPadding(0, Ui.dp(c, 6), 0, 0);
        body.setMaxLines(2);
        body.setEllipsize(android.text.TextUtils.TruncateAt.END);
        card.addView(body);
        card.setOnClickListener(v -> a.goTab(1));
        return card;
    }
}

package com.shengqing.couple;

import android.app.AlertDialog;
import android.app.DatePickerDialog;
import android.content.Context;
import android.graphics.Paint;
import android.view.Gravity;
import android.view.View;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import org.json.JSONObject;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;

public class PlanPane {

    final MainActivity a;
    final boolean ro;

    public PlanPane(MainActivity a, boolean ro) {
        this.a = a;
        this.ro = ro;
    }

    public View build() {
        Context c = a;
        ScrollView sv = new ScrollView(c);
        sv.setBackgroundColor(Ui.BG);
        LinearLayout root = Ui.col(c);
        root.setPadding(0, Ui.dp(c, 16), 0, Ui.dp(c, 28));
        sv.addView(root);

        LinearLayout head = Ui.row(c);
        head.setPadding(Ui.dp(c, 20), 0, Ui.dp(c, 20), Ui.dp(c, 6));
        TextView title = Ui.tv(c, "清单", 23, Ui.TX, true);
        title.setLayoutParams(new LinearLayout.LayoutParams(0, -2, 1f));
        head.addView(title);
        head.addView(Ui.tv(c, a.st.wishes.size() + " 件事", 11, Ui.SUB, false));
        root.addView(head);

        // ---------- 起点 ----------
        root.addView(section(c, "在一起的起点"));
        LinearLayout startCard = Ui.card(c);
        startCard.setLayoutParams(Ui.lp(c, -1, -2, 18, 0, 18, 0));
        LocalDate start = State.parse(a.st.start);
        TextView sv1 = Ui.tv(c, start == null ? "还没设置" : (start.getYear() + " 年 " + start.getMonthValue() + " 月 " + start.getDayOfMonth() + " 日"),
                18, start == null ? Ui.SUB : Ui.TX, true);
        startCard.addView(sv1);
        if (start != null) {
            long days = ChronoUnit.DAYS.between(start, LocalDate.now()) + 1;
            TextView sub = Ui.tv(c, "第 " + days + " 天", 11, Ui.SUB, false);
            sub.setPadding(0, Ui.dp(c, 4), 0, 0);
            startCard.addView(sub);
        }
        TextView pickStart = Ui.ghost(c, start == null ? "选一个日期" : "改一下");
        LinearLayout.LayoutParams psp = new LinearLayout.LayoutParams(-2, -2);
        psp.setMargins(0, Ui.dp(c, 10), 0, 0);
        pickStart.setLayoutParams(psp);
        pickStart.setOnClickListener(v -> pickDate(c, start == null ? LocalDate.now() : start, d -> {
            try {
                JSONObject o = new JSONObject();
                o.put("start", d.toString());
                a.write("pair", o);
            } catch (Exception ignored) {
            }
        }));
        if (!ro) startCard.addView(pickStart);
        root.addView(startCard);

        // ---------- 纪念日 ----------
        root.addView(section(c, "纪念日"));
        LinearLayout addAnniv = Ui.card(c);
        addAnniv.setLayoutParams(Ui.lp(c, -1, -2, 18, 0, 18, 0));
        final EditText an = Ui.edit(c, "名字，比如「第一次见面」", false);
        addAnniv.addView(an);
        final LocalDate[] picked = {LocalDate.now()};
        final boolean[] yearly = {true};
        LinearLayout ar = Ui.row(c);
        ar.setPadding(0, Ui.dp(c, 10), 0, 0);
        TextView dateBtn = Ui.ghost(c, "今天");
        dateBtn.setOnClickListener(v -> pickDate(c, picked[0], d -> {
            picked[0] = d;
            dateBtn.setText(d.getMonthValue() + " 月 " + d.getDayOfMonth() + " 日");
        }));
        ar.addView(dateBtn);
        TextView yearChip = Ui.chip(c, "每年", Ui.ACC, 0xFF2A0F17);
        LinearLayout.LayoutParams yp = new LinearLayout.LayoutParams(-2, -2);
        yp.setMargins(Ui.dp(c, 8), 0, 0, 0);
        yearChip.setLayoutParams(yp);
        yearChip.setOnClickListener(v -> {
            yearly[0] = !yearly[0];
            yearChip.setBackground(yearly[0] ? Ui.box(c, Ui.ACC, 999) : Ui.stroke(c, Ui.LINE, 999));
            yearChip.setTextColor(yearly[0] ? 0xFF2A0F17 : Ui.SUB);
        });
        ar.addView(yearChip);
        View sp = new View(c);
        sp.setLayoutParams(new LinearLayout.LayoutParams(0, 1, 1f));
        ar.addView(sp);
        TextView addBtn = Ui.chip(c, "加", Ui.ACC2, 0xFF1B1024);
        ar.addView(addBtn);
        addAnniv.addView(ar);
        if (!ro) root.addView(addAnniv);

        if (a.st.annivs.isEmpty()) {
            LinearLayout e = Ui.card(c);
            e.setLayoutParams(Ui.lp(c, -1, -2, 18, 0, 18, 0));
            e.addView(Ui.tv(c, "生日、第一次牵手、第一次吵架和好——都值得记。", 13, Ui.SUB, false));
            root.addView(e);
        }
        for (JSONObject o : a.st.annivs.values()) root.addView(annivCard(c, o));

        addBtn.setOnClickListener(v -> {
            String name = an.getText().toString().trim();
            if (name.length() == 0) {
                a.toast("给它起个名字");
                return;
            }
            try {
                JSONObject o = new JSONObject();
                o.put("id", java.util.UUID.randomUUID().toString().substring(0, 8));
                o.put("title", name);
                o.put("date", picked[0].toString());
                o.put("y", yearly[0]);
                a.write("anniv", o);
                an.setText("");
            } catch (Exception ignored) {
            }
        });

        // ---------- 想做的事 ----------
        root.addView(section(c, "想一起做的"));
        LinearLayout addWish = Ui.card(c);
        addWish.setLayoutParams(Ui.lp(c, -1, -2, 18, 0, 18, 0));
        LinearLayout wr = Ui.row(c);
        final EditText wi = Ui.edit(c, "写一件小事，比如「一起看海」", false);
        wi.setLayoutParams(new LinearLayout.LayoutParams(0, -2, 1f));
        wr.addView(wi);
        TextView wadd = Ui.chip(c, "加", Ui.ACC, 0xFF2A0F17);
        LinearLayout.LayoutParams wp = new LinearLayout.LayoutParams(-2, -2);
        wp.setMargins(Ui.dp(c, 10), 0, 0, 0);
        wadd.setLayoutParams(wp);
        wr.addView(wadd);
        addWish.addView(wr);
        if (!ro) root.addView(addWish);

        wadd.setOnClickListener(v -> {
            String t = wi.getText().toString().trim();
            if (t.length() == 0) {
                a.toast("写点什么");
                return;
            }
            try {
                JSONObject o = new JSONObject();
                o.put("id", java.util.UUID.randomUUID().toString().substring(0, 8));
                o.put("title", t);
                o.put("done", false);
                a.write("wish", o);
                wi.setText("");
            } catch (Exception ignored) {
            }
        });

        if (a.st.wishes.isEmpty()) {
            LinearLayout e = Ui.card(c);
            e.setLayoutParams(Ui.lp(c, -1, -2, 18, 0, 18, 0));
            e.addView(Ui.tv(c, "空的。想到什么就先写下来，不用等有空。", 13, Ui.SUB, false));
            root.addView(e);
        }
        for (JSONObject o : a.st.wishes.values()) root.addView(wishRow(c, o));

        return sv;
    }

    private TextView section(Context c, String s) {
        TextView t = Ui.tv(c, s, 12, Ui.SUB, true);
        t.setLetterSpacing(0.12f);
        t.setPadding(Ui.dp(c, 20), Ui.dp(c, 18), Ui.dp(c, 20), Ui.dp(c, 8));
        return t;
    }

    private LinearLayout annivCard(Context c, JSONObject o) {
        LinearLayout card = Ui.card(c);
        card.setLayoutParams(Ui.lp(c, -1, -2, 18, 0, 18, 10));
        LinearLayout r = Ui.row(c);
        TextView t = Ui.tv(c, o.optString("title", ""), 15, Ui.TX, true);
        t.setLayoutParams(new LinearLayout.LayoutParams(0, -2, 1f));
        r.addView(t);
        LocalDate next = State.nextOccurrence(o);
        long left = next == null ? 0 : ChronoUnit.DAYS.between(LocalDate.now(), next);
        r.addView(Ui.tv(c, left == 0 ? "就是今天" : ("还有 " + left + " 天"), 12, Ui.ACC, true));
        card.addView(r);
        TextView sub = Ui.tv(c, Fmt.md(o.optString("date")) + (o.optBoolean("y", true) ? " · 每年" : " · 只此一次"), 11, Ui.SUB, false);
        sub.setPadding(0, Ui.dp(c, 4), 0, 0);
        card.addView(sub);
        if (!ro) {
            card.setOnLongClickListener(v -> {
                confirmDel(c, o.optString("id"), "删掉这个纪念日？");
                return true;
            });
        }
        return card;
    }

    private LinearLayout wishRow(Context c, JSONObject o) {
        final boolean done = o.optBoolean("done", false);
        LinearLayout card = Ui.card(c);
        card.setLayoutParams(Ui.lp(c, -1, -2, 18, 0, 18, 8));
        LinearLayout r = Ui.row(c);
        TextView box = Ui.tv(c, done ? "●" : "○", 18, done ? Ui.OK : Ui.SUB, true);
        r.addView(box);
        TextView t = Ui.tv(c, o.optString("title", ""), 14, done ? 0xFF6B6076 : Ui.TX, false);
        t.setPadding(Ui.dp(c, 12), 0, 0, 0);
        if (done) t.setPaintFlags(t.getPaintFlags() | Paint.STRIKE_THRU_TEXT_FLAG);
        t.setLayoutParams(new LinearLayout.LayoutParams(0, -2, 1f));
        r.addView(t);
        r.addView(Ui.tv(c, a.st.nameOf(o.optString("dev")), 9, 0xFF5B5266, false));
        card.addView(r);

        View.OnClickListener toggle = v -> {
            try {
                JSONObject n = new JSONObject();
                n.put("id", o.optString("id"));
                n.put("title", o.optString("title"));
                n.put("done", !done);
                a.write("wish", n);
            } catch (Exception ignored) {
            }
        };
        if (!ro) {
            card.setOnClickListener(toggle);
            card.setOnLongClickListener(v -> {
                confirmDel(c, o.optString("id"), "从清单里删掉？");
                return true;
            });
        }
        return card;
    }

    private void confirmDel(Context c, String id, String msg) {
        new AlertDialog.Builder(c).setTitle(msg)
                .setPositiveButton("删掉", (d, w) -> {
                    try {
                        JSONObject o = new JSONObject();
                        o.put("id", id);
                        a.write("del", o);
                    } catch (Exception ignored) {
                    }
                })
                .setNegativeButton("算了", null)
                .show();
    }

    interface DateCb {
        void on(LocalDate d);
    }

    private void pickDate(Context c, LocalDate init, DateCb cb) {
        new DatePickerDialog(c, (view, y, m, d) -> cb.on(LocalDate.of(y, m + 1, d)),
                init.getYear(), init.getMonthValue() - 1, init.getDayOfMonth()).show();
    }
}

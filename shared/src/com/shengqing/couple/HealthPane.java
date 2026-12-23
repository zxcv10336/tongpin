package com.shengqing.couple;

import android.content.Context;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import org.json.JSONArray;
import org.json.JSONObject;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.Map;

/** 体检：管理端专属。只看两端已经上报的状态，推谁在线、缺什么、定位跑没跑。 */
public class HealthPane {

    final MainActivity a;

    public HealthPane(MainActivity a) {
        this.a = a;
    }

    public View build() {
        Context c = a;
        ScrollView sv = new ScrollView(c);
        sv.setBackgroundColor(Ui.BG);
        LinearLayout root = Ui.col(c);
        root.setPadding(0, Ui.dp(c, 16), 0, Ui.dp(c, 28));
        sv.addView(root);

        LinearLayout head = Ui.row(c);
        head.setPadding(Ui.dp(c, 20), 0, Ui.dp(c, 20), Ui.dp(c, 4));
        TextView title = Ui.tv(c, "体检", 23, Ui.TX, true);
        title.setLayoutParams(new LinearLayout.LayoutParams(0, -2, 1f));
        head.addView(title);
        head.addView(Ui.tv(c, "只看，不动", 11, Ui.SUB, false));
        root.addView(head);

        TextView sub = Ui.tv(c, "谁在线、缺哪项权限、15 分钟定位有没在跑，都从它们自己上报的状态里算出来。", 12, Ui.SUB, false);
        sub.setPadding(Ui.dp(c, 20), 0, Ui.dp(c, 20), Ui.dp(c, 6));
        root.addView(sub);

        root.addView(risk(c, "m"));
        root.addView(risk(c, "f"));
        root.addView(pair(c));
        root.addView(channel(c));
        return sv;
    }

    // ---------------------------------------------------------------- 单台手机

    private View risk(Context c, String dev) {
        String nm = a.st.nameOf(dev);
        LinearLayout root = Ui.col(c);
        root.addView(section(c, nm + " 的手机"));

        JSONObject s = a.st.stats.get(dev);
        LinearLayout card = Ui.card(c);
        card.setLayoutParams(Ui.lp(c, -1, -2, 18, 0, 18, 0));

        if (s == null) {
            card.addView(Ui.tv(c, "还没收到状态", 15, Ui.TX, true));
            card.addView(Ui.tv(c, nm + " 那边打开一次 App 就会有。状态每 10 分钟、每次后台抓位置都会报一次。", 12, Ui.SUB, false));
            root.addView(card);
            return root;
        }

        long now = System.currentTimeMillis();
        long ts = s.optLong("ts");
        long age = now - ts;
        String state;
        int color;
        if (age < 40 * 60000L) {
            state = "在线";
            color = Ui.OK;
        } else if (age < 3 * 3600000L) {
            state = "迟钝";
            color = 0xFFE0A05A;
        } else {
            state = "失联";
            color = 0xFFE06A7A;
        }

        LinearLayout top = Ui.row(c);
        TextView h = Ui.tv(c, state, 17, color, true);
        h.setLayoutParams(new LinearLayout.LayoutParams(0, -2, 1f));
        top.addView(h);
        top.addView(Ui.tv(c, Fmt.ago(ts) + " " + Fmt.hm(ts), 11, 0xFF6E6478, false));
        card.addView(top);

        TextView p1 = Ui.tv(c, "电量 " + s.optInt("batt", -1) + "%" + (s.optBoolean("chg") ? " 充电中" : "")
                + " · " + s.optString("net", "-") + " · v" + s.optString("v", "-"), 12, Ui.TX, false);
        p1.setPadding(0, Ui.dp(c, 6), 0, 0);
        card.addView(p1);
        TextView p2 = Ui.tv(c, s.optString("model", "-") + " · " + s.optString("os", "-"), 11, 0xFF6E6478, false);
        p2.setPadding(0, Ui.dp(c, 3), 0, 0);
        card.addView(p2);

        // 权限
        card.addView(Ui.line(c));
        LinearLayout chips1 = Ui.row(c);
        chips1.addView(permChip(c, "位置", s.optBoolean("pLoc")));
        chips1.addView(permChip(c, "后台定位", s.optBoolean("pBg")));
        chips1.addView(permChip(c, "短信", s.optBoolean("pSms")));
        card.addView(chips1);
        LinearLayout chips2 = Ui.row(c);
        chips2.setPadding(0, Ui.dp(c, 6), 0, 0);
        chips2.addView(permChip(c, "通知读取", s.optBoolean("pNoti")));
        chips2.addView(permChip(c, "使用情况", s.optBoolean("pUse")));
        card.addView(chips2);

        ArrayList<String> miss = new ArrayList<>();
        if (!s.optBoolean("pBg")) miss.add("后台定位没开「始终允许」——15 分钟自动位置拿不到，只能手点");
        if (!s.optBoolean("pLoc")) miss.add("没有位置权限——完全看不到人在哪");
        if (!s.optBoolean("pSms")) miss.add("没短信权限——看不到发出去的短信");
        if (!s.optBoolean("pNoti")) miss.add("没「通知使用权」——收不到对方收到的通知与验证码");
        if (!s.optBoolean("pUse")) miss.add("没「使用情况访问」——看不到用机时长");
        if (!miss.isEmpty()) {
            TextView mw = Ui.tv(c, "缺 " + miss.size() + " 项：" + miss.get(0), 11, 0xFFE0A05A, false);
            mw.setPadding(0, Ui.dp(c, 8), 0, 0);
            card.addView(mw);
        }

        // 后台定位
        card.addView(Ui.line(c));
        long bgAt = s.optLong("bgAt");
        boolean bgOn = s.optBoolean("bg");
        String bgState;
        int bgColor;
        if (!bgOn) {
            bgState = "后台定时关着";
            bgColor = 0xFF8A8090;
        } else if (bgAt == 0) {
            bgState = "开着但一次没跑成";
            bgColor = 0xFFE06A7A;
        } else if (now - bgAt < 25 * 60000L) {
            bgState = "正常（" + Fmt.ago(bgAt) + "）";
            bgColor = Ui.OK;
        } else if (now - bgAt < 60 * 60000L) {
            bgState = "迟到（" + Fmt.ago(bgAt) + "）";
            bgColor = 0xFFE0A05A;
        } else {
            bgState = "断了（" + Fmt.ago(bgAt) + "）";
            bgColor = 0xFFE06A7A;
        }
        TextView b1 = Ui.tv(c, "15 分钟定位：" + bgState, 13, bgColor, true);
        card.addView(b1);
        TextView b2 = Ui.tv(c, "间隔 " + s.optInt("bgMin", 15) + " 分钟 · 累计抓到 " + s.optInt("bgN", 0) + " 次"
                + (s.optLong("locAt") > 0 ? " · 最近位置 " + Fmt.ago(s.optLong("locAt")) : ""), 11, 0xFF6E6478, false);
        b2.setPadding(0, Ui.dp(c, 4), 0, 0);
        card.addView(b2);
        String why = s.optString("bgWhy", "");
        if (why.length() > 0) {
            TextView b3 = Ui.tv(c, why, 11, 0xFFE0A05A, false);
            b3.setPadding(0, Ui.dp(c, 3), 0, 0);
            card.addView(b3);
        }
        String msg = s.optString("msg", "");
        if (msg.length() > 0) {
            TextView b4 = Ui.tv(c, "同步：" + msg, 11, 0xFF6E6478, false);
            b4.setPadding(0, Ui.dp(c, 3), 0, 0);
            card.addView(b4);
        }

        // 今日位置
        card.addView(Ui.line(c));
        todayLoc(c, card, dev);

        // 今日通知
        todayNoti(c, card, dev);

        // 今日短信
        todaySms(c, card, dev);

        // 今日用机
        todayUse(c, card, dev);

        root.addView(card);
        return root;
    }

    private void todayLoc(Context c, LinearLayout card, String dev) {
        long dayStart = dayStart();
        ArrayList<JSONObject> hist = a.st.locHist.get(dev);
        int n = 0;
        long first = 0, last = 0;
        double lat0 = 0, lng0 = 0;
        long span = 0;
        if (hist != null) {
            for (JSONObject o : hist) {
                long t = o.optLong("ts");
                if (t < dayStart) continue;
                n++;
                if (last == 0) last = t;
                first = t;
                double la = o.optDouble("lat"), ln = o.optDouble("lng");
                if (lat0 == 0 && lng0 == 0) {
                    lat0 = la;
                    lng0 = ln;
                } else {
                    span = Math.max(span, Loc.distance(lat0, lng0, la, ln));
                }
            }
        }
        String txt;
        if (n == 0) {
            txt = "今天还没有位置点";
        } else {
            txt = "今天 " + n + " 个点 · " + Fmt.hm(first) + "–" + Fmt.hm(last)
                    + (span > 0 ? " · 活动范围约 " + Loc.distText(span) : " · 一直在附近");
        }
        TextView t = Ui.tv(c, "位置：" + txt, 12, n == 0 ? Ui.SUB : Ui.TX, false);
        card.addView(t);
    }

    private void todayNoti(Context c, LinearLayout card, String dev) {
        long dayStart = dayStart();
        ArrayList<JSONObject> list = a.st.notis.get(dev);
        int total = 0, codes = 0;
        LinkedHashMap<String, Integer> byApp = new LinkedHashMap<>();
        if (list != null) {
            for (JSONObject o : list) {
                if (o.optLong("ts") < dayStart) continue;
                total++;
                String h = o.optString("h", "");
                String b = o.optString("b", "");
                if (Noti.isCode(h + " " + b)) codes++;
                String app = o.optString("a", "未知");
                Integer old = byApp.get(app);
                byApp.put(app, old == null ? 1 : old + 1);
            }
        }
        TextView t = Ui.tv(c, "通知：今天 " + total + " 条" + (codes > 0 ? "，其中验证码 " + codes + " 条" : ""), 12, Ui.TX, false);
        t.setPadding(0, Ui.dp(c, 4), 0, 0);
        card.addView(t);

        int shown = 0;
        for (Map.Entry<String, Integer> e : topN(byApp, 3)) {
            bar(c, card, e.getKey(), e.getValue() + " 条", e.getValue() / (float) Math.max(1, total), Ui.ACC2);
            shown++;
        }
        if (shown == 0) {
            TextView e0 = Ui.tv(c, "今天还没有通知进来", 11, 0xFF6E6478, false);
            e0.setPadding(0, Ui.dp(c, 3), 0, 0);
            card.addView(e0);
        }
    }

    private void todaySms(Context c, LinearLayout card, String dev) {
        long dayStart = dayStart();
        JSONObject sms = a.st.smses.get(dev);
        JSONArray msgs = sms == null ? null : sms.optJSONArray("msgs");
        int n = 0;
        LinkedHashMap<String, Integer> byPeer = new LinkedHashMap<>();
        if (msgs != null) {
            for (int i = 0; i < msgs.length(); i++) {
                JSONObject m = msgs.optJSONObject(i);
                if (m == null || m.optLong("t") < dayStart) continue;
                n++;
                String peer = m.optString("a", "未知");
                Integer old = byPeer.get(peer);
                byPeer.put(peer, old == null ? 1 : old + 1);
            }
        }
        TextView t = Ui.tv(c, "短信：今天发出 " + n + " 条", 12, Ui.TX, false);
        t.setPadding(0, Ui.dp(c, 4), 0, 0);
        card.addView(t);
        for (Map.Entry<String, Integer> e : topN(byPeer, 2)) {
            TextView one = Ui.tv(c, "　" + e.getKey() + " · " + e.getValue() + " 条", 11, 0xFF6E6478, false);
            one.setPadding(0, Ui.dp(c, 2), 0, 0);
            card.addView(one);
        }
    }

    private void todayUse(Context c, LinearLayout card, String dev) {
        JSONObject use = a.st.uses.get(dev);
        if (use == null) {
            TextView t = Ui.tv(c, "用机：还没有数据", 12, Ui.SUB, false);
            t.setPadding(0, Ui.dp(c, 4), 0, 0);
            card.addView(t);
            return;
        }
        boolean today = State.today().equals(use.optString("day"));
        TextView t = Ui.tv(c, "用机：" + (today ? "今天" : Fmt.md(use.optString("day"))) + " " + Usage.dur(use.optLong("total")), 12, Ui.TX, false);
        t.setPadding(0, Ui.dp(c, 4), 0, 0);
        card.addView(t);

        JSONArray apps = use.optJSONArray("apps");
        if (apps == null) return;
        long max = 1;
        for (int i = 0; i < apps.length(); i++) {
            JSONArray one = apps.optJSONArray(i);
            if (one != null) max = Math.max(max, one.optLong(2));
        }
        int shown = 0;
        for (int i = 0; i < apps.length() && shown < 4; i++) {
            JSONArray one = apps.optJSONArray(i);
            if (one == null) continue;
            bar(c, card, one.optString(1), Usage.dur(one.optLong(2)), one.optLong(2) / (float) max, Ui.ACC);
            shown++;
        }
    }

    // ---------------------------------------------------------------- 两个人之间

    private View pair(Context c) {
        LinearLayout root = Ui.col(c);
        root.addView(section(c, "两个人"));
        LinearLayout card = Ui.card(c);
        card.setLayoutParams(Ui.lp(c, -1, -2, 18, 0, 18, 0));

        JSONObject m = a.st.locs.get("m");
        JSONObject f = a.st.locs.get("f");
        if (m == null || f == null) {
            card.addView(Ui.tv(c, "两边的位置还没都到齐，等它们各报一次就有了。", 12, Ui.SUB, false));
            root.addView(card);
            return root;
        }
        long d = Loc.distance(m.optDouble("lat"), m.optDouble("lng"), f.optDouble("lat"), f.optDouble("lng"));
        boolean together = d < 300;
        TextView h = Ui.tv(c, together ? "在一起 · " + Loc.distText(d) : "相距 " + Loc.distText(d), 18, together ? Ui.OK : Ui.TX, true);
        card.addView(h);
        TextView s = Ui.tv(c, "他 " + Fmt.ago(m.optLong("ts")) + " 报的 · 她 " + Fmt.ago(f.optLong("ts")) + " 报的"
                + (together ? "" : "（直线距离，不是路程）"), 11, 0xFF6E6478, false);
        s.setPadding(0, Ui.dp(c, 5), 0, 0);
        card.addView(s);
        root.addView(card);
        return root;
    }

    // ---------------------------------------------------------------- 数据通道

    private View channel(Context c) {
        LinearLayout root = Ui.col(c);
        root.addView(section(c, "数据通道"));
        LinearLayout card = Ui.card(c);
        card.setLayoutParams(Ui.lp(c, -1, -2, 18, 0, 18, 0));

        int total = a.store.all().size();
        int pend = a.store.pending().size();
        card.addView(kv(c, "本地事件", total + " 条"));
        card.addView(kv(c, "待上传", pend == 0 ? "没有积压" : pend + " 条（下次同步会补推）"));
        card.addView(kv(c, "服务器", a.backendDesc()));
        card.addView(kv(c, "最近同步", a.sp.getString("lastMsg", "还没同步过")));
        card.addView(kv(c, "类型", a.sp.getInt("be", Net.BE_WORKER) == Net.BE_SUPABASE ? "Supabase"
                : a.sp.getInt("be", Net.BE_WORKER) == Net.BE_OFF ? "仅本机" : "Worker/自建"));
        root.addView(card);
        return root;
    }

    // ---------------------------------------------------------------- 小零件

    private long dayStart() {
        return LocalDate.now().atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli();
    }

    private ArrayList<Map.Entry<String, Integer>> topN(LinkedHashMap<String, Integer> m, int n) {
        ArrayList<Map.Entry<String, Integer>> list = new ArrayList<>(m.entrySet());
        list.sort((x, y) -> y.getValue() - x.getValue());
        if (list.size() > n) return new ArrayList<>(list.subList(0, n));
        return list;
    }

    private View bar(Context c, LinearLayout card, String label, String val, float frac, int color) {
        LinearLayout box = Ui.col(c);
        box.setPadding(0, Ui.dp(c, 5), 0, 0);

        LinearLayout r = Ui.row(c);
        TextView l = Ui.tv(c, label, 12, Ui.TX, false);
        l.setLayoutParams(new LinearLayout.LayoutParams(0, -2, 1f));
        r.addView(l);
        r.addView(Ui.tv(c, val, 11, 0xFF6E6478, false));
        box.addView(r);

        LinearLayout track = Ui.row(c);
        track.setBackground(Ui.box(c, Ui.CARD2, 999));
        track.setLayoutParams(Ui.lp(c, -1, 4, 0, 4, 0, 0));
        View fill = new View(c);
        fill.setBackground(Ui.box(c, color, 999));
        float f = Math.max(0.03f, Math.min(1f, frac));
        LinearLayout.LayoutParams fp = new LinearLayout.LayoutParams(0, -1, f);
        track.addView(fill, fp);
        View rest = new View(c);
        track.addView(rest, new LinearLayout.LayoutParams(0, -1, 1f - f));
        box.addView(track);
        card.addView(box);
        return box;
    }

    private TextView permChip(Context c, String name, boolean ok) {
        TextView t = Ui.tv(c, (ok ? "✓ " : "✕ ") + name, 11, ok ? Ui.OK : 0xFFE06A7A, false);
        t.setPadding(Ui.dp(c, 8), Ui.dp(c, 4), Ui.dp(c, 8), Ui.dp(c, 4));
        t.setBackground(Ui.box(c, ok ? 0xFF1E2E27 : 0xFF2A1C22, 999));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, -2);
        lp.rightMargin = Ui.dp(c, 6);
        t.setLayoutParams(lp);
        return t;
    }

    private View kv(Context c, String k, String v) {
        LinearLayout r = Ui.row(c);
        r.setPadding(0, Ui.dp(c, 4), 0, Ui.dp(c, 4));
        TextView kk = Ui.tv(c, k, 12, Ui.SUB, false);
        kk.setLayoutParams(new LinearLayout.LayoutParams(0, -2, 1f));
        r.addView(kk);
        r.addView(Ui.tv(c, v, 12, Ui.TX, true));
        return r;
    }

    private TextView section(Context c, String s) {
        TextView t = Ui.tv(c, s, 12, Ui.SUB, true);
        t.setLetterSpacing(0.12f);
        t.setPadding(Ui.dp(c, 20), Ui.dp(c, 18), Ui.dp(c, 20), Ui.dp(c, 8));
        return t;
    }
}

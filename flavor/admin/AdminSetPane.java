package com.shengqing.couple;

import android.content.Context;
import android.view.View;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import org.json.JSONObject;

/** 管理端设置：填服务器、看统计。 */
public class AdminSetPane {

    final MainActivity a;

    public AdminSetPane(MainActivity a) {
        this.a = a;
    }

    public View build() {
        Context c = a;
        ScrollView sv = new ScrollView(c);
        sv.setBackgroundColor(Ui.BG);
        LinearLayout root = Ui.col(c);
        root.setPadding(0, Ui.dp(c, 16), 0, Ui.dp(c, 30));
        sv.addView(root);

        LinearLayout head = Ui.row(c);
        head.setPadding(Ui.dp(c, 20), 0, Ui.dp(c, 20), Ui.dp(c, 4));
        TextView title = Ui.tv(c, "设置", 23, Ui.TX, true);
        title.setLayoutParams(new LinearLayout.LayoutParams(0, -2, 1f));
        head.addView(title);
        head.addView(Ui.tv(c, "管理端 · 只读", 11, Ui.SUB, false));
        root.addView(head);

        // 内置服务器
        root.addView(section(c, "内置服务器（这台手机就是服务器）"));
        LinearLayout mine = Ui.card(c);
        mine.setLayoutParams(Ui.lp(c, -1, -2, 18, 0, 18, 0));
        boolean serve = a.sp.getBoolean("serve", false);
        mine.addView(Ui.tv(c, "不用买、不用注册。开着它，两台手机连同一个 Wi-Fi 就能直接互看；换了网络地址会自动变。", 12, Ui.SUB, false));

        LinearLayout srow = Ui.row(c);
        srow.setPadding(0, Ui.dp(c, 10), 0, 0);
        TextView st = Ui.tv(c, serve
                ? (MiniServer.running() ? "● 运行中　端口 " + MiniServer.port() + "　已处理 " + MiniServer.hits() + " 次" : "● 开关开着，等应用走完启动")
                : "○ 已关闭", 12, serve && MiniServer.running() ? Ui.OK : Ui.SUB, true);
        st.setLayoutParams(new LinearLayout.LayoutParams(0, -2, 1f));
        srow.addView(st);
        TextView tg = Ui.chip(c, serve ? "关掉" : "开起来", serve ? Ui.CARD2 : Ui.ACC, serve ? Ui.SUB : 0xFF2A0F17);
        tg.setOnClickListener(v -> {
            boolean now = a.sp.getBoolean("serve", false);
            a.sp.edit().putBoolean("serve", !now).apply();
            if (now) MiniServer.stop();
            else MiniServer.start(a);
            a.render();
        });
        srow.addView(tg);
        mine.addView(srow);

        String lanIp = Lan.ip();
        TextView addr = Ui.tv(c, lanIp == null
                ? "现在没有局域网地址（在用移动数据）——内置服务器只能在同一个 Wi-Fi 下用"
                : "地址　http://" + lanIp + ":" + MiniServer.port(), 12, lanIp == null ? 0xFFE0A05A : Ui.TX, true);
        addr.setPadding(0, Ui.dp(c, 8), 0, 0);
        mine.addView(addr);

        if (lanIp != null) {
            LinearLayout arow = Ui.row(c);
            arow.setPadding(0, Ui.dp(c, 10), 0, 0);
            TextView cp = Ui.ghost(c, "复制地址");
            cp.setOnClickListener(v -> {
                try {
                    android.content.ClipboardManager cm = (android.content.ClipboardManager) a.getSystemService(android.content.Context.CLIPBOARD_SERVICE);
                    cm.setPrimaryClip(android.content.ClipData.newPlainText("tongpin", "http://" + lanIp + ":" + MiniServer.port()));
                    a.toast("地址已复制");
                } catch (Throwable t) {
                    a.toast("复制失败，手动记一下");
                }
            });
            arow.addView(cp);
            TextView tp = Ui.ghost(c, "测一下");
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, -2);
            lp.leftMargin = Ui.dp(c, 8);
            tp.setLayoutParams(lp);
            tp.setOnClickListener(v -> a.pingTest(MiniServer.localUrl()));
            arow.addView(tp);
            mine.addView(arow);

            TextView tip = Ui.tv(c, "两台手机装好后什么都不用填：它们会自己来读这个地址。管理端别把应用从后台划掉，划掉服务就停了。", 11, 0xFF6E6478, false);
            tip.setPadding(0, Ui.dp(c, 10), 0, 0);
            mine.addView(tip);
        }
        root.addView(mine);

        // 服务器
        root.addView(section(c, "外部服务器（异地时用）"));
        LinearLayout card = Ui.card(c);
        card.setLayoutParams(Ui.lp(c, -1, -2, 18, 0, 18, 0));
        card.addView(Ui.tv(c, "在这里填一次，两台手机装上就自动连上，不用再输任何东西。", 12, Ui.SUB, false));

        int be = a.sp.getInt("be", Net.BE_WORKER);
        LinearLayout chips = Ui.row(c);
        chips.setPadding(0, Ui.dp(c, 10), 0, 0);
        String[] names = {"仅本机", "Worker", "Supabase"};
        for (int i = 0; i < 3; i++) {
            final int v = i;
            TextView chip = Ui.chip(c, names[i], be == i ? Ui.ACC : Ui.CARD2, be == i ? 0xFF2A0F17 : Ui.SUB);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, -2);
            lp.setMargins(0, 0, Ui.dp(c, 8), 0);
            chip.setLayoutParams(lp);
            chip.setOnClickListener(x -> {
                a.sp.edit().putInt("be", v).apply();
                a.render();
            });
            chips.addView(chip);
        }
        card.addView(chips);

        final EditText url = Ui.edit(c, be == Net.BE_SUPABASE ? "https://xxx.supabase.co" : "https://xxx.workers.dev", false);
        url.setText(a.sp.getString("url", ""));
        url.setLayoutParams(Ui.lp(c, -1, -2, 0, 10, 0, 0));
        card.addView(url);

        final EditText key = Ui.edit(c, be == Net.BE_SUPABASE ? "Supabase anon key" : "可选：访问口令", false);
        key.setText(a.sp.getString("key", ""));
        key.setLayoutParams(Ui.lp(c, -1, -2, 0, 8, 0, 0));
        card.addView(key);

        LinearLayout sr = Ui.row(c);
        sr.setPadding(0, Ui.dp(c, 10), 0, 0);
        TextView save = Ui.chip(c, "保存并同步", Ui.ACC, 0xFF2A0F17);
        sr.addView(save);
        card.addView(sr);

        TextView status = Ui.tv(c, "当前：" + a.backendDesc() + "　" + a.sp.getString("lastMsg", ""), 11, Ui.SUB, false);
        status.setPadding(0, Ui.dp(c, 10), 0, 0);
        card.addView(status);
        root.addView(card);

        save.setOnClickListener(v -> {
            a.sp.edit().putString("url", url.getText().toString().trim())
                    .putString("key", key.getText().toString().trim()).apply();
            a.syncNow(true);
            a.render();
        });

        // 统计
        root.addView(section(c, "概况"));
        LinearLayout stat = Ui.card(c);
        stat.setLayoutParams(Ui.lp(c, -1, -2, 18, 0, 18, 0));
        int notes = a.st.notes.size();
        int photos = 0;
        for (Store.Ev e : a.st.notes) {
            if (e.d != null && e.d.contains("\"img\"")) photos++;
        }
        stat.addView(kv(c, "两个人的名字", a.st.nameOf("m") + " · " + a.st.nameOf("f")));
        stat.addView(kv(c, "开始的日子", a.st.start.length() > 0 ? a.st.start : "还没设置"));
        stat.addView(kv(c, "时光条数", notes + " 条（含 " + photos + " 张照片）"));
        stat.addView(kv(c, "清单", a.st.wishes.size() + " 件事 · " + a.st.annivs.size() + " 个纪念日"));
        stat.addView(kv(c, "今天的情绪", mood("m") + " / " + mood("f")));
        root.addView(stat);

        // 关于
        root.addView(section(c, "关于"));
        LinearLayout about = Ui.card(c);
        about.setLayoutParams(Ui.lp(c, -1, -2, 18, 0, 18, 0));
        about.addView(Ui.tv(c, "同频管理 v" + MainActivity.VERSION, 14, Ui.TX, true));
        about.addView(Ui.tv(c, "读取两台手机写下的内容，只读不改。数据同样是端到端加密的，管理端用同一把内置钥匙解密。", 12, Ui.SUB, false));
        root.addView(about);

        return sv;
    }

    private String mood(String role) {
        State.Person p = a.st.people.get(role);
        if (p == null || p.mood < 0 || p.mood >= State.MOOD_L.length) return "未记录";
        return State.MOOD_E[p.mood] + " " + State.MOOD_L[p.mood] + (p.moodTxt.length() > 0 ? "（" + p.moodTxt + "）" : "");
    }

    private View kv(Context c, String k, String v) {
        LinearLayout r = Ui.row(c);
        r.setPadding(0, Ui.dp(c, 5), 0, Ui.dp(c, 5));
        TextView kk = Ui.tv(c, k, 12, Ui.SUB, false);
        kk.setLayoutParams(new LinearLayout.LayoutParams(0, -2, 1f));
        r.addView(kk);
        TextView vv = Ui.tv(c, v, 12, Ui.TX, true);
        r.addView(vv);
        return r;
    }

    private TextView section(Context c, String s) {
        TextView t = Ui.tv(c, s, 12, Ui.SUB, true);
        t.setLetterSpacing(0.12f);
        t.setPadding(Ui.dp(c, 20), Ui.dp(c, 18), Ui.dp(c, 20), Ui.dp(c, 8));
        return t;
    }
}

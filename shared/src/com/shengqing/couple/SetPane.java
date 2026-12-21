package com.shengqing.couple;

import android.app.AlertDialog;
import android.content.Context;
import android.view.View;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/** 两端共用的设置页：没有配对码、没有隐藏开关，因为本来就没图标。 */
public class SetPane {

    final MainActivity a;

    public SetPane(MainActivity a) {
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
        head.addView(Ui.tv(c, "我 · " + Cfg.LABEL, 11, Ui.SUB, false));
        root.addView(head);

        // 我
        root.addView(section(c, "我"));
        LinearLayout meCard = Ui.card(c);
        meCard.setLayoutParams(Ui.lp(c, -1, -2, 18, 0, 18, 0));
        final EditText name = Ui.edit(c, "昵称，TA 那边会显示这个", false);
        name.setText(a.sp.getString("name", ""));
        meCard.addView(name);
        LinearLayout nameRow = Ui.row(c);
        nameRow.setPadding(0, Ui.dp(c, 10), 0, 0);
        TextView saveName = Ui.chip(c, "保存昵称", Ui.ACC, 0xFF2A0F17);
        nameRow.addView(saveName);
        View f1 = new View(c);
        f1.setLayoutParams(new LinearLayout.LayoutParams(0, 1, 1f));
        nameRow.addView(f1);
        meCard.addView(nameRow);
        root.addView(meCard);
        saveName.setOnClickListener(v -> {
            String n = name.getText().toString().trim();
            if (n.length() == 0) {
                a.toast("写个名字");
                return;
            }
            a.setName(n);
            a.toast("已保存");
        });

        // 服务器
        root.addView(section(c, "服务器"));
        LinearLayout syncCard = Ui.card(c);
        syncCard.setLayoutParams(Ui.lp(c, -1, -2, 18, 0, 18, 0));
        syncCard.addView(Ui.tv(c, "两端不用配对，填同一个服务器就在一起了。管理端填过一次，这里会自动继承。", 12, Ui.SUB, false));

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
                a.syncMsg = a.backendDesc();
                a.render();
            });
            chips.addView(chip);
        }
        syncCard.addView(chips);

        final EditText url = Ui.edit(c, be == Net.BE_SUPABASE ? "https://xxx.supabase.co" : "https://xxx.workers.dev", false);
        url.setText(a.sp.getString("url", ""));
        url.setLayoutParams(Ui.lp(c, -1, -2, 0, 10, 0, 0));
        syncCard.addView(url);

        final EditText key = Ui.edit(c, be == Net.BE_SUPABASE ? "Supabase anon key" : "可选：访问口令", false);
        key.setText(a.sp.getString("key", ""));
        key.setLayoutParams(Ui.lp(c, -1, -2, 0, 8, 0, 0));
        syncCard.addView(key);

        LinearLayout sr = Ui.row(c);
        sr.setPadding(0, Ui.dp(c, 10), 0, 0);
        TextView save = Ui.chip(c, "保存", Ui.CARD2, Ui.TX);
        TextView now = Ui.chip(c, "立即同步", Ui.ACC, 0xFF2A0F17);
        LinearLayout.LayoutParams gp = new LinearLayout.LayoutParams(-2, -2);
        gp.setMargins(0, 0, Ui.dp(c, 8), 0);
        save.setLayoutParams(gp);
        sr.addView(save);
        sr.addView(now);
        syncCard.addView(sr);

        TextView status = Ui.tv(c, "当前：" + a.backendDesc() + "　" + a.sp.getString("lastMsg", ""), 11, Ui.SUB, false);
        status.setPadding(0, Ui.dp(c, 10), 0, 0);
        syncCard.addView(status);
        root.addView(syncCard);

        save.setOnClickListener(v -> {
            a.sp.edit().putString("url", url.getText().toString().trim())
                    .putString("key", key.getText().toString().trim()).apply();
            a.toast("已保存");
            a.render();
        });
        now.setOnClickListener(v -> {
            a.sp.edit().putString("url", url.getText().toString().trim())
                    .putString("key", key.getText().toString().trim()).apply();
            a.syncNow(true);
        });

        // 自检
        root.addView(section(c, "自检"));
        LinearLayout diag = Ui.card(c);
        diag.setLayoutParams(Ui.lp(c, -1, -2, 18, 0, 18, 0));
        diag.addView(Ui.tv(c, "装到手机上，先在这儿确认四件事都通了。", 12, Ui.SUB, false));

        final boolean uOK = Usage.allowed(a);
        final boolean sOK = Sms.allowed(a);
        final boolean nOK = Noti.enabled(a);
        final boolean needURL = a.sp.getString("url", "").length() == 0;

        diag.addView(diagRow(c, "使用情况访问", uOK ? "已开" : "没开", uOK, v -> {
            if (uOK) a.toast("已经开了");
            else a.promptUsage();
        }));
        diag.addView(diagRow(c, "短信读取权限", sOK ? "已授权" : "没授权", sOK, v -> {
            if (sOK) a.toast("已经授权");
            else a.requestPermissions(new String[]{"android.permission.READ_SMS"}, 20);
        }));
        diag.addView(diagRow(c, "通知使用权", nOK ? "已开" : "没开", nOK, v -> {
            if (nOK) a.toast("已经开了");
            else a.promptNoti();
        }));
        diag.addView(diagRow(c, "服务器", needURL ? "没填" : a.backendDesc(), !needURL, v -> a.pingTest()));

        String last = a.sp.getString("lastNotiRaw", "还没收到过通知（发一条微信试试）");
        TextView lr = Ui.tv(c, "最近一条通知：" + last, 11, Ui.SUB, false);
        lr.setPadding(0, Ui.dp(c, 10), 0, 0);
        diag.addView(lr);

        TextView cnt = Ui.tv(c, "本机 " + a.store.count() + " 条事件，待上传 " + a.store.pendingCount() + " 条", 11, Ui.SUB, false);
        cnt.setPadding(0, Ui.dp(c, 10), 0, 0);
        diag.addView(cnt);
        root.addView(diag);

        // 入口说明
        root.addView(section(c, "怎么进来"));
        LinearLayout entryCard = Ui.card(c);
        entryCard.setLayoutParams(Ui.lp(c, -1, -2, 18, 0, 18, 0));
        entryCard.addView(Ui.tv(c, "这个软件没有桌面图标，故意不让人看见。", 13, Ui.TX, true));
        entryCard.addView(Ui.tv(c, "① 下拉通知栏两次 → 点右上角编辑 → 在可用开关里找「" + Cfg.LABEL + "」，拖到上面\n② 长按桌面空白处 → 小组件 → 找「" + Cfg.LABEL + "」，拖一个 1×1 的小心心出来\n两个都加一遍最稳妥，换手机也能找回来。", 12, Ui.SUB, false));
        root.addView(entryCard);

        // 数据
        root.addView(section(c, "数据"));
        LinearLayout dataCard = Ui.card(c);
        dataCard.setLayoutParams(Ui.lp(c, -1, -2, 18, 0, 18, 0));
        dataCard.addView(Ui.tv(c, "本机 " + a.store.count() + " 条记录", 11, Ui.SUB, false));
        LinearLayout dr = Ui.row(c);
        dr.setPadding(0, Ui.dp(c, 10), 0, 0);
        TextView exp = Ui.ghost(c, "导出备份");
        TextView imp = Ui.ghost(c, "导入备份");
        TextView clr = Ui.ghost(c, "清空本机");
        LinearLayout.LayoutParams gp2 = new LinearLayout.LayoutParams(-2, -2);
        gp2.setMargins(0, 0, Ui.dp(c, 8), 0);
        exp.setLayoutParams(gp2);
        imp.setLayoutParams(gp2);
        dr.addView(exp);
        dr.addView(imp);
        dr.addView(clr);
        dataCard.addView(dr);
        root.addView(dataCard);

        exp.setOnClickListener(v -> a.exportFile());
        imp.setOnClickListener(v -> a.importFile());
        clr.setOnClickListener(v -> new AlertDialog.Builder(c).setTitle("清空本机记录？")
                .setMessage("只清这台手机，云端和 TA 那边的记录不动。")
                .setPositiveButton("清空", (d, w) -> {
                    a.store.wipe();
                    a.imgCache.evictAll();
                    a.load();
                })
                .setNegativeButton("取消", null).show());

        // 关于
        root.addView(section(c, "关于"));
        LinearLayout about = Ui.card(c);
        about.setLayoutParams(Ui.lp(c, -1, -2, 18, 0, 18, 0));
        about.addView(Ui.tv(c, "同频 · " + Cfg.LABEL + " v" + MainActivity.VERSION, 14, Ui.TX, true));
        about.addView(Ui.tv(c, "两个人专用的私密空间。内容在本机用 AES-256-GCM 加密后才上传，服务器只看到密文和一个固定房间号。没有账号、没有统计、没有广告。", 12, Ui.SUB, false));
        root.addView(about);

        return sv;
    }

    private View diagRow(Context c, String name, String value, boolean ok, View.OnClickListener click) {
        LinearLayout row = Ui.row(c);
        row.setPadding(0, Ui.dp(c, 9), 0, Ui.dp(c, 9));
        TextView n = Ui.tv(c, name, 13, Ui.TX, false);
        n.setLayoutParams(new LinearLayout.LayoutParams(0, -2, 1f));
        row.addView(n);
        row.addView(Ui.chip(c, value, ok ? 0xFF2C4A3C : Ui.CARD2, ok ? Ui.OK : Ui.SUB));
        row.setOnClickListener(click);
        return row;
    }

    private TextView section(Context c, String s) {
        TextView t = Ui.tv(c, s, 12, Ui.SUB, true);
        t.setLetterSpacing(0.12f);
        t.setPadding(Ui.dp(c, 20), Ui.dp(c, 18), Ui.dp(c, 20), Ui.dp(c, 8));
        return t;
    }
}

package com.shengqing.couple;

import android.app.AlertDialog;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

/** 管理端：带桌面图标，只读汇总两边的数据。 */
public class AdminActivity extends MainActivity {

    @Override
    protected String[] glyphs() {
        return new String[]{"◍", "✦", "☾", "◎", "◈", "⚙"};
    }

    @Override
    protected String[] tabNames() {
        return new String[]{"概览", "时光", "清单", "痕迹", "体检", "设置"};
    }

    @Override
    public boolean readOnlyMode() {
        return true;
    }

    @Override
    protected View buildPane(int t) {
        if (t == 0) return new HomePane(this, true).build();
        if (t == 1) return new FeedPane(this, true).build();
        if (t == 2) return new PlanPane(this, true).build();
        if (t == 3) return new TracePane(this).build();
        if (t == 4) return new HealthPane(this).build();
        return new AdminSetPane(this).build();
    }

    @Override
    protected void onboard() {
        LinearLayout box = Ui.col(this);
        int p = Ui.dp(this, 22);
        box.setPadding(p, p, p, p);
        box.setBackground(Ui.box(this, Ui.CARD, 22));
        box.addView(Ui.label(this, "管理端"));
        TextView t1 = Ui.tv(this, "看两个人写了什么", 19, Ui.TX, true);
        t1.setLayoutParams(Ui.lp(this, -1, -2, 0, 6, 0, 10));
        box.addView(t1);
        String[] tips = {
                "① 这里只读：你能看到两边的全部内容，但不会打扰他们",
                "② 先在「设置」里填一次服务器地址，两台手机装上就自动继承了",
                "③ 概览看今天的心情和天数，时光看流水和照片，清单看待办和纪念日",
                "④ 痕迹里能看两个人各自的用机时长和已发短信——前提是他们在自己手机上打开了共享"
        };
        for (String s : tips) {
            TextView t = Ui.tv(this, s, 13, Ui.SUB, false);
            t.setPadding(0, Ui.dp(this, 6), 0, Ui.dp(this, 6));
            box.addView(t);
        }
        TextView go = Ui.btnPrimary(this, "开始");
        go.setLayoutParams(Ui.lp(this, -1, -2, 0, 16, 0, 0));
        box.addView(go);
        AlertDialog d = new AlertDialog.Builder(this).setView(box).create();
        d.setCanceledOnTouchOutside(false);
        d.setOnDismissListener(x -> sp.edit().putBoolean("onboard", true).apply());
        go.setOnClickListener(v -> d.dismiss());
        d.show();
    }
}

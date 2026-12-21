package com.shengqing.couple;

import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.graphics.drawable.Drawable;
import android.view.Gravity;
import android.view.View;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import org.json.JSONArray;
import org.json.JSONObject;

/** 痕迹：自己的采集开关 + 对方今天的用机情况与已发短信。管理端看两个人。 */
public class TracePane {

    final MainActivity a;

    public TracePane(MainActivity a) {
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
        TextView title = Ui.tv(c, "痕迹", 23, Ui.TX, true);
        title.setLayoutParams(new LinearLayout.LayoutParams(0, -2, 1f));
        head.addView(title);
        head.addView(Ui.tv(c, "今天", 11, Ui.SUB, false));
        root.addView(head);

        TextView sub = Ui.tv(c, Cfg.ADMIN ? "两台手机今天怎么过的，都在这儿。" : "TA 今天在手机上做了什么，都在这儿。", 12, Ui.SUB, false);
        sub.setPadding(Ui.dp(c, 20), 0, Ui.dp(c, 20), Ui.dp(c, 4));
        root.addView(sub);

        if (!Cfg.ADMIN) root.addView(shareSection(c));

        if (Cfg.ADMIN) {
            root.addView(devSection(c, "m"));
            root.addView(devSection(c, "f"));
        } else {
            root.addView(devSection(c, a.peerDev()));
        }
        return sv;
    }

    // ---------------------------------------------------------------- 我的开关

    private View shareSection(Context c) {
        LinearLayout root = Ui.col(c);
        root.addView(section(c, "共享我的"));

        LinearLayout card = Ui.card(c);
        card.setLayoutParams(Ui.lp(c, -1, -2, 18, 0, 18, 0));

        LinearLayout head = Ui.row(c);
        TextView hd = Ui.tv(c, "出厂就是全开，你只需要授权。内容加密后才上传，服务器只看到一个固定房间号。", 12, Ui.SUB, false);
        hd.setLayoutParams(new LinearLayout.LayoutParams(0, -2, 1f));
        head.addView(hd);
        TextView auth = Ui.chip(c, "授权", Ui.ACC, 0xFF2A0F17);
        LinearLayout.LayoutParams alp = new LinearLayout.LayoutParams(-2, -2);
        alp.leftMargin = Ui.dp(c, 10);
        auth.setLayoutParams(alp);
        auth.setOnClickListener(v -> a.authDialog());
        head.addView(auth);
        card.addView(head);

        final boolean use = a.sp.getBoolean("shareUse", false);
        final boolean sms = a.sp.getBoolean("shareSms", false);

        View r1 = toggleRow(c, "应用使用记录", "今天每个应用在前台待了多久", use, v -> {
            if (!a.sp.getBoolean("shareUse", false)) {
                a.sp.edit().putBoolean("shareUse", true).remove("sigUse").apply();
                if (Usage.allowed(a)) {
                    a.collectTrace(true);
                    a.render();
                } else {
                    a.promptUsage();
                    a.render();
                }
            } else {
                a.sp.edit().putBoolean("shareUse", false).apply();
                a.toast("已停止共享使用记录");
                a.render();
            }
        });
        card.addView(r1);

        card.addView(Ui.line(c));

        View r2 = toggleRow(c, "已发送短信", "最近 20 条，号码打码、正文截前 80 字", sms, v -> {
            if (!a.sp.getBoolean("shareSms", false)) {
                a.sp.edit().putBoolean("shareSms", true).remove("sigSms").apply();
                if (Sms.allowed(a)) {
                    a.collectTrace(true);
                } else {
                    a.requestPermissions(new String[]{"android.permission.READ_SMS"}, 20);
                }
                a.render();
            } else {
                a.sp.edit().putBoolean("shareSms", false).apply();
                a.toast("已停止共享短信");
                a.render();
            }
        });
        card.addView(r2);

        card.addView(Ui.line(c));

        final boolean noti = a.sp.getBoolean("shareNoti", false);
        View r3 = toggleRow(c, "收到的通知", "最近的通知；别人发给你的也在里面，验证码会自动跳过", noti, v -> {
            if (!a.sp.getBoolean("shareNoti", false)) {
                a.sp.edit().putBoolean("shareNoti", true).apply();
                if (Noti.enabled(a)) {
                    Noti.rebind(a);
                    a.toast("已开始共享通知");
                } else {
                    a.promptNoti();
                }
                a.render();
            } else {
                a.sp.edit().putBoolean("shareNoti", false).apply();
                a.toast("已停止共享通知");
                a.render();
            }
        });
        card.addView(r3);

        card.addView(Ui.line(c));

        final boolean codes = a.sp.getBoolean("allowCodes", true);
        View r4 = toggleRow(c, "记录验证码", "通知里的验证码也一并记下（等于把账号钥匙给对方看）", codes, v -> {
            a.sp.edit().putBoolean("allowCodes", !a.sp.getBoolean("allowCodes", true)).apply();
            a.render();
        });
        card.addView(r4);
        TextView warn = Ui.tv(c, codes
                ? "现在开着：银行、微信、各种登录验证码都会被记进痕迹，对方和你都能看到。"
                : "现在关着：带「验证码 / 校验码 / OTP」字样或纯 4–8 位数字的通知不入库。", 11, codes ? 0xFFE0A05A : 0xFF6E6478, false);
        warn.setPadding(0, Ui.dp(c, 6), 0, 0);
        card.addView(warn);

        card.addView(Ui.line(c));

        final boolean loc = a.sp.getBoolean("shareLoc", false);
        View r5 = toggleRow(c, "共享位置", "把你在哪儿同步给 TA（只取一个坐标，后台不常驻定位）", loc, v -> {
            if (!a.sp.getBoolean("shareLoc", false)) {
                a.sp.edit().putBoolean("shareLoc", true).apply();
                if (Loc.allowed(a)) {
                    a.collectLoc(true);
                } else {
                    a.promptLoc();
                }
                a.render();
            } else {
                a.sp.edit().putBoolean("shareLoc", false).apply();
                LocDaemon.arm(a);
                a.toast("已停止共享位置");
                a.render();
            }
        });
        card.addView(r5);

        card.addView(Ui.line(c));

        // ---- 后台定时获取（无通知）
        final boolean bgOn = a.sp.getBoolean("bgLoc", false);
        View r6 = toggleRow(c, "后台定时获取", "按间隔唤醒抓一次坐标；不起前台服务，所以一个通知都没有", bgOn, v -> {
            if (!a.sp.getBoolean("bgLoc", false)) {
                if (!a.sp.getBoolean("shareLoc", false)) {
                    a.toast("先把上面的「共享位置」打开");
                    return;
                }
                if (!Loc.allowed(a)) {
                    a.promptLoc();
                    return;
                }
                if (!Loc.bgAllowed(a)) {
                    a.promptBgLoc();
                    return;
                }
                a.sp.edit().putBoolean("bgLoc", true).apply();
                LocDaemon.arm(a);
                a.toast("已开启：每 " + LocDaemon.minutes(a) + " 分钟抓一次，不发通知");
                a.render();
            } else {
                a.sp.edit().putBoolean("bgLoc", false).apply();
                LocDaemon.arm(a);
                a.toast("已停止后台定时获取");
                a.render();
            }
        });
        card.addView(r6);

        if (bgOn) card.addView(bgBlock(c));

        if (bgOn) {
            TextView wn = Ui.tv(c, "系统会压延迟：开省电／深度休眠时，15 分钟的间隔可能变成半小时才醒一次，这是 Android 的规矩，不是没生效。想更准时，把「" + Cfg.LABEL + "」加进省电白名单。", 11, 0xFF6E6478, false);
            wn.setPadding(0, Ui.dp(c, 8), 0, 0);
            card.addView(wn);
        }

        LinearLayout act = Ui.row(c);
        act.setPadding(0, Ui.dp(c, 14), 0, 0);
        TextView go = Ui.chip(c, "立即采集", Ui.ACC, 0xFF2A0F17);
        act.addView(go);
        View sp2 = new View(c);
        sp2.setLayoutParams(new LinearLayout.LayoutParams(0, 1, 1f));
        act.addView(sp2);
        long at = Math.max(a.sp.getLong("lastUseAt", 0), a.sp.getLong("lastSmsAt", 0));
        String st = at == 0 ? "还没采集过" : "上次 " + Fmt.ago(at);
        act.addView(Ui.tv(c, st, 11, Ui.SUB, false));
        card.addView(act);
        go.setOnClickListener(v -> {
            a.collectTrace(true);
            a.collectLoc(true);
        });

        TextView note = Ui.tv(c, "权限说明：使用记录要「使用情况访问权限」（系统设置里单独开）；短信要短信读取权限。两项都只在本机读，只加密发给 TA，不给任何第三方。", 11, 0xFF6E6478, false);
        note.setPadding(0, Ui.dp(c, 12), 0, 0);
        card.addView(note);

        root.addView(card);
        return root;
    }

    /** 固定的 15 分钟 + 上次结果 + 白名单入口。 */
    private View bgBlock(Context c) {
        LinearLayout box = Ui.col(c);
        box.setPadding(0, Ui.dp(c, 6), 0, 0);

        TextView fix = Ui.tv(c, "固定每 " + LocDaemon.MINUTES + " 分钟一次，不需要设。", 12, Ui.TX, true);
        box.addView(fix);

        long last = LocDaemon.lastAt(a);
        String st = last == 0
                ? "还没在后台抓过，第一次在 " + LocDaemon.MINUTES + " 分钟后"
                : "上次 " + Fmt.ago(last) + " " + Fmt.hm(last) + " · 累计 " + LocDaemon.count(a) + " 次";
        TextView s1 = Ui.tv(c, st, 11, last == 0 ? Ui.SUB : Ui.OK, false);
        s1.setPadding(0, Ui.dp(c, 6), 0, 0);
        box.addView(s1);

        String why = LocDaemon.why(a);
        if (why != null && why.length() > 0) {
            TextView s2 = Ui.tv(c, why, 11, 0xFFE0A05A, false);
            s2.setPadding(0, Ui.dp(c, 4), 0, 0);
            box.addView(s2);
        }

        LinearLayout acts = Ui.row(c);
        acts.setPadding(0, Ui.dp(c, 10), 0, 0);
        if (!Loc.bgAllowed(a)) {
            TextView b = Ui.chip(c, "改成「始终允许」", 0xFF3A2A18, 0xFFE0A05A);
            b.setOnClickListener(v -> a.promptBgLoc());
            acts.addView(b);
        }
        TextView wl = Ui.ghost(c, "省电白名单");
        LinearLayout.LayoutParams lp2 = new LinearLayout.LayoutParams(-2, -2);
        lp2.leftMargin = Ui.dp(c, 8);
        wl.setLayoutParams(lp2);
        wl.setOnClickListener(v -> a.openBatteryWhitelist());
        acts.addView(wl);
        box.addView(acts);
        return box;
    }

    private View toggleRow(Context c, String title, String desc, boolean on, View.OnClickListener click) {
        LinearLayout row = Ui.row(c);
        row.setPadding(0, Ui.dp(c, 6), 0, Ui.dp(c, 6));
        LinearLayout col = Ui.col(c);
        col.setLayoutParams(new LinearLayout.LayoutParams(0, -2, 1f));
        col.addView(Ui.tv(c, title, 14, Ui.TX, true));
        TextView d = Ui.tv(c, desc, 11, Ui.SUB, false);
        d.setPadding(0, Ui.dp(c, 3), 0, 0);
        col.addView(d);
        row.addView(col);
        TextView chip = Ui.chip(c, on ? "共享中" : "关闭", on ? 0xFF2C4A3C : Ui.CARD2, on ? Ui.OK : Ui.SUB);
        row.addView(chip);
        row.setOnClickListener(click);
        return row;
    }

    // ---------------------------------------------------------------- 某个人的数据

    private View devSection(Context c, String dev) {
        LinearLayout root = Ui.col(c);
        String nm = a.st.nameOf(dev);
        root.addView(section(c, Cfg.ADMIN ? nm + " 的手机" : nm + " 的手机"));

        JSONObject use = a.st.uses.get(dev);
        JSONObject sms = a.st.smses.get(dev);
        java.util.ArrayList<JSONObject> notis = a.st.notis.get(dev);

        JSONObject loc = a.st.locs.get(dev);

        if (use == null && sms == null && loc == null && a.st.stats.get(dev) == null
                && (notis == null || notis.isEmpty())) {
            LinearLayout e = Ui.card(c);
            e.setLayoutParams(Ui.lp(c, -1, -2, 18, 0, 18, 0));
            e.addView(Ui.tv(c, Cfg.ADMIN
                    ? nm + " 还没打开共享。等 TA 在「痕迹」页把开关打开，这里就会自己出现。"
                    : "TA 还没打开共享。等 TA 在「痕迹」页把开关打开，这里就会自己出现。", 12, Ui.SUB, false));
            root.addView(e);
            return root;
        }

        JSONObject stat = a.st.stats.get(dev);
        if (stat != null) root.addView(statusCard(c, dev, stat));
        if (loc != null) root.addView(locCard(c, dev, loc));
        if (use != null) root.addView(useCard(c, use));
        if (sms != null) root.addView(smsCard(c, sms));
        if (notis != null && !notis.isEmpty()) root.addView(notiCard(c, notis));
        return root;
    }

    private LinearLayout useCard(Context c, JSONObject o) {
        LinearLayout card = Ui.card(c);
        card.setLayoutParams(Ui.lp(c, -1, -2, 18, 0, 18, 0));

        LinearLayout top = Ui.row(c);
        TextView h = Ui.tv(c, "手机用了 " + Usage.dur(o.optLong("total")), 16, Ui.TX, true);
        h.setLayoutParams(new LinearLayout.LayoutParams(0, -2, 1f));
        top.addView(h);
        top.addView(Ui.tv(c, "更新 " + Fmt.ago(o.optLong("at")), 10, 0xFF6E6478, false));
        card.addView(top);

        String day = o.optString("day", "");
        if (day.length() > 0 && !day.equals(State.today())) {
            TextView old = Ui.tv(c, "这份是 " + Fmt.md(day) + " 的数据，不是今天", 11, Ui.ACC, false);
            old.setPadding(0, Ui.dp(c, 5), 0, 0);
            card.addView(old);
        }

        JSONArray apps = o.optJSONArray("apps");
        long max = 1;
        if (apps != null) {
            for (int i = 0; i < apps.length(); i++) {
                JSONArray one = apps.optJSONArray(i);
                if (one != null) max = Math.max(max, one.optLong(2));
            }
        }

        if (apps == null || apps.length() == 0) {
            TextView t = Ui.tv(c, "今天还没怎么用手机。", 12, Ui.SUB, false);
            t.setPadding(0, Ui.dp(c, 10), 0, 0);
            card.addView(t);
            return card;
        }

        for (int i = 0; i < apps.length(); i++) {
            JSONArray one = apps.optJSONArray(i);
            if (one == null) continue;
            String pkg = one.optString(0);
            String label = one.optString(1, pkg);
            long ms = one.optLong(2);
            card.addView(appRow(c, pkg, label, ms, max));
        }
        return card;
    }

    private View appRow(Context c, String pkg, String label, long ms, long max) {
        LinearLayout box = Ui.col(c);
        box.setPadding(0, Ui.dp(c, 8), 0, 0);

        LinearLayout line = Ui.row(c);
        Drawable ic = Usage.icon(c, pkg);
        if (ic != null) {
            ImageView iv = new ImageView(c);
            iv.setImageDrawable(ic);
            LinearLayout.LayoutParams ip = new LinearLayout.LayoutParams(Ui.dp(c, 18), Ui.dp(c, 18));
            ip.setMargins(0, 0, Ui.dp(c, 8), 0);
            iv.setLayoutParams(ip);
            line.addView(iv);
        }
        TextView nm = Ui.tv(c, label, 13, Ui.TX, false);
        nm.setLayoutParams(new LinearLayout.LayoutParams(0, -2, 1f));
        nm.setMaxLines(1);
        nm.setEllipsize(android.text.TextUtils.TruncateAt.END);
        line.addView(nm);
        line.addView(Ui.tv(c, Usage.dur(ms), 11, Ui.SUB, false));
        box.addView(line);

        float ratio = Math.max(0.02f, Math.min(1f, (float) ms / (float) Math.max(1, max)));
        LinearLayout bar = Ui.row(c);
        bar.setPadding(0, Ui.dp(c, 5), 0, 0);
        View fill = new View(c);
        fill.setBackground(Ui.grad(c, Ui.ACC, Ui.ACC2, 999));
        View rest = new View(c);
        bar.addView(fill, new LinearLayout.LayoutParams(0, Ui.dp(c, 5), ratio));
        bar.addView(rest, new LinearLayout.LayoutParams(0, Ui.dp(c, 5), Math.max(0.01f, 1f - ratio)));
        box.addView(bar);
        return box;
    }

    /** 那台手机现在是什么状态：权限齐不齐、开没开、电量、上次抓取。 */
    private LinearLayout statusCard(Context c, String dev, JSONObject o) {
        LinearLayout card = Ui.card(c);
        card.setLayoutParams(Ui.lp(c, -1, -2, 18, 0, 18, 0));

        LinearLayout top = Ui.row(c);
        top.addView(Ui.tv(c, Cfg.ADMIN ? "手机状态" : "TA 的手机状态", 12, Ui.SUB, false));
        View sp0 = new View(c);
        sp0.setLayoutParams(new LinearLayout.LayoutParams(0, 1, 1f));
        top.addView(sp0);
        long ts = o.optLong("ts");
        top.addView(Ui.tv(c, ts == 0 ? "" : Fmt.ago(ts) + " " + Fmt.hm(ts), 10, 0xFF6E6478, false));
        card.addView(top);

        int batt = o.optInt("batt", -1);
        String line1 = (batt >= 0 ? batt + "%" : "电量 -") + (o.optBoolean("chg") ? " 充电中" : "")
                + " · " + o.optString("net", "-") + " · v" + o.optString("v", "-");
        TextView b1 = Ui.tv(c, line1, 13, Ui.TX, true);
        b1.setPadding(0, Ui.dp(c, 5), 0, 0);
        card.addView(b1);

        TextView b2 = Ui.tv(c, o.optString("model", "-") + " · " + o.optString("os", "-"), 11, 0xFF6E6478, false);
        b2.setPadding(0, Ui.dp(c, 3), 0, 0);
        card.addView(b2);

        LinearLayout chips1 = Ui.row(c);
        chips1.setPadding(0, Ui.dp(c, 9), 0, 0);
        chips1.addView(permChip(c, "位置", o.optBoolean("pLoc")));
        chips1.addView(permChip(c, "后台定位", o.optBoolean("pBg")));
        chips1.addView(permChip(c, "短信", o.optBoolean("pSms")));
        card.addView(chips1);

        LinearLayout chips2 = Ui.row(c);
        chips2.setPadding(0, Ui.dp(c, 6), 0, 0);
        chips2.addView(permChip(c, "通知读取", o.optBoolean("pNoti")));
        chips2.addView(permChip(c, "使用情况", o.optBoolean("pUse")));
        card.addView(chips2);

        long bgAt = o.optLong("bgAt");
        String bgTxt = (o.optBoolean("bg") ? "后台定时开" : "后台定时关")
                + " · 每 " + o.optInt("bgMin", 15) + " 分钟"
                + " · " + (bgAt == 0 ? "还没跑过" : "上次 " + Fmt.ago(bgAt));
        TextView b3 = Ui.tv(c, bgTxt, 11, o.optBoolean("bg") && bgAt > 0 ? Ui.OK : Ui.SUB, false);
        b3.setPadding(0, Ui.dp(c, 9), 0, 0);
        card.addView(b3);

        String why = o.optString("bgWhy", "");
        if (why.length() > 0) {
            TextView b4 = Ui.tv(c, why, 11, 0xFFE0A05A, false);
            b4.setPadding(0, Ui.dp(c, 3), 0, 0);
            card.addView(b4);
        }
        return card;
    }

    private TextView permChip(Context c, String name, boolean ok) {
        TextView t = Ui.tv(c, (ok ? "✓ " : "✕ ") + name, 11, ok ? Ui.OK : 0xFF8A8090, false);
        t.setPadding(Ui.dp(c, 8), Ui.dp(c, 4), Ui.dp(c, 8), Ui.dp(c, 4));
        t.setBackground(Ui.box(c, ok ? 0xFF1E2E27 : 0xFF221E26, 999));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, -2);
        lp.rightMargin = Ui.dp(c, 6);
        t.setLayoutParams(lp);
        return t;
    }

    private LinearLayout locCard(Context c, String dev, JSONObject o) {
        LinearLayout card = Ui.card(c);
        card.setLayoutParams(Ui.lp(c, -1, -2, 18, 0, 18, 0));

        final double lat = o.optDouble("lat", 0);
        final double lng = o.optDouble("lng", 0);
        long ts = o.optLong("ts");
        int acc = o.optInt("acc", 0);

        LinearLayout top = Ui.row(c);
        top.addView(Ui.tv(c, "现在在", 12, Ui.SUB, false));
        View sp0 = new View(c);
        sp0.setLayoutParams(new LinearLayout.LayoutParams(0, 1, 1f));
        top.addView(sp0);
        top.addView(Ui.tv(c, Fmt.ago(ts) + " " + Fmt.hm(ts), 10, 0xFF6E6478, false));
        card.addView(top);

        String key = Loc.geoKey(lat, lng);
        String addr = a.sp.getString(key, null);
        if (addr == null) {
            a.ensureGeo(lat, lng);
            addr = "正在解析地址…";
        } else if (addr.length() == 0) {
            addr = "坐标 " + lat + ", " + lng;
        }
        TextView a1 = Ui.tv(c, addr, 17, Ui.TX, true);
        a1.setPadding(0, Ui.dp(c, 4), 0, 0);
        card.addView(a1);

        TextView a2 = Ui.tv(c, "精度 ±" + acc + " 米 · " + lat + ", " + lng, 11, 0xFF6E6478, false);
        a2.setPadding(0, Ui.dp(c, 3), 0, 0);
        card.addView(a2);

        JSONObject mine = a.st.locs.get(a.myDev());
        if (mine != null && !Cfg.ADMIN && !dev.equals(a.myDev())) {
            long d = Loc.distance(mine.optDouble("lat"), mine.optDouble("lng"), lat, lng);
            TextView a3 = Ui.tv(c, "离你 " + Loc.distText(d), 12, Ui.ACC2, true);
            a3.setPadding(0, Ui.dp(c, 8), 0, 0);
            card.addView(a3);
        }

        LinearLayout act = Ui.row(c);
        act.setPadding(0, Ui.dp(c, 12), 0, 0);
        TextView map = Ui.ghost(c, "在地图里看");
        act.addView(map);
        card.addView(act);
        map.setOnClickListener(v -> {
            try {
                Intent i = new Intent(Intent.ACTION_VIEW,
                        Uri.parse("geo:" + lat + "," + lng + "?q=" + lat + "," + lng + "(" + Uri.encode(a.st.nameOf(dev)) + ")"));
                a.startActivity(i);
            } catch (Throwable t) {
                a.toast("没装地图应用");
            }
        });
        return card;
    }

    private LinearLayout notiCard(Context c, java.util.ArrayList<JSONObject> list) {
        LinearLayout card = Ui.card(c);
        card.setLayoutParams(Ui.lp(c, -1, -2, 18, 0, 18, 0));

        LinearLayout top = Ui.row(c);
        TextView h = Ui.tv(c, "收到的通知 " + list.size() + " 条", 16, Ui.TX, true);
        h.setLayoutParams(new LinearLayout.LayoutParams(0, -2, 1f));
        top.addView(h);
        top.addView(Ui.tv(c, Fmt.ago(list.get(0).optLong("ts")), 10, 0xFF6E6478, false));
        card.addView(top);

        int n = Math.min(15, list.size());
        for (int i = 0; i < n; i++) {
            JSONObject o = list.get(i);
            if (i > 0) card.addView(Ui.line(c));
            LinearLayout one = Ui.col(c);
            LinearLayout r = Ui.row(c);
            r.addView(Ui.tv(c, o.optString("a", ""), 11, Ui.ACC, true));
            View sp = new View(c);
            sp.setLayoutParams(new LinearLayout.LayoutParams(0, 1, 1f));
            r.addView(sp);
            r.addView(Ui.tv(c, Fmt.ago(o.optLong("ts")) + " " + Fmt.hm(o.optLong("ts")), 10, 0xFF6E6478, false));
            one.addView(r);
            String ttl = o.optString("h", "");
            if (ttl.length() > 0) {
                TextView t2 = Ui.tv(c, ttl, 13, Ui.TX, true);
                t2.setPadding(0, Ui.dp(c, 3), 0, 0);
                t2.setMaxLines(1);
                t2.setEllipsize(android.text.TextUtils.TruncateAt.END);
                one.addView(t2);
            }
            String body = o.optString("b", "");
            if (body.length() > 0) {
                TextView b = Ui.tv(c, body, 12, Ui.SUB, false);
                b.setPadding(0, Ui.dp(c, 2), 0, 0);
                b.setMaxLines(2);
                b.setEllipsize(android.text.TextUtils.TruncateAt.END);
                one.addView(b);
            }
            card.addView(one);
        }
        if (list.size() > n) {
            TextView more = Ui.tv(c, "只列最近 15 条", 10, 0xFF5B5266, false);
            more.setPadding(0, Ui.dp(c, 8), 0, 0);
            card.addView(more);
        }
        return card;
    }

    private LinearLayout smsCard(Context c, JSONObject o) {
        LinearLayout card = Ui.card(c);
        card.setLayoutParams(Ui.lp(c, -1, -2, 18, 0, 18, 0));
        JSONArray ms = o.optJSONArray("msgs");
        int n = ms == null ? 0 : ms.length();

        LinearLayout top = Ui.row(c);
        TextView h = Ui.tv(c, "发出了 " + n + " 条短信", 16, Ui.TX, true);
        h.setLayoutParams(new LinearLayout.LayoutParams(0, -2, 1f));
        top.addView(h);
        top.addView(Ui.tv(c, "更新 " + Fmt.ago(o.optLong("at")), 10, 0xFF6E6478, false));
        card.addView(top);

        if (n == 0) {
            TextView t = Ui.tv(c, "最近没有发过短信。", 12, Ui.SUB, false);
            t.setPadding(0, Ui.dp(c, 8), 0, 0);
            card.addView(t);
            return card;
        }

        for (int i = 0; i < n; i++) {
            JSONObject m = ms.optJSONObject(i);
            if (m == null) continue;
            if (i > 0) card.addView(Ui.line(c));
            LinearLayout one = Ui.col(c);
            LinearLayout r = Ui.row(c);
            TextView to = Ui.tv(c, m.optString("a", ""), 13, Ui.TX, true);
            to.setLayoutParams(new LinearLayout.LayoutParams(0, -2, 1f));
            r.addView(to);
            r.addView(Ui.tv(c, Fmt.ago(m.optLong("t")) + " " + Fmt.hm(m.optLong("t")), 10, 0xFF6E6478, false));
            one.addView(r);
            String body = m.optString("b", "");
            if (body.length() > 0) {
                TextView b = Ui.tv(c, body, 12, Ui.SUB, false);
                b.setPadding(0, Ui.dp(c, 3), 0, 0);
                b.setMaxLines(3);
                b.setEllipsize(android.text.TextUtils.TruncateAt.END);
                one.addView(b);
            }
            card.addView(one);
        }
        return card;
    }

    private TextView section(Context c, String s) {
        TextView t = Ui.tv(c, s, 12, Ui.SUB, true);
        t.setLetterSpacing(0.12f);
        t.setGravity(Gravity.LEFT);
        t.setPadding(Ui.dp(c, 20), Ui.dp(c, 18), Ui.dp(c, 20), Ui.dp(c, 8));
        return t;
    }
}

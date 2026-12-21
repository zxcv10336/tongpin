package com.shengqing.couple;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.PowerManager;

import org.json.JSONObject;

/** 闹钟到点：拿一个坐标、加密入队、顺手推一次。不弹通知、不亮屏。 */
public class LocAlarm extends BroadcastReceiver {

    @Override
    public void onReceive(Context ctx, Intent in) {
        final Context app = ctx.getApplicationContext();
        LocDaemon.arm(app);                    // 先把下一次排上，中途被杀也不会断链
        if (!LocDaemon.on(app)) return;

        final PendingResult pr = goAsync();
        PowerManager pm = (PowerManager) app.getSystemService(Context.POWER_SERVICE);
        PowerManager.WakeLock wl = null;
        try {
            if (pm != null) {
                wl = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "tongpin:loc");
                wl.acquire(90000);
            }
        } catch (Throwable ignored) {
        }
        final PowerManager.WakeLock lock = wl;

        new Thread(() -> {
            try {
                tick(app);
            } catch (Throwable ignored) {
            } finally {
                try {
                    if (lock != null && lock.isHeld()) lock.release();
                } catch (Throwable ignored) {
                }
                try {
                    pr.finish();
                } catch (Throwable ignored) {
                }
            }
        }).start();
    }

    private void tick(Context app) {
        SharedPreferences sp = app.getSharedPreferences("cfg", 0);
        SharedPreferences.Editor e = sp.edit();
        e.putLong("lastBgTry", System.currentTimeMillis());

        if (!Loc.allowed(app)) {
            e.putString("lastBgWhy", "没有位置权限，系统直接拒绝").apply();
            return;
        }
        JSONObject o = Loc.collect(app);
        if (o == null) {
            e.putString("lastBgWhy", "闹钟到了，但没拿到坐标（定位关着／后台权限不够）").apply();
            return;
        }
        try {
            o.put("dev", Cfg.ROLE);
            new Store(app).add("loc", o.toString());
            JSONObject stat = Stat.snapshot(app);
            stat.put("dev", Cfg.ROLE);
            new Store(app).add("stat", stat.toString());
        } catch (Throwable t) {
            e.putString("lastBgWhy", "坐标拿到了，写本地失败").apply();
            return;
        }

        Net.R r = Net.sync(app);
        long now = System.currentTimeMillis();
        e.putLong("lastBgAt", now);
        e.putLong("lastLocAt", now);
        e.putInt("bgLocCount", sp.getInt("bgLocCount", 0) + 1);
        e.putString("lastBgWhy", r.ok ? "" : ("已抓 " + o.optDouble("lat") + ", " + o.optDouble("lng") + "，待上传：" + r.msg));
        e.putString("lastMsg", r.msg);
        e.apply();
    }
}

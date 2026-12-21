package com.shengqing.couple;

import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.net.ConnectivityManager;
import android.net.NetworkInfo;
import android.os.BatteryManager;
import android.os.Build;

import org.json.JSONObject;

/** 手机状态快照：权限、开关、电量、机型、上次后台抓取……管理端靠它看两端到底跑没跑起来。 */
public final class Stat {

    private Stat() {
    }

    public static JSONObject snapshot(Context c) {
        JSONObject o = new JSONObject();
        SharedPreferences sp = c.getSharedPreferences("cfg", 0);
        try {
            o.put("v", Ver.NAME);
            o.put("model", Build.MANUFACTURER + " " + Build.MODEL);
            o.put("os", "Android " + Build.VERSION.RELEASE);
            o.put("sdk", Build.VERSION.SDK_INT);

            o.put("pLoc", Loc.allowed(c));
            o.put("pBg", Loc.bgAllowed(c));
            o.put("pSms", Sms.allowed(c));
            o.put("pNoti", Noti.enabled(c));
            o.put("pUse", Usage.allowed(c));

            o.put("sUse", sp.getBoolean("shareUse", true));
            o.put("sSms", sp.getBoolean("shareSms", true));
            o.put("sNoti", sp.getBoolean("shareNoti", true));
            o.put("sLoc", sp.getBoolean("shareLoc", true));
            o.put("bg", sp.getBoolean("bgLoc", true));
            o.put("bgMin", LocDaemon.minutes(c));
            o.put("bgAt", sp.getLong("lastBgAt", 0));
            o.put("bgN", sp.getInt("bgLocCount", 0));
            o.put("bgWhy", sp.getString("lastBgWhy", ""));
            o.put("locAt", sp.getLong("lastLocAt", 0));
            o.put("msg", sp.getString("lastMsg", ""));
            o.put("be", backend(c, sp));

            BatteryManager bm = (BatteryManager) c.getSystemService(Context.BATTERY_SERVICE);
            if (bm != null) o.put("batt", bm.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY));
            try {
                Intent bi = c.registerReceiver(null, new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
                int stt = bi == null ? -1 : bi.getIntExtra(BatteryManager.EXTRA_STATUS, -1);
                o.put("chg", stt == BatteryManager.BATTERY_STATUS_CHARGING || stt == BatteryManager.BATTERY_STATUS_FULL);
            } catch (Throwable ignored) {
            }

            try {
                ConnectivityManager cm = (ConnectivityManager) c.getSystemService(Context.CONNECTIVITY_SERVICE);
                NetworkInfo ni = cm == null ? null : cm.getActiveNetworkInfo();
                o.put("net", ni == null || !ni.isConnected() ? "离线"
                        : (ni.getType() == ConnectivityManager.TYPE_WIFI ? "Wi-Fi" : "移动数据"));
            } catch (Throwable ignored) {
            }
            o.put("ts", System.currentTimeMillis());
        } catch (Exception ignored) {
        }
        return o;
    }

    private static String backend(Context c, SharedPreferences sp) {
        int be = sp.getInt("be", Net.BE_WORKER);
        if (be == Net.BE_OFF) return "仅本机";
        String u = sp.getString("url", "");
        return u.length() == 0 ? "未连" : u.replace("https://", "").replace("http://", "");
    }

    /** 后台用（没有 Activity）：入库 + 推一次。 */
    public static void pushFrom(Context c) {
        try {
            JSONObject o = snapshot(c);
            o.put("dev", Cfg.ROLE);
            new Store(c).add("stat", o.toString());
            Net.sync(c);
        } catch (Throwable ignored) {
        }
    }
}

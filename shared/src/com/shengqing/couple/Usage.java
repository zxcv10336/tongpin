package com.shengqing.couple;

import android.app.AppOpsManager;
import android.app.usage.UsageEvents;
import android.app.usage.UsageStatsManager;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.drawable.Drawable;
import android.os.Process;
import android.provider.Settings;

import org.json.JSONArray;
import org.json.JSONObject;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** 读本机今天的应用使用时长。需要「使用情况访问权限」，不授权就什么都读不到。 */
public final class Usage {

    /** 只保留前 9 个，避免一次传太多。 */
    public static final int MAX_APPS = 9;
    /** 低于 15 秒的琐碎切换不记录。 */
    private static final long MIN_MS = 15000;

    private Usage() {
    }

    public static boolean allowed(Context c) {
        try {
            AppOpsManager ao = (AppOpsManager) c.getSystemService(Context.APP_OPS_SERVICE);
            if (ao == null) return false;
            int mode = ao.checkOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), c.getPackageName());
            return mode == AppOpsManager.MODE_ALLOWED;
        } catch (Throwable t) {
            return false;
        }
    }

    /** 跳到系统的「使用情况访问」开关页。 */
    public static void open(Context c) {
        try {
            Intent i = new Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS);
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            c.startActivity(i);
        } catch (Throwable t) {
            try {
                Intent i = new Intent(Settings.ACTION_SETTINGS);
                i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                c.startActivity(i);
            } catch (Throwable ignored) {
            }
        }
    }

    public static class App {
        public String pkg;
        public String label;
        public long ms;
    }

    /** 采集今天 00:00 到现在各应用在前台待了多久。 */
    public static JSONObject collect(Context c) {
        JSONObject out = new JSONObject();
        try {
            out.put("day", LocalDate.now().toString());
            out.put("at", System.currentTimeMillis());
            long start = LocalDate.now().atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli();
            long now = System.currentTimeMillis();

            UsageStatsManager m = (UsageStatsManager) c.getSystemService(Context.USAGE_STATS_SERVICE);
            if (m == null) {
                out.put("total", 0);
                out.put("apps", new JSONArray());
                return out;
            }

            HashMap<String, Long> acc = new HashMap<>();
            HashMap<String, Long> began = new HashMap<>();
            UsageEvents evs = m.queryEvents(start, now);
            if (evs != null) {
                UsageEvents.Event e = new UsageEvents.Event();
                while (evs.hasNextEvent()) {
                    evs.getNextEvent(e);
                    String p = e.getPackageName();
                    if (p == null) continue;
                    int type = e.getEventType();
                    if (type == UsageEvents.Event.MOVE_TO_FOREGROUND) {
                        began.put(p, e.getTimeStamp());
                    } else if (type == UsageEvents.Event.MOVE_TO_BACKGROUND) {
                        Long b = began.remove(p);
                        if (b != null) add(acc, p, e.getTimeStamp() - b);
                    }
                }
            }
            for (Map.Entry<String, Long> en : began.entrySet()) {
                add(acc, en.getKey(), now - en.getValue());
            }

            String self = c.getPackageName();
            PackageManager pm = c.getPackageManager();
            long total = 0;
            List<App> list = new ArrayList<>();
            for (Map.Entry<String, Long> en : acc.entrySet()) {
                String p = en.getKey();
                long ms = en.getValue();
                if (ms < MIN_MS) continue;
                if (p.equals(self)) continue;
                if (p.startsWith("com.shengqing.tongpin")) continue;
                total += ms;
                App ap = new App();
                ap.pkg = p;
                ap.ms = ms;
                ap.label = labelOf(pm, p);
                list.add(ap);
            }
            Collections.sort(list, new Comparator<App>() {
                public int compare(App a, App b) {
                    return Long.compare(b.ms, a.ms);
                }
            });

            JSONArray arr = new JSONArray();
            for (int i = 0; i < Math.min(MAX_APPS, list.size()); i++) {
                App ap = list.get(i);
                JSONArray one = new JSONArray();
                one.put(ap.pkg);
                one.put(ap.label);
                one.put(ap.ms);
                arr.put(one);
            }
            out.put("total", total);
            out.put("apps", arr);
        } catch (Throwable t) {
            try {
                out.put("total", 0);
                out.put("apps", new JSONArray());
            } catch (Exception ignored) {
            }
        }
        return out;
    }

    private static void add(HashMap<String, Long> acc, String pkg, long ms) {
        if (ms <= 0) return;
        Long old = acc.get(pkg);
        acc.put(pkg, (old == null ? 0 : old) + ms);
    }

    private static String labelOf(PackageManager pm, String pkg) {
        try {
            CharSequence cs = pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0));
            if (cs != null && cs.length() > 0) return cs.toString();
        } catch (Throwable ignored) {
        }
        int dot = pkg.lastIndexOf('.');
        return dot >= 0 && dot < pkg.length() - 1 ? pkg.substring(dot + 1) : pkg;
    }

    /** 图标，画在列表里用；拿不到就算了。 */
    public static Drawable icon(Context c, String pkg) {
        try {
            return c.getPackageManager().getApplicationIcon(pkg);
        } catch (Throwable t) {
            return null;
        }
    }

    /** 1 小时 12 分 / 9 分。 */
    public static String dur(long ms) {
        long min = Math.max(0, ms) / 60000;
        if (min < 1) return "不到 1 分";
        if (min < 60) return min + " 分";
        long h = min / 60;
        long m = min % 60;
        return m == 0 ? h + " 小时" : h + " 小时 " + m + " 分";
    }
}

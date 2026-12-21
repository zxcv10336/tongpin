package com.shengqing.couple;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Build;

/** 后台定时抓位置：闹钟到点 → 抓一次坐标 → 加密上传。全程不起前台服务，所以一个通知都没有。 */
public final class LocDaemon {

    public static final String ACTION_TICK = "com.shengqing.couple.LOC_TICK";
    public static final int[] CHOICES = {15, 30, 60};
    public static final int DEFAULT_MIN = 30;

    private LocDaemon() {
    }

    private static SharedPreferences sp(Context c) {
        return c.getSharedPreferences("cfg", 0);
    }

    public static int minutes(Context c) {
        int m = sp(c).getInt("bgLocMin", DEFAULT_MIN);
        for (int x : CHOICES) if (m == x) return x;
        return DEFAULT_MIN;
    }

    /** 开关打开 + 「共享位置」也开着，才算真在跑。 */
    public static boolean on(Context c) {
        SharedPreferences p = sp(c);
        return p.getBoolean("bgLoc", false) && p.getBoolean("shareLoc", false);
    }

    /** 排下一次（每次触发后自己续上，避免重复闹钟堆叠）。关掉时只取消。 */
    public static void arm(Context c) {
        try {
            AlarmManager am = (AlarmManager) c.getSystemService(Context.ALARM_SERVICE);
            if (am == null) return;
            PendingIntent pi = pi(c);
            am.cancel(pi);
            if (!on(c)) return;
            long at = System.currentTimeMillis() + minutes(c) * 60000L;
            boolean exact = Build.VERSION.SDK_INT < 31 || am.canScheduleExactAlarms();
            if (exact) {
                am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi);
            } else {
                am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi);
            }
        } catch (Throwable ignored) {
        }
    }

    private static PendingIntent pi(Context c) {
        Intent i = new Intent(c, LocAlarm.class);
        i.setAction(ACTION_TICK);
        int flags = PendingIntent.FLAG_UPDATE_CURRENT;
        if (Build.VERSION.SDK_INT >= 23) flags |= PendingIntent.FLAG_IMMUTABLE;
        return PendingIntent.getBroadcast(c, 7701, i, flags);
    }

    public static long lastAt(Context c) {
        return sp(c).getLong("lastBgAt", 0);
    }

    public static int count(Context c) {
        return sp(c).getInt("bgLocCount", 0);
    }

    /** 闹钟能到点，但系统可能因为「仅在使用中允许」把坐标扣下——这时要引导用户改权限。 */
    public static String why(Context c) {
        return sp(c).getString("lastBgWhy", "");
    }
}

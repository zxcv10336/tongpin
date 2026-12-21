package com.shengqing.couple;

import android.app.Notification;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.provider.Settings;
import android.service.notification.StatusBarNotification;

import org.json.JSONObject;

import java.util.regex.Pattern;

/** 通知读取：只在用户自己于系统里授权「通知使用权」并且打开开关之后才工作。 */
public final class Noti {

    /** 明显是验证码/动态密码的，直接不收。 */
    private static final Pattern CODE_WORD = Pattern.compile("验证码|校验码|动态码|动态密码|安全码|verification code|one-time|otp", Pattern.CASE_INSENSITIVE);

    private Noti() {
    }

    public static boolean enabled(Context c) {
        try {
            String flat = Settings.Secure.getString(c.getContentResolver(), "enabled_notification_listeners");
            return flat != null && flat.contains(c.getPackageName());
        } catch (Throwable t) {
            return false;
        }
    }

    public static void open(Context c) {
        try {
            Intent i = new Intent("android.settings.ACTION_NOTIFICATION_LISTENER_SETTINGS");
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

    public static void rebind(Context c) {
        try {
            android.service.notification.NotificationListenerService.requestRebind(new ComponentName(c, NotiService.class));
        } catch (Throwable ignored) {
        }
    }

    /** 诊断用：这条通知为什么被记 / 为什么被丢。 */
    public static class Result {
        public JSONObject o;
        public String why = "";
        public String pkg = "";
        public String title = "";
        public String text = "";
    }

    public static JSONObject build(Context c, StatusBarNotification sbn) {
        return inspect(c, sbn).o;
    }

    /** 把一条通知压成 {dev,a,h,b,ts}；丢弃的也把原因带出来，方便在自检里看。 */
    public static Result inspect(Context c, StatusBarNotification sbn) {
        Result r = new Result();
        try {
            if (sbn == null) {
                r.why = "空通知";
                return r;
            }
            r.pkg = sbn.getPackageName() == null ? "" : sbn.getPackageName();
            Notification n = sbn.getNotification();
            if (n == null) {
                r.why = "没有 Notification 对象";
                return r;
            }

            Bundle ex = n.extras;
            if (ex != null) {
                r.title = str(ex.getCharSequence(Notification.EXTRA_TITLE));
                r.text = str(ex.getCharSequence(Notification.EXTRA_BIG_TEXT));
                if (r.text.length() == 0) r.text = str(ex.getCharSequence(Notification.EXTRA_TEXT));
                if (r.text.length() == 0) {
                    CharSequence[] lines = ex.getCharSequenceArray(Notification.EXTRA_TEXT_LINES);
                    if (lines != null && lines.length > 0) r.text = str(lines[0]);
                }
            }

            String pkg = r.pkg;
            if (pkg.startsWith("com.shengqing.tongpin") || pkg.equals(c.getPackageName())
                    || pkg.equals("android") || pkg.equals("com.android.systemui")) {
                r.why = "自己或系统的通知";
                return r;
            }

            int f = n.flags;
            if ((f & Notification.FLAG_ONGOING_EVENT) != 0) {
                r.why = "常驻通知（不可划掉那种）";
                return r;
            }
            if ((f & Notification.FLAG_GROUP_SUMMARY) != 0) {
                r.why = "分组摘要（多个会话合并成一条）";
                return r;
            }
            if ((f & 0x40) != 0) {
                r.why = "前台服务通知";
                return r;
            }
            if (Notification.CATEGORY_SERVICE.equals(n.category)) {
                r.why = "服务类通知";
                return r;
            }
            if (Notification.CATEGORY_TRANSPORT.equals(n.category)) {
                r.why = "媒体控制通知";
                return r;
            }
            if (r.title.length() == 0 && r.text.length() == 0) {
                r.why = "标题正文都是空的";
                return r;
            }
            if (isCode(r.title + " " + r.text) && !allowCodes(c)) {
                r.why = "验证码类（按设置跳过）";
                return r;
            }

            String title = r.title.length() == 0 ? appName(c, pkg) : r.title;
            JSONObject o = new JSONObject();
            o.put("dev", Cfg.ROLE);
            o.put("a", appName(c, pkg));
            o.put("h", cut(title, 40));
            o.put("b", cut(r.text, 120));
            o.put("ts", sbn.getPostTime());
            r.o = o;
            r.why = "已记录";
            return r;
        } catch (Throwable t) {
            r.why = "解析出错：" + t.getClass().getSimpleName();
            return r;
        }
    }

    /** 验证码默认记（用户要求完整），可在痕迹页关掉。 */
    public static boolean allowCodes(Context c) {
        try {
            return c.getSharedPreferences("cfg", 0).getBoolean("allowCodes", true);
        } catch (Throwable t) {
            return true;
        }
    }

    public static boolean isCode(String s) {
        if (s == null) return false;
        if (CODE_WORD.matcher(s).find()) return true;
        return s.trim().matches("\\d{4,8}");
    }

    private static String appName(Context c, String pkg) {
        try {
            CharSequence cs = c.getPackageManager().getApplicationLabel(c.getPackageManager().getApplicationInfo(pkg, 0));
            if (cs != null && cs.length() > 0) return cs.toString();
        } catch (Throwable ignored) {
        }
        int dot = pkg.lastIndexOf('.');
        return dot >= 0 && dot < pkg.length() - 1 ? pkg.substring(dot + 1) : pkg;
    }

    private static String str(CharSequence cs) {
        if (cs == null) return "";
        return cs.toString().replace('\n', ' ').replace('\r', ' ').trim();
    }

    private static String cut(String s, int n) {
        if (s == null) return "";
        return s.length() > n ? s.substring(0, n) + "…" : s;
    }

}

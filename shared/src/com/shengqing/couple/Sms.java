package com.shengqing.couple;

import android.Manifest;
import android.content.Context;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.net.Uri;

import org.json.JSONArray;
import org.json.JSONObject;

/** 读本机「已发送」的短信。要 READ_SMS 动态授权，没授权就什么都没有。 */
public final class Sms {

    /** 一次最多带 20 条，长短信截前 80 字。 */
    public static final int MAX = 20;
    private static final int MAX_BODY = 80;

    private Sms() {
    }

    public static boolean allowed(Context c) {
        try {
            return c.checkSelfPermission(Manifest.permission.READ_SMS) == PackageManager.PERMISSION_GRANTED;
        } catch (Throwable t) {
            return false;
        }
    }

    public static JSONObject collect(Context c) {
        JSONObject out = new JSONObject();
        JSONArray arr = new JSONArray();
        try {
            out.put("at", System.currentTimeMillis());
            Uri uri = Uri.parse("content://sms");
            Cursor cur = c.getContentResolver().query(
                    uri,
                    new String[]{"address", "date", "body", "type"},
                    "type=2",
                    null,
                    "date DESC");
            if (cur != null) {
                int n = 0;
                while (cur.moveToNext() && n < MAX) {
                    String addr = cur.getString(0);
                    long date = cur.getLong(1);
                    String body = cur.getString(2);
                    if (body == null) body = "";
                    body = body.replace('\n', ' ').replace('\r', ' ').trim();
                    if (body.length() > MAX_BODY) body = body.substring(0, MAX_BODY) + "…";
                    JSONObject m = new JSONObject();
                    m.put("a", mask(addr));
                    m.put("t", date);
                    m.put("b", body);
                    arr.put(m);
                    n++;
                }
                cur.close();
            }
        } catch (Throwable ignored) {
        }
        try {
            out.put("msgs", arr);
            out.put("n", arr.length());
        } catch (Exception ignored) {
        }
        return out;
    }

    /** 138****1234 这样，号码不整段出门。 */
    public static String mask(String addr) {
        if (addr == null) return "";
        String a = addr.trim();
        if (a.length() == 0) return "";
        if (a.length() <= 7) return a;
        return a.substring(0, 3) + "****" + a.substring(a.length() - 4);
    }
}

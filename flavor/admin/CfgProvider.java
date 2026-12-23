package com.shengqing.couple;

import android.content.ContentProvider;
import android.content.ContentValues;
import android.content.SharedPreferences;
import android.database.Cursor;
import android.database.MatrixCursor;
import android.net.Uri;

/** 管理端把服务器地址共享给两台手机，省得那边再填一遍。 */
public class CfgProvider extends ContentProvider {

    public static final String AUTH = "com.shengqing.couple.cfg";

    @Override
    public boolean onCreate() {
        return true;
    }

    @Override
    public Cursor query(Uri uri, String[] projection, String selection, String[] args, String sort) {
        MatrixCursor cur = new MatrixCursor(new String[]{"url", "be", "key"});
        if (!Cfg.TOKEN.equals(uri.getQueryParameter("t"))) return cur;
        if (getContext() == null) return cur;
        SharedPreferences sp = getContext().getSharedPreferences("cfg", 0);
        String url = sp.getString("url", "");
        int be = sp.getInt("be", Net.BE_WORKER);
        String key = sp.getString("key", "");
        if (sp.getBoolean("serve", false)) {
            String lan = Lan.ip();
            if (lan != null) {
                url = "http://" + lan + ":" + MiniServer.port();
                be = Net.BE_WORKER;
            }
        }
        cur.addRow(new Object[]{url, be, key});
        return cur;
    }

    @Override
    public String getType(Uri uri) {
        return "vnd.android.cursor.item/tongpin-cfg";
    }

    @Override
    public Uri insert(Uri uri, ContentValues values) {
        return null;
    }

    @Override
    public int delete(Uri uri, String selection, String[] args) {
        return 0;
    }

    @Override
    public int update(Uri uri, ContentValues values, String selection, String[] args) {
        return 0;
    }
}

package com.shengqing.couple;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;

import java.util.ArrayList;
import java.util.UUID;

/** 本地事件日志。所有内容都是一条条不可变事件，靠重放得到当前状态。 */
public class Store extends SQLiteOpenHelper {

    public static class Ev {
        public String id;
        public long t;
        public String k;
        public String d;    // 明文 JSON（本地一定有）
        public String enc;  // 上传用密文（可能为空）
        public int up;      // 1 = 已上传
        public long seq;    // 本地自增序号（等于服务器 seq 的占位）
    }

    public Store(Context c) {
        super(c, "tongpin.db", null, 1);
    }

    @Override
    public void onCreate(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE ev(seq INTEGER PRIMARY KEY AUTOINCREMENT,id TEXT UNIQUE,t INTEGER,k TEXT,d TEXT,enc TEXT,up INTEGER DEFAULT 0)");
        db.execSQL("CREATE TABLE meta(k TEXT PRIMARY KEY,v TEXT)");
    }

    @Override
    public void onUpgrade(SQLiteDatabase db, int o, int n) {
    }

    public ArrayList<Ev> all() {
        ArrayList<Ev> list = new ArrayList<>();
        Cursor c = getReadableDatabase().rawQuery("SELECT seq,id,t,k,d,enc,up FROM ev ORDER BY seq ASC", null);
        while (c.moveToNext()) list.add(read(c));
        c.close();
        return list;
    }

    public ArrayList<Ev> pending() {
        ArrayList<Ev> list = new ArrayList<>();
        Cursor c = getReadableDatabase().rawQuery("SELECT seq,id,t,k,d,enc,up FROM ev WHERE up=0 ORDER BY seq ASC LIMIT 300", null);
        while (c.moveToNext()) list.add(read(c));
        c.close();
        return list;
    }

    private Ev read(Cursor c) {
        Ev e = new Ev();
        e.seq = c.getLong(0);
        e.id = c.getString(1);
        e.t = c.getLong(2);
        e.k = c.getString(3);
        e.d = c.isNull(4) ? null : c.getString(4);
        e.enc = c.isNull(5) ? null : c.getString(5);
        e.up = c.getInt(6);
        return e;
    }

    public Ev add(String k, String d) {
        Ev e = new Ev();
        e.id = UUID.randomUUID().toString();
        e.t = System.currentTimeMillis();
        e.k = k;
        e.d = d;
        e.up = 0;
        ContentValues v = new ContentValues();
        v.put("id", e.id);
        v.put("t", e.t);
        v.put("k", k);
        v.put("d", d);
        v.put("up", 0);
        e.seq = getWritableDatabase().insert("ev", null, v);
        return e;
    }

    /** 服务器拉下来的事件。已存在则只补全缺失字段。 */
    public void putRemote(String id, long t, String k, String plain, String enc) {
        SQLiteDatabase db = getWritableDatabase();
        Cursor c = db.rawQuery("SELECT d,enc FROM ev WHERE id=? LIMIT 1", new String[]{id});
        boolean exists = c.moveToFirst();
        String oldD = exists && !c.isNull(0) ? c.getString(0) : null;
        String oldEnc = exists && !c.isNull(1) ? c.getString(1) : null;
        c.close();
        if (exists) {
            ContentValues v = new ContentValues();
            if (oldD == null && plain != null) v.put("d", plain);
            if (oldEnc == null && enc != null) v.put("enc", enc);
            v.put("up", 1);
            if (v.size() > 0) db.update("ev", v, "id=?", new String[]{id});
            return;
        }
        ContentValues v = new ContentValues();
        v.put("id", id);
        v.put("t", t);
        v.put("k", k);
        v.put("d", plain);
        v.put("enc", enc);
        v.put("up", 1);
        db.insert("ev", null, v);
    }

    public void markPushed(String id) {
        ContentValues v = new ContentValues();
        v.put("up", 1);
        getWritableDatabase().update("ev", v, "id=?", new String[]{id});
    }

    public void saveEnc(String id, String enc) {
        ContentValues v = new ContentValues();
        v.put("enc", enc);
        getWritableDatabase().update("ev", v, "id=?", new String[]{id});
    }

    public long cursor() {
        Cursor c = getReadableDatabase().rawQuery("SELECT v FROM meta WHERE k='cursor'", null);
        long r = 0;
        if (c.moveToFirst()) {
            try {
                r = Long.parseLong(c.getString(0));
            } catch (Exception ignored) {
            }
        }
        c.close();
        return r;
    }

    public void setCursor(long v) {
        ContentValues cv = new ContentValues();
        cv.put("k", "cursor");
        cv.put("v", String.valueOf(v));
        getWritableDatabase().insertWithOnConflict("meta", null, cv, SQLiteDatabase.CONFLICT_REPLACE);
    }

    /** 从备份文件导入：保留原 id，标记为待上传。 */
    public void importEv(String id, long t, String k, String d) {
        if (id == null || id.isEmpty()) return;
        Cursor c = getWritableDatabase().rawQuery("SELECT 1 FROM ev WHERE id=? LIMIT 1", new String[]{id});
        boolean exists = c.moveToFirst();
        c.close();
        if (exists) return;
        ContentValues v = new ContentValues();
        v.put("id", id);
        v.put("t", t);
        v.put("k", k);
        v.put("d", d);
        v.put("up", 0);
        getWritableDatabase().insert("ev", null, v);
    }

    public void wipe() {
        getWritableDatabase().delete("ev", null, null);
        getWritableDatabase().delete("meta", null, null);
    }

    /** 只留最近 keep 条通知事件，别让日志无限长。 */
    public void pruneNoti(int keep) {
        try {
            getWritableDatabase().execSQL("DELETE FROM ev WHERE k='noti' AND seq NOT IN "
                    + "(SELECT seq FROM ev WHERE k='noti' ORDER BY seq DESC LIMIT " + Math.max(10, keep) + ")");
        } catch (Throwable ignored) {
        }
    }

    public int pendingCount() {
        Cursor c = getReadableDatabase().rawQuery("SELECT COUNT(*) FROM ev WHERE up=0", null);
        int n = c.moveToFirst() ? c.getInt(0) : 0;
        c.close();
        return n;
    }

    public int count() {
        Cursor c = getReadableDatabase().rawQuery("SELECT COUNT(*) FROM ev", null);
        int n = c.moveToFirst() ? c.getInt(0) : 0;
        c.close();
        return n;
    }
}

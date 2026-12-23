package com.shengqing.couple;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;

import org.json.JSONArray;
import org.json.JSONObject;

/** 内置服务器的事件仓库：只存 {room, id, t, k, d}，d 是端到端密文，服务器看不到内容。 */
public class SrvStore extends SQLiteOpenHelper {

    public SrvStore(Context c) {
        super(c, "tongpin-srv.db", null, 1);
    }

    @Override
    public void onCreate(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE ev(seq INTEGER PRIMARY KEY AUTOINCREMENT, room TEXT NOT NULL, id TEXT NOT NULL, t INTEGER, k TEXT, d TEXT)");
        db.execSQL("CREATE UNIQUE INDEX ux ON ev(room, id)");
        db.execSQL("CREATE INDEX ix ON ev(room, seq)");
    }

    @Override
    public void onUpgrade(SQLiteDatabase db, int o, int n) {
    }

    /** since 之后最多 500 条。 */
    public synchronized JSONArray list(String room, long since) {
        JSONArray out = new JSONArray();
        Cursor c = null;
        try {
            c = getReadableDatabase().rawQuery(
                    "SELECT seq,id,t,k,d FROM ev WHERE room=? AND seq>? ORDER BY seq ASC LIMIT 500",
                    new String[]{room, String.valueOf(since)});
            while (c.moveToNext()) {
                JSONObject o = new JSONObject();
                o.put("seq", c.getLong(0));
                o.put("id", c.getString(1));
                o.put("t", c.getLong(2));
                o.put("k", c.getString(3) == null ? "" : c.getString(3));
                o.put("d", c.getString(4) == null ? "" : c.getString(4));
                out.put(o);
            }
        } catch (Throwable ignored) {
        } finally {
            if (c != null) c.close();
        }
        return out;
    }

    public synchronized int add(String room, JSONArray arr) {
        int n = 0;
        SQLiteDatabase db = getWritableDatabase();
        try {
            db.beginTransaction();
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.optJSONObject(i);
                if (o == null || o.optString("id").length() == 0) continue;
                ContentValues v = new ContentValues();
                v.put("room", room);
                v.put("id", o.optString("id"));
                v.put("t", o.optLong("t"));
                v.put("k", o.optString("k"));
                v.put("d", o.optString("d"));
                if (db.insertWithOnConflict("ev", null, v, SQLiteDatabase.CONFLICT_IGNORE) > 0) n++;
            }
            db.setTransactionSuccessful();
        } catch (Throwable ignored) {
        } finally {
            try {
                db.endTransaction();
            } catch (Throwable ignored) {
            }
        }
        return n;
    }

    public synchronized long maxSeq(String room) {
        Cursor c = null;
        try {
            c = getReadableDatabase().rawQuery("SELECT IFNULL(MAX(seq),0) FROM ev WHERE room=?", new String[]{room});
            if (c.moveToFirst()) return c.getLong(0);
        } catch (Throwable ignored) {
        } finally {
            if (c != null) c.close();
        }
        return 0;
    }

    public synchronized long count() {
        Cursor c = null;
        try {
            c = getReadableDatabase().rawQuery("SELECT COUNT(*) FROM ev", null);
            if (c.moveToFirst()) return c.getLong(0);
        } catch (Throwable ignored) {
        } finally {
            if (c != null) c.close();
        }
        return 0;
    }
}

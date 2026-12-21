package com.shengqing.couple;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.util.ArrayList;

import javax.crypto.SecretKey;

/** 同步：先推自己没上传的，再拉别人的。内容全部先加密再出门。 */
public class Net {

    public static final int BE_OFF = 0, BE_WORKER = 1, BE_SUPABASE = 2;

    public static class R {
        public boolean ok = false;
        public int pushed, pulled;
        public String msg = "";
    }

    public static R sync(Context ctx) {
        R r = new R();
        SharedPreferences sp = ctx.getSharedPreferences("cfg", 0);
        int be = sp.getInt("be", BE_WORKER);
        if (be == BE_OFF) {
            r.msg = "仅本机模式";
            return r;
        }
        String base = sp.getString("url", "").trim();
        String key = sp.getString("key", "").trim();
        if (base.isEmpty()) {
            r.msg = "还没填服务器地址";
            return r;
        }
        if (base.endsWith("/")) base = base.substring(0, base.length() - 1);
        SecretKey sk = Crypto.key(Cfg.KEY);
        String room = Crypto.room(Cfg.KEY);
        Store st = new Store(ctx);
        try {
            // ---------- 推（按体积分批，图片多也不会一次撑爆请求） ----------
            ArrayList<Store.Ev> pend = st.pending();
            JSONArray arr = new JSONArray();
            long bytes = 0;
            for (Store.Ev e : pend) {
                String enc = e.enc;
                if (enc == null) {
                    enc = Crypto.enc(sk, e.d);
                    if (enc == null) continue;
                    st.saveEnc(e.id, enc);
                }
                JSONObject o = new JSONObject();
                o.put("id", e.id);
                o.put("t", e.t);
                o.put("k", e.k);
                o.put("d", enc);
                arr.put(o);
                bytes += enc.length();
                if (arr.length() >= 30 || bytes > 480000) {
                    pushBatch(st, be, base, key, room, arr, r);
                    arr = new JSONArray();
                    bytes = 0;
                }
            }
            if (arr.length() > 0) pushBatch(st, be, base, key, room, arr, r);

            // ---------- 拉 ----------
            long since = st.cursor();
            for (int round = 0; round < 8; round++) {
                String txt;
                if (be == BE_WORKER) {
                    txt = http("GET", base + "/events?room=" + enc(room) + "&since=" + since, null, null, key);
                } else {
                    txt = http("GET", base + "/rest/v1/ev?room=eq." + enc(room) + "&seq=gt." + since
                            + "&select=seq,id,t,k,d&order=seq.asc&limit=500", null, key, key);
                }
                JSONArray events;
                long max = since;
                if (be == BE_WORKER) {
                    JSONObject o = new JSONObject(txt);
                    events = o.optJSONArray("events");
                } else {
                    events = new JSONArray(txt);
                }
                if (events == null || events.length() == 0) break;
                for (int i = 0; i < events.length(); i++) {
                    JSONObject e = events.getJSONObject(i);
                    String id = e.getString("id");
                    String d = e.optString("d", "");
                    String plain = Crypto.dec(sk, d);
                    st.putRemote(id, e.optLong("t"), e.optString("k", ""), plain, d);
                    max = Math.max(max, e.optLong("seq", max));
                    r.pulled++;
                }
                st.setCursor(max);
                since = max;
                if (events.length() < 500) break;
            }
            r.ok = true;
            r.msg = "推 " + r.pushed + " · 拉 " + r.pulled;
        } catch (Exception e) {
            r.msg = shortMsg(e);
        }
        return r;
    }

    private static void pushBatch(Store st, int be, String base, String key, String room, JSONArray arr, R r) throws Exception {
        if (be == BE_WORKER) {
            JSONObject body = new JSONObject();
            body.put("room", room);
            body.put("events", arr);
            http("POST", base + "/events", body.toString(), null, key);
        } else {
            JSONArray rows = new JSONArray();
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.getJSONObject(i);
                JSONObject row = new JSONObject();
                row.put("room", room);
                row.put("id", o.getString("id"));
                row.put("t", o.getLong("t"));
                row.put("k", o.getString("k"));
                row.put("d", o.getString("d"));
                rows.put(row);
            }
            http("POST", base + "/rest/v1/ev", rows.toString(), key, key);
        }
        for (int i = 0; i < arr.length(); i++) st.markPushed(arr.getJSONObject(i).getString("id"));
        r.pushed += arr.length();
    }

    private static String shortMsg(Exception e) {
        String m = e.getMessage();
        if (m == null) m = e.getClass().getSimpleName();
        if (m.length() > 160) m = m.substring(0, 160);
        return m;
    }

    private static String enc(String s) {
        try {
            return URLEncoder.encode(s, "UTF-8");
        } catch (Exception e) {
            return s;
        }
    }

    private static String http(String method, String url, String body, String apiKey, String bearer) throws IOException {
        HttpURLConnection cn = (HttpURLConnection) new URL(url).openConnection();
        cn.setRequestMethod(method);
        cn.setConnectTimeout(12000);
        cn.setReadTimeout(18000);
        cn.setRequestProperty("Content-Type", "application/json; charset=utf-8");
        cn.setRequestProperty("Accept", "application/json");
        if (apiKey != null && apiKey.length() > 0) cn.setRequestProperty("apikey", apiKey);
        if (bearer != null && bearer.length() > 0) cn.setRequestProperty("Authorization", "Bearer " + bearer);
        if (body != null) {
            cn.setDoOutput(true);
            OutputStream os = cn.getOutputStream();
            os.write(body.getBytes("UTF-8"));
            os.flush();
            os.close();
        }
        int code = cn.getResponseCode();
        InputStream is = (code >= 200 && code < 300) ? cn.getInputStream() : cn.getErrorStream();
        String txt = read(is);
        cn.disconnect();
        if (code < 200 || code >= 300) throw new IOException("HTTP " + code + " " + txt);
        return txt;
    }

    private static String read(InputStream is) throws IOException {
        if (is == null) return "";
        ByteArrayOutputStream bo = new ByteArrayOutputStream();
        byte[] buf = new byte[4096];
        int n;
        while ((n = is.read(buf)) > 0) bo.write(buf, 0, n);
        is.close();
        return new String(bo.toByteArray(), "UTF-8");
    }
}

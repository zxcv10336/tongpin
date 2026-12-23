package com.shengqing.couple;

import android.content.Context;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.URLDecoder;
import java.util.HashMap;

/**
 * 内置服务器：管理端那台手机自己就是服务器，不用买、不用注册。
 * 协议和 backend/server.js 完全一致，所以「Worker / Supabase / 内置」三选一随便换。
 */
public final class MiniServer {

    public static final int PORT = 8787;

    private static final Object LOCK = new Object();
    private static volatile ServerSocket ss;
    private static volatile boolean running;
    private static volatile int port = PORT;
    private static volatile long startedAt;
    private static volatile long hits;

    private MiniServer() {
    }

    public static boolean running() {
        return running;
    }

    public static int port() {
        return port;
    }

    public static long hits() {
        return hits;
    }

    public static long startedAt() {
        return startedAt;
    }

    /** 给另外两台手机用的地址（局域网）。 */
    public static String url() {
        String ip = Lan.ip();
        return "http://" + (ip == null ? "127.0.0.1" : ip) + ":" + port;
    }

    public static String localUrl() {
        return "http://127.0.0.1:" + port;
    }

    public static void start(final Context ctx) {
        synchronized (LOCK) {
            if (running) return;
            final Context app = ctx.getApplicationContext();
            running = true;
            new Thread(() -> {
                ServerSocket s = null;
                for (int i = 0; i < 4 && s == null; i++) {
                    try {
                        s = new ServerSocket(PORT + i);
                        port = PORT + i;
                    } catch (Throwable ignored) {
                        s = null;
                    }
                }
                if (s == null) {
                    running = false;
                    return;
                }
                ss = s;
                startedAt = System.currentTimeMillis();
                while (running) {
                    try {
                        final Socket cl = s.accept();
                        new Thread(() -> handle(app, cl), "tp-http").start();
                    } catch (Throwable t) {
                        if (!running) break;
                    }
                }
                running = false;
            }, "tp-server").start();
        }
    }

    public static void stop() {
        running = false;
        try {
            ServerSocket s = ss;
            if (s != null) s.close();
        } catch (Throwable ignored) {
        }
        ss = null;
    }

    public static void restart(Context c) {
        stop();
        try {
            Thread.sleep(120);
        } catch (Throwable ignored) {
        }
        start(c);
    }

    // ---------------------------------------------------------------- 处理一个请求

    private static void handle(Context app, Socket cl) {
        try {
            cl.setSoTimeout(20000);
            InputStream in = new BufferedInputStream(cl.getInputStream());
            String first = readLine(in);
            if (first == null || first.length() == 0) {
                cl.close();
                return;
            }
            long len = 0;
            String h;
            while ((h = readLine(in)) != null && h.length() > 0) {
                int i = h.indexOf(':');
                if (i <= 0) continue;
                if (h.substring(0, i).trim().equalsIgnoreCase("content-length")) {
                    try {
                        len = Long.parseLong(h.substring(i + 1).trim());
                    } catch (Throwable ignored) {
                    }
                }
            }
            int want = (int) Math.max(0, Math.min(len, 8L * 1024 * 1024));
            byte[] body = new byte[want];
            int off = 0;
            while (off < want) {
                int n = in.read(body, off, want - off);
                if (n < 0) break;
                off += n;
            }

            String[] parts = first.split(" ");
            String method = parts.length > 0 ? parts[0].toUpperCase() : "GET";
            String path = parts.length > 1 ? parts[1] : "/";
            String qs = "";
            int qi = path.indexOf('?');
            if (qi >= 0) {
                qs = path.substring(qi + 1);
                path = path.substring(0, qi);
            }
            HashMap<String, String> q = parse(qs);
            String payload = off > 0 ? new String(body, 0, off, "UTF-8") : "";

            hits++;
            SrvStore db = new SrvStore(app);

            if (method.equals("OPTIONS")) {
                send(cl, 200, "{}");
                return;
            }
            if (path.equals("/") || path.equals("/health")) {
                JSONObject o = new JSONObject();
                o.put("ok", true);
                o.put("events", db.count());
                o.put("now", System.currentTimeMillis());
                o.put("uptime", startedAt == 0 ? 0 : (System.currentTimeMillis() - startedAt) / 1000);
                send(cl, 200, o.toString());
                return;
            }
            if (path.equals("/events") && method.equals("GET")) {
                String room = q.get("room");
                if (room == null || room.length() == 0) {
                    send(cl, 400, "{\"error\":\"room required\"}");
                    return;
                }
                long since = 0;
                try {
                    since = Long.parseLong(q.get("since") == null ? "0" : q.get("since"));
                } catch (Throwable ignored) {
                }
                JSONArray list = db.list(room, since);
                long now = list.length() == 0 ? since : list.optJSONObject(list.length() - 1).optLong("seq");
                JSONObject o = new JSONObject();
                o.put("events", list);
                o.put("now", now);
                send(cl, 200, o.toString());
                return;
            }
            if (path.equals("/events") && method.equals("POST")) {
                JSONObject in1 = new JSONObject(payload.length() == 0 ? "{}" : payload);
                String room = in1.optString("room", "");
                if (room.length() == 0) {
                    send(cl, 400, "{\"error\":\"room required\"}");
                    return;
                }
                JSONArray arr = in1.optJSONArray("events");
                int n = arr == null ? 0 : db.add(room, arr);
                JSONObject o = new JSONObject();
                o.put("ok", true);
                o.put("n", n);
                o.put("now", db.maxSeq(room));
                send(cl, 200, o.toString());
                return;
            }
            send(cl, 404, "{\"error\":\"not found\"}");
        } catch (Throwable t) {
            try {
                send(cl, 500, "{\"error\":\"server\"}");
            } catch (Throwable ignored) {
            }
        } finally {
            try {
                cl.close();
            } catch (Throwable ignored) {
            }
        }
    }

    private static void send(Socket cl, int code, String body) throws Exception {
        byte[] b = body.getBytes("UTF-8");
        String head = "HTTP/1.1 " + code + " " + (code == 200 ? "OK" : code == 400 ? "Bad Request" : code == 404 ? "Not Found" : "Error") + "\r\n"
                + "Content-Type: application/json; charset=utf-8\r\n"
                + "Content-Length: " + b.length + "\r\n"
                + "Access-Control-Allow-Origin: *\r\n"
                + "Access-Control-Allow-Headers: *\r\n"
                + "Access-Control-Allow-Methods: GET,POST,OPTIONS\r\n"
                + "Cache-Control: no-store\r\n"
                + "Connection: close\r\n\r\n";
        OutputStream o = cl.getOutputStream();
        o.write(head.getBytes("UTF-8"));
        o.write(b);
        o.flush();
    }

    private static String readLine(InputStream in) {
        try {
            ByteArrayOutputStream bo = new ByteArrayOutputStream();
            int ch;
            while ((ch = in.read()) >= 0) {
                if (ch == '\n') break;
                if (ch != '\r') bo.write(ch);
                if (bo.size() > 8192) break;
            }
            if (ch < 0 && bo.size() == 0) return null;
            return new String(bo.toByteArray(), "UTF-8");
        } catch (Throwable t) {
            return null;
        }
    }

    private static HashMap<String, String> parse(String qs) {
        HashMap<String, String> m = new HashMap<>();
        if (qs == null || qs.length() == 0) return m;
        for (String kv : qs.split("&")) {
            int i = kv.indexOf('=');
            try {
                if (i < 0) {
                    m.put(URLDecoder.decode(kv, "UTF-8"), "");
                } else {
                    m.put(URLDecoder.decode(kv.substring(0, i), "UTF-8"), URLDecoder.decode(kv.substring(i + 1), "UTF-8"));
                }
            } catch (Throwable ignored) {
            }
        }
        return m;
    }
}

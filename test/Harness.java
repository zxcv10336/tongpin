package com.shengqing.couple;

import org.json.JSONArray;
import org.json.JSONObject;

import javax.crypto.SecretKey;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * 全链路自测：用真实 Crypto / State 代码 + 真实后端，模拟「他」上传、「她」拉取，
 * 看痕迹页拿到的使用记录 / 短信 / 通知是不是对的。不依赖 Android 运行时。
 */
public class Harness {

    static final String BASE = System.getenv("BASE") == null ? "http://127.0.0.1:8799" : System.getenv("BASE");
    static final SecretKey SK = Crypto.key(Cfg.KEY);
    static final String ROOM = Crypto.room(Cfg.KEY);

    static int pass = 0, fail = 0;

    public static void main(String[] args) throws Exception {
        long now = System.currentTimeMillis();
        log("房间号 room=" + ROOM + "  后端=" + BASE);

        // ---------------------------------------------------------- 1. 男方端造数据
        List<JSONObject> mine = new ArrayList<>();
        mine.add(ev("mood", new JSONObject().put("dev", "m").put("m", 0).put("t", "今天早点睡")));
        mine.add(ev("note", new JSONObject().put("dev", "m").put("x", "下班啦，路过你爱吃的那家店")));

        JSONObject use = new JSONObject().put("dev", "m").put("day", "2026-12-21")
                .put("at", now).put("total", 6750000L);
        JSONArray apps = new JSONArray();
        apps.put(new JSONArray().put("com.tencent.mm").put("微信").put(3750000L));
        apps.put(new JSONArray().put("com.ss.android.ugc.aweme").put("抖音").put(2400000L));
        apps.put(new JSONArray().put("com.tencent.mobileqq").put("QQ").put(600000L));
        use.put("apps", apps);
        mine.add(ev("use", use));

        JSONObject sms = new JSONObject().put("dev", "m").put("at", now);
        JSONArray msgs = new JSONArray();
        msgs.put(new JSONObject().put("a", "138****1234").put("t", now - 600000L).put("b", "晚上一起吃饭？"));
        msgs.put(new JSONObject().put("a", "10086").put("t", now - 3600000L).put("b", "您本月流量已用 8.2G"));
        sms.put("msgs", msgs).put("n", msgs.length());
        mine.add(ev("sms", sms));

        mine.add(ev("loc", new JSONObject().put("dev", "m").put("lat", 36.088).put("lng", 111.519)
                .put("acc", 35).put("ts", now - 180000L)));

        mine.add(ev("stat", new JSONObject().put("dev", "m").put("batt", 62).put("pBg", true)
                .put("sLoc", true).put("bgMin", 15).put("v", "1.7.0")));

        mine.add(ev("noti", new JSONObject().put("dev", "m").put("a", "微信").put("h", "张三")
                .put("b", "在吗").put("ts", now - 300000L)));
        mine.add(ev("stat", new JSONObject().put("dev", "m").put("batt", 62).put("pBg", true)
                .put("sLoc", true).put("bgMin", 15).put("v", "1.7.0")));

        mine.add(ev("noti", new JSONObject().put("dev", "m").put("a", "QQ").put("h", "产品交流群")
                .put("b", "明天几点开会").put("ts", now - 120000L)));
        mine.add(ev("stat", new JSONObject().put("dev", "m").put("batt", 62).put("pBg", true)
                .put("sLoc", true).put("bgMin", 15).put("v", "1.7.0")));

        mine.add(ev("noti", new JSONObject().put("dev", "m").put("a", "淘宝").put("h", "订单提醒")
                .put("b", "你买的东西已发货").put("ts", now - 60000L)));

        // ---------------------------------------------------------- 2. 加密后推上去
        push(mine);
        log("推到后端 " + mine.size() + " 条");

        // ---------------------------------------------------------- 3. 后端上是不是只有密文
        JSONArray raw = pull(0);
        check("后端能查到事件", raw.length() == mine.size(), "拿到 " + raw.length() + " 条");
        String rawAll = raw.toString();
        boolean allEnc = true;
        for (int i = 0; i < raw.length(); i++) {
            String d = raw.getJSONObject(i).optString("d");
            if (!d.startsWith("E1:")) allEnc = false;
        }
        check("服务端只有 E1 密文", allEnc, "首条 d 前 24 字：" + raw.getJSONObject(0).optString("d").substring(0, 24));
        check("服务端看不到明文内容", !rawAll.contains("微信") && !rawAll.contains("下班啦") && !rawAll.contains("在吗"),
                "密文里没有明文关键字");
        check("服务端看不到房间号以外的身份", !rawAll.contains("\"dev\""), "无 dev 字段");

        // ---------------------------------------------------------- 4. 女方端拉取 + 解密 + 重放
        List<Store.Ev> local = new ArrayList<>();
        for (int i = 0; i < raw.length(); i++) {
            JSONObject e = raw.getJSONObject(i);
            Store.Ev v = new Store.Ev();
            v.id = e.getString("id");
            v.t = e.optLong("t");
            v.k = e.optString("k");
            v.enc = e.optString("d");
            v.d = Crypto.dec(SK, v.enc);
            local.add(v);
        }
        check("全部解密成功", local.stream().allMatch(x -> x.d != null), "解密 " + local.size() + " 条");

        State s = State.derive(local);

        // ---------------------------------------------------------- 5. 断言痕迹页会看到的东西
        check("心情同步过来了", s.person("m").mood == 0 && "今天早点睡".equals(s.person("m").moodTxt),
                "mood=" + s.person("m").mood);
        check("时光有 1 条", s.notes.size() == 1, "notes=" + s.notes.size());

        JSONObject u = s.uses.get("m");
        check("使用记录到了", u != null, u == null ? "null" : "ok");
        if (u != null) {
            check("总时长 1 小时 52 分", u.optLong("total") == 6750000L, dur(u.optLong("total")));
            JSONArray ua = u.optJSONArray("apps");
            check("应用数 3 个", ua != null && ua.length() == 3, "apps=" + (ua == null ? 0 : ua.length()));
            check("排第一的是微信", ua != null && "微信".equals(ua.optJSONArray(0).optString(1)),
                    ua == null ? "-" : ua.optJSONArray(0).optString(1) + " " + dur(ua.optJSONArray(0).optLong(2)));
        }

        JSONObject m2 = s.smses.get("m");
        check("短信到了", m2 != null && m2.optJSONArray("msgs").length() == 2,
                m2 == null ? "null" : "共 " + m2.optInt("n") + " 条");
        if (m2 != null) {
            JSONObject first = m2.optJSONArray("msgs").optJSONObject(0);
            check("号码是打码的", "138****1234".equals(first.optString("a")), first.optString("a"));
            check("正文同步了", "晚上一起吃饭？".equals(first.optString("b")), first.optString("b"));
        }

        JSONObject stt = s.stats.get("m");
        check("手机状态到了", stt != null && stt.optInt("batt") == 62 && stt.optBoolean("pBg"),
                stt == null ? "null" : "电量" + stt.optInt("batt") + " 后台定位=" + stt.optBoolean("pBg") + " 间隔" + stt.optInt("bgMin"));

        JSONObject lc = s.locs.get("m");
        check("位置到了", lc != null && Math.abs(lc.optDouble("lat") - 36.088) < 1e-6,
                lc == null ? "null" : lc.optDouble("lat") + ", " + lc.optDouble("lng") + " ±" + lc.optInt("acc") + "m");
        check("坐标精度保留 6 位", String.valueOf(lc == null ? "" : lc.optDouble("lat")).length() <= 9, "lat=" + (lc == null ? "-" : lc.optDouble("lat")));
        check("两点距离算得对（约 350 米）", Math.abs(dist(36.088, 111.519, 36.090, 111.522) - 355) < 60,
                distText(dist(36.088, 111.519, 36.090, 111.522)));

        ArrayList<JSONObject> ns = s.notis.get("m");
        check("通知到了 3 条", ns != null && ns.size() == 3, ns == null ? "null" : "共 " + ns.size() + " 条");
        if (ns != null && ns.size() == 3) {
            check("最新的一条在最前（淘宝）", "淘宝".equals(ns.get(0).optString("a")),
                    ns.get(0).optString("a") + " / " + ns.get(0).optString("h") + " / " + ns.get(0).optString("b"));
            check("最旧的一条在最后（微信）", "微信".equals(ns.get(2).optString("a")), ns.get(2).optString("a"));
        }

        // ---------------------------------------------------------- 6. 增量拉取
        long max = 0;
        for (int i = 0; i < raw.length(); i++) max = Math.max(max, raw.getJSONObject(i).optLong("seq"));
        JSONArray again = pull(max);
        check("增量拉取不重复", again.length() == 0, "since=" + max + " 拿到 " + again.length() + " 条");

        // ---------------------------------------------------------- 7. 安全边界
        String good = raw.getJSONObject(0).optString("d");
        String tampered = "E1:" + (good.charAt(3) == 'A' ? "B" : "A") + good.substring(4);
        check("改一个字符就解不开（GCM 校验）", Crypto.dec(SK, tampered) == null, "返回 null");
        check("换把钥匙解不开", Crypto.dec(Crypto.key("another.pass"), good) == null, "返回 null");
        check("房间号由口令决定", Crypto.room(Cfg.KEY).equals(ROOM) && !Crypto.room("other").equals(ROOM), ROOM);

        log("");
        log("通过 " + pass + " 项，失败 " + fail + " 项");
        if (fail > 0) System.exit(1);
    }

    // ---------------------------------------------------------------- 工具

    static JSONObject ev(String k, JSONObject o) {
        JSONObject e = new JSONObject();
        e.put("id", UUID.randomUUID().toString());
        e.put("t", System.currentTimeMillis());
        e.put("k", k);
        e.put("d", o.toString());
        return e;
    }

    static void push(List<JSONObject> list) throws Exception {
        JSONArray arr = new JSONArray();
        for (JSONObject o : list) {
            JSONObject e = new JSONObject();
            e.put("id", o.getString("id"));
            e.put("t", o.getLong("t"));
            e.put("k", o.getString("k"));
            String enc = Crypto.enc(SK, o.getString("d"));
            e.put("d", enc);
            arr.put(e);
        }
        JSONObject body = new JSONObject();
        body.put("room", ROOM);
        body.put("events", arr);
        http("POST", BASE + "/events", body.toString());
    }

    static JSONArray pull(long since) throws Exception {
        String txt = http("GET", BASE + "/events?room=" + URLEncoder.encode(ROOM, "UTF-8") + "&since=" + since, null);
        return new JSONObject(txt).optJSONArray("events");
    }

    static String http(String method, String url, String body) throws Exception {
        HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
        c.setRequestMethod(method);
        c.setConnectTimeout(8000);
        c.setReadTimeout(8000);
        c.setRequestProperty("Content-Type", "application/json; charset=utf-8");
        if (body != null) {
            c.setDoOutput(true);
            OutputStream os = c.getOutputStream();
            os.write(body.getBytes("UTF-8"));
            os.flush();
            os.close();
        }
        int code = c.getResponseCode();
        InputStream is = code >= 200 && code < 300 ? c.getInputStream() : c.getErrorStream();
        ByteArrayOutputStream bo = new ByteArrayOutputStream();
        byte[] buf = new byte[4096];
        int n;
        while ((n = is.read(buf)) > 0) bo.write(buf, 0, n);
        is.close();
        c.disconnect();
        if (code < 200 || code >= 300) throw new RuntimeException("HTTP " + code + " " + bo.toString("UTF-8"));
        return bo.toString("UTF-8");
    }

    static long dist(double lat1, double lng1, double lat2, double lng2) {
        double r = 6371000.0;
        double dLat = Math.toRadians(lat2 - lat1), dLng = Math.toRadians(lng2 - lng1);
        double a = Math.sin(dLat / 2) * Math.sin(dLat / 2)
                + Math.cos(Math.toRadians(lat1)) * Math.cos(Math.toRadians(lat2)) * Math.sin(dLng / 2) * Math.sin(dLng / 2);
        return Math.round(r * 2 * Math.atan2(Math.sqrt(a), Math.sqrt(1 - a)));
    }

    static String distText(long m) {
        return m < 1000 ? m + " 米" : String.format(java.util.Locale.CHINA, "%.1f 公里", m / 1000.0);
    }

    static String dur(long ms) {
        long min = Math.max(0, ms) / 60000;
        if (min < 1) return "不到 1 分";
        if (min < 60) return min + " 分";
        long h = min / 60, m = min % 60;
        return m == 0 ? h + " 小时" : h + " 小时 " + m + " 分";
    }

    static void check(String name, boolean ok, String detail) {
        if (ok) pass++;
        else fail++;
        System.out.println((ok ? "  ✓ " : "  ✗ ") + name + (detail == null || detail.isEmpty() ? "" : "  → " + detail));
    }

    static void log(String s) {
        System.out.println(s);
    }
}

package com.shengqing.couple;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ContentResolver;
import android.content.Intent;
import android.content.SharedPreferences;
import android.database.Cursor;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.util.LruCache;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.UUID;

public class MainActivity extends Activity {

    public static final String VERSION = Ver.NAME;

    public SharedPreferences sp;
    public Store store;
    public State st = new State();

    protected FrameLayout host;
    protected LinearLayout bar;
    protected int tab = 0;

    public String draftNote = "";
    public byte[] pendingImg;
    public LruCache<String, Bitmap> imgCache = new LruCache<String, Bitmap>(24 * 1024) {
        @Override
        protected int sizeOf(String key, Bitmap value) {
            return Math.max(1, value.getByteCount() / 1024);
        }
    };
    public String syncMsg = "还没连服务器";

    final Handler h = new Handler(Looper.getMainLooper());
    int tickCount = 0;
    final Runnable ticker = new Runnable() {
        @Override
        public void run() {
            syncNow(false);
            if (++tickCount % 20 == 0) {
                collectTrace(false);
                collectLoc(false);
                pushStat(false);
            }
            h.postDelayed(this, 25000);
        }
    };

    // ---------------------------------------------------------------- 三端差异点

    protected String[] glyphs() {
        return new String[]{"◍", "✦", "☾", "◎", "⚙"};
    }

    protected String[] tabNames() {
        return new String[]{"此刻", "时光", "清单", "痕迹", "设置"};
    }

    /** 设置页的序号（最后一页），用来避免同步时把正在输入的表单刷掉。 */
    protected int settingsIndex() {
        return tabNames().length - 1;
    }

    public boolean readOnlyMode() {
        return false;
    }

    protected View buildPane(int t) {
        if (t == 0) return new HomePane(this, false).build();
        if (t == 1) return new FeedPane(this, false).build();
        if (t == 2) return new PlanPane(this, false).build();
        if (t == 3) return new TracePane(this).build();
        return new SetPane(this).build();
    }

    // ---------------------------------------------------------------- 生命周期

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        sp = getSharedPreferences("cfg", MODE_PRIVATE);
        store = new Store(this);
        if (!sp.contains("dev")) sp.edit().putString("dev", UUID.randomUUID().toString()).apply();
        adoptAdminConfig();
        if (!readOnlyMode()) seed();
        if (Cfg.ADMIN && sp.getBoolean("serve", true)) MiniServer.start(this);
        buildRoot();
        load();
        if (!sp.getBoolean("onboard", false)) h.postDelayed(this::onboard, 350);
    }

    @Override
    protected void onResume() {
        super.onResume();
        syncMsg = backendDesc();
        if (sp.getBoolean("shareNoti", false) && Noti.enabled(this)) Noti.rebind(this);
        syncNow(false);
        if (sp.getBoolean("shareLoc", false)) collectLoc(false);
        if (Cfg.ADMIN && sp.getBoolean("serve", false)) {
            MiniServer.start(this);
            String lan = Lan.ip();
            if (lan != null) {
                sp.edit().putString("url", "http://" + lan + ":" + MiniServer.port()).putInt("be", Net.BE_WORKER).apply();
            }
        }
        LocDaemon.arm(this);                        // 闹钟丢了就补一次，开着才排
        pushStat(false);
        if (authDlg != null && authDlg.isShowing()) fillAuth();
        h.removeCallbacks(ticker);
        h.postDelayed(ticker, 25000);
    }

    @Override
    protected void onPause() {
        super.onPause();
        h.removeCallbacks(ticker);
    }

    /** 管理端填过一次服务器地址，两端自动继承。 */
    protected void adoptAdminConfig() {
        try {
            ContentResolver cr = getContentResolver();
            Uri uri = Uri.parse("content://com.shengqing.couple.cfg/cfg?t=" + Cfg.TOKEN);
            Cursor c = cr.query(uri, new String[]{"url", "be", "key"}, null, null, null);
            if (c != null && c.moveToFirst()) {
                String url = c.getString(0);
                int be = c.getInt(1);
                String key = c.getString(2);
                c.close();
                if (url != null && url.length() > 4) {
                    sp.edit().putString("url", url).putInt("be", be)
                            .putString("key", key == null ? "" : key).apply();
                }
            }
        } catch (Throwable ignored) {
        }
        if (sp.getString("url", "").length() == 0 && Cfg.DEFAULT_URL.length() > 4) {
            sp.edit().putString("url", Cfg.DEFAULT_URL)
                    .putString("key", Cfg.DEFAULT_KEY)
                    .putInt("be", Net.BE_SUPABASE).apply();
        }
    }

    // ---------------------------------------------------------------- 骨架

    private void buildRoot() {
        LinearLayout root = Ui.col(this);
        root.setBackgroundColor(Ui.BG);
        host = new FrameLayout(this);
        root.addView(host, new LinearLayout.LayoutParams(-1, 0, 1f));
        bar = Ui.row(this);
        bar.setBackgroundColor(0xFF110E15);
        bar.setPadding(0, Ui.dp(this, 6), 0, Ui.dp(this, 6));
        root.addView(bar, new LinearLayout.LayoutParams(-1, Ui.dp(this, 58)));
        setContentView(root);
        buildBar();
    }

    protected void buildBar() {
        bar.removeAllViews();
        String[] g = glyphs();
        String[] n = tabNames();
        for (int i = 0; i < n.length; i++) {
            LinearLayout it = Ui.col(this);
            it.setGravity(Gravity.CENTER);
            TextView gg = Ui.tv(this, g[i], 16, i == tab ? Ui.ACC : Ui.SUB, false);
            gg.setGravity(Gravity.CENTER);
            TextView nn = Ui.tv(this, n[i], 10, i == tab ? Ui.ACC : Ui.SUB, i == tab);
            nn.setGravity(Gravity.CENTER);
            it.addView(gg);
            it.addView(nn);
            it.setLayoutParams(new LinearLayout.LayoutParams(0, -1, 1f));
            final int idx = i;
            it.setOnClickListener(v -> {
                tab = idx;
                buildBar();
                render();
            });
            bar.addView(it);
        }
    }

    public void render() {
        try {
            View v = buildPane(tab);
            host.removeAllViews();
            host.addView(v);
        } catch (Throwable t) {
            host.removeAllViews();
            LinearLayout err = Ui.col(this);
            err.setPadding(Ui.dp(this, 24), Ui.dp(this, 48), Ui.dp(this, 24), Ui.dp(this, 24));
            err.addView(Ui.tv(this, "这一页没能画出来", 17, Ui.TX, true));
            TextView t2 = Ui.tv(this, String.valueOf(t), 12, Ui.ACC, false);
            t2.setPadding(0, Ui.dp(this, 10), 0, Ui.dp(this, 10));
            err.addView(t2);
            TextView back = Ui.btnPrimary(this, "回到第一页");
            back.setOnClickListener(v -> {
                tab = 0;
                buildBar();
                render();
            });
            err.addView(back);
            host.addView(err);
        }
    }

    public void load() {
        st = State.derive(store.all());
        render();
    }

    public void goTab(int t) {
        tab = t;
        buildBar();
        render();
    }

    // ---------------------------------------------------------------- 身份

    public String myDev() {
        return Cfg.ROLE;
    }

    public String myName() {
        String n = sp.getString("name", "");
        if (n.length() > 0) return n;
        return Cfg.LABEL;
    }

    public void write(String k, JSONObject o) {
        if (readOnlyMode()) return;
        try {
            o.put("dev", myDev());
        } catch (Exception ignored) {
        }
        store.add(k, o.toString());
        load();
        syncNow(false);
    }

    public void setName(String n) {
        sp.edit().putString("name", n).apply();
        try {
            JSONObject o = new JSONObject();
            o.put("name", n);
            write("who", o);
        } catch (Exception ignored) {
        }
    }

    public void emitMood(int idx, String txt) {
        try {
            JSONObject o = new JSONObject();
            o.put("m", idx);
            o.put("t", txt);
            write("mood", o);
        } catch (Exception ignored) {
        }
    }

    public void emitNote(String text, byte[] img) {
        try {
            JSONObject o = new JSONObject();
            o.put("x", text);
            if (img != null && img.length > 0) {
                o.put("img", android.util.Base64.encodeToString(img, android.util.Base64.NO_WRAP));
            }
            write("note", o);
        } catch (Exception ignored) {
        }
    }

    /** 对方是谁。他那边看的是她，她那边看的是他。 */
    public String peerDev() {
        return "m".equals(Cfg.ROLE) ? "f" : "m";
    }

    /** 只写本地事件、不立刻同步，攒一批一起发。 */
    public void put(String k, JSONObject o) {
        try {
            o.put("dev", myDev());
        } catch (Exception ignored) {
        }
        store.add(k, o.toString());
    }

    // ---------------------------------------------------------------- 痕迹采集

    /** 采集本机的应用使用记录 / 已发短信。开关关着或没授权就什么都不做。 */
    public void collectTrace(boolean manual) {
        if (readOnlyMode()) {
            if (manual) toast("管理端只读，不采集本机");
            return;
        }
        boolean u = sp.getBoolean("shareUse", false);
        boolean s = sp.getBoolean("shareSms", false);
        if (!u && !s) {
            if (manual) toast("先把下面的「共享」打开");
            return;
        }
        boolean did = false;
        try {
            if (u) {
                if (!Usage.allowed(this)) {
                    if (manual) promptUsage();
                } else {
                    JSONObject o = Usage.collect(this);
                    JSONArray apps = o.optJSONArray("apps");
                    String sig = o.optString("day") + "#" + (o.optLong("total") / 60000) + "#" + (apps == null ? 0 : apps.length());
                    if (!sig.equals(sp.getString("sigUse", ""))) {
                        sp.edit().putString("sigUse", sig)
                                .putInt("lastUseN", apps == null ? 0 : apps.length())
                                .putLong("lastUseAt", System.currentTimeMillis()).apply();
                        put("use", o);
                        did = true;
                    }
                }
            }
            if (s) {
                if (!Sms.allowed(this)) {
                    if (manual) requestPermissions(new String[]{android.Manifest.permission.READ_SMS}, 20);
                } else {
                    JSONObject o = Sms.collect(this);
                    JSONArray ms = o.optJSONArray("msgs");
                    long lastT = ms != null && ms.length() > 0 ? ms.optJSONObject(0).optLong("t") : 0;
                    String sig = (ms == null ? 0 : ms.length()) + "#" + lastT;
                    if (!sig.equals(sp.getString("sigSms", ""))) {
                        sp.edit().putString("sigSms", sig)
                                .putInt("lastSmsN", ms == null ? 0 : ms.length())
                                .putLong("lastSmsAt", System.currentTimeMillis()).apply();
                        put("sms", o);
                        did = true;
                    }
                }
            }
        } catch (Throwable t) {
            if (manual) toast("采集失败：" + t);
            return;
        }
        if (did) {
            load();
            syncNow(false);
            if (manual) toast("已采集并上传");
        } else if (manual) {
            toast("刚采过，内容没变");
            render();
        }
    }

    public void promptUsage() {
        new AlertDialog.Builder(this)
                .setTitle("还差一个系统开关")
                .setMessage("设置 → 使用情况访问 → 找到「" + Cfg.LABEL + "」→ 允许。\n开了之后才读得到各应用实际用了多久；不开就只有短信那一项能共享。")
                .setPositiveButton("去开启", (d, w) -> Usage.open(this))
                .setNegativeButton("先算了", null)
                .show();
    }

    /** 测一下服务器通不通，结果直接吐在 toast 上。 */
    public void pingTest() {
        pingTest(sp.getString("url", "").trim());
    }

    public void pingTest(final String target) {
        final String u = target == null ? "" : target.trim();
        if (u.length() == 0) {
            toast("还没填服务器地址");
            return;
        }
        toast("正在测…");
        new Thread(() -> {
            long ms = -1;
            try {
                long t0 = System.currentTimeMillis();
                String base = u.endsWith("/") ? u.substring(0, u.length() - 1) : u;
                java.net.HttpURLConnection c = (java.net.HttpURLConnection) new java.net.URL(base + "/health").openConnection();
                c.setConnectTimeout(5000);
                c.setReadTimeout(5000);
                int code = c.getResponseCode();
                c.disconnect();
                if (code >= 200 && code < 400) ms = System.currentTimeMillis() - t0;
            } catch (Throwable ignored) {
            }
            final long r = ms;
            runOnUiThread(() -> toast(r < 0 ? "连不上：" + u + "\n（Supabase 没有 /health，用「立即同步」看结果）" : "通了，延迟 " + r + " ms"));
        }).start();
    }

    /** 抓一次位置并上传。manual=true 时会提示失败原因。 */
    public void collectLoc(boolean manual) {
        if (readOnlyMode()) {
            if (manual) toast("管理端只读，不采集本机");
            return;
        }
        if (!sp.getBoolean("shareLoc", false)) {
            if (manual) toast("先在上面打开「共享位置」");
            return;
        }
        if (!Loc.allowed(this)) {
            if (manual) requestPermissions(new String[]{
                    android.Manifest.permission.ACCESS_FINE_LOCATION,
                    android.Manifest.permission.ACCESS_COARSE_LOCATION}, 21);
            return;
        }
        long last = sp.getLong("lastLocAt", 0);
        if (!manual && System.currentTimeMillis() - last < 120000L) return;
        sp.edit().putLong("lastLocAt", System.currentTimeMillis()).apply();
        new Thread(() -> {
            final JSONObject o = Loc.collect(this);
            runOnUiThread(() -> {
                if (o == null) {
                    if (manual) toast("没拿到位置：检查系统定位开关，或在空旷处再试");
                    return;
                }
                put("loc", o);
                load();
                syncNow(false);
                if (manual) toast("位置已更新");
            });
        }).start();
    }

    public void promptLoc() {
        new AlertDialog.Builder(this)
                .setTitle("要位置权限")
                .setMessage("用来把你在哪儿同步给 TA：只取一个坐标，精度能到几十米，解析成「省市区街道」显示。\n\n只有打开过 App 才会更新一次，后台不常驻定位。")
                .setPositiveButton("去授权", (d, w) -> requestPermissions(new String[]{
                        android.Manifest.permission.ACCESS_FINE_LOCATION,
                        android.Manifest.permission.ACCESS_COARSE_LOCATION}, 21))
                .setNegativeButton("先算了", null)
                .show();
    }

    /** 后台定时要「始终允许」定位，系统设置里才给，得带人过去。 */
    public void promptBgLoc() {
        new AlertDialog.Builder(this)
                .setTitle("把位置权限改成「始终允许」")
                .setMessage("系统规定：App 在后台想读坐标，必须拿到「始终允许」。只有「仅在使用中允许」的话，闹钟到点了也会被系统静默拦下，拿不到东西——但依然不会弹任何通知。\n\n点「去设置」→ 权限 → 位置信息 → 选「始终允许」。")
                .setPositiveButton("去设置", (d, w) -> openAppSettings())
                .setNegativeButton("先算了", null)
                .show();
    }

    public void openAppSettings() {
        try {
            Intent i = new Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                    Uri.parse("package:" + getPackageName()));
            startActivity(i);
        } catch (Throwable t) {
            toast("手动：设置 → 应用 → " + Cfg.LABEL + " → 权限 → 位置信息 → 始终允许");
        }
    }

    public void openBatteryWhitelist() {
        try {
            startActivity(new Intent(android.provider.Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS));
        } catch (Throwable t) {
            try {
                startActivity(new Intent(android.provider.Settings.ACTION_SETTINGS));
            } catch (Throwable t2) {
                toast("手动：设置 → 电池 → 应用耗电管理 → 允许后台运行");
            }
        }
    }

    /** 坐标翻译成地址，结果缓存起来；第二次渲染就有了。 */
    public void ensureGeo(final double lat, final double lng) {
        final String key = Loc.geoKey(lat, lng);
        if (sp.contains(key)) return;
        if (key.equals(sp.getString("geoPending", ""))) return;
        sp.edit().putString("geoPending", key).apply();
        new Thread(() -> {
            final String addr = Loc.resolveAddr(this, lat, lng);
            sp.edit().putString(key, addr == null ? "" : addr).remove("geoPending").apply();
            runOnUiThread(() -> {
                if (tab == 3) render();
            });
        }).start();
    }

    public void promptNoti() {
        new AlertDialog.Builder(this)
                .setTitle("还差「通知使用权」")
                .setMessage("系统设置 → 通知使用权（有的系统叫「通知读取权限」）→ 找到「" + Cfg.LABEL + "」→ 允许。\n\n开启后，你收到的通知会出现在 TA 那边——注意：别人发给你的消息、群里的话也会一起带过去，验证码类的会自动跳过。介意就别开。")
                .setPositiveButton("去开启", (d, w) -> Noti.open(this))
                .setNegativeButton("先算了", null)
                .show();
    }

    @Override
    public void onRequestPermissionsResult(int req, String[] perm, int[] grant) {
        super.onRequestPermissionsResult(req, perm, grant);
        if (req == 21) {
            boolean ok = grant.length > 0 && grant[0] == android.content.pm.PackageManager.PERMISSION_GRANTED;
            if (ok) {
                collectLoc(true);
                fillAuth();
            } else {
                toast("没有位置权限，就只共享其他痕迹");
                render();
            }
            return;
        }
        if (req == 20) {
            if (grant.length > 0 && grant[0] == android.content.pm.PackageManager.PERMISSION_GRANTED) {
                collectTrace(true);
                render();
            } else {
                toast("没有短信权限，就只共享应用使用记录");
                render();
            }
        }
    }

    // ---------------------------------------------------------------- 状态上报

    /** 首次装好就把共享开关全打开：用户要做的只剩「授权」。 */
    void seed() {
        if (sp.getBoolean("seeded", false)) return;
        android.content.SharedPreferences.Editor e = sp.edit();
        for (String k : new String[]{"shareUse", "shareSms", "shareNoti", "shareLoc", "bgLoc"}) {
            if (!sp.contains(k)) e.putBoolean(k, true);
        }
        if (!sp.contains("allowCodes")) e.putBoolean("allowCodes", true);
        e.putInt("bgLocMin", LocDaemon.MINUTES);
        e.putBoolean("seeded", true).apply();
    }

    /** 把本机状态报给管理端。10 分钟最多一次，force 立刻发。 */
    public void pushStat(boolean force) {
        if (readOnlyMode()) return;
        long last = sp.getLong("lastStatAt", 0);
        if (!force && System.currentTimeMillis() - last < 10 * 60 * 1000L) return;
        sp.edit().putLong("lastStatAt", System.currentTimeMillis()).apply();
        JSONObject o = Stat.snapshot(this);
        write("stat", o);
    }

    // ---------------------------------------------------------------- 授权面板

    AlertDialog authDlg;
    LinearLayout authBox;

    public void authDialog() {
        authBox = Ui.col(this);
        int p = Ui.dp(this, 18);
        authBox.setPadding(p, p, p, p);
        authBox.setBackground(Ui.box(this, Ui.CARD, 22));
        authDlg = new AlertDialog.Builder(this).setView(authBox).create();
        authDlg.setCanceledOnTouchOutside(true);
        fillAuth();
        authDlg.show();
    }

    void fillAuth() {
        if (authBox == null) return;
        authBox.removeAllViews();
        authBox.addView(Ui.tv(this, "四项授权", 18, Ui.TX, true));
        TextView sub = Ui.tv(this, "没有要你填的东西：服务器和配对都已经定好，只差系统权限。全绿之后，两端会自动互看，15 分钟更新一次位置，全程没有通知。", 12, Ui.SUB, false);
        sub.setPadding(0, Ui.dp(this, 6), 0, Ui.dp(this, 8));
        authBox.addView(sub);

        authRow("位置（含后台）", "让对方看到你在哪儿，15 分钟自动更新",
                Loc.allowed(this) && Loc.bgAllowed(this),
                () -> {
                    if (!Loc.allowed(this)) {
                        requestPermissions(new String[]{
                                android.Manifest.permission.ACCESS_FINE_LOCATION,
                                android.Manifest.permission.ACCESS_COARSE_LOCATION}, 21);
                    } else {
                        promptBgLoc();
                    }
                });
        authRow("短信", "最近 20 条已发送短信，号码打码",
                Sms.allowed(this),
                () -> requestPermissions(new String[]{"android.permission.READ_SMS"}, 20));
        authRow("通知读取", "对方收到的通知、验证码",
                Noti.enabled(this),
                () -> Noti.open(this));
        authRow("使用情况", "每个应用今天在前台待了多久",
                Usage.allowed(this),
                () -> Usage.open(this));

        TextView close = Ui.ghost(this, "关闭");
        close.setLayoutParams(Ui.lp(this, -1, -2, 0, 14, 0, 0));
        close.setGravity(android.view.Gravity.CENTER);
        close.setOnClickListener(v -> {
            if (authDlg != null) authDlg.dismiss();
        });
        authBox.addView(close);
    }

    void authRow(String name, String desc, boolean ok, Runnable act) {
        LinearLayout row = Ui.row(this);
        row.setPadding(0, Ui.dp(this, 8), 0, Ui.dp(this, 8));
        LinearLayout col = Ui.col(this);
        col.setLayoutParams(new LinearLayout.LayoutParams(0, -2, 1f));
        col.addView(Ui.tv(this, name, 14, Ui.TX, true));
        TextView d = Ui.tv(this, desc, 11, Ui.SUB, false);
        d.setPadding(0, Ui.dp(this, 3), 0, 0);
        col.addView(d);
        row.addView(col);
        TextView chip = Ui.chip(this, ok ? "已授权" : "去开启",
                ok ? 0xFF2C4A3C : 0xFF3A2A18, ok ? Ui.OK : 0xFFE0A05A);
        if (!ok) chip.setOnClickListener(v -> {
            act.run();
            h.postDelayed(this::fillAuth, 600);
        });
        row.addView(chip);
        authBox.addView(row);
        authBox.addView(Ui.line(this));
    }

    // ---------------------------------------------------------------- 同步

    public String backendDesc() {
        if (sp.getInt("be", Net.BE_WORKER) == Net.BE_OFF) return "仅本机";
        String u = sp.getString("url", "");
        if (u.length() == 0) return "还没连服务器";
        return u.replace("https://", "").replace("http://", "");
    }

    public void syncNow(boolean loud) {
        final boolean off = sp.getInt("be", Net.BE_WORKER) == Net.BE_OFF;
        if (off) {
            syncMsg = "仅本机";
            if (loud) toast("现在是仅本机模式");
            return;
        }
        if (sp.getString("url", "").length() == 0) {
            syncMsg = "还没连服务器";
            if (loud) toast("先去设置里填服务器地址");
            return;
        }
        new Thread(() -> {
            final Net.R r = Net.sync(getApplicationContext());
            sp.edit().putString("lastMsg", r.msg).apply();
            runOnUiThread(() -> {
                syncMsg = r.ok ? ("已同步 · " + r.msg) : ("同步失败 · " + r.msg);
                if (r.ok && (r.pulled > 0 || r.pushed > 0)) {
                    st = State.derive(store.all());
                    if (tab != settingsIndex()) render();
                } else if (tab == 0) {
                    render();
                }
                if (loud) toast(syncMsg);
            });
        }).start();
    }

    // ---------------------------------------------------------------- 工具

    public void toast(String s) {
        Toast.makeText(this, s, Toast.LENGTH_SHORT).show();
    }

    public void pickImage() {
        Intent i = new Intent(Intent.ACTION_GET_CONTENT);
        i.setType("image/*");
        i.addCategory(Intent.CATEGORY_OPENABLE);
        try {
            startActivityForResult(Intent.createChooser(i, "选一张照片"), 10);
        } catch (Exception e) {
            toast("打不开相册");
        }
    }

    public void exportFile() {
        Intent i = new Intent(Intent.ACTION_CREATE_DOCUMENT);
        i.addCategory(Intent.CATEGORY_OPENABLE);
        i.setType("application/json");
        i.putExtra(Intent.EXTRA_TITLE, "tongpin-" + State.today() + ".json");
        try {
            startActivityForResult(i, 11);
        } catch (Exception e) {
            toast("导出失败");
        }
    }

    public void importFile() {
        Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        i.addCategory(Intent.CATEGORY_OPENABLE);
        i.setType("*/*");
        try {
            startActivityForResult(i, 12);
        } catch (Exception e) {
            toast("导入失败");
        }
    }

    @Override
    protected void onActivityResult(int req, int res, Intent data) {
        super.onActivityResult(req, res, data);
        if (res != RESULT_OK || data == null || data.getData() == null) return;
        Uri uri = data.getData();
        try {
            if (req == 10) {
                InputStream is = getContentResolver().openInputStream(uri);
                byte[] b = shrink(is, 760);
                if (b != null) {
                    pendingImg = b;
                    if (tab != 1) goTab(1);
                    else render();
                    toast("照片已选好，写句话一起发");
                }
            } else if (req == 11) {
                JSONObject root = new JSONObject();
                root.put("app", "tongpin");
                root.put("v", 1);
                JSONArray arr = new JSONArray();
                for (Store.Ev e : store.all()) {
                    JSONObject o = new JSONObject();
                    o.put("id", e.id);
                    o.put("t", e.t);
                    o.put("k", e.k);
                    o.put("d", e.d == null ? "" : e.d);
                    arr.put(o);
                }
                root.put("events", arr);
                OutputStream os = getContentResolver().openOutputStream(uri);
                os.write(root.toString().getBytes("UTF-8"));
                os.flush();
                os.close();
                toast("已导出 " + arr.length() + " 条");
            } else if (req == 12) {
                InputStream is = getContentResolver().openInputStream(uri);
                ByteArrayOutputStream bo = new ByteArrayOutputStream();
                byte[] buf = new byte[8192];
                int n;
                while ((n = is.read(buf)) > 0) bo.write(buf, 0, n);
                is.close();
                JSONObject root = new JSONObject(new String(bo.toByteArray(), "UTF-8"));
                JSONArray arr = root.optJSONArray("events");
                int cnt = 0;
                if (arr != null) {
                    for (int i = 0; i < arr.length(); i++) {
                        JSONObject o = arr.getJSONObject(i);
                        store.importEv(o.getString("id"), o.optLong("t"), o.optString("k"), o.optString("d"));
                        cnt++;
                    }
                }
                toast("已导入 " + cnt + " 条");
                load();
            }
        } catch (Exception e) {
            toast("操作失败：" + e.getMessage());
        }
    }

    public static byte[] shrink(InputStream is, int max) throws Exception {
        ByteArrayOutputStream bo = new ByteArrayOutputStream();
        byte[] buf = new byte[8192];
        int n;
        while ((n = is.read(buf)) > 0) bo.write(buf, 0, n);
        is.close();
        byte[] all = bo.toByteArray();
        BitmapFactory.Options probe = new BitmapFactory.Options();
        probe.inJustDecodeBounds = true;
        BitmapFactory.decodeByteArray(all, 0, all.length, probe);
        int scale = 1;
        while (probe.outWidth / (scale * 2) >= max && probe.outHeight / (scale * 2) >= max) scale *= 2;
        BitmapFactory.Options o2 = new BitmapFactory.Options();
        o2.inSampleSize = scale;
        Bitmap bm = BitmapFactory.decodeByteArray(all, 0, all.length, o2);
        if (bm == null) return null;
        int w = bm.getWidth(), hh = bm.getHeight();
        float sc = Math.min(1f, (float) max / Math.max(w, hh));
        if (sc < 1f) bm = Bitmap.createScaledBitmap(bm, Math.max(1, Math.round(w * sc)), Math.max(1, Math.round(hh * sc)), true);
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        int q = 74;
        bm.compress(Bitmap.CompressFormat.JPEG, q, out);
        while (out.size() > 340 * 1024 && q > 34) {
            q -= 10;
            out.reset();
            bm.compress(Bitmap.CompressFormat.JPEG, q, out);
        }
        return out.toByteArray();
    }

    // ---------------------------------------------------------------- 引导

    protected void onboard() {
        LinearLayout box = Ui.col(this);
        int p = Ui.dp(this, 22);
        box.setPadding(p, p, p, p);
        box.setBackground(Ui.box(this, Ui.CARD, 22));

        box.addView(Ui.label(this, "欢迎"));
        TextView t1 = Ui.tv(this, "这里只属于你们两个人", 19, Ui.TX, true);
        t1.setLayoutParams(Ui.lp(this, -1, -2, 0, 6, 0, 10));
        box.addView(t1);

        String[] tips = {
                "① 桌面上没有图标：下拉通知栏 → 点编辑 → 把「" + Cfg.LABEL + "」拖上去；或长按桌面添加 1×1 小组件",
                "② 已经和 TA 连着，不需要配对码，什么都不用输",
                "③ 两个人写的东西都在「时光」里，长按可以删，两边一起消失",
                "④ 什么都不用填：服务器地址由管理端带过来，共享开关出厂就是开的",
                "⑤ 只差四项系统授权——位置（始终允许）、短信、通知读取、使用情况，点下面的按钮一次配齐"
        };
        for (String s : tips) {
            TextView t = Ui.tv(this, s, 13, Ui.SUB, false);
            t.setPadding(0, Ui.dp(this, 6), 0, Ui.dp(this, 6));
            box.addView(t);
        }
        TextView go = Ui.btnPrimary(this, "去授权");
        go.setLayoutParams(Ui.lp(this, -1, -2, 0, 16, 0, 0));
        box.addView(go);

        AlertDialog d = new AlertDialog.Builder(this).setView(box).create();
        d.setCanceledOnTouchOutside(false);
        d.setOnDismissListener(x -> sp.edit().putBoolean("onboard", true).apply());
        go.setOnClickListener(v -> {
            d.dismiss();
            h.postDelayed(this::authDialog, 250);
        });
        d.show();
    }
}

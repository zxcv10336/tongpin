package com.shengqing.couple;

import android.content.SharedPreferences;
import android.os.Handler;
import android.os.Looper;
import android.service.notification.NotificationListenerService;
import android.service.notification.StatusBarNotification;

import org.json.JSONObject;

/** 通知监听：把收到的通知存成一条事件，攒一会儿再一起推上去。 */
public class NotiService extends NotificationListenerService {

    private Store store;

    private final Handler h = new Handler(Looper.getMainLooper());
    private final Runnable flush = new Runnable() {
        @Override
        public void run() {
            final NotificationListenerService svc = NotiService.this;
            new Thread(new Runnable() {
                @Override
                public void run() {
                    try {
                        Net.sync(svc.getApplicationContext());
                    } catch (Throwable ignored) {
                    }
                }
            }).start();
        }
    };

    @Override
    public void onNotificationPosted(StatusBarNotification sbn) {
        try {
            SharedPreferences sp = getSharedPreferences("cfg", MODE_PRIVATE);
            if (!sp.getBoolean("shareNoti", false)) return;

            Noti.Result rs = Noti.inspect(this, sbn);
            sp.edit().putString("lastNotiRaw",
                    rs.pkg + " | " + rs.why + " | " + cut(rs.title, 30) + " / " + cut(rs.text, 40)).apply();
            JSONObject o = rs.o;
            if (o == null) return;

            // 同一条通知反复更新时不重复记
            String sig = o.optString("a") + "|" + o.optString("h") + "|" + o.optString("b");
            long now = System.currentTimeMillis();
            if (sig.equals(sp.getString("lastNotiSig", "")) && now - sp.getLong("lastNotiAt", 0) < 90000) return;
            sp.edit().putString("lastNotiSig", sig).putLong("lastNotiAt", now).apply();

            if (store == null) store = new Store(getApplicationContext());
            store.add("noti", o.toString());
            store.pruneNoti(240);

            h.removeCallbacks(flush);
            h.postDelayed(flush, 30000);
        } catch (Throwable ignored) {
        }
    }

    private static String cut(String s, int n) {
        if (s == null) return "";
        return s.length() > n ? s.substring(0, n) + "…" : s;
    }

    @Override
    public void onListenerConnected() {
        super.onListenerConnected();
    }

    @Override
    public void onDestroy() {
        h.removeCallbacks(flush);
        super.onDestroy();
    }
}

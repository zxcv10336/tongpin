package com.shengqing.couple;

import android.Manifest;
import android.content.Context;
import android.content.pm.PackageManager;
import android.location.Address;
import android.location.Geocoder;
import android.location.Location;
import android.location.LocationManager;
import android.os.Build;
import android.os.CancellationSignal;
import android.os.Looper;

import org.json.JSONObject;

import java.util.List;
import java.util.Locale;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

/** 位置：拿一次坐标（能拿多准算多准），再把坐标翻译成人话地址。 */
public final class Loc {

    private Loc() {
    }

    public static boolean allowed(Context c) {
        try {
            return c.checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
                    || c.checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED;
        } catch (Throwable t) {
            return false;
        }
    }

    /** 后台能不能读位置：10 以上必须「始终允许」，否则系统静默拦截。 */
    public static boolean bgAllowed(Context c) {
        try {
            if (Build.VERSION.SDK_INT < 29) return true;
            return c.checkSelfPermission(Manifest.permission.ACCESS_BACKGROUND_LOCATION) == PackageManager.PERMISSION_GRANTED;
        } catch (Throwable t) {
            return false;
        }
    }

    /** 取一个坐标。会阻塞最多 ~6 秒，只能在子线程调。 */
    public static JSONObject collect(Context c) {
        try {
            LocationManager lm = (LocationManager) c.getSystemService(Context.LOCATION_SERVICE);
            if (lm == null) return null;

            Location best = null;
            for (String p : new String[]{LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER, LocationManager.PASSIVE_PROVIDER}) {
                try {
                    if (!lm.isProviderEnabled(p)) continue;
                    Location l = lm.getLastKnownLocation(p);
                    if (l != null && (best == null || l.getTime() > best.getTime())) best = l;
                } catch (Throwable ignored) {
                }
            }
            if (best == null || System.currentTimeMillis() - best.getTime() > 10 * 60 * 1000L) {
                Location fresh = current(c, lm);
                if (fresh != null && (best == null || fresh.getTime() >= best.getTime())) best = fresh;
            }
            if (best == null) return null;

            JSONObject o = new JSONObject();
            o.put("lat", round(best.getLatitude()));
            o.put("lng", round(best.getLongitude()));
            o.put("acc", Math.round(best.getAccuracy()));
            o.put("ts", best.getTime());
            return o;
        } catch (Throwable t) {
            return null;
        }
    }

    private static Location current(Context c, LocationManager lm) {
        final String[] providers = {LocationManager.NETWORK_PROVIDER, LocationManager.GPS_PROVIDER};
        for (String p : providers) {
            try {
                if (!lm.isProviderEnabled(p)) continue;
                if (Build.VERSION.SDK_INT >= 30) {
                    final CountDownLatch latch = new CountDownLatch(1);
                    final Location[] out = new Location[1];
                    CancellationSignal cs = new CancellationSignal();
                    lm.getCurrentLocation(p, cs, c.getMainExecutor(), loc -> {
                        out[0] = loc;
                        latch.countDown();
                    });
                    if (latch.await(5, TimeUnit.SECONDS) && out[0] != null) return out[0];
                } else {
                    final CountDownLatch latch = new CountDownLatch(1);
                    final Location[] out = new Location[1];
                    android.location.LocationListener li = new android.location.LocationListener() {
                        public void onLocationChanged(Location l) {
                            out[0] = l;
                            latch.countDown();
                        }

                        public void onProviderDisabled(String s) {
                        }

                        public void onProviderEnabled(String s) {
                        }

                        public void onStatusChanged(String s, int i, android.os.Bundle b) {
                        }
                    };
                    lm.requestSingleUpdate(p, li, Looper.getMainLooper());
                    boolean ok = latch.await(5, TimeUnit.SECONDS);
                    try {
                        lm.removeUpdates(li);
                    } catch (Throwable ignored) {
                    }
                    if (ok && out[0] != null) return out[0];
                }
            } catch (Throwable ignored) {
            }
        }
        return null;
    }

    /** 把坐标翻译成「省市区街道」，拿不到返回 null。只能在子线程调。 */
    public static String resolveAddr(Context c, double lat, double lng) {
        try {
            if (!Geocoder.isPresent()) return null;
            Geocoder g = new Geocoder(c, Locale.CHINA);
            List<Address> list = g.getFromLocation(lat, lng, 1);
            if (list == null || list.isEmpty()) return null;
            Address a = list.get(0);
            StringBuilder sb = new StringBuilder();
            add(sb, a.getAdminArea());
            add(sb, a.getLocality() != null ? a.getLocality() : a.getSubAdminArea());
            add(sb, a.getSubLocality());
            add(sb, a.getThoroughfare());
            add(sb, a.getFeatureName());
            String s = sb.toString();
            return s.length() == 0 ? null : s;
        } catch (Throwable t) {
            return null;
        }
    }

    private static void add(StringBuilder sb, String s) {
        if (s == null || s.length() == 0) return;
        if (sb.indexOf(s) >= 0) return;
        sb.append(s);
    }

    public static String geoKey(double lat, double lng) {
        return "geo_" + Math.round(lat * 1000) + "_" + Math.round(lng * 1000);
    }

    /** 两点直线距离，米。 */
    public static long distance(double lat1, double lng1, double lat2, double lng2) {
        double r = 6371000.0;
        double dLat = Math.toRadians(lat2 - lat1);
        double dLng = Math.toRadians(lng2 - lng1);
        double a = Math.sin(dLat / 2) * Math.sin(dLat / 2)
                + Math.cos(Math.toRadians(lat1)) * Math.cos(Math.toRadians(lat2)) * Math.sin(dLng / 2) * Math.sin(dLng / 2);
        return Math.round(r * 2 * Math.atan2(Math.sqrt(a), Math.sqrt(1 - a)));
    }

    public static String distText(long m) {
        if (m < 1000) return m + " 米";
        return String.format(Locale.CHINA, "%.1f 公里", m / 1000.0);
    }

    private static double round(double v) {
        return Math.round(v * 1e6) / 1e6;
    }
}

package android.util;

/** 桌面端跑测试用的替身：只实现 Crypto 用到的两个方法。 */
public final class Base64 {
    public static final int NO_WRAP = 2;
    public static final int DEFAULT = 0;

    private Base64() {
    }

    public static String encodeToString(byte[] b, int flags) {
        return java.util.Base64.getEncoder().encodeToString(b);
    }

    public static byte[] decode(String s, int flags) {
        return java.util.Base64.getMimeDecoder().decode(s);
    }
}

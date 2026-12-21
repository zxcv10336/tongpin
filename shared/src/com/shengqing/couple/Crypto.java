package com.shengqing.couple;

import android.util.Base64;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import javax.crypto.Cipher;
import javax.crypto.SecretKey;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.PBEKeySpec;
import javax.crypto.spec.SecretKeySpec;

/** 暗号 → 房间号 + 加密钥匙。服务器只知道房间号，看不到任何明文。 */
public final class Crypto {
    private static final byte[] SALT = "tongpin.couple.v1".getBytes(StandardCharsets.UTF_8);

    private Crypto() {}

    public static SecretKey key(String pass) {
        if (pass == null || pass.trim().length() < 4) return null;
        try {
            PBEKeySpec spec = new PBEKeySpec(pass.trim().toCharArray(), SALT, 60000, 256);
            SecretKeyFactory f = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256");
            byte[] k = f.generateSecret(spec).getEncoded();
            return new SecretKeySpec(k, "AES");
        } catch (Exception e) {
            return null;
        }
    }

    public static String enc(SecretKey k, String plain) {
        if (k == null) return plain;
        try {
            byte[] iv = new byte[12];
            new SecureRandom().nextBytes(iv);
            Cipher c = Cipher.getInstance("AES/GCM/NoPadding");
            c.init(Cipher.ENCRYPT_MODE, k, new GCMParameterSpec(128, iv));
            byte[] ct = c.doFinal(plain.getBytes(StandardCharsets.UTF_8));
            byte[] out = new byte[12 + ct.length];
            System.arraycopy(iv, 0, out, 0, 12);
            System.arraycopy(ct, 0, out, 12, ct.length);
            return "E1:" + Base64.encodeToString(out, Base64.NO_WRAP);
        } catch (Exception e) {
            return null;
        }
    }

    public static String dec(SecretKey k, String body) {
        if (body == null) return null;
        if (!body.startsWith("E1:")) return body;
        if (k == null) return null;
        try {
            byte[] in = Base64.decode(body.substring(3), Base64.NO_WRAP);
            Cipher c = Cipher.getInstance("AES/GCM/NoPadding");
            c.init(Cipher.DECRYPT_MODE, k, new GCMParameterSpec(128, in, 0, 12));
            return new String(c.doFinal(in, 12, in.length - 12), StandardCharsets.UTF_8);
        } catch (Exception e) {
            return null;
        }
    }

    public static String room(String pass) {
        String p = (pass == null ? "" : pass.trim());
        return sha256("room|" + p).substring(0, 24);
    }

    public static String sha256(String s) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] d = md.digest(s.getBytes(StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder();
            for (byte b : d) sb.append(String.format("%02x", b));
            return sb.toString();
        } catch (Exception e) {
            return "000000000000000000000000";
        }
    }

    private static final String ABC = "abcdefghjkmnpqrstuvwxyz23456789";

    public static String randomPass(int n) {
        SecureRandom r = new SecureRandom();
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < n; i++) sb.append(ABC.charAt(r.nextInt(ABC.length())));
        return sb.toString();
    }
}

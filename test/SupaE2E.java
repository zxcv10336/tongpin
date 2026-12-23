import com.shengqing.couple.Cfg;
import com.shengqing.couple.Crypto;

import org.json.JSONArray;
import org.json.JSONObject;

import java.nio.file.Files;
import java.nio.file.Paths;

/** 用真实 Crypto 配合 curl 打真实 Supabase：enc 出密文，dec 校验解密。 */
public class SupaE2E {

    public static void main(String[] a) throws Exception {
        javax.crypto.SecretKey sk = Crypto.key(Cfg.KEY);
        String room = Crypto.room(Cfg.KEY);
        if (a[0].equals("enc")) {
            String plain = "{\"dev\":\"m\",\"lat\":36.088123,\"lng\":111.519456,\"acc\":35,\"ts\":" + System.currentTimeMillis() + "}";
            String enc = Crypto.enc(sk, plain);
            Files.write(Paths.get("/tmp/e2e_room.txt"), room.getBytes("UTF-8"));
            Files.write(Paths.get("/tmp/e2e_enc.txt"), enc.getBytes("UTF-8"));
            System.out.println("房间号 " + room);
            System.out.println("密文 " + enc.substring(0, Math.min(30, enc.length())) + "…（长 " + enc.length() + "）");
        } else {
            String txt = new String(Files.readAllBytes(Paths.get(a[1])), "UTF-8");
            String id = a[2];
            JSONArray list = new JSONArray(txt);
            String back = null;
            for (int i = 0; i < list.length(); i++) {
                JSONObject o = list.getJSONObject(i);
                if (id.equals(o.optString("id"))) back = o.optString("d");
            }
            if (back == null) {
                System.out.println("❌ 没拉到 id=" + id);
                System.exit(1);
            }
            String dec = Crypto.dec(sk, back);
            System.out.println("拉回密文 " + back.substring(0, Math.min(24, back.length())) + "…");
            System.out.println("解密明文 " + dec);
            boolean ok = dec != null && dec.contains("36.088123");
            System.out.println(ok ? "✅ 全链路通过（加密→Supabase→拉回→解密一致）" : "❌ 解密不一致");
            if (!ok) System.exit(1);
        }
    }
}

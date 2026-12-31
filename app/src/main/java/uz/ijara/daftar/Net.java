package uz.ijara.daftar;

import android.content.Context;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.Iterator;
import org.json.JSONArray;
import org.json.JSONObject;

/** Faqat Google/Firebase manzillariga so'rov. */
final class Net {
    static final class Res { int status; String etag = "", body = ""; }

    static Res call(String method, String url, JSONObject headers, String body, int timeout) {
        Res r = new Res();
        HttpURLConnection c = null;
        try {
            URL u = new URL(url);
            String h = u.getHost();
            if (!"https".equals(u.getProtocol()) || !(h.endsWith(".googleapis.com") || h.endsWith(".firebaseio.com") || h.endsWith(".firebasedatabase.app"))) return r;
            c = (HttpURLConnection) u.openConnection();
            c.setConnectTimeout(timeout);
            c.setReadTimeout(timeout);
            c.setUseCaches(false);
            c.setRequestMethod(method);
            for (Iterator<String> i = headers.keys(); i.hasNext(); ) {
                String k = i.next();
                c.setRequestProperty(k, headers.getString(k));
            }
            if (!"GET".equals(method)) {
                c.setDoOutput(true);
                try (OutputStream o = c.getOutputStream()) { o.write(body.getBytes(StandardCharsets.UTF_8)); }
            }
            int st = c.getResponseCode();
            String tag = c.getHeaderField("ETag");
            InputStream in = st < 400 ? c.getInputStream() : c.getErrorStream();
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            if (in != null) {
                byte[] b = new byte[16384];
                for (int n; (n = in.read(b)) > 0; ) out.write(b, 0, n);
                in.close();
            }
            r.body = new String(out.toByteArray(), StandardCharsets.UTF_8);
            r.etag = tag == null ? "" : tag;
            r.status = st;
        } catch (Exception e) {
            r.status = 0;
        } finally {
            if (c != null) c.disconnect();
        }
        return r;
    }

    /** SMS yuborishdan oldin: boshqa telefonda buyum qaytarib olingan bo'lishi mumkin. */
    static void refreshPlan(Context c) {
        try {
            JSONObject dev = Sms.obj(Files.read(c, Files.DEV)), cl = dev.optJSONObject("cloud");
            // dirty: shu telefonda hali bulutga ketmagan o'zgarish bor, telefondagi reja yangiroq
            if (cl == null || !dev.optBoolean("sms", true) || dev.optBoolean("dirty")) return;
            Res t = call("POST", "https://securetoken.googleapis.com/v1/token?key=" + cl.getString("key"),
                    new JSONObject().put("Content-Type", "application/x-www-form-urlencoded"),
                    "grant_type=refresh_token&refresh_token=" + URLEncoder.encode(cl.getString("rt"), "UTF-8"), 8000);
            if (t.status != 200) return;
            String tok = new JSONObject(t.body).getString("id_token");
            Res p = call("GET", cl.getString("db") + "/shops/" + cl.getString("uid") + "/plan.json?auth=" + tok, new JSONObject(), "", 8000);
            if (p.status != 200 || !p.body.startsWith("\"")) return;
            String plan = new JSONArray("[" + p.body + "]").getString(0);
            new JSONArray(plan);
            Files.write(c, Sms.PLAN, plan);
        } catch (Exception e) { /* internet yo'q: telefondagi reja ishlatiladi */ }
    }
}

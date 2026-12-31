package uz.ijara.daftar;

import android.Manifest;
import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.telephony.SmsManager;
import java.util.ArrayList;
import java.util.Calendar;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/** Rejadagi SMSlarni vaqti kelganda telefon egasining raqamidan yuboradi. */
final class Sms {
    static final String PLAN = "sms_plan.json", DONE = "sms_done.json", LOG = "sms_log.json";
    static final String TICK = "uz.ijara.daftar.TICK", SENT = "uz.ijara.daftar.SENT";
    static final long DAY = 86400000L, LATE = 10 * 3600000L;

    static boolean allowed(Context c) {
        return c.checkSelfPermission(Manifest.permission.SEND_SMS) == PackageManager.PERMISSION_GRANTED;
    }

    static synchronized void setPlan(Context c, String json) {
        Files.write(c, PLAN, json);
        run(c);
    }

    /** Vaqti kelganlarni yuboradi va keyingi budilnikni qo'yadi. */
    static synchronized void run(Context c) {
        try {
            JSONArray plan = arr(Files.read(c, PLAN));
            long now = System.currentTimeMillis(), next = Long.MAX_VALUE;
            JSONObject done = obj(Files.read(c, DONE)), keep = new JSONObject();
            JSONArray names = done.names();
            for (int i = 0; names != null && i < names.length(); i++) {
                String k = names.getString(i);
                if (now - done.getLong(k) < 3 * DAY) keep.put(k, done.getLong(k));
            }
            for (int i = 0; i < plan.length(); i++) {
                JSONObject m = plan.getJSONObject(i);
                String id = m.getString("id");
                long at = m.getLong("at");
                if (at > now) { next = Math.min(next, at); continue; }
                // Telefon o'chiq turgan kunlarning eski SMSlari yig'ilib ketmasin
                if (keep.has(id) || !sameDay(at, now) || now - at > LATE || !allowed(c)) continue;
                keep.put(id, now);
                // Avval belgilanadi, keyin yuboriladi: bir kunda ikki marta ketmaydi
                if (!Files.write(c, DONE, keep.toString())) break;
                send(c, id, m.getString("phone"), m.getString("text"));
            }
            alarm(c, next);
        } catch (JSONException e) { /* reja buzilgan: dastur ochilganda qayta yoziladi */ }
    }

    static void alarm(Context c, long at) {
        AlarmManager am = c.getSystemService(AlarmManager.class);
        PendingIntent p = PendingIntent.getBroadcast(c, 1, new Intent(c, SmsReceiver.class).setAction(TICK),
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        if (at == Long.MAX_VALUE) am.cancel(p);
        else am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, p);
    }

    @SuppressWarnings("deprecation")
    static synchronized boolean send(Context c, String id, String phone, String text) {
        log(c, id, phone, "wait");
        try {
            SmsManager sm = SmsManager.getDefault();
            ArrayList<String> parts = sm.divideMessage(text);
            ArrayList<PendingIntent> sent = new ArrayList<>();
            for (int i = 0; i < parts.size(); i++) {
                Intent in = new Intent(c, SmsReceiver.class).setAction(SENT)
                        .setData(Uri.parse("ijara://sms/" + Uri.encode(id) + "/" + i)).putExtra("id", id);
                sent.add(PendingIntent.getBroadcast(c, 0, in, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE));
            }
            sm.sendMultipartTextMessage(phone, null, parts, sent, null);
            return true;
        } catch (RuntimeException e) {
            result(c, id, false);
            return false;
        }
    }

    static synchronized void log(Context c, String id, String phone, String st) {
        try {
            JSONArray a = arr(Files.read(c, LOG)), b = new JSONArray();
            for (int i = Math.max(0, a.length() - 299); i < a.length(); i++) b.put(a.get(i));
            b.put(new JSONObject().put("id", id).put("phone", phone).put("at", System.currentTimeMillis()).put("st", st));
            Files.write(c, LOG, b.toString());
        } catch (JSONException e) { /* jurnal muhim emas */ }
    }

    static synchronized void result(Context c, String id, boolean ok) {
        try {
            JSONArray a = arr(Files.read(c, LOG));
            for (int i = a.length() - 1; i >= 0; i--) {
                JSONObject o = a.getJSONObject(i);
                if (!id.equals(o.getString("id"))) continue;
                if (!ok) o.put("st", "err");
                else if (!"err".equals(o.getString("st"))) o.put("st", "ok");
                break;
            }
            Files.write(c, LOG, a.toString());
        } catch (JSONException e) { /* jurnal muhim emas */ }
    }

    static boolean sameDay(long a, long b) {
        Calendar x = Calendar.getInstance(), y = Calendar.getInstance();
        x.setTimeInMillis(a);
        y.setTimeInMillis(b);
        return x.get(Calendar.YEAR) == y.get(Calendar.YEAR) && x.get(Calendar.DAY_OF_YEAR) == y.get(Calendar.DAY_OF_YEAR);
    }

    static JSONArray arr(String s) {
        try { return new JSONArray(s); } catch (JSONException e) { return new JSONArray(); }
    }

    static JSONObject obj(String s) {
        try { return new JSONObject(s); } catch (JSONException e) { return new JSONObject(); }
    }
}

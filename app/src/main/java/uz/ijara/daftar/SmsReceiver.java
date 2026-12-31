package uz.ijara.daftar;

import android.app.Activity;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

public class SmsReceiver extends BroadcastReceiver {
    @Override public void onReceive(Context c, Intent in) {
        if (Sms.SENT.equals(in.getAction())) Sms.result(c, in.getStringExtra("id"), getResultCode() == Activity.RESULT_OK);
        else {
            PendingResult done = goAsync();
            Context app = c.getApplicationContext();
            new Thread(() -> {
                try {
                    Net.refreshPlan(app);
                    Sms.run(app);
                } finally { done.finish(); }
            }).start();
        }
    }
}

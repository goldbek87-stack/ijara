package uz.ijara.daftar;

import android.Manifest;
import android.annotation.SuppressLint;
import android.app.Activity;
import android.app.KeyguardManager;

import android.content.ClipData;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.print.PrintAttributes;
import android.print.PrintManager;
import android.provider.MediaStore;
import android.provider.Settings;
import android.webkit.JavascriptInterface;
import android.webkit.ValueCallback;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceRequest;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import org.json.JSONObject;

public class MainActivity extends Activity {
    static final int PICK = 1, SAVE = 2, PERM = 3, CAMERA = 4, UNLOCK = 5;
    private WebView web;
    private ValueCallback<Uri[]> pick;
    private String export;
    private final ExecutorService net = Executors.newFixedThreadPool(3);

    @SuppressLint("SetJavaScriptEnabled")
    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        web = new WebView(this);
        web.getSettings().setJavaScriptEnabled(true);
        web.addJavascriptInterface(new Bridge(), "N");
        web.setWebViewClient(new WebViewClient() {
            @Override public boolean shouldOverrideUrlLoading(WebView v, WebResourceRequest r) { return true; }
        });
        web.setWebChromeClient(new WebChromeClient() {
            @Override public boolean onShowFileChooser(WebView v, ValueCallback<Uri[]> cb, FileChooserParams p) {
                if (pick != null) pick.onReceiveValue(null);
                pick = cb;
                try {
                    if (p.isCaptureEnabled()) {
                        CameraFile.file(MainActivity.this).delete();
                        Intent i = new Intent(MediaStore.ACTION_IMAGE_CAPTURE).putExtra(MediaStore.EXTRA_OUTPUT, CameraFile.URI)
                                .addFlags(Intent.FLAG_GRANT_WRITE_URI_PERMISSION | Intent.FLAG_GRANT_READ_URI_PERMISSION);
                        i.setClipData(ClipData.newRawUri("", CameraFile.URI));
                        startActivityForResult(i, CAMERA);
                    } else startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("*/*"), PICK);
                } catch (RuntimeException e) { pick = null; return false; }
                return true;
            }
        });
        setContentView(web);
        web.loadUrl("file:///android_asset/index.html");
    }

    @SuppressWarnings("deprecation")
    @Override public void onBackPressed() {
        web.evaluateJavascript("window.onBack()", v -> { if (!"true".equals(v)) finish(); });
    }

    @Override protected void onDestroy() {
        net.shutdown();
        web.destroy();
        web = null;
        super.onDestroy();
    }

    private void js(String k) { web.evaluateJavascript("window.onNative('" + k + "')", null); }

    @Override protected void onActivityResult(int rq, int rs, Intent d) {
        Uri u = rs == RESULT_OK && d != null ? d.getData() : null;
        if (rq == PICK && pick != null) {
            pick.onReceiveValue(u == null ? null : new Uri[]{u});
            pick = null;
        }
        if (rq == CAMERA && pick != null) {
            pick.onReceiveValue(rs == RESULT_OK && CameraFile.file(this).length() > 0 ? new Uri[]{CameraFile.URI} : null);
            pick = null;
        }
        if (rq == UNLOCK && rs == RESULT_OK) js("unlock");
        if (rq == SAVE && u != null && export != null) {
            try (OutputStream o = getContentResolver().openOutputStream(u, "wt")) {
                o.write(export.getBytes(StandardCharsets.UTF_8));
                js("saved");
            } catch (Exception e) { js("err"); }
            export = null;
        }
    }

    @Override public void onRequestPermissionsResult(int rq, String[] p, int[] g) {
        if (rq != PERM) return;
        js("sms");
        // Tizim oynasi boshqa chiqmaydigan bo'lsa, dastur sozlamasini ochamiz
        if (!Sms.allowed(this) && !shouldShowRequestPermissionRationale(Manifest.permission.SEND_SMS))
            open(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + getPackageName())));
    }

    private void open(Intent i) {
        try { startActivity(i); } catch (RuntimeException e) { js("err"); }
    }

    /** index.html ichidagi N obyekti. */
    class Bridge {
        @JavascriptInterface public String load() { return Files.read(MainActivity.this, "daftar.json"); }
        @JavascriptInterface public String loadBak() { return Files.read(MainActivity.this, "daftar.bak"); }
        @JavascriptInterface public boolean save(String s) {
            String old = load();
            if (!old.isEmpty()) Files.write(MainActivity.this, "daftar.bak", old);
            return Files.write(MainActivity.this, "daftar.json", s);
        }
        @JavascriptInterface public String devLoad() { return Files.read(MainActivity.this, Files.DEV); }
        @JavascriptInterface public boolean devSave(String s) {
            getNoBackupFilesDir();
            return Files.write(MainActivity.this, Files.DEV, s);
        }
        @JavascriptInterface public String photoGet(String id) { return Files.read(MainActivity.this, Files.photo(MainActivity.this, id)); }
        @JavascriptInterface public boolean photoSave(String id, String b64) { return Files.write(MainActivity.this, Files.photo(MainActivity.this, id), b64); }
        @JavascriptInterface public void photoDel(String id) { Files.delete(MainActivity.this, Files.photo(MainActivity.this, id)); }
        @JavascriptInterface public void http(String id, String method, String url, String headers, String body) {
            net.execute(() -> {
                Net.Res r = Net.call(method, url, Sms.obj(headers), body, 20000);
                runOnUiThread(() -> {
                    if (web != null) web.evaluateJavascript("window.onHttp(" + JSONObject.quote(id) + "," + r.status + ","
                            + JSONObject.quote(r.etag) + "," + JSONObject.quote(r.body) + ")", null);
                });
            });
        }
        @SuppressWarnings("deprecation")
        @JavascriptInterface public void unlock() {
            runOnUiThread(() -> {
                Intent i = getSystemService(KeyguardManager.class).createConfirmDeviceCredentialIntent("Ijara daftari", "Telefon qulfini oching");
                if (i == null) js("nolock"); else startActivityForResult(i, UNLOCK);
            });
        }
        @JavascriptInterface public void setPlan(String s) { Sms.setPlan(getApplicationContext(), s); }
        @JavascriptInterface public String smsLog() {
            String s = Files.read(MainActivity.this, Sms.LOG);
            return s.isEmpty() ? "[]" : s;
        }
        @JavascriptInterface public boolean hasSms() { return Sms.allowed(MainActivity.this); }
        @JavascriptInterface public void askSms() {
            runOnUiThread(() -> requestPermissions(new String[]{Manifest.permission.SEND_SMS}, PERM));
        }
        @JavascriptInterface public boolean sendSms(String id, String phone, String text) {
            return Sms.allowed(MainActivity.this) && Sms.send(getApplicationContext(), id, phone, text);
        }
        @JavascriptInterface public void call(String phone) {
            runOnUiThread(() -> open(new Intent(Intent.ACTION_DIAL, Uri.parse("tel:" + Uri.encode(phone)))));
        }
        @JavascriptInterface public void share(String text) {
            runOnUiThread(() -> open(Intent.createChooser(new Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text), null)));
        }
        @JavascriptInterface public void print(String title) {
            runOnUiThread(() -> getSystemService(PrintManager.class).print(title, web.createPrintDocumentAdapter(title),
                    new PrintAttributes.Builder().setMediaSize(PrintAttributes.MediaSize.ISO_A4).build()));
        }
        @JavascriptInterface public void exportFile(String name, String text) {
            runOnUiThread(() -> {
                export = text;
                try {
                    startActivityForResult(new Intent(Intent.ACTION_CREATE_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE)
                            .setType("application/json").putExtra(Intent.EXTRA_TITLE, name), SAVE);
                } catch (RuntimeException e) { export = null; js("err"); }
            });
        }
    }
}

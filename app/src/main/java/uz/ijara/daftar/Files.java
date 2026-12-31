package uz.ijara.daftar;

import android.content.Context;
import java.io.File;
import java.io.FileOutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.StandardCopyOption;

/** Faylni to'liq yozib bo'lgandan keyingina eskisini almashtiradi. */
final class Files {
    /** Telefonning o'ziga tegishli holat va rasmlar: Google zaxirasiga kirmaydi. */
    static final String DEV = "../no_backup/telefon.json";

    static String photo(Context c, String id) {
        c.getNoBackupFilesDir();
        return "../no_backup/rasm_" + id.replaceAll("[^A-Za-z0-9]", "") + ".b64";
    }

    static synchronized void delete(Context c, String name) { new File(c.getFilesDir(), name).delete(); }

    static synchronized String read(Context c, String name) {
        try {
            File f = new File(c.getFilesDir(), name);
            return f.exists() ? new String(java.nio.file.Files.readAllBytes(f.toPath()), StandardCharsets.UTF_8) : "";
        } catch (Exception e) { return ""; }
    }

    static synchronized boolean write(Context c, String name, String text) {
        try {
            File tmp = new File(c.getFilesDir(), name + ".tmp");
            try (FileOutputStream o = new FileOutputStream(tmp)) {
                o.write(text.getBytes(StandardCharsets.UTF_8));
                o.getFD().sync();
            }
            java.nio.file.Files.move(tmp.toPath(), new File(c.getFilesDir(), name).toPath(), StandardCopyOption.REPLACE_EXISTING);
            return true;
        } catch (Exception e) { return false; }
    }
}

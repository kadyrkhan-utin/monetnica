package com.cityray.monetnica;

import android.app.Activity;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageInfo;
import android.content.pm.PackageInstaller;
import android.os.Build;
import android.provider.Settings;
import android.net.Uri;

import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.security.MessageDigest;

/**
 * Обновление «по воздуху»: файл-описание на сервере, скачивание APK и установка через
 * системный установщик. Ничего не делает, пока адрес обновлений не задан.
 *
 * Формат файла обновлений (JSON):
 * { "versionCode": 4, "versionName": "0.4",
 *   "url": "https://.../Monetnica-0.4.apk", "sha256": "...", "notes": "что нового" }
 */
final class Updater {

    /**
     * Адрес файла обновлений по умолчанию — репозиторий программы.
     * Пользователю ничего настраивать не нужно; суперпользователь может переопределить адрес.
     */
    static final String DEFAULT_URL =
            "https://raw.githubusercontent.com/kadyrkhan-utin/monetnica/main/update.json";

    private Updater() {
    }

    static class Info {
        int versionCode;
        String versionName = "";
        String url = "";
        String sha256 = "";
        String notes = "";
    }

    interface Callback {
        /** info == null — обновлений нет. */
        void ok(Info info);

        void fail(String error);
    }

    static int currentCode(Context c) {
        try {
            PackageInfo pi = c.getPackageManager().getPackageInfo(c.getPackageName(), 0);
            return pi.versionCode;
        } catch (Exception e) {
            return 0;
        }
    }

    static String currentName(Context c) {
        try {
            PackageInfo pi = c.getPackageManager().getPackageInfo(c.getPackageName(), 0);
            return pi.versionName == null ? "0" : pi.versionName;
        } catch (Exception e) {
            return "0";
        }
    }

    /** Действующий адрес: свой из настроек, иначе адрес репозитория. */
    static String url(Context c) {
        String u = Store.get(c).settings.updateUrl;
        return u == null || u.trim().isEmpty() ? DEFAULT_URL : u.trim();
    }

    static boolean hasUrl(Context c) {
        String u = url(c);
        return u != null && !u.isEmpty();
    }

    // ---------- проверка ----------

    static void check(final Context ctx, final Callback cb) {
        final String url = url(ctx);
        if (url == null || url.trim().isEmpty()) {
            cb.fail("");
            return;
        }
        new Thread(() -> {
            HttpURLConnection conn = null;
            try {
                conn = (HttpURLConnection) new URL(url).openConnection();
                conn.setConnectTimeout(8000);
                conn.setReadTimeout(8000);
                conn.setRequestProperty("Accept", "application/json");
                int code = conn.getResponseCode();
                if (code != 200) {
                    cb.fail("Сервер обновлений ответил " + code);
                    return;
                }
                String text = readAll(conn.getInputStream());
                JSONObject o = new JSONObject(text);
                Info info = new Info();
                info.versionCode = o.optInt("versionCode", 0);
                info.versionName = o.optString("versionName", "");
                info.url = o.optString("url", "");
                info.sha256 = o.optString("sha256", "");
                info.notes = o.optString("notes", "");
                if (info.versionCode <= currentCode(ctx) || info.url.isEmpty()) {
                    cb.ok(null);
                } else {
                    cb.ok(info);
                }
            } catch (Exception e) {
                cb.fail("Не удалось проверить обновления: " + e.getMessage());
            } finally {
                if (conn != null) conn.disconnect();
            }
        }).start();
    }

    private static String readAll(InputStream is) throws Exception {
        ByteArrayOutputStream buf = new ByteArrayOutputStream();
        byte[] tmp = new byte[8192];
        int n;
        while ((n = is.read(tmp)) > 0) buf.write(tmp, 0, n);
        is.close();
        return new String(buf.toByteArray(), "UTF-8");
    }

    // ---------- скачивание ----------

    interface DownloadCallback {
        void done(File apk);

        void fail(String error);
    }

    static void download(final Context ctx, final Info info, final DownloadCallback cb) {
        new Thread(() -> {
            HttpURLConnection conn = null;
            try {
                File out = new File(ctx.getCacheDir(),
                        "Monetnica-" + (info.versionName.isEmpty() ? "new" : info.versionName) + ".apk");
                conn = (HttpURLConnection) new URL(info.url).openConnection();
                conn.setConnectTimeout(10000);
                conn.setReadTimeout(30000);
                int code = conn.getResponseCode();
                if (code != 200) {
                    cb.fail("Не удалось скачать файл: сервер ответил " + code);
                    return;
                }
                InputStream is = conn.getInputStream();
                FileOutputStream fos = new FileOutputStream(out);
                MessageDigest md = MessageDigest.getInstance("SHA-256");
                byte[] tmp = new byte[16384];
                int n;
                while ((n = is.read(tmp)) > 0) {
                    fos.write(tmp, 0, n);
                    md.update(tmp, 0, n);
                }
                fos.close();
                is.close();

                if (!info.sha256.isEmpty()) {
                    StringBuilder sb = new StringBuilder();
                    for (byte b : md.digest()) sb.append(String.format("%02x", b));
                    if (!sb.toString().equalsIgnoreCase(info.sha256.trim())) {
                        out.delete();
                        cb.fail("Файл повреждён: контрольная сумма не совпала. Попробуйте позже.");
                        return;
                    }
                }
                cb.done(out);
            } catch (Exception e) {
                cb.fail("Не удалось скачать обновление: " + e.getMessage());
            } finally {
                if (conn != null) conn.disconnect();
            }
        }).start();
    }

    // ---------- установка ----------

    static boolean needsInstallPermission(Context c) {
        if (Build.VERSION.SDK_INT < 26) return false;
        return !c.getPackageManager().canRequestPackageInstalls();
    }

    static void openInstallPermission(Activity a) {
        try {
            Intent i = new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                    Uri.parse("package:" + a.getPackageName()));
            a.startActivity(i);
        } catch (Exception e) {
            Ui.toast(a, "Откройте разрешение «Установка неизвестных приложений» в настройках");
        }
    }

    static void install(Context ctx, File apk) {
        try {
            PackageInstaller installer = ctx.getPackageManager().getPackageInstaller();
            PackageInstaller.SessionParams params =
                    new PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL);
            params.setAppPackageName(ctx.getPackageName());

            int id = installer.createSession(params);
            PackageInstaller.Session session = installer.openSession(id);
            try {
                OutputStream os = session.openWrite("base.apk", 0, apk.length());
                try {
                    FileInputStream is = new FileInputStream(apk);
                    byte[] tmp = new byte[16384];
                    int n;
                    while ((n = is.read(tmp)) > 0) os.write(tmp, 0, n);
                    is.close();
                    session.fsync(os);
                } finally {
                    os.close();
                }

                Intent result = new Intent(ctx, InstallResultReceiver.class);
                int flags = PendingIntent.FLAG_UPDATE_CURRENT;
                if (Build.VERSION.SDK_INT >= 31) flags |= PendingIntent.FLAG_MUTABLE;
                PendingIntent pending = PendingIntent.getBroadcast(ctx, id, result, flags);
                session.commit(pending.getIntentSender());
            } finally {
                session.close();
            }
        } catch (Exception e) {
            Ui.toast(ctx, "Не удалось запустить установку: " + e.getMessage());
        }
    }
}

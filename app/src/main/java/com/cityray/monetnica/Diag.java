package com.cityray.monetnica;

import android.content.Context;
import android.content.Intent;

import java.io.File;
import java.io.FileOutputStream;
import java.io.OutputStreamWriter;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Date;
import java.util.Locale;

/**
 * Журнал ошибок: пишет аварийные и ручные сообщения в файлы приложения,
 * чтобы водитель мог отправить их разработчику.
 */
final class Diag {

    private static final String DIR = "logs";

    private Diag() {
    }

    static void install(final Context ctx) {
        final Thread.UncaughtExceptionHandler prev = Thread.getDefaultUncaughtExceptionHandler();
        Thread.setDefaultUncaughtExceptionHandler((thread, error) -> {
            write(ctx, "авария", error);
            if (prev != null) prev.uncaughtException(thread, error);
        });
    }

    static void write(Context ctx, String tag, Throwable error) {
        try {
            File dir = new File(ctx.getFilesDir(), DIR);
            if (!dir.exists() && !dir.mkdirs()) return;
            String stamp = new SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US).format(new Date());
            File f = new File(dir, "error-" + stamp + ".txt");
            StringWriter sw = new StringWriter();
            PrintWriter pw = new PrintWriter(sw);
            pw.println("Монетница " + Updater.currentName(ctx) + " · " + tag);
            pw.println(new Date().toString());
            pw.println("Android " + android.os.Build.VERSION.RELEASE
                    + " / API " + android.os.Build.VERSION.SDK_INT
                    + " / " + android.os.Build.MANUFACTURER + " " + android.os.Build.MODEL);
            if (error != null) error.printStackTrace(pw);
            pw.flush();

            FileOutputStream fos = new FileOutputStream(f);
            OutputStreamWriter w = new OutputStreamWriter(fos, StandardCharsets.UTF_8);
            w.write(sw.toString());
            w.close();
            fos.close();
        } catch (Exception ignored) {
        }
    }

    /** Событие без аварии: по нему видно, что программа делала перед сбоем. */
    static void info(Context ctx, String line) {
        try {
            File dir = new File(ctx.getFilesDir(), DIR);
            if (!dir.exists() && !dir.mkdirs()) return;
            File f = new File(dir, "events.txt");
            String stamp = new SimpleDateFormat("dd.MM HH:mm:ss", Locale.US).format(new Date());
            FileOutputStream fos = new FileOutputStream(f, true);
            OutputStreamWriter w = new OutputStreamWriter(fos, StandardCharsets.UTF_8);
            w.write(stamp + " · " + line + "\n");
            w.close();
            fos.close();
        } catch (Exception ignored) {
        }
    }

    static ArrayList<File> files(Context ctx) {
        ArrayList<File> out = new ArrayList<>();
        File dir = new File(ctx.getFilesDir(), DIR);
        File[] list = dir.listFiles();
        if (list != null) {
            Arrays.sort(list, (a, b) -> Long.compare(b.lastModified(), a.lastModified()));
            out.addAll(Arrays.asList(list));
        }
        return out;
    }

    private static long freeMb(Context ctx) {
        try {
            return ctx.getFilesDir().getUsableSpace() / (1024 * 1024);
        } catch (Exception e) {
            return 0;
        }
    }

    /** Отправить журнал разработчику: почта, Telegram или любой мессенджер из системного списка. */
    static void report(Context ctx) {
        StringBuilder sb = new StringBuilder();
        sb.append("Монетница ").append(Updater.currentName(ctx)).append('\n');
        sb.append("Устройство: ").append(android.os.Build.MANUFACTURER).append(' ')
                .append(android.os.Build.MODEL).append('\n');
        sb.append("Android ").append(android.os.Build.VERSION.RELEASE)
                .append(" / API ").append(android.os.Build.VERSION.SDK_INT).append('\n');
        sb.append("Время: ").append(new Date().toString()).append('\n');
        sb.append("Свободно памяти: ").append(freeMb(ctx)).append(" МБ\n");
        sb.append("Журналов: ").append(files(ctx).size()).append('\n');
        for (File f : files(ctx)) {
            sb.append("\n--- ").append(f.getName()).append(" ---\n");
            try {
                byte[] data = new byte[(int) f.length()];
                java.io.FileInputStream in = new java.io.FileInputStream(f);
                in.read(data);
                in.close();
                sb.append(new String(data, StandardCharsets.UTF_8));
            } catch (Exception e) {
                sb.append("не прочитан");
            }
        }
        if (files(ctx).isEmpty()) {
            sb.append("\nЖурнал пуст: ошибок не записано.\n"
                    + "Это значит, что программа не падала, а кнопка только отметила момент.\n"
                    + "Напишите словами, что делали перед этим: так найдётся быстрее.");
        }

        Intent i = new Intent(Intent.ACTION_SEND);
        i.setType("text/plain");
        i.putExtra(Intent.EXTRA_SUBJECT, "Монетница: журнал ошибок");
        i.putExtra(Intent.EXTRA_TEXT, sb.toString());
        try {
            ctx.startActivity(Intent.createChooser(i, "Отправить журнал")
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        } catch (Exception e) {
            Ui.toast(ctx, "Не нашёл приложение для отправки");
        }
    }
}

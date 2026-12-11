package com.cityray.monetnica;

import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.view.Gravity;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.LinearLayout;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;

/** QR-код для оплаты: крупно на весь экран, загружается из настроек. */
public class QrActivity extends Activity {

    private static final int PICK = 41;
    private LinearLayout box;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        Ui.applyTheme(this);
    }

    @Override
    protected void onResume() {
        super.onResume();
        render();
    }

    private File qrFile() {
        return new File(getFilesDir(), "qr.png");
    }

    private void render() {
        box = Ui.screen(this, "QR-код", -1);
        File f = qrFile();

        if (!f.exists() || f.length() == 0) {
            box.addView(Ui.muted(this, "QR-код не добавлен. Его берут в приложении Kaspi:\n\n"
                    + "1. Внизу нажмите «Сервисы».\n"
                    + "2. Выберите «Самозанятый».\n"
                    + "3. Нажмите «Распечатать QR-код».\n"
                    + "4. В открывшемся PDF увеличьте код и сделайте скриншот.\n"
                    + "5. Обрежьте края и сохраните картинку.\n"
                    + "6. Загрузите её сюда кнопкой ниже."));
            Button load = Ui.button(this, "Загрузить QR код", v -> pick());
            Ui.addButton(box, load);
            return;
        }

        Bitmap bmp = decode(f);
        if (bmp == null) {
            Diag.info(this, "QR: файл есть, но не читается как картинка");
            box.addView(Ui.muted(this, "Файл не читается как картинка. Загрузите JPG или PNG."));
            Button again = Ui.button(this, "Загрузить заново", v -> pick());
            Ui.addButton(box, again);
            return;
        }

        ImageView iv = new ImageView(this);
        iv.setImageBitmap(bmp);
        iv.setAdjustViewBounds(true);
        iv.setScaleType(ImageView.ScaleType.FIT_CENTER);

        LinearLayout holder = new LinearLayout(this);
        holder.setGravity(Gravity.CENTER);
        int h = (int) (getResources().getDisplayMetrics().heightPixels * 0.55);
        holder.addView(iv, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, h));
        box.addView(holder);

        box.addView(Ui.muted(this, "Покажите этот код пассажиру для оплаты."));
        Button change = Ui.ghost(this, "Заменить картинку", v -> pick());
        Ui.addButton(box, change);
    }

    /** Читает картинку с уменьшением: большие фото не должны ронять экран. */
    private Bitmap decode(File f) {
        try {
            BitmapFactory.Options bounds = new BitmapFactory.Options();
            bounds.inJustDecodeBounds = true;
            BitmapFactory.decodeFile(f.getAbsolutePath(), bounds);
            int sample = 1;
            int max = Math.max(bounds.outWidth, bounds.outHeight);
            while (max / sample > 2048) sample *= 2;

            BitmapFactory.Options opts = new BitmapFactory.Options();
            opts.inSampleSize = sample;
            Bitmap bmp = BitmapFactory.decodeFile(f.getAbsolutePath(), opts);
            if (bmp != null) return bmp;

            // HEIC и другие форматы лучше открывает ImageDecoder.
            if (Build.VERSION.SDK_INT >= 28) {
                android.graphics.ImageDecoder.Source src =
                        android.graphics.ImageDecoder.createSource(f);
                final int factor = sample;
                return android.graphics.ImageDecoder.decodeBitmap(src,
                        new android.graphics.ImageDecoder.OnHeaderDecodedListener() {
                            @Override
                            public void onHeaderDecoded(
                                    android.graphics.ImageDecoder decoder,
                                    android.graphics.ImageDecoder.ImageInfo info,
                                    android.graphics.ImageDecoder.Source source) {
                                decoder.setTargetSampleSize(factor);
                            }
                        });
            }
        } catch (Throwable e) {
            Diag.write(this, "QR: не удалось прочитать картинку", e);
        }
        return null;
    }

    private void pick() {
        Diag.info(this, "QR: открываем выбор файла");
        Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        i.addCategory(Intent.CATEGORY_OPENABLE);
        i.setType("image/*");
        try {
            startActivityForResult(i, PICK);
        } catch (ActivityNotFoundException e) {
            Diag.info(this, "QR: открыть документы нечем, пробуем галерею");
            Intent g = new Intent(Intent.ACTION_GET_CONTENT);
            g.addCategory(Intent.CATEGORY_OPENABLE);
            g.setType("image/*");
            try {
                startActivityForResult(g, PICK);
            } catch (Exception e2) {
                Diag.write(this, "QR: выбор файла недоступен", e2);
                Ui.toast(this, "На устройстве нет выбора файлов");
            }
        } catch (Exception e) {
            Diag.write(this, "QR: выбор файла не открылся", e);
            Ui.toast(this, "Не удалось открыть выбор файла");
        }
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode != PICK) return;
        if (resultCode != RESULT_OK || data == null || data.getData() == null) {
            Diag.info(this, "QR: выбор отменён");
            return;
        }
        Uri uri = data.getData();
        Diag.info(this, "QR: выбран файл " + uri);

        File tmp = new File(getFilesDir(), "qr.tmp");
        try {
            InputStream in = getContentResolver().openInputStream(uri);
            if (in == null) {
                Ui.toast(this, "Файл недоступен для чтения");
                return;
            }
            FileOutputStream out = new FileOutputStream(tmp);
            byte[] buf = new byte[8192];
            int n;
            long total = 0;
            while ((n = in.read(buf)) > 0) {
                out.write(buf, 0, n);
                total += n;
            }
            out.close();
            in.close();
            Diag.info(this, "QR: скопировано " + total + " байт");

            Bitmap bmp = decode(tmp);
            if (bmp == null) {
                Diag.info(this, "QR: формат не читается");
                Ui.toast(this, "Такой формат не читается. Сохраните как JPG или PNG");
                tmp.delete();
                return;
            }

            Bitmap shrunk = shrink(bmp, 1600);
            FileOutputStream png = new FileOutputStream(qrFile());
            shrunk.compress(Bitmap.CompressFormat.PNG, 100, png);
            png.close();
            tmp.delete();
            Diag.info(this, "QR: сохранён, " + qrFile().length() + " байт");
            render();
        } catch (Throwable e) {
            Diag.write(this, "QR: не удалось сохранить картинку", e);
            tmp.delete();
            Ui.toast(this, "Не удалось сохранить картинку");
        }
    }

    private Bitmap shrink(Bitmap src, int max) {
        int w = src.getWidth();
        int h = src.getHeight();
        int big = Math.max(w, h);
        if (big <= max) return src;
        double k = (double) max / big;
        return Bitmap.createScaledBitmap(src, (int) (w * k), (int) (h * k), true);
    }
}

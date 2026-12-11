package com.cityray.monetnica;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.net.Uri;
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

        if (!f.exists()) {
            box.addView(Ui.muted(this, "QR-код не добавлен. Его берут в приложении Kaspi:\n\n"
                    + "1. Внизу нажмите «Сервисы».\n"
                    + "2. Выберите «Самозанятый».\n"
                    + "3. Нажмите «Распечатать QR-код».\n"
                    + "4. В открывшемся PDF увеличьте код и сделайте скриншот.\n"
                    + "5. Обрежьте края и сохраните картинку.\n"
                    + "6. Загрузите её сюда."));
            Button load = Ui.button(this, "Загрузить QR код", v -> pick());
            Ui.addButton(box, load);
            return;
        }

        Bitmap bmp = BitmapFactory.decodeFile(f.getAbsolutePath());
        if (bmp == null) {
            box.addView(Ui.muted(this, "Файл повреждён. Загрузите картинку заново."));
            Button again = Ui.button(this, "Загрузить заново", v -> pick());
            Ui.addButton(box, again);
            return;
        }

        ImageView iv = new ImageView(this);
        iv.setImageBitmap(bmp);
        iv.setAdjustViewBounds(true);
        iv.setScaleType(ImageView.ScaleType.FIT_CENTER);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f);
        lp.topMargin = Ui.dp(this, 8);

        LinearLayout holder = new LinearLayout(this);
        holder.setGravity(Gravity.CENTER);
        holder.addView(iv, lp);
        box.addView(holder, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        Button change = Ui.ghost(this, "Заменить картинку", v -> pick());
        Ui.addButton(box, change);
    }

    private void pick() {
        Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        i.addCategory(Intent.CATEGORY_OPENABLE);
        i.setType("image/*");
        try {
            startActivityForResult(i, PICK);
        } catch (Exception e) {
            Ui.toast(this, "Выбор файла недоступен: " + e.getMessage());
        }
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode != PICK || resultCode != RESULT_OK || data == null) return;
        Uri uri = data.getData();
        if (uri == null) return;
        try {
            InputStream in = getContentResolver().openInputStream(uri);
            FileOutputStream out = new FileOutputStream(qrFile());
            byte[] buf = new byte[8192];
            int n;
            while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
            out.close();
            in.close();
            render();
        } catch (Exception e) {
            Ui.toast(this, "Не удалось сохранить картинку: " + e.getMessage());
        }
    }
}

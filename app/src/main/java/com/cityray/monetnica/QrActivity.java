package com.cityray.monetnica;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.os.Build;
import android.os.Bundle;
import android.view.Gravity;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.io.File;

/** Экран для пассажира: только QR-код и номер, без настроек. */
public class QrActivity extends Activity {

    private Store store;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        Ui.applyTheme(this);
        store = Store.get(this);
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
        Settings st = store.settings;
        LinearLayout box = Ui.screen(this, "Оплата", -1);

        boolean wantQr = st.qrShow != 1;
        boolean wantPhone = st.qrShow != 0 && !st.qrPhone.isEmpty();
        boolean hasQr = qrFile().exists() && qrFile().length() > 0;

        Bitmap bmp = wantQr && hasQr ? decode(qrFile()) : null;

        if (!wantPhone && bmp == null) {
            box.addView(Ui.muted(this, "Пока не настроено: добавьте QR-код или номер телефона."));
            Button setup = Ui.button(this, "Открыть настройки",
                    v -> startActivity(new Intent(this, QrSettingsActivity.class)));
            Ui.addButton(box, setup);
            return;
        }

        int screenH = getResources().getDisplayMetrics().heightPixels;

        // Номер без кода — по центру экрана, во всю ширину.
        if (wantPhone && bmp == null) {
            LinearLayout holder = new LinearLayout(this);
            holder.setGravity(Gravity.CENTER);
            holder.addView(phoneView(), new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            box.addView(holder, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, (int) (screenH * 0.6)));
            return;
        }

        if (wantPhone && st.qrPhoneTop) {
            box.addView(phoneView());
        }

        if (bmp != null) {
            ImageView iv = new ImageView(this);
            iv.setImageBitmap(bmp);
            iv.setAdjustViewBounds(true);
            iv.setScaleType(ImageView.ScaleType.FIT_CENTER);
            LinearLayout holder = new LinearLayout(this);
            holder.setGravity(Gravity.CENTER);
            int h = (int) (screenH * (wantPhone ? 0.55 : 0.7));
            holder.addView(iv, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, h));
            box.addView(holder);
        }

        if (wantPhone && !st.qrPhoneTop) {
            box.addView(phoneView());
        }
    }

    private TextView phoneView() {
        TextView t = new TextView(this);
        t.setText(QrSettingsActivity.prettyPhone(store.settings.qrPhone));
        t.setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, Ui.car ? 56 : 38);
        t.setGravity(Gravity.CENTER);
        t.setSingleLine(true);
        t.setTextColor(Ui.textColor);
        t.setTypeface(t.getTypeface(), android.graphics.Typeface.BOLD);
        t.setPadding(0, Ui.dp(this, 12), 0, Ui.dp(this, 12));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        t.setLayoutParams(lp);
        return t;
    }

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
}

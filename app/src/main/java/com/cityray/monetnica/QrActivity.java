package com.cityray.monetnica;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.os.Build;
import android.os.Bundle;
import android.os.SystemClock;
import android.view.MotionEvent;
import android.view.View;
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

    private long lastTap;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        Ui.applyTheme(this);
        store = Store.get(this);
        hideSystemUi();
    }

    /** Экран для пассажира: без строки состояния и кнопок навигации. */
    private void hideSystemUi() {
        View decor = getWindow().getDecorView();
        decor.setSystemUiVisibility(View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
                | View.SYSTEM_UI_FLAG_FULLSCREEN
                | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                | View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION);
    }

    @Override
    public void onWindowFocusChanged(boolean hasFocus) {
        super.onWindowFocusChanged(hasFocus);
        if (hasFocus) hideSystemUi();
    }

    /** Двойное касание закрывает экран — водителю не нужно искать «назад». */
    @Override
    public boolean dispatchTouchEvent(MotionEvent ev) {
        if (ev.getActionMasked() == MotionEvent.ACTION_UP) {
            long now = SystemClock.elapsedRealtime();
            if (now - lastTap < 400) {
                finish();
                return true;
            }
            lastTap = now;
        }
        return super.dispatchTouchEvent(ev);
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
        final String payCardId = getIntent() == null ? null : getIntent().getStringExtra("cardId");
        Card payCard = payCardId == null ? null : store.settings.cardById(payCardId);
        LinearLayout box = Ui.screen(this, payCard == null ? "Оплата" : "Оплата · " + payCard.name, -1);

        boolean wantQr = st.qrShow != 1;
        boolean wantPhone = st.qrShow != 0 && !st.qrPhone.isEmpty();
        boolean hasQr = qrFile().exists() && qrFile().length() > 0;

        Bitmap bmp = wantQr && hasQr ? decode(qrFile()) : null;

        if (!wantPhone && bmp == null) {
            box.addView(Ui.muted(this, "Пока не настроено: добавьте QR-код или номер телефона."));
            Button setup = Ui.button(this, "Открыть настройки",
                    v -> startActivity(new Intent(this, QrSettingsActivity.class)));
            Ui.addButton(box, setup);
            addPayNext(box, payCardId);
            return;
        }

        int screenH = getResources().getDisplayMetrics().heightPixels;

        // Номер без кода — по центру экрана, во всю ширину.
        if (wantPhone && bmp == null) {
            LinearLayout holder = new LinearLayout(this);
            holder.setGravity(Gravity.CENTER);
            holder.addView(numberBlock(), new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            box.addView(holder, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, (int) (screenH * 0.6)));
            addPayNext(box, payCardId);
            return;
        }

        if (wantPhone && st.qrPhoneTop) {
            box.addView(numberBlock());
        }

        if (bmp != null) {
            ImageView iv = new ImageView(this);
            iv.setImageBitmap(bmp);
            iv.setContentDescription("QR-код для оплаты");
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
            box.addView(numberBlock());
        }

        // Подсказка только если экран открыт виджетом: водитель знает, как закрыть.
        if (getIntent() != null && getIntent().hasExtra(Widgets.EXTRA_ACTION)) {
            android.widget.TextView hint = Ui.muted(this, "двойное касание — закрыть");
            hint.setGravity(Gravity.CENTER);
            box.addView(hint);
        }
        addPayNext(box, payCardId);
    }

    /** Оплата на карту: после показа QR — «Далее» к вводу сумм. */
    private void addPayNext(LinearLayout box, final String cardId) {
        if (cardId == null) return;
        Button next = Ui.button(this, "Далее", v -> {
            startActivity(new Intent(this, CardPayActivity.class).putExtra("cardId", cardId));
            finish();
        });
        Ui.addButton(box, next);
    }

    /** Номер с подписью: подпись ставится над или под номером по настройке. */
    private LinearLayout numberBlock() {
        Settings st = store.settings;
        String caption = st.qrCaption == null ? "" : st.qrCaption.trim();

        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setGravity(Gravity.CENTER);
        col.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        if (!caption.isEmpty() && st.qrCaptionTop) col.addView(captionView(caption));
        col.addView(phoneView());
        if (!caption.isEmpty() && !st.qrCaptionTop) col.addView(captionView(caption));
        return col;
    }

    private FitText phoneView() {
        FitText t = new FitText(this);
        t.setText(QrSettingsActivity.prettyPhone(store.settings.qrPhone));
        t.setGravity(Gravity.CENTER);
        t.setTextColor(Ui.textColor);
        t.setTypeface(t.getTypeface(), android.graphics.Typeface.BOLD);
        t.setPadding(Ui.dp(this, 4), Ui.dp(this, 12), Ui.dp(this, 4), Ui.dp(this, 12));
        t.setMaxTextSize(Ui.dp(this, Ui.car ? 150 : 96));
        t.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        return t;
    }

    private TextView captionView(String text) {
        TextView t = new TextView(this);
        t.setText(text);
        t.setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, Ui.car ? 32 : 22);
        t.setGravity(Gravity.CENTER);
        t.setTextColor(Ui.accentColor);
        t.setTypeface(t.getTypeface(), android.graphics.Typeface.BOLD);
        t.setSingleLine(true);
        t.setPadding(0, Ui.dp(this, 4), 0, Ui.dp(this, 4));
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

package com.cityray.monetnica;

import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.RadioButton;
import android.widget.RadioGroup;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;

/** Настройки экрана оплаты: что показывать пассажиру и номер телефона. */
public class QrSettingsActivity extends Activity {

    private static final int PICK = 42;

    private Store store;
    private LinearLayout box;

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
        final Settings st = store.settings;
        box = Ui.screen(this, "Настройки QR", -1);

        LinearLayout c = Ui.card(this);
        c.addView(Ui.h2(this, "Что показывать"));
        c.addView(Ui.muted(this, "Этот экран открывается кнопкой QR на главной."));

        final RadioGroup show = new RadioGroup(this);
        String[] names = {"Только QR-код", "Только номер телефона", "QR-код и номер"};
        for (int i = 0; i < names.length; i++) {
            RadioButton rb = new RadioButton(this);
            rb.setId(7100 + i);
            rb.setText(names[i]);
            rb.setTextColor(Ui.textColor);
            rb.setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, Ui.car ? 24 : 16);
            show.addView(rb);
            if (st.qrShow == i) show.check(7100 + i);
        }
        show.setOnCheckedChangeListener((g, id) -> {
            st.qrShow = id - 7100;
            store.save();
            render();
        });
        c.addView(show);

        c.addView(Ui.muted(this, "Номер телефона"));
        final EditText phone = Ui.text(this, "+7-705-123-45-67");
        phone.setInputType(InputType.TYPE_CLASS_PHONE);
        phone.setText(pretty(st.qrPhone));
        phone.setSelection(phone.getText().length());
        phone.addTextChangedListener(new PhoneMask(st, phone));
        c.addView(phone);
        c.addView(Ui.muted(this, "Можно вводить без маски: 87051234567 или 77051234567."));

        c.addView(Ui.muted(this, "Подпись рядом с номером"));
        final EditText caption = Ui.text(this, "например kaspi.kz");
        caption.setText(st.qrCaption);
        caption.setSelection(caption.getText().length());
        caption.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence s, int a, int b, int c) {
            }

            public void onTextChanged(CharSequence s, int a, int b, int c) {
            }

            public void afterTextChanged(Editable s) {
                st.qrCaption = s.toString();
                store.save();
            }
        });
        c.addView(caption);
        c.addView(Ui.muted(this, "Например «kaspi.kz», чтобы было понятно, что номер для оплаты."));

        final RadioGroup capPos = new RadioGroup(this);
        String[] capNames = {"Подпись под номером", "Подпись над номером"};
        for (int i = 0; i < capNames.length; i++) {
            RadioButton rb = new RadioButton(this);
            rb.setId(7300 + i);
            rb.setText(capNames[i]);
            rb.setTextColor(Ui.textColor);
            rb.setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, Ui.car ? 24 : 16);
            capPos.addView(rb);
        }
        capPos.check(st.qrCaptionTop ? 7301 : 7300);
        capPos.setOnCheckedChangeListener((g, id) -> {
            st.qrCaptionTop = id == 7301;
            store.save();
        });
        c.addView(capPos);

        c.addView(Ui.muted(this, "Где номер"));
        final RadioGroup pos = new RadioGroup(this);
        String[] posNames = {"Номер снизу от QR", "Номер сверху от QR"};
        for (int i = 0; i < posNames.length; i++) {
            RadioButton rb = new RadioButton(this);
            rb.setId(7200 + i);
            rb.setText(posNames[i]);
            rb.setTextColor(Ui.textColor);
            rb.setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, Ui.car ? 24 : 16);
            pos.addView(rb);
        }
        pos.check(st.qrPhoneTop ? 7201 : 7200);
        pos.setOnCheckedChangeListener((g, id) -> {
            st.qrPhoneTop = id == 7201;
            store.save();
        });
        c.addView(pos);
        box.addView(c);

        LinearLayout pic = Ui.card(this);
        pic.addView(Ui.h2(this, "Картинка QR-кода"));
        if (qrFile().exists() && qrFile().length() > 0) {
            pic.addView(Ui.muted(this, "Картинка загружена."));
            Button change = Ui.ghost(this, "Заменить картинку", v -> pick());
            Ui.addButton(pic, change);
        } else {
            pic.addView(Ui.muted(this, "Как взять код в Kaspi:\n\n"
                    + "1. Внизу нажмите «Сервисы».\n"
                    + "2. Выберите «Самозанятый».\n"
                    + "3. Нажмите «Распечатать QR-код».\n"
                    + "4. В открывшемся PDF увеличьте код и сделайте скриншот.\n"
                    + "5. Обрежьте края и сохраните картинку.\n"
                    + "6. Загрузите её кнопкой ниже."));
            Button load = Ui.button(this, "Загрузить QR код", v -> pick());
            Ui.addButton(pic, load);
        }
        box.addView(pic);

        Button preview = Ui.ghost(this, "Как это увидит пассажир",
                v -> startActivity(new Intent(this, QrActivity.class)));
        Ui.addButton(box, preview);
    }

    /** Маска с сохранением позиции курсора: цифры больше не прыгают. */
    private class PhoneMask implements TextWatcher {
        private final Settings st;
        private final EditText field;
        private boolean lock;

        PhoneMask(Settings st, EditText field) {
            this.st = st;
            this.field = field;
        }

        public void beforeTextChanged(CharSequence s, int a, int b, int c) {
        }

        public void onTextChanged(CharSequence s, int a, int b, int c) {
        }

        public void afterTextChanged(Editable s) {
            if (lock) return;
            int caret = field.getSelectionEnd();
            if (caret < 0) caret = s.length();
            int digitsBefore = 0;
            for (int i = 0; i < caret && i < s.length(); i++) {
                if (Character.isDigit(s.charAt(i))) digitsBefore++;
            }

            String digits = normalize(s.toString());
            String formatted = pretty(digits);

            lock = true;
            try {
                st.qrPhone = digits;
                store.save();
                if (!formatted.equals(s.toString())) {
                    field.setText(formatted);
                    field.setSelection(positionForDigit(formatted, digitsBefore));
                }
            } finally {
                lock = false;
            }
        }
    }

    /** Позиция сразу после n-й цифры — чтобы курсор оставался там, где печатали. */
    private int positionForDigit(String text, int n) {
        if (n <= 0) return 0;
        int seen = 0;
        for (int i = 0; i < text.length(); i++) {
            if (Character.isDigit(text.charAt(i))) {
                seen++;
                if (seen == n) return i + 1;
            }
        }
        return text.length();
    }

    private String normalize(String raw) {
        StringBuilder d = new StringBuilder();
        for (char ch : raw.toCharArray()) if (Character.isDigit(ch)) d.append(ch);
        String s = d.toString();
        if (s.isEmpty()) return "";
        if (s.length() == 10) s = "7" + s;
        if (s.charAt(0) == '8') s = "7" + s.substring(1);
        if (s.length() > 11) s = s.substring(0, 11);
        return s;
    }

    /** Формат +7-705-123-45-67 из одних цифр. */
    static String prettyPhone(String digits) {
        if (digits == null || digits.isEmpty()) return "";
        StringBuilder out = new StringBuilder("+7");
        String rest = digits.startsWith("7") ? digits.substring(1) : digits;
        if (rest.length() > 0) out.append('-').append(rest.substring(0, Math.min(3, rest.length())));
        if (rest.length() > 3) out.append('-').append(rest.substring(3, Math.min(6, rest.length())));
        if (rest.length() > 6) out.append('-').append(rest.substring(6, Math.min(8, rest.length())));
        if (rest.length() > 8) out.append('-').append(rest.substring(8, Math.min(10, rest.length())));
        return out.toString();
    }

    private String pretty(String digits) {
        return prettyPhone(digits);
    }

    private void pick() {
        Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        i.addCategory(Intent.CATEGORY_OPENABLE);
        i.setType("image/*");
        try {
            startActivityForResult(i, PICK);
        } catch (ActivityNotFoundException e) {
            Intent g = new Intent(Intent.ACTION_GET_CONTENT);
            g.addCategory(Intent.CATEGORY_OPENABLE);
            g.setType("image/*");
            try {
                startActivityForResult(g, PICK);
            } catch (Exception e2) {
                Ui.toast(this, "На устройстве нет выбора файлов");
            }
        }
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode != PICK || resultCode != RESULT_OK || data == null || data.getData() == null) {
            return;
        }
        Uri uri = data.getData();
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
            while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
            out.close();
            in.close();

            Bitmap bmp = decode(tmp);
            if (bmp == null) {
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

    private Bitmap shrink(Bitmap src, int max) {
        int w = src.getWidth();
        int h = src.getHeight();
        int big = Math.max(w, h);
        if (big <= max) return src;
        double k = (double) max / big;
        return Bitmap.createScaledBitmap(src, (int) (w * k), (int) (h * k), true);
    }
}

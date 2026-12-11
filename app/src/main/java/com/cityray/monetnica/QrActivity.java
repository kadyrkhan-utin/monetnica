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
import android.view.Gravity;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.RadioButton;
import android.widget.RadioGroup;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;

/**
 * Экран QR: картинка из Kaspi и номер телефона.
 * Водитель сам выбирает, что показывать пассажиру: код, номер или оба.
 */
public class QrActivity extends Activity {

    private static final int PICK = 41;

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
        Settings st = store.settings;
        box = Ui.screen(this, "QR-код", -1);

        settingsCard();
        previewCard();

        if (st.qrShow != 1) {
            if (qrFile().exists() && qrFile().length() > 0) {
                Button change = Ui.ghost(this, "Заменить картинку", v -> pick());
                Ui.addButton(box, change);
            } else {
                Button load = Ui.button(this, "Загрузить QR код", v -> pick());
                Ui.addButton(box, load);
            }
        }
    }

    private void settingsCard() {
        final Settings st = store.settings;
        LinearLayout c = Ui.card(this);
        c.addView(Ui.h2(this, "Что показывать"));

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
        phone.addTextChangedListener(new TextWatcher() {
            private boolean lock;

            public void beforeTextChanged(CharSequence s, int a, int b, int c) {
            }

            public void onTextChanged(CharSequence s, int a, int b, int c) {
            }

            public void afterTextChanged(Editable s) {
                if (lock) return;
                lock = true;
                String digits = normalize(s.toString());
                st.qrPhone = digits;
                store.save();
                String text = pretty(digits);
                if (!text.equals(s.toString())) {
                    phone.setText(text);
                    phone.setSelection(phone.getText().length());
                }
                lock = false;
            }
        });
        c.addView(phone);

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
            render();
        });
        c.addView(pos);

        box.addView(c);
    }

    private void previewCard() {
        final Settings st = store.settings;
        LinearLayout c = Ui.card(this);

        boolean wantQr = st.qrShow != 1;
        boolean wantPhone = st.qrShow != 0;

        if (wantPhone) {
            if (st.qrPhone.isEmpty()) {
                c.addView(Ui.muted(this, "Номер не введён. Впишите его выше — он появится здесь."));
            } else if (st.qrPhoneTop) {
                c.addView(phoneView());
            }
        }

        if (wantQr) {
            if (!qrFile().exists() || qrFile().length() == 0) {
                c.addView(Ui.muted(this, "QR-код не добавлен. Его берут в приложении Kaspi:\n\n"
                        + "1. Внизу нажмите «Сервисы».\n"
                        + "2. Выберите «Самозанятый».\n"
                        + "3. Нажмите «Распечатать QR-код».\n"
                        + "4. В открывшемся PDF увеличьте код и сделайте скриншот.\n"
                        + "5. Обрежьте края и сохраните картинку.\n"
                        + "6. Загрузите её кнопкой ниже."));
            } else {
                Bitmap bmp = decode(qrFile());
                if (bmp == null) {
                    c.addView(Ui.muted(this, "Файл не читается как картинка. Загрузите JPG или PNG."));
                } else {
                    ImageView iv = new ImageView(this);
                    iv.setImageBitmap(bmp);
                    iv.setAdjustViewBounds(true);
                    iv.setScaleType(ImageView.ScaleType.FIT_CENTER);
                    int h = (int) (getResources().getDisplayMetrics().heightPixels
                            * (wantPhone ? 0.45 : 0.6));
                    LinearLayout holder = new LinearLayout(this);
                    holder.setGravity(Gravity.CENTER);
                    holder.addView(iv, new LinearLayout.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT, h));
                    c.addView(holder);
                }
            }
        }

        if (wantPhone && !st.qrPhoneTop && !st.qrPhone.isEmpty()) {
            c.addView(phoneView());
        }

        box.addView(c);
    }

    private android.widget.TextView phoneView() {
        android.widget.TextView t = new android.widget.TextView(this);
        t.setText(pretty(store.settings.qrPhone));
        t.setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, Ui.car ? 40 : 28);
        t.setGravity(Gravity.CENTER);
        t.setTextColor(Ui.textColor);
        t.setTypeface(t.getTypeface(), android.graphics.Typeface.BOLD);
        t.setPadding(0, Ui.dp(this, 12), 0, Ui.dp(this, 12));
        return t;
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

    private String pretty(String digits) {
        if (digits == null || digits.isEmpty()) return "";
        StringBuilder out = new StringBuilder("+7");
        String rest = digits.startsWith("7") ? digits.substring(1) : digits;
        if (rest.length() > 0) out.append('-').append(rest.substring(0, Math.min(3, rest.length())));
        if (rest.length() > 3) out.append('-').append(rest.substring(3, Math.min(6, rest.length())));
        if (rest.length() > 6) out.append('-').append(rest.substring(6, Math.min(8, rest.length())));
        if (rest.length() > 8) out.append('-').append(rest.substring(8, Math.min(10, rest.length())));
        return out.toString();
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

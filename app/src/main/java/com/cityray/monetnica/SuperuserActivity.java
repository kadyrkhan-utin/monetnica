package com.cityray.monetnica;

import android.app.Activity;
import android.os.Bundle;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;

import java.security.MessageDigest;

/**
 * Служебный вход: адрес обновлений и PIN.
 * Открывается семью нажатиями по версии в «О программе», дальше спрашивает PIN.
 */
public class SuperuserActivity extends Activity {

    private Store store;
    private LinearLayout box;
    private boolean authorized = false;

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

    private void render() {
        box = Ui.screen(this, "Служебный вход", -1);
        if (store.settings.superPin.isEmpty()) {
            renderSetPin();
        } else if (!authorized) {
            renderAskPin();
        } else {
            renderEditor();
        }
    }

    // ---------- PIN ----------

    private void renderSetPin() {
        box.addView(Ui.h2(this, "PIN ещё не задан"));
        box.addView(Ui.muted(this, "Придумайте PIN из 4–8 цифр. Он нужен, чтобы менять "
                + "служебные настройки мог только вы. Забыли — сброс данных программы."));

        final EditText pin1 = Ui.number(this, "PIN");
        final EditText pin2 = Ui.number(this, "повторите PIN");
        box.addView(pin1);
        box.addView(pin2);

        Button save = Ui.button(this, "Сохранить PIN", v -> {
            String a = pin1.getText().toString().trim();
            String c = pin2.getText().toString().trim();
            if (a.length() < 4) {
                Ui.toast(this, "PIN короче 4 цифр");
                return;
            }
            if (!a.equals(c)) {
                Ui.toast(this, "PIN не совпадает");
                return;
            }
            store.settings.superPin = hash(a);
            store.save();
            authorized = true;
            render();
        });
        Ui.addButton(box, save);
    }

    private void renderAskPin() {
        box.addView(Ui.h2(this, "Введите PIN"));
        final EditText pin = Ui.number(this, "PIN");
        box.addView(pin);

        Button ok = Ui.button(this, "Войти", v -> {
            if (hash(pin.getText().toString().trim()).equals(store.settings.superPin)) {
                authorized = true;
                render();
            } else {
                Ui.toast(this, "Неверный PIN");
            }
        });
        Ui.addButton(box, ok);
    }

    static String hash(String s) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] d = md.digest(s.getBytes("UTF-8"));
            StringBuilder sb = new StringBuilder();
            for (byte b : d) sb.append(String.format("%02x", b));
            return sb.toString();
        } catch (Exception e) {
            return s;
        }
    }

    // ---------- редактор ----------

    private void renderEditor() {
        box.addView(Ui.h2(this, "Обновления"));
        box.addView(Ui.muted(this, "Адрес файла-описания обновлений (JSON). По умолчанию — репозиторий программы."));
        box.addView(Ui.row(this, "Сейчас", Updater.url(this)));
        Button upd = Ui.ghost(this, "Изменить адрес обновлений", v -> updateUrlDialog());
        Ui.addButton(box, upd);
        Button reset = Ui.ghost(this, "Вернуть адрес репозитория", v -> {
            store.settings.updateUrl = "";
            store.save();
            render();
        });
        Ui.addButton(box, reset);

        Button pin = Ui.ghost(this, "Сменить PIN", v -> changePin());
        Ui.addButton(box, pin);

        box.addView(Ui.muted(this, "Ссылки сообщества задаются разработчиком при сборке программы."));
    }

    private void updateUrlDialog() {
        final EditText url = Ui.text(this, "https://.../update.json");
        url.setText(store.settings.updateUrl);
        Ui.dialog(this).setTitle("Адрес обновлений").setView(url)
                .setMessage("Файл JSON с полями versionCode, versionName, url, sha256, notes.")
                .setNegativeButton("Отмена", null)
                .setPositiveButton("Сохранить", (d, w) -> {
                    store.settings.updateUrl = url.getText().toString().trim();
                    store.save();
                    render();
                }).show();
    }

    private void changePin() {
        final EditText pin1 = Ui.number(this, "новый PIN");
        final EditText pin2 = Ui.number(this, "повторите PIN");
        LinearLayout v = new LinearLayout(this);
        v.setOrientation(LinearLayout.VERTICAL);
        v.setPadding(Ui.dp(this, 20), Ui.dp(this, 8), Ui.dp(this, 20), 0);
        v.addView(pin1);
        v.addView(pin2);

        Ui.dialog(this).setTitle("Смена PIN").setView(v)
                .setNegativeButton("Отмена", null)
                .setPositiveButton("Сохранить", (d, w) -> {
                    String a = pin1.getText().toString().trim();
                    if (a.length() < 4) {
                        Ui.toast(this, "PIN короче 4 цифр");
                        return;
                    }
                    if (!a.equals(pin2.getText().toString().trim())) {
                        Ui.toast(this, "PIN не совпадает");
                        return;
                    }
                    store.settings.superPin = hash(a);
                    store.save();
                    Ui.toast(this, "PIN изменён");
                }).show();
    }
}

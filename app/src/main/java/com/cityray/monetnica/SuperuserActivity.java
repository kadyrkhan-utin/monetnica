package com.cityray.monetnica;

import android.app.Activity;
import android.os.Bundle;
import android.view.Gravity;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.security.MessageDigest;

/**
 * Служебный вход: правка ссылок сообщества и PIN.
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
        box.addView(Ui.muted(this, "Придумайте PIN из 4–8 цифр. Он нужен, чтобы менять ссылки "
                + "сообщества мог только вы. Забыли — сброс данных программы."));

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
        box.addView(Ui.h2(this, "Ссылки сообщества"));
        box.addView(Ui.muted(this, "Эти ссылки видят все пользователи на главном экране. "
                + "Пустая ссылка не показывается."));

        for (final Link l : store.settings.links) {
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.VERTICAL);
            row.setPadding(0, Ui.dp(this, 9), 0, Ui.dp(this, 9));

            LinearLayout top = new LinearLayout(this);
            top.setOrientation(LinearLayout.HORIZONTAL);
            top.setGravity(Gravity.CENTER_VERTICAL);

            TextView nm = Ui.body(this, C.linkKindName(l.kind) + " · " + l.title);
            nm.setTypeface(nm.getTypeface(), android.graphics.Typeface.BOLD);
            top.addView(nm, new LinearLayout.LayoutParams(0,
                    ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            top.addView(Ui.link(this, "изм.", v -> linkDialog(l)));
            Button del = Ui.link(this, "×", v -> {
                store.settings.links.remove(l);
                store.save();
                render();
            });
            del.setTextColor(Ui.dangerColor);
            top.addView(del);
            row.addView(top);

            row.addView(Ui.muted(this, l.url.isEmpty() ? "ссылка не задана" : l.url));

            final CheckBox on = new CheckBox(this);
            on.setText("Показывать на главном");
            on.setTextColor(Ui.textColor);
            on.setChecked(l.visible);
            on.setOnCheckedChangeListener((b, v) -> {
                l.visible = v;
                store.save();
            });
            row.addView(on);
            box.addView(row);

            android.view.View d = new android.view.View(this);
            d.setBackgroundColor(Ui.strokeColor);
            box.addView(d, new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, 1));
        }

        Button add = Ui.ghost(this, "+ Ссылка", v -> linkDialog(null));
        Ui.addButton(box, add);

        box.addView(Ui.divider(this));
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

        box.addView(Ui.muted(this, "Ссылки хранятся в файле данных. При полном сбросе вернутся "
                + "зашитые в программу значения."));
    }

    private void linkDialog(final Link existing) {
        final Link l = existing == null ? new Link() : existing;

        LinearLayout v = new LinearLayout(this);
        v.setOrientation(LinearLayout.VERTICAL);
        v.setPadding(Ui.dp(this, 20), Ui.dp(this, 8), Ui.dp(this, 20), 0);

        final EditText title = Ui.text(this, "подпись, например «Канал в Telegram»");
        title.setText(l.title);
        v.addView(title);

        final EditText url = Ui.text(this, "ссылка или номер телефона");
        url.setText(l.url);
        v.addView(url);

        v.addView(Ui.muted(this, "Тип"));
        final android.widget.RadioGroup rg = new android.widget.RadioGroup(this);
        for (int i = 0; i < C.LINK_KINDS.length; i++) {
            android.widget.RadioButton rb = new android.widget.RadioButton(this);
            rb.setId(5000 + i);
            rb.setText(C.linkKindName(C.LINK_KINDS[i]));
            rb.setTextColor(Ui.textColor);
            rg.addView(rb);
            if (C.LINK_KINDS[i].equals(l.kind)) rg.check(5000 + i);
        }
        v.addView(rg);

        Ui.dialog(this).setTitle(existing == null ? "Новая ссылка" : "Ссылка").setView(v)
                .setNegativeButton("Отмена", null)
                .setPositiveButton("Сохранить", (d, w) -> {
                    String t = title.getText().toString().trim();
                    String u = url.getText().toString().trim();
                    if (t.isEmpty()) t = C.linkKindName(C.LINK_KINDS[rg.getCheckedRadioButtonId() - 5000]);
                    l.title = t;
                    l.url = u;
                    l.kind = C.LINK_KINDS[rg.getCheckedRadioButtonId() - 5000];
                    l.visible = !u.isEmpty();
                    if (existing == null) store.settings.links.add(l);
                    store.save();
                    render();
                }).show();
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

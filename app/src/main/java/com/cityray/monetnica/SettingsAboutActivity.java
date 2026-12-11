package com.cityray.monetnica;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.widget.Button;
import android.widget.LinearLayout;

/** О программе: версия, служебный вход, ссылки сообщества, обновления. */
public class SettingsAboutActivity extends Activity {

    private Store store;
    private LinearLayout box;
    private int taps = 0;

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

    private String section = "";

    private void render() {
        section = getIntent().getStringExtra("section");
        if (section == null) section = "";
        boolean social = "social".equals(section);
        box = Ui.screen(this, social ? "Соцсети" : "О программе", -1);

        if (!social) {
        LinearLayout c = Ui.card(this);
        c.addView(Ui.h2(this, "Монетница " + Updater.currentName(this)));
        c.addView(Ui.muted(this, "Учёт смены таксиста: наличные по номиналам, Kaspi, Яндекс Про "
                + "с разбором удержаний, расходы, одометр и чистая прибыль."));
        c.addView(Ui.muted(this, "Данные хранятся только на этом устройстве. "
                + "Продукт сообщества «10kz — Профсоюз Водителей Такси»."));

        Button ver = Ui.link(this, "Служебный вход · нажмите 7 раз", v -> {
            taps++;
            if (taps >= 7) {
                taps = 0;
                startActivity(new Intent(this, SuperuserActivity.class));
            } else {
                Ui.toast(this, "Ещё " + (7 - taps));
            }
        });
        Ui.addButton(c, ver);
        box.addView(c);
        }

        LinearLayout l = Ui.card(this);
        l.addView(Ui.h2(this, "Ссылки сообщества"));
        l.addView(Ui.muted(this, "Меняются только через служебный вход."));
        for (Link link : store.settings.links) {
            if (!link.visible) continue;
            l.addView(Ui.row(this, link.title, link.url.isEmpty() ? "не задана" : link.url));
        }
        box.addView(l);

        if (social) return;

        LinearLayout u = Ui.card(this);
        u.addView(Ui.h2(this, "Обновление программы"));
        u.addView(Ui.row(this, "Адрес", "репозиторий программы"));
        u.addView(Ui.muted(this, Updater.DEFAULT_URL));
        Button check = Ui.ghost(this, "Проверить обновление", v -> checkUpdate());
        Ui.addButton(u, check);
        box.addView(u);

        LinearLayout err = Ui.card(this);
        err.addView(Ui.h2(this, "Ошибки ПО"));
        err.addView(Ui.muted(this, "Программа пишет журнал ошибок. Отправьте его разработчику — "
                + "по нему видно, что случилось."));
        Button report = Ui.ghost(this, "Отправить журнал ошибок", v -> {
            Diag.info(this, "нажата кнопка отчёта: смен " + store.shifts.size()
                    + ", активная " + (store.activeShift() == null ? "нет" : "есть")
                    + ", данных " + store.shifts.size() + " шт.");
            Diag.write(this, "по кнопке", null);
            Diag.report(this);
        });
        Ui.addButton(err, report);
        box.addView(err);
    }

    private void checkUpdate() {
        Ui.toast(this, "Проверяем…");
        Updater.check(this, new Updater.Callback() {
            @Override
            public void ok(final Updater.Info info) {
                runOnUiThread(() -> {
                    if (info == null) {
                        Ui.info(SettingsAboutActivity.this, "Обновлений нет",
                                "Установлена последняя версия " + Updater.currentName(SettingsAboutActivity.this) + ".");
                    } else {
                        Ui.info(SettingsAboutActivity.this, "Доступно обновление " + info.versionName,
                                (info.notes.isEmpty() ? "" : info.notes + "\n\n")
                                        + "Откройте главный экран — там будет кнопка «Обновить».");
                    }
                });
            }

            @Override
            public void fail(final String error) {
                runOnUiThread(() -> Ui.info(SettingsAboutActivity.this,
                        "Не удалось проверить обновления", error.isEmpty() ? "Адрес не задан." : error));
            }
        });
    }
}

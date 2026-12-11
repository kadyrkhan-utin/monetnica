package com.cityray.monetnica;

import android.app.Activity;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.Calendar;

/** Главный экран: сообщество, текущая смена, итоги за период, последние смены. */
public class MainActivity extends Activity {

    private Store store;
    private LinearLayout box;
    private int periodMode = 0;
    private Updater.Info update;
    private boolean checkStarted = false;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        Ui.applyTheme(this);
        store = Store.get(this);
        if (b != null) periodMode = b.getInt("period", 0);
        routeWidgetAction();
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        routeWidgetAction();
    }

    /** Виджет просит открыть конкретное окно: заправка, расход или оплата. */
    private void routeWidgetAction() {
        Intent i = getIntent();
        if (i == null) return;
        String action = i.getStringExtra(Widgets.EXTRA_ACTION);
        if (action == null) return;
        i.removeExtra(Widgets.EXTRA_ACTION);

        Shift active = store.activeShift();
        if (active == null) {
            startActivity(new Intent(this, ShiftStartActivity.class));
            return;
        }
        startActivity(new Intent(this, ShiftActivity.class)
                .putExtra("shiftId", active.id)
                .putExtra(Widgets.EXTRA_ACTION, action));
    }

    @Override
    protected void onResume() {
        super.onResume();
        render();
    }

    @Override
    protected void onSaveInstanceState(Bundle out) {
        super.onSaveInstanceState(out);
        out.putInt("period", periodMode);
    }

    private void render() {
        box = Ui.screen(this, "Монетница", Ui.TAB_HOME, "v" + Updater.currentName(this));
        updateCard();
        header();
        quickActions();
        socialRow();
        if (store.settings.showMainShift) activeShiftCard();
        else compactShiftCard();
        if (store.settings.showMainTotals) totalsCard();
        if (!checkStarted) {
            checkStarted = true;
            checkUpdates(false);
        }
    }

    // ---------- обновление ----------

    private void updateCard() {
        if (update == null) return;
        LinearLayout c = Ui.card(this);
        c.addView(Ui.h2(this, "Доступно обновление " + update.versionName));
        if (!update.notes.isEmpty()) {
            c.addView(Ui.muted(this, update.notes));
        }
        Button b = Ui.button(this, "Обновить", v -> startUpdate());
        Ui.addButton(c, b);
        box.addView(c);
    }

    private void checkUpdates(final boolean showResult) {
        if (!Updater.hasUrl(this)) {
            if (showResult) {
                Ui.info(this, "Обновления не настроены",
                        "Адрес файла обновлений задаёт суперпользователь: «О программе» → 7 нажатий по версии → PIN → «Адрес обновлений».");
            }
            return;
        }
        Updater.check(this, new Updater.Callback() {
            @Override
            public void ok(final Updater.Info info) {
                runOnUiThread(() -> {
                    update = info;
                    if (showResult && info == null) {
                        Ui.info(MainActivity.this, "Обновлений нет",
                                "Установлена последняя версия " + Updater.currentName(MainActivity.this) + ".");
                    }
                    if (info != null) render();
                });
            }

            @Override
            public void fail(final String error) {
                runOnUiThread(() -> {
                    if (showResult) {
                        Ui.info(MainActivity.this, "Не удалось проверить обновления",
                                error.isEmpty() ? "Адрес обновлений не задан." : error);
                    }
                });
            }
        });
    }

    private void startUpdate() {
        if (update == null) return;
        if (Updater.needsInstallPermission(this)) {
            Ui.confirm(this, "Нужно разрешение",
                    "Чтобы установить обновление, разрешите программе установку приложений. "
                            + "Откроются настройки — включите «Разрешить установку из этого источника».",
                    "Открыть настройки", () -> Updater.openInstallPermission(this));
            return;
        }
        final android.app.AlertDialog progress = Ui.dialog(this)
                .setTitle("Обновление " + update.versionName)
                .setMessage("Скачиваем файл…")
                .setCancelable(false)
                .create();
        progress.show();

        final Updater.Info info = update;
        Updater.download(this, info, new Updater.DownloadCallback() {
            @Override
            public void done(final java.io.File apk) {
                runOnUiThread(() -> {
                    progress.dismiss();
                    Ui.confirm(MainActivity.this, "Установить обновление?",
                            "Файл скачан и проверен. Сейчас откроется системный установщик; "
                                    + "данные и настройки сохранятся.",
                            "Установить", () -> Updater.install(MainActivity.this, apk));
                });
            }

            @Override
            public void fail(final String error) {
                runOnUiThread(() -> {
                    progress.dismiss();
                    Ui.info(MainActivity.this, "Не удалось скачать", error);
                });
            }
        });
    }

    // ---------- шапка и сообщество ----------

    private void header() {
        LinearLayout c = Ui.card(this);
        c.addView(Ui.muted(this, "10kz — Профсоюз Водителей Такси"));

        ArrayList<Link> visible = new ArrayList<>();
        for (Link l : store.settings.links) {
            if (l.visible && l.url != null && !l.url.trim().isEmpty()) visible.add(l);
        }
        if (visible.isEmpty()) {
            c.addView(Ui.muted(this, "Ссылки сообщества не заданы."));
        }
        for (final Link l : visible) {
            Button b = Ui.ghost(this, C.linkKindName(l.kind) + " · " + l.title, v -> openLink(l));
            b.setTextColor(Ui.accentColor);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            lp.topMargin = Ui.dp(this, 8);
            c.addView(b, lp);
        }
        box.addView(c);
    }

    private void openLink(Link l) {
        String url = l.url == null ? "" : l.url.trim();
        if (url.isEmpty()) {
            new android.app.AlertDialog.Builder(this)
                    .setTitle("Опция не реализована")
                    .setMessage(l.title + "\n\nСсылка пока не внедрена в программу.")
                    .setPositiveButton("Понятно", null)
                    .show();
            return;
        }
        try {
            Intent i;
            if (C.L_PHONE.equals(l.kind)) {
                i = new Intent(Intent.ACTION_DIAL, Uri.parse("tel:" + url.replace(" ", "")));
            } else {
                if (!url.startsWith("http")) url = "https://" + url;
                i = new Intent(Intent.ACTION_VIEW, Uri.parse(url));
            }
            startActivity(i);
        } catch (Exception e) {
            Ui.toast(this, "Не нашёл приложение для ссылки: " + url);
        }
    }

    // ---------- текущая смена ----------

    private void activeShiftCard() {
        Shift active = store.activeShift();
        LinearLayout c = Ui.card(this);

        if (active == null) {
            Shift draft = store.draftShift();
            if (draft != null) {
                c.addView(Ui.h2(this, "Начало смены не закончено"));
                c.addView(Ui.muted(this, "Вы остановились на шаге мастера. Введённое сохранено."));
                Button cont = Ui.button(this, "Продолжить начало смены",
                        v -> startActivity(new Intent(this, ShiftStartActivity.class)));
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
                lp.topMargin = Ui.dp(this, 10);
                c.addView(cont, lp);
                box.addView(c);
                return;
            }
            c.addView(Ui.h2(this, "Смена не начата"));
            c.addView(Ui.muted(this, "Одометр и наличные на руках — и можно работать."));
            Button start = Ui.button(this, "Начать смену", v -> {
                startActivity(new Intent(this, ShiftStartActivity.class));
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            lp.topMargin = Ui.dp(this, 10);
            c.addView(start, lp);
            box.addView(c);
            return;
        }

        Calc.Result r = Calc.shift(active, store.settings);
        Settings st = store.settings;
        c.addView(Ui.h2(this, "Смена идёт"));
        c.addView(Ui.row(this, "Дата начала смены", Fmt.dateTime(active.startedAt)));
        c.addView(Ui.row(this, "Наличных на начало", Fmt.money(Calc.cashKzt(active, false, st))));
        c.addView(Ui.row(this, "Одометр на начало", String.valueOf((long) active.odoStart)));
        c.addView(Ui.row(this, "Kaspi начало", Fmt.money(active.kaspiStart)));
        for (Card card : st.enabledCards()) {
            CardAmount ca = active.card(card.id);
            if (ca == null) continue;
            c.addView(Ui.row(this, card.name + " начало", Fmt.money(ca.start)));
        }

        c.addView(Ui.divider(this));
        c.addView(Ui.h2(this, "Оплачено за смену"));
        boolean any = false;
        for (Card card : st.enabledCards()) {
            double v = active.cardIncomeFor(card.id);
            if (v <= 0) continue;
            any = true;
            c.addView(Ui.row(this, card.name, Fmt.money(v)));
        }
        if (!any) c.addView(Ui.muted(this, "По картам пока пусто."));
        c.addView(Ui.row(this, "Оплачено наличными", Fmt.money(r.cashIncomeKzt)));

        Button cont = Ui.button(this, "Продолжить смену", v -> {
            Intent i = new Intent(this, ShiftActivity.class);
            i.putExtra("shiftId", active.id);
            startActivity(i);
        });
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.topMargin = Ui.dp(this, 10);
        c.addView(cont, lp);
        box.addView(c);
    }

    /** QR для оплаты и WhatsApp сообщества — по центру главной. Можно скрыть в настройках. */
    /** QR для оплаты — по центру главной. Можно скрыть в настройках. */
    private void quickActions() {
        if (!store.settings.showMainQr) return;

        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(android.view.Gravity.CENTER);
        row.setPadding(0, Ui.dp(this, 4), 0, Ui.dp(this, 4));

        Button qr = Ui.button(this, "QR", v -> startActivity(new Intent(this, QrActivity.class)));
        row.addView(qr, new LinearLayout.LayoutParams(0,
                LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        box.addView(row);
    }

    /** Ссылки сообщества: по иконке на каждую. Без ссылки — понятное окно вместо перехода. */
    private void socialRow() {
        if (!store.settings.showMainWhatsapp) return;

        ArrayList<Link> links = new ArrayList<>();
        for (Link l : store.settings.links) if (l.visible) links.add(l);
        if (links.isEmpty()) return;

        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(android.view.Gravity.CENTER);
        row.setPadding(0, Ui.dp(this, 6), 0, Ui.dp(this, 10));

        int side = Ui.dp(this, Ui.car ? 52 : 42);
        for (final Link l : links) {
            android.widget.ImageView iv = new android.widget.ImageView(this);
            iv.setImageResource(iconFor(l.kind));
            iv.setColorFilter(Ui.accentColor);
            iv.setContentDescription(l.title);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(side, side);
            lp.leftMargin = Ui.dp(this, 8);
            lp.rightMargin = Ui.dp(this, 8);
            iv.setLayoutParams(lp);
            iv.setOnClickListener(v -> openLink(l));
            row.addView(iv);
        }
        box.addView(row);
    }

    private int iconFor(String kind) {
        if (C.L_WHATSAPP.equals(kind)) return R.drawable.ic_whatsapp;
        if (C.L_TELEGRAM.equals(kind)) return R.drawable.ic_telegram;
        if (C.L_INSTAGRAM.equals(kind)) return R.drawable.ic_instagram;
        if (C.L_YOUTUBE.equals(kind)) return R.drawable.ic_youtube;
        return R.drawable.ic_link_unknown;
    }

    private void compactShiftCard() {
        Shift active = store.activeShift();
        LinearLayout c = Ui.card(this);
        if (active == null) {
            c.addView(Ui.h2(this, "Смена не начата"));
            Button start = Ui.button(this, "Начать смену",
                    v -> startActivity(new Intent(this, ShiftStartActivity.class)));
            Ui.addButton(c, start);
        } else {
            c.addView(Ui.h2(this, "Смена идёт"));
            Button cont = Ui.button(this, "Продолжить смену", v -> {
                startActivity(new Intent(this, ShiftActivity.class)
                        .putExtra("shiftId", active.id));
            });
            Ui.addButton(c, cont);
        }
        box.addView(c);
    }

    // ---------- итоги за период ----------

    private void totalsCard() {
        LinearLayout c = Ui.card(this);
        c.addView(Ui.h2(this, "Итоги"));

        LinearLayout tabs = new LinearLayout(this);
        tabs.setOrientation(LinearLayout.HORIZONTAL);
        String[] names = {"День", "7 дней", "30 дней", "Всё"};
        for (int i = 0; i < names.length; i++) {
            final int idx = i;
            Button b = new Button(this);
            b.setText(names[i]);
            b.setAllCaps(false);
            b.setTextSize(14);
            b.setTextColor(idx == periodMode ? Ui.onAccent : Ui.textColor);
            b.setBackground(Ui.rounded(idx == periodMode ? Ui.accentColor : Ui.fieldBg,
                    idx == periodMode ? 0 : Ui.strokeColor, 12, this));
            b.setPadding(0, Ui.dp(this, 8), 0, Ui.dp(this, 8));
            b.setMinHeight(0);
            b.setMinimumHeight(0);
            b.setOnClickListener(v -> {
                periodMode = idx;
                render();
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0,
                    LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
            lp.rightMargin = i < names.length - 1 ? Ui.dp(this, 6) : 0;
            tabs.addView(b, lp);
        }
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        tlp.topMargin = Ui.dp(this, 8);
        tlp.bottomMargin = Ui.dp(this, 6);
        c.addView(tabs, tlp);

        Calc.Period p = Calc.period(store.shifts, store.settings, periodStart(periodMode), Long.MAX_VALUE);

        if (p.empty()) {
            c.addView(Ui.muted(this, "Смен за этот период нет."));
        } else {
            c.addView(Ui.row(this, "Смен", String.valueOf(p.shifts)));
            c.addView(Ui.row(this, "Доход", Fmt.money(p.revenue)));
            c.addView(Ui.row(this, "Наличными", Fmt.money(p.cash)));
            c.addView(Ui.row(this, "Kaspi", Fmt.money(p.kaspi)));
            c.addView(Ui.row(this, "Из " + store.settings.aggName, Fmt.money(p.appNet)));
            if (p.aggDeductions > 0) {
                c.addView(Ui.row(this, "Удержания агрегатора", "−" + Fmt.money(p.aggDeductions),
                        Ui.dangerColor));
            }
            c.addView(Ui.row(this, "Расходы", Fmt.money(p.expenses)));
            c.addView(Ui.divider(this));
            c.addView(Ui.row(this, "Прибыль", Fmt.money(p.profit),
                    p.profit >= 0 ? Ui.accentColor : Ui.dangerColor));
            c.addView(Ui.row(this, "Пробег", Fmt.km(p.distance)));
            if (p.distance > 0) {
                c.addView(Ui.row(this, "Доход на километр", Fmt.money1(p.revenue / p.distance)));
            }
        }
        box.addView(c);
    }

    private long periodStart(int mode) {
        Calendar cal = Calendar.getInstance();
        cal.set(Calendar.HOUR_OF_DAY, 0);
        cal.set(Calendar.MINUTE, 0);
        cal.set(Calendar.SECOND, 0);
        cal.set(Calendar.MILLISECOND, 0);
        long today = cal.getTimeInMillis();
        if (mode == 0) return today;
        if (mode == 1) return today - 6L * 24 * 3600 * 1000;
        if (mode == 2) return today - 29L * 24 * 3600 * 1000;
        return 0;
    }

}

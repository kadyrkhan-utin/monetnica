package com.cityray.monetnica;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.TextView;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;

/** Настройки: интерфейс, агрегатор, топливо, расходы, номиналы, карты, данные. */
public class SettingsActivity extends Activity {

    private static final int REQ_EXPORT = 21;
    private static final int REQ_IMPORT = 22;

    private Store store;
    private LinearLayout box;
    private String pendingExport = null;
    private int aboutTaps = 0;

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
        box = Ui.screen(this, "Настройки", Ui.TAB_SETTINGS);
        appearance();
        updates();
        aggregator();
        fuel();
        display();
        expenses();
        denominations();
        cards();
        community();
        data();
        about();
    }

    // ---------- обновления ----------

    private void updates() {
        LinearLayout c = Ui.card(this);
        c.addView(Ui.h2(this, "Обновления"));
        c.addView(Ui.row(this, "Установлено", "Монетница " + Updater.currentName(this)));
        String url = store.settings.updateUrl == null ? "" : store.settings.updateUrl.trim();
        c.addView(Ui.row(this, "Адрес обновлений",
                url.isEmpty() ? "репозиторий программы" : url));
        c.addView(Ui.muted(this, url.isEmpty()
                ? Updater.DEFAULT_URL
                : "Свой адрес; очистите в служебном разделе, чтобы вернуть адрес репозитория."));

        Button check = Ui.ghost(this, "Проверить обновление", v -> checkUpdate());
        Ui.addButton(c, check);
        box.addView(c);
    }

    private void checkUpdate() {
        if (!Updater.hasUrl(this)) {
            Ui.info(this, "Обновления не настроены",
                    "Адрес файла обновлений не задан. Его вписывает суперпользователь в служебном разделе.");
            return;
        }
        Ui.toast(this, "Проверяем…");
        Updater.check(this, new Updater.Callback() {
            @Override
            public void ok(final Updater.Info info) {
                runOnUiThread(() -> {
                    if (info == null) {
                        Ui.info(SettingsActivity.this, "Обновлений нет",
                                "Установлена последняя версия " + Updater.currentName(SettingsActivity.this) + ".");
                    } else {
                        Ui.info(SettingsActivity.this, "Доступно обновление " + info.versionName,
                                (info.notes.isEmpty() ? "" : info.notes + "\n\n")
                                        + "Откройте главный экран — там будет кнопка «Обновить».");
                    }
                });
            }

            @Override
            public void fail(final String error) {
                runOnUiThread(() -> Ui.info(SettingsActivity.this, "Не удалось проверить обновления",
                        error.isEmpty() ? "Адрес обновлений не задан." : error));
            }
        });
    }

    // ---------- оформление ----------

    private void appearance() {
        LinearLayout c = Ui.card(this);
        c.addView(Ui.h2(this, "Оформление"));
        c.addView(Ui.muted(this, "На планшете в авто удобнее крупнее, на телефоне — мельче."));

        c.addView(Ui.row(this, "Масштаб интерфейса", Math.round(store.settings.uiScale * 100) + "%"));
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        final float[] scales = {0.85f, 1f, 1.15f, 1.3f, 1.5f};
        for (int i = 0; i < scales.length; i++) {
            final float sc = scales[i];
            boolean sel = Math.abs(store.settings.uiScale - sc) < 0.01f;
            Button b = new Button(this);
            b.setText(Math.round(sc * 100) + "%");
            b.setAllCaps(false);
            b.setTextSize(13);
            b.setTextColor(sel ? Ui.onAccent : Ui.textColor);
            b.setBackground(Ui.rounded(sel ? Ui.accentColor : Ui.fieldBg,
                    sel ? 0 : Ui.strokeColor, 10, this));
            b.setMinHeight(0);
            b.setMinimumHeight(0);
            b.setPadding(0, Ui.dp(this, 8), 0, Ui.dp(this, 8));
            b.setOnClickListener(v -> {
                store.settings.uiScale = sc;
                store.save();
                recreate();
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0,
                    ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            lp.rightMargin = Ui.dp(this, 4);
            row.addView(b, lp);
        }
        c.addView(row);

        c.addView(Ui.row(this, "Ориентация", orientationName(store.settings.orientation)));
        LinearLayout orow = new LinearLayout(this);
        orow.setOrientation(LinearLayout.HORIZONTAL);
        String[] oNames = {"Авто", "Портрет", "Альбом"};
        String[] oVals = {"auto", "portrait", "landscape"};
        for (int i = 0; i < oVals.length; i++) {
            final String v = oVals[i];
            boolean sel = v.equals(store.settings.orientation);
            Button b = new Button(this);
            b.setText(oNames[i]);
            b.setAllCaps(false);
            b.setTextSize(13);
            b.setTextColor(sel ? Ui.onAccent : Ui.textColor);
            b.setBackground(Ui.rounded(sel ? Ui.accentColor : Ui.fieldBg,
                    sel ? 0 : Ui.strokeColor, 10, this));
            b.setMinHeight(0);
            b.setMinimumHeight(0);
            b.setPadding(0, Ui.dp(this, 8), 0, Ui.dp(this, 8));
            b.setOnClickListener(x -> {
                store.settings.orientation = v;
                store.save();
                recreate();
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0,
                    ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            lp.rightMargin = Ui.dp(this, 4);
            orow.addView(b, lp);
        }
        c.addView(orow);

        c.addView(Ui.row(this, "Тема", themeShortcut()));
        box.addView(c);
    }

    private String themeShortcut() {
        String t = Ui.themeName(this);
        if ("dark".equals(t)) return "Тёмная";
        if ("light".equals(t)) return "Светлая";
        return "Как в системе";
    }

    private static String orientationName(String o) {
        if ("portrait".equals(o)) return "Портрет";
        if ("landscape".equals(o)) return "Альбом";
        return "Авто";
    }

    // ---------- агрегатор ----------

    private void aggregator() {
        Settings st = store.settings;
        LinearLayout c = Ui.card(this);
        c.addView(Ui.h2(this, st.aggName));
        c.addView(Ui.muted(this, "Все ставки — проценты от суммы оплаты пассажиров. "
                + "Подставлены по чеку: 530 ₸ → 432 ₸. Сверьте со своим заказом и поправьте при необходимости."));

        c.addView(Ui.row(this, "Комиссия сервиса", Fmt.num2(st.aggService) + "%"));
        c.addView(Ui.row(this, "НДС", Fmt.num2(st.aggVat) + "%"));
        c.addView(Ui.row(this, "Комиссия парка", Fmt.num2(st.aggPark) + "%"));
        c.addView(Ui.row(this, "Соц. платежи", Fmt.num2(st.aggSocial) + "%"));
        c.addView(Ui.row(this, "Комиссия при выводе", Fmt.num2(st.aggWithdraw) + "%"));
        c.addView(Ui.divider(this));
        c.addView(Ui.row(this, "Всего удержаний", Fmt.num2(totalPercent(st)) + "%"));

        Button edit = Ui.ghost(this, "Изменить ставки", v -> ratesDialog());
        Ui.addButton(c, edit);
        box.addView(c);

        // Проверка на заказе
        LinearLayout check = Ui.card(this);
        check.addView(Ui.h2(this, "Проверка на заказе"));
        check.addView(Ui.muted(this, "Введите сумму оплаты пассажира — покажем разбор, как в приложении."));
        Button calc = Ui.ghost(this, "Посчитать заказ", v -> checkOrder());
        Ui.addButton(check, calc);
        box.addView(check);

        parks();
    }

    private static double totalPercent(Settings st) {
        return st.aggService + st.aggVat + st.aggPark + st.aggSocial;
    }

    private void ratesDialog() {
        Settings st = store.settings;
        LinearLayout v = new LinearLayout(this);
        v.setOrientation(LinearLayout.VERTICAL);
        v.setPadding(Ui.dp(this, 20), Ui.dp(this, 8), Ui.dp(this, 20), 0);

        final EditText service = Ui.number(this, "услуги сервиса, %");
        service.setText(num(st.aggService));
        final EditText vat = Ui.number(this, "НДС, %");
        vat.setText(num(st.aggVat));
        final EditText park = Ui.number(this, "парка, %");
        park.setText(num(st.aggPark));
        final EditText social = Ui.number(this, "соц. платежи, %");
        social.setText(num(st.aggSocial));
        final EditText withdraw = Ui.number(this, "комиссия при выводе, %");
        withdraw.setText(num(st.aggWithdraw));

        v.addView(label("Комиссия сервиса"));
        v.addView(service);
        v.addView(label("НДС"));
        v.addView(vat);
        v.addView(label("Комиссия парка"));
        v.addView(park);
        v.addView(label("Соц. платежи"));
        v.addView(social);
        v.addView(label("Комиссия при выводе"));
        v.addView(withdraw);

        Ui.dialog(this).setTitle("Ставки агрегатора").setView(v)
                .setNegativeButton("Отмена", null)
                .setPositiveButton("Сохранить", (d, w) -> {
                    st.aggService = Fmt.parse(service.getText().toString());
                    st.aggVat = Fmt.parse(vat.getText().toString());
                    st.aggPark = Fmt.parse(park.getText().toString());
                    st.aggSocial = Fmt.parse(social.getText().toString());
                    st.aggWithdraw = Fmt.parse(withdraw.getText().toString());
                    store.save();
                    render();
                }).show();
    }

    private TextView label(String s) {
        TextView t = Ui.muted(this, s);
        t.setPadding(0, Ui.dp(this, 8), 0, Ui.dp(this, 2));
        return t;
    }

    private static String num(double v) {
        return Fmt.num2(v).replace(",00", "");
    }

    private void checkOrder() {
        final EditText amount = Ui.number(this, "оплата от пассажира, ₸");
        Ui.dialog(this).setTitle("Сумма заказа").setView(amount)
                .setNegativeButton("Отмена", null)
                .setPositiveButton("Посчитать", (d, w) -> {
                    double gross = Fmt.parse(amount.getText().toString());
                    if (gross <= 0) return;
                    Settings st = store.settings;
                    double service = gross * st.aggService / 100;
                    double vat = gross * st.aggVat / 100;
                    double park = gross * st.aggPark / 100;
                    double social = gross * st.aggSocial / 100;
                    double net = gross - service - vat - park - social;
                    Ui.info(this, "Разбор заказа",
                            "Оплата от пассажира: " + Fmt.money(gross)
                                    + "\nКомиссия сервиса: −" + Fmt.money(service)
                                    + "\nНДС: −" + Fmt.money(vat)
                                    + "\nКомиссия парка: −" + Fmt.money(park)
                                    + "\nСоц. платежи: −" + Fmt.money(social)
                                    + "\n\nВаш доход: " + Fmt.money(net));
                }).show();
    }

    private void parks() {
        LinearLayout c = Ui.card(this);
        c.addView(Ui.h2(this, "Таксопарки"));
        c.addView(Ui.muted(this, "Водитель может переходить между парками. Остаток, который парк ещё не выплатил, — просто для памяти."));

        for (final Park p : store.settings.parks) {
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.VERTICAL);
            row.setPadding(0, Ui.dp(this, 8), 0, Ui.dp(this, 8));
            LinearLayout top = new LinearLayout(this);
            top.setOrientation(LinearLayout.HORIZONTAL);
            TextView nm = Ui.body(this, p.name);
            nm.setTypeface(nm.getTypeface(), android.graphics.Typeface.BOLD);
            top.addView(nm, new LinearLayout.LayoutParams(0,
                    ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            top.addView(Ui.link(this, "изм.", v -> parkDialog(p)));
            top.addView(Ui.link(this, "×", v -> {
                store.settings.parks.remove(p);
                store.save();
                render();
            }));
            row.addView(top);
            if (p.unwithdrawn > 0) {
                row.addView(Ui.muted(this, "не выведено: " + Fmt.money(p.unwithdrawn)));
            }
            c.addView(row);
        }
        Button add = Ui.ghost(this, "+ Таксопарк", v -> parkDialog(null));
        Ui.addButton(c, add);
        box.addView(c);
    }

    private void parkDialog(final Park existing) {
        final Park p = existing == null ? new Park() : existing;
        LinearLayout v = new LinearLayout(this);
        v.setOrientation(LinearLayout.VERTICAL);
        v.setPadding(Ui.dp(this, 20), Ui.dp(this, 8), Ui.dp(this, 20), 0);

        final EditText name = Ui.text(this, "название парка");
        name.setText(p.name);
        v.addView(name);

        final EditText debt = Ui.number(this, "не выведено, ₸");
        if (p.unwithdrawn > 0) debt.setText(num(p.unwithdrawn));
        v.addView(debt);

        Ui.dialog(this).setTitle("Таксопарк").setView(v)
                .setNegativeButton("Отмена", null)
                .setPositiveButton("Сохранить", (d, w) -> {
                    String n = name.getText().toString().trim();
                    if (n.isEmpty()) n = "Парк";
                    p.name = n;
                    p.unwithdrawn = Fmt.parse(debt.getText().toString());
                    if (existing == null) store.settings.parks.add(p);
                    store.save();
                    render();
                }).show();
    }

    // ---------- топливо ----------

    private void fuel() {
        LinearLayout c = Ui.card(this);
        c.addView(Ui.h2(this, "Топливо"));
        c.addView(Ui.body(this, C.fuelModeName(store.settings.fuelMode)));

        LinearLayout modes = new LinearLayout(this);
        modes.setOrientation(LinearLayout.VERTICAL);
        final String[] vals = {C.FUEL_FULL, C.FUEL_PORTIONS, C.FUEL_LAMP};
        for (final String v : vals) {
            Button b = new Button(this);
            b.setText((v.equals(store.settings.fuelMode) ? "✓ " : "") + C.fuelModeName(v));
            b.setAllCaps(false);
            b.setTextSize(14);
            b.setTextColor(v.equals(store.settings.fuelMode) ? Ui.onAccent : Ui.textColor);
            b.setBackground(Ui.rounded(v.equals(store.settings.fuelMode) ? Ui.accentColor : Ui.fieldBg,
                    v.equals(store.settings.fuelMode) ? 0 : Ui.strokeColor, 10, this));
            b.setMinHeight(0);
            b.setMinimumHeight(0);
            b.setPadding(Ui.dp(this, 12), Ui.dp(this, 10), Ui.dp(this, 12), Ui.dp(this, 10));
            b.setOnClickListener(x -> {
                store.settings.fuelMode = v;
                store.save();
                render();
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            lp.topMargin = Ui.dp(this, 6);
            modes.addView(b, lp);
        }
        c.addView(modes);
        box.addView(c);

        LinearLayout f = Ui.card(this);
        f.addView(Ui.h2(this, "Виды топлива"));
        for (final FuelType t : store.settings.fuels) {
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setPadding(0, Ui.dp(this, 8), 0, Ui.dp(this, 8));
            LinearLayout info = new LinearLayout(this);
            info.setOrientation(LinearLayout.VERTICAL);
            info.addView(Ui.body(this, t.name + ", " + t.unit));
            String sub = t.normPer100 > 0
                    ? "норма " + Fmt.num2(t.normPer100) + " " + t.unit + "/100 км"
                    : "норма не задана";
            if (t.price > 0) sub += " · " + Fmt.money1(t.price) + "/" + t.unit;
            info.addView(Ui.muted(this, sub));
            row.addView(info, new LinearLayout.LayoutParams(0,
                    ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            row.addView(Ui.link(this, "изм.", v -> fuelTypeDialog(t)));
            if (store.settings.fuels.size() > 1) {
                Button del = Ui.link(this, "×", v -> {
                    store.settings.fuels.remove(t);
                    store.save();
                    render();
                });
                del.setTextColor(Ui.dangerColor);
                row.addView(del);
            }
            f.addView(row);
        }
        Button add = Ui.ghost(this, "+ Вид топлива", v -> fuelTypeDialog(null));
        Ui.addButton(f, add);
        box.addView(f);

        LinearLayout km = Ui.card(this);
        km.addView(Ui.h2(this, "Себестоимость километра"));
        km.addView(Ui.muted(this, "Необязательно. Если заполнить, программа покажет норму и маржу рядом с фактом."));
        km.addView(Ui.row(this, "ТО и ремонт, ₸/км", Fmt.money1(store.settings.servicePerKm)));
        km.addView(Ui.row(this, "Шины, ₸/км", Fmt.money1(store.settings.tiresPerKm)));
        km.addView(Ui.row(this, "Амортизация, ₸/км", Fmt.money1(store.settings.amortPerKm)));
        km.addView(Ui.row(this, "Итого норма километра",
                Fmt.money1(Calc.normCostPerKm(store.settings))));
        Button edit = Ui.ghost(this, "Изменить", v -> perKmDialog());
        Ui.addButton(km, edit);
        box.addView(km);
    }

    private void perKmDialog() {
        LinearLayout v = new LinearLayout(this);
        v.setOrientation(LinearLayout.VERTICAL);
        v.setPadding(Ui.dp(this, 20), Ui.dp(this, 8), Ui.dp(this, 20), 0);
        final EditText service = Ui.number(this, "ТО, ₸/км");
        final EditText tires = Ui.number(this, "Шины, ₸/км");
        final EditText amort = Ui.number(this, "Амортизация, ₸/км");
        if (store.settings.servicePerKm > 0) service.setText(num(store.settings.servicePerKm));
        if (store.settings.tiresPerKm > 0) tires.setText(num(store.settings.tiresPerKm));
        if (store.settings.amortPerKm > 0) amort.setText(num(store.settings.amortPerKm));
        v.addView(service);
        v.addView(tires);
        v.addView(amort);
        Ui.dialog(this).setTitle("Себестоимость километра").setView(v)
                .setNegativeButton("Отмена", null)
                .setPositiveButton("Сохранить", (d, w) -> {
                    store.settings.servicePerKm = Fmt.parse(service.getText().toString());
                    store.settings.tiresPerKm = Fmt.parse(tires.getText().toString());
                    store.settings.amortPerKm = Fmt.parse(amort.getText().toString());
                    store.save();
                    render();
                }).show();
    }

    private void fuelTypeDialog(final FuelType existing) {
        final FuelType t = existing == null ? new FuelType() : existing;
        LinearLayout v = new LinearLayout(this);
        v.setOrientation(LinearLayout.VERTICAL);
        v.setPadding(Ui.dp(this, 20), Ui.dp(this, 8), Ui.dp(this, 20), 0);

        final EditText name = Ui.text(this, "бензин, газ, электричество");
        name.setText(t.name);
        v.addView(name);

        final EditText unit = Ui.text(this, "единица: л или кВт·ч");
        unit.setText(t.unit);
        v.addView(unit);

        final EditText price = Ui.number(this, "цена, ₸ за единицу");
        if (t.price > 0) price.setText(num(t.price));
        v.addView(price);

        final EditText norm = Ui.number(this, "норма, единиц на 100 км");
        if (t.normPer100 > 0) norm.setText(num(t.normPer100));
        v.addView(norm);

        Ui.dialog(this).setTitle(existing == null ? "Новый вид топлива" : "Вид топлива").setView(v)
                .setNegativeButton("Отмена", null)
                .setPositiveButton("Сохранить", (d, w) -> {
                    String n = name.getText().toString().trim();
                    if (n.isEmpty()) n = "Топливо";
                    t.name = n;
                    String u = unit.getText().toString().trim();
                    t.unit = u.isEmpty() ? "л" : u;
                    t.price = Fmt.parse(price.getText().toString());
                    t.normPer100 = Fmt.parse(norm.getText().toString());
                    if (existing == null) store.settings.fuels.add(t);
                    store.save();
                    render();
                }).show();
    }

    // ---------- что показывать ----------

    private void display() {
        LinearLayout c = Ui.card(this);
        c.addView(Ui.h2(this, "Что показывать в итогах"));
        final CheckBox cons = new CheckBox(this);
        cons.setText("Расход топлива, л/100 км");
        cons.setTextColor(Ui.textColor);
        cons.setChecked(store.settings.showConsumption);
        cons.setOnCheckedChangeListener((b, v) -> {
            store.settings.showConsumption = v;
            store.save();
        });
        c.addView(cons);

        final CheckBox km = new CheckBox(this);
        km.setText("Стоимость километра, ₸/км");
        km.setTextColor(Ui.textColor);
        km.setChecked(store.settings.showCostPerKm);
        km.setOnCheckedChangeListener((b, v) -> {
            store.settings.showCostPerKm = v;
            store.save();
        });
        c.addView(km);
        box.addView(c);
    }

    // ---------- статьи расходов ----------

    private void expenses() {
        LinearLayout c = Ui.card(this);
        c.addView(Ui.h2(this, "Статьи расходов"));
        c.addView(Ui.muted(this, "«Каждую смену» — подставляется сама. «Зависит от пробега» — идёт в расход на километр."));

        for (final ExpenseItem it : store.settings.items) {
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.VERTICAL);
            row.setPadding(0, Ui.dp(this, 8), 0, Ui.dp(this, 8));

            LinearLayout top = new LinearLayout(this);
            top.setOrientation(LinearLayout.HORIZONTAL);
            TextView nm = Ui.body(this, it.name);
            nm.setTypeface(nm.getTypeface(), android.graphics.Typeface.BOLD);
            top.addView(nm, new LinearLayout.LayoutParams(0,
                    ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            if (!it.system) {
                top.addView(Ui.link(this, "изм.", v -> expenseItemDialog(it)));
                Button del = Ui.link(this, "×", v -> {
                    store.settings.items.remove(it);
                    store.save();
                    render();
                });
                del.setTextColor(Ui.dangerColor);
                top.addView(del);
            }
            row.addView(top);

            StringBuilder sub = new StringBuilder(C.catName(it.category));
            sub.append(" · ").append(C.srcName(it.source));
            if (it.defaultAmount > 0) sub.append(" · ").append(Fmt.money(it.defaultAmount));
            if (it.everyShift) sub.append(" · каждую смену");
            if (it.dependsOnDistance) sub.append(" · зависит от пробега");
            if (it.system) sub.append(" · из журнала заправок");
            row.addView(Ui.muted(this, sub.toString()));
            c.addView(row);

            View d = new View(this);
            d.setBackgroundColor(Ui.strokeColor);
            c.addView(d, new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, 1));
        }

        Button add = Ui.ghost(this, "+ Статья расхода", v -> expenseItemDialog(null));
        Ui.addButton(c, add);
        box.addView(c);
    }

    private void expenseItemDialog(final ExpenseItem existing) {
        final ExpenseItem it = existing == null ? new ExpenseItem() : existing;
        LinearLayout v = new LinearLayout(this);
        v.setOrientation(LinearLayout.VERTICAL);
        v.setPadding(Ui.dp(this, 20), Ui.dp(this, 8), Ui.dp(this, 20), 0);

        final EditText name = Ui.text(this, "название");
        name.setText(it.name);
        v.addView(name);

        final EditText amount = Ui.number(this, "сумма по умолчанию, ₸");
        if (it.defaultAmount > 0) amount.setText(num(it.defaultAmount));
        v.addView(amount);

        v.addView(Ui.muted(this, "Категория"));
        final RadioGroup rg = new RadioGroup(this);
        rg.setOrientation(RadioGroup.VERTICAL);
        String[] cats = {"Автомобиль", "Водитель", "Штрафы"};
        for (int i = 0; i < cats.length; i++) {
            RadioButton rb = new RadioButton(this);
            rb.setId(4000 + i);
            rb.setText(cats[i]);
            rb.setTextColor(Ui.textColor);
            rg.addView(rb);
            if (C.CATEGORIES[i].equals(it.category)) rg.check(4000 + i);
        }
        v.addView(rg);

        final CheckBox every = new CheckBox(this);
        every.setText("Подставлять каждую смену");
        every.setTextColor(Ui.textColor);
        every.setChecked(it.everyShift);
        v.addView(every);

        final CheckBox perKm = new CheckBox(this);
        perKm.setText("Зависит от пробега");
        perKm.setTextColor(Ui.textColor);
        perKm.setChecked(it.dependsOnDistance);
        v.addView(perKm);

        final CheckBox card = new CheckBox(this);
        card.setText("Обычно платится картой");
        card.setTextColor(Ui.textColor);
        card.setChecked(C.CARD.equals(it.source));
        v.addView(card);

        Ui.dialog(this).setTitle(existing == null ? "Новая статья" : "Статья расхода").setView(v)
                .setNegativeButton("Отмена", null)
                .setPositiveButton("Сохранить", (d, w) -> {
                    String n = name.getText().toString().trim();
                    if (n.isEmpty()) n = "Расход";
                    it.name = n;
                    it.defaultAmount = Fmt.parse(amount.getText().toString());
                    it.category = C.CATEGORIES[rg.getCheckedRadioButtonId() - 4000];
                    it.everyShift = every.isChecked();
                    it.dependsOnDistance = perKm.isChecked();
                    it.source = card.isChecked() ? C.CARD : C.CASH;
                    if (existing == null) store.settings.items.add(it);
                    store.save();
                    render();
                }).show();
    }

    // ---------- номиналы ----------

    private void denominations() {
        LinearLayout c = Ui.card(this);
        c.addView(Ui.h2(this, "Номиналы в подсчёте"));
        c.addView(Ui.muted(this, "Снимите галочку с того, чем не пользуетесь. Купюры и монеты разделены."));

        c.addView(Ui.body(this, "Купюры"));
        int[] noteSet = {20000, 10000, 5000, 2000, 1000, 500};
        for (int d : noteSet) {
            c.addView(denomCheck(d, store.settings.notes, true));
        }

        c.addView(Ui.body(this, "Монеты"));
        int[] coinSet = {200, 100, 50, 20, 10, 5, 2, 1};
        for (int d : coinSet) {
            c.addView(denomCheck(d, store.settings.coins, false));
        }
        box.addView(c);
    }

    private CheckBox denomCheck(final int denom, final ArrayList<Integer> list, final boolean note) {
        CheckBox cb = new CheckBox(this);
        cb.setText(Fmt.num(denom) + (note ? "" : " ₸"));
        cb.setTextColor(Ui.textColor);
        cb.setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, 16);
        cb.setChecked(list.contains(denom));
        cb.setOnCheckedChangeListener((b, checked) -> {
            if (checked) {
                if (!list.contains(denom)) list.add(denom);
            } else {
                list.remove(Integer.valueOf(denom));
            }
            java.util.Collections.sort(list, java.util.Collections.reverseOrder());
            store.save();
        });
        return cb;
    }

    // ---------- карты ----------

    private void cards() {
        LinearLayout c = Ui.card(this);
        c.addView(Ui.h2(this, "Карты"));
        c.addView(Ui.muted(this, "Карты, на которые выводите деньги. В закрытии смены по каждой "
                + "включённой карте вводится остаток. Отключённые не показываются."));

        if (store.settings.cards.isEmpty()) {
            c.addView(Ui.muted(this, "Карт пока нет. Добавьте хотя бы одну или оставьте пусто."));
        }
        for (final Card card : store.settings.cards) {
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setPadding(0, Ui.dp(this, 6), 0, Ui.dp(this, 6));
            row.setGravity(android.view.Gravity.CENTER_VERTICAL);

            final CheckBox on = new CheckBox(this);
            on.setText(card.name);
            on.setTextColor(Ui.textColor);
            on.setChecked(card.enabled);
            on.setOnCheckedChangeListener((b, v) -> {
                card.enabled = v;
                store.save();
            });
            row.addView(on, new LinearLayout.LayoutParams(0,
                    ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

            row.addView(Ui.link(this, "изм.", v -> cardDialog(card)));
            Button del = Ui.link(this, "×", v -> {
                store.settings.cards.remove(card);
                store.save();
                render();
            });
            del.setTextColor(Ui.dangerColor);
            row.addView(del);
            c.addView(row);
        }
        Button add = Ui.ghost(this, "+ Карта", v -> cardDialog(null));
        Ui.addButton(c, add);
        box.addView(c);
    }

    private void cardDialog(final Card existing) {
        final Card card = existing == null ? new Card() : existing;
        final EditText name = Ui.text(this, "название карты");
        name.setText(card.name);
        Ui.dialog(this).setTitle("Карта").setView(name)
                .setNegativeButton("Отмена", null)
                .setPositiveButton("Сохранить", (d, w) -> {
                    String n = name.getText().toString().trim();
                    if (n.isEmpty()) n = "Карта";
                    card.name = n;
                    if (existing == null) store.settings.cards.add(card);
                    store.save();
                    render();
                }).show();
    }

    // ---------- сообщество ----------

    private void community() {
        LinearLayout c = Ui.card(this);
        c.addView(Ui.h2(this, "Ссылки сообщества"));
        c.addView(Ui.muted(this, "Ссылки зашиты в программу. Менять их может только суперпользователь."));
        for (Link l : store.settings.links) {
            if (!l.visible) continue;
            c.addView(Ui.row(this, l.title, l.url.isEmpty() ? "не задана" : l.url));
        }
        box.addView(c);
    }

    // ---------- данные ----------

    private void data() {
        LinearLayout c = Ui.card(this);
        c.addView(Ui.h2(this, "Данные"));
        c.addView(Ui.muted(this, "Обмен между планшетом и телефоном: выгрузите файл на одном "
                + "устройстве и загрузите на другом. Смены объединяются по номеру, дубли не появляются."));

        Button export = Ui.ghost(this, "Выгрузить файл", v -> exportDialog());
        Ui.addButton(c, export);

        Button imp = Ui.ghost(this, "Загрузить файл", v -> importDialog());
        Ui.addButton(c, imp);

        Button reset = Ui.danger(this, "Удалить все данные", v -> Ui.confirm(this,
                "Удалить все данные?",
                "Все смены и заправки будут удалены с этого устройства. Перед удалением лучше выгрузить файл.",
                "Удалить", () -> {
                    store.reset();
                    Ui.toast(this, "Данные удалены");
                    render();
                }));
        Ui.addButton(c, reset);
        box.addView(c);
    }

    private void exportDialog() {
        pendingExport = store.exportText();
        String name = "monetnica-" + Fmt.date(System.currentTimeMillis()).replace(".", "-") + ".json";
        try {
            Intent i = new Intent(Intent.ACTION_CREATE_DOCUMENT);
            i.addCategory(Intent.CATEGORY_OPENABLE);
            i.setType("application/json");
            i.putExtra(Intent.EXTRA_TITLE, name);
            startActivityForResult(i, REQ_EXPORT);
        } catch (Exception e) {
            saveToAppFolder(name);
        }
    }

    private void saveToAppFolder(String name) {
        try {
            File dir = getExternalFilesDir(null);
            if (dir == null) dir = getFilesDir();
            File f = new File(dir, name);
            FileOutputStream fos = new FileOutputStream(f);
            fos.write(pendingExport.getBytes(StandardCharsets.UTF_8));
            fos.close();
            Ui.info(this, "Файл сохранён",
                    "Путь: " + f.getAbsolutePath()
                            + "\n\nПередайте его на другое устройство и загрузите там кнопкой «Загрузить файл».");
        } catch (Exception e) {
            Ui.info(this, "Не удалось сохранить файл",
                    "Папка недоступна: " + e.getMessage() + "\nПопробуйте выгрузить через системный выбор файла.");
        }
    }

    private void importDialog() {
        try {
            Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
            i.addCategory(Intent.CATEGORY_OPENABLE);
            i.setType("*/*");
            startActivityForResult(i, REQ_IMPORT);
        } catch (Exception e) {
            Ui.info(this, "Нет выбора файлов",
                    "На устройстве не нашлось приложения для выбора файла. Установите файловый менеджер "
                            + "или передайте файл иначе.");
        }
    }

    @Override
    protected void onActivityResult(int req, int res, Intent data) {
        super.onActivityResult(req, res, data);
        if (res != RESULT_OK || data == null || data.getData() == null) return;
        Uri uri = data.getData();

        if (req == REQ_EXPORT) {
            try {
                OutputStream os = getContentResolver().openOutputStream(uri);
                if (os == null) throw new Exception("нет доступа к файлу");
                os.write((pendingExport == null ? store.exportText() : pendingExport)
                        .getBytes(StandardCharsets.UTF_8));
                os.close();
                Ui.toast(this, "Файл выгружен");
            } catch (Exception e) {
                Ui.info(this, "Не удалось записать файл",
                        "Что случилось: " + e.getMessage() + "\nЧто делать: выберите другую папку и повторите.");
            }
            return;
        }

        if (req == REQ_IMPORT) {
            try {
                InputStream is = getContentResolver().openInputStream(uri);
                ByteArrayOutputStream buf = new ByteArrayOutputStream();
                byte[] tmp = new byte[8192];
                int n;
                while ((n = is.read(tmp)) > 0) buf.write(tmp, 0, n);
                is.close();
                final String text = new String(buf.toByteArray(), StandardCharsets.UTF_8);
                askImportMode(text);
            } catch (Exception e) {
                Ui.info(this, "Не удалось прочитать файл",
                        "Что случилось: " + e.getMessage() + "\nЧто делать: выберите файл Монетницы (JSON) и повторите.");
            }
        }
    }

    private void askImportMode(final String text) {
        Ui.dialog(this)
                .setTitle("Загрузить данные")
                .setMessage("Смены и заправки объединятся с текущими. Заменить ещё и настройки?")
                .setNegativeButton("Отмена", null)
                .setNeutralButton("Только смены", (d, w) -> runImport(text, false))
                .setPositiveButton("С настройками", (d, w) -> runImport(text, true))
                .show();
    }

    private void runImport(String text, boolean withSettings) {
        Store.ImportResult r = store.importText(text, withSettings);
        if (r.error != null && !r.error.isEmpty()) {
            Ui.info(this, "Не получилось", r.error);
        } else {
            Ui.info(this, "Готово", r.report());
        }
        render();
    }

    // ---------- о программе ----------

    private void about() {
        LinearLayout c = Ui.card(this);
        c.addView(Ui.h2(this, "О программе"));
        c.addView(Ui.body(this, "Монетница 0.5"));
        c.addView(Ui.muted(this, "Учёт смены таксиста: наличные по номиналам, Kaspi, Яндекс Про "
                + "с разбором удержаний, расходы по категориям, одометр и чистая прибыль."));
        c.addView(Ui.muted(this, "Данные хранятся только на этом устройстве. "
                + "Облачная синхронизация и рейтинги — в следующей версии."));
        c.addView(Ui.muted(this, "Продукт сообщества «10kz — Профсоюз Водителей Такси»."));

        Button ver = Ui.link(this, "Версия 0.5 · нажмите 7 раз для служебного входа", v -> {
            aboutTaps++;
            if (aboutTaps >= 7) {
                aboutTaps = 0;
                startActivity(new Intent(this, SuperuserActivity.class));
            } else {
                Ui.toast(this, "Ещё " + (7 - aboutTaps));
            }
        });
        Ui.addButton(c, ver);
        box.addView(c);
    }
}

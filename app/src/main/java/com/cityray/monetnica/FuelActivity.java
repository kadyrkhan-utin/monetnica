package com.cityray.monetnica;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Журнал заправок и расход топлива за период. */
public class FuelActivity extends Activity {

    private Store store;
    private LinearLayout box;
    private final DateBar filter = DateBar.all();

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
        box = Ui.screen(this, "Журнал заправок", Ui.TAB_FUEL);
        box.addView(Ui.link(this, "← Назад", v -> finish()));
        box.addView(Ui.muted(this, "Расход топлива считается между заправками «до полного бака»."));

        periodTabs();
        consumption();
        journal();
    }

    private void periodTabs() {
        box.addView(filter.view(this, this::render));
    }

    private long from() {
        return filter.from;
    }

    private void consumption() {
        long now = System.currentTimeMillis();
        long from = from();
        LinearLayout c = Ui.card(this);
        c.addView(Ui.h2(this, "Расход по бакам"));

        double money = 0;
        for (FuelEntry f : store.fuel) if (filter.match(f.at)) money += f.amount;
        c.addView(Ui.row(this, "Потрачено на топливо", Fmt.money(money)));

        if (store.settings.fuels.isEmpty()) {
            c.addView(Ui.muted(this, "Виды топлива не заданы — добавьте в настройках."));
        }
        // 92-й и 95-й смешиваются в одном баке, поэтому расход считается по баку, а не по сорту.
        for (String tank : Calc.tanks(store.settings.fuels)) {
            String unit = "ELECTRIC".equals(tank) ? "кВт·ч" : "л";
            Calc.Cons cons = Calc.forPeriodTank(store.fuel, store.settings.fuels, tank, from, now);
            c.addView(Ui.divider(this));
            if (cons.valid) {
                c.addView(Ui.row(this, Calc.tankName(tank),
                        Fmt.num2(cons.per100) + " " + unit + "/100 км"));
                c.addView(Ui.muted(this, Fmt.num2(cons.liters) + " " + unit + " на "
                        + Fmt.km(cons.distance) + ", интервал " + Fmt.shortDate(cons.fromTime)
                        + " — " + Fmt.shortDate(cons.toTime)));
            } else {
                c.addView(Ui.row(this, Calc.tankName(tank), "—"));
                c.addView(Ui.muted(this, "Нужны две заправки «до полного бака» этого бака "
                        + "на границах периода."));
            }
        }
        box.addView(c);
    }

    private void journal() {
        LinearLayout c = Ui.card(this);
        c.addView(Ui.h2(this, "Все заправки"));

        Shift active = store.activeShift();
        if (active != null) {
            c.addView(Ui.muted(this, "Смена идёт: заправку добавляйте из смены кнопкой «+ Заправка»."));
        } else {
            c.addView(Ui.muted(this, "Заправка вносится внутри смены, чтобы деньги попали в расходы."));
        }

        List<FuelEntry> list = new ArrayList<>(store.fuel);
        if (list.isEmpty()) {
            c.addView(Ui.muted(this, "Заправок пока нет."));
            box.addView(c);
            return;
        }
        Collections.sort(list, (a, b) -> Long.compare(b.at, a.at));
        int shown = 0;
        for (final FuelEntry f : list) {
            if (!filter.match(f.at)) continue;
            if (shown++ >= 60) break;
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.VERTICAL);
            row.setPadding(0, Ui.dp(this, 8), 0, Ui.dp(this, 8));

            String[] lines = FuelText.lines(store, f);
            row.addView(Ui.muted(this, lines[0]));
            row.addView(Ui.body(this, lines[1]));
            row.addView(Ui.body(this, lines[2]));
            for (int i = 3; i < lines.length; i++) row.addView(Ui.muted(this, lines[i]));

            final String ask = lines[0] + "\n" + lines[1] + "\n" + lines[2]
                    + "\n\nЗапись уйдёт из расходов смены.";

            LinearLayout actions = new LinearLayout(this);
            actions.setOrientation(LinearLayout.HORIZONTAL);
            actions.setGravity(Gravity.END);
            Button edit = Ui.small(this, "Изменить", v -> editFuel(f));
            actions.addView(edit);
            actions.addView(new View(this), new LinearLayout.LayoutParams(Ui.dp(this, 8), 1));
            Button del = Ui.small(this, "Удалить", v -> Ui.confirm(this, "Удалить заправку?",
                    ask, "Удалить", () -> deleteFuel(f)));
            actions.addView(del);
            LinearLayout.LayoutParams alp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            alp.topMargin = Ui.dp(this, 4);
            row.addView(actions, alp);

            row.setOnLongClickListener(v -> {
                Ui.confirm(this, "Удалить заправку?", ask, "Удалить", () -> deleteFuel(f));
                return true;
            });
            c.addView(row);
            View d = new android.view.View(this);
            d.setBackgroundColor(Ui.strokeColor);
            c.addView(d, new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, 1));
        }
        c.addView(Ui.muted(this, "Долгое нажатие — удалить заправку."));
        box.addView(c);
    }

    private String sourceName(FuelEntry f) {
        if (C.CARD.equals(f.source)) {
            Card c = store.settings.cardById(f.cardId);
            return c == null ? "карта" : "карта " + c.name;
        }
        if (C.AGG_BALANCE.equals(f.source)) return "баланс " + store.settings.aggName;
        return "наличные";
    }

    /** Правка заправки: объём, цена, одометр, «до полного» и источник (включая баланс Яндекса). */
    /** Правка заправки: объём, цена за литр, сумма (пересчёт на лету), одометр и источник. */
    private void editFuel(final FuelEntry f) {
        final String unit = unitOf(f);
        final boolean gasTank = "GAS".equals(tankOfEntry(f));

        LinearLayout v = new LinearLayout(this);
        v.setOrientation(LinearLayout.VERTICAL);
        v.setPadding(Ui.dp(this, 20), Ui.dp(this, 8), Ui.dp(this, 20), 0);

        v.addView(Ui.muted(this, "Количество, " + unit));
        final EditText liters = Ui.number(this, "0");
        liters.setText(Fmt.num2(f.liters).replace(",00", ""));
        v.addView(liters);

        v.addView(Ui.muted(this, "Цена за " + ("л".equals(unit) ? "литр" : unit) + ", ₸"));
        final EditText price = Ui.number(this, "0");
        price.setText(Fmt.num2(f.price).replace(",00", ""));
        v.addView(price);

        v.addView(Ui.muted(this, "Сумма, ₸"));
        final EditText amount = Ui.number(this, "0");
        amount.setText(Fmt.num2(f.amount).replace(",00", ""));
        v.addView(amount);

        // Сумма = количество × цена; любое из трёх полей пересчитывает остальные.
        final boolean[] lock = {false};
        android.text.TextWatcher watcher = new android.text.TextWatcher() {
            public void beforeTextChanged(CharSequence s, int a, int b, int c) {
            }

            public void onTextChanged(CharSequence s, int a, int b, int c) {
            }

            public void afterTextChanged(android.text.Editable e) {
                if (lock[0]) return;
                lock[0] = true;
                try {
                    double l = Fmt.parse(liters.getText().toString());
                    double p = Fmt.parse(price.getText().toString());
                    double a = Fmt.parse(amount.getText().toString());
                    if (e == liters.getEditableText() || e == price.getEditableText()) {
                        if (l > 0 && p > 0) amount.setText(Fmt.num2(l * p).replace(",00", ""));
                    } else {
                        if (l > 0 && a > 0) {
                            price.setText(Fmt.num2(a / l).replace(",00", ""));
                        } else if (p > 0 && a > 0) {
                            liters.setText(Fmt.num2(a / p).replace(",00", ""));
                        }
                    }
                } finally {
                    lock[0] = false;
                }
            }
        };
        liters.addTextChangedListener(watcher);
        price.addTextChangedListener(watcher);
        amount.addTextChangedListener(watcher);

        v.addView(Ui.muted(this, "Одометр, км"));
        final EditText odo = Ui.number(this, "0");
        odo.setText(Fmt.num1(f.odometer));
        v.addView(odo);

        final CheckBox full = new CheckBox(this);
        full.setText("Залил до полного бака");
        full.setTextColor(Ui.textColor);
        full.setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, Ui.car ? 24 : 16);
        full.setChecked(f.full);
        v.addView(full);

        v.addView(Ui.muted(this, "Чем платили"));
        final RadioGroup rg = new RadioGroup(this);

        RadioButton cash = new RadioButton(this);
        cash.setId(101);
        cash.setText("Наличные");
        cash.setTextColor(Ui.textColor);
        cash.setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, Ui.car ? 24 : 16);
        rg.addView(cash);
        if (C.CASH.equals(f.source)) rg.check(101);

        final java.util.List<Card> cards = store.settings.enabledCards();
        for (int i = 0; i < cards.size(); i++) {
            RadioButton rb = new RadioButton(this);
            rb.setId(201 + i);
            rb.setText("Карта " + cards.get(i).name);
            rb.setTextColor(Ui.textColor);
            rb.setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, Ui.car ? 24 : 16);
            rg.addView(rb);
            if (C.CARD.equals(f.source) && cards.get(i).id.equals(f.cardId)) rg.check(201 + i);
        }

        RadioButton agg = new RadioButton(this);
        agg.setId(301);
        agg.setText("Баланс " + store.settings.aggName);
        agg.setTextColor(Ui.textColor);
        agg.setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, Ui.car ? 24 : 16);
        rg.addView(agg);
        if (C.AGG_BALANCE.equals(f.source)) rg.check(301);

        if (rg.getCheckedRadioButtonId() == -1) rg.check(101);
        v.addView(rg);

        Ui.dialog(this).setTitle("Правка заправки").setView(v)
                .setNegativeButton("Отмена", null)
                .setPositiveButton("Сохранить", (d, w) -> {
                    double l = Fmt.parse(liters.getText().toString());
                    double p = Fmt.parse(price.getText().toString());
                    double a = Fmt.parse(amount.getText().toString());
                    if (l <= 0) {
                        Ui.toast(this, "Введите количество");
                        return;
                    }
                    if (p <= 0 && a > 0) p = a / l;
                    if (p <= 0) {
                        Ui.toast(this, "Введите цену или сумму");
                        return;
                    }
                    a = l * p;

                    int checked = rg.getCheckedRadioButtonId();
                    if (checked == 301) {
                        f.source = C.AGG_BALANCE;
                        f.cardId = "";
                    } else if (checked >= 201) {
                        int idx = checked - 201;
                        f.source = C.CARD;
                        f.cardId = idx < cards.size() ? cards.get(idx).id : "";
                    } else {
                        f.source = C.CASH;
                        f.cardId = "";
                    }
                    f.liters = l;
                    f.price = p;
                    f.amount = a;
                    double o = Fmt.parse(odo.getText().toString());
                    if (o > 0) f.odometer = o;
                    f.full = full.isChecked();
                    f.updatedAt = System.currentTimeMillis();

                    Shift s = store.findShift(f.shiftId);
                    if (s != null) {
                        for (Expense e : s.expenses) {
                            if (e.system && f.id.equals(e.itemId)) {
                                e.amount = f.amount;
                                e.source = f.source;
                            }
                        }
                        s.updatedAt = System.currentTimeMillis();
                    } else {
                        // Заправка вне смены: её расход лежит в общем списке.
                        for (Expense e : store.expenses) {
                            if (e.system && f.id.equals(e.itemId)) {
                                e.amount = f.amount;
                                e.source = f.source;
                            }
                        }
                    }
                    store.save();
                    render();
                }).show();
    }

    private String tankOfEntry(FuelEntry f) {
        FuelType t = store.settings.fuelById(f.fuelTypeId);
        return Calc.tankOf(t);
    }

    private String unitOf(FuelEntry f) {
        FuelType t = store.settings.fuelById(f.fuelTypeId);
        return t == null ? "л" : t.unit;
    }
    private void deleteFuel(FuelEntry f) {
        store.fuel.remove(f);
        Shift s = store.findShift(f.shiftId);
        if (s != null) {
            for (int i = s.expenses.size() - 1; i >= 0; i--) {
                Expense e = s.expenses.get(i);
                if (e.system && f.id.equals(e.itemId)) s.expenses.remove(i);
            }
            s.updatedAt = System.currentTimeMillis();
        } else {
            for (int i = store.expenses.size() - 1; i >= 0; i--) {
                Expense e = store.expenses.get(i);
                if (e.system && f.id.equals(e.itemId)) store.expenses.remove(i);
            }
        }
        store.save();
        render();
    }
}

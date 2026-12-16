package com.cityray.monetnica;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;

/** Активная смена: доход, расходы, заправки, переход к закрытию; итог закрытой смены. */
public class ShiftActivity extends Activity {

    private Store store;
    private Shift shift;
    private LinearLayout box;
    private String pendingAction;

    private interface Done {
        void ok(double v);
    }

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        Ui.applyTheme(this);
        store = Store.get(this);
        shift = store.findShift(getIntent().getStringExtra("shiftId"));
        if (shift == null) {
            Ui.toast(this, "Смена не найдена");
            finish();
            return;
        }
        pendingAction = getIntent().getStringExtra(Widgets.EXTRA_ACTION);
        getIntent().removeExtra(Widgets.EXTRA_ACTION);
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        pendingAction = intent.getStringExtra(Widgets.EXTRA_ACTION);
        intent.removeExtra(Widgets.EXTRA_ACTION);
        render();
        runPendingAction();
    }

    private void runPendingAction() {
        if (pendingAction == null) return;
        final String action = pendingAction;
        pendingAction = null;
        box.post(() -> {
            if ("fuel".equals(action)) addFuelDialog();
            else if ("expense".equals(action)) addExpenseDialog();
            else if ("pay".equals(action)) askAmount("Оплата от пассажира", "Сумма, ₸", 0, sum -> {
                shift.aggGross += sum;
                touch();
            });
        });
    }

    @Override
    protected void onPause() {
        super.onPause();
        store.save();
    }

    @Override
    protected void onResume() {
        super.onResume();
        render();
        runPendingAction();
    }

    private void render() {
        box = Ui.screen(this, "Смена", Ui.TAB_SHIFT);
        if (shift.closed) renderClosed();
        else renderActive();
    }

    // ---------- активная ----------

    private void renderActive() {
        Settings st = store.settings;
        Car car = st.carById(shift.carId);
        Park park = st.parkById(shift.parkId);

        box.addView(Ui.title(this, "Смена идёт"));
        box.addView(Ui.muted(this, Fmt.dateTime(shift.startedAt)));

        Calc.Result rr = Calc.shift(shift, st);
        LinearLayout start = Ui.card(this);
        start.addView(Ui.h2(this, "Начало"));
        if (car != null) start.addView(Ui.row(this, "Автомобиль", car.title()));
        if (park != null) start.addView(Ui.row(this, "Таксопарк", park.name));
        start.addView(Ui.row(this, "Одометр", String.valueOf((long) shift.odoStart)));

        // Наличные на начало: купюры и монеты отдельно — так удобнее сверять и фотографировать.
        double[] kzt = rr.cashByCurrency.get("KZT");
        if (kzt != null) {
            start.addView(Ui.row(this, "Наличные купюрами", Fmt.money2(kzt[0])));
            start.addView(Ui.row(this, "Наличные монетами", Fmt.money2(kzt[1])));
        }
        for (Currency cur : st.enabledCurrencies()) {
            if ("KZT".equals(cur.code)) continue;
            double[] v = rr.cashByCurrency.get(cur.code);
            if (v == null || (v[0] == 0 && v[1] == 0)) continue;
            start.addView(Ui.muted(this, cur.code + ": купюрами " + Fmt.num2(v[0])
                    + ", монетами " + Fmt.num2(v[1]) + " " + cur.symbol));
        }

        boolean kaspiCard = false;
        for (Card c : st.enabledCards()) {
            CardAmount ca = shift.card(c.id);
            if (ca == null) continue;
            boolean isKaspi = c.name.toLowerCase().contains("kaspi");
            if (isKaspi) kaspiCard = true;
            start.addView(Ui.row(this, (isKaspi ? "Kaspi" : c.name) + " на начало",
                    Fmt.money2(ca.start)));
        }
        if (!kaspiCard && shift.kaspiStart > 0) {
            start.addView(Ui.row(this, "Kaspi на начало", Fmt.money2(shift.kaspiStart)));
        }
        if (shift.balanceStart > 0) {
            start.addView(Ui.row(this, "Баланс " + st.aggName, Fmt.money2(shift.balanceStart)));
        }
        box.addView(start);

        LinearLayout pauseCard = Ui.card(this);
        if (shift.paused) {
            pauseCard.addView(Ui.h2(this, "Смена на паузе"));
            pauseCard.addView(Ui.muted(this, "Сошли с линии на одометре "
                    + Fmt.num1(shift.pauseOdo) + " км. Пробег вне заказов не попадёт в смену."));
            Button resume = Ui.button(this, "Продолжить смену", v -> resumeDialog());
            Ui.addButton(pauseCard, resume);
        } else {
            pauseCard.addView(Ui.h2(this, "Пауза"));
            pauseCard.addView(Ui.muted(this, "Если сошли с линии — зафиксируйте одометр, "
                    + "чтобы отделить личный пробег от рабочего."));
            Button pause = Ui.button(this, "Сойти с линии", v -> pauseDialog());
            Ui.addButton(pauseCard, pause);
        }
        box.addView(pauseCard);

        // Две группы: сначала приход, потом расход.
        double fuelSum = 0;
        for (FuelEntry fe : store.fuelForShift(shift.id)) fuelSum += fe.amount;

        box.addView(Ui.h2(this, "Доход"));
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        double cashIn = 0;
        for (Currency c : st.enabledCurrencies()) {
            cashIn += shift.cashIncomeSum(c.code) * c.rate;
        }
        addTile(row, "Наличные", Fmt.money(cashIn),
                () -> startActivity(new Intent(this, CashActivity.class)
                        .putExtra("shiftId", shift.id)
                        .putExtra("mode", "income")
                        .putExtra("part", "all")));
        int inRow = 1;
        for (final Card card : st.enabledCards()) {
            if (inRow == 2) {
                box.addView(row);
                row = new LinearLayout(this);
                row.setOrientation(LinearLayout.HORIZONTAL);
                inRow = 0;
            }
            addTile(row, card.name, Fmt.money(shift.cardIncomeFor(card.id)),
                    () -> askAmount("Поступление на " + card.name, "Сумма, ₸", 0, sum -> {
                        Payment p = new Payment();
                        p.source = C.CARD;
                        p.cardId = card.id;
                        p.amount = sum;
                        shift.addPayment(p);
                        touch();
                    }));
            inRow++;
        }
        if (inRow == 2) {
            box.addView(row);
            row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
        }
        box.addView(row);
        box.addView(Ui.h2(this, "Расход"));
        row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        addTile(row, "Расходы", Fmt.money(Calc.expensesSum(shift)), this::addExpenseDialog);
        addTile(row, "Заправка", Fmt.money(fuelSum), this::addFuelDialog);
        box.addView(row);


        LinearLayout end = Ui.card(this);
        end.addView(Ui.h2(this, "Завершение"));
        end.addView(Ui.muted(this, "Дальше семь шагов: одометр, купюры, монеты, баланс, вывод, карты, проверка."));
        Button close = Ui.button(this, "Закрыть смену", v -> {
            startActivity(new Intent(this, ShiftCloseActivity.class).putExtra("shiftId", shift.id));
        });
        Ui.addButton(end, close);
        box.addView(end);
    }

    private void addTile(LinearLayout row, String title, String value, final Runnable action) {
        LinearLayout t = new LinearLayout(this);
        t.setOrientation(LinearLayout.VERTICAL);
        t.setPadding(Ui.pad(this), Ui.dp(this, 14), Ui.pad(this), Ui.dp(this, 14));
        t.setBackground(Ui.rounded(Ui.cardBg, 0, Design.R_TILE, this));
        t.setMinimumHeight(Ui.car ? Ui.dp(this, 132) : Ui.dp(this, 96));

        t.addView(Ui.muted(this, title));
        t.addView(Ui.h2(this, value));
        t.setOnClickListener(v -> action.run());

        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        lp.rightMargin = Ui.dp(this, 12);
        lp.bottomMargin = Ui.dp(this, 12);
        row.addView(t, lp);
    }

    private void valueRow(LinearLayout card, String label, double value, final int kind) {
        card.addView(Ui.row(this, label, Fmt.money(value)));
        LinearLayout r = new LinearLayout(this);
        r.setOrientation(LinearLayout.HORIZONTAL);
        r.addView(Ui.link(this, "Добавить", v -> askAmount(label, "Сумма, ₸", 0, sum -> {
            if (kind == 1) shift.aggGross += sum;
            else shift.kaspi += sum;
            touch();
        })));
        r.addView(Ui.link(this, "Исправить", v -> askAmount(label, "Итоговая сумма, ₸", value, sum -> {
            if (kind == 1) shift.aggGross = sum;
            else shift.kaspi = sum;
            touch();
        })));
        card.addView(r);
    }

    private View expenseRow(final Expense e) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(0, Ui.dp(this, 6), 0, Ui.dp(this, 6));

        LinearLayout info = new LinearLayout(this);
        info.setOrientation(LinearLayout.VERTICAL);
        info.addView(Ui.body(this, e.name));
        info.addView(Ui.muted(this, C.catName(e.category) + " · " + C.srcName(e.source)));
        row.addView(info, new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        row.addView(Ui.body(this, Fmt.money(e.amount)));
        Button del = Ui.link(this, "×", v -> {
            shift.expenses.remove(e);
            touch();
        });
        del.setTextColor(Ui.dangerColor);
        row.addView(del);
        return row;
    }

    private View fuelRow(FuelEntry f) {
        FuelType t = store.settings.fuelById(f.fuelTypeId);
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(0, Ui.dp(this, 6), 0, Ui.dp(this, 6));

        LinearLayout info = new LinearLayout(this);
        info.setOrientation(LinearLayout.VERTICAL);
        info.addView(Ui.body(this, (t == null ? "Топливо" : t.name) + " · "
                + Fmt.num2(f.liters) + " " + (t == null ? "л" : t.unit)));
        info.addView(Ui.muted(this, Fmt.money(f.amount) + " · " + sourceName(f.source, f.cardId)));
        row.addView(info, new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        Button del = Ui.link(this, "×", v -> removeFuel(f));
        del.setTextColor(Ui.dangerColor);
        row.addView(del);
        return row;
    }

    private String sourceName(String source, String cardId) {
        if (C.CARD.equals(source)) {
            Card c = store.settings.cardById(cardId);
            return c == null ? "карта" : "карта " + c.name;
        }
        if (C.AGG_BALANCE.equals(source)) return store.settings.aggName;
        return "наличные";
    }

    private void removeFuel(FuelEntry f) {
        store.fuel.remove(f);
        for (int i = shift.expenses.size() - 1; i >= 0; i--) {
            Expense e = shift.expenses.get(i);
            if (e.system && e.itemId.equals(f.id)) shift.expenses.remove(i);
        }
        touch();
    }

    // ---------- итог ----------

    private void renderClosed() {
        Settings st = store.settings;
        Calc.Result r = Calc.shift(shift, st);
        Car car = st.carById(shift.carId);

        box.addView(Ui.muted(this, Fmt.dateTime(shift.startedAt) + " — " + Fmt.dateTime(shift.endedAt)));
        if (car != null) box.addView(Ui.muted(this, car.title()));

        LinearLayout profit = Ui.card(this);
        profit.addView(Ui.h2(this, "Чистая прибыль"));
        profit.addView(r.profit >= 0 ? Ui.bigAccent(this, Fmt.money(r.profit))
                : Ui.bigDanger(this, Fmt.money(r.profit)));
        profit.addView(Ui.muted(this, "Доход минус все расходы, удержания и комиссии"));
        box.addView(profit);

        LinearLayout odo = Ui.card(this);
        odo.addView(Ui.h2(this, "Пробег"));
        odo.addView(Ui.row(this, "Одометр на конец", String.valueOf((long) shift.odoEnd)));
        odo.addView(Ui.row(this, "Пробег за смену", Fmt.km(r.distance)));
        box.addView(odo);

        LinearLayout inc = Ui.card(this);
        inc.addView(Ui.h2(this, "Доход"));
        inc.addView(Ui.row(this, "Наличными за смену", Fmt.money(r.cashRevenue)));
        for (Currency cur : st.enabledCurrencies()) {
            double[] v = r.cashByCurrency.get(cur.code);
            if (v == null || (v[2] == 0 && v[3] == 0)) continue;
            inc.addView(Ui.muted(this, "на руках " + cur.code + ": купюрами " + Fmt.num(v[2])
                    + ", монетами " + Fmt.num(v[3]) + " " + cur.symbol));
        }
        boolean kaspiIsCard = false;
        for (Card c : st.enabledCards()) if (c.name.toLowerCase().contains("kaspi")) kaspiIsCard = true;
        if (!kaspiIsCard && (r.kaspi != 0 || shift.kaspiStart != 0 || shift.kaspiEnd != 0)) {
            inc.addView(Ui.row(this, "Kaspi", Fmt.money(r.kaspi)));
        }
        inc.addView(Ui.row(this, "Из " + st.aggName, Fmt.money(r.appNet)));
        inc.addView(Ui.divider(this));
        inc.addView(Ui.row(this, "Всего доход", Fmt.money(r.revenue)));
        box.addView(inc);

        if (st.aggEnabled && (r.agg.hasData() || !shift.withdrawals.isEmpty())) {
            box.addView(boxesCard(r));
        }

        LinearLayout exp = Ui.card(this);
        exp.addView(Ui.h2(this, "Расходы"));
        for (Expense e : shift.expenses) exp.addView(Ui.muted(this, e.name + " · " + Fmt.money(e.amount)));
        if (shift.inDriver > 0) exp.addView(Ui.muted(this, "InDriver · " + Fmt.money(shift.inDriver)));
        if (shift.expenses.isEmpty() && shift.inDriver <= 0) exp.addView(Ui.muted(this, "Расходов нет."));
        exp.addView(Ui.divider(this));
        exp.addView(Ui.row(this, "Всего расходов", Fmt.money(r.expensesTotal)));
        box.addView(exp);

        fuelBlock();

        Button fuelBtn = Ui.ghost(this, "Добавить заправку", v -> addFuelDialog());
        Ui.addButton(box, fuelBtn);

        Button done = Ui.button(this, "Готово", v -> finish());
        Ui.addButton(box, done);

        Button del = Ui.danger(this, "Удалить смену", v -> Ui.confirm(this, "Удалить смену?",
                "Смена и её заправки удалятся безвозвратно.", "Удалить", () -> {
                    store.deleteShift(shift.id);
                    finish();
                }));
        Ui.addButton(box, del);
    }

    /** Сборы агрегатора: всё, что забирает Яндекс, отдельным блоком. */
    private LinearLayout boxesCard(Calc.Result r) {
        Settings st = store.settings;
        Calc.Agg a = r.agg;
        LinearLayout c = Ui.card(this);
        c.addView(Ui.h2(this, "Сборы " + st.aggName));
        c.addView(Ui.muted(this, "Оплата от пассажиров: " + Fmt.money(shift.aggGross)));
        c.addView(Ui.muted(this, "Начислено по заказам: "
                + (shift.aggNetFact > 0 ? Fmt.money(shift.aggNetFact) : "не введено")));

        if (a.hasData()) {
            c.addView(Ui.divider(this));
            c.addView(Ui.muted(this, "комиссия сервиса · " + Fmt.money(a.service)));
            c.addView(Ui.muted(this, "НДС · " + Fmt.money(a.vat)));
            c.addView(Ui.muted(this, "парк · " + Fmt.money(a.park)
                    + (a.parkPercent > 0 ? " (" + Fmt.num1(a.parkPercent) + "%)" : "")));
            c.addView(Ui.muted(this, "соц. платежи · " + Fmt.money(a.social)));
        }
        if (a.withdrawFee > 0) {
            c.addView(Ui.muted(this, "комиссия за вывод · " + Fmt.money2(a.withdrawFee)));
        }
        c.addView(Ui.row(this, "Всего сборов",
                Fmt.money2(a.deductions + a.withdrawFee), Ui.dangerColor));

        c.addView(Ui.divider(this));
        c.addView(Ui.row(this, "Баланс на начало", Fmt.money2(shift.balanceStart)));
        c.addView(Ui.row(this, "Баланс на конец", Fmt.money2(shift.balanceEnd)));
        c.addView(Ui.row(this, "Изменение баланса",
                Fmt.money2(shift.balanceEnd - shift.balanceStart)));
        if (shift.aggWithdrawn > 0) {
            c.addView(Ui.row(this, "Выведено на карты", Fmt.money2(shift.aggWithdrawn)));
            c.addView(Ui.row(this, "Поступит на карты", Fmt.money2(shift.aggWithdrawn),
                    Ui.accentColor));
            c.addView(Ui.row(this, "Заработано за смену",
                    Fmt.money2(shift.balanceEnd - shift.balanceStart + shift.aggWithdrawn)));
        }
        return c;
    }

    private void fuelBlock() {
        LinearLayout c = Ui.card(this);
        c.addView(Ui.h2(this, "Топливо"));

        List<FuelEntry> entries = store.fuelForShift(shift.id);
        if (entries.isEmpty()) {
            c.addView(Ui.muted(this, "Заправок нет."));
        }
        for (FuelEntry f : entries) {
            FuelType t = store.settings.fuelById(f.fuelTypeId);
            String unit = t == null ? "л" : t.unit;
            String name = t == null ? "Топливо" : t.name;
            c.addView(Ui.body(this, name + " · " + Fmt.num2(f.liters) + " " + unit
                    + " · " + Fmt.money(f.amount)));
            c.addView(Ui.muted(this, sourceName(f.source, f.cardId)
                    + (f.full ? " · до полного" : "") + " · одометр " + Fmt.num1(f.odometer)));
        }

        if (store.settings.showConsumption && !store.settings.fuels.isEmpty()) {
            c.addView(Ui.divider(this));
            for (String tank : Calc.tanks(store.settings.fuels)) {
                Calc.Cons cons = Calc.forShiftTank(shift, store.fuel, store.settings.fuels, tank);
                String unit = "ELECTRIC".equals(tank) ? "кВт·ч" : "л";
                if (cons.valid) {
                    c.addView(Ui.row(this, Calc.tankName(tank),
                            Fmt.num2(cons.per100) + " " + unit + "/100 км"));
                } else {
                    c.addView(Ui.row(this, Calc.tankName(tank), "—"));
                    c.addView(Ui.muted(this, "Нет данных: нужны заправки «до полного» на границах"));
                }
            }
        }
        box.addView(c);
    }

    /** Приём наличных: по номиналам или со сдачей — как выбрано в настройках. */
    private void openCash() {
        Intent i;
        if (store.settings.cashMode == 1) {
            i = new Intent(this, CashChangeActivity.class);
        } else {
            i = new Intent(this, CashActivity.class)
                    .putExtra("shiftId", shift.id)
                    .putExtra("mode", "income")
                    .putExtra("part", "all");
        }
        startActivity(i);
    }

    // ---------- пауза ----------

    private void pauseDialog() {
        final android.widget.EditText odo = Ui.number(this, "одометр, км");
        odo.setText(Fmt.num1(shift.odoStart));
        Ui.dialog(this).setTitle("Сойти с линии").setView(odo)
                .setNegativeButton("Отмена", null)
                .setPositiveButton("Сойти с линии", (d, w) -> {
                    double v = Fmt.parse(odo.getText().toString());
                    if (v <= 0) {
                        Ui.toast(this, "Введите одометр");
                        return;
                    }
                    Pause p = new Pause();
                    p.fromAt = System.currentTimeMillis();
                    p.fromOdo = v;
                    shift.pauses.add(p);
                    shift.paused = true;
                    shift.pauseOdo = v;
                    touch();
                }).show();
    }

    private void resumeDialog() {
        final android.widget.EditText odo = Ui.number(this, "одометр, км");
        odo.setText(Fmt.num1(shift.pauseOdo));
        Ui.dialog(this).setTitle("Продолжить смену").setView(odo)
                .setNegativeButton("Отмена", null)
                .setPositiveButton("Продолжить", (d, w) -> {
                    double v = Fmt.parse(odo.getText().toString());
                    if (v < shift.pauseOdo) {
                        Ui.toast(this, "Одометр не может уменьшиться");
                        return;
                    }
                    if (!shift.pauses.isEmpty()) {
                        Pause p = shift.pauses.get(shift.pauses.size() - 1);
                        p.toAt = System.currentTimeMillis();
                        p.toOdo = v;
                    }
                    shift.paused = false;
                    shift.pauseOdo = 0;
                    touch();
                }).show();
    }

    // ---------- действия ----------

    private void touch() {
        shift.updatedAt = System.currentTimeMillis();
        store.save();
        Widgets.refresh(this);
        render();
    }

    private void askAmount(String title, String hint, double initial, final Done cb) {
        LinearLayout v = new LinearLayout(this);
        v.setOrientation(LinearLayout.VERTICAL);
        v.setPadding(Ui.dp(this, 20), Ui.dp(this, 8), Ui.dp(this, 20), 0);
        final EditText e = Ui.number(this, hint);
        if (initial > 0) e.setText(Fmt.num2(initial).replace(",00", ""));
        v.addView(e);
        Ui.dialog(this).setTitle(title).setView(v)
                .setNegativeButton("Отмена", null)
                .setPositiveButton("Готово", (d, w) -> cb.ok(Fmt.parse(e.getText().toString())))
                .show();
    }

    private void addExpenseDialog() {
        final List<ExpenseItem> items = store.settings.items;
        String[] names = new String[items.size() + 1];
        for (int i = 0; i < items.size(); i++) {
            ExpenseItem it = items.get(i);
            names[i] = it.name + (it.defaultAmount > 0 ? " · " + Fmt.money(it.defaultAmount) : "");
        }
        names[items.size()] = "Свой расход…";
        Ui.dialog(this).setTitle("Какой расход?").setItems(names, (d, which) -> {
            if (which == items.size()) customExpense();
            else expenseFromItem(items.get(which));
        }).show();
    }

    private void expenseFromItem(final ExpenseItem it) {
        if (it.system) {
            Ui.confirm(this, it.name, "Топливо вносится через «+ Заправка».", "Понятно",
                    () -> addFuelDialog());
            return;
        }
        LinearLayout v = new LinearLayout(this);
        v.setOrientation(LinearLayout.VERTICAL);
        v.setPadding(Ui.dp(this, 20), Ui.dp(this, 8), Ui.dp(this, 20), 0);
        v.addView(Ui.muted(this, "Сумма, ₸"));
        final EditText amount = Ui.number(this, "0");
        if (it.defaultAmount > 0) amount.setText(Fmt.num2(it.defaultAmount).replace(",00", ""));
        v.addView(amount);
        v.addView(Ui.muted(this, "Откуда деньги"));
        final RadioGroup payGroup = PayPicker.group(this, store, it.source, "");
        v.addView(payGroup);

        Ui.dialog(this).setTitle(it.name).setView(v)
                .setNegativeButton("Отмена", null)
                .setPositiveButton("Добавить", (d, w) -> {
                    double sum = Fmt.parse(amount.getText().toString());
                    if (sum <= 0) {
                        Ui.toast(this, "Сумма не введена");
                        return;
                    }
                    String[] src = PayPicker.read(payGroup, store);
                    Expense exp = expense(it, sum, src[0]);
                    exp.cardId = src[1];
                    shift.expenses.add(exp);
                    touch();
                }).show();
    }

    private void customExpense() {
        LinearLayout v = new LinearLayout(this);
        v.setOrientation(LinearLayout.VERTICAL);
        v.setPadding(Ui.dp(this, 20), Ui.dp(this, 8), Ui.dp(this, 20), 0);
        v.addView(Ui.muted(this, "Название"));
        final EditText name = Ui.text(this, "например эвакуатор");
        v.addView(name);
        v.addView(Ui.muted(this, "Сумма, ₸"));
        final EditText amount = Ui.number(this, "0");
        v.addView(amount);

        v.addView(Ui.muted(this, "Категория"));
        final RadioGroup rg = new RadioGroup(this);
        String[] cats = {"Автомобиль", "Водитель", "Штрафы"};
        for (int i = 0; i < cats.length; i++) {
            RadioButton rb = new RadioButton(this);
            rb.setId(2000 + i);
            rb.setText(cats[i]);
            rb.setTextColor(Ui.textColor);
            rg.addView(rb);
        }
        rg.check(2000);
        v.addView(rg);

        v.addView(Ui.muted(this, "Откуда деньги"));
        final RadioGroup payGroupCustom = PayPicker.group(this, store, C.CASH, "");
        v.addView(payGroupCustom);

        Ui.dialog(this).setTitle("Свой расход").setView(v)
                .setNegativeButton("Отмена", null)
                .setPositiveButton("Добавить", (d, w) -> {
                    String n = name.getText().toString().trim();
                    double sum = Fmt.parse(amount.getText().toString());
                    if (n.isEmpty()) n = "Расход";
                    if (sum <= 0) {
                        Ui.toast(this, "Сумма не введена");
                        return;
                    }
                    Expense e = new Expense();
                    e.name = n;
                    e.amount = sum;
                    e.category = C.CATEGORIES[rg.getCheckedRadioButtonId() - 2000];
                    String[] src2 = PayPicker.read(payGroupCustom, store);
                    e.source = src2[0];
                    e.cardId = src2[1];

                    // Свой расход сразу становится статьёй, иначе он не находится
                    // в списке при следующем добавлении и заводится второй раз.
                    boolean exists = false;
                    for (ExpenseItem it : store.settings.items) {
                        if (it.name.equalsIgnoreCase(n)) exists = true;
                    }
                    if (!exists) {
                        ExpenseItem ni = new ExpenseItem();
                        ni.name = n;
                        ni.category = e.category;
                        ni.source = e.source;
                        store.settings.items.add(ni);
                    }

                    shift.expenses.add(e);
                    touch();
                }).show();
    }

    private Expense expense(ExpenseItem it, double amount, String source) {
        Expense e = new Expense();
        e.itemId = it.id;
        e.name = it.name;
        e.category = it.category;
        e.amount = amount;
        e.source = source;
        e.dependsOnDistance = it.dependsOnDistance;
        e.system = it.system;
        e.at = System.currentTimeMillis();
        return e;
    }

    // ---------- заправка ----------

    private void addFuelDialog() {
        final List<FuelType> fuels = store.settings.fuels;
        if (fuels.isEmpty()) {
            Ui.toast(this, "Добавьте вид топлива в настройках");
            return;
        }
        if (fuels.size() == 1) {
            fuelForm(fuels.get(0));
            return;
        }
        String[] names = new String[fuels.size()];
        for (int i = 0; i < fuels.size(); i++) names[i] = fuels.get(i).name;
        Ui.dialog(this).setTitle("Вид топлива").setItems(names,
                (d, which) -> fuelForm(fuels.get(which))).show();
    }

    private void fuelForm(final FuelType t) {
        LinearLayout v = new LinearLayout(this);
        v.setOrientation(LinearLayout.VERTICAL);
        v.setPadding(Ui.dp(this, 20), Ui.dp(this, 8), Ui.dp(this, 20), 0);

        v.addView(Ui.muted(this, "Количество, " + t.unit));
        final EditText liters = Ui.number(this, "0");
        v.addView(liters);

        v.addView(Ui.muted(this, "Цена за " + t.unit + ", ₸"));
        final EditText price = Ui.number(this, "0");
        if (t.price > 0) price.setText(Fmt.num2(t.price).replace(".", ","));
        v.addView(price);

        v.addView(Ui.muted(this, "Сумма, ₸"));
        final EditText amountView = Ui.number(this, "0");
        v.addView(amountView);

        v.addView(Ui.muted(this, "Одометр, км"));
        final EditText odo = Ui.number(this, "0");
        double known = shift.odoEnd > 0 ? shift.odoEnd : lastOdometer();
        if (known > 0) odo.setText(String.valueOf((long) known));
        v.addView(odo);

        final CheckBox full = new CheckBox(this);
        full.setText("Залил до полного бака");
        full.setTextColor(Ui.textColor);
        full.setChecked(C.FUEL_FULL.equals(store.settings.fuelMode));
        v.addView(full);

        v.addView(Ui.muted(this, "Чем платить"));
        final RadioGroup rg = new RadioGroup(this);
        final List<Card> payCards = store.settings.enabledCards();
        String[] base = {"Наличные", store.settings.aggName};
        for (int i = 0; i < base.length; i++) {
            RadioButton rb = new RadioButton(this);
            rb.setId(3000 + i);
            rb.setText(base[i]);
            rb.setTextColor(Ui.textColor);
            rg.addView(rb);
        }
        for (int i = 0; i < payCards.size(); i++) {
            RadioButton rb = new RadioButton(this);
            rb.setId(3100 + i);
            rb.setText("Карта " + payCards.get(i).name);
            rb.setTextColor(Ui.textColor);
            rg.addView(rb);
        }
        RadioButton none = new RadioButton(this);
        none.setId(3002);
        none.setText("Не платил (только для расхода топлива)");
        none.setTextColor(Ui.textColor);
        rg.addView(none);

        rg.check(3000);
        v.addView(rg);

        // Две величины связаны: объём × цена = сумма. Правка одной пересчитывает другую,
        // блокировка не даёт обработчикам зациклиться и не сбивает курсор.
        final boolean[] lock = {false};

        liters.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence s, int a, int b, int c) {
            }

            public void onTextChanged(CharSequence s, int a, int b, int c) {
            }

            public void afterTextChanged(Editable s) {
                if (lock[0]) return;
                lock[0] = true;
                try {
                    double l = Fmt.parse(s.toString());
                    double p = Fmt.parse(price.getText().toString());
                    if (l > 0 && p > 0) {
                        String text = Fmt.num2(l * p).replace(",00", "");
                        amountView.setText(text);
                        amountView.setSelection(amountView.getText().length());
                    }
                } finally {
                    lock[0] = false;
                }
            }
        });

        price.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence s, int a, int b, int c) {
            }

            public void onTextChanged(CharSequence s, int a, int b, int c) {
            }

            public void afterTextChanged(Editable s) {
                if (lock[0]) return;
                lock[0] = true;
                try {
                    double p = Fmt.parse(s.toString());
                    double l = Fmt.parse(liters.getText().toString());
                    if (l > 0 && p > 0) {
                        String text = Fmt.num2(l * p).replace(",00", "");
                        amountView.setText(text);
                        amountView.setSelection(amountView.getText().length());
                    }
                } finally {
                    lock[0] = false;
                }
            }
        });

        amountView.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence s, int a, int b, int c) {
            }

            public void onTextChanged(CharSequence s, int a, int b, int c) {
            }

            public void afterTextChanged(Editable s) {
                if (lock[0]) return;
                lock[0] = true;
                try {
                    double a = Fmt.parse(s.toString());
                    double p = Fmt.parse(price.getText().toString());
                    if (a > 0 && p > 0) {
                        String text = Fmt.num2(a / p).replace(",00", "");
                        liters.setText(text);
                        liters.setSelection(liters.getText().length());
                    }
                } finally {
                    lock[0] = false;
                }
            }
        });

        Ui.dialog(this).setTitle("Заправка: " + t.name).setView(v)
                .setNegativeButton("Отмена", null)
                .setPositiveButton("Сохранить", (d, w) -> {
                    double l = Fmt.parse(liters.getText().toString());
                    double p = Fmt.parse(price.getText().toString());
                    double sum = Fmt.parse(amountView.getText().toString());
                    double o = Fmt.parse(odo.getText().toString());
                    if (l <= 0 && sum <= 0) {
                        Ui.toast(this, "Введите количество или сумму");
                        return;
                    }
                    if (p <= 0) {
                        Ui.toast(this, "Введите цену за " + t.unit);
                        return;
                    }
                    if (l <= 0) l = sum / p;
                    FuelEntry f = new FuelEntry();
                    f.shiftId = shift.id;
                    f.fuelTypeId = t.id;
                    f.liters = l;
                    f.price = p;
                    f.amount = l * p;
                    f.odometer = o > 0 ? o : shift.odoStart;
                    f.full = full.isChecked();
                    int checked = rg.getCheckedRadioButtonId();
                    if (checked == 3002) {
                        f.source = C.NONE;
                        f.cardId = "";
                    } else if (checked == 3001) {
                        f.source = C.AGG_BALANCE;
                        f.cardId = "";
                    } else if (checked >= 3100) {
                        f.source = C.CARD;
                        int idx = checked - 3100;
                        f.cardId = idx >= 0 && idx < payCards.size() ? payCards.get(idx).id : "";
                    } else {
                        f.source = C.CASH;
                        f.cardId = "";
                    }
                    f.at = System.currentTimeMillis();
                    store.fuel.add(f);
                    t.price = p;

                    if (!C.NONE.equals(f.source)) {
                        Expense e = new Expense();
                        e.itemId = f.id;
                        e.name = "Топливо: " + t.name;
                        e.category = C.CAR;
                        e.amount = f.amount;
                        e.source = f.source;
                        e.dependsOnDistance = true;
                        e.system = true;
                        e.at = f.at;
                        shift.expenses.add(e);
                    }
                    touch();
                }).show();
    }

    private double lastOdometer() {
        double best = 0;
        long bestAt = 0;
        for (FuelEntry f : store.fuel) {
            if (f.odometer > 0 && f.at >= bestAt) {
                bestAt = f.at;
                best = f.odometer;
            }
        }
        if (best == 0) {
            Shift last = store.lastClosedShift();
            if (last != null) best = last.odoEnd;
        }
        return best;
    }
}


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

        LinearLayout start = Ui.card(this);
        start.addView(Ui.h2(this, "Начало"));
        if (car != null) start.addView(Ui.row(this, "Автомобиль", car.title()));
        if (park != null) start.addView(Ui.row(this, "Таксопарк", park.name));
        start.addView(Ui.row(this, "Одометр", String.valueOf((long) shift.odoStart)));
        start.addView(Ui.row(this, "Наличными", Fmt.money(Calc.cashKzt(shift, false, st))));
        if (shift.balanceStart > 0) {
            start.addView(Ui.row(this, "Баланс " + st.aggName, Fmt.money(shift.balanceStart)));
        }
        box.addView(start);

        // Плитки быстрых действий: наличные, карты, расходы, заправка.
        double fuelSum = 0;
        for (FuelEntry fe : store.fuelForShift(shift.id)) fuelSum += fe.amount;
        LinearLayout row1 = new LinearLayout(this);
        row1.setOrientation(LinearLayout.HORIZONTAL);
        addTile(row1, "Наличные", Fmt.money(Calc.cashKzt(shift, false, st)),
                () -> startActivity(new Intent(this, CashActivity.class)
                        .putExtra("shiftId", shift.id)
                        .putExtra("mode", "start")
                        .putExtra("part", "all")));
        addTile(row1, "Карты", store.settings.enabledCards().size() + " шт.",
                () -> startActivity(new Intent(this, IncomeJournalActivity.class)));
        box.addView(row1);

        LinearLayout row2 = new LinearLayout(this);
        row2.setOrientation(LinearLayout.HORIZONTAL);
        addTile(row2, "Расходы", Fmt.money(Calc.expensesSum(shift)), this::addExpenseDialog);
        addTile(row2, "Заправка", Fmt.money(fuelSum), this::addFuelDialog);
        box.addView(row2);

        LinearLayout inc = Ui.card(this);
        inc.addView(Ui.h2(this, "Доход"));
        valueRow(inc, "Оплата от пассажиров", shift.aggGross, 1);
        valueRow(inc, "Kaspi за смену", shift.kaspi, 2);
        box.addView(inc);

        LinearLayout exp = Ui.card(this);
        exp.addView(Ui.h2(this, "Расходы"));
        if (shift.expenses.isEmpty()) exp.addView(Ui.muted(this, "Пока ничего."));
        for (final Expense e : new ArrayList<>(shift.expenses)) {
            exp.addView(expenseRow(e));
        }
        exp.addView(Ui.row(this, "Итого расходов", Fmt.money(Calc.expensesSum(shift))));
        Button addExp = Ui.ghost(this, "+ Расход", v -> addExpenseDialog());
        Ui.addButton(exp, addExp);
        box.addView(exp);

        LinearLayout fuel = Ui.card(this);
        fuel.addView(Ui.h2(this, "Заправки за смену"));
        List<FuelEntry> entries = store.fuelForShift(shift.id);
        if (entries.isEmpty()) fuel.addView(Ui.muted(this, "Заправок нет."));
        double money = 0;
        for (FuelEntry f : entries) {
            money += f.amount;
            fuel.addView(fuelRow(f));
        }
        if (money > 0) fuel.addView(Ui.row(this, "Потрачено на топливо", Fmt.money(money)));
        Button addFuel = Ui.ghost(this, "+ Заправка", v -> addFuelDialog());
        Ui.addButton(fuel, addFuel);
        box.addView(fuel);

        LinearLayout end = Ui.card(this);
        end.addView(Ui.h2(this, "Завершение"));
        end.addView(Ui.muted(this, "Дальше шесть шагов: одометр, купюры, монеты, баланс, карты, проверка."));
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
        t.setBackground(Ui.rounded(Ui.cardBg, 0, 16, this));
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
        inc.addView(Ui.row(this, "Наличными", Fmt.money(r.cashRevenue)));
        for (Currency cur : st.enabledCurrencies()) {
            double[] v = r.cashByCurrency.get(cur.code);
            if (v == null || (v[2] == 0 && v[3] == 0)) continue;
            inc.addView(Ui.muted(this, cur.code + ": купюрами " + Fmt.num(v[2])
                    + ", монетами " + Fmt.num(v[3]) + " " + cur.symbol));
        }
        inc.addView(Ui.row(this, "Kaspi", Fmt.money(r.kaspi)));
        inc.addView(Ui.row(this, "Из " + st.aggName, Fmt.money(r.appNet)));
        inc.addView(Ui.divider(this));
        inc.addView(Ui.row(this, "Всего доход", Fmt.money(r.revenue)));
        box.addView(inc);

        LinearLayout exp = Ui.card(this);
        exp.addView(Ui.h2(this, "Расходы"));
        for (Expense e : shift.expenses) exp.addView(Ui.muted(this, e.name + " · " + Fmt.money(e.amount)));
        if (shift.inDriver > 0) exp.addView(Ui.muted(this, "InDriver · " + Fmt.money(shift.inDriver)));
        if (r.agg.withdrawFee > 0) {
            exp.addView(Ui.muted(this, "Комиссия за вывод · " + Fmt.money(r.agg.withdrawFee)));
        }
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

    private void fuelBlock() {
        LinearLayout c = Ui.card(this);
        c.addView(Ui.h2(this, "Топливо"));
        if (store.settings.showConsumption) {
            for (FuelType t : store.settings.fuels) {
                Calc.Cons cons = Calc.forShift(shift, store.fuel, t.id);
                if (cons.valid) {
                    c.addView(Ui.row(this, t.name, Fmt.num2(cons.per100) + " " + t.unit + "/100 км"));
                } else {
                    c.addView(Ui.row(this, t.name, "—"));
                }
            }
        }
        box.addView(c);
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
        final CheckBox card = new CheckBox(this);
        card.setText("Оплачено картой (не из наличных)");
        card.setTextColor(Ui.textColor);
        card.setChecked(C.CARD.equals(it.source));
        v.addView(card);

        Ui.dialog(this).setTitle(it.name).setView(v)
                .setNegativeButton("Отмена", null)
                .setPositiveButton("Добавить", (d, w) -> {
                    double sum = Fmt.parse(amount.getText().toString());
                    if (sum <= 0) {
                        Ui.toast(this, "Сумма не введена");
                        return;
                    }
                    shift.expenses.add(expense(it, sum, card.isChecked() ? C.CARD : C.CASH));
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

        final CheckBox card = new CheckBox(this);
        card.setText("Оплачено картой");
        card.setTextColor(Ui.textColor);
        v.addView(card);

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
                    e.source = card.isChecked() ? C.CARD : C.CASH;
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
                    if (checked == 3001) {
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

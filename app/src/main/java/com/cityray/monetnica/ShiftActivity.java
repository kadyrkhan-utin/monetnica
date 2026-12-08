package com.cityray.monetnica;

import android.app.Activity;
import android.app.AlertDialog;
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
import java.util.LinkedHashMap;
import java.util.List;

/**
 * Смена: начало, доход, расходы, заправки, закрытие по шагам и итог.
 */
public class ShiftActivity extends Activity {

    private static final int REQ_START_CASH = 11;
    private static final int REQ_END_CASH = 12;

    private Store store;
    private Shift shift;
    private LinearLayout box;

    private double draftOdo = 0;
    private boolean draftOdoSet = false;
    private boolean draftCashSeeded = false;
    private final LinkedHashMap<Integer, Integer> draftCash = new LinkedHashMap<>();

    private int step = -1; // -1: мастер закрытия не открыт

    private interface Done {
        void ok(double v);
    }

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        Ui.applyTheme(this);
        store = Store.get(this);
        String id = getIntent().getStringExtra("shiftId");
        if (id != null) {
            shift = store.findShift(id);
            if (shift == null) {
                Ui.toast(this, "Смена не найдена");
                finish();
            }
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        render();
    }

    // ---------- отрисовка ----------

    private void render() {
        box = Ui.screen(this, "Смена", Ui.TAB_SHIFT);
        if (shift == null) renderDraft();
        else if (!shift.closed && step >= 0) renderStep();
        else if (!shift.closed) renderOpen();
        else renderClosed();
    }

    // ---------- новая смена ----------

    private void renderDraft() {
        box.addView(Ui.title(this, "Новая смена"));
        box.addView(Ui.muted(this, "Заполните начало: показание одометра и наличные на руках."));

        if (!draftCashSeeded) {
            Shift last = store.lastClosedShift();
            if (last != null && !last.cashEnd.isEmpty()) draftCash.putAll(last.cashEnd);
            draftCashSeeded = true;
        }

        LinearLayout c = Ui.card(this);
        c.addView(Ui.h2(this, "Начало"));
        c.addView(Ui.row(this, "Дата", Fmt.dateTime(System.currentTimeMillis())));

        final EditText odo = Ui.number(this, "например 128 450,5");
        if (!draftOdoSet) {
            Shift last = store.lastClosedShift();
            if (last != null && last.odoEnd > 0) {
                draftOdo = last.odoEnd;
                draftOdoSet = true;
            }
        }
        if (draftOdo > 0) odo.setText(Fmt.num1(draftOdo));
        odo.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence s, int a, int b, int c) {
            }

            public void onTextChanged(CharSequence s, int a, int b, int c) {
            }

            public void afterTextChanged(Editable s) {
                draftOdo = Fmt.parse(s.toString());
                draftOdoSet = true;
            }
        });

        TextView l1 = Ui.body(this, "Одометр на начало, км");
        l1.setPadding(0, Ui.dp(this, 10), 0, Ui.dp(this, 6));
        c.addView(l1);
        c.addView(odo);
        box.addView(c);

        LinearLayout cash = Ui.card(this);
        cash.addView(Ui.h2(this, "Наличные на начало"));
        cash.addView(Ui.row(this, "Посчитано", Fmt.money(Calc.cashSum(draftCash))));
        cash.addView(Ui.muted(this, "Если остаток с прошлой смены не изменился — просто проверьте и оставьте."));
        Button count = Ui.ghost(this, "Посчитать наличные", v -> openCash(REQ_START_CASH, draftCash, false, false));
        Ui.addButton(cash, count);
        box.addView(cash);

        Button start = Ui.button(this, "Начать смену", v -> startShift());
        Ui.addButton(box, start);
    }

    private void startShift() {
        if (draftOdo <= 0) {
            Ui.toast(this, "Впишите показание одометра");
            return;
        }
        Shift s = new Shift();
        s.odoStart = draftOdo;
        s.cashStart = new LinkedHashMap<>(draftCash);
        s.startedAt = System.currentTimeMillis();
        for (ExpenseItem it : store.settings.items) {
            if (!it.everyShift || it.system || it.defaultAmount <= 0) continue;
            s.expenses.add(expenseFrom(it, it.defaultAmount, it.source));
        }
        store.shifts.add(s);
        store.save();
        shift = s;
        render();
    }

    // ---------- смена идёт ----------

    private void renderOpen() {
        box.addView(Ui.title(this, "Смена идёт"));
        box.addView(Ui.muted(this, "Начата " + Fmt.dateTime(shift.startedAt)));

        LinearLayout startCard = Ui.card(this);
        startCard.addView(Ui.h2(this, "Начало"));
        startCard.addView(Ui.row(this, "Одометр", Fmt.km(shift.odoStart)));
        startCard.addView(Ui.row(this, "Наличных", Fmt.money(Calc.cashSum(shift.cashStart))));
        LinearLayout startBtns = new LinearLayout(this);
        startBtns.setOrientation(LinearLayout.HORIZONTAL);
        startBtns.addView(Ui.link(this, "Изменить одометр", v -> editOdometer(true)));
        startBtns.addView(Ui.link(this, "Изменить наличные",
                v -> openCash(REQ_START_CASH, shift.cashStart, false, false)));
        startCard.addView(startBtns);
        box.addView(startCard);

        // Агрегатор
        box.addView(aggCard(true));

        // Доход
        LinearLayout inc = Ui.card(this);
        inc.addView(Ui.h2(this, "Доход"));
        incomeRow(inc, "Kaspi (перевод на Kaspi)", shift.kaspi, 0);
        box.addView(inc);

        // Расходы
        LinearLayout exp = Ui.card(this);
        exp.addView(Ui.h2(this, "Расходы"));
        if (shift.expenses.isEmpty()) {
            exp.addView(Ui.muted(this, "Пока ничего. Мойка, штраф, аренда — всё сюда."));
        }
        for (final Expense e : new ArrayList<>(shift.expenses)) {
            exp.addView(expenseRow(e));
        }
        exp.addView(Ui.row(this, "Итого расходов", Fmt.money(Calc.expensesSum(shift))));
        Button addExp = Ui.ghost(this, "+ Расход", v -> addExpenseDialog());
        Ui.addButton(exp, addExp);
        box.addView(exp);

        // Заправки
        LinearLayout fuelCard = Ui.card(this);
        fuelCard.addView(Ui.h2(this, "Заправки за смену"));
        List<FuelEntry> entries = store.fuelForShift(shift.id);
        if (entries.isEmpty()) {
            fuelCard.addView(Ui.muted(this, "Заправок нет."));
        }
        double fuelMoney = 0;
        for (FuelEntry f : entries) {
            fuelMoney += f.amount;
            fuelCard.addView(fuelRow(f));
        }
        if (fuelMoney > 0) {
            fuelCard.addView(Ui.row(this, "Потрачено на топливо", Fmt.money(fuelMoney)));
        }
        Button addFuel = Ui.ghost(this, "+ Заправка", v -> addFuelDialog());
        Ui.addButton(fuelCard, addFuel);
        box.addView(fuelCard);

        LinearLayout endCard = Ui.card(this);
        endCard.addView(Ui.h2(this, "Завершение"));
        endCard.addView(Ui.muted(this, "Закрытие идёт по шагам: одометр, наличные, Kaspi, карты, агрегатор."));
        Button close = Ui.button(this, "Закрыть смену", v -> {
            step = 0;
            render();
        });
        Ui.addButton(endCard, close);
        box.addView(endCard);
    }

    // ---------- карточка агрегатора ----------

    private View aggCard(boolean editable) {
        Settings st = store.settings;
        Calc.Agg a = Calc.agg(shift, st);
        LinearLayout c = Ui.card(this);
        c.addView(Ui.h2(this, st.aggName));

        Park park = st.parkById(shift.parkId);
        c.addView(Ui.row(this, "Таксопарк", park == null ? "не выбран" : park.name));
        if (editable) {
            c.addView(Ui.link(this, "Выбрать парк", v -> pickPark()));
        }

        c.addView(Ui.row(this, "Оплата от пассажиров", Fmt.money(a.gross)));
        if (editable) {
            LinearLayout r = new LinearLayout(this);
            r.addView(Ui.link(this, "Добавить заказ", v ->
                    askAmount("Оплата от пассажира", "Сумма, ₸", 0, sum -> {
                        shift.aggGross += sum;
                        touch();
                    })));
            r.addView(Ui.link(this, "Исправить", v ->
                    askAmount("Оплата от пассажиров", "Итоговая сумма, ₸", a.gross, sum -> {
                        shift.aggGross = sum;
                        touch();
                    })));
            c.addView(r);
        }

        if (a.hasData()) {
            c.addView(Ui.divider(this));
            c.addView(Ui.row(this, "Комиссия сервиса", "−" + Fmt.money(a.service), Ui.dangerColor));
            c.addView(Ui.row(this, "НДС", "−" + Fmt.money(a.vat), Ui.dangerColor));
            c.addView(Ui.row(this, "Комиссия парка", "−" + Fmt.money(a.park), Ui.dangerColor));
            c.addView(Ui.row(this, "Соц. платежи", "−" + Fmt.money(a.social), Ui.dangerColor));
            c.addView(Ui.row(this, "Всего удержано", "−" + Fmt.money(a.deductions), Ui.dangerColor));
            c.addView(Ui.row(this, "К выплате по расчёту", Fmt.money(a.netCalc), Ui.accentColor));
            if (a.netFact > 0) {
                c.addView(Ui.row(this, "Начислено по заказам", Fmt.money(a.netFact)));
                if (Math.abs(a.diff) >= 1) {
                    c.addView(Ui.row(this, "Расхождение", Fmt.money(a.diff),
                            a.diff >= 0 ? Ui.accentColor : Ui.dangerColor));
                }
            }
        }
        if (shift.aggWithdrawn > 0) {
            c.addView(Ui.divider(this));
            c.addView(Ui.row(this, "Выведено с баланса", Fmt.money(a.withdrawn)));
            c.addView(Ui.row(this, "Комиссия партнёра", "−" + Fmt.money(a.withdrawFee), Ui.dangerColor));
            c.addView(Ui.row(this, "Поступит на карту", Fmt.money(a.payout), Ui.accentColor));
        }
        return c;
    }

    private void incomeRow(LinearLayout card, String label, double value, final int kind) {
        card.addView(Ui.row(this, label, Fmt.money(value)));
        LinearLayout r = new LinearLayout(this);
        r.setOrientation(LinearLayout.HORIZONTAL);
        Button add = Ui.link(this, "Добавить", v -> askAmount(label, "Сумма, ₸", 0, amount -> {
            shift.kaspi += amount;
            touch();
        }));
        Button fix = Ui.link(this, "Исправить", v -> askAmount(label, "Итоговая сумма, ₸", value, amount -> {
            shift.kaspi = amount;
            touch();
        }));
        r.addView(add);
        r.addView(fix);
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

        Button del = Ui.link(this, "  ×", v -> {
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

        String name = (t == null ? "Топливо" : t.name) + " · " + Fmt.num2(f.liters)
                + " " + (t == null ? "л" : t.unit) + (f.full ? " · до полного" : "");
        LinearLayout info = new LinearLayout(this);
        info.setOrientation(LinearLayout.VERTICAL);
        info.addView(Ui.body(this, name));
        info.addView(Ui.muted(this, Fmt.money(f.amount) + " · " + sourceName(f.source, f.cardId)));
        row.addView(info, new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        Button del = Ui.link(this, "  ×", v -> removeFuel(f));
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

    // ---------- мастер закрытия ----------

    private void renderStep() {
        switch (step) {
            case 0:
                stepOdometer();
                break;
            case 1:
                stepCash();
                break;
            case 2:
                stepKaspi();
                break;
            case 3:
                stepCards();
                break;
            case 4:
                stepAgg();
                break;
            default:
                stepReview();
                break;
        }
    }

    private void stepHeader(String title, int index) {
        box.addView(Ui.h2(this, "Закрытие смены · шаг " + (index + 1) + " из 6"));
        box.addView(Ui.title(this, title));
        TextView p = Ui.muted(this, "Шаги можно проходить в любом порядке, порядок подсказывает, что не забыть.");
        p.setPadding(0, 0, 0, Ui.dp(this, 8));
        box.addView(p);
    }

    private void stepOdometer() {
        stepHeader("Одометр на конец", 0);
        LinearLayout c = Ui.card(this);
        c.addView(Ui.row(this, "Одометр на начало", Fmt.km(shift.odoStart)));
        final EditText e = Ui.number(this, "показание, км");
        if (shift.odoEnd > 0) e.setText(Fmt.num1(shift.odoEnd));
        c.addView(e);
        box.addView(c);
        navButtons(() -> {
            double v1 = Fmt.parse(e.getText().toString());
            if (v1 > 0 && v1 < shift.odoStart) {
                Ui.toast(this, "Одометр не может быть меньше, чем в начале смены");
                return false;
            }
            if (v1 > 0) shift.odoEnd = v1;
            return true;
        });
    }

    private void stepCash() {
        stepHeader("Наличные на конец", 1);
        LinearLayout c = Ui.card(this);
        c.addView(Ui.row(this, "В начале смены", Fmt.money(Calc.cashSum(shift.cashStart))));
        c.addView(Ui.row(this, "Сейчас насчитано",
                shift.cashEnd.isEmpty() ? "не посчитано" : Fmt.money(Calc.cashSum(shift.cashEnd))));
        c.addView(Ui.muted(this, "Значения прошлой смены подставляются автоматически — их нужно только сверить."));
        Button count = Ui.ghost(this, "Посчитать купюры и монеты", v -> {
            LinkedHashMap<Integer, Integer> base = new LinkedHashMap<>(shift.cashEnd);
            boolean prefilled = false;
            if (base.isEmpty()) {
                Shift last = store.lastClosedShift();
                if (last != null && !last.cashEnd.isEmpty()) {
                    base.putAll(last.cashEnd);
                    prefilled = true;
                }
            }
            openCash(REQ_END_CASH, base, true, prefilled);
        });
        Ui.addButton(c, count);
        box.addView(c);
        navButtons(() -> true);
    }

    private void stepKaspi() {
        stepHeader("Kaspi", 2);
        LinearLayout c = Ui.card(this);
        c.addView(Ui.muted(this, "Переводы за смену — это доход. «Доступно» — что показывает Kaspi сейчас, для сверки."));

        final EditText income = Ui.number(this, "Переводы за смену, ₸");
        if (shift.kaspi > 0) income.setText(Fmt.num1(shift.kaspi));
        TextView l1 = Ui.body(this, "Переводы Kaspi за смену");
        l1.setPadding(0, Ui.dp(this, 8), 0, Ui.dp(this, 4));
        c.addView(l1);
        c.addView(income);

        final EditText available = Ui.number(this, "на карте Kaspi, ₸");
        if (shift.kaspiAvailable > 0) available.setText(Fmt.num1(shift.kaspiAvailable));
        TextView l2 = Ui.body(this, "На Kaspi доступно");
        l2.setPadding(0, Ui.dp(this, 10), 0, Ui.dp(this, 4));
        c.addView(l2);
        c.addView(available);

        box.addView(c);
        navButtons(() -> {
            shift.kaspi = Fmt.parse(income.getText().toString());
            shift.kaspiAvailable = Fmt.parse(available.getText().toString());
            return true;
        });
    }

    private void stepCards() {
        final List<Card> cards = store.settings.enabledCards();
        if (cards.isEmpty()) {
            step = 4;
            render();
            return;
        }
        stepHeader("Карты", 3);
        LinearLayout c = Ui.card(this);
        c.addView(Ui.muted(this, "Сколько сейчас доступно на каждой карте. Это сверка, в доход смены не входит."));

        final List<EditText> fields = new ArrayList<>();
        for (Card card : cards) {
            CardAmount ca = shift.card(card.id);
            EditText e = Ui.number(this, "доступно, ₸");
            if (ca != null && ca.available > 0) e.setText(Fmt.num1(ca.available));
            TextView l = Ui.body(this, card.name);
            l.setPadding(0, Ui.dp(this, 10), 0, Ui.dp(this, 4));
            c.addView(l);
            c.addView(e);
            fields.add(e);
        }
        c.addView(Ui.muted(this, "Список карт настраивается в настройках; ненужные можно отключить."));
        box.addView(c);

        navButtons(() -> {
            for (int i = 0; i < cards.size(); i++) {
                double amount = Fmt.parse(fields.get(i).getText().toString());
                CardAmount ca = shift.card(cards.get(i).id);
                if (ca == null) {
                    ca = new CardAmount();
                    ca.cardId = cards.get(i).id;
                    shift.cardAmounts.add(ca);
                }
                ca.available = amount;
            }
            return true;
        });
    }

    private void stepAgg() {
        Settings st = store.settings;
        if (!st.aggEnabled) {
            step = 5;
            render();
            return;
        }
        stepHeader(st.aggName, 4);

        LinearLayout c = Ui.card(this);
        final Park park = st.parkById(shift.parkId);
        c.addView(Ui.row(this, "Таксопарк", park == null ? "не выбран" : park.name));
        Button pick = Ui.link(this, "Выбрать парк", v -> pickPark());
        c.addView(pick);

        final EditText gross = Ui.number(this, "сумма оплат пассажиров, ₸");
        if (shift.aggGross > 0) gross.setText(Fmt.num1(shift.aggGross));
        addLabeled(c, "Оплата от пассажиров за смену", gross);

        final EditText fact = Ui.number(this, "«Начислено по заказам», ₸");
        if (shift.aggNetFact > 0) fact.setText(Fmt.num1(shift.aggNetFact));
        addLabeled(c, "Начислено по заказам (из приложения, для сверки)", fact);

        final EditText withdrawn = Ui.number(this, "списано с баланса, ₸");
        if (shift.aggWithdrawn > 0) withdrawn.setText(Fmt.num1(shift.aggWithdrawn));
        addLabeled(c, "Выведено с баланса", withdrawn);

        final EditText balance = Ui.number(this, "осталось на балансе, ₸");
        if (shift.aggBalanceEnd > 0) balance.setText(Fmt.num1(shift.aggBalanceEnd));
        addLabeled(c, "Баланс на конец", balance);

        box.addView(c);

        navButtons(() -> {
            shift.aggGross = Fmt.parse(gross.getText().toString());
            shift.aggNetFact = Fmt.parse(fact.getText().toString());
            shift.aggWithdrawn = Fmt.parse(withdrawn.getText().toString());
            shift.aggBalanceEnd = Fmt.parse(balance.getText().toString());
            return true;
        });
    }

    private void addLabeled(LinearLayout c, String label, EditText field) {
        TextView l = Ui.body(this, label);
        l.setPadding(0, Ui.dp(this, 10), 0, Ui.dp(this, 4));
        c.addView(l);
        c.addView(field);
    }

    private void stepReview() {
        stepHeader("Проверьте и закройте", 5);
        Calc.Result r = Calc.shift(shift, store.settings);

        LinearLayout c = Ui.card(this);
        c.addView(Ui.row(this, "Одометр на конец", Fmt.km(shift.odoEnd)));
        c.addView(Ui.row(this, "Пробег", Fmt.km(r.distance)));
        c.addView(Ui.row(this, "Наличные на конец", Fmt.money(r.cashEndSum)));
        c.addView(Ui.row(this, "Kaspi за смену", Fmt.money(r.kaspi)));
        if (store.settings.aggEnabled) {
            c.addView(Ui.row(this, "Из " + store.settings.aggName, Fmt.money(r.appNet)));
            c.addView(Ui.row(this, "Удержано агрегатором", "−" + Fmt.money(r.agg.deductions), Ui.dangerColor));
        }
        c.addView(Ui.divider(this));
        c.addView(Ui.row(this, "Доход", Fmt.money(r.revenue)));
        c.addView(Ui.row(this, "Расходы", Fmt.money(r.expensesTotal)));
        c.addView(Ui.row(this, "Чистая прибыль", Fmt.money(r.profit),
                r.profit >= 0 ? Ui.accentColor : Ui.dangerColor));
        box.addView(c);

        Button back = Ui.ghost(this, "Назад", v -> {
            step = 4;
            render();
        });
        Button finish = Ui.button(this, "Закрыть смену", v -> closeShift());
        box.addView(Ui.buttonRow(this, back, finish));
    }

    private void navButtons(final Validator validator) {
        Button back = Ui.ghost(this, "Назад", v -> {
            if (step <= 0) {
                step = -1;
            } else {
                step = step - 1;
            }
            render();
        });
        Button next = Ui.button(this, "Дальше", v -> {
            if (!validator.ok()) return;
            touch();
            step = Math.min(5, step + 1);
            if (step == 3 && store.settings.enabledCards().isEmpty()) step = 4;
            if (step == 4 && !store.settings.aggEnabled) step = 5;
            render();
        });
        box.addView(Ui.buttonRow(this, back, next));
    }

    private interface Validator {
        boolean ok();
    }

    private void closeShift() {
        shift.closed = true;
        shift.endedAt = System.currentTimeMillis();
        shift.updatedAt = System.currentTimeMillis();
        step = -1;
        store.save();
        render();
    }

    private void pickPark() {
        final List<Park> parks = store.settings.parks;
        if (parks.isEmpty()) {
            Ui.toast(this, "Добавьте таксопарк в настройках");
            return;
        }
        String[] names = new String[parks.size()];
        for (int i = 0; i < parks.size(); i++) names[i] = parks.get(i).name;
        Ui.dialog(this)
                .setTitle("Таксопарк")
                .setItems(names, (d, which) -> {
                    shift.parkId = parks.get(which).id;
                    touch();
                })
                .show();
    }

    // ---------- итог ----------

    private void renderClosed() {
        Calc.Result r = Calc.shift(shift, store.settings);

        box.addView(Ui.title(this, "Итог смены"));
        box.addView(Ui.muted(this, Fmt.dateTime(shift.startedAt) + " — " + Fmt.dateTime(shift.endedAt)));

        LinearLayout profitCard = Ui.card(this);
        profitCard.addView(Ui.h2(this, "Чистая прибыль"));
        profitCard.addView(r.profit >= 0 ? Ui.bigAccent(this, Fmt.money(r.profit))
                : Ui.bigDanger(this, Fmt.money(r.profit)));
        profitCard.addView(Ui.muted(this, "Доход минус все расходы, включая удержания и комиссию за вывод"));
        box.addView(profitCard);

        LinearLayout inc = Ui.card(this);
        inc.addView(Ui.h2(this, "Доход"));
        inc.addView(Ui.row(this, "Наличными", Fmt.money(r.cashRevenue)));
        inc.addView(Ui.muted(this, "на конец " + Fmt.money(r.cashEndSum)
                + " − начало " + Fmt.money(r.cashStartSum)
                + " + наличные расходы " + Fmt.money(r.cashCashOut)));
        inc.addView(Ui.row(this, "Kaspi", Fmt.money(r.kaspi)));
        inc.addView(Ui.row(this, "Из " + store.settings.aggName, Fmt.money(r.appNet)));
        inc.addView(Ui.divider(this));
        inc.addView(Ui.row(this, "Всего доход", Fmt.money(r.revenue)));
        box.addView(inc);

        if (store.settings.aggEnabled && r.agg.hasData()) {
            box.addView(aggCard(false));
        }

        LinearLayout exp = Ui.card(this);
        exp.addView(Ui.h2(this, "Расходы"));
        exp.addView(Ui.row(this, "Автомобиль", Fmt.money(r.byCat[0])));
        exp.addView(Ui.row(this, "Водитель", Fmt.money(r.byCat[1])));
        exp.addView(Ui.row(this, "Штрафы", Fmt.money(r.byCat[2])));
        if (r.agg.withdrawFee > 0) {
            exp.addView(Ui.row(this, "Комиссия за вывод", Fmt.money(r.agg.withdrawFee)));
        }
        exp.addView(Ui.divider(this));
        exp.addView(Ui.row(this, "Всего расходов", Fmt.money(r.expensesTotal)));
        box.addView(exp);

        LinearLayout km = Ui.card(this);
        km.addView(Ui.h2(this, "Пробег и километр"));
        km.addView(Ui.row(this, "Пробег за смену", Fmt.km(r.distance)));
        if (r.distance > 0) {
            km.addView(Ui.row(this, "Доход на километр", Fmt.money1(r.revenuePerKm)));
            if (store.settings.showCostPerKm) {
                km.addView(Ui.row(this, "Расход на километр (факт)", Fmt.money1(r.variablePerKm)));
                if (r.normPerKm > 0) {
                    km.addView(Ui.row(this, "Себестоимость километра (норма)", Fmt.money1(r.normPerKm)));
                    km.addView(Ui.row(this, "Маржа на километр", Fmt.money1(r.marginPerKm),
                            r.marginPerKm >= 0 ? Ui.accentColor : Ui.dangerColor));
                }
            }
        }
        box.addView(km);

        fuelBlockClosed();

        if (!shift.cashEnd.isEmpty()) {
            LinearLayout hands = Ui.card(this);
            hands.addView(Ui.h2(this, "Наличные на руках"));
            hands.addView(Ui.row(this, "Остаток", Fmt.money(Calc.cashSum(shift.cashEnd))));
            hands.addView(Ui.muted(this, "Это остаток переносится в начало следующей смены."));
            box.addView(hands);
        }

        if (shift.kaspiAvailable > 0) {
            LinearLayout b = Ui.card(this);
            b.addView(Ui.h2(this, "Остатки для сверки"));
            b.addView(Ui.row(this, "На Kaspi доступно", Fmt.money(shift.kaspiAvailable)));
            for (CardAmount ca : shift.cardAmounts) {
                Card card = store.settings.cardById(ca.cardId);
                if (card == null || ca.available <= 0) continue;
                b.addView(Ui.row(this, card.name, Fmt.money(ca.available)));
            }
            if (shift.aggBalanceEnd > 0) {
                b.addView(Ui.row(this, "Баланс " + store.settings.aggName, Fmt.money(shift.aggBalanceEnd)));
            }
            box.addView(b);
        }

        Button fuelBtn = Ui.ghost(this, "Добавить заправку", v -> addFuelDialog());
        Ui.addButton(box, fuelBtn);

        Button done = Ui.button(this, "Готово", v -> finish());
        Ui.addButton(box, done);

        Button del = Ui.danger(this, "Удалить смену", v -> Ui.confirm(this, "Удалить смену?",
                "Смена и её заправки будут удалены безвозвратно.", "Удалить", () -> {
                    store.deleteShift(shift.id);
                    finish();
                }));
        Ui.addButton(box, del);
    }

    private void fuelBlockClosed() {
        LinearLayout fuelCard = Ui.card(this);
        fuelCard.addView(Ui.h2(this, "Топливо"));
        if (store.settings.showConsumption) {
            if (store.settings.fuels.isEmpty()) {
                fuelCard.addView(Ui.muted(this, "Виды топлива не заданы — добавьте в настройках."));
            }
            for (FuelType t : store.settings.fuels) {
                Calc.Cons c = Calc.forShift(shift, store.fuel, t.id);
                if (c.valid) {
                    fuelCard.addView(Ui.row(this, t.name, Fmt.num2(c.per100) + " " + t.unit + "/100 км"));
                    fuelCard.addView(Ui.muted(this, "на " + Fmt.km(c.distance)
                            + " израсходовано " + Fmt.num2(c.liters) + " " + t.unit));
                } else {
                    fuelCard.addView(Ui.row(this, t.name, "—"));
                    fuelCard.addView(Ui.muted(this, "Нет данных: смена не закрыта заправкой до полного бака."));
                }
            }
        }
        List<FuelEntry> entries = store.fuelForShift(shift.id);
        if (!entries.isEmpty()) {
            fuelCard.addView(Ui.divider(this));
            for (FuelEntry f : entries) {
                FuelType t = store.settings.fuelById(f.fuelTypeId);
                fuelCard.addView(Ui.muted(this, Fmt.shortDate(f.at) + " · "
                        + (t == null ? "топливо" : t.name) + " " + Fmt.num2(f.liters)
                        + (t == null ? " л" : " " + t.unit) + " · " + Fmt.money(f.amount)
                        + " · " + sourceName(f.source, f.cardId)
                        + (f.full ? " · до полного" : "")));
            }
        }
        box.addView(fuelCard);
    }

    // ---------- действия ----------

    private void touch() {
        if (shift != null) {
            shift.updatedAt = System.currentTimeMillis();
            if (!store.shifts.contains(shift)) store.shifts.add(shift);
        }
        store.save();
        render();
    }

    private void openCash(int req, LinkedHashMap<Integer, Integer> source,
                          boolean end, boolean prefilled) {
        Intent i = new Intent(this, CashActivity.class);
        i.putExtra("cash", CashActivity.dump(source));
        i.putExtra("mode", end ? "end" : "start");
        i.putExtra("prefilled", prefilled);
        startActivityForResult(i, req);
    }

    @Override
    protected void onActivityResult(int req, int res, Intent data) {
        super.onActivityResult(req, res, data);
        if (res != RESULT_OK || data == null) return;
        LinkedHashMap<Integer, Integer> m = CashActivity.parse(data.getStringExtra("cash"));
        if (req == REQ_START_CASH) {
            if (shift == null) {
                draftCash.clear();
                draftCash.putAll(m);
                render();
            } else {
                shift.cashStart = m;
                touch();
            }
        } else if (req == REQ_END_CASH) {
            shift.cashEnd = m;
            touch();
        }
    }

    private void editOdometer(final boolean start) {
        askAmount(start ? "Одометр на начало" : "Одометр на конец", "показание, км",
                start ? shift.odoStart : shift.odoEnd, v -> {
                    if (start) shift.odoStart = v;
                    else shift.odoEnd = v;
                    touch();
                });
    }

    // ---------- диалоги ----------

    private void askAmount(String title, String hint, double initial, final Done cb) {
        LinearLayout v = new LinearLayout(this);
        v.setOrientation(LinearLayout.VERTICAL);
        v.setPadding(Ui.dp(this, 20), Ui.dp(this, 8), Ui.dp(this, 20), 0);
        final EditText e = Ui.number(this, hint);
        if (initial > 0) e.setText(Fmt.num2(initial).replace(",00", ""));
        v.addView(e);
        Ui.dialog(this)
                .setTitle(title)
                .setView(v)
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

        Ui.dialog(this)
                .setTitle("Какой расход?")
                .setItems(names, (d, which) -> {
                    if (which == items.size()) customExpense();
                    else expenseFromItem(items.get(which));
                })
                .show();
    }

    private void expenseFromItem(final ExpenseItem it) {
        if (it.system) {
            Ui.confirm(this, it.name,
                    "Топливо вносится через «+ Заправка»: литры, цена и одометр. Так считается и расход, и деньги.",
                    "Понятно", () -> addFuelDialog());
            return;
        }
        LinearLayout v = new LinearLayout(this);
        v.setOrientation(LinearLayout.VERTICAL);
        v.setPadding(Ui.dp(this, 20), Ui.dp(this, 8), Ui.dp(this, 20), 0);

        final EditText amount = Ui.number(this, "Сумма, ₸");
        if (it.defaultAmount > 0) amount.setText(Fmt.num2(it.defaultAmount).replace(",00", ""));
        v.addView(amount);

        final CheckBox card = new CheckBox(this);
        card.setText("Оплачено картой (не из наличных)");
        card.setTextColor(Ui.textColor);
        card.setChecked(C.CARD.equals(it.source));
        v.addView(card);

        Ui.dialog(this)
                .setTitle(it.name)
                .setView(v)
                .setNegativeButton("Отмена", null)
                .setPositiveButton("Добавить", (d, w) -> {
                    double sum = Fmt.parse(amount.getText().toString());
                    if (sum <= 0) {
                        Ui.toast(this, "Сумма не введена");
                        return;
                    }
                    shift.expenses.add(expenseFrom(it, sum, card.isChecked() ? C.CARD : C.CASH));
                    touch();
                })
                .show();
    }

    private void customExpense() {
        LinearLayout v = new LinearLayout(this);
        v.setOrientation(LinearLayout.VERTICAL);
        v.setPadding(Ui.dp(this, 20), Ui.dp(this, 8), Ui.dp(this, 20), 0);

        final EditText name = Ui.text(this, "Название, например «эвакуатор»");
        v.addView(name);
        final EditText amount = Ui.number(this, "Сумма, ₸");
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

        Ui.dialog(this)
                .setTitle("Свой расход")
                .setView(v)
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
                })
                .show();
    }

    private Expense expenseFrom(ExpenseItem it, double amount, String source) {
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
            Ui.confirm(this, "Нет видов топлива",
                    "Добавьте вид топлива (бензин, газ, электричество) в настройках.", "В настройки",
                    () -> startActivity(new Intent(this, SettingsActivity.class)));
            return;
        }
        if (fuels.size() == 1) {
            fuelForm(fuels.get(0));
            return;
        }
        String[] names = new String[fuels.size()];
        for (int i = 0; i < fuels.size(); i++) names[i] = fuels.get(i).name;
        Ui.dialog(this)
                .setTitle("Вид топлива")
                .setItems(names, (d, which) -> fuelForm(fuels.get(which)))
                .show();
    }

    private void fuelForm(final FuelType t) {
        LinearLayout v = new LinearLayout(this);
        v.setOrientation(LinearLayout.VERTICAL);
        v.setPadding(Ui.dp(this, 20), Ui.dp(this, 8), Ui.dp(this, 20), 0);

        final EditText liters = Ui.number(this, "объём, " + t.unit);
        v.addView(liters);

        final EditText price = Ui.number(this, "цена, ₸ за " + t.unit);
        if (t.price > 0) price.setText(Fmt.num2(t.price).replace(".", ","));
        v.addView(price);

        final EditText odo = Ui.number(this, "одометр, км");
        double known = shift != null && shift.odoEnd > 0 ? shift.odoEnd : lastOdometer();
        if (known > 0) odo.setText(Fmt.num1(known));
        v.addView(odo);

        final CheckBox full = new CheckBox(this);
        full.setText("Залил до полного бака");
        full.setTextColor(Ui.textColor);
        full.setChecked(C.FUEL_FULL.equals(store.settings.fuelMode));
        v.addView(full);

        v.addView(Ui.muted(this, "Чем платили"));
        final RadioGroup rg = new RadioGroup(this);
        String[] srcNames = {"Наличные", "Карта", "Баланс " + store.settings.aggName};
        String[] srcVals = {C.CASH, C.CARD, C.AGG_BALANCE};
        for (int i = 0; i < srcNames.length; i++) {
            RadioButton rb = new RadioButton(this);
            rb.setId(3000 + i);
            rb.setText(srcNames[i]);
            rb.setTextColor(Ui.textColor);
            rg.addView(rb);
        }
        rg.check(3000);
        v.addView(rg);

        Ui.dialog(this)
                .setTitle("Заправка: " + t.name)
                .setView(v)
                .setNegativeButton("Отмена", null)
                .setPositiveButton("Сохранить", (d, w) -> {
                    double l = Fmt.parse(liters.getText().toString());
                    double p = Fmt.parse(price.getText().toString());
                    double o = Fmt.parse(odo.getText().toString());
                    if (l <= 0) {
                        Ui.toast(this, "Не введён объём");
                        return;
                    }
                    if (p <= 0) {
                        Ui.toast(this, "Не введена цена");
                        return;
                    }
                    FuelEntry f = new FuelEntry();
                    f.shiftId = shift == null ? "" : shift.id;
                    f.fuelTypeId = t.id;
                    f.liters = l;
                    f.price = p;
                    f.amount = l * p;
                    f.odometer = o > 0 ? o : (shift != null ? shift.odoStart : 0);
                    f.full = full.isChecked();
                    f.source = srcVals[rg.getCheckedRadioButtonId() - 3000];
                    f.at = System.currentTimeMillis();
                    store.fuel.add(f);

                    t.price = p;
                    if (shift != null) {
                        Expense e = new Expense();
                        e.itemId = f.id;
                        e.name = "Топливо: " + t.name;
                        e.category = C.CAR;
                        e.amount = f.amount;
                        e.source = f.source;
                        e.dependsOnDistance = true;
                        e.system = true;
                        e.at = f.at;
                        // Заправка с баланса агрегатора уже вычтена из дохода — в наличные расходы не идёт.
                        shift.expenses.add(e);
                    }
                    touch();
                })
                .show();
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
